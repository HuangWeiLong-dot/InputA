// 只存本次构建的静态资源；账号请求和课程数据不进入 Cache Storage。
const prefix = 'inputa-shell-' + self.registration.scope + '-'
const version = prefix + '__BUILD__'
const files = __FILES__.map((name) => new URL(name, self.registration.scope).href)
const index = new URL('index.html', self.registration.scope).href

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches
      .open(version)
      .then((cache) => cache.addAll(files.map((url) => new Request(url, { cache: 'reload' })))),
  )
})
self.addEventListener('activate', (event) => {
  event.waitUntil(
    (async () => {
      for (const key of await caches.keys())
        if (key.startsWith(prefix) && key !== version) await caches.delete(key)
      await self.clients.claim()
    })(),
  )
})
self.addEventListener('fetch', (event) => {
  const { request } = event
  if (request.method !== 'GET' || !request.url.startsWith(self.registration.scope)) return
  const path = request.url.slice(self.registration.scope.length)
  if (path.startsWith('api/')) return
  if (request.mode === 'navigate' && /^(offline(?:\/|$)|$|\?|login(?:[/?]|$))/.test(path)) {
    event.respondWith(fetch(request).catch(async () => (await caches.open(version)).match(index)))
  } else if (files.includes(request.url)) {
    event.respondWith(
      caches.open(version).then(async (cache) => (await cache.match(request)) || fetch(request)),
    )
  }
})
