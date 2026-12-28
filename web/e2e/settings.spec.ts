import { expect, test, type Page } from '@playwright/test'
import { fromIso } from '../src/format/dates'
import { clearData, create, openCalendar, signIn } from './support'

// The settings of the browser.

test.beforeEach(async ({ page }) => {
  await clearData(page.context().request)
  await page.context().clearCookies()
})

/** Days numbered as Date numbers them. */
const weekday = { sunday: 0, saturday: 6 }

const open = async (page: Page) => {
  await page.getByRole('button', { name: 'Settings', exact: true }).click()
  return page.getByRole('dialog', { name: 'Settings' })
}
const close = (page: Page) =>
  page.getByRole('dialog', { name: 'Settings' }).getByRole('button', { name: 'Close' }).first().click()
const variable = (page: Page, name: string) =>
  page.evaluate((property) => document.documentElement.style.getPropertyValue(property).toLowerCase(), name)
const theme = (page: Page) => page.evaluate(() => document.documentElement.dataset['theme'])
const firstCell = async (page: Page) =>
  fromIso((await page.locator('.grid .day').first().getAttribute('data-date')) ?? '').getDay()

test('the theme and the colours apply at once and are kept', async ({ page }) => {
  await signIn(page)
  const settings = await open(page)
  await settings.getByRole('radio', { name: 'Dark', exact: true }).check()
  expect(await theme(page)).toBe('dark')
  expect(await variable(page, '--bg')).toBe('#0c1322')
  await settings.getByRole('radio', { name: 'Forest' }).check()
  expect(await variable(page, '--accent')).toBe('#98d4a4')
  await settings.getByLabel('Pure black').check()
  expect(await variable(page, '--bg')).toBe('#000000')
  await settings.getByRole('radio', { name: 'Light', exact: true }).check()
  expect(await variable(page, '--bg')).toBe('#f5fbf5')
  expect(await variable(page, '--accent')).toBe('#316a42')

  await page.reload()
  expect(await variable(page, '--accent')).toBe('#316a42')
  expect(await page.evaluate(() => localStorage.getItem('task-calendar.background'))).toBe('#F5FBF5')
})

test('the system theme follows the preference of the browser', async ({ page }) => {
  await signIn(page)
  await page.emulateMedia({ colorScheme: 'dark' })
  await expect.poll(() => theme(page)).toBe('dark')
  await page.emulateMedia({ colorScheme: 'light' })
  await expect.poll(() => theme(page)).toBe('light')
})

const lunch = (page: Page) => page.getByRole('button', { name: /^Lunch\s*14:30/ })

async function openForm(page: Page) {
  await page.getByRole('button', { name: 'New', exact: true }).click()
  const form = page.getByRole('dialog', { name: 'New task' })
  await form.getByLabel('All day').uncheck()
  return form
}

const period = (page: Page) => page.getByRole('group', { name: 'Start time' }).getByLabel('AM or PM')

async function seedLunch(page: Page) {
  const entry = { title: 'Lunch', type: 'REMINDER', startTime: '14:30', endTime: '15:30' }
  await create(page.context().request, entry)
  await signIn(page)
  await openCalendar(page, 'day')
  await expect(lunch(page)).toBeVisible()
}

test('a twelve hour clock changes every time on the page and in the form', async ({ page }) => {
  await seedLunch(page)
  const settings = await open(page)
  await settings.getByRole('radio', { name: '12-hour' }).check()
  await close(page)
  await expect(page.getByRole('button', { name: /^Lunch\s*2:30\s?pm/i })).toBeVisible()
  await expect(page.locator('.tg-axis span').filter({ hasText: /^2\s?pm$/i })).toHaveCount(1)
  await openForm(page)
  await expect(period(page)).toBeVisible()
})

test('going back to a twenty-four hour clock restores it', async ({ page }) => {
  await seedLunch(page)
  await (await open(page)).getByRole('radio', { name: '12-hour' }).check()
  await close(page)
  await (await open(page)).getByRole('radio', { name: '24-hour' }).check()
  await expect(lunch(page)).toBeVisible()
  await close(page)
  await openForm(page)
  await expect(period(page)).toHaveCount(0)
})

test('the first day of the week changes the calendar at once', async ({ page }) => {
  await signIn(page)
  const settings = await open(page)
  await settings.getByLabel('First day of the week').selectOption('sunday')
  await close(page)
  expect(await firstCell(page)).toBe(weekday.sunday)
  await (await open(page)).getByLabel('First day of the week').selectOption('saturday')
  await close(page)
  expect(await firstCell(page)).toBe(weekday.saturday)
})
