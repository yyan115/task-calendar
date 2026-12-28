import { expect, test } from '@playwright/test'

/** A place clear of every control, where the pointer leaves no hover colour in the picture. */
const CLEAR = { x: 700, y: 28 }

for (const scheme of ['light', 'dark'] as const) {
  test(`pictures in ${scheme}`, async ({ page }) => {
    await page.emulateMedia({ colorScheme: scheme })
    await page.goto('/')
    await page.getByLabel('Password').fill('test-password')
    await page.getByRole('button', { name: 'Sign in' }).click()
    await expect(page.locator('.chip').first()).toBeVisible()
    await page.mouse.move(CLEAR.x, CLEAR.y)
    await page.screenshot({ path: `screens/web-calendar-${scheme}.png` })
    await page.goto('/#/schedule')
    await page.getByRole('button', { name: /^Water plants/ }).click()
    await expect(page.getByRole('region', { name: 'Water plants' }).getByText('Added fertiliser')).toBeVisible()
    await page.mouse.move(CLEAR.x, CLEAR.y)
    await page.screenshot({ path: `screens/web-schedule-${scheme}.png` })
  })
}
