import assert from 'node:assert/strict'
import test from 'node:test'
import { Readable } from 'node:stream'
import { createLingqProxy, resolveUpstream } from './proxy.mjs'

const prefix = '/api/lingq/'

test('allows only the core read-only LingQ routes', () => {
  assert.equal(resolveUpstream(`${prefix}api/v3/profiles/`, 'GET')?.href, 'https://www.lingq.com/api/v3/profiles/')
  assert.equal(resolveUpstream(`${prefix}api/v3/en/search/?q=hello&page_size=30`, 'GET')?.searchParams.get('q'), 'hello')
  assert.equal(resolveUpstream(`${prefix}api/v3/ja/lessons/42/sentences/`, 'GET')?.pathname, '/api/v3/ja/lessons/42/sentences/')
  assert.equal(resolveUpstream(`${prefix}api/v2/es/hints/search/?term=libro&locale=en`, 'GET')?.pathname, '/api/v2/es/hints/search/')
  assert.equal(resolveUpstream(`${prefix}api/v2/api-token-auth/`, 'POST')?.method, undefined)
})

test('rejects writes, unknown routes, unknown query keys and invalid values', () => {
  assert.equal(resolveUpstream(`${prefix}api/v2/en/cards/`, 'GET'), null)
  assert.equal(resolveUpstream(`${prefix}api/v2/en/cards/1/`, 'PATCH'), null)
  assert.equal(resolveUpstream(`${prefix}api/v3/en/lessons/1/complete/`, 'POST'), null)
  assert.equal(resolveUpstream(`${prefix}api/v3/profiles/?username=other`, 'GET'), null)
  assert.equal(resolveUpstream(`${prefix}api/v3/en/search/?q=hello&callback=alert`, 'GET'), null)
  assert.equal(resolveUpstream(`${prefix}api/v3/en/search/?page_size=1000`, 'GET'), null)
  assert.equal(resolveUpstream(`${prefix}api/v3/en/lessons/not-an-id/`, 'GET'), null)
  assert.equal(resolveUpstream('/api/other', 'GET'), null)
})

test('uses a fixed LingQ origin and rejects malformed language tags', () => {
  const target = resolveUpstream(`${prefix}api/v3/zh-cn/shelves/?suppress=true`, 'GET')
  assert.equal(target?.origin, 'https://www.lingq.com')
  assert.equal(target?.pathname, '/api/v3/zh-cn/shelves/')
  assert.equal(resolveUpstream(`${prefix}api/v3/../admin/`, 'GET'), null)
  assert.equal(resolveUpstream(`${prefix}api/v3/en%2F..%2Fadmin/`, 'GET'), null)
})

test('limits authenticated JSON imports separately from form login', async t => {
  const path = prefix + 'api/v3/en/lessons/import/'
  const login = prefix + 'api/v2/api-token-auth/'
  const valid = { title: 'Example', level: 2, text: 'a'.repeat(20000), save: true }
  assert.equal(resolveUpstream(path, 'GET'), null)
  assert.equal(resolveUpstream(path + '?q=x', 'POST'), null)
  const upstream = t.mock.method(globalThis, 'fetch', async (target, options) => {
    assert.equal(target.href, 'https://www.lingq.com/api/v3/en/lessons/import/')
    assert.equal(options.redirect, 'error')
    assert.equal(options.headers.Cookie, undefined)
    assert.deepEqual(JSON.parse(options.body), valid)
    return new Response('{}', { status: 201 })
  })
  async function send(data, url = path, type = 'application/json', token = 'Token test-token') {
    const req = Readable.from([Buffer.from(JSON.stringify(data))])
    Object.assign(req, { method: 'POST', url, headers: {
      'content-type': type, authorization: token, cookie: 'ignored',
    } })
    let code
    await createLingqProxy()(req, { writeHead(status) { code = status }, end() {} })
    return code
  }
  assert.equal(await send(valid), 201)
  assert.equal(await send(valid, login, 'application/x-www-form-urlencoded'), 413)
  assert.equal(await send(valid, login), 415)
  assert.equal(await send(valid, path, 'application/json', ''), 401)
  for (const fields of [{ source: 'x' }, { status: 2 }, { text: ' ' }, { url: 'file:///a' }, { level: 7 }]) {
    assert.equal(await send({ ...valid, ...fields }), 400)
  }
  assert.equal(await send({ ...valid, text: 'a'.repeat(4 * 1024 * 1024) }), 413)
  assert.equal(upstream.mock.callCount(), 1)
})
