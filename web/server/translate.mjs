const YOUDDAO_ORIGIN = 'https://dict.youdao.com'
const BING_HOSTS = ['https://cn.bing.com', 'https://www.bing.com']
const USER_AGENT =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36'
const TARGETS = new Set(['zh', 'en', 'ja', 'ko'])
const LANGUAGE_CODE = /^[a-z]{2,3}(?:-[a-z0-9]{2,8})?$/
const SESSION_TTL_MS = 20 * 60 * 1000
const MAX_WORD_CHARS = 200
const MAX_BODY_BYTES = 4 * 1024

/** Cookies are kept per host so cn.bing.com and www.bing.com never share a jar. */
const cookieJar = new Map()

function jarFor(host) {
  let jar = cookieJar.get(host)
  if (!jar) {
    jar = new Map()
    cookieJar.set(host, jar)
  }
  return jar
}

function cookieHeader(host) {
  const jar = cookieJar.get(host)
  if (!jar || jar.size === 0) return undefined
  return [...jar.entries()].map(([name, value]) => `${name}=${value}`).join('; ')
}

function rememberCookies(response, requestUrl) {
  let url
  try {
    url = new URL(response.url || requestUrl)
  } catch {
    return
  }
  const headers = typeof response.headers.getSetCookie === 'function'
    ? response.headers.getSetCookie()
    : []
  const jar = jarFor(url.host)
  for (const header of headers) {
    const pair = String(header).split(';')[0].trim()
    const separator = pair.indexOf('=')
    if (separator <= 0) continue
    jar.set(pair.slice(0, separator).trim(), pair.slice(separator + 1).trim())
  }
}

function normalizeLanguage(code) {
  if (typeof code !== 'string') return null
  const value = code.trim().toLowerCase().replace(/_/g, '-')
  if (!value) return null
  const base = value.split('-')[0]
  return base || null
}

function merge(primary, secondary) {
  const first = typeof primary === 'string' && primary.trim() ? primary.trim() : null
  const second = typeof secondary === 'string' && secondary.trim() ? secondary.trim() : null
  if (!first) return second
  if (!second) return first
  if (first.includes(second) || second.includes(first)) return first
  return `${first}；${second}`
}

function senses(root, section, truncate) {
  const words = root?.[section]?.word
  if (!Array.isArray(words)) return null
  const firstWord = words[0]
  const trs = firstWord?.trs
  if (!Array.isArray(trs)) return null
  const lines = []
  for (const entry of trs) {
    if (lines.length >= 2) break
    if (!entry || typeof entry !== 'object') continue
    const pos = typeof entry.pos === 'string' ? entry.pos.trim() : ''
    const tr = entry.tr
    if (!Array.isArray(tr)) continue
    const meanings = []
    for (const item of tr) {
      if (meanings.length >= 2) break
      const i = item?.l?.i
      if (!Array.isArray(i)) continue
      let text = typeof i[0] === 'string' ? i[0].trim() : ''
      if (!text) continue
      text = text.replace(/<[^>]+>/g, '').trim()
      if (truncate) text = text.split('；')[0].trim()
      if (!text || text.startsWith('[')) continue
      text = text
        .replace(/^\d+[.、]\s*/, '')
        .replace(/。/g, '，')
        .trim()
        .replace(/[，。;；\s]+$/g, '')
      if (text && !meanings.includes(text)) meanings.push(text)
    }
    if (meanings.length > 0) {
      lines.push(pos ? `${pos} ${meanings.join('，')}` : meanings.join('，'))
    }
  }
  return lines.length > 0 ? lines.join('；') : null
}

/** Parse the Youdao jsonapi response (`ec` / `jc` / `kc` + web_trans fallback). */
export function parseYoudaoWord(root, text) {
  if (!root || typeof root !== 'object') return null
  const ec = senses(root, 'ec', true)
  if (ec) return ec
  const jc = senses(root, 'jc', false)
  if (jc) return jc
  const kc = senses(root, 'kc', false)
  if (kc) return kc

  const entries = root?.web_trans?.['web-translation']
  if (!Array.isArray(entries)) return null
  let similar = null
  for (const entry of entries) {
    if (!entry || typeof entry !== 'object') continue
    const key = typeof entry.key === 'string' ? entry.key.trim() : ''
    const value = typeof entry.trans?.[0]?.value === 'string' ? entry.trans[0].value.trim() : ''
    if (!key || !value) continue
    const sameText = key.toLowerCase() === text.toLowerCase()
    const same = entry['@same'] === true || entry['@same'] === 'true'
    if (same && sameText) return value
    if (similar == null && sameText) similar = value
  }
  return similar
}

async function youdao(text, source) {
  const le = source || 'en'
  const url = `${YOUDDAO_ORIGIN}/jsonapi?q=${encodeURIComponent(text)}&le=${encodeURIComponent(le)}&client=mobile&keyfrom=mdict.7.2.0`
  try {
    const response = await fetch(url, {
      headers: { 'User-Agent': USER_AGENT, Accept: 'application/json' },
      redirect: 'error',
      signal: AbortSignal.timeout(15_000),
    })
    if (!response.ok) return null
    const json = await response.json()
    return parseYoudaoWord(json, text)
  } catch {
    return null
  }
}

/** Parse Bing's ttranslatev3 JSON array. */
export function parseBingTranslation(body) {
  if (!body || typeof body !== 'string') return null
  try {
    const data = JSON.parse(body)
    const text = data?.[0]?.translations?.[0]?.text
    return typeof text === 'string' && text.trim() ? text.trim() : null
  } catch {
    return null
  }
}

let bingSession = null
let bingSessionPromise = null

async function refreshBingSession() {
  for (const host of BING_HOSTS) {
    const url = `${host}/translator`
    try {
      const response = await fetch(url, {
        headers: { 'User-Agent': USER_AGENT, Accept: 'text/html' },
        redirect: 'follow',
        signal: AbortSignal.timeout(15_000),
      })
      rememberCookies(response, url)
      if (!response.ok) continue
      const html = await response.text()
      const ig = /IG:"([0-9A-Fa-f]+)"/.exec(html)?.[1]
      const helper = /params_AbusePreventionHelper\s*=\s*\[(\d+),"([^"]+)",(\d+)\]/.exec(html)
      if (!ig || !helper) continue
      return {
        host: new URL(response.url || url).origin,
        ig,
        key: helper[1],
        token: helper[2],
        obtainedAt: Date.now(),
      }
    } catch {
      // Try the next fixed Bing host.
    }
  }
  return null
}

async function ensureBingSession(force = false) {
  if (!force && bingSession && Date.now() - bingSession.obtainedAt < SESSION_TTL_MS) return bingSession
  if (!force && bingSessionPromise) return bingSessionPromise
  bingSessionPromise = refreshBingSession().finally(() => {
    bingSessionPromise = null
  })
  const fresh = await bingSessionPromise
  if (fresh) bingSession = fresh
  return fresh
}

async function postBing(session, text, from, to) {
  const params = new URLSearchParams({ fromLang: from, text, to, token: session.token, key: session.key })
  let url = `${session.host}/ttranslatev3?isVertical=1&&IG=${session.ig}&IID=translator.5028.1`
  for (let attempt = 0; attempt < 2; attempt += 1) {
    const host = new URL(url).host
    const headers = {
      'User-Agent': USER_AGENT,
      'Content-Type': 'application/x-www-form-urlencoded',
      'Accept-Language': 'zh-CN,zh;q=0.9',
    }
    const cookie = cookieHeader(host)
    if (cookie) headers.Cookie = cookie
    let response
    try {
      response = await fetch(url, {
        method: 'POST',
        headers,
        body: params.toString(),
        redirect: 'manual',
        signal: AbortSignal.timeout(20_000),
      })
    } catch {
      return null
    }
    rememberCookies(response, url)
    const body = await response.text().catch(() => '')
    if (response.status === 200) return body
    if (response.status >= 300 && response.status < 400) {
      const location = response.headers.get('location')
      if (!location) return null
      url = new URL(location, url).toString()
      continue
    }
    return null
  }
  return null
}

async function bing(text, target, source) {
  const to = target === 'zh' ? 'zh-Hans' : target
  const from = !source ? 'auto-detect' : source === 'zh' ? 'zh-Hans' : source
  let session = await ensureBingSession(false)
  if (!session) return null
  let body = await postBing(session, text, from, to)
  if (!body) {
    if (bingSession === session) bingSession = null
    session = await ensureBingSession(true)
    if (!session) return null
    body = await postBing(session, text, from, to)
  }
  return parseBingTranslation(body)
}

/**
 * Translate one word the same way the Android app does:
 * Youdao only for Chinese targets, Bing always as fallback. Never accepts a URL.
 */
export async function translateWord(text, source, target) {
  const clean = typeof text === 'string' ? text.trim().replace(/\s+/g, ' ') : ''
  const sourceCode = normalizeLanguage(source)
  const targetCode = normalizeLanguage(target)
  if (!clean || !sourceCode || !targetCode || !TARGETS.has(targetCode)) return null
  if (sourceCode === targetCode) return null

  const dictionary = targetCode === 'zh' ? await youdao(clean, sourceCode) : null
  const machine = dictionary && sourceCode === 'en' ? null : await bing(clean, targetCode, sourceCode)
  const value = merge(dictionary, machine)
  if (!value || value.toLowerCase() === clean.toLowerCase()) return null
  return value
}

function validatePayload(payload) {
  if (!payload || typeof payload !== 'object' || Array.isArray(payload)) return null
  const { text, source, target } = payload
  if (typeof text !== 'string' || typeof source !== 'string' || typeof target !== 'string') return null
  if (!LANGUAGE_CODE.test(source.trim().toLowerCase()) || !LANGUAGE_CODE.test(target.trim().toLowerCase())) return null
  const clean = text.trim().replace(/\s+/g, ' ')
  if (!clean || clean.length > MAX_WORD_CHARS) return null
  const sourceCode = normalizeLanguage(source)
  const targetCode = normalizeLanguage(target)
  if (!sourceCode || !targetCode || !TARGETS.has(targetCode)) return null
  return { text: clean, source: sourceCode, target: targetCode }
}

function json(res, status, payload) {
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'X-Content-Type-Options': 'nosniff',
  })
  res.end(JSON.stringify(payload))
}

async function readJsonBody(req) {
  const chunks = []
  let size = 0
  for await (const chunk of req) {
    size += chunk.length
    if (size > MAX_BODY_BYTES) {
      const error = new Error('too_large')
      error.code = 'too_large'
      throw error
    }
    chunks.push(chunk)
  }
  return JSON.parse(Buffer.concat(chunks).toString('utf8'))
}

/** Middleware for POST /api/translate: fixed providers, no arbitrary upstream URL. */
export function createTranslationProxy() {
  return async function translationProxy(req, res, next) {
    let pathname
    try {
      pathname = new URL(req.url ?? '/', 'http://localhost').pathname
    } catch {
      pathname = ''
    }
    if (pathname !== '/api/translate' && pathname !== '/api/translate/') {
      next?.()
      return
    }
    if (req.method !== 'POST') {
      json(res, 405, { error: 'Method not allowed' })
      return
    }
    if (!/^application\/json(?:;|$)/i.test(req.headers['content-type'] ?? '')) {
      json(res, 415, { error: 'Unsupported content type' })
      return
    }
    let payload
    try {
      payload = await readJsonBody(req)
    } catch (error) {
      const tooLarge = error?.code === 'too_large'
      json(res, tooLarge ? 413 : 400, { error: tooLarge ? 'Request body is too large' : 'Invalid JSON' })
      return
    }
    const input = validatePayload(payload)
    if (!input) {
      json(res, 400, { error: 'Invalid translation request' })
      return
    }
    let translation = null
    try {
      translation = await translateWord(input.text, input.source, input.target)
    } catch {
      translation = null
    }
    json(res, 200, { translation })
  }
}
