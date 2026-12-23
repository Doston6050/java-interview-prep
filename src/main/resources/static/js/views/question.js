import { api } from "../api.js";
import { h, skeleton, scoreRing, scorePill, richEl, inline, busy, toast, formatDate, reducedMotion, fill } from "../ui.js";
import { codeBlock } from "../blocks.js";
import { refreshBadges } from "../app.js";
import { tutorPanel } from "./learn.js";
import { micButton, speakButton } from "../voice.js";

function listSection(cls, title, items) {
  if (!items || !items.length) {
    return null;
  }
  return h("section", { class: cls }, h("h3", null, title), h("ul", null, items.map(i => h("li", { html: inline(i) }))));
}

function spokenAttempt(a) {
  const part = (title, items) => (items && items.length ? title + ": " + items.join(". ") + "." : "");
  return [a.score != null ? "10 dan " + a.score + " ball." : "", a.verdict, part("To'g'ri aytilgan", a.correct), part("Yetishmayapti", a.missing), part("Xato", a.wrong), a.fullAnswer ? "To'liq javob. " + a.fullAnswer : ""].filter(Boolean).join("\n");
}

export function providerLabel(name) {
  const labels = { claude: "Claude", gemini: "Gemini", groq: "Groq", openrouter: "OpenRouter", ollama: "Ollama" };
  return labels[name] || name;
}

export function attemptResult(attempt, options) {
  const opts = options || {};
  const box = h("div", { class: "card view-enter", tabindex: "-1" },
    h("div", { class: "score-wrap" },
      scoreRing(attempt.score),
      h("div", { style: { flex: "1", minWidth: "220px" } },
        attempt.parentAttemptId ? h("p", { class: "muted small" }, "Qo'shimcha savolga javob") : null,
        h("p", { class: "verdict", html: inline(attempt.verdict) }),
        speakButton(() => spokenAttempt(attempt)),
        attempt.provider ? h("p", { class: "muted small evaluated-by", title: attempt.model || "" }, "Baholadi: " + providerLabel(attempt.provider)) : null)),
    h("div", { class: "feedback" },
      listSection("ok", "To'g'ri aytilgan", attempt.correct),
      listSection("miss", "Yetishmayapti", attempt.missing),
      listSection("bad", "Xato", attempt.wrong)),
    attempt.fullAnswer ? h("details", { open: opts.collapsed ? null : true },
      h("summary", { style: { cursor: "pointer", fontWeight: "700" } }, "To'liq javob"),
      h("div", { style: { marginTop: "8px" } }, richEl(attempt.fullAnswer))) : null,
    attempt.code ? h("div", { style: { marginTop: "12px" } }, codeBlock(attempt.code, "java", "Kod misoli")) : null);
  if (attempt.followUp && !opts.noFollowUp) {
    box.appendChild(followUpForm(attempt, box));
  }
  return box;
}

function followUpForm(attempt, container) {
  const input = h("textarea", { maxlength: 6000, placeholder: "Javobingizni yozing...", "aria-label": "Qo'shimcha savolga javob" });
  const submit = h("button", { class: "btn", type: "submit" }, "Javob berish");
  const form = h("form", { class: "form follow-up", style: { marginTop: "16px" } },
    h("h3", null, "Qo'shimcha savol"),
    h("p", { html: inline(attempt.followUp) }),
    input,
    h("div", { class: "row" }, submit, micButton(input)));
  bindCtrlEnter(input, form);
  form.addEventListener("submit", async e => {
    e.preventDefault();
    const answer = input.value.trim();
    if (!answer) {
      return;
    }
    busy(submit, true, "AI baholamoqda...");
    try {
      const result = await api.post("/api/attempts/" + attempt.id + "/follow-up", { answer });
      const view = attemptResult(result);
      form.replaceWith(h("div", { style: { marginTop: "16px" } }, view));
      reveal(view);
      refreshBadges();
    } catch (err) {
      toast(err.message, "error");
      busy(submit, false);
    }
  });
  return form;
}

export function bindCtrlEnter(input, form) {
  input.addEventListener("keydown", e => {
    if (e.key === "Enter" && (e.ctrlKey || e.metaKey)) {
      form.requestSubmit();
    }
  });
}

export function reveal(el) {
  el.scrollIntoView({ behavior: reducedMotion() ? "auto" : "smooth", block: "start" });
  el.focus({ preventScroll: true });
}

export async function randomQuestionView(ctx) {
  ctx.el.appendChild(skeleton(3));
  const moduleId = ctx.query.get("moduleId");
  const q = await api.get("/api/questions/random" + (moduleId ? "?moduleId=" + encodeURIComponent(moduleId) : ""));
  if (ctx.alive()) {
    location.replace("#/questions/" + q.id + (moduleId ? "?random=" + encodeURIComponent(moduleId) : "?random=all"));
  }
}

export async function questionView(ctx) {
  const id = Number(ctx.params[0]);
  ctx.el.appendChild(skeleton(4));
  const q = await api.get("/api/questions/" + id);
  const [lesson, history] = await Promise.all([api.get("/api/lessons/" + q.lessonId), api.get("/api/questions/" + id + "/attempts")]);
  if (!ctx.alive()) {
    return;
  }
  const index = lesson.questions.findIndex(x => x.id === id);
  const nextQuestion = index >= 0 ? lesson.questions[index + 1] : null;
  const random = ctx.query.get("random");
  const result = h("div");
  const input = h("textarea", { maxlength: 6000, placeholder: "Javobingizni o'z so'zlaringiz bilan yozing. Ctrl+Enter — yuborish.", "aria-label": "Javobingiz" });
  const submit = h("button", { class: "btn", type: "submit" }, "Javobni tekshirish");
  const counter = h("span", { class: "muted small" }, "0/6000");
  const form = h("form", { class: "form" }, input, h("div", { class: "row" }, submit, micButton(input), h("span", { class: "spacer" }), counter));
  input.addEventListener("input", () => { counter.textContent = input.value.length + "/6000"; });
  bindCtrlEnter(input, form);
  form.addEventListener("submit", async e => {
    e.preventDefault();
    const answer = input.value.trim();
    if (!answer) {
      toast("Avval javob yozing", "error");
      return;
    }
    busy(submit, true, "AI baholamoqda...");
    try {
      const attempt = await api.post("/api/questions/" + id + "/answer", { answer });
      const view = attemptResult(attempt);
      fill(result, view);
      reveal(view);
      refreshBadges();
    } catch (err) {
      toast(err.message, "error");
    } finally {
      busy(submit, false);
    }
  });

  const nextLink = random
    ? h("a", { class: "btn btn-ghost", href: "#/questions/random" + (random !== "all" ? "?moduleId=" + encodeURIComponent(random) : "") }, "Yana tasodifiy savol ›")
    : nextQuestion ? h("a", { class: "btn btn-ghost", href: "#/questions/" + nextQuestion.id }, "Keyingi savol ›")
      : lesson.nextLessonId ? h("a", { class: "btn btn-ghost", href: "#/lessons/" + lesson.nextLessonId }, "Keyingi dars ›") : null;

  fill(ctx.el,
    h("nav", { class: "breadcrumbs", "aria-label": "Yo'l" },
      h("a", { href: "#/" }, "Modullar"), "›", h("a", { href: "#/modules/" + q.moduleId }, q.moduleTitle), "›",
      h("a", { href: "#/lessons/" + q.lessonId }, q.lessonTitle)),
    h("div", { class: "card" },
      h("p", { class: "muted small" }, "Savol " + q.orderNo + (lesson.questions.length ? " / " + lesson.questions.length : "")),
      h("h1", { class: "question-text", html: inline(q.text) }),
      form),
    result,
    tutorPanel(q.lessonId, q.id),
    history.length ? historyBlock(history) : null,
    h("div", { class: "row between" },
      h("a", { class: "btn btn-ghost", href: "#/lessons/" + q.lessonId }, "‹ Darsga qaytish"),
      nextLink));
  input.focus();
}

function historyBlock(history) {
  const list = h("div");
  const details = h("details", { class: "card" },
    h("summary", { style: { cursor: "pointer", fontWeight: "700" } }, "Oldingi urinishlar (" + history.length + ")"),
    list);
  details.addEventListener("toggle", () => {
    if (!details.open || list.childElementCount) {
      return;
    }
    history.forEach(a => {
      list.appendChild(h("details", { style: { marginTop: "12px" } },
        h("summary", { style: { cursor: "pointer" } }, scorePill(a.score), " ", formatDate(a.createdAt),
          a.parentAttemptId ? " · qo'shimcha savol" : ""),
        h("div", { style: { marginTop: "8px" } },
          h("p", { class: "muted small" }, "Savol: ", h("span", { html: inline(a.askedQuestion) })),
          h("p", { class: "muted small", style: { whiteSpace: "pre-wrap" } }, "Javobingiz: " + a.answer),
          attemptResult(a, { noFollowUp: true, collapsed: true }))));
    });
  });
  return details;
}
