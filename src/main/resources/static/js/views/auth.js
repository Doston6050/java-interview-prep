import { api } from "../api.js";
import { h, busy, toast } from "../ui.js";
import { go } from "../app.js";

function shell(title, subtitle, form, footer) {
  return h("div", { class: "auth-wrap" },
    h("div", { class: "auth-card" },
      h("div", { class: "auth-hero" },
        h("img", { src: "icons/icon.svg", alt: "" }),
        h("h1", null, title),
        h("p", { class: "muted" }, subtitle)),
      h("div", { class: "card" }, form),
      h("p", { class: "muted", style: { textAlign: "center" } }, footer)));
}

function field(label, attrs) {
  const id = "f-" + attrs.name;
  return h("div", { class: "field" }, h("label", { for: id }, label), h("input", Object.assign({ id }, attrs)));
}

export async function loginView(ctx) {
  const error = h("p", { class: "error-text", role: "alert" });
  const submit = h("button", { class: "btn", type: "submit" }, "Kirish");
  const form = h("form", { class: "form", novalidate: true },
    field("Email", { name: "email", type: "email", autocomplete: "email", required: true }),
    field("Parol", { name: "password", type: "password", autocomplete: "current-password", required: true }),
    error, submit);
  form.addEventListener("submit", async e => {
    e.preventDefault();
    error.textContent = "";
    const data = new FormData(form);
    busy(submit, true, "Kirilmoqda...");
    try {
      await api.login(String(data.get("email")).trim(), String(data.get("password")));
      toast("Xush kelibsiz!", "ok");
      go("/");
    } catch (err) {
      error.textContent = err.status === 401 ? "Email yoki parol noto'g'ri" : err.message;
      busy(submit, false);
    }
  });
  ctx.el.appendChild(shell("Java Interview Prep", "Darslarni o'qing, savollarga javob bering, AI baholaydi.", form,
    ["Akkauntingiz yo'qmi? ", h("a", { href: "#/register" }, "Ro'yxatdan o'ting")]));
  form.querySelector("input").focus();
}

export async function registerView(ctx) {
  const error = h("p", { class: "error-text", role: "alert" });
  const submit = h("button", { class: "btn", type: "submit" }, "Ro'yxatdan o'tish");
  const form = h("form", { class: "form", novalidate: true },
    field("Ism familiya", { name: "fullName", autocomplete: "name", required: true, maxlength: 255 }),
    field("Email", { name: "email", type: "email", autocomplete: "email", required: true }),
    field("Parol (kamida 8 belgi)", { name: "password", type: "password", autocomplete: "new-password", required: true, minlength: 8, maxlength: 72 }),
    error, submit);
  form.addEventListener("submit", async e => {
    e.preventDefault();
    error.textContent = "";
    const data = new FormData(form);
    const password = String(data.get("password"));
    if (password.length < 8) {
      error.textContent = "Parol kamida 8 belgidan iborat bo'lishi kerak";
      return;
    }
    busy(submit, true, "Yaratilmoqda...");
    try {
      await api.register(String(data.get("fullName")).trim(), String(data.get("email")).trim(), password);
      toast("Akkaunt yaratildi!", "ok");
      go("/");
    } catch (err) {
      error.textContent = err.message;
      busy(submit, false);
    }
  });
  ctx.el.appendChild(shell("Ro'yxatdan o'tish", "Bir daqiqada akkaunt yarating.", form,
    ["Akkauntingiz bormi? ", h("a", { href: "#/login" }, "Kirish")]));
  form.querySelector("input").focus();
}
