const CACHE_NAME = "elvora-menu-v1";
const ASSETS_TO_CACHE = [
  "./menu.html",
  "./menu.css",
  "./menu.js",
  "./manifest.webmanifest",
  "./assets/elvora_logo.svg",
  "./assets/dish_momo.svg",
  "./assets/dish_beverage.svg",
  "./assets/dish_biryani.svg",
  "./assets/dish_thali.svg",
  "./assets/cafe_cover.svg"
];

self.addEventListener("install", (e) => {
  e.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(ASSETS_TO_CACHE)).then(() => self.skipWaiting())
  );
});

self.addEventListener("activate", (e) => {
  e.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k)))
    ).then(() => self.clients.claim())
  );
});

self.addEventListener("fetch", (e) => {
  const url = new URL(e.request.url);
  if (url.pathname.startsWith("/api/") || url.hostname.includes("firestore.googleapis.com")) {
    e.respondWith(fetch(e.request).catch(() => caches.match(e.request)));
    return;
  }
  e.respondWith(
    caches.match(e.request).then((cached) => cached || fetch(e.request).then((res) => {
      if (res && res.status === 200 && res.type === "basic") {
        const copy = res.clone();
        caches.open(CACHE_NAME).then((cache) => cache.put(e.request, copy));
      }
      return res;
    }).catch(() => caches.match("./menu.html")))
  );
});
