import { zipSync, strToU8, unzipSync, strFromU8 } from 'fflate'
import { readFile } from 'node:fs/promises'
import { expect, test } from '@playwright/test'

test('reports upstream outages separately from invalid credentials', async ({ page }) => {
  await page.route('**/api/lingq/**', (route) => route.fulfill({ status: 502 }))
  await page.goto('/login')
  await page.getByLabel('Username').fill('reader')
  await page.getByLabel('Password').fill('example')
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await expect(page.getByRole('alert')).toContainText('could not reach LingQ')
  await page.getByRole('link', { name: 'Continue offline' }).click()
  await expect(page.getByText('Your library, on this device.')).toBeVisible()
})

test('imports, annotates and reviews offline without contacting services', async ({ page, context }) => {
  const api: string[] = []
  page.on('request', (r) => {
    if (new URL(r.url()).pathname.startsWith('/api/')) api.push(r.url())
  })
  await page.goto('/')
  await page.getByRole('link', { name: 'Read offline' }).click()
  await expect(page.getByRole('link', { name: 'Explore' })).toHaveCount(0)
  await page.getByRole('link', { name: 'Import lesson' }).click()
  await context.setOffline(true)
  await page.getByLabel('Title', { exact: true }).fill('Nightfall')
  await page.getByLabel('Text', { exact: true }).fill('The last rays linger.')
  await page.getByRole('button', { name: 'Import and read' }).click()
  await page.getByRole('button', { name: 'linger', exact: true }).click()
  await page.getByLabel('Your note').fill('Stay a little longer')
  await page.getByRole('button', { name: 'Save note' }).click()
  await expect(page.getByText('Saved on this device.')).toBeVisible()
  await page.keyboard.press('Escape')
  await page.getByRole('link', { name: 'Back' }).click()
  await page.getByRole('link', { name: 'Review', exact: true }).click()
  await page.getByText('Show meaning').click()
  await expect(page.getByText('Stay a little longer')).toBeVisible()
  await page.getByLabel('Learning language').selectOption('es')
  await expect(page.getByText('linger', { exact: true })).toHaveCount(0)
  await context.setOffline(false)
  await page.goto('/offline/reader/1')
  await expect(page).toHaveURL(/offline\/lessons/)
  expect(api).toEqual([])
})

test('previews Android archives, skips duplicates and keeps personal notes', async ({ page }) => {
  await page.goto('/offline/settings')
  const input = page.getByLabel(/Preview backup/)
  const lesson = {
    version: 1,
    title: 'Android story',
    language: 'en',
    text: 'Light returns.',
    words: [],
    analyses: [],
    hasAudio: false,
  }
  const file = {
    name: 'reading.zip',
    mimeType: 'application/zip',
    buffer: Buffer.from(zipSync({ 'lesson.json': strToU8(JSON.stringify(lesson)) })),
  }
  for (let i = 0; i < 2; i++) {
    await input.setInputFiles(file)
    await expect(page.getByText(/1 lessons · Android story/)).toBeVisible()
    await page.getByRole('button', { name: 'Import backup' }).click()
    await expect(page.getByText(/Import complete/)).toBeVisible()
  }
  const records = {
    version: 1,
    language: 'en',
    levels: { light: 2 },
    notes: { light: 'Brightness' },
    groups: [
      [
        { language: 'en', term: 'light' },
        { language: 'es', term: 'luz' },
      ],
    ],
  }
  const upload = (data: unknown) =>
    input.setInputFiles({
      name: 'words.json',
      mimeType: 'application/json',
      buffer: Buffer.from(JSON.stringify(data)),
    })
  await upload({ ...records, language: 'es' })
  await expect(page.getByText(/Check the language/)).toBeVisible()
  for (const note of ['Brightness', 'Do not overwrite']) {
    await upload({ ...records, notes: { light: note } })
    await page.getByRole('button', { name: 'Import backup' }).click()
    await expect(page.getByText(/Import complete/)).toBeVisible()
  }
  async function download(name: string) {
    const [item] = await Promise.all([
      page.waitForEvent('download'),
      page.getByRole('button', { name }).click(),
    ])
    return readFile(await item.path())
  }
  expect(JSON.parse((await download('Export learning records')).toString())).toEqual(records)
  const archive = unzipSync(await download('Export lessons'))
  expect(JSON.parse(strFromU8(archive['library.json'])).lessons).toHaveLength(1)
  await page.getByRole('link', { name: 'Lessons', exact: true }).click()
  await page.getByText('Android story').click()
  await page.getByText('Start reading').click()
  await page.getByRole('button', { name: 'Light', exact: true }).click()
  await expect(page.getByLabel('Your note')).toHaveValue('Brightness')
  await page.getByText('Linked words (1)').click()
  await expect(page.getByText('ES · luz')).toBeVisible()
})

test('keeps account words and lessons out of guest sessions',async({page})=>{
 await page.goto('/offline/import')
 await page.getByLabel('Title',{exact:true}).fill('Private guest story')
 await page.getByLabel('Text',{exact:true}).fill('Guest words.')
 await page.getByText('Import and read').click()
 await page.getByRole('button',{name:'Guest',exact:true}).click()
 await page.getByLabel('Your note').fill('Private note')
 await page.getByText('Save note').click()
 await page.getByText('Saved on this device.').waitFor()
 await page.route('**/api/lingq/**',route=>{
 const url=route.request().url()
 const json=url.includes('api-token-auth')?{token:'account-test'}:url.includes('profiles')?{username:'tester',language:{code:'en'}}:{results:[]}
 return route.fulfill({json})
 })
 await page.goto('/login')
 await page.getByLabel('Username').fill('tester')
 await page.getByLabel('Password').fill('example')
 await page.getByRole('button',{name:'Sign in',exact:true}).click()
 await page.getByRole('link',{name:'Lessons',exact:true}).click()
 await expect(page.getByText('Private guest story')).toHaveCount(0)
 await page.getByRole('link',{name:'Vocabulary',exact:true}).click()
 await expect(page.locator('.word-row')).toHaveCount(0)
 await page.goto('/offline/lessons')
 await expect(page.getByText('Private guest story').first()).toBeVisible()
})

test('a rejected language request cannot reactivate the session', async ({ page }) => {
  await page.route('**/api/lingq/**', (route) => {
    const url = route.request().url()
    if (url.includes('api-token-auth')) return route.fulfill({ json: { token: 'test-token' } })
    if (url.includes('profiles')) return route.fulfill({ json: { username: 'reader' } })
    return route.fulfill({ status: 401 })
  })
  await page.goto('/login')
  await page.getByLabel('Username').fill('reader')
  await page.getByLabel('Password').fill('example')
  await page.getByRole('button', { name: 'Sign in', exact: true }).click()
  await expect(page.getByRole('alert')).toContainText('Could not sign in')
  await expect(page).toHaveURL(/\/login$/)
})
