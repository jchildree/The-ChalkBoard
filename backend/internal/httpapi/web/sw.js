// Online-only app: this worker exists so the site counts as installable.
// It deliberately has no fetch handler and caches nothing.
self.addEventListener('install', () => self.skipWaiting());
self.addEventListener('activate', (e) => e.waitUntil(self.clients.claim()));
