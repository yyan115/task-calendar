import { expect, test, type Locator, type Page } from '@playwright/test'
import { DAYS_PER_WEEK, HOURS_PER_DAY } from '../src/constants'
import { fromIso } from '../src/format/dates'
import { applySettings, chooseView, clearData, create, iso, openCalendar, signIn } from './support'

test.beforeEach(async ({ page }) => {
  await clearData(page.context().request)
  await page.context().clearCookies()
})

/** The title of the calendar. The list of a day has a heading of its own. */
const title = (page: Page) => page.locator('.month-bar h2')

/** Days numbered as Date numbers them. */
const weekday = { sunday: 0, monday: 1, saturday: 6 } as const
const WEEKS_SHOWN = 6
const CELLS_IN_MONTH_GRID = WEEKS_SHOWN * DAYS_PER_WEEK
const MILLIS_PER_DAY = 86_400_000
/** Rounding of the layout, in pixels. */
const TOLERANCE = 2
/** A click a little below ten o'clock starts an item at ten. */
const click = { x: 20, hours: 10.2 }
/** The years ahead that the month picker is tried with, and the day in each month. */
const later = { nextYear: 1, yearAfter: 2 }

const weekdayOf = (date: string) => fromIso(date).getDay()
const daysBetween = (from: string, to: string) =>
  Math.round((fromIso(to).getTime() - fromIso(from).getTime()) / MILLIS_PER_DAY)

/** The value of an attribute that every matching element has. */
const attributes = (elements: Locator, name: string) =>
  elements.evaluateAll((found, attribute) => found.map((element) => element.getAttribute(attribute) ?? ''), name)

async function boxOf(element: Locator) {
  const box = await element.boundingBox()
  if (!box) throw new Error('The element is not on screen')
  return box
}

/** The height of an hour on the page. */
const hourHeight = async (page: Page) => (await boxOf(page.locator('.tg-column').first())).height / HOURS_PER_DAY

const expectNear = (value: number, expected: number) => expect(Math.abs(value - expected)).toBeLessThan(TOLERANCE)

interface Timed {
  name: string
  startTime: string
  endTime?: string
}

const event = (request: Page['request'], { name, startTime, endTime }: Timed) =>
  create(request, { title: name, type: 'REMINDER', startTime, ...(endTime ? { endTime } : {}) })

const block = (page: Page, name: string) => boxOf(page.getByRole('button', { name: new RegExp(`^${name}`) }))

for (const [setting, first] of Object.entries(weekday)) {
  test(`weeks and months start on ${setting}`, async ({ page }) => {
    await signIn(page)
    await applySettings(page, { weekStart: setting })
    await openCalendar(page, 'week')
    const days = await attributes(page.locator('.tg-day'), 'data-date')
    const start = days[0] ?? ''
    expect(days).toHaveLength(DAYS_PER_WEEK)
    expect(weekdayOf(start)).toBe(first)
    expect(days).toContain(iso())
    expect(days.map((day) => daysBetween(start, day))).toEqual(Array.from(days.keys()))

    await openCalendar(page, 'month')
    const cells = await attributes(page.locator('.grid .day'), 'data-date')
    expect(weekdayOf(cells[0] ?? '')).toBe(first)
    expect(cells).toHaveLength(CELLS_IN_MONTH_GRID)
  })
}

test('items that overlap stand side by side and a lone item has the whole width', async ({ page }) => {
  const request = page.context().request
  await event(request, { name: 'Alpha', startTime: '10:00', endTime: '11:00' })
  await event(request, { name: 'Beta', startTime: '10:30', endTime: '11:30' })
  await event(request, { name: 'Gamma', startTime: '14:00', endTime: '15:00' })
  await signIn(page)
  await openCalendar(page, 'day')
  const column = await boxOf(page.locator('.tg-column'))
  const [alpha, beta, gamma] = [await block(page, 'Alpha'), await block(page, 'Beta'), await block(page, 'Gamma')]
  expectNear(alpha.width, column.width / 2)
  expectNear(beta.width, column.width / 2)
  expect(beta.x).toBeGreaterThanOrEqual(alpha.x + alpha.width - TOLERANCE)
  expectNear(gamma.width, column.width)
  expectNear(gamma.x, column.x)
  expectNear(alpha.height, await hourHeight(page))
})

test('an item without an end time takes half an hour', async ({ page }) => {
  await event(page.context().request, { name: 'Short', startTime: '09:00' })
  await signIn(page)
  await openCalendar(page, 'day')
  expectNear((await block(page, 'Short')).height, (await hourHeight(page)) / 2)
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
  await page.locator(`.tg-column[data-day="${iso()}"]`).click({ position: { x: click.x, y: hour * click.hours } })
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
  await event(page.context().request, { name: 'Standup', startTime: '10:00', endTime: '10:45' })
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

const firstDay = async (page: Page) => (await page.locator('.tg-day').first().getAttribute('data-date')) ?? ''

test('the arrows move by the length of the view', async ({ page }) => {
  await signIn(page)
  await openCalendar(page, 'day')
  await page.getByRole('button', { name: 'Next day' }).click()
  await expect(page.locator('.tg-day')).toHaveAttribute('data-date', iso(1))
  await page.getByRole('button', { name: 'Previous day' }).click()
  await expect(page.locator('.tg-day')).toHaveAttribute('data-date', iso())

  await openCalendar(page, 'week')
  const first = await firstDay(page)
  await page.getByRole('button', { name: 'Next week' }).click()
  expect(daysBetween(first, await firstDay(page))).toBe(DAYS_PER_WEEK)
  await page.getByRole('button', { name: 'Previous week' }).click()
  await expect(page.locator('.tg-day').first()).toHaveAttribute('data-date', first)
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
  const next = year + later.nextYear
  const after = year + later.yearAfter
  await title(page).getByRole('button').click()
  const picker = page.getByRole('dialog', { name: 'Choose month' })
  await picker.getByRole('button', { name: 'Next year' }).click()
  await expect(picker.getByText(String(next), { exact: true })).toBeVisible()
  await picker.getByRole('button', { name: 'Mar', exact: true }).click()
  await expect(picker).toBeHidden()
  await expect(title(page)).toHaveText(`March ${next}`)
  await expect(page.locator(`[data-date="${next}-03-15"]`)).toBeVisible()

  await title(page).getByRole('button').click()
  await picker.getByLabel('Go to date').fill(`${after}-02-14`)
  await picker.getByRole('button', { name: 'Go', exact: true }).click()
  await expect(title(page)).toHaveText(`February ${after}`)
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
  await page.goto(`/#/calendar/${iso().slice(0, 'YYYY-MM'.length)}`)
  await expect(page.locator('.month')).toBeVisible()
  await page.goto('/#/agenda')
  await expect(page.locator('.schedule')).toBeVisible()
})

test('weeks start on Sunday and times use twelve hours in American English', async ({ browser }) => {
  const context = await browser.newContext({ locale: 'en-US' })
  const page = await context.newPage()
  await event(page.context().request, { name: 'Lunch', startTime: '14:30', endTime: '15:30' })
  await signIn(page)
  await openCalendar(page, 'week')
  expect(weekdayOf(await firstDay(page))).toBe(weekday.sunday)
  await expect(page.getByRole('button', { name: /^Lunch\s*2:30\s?PM/ })).toBeVisible()
  await context.close()
})
