import { api } from "../api.js";
import { h, skeleton, scorePill, stagger, countUp, progressBar, inline, relativeDue, fill } from "../ui.js";

export async function reviewView(ctx) {
  ctx.el.appendChild(skeleton(5));
  const due = await api.get("/api/review/due");
  if (!ctx.alive()) {
    return;
  }
  const intro = h("p", { class: "muted" }, "Takrorlash jadvali javob ballaringizga qarab tuziladi: past ball olgan savol tezroq qaytadi, yaxshi javob berganingiz kamroq takrorlanadi.");
  if (!due.length) {
    fill(ctx.el, h("h1", null, "Takrorlash"), intro,
      h("div", { class: "card empty" },
        h("h2", null, "Hozircha takrorlash kerak emas"),
        h("p", null, "Yangi savollarga javob bering — ular kerakli vaqtda shu yerga qaytadi."),
        h("a", { class: "btn", href: "#/questions/random" }, "Tasodifiy savol")));
    return;
  }
  const list = h("ul", { class: "list" }, due.map(item => h("li", null, h("a", { href: "#/questions/" + item.questionId },
    h("span", { class: "grow" },
      h("span", { html: inline(item.text) }),
      h("div", { class: "muted small" }, item.moduleTitle + " › " + item.lessonTitle + " · " + (item.attempts ? item.attempts + " urinish · " : "") + relativeDue(item.dueAt))),
    item.attempts ? scorePill(item.lastScore) : h("span", { class: "pill" }, "flashcard")))));
  fill(ctx.el,
    h("div", { class: "row between" }, h("h1", null, "Takrorlash (" + due.length + ")"),
      h("a", { class: "btn", href: "#/questions/" + due[0].questionId }, "Boshlash")),
    intro,
    h("div", { class: "card" }, stagger(list)));
}

function stat(value, label, decimals) {
  const n = h("div", { class: "n" }, "0");
  countUp(n, value, 900, decimals);
  return h("div", { class: "stat" }, n, h("div", { class: "l" }, label));
}

export async function statsView(ctx) {
  ctx.el.appendChild(skeleton(6));
  const [stats, modules] = await Promise.all([api.get("/api/stats/me"), api.get("/api/progress/modules")]);
  if (!ctx.alive()) {
    return;
  }
  const max = Math.max(1, ...stats.activity.map(d => d.attempts));
  const bars = h("div", { class: "bars", role: "img", "aria-label": "Oxirgi 14 kundagi javoblar soni" },
    stats.activity.map((d, i) => {
      const date = new Date(d.date + "T00:00:00");
      return h("div", { class: "bar-col", title: d.date + ": " + d.attempts + " ta javob" + (d.attempts ? ", o'rtacha " + d.averageScore.toFixed(1) : "") },
        h("span", { class: "lbl" }, d.attempts ? String(d.attempts) : ""),
        h("div", { class: "bar" + (d.attempts ? "" : " empty"), style: { height: Math.max(2, (d.attempts / max) * 100) + "%", "--i": String(i) } }),
        h("span", { class: "lbl" }, String(date.getDate())));
    }));
  const percent = stats.totalQuestions ? Math.round((stats.answeredQuestions * 100) / stats.totalQuestions) : 0;
  const table = h("ul", { class: "list" }, modules.map(m => h("li", null, h("a", { href: "#/modules/" + m.id },
    h("span", { class: "grow" }, m.orderNo + ". " + m.title,
      h("div", { class: "muted small" }, m.answeredQuestions + "/" + m.totalQuestions + " savol · o'rtacha eng yaxshi ball " + m.averageBestScore.toFixed(1)),
      progressBar(m.percent, m.title)),
    h("span", { class: "pill" }, m.percent + "%")))));
  fill(ctx.el,
    ctx.embedded ? null : h("h1", null, "Statistika"),
    h("div", { class: "stats" },
      stat(stats.totalAttempts, "jami javob"),
      stat(stats.attemptsToday, "bugun"),
      stat(stats.averageScore, "o'rtacha ball", 1),
      stat(stats.streakDays, "kun ketma-ket"),
      stat(stats.masteredQuestions, "o'zlashtirilgan"),
      stat(stats.dueReviews, "takrorlash kutmoqda"),
      stat(stats.quizzesTaken, "mini-test yechilgan"),
      stat(stats.quizzesPerfect, "mini-test 5/5")),
    h("section", { class: "card" },
      h("h2", null, "Umumiy progress"),
      h("p", { class: "muted" }, stats.answeredQuestions + " / " + stats.totalQuestions + " savolga javob berilgan (" + percent + "%)"),
      progressBar(percent, "Umumiy progress")),
    h("section", { class: "card" }, h("h2", null, "Oxirgi 14 kun"), bars),
    h("section", { class: "card" }, h("h2", null, "Modullar bo'yicha"), stagger(table)));
}
