import { expect, test, type Page } from '@playwright/test'

const lesson = {
  id: 1,
  title: 'A small beginning',
  description: 'A short lesson for testing.',
  collection: { id: 7, title: 'Starter stories' },
  image: null,
  audio: null,
  level: 1,
  duration: 90,
}

const searchLesson = { ...lesson, id: 2, title: 'Search result' }

async function mockLingq(page: Page, options: { multilingual?: boolean; searchDelayMs?: number } = {}) {
  const methods: string[] = []
  page.on('request', (request) => {
    if (new URL(request.url()).pathname.startsWith('/api/lingq/')) methods.push(request.method())
  })
  await page.route('**/api/lingq/**', async (route) => {
    const request = route.request()
    const url = new URL(request.url())
    const path = url.pathname.replace('/api/lingq', '')
    const json = (body: unknown, status = 200) => route.fulfill({
      status,
      contentType: 'application/json',
      body: JSON.stringify(body),
    })
    if (path === '/api/v2/api-token-auth/' && request.method() === 'POST') return json({ token: 'test-token' })
    if (path === '/api/v3/profiles/') return json({ username: 'reader', display_name: 'Reader', language: { code: 'en' } })
    if (path === '/api/v2/languages/') return json({ results: options.multilingual ? [
      { code: 'en', title: 'English', is_active: true, level: 1 },
      { code: 'es', title: 'Spanish', is_active: false, level: 2 },
    ] : [{ code: 'en', title: 'English', is_active: true }] })
    if (/^\/api\/v3\/[^/]+\/shelves\/$/.test(path)) return json({ sections: [{ title: 'Continue learning', lessons: [lesson] }] })
    if (/^\/api\/v3\/[^/]+\/providers\/$/.test(path)) return json({ results: [{ id: 'lingq', title: 'LingQ' }] })
    if (/^\/api\/v3\/[^/]+\/search\/$/.test(path)) {
      if (options.searchDelayMs) await new Promise((resolve) => setTimeout(resolve, options.searchDelayMs))
      return json({ results: [searchLesson] })
    }
    if (path === '/api/v3/en/lessons/1/text/') return json({ text: 'Hello world.\nReading is fun.' })
    if (path === '/api/v3/en/lessons/1/sentences/') return json({ results: [
      { index: 9, text: 'Hello world.' },
      { index: 3, text: 'Reading is fun.' },
    ] })
    if (path === '/api/v3/en/lessons/1/') return json(lesson)
    if (path === '/api/v2/en/hints/search/') {
      const term = url.searchParams.get('term')?.toLowerCase()
      return json({ results: [{ text: term === 'hello' ? 'a greeting' : 'the process of understanding text', locale: 'en' }] })
    }
    return json({ detail: 'Not found' }, 404)
  })
  return methods
}

async function signIn(page: Page) {
  await page.goto('/login')
  await page.getByLabel('Username').fill('reader')
  await page.getByLabel('Password').fill('not-a-real-password')
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Continue learning', exact: true })).toBeVisible()
}

for (const zh of [false, true]) {
  test('responsive reader keeps long sentences and word panels reachable ' + (zh ? 'zh' : 'en'), async ({ page }) => {
    await page.addInitScript(lang => localStorage.setItem('inputa.preferences', JSON.stringify({ appLanguage: lang, fontScale: 1.35 })), zh ? 'zh' : 'en')
    await mockLingq(page)
    const long = 'Hello ' + 'hello '.repeat(90) + 'x'.repeat(120) + '.'
    await page.route('**/lessons/1/sentences/', route => route.fulfill({ json: [{ text: long }, { text: 'Next.' }] }))
    await page.goto('/login')
    await page.getByLabel(zh ? '用户名' : 'Username').fill('reader')
    await page.getByLabel(zh ? '密码' : 'Password').fill('not-a-real-password')
    await page.getByRole('button', { name: zh ? '登录' : 'Sign in', exact: true }).click()
    await page.getByRole('link', { name: zh ? '打开课程' : 'Open lesson' }).click()
    await page.getByRole('link', { name: zh ? '开始阅读' : 'Start reading' }).click()
    const body = page.locator('.reader-body')
    for (const width of [1280, 360]) {
      await page.setViewportSize({ width, height: 640 })
      await expect(body).toBeVisible()
      await expect.poll(() => body.evaluate(el => el.scrollWidth <= el.clientWidth && el.scrollHeight > el.clientHeight)).toBe(true)
      await body.getByRole('button', { name: 'Hello', exact: true }).first().click()
      const dialog = page.getByRole('dialog')
      await expect(dialog).toBeVisible()
      expect(await dialog.evaluate(el => el.scrollWidth <= el.clientWidth)).toBe(true)
      await page.keyboard.press('Escape')
    }
  })
}

test('completes the local reading, vocabulary and review loop without write APIs', async ({ page }) => {
  const methods = await mockLingq(page)
  await signIn(page)
  await page.getByRole('link', { name: 'Open lesson' }).click()
  await expect(page.getByRole('heading', { name: lesson.title })).toBeVisible()
  await page.getByRole('link', { name: 'Start reading' }).click()
  await expect(page.getByRole('button', { name: /^hello$/i })).toBeVisible()

  await page.getByRole('button', { name: /^hello$/i }).click()
  const helloDialog = page.getByRole('dialog', { name: /^hello$/i })
  await expect(helloDialog.getByText('a greeting')).toBeVisible()
  await helloDialog.getByRole('button', { name: 'Known', exact: true }).click()
  await expect(helloDialog).toBeHidden()

  await page.getByRole('button', { name: 'world', exact: true }).click()
  const worldDialog = page.getByRole('dialog', { name: 'world' })
  await expect(worldDialog.getByText('the process of understanding text')).toBeVisible()
  await worldDialog.getByRole('button', { name: 'Close', exact: true }).click()

  await page.getByRole('link', { name: 'Back', exact: true }).click()
  await page.getByRole('link', { name: 'Vocabulary', exact: true }).click()
  await expect(page.getByRole('button', { name: /hello/ })).toBeVisible()
  await expect(page.getByRole('button', { name: /world/ })).toBeVisible()
  await page.getByRole('link', { name: 'Review', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'world', exact: true })).toBeVisible()
  await page.getByRole('button', { name: 'Show meaning' }).click()
  await expect(page.getByText('the process of understanding text')).toBeVisible()
  await page.getByRole('button', { name: 'I remembered' }).click()
  await expect(page.getByRole('heading', { name: 'Review complete' })).toBeVisible()

  const storage = await page.evaluate(() => ({
    local: { ...localStorage },
    session: { ...sessionStorage },
  }))
  expect(JSON.stringify(storage)).not.toContain('test-token')
  expect(methods.filter((method) => method !== 'GET')).toEqual(['POST'])
})

for (const zh of [false, true]) {
  test('responsive Home distinguishes shelf errors and wraps long lesson titles ' + (zh ? 'zh' : 'en'), async ({ page }) => {
    await page.addInitScript(lang => localStorage.setItem('inputa.preferences', JSON.stringify({ appLanguage: lang, fontScale: 1.35 })), zh ? 'zh' : 'en')
    await mockLingq(page)
    let failed = true
    const title = 'Long'.repeat(30)
    await page.route('**/en/shelves/**', route => failed
      ? route.fulfill({ status: 503, json: {} })
      : route.fulfill({ json: { sections: [{ title: 'Recent', lessons: [{ ...lesson, title }] }] } }))
    await page.goto('/login')
    await page.getByLabel(zh ? '用户名' : 'Username').fill('reader')
    await page.getByLabel(zh ? '密码' : 'Password').fill('not-a-real-password')
    await page.getByRole('button', { name: zh ? '登录' : 'Sign in', exact: true }).click()
    await expect(page.getByRole('alert')).toBeVisible()
    await expect(page.locator('.empty-state')).toHaveCount(0)
    failed = false
    await page.getByRole('button', { name: zh ? '重试' : 'Try again' }).click()
    await expect(page.locator('.continue-content h2')).toHaveText(title)
    for (const width of [1280, 360]) {
      await page.setViewportSize({ width, height: 700 })
      await expect(page.getByRole('link', { name: zh ? '打开课程' : 'Open lesson' })).toBeVisible()
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true)
    }
  })
}

test('keeps the login and navigation usable on a mobile viewport', async ({ page }) => {
  await page.setViewportSize({ width: 390, height: 844 })
  await mockLingq(page)
  await signIn(page)
  await expect(page.getByRole('navigation', { name: 'Primary' })).toBeVisible()
  await expect(page.getByRole('link', { name: 'Explore', exact: true })).toBeVisible()
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth > window.innerWidth)
  expect(overflow).toBe(false)
  await page.getByRole('link', { name: 'Settings', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Settings', exact: true })).toBeVisible()
  await page.getByRole('link', { name: 'Explore', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Explore', exact: true })).toBeVisible()
})

for (const zh of [false, true]) {
  test('responsive Explore retries a failed fallback without an empty prompt ' + (zh ? 'zh' : 'en'), async ({ page }) => {
    await page.addInitScript(lang => localStorage.setItem('inputa.preferences', JSON.stringify({ appLanguage: lang, fontScale: 1.35 })), zh ? 'zh' : 'en')
    await mockLingq(page)
    await page.route('**/en/shelves/**', route => route.fulfill({ json: [] }))
    await page.route('**/en/providers/**', route => route.fulfill({ json: [{ id: 'source', title: 'Long'.repeat(30) }] }))
    let failed = true
    await page.route('**/en/search/**', route => failed
      ? route.fulfill({ status: 503, json: {} })
      : route.fulfill({ json: [lesson] }))
    await page.goto('/login')
    await page.getByLabel(zh ? '用户名' : 'Username').fill('reader')
    await page.getByLabel(zh ? '密码' : 'Password').fill('not-a-real-password')
    await page.getByRole('button', { name: zh ? '登录' : 'Sign in', exact: true }).click()
    await page.getByRole('link', { name: zh ? '发现' : 'Explore', exact: true }).click()
    await expect(page.getByRole('alert')).toBeVisible()
    await expect(page.locator('.empty-state')).toHaveCount(0)
    failed = false
    await page.getByRole('button', { name: zh ? '重试' : 'Try again' }).click()
    await expect(page.getByText(lesson.title)).toBeVisible()
    for (const width of [1280, 360]) {
      await page.setViewportSize({ width, height: 700 })
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true)
    }
  })
}

test('applies a provider filter without a text query', async ({ page }) => {
  const searches: URL[] = []
  page.on('request', (request) => {
    const url = new URL(request.url())
    if (url.pathname === '/api/lingq/api/v3/en/search/') searches.push(url)
  })
  await mockLingq(page)
  await signIn(page)
  await page.getByRole('link', { name: 'Explore', exact: true }).click()
  await page.getByRole('button', { name: 'LingQ', exact: true }).click()
  await expect.poll(() => searches.length).toBe(1)
  expect(searches[0].searchParams.get('q')).toBeNull()
  expect(searches[0].searchParams.get('provider')).toBe('lingq')
})

test('renders shelf sections instead of flattening the library', async ({ page }) => {
  await mockLingq(page)
  await signIn(page)
  await page.getByRole('link', { name: 'Explore', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'Browse lessons', exact: true })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Continue learning', exact: true })).toBeVisible()
  await expect(page.getByRole('heading', { name: lesson.title, exact: true })).toBeVisible()
})

test('keeps previous search results visible while the next query loads', async ({ page }) => {
  await mockLingq(page, { searchDelayMs: 500 })
  await signIn(page)
  await page.getByRole('link', { name: 'Explore', exact: true }).click()
  const search = page.getByRole('searchbox', { name: 'Search', exact: true })
  await search.fill('first')
  await page.getByRole('button', { name: 'Search', exact: true }).click()
  await expect(page.getByRole('heading', { name: searchLesson.title, exact: true })).toBeVisible()

  await search.fill('second')
  await page.getByRole('button', { name: 'Search', exact: true }).click()
  await expect(page.getByRole('status')).toHaveText('Updating results…')
  await expect(page.getByRole('heading', { name: searchLesson.title, exact: true })).toBeVisible()
  await expect(page.getByRole('status')).toBeHidden()
})

test('shows a useful provider empty state and can return to browsing', async ({ page }) => {
  await mockLingq(page)
  await signIn(page)
  await page.getByRole('link', { name: 'Explore', exact: true }).click()
  await page.route('**/api/lingq/api/v3/en/search/**', (route) => route.fulfill({
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({ results: [] }),
  }))
  await page.getByRole('button', { name: 'LingQ', exact: true }).click()
  const empty = page.locator('.empty-state')
  await expect(empty.getByText('No lessons from this provider yet. Try another provider.')).toBeVisible()
  await empty.getByRole('button', { name: 'All providers' }).click()
  await expect(page.getByRole('heading', { name: 'Continue learning', exact: true })).toBeVisible()
})

test('resets Explore filters when the learning language changes', async ({ page }) => {
  const searches: URL[] = []
  page.on('request', (request) => {
    const url = new URL(request.url())
    if (url.pathname.endsWith('/search/')) searches.push(url)
  })
  await mockLingq(page, { multilingual: true })
  await signIn(page)
  await page.getByRole('link', { name: 'Explore', exact: true }).click()
  await page.getByRole('searchbox', { name: 'Search', exact: true }).fill('hello')
  await page.getByRole('button', { name: 'Search', exact: true }).click()
  await page.getByRole('button', { name: 'LingQ', exact: true }).click()
  await expect.poll(() => searches.length).toBe(2)

  await page.getByLabel('Learning language').selectOption('es')
  await expect(page.getByRole('searchbox', { name: 'Search', exact: true })).toHaveValue('')
  await expect(page.getByRole('button', { name: 'All providers', exact: true })).toHaveAttribute('aria-pressed', 'true')
  await expect(page.getByRole('heading', { name: 'Browse lessons', exact: true })).toBeVisible()
  await expect(page.getByRole('heading', { name: 'Continue learning', exact: true })).toBeVisible()
  expect(searches.some((url) => url.pathname.includes('/es/'))).toBe(false)
})

test('localizes Explore empty states in Chinese', async ({ page }) => {
  await page.addInitScript(() => localStorage.setItem('inputa.preferences', JSON.stringify({ appLanguage: 'zh' })))
  await mockLingq(page)
  await page.goto('/login')
  await page.getByLabel('用户名').fill('reader')
  await page.getByLabel('密码').fill('not-a-real-password')
  await page.getByRole('button', { name: '登录', exact: true }).click()
  await expect(page.getByRole('heading', { name: '继续学习', exact: true })).toBeVisible()
  await page.getByRole('link', { name: '发现', exact: true }).click()
  await expect(page.getByRole('heading', { name: '浏览课程', exact: true })).toBeVisible()
  await page.route('**/api/lingq/api/v3/en/search/**', (route) => route.fulfill({
    status: 200,
    contentType: 'application/json',
    body: JSON.stringify({ results: [] }),
  }))
  await page.getByRole('button', { name: 'LingQ', exact: true }).click()
  await expect(page.getByText('该来源暂无课程，试试其他来源。')).toBeVisible()
})

test('isolates playlists and local lessons and reads negative IDs offline', async ({ page, context }) => {
  await mockLingq(page, { multilingual: true })
  await signIn(page)
  await page.route('**/en/lessons/1/', route => route.fulfill({ json: { ...lesson, audio: 'https://example.org/audio.mp3' } }))
  await page.getByRole('link', { name: 'Open lesson' }).click()
  await page.getByRole('button', { name: 'Add to playlist' }).click()
  await expect(page.getByRole('button', { name: 'In playlist' })).toBeVisible()
  const library = page.getByRole('link', { name: 'Lessons', exact: true })
  await library.click()
  await page.getByRole('button', { name: 'New local lesson' }).click()
  await page.getByPlaceholder('Lesson title').fill('My local story')
  await page.getByRole('textbox', { name: 'Text', exact: true }).fill('Hello there. Another sentence!')
  await page.getByRole('button', { name: 'Save lesson' }).click()
  const local = page.getByRole('link', { name: 'My local story' })
  await expect(local).toHaveAttribute('href', '/lesson/-1')
  await page.getByLabel('Learning language').selectOption('es')
  await expect(page.getByText('No local lessons yet.')).toBeVisible()
  await expect(page.getByText(lesson.title)).toHaveCount(0)
  await page.getByLabel('Learning language').selectOption('en')
  await expect(page.getByText(lesson.title)).toBeVisible()
  await page.getByRole('button', { name: 'Remove from playlist' }).click()
  await expect(page.getByText('Your playlist is empty.', { exact: false })).toBeVisible()
  await context.setOffline(true)
  await local.click()
  await page.getByRole('link', { name: 'Start reading' }).click()
  await expect(page.getByRole('button', { name: /^hello$/i })).toBeVisible()
  await page.getByRole('link', { name: 'Back' }).click()
  await library.click()
  page.once('dialog', dialog => dialog.accept())
  await page.getByRole('button', { name: 'Delete', exact: true }).click()
  await expect(local).toHaveCount(0)
})

test('imports text without a LingQ write and looks up only the tapped word', async ({ page }) => {
  await mockLingq(page)
  await signIn(page)
  const calls: string[] = []
  page.on('request', request => {
    if (request.url().includes('/api/lingq/')) calls.push(request.method() + ' ' + request.url())
  })
  const library = page.getByRole('link', { name: 'Lessons', exact: true })
  await library.click()
  await page.getByRole('link', { name: 'Import lesson' }).click()
  await page.getByLabel('Title', { exact: true }).fill('Private text')
  await page.getByLabel('Text', { exact: true }).fill('Hello secret document.')
  await page.getByRole('button', { name: 'Import and read' }).click()
  await expect(page).toHaveURL(/reader\/-1$/)
  await page.getByRole('button', { name: /^hello$/i }).click()
  await expect(page.getByText('a greeting')).toBeVisible()
  await page.keyboard.press('Escape')
  await page.getByRole('link', { name: 'Back' }).click()
  await library.click()
  await expect(page.getByRole('link', { name: 'Private text' })).toHaveCount(2)
  await page.getByRole('button', { name: 'Remove from history' }).click()
  await expect(page.getByRole('link', { name: 'Private text' })).toHaveCount(1)
  expect(calls).toHaveLength(1)
  expect(calls[0]).toMatch(/^GET .*hints\/search\/\?term=hello&/i)
  expect(calls[0]).not.toContain('secret')
})

test('previews safe article text and local files without loading embedded content', async ({ page }) => {
  await mockLingq(page)
  await signIn(page)
  await page.setViewportSize({ width: 375, height: 812 })
  await page.getByRole('link', { name: 'Lessons', exact: true }).click()
  await page.getByRole('link', { name: 'Import lesson' }).click()
  const requests: string[] = []
  await page.route('https://example.org/**', route => {
    const request = route.request()
    requests.push(request.url())
    expect(request.headers().authorization).toBeUndefined()
    expect(request.headers().referer).toBeUndefined()
    return route.fulfill({
      contentType: 'text/html',
      headers: { 'Access-Control-Allow-Origin': '*' },
      body: '<title>News</title><nav>Menu</nav><article><p>Hello!</p><script>alert(1)</script><img src="https://example.org/pixel"><p>World.</p></article>',
    })
  })
  await page.getByLabel('Source URL').fill('https://example.org/article')
  await page.getByRole('button', { name: 'Read URL' }).click()
  await expect(page.getByLabel('Title', { exact: true })).toHaveValue('News')
  const text = page.getByRole('textbox', { name: 'Text', exact: true })
  await expect(text).toHaveValue('Hello!\n\nWorld.')
  await page.getByRole('button', { name: 'Clear text' }).click()
  await page.getByLabel('Load file').setInputFiles({ name: 'Story.md', mimeType: 'text/markdown', buffer: Buffer.from('Local file.') })
  await expect(text).toHaveValue('Local file.')
  await page.getByRole('button', { name: 'Import and read' }).click()
  await expect(page.getByRole('button', { name: /^local$/i })).toBeVisible()
  expect(requests).toEqual(['https://example.org/article'])
})


async function signInLocalized(page: Page, zh: boolean) {
  await page.goto('/login')
  await page.getByLabel(zh ? '用户名' : 'Username').fill('reader')
  await page.getByLabel(zh ? '密码' : 'Password').fill('not-a-real-password')
  await page.getByRole('button', { name: zh ? '登录' : 'Sign in', exact: true }).click()
  await expect(page.getByRole('heading', { name: zh ? '继续学习' : 'Continue learning', exact: true })).toBeVisible()
}

async function addLocalWords(page: Page, words: Array<[string, number]>) {
  await page.evaluate(async (entries) => {
    const db = await new Promise<IDBDatabase>((resolve, reject) => {
      const request = indexedDB.open('inputa-web')
      request.onsuccess = () => resolve(request.result)
      request.onerror = () => reject(request.error)
    })
    await new Promise<void>((resolve, reject) => {
      const tx = db.transaction('words', 'readwrite')
      for (const [term, status] of entries) {
        tx.objectStore('words').put({ language: 'en', term, status, updatedAt: new Date().toISOString() })
      }
      tx.oncomplete = () => resolve()
      tx.onerror = () => reject(tx.error)
    })
    db.close()
  }, words)
}

for (const zh of [false, true]) {
  test('refines Stats layout and interaction states ' + (zh ? 'zh' : 'en'), async ({ page }) => {
    await page.addInitScript(lang => localStorage.setItem('inputa.preferences', JSON.stringify({ appLanguage: lang, dailyGoal: 5 })), zh ? 'zh' : 'en')
    await mockLingq(page)
    await page.setViewportSize({ width: 1280, height: 800 })
    await signInLocalized(page, zh)
    await page.getByRole('link', { name: zh ? '统计' : 'Stats', exact: true }).click()

    await expect(page.getByRole('heading', { name: zh ? '还没有学习记录' : 'No progress yet', exact: true })).toBeVisible()
    await expect(page.getByRole('link', { name: zh ? '去找课程' : 'Find a lesson', exact: true })).toBeVisible()
    await expect(page.locator('.stats-page .stat-card')).toHaveCount(0)
    expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true)

    await addLocalWords(page, [['alpha', 0], ['beta', 0], ['gamma', 0]])
    await page.reload()
    await signInLocalized(page, zh)
    await page.getByRole('link', { name: zh ? '统计' : 'Stats', exact: true }).click()
    await expect(page.getByRole('progressbar', { name: zh ? '每日目标' : 'Daily goal', exact: true })).toHaveAttribute('aria-valuenow', '3')
    await expect(page.getByText(zh ? '今日目标已达成' : 'Daily goal reached', { exact: true })).toHaveCount(0)
    await expect(page.locator('.stats-page .stat-card').nth(0).locator('strong')).toContainText('3')

    await addLocalWords(page, [['delta', 1], ['epsilon', -1]])
    await page.reload()
    await signInLocalized(page, zh)
    await page.getByRole('link', { name: zh ? '统计' : 'Stats', exact: true }).click()
    const progress = page.getByRole('progressbar', { name: zh ? '每日目标' : 'Daily goal', exact: true })
    await expect(progress).toHaveAttribute('aria-valuenow', '5')
    await expect(page.getByText(zh ? '今日目标已达成' : 'Daily goal reached', { exact: true })).toBeVisible()
    await expect(page.locator('.stats-page .stat-card')).toHaveCount(3)
    await expect(page.locator('.stats-page .stat-card').nth(0).locator('strong')).toContainText('3')
    await expect(page.locator('.stats-page .stat-card').nth(1).locator('strong')).toContainText('1')
    await expect(page.locator('.stats-page .stat-card').nth(2).locator('strong')).toContainText('1')

    for (const width of [1280, 360]) {
      await page.setViewportSize({ width, height: 760 })
      expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true)
      expect(await page.locator('.stats-page .stat-card').evaluateAll(cards => cards.every(card => card.scrollWidth <= card.clientWidth))).toBe(true)
      if (width === 360) {
        const tops = await page.locator('.stats-page .stat-card').evaluateAll(cards => cards.map(card => Math.round(card.getBoundingClientRect().top)))
        expect(new Set(tops).size).toBe(3)
      }
    }
  })
}

test('Stats offers a retry when local storage fails', async ({ page }) => {
  await page.addInitScript(() => {
    const original = indexedDB.open.bind(indexedDB)
    const restore = window as unknown as { __restoreIndexedDB?: () => void }
    restore.__restoreIndexedDB = () => {
      indexedDB.open = original
    }
    indexedDB.open = () => {
      throw new DOMException('Storage blocked for test', 'InvalidStateError')
    }
  })
  await mockLingq(page)
  await signIn(page)
  await page.getByRole('link', { name: 'Stats', exact: true }).click()
  await expect(page.getByRole('alert')).toContainText('Could not load your progress from this browser.')
  await page.evaluate(() => {
    (window as unknown as { __restoreIndexedDB?: () => void }).__restoreIndexedDB?.()
  })
  await page.getByRole('button', { name: 'Try again', exact: true }).click()
  await expect(page.getByRole('heading', { name: 'No progress yet', exact: true })).toBeVisible()
})