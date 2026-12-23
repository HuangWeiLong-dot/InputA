import { createLingqProxy, resolveUpstream } from './proxy.mjs'

const origin = 'https://huangweilong-dot.github.io'
const proxy = createLingqProxy()

export function handlePagesRequest(req, res) {
  res.setHeader('Vary', 'Origin')
  res.setHeader('Cache-Control', 'no-store')
  if (req.url === '/health' && req.method === 'GET') {
    res.writeHead(200)
    return res.end('OK')
  }
  if (req.headers.origin !== origin) {
    res.writeHead(403)
    return res.end()
  }
  const preflight = req.method === 'OPTIONS'
  const method = preflight ? req.headers['access-control-request-method'] : req.method
  let target
  try {
    if (method === 'GET' || method === 'POST') target = resolveUpstream(req.url, method)
  } catch {
    res.writeHead(400)
    return res.end()
  }
  if (!target || !req.url.startsWith('/api/lingq/')) {
    res.writeHead(404)
    return res.end()
  }
  res.setHeader('Access-Control-Allow-Origin', origin)
  if (preflight) {
    res.setHeader('Access-Control-Allow-Methods', method)
    res.setHeader('Access-Control-Allow-Headers', 'Authorization, Content-Type')
    res.writeHead(204)
    return res.end()
  }
  return proxy(req, res)
}
