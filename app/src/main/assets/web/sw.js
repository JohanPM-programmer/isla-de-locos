// Primero busca lo más nuevo en internet; sin conexión usa la última copia guardada.
const RAIZ = new URL(self.registration.scope).pathname, PRE = 'isla:' + RAIZ + ':', COPIA = PRE + '__VERSION__';
const LISTA = ['./', 'three.min.js', 'firebase-app-compat.js', 'firebase-auth-compat.js', 'firebase-database-compat.js', 'nube.js', 'b500.woff2', 'b600.woff2', 'b700.woff2', 'b800.woff2', 'manifest.webmanifest', 'icono-192.png', 's.ogg'];
self.addEventListener('install', e => e.waitUntil(caches.open(COPIA).then(c => c.addAll(LISTA.map(u => new Request(u, { cache: 'no-cache' })))).then(() => self.skipWaiting())));
self.addEventListener('activate', e => e.waitUntil(caches.keys().then(l => Promise.all(l.filter(k => k.startsWith(PRE) && k !== COPIA).map(k => caches.delete(k)))).then(() => self.clients.claim())));
self.addEventListener('fetch', e => {
  const u = new URL(e.request.url), r = u.pathname.slice(RAIZ.length);
  if (e.request.method !== 'GET' || u.origin !== location.origin || !u.pathname.startsWith(RAIZ) || r.startsWith('prueba') || r === 'version.json') return;
  e.respondWith(fetch(e.request.url, { cache: 'no-cache' }).then(x => {
    if (x.ok) { const y = x.clone(); e.waitUntil(caches.open(COPIA).then(c => c.put(e.request.url, y))); }
    return x;
  }).catch(() => caches.open(COPIA).then(c => c.match(e.request.url, { ignoreSearch: true })).then(x => x || Response.error())));
});
