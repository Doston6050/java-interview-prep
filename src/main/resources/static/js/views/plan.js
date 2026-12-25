import { api } from "../api.js";
import { h, toast, busy, progressBar, stagger, fill } from "../ui.js";

const WEEKDAYS = [
  ["MONDAY", "Du"], ["TUESDAY", "Se"], ["WEDNESDAY", "Ch"], ["THURSDAY", "Pa"],
  ["FRIDAY", "Ju"], ["SATURDAY", "Sh"], ["SUNDAY", "Ya"]
];
const MONTHS = ["yanvar", "fevral", "mart", "aprel", "may", "iyun", "iyul", "avgust", "sentabr", "oktabr", "noyabr", "dekabr"];

function longDate(iso) {
  const [y, m, d] = iso.split("-").map(Number);
  return d + "-" + MONTHS[m - 1] + " " + y;
}

function plusDays(iso, n) {
  const [y, m, d] = iso.split("-").map(Number);
  const date = new Date(Date.UTC(y, m - 1, d + n));
  return date.toISOString().slice(0, 10);
}

function chipGroup(options, selected, multi, label) {
  const group = h("div", { class: "chips", role: "group", "aria-label": label });
  for (const [value, text] of options) {
    const chip = h("button", { type: "button", class: "chip" + (selected.has(value) ? " active" : ""), "aria-pressed": String(selected.has(value)) }, text);
    chip.addEventListener("click", () => {
      if (multi) {
        selected.has(value) ? selected.delete(value) : selected.add(value);
      } else {
        selected.clear();
        selected.add(value);
        group.querySelectorAll(".chip").forEach(c => {
          c.classList.remove("active");
          c.setAttribute("aria-pressed", "false");
        });
      }
      chip.classList.toggle("active", selected.has(value));
      chip.setAttribute("aria-pressed", String(selected.has(value)));
    });
    group.appendChild(chip);
  }
  return group;
}

function planForm(plan, onSaved, onCancel) {
  const tomorrow = plusDays(plan.today, 1);
  const date = h("input", { type: "date", id: "plan-date", min: tomorrow, max: plusDays(plan.today, 365), required: true,
    value: plan.active ? plan.interviewDate : plusDays(plan.today, 30) });
  const minutes = new Set([String(plan.active ? plan.dailyMinutes : 60)]);
  const skip = new Set(plan.active ? plan.skipDays : []);
  const save = h("button", { class: "btn", type: "submit" }, plan.active ? "Saqlash" : "Reja tuzish");
  const form = h("form", { class: "form plan-form" },
    h("div", { class: "field" }, h("label", { for: "plan-date" }, "Intervyu sanasi"), date),
    h("div", { class: "field" }, h("label", null, "Kuniga qancha vaqt ajratasiz?"),
      chipGroup([["30", "30 daqiqa"], ["60", "1 soat"], ["90", "1,5 soat"]], minutes, false, "Kunlik vaqt")),
    h("div", { class: "field" }, h("label", null, "Dam olish kunlari"),
      chipGroup(WEEKDAYS, skip, true, "Dam olish kunlari"),
      h("p", { class: "muted small" }, "Bu kunlarda dars berilmaydi, reja qolgan kunlarga taqsimlanadi.")),
    h("div", { class: "row" }, save,
      onCancel ? h("button", { class: "btn btn-ghost", type: "button", onclick: onCancel }, "Bekor qilish") : null));
  form.addEventListener("submit", async e => {
    e.preventDefault();
    busy(save, true, "Saqlanmoqda...");
    try {
      const saved = await api.put("/api/plan", {
        interviewDate: date.value,
        dailyMinutes: Number([...minutes][0]),
        skipDays: [...skip]
      });
      toast("Reja tayyor: intervyugacha " + saved.daysLeft + " kun", "success");
      onSaved(saved);
    } catch (err) {
      toast(err.message, "error");
      busy(save, false);
    }
  });
  return form;
}

function taskItem(task) {
  const tick = h("span", { class: "tick", "aria-hidden": "true" });
  let href;
  let title;
  let hint;
  if (task.type === "LESSON") {
    href = "#/lessons/" + task.lessonId;
    title = task.moduleNo + "." + task.lessonNo + " " + task.title;
    hint = task.done ? "Mini-test topshirildi" : "Darsni o'qing va mini-testni yeching";
  } else if (task.type === "TOP100") {
    href = "#/top100";
    title = task.title;
    hint = task.progress + "/" + task.goal + " bajarildi";
  } else {
    href = "#/mock";
    title = task.title;
    hint = task.done ? "Topshirildi" : "Kamida bitta mock intervyu";
  }
  return h("li", { class: "plan-task" + (task.done ? " done" : "") },
    h("a", { href, "aria-label": title + (task.done ? " — bajarildi" : " — bajarilmagan") }, tick,
      h("span", { class: "grow" }, h("span", { class: "plan-title" }, title), h("div", { class: "muted small" }, hint))));
}

function message(plan) {
  switch (plan.kind) {
    case "REST": return "Bugun dam olish kuni. Xohlasangiz takrorlash yoki flashcard bilan mashq qiling.";
    case "INTERVIEW": return "Bugun intervyu kuni! Tinchlaning, Top 100 savollarga bir ko'z tashlang. Omad!";
    case "FINISHED": return "Intervyu sanasi o'tdi. Yangi sana kiritib, rejani yangilang.";
    case "REVIEW": return "Oxirgi kunlar takrorlash uchun: Top 100 savollar va mock intervyu.";
    default: return null;
  }
}

function planView(plan, rerender) {
  const tasks = plan.tasks || [];
  const doneToday = tasks.filter(t => t.done).length;
  const allDone = tasks.length > 0 && doneToday === tasks.length;
  const edit = h("button", { class: "btn btn-ghost btn-sm", type: "button" }, "O'zgartirish");
  const remove = h("button", { class: "btn btn-ghost btn-sm", type: "button" }, "O'chirish");
  const body = h("div");
  edit.addEventListener("click", () => fill(body, planForm(plan, rerender, () => rerender(plan))));
  remove.addEventListener("click", async () => {
    if (!confirm("Kunlik rejani o'chirasizmi?")) {
      return;
    }
    busy(remove, true, "...");
    try {
      await api.del("/api/plan");
      rerender(await api.get("/api/plan"));
    } catch (err) {
      toast(err.message, "error");
      busy(remove, false);
    }
  });
  const info = message(plan);
  fill(body,
    plan.warnings.map(w => h("div", { class: "notice", role: "status" }, w)),
    info ? h("p", { class: "plan-info" }, info) : null,
    tasks.length ? h("div", { class: "row between plan-sub" },
      h("strong", null, "Bugun: " + doneToday + "/" + tasks.length + " bajarildi"),
      plan.kind === "STUDY" ? h("span", { class: "muted small" }, "Kuniga ~" + plan.perDay + " dars · vaqtingiz ~" + plan.capacity + " darsga yetadi") : null) : null,
    allDone ? h("div", { class: "plan-done" }, "Bugungi reja bajarildi! Ertaga davom etamiz.") : null,
    tasks.length ? stagger(h("ul", { class: "list plan-tasks" }, tasks.map(taskItem))) : null,
    h("div", { class: "plan-bars" },
      h("div", null, h("div", { class: "row between small" }, h("span", null, "Darslar"), h("span", null, plan.doneLessons + "/" + plan.totalLessons + " · " + plan.lessonsPercent + "%")),
        progressBar(plan.lessonsPercent, "Darslar progressi")),
      h("div", null, h("div", { class: "row between small" }, h("span", null, "Intervyugacha vaqt"), h("span", null, plan.timePercent + "% o'tdi")),
        progressBar(plan.timePercent, "Intervyugacha o'tgan vaqt"))));
  return h("section", { class: "card plan-card", "aria-labelledby": "plan-h" },
    h("div", { class: "row between" },
      h("div", null, h("h2", { id: "plan-h" }, "Bugungi reja"),
        h("p", { class: "muted small" }, "Intervyu: " + longDate(plan.interviewDate) + " · " + (plan.daysLeft ? plan.daysLeft + " kun qoldi" : "bugun"))),
      h("div", { class: "row" }, edit, remove)),
    body);
}

function introView(plan, rerender) {
  const body = h("div");
  const start = h("button", { class: "btn", type: "button" }, "Reja tuzish");
  start.addEventListener("click", () => fill(body, planForm(plan, rerender, () => rerender(plan))));
  fill(body, h("div", { class: "row" }, start));
  return h("section", { class: "card plan-card", "aria-labelledby": "plan-h" },
    h("h2", { id: "plan-h" }, "Kunlik reja"),
    h("p", { class: "muted" }, "Intervyu sanasini kiriting — har kuni nima o'qishni aytib boramiz: avval Top 100 mavzulari, keyin eng ko'p so'raladigan darslar. Oxirgi kunlar takrorlash va mock intervyu uchun."),
    body);
}

export function planCard(initial) {
  const holder = h("div", { class: "plan-holder" });
  const render = plan => fill(holder, plan.active ? planView(plan, render) : introView(plan, render));
  render(initial);
  return holder;
}
