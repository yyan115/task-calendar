import { expect, test, type Page } from '@playwright/test'
import { checkAccessibility, checkLayout, clearData, create, iso, openAgenda, openDay, signIn, weekly } from './support'

const long = 'Annual check of the smoke alarms, the fire extinguisher and the first aid box'

async function seed(page: Page) {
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
  for (const title of ['🎂 Birthday', 'عيد ميلاد', 'Bins', 'Rent', 'Bank', 'Averyveryverylongwordwithoutanyspacesatallinit']) {
    await create(request, { title, type: 'REMINDER', date: iso(2) })
  }
}

async function check(page: Page, name: string, project: string) {
  await checkLayout(page, name)
  await checkAccessibility(page, name)
  if (['chromium', 'android-phone', 'iphone', 'tablet'].includes(project)) {
    const scheme = await page.evaluate(() => (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'))
    await page.screenshot({ path: `screens/${project}-${scheme}-${name}.png`, animations: 'disabled' })
  }
}

for (const scheme of ['light', 'dark'] as const) {
  test(`every screen is complete and accessible in ${scheme}`, async ({ page }, info) => {
    test.setTimeout(120_000)
    const project = info.project.name
    await page.emulateMedia({ colorScheme: scheme })
    await seed(page)
    await page.context().clearCookies()
    await page.goto('/')
    await expect(page.getByLabel('Password')).toBeVisible()
    await check(page, 'sign-in', project)
    await signIn(page)
    await expect(page.locator('.chip').first()).toBeVisible()
    await check(page, 'calendar', project)

    const day = await openDay(page, iso())
    await check(page, 'day', project)
    // The menu of the last task, which is the nearest to the bottom of the window.
    const more = day.getByRole('button', { name: 'More options' }).last()
    await more.click()
    await check(page, 'day-menu', project)
    await more.click()
    await day.getByRole('button', { name: /^Water plants/ }).click()
    await expect(page.getByRole('region', { name: 'Water plants' }).getByText('Away for')).toBeVisible()
    await check(page, 'task', project)
    await page.getByRole('region', { name: 'Water plants' }).getByRole('button', { name: 'Delete' }).click()
    await check(page, 'delete', project)
    await page.getByRole('dialog').getByRole('button', { name: 'Cancel' }).click()
    await page.getByRole('region', { name: 'Water plants' }).getByRole('button', { name: 'Edit' }).click()
    const form = page.getByRole('dialog', { name: 'Edit task' })
    await form.getByLabel('Repeat').selectOption('CUSTOM')
    await form.getByLabel('All day').uncheck()
    await check(page, 'editor', project)
    await page.keyboard.press('Escape')
    await check(page, 'unsaved', project)
    await page.getByRole('button', { name: 'Discard' }).click()
    await page.getByRole('region', { name: 'Water plants' }).locator('.timeline button').first().click()
    await check(page, 'result', project)
    await page.getByRole('dialog').getByRole('button', { name: 'Cancel' }).click()

    await page.goto('/#/agenda')
    await openAgenda(page)
    await expect(page.getByRole('region', { name: 'Overdue' })).toBeVisible()
    await check(page, 'agenda', project)
    await page.getByRole('region', { name: 'Overdue' }).getByRole('button', { name: 'More options' }).click()
    await check(page, 'menu', project)
  })
}

test('an empty calendar and agenda', async ({ page }, info) => {
  await clearData(page.context().request)
  await signIn(page)
  await check(page, 'empty-calendar', info.project.name)
  await openAgenda(page)
  await expect(page.getByText('Nothing scheduled')).toBeVisible()
  await check(page, 'empty-agenda', info.project.name)
})

test('every width from a small phone to a large monitor', async ({ page }, info) => {
  // The phone and tablet projects have a fixed size of their own.
  test.skip(!['chromium', 'firefox', 'webkit'].includes(info.project.name), 'desktop browsers only')
  test.setTimeout(120_000)
  await seed(page)
  await signIn(page)
  for (const [width, height] of [[320, 568], [360, 640], [414, 896], [600, 960], [768, 1024], [959, 700], [960, 700], [1280, 720], [1920, 1080], [740, 360]]) {
    await page.setViewportSize({ width, height })
    await page.goto('/#/calendar/' + iso().slice(0, 7))
    await expect(page.locator('.chip, .more').first()).toBeVisible()
    await checkLayout(page, `calendar at ${width}x${height}`)
    await page.goto('/#/agenda')
    await expect(page.locator('.agenda')).toBeVisible()
    await checkLayout(page, `agenda at ${width}x${height}`)
  }
})

test('large browser text keeps everything readable', async ({ page }) => {
  await seed(page)
  await signIn(page)
  await page.addStyleTag({ content: ':root { font-size: 200% !important }' })
  await checkLayout(page, 'calendar with large text')
  await openAgenda(page)
  await checkLayout(page, 'agenda with large text')
  await page.getByRole('button', { name: 'New', exact: true }).click()
  await checkLayout(page, 'editor with large text')
})
