const SHELL_CACHE = 'notyr-shell-v1';
const SHARE_CACHE = 'notyr-share-inbox-v1';

const PRECACHE_URLS = [
  '/',
  '/manifest.webmanifest',
  '/icon.svg',
  '/pwa-192x192.png',
  '/pwa-512x512.png',
  '/pwa-maskable-512x512.png',
  '/apple-touch-icon.png',
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches
      .open(SHELL_CACHE)
      .then((cache) => cache.addAll(PRECACHE_URLS).catch(() => undefined))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(
          keys
            .filter((k) => k !== SHELL_CACHE && k !== SHARE_CACHE)
            .map((k) => caches.delete(k))
        )
      )
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  const url = new URL(event.request.url);

  // Android Web Share Target interception (POST /share-target multipart/form-data)
  if (event.request.method === 'POST' && url.pathname === '/share-target') {
    event.respondWith(
      (async () => {
        try {
          const formData = await event.request.formData();
          const title = String(formData.get('title') || '').trim();
          const text = String(formData.get('text') || '').trim();
          const sharedUrl = String(formData.get('url') || '').trim();
          const mediaFile = formData.get('media');

          const shareCache = await caches.open(SHARE_CACHE);
          await shareCache.put(
            '/__share_meta',
            new Response(JSON.stringify({ title, text, url: sharedUrl }), {
              headers: { 'Content-Type': 'application/json' },
            })
          );

          if (mediaFile && typeof mediaFile !== 'string') {
            const buffer = await mediaFile.arrayBuffer();
            await shareCache.put(
              '/__share_file',
              new Response(buffer, {
                headers: {
                  'Content-Type': mediaFile.type || 'image/png',
                  'X-Notyr-Filename': mediaFile.name || 'shared-image.png',
                },
              })
            );
          } else {
            await shareCache.delete('/__share_file');
          }
        } catch {
          // Proceed to redirect even if share payload was partial
        }
        return Response.redirect('/?shared=1', 303);
      })()
    );
    return;
  }

  // Never cache API calls, Firestore requests, or non-GET requests
  if (
    event.request.method !== 'GET' ||
    url.origin !== self.location.origin ||
    url.pathname.startsWith('/api/')
  ) {
    return;
  }

  // Navigation requests: network-first with cached shell fallback for offline boot
  if (event.request.mode === 'navigate') {
    event.respondWith(
      fetch(event.request)
        .then((response) => {
          if (response && response.ok) {
            const clone = response.clone();
            caches.open(SHELL_CACHE).then((cache) => cache.put('/', clone)).catch(() => undefined);
          }
          return response;
        })
        .catch(() => caches.match('/'))
    );
    return;
  }

  // Static assets: stale-while-revalidate
  if (
    url.pathname.startsWith('/assets/') ||
    url.pathname.endsWith('.png') ||
    url.pathname.endsWith('.svg') ||
    url.pathname.endsWith('.webmanifest') ||
    url.pathname.endsWith('.js') ||
    url.pathname.endsWith('.css')
  ) {
    event.respondWith(
      caches.match(event.request).then((cached) => {
        const networkFetch = fetch(event.request)
          .then((response) => {
            if (response && response.ok) {
              const clone = response.clone();
              caches
                .open(SHELL_CACHE)
                .then((cache) => cache.put(event.request, clone))
                .catch(() => undefined);
            }
            return response;
          })
          .catch(() => cached);
        return cached || networkFetch;
      })
    );
  }
});
