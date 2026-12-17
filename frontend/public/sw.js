/*
 * Krishi Commons service worker.
 *
 * The offline story here is not a nice-to-have. Connectivity in the districts this is
 * built for is intermittent, and the single most valuable thing the app can do is still
 * show the knowledge card someone saved before they walked out to the field.
 *
 * Strategy:
 *   navigation  → network first, fall back to the cached shell (SPA routes all resolve
 *                 to index.html, so one cached shell covers every route)
 *   static      → stale-while-revalidate (hashed Vite assets, fonts, icons)
 *   GET /api    → network first, fall back to the last successful response
 *   writes      → never cached, never queued; a failed write must surface as a failure
 */

const VERSION = 'v1'
const SHELL = `krishi-shell-${VERSION}`
const STATIC = `krishi-static-${VERSION}`
const DATA = `krishi-data-${VERSION}`
const KEEP = [SHELL, STATIC, DATA]

const SHELL_URL = '/index.html'

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches
      .open(SHELL)
      .then((cache) => cache.addAll([SHELL_URL, '/icon-192.png', '/manifest.webmanifest']))
      .then(() => self.skipWaiting())
      .catch(() => self.skipWaiting()),
  )
})

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) => Promise.all(keys.filter((k) => !KEEP.includes(k)).map((k) => caches.delete(k))))
      .then(() => self.clients.claim()),
  )
})

function isStatic(url) {
  return (
    url.origin === self.location.origin &&
    /\.(?:js|css|png|jpg|jpeg|webp|svg|woff2?|ico)$/.test(url.pathname)
  )
}

self.addEventListener('fetch', (event) => {
  const { request } = event
  if (request.method !== 'GET') return

  const url = new URL(request.url)

  // Google Fonts and Unsplash photography: cache opportunistically, never block on them.
  const crossOriginCacheable =
    url.origin !== self.location.origin &&
    /(fonts\.googleapis\.com|fonts\.gstatic\.com|images\.unsplash\.com)/.test(url.host)

  if (request.mode === 'navigate') {
    event.respondWith(
      fetch(request)
        .then((response) => {
          const copy = response.clone()
          caches.open(SHELL).then((cache) => cache.put(SHELL_URL, copy))
          return response
        })
        .catch(() => caches.match(SHELL_URL).then((cached) => cached || offlineResponse())),
    )
    return
  }

  if (url.pathname.startsWith('/api/')) {
    event.respondWith(
      fetch(request)
        .then((response) => {
          if (response.ok) {
            const copy = response.clone()
            caches.open(DATA).then((cache) => cache.put(request, copy))
          }
          return response
        })
        .catch(() =>
          caches.match(request).then(
            (cached) =>
              cached ||
              new Response(
                JSON.stringify({
                  error: {
                    code: 'offline',
                    message:
                      'You are offline and this has not been loaded before. Saved items and ' +
                      'pages you have already opened are still available.',
                  },
                }),
                { status: 503, headers: { 'Content-Type': 'application/json' } },
              ),
          ),
        ),
    )
    return
  }

  if (isStatic(url) || crossOriginCacheable) {
    event.respondWith(
      caches.match(request).then((cached) => {
        const network = fetch(request)
          .then((response) => {
            if (response.ok || response.type === 'opaque') {
              const copy = response.clone()
              caches.open(STATIC).then((cache) => cache.put(request, copy))
            }
            return response
          })
          .catch(() => cached)
        return cached || network
      }),
    )
  }
})

function offlineResponse() {
  return new Response(
    `<!doctype html><html lang="en"><head><meta charset="utf-8">
     <meta name="viewport" content="width=device-width,initial-scale=1">
     <title>Offline — Krishi Commons</title>
     <style>
       body{margin:0;min-height:100vh;display:flex;align-items:center;justify-content:center;
            background:#f7f6f1;color:#3c4a41;font-family:system-ui,sans-serif;padding:24px}
       .box{max-width:420px;text-align:center}
       h1{font-family:Georgia,serif;color:#15201a;font-weight:500;font-size:1.5rem;margin:0 0 10px}
       p{line-height:1.6;margin:0 0 8px}
     </style></head>
     <body><div class="box">
       <h1>You are offline</h1>
       <p>Pages you have already opened and anything you saved are still available.</p>
       <p>This page has not been loaded on this device before.</p>
     </div></body></html>`,
    { status: 200, headers: { 'Content-Type': 'text/html; charset=utf-8' } },
  )
}
