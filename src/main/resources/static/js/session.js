import { api, auth, setRefreshGuard } from "./api.js";
import { h, toast } from "./ui.js";

const ACTIVITY_KEY = "jip.activity";
const DRAFT_KEY = "jip.drafts";
const REASON_KEY = "jip.logoutReason";
const WARN_MS = 120000;
const PING_MS = 60000;
const WRITE_MS = 5000;
const DRAFT_TTL_MS = 86400000;
const ACTIVITY_EVENTS = ["mousemove", "mousedown", "keydown", "scroll", "wheel", "touchstart", "input"];

let timeoutMs = 30 * 60000;
let lastSeen = 0;
let lastWrite = 0;
let lastPing = 0;
let expiring = false;
let modal = null;
let countdown = null;
let wasLoggedIn = auth.loggedIn;
const channel = "BroadcastChannel" in window ? new BroadcastChannel("jip-session") : null;

function lastActivity() {
  const value = Number(localStorage.getItem(ACTIVITY_KEY));
  return Number.isFinite(value) && value > 0 ? value : 0;
}

function writeActivity(at) {
  lastWrite = at;
  localStorage.setItem(ACTIVITY_KEY, String(at));
  if (channel) {
    channel.postMessage({ type: "activity", at });
  }
}

function idleFor() {
  const last = lastActivity();
  return last ? Date.now() - last : 0;
}

function idleMessage() {
  return Math.round(timeoutMs / 60000) + " daqiqa harakat bo'lmagani uchun tizimdan chiqdingiz";
}

function ping(force) {
  const now = Date.now();
  if (!force && now - lastPing < PING_MS) {
    return;
  }
  lastPing = now;
  api.post("/api/auth/activity").catch(() => null);
}

export function markActivity(force) {
  if (!auth.loggedIn || expiring) {
    return;
  }
  if (modal && !force) {
    return;
  }
  const now = Date.now();
  if (!force && now - lastSeen < 1000) {
    return;
  }
  lastSeen = now;
  if (idleFor() >= timeoutMs) {
    expire();
    return;
  }
  if (force || now - lastWrite >= WRITE_MS) {
    writeActivity(now);
  }
  ping(force);
}

function saveDrafts() {
  const hash = location.hash || "#/";
  if (/^#\/(login|register|forgot-password|reset-password)/.test(hash)) {
    return;
  }
  const items = Array.from(document.querySelectorAll("#main textarea"))
    .map((t, i) => ({ i, v: t.value }))
    .filter(item => item.v.trim());
  localStorage.setItem(DRAFT_KEY, JSON.stringify({ hash, at: Date.now(), items }));
}

function readDrafts() {
  try {
    const data = JSON.parse(localStorage.getItem(DRAFT_KEY));
    if (data && Date.now() - data.at < DRAFT_TTL_MS) {
      return data;
    }
  } catch {
    return null;
  }
  localStorage.removeItem(DRAFT_KEY);
  return null;
}

export function takeReturnPath() {
  const data = readDrafts();
  if (!data) {
    return "/";
  }
  if (!data.items.length) {
    localStorage.removeItem(DRAFT_KEY);
  }
  return data.hash.replace(/^#/, "") || "/";
}

export function restoreDrafts() {
  const data = readDrafts();
  if (!data || data.hash !== location.hash || !auth.loggedIn) {
    return;
  }
  localStorage.removeItem(DRAFT_KEY);
  const areas = document.querySelectorAll("#main textarea");
  let restored = 0;
  data.items.forEach(item => {
    const area = areas[item.i];
    if (area && !area.value.trim()) {
      area.value = item.v;
      area.dispatchEvent(new Event("input", { bubbles: true }));
      restored++;
    }
  });
  if (restored) {
    toast("Yozgan javobingiz tiklandi", "ok");
  }
}

export function takeLogoutReason() {
  const reason = sessionStorage.getItem(REASON_KEY);
  sessionStorage.removeItem(REASON_KEY);
  return reason;
}

function expire() {
  if (expiring || !auth.loggedIn) {
    return;
  }
  expiring = true;
  saveDrafts();
  const reason = idleMessage();
  sessionStorage.setItem(REASON_KEY, reason);
  if (channel) {
    channel.postMessage({ type: "logout", reason });
  }
  hideModal();
  api.logout().finally(() => {
    expiring = false;
  });
}

function format(seconds) {
  const s = Math.max(0, seconds);
  return Math.floor(s / 60) + ":" + String(s % 60).padStart(2, "0");
}

function showModal(seconds) {
  if (!modal) {
    countdown = h("strong", { class: "idle-count" });
    const stay = h("button", { class: "btn", type: "button" }, "Davom etish");
    const leave = h("button", { class: "btn btn-ghost", type: "button" }, "Chiqish");
    stay.addEventListener("click", () => {
      hideModal();
      markActivity(true);
    });
    leave.addEventListener("click", () => {
      hideModal();
      api.logout();
    });
    modal = h("div", { class: "idle-backdrop" },
      h("div", { class: "idle-modal", role: "alertdialog", "aria-modal": "true", "aria-labelledby": "idle-title", "aria-describedby": "idle-desc" },
        h("div", { class: "idle-icon", "aria-hidden": "true" }, "⏳"),
        h("h2", { id: "idle-title" }, "Siz hali shu yerdamisiz?"),
        h("p", { id: "idle-desc" }, countdown, " dan keyin tizimdan chiqasiz. Yozgan javobingiz saqlanib qoladi."),
        h("div", { class: "idle-actions" }, leave, stay)));
    modal.addEventListener("keydown", e => {
      if (e.key === "Escape") {
        stay.click();
      }
    });
    document.body.appendChild(modal);
    stay.focus();
  }
  countdown.textContent = format(seconds);
}

function hideModal() {
  if (!modal) {
    return;
  }
  const el = modal;
  modal = null;
  countdown = null;
  el.classList.add("closing");
  setTimeout(() => el.remove(), 200);
}

function tick() {
  if (!auth.loggedIn) {
    hideModal();
    return;
  }
  const idle = idleFor();
  if (idle >= timeoutMs) {
    expire();
  } else if (idle >= timeoutMs - WARN_MS) {
    showModal(Math.ceil((timeoutMs - idle) / 1000));
  } else {
    hideModal();
  }
}

export function initSession() {
  setRefreshGuard(() => {
    if (auth.loggedIn && idleFor() >= timeoutMs) {
      expire();
      return false;
    }
    return true;
  });
  if (auth.loggedIn) {
    if (!lastActivity()) {
      writeActivity(Date.now());
    } else if (idleFor() >= timeoutMs) {
      expire();
    }
  }
  auth.onChange(session => {
    if (session && !wasLoggedIn) {
      writeActivity(Date.now());
      lastPing = Date.now();
    }
    if (!session) {
      hideModal();
    }
    wasLoggedIn = !!session;
  });
  ACTIVITY_EVENTS.forEach(type => window.addEventListener(type, () => markActivity(false), { passive: true, capture: true }));
  document.addEventListener("timeupdate", e => {
    if (e.target && !e.target.paused) {
      markActivity(false);
    }
  }, true);
  document.addEventListener("jip:activity", () => markActivity(false));
  document.addEventListener("visibilitychange", () => {
    if (document.visibilityState === "visible") {
      tick();
    }
  });
  window.addEventListener("focus", tick);
  if (channel) {
    channel.addEventListener("message", e => {
      if (e.data && e.data.type === "logout" && e.data.reason) {
        sessionStorage.setItem(REASON_KEY, e.data.reason);
      } else if (e.data && e.data.type === "activity") {
        tick();
      }
    });
  }
  api.authConfig().then(config => {
    if (config && config.idleTimeoutSeconds > WARN_MS / 1000) {
      timeoutMs = config.idleTimeoutSeconds * 1000;
    }
  }).catch(() => null);
  setInterval(tick, 1000);
}
