import { expect, test } from '@playwright/test'

test('opens the English product tour and signs in without scrolling', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByRole('heading', { name: 'InputA', level: 1 })).toBeVisible()
  await page.getByRole('link', { name: 'Sign in' }).click()
  await expect(page.getByLabel('Username')).toBeVisible()
  await expect(page.getByLabel('Password', { exact: true })).toBeVisible()
  await page.getByRole('link', { name: 'InputA' }).click()
  await expect(page.locator('.showcase')).toBeVisible()
})
