// SPDX-License-Identifier: PolyForm-Noncommercial-1.0.0
// Keeps all files of the app, so that it opens without a connection. A new version is fetched as a whole in the background
// and used the next time the app is opened. The build puts in the version and the files (web/build.gradle.kts).
const APP = 'clue-detective-';
const CACHE = APP + 'cf1dd9f7933abffd';
// The text recognition for photos. It is large, so it is only kept once it was used, and a new version of the app keeps it.
const READER = APP + 'ocr-a08e7db15bb0fad0';
const FILES = ['./', 'CHANGELOG.de.md', 'CHANGELOG.md', 'app.js', 'app.webmanifest', 'icon-180.png', 'icon-192.png', 'icon-512.png', 'icon-maskable.png', 'logo.svg', 'style.css'];
const READER_FILES = ['ocr/deu.traineddata', 'ocr/tesseract-core-simd-lstm.js', 'ocr/tesseract-core-simd-lstm.wasm', 'ocr/tesseract.min.js', 'ocr/tesseract.min.js.LICENSE.txt', 'ocr/worker.min.js', 'ocr/worker.min.js.LICENSE.txt'];

/** Past the browser's own cache: half of an old version would be worse than none. */
const anew = (file) => new Request(file, { cache: 'reload' });

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(CACHE).then((cache) => cache.addAll(FILES.map(anew))).then(() => self.skipWaiting()));
});

self.addEventListener('activate', (event) => {
  // Other apps of the same address have caches of their own.
  const old = (name) => name.startsWith(APP) && name !== CACHE && name !== READER;
  event.waitUntil(caches.keys().then((names) => Promise.all(names.filter(old).map((name) => caches.delete(name)))).then(() => self.clients.claim()));
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET' || new URL(event.request.url).origin !== self.location.origin) return;
  if (new URL(event.request.url).pathname.includes('/ocr/')) return event.respondWith(reader(event.request));
  event.respondWith(caches.open(CACHE).then((cache) => cache.match(event.request, { ignoreSearch: true })).then((kept) => kept || fetch(event.request)));
});

async function reader(request) {
  const cache = await caches.open(READER);
  const kept = await cache.match(request);
  if (kept) return kept;
  // All of them at the first use: after a forced reload the page itself loads its part past this worker, and it would be missing
  // without a connection. If there is no room to keep them, photos can still be read.
  await cache.addAll(READER_FILES.map(anew)).catch(() => {});
  return (await cache.match(request)) ?? fetch(request);
}
