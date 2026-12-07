import AxeBuilder from '@axe-core/playwright'
import { expect, type APIRequestContext, type Page } from '@playwright/test'

export const password = process.env.APP_PASSWORD ?? 'test-password'

export function iso(offset = 0) {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

/** Today as the page writes it, in the language of the browser. */
export const shortToday = (page: Page) =>
  page.evaluate(() => new Date().toLocaleDateString(undefined, { weekday: 'short', day: 'numeric', month: 'short' }))

export const long = 'Annual check of the smoke alarms, the fire extinguisher and the first aid box'

export async function seed(page: Page) {
  const request = page.context().request
  await clearData(request)
  const plants = await create(request, { title: 'Water plants', date: iso(-14), repeat: weekly })
  const record = (dueDate: string, action: string, actedDate: string, remark: string) =>
    request.post(`/api/entries/${plants}/records`, { data: { dueDate, action, actedDate, remark } })
  await record(iso(-14), 'DONE', iso(-14), '')
  await record(iso(-7), 'SKIPPED', iso(-6), 'Away for the whole week, so a neighbour looked after the plants instead')
  await create(request, { title: 'Replace air filter', date: iso(-3), repeat: { unit: 'MONTH', interval: 3 } })
  await create(request, { title: long, repeat: { unit: 'YEAR', interval: 1 } })
  await create(request, { title: 'Take out recycling', repeat: weekly })
  await create(request, {
    title: 'Library visit with a rather long title',
    type: 'REMINDER',
    startTime: '14:30',
    endTime: '15:30',
    notes: `Return the two books and ask about the reservation. ${long}`,
  })
  await create(request, { title: 'Dentist appointment', type: 'REMINDER', startTime: '15:00', endTime: '16:00' })
  await create(request, { title: 'Call the bank', type: 'REMINDER', startTime: '09:00' })
  for (const title of ['🎂 Birthday', 'عيد ميلاد', 'Bins', 'Rent', 'Bank', 'Averyveryverylongwordwithoutanyspacesatallinit']) {
    await create(request, { title, type: 'REMINDER', date: iso(2) })
  }
}

/** Signs the request context in and deletes every entry. */
export async function clearData(request: APIRequestContext) {
  const login = await request.post('/api/login', { data: { password } })
  expect(login.ok()).toBe(true)
  const all = await request.post('/api/sync', { data: {} })
  const { entries } = await all.json()
  for (const entry of entries as { id: string; deleted: boolean }[]) {
    if (!entry.deleted) expect((await request.delete(`/api/entries/${entry.id}`)).ok()).toBe(true)
  }
}

export async function create(request: APIRequestContext, entry: Record<string, unknown>) {
  await request.post('/api/login', { data: { password } })
  const response = await request.post('/api/entries', { data: { type: 'TASK', date: iso(), ...entry } })
  expect(response.ok()).toBe(true)
  return (await response.json()).id as string
}

export const weekly = { unit: 'WEEK', interval: 1 }

export async function signIn(page: Page, path = '/') {
  // Drops any session used to prepare data, so the page signs in as a user would.
  await page.context().clearCookies()
  await page.goto(path)
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('button', { name: 'New', exact: true })).toBeVisible()
}

export const isWide = (page: Page) => (page.viewportSize()?.width ?? 0) >= 960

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
    const current = JSON.parse(localStorage.getItem(key) ?? '{}')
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

/** No automatically detectable accessibility fault. */
export async function checkAccessibility(page: Page, screen: string) {
  const result = await new AxeBuilder({ page }).analyze()
  const faults = result.violations.map(
    (violation) => `${violation.id}: ${violation.nodes.map((node) => node.target.join(' ')).slice(0, 4).join(', ')}`,
  )
  expect(faults, `accessibility of ${screen}`).toEqual([])
}

/**
 * Nothing scrolls sideways, no text is cut off except the shortened names in the month,
 * everything stays inside the window and controls are large enough.
 */
export async function checkLayout(page: Page, screen: string) {
  const faults = await page.evaluate(() => {
    const found: string[] = []
    const width = document.documentElement.clientWidth
    if (document.documentElement.scrollWidth > width) found.push('the page scrolls sideways')
    const describe = (element: Element) =>
      `${element.tagName.toLowerCase()}.${[...element.classList].join('.')} "${element.textContent?.trim().slice(0, 40)}"`
    const dialog = document.querySelector('dialog[open]')
    const cover = document.querySelector('.cover, .sheet')
    const scope = dialog ?? cover ?? document.body
    for (const element of scope.querySelectorAll<HTMLElement>('*')) {
      const box = element.getBoundingClientRect()
      const style = getComputedStyle(element)
      if (box.width === 0 || box.height === 0 || style.visibility === 'hidden') continue
      if (element.closest('.visually-hidden') || style.clipPath === 'inset(50%)') continue
      const shortened = element.matches('.chip, .more, .block, .block *')
      if (!shortened && (box.right > width + 1 || box.left < -1)) found.push(`outside the window: ${describe(element)}`)
      const holdsText = [...element.childNodes].some((node) => node.nodeType === 3 && node.textContent?.trim())
      if (holdsText && !shortened && !element.matches('option, select, textarea, input')) {
        const clipsSideways = element.scrollWidth > element.clientWidth + 1 && style.overflowX !== 'visible'
        const clipsDown = element.scrollHeight > element.clientHeight + 1 && style.overflowY === 'hidden'
        if (clipsSideways || clipsDown) found.push(`text cut off: ${describe(element)}`)
      }
      if (element.matches('button:not(.scrim):not(.day), input[type=date], input[type=time], select')) {
        if (box.height < 24 || box.width < 24) {
          found.push(`too small: ${describe(element)} ${Math.round(box.width)}x${Math.round(box.height)}`)
        }
      }
      if (element.matches('.day')) {
        // The day number is never hidden by its cell.
        const number = element.querySelector('.number')!.getBoundingClientRect()
        if (number.bottom > box.bottom + 1 || number.right > box.right + 1) found.push(`day number cut off: ${describe(element)}`)
      }
    }
    // An open menu is fully visible: nothing clips or covers its choices.
    for (const choice of document.querySelectorAll<HTMLElement>('.menu-list button')) {
      const box = choice.getBoundingClientRect()
      for (const y of [box.top + 2, box.bottom - 2]) {
        if (!choice.contains(document.elementFromPoint(box.left + box.width / 2, y))) {
          found.push(`menu cut off: ${describe(choice)}`)
          break
        }
      }
    }
    return found
  })
  expect(faults, `layout of ${screen}`).toEqual([])
}
