// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Keeps all files of the app, so that it opens without a connection. A new version is fetched as a whole in the background
// and used the next time the app is opened. The build puts in the version and the files (web/build.gradle.kts).
const APP = 'clue-detective-';
const CACHE = APP + '@VERSION@';
const FILES = [/* files */];

self.addEventListener('install', (event) => {
  // Past the browser's own cache: half of an old version would be worse than none.
  const files = FILES.map((file) => new Request(file, { cache: 'reload' }));
  event.waitUntil(caches.open(CACHE).then((cache) => cache.addAll(files)).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (event) => {
  // Other apps of the same address have caches of their own.
  const old = (name) => name.startsWith(APP) && name !== CACHE;
  event.waitUntil(caches.keys().then((names) => Promise.all(names.filter(old).map((name) => caches.delete(name)))).then(() => self.clients.claim()));
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET' || new URL(event.request.url).origin !== self.location.origin) return;
  event.respondWith(caches.open(CACHE).then((cache) => cache.match(event.request, { ignoreSearch: true })).then((kept) => kept || fetch(event.request)));
});
