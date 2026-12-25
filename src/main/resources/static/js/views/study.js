import { api } from "../api.js";
import { h, skeleton, scorePill, stagger, progressBar, inline, richEl, fill, toast } from "../ui.js";
import { refreshBadges } from "../app.js";
import { speakButton, plainText, stopSpeaking } from "../voice.js";

export async function top100View(ctx) {
  ctx.el.appendChild(skeleton(8));
  const items = await api.get("/api/top100");
  if (!ctx.alive()) {
    return;
  }
  const topics = [...new Set(items.map(i => i.topic))];
  let topic = ctx.query.get("topic") || "";
  if (!topics.includes(topic)) {
    topic = "";
  }
  let status = "";
  const summary = h("div");
  const list = h("ol", { class: "top-list" });
  const chips = h("div", { class: "chips", role: "group", "aria-label": "Mavzu bo'yicha filtr" });
  const statusSelect = h("select", { "aria-label": "Holat bo'yicha filtr", style: { width: "auto" } },
    h("option", { value: "" }, "Hammasi"),
    h("option", { value: "new" }, "Javob berilmagan"),
    h("option", { value: "weak" }, "O'zlashtirilmagan (8 dan past)"),
    h("option", { value: "mastered" }, "O'zlashtirilgan (8+)"));

  const matches = item => {
    if (topic && item.topic !== topic) {
      return false;
    }
    if (status === "new") {
      return !item.attempts;
    }
    if (status === "weak") {
      return item.attempts > 0 && item.bestScore < 8;
    }
    if (status === "mastered") {
      return item.attempts > 0 && item.bestScore >= 8;
    }
    return true;
  };

  const draw = () => {
    const scope = items.filter(i => !topic || i.topic === topic);
    const answered = scope.filter(i => i.attempts > 0).length;
    const mastered = scope.filter(i => i.attempts > 0 && i.bestScore >= 8).length;
    const percent = scope.length ? Math.round((mastered * 100) / scope.length) : 0;
    fill(summary,
      h("p", { class: "muted" }, (topic || "Barcha mavzular") + ": " + answered + "/" + scope.length + " javob berilgan, " + mastered + " ta o'zlashtirilgan (" + percent + "%)"),
      progressBar(percent, "Top 100 o'zlashtirish"));
    fill(chips, [""].concat(topics).map(t => h("button", {
      type: "button",
      class: "chip" + (t === topic ? " active" : ""),
      "aria-pressed": t === topic ? "true" : "false",
      onclick: () => {
        topic = t;
        draw();
      }
    }, t || "Hammasi", h("span", { class: "chip-n" }, String(t ? items.filter(i => i.topic === t).length : items.length)))));
    const shown = items.filter(matches);
    fill(list, shown.length ? shown.map(item => h("li", null,
      h("div", { class: "item" },
        h("span", { class: "rank" }, String(item.rank)),
        h("span", { class: "grow" },
          h("a", { class: "q-link", href: "#/questions/" + item.questionId, html: inline(item.text) }),
          h("div", { class: "muted small" }, item.topic + " · ",
            h("a", { href: "#/lessons/" + item.lessonId }, item.moduleTitle + " › " + item.lessonTitle))),
        item.attempts ? scorePill(item.bestScore) : h("span", { class: "pill" }, "yangi")))) :
      [h("li", null, h("div", { class: "item muted" }, "Bu filtrga mos savol yo'q."))]);
    stagger(list);
  };
  statusSelect.addEventListener("change", () => {
    status = statusSelect.value;
    draw();
  });
  draw();
  fill(ctx.el,
    h("div", { class: "row between" },
      h("h1", null, "Top 100 savol"),
      h("a", { class: "btn", href: "#/flashcards?deck=top100" }, "Flashcard bilan o'rganish")),
    h("p", { class: "muted" }, "Java backend intervyularida eng ko'p so'raladigan 100 savol. Savolni bosing — javob bering va AI baholaydi; dars havolasi to'liq tushuntirishga olib boradi."),
    h("section", { class: "card" }, summary, h("div", { class: "row", style: { marginTop: "12px" } }, chips), h("div", { class: "row" }, statusSelect)),
    h("section", { class: "card" }, list));
}

const RATINGS = [
  { key: "1", rating: "AGAIN", label: "Bilmadim", cls: "rate-again" },
  { key: "2", rating: "HARD", label: "Qiyin", cls: "rate-hard" },
  { key: "3", rating: "GOOD", label: "Bildim", cls: "rate-good" }
];

function deckTitle(deck, cards) {
  if (deck === "top100") {
    return "Top 100";
  }
  if (deck === "due") {
    return "Bugun takrorlash";
  }
  if (!cards.length) {
    return "Flashcard";
  }
  return deck === "module" ? cards[0].moduleTitle : cards[0].lessonTitle;
}

async function deckChooser(ctx) {
  ctx.el.appendChild(skeleton(4));
  const [modules, due] = await Promise.all([api.get("/api/modules"), api.get("/api/review/due?limit=50")]);
  if (!ctx.alive()) {
    return;
  }
  const select = h("select", { "aria-label": "Modul" }, modules.map(m => h("option", { value: m.id }, m.orderNo + ". " + m.title)));
  fill(ctx.el,
    h("h1", null, "Flashcard"),
    h("p", { class: "muted" }, "Savolni o'qing, javobni eslashga urinib ko'ring, keyin kartani aylantiring. Bahongiz takrorlash jadvaliga yoziladi: bilmagan kartangiz ertaga, bilganingiz kechroq qaytadi."),
    h("div", { class: "deck-grid" },
      h("a", { class: "tile", href: "#/flashcards?deck=top100" }, h("div", { class: "num" }, "100 KARTA"), h("h3", null, "Top 100 savol"), h("p", { class: "muted small" }, "Intervyuda eng ko'p so'raladiganlar")),
      h("a", { class: "tile", href: "#/flashcards?deck=due" }, h("div", { class: "num" }, due.length + " KARTA"), h("h3", null, "Bugun takrorlash"), h("p", { class: "muted small" }, "Vaqti kelgan takrorlashlar")),
      h("div", { class: "tile" }, h("div", { class: "num" }, "MODUL"), h("h3", null, "Modul bo'yicha"), select,
        h("button", { class: "btn btn-sm", type: "button", style: { marginTop: "10px" }, onclick: () => { location.hash = "#/flashcards?deck=module&id=" + select.value; } }, "Boshlash"))),
    h("p", { class: "muted small" }, "Dars sahifasidagi \"Flashcard\" tugmasi faqat shu dars kartalarini ochadi."));
}

export async function flashcardView(ctx) {
  const deck = ctx.query.get("deck");
  if (!deck) {
    await deckChooser(ctx);
    return;
  }
  const id = ctx.query.get("id");
  ctx.el.appendChild(skeleton(5));
  const all = await api.get("/api/flashcards?deck=" + encodeURIComponent(deck) + (id ? "&id=" + encodeURIComponent(id) : ""));
  if (!ctx.alive()) {
    return;
  }
  const title = deckTitle(deck, all);
  if (!all.length) {
    fill(ctx.el, h("h1", null, "Flashcard: " + title),
      h("div", { class: "card empty" },
        h("h2", null, deck === "due" ? "Bugun takrorlash kerak emas" : "Bu to'plamda karta yo'q"),
        h("a", { class: "btn", href: "#/flashcards" }, "Boshqa to'plam")));
    return;
  }
  let queue = all.slice();
  let index = 0;
  let flipped = false;
  let busy = false;
  const tally = { AGAIN: [], HARD: [], GOOD: [] };
  const stage = h("div", { class: "fc-stage" });
  const counter = h("span", { class: "muted" });
  const bar = h("div", { class: "fc-bar" }, h("span"));
  const shuffle = h("button", { class: "btn btn-ghost btn-sm", type: "button" }, "🔀 Aralashtirish");
  shuffle.addEventListener("click", () => {
    const rest = queue.slice(index);
    for (let i = rest.length - 1; i > 0; i--) {
      const j = Math.floor(Math.random() * (i + 1));
      [rest[i], rest[j]] = [rest[j], rest[i]];
    }
    queue = queue.slice(0, index).concat(rest);
    show();
  });

  const flip = () => {
    if (index >= queue.length) {
      return;
    }
    flipped = !flipped;
    stage.querySelector(".fc-card")?.classList.toggle("flipped", flipped);
    stage.querySelector(".fc-card")?.setAttribute("aria-pressed", String(flipped));
    stage.querySelector(".fc-rate")?.classList.toggle("ready", flipped);
    stage.querySelectorAll(".fc-rate button").forEach(b => { b.disabled = !flipped; });
  };

  const rate = async rating => {
    if (!flipped || busy || index >= queue.length) {
      return;
    }
    busy = true;
    const card = queue[index];
    try {
      const res = await api.post("/api/flashcards/" + card.questionId + "/rate", { rating });
      card.intervalDays = res.intervalDays;
      card.dueAt = res.dueAt;
      tally[rating].push(card);
      index++;
      stopSpeaking();
      show();
      refreshBadges();
    } catch (err) {
      toast(err.message, "error");
    } finally {
      busy = false;
    }
  };

  const finish = () => {
    const again = tally.AGAIN.concat(tally.HARD);
    fill(stage, h("div", { class: "card fc-done" },
      h("h2", null, "To'plam tugadi 🎉"),
      h("div", { class: "stats" },
        h("div", { class: "stat" }, h("div", { class: "n", style: { color: "var(--success)" } }, String(tally.GOOD.length)), h("div", { class: "l" }, "bildim")),
        h("div", { class: "stat" }, h("div", { class: "n", style: { color: "var(--warning)" } }, String(tally.HARD.length)), h("div", { class: "l" }, "qiyin")),
        h("div", { class: "stat" }, h("div", { class: "n", style: { color: "var(--danger)" } }, String(tally.AGAIN.length)), h("div", { class: "l" }, "bilmadim"))),
      h("p", { class: "muted" }, "Hammasi takrorlash jadvaliga yozildi. Bilmagan kartalaringiz ertaga \"Takrorlash\"da qaytadi."),
      h("div", { class: "row" },
        again.length ? h("button", { class: "btn", type: "button", onclick: () => {
          queue = again.slice();
          index = 0;
          tally.AGAIN = [];
          tally.HARD = [];
          tally.GOOD = [];
          show();
        } }, "Qiyinlarini yana ko'rish (" + again.length + ")") : null,
        h("a", { class: "btn btn-ghost", href: "#/flashcards" }, "Boshqa to'plam"))));
    counter.textContent = queue.length + " / " + queue.length;
    bar.firstChild.style.width = "100%";
  };

  const show = () => {
    flipped = false;
    if (index >= queue.length) {
      finish();
      return;
    }
    const card = queue[index];
    counter.textContent = (index + 1) + " / " + queue.length;
    bar.firstChild.style.width = Math.round((index * 100) / queue.length) + "%";
    const back = card.answer
      ? richEl(card.answer, "fc-answer")
      : h("div", { class: "fc-answer muted" }, "Bu savolning qisqa javobi darsda alohida ajratilmagan. Darsni ochib o'qing yoki savolga javob yozib AI'dan baho oling.");
    const front = h("div", { class: "fc-face fc-front" },
      h("div", { class: "fc-tag" }, "SAVOL"),
      h("div", { class: "fc-q", html: inline(card.question) }),
      h("div", { class: "fc-hint muted small" }, "Javobni eslang, keyin aylantiring (bo'sh joy tugmasi yoki bosish)"));
    const backFace = h("div", { class: "fc-face fc-back" },
      h("div", { class: "fc-tag" }, "QISQA JAVOB"),
      h("div", { class: "fc-q-small", html: inline(card.question) }),
      back);
    const el = h("div", {
      class: "fc-card",
      role: "button",
      tabindex: "0",
      "aria-pressed": "false",
      "aria-label": "Kartani aylantirish"
    }, h("div", { class: "fc-inner" }, front, backFace));
    el.addEventListener("click", e => {
      if (!e.target.closest("a, button")) {
        flip();
      }
    });
    let startX = null;
    let startY = null;
    el.addEventListener("touchstart", e => {
      startX = e.touches[0].clientX;
      startY = e.touches[0].clientY;
    }, { passive: true });
    el.addEventListener("touchend", e => {
      if (startX === null) {
        return;
      }
      const dx = e.changedTouches[0].clientX - startX;
      const dy = e.changedTouches[0].clientY - startY;
      startX = null;
      if (flipped && Math.abs(dx) > 70 && Math.abs(dx) > Math.abs(dy) * 1.5) {
        rate(dx > 0 ? "GOOD" : "AGAIN");
      }
    });
    const rateRow = h("div", { class: "fc-rate" }, RATINGS.map(r => h("button", {
      class: "btn " + r.cls,
      type: "button",
      disabled: true,
      onclick: () => rate(r.rating)
    }, h("kbd", null, r.key), " " + r.label)));
    const speak = speakButton(() => plainText(card.question) + (flipped && card.answer ? ".\n\n" + plainText(card.answer) : ""), { label: "🔊 O'qib berish" });
    fill(stage, el,
      h("div", { class: "row between fc-tools" },
        h("span", { class: "row" }, speak, h("button", { class: "btn btn-ghost btn-sm", type: "button", onclick: flip }, "↻ Aylantirish")),
        h("span", { class: "muted small" }, card.intervalDays ? "keyingi takrorlash: " + card.intervalDays + " kunda" : "",
          " ", h("a", { href: "#/lessons/" + card.lessonId }, card.lessonTitle))),
      rateRow,
      h("p", { class: "muted small fc-keys" }, "Klaviatura: bo'sh joy — aylantirish, 1/2/3 — baho. Telefonda: aylantirgach o'ngga surish — bildim, chapga — bilmadim."));
  };

  const onKey = e => {
    if (!ctx.alive()) {
      document.removeEventListener("keydown", onKey);
      return;
    }
    if (e.target.closest && e.target.closest("input, textarea, select")) {
      return;
    }
    if (e.key === " " || e.key === "Enter") {
      if (e.target.closest && e.target.closest("a, button:not(.fc-card)")) {
        return;
      }
      e.preventDefault();
      flip();
    } else {
      const r = RATINGS.find(x => x.key === e.key);
      if (r) {
        e.preventDefault();
        rate(r.rating);
      }
    }
  };
  document.addEventListener("keydown", onKey);

  fill(ctx.el,
    h("div", { class: "row between" },
      h("h1", null, "Flashcard: " + title),
      h("span", { class: "row" }, counter, shuffle, h("a", { class: "btn btn-ghost btn-sm", href: "#/flashcards" }, "To'plamlar"))),
    bar,
    stage);
  show();
}
