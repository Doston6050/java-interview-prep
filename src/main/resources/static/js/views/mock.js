import { api } from "../api.js";
import { h, skeleton, scorePill, stagger, busy, toast, inline, formatDate, countUp, progressBar, fill } from "../ui.js";
import { go, refreshBadges } from "../app.js";
import { attemptResult, bindCtrlEnter, reveal } from "./question.js";
import { micButton } from "../voice.js";

export async function mockListView(ctx) {
  ctx.el.appendChild(skeleton(5));
  const [modules, interviews] = await Promise.all([api.get("/api/modules"), api.get("/api/mock-interviews")]);
  if (!ctx.alive()) {
    return;
  }
  const select = h("select", { id: "mock-module", name: "moduleId" },
    h("option", { value: "" }, "Barcha modullar"),
    modules.map(m => h("option", { value: String(m.id) }, m.orderNo + ". " + m.title)));
  const count = h("input", { id: "mock-count", name: "count", type: "number", min: 3, max: 20, value: 5 });
  const submit = h("button", { class: "btn", type: "submit" }, "Intervyuni boshlash");
  const form = h("form", { class: "form" },
    h("div", { class: "field" }, h("label", { for: "mock-module" }, "Modul"), select),
    h("div", { class: "field" }, h("label", { for: "mock-count" }, "Savollar soni (3–20)"), count),
    h("div", null, submit));
  form.addEventListener("submit", async e => {
    e.preventDefault();
    const n = Number(count.value);
    if (!(n >= 3 && n <= 20)) {
      toast("Savollar soni 3 dan 20 gacha bo'lishi kerak", "error");
      return;
    }
    busy(submit, true, "Tayyorlanmoqda...");
    try {
      const interview = await api.post("/api/mock-interviews", { moduleId: select.value ? Number(select.value) : null, count: n });
      go("/mock/" + interview.id);
    } catch (err) {
      toast(err.message, "error");
      busy(submit, false);
    }
  });
  const list = interviews.length
    ? stagger(h("ul", { class: "list" }, interviews.map(i => h("li", null, h("a", { href: "#/mock/" + i.id },
      h("span", { class: "grow" }, i.moduleTitle || "Barcha modullar",
        h("div", { class: "muted small" }, formatDate(i.startedAt) + " · " + i.questionCount + " savol")),
      i.status === "FINISHED" ? h("span", { class: "pill " + (i.totalScore >= 80 ? "good" : i.totalScore >= 50 ? "mid" : "bad") }, i.totalScore + "/100")
        : h("span", { class: "pill" }, "davom etmoqda"))))))
    : h("p", { class: "muted" }, "Hali mock intervyu o'tkazmagansiz.");
  fill(ctx.el,
    h("h1", null, "Mock intervyu"),
    h("p", { class: "muted" }, "Haqiqiy intervyudagidek: tasodifiy savollar, har biriga bir marta javob, oxirida umumiy natija."),
    h("section", { class: "card" }, form),
    h("section", { class: "card" }, h("h2", null, "Oldingi intervyular"), list));
}

export async function mockRunView(ctx) {
  const id = ctx.params[0];
  ctx.el.appendChild(skeleton(4));
  const interview = await api.get("/api/mock-interviews/" + id);
  if (!ctx.alive()) {
    return;
  }
  if (interview.status === "FINISHED") {
    renderSummary(ctx, interview);
  } else {
    renderQuestion(ctx, interview);
  }
}

function header(interview, answered) {
  const percent = Math.round((answered * 100) / interview.questionCount);
  return h("div", { class: "card" },
    h("div", { class: "row between" },
      h("h1", { style: { margin: 0 } }, "Mock intervyu"),
      h("span", { class: "pill" }, answered + " / " + interview.questionCount)),
    h("p", { class: "muted small" }, interview.moduleTitle || "Barcha modullar"),
    progressBar(percent, "Intervyu progressi"));
}

function renderQuestion(ctx, interview) {
  const pending = interview.questions.find(q => !q.answered);
  const answered = interview.questions.filter(q => q.answered).length;
  const finish = h("button", { class: "btn btn-ghost", type: "button" }, "Yakunlash");
  finish.addEventListener("click", async () => {
    if (pending && !confirm("Javob berilmagan savollar 0 ball bilan hisoblanadi. Yakunlaysizmi?")) {
      return;
    }
    busy(finish, true, "Hisoblanmoqda...");
    try {
      renderSummary(ctx, await api.post("/api/mock-interviews/" + interview.id + "/finish"));
    } catch (err) {
      toast(err.message, "error");
      busy(finish, false);
    }
  });
  if (!pending) {
    fill(ctx.el, header(interview, answered),
      h("div", { class: "card empty view-enter" }, h("h2", null, "Barcha savollarga javob berdingiz"), finish));
    return;
  }
  const input = h("textarea", { maxlength: 6000, placeholder: "Javobingiz. Ctrl+Enter — yuborish.", "aria-label": "Javobingiz" });
  const submit = h("button", { class: "btn", type: "submit" }, "Javob berish");
  const form = h("form", { class: "form" }, input, h("div", { class: "row" }, submit, micButton(input), h("span", { class: "spacer" }), finish));
  const result = h("div");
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
      const attempt = await api.post("/api/mock-interviews/" + interview.id + "/questions/" + pending.orderNo + "/answer", { answer });
      pending.answered = true;
      pending.score = attempt.score;
      refreshBadges();
      const more = interview.questions.some(q => !q.answered);
      const nextBtn = h("button", { class: "btn", type: "button" }, more ? "Keyingi savol ›" : "Natijani ko'rish");
      nextBtn.addEventListener("click", () => (more ? renderQuestion(ctx, interview) : finish.click()));
      form.remove();
      const view = attemptResult(attempt, { noFollowUp: true, collapsed: true });
      fill(result, view, h("div", { class: "row" }, nextBtn));
      reveal(view);
    } catch (err) {
      toast(err.message, "error");
      busy(submit, false);
    }
  });
  fill(ctx.el,
    header(interview, answered),
    h("div", { class: "card view-enter" },
      h("p", { class: "muted small" }, "Savol " + pending.orderNo),
      h("h2", { class: "question-text", html: inline(pending.text) }),
      form),
    result);
  input.focus();
}

function renderSummary(ctx, interview) {
  const total = h("span", null, "0");
  countUp(total, interview.totalScore || 0, 1200);
  const verdict = interview.totalScore >= 80 ? "Ajoyib! Siz intervyuga tayyorsiz."
    : interview.totalScore >= 50 ? "Yaxshi natija. Kamchiliklarni takrorlab chiqing."
      : "Hali mashq qilish kerak. Darslarni qayta ko'rib chiqing.";
  const list = h("ul", { class: "list" }, interview.questions.map(q => h("li", null, h("a", { href: "#/questions/" + q.questionId },
    h("span", { class: "pill" }, String(q.orderNo)),
    h("span", { class: "grow", html: inline(q.text) }),
    q.answered ? scorePill(q.score) : h("span", { class: "pill bad" }, "javobsiz")))));
  fill(ctx.el,
    h("div", { class: "card view-enter", style: { textAlign: "center" } },
      h("p", { class: "muted" }, (interview.moduleTitle || "Barcha modullar") + " · " + formatDate(interview.finishedAt)),
      h("div", { style: { fontSize: "3.2rem", fontWeight: "800" } }, total, h("small", { class: "muted", style: { fontSize: "1.2rem" } }, "/100")),
      progressBar(interview.totalScore || 0, "Umumiy ball"),
      h("p", { class: "verdict", style: { marginTop: "12px" } }, verdict)),
    h("section", { class: "card" }, h("h2", null, "Savollar"), stagger(list)),
    h("div", { class: "row" },
      h("a", { class: "btn", href: "#/mock" }, "Yangi intervyu"),
      h("a", { class: "btn btn-ghost", href: "#/review" }, "Takrorlash")));
}
