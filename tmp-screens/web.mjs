import { chromium, devices } from '@playwright/test'

const out = process.env.OUT
const browser = await chromium.launch()
for (const [name, options] of [
  ['desktop', { viewport: { width: 1280, height: 860 } }],
  ['desktop-dark', { viewport: { width: 1280, height: 860 }, colorScheme: 'dark' }],
  ['phone', devices['Pixel 7']],
]) {
  const page = await (await browser.newContext(options)).newPage()
  await page.goto('http://localhost:8080')
  await page.screenshot({ path: `${out}/web-${name}-login.png` })
  await page.getByLabel('Password').fill('test-password')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await page.getByRole('button', { name: 'New entry' }).waitFor()
  await page.waitForTimeout(800)
  await page.screenshot({ path: `${out}/web-${name}-calendar.png`, fullPage: true })
  await page.getByRole('complementary').getByRole('button', { name: 'Water plants' }).first().click()
  await page.getByRole('dialog').getByRole('table').waitFor()
  await page.screenshot({ path: `${out}/web-${name}-entry.png` })
  await page.getByRole('dialog').getByRole('button', { name: 'Edit', exact: true }).click()
  await page.waitForTimeout(300)
  await page.screenshot({ path: `${out}/web-${name}-form.png` })
}
await browser.close()
