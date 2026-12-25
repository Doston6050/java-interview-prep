import { api } from "./api.js";
import { h, fill, inline, richEl, toast, reducedMotion, busy } from "./ui.js";
import { codeBlock } from "./blocks.js";

const LETTERS = ["A", "B", "C", "D", "E"];

function confetti(host) {
  if (reducedMotion()) {
    return;
  }
  const colors = ["var(--primary)", "var(--accent)", "var(--success)", "var(--warning)"];
  const layer = h("div", { class: "confetti", "aria-hidden": "true" });
  for (let i = 0; i < 48; i++) {
    layer.appendChild(h("i", {
      style: {
        left: Math.random() * 100 + "%",
        background: colors[i % colors.length],
        "--dx": (Math.random() * 160 - 80) + "px",
        "--rot": (Math.random() * 720 - 360) + "deg",
        "--delay": (Math.random() * 0.35) + "s",
        "--dur": (1.4 + Math.random() * 0.9) + "s"
      }
    }));
  }
  host.appendChild(layer);
  setTimeout(() => layer.remove(), 2800);
}

export function quizPanel(lessonId, onFinish) {
  const box = h("section", { class: "card quiz-card", hidden: true, "aria-label": "Mini-test" });
  let quiz = null;

  const start = () => {
    const answers = [];
    let index = 0;
    const body = h("div", { class: "quiz-body", "aria-live": "polite" });
    const progress = h("div", { class: "quiz-steps" });

    const drawSteps = () => fill(progress, quiz.items.map((_, i) => h("span", {
      class: "quiz-step" + (i < answers.length ? (answers[i] === quiz.items[i].answer ? " ok" : " bad") : i === index ? " now" : "")
    })));

    const finish = async (button) => {
      busy(button, true, "Tekshirilmoqda...");
      try {
        const result = await api.post("/api/lessons/" + lessonId + "/quiz", { answers });
        quiz.bestScore = result.bestScore;
        quiz.attempts = result.attempts;
        const perfect = result.score === result.total;
        fill(body,
          h("div", { class: "quiz-result " + (perfect ? "perfect" : result.score >= 3 ? "good" : "low") },
            h("div", { class: "quiz-score" }, result.score + " / " + result.total),
            h("p", null, perfect ? "Ajoyib! Hammasi to'g'ri." : result.score >= 3 ? "Yaxshi! Xato qilgan savollaringizni yana bir ko'rib chiqing." : "Darsni yana bir o'qib, qayta urinib ko'ring."),
            h("p", { class: "muted small" }, "Eng yaxshi natija: " + result.bestScore + "/" + result.total + " · urinishlar: " + result.attempts)),
          h("ol", { class: "quiz-review" }, result.items.map(c => h("li", { class: c.ok ? "ok" : "bad" },
            h("span", { html: inline(quiz.items[c.index].question) }),
            c.ok ? null : h("div", { class: "small" }, "Sizning javobingiz: " + quiz.items[c.index].options[c.chosen] + " · To'g'ri: " + quiz.items[c.index].options[c.correct])))),
          h("div", { class: "row" }, h("button", { class: "btn btn-ghost", type: "button", onclick: start }, "Qayta yechish")));
        if (perfect) {
          confetti(box);
        }
        if (onFinish) {
          onFinish(result);
        }
      } catch (err) {
        toast(err.message, "error");
        busy(button, false);
      }
    };

    const showItem = () => {
      drawSteps();
      const item = quiz.items[index];
      const feedback = h("div", { class: "quiz-feedback" });
      const next = h("button", { class: "btn", type: "button", hidden: true }, index + 1 < quiz.items.length ? "Keyingi savol" : "Natijani ko'rish");
      const options = h("div", { class: "quiz-options", role: "radiogroup", "aria-label": "Variantlar" }, item.options.map((opt, i) => h("button", {
        class: "quiz-option",
        type: "button",
        role: "radio",
        "aria-checked": "false",
        onclick: () => {
          if (answers.length > index) {
            return;
          }
          answers.push(i);
          const right = i === item.answer;
          options.querySelectorAll(".quiz-option").forEach((b, j) => {
            b.disabled = true;
            b.setAttribute("aria-checked", String(j === i));
            if (j === item.answer) {
              b.classList.add("correct");
            } else if (j === i) {
              b.classList.add("wrong");
            }
          });
          fill(feedback, h("div", { class: "quiz-verdict " + (right ? "ok" : "bad") }, right ? "✓ To'g'ri" : "✗ Noto'g'ri"), richEl(item.explanation, "quiz-explain"));
          drawSteps();
          next.hidden = false;
          next.focus();
        }
      }, h("span", { class: "quiz-letter" }, LETTERS[i]), h("span", { class: "quiz-opt-text" }, opt))));
      next.addEventListener("click", () => {
        if (index + 1 < quiz.items.length) {
          index++;
          showItem();
        } else {
          finish(next);
        }
      });
      fill(body,
        h("div", { class: "muted small" }, (index + 1) + "-savol, jami " + quiz.items.length),
        h("h3", { class: "quiz-q", html: inline(item.question) }),
        item.code ? codeBlock(item.code, item.language || "java", "Kod") : null,
        options, feedback, h("div", { class: "row" }, next));
    };

    fill(box, h("div", { class: "row between" }, h("h2", null, "Mini-test"), progress), body);
    showItem();
  };

  const intro = () => {
    const done = quiz.attempts > 0;
    fill(box,
      h("div", { class: "row between" },
        h("div", null, h("h2", null, "Mini-test"),
          h("p", { class: "muted" }, quiz.total + " ta savol: nazariya va \"bu kod nima chiqaradi?\". Har javobdan keyin izoh chiqadi.")),
        done ? h("span", { class: "pill " + (quiz.bestScore === quiz.total ? "good" : quiz.bestScore >= 3 ? "mid" : "bad") }, "eng yaxshi: " + quiz.bestScore + "/" + quiz.total) : null),
      h("button", { class: "btn", type: "button", onclick: start }, done ? "Qayta yechish" : "Testni boshlash"));
  };

  (async () => {
    try {
      quiz = await api.get("/api/lessons/" + lessonId + "/quiz");
    } catch {
      return;
    }
    intro();
    box.hidden = false;
  })();
  return box;
}
