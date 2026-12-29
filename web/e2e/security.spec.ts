import { expect, test, type Page } from '@playwright/test'
import { applySettings, clearData, create, openCalendar, openSchedule, password, signIn } from './support'

test.beforeEach(async ({ page }) => {
  await clearData(page.context().request)
  await page.context().clearCookies()
})

const markup = '<img src=x onerror=window.pwned=1>'

const flag = (page: Page, name: string) => page.evaluate((key) => (window as unknown as Record<string, unknown>)[key], name)

test('text is escaped where it is shown', async ({ page }) => {
  await create(page.context().request, { title: markup })
  await signIn(page)
  await openSchedule(page)
  await expect(page.getByText(markup).first()).toBeVisible()
  expect(await flag(page, 'pwned')).toBeUndefined()
})

test('built addresses are encoded', async ({ page }) => {
  await signIn(page)
  await page.goto(`/#/calendar/month/${encodeURIComponent(markup)}`)
  await expect(page.locator('.month')).toBeVisible()
  expect(await flag(page, 'pwned')).toBeUndefined()
})

test('input cannot change object prototypes', async ({ page }) => {
  await create(page.context().request, { title: '__proto__' })
  await signIn(page)
  await applySettings(page, JSON.parse('{"__proto__": {"polluted": true}}') as Record<string, unknown>)
  await openSchedule(page)
  await expect(page.getByText('__proto__').first()).toBeVisible()
  expect(await page.evaluate(() => 'polluted' in {})).toBe(false)
})

test('the password field is masked', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByLabel('Password')).toHaveAttribute('type', 'password')
})

test('the password field accepts paste', async ({ page }) => {
  await page.goto('/')
  const refused = await page
    .getByLabel('Password')
    .evaluate((field) => !field.dispatchEvent(new ClipboardEvent('paste', { bubbles: true, cancelable: true })))
  expect(refused).toBe(false)
})

test('an out of date browser is told so', async ({ page }) => {
  await page.addInitScript(() => {
    HTMLScriptElement.supports = () => false
  })
  await page.goto('/')
  await expect(page.getByRole('alert')).toContainText('out of date')
  await expect(page.getByLabel('Password')).toHaveCount(0)
})

/** Notes, in the page, each request that is sent without a signal to end it. */
const noteUnlimitedRequests = (page: Page) =>
  page.addInitScript(() => {
    const send = window.fetch.bind(window)
    const unlimited: string[] = []
    Object.assign(window, { unlimited })
    window.fetch = (input, init) => {
      if (!init?.signal) unlimited.push(JSON.stringify(input))
      return send(input, init)
    }
  })

test('every request has a time limit', async ({ page }) => {
  await noteUnlimitedRequests(page)
  await signIn(page)
  await openSchedule(page)
  expect(await flag(page, 'unlimited')).toEqual([])
})

test('only supported browser technology is used', async ({ page }) => {
  await signIn(page)
  await expect(page.locator('applet, embed, object, frame, iframe')).toHaveCount(0)
})

test('sign out is visible on every page', async ({ page }) => {
  await signIn(page)
  const signOut = page.getByRole('button', { name: 'Sign out' })
  await expect(signOut).toBeVisible()
  await openSchedule(page)
  await expect(signOut).toBeVisible()
  await openCalendar(page, 'week')
  await expect(signOut).toBeVisible()
})

test('signing out clears the page', async ({ page }) => {
  await create(page.context().request, { title: 'Private appointment' })
  await signIn(page)
  await openSchedule(page)
  await expect(page.getByText('Private appointment').first()).toBeVisible()
  await page.getByRole('button', { name: 'Sign out' }).click()
  await expect(page.getByLabel('Password')).toBeVisible()
  await expect(page.getByText('Private appointment')).toHaveCount(0)
  await page.reload()
  await expect(page.getByText('Private appointment')).toHaveCount(0)
})

test('no data is kept in browser storage', async ({ page }) => {
  await create(page.context().request, { title: 'Private appointment' })
  await signIn(page)
  await openSchedule(page)
  await expect(page.getByText('Private appointment').first()).toBeVisible()
  const stored = await page.evaluate(() => JSON.stringify([localStorage, sessionStorage]) + document.cookie)
  expect(stored).not.toContain('Private appointment')
  expect(stored).not.toContain('session')
})

/** What the console says that the policy of the page refused. */
function refusedByPolicy(page: Page): string[] {
  const refused: string[] = []
  page.on('console', (message) => {
    if (message.text().includes('Content Security Policy')) refused.push(message.text())
  })
  return refused
}

test('the page keeps to its content security policy', async ({ page }) => {
  const refused = refusedByPolicy(page)
  await create(page.context().request, { title: 'Take out recycling' })
  await signIn(page)
  await openSchedule(page)
  await page.getByRole('button', { name: 'Settings' }).click()
  await expect(page.getByRole('dialog', { name: 'Settings' })).toBeVisible()
  expect(refused).toEqual([])
})

test('another signed in browser can be signed out with the password', async ({ page, request }) => {
  await request.post('/api/login', { data: { password } })
  await signIn(page)
  await page.getByRole('button', { name: 'Settings' }).click()
  const settings = page.getByRole('dialog', { name: 'Settings' })
  const others = settings.getByRole('button', { name: /^Sign out Browser at/ })
  await expect(others.first()).toBeVisible()
  const before = await others.count()
  await others.first().click()
  await settings.getByLabel('Password to confirm').fill(password)
  await settings.getByRole('button', { name: 'Sign out', exact: true }).click()
  await expect(others).toHaveCount(before - 1)
  expect((await settings.getByText('This device').count()) > 0).toBe(true)
})
