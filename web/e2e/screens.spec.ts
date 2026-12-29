import { expect, test, type Page } from '@playwright/test'
import { paletteNames } from '../src/themes'
import { applySettings, checkAccessibility, checkLayout, chooseView, clearData, iso, openDay, openSchedule, seed, signIn } from './support'

/** Ten in the morning of today, so that the line of the current time stands still in the pictures. */
function morning() {
  const time = new Date()
  time.setHours(10, 0, 0, 0)
  return time
}

async function check(page: Page, name: string, project: string) {
  await checkLayout(page, name)
  await checkAccessibility(page, name)
  if (['chromium', 'android-phone', 'iphone', 'tablet'].includes(project)) {
    const scheme = await page.evaluate(() => (matchMedia('(prefers-color-scheme: dark)').matches ? 'dark' : 'light'))
    await page.screenshot({ path: `screens/${project}-${scheme}-${name}.png`, animations: 'disabled' })
  }
}

/** Time limits of the tests that walk through every screen, in milliseconds. */
const LONG_TEST = 120_000
const EVERY_PALETTE_TEST = 240_000

/** Window sizes from a small phone to a large monitor, and a phone on its side. */
const SIZES = '320x568 360x640 414x896 600x960 768x1024 959x700 960x700 1280x720 1920x1080 740x360'.split(' ')

for (const scheme of ['light', 'dark'] as const) {
  test(`every screen is complete and accessible in ${scheme}`, async ({ page }, info) => {
    test.setTimeout(LONG_TEST)
    const project = info.project.name
    await page.emulateMedia({ colorScheme: scheme })
    await page.clock.setFixedTime(morning())
    await seed(page)
    await page.context().clearCookies()
    await page.goto('/')
    await expect(page.getByLabel('Password')).toBeVisible()
    await check(page, 'sign-in', project)
    await signIn(page)
    await expect(page.locator('.chip').first()).toBeVisible()
    await check(page, 'calendar', project)

    await page.locator('.month-bar h2').getByRole('button').click()
    await check(page, 'month-picker', project)
    await page.getByRole('dialog', { name: 'Choose month' }).getByRole('button', { name: 'Close' }).click()
    await chooseView(page, 'Week')
    await check(page, 'week', project)
    await chooseView(page, 'Day')
    await check(page, 'day-view', project)
    await chooseView(page, 'Month')
    await page.getByRole('button', { name: 'Settings', exact: true }).click()
    await check(page, 'settings', project)
    await page.getByRole('dialog', { name: 'Settings' }).getByRole('button', { name: 'Close' }).click()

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

    await page.goto('/#/schedule')
    await openSchedule(page)
    await expect(page.getByRole('region', { name: 'Overdue' })).toBeVisible()
    await check(page, 'schedule', project)
    await page.getByRole('region', { name: 'Overdue' }).getByRole('button', { name: 'More options' }).click()
    await check(page, 'menu', project)
  })
}

test('an empty calendar and schedule', async ({ page }, info) => {
  await page.clock.setFixedTime(morning())
  await clearData(page.context().request)
  await signIn(page)
  await check(page, 'empty-calendar', info.project.name)
  await chooseView(page, 'Week')
  await check(page, 'empty-week', info.project.name)
  await chooseView(page, 'Day')
  await check(page, 'empty-day-view', info.project.name)
  await chooseView(page, 'Month')
  await openSchedule(page)
  await expect(page.getByText('Nothing scheduled')).toBeVisible()
  await check(page, 'empty-schedule', info.project.name)
})

for (const size of SIZES) {
  test(`every view fits a window of ${size}`, async ({ page }, info) => {
    // The phone and tablet projects have a fixed size of their own.
    test.skip(!['chromium', 'firefox', 'webkit'].includes(info.project.name), 'desktop browsers only')
    await seed(page)
    await signIn(page)
    const [width = 0, height = 0] = size.split('x').map(Number)
    await page.setViewportSize({ width, height })
    await page.goto(`/#/calendar/${iso().slice(0, 'YYYY-MM'.length)}`)
    await expect(page.locator('.chip, .more').first()).toBeVisible()
    await checkLayout(page, `calendar at ${size}`)
    await checkTimeGrid(page, 'week', size)
    await checkTimeGrid(page, 'day', size)
    await page.goto('/#/schedule')
    await expect(page.locator('.schedule')).toBeVisible()
    await checkLayout(page, `schedule at ${size}`)
  })
}

async function checkTimeGrid(page: Page, mode: 'week' | 'day', size: string) {
  await page.goto(`/#/calendar/${mode}/${iso()}`)
  await expect(page.locator('.timegrid')).toBeVisible()
  await checkLayout(page, `${mode} at ${size}`)
}

test('large browser text keeps everything readable', async ({ page }) => {
  await seed(page)
  await signIn(page)
  // Set on the element, because the content security policy refuses an added style sheet.
  await page.evaluate(() => document.documentElement.style.setProperty('font-size', '200%', 'important'))
  await checkLayout(page, 'calendar with large text')
  await chooseView(page, 'Week')
  await checkLayout(page, 'week with large text')
  await chooseView(page, 'Day')
  await checkLayout(page, 'day with large text')
  await openSchedule(page)
  await checkLayout(page, 'schedule with large text')
  await page.getByRole('button', { name: 'New', exact: true }).click()
  await checkLayout(page, 'editor with large text')
})

test('every palette is readable and complete in light, dark and black', async ({ page }, info) => {
  test.skip(!['chromium', 'android-phone'].includes(info.project.name), 'two projects are enough for the colours')
  test.setTimeout(EVERY_PALETTE_TEST)
  await seed(page)
  await signIn(page)
  await expectEveryPaletteReadable(page)
})

async function expectEveryPaletteReadable(page: Page) {
  for (const palette of paletteNames) {
    for (const [mode, pureBlack] of [['light', false], ['dark', false], ['dark', true]] as const) {
      const name = `${palette} ${mode}${pureBlack ? ' black' : ''}`
      await applySettings(page, { palette, mode, pureBlack })
      await expect(page.locator('.chip').first()).toBeVisible()
      await checkLayout(page, `calendar in ${name}`)
      await checkAccessibility(page, `calendar in ${name}`)
      await chooseView(page, 'Week')
      await checkAccessibility(page, `week in ${name}`)
      await chooseView(page, 'Month')
      await page.getByRole('button', { name: 'Settings', exact: true }).click()
      await checkAccessibility(page, `settings in ${name}`)
      await page.getByRole('dialog', { name: 'Settings' }).getByRole('button', { name: 'Close' }).click()
    }
  }
}
