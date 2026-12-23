import { api, auth } from "./api.js";
import { h, toast, fill } from "./ui.js";
import { loginView, registerView } from "./views/auth.js";
import { homeView, moduleView, lessonView } from "./views/learn.js";
import { questionView, randomQuestionView } from "./views/question.js";
import { reviewView, statsView } from "./views/progress.js";
import { mockListView, mockRunView } from "./views/mock.js";
import { adminView, adminLessonView } from "./views/admin.js";

const routes = [
  { path: /^\/login$/, view: loginView, open: true },
  { path: /^\/register$/, view: registerView, open: true },
  { path: /^\/$/, view: homeView, nav: "home" },
  { path: /^\/modules\/(\d+)$/, view: moduleView, nav: "home" },
  { path: /^\/lessons\/(\d+)$/, view: lessonView, nav: "home" },
  { path: /^\/questions\/random$/, view: randomQuestionView, nav: "home" },
  { path: /^\/questions\/(\d+)$/, view: questionView, nav: "home" },
  { path: /^\/review$/, view: reviewView, nav: "review" },
  { path: /^\/stats$/, view: statsView, nav: "stats" },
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
  if (!route.open && !auth.loggedIn) {
    go("/login");
    return;
  }
  if (route.open && auth.loggedIn) {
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

function initTheme() {
  const saved = localStorage.getItem("jip.theme");
  const dark = saved ? saved === "dark" : window.matchMedia("(prefers-color-scheme: dark)").matches;
  document.documentElement.dataset.theme = dark ? "dark" : "light";
  document.getElementById("theme-toggle").addEventListener("click", () => {
    const next = document.documentElement.dataset.theme === "dark" ? "light" : "dark";
    document.documentElement.dataset.theme = next;
    localStorage.setItem("jip.theme", next);
  });
}

document.getElementById("logout").addEventListener("click", async () => {
  await api.logout();
  toast("Tizimdan chiqdingiz");
  go("/login");
});

auth.onChange(session => {
  if (!session && !routes.find(r => r.open && r.path.test(currentPath().path))) {
    go("/login");
  }
});

window.addEventListener("hashchange", render);
initTheme();
render();

if ("serviceWorker" in navigator && location.protocol !== "file:") {
  window.addEventListener("load", () => {
    navigator.serviceWorker.register("sw.js").catch(() => null);
  });
}
