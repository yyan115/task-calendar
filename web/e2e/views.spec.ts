import { expect, test, type Page } from '@playwright/test'
import { applySettings, chooseView, clearData, create, iso, openCalendar, signIn } from './support'

test.beforeEach(async ({ page }) => {
  await clearData(page.context().request)
  await page.context().clearCookies()
})

/** The title of the calendar. The list of a day has a heading of its own. */
const title = (page: Page) => page.locator('.month-bar h2')
const dateOf = (value: string) => new Date(`${value}T00:00:00`)

/** The height of an hour on the page. */
const hourHeight = async (page: Page) => (await page.locator('.tg-column').first().boundingBox())!.height / 24

const event = (request: Page['request'], name: string, startTime: string, endTime?: string, date = iso()) =>
  create(request, { title: name, type: 'REMINDER', date, startTime, ...(endTime ? { endTime } : {}) })

for (const [setting, first] of [['monday', 1], ['sunday', 0], ['saturday', 6]] as const) {
  test(`weeks and months start on ${setting}`, async ({ page }) => {
    await signIn(page)
    await applySettings(page, { weekStart: setting })
    await openCalendar(page, 'week')
    const days = await page.locator('.tg-day').evaluateAll((elements) => elements.map((element) => (element as HTMLElement).dataset.date!))
    expect(days).toHaveLength(7)
    expect(dateOf(days[0]).getDay()).toBe(first)
    expect(days).toContain(iso())
    days.forEach((day, index) => expect(Math.round((dateOf(day).getTime() - dateOf(days[0]).getTime()) / 86_400_000)).toBe(index))

    await openCalendar(page, 'month')
    const cells = await page.locator('.grid .day').evaluateAll((elements) => elements.map((element) => (element as HTMLElement).dataset.date!))
    expect(dateOf(cells[0]).getDay()).toBe(first)
    expect(cells).toHaveLength(42)
  })
}

test('items that overlap stand side by side and a lone item has the whole width', async ({ page }) => {
  const request = page.context().request
  await event(request, 'Alpha', '10:00', '11:00')
  await event(request, 'Beta', '10:30', '11:30')
  await event(request, 'Gamma', '14:00', '15:00')
  await signIn(page)
  await openCalendar(page, 'day')
  const box = async (name: string) => (await page.getByRole('button', { name: new RegExp(`^${name}`) }).boundingBox())!
  const column = (await page.locator('.tg-column').boundingBox())!
  const [alpha, beta, gamma] = [await box('Alpha'), await box('Beta'), await box('Gamma')]
  expect(Math.abs(alpha.width - column.width / 2)).toBeLessThan(2)
  expect(Math.abs(beta.width - column.width / 2)).toBeLessThan(2)
  expect(beta.x).toBeGreaterThanOrEqual(alpha.x + alpha.width - 2)
  expect(Math.abs(gamma.width - column.width)).toBeLessThan(2)
  expect(Math.abs(gamma.x - column.x)).toBeLessThan(2)
  const hour = await hourHeight(page)
  expect(Math.abs(alpha.height - hour)).toBeLessThan(2)
})

test('an item without an end time takes half an hour', async ({ page }) => {
  await event(page.context().request, 'Short', '09:00')
  await signIn(page)
  await openCalendar(page, 'day')
  const block = (await page.getByRole('button', { name: /^Short/ }).boundingBox())!
  expect(Math.abs(block.height - (await hourHeight(page)) / 2)).toBeLessThan(2)
})

test('items without a time are above the hours', async ({ page }) => {
  await create(page.context().request, { title: 'Holiday', type: 'REMINDER' })
  await signIn(page)
  await openCalendar(page, 'day')
  await expect(page.locator(`[data-all-day="${iso()}"]`).getByRole('button', { name: 'Holiday' })).toBeVisible()
  await expect(page.locator('.block')).toHaveCount(0)
  await openCalendar(page, 'week')
  await expect(page.locator(`[data-all-day="${iso()}"]`)).toContainText('Holiday')
})

test('the line of the current time is in today only', async ({ page }) => {
  await signIn(page)
  await openCalendar(page, 'day')
  await expect(page.getByTestId('now-line')).toHaveCount(1)
  await page.getByRole('button', { name: 'Next day' }).click()
  await expect(page.locator(`.tg-column[data-day="${iso(1)}"]`)).toBeVisible()
  await expect(page.getByTestId('now-line')).toHaveCount(0)
})

test('a click on an empty place starts an item at that time', async ({ page }) => {
  await signIn(page)
  await openCalendar(page, 'day')
  const hour = await hourHeight(page)
  await page.locator(`.tg-column[data-day="${iso()}"]`).click({ position: { x: 20, y: hour * 10.2 } })
  const form = page.getByRole('dialog', { name: 'New task' })
  await expect(form).toBeVisible()
  await expect(form.getByLabel('All day')).not.toBeChecked()
  await expect(form.getByRole('group', { name: 'Start time' }).getByLabel('Hour')).toHaveValue('10')
  await expect(form.getByRole('group', { name: 'Start time' }).getByLabel('Minute')).toHaveValue('0')
  await form.getByLabel('Title').fill('Planning')
  await form.getByRole('button', { name: 'Save' }).click()
  await expect(page.getByRole('button', { name: /^Planning\s*10:00/ })).toBeVisible()
})

test('a click on a block opens the item', async ({ page }) => {
  await event(page.context().request, 'Standup', '10:00', '10:45')
  await signIn(page)
  await openCalendar(page, 'day')
  await page.getByRole('button', { name: /^Standup/ }).click()
  await expect(page.getByRole('region', { name: 'Standup' })).toBeVisible()
})

test('the day of a week opens as a day', async ({ page }) => {
  await signIn(page)
  await openCalendar(page, 'week')
  await page.locator(`.tg-day[data-date="${iso()}"]`).click()
  await expect(page.locator('.timegrid.day')).toBeVisible()
  await expect(page.locator('.tg-day')).toHaveCount(1)
  await expect(page).toHaveURL(new RegExp(`#/calendar/day/${iso()}`))
})

test('the arrows move by the length of the view', async ({ page }) => {
  await signIn(page)
  await openCalendar(page, 'day')
  await page.getByRole('button', { name: 'Next day' }).click()
  await expect(page.locator('.tg-day')).toHaveAttribute('data-date', iso(1))
  await page.getByRole('button', { name: 'Previous day' }).click()
  await expect(page.locator('.tg-day')).toHaveAttribute('data-date', iso())

  await openCalendar(page, 'week')
  const first = await page.locator('.tg-day').first().getAttribute('data-date')
  await page.getByRole('button', { name: 'Next week' }).click()
  const next = await page.locator('.tg-day').first().getAttribute('data-date')
  expect((dateOf(next!).getTime() - dateOf(first!).getTime()) / 86_400_000).toBe(7)
  await page.getByRole('button', { name: 'Previous week' }).click()
  await expect(page.locator('.tg-day').first()).toHaveAttribute('data-date', first!)
})

test('the Today button shows the day number and only when away from today', async ({ page }) => {
  await signIn(page)
  await openCalendar(page, 'month')
  const button = page.getByRole('button', { name: 'Today', exact: true })
  await expect(button).toHaveCount(0)
  const heading = await title(page).innerText()
  await page.getByRole('button', { name: 'Next month' }).click()
  await expect(button).toBeVisible()
  await expect(button).toHaveText(String(new Date().getDate()))
  await button.click()
  await expect(button).toHaveCount(0)
  await expect(title(page)).toHaveText(heading)

  await chooseView(page, 'Week')
  await expect(button).toHaveCount(0)
  await page.getByRole('button', { name: 'Next week' }).click()
  await expect(button).toBeVisible()
  await button.click()
  await expect(page.locator(`.tg-day[data-date="${iso()}"]`)).toBeVisible()
})

test('the title opens a picker for the month and year, and a field for a date', async ({ page }) => {
  await signIn(page)
  await openCalendar(page, 'month')
  const year = new Date().getFullYear()
  await title(page).getByRole('button').click()
  const picker = page.getByRole('dialog', { name: 'Choose month' })
  await picker.getByRole('button', { name: 'Next year' }).click()
  await expect(picker.getByText(String(year + 1), { exact: true })).toBeVisible()
  await picker.getByRole('button', { name: 'Mar', exact: true }).click()
  await expect(picker).toBeHidden()
  await expect(title(page)).toHaveText(`March ${year + 1}`)
  await expect(page.locator(`[data-date="${year + 1}-03-15"]`)).toBeVisible()

  await title(page).getByRole('button').click()
  await picker.getByLabel('Go to date').fill(`${year + 2}-02-14`)
  await picker.getByRole('button', { name: 'Go', exact: true }).click()
  await expect(title(page)).toHaveText(`February ${year + 2}`)
})

test('the view is remembered from one visit to the next', async ({ page }) => {
  await signIn(page)
  await chooseView(page, 'Week')
  await page.goto('/')
  await expect(page.locator('.timegrid.week')).toBeVisible()
  await chooseView(page, 'Month')
  await page.goto('/#/schedule')
  await page.getByRole('button', { name: 'Calendar', exact: true }).click()
  await expect(page.locator('.month')).toBeVisible()
})

test('the address of an earlier version still opens the month, and the agenda the schedule', async ({ page }) => {
  await signIn(page)
  await page.goto(`/#/calendar/${iso().slice(0, 7)}`)
  await expect(page.locator('.month')).toBeVisible()
  await page.goto('/#/agenda')
  await expect(page.locator('.schedule')).toBeVisible()
})

test.describe('the settings of the browser', () => {
  const open = async (page: Page) => {
    await page.getByRole('button', { name: 'Settings', exact: true }).click()
    return page.getByRole('dialog', { name: 'Settings' })
  }
  const variable = (page: Page, name: string) =>
    page.evaluate((property) => document.documentElement.style.getPropertyValue(property).toLowerCase(), name)

  test('the theme and the colours apply at once and are kept', async ({ page }) => {
    await signIn(page)
    const settings = await open(page)
    await settings.getByRole('radio', { name: 'Dark', exact: true }).check()
    expect(await page.evaluate(() => document.documentElement.dataset.theme)).toBe('dark')
    expect(await variable(page, '--bg')).toBe('#0b1220')
    await settings.getByRole('radio', { name: 'Forest' }).check()
    expect(await variable(page, '--accent')).toBe('#86dda1')
    await settings.getByLabel('Pure black').check()
    expect(await variable(page, '--bg')).toBe('#000000')
    await settings.getByRole('radio', { name: 'Light', exact: true }).check()
    expect(await variable(page, '--bg')).toBe('#f5f8f4')
    expect(await variable(page, '--accent')).toBe('#1f6b3b')

    await page.reload()
    expect(await variable(page, '--accent')).toBe('#1f6b3b')
    expect(await page.evaluate(() => localStorage.getItem('task-calendar.background'))).toBe('#F5F8F4')
  })

  test('the system theme follows the preference of the browser', async ({ page }) => {
    await signIn(page)
    await page.emulateMedia({ colorScheme: 'dark' })
    await expect.poll(() => page.evaluate(() => document.documentElement.dataset.theme)).toBe('dark')
    await page.emulateMedia({ colorScheme: 'light' })
    await expect.poll(() => page.evaluate(() => document.documentElement.dataset.theme)).toBe('light')
  })

  test('the time format changes every time on the page and in the form', async ({ page }) => {
    await event(page.context().request, 'Lunch', '14:30', '15:30')
    await signIn(page)
    await openCalendar(page, 'day')
    await expect(page.getByRole('button', { name: /^Lunch\s*14:30/ })).toBeVisible()

    const settings = await open(page)
    await settings.getByRole('radio', { name: '12-hour' }).check()
    await settings.getByRole('button', { name: 'Close' }).first().click()
    await expect(page.getByRole('button', { name: /^Lunch\s*2:30\s?pm/i })).toBeVisible()
    await expect(page.locator('.tg-axis span').filter({ hasText: /^2\s?pm$/i })).toHaveCount(1)

    await page.getByRole('button', { name: 'New', exact: true }).click()
    const form = page.getByRole('dialog', { name: 'New task' })
    await form.getByLabel('All day').uncheck()
    await expect(form.getByRole('group', { name: 'Start time' }).getByLabel('AM or PM')).toBeVisible()
    await form.getByRole('button', { name: 'Cancel' }).click()
    await page.getByRole('button', { name: 'Discard' }).click()

    await (await open(page)).getByRole('radio', { name: '24-hour' }).check()
    await expect(page.getByRole('button', { name: /^Lunch\s*14:30/ })).toBeVisible()
    await page.getByRole('dialog', { name: 'Settings' }).getByRole('button', { name: 'Close' }).first().click()
    await page.getByRole('button', { name: 'New', exact: true }).click()
    await page.getByRole('dialog', { name: 'New task' }).getByLabel('All day').uncheck()
    await expect(page.getByRole('group', { name: 'Start time' }).getByLabel('AM or PM')).toHaveCount(0)
  })

  test('the first day of the week changes the calendar at once', async ({ page }) => {
    await signIn(page)
    const settings = await open(page)
    await settings.getByLabel('First day of the week').selectOption('sunday')
    await settings.getByRole('button', { name: 'Close' }).first().click()
    const first = await page.locator('.grid .day').first().getAttribute('data-date')
    expect(dateOf(first!).getDay()).toBe(0)
    await (await open(page)).getByLabel('First day of the week').selectOption('saturday')
    await page.getByRole('dialog', { name: 'Settings' }).getByRole('button', { name: 'Close' }).first().click()
    expect(dateOf((await page.locator('.grid .day').first().getAttribute('data-date'))!).getDay()).toBe(6)
  })
})

test.describe('a browser in American English', () => {
  test.use({ locale: 'en-US' })

  test('weeks start on Sunday and times use twelve hours', async ({ page }) => {
    await event(page.context().request, 'Lunch', '14:30', '15:30')
    await signIn(page)
    await openCalendar(page, 'week')
    const first = await page.locator('.tg-day').first().getAttribute('data-date')
    expect(dateOf(first!).getDay()).toBe(0)
    await expect(page.getByRole('button', { name: /^Lunch\s*2:30\s?PM/ })).toBeVisible()
  })
})
