import { api, auth } from "./api.js";
import { h, toast, fill, paintAvatar, formatDay } from "./ui.js";
import { loginView, registerView, forgotPasswordView, resetPasswordView } from "./views/auth.js";
import { homeView, moduleView, lessonView } from "./views/learn.js";
import { questionView, randomQuestionView } from "./views/question.js";
import { reviewView } from "./views/progress.js";
import { top100View, flashcardView } from "./views/study.js";
import { profileView } from "./views/profile.js";
import { initSession, restoreDrafts } from "./session.js";
import { mockListView, mockRunView } from "./views/mock.js";
import { adminView, adminLessonView } from "./views/admin.js";

const routes = [
  { path: /^\/login$/, view: loginView, open: true },
  { path: /^\/register$/, view: registerView, open: true },
  { path: /^\/forgot-password$/, view: forgotPasswordView, open: true },
  { path: /^\/reset-password$/, view: resetPasswordView, open: true, any: true },
  { path: /^\/$/, view: homeView, nav: "home" },
  { path: /^\/modules\/(\d+)$/, view: moduleView, nav: "home" },
  { path: /^\/lessons\/(\d+)$/, view: lessonView, nav: "home" },
  { path: /^\/questions\/random$/, view: randomQuestionView, nav: "home" },
  { path: /^\/questions\/(\d+)$/, view: questionView, nav: "home" },
  { path: /^\/review$/, view: reviewView, nav: "review" },
  { path: /^\/top100$/, view: top100View, nav: "top100" },
  { path: /^\/flashcards$/, view: flashcardView, nav: "flashcards" },
  { path: /^\/stats$/, redirect: "/profile?tab=stats" },
  { path: /^\/profile$/, view: profileView, nav: "profile" },
  { path: /^\/mock$/, view: mockListView, nav: "mock" },
  { path: /^\/mock\/(\d+)$/, view: mockRunView, nav: "mock" },
  { path: /^\/admin$/, view: adminView, nav: "admin", admin: true },
  { path: /^\/admin\/lessons\/(\d+)$/, view: adminLessonView, nav: "admin", admin: true }
];

const main = document.getElementById("main");
let navigation = 0;

function currentPath() {
  const hash = location.hash.replace(/^#/, "");
  const [path, query] = hash.split("?");
  return { path: path || "/", query: new URLSearchParams(query || "") };
}

export function go(path) {
  if (location.hash === "#" + path) {
    render();
  } else {
    location.hash = path;
  }
}

async function render() {
  const id = ++navigation;
  const { path, query } = currentPath();
  const route = routes.find(r => r.path.test(path));
  if (!route) {
    go("/");
    return;
  }
  if (route.redirect) {
    location.replace("#" + route.redirect);
    return;
  }
  closeProfileMenu(false);
  if (!route.open && !auth.loggedIn) {
    go("/login");
    return;
  }
  if (route.open && !route.any && auth.loggedIn) {
    go("/");
    return;
  }
  if (route.admin && !auth.isAdmin) {
    go("/");
    return;
  }
  updateShell(route);
  const view = h("div", { class: "view-enter" });
  fill(main, view);
  const ctx = {
    el: view,
    params: path.match(route.path).slice(1),
    query,
    alive: () => id === navigation && view.isConnected
  };
  try {
    await route.view(ctx);
    if (ctx.alive()) {
      restoreDrafts();
    }
  } catch (err) {
    if (!ctx.alive()) {
      return;
    }
    if (err && err.status === 401) {
      go("/login");
      return;
    }
    fill(view, h("div", { class: "card empty" },
      h("h2", null, "Xatolik"),
      h("p", null, err && err.message ? err.message : "Kutilmagan xatolik"),
      h("button", { class: "btn", type: "button", onclick: render }, "Qayta urinish")));
  }
  if (ctx.alive()) {
    main.focus({ preventScroll: true });
    window.scrollTo({ top: 0 });
  }
}

function updateShell(route) {
  const topbar = document.getElementById("topbar");
  topbar.hidden = !auth.loggedIn;
  document.getElementById("admin-link").hidden = !auth.isAdmin;
  document.querySelectorAll("[data-nav]").forEach(a => {
    const on = a.dataset.nav === route.nav;
    a.classList.toggle("active", on);
    if (on) {
      a.setAttribute("aria-current", "page");
    } else {
      a.removeAttribute("aria-current");
    }
  });
  if (auth.loggedIn) {
    refreshBadges();
  }
}

export async function refreshBadges() {
  try {
    const quota = await api.get("/api/ai/quota");
    document.getElementById("quota").textContent = quota.unlimited ? "AI: cheksiz" : "AI: " + quota.remaining + "/" + quota.limit;
  } catch {
    document.getElementById("quota").textContent = "";
  }
  try {
    const due = await api.get("/api/review/due");
    const badge = document.getElementById("due-badge");
    badge.hidden = !due.length;
    badge.textContent = due.length > 99 ? "99+" : String(due.length);
  } catch {
    return;
  }
}

export function setTheme(theme, persist) {
  document.documentElement.dataset.theme = theme;
  if (persist) {
    localStorage.setItem("jip.theme", theme);
  }
  document.querySelectorAll("[data-theme-value]").forEach(b => {
    const on = b.dataset.themeValue === theme;
    b.classList.toggle("active", on);
    b.setAttribute("aria-checked", on ? "true" : "false");
  });
  document.dispatchEvent(new CustomEvent("themechange", { detail: theme }));
}

function initTheme() {
  const saved = localStorage.getItem("jip.theme");
  const dark = saved ? saved === "dark" : window.matchMedia("(prefers-color-scheme: dark)").matches;
  setTheme(dark ? "dark" : "light", false);
  document.querySelectorAll("[data-theme-value]").forEach(b =>
    b.addEventListener("click", () => setTheme(b.dataset.themeValue, true)));
}

const avatarBtn = document.getElementById("avatar-btn");
const profilePop = document.getElementById("profile-pop");
let profileLoaded = 0;

function paintProfile(user) {
  if (!user) {
    return;
  }
  paintAvatar(document.getElementById("avatar-small"), user);
  paintAvatar(document.getElementById("avatar-large"), user);
  document.getElementById("pp-name").textContent = user.fullName || "";
  document.getElementById("pp-email").textContent = user.email || "";
  if (user.createdAt) {
    document.getElementById("pp-since").textContent = "A'zo bo'lgan sana: " + formatDay(user.createdAt);
  }
}

async function loadProfileDetails() {
  if (Date.now() - profileLoaded < 60000) {
    return;
  }
  try {
    const me = await api.get("/api/users/me");
    profileLoaded = Date.now();
    auth.updateUser({ fullName: me.fullName, avatarUrl: me.avatarUrl, createdAt: me.createdAt });
  } catch {
    return;
  }
}

function openProfileMenu() {
  profilePop.classList.add("open");
  avatarBtn.setAttribute("aria-expanded", "true");
  loadProfileDetails();
}

export function closeProfileMenu(focusButton) {
  if (!profilePop.classList.contains("open")) {
    return;
  }
  profilePop.classList.remove("open");
  avatarBtn.setAttribute("aria-expanded", "false");
  if (focusButton) {
    avatarBtn.focus();
  }
}

avatarBtn.addEventListener("click", e => {
  e.stopPropagation();
  if (profilePop.classList.contains("open")) {
    closeProfileMenu(false);
  } else {
    openProfileMenu();
  }
});

document.addEventListener("click", e => {
  if (!document.getElementById("profile-menu").contains(e.target)) {
    closeProfileMenu(false);
  }
});

document.addEventListener("keydown", e => {
  if (e.key === "Escape") {
    closeProfileMenu(true);
  }
});

profilePop.querySelectorAll("a.pp-item").forEach(a => a.addEventListener("click", () => closeProfileMenu(false)));

document.getElementById("logout").addEventListener("click", async () => {
  await api.logout();
  toast("Tizimdan chiqdingiz");
  go("/login");
});

auth.onChange(session => {
  if (session) {
    paintProfile(session.user);
  } else {
    profileLoaded = 0;
  }
  if (!session && !routes.find(r => r.open && r.path.test(currentPath().path))) {
    go("/login");
  }
});

window.addEventListener("hashchange", render);
initTheme();
paintProfile(auth.user);
initSession();
render();

if ("serviceWorker" in navigator && location.protocol !== "file:") {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("sw.js").catch(() => null);
  });
}
