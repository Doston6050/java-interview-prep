import { api, auth } from "../api.js";
import { h, fill, toast, busy, skeleton, avatar, formatDay } from "../ui.js";
import { statsView } from "./progress.js";

const TABS = [
  ["info", "Ma'lumotlarim"],
  ["edit", "Profilni tahrirlash"],
  ["password", "Parol"],
  ["stats", "Statistika"]
];

function loginMethod(me) {
  if (me.hasPassword && me.googleLinked) {
    return "Email va Google";
  }
  return me.googleLinked ? "Google" : "Email";
}

function passwordField(label, name, autocomplete) {
  const id = "pf-" + name;
  const input = h("input", { id, name, type: "password", autocomplete, required: true, maxlength: 72 });
  const toggle = h("button", { type: "button", class: "pw-toggle", "aria-label": "Parolni ko'rsatish", "aria-pressed": "false", "aria-controls": id }, "👁");
  toggle.addEventListener("click", () => {
    const show = input.type === "password";
    input.type = show ? "text" : "password";
    toggle.setAttribute("aria-pressed", String(show));
    toggle.setAttribute("aria-label", show ? "Parolni yashirish" : "Parolni ko'rsatish");
    toggle.classList.toggle("on", show);
  });
  return h("div", { class: "field" }, h("label", { for: id }, label), h("div", { class: "pw-wrap" }, input, toggle));
}

export async function profileView(ctx) {
  ctx.el.appendChild(skeleton(4));
  let me = await api.get("/api/users/me");
  if (!ctx.alive()) {
    return;
  }
  auth.updateUser({ fullName: me.fullName, avatarUrl: me.avatarUrl, createdAt: me.createdAt });

  const hero = h("section", { class: "card profile-hero" });
  const panel = h("div", { class: "profile-panel", id: "profile-panel", role: "tabpanel", tabindex: "0" });
  const buttons = TABS.map(([id, label]) => h("button", {
    type: "button", role: "tab", class: "tab", id: "tab-" + id, "data-tab": id, "aria-controls": "profile-panel",
    onclick: () => select(id, true)
  }, label));
  const tabs = h("div", { class: "tabs", role: "tablist", "aria-label": "Profil bo'limlari" }, buttons);
  tabs.addEventListener("keydown", e => {
    if (e.key !== "ArrowRight" && e.key !== "ArrowLeft") {
      return;
    }
    const index = buttons.indexOf(document.activeElement);
    if (index < 0) {
      return;
    }
    const next = buttons[(index + (e.key === "ArrowRight" ? 1 : buttons.length - 1)) % buttons.length];
    next.focus();
    select(next.dataset.tab, true);
  });

  function paintHero() {
    fill(hero,
      avatar(me, "avatar-xl"),
      h("div", { class: "grow" },
        h("h1", null, me.fullName),
        h("p", { class: "muted" }, me.email),
        h("div", { class: "row" },
          h("span", { class: "pill" }, me.role === "ADMIN" ? "Admin" : "Foydalanuvchi"),
          h("span", { class: "muted small" }, "A'zo bo'lgan sana: " + formatDay(me.createdAt)))));
  }

  function infoTab(sub) {
    const rows = [
      ["Ism", me.fullName],
      ["Email", me.email],
      ["Rol", me.role === "ADMIN" ? "Admin" : "Foydalanuvchi"],
      ["A'zo bo'lgan sana", formatDay(me.createdAt)],
      ["Kirish usuli", loginMethod(me)]
    ];
    fill(sub.el, h("section", { class: "card" },
      h("h2", null, "Ma'lumotlarim"),
      h("dl", { class: "info-list stagger" }, rows.map(([k, v], i) =>
        h("div", { style: { "--i": String(i) } }, h("dt", null, k), h("dd", null, v))))));
  }

  function editTab(sub) {
    const error = h("p", { class: "error-text", role: "alert" });
    const submit = h("button", { class: "btn", type: "submit" }, "Saqlash");
    const name = h("input", { id: "pe-name", name: "fullName", autocomplete: "name", required: true, minlength: 2, maxlength: 100, value: me.fullName });
    const form = h("form", { class: "form", novalidate: true },
      h("div", { class: "field" }, h("label", { for: "pe-name" }, "Ism familiya"), name),
      h("div", { class: "field" }, h("label", { for: "pe-email" }, "Email"),
        h("input", { id: "pe-email", value: me.email, readonly: true, disabled: true }),
        h("span", { class: "muted small" }, "Emailni o'zgartirib bo'lmaydi")),
      error, h("div", { class: "row" }, submit));
    form.addEventListener("submit", async e => {
      e.preventDefault();
      error.textContent = "";
      const value = name.value.trim();
      if (value.length < 2 || value.length > 100) {
        error.textContent = "Ism 2 dan 100 tagacha belgidan iborat bo'lishi kerak";
        return;
      }
      busy(submit, true, "Saqlanmoqda...");
      try {
        me = await api.patch("/api/users/me", { fullName: value });
        auth.updateUser({ fullName: me.fullName });
        paintHero();
        toast("Profil saqlandi", "ok");
      } catch (err) {
        error.textContent = err.message;
      } finally {
        busy(submit, false);
      }
    });
    fill(sub.el, h("section", { class: "card" }, h("h2", null, "Profilni tahrirlash"), form));
  }

  function passwordTab(sub) {
    const error = h("p", { class: "error-text", role: "alert" });
    const setting = !me.hasPassword;
    const submit = h("button", { class: "btn", type: "submit" }, setting ? "Parol o'rnatish" : "Parolni o'zgartirish");
    const form = h("form", { class: "form", novalidate: true },
      setting ? h("p", { class: "muted" }, "Akkauntingiz Google orqali ochilgan. Parol o'rnatsangiz, email va parol bilan ham kira olasiz.") : null,
      setting ? null : passwordField("Joriy parol", "currentPassword", "current-password"),
      passwordField("Yangi parol", "newPassword", "new-password"),
      passwordField("Yangi parolni takrorlang", "confirmPassword", "new-password"),
      h("p", { class: "muted small" }, "Kamida 8 ta, ko'pi bilan 72 ta belgi. Parol o'zgargach, boshqa qurilmalardan chiqib ketiladi."),
      error, h("div", { class: "row" }, submit));
    form.addEventListener("submit", async e => {
      e.preventDefault();
      error.textContent = "";
      const data = new FormData(form);
      const current = setting ? null : String(data.get("currentPassword") || "");
      const next = String(data.get("newPassword") || "");
      if (!setting && !current) {
        error.textContent = "Joriy parolni kiriting";
        return;
      }
      if (next.length < 8 || next.length > 72) {
        error.textContent = "Parol 8 dan 72 tagacha belgidan iborat bo'lishi kerak";
        return;
      }
      if (next !== String(data.get("confirmPassword") || "")) {
        error.textContent = "Parollar bir xil emas";
        return;
      }
      busy(submit, true, "Saqlanmoqda...");
      try {
        auth.set(await api.post("/api/users/me/password", { currentPassword: current, newPassword: next }));
        me = Object.assign({}, me, { hasPassword: true });
        toast(setting ? "Parol o'rnatildi" : "Parol o'zgartirildi", "ok");
        passwordTab(sub);
      } catch (err) {
        error.textContent = err.message;
        busy(submit, false);
      }
    });
    fill(sub.el, h("section", { class: "card" }, h("h2", null, setting ? "Parol o'rnatish" : "Parolni o'zgartirish"), form));
  }

  const renderers = { info: infoTab, edit: editTab, password: passwordTab, stats: statsView };

  function select(id, replace) {
    if (!renderers[id]) {
      id = "info";
    }
    buttons.forEach(b => {
      const on = b.dataset.tab === id;
      b.classList.toggle("active", on);
      b.setAttribute("aria-selected", on ? "true" : "false");
      b.tabIndex = on ? 0 : -1;
    });
    panel.setAttribute("aria-labelledby", "tab-" + id);
    if (replace) {
      history.replaceState(null, "", "#/profile?tab=" + id);
    }
    const view = h("div", { class: "view-enter" });
    fill(panel, view);
    const sub = { el: view, embedded: true, alive: () => ctx.alive() && view.isConnected };
    Promise.resolve()
      .then(() => renderers[id](sub))
      .catch(err => {
        if (sub.alive()) {
          fill(view, h("div", { class: "card" }, h("p", { class: "error-text" }, err && err.message ? err.message : "Xatolik yuz berdi")));
        }
      });
  }

  paintHero();
  fill(ctx.el, hero, tabs, panel);
  select(ctx.query.get("tab") || "info", false);
}
