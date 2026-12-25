const CACHE = "jip-shell-v17";
const SHELL = [
  "./",
  "index.html",
  "config.js",
  "manifest.json",
  "css/app.css",
  "js/app.js",
  "js/api.js",
  "js/ui.js",
  "js/blocks.js",
  "js/views/auth.js",
  "js/views/learn.js",
  "js/views/question.js",
  "js/views/progress.js",
  "js/views/mock.js",
  "js/views/admin.js",
  "js/views/profile.js",
  "js/views/study.js",
  "js/views/plan.js",
  "js/session.js",
  "js/voice.js",
  "js/quiz.js",
  "icons/icon.svg",
  "icons/icon-192.png",
  "icons/icon-512.png"
];

self.addEventListener("install", event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(SHELL)).then(() => self.skipWaiting()));
});

self.addEventListener("activate", event => {
  event.waitUntil(
    caches.keys()
      .then(keys => Promise.all(keys.filter(key => key !== CACHE).map(key => caches.delete(key))))
      .then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", event => {
  const request = event.request;
  if (request.method !== "GET") {
    return;
  }
  const url = new URL(request.url);
  if (url.origin !== self.location.origin || url.pathname.includes("/api/") || url.pathname.includes("/actuator/") || url.pathname.includes("/swagger")) {
    return;
  }
  event.respondWith(
    fetch(request)
      .then(response => {
        if (response.ok && response.type === "basic") {
          const copy = response.clone();
          caches.open(CACHE).then(cache => cache.put(request, copy));
        }
        return response;
      })
      .catch(() => caches.match(request, { ignoreSearch: true }).then(hit => hit || caches.match("index.html")))
  );
});
