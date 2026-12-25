import { api, auth } from "../api.js";
import { h, skeleton, progressBar, scorePill, stagger, countUp, busy, toast, inline, reducedMotion, fill } from "../ui.js";
import { renderBlocks, TEXT_TYPES } from "../blocks.js";
import { refreshBadges } from "../app.js";
import { micButton, speakButton } from "../voice.js";
import { quizPanel } from "../quiz.js";
import { planCard } from "./plan.js";

function statTile(value, label, decimals) {
  const n = h("div", { class: "n" }, "0");
  countUp(n, value, 900, decimals);
  return h("div", { class: "stat" }, n, h("div", { class: "l" }, label));
}

export async function homeView(ctx) {
  ctx.el.appendChild(skeleton(5));
  const [stats, modules, plan] = await Promise.all([api.get("/api/stats/me"), api.get("/api/progress/modules"), api.get("/api/plan")]);
  if (!ctx.alive()) {
    return;
  }
  const user = auth.user || {};
  const actions = h("div", { class: "row" },
    h("a", { class: "btn", href: "#/review" }, stats.dueReviews ? "Takrorlash (" + stats.dueReviews + ")" : "Takrorlash"),
    h("a", { class: "btn btn-ghost", href: "#/top100" }, "Top 100"),
    h("a", { class: "btn btn-ghost", href: "#/flashcards" }, "Flashcard"),
    h("a", { class: "btn btn-ghost", href: "#/questions/random" }, "Tasodifiy savol"),
    h("a", { class: "btn btn-ghost", href: "#/mock" }, "Mock intervyu"));
  const grid = h("div", { class: "grid" }, modules.map(m => h("a", { class: "tile", href: "#/modules/" + m.id },
    h("div", { class: "num" }, "MODUL " + m.orderNo),
    h("h3", null, m.title),
    h("p", { class: "muted small" }, m.answeredQuestions + "/" + m.totalQuestions + " savol · " + m.masteredQuestions + " o'zlashtirilgan"),
    progressBar(m.percent, m.title + " progressi"))));
  fill(ctx.el,
    h("div", { class: "row between", style: { marginBottom: "12px" } },
      h("div", null, h("h1", null, "Salom, " + (user.fullName || "do'stim") + "!"),
        h("p", { class: "muted" }, stats.streakDays ? stats.streakDays + " kun ketma-ket o'qiyapsiz. Davom eting!" : "Bugun birinchi savoldan boshlang.")),
      actions),
    planCard(plan),
    h("div", { class: "stats" },
      statTile(stats.streakDays, "kun ketma-ket"),
      statTile(stats.answeredQuestions, "javob berilgan savol"),
      statTile(stats.masteredQuestions, "o'zlashtirilgan (8+)"),
      statTile(stats.averageScore, "o'rtacha ball", 1)),
    h("h2", null, "Modullar"),
    stagger(grid));
}

export async function moduleView(ctx) {
  const id = ctx.params[0];
  ctx.el.appendChild(skeleton(6));
  const [module, progress] = await Promise.all([api.get("/api/modules/" + id), api.get("/api/progress/modules/" + id + "/lessons")]);
  if (!ctx.alive()) {
    return;
  }
  const byId = new Map(progress.map(p => [p.id, p]));
  const list = h("ul", { class: "list" }, module.lessons.map(lesson => {
    const p = byId.get(lesson.id);
    return h("li", null, h("a", { href: "#/lessons/" + lesson.id },
      h("span", { class: "pill" }, String(lesson.orderNo)),
      h("span", { class: "grow" }, lesson.title, h("div", { class: "muted small" }, lesson.questionCount + " savol")),
      p && p.answeredQuestions ? h("span", { class: "pill " + (p.percent >= 80 ? "good" : p.percent >= 40 ? "mid" : "") }, p.percent + "%") : null));
  }));
  fill(ctx.el,
    h("nav", { class: "breadcrumbs", "aria-label": "Yo'l" }, h("a", { href: "#/" }, "Modullar"), "›", h("span", null, module.title)),
    h("div", { class: "row between" },
      h("h1", null, module.title),
      h("a", { class: "btn btn-ghost btn-sm", href: "#/questions/random?moduleId=" + module.id }, "Shu moduldan tasodifiy savol")),
    h("div", { class: "card" }, stagger(list)));
}

export async function lessonView(ctx) {
  const id = ctx.params[0];
  ctx.el.appendChild(skeleton(8));
  const [lesson, scores] = await Promise.all([api.get("/api/lessons/" + id), api.get("/api/progress/lessons/" + id + "/questions")]);
  if (!ctx.alive()) {
    return;
  }
  const best = new Map(scores.map(s => [s.questionId, s.bestScore]));
  const contentBox = h("div", null, skeleton(6));
  const questions = h("ol", { class: "list" }, lesson.questions.map(q => h("li", null, h("a", { href: "#/questions/" + q.id },
    h("span", { class: "grow", html: inline(q.text) }),
    scorePill(best.has(q.id) ? best.get(q.id) : null)))));
  fill(ctx.el,
    h("nav", { class: "breadcrumbs", "aria-label": "Yo'l" },
      h("a", { href: "#/" }, "Modullar"), "›", h("a", { href: "#/modules/" + lesson.moduleId }, lesson.moduleTitle), "›", h("span", null, lesson.title)),
    h("div", { class: "row between" },
      h("h1", null, lesson.orderNo + ". " + lesson.title),
      h("span", { class: "row" },
        h("a", { class: "btn btn-ghost btn-sm", href: "#/flashcards?deck=lesson&id=" + lesson.id }, "Flashcard"),
        auth.isAdmin ? h("a", { class: "btn btn-ghost btn-sm", href: "#/admin/lessons/" + lesson.id }, "Tahrirlash") : null)),
    audioPanel(lesson.id),
    h("article", { class: "card" }, contentBox),
    quizPanel(lesson.id),
    tutorPanel(lesson.id, null),
    h("section", { class: "card" }, h("h2", null, "Savollar (" + lesson.questions.length + ")"), stagger(questions)),
    h("div", { class: "row between" },
      lesson.prevLessonId ? h("a", { class: "btn btn-ghost", href: "#/lessons/" + lesson.prevLessonId }, "‹ Oldingi dars") : h("span"),
      lesson.nextLessonId ? h("a", { class: "btn", href: "#/lessons/" + lesson.nextLessonId }, "Keyingi dars ›") : null));
  try {
    const content = await api.get("/api/lessons/" + id + "/content");
    if (ctx.alive()) {
      const lessonText = () => content.blocks.filter(b => TEXT_TYPES.has(b.type)).map(b => (b.title ? b.title + ".\n" : "") + b.text).join("\n\n");
      fill(contentBox, h("div", { class: "row lesson-voice" }, speakButton(lessonText, { label: "🔊 Darsni o'qib berish", browserOnly: true, alwaysRate: true })), renderBlocks(content.blocks));
    }
  } catch (err) {
    if (!ctx.alive()) {
      return;
    }
    fill(contentBox, h("div", { class: "empty" },
      h("p", null, err.status === 404 ? "Tushuntirish tez orada qo'shiladi. Hozircha savollarga javob berishingiz mumkin." : err.message),
      auth.isAdmin ? h("a", { class: "btn btn-sm", href: "#/admin/lessons/" + id }, "Tushuntirish yaratish") : null));
  }
}

export function audioPanel(lessonId) {
  const box = h("section", { class: "card audio-card", hidden: true, "aria-label": "Ovozli tushuntirish" });
  let objectUrl = null;
  (async () => {
    let status;
    try {
      status = await api.get("/api/lessons/" + lessonId + "/audio/status");
    } catch {
      return;
    }
    if (!status.ready && !status.canGenerate) {
      return;
    }
    const select = h("select", { "aria-label": "Ovoz", style: { width: "auto" } },
      status.voices.map(v => h("option", { value: v, selected: v === status.voice }, v)));
    const player = h("audio", { controls: true, preload: "none", hidden: true });
    const button = h("button", { class: "btn btn-sm", type: "button" }, "▶ Tinglash");
    button.addEventListener("click", async () => {
      busy(button, true, status.ready ? "Yuklanmoqda..." : "Audio tayyorlanmoqda...");
      try {
        const blob = await api.blob("/api/lessons/" + lessonId + "/audio?voice=" + encodeURIComponent(select.value));
        if (objectUrl) {
          URL.revokeObjectURL(objectUrl);
        }
        objectUrl = URL.createObjectURL(blob);
        player.src = objectUrl;
        player.hidden = false;
        await player.play().catch(() => null);
      } catch (err) {
        toast(err.status === 404 ? "Avval dars tushuntirishi tayyorlanishi kerak" : err.message, "error");
      } finally {
        busy(button, false);
      }
    });
    select.addEventListener("change", () => {
      player.pause();
      player.hidden = true;
    });
    fill(box, h("strong", null, "Ovozli tushuntirish"), select, button, player);
    box.hidden = false;
  })();
  return box;
}

export function tutorPanel(lessonId, questionId) {
  const chat = h("div", { class: "chat", "aria-live": "polite" });
  const input = h("textarea", { rows: 2, maxlength: 3000, placeholder: "Nimani tushunmadingiz? Masalan: equals va == farqini oddiyroq tushuntiring", style: { minHeight: "70px" }, "aria-label": "Savolingiz" });
  const send = h("button", { class: "btn", type: "submit" }, "Yuborish");
  const clear = h("button", { class: "btn btn-ghost btn-sm", type: "button" }, "Tozalash");
  const form = h("form", { class: "form", style: { marginTop: "12px" } }, input, h("div", { class: "row" }, send, micButton(input), h("span", { class: "spacer" }), clear));
  const details = h("details", { class: "card" },
    h("summary", { style: { cursor: "pointer", fontWeight: "700" } }, "Tushunmadim — AI ustozdan so'rang"),
    h("div", { style: { marginTop: "12px" } }, chat, form));
  let loaded = false;

  const bubble = m => {
    const mine = String(m.role).toLowerCase() === "user";
    return h("div", { class: "msg " + (mine ? "user" : "assistant") }, m.content, mine ? null : h("div", { class: "msg-tools" }, speakButton(() => m.content)));
  };

  const scroll = () => chat.scrollTo({ top: chat.scrollHeight, behavior: reducedMotion() ? "auto" : "smooth" });

  details.addEventListener("toggle", async () => {
    if (!details.open || loaded) {
      return;
    }
    loaded = true;
    try {
      const history = await api.get("/api/lessons/" + lessonId + "/tutor");
      fill(chat, ...history.map(bubble));
      if (!history.length) {
        chat.appendChild(h("div", { class: "msg assistant" }, "Salom! Shu dars bo'yicha tushunmagan joyingizni yozing, sodda qilib tushuntirib beraman."));
      }
      scroll();
    } catch (err) {
      toast(err.message, "error");
    }
    input.focus();
  });

  input.addEventListener("keydown", e => {
    if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) {
      form.requestSubmit();
    }
  });

  form.addEventListener("submit", async e => {
    e.preventDefault();
    const message = input.value.trim();
    if (!message) {
      return;
    }
    chat.appendChild(h("div", { class: "msg user" }, message));
    const typing = h("div", { class: "msg assistant" }, h("span", { class: "typing", "aria-label": "Javob yozilmoqda" }, h("i"), h("i"), h("i")));
    chat.appendChild(typing);
    scroll();
    input.value = "";
    busy(send, true, "Yuborilmoqda...");
    try {
      const messages = await api.post("/api/lessons/" + lessonId + "/tutor", { message, questionId });
      typing.replaceWith(bubble(messages[messages.length - 1]));
      refreshBadges();
    } catch (err) {
      typing.remove();
      input.value = message;
      toast(err.message, "error");
    } finally {
      busy(send, false);
      scroll();
    }
  });

  clear.addEventListener("click", async () => {
    try {
      await api.del("/api/lessons/" + lessonId + "/tutor");
      fill(chat);
      toast("Chat tozalandi");
    } catch (err) {
      toast(err.message, "error");
    }
  });

  return details;
}
