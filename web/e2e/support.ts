import AxeBuilder from '@axe-core/playwright'
import { expect, type APIRequestContext, type Page } from '@playwright/test'
import { toIso } from '../src/format/dates'
import { checkLayout } from './layout-rules'

export { checkLayout }

export const password = process.env['APP_PASSWORD'] ?? 'test-password'

export function iso(offset = 0) {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  return toIso(date)
}

/** Today as the page writes it, in the language of the browser. */
export const shortToday = (page: Page) =>
  page.evaluate(() => new Date().toLocaleDateString(undefined, { weekday: 'short', day: 'numeric', month: 'short' }))

export const long = 'Annual check of the smoke alarms, the fire extinguisher and the first aid box'

/** Days from today. */
const daysAgo = { fortnight: -14, week: -7, sixDays: -6, three: -3 }
const IN_TWO_DAYS = 2

export const weekly = { unit: 'WEEK', interval: 1 }

async function seedHistory(request: APIRequestContext) {
  const plants = await create(request, { title: 'Water plants', date: iso(daysAgo.fortnight), repeat: weekly })
  const record = (dueDate: string, action: string, actedDate: string, remark: string) =>
    request.post(`/api/entries/${plants}/records`, { data: { dueDate, action, actedDate, remark } })
  await record(iso(daysAgo.fortnight), 'DONE', iso(daysAgo.fortnight), '')
  const away = 'Away for the whole week, so a neighbour looked after the plants instead'
  await record(iso(daysAgo.week), 'SKIPPED', iso(daysAgo.sixDays), away)
}

const events = [
  {
    title: 'Library visit with a rather long title',
    startTime: '14:30',
    endTime: '15:30',
    notes: `Return the two books and ask about the reservation. ${long}`,
  },
  { title: 'Dentist appointment', startTime: '15:00', endTime: '16:00' },
  { title: 'Call the bank', startTime: '09:00' },
]

const laterTitles = ['🎂 Birthday', 'عيد ميلاد', 'Bins', 'Rent', 'Bank', 'Averyveryverylongwordwithoutanyspacesatallinit']

export async function seed(page: Page) {
  const request = page.context().request
  await clearData(request)
  await seedHistory(request)
  const filter = { title: 'Replace air filter', date: iso(daysAgo.three), repeat: { unit: 'MONTH', interval: 3 } }
  await create(request, filter)
  await create(request, { title: long, repeat: { unit: 'YEAR', interval: 1 } })
  await create(request, { title: 'Take out recycling', repeat: weekly })
  for (const event of events) await create(request, { ...event, type: 'REMINDER' })
  for (const title of laterTitles) await create(request, { title, type: 'REMINDER', date: iso(IN_TWO_DAYS) })
}

interface Stored {
  id: string
  deleted: boolean
}

/** Signs the request context in and deletes every entry. */
export async function clearData(request: APIRequestContext) {
  const login = await request.post('/api/login', { data: { password } })
  expect(login.ok()).toBe(true)
  const all = await request.post('/api/sync', { data: {} })
  const { entries } = (await all.json()) as { entries: Stored[] }
  for (const entry of entries.filter((each) => !each.deleted)) {
    expect((await request.delete(`/api/entries/${entry.id}`)).ok()).toBe(true)
  }
}

export async function create(request: APIRequestContext, entry: Record<string, unknown>) {
  await request.post('/api/login', { data: { password } })
  const response = await request.post('/api/entries', { data: { type: 'TASK', date: iso(), ...entry } })
  expect(response.ok()).toBe(true)
  return ((await response.json()) as Stored).id
}

export async function signIn(page: Page, path = '/') {
  // Drops any session used to prepare data, so the page signs in as a user would.
  await page.context().clearCookies()
  await page.goto(path)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('button', { name: 'New', exact: true })).toBeVisible()
}

/** The width from which a list of the day stands beside the month. */
const WIDE_PIXELS = 960

export const isWide = (page: Page) => (page.viewportSize()?.width ?? 0) >= WIDE_PIXELS

export const dayCell = (page: Page, date: string) => page.locator(`[data-date="${date}"]`)

/** The list of a day: beside the month on wide screens, a sheet on narrow ones. */
export async function openDay(page: Page, date: string) {
  const cell = dayCell(page, date)
  if (!(await cell.isVisible())) await page.getByRole('button', { name: 'Previous month' }).click()
  await cell.click()
  const panel = page.locator('.day-panel')
  await expect(panel).toBeVisible()
  return panel
}

export const openSchedule = async (page: Page) => {
  await page.getByRole('button', { name: 'Schedule', exact: true }).click()
  await expect(page.locator('.schedule')).toBeVisible()
}

/** Changes the settings of the browser, then loads the page again so that it starts with them. */
export async function applySettings(page: Page, settings: Record<string, unknown>) {
  await page.evaluate((change) => {
    const key = 'task-calendar.settings'
    const current = JSON.parse(localStorage.getItem(key) ?? '{}') as object
    localStorage.setItem(key, JSON.stringify({ ...current, ...change }))
  }, settings)
  await page.reload()
}

/** Opens a view of the calendar from the address, as a reload or a link would. */
export async function openCalendar(page: Page, mode: 'month' | 'week' | 'day', date = iso()) {
  await page.goto(`/#/calendar/${mode}/${date}`)
  await expect(page.locator(mode === 'month' ? '.month' : '.timegrid')).toBeVisible()
}

/** A view of the calendar from its switch. */
export async function chooseView(page: Page, name: 'Month' | 'Week' | 'Day') {
  await page.getByRole('radio', { name }).check({ force: true })
  await expect(page.locator(name === 'Month' ? '.month' : '.timegrid')).toBeVisible()
}

/** The number of faulty elements named in a finding. */
const TARGETS_NAMED = 4

/** No automatically detectable accessibility fault. */
export async function checkAccessibility(page: Page, screen: string) {
  const result = await new AxeBuilder({ page }).analyze()
  const faults = result.violations.map((violation) => {
    const targets = violation.nodes.map((node) => node.target.join(' ')).slice(0, TARGETS_NAMED)
    return `${violation.id}: ${targets.join(', ')}`
  })
  expect(faults, `accessibility of ${screen}`).toEqual([])
}
