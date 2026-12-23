import { ALLOWED_QUERY, matchUpstream } from './routes.mjs'

const LINGQ_ORIGIN = 'https://www.lingq.com'
const MAX_BODY_BYTES = 16 * 1024

function json(res, status, message) {
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff',
  })
  res.end(JSON.stringify({ error: message }))
}

const importKeys = new Set(['title', 'url', 'text', 'collection_title', 'level', 'save'])
const nonempty = value => typeof value === 'string' && value.trim().length > 0

function validImport(body) {
  if (!body || Object.keys(body).some(key => !importKeys.has(key))) return false
  if (!nonempty(body.title) || body.save !== true || !(body.text || body.url)) return false
  if (!Number.isInteger(body.level) || body.level < 1 || body.level > 6) return false
  if (body.collection_title !== undefined && !nonempty(body.collection_title)) return false
  if (body.text !== undefined && !nonempty(body.text)) return false
  if (body.url !== undefined) {
    if (!nonempty(body.url) || !URL.canParse(body.url)) return false
    const url = new URL(body.url)
    if (!['http:', 'https:'].includes(url.protocol) || url.username || url.password) return false
  }
  return true
}

async function readBody(req, limit) {
  const chunks = []
  let size = 0
  for await (const chunk of req) {
    size += chunk.length
    if (size > limit) throw new Error('body_too_large')
    chunks.push(chunk)
  }
  return Buffer.concat(chunks)
}

export function resolveUpstream(requestUrl, method) {
  const url = new URL(requestUrl, 'http://localhost')
  if (!url.pathname.startsWith('/api/lingq/')) return null
  const path = url.pathname.slice('/api/lingq/'.length)
  const route = matchUpstream(path, method)
  if (!route) return null

  for (const key of url.searchParams.keys()) {
    if (!ALLOWED_QUERY[route.id]?.includes(key)) return null
  }

  const target = new URL(path, `${LINGQ_ORIGIN}/`)
  for (const [key, value] of url.searchParams) {
    if (!route.query[key]?.(value)) return null
    target.searchParams.set(key, value)
  }
  return target
}

export function createLingqProxy() {
  return async function lingqProxy(req, res, next) {
    if (!req.url?.startsWith('/api/lingq/')) {
      next?.()
      return
    }

    const method = req.method ?? 'GET'
    let target
    try {
      target = resolveUpstream(req.url, method)
    } catch {
      json(res, 400, 'Invalid API request')
      return
    }
    if (!target) {
      json(res, 404, 'API route not allowed')
      return
    }

    const headers = { Accept: 'application/json' }
    const authorization = req.headers.authorization
    if (authorization) {
      if (!/^Token [A-Za-z0-9._~-]{8,512}$/.test(authorization)) {
        json(res, 400, 'Invalid authorization header')
        return
      }
      headers.Authorization = authorization
    }

    let body
    if (method === 'POST') {
      const importing = target.pathname.endsWith('/lessons/import/')
      if (importing && !authorization) {
        json(res, 401, 'Authentication required')
        return
      }
      const type = importing ? 'application/json' : 'application/x-www-form-urlencoded'
      if (req.headers['content-type']?.split(';')[0].trim().toLowerCase() !== type) {
        json(res, 415, 'Unsupported content type')
        return
      }
      try {
        body = await readBody(req, importing ? 4 * 1024 * 1024 : MAX_BODY_BYTES)
      } catch {
        json(res, 413, 'Request body is too large')
        return
      }
      if (importing) {
        try {
          const data = JSON.parse(body.toString('utf8'))
          if (!validImport(data)) throw new Error('Invalid import')
          body = JSON.stringify(data)
        } catch {
          json(res, 400, 'Invalid lesson import')
          return
        }
      }
      headers['Content-Type'] = type
    }

    try {
      const upstream = await fetch(target, {
        method,
        headers,
        body,
        redirect: 'error',
        credentials: 'omit',
        signal: AbortSignal.timeout(15_000),
      })
      const responseBody = Buffer.from(await upstream.arrayBuffer())
      const responseHeaders = {
        'Content-Type': upstream.headers.get('content-type') ?? 'application/json; charset=utf-8',
        'Cache-Control': 'no-store',
        'X-Content-Type-Options': 'nosniff',
        'Referrer-Policy': 'no-referrer',
      }
      res.writeHead(upstream.status, responseHeaders)
      res.end(responseBody)
    } catch (error) {
      console.error('LingQ proxy request failed', error)
      json(res, 502, 'LingQ request failed')
    }
  }
}
