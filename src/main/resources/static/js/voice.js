import { api } from "./api.js";
import { h, toast } from "./ui.js";

const LANG = "uz-UZ";
const SERVER_MAX = 4000;
const EDGE_HINT = "Brauzeringizda o'zbekcha ovoz topilmadi. Microsoft Edge'da oching: u yerda Madina va Sardor ovozlari bor.";

const Recognition = window.SpeechRecognition || window.webkitSpeechRecognition;
let recognitionBroken = false;
let activeRecognition = null;
let activeStop = null;
let voicePromise = null;
let serverPromise = null;

export function speechInputSupported() {
  return Boolean(Recognition) && !recognitionBroken;
}

export function micButton(textarea) {
  if (!speechInputSupported()) {
    return null;
  }
  const label = "🎤 Gapirish";
  const button = h("button", { class: "btn btn-ghost btn-sm mic-btn", type: "button", "aria-pressed": "false", title: "Gapiring — matn javob maydoniga yoziladi, keyin tahrirlashingiz mumkin" }, label);
  const interim = h("span", { class: "muted small mic-interim", "aria-live": "polite" });
  let rec = null;
  let base = "";

  const stop = () => {
    if (rec) {
      rec.onend = null;
      rec.abort();
    }
    finish();
  };

  const finish = () => {
    rec = null;
    if (activeRecognition === stop) {
      activeRecognition = null;
    }
    button.textContent = label;
    button.setAttribute("aria-pressed", "false");
    button.classList.remove("recording");
    interim.textContent = "";
  };

  button.addEventListener("click", () => {
    if (rec) {
      rec.stop();
      return;
    }
    if (activeRecognition) {
      activeRecognition();
    }
    stopSpeaking();
    rec = new Recognition();
    rec.lang = LANG;
    rec.continuous = true;
    rec.interimResults = true;
    base = textarea.value;
    let finalText = "";
    rec.onresult = e => {
      let partial = "";
      for (let i = e.resultIndex; i < e.results.length; i++) {
        const text = e.results[i][0].transcript;
        if (e.results[i].isFinal) {
          finalText += (finalText ? " " : "") + text.trim();
        } else {
          partial += text;
        }
      }
      const joined = [base.trimEnd(), finalText].filter(Boolean).join(base.trim() ? " " : "");
      textarea.value = joined;
      textarea.dispatchEvent(new Event("input", { bubbles: true }));
      interim.textContent = partial.trim();
    };
    rec.onerror = e => {
      if (e.error === "not-allowed" || e.error === "service-not-allowed") {
        toast("Mikrofonga ruxsat bering (brauzer manzil satridagi belgi orqali)", "error");
      } else if (e.error === "language-not-supported") {
        recognitionBroken = true;
        toast("Bu brauzer o'zbek tilida nutqni tanimaydi. Google Chrome'da urinib ko'ring", "error");
        button.remove();
        interim.remove();
      } else if (e.error === "network") {
        toast("Nutqni tanish uchun internet kerak", "error");
      } else if (e.error === "no-speech") {
        toast("Ovoz eshitilmadi, qaytadan urinib ko'ring");
      } else if (e.error !== "aborted") {
        toast("Mikrofon xatosi: " + e.error, "error");
      }
    };
    rec.onend = () => {
      finish();
      textarea.focus();
    };
    try {
      rec.start();
    } catch {
      finish();
      return;
    }
    activeRecognition = stop;
    button.textContent = "■ To'xtatish";
    button.setAttribute("aria-pressed", "true");
    button.classList.add("recording");
  });

  return h("span", { class: "mic-wrap" }, button, interim);
}

function uzVoice() {
  if (!voicePromise) {
    voicePromise = new Promise(resolve => {
      if (!("speechSynthesis" in window)) {
        resolve(null);
        return;
      }
      const pick = () => {
        const voices = speechSynthesis.getVoices();
        const uz = voices.filter(v => v.lang && v.lang.toLowerCase().replace("_", "-").startsWith("uz"));
        return uz.find(v => /madina/i.test(v.name)) || uz.find(v => /natural|online/i.test(v.name)) || uz[0] || null;
      };
      const found = pick();
      if (found || speechSynthesis.getVoices().length) {
        resolve(found);
        return;
      }
      const timer = setTimeout(() => resolve(pick()), 2000);
      speechSynthesis.addEventListener("voiceschanged", () => {
        clearTimeout(timer);
        resolve(pick());
      }, { once: true });
    });
  }
  return voicePromise;
}

async function spokenText(text) {
  try {
    const segments = await api.post("/api/speech/segments", { text: text.slice(0, 60000) });
    return segments.filter(s => s.uz).map((s, i) => (i && !s.joined ? " " : "") + s.uz).join("");
  } catch {
    return plainText(text);
  }
}

function serverStatus() {
  if (!serverPromise) {
    serverPromise = api.get("/api/speech/status").catch(() => ({ configured: false }));
  }
  return serverPromise;
}

export async function speechMode() {
  if (await uzVoice()) {
    return "browser";
  }
  return (await serverStatus()).configured ? "server" : "none";
}

export function plainText(text) {
  return String(text == null ? "" : text)
    .replace(/```[\s\S]*?```/g, " ")
    .replace(/`([^`]*)`/g, "$1")
    .replace(/\*\*|__|\*|#+\s*/g, "")
    .replace(/^\s*[-•]\s+/gm, "")
    .replace(/\[([^\]]*)\]\([^)]*\)/g, "$1")
    .replace(/[<>{}[\]|]/g, " ")
    .replace(/[ \t]+/g, " ")
    .trim();
}

function chunks(text, max) {
  const result = [];
  let current = "";
  for (const part of text.split(/(?<=[.!?])\s+|\n+/)) {
    let s = part.trim();
    while (s.length > max) {
      if (current) {
        result.push(current);
        current = "";
      }
      const cut = s.lastIndexOf(" ", max) > 0 ? s.lastIndexOf(" ", max) : max;
      result.push(s.slice(0, cut));
      s = s.slice(cut).trim();
    }
    if (!s) {
      continue;
    }
    if (current && current.length + s.length + 1 > max) {
      result.push(current);
      current = "";
    }
    current = current ? current + " " + s : s;
  }
  if (current) {
    result.push(current);
  }
  return result;
}

const RATES = [0.75, 1, 1.25, 1.5, 2];
const RATE_KEY = "jip-speech-rate";
let activeAudio = null;

export function speechRate() {
  const saved = Number(localStorage.getItem(RATE_KEY));
  return RATES.includes(saved) ? saved : 1;
}

function setSpeechRate(rate) {
  localStorage.setItem(RATE_KEY, String(rate));
  if (activeAudio) {
    activeAudio.playbackRate = rate;
  }
  document.querySelectorAll(".rate-opt").forEach(b => b.setAttribute("aria-pressed", String(Number(b.dataset.rate) === rate)));
}

function rateControl() {
  const buttons = RATES.map(rate => h("button", {
    type: "button",
    class: "rate-opt",
    "data-rate": String(rate),
    "aria-pressed": String(rate === speechRate()),
    title: "O'qish tezligi " + rate + "x",
    onclick: () => setSpeechRate(rate)
  }, rate + "x"));
  const group = h("span", { class: "rate-group", role: "group", "aria-label": "O'qish tezligi" }, buttons);
  return group;
}

export function stopSpeaking() {
  if (activeStop) {
    activeStop();
  }
}

async function speakBrowser(text, onEnd) {
  const voice = await uzVoice();
  speechSynthesis.cancel();
  const parts = chunks(await spokenText(text), 220);
  let cancelled = false;
  let index = 0;
  const next = () => {
    if (cancelled) {
      return;
    }
    if (index >= parts.length) {
      onEnd();
      return;
    }
    const u = new SpeechSynthesisUtterance(parts[index++]);
    u.voice = voice;
    u.lang = voice.lang;
    u.rate = speechRate();
    u.onend = next;
    u.onerror = e => {
      if (e.error !== "interrupted" && e.error !== "canceled" && !cancelled) {
        cancelled = true;
        onEnd();
      }
    };
    speechSynthesis.speak(u);
  };
  next();
  return () => {
    cancelled = true;
    speechSynthesis.cancel();
  };
}

async function speakServer(text, onEnd) {
  const blob = await api.postBlob("/api/speech", { text: text.slice(0, SERVER_MAX) });
  const url = URL.createObjectURL(blob);
  const audio = new Audio(url);
  audio.playbackRate = speechRate();
  activeAudio = audio;
  const done = () => {
    URL.revokeObjectURL(url);
    if (activeAudio === audio) {
      activeAudio = null;
    }
    onEnd();
  };
  audio.addEventListener("ended", done, { once: true });
  await audio.play();
  return () => {
    audio.pause();
    URL.revokeObjectURL(url);
    if (activeAudio === audio) {
      activeAudio = null;
    }
  };
}

export function speakButton(getText, options) {
  const opts = options || {};
  const label = opts.label || "🔊 Eshitish";
  const button = h("button", { class: "btn btn-ghost btn-sm speak-btn", type: "button", hidden: true, "aria-pressed": "false" }, label);
  let stopFn = null;
  const rate = rateControl();
  rate.hidden = true;
  const wrap = h("span", { class: "speak-wrap" + (opts.alwaysRate ? " rate-always" : "") }, button, rate);

  const reset = () => {
    stopFn = null;
    if (activeStop === halt) {
      activeStop = null;
    }
    button.textContent = label;
    button.setAttribute("aria-pressed", "false");
    button.disabled = false;
    wrap.classList.remove("playing");
  };

  const halt = () => {
    if (stopFn) {
      stopFn();
    }
    reset();
  };

  speechMode().then(mode => {
    if (mode === "none" || (mode === "server" && opts.browserOnly)) {
      if (mode === "none") {
        button.hidden = false;
        button.setAttribute("aria-disabled", "true");
        button.title = EDGE_HINT;
        button.addEventListener("click", () => toast(EDGE_HINT));
        button.setAttribute("aria-label", label + ". " + EDGE_HINT);
        button.classList.add("speak-off");
      }
      return;
    }
    button.hidden = false;
    rate.hidden = false;
    button.title = mode === "browser" ? "Brauzerning o'zbekcha ovozi bilan o'qiladi" : "Server ovozi bilan o'qiladi";
    button.addEventListener("click", async () => {
      if (stopFn) {
        halt();
        return;
      }
      const raw = getText();
      const text = raw == null ? "" : String(raw).trim();
      if (!plainText(text)) {
        return;
      }
      stopSpeaking();
      if (activeRecognition) {
        activeRecognition();
      }
      activeStop = halt;
      wrap.classList.add("playing");
      button.setAttribute("aria-pressed", "true");
      button.textContent = "■ To'xtatish";
      try {
        if (mode === "browser") {
          stopFn = await speakBrowser(text, reset);
        } else {
          button.disabled = true;
          button.textContent = "Yuklanmoqda...";
          stopFn = await speakServer(text, reset);
          button.disabled = false;
          button.textContent = "■ To'xtatish";
        }
      } catch (err) {
        reset();
        toast(err && err.message ? err.message : "Ovozni ijro etib bo'lmadi", "error");
      }
    });
  });
  return wrap;
}

window.addEventListener("hashchange", () => {
  stopSpeaking();
  if (activeRecognition) {
    activeRecognition();
  }
});
