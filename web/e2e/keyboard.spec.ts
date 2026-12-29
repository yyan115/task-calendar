import { expect, test } from '@playwright/test'
import { asksBeforeDeleting, errorText, escapeFaults, keyboardFaults } from './checks'
import { chooseView, iso, openDay, openSchedule, seed, signIn } from './support'

/** Time limit of the walk through the screens, in milliseconds. */
const WALK = 120_000

// Safari and the phones move between controls in their own ways, which Tab does not show.
test.skip(({ browserName, isMobile }) => browserName === 'webkit' || isMobile, 'Tab is tested in desktop browsers')

test('every control of the main screens is reached, outlined and uncovered', async ({ page }) => {
  test.setTimeout(WALK)
  await seed(page)
  await signIn(page)
  await expect(page.locator('.chip').first()).toBeVisible()
  expect(await keyboardFaults(page), 'calendar').toEqual([])
  await chooseView(page, 'Week')
  expect(await keyboardFaults(page), 'week').toEqual([])
  await chooseView(page, 'Month')
  await openSchedule(page)
  expect(await keyboardFaults(page), 'schedule').toEqual([])
})

test('every dialog closes with Escape', async ({ page }) => {
  await seed(page)
  await signIn(page)
  await page.locator('.month-bar h2').getByRole('button').click()
  expect(await escapeFaults(page), 'month picker').toEqual([])
  await page.getByRole('button', { name: 'Settings', exact: true }).click()
  expect(await escapeFaults(page), 'settings').toEqual([])
  await page.getByRole('button', { name: 'New', exact: true }).click()
  expect(await escapeFaults(page), 'new entry').toEqual([])
})

test('a refused sign in shows its error as text', async ({ page }) => {
  await page.goto('/')
  await page.getByLabel('Password').fill('not the password')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('alert')).toBeVisible()
  expect(await errorText(page.locator('body'))).toBeTruthy()
})

test('deleting an entry asks first', async ({ page }) => {
  await seed(page)
  await signIn(page)
  const day = await openDay(page, iso())
  await day.getByRole('button', { name: /^Water plants/ }).click()
  const task = page.getByRole('region', { name: 'Water plants' })
  expect(await asksBeforeDeleting(page, task.getByRole('button', { name: 'Delete' }), task)).toBe(true)
})
