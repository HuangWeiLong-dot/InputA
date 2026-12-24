import test from 'node:test'
import assert from 'node:assert/strict'
import { createServer } from 'node:http'
import { handlePagesRequest } from './pages.mjs'

test('permits only the Pages origin and allowlisted methods on Render', async t => {
  const server = createServer(handlePagesRequest)
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  t.after(() => server.close())
  const base = 'http://127.0.0.1:' + server.address().port
  const url = base + '/api/lingq/api/v3/profiles/'
  const origin = 'https://huangweilong-dot.github.io'
  const options = (method, site = origin) => ({
    method: 'OPTIONS',
    headers: { Origin: site, 'Access-Control-Request-Method': method },
  })
  const allowed = await fetch(url, options('GET'))
  assert.equal(allowed.status, 204)
  assert.equal(allowed.headers.get('access-control-allow-origin'), origin)
  assert.equal(allowed.headers.has('access-control-allow-credentials'), false)
  assert.equal((await fetch(url, options('POST'))).status, 404)
  assert.equal((await fetch(url, options('GET', origin + '.example.org'))).status, 403)
  assert.equal((await fetch(url)).status, 403)
  assert.equal((await fetch(base + '/health')).status, 200)
  const invalid = await fetch(url, { headers: { Origin: origin, Authorization: 'invalid' } })
  assert.equal(invalid.status, 400)
  assert.equal(invalid.headers.get('access-control-allow-origin'), origin)
})

test('exposes the translation route on Render only to the Pages origin', async t => {
  const server = createServer(handlePagesRequest)
  await new Promise(resolve => server.listen(0, '127.0.0.1', resolve))
  t.after(() => server.close())
  const base = 'http://127.0.0.1:' + server.address().port
  const url = base + '/api/translate'
  const origin = 'https://huangweilong-dot.github.io'
  const preflight = (method, site = origin) => ({
    method: 'OPTIONS',
    headers: { Origin: site, 'Access-Control-Request-Method': method, 'Access-Control-Request-Headers': 'content-type' },
  })
  const allowed = await fetch(url, preflight('POST'))
  assert.equal(allowed.status, 204)
  assert.equal(allowed.headers.get('access-control-allow-origin'), origin)
  assert.equal(allowed.headers.get('access-control-allow-methods'), 'POST')
  assert.match(allowed.headers.get('access-control-allow-headers') ?? '', /Content-Type/i)
  assert.equal((await fetch(url, preflight('GET'))).status, 404)
  assert.equal((await fetch(url, { method: 'POST', headers: { 'Content-Type': 'application/json' }, body: '{}' })).status, 403)
  const wrongType = await fetch(url, {
    method: 'POST',
    headers: { Origin: origin, 'Content-Type': 'text/plain' },
    body: '{}',
  })
  assert.equal(wrongType.status, 415)
  assert.equal(wrongType.headers.get('access-control-allow-origin'), origin)
  const invalid = await fetch(url, {
    method: 'POST',
    headers: { Origin: origin, 'Content-Type': 'application/json' },
    body: '{',
  })
  assert.equal(invalid.status, 400)
  assert.equal(invalid.headers.get('access-control-allow-origin'), origin)
})
