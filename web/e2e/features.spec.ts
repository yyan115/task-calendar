import { expect, test, type Locator, type Page } from '@playwright/test'
import { clearData, create, dayCell, iso, isWide, openSchedule, openDay, password, shortToday, signIn, weekly } from './support'

const UNAUTHORIZED = 401
/** A day that every month has. */
const MIDDLE_OF_MONTH = 15

test.beforeEach(async ({ page }) => {
  await clearData(page.context().request)
  await page.context().clearCookies()
})

test('the calendar needs the password', async ({ page }) => {
  await page.goto('/')
  await page.getByLabel('Password').fill('wrong')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('alert')).toHaveText('Wrong password')
  await expect(page.getByRole('button', { name: 'New', exact: true })).toBeHidden()
  expect((await page.request.get('/api/due?today=2027-01-01')).status()).toBe(UNAUTHORIZED)
})

test('a task is added, done, undone and kept in history with a remark', async ({ page }) => {
  await signIn(page)
  await page.getByRole('button', { name: 'New', exact: true }).click()
  const form = page.getByRole('dialog', { name: 'New task' })
  await form.getByLabel('Title').fill('Water plants')
  await form.getByLabel('Repeat').selectOption('WEEK')
  await form.getByRole('button', { name: 'Save' }).click()

  const day = await openDay(page, iso())
  await day.getByRole('button', { name: 'Mark Water plants as done' }).click()
  await expect(page.getByRole('status')).toContainText('Marked as done')
  await page.getByRole('status').getByRole('button', { name: 'Undo' }).click()
  await expect(day.getByRole('button', { name: 'Mark Water plants as done' })).toBeVisible()
  await day.getByRole('button', { name: 'Mark Water plants as done' }).click()
  await expect(day.getByRole('button', { name: 'Edit the record of Water plants' })).toBeVisible()

  await day.getByRole('button', { name: /^Water plants/ }).click()
  const panel = page.getByRole('region', { name: 'Water plants' })
  const record = panel.getByRole('listitem').filter({ hasText: 'Done' })
  const today = await shortToday(page)
  await expect(record).toContainText(`Done ${today}`)
  await expect(record).toContainText(`Due ${today}`)

  await record.getByRole('button').click()
  const result = page.getByRole('dialog', { name: 'Water plants' })
  await result.getByLabel('Remark').fill('Used rain water')
  await result.getByRole('button', { name: 'Save' }).click()
  await expect(record).toContainText('Used rain water')

  await record.getByRole('button').click()
  await page.getByRole('button', { name: 'Remove from history' }).click()
  await expect(panel.getByText('No history yet')).toBeVisible()
})

test('a missed task is overdue until skipped, and the past day shows it', async ({ page }) => {
  await create(page.request, { title: 'Clean filter', date: iso(-1), repeat: weekly })
  await signIn(page)
  await openSchedule(page)
  const overdue = page.getByRole('region', { name: 'Overdue' })
  await expect(overdue).toContainText('Overdue since')
  await overdue.getByRole('button', { name: 'More options' }).click()
  await page.getByRole('button', { name: 'Skip', exact: true }).click()
  await expect(overdue).toBeHidden()

  await page.getByRole('button', { name: 'Calendar', exact: true }).click()
  const day = await openDay(page, iso(-1))
  await expect(day.getByRole('listitem').filter({ hasText: 'Clean filter' })).toContainText('Skipped')
})

test('completing with a remark saves both', async ({ page }) => {
  await signIn(page)
  await create(page.request, { title: 'Water plants', repeat: weekly })
  await page.reload()
  await openSchedule(page)
  await page.getByRole('region', { name: 'Today' }).getByRole('button', { name: 'More options' }).click()
  await page.getByRole('button', { name: 'Complete with remark' }).click()
  const result = page.getByRole('dialog', { name: 'Water plants' })
  await result.getByLabel('Remark').fill('Half of them')
  await result.getByRole('button', { name: 'Save' }).click()
  await expect(page.getByRole('region', { name: 'Upcoming' })).toContainText('Water plants')
})

interface Kind {
  type: 'Task' | 'Event'
  repeat: 'NONE' | 'MONTH'
}

/** Adds an entry of a kind, lets [shows] look at its page, then edits and deletes it. */
async function addEditAndDelete(page: Page, { type, repeat }: Kind, shows: (panel: Locator) => Promise<void>) {
  const title = `Entry ${type} ${repeat}`
  await signIn(page)
  await page.getByRole('button', { name: 'New', exact: true }).click()
  const form = page.getByRole('dialog', { name: 'New task' })
  await form.getByLabel('Title').fill(title)
  await form.getByRole('radio', { name: type }).check()
  const named = page.getByRole('dialog', { name: `New ${type.toLowerCase()}` })
  await named.getByLabel('Repeat').selectOption(repeat)
  await named.getByRole('button', { name: 'Save' }).click()
  await expect(named).toBeHidden()

  await openSchedule(page)
  await page.getByRole('button', { name: new RegExp(`^${title}`) }).click()
  const panel = page.getByRole('region', { name: title })
  await expect(panel.locator('.tag')).toHaveText(type)
  await shows(panel)

  await panel.getByRole('button', { name: 'Edit' }).click()
  const edit = page.getByRole('dialog', { name: `Edit ${type.toLowerCase()}` })
  await edit.getByLabel('Title').fill(`${title} edited`)
  await edit.getByLabel('Notes').fill('A note')
  await edit.getByRole('button', { name: 'Save' }).click()

  const edited = page.getByRole('region', { name: `${title} edited` })
  await expect(edited).toContainText('A note')
  await edited.getByRole('button', { name: 'Delete' }).click()
  await page.getByRole('dialog', { name: `Delete ${type.toLowerCase()}` }).getByRole('button', { name: 'Delete' }).click()
  await expect(edited).toBeHidden()
  await expect(page.getByText(title)).toHaveCount(0)
}

const exactly = (panel: Locator, text: string) => panel.getByText(text, { exact: true })

test('a one-off task shows its due date and can be edited and deleted', async ({ page }) => {
  await addEditAndDelete(page, { type: 'Task', repeat: 'NONE' }, async (panel) => {
    await expect(exactly(panel, 'Repeat')).toHaveCount(0)
    await expect(exactly(panel, 'Due')).toBeVisible()
  })
})

test('a repeating task shows its next date and can be edited and deleted', async ({ page }) => {
  await addEditAndDelete(page, { type: 'Task', repeat: 'MONTH' }, async (panel) => {
    await expect(panel).toContainText('Every month')
    await expect(exactly(panel, 'Next due')).toBeVisible()
  })
})

test('a one-off event has nothing to mark as done and can be edited and deleted', async ({ page }) => {
  await addEditAndDelete(page, { type: 'Event', repeat: 'NONE' }, async (panel) => {
    await expect(exactly(panel, 'Repeat')).toHaveCount(0)
    await expect(panel.getByRole('button', { name: 'Done' })).toHaveCount(0)
  })
})

test('a repeating event shows its repeat and can be edited and deleted', async ({ page }) => {
  await addEditAndDelete(page, { type: 'Event', repeat: 'MONTH' }, async (panel) => {
    await expect(panel).toContainText('Every month')
    await expect(panel.getByRole('button', { name: 'Done' })).toHaveCount(0)
  })
})

test('a custom repeat and times are saved', async ({ page }) => {
  await signIn(page)
  await page.getByRole('button', { name: 'New', exact: true }).click()
  const form = page.getByRole('dialog', { name: 'New task' })
  await form.getByLabel('Title').fill('Change filter')
  await form.getByLabel('Repeat').selectOption('CUSTOM')
  await form.getByLabel('Interval').fill('3')
  await form.getByLabel('Unit').selectOption('MONTH')
  await form.getByLabel('All day').uncheck()
  await form.getByRole('group', { name: 'Start time' }).getByLabel('Hour').selectOption('14')
  await form.getByRole('group', { name: 'Start time' }).getByLabel('Minute').selectOption('30')
  await form.getByRole('group', { name: 'End time' }).getByLabel('Hour').selectOption('15')
  await form.getByRole('group', { name: 'End time' }).getByLabel('Minute').selectOption('15')
  await form.getByRole('button', { name: 'Save' }).click()
  const day = await openDay(page, iso())
  await expect(day.getByRole('listitem')).toContainText('14:30–15:15 · Every 3 months')
})

test('leaving a changed form asks first', async ({ page }) => {
  await signIn(page)
  await page.getByRole('button', { name: 'New', exact: true }).click()
  const form = page.getByRole('dialog', { name: 'New task' })
  await form.getByLabel('Title').fill('Half typed')
  await page.keyboard.press('Escape')
  const question = page.getByRole('dialog', { name: 'Unsaved changes' })
  await question.getByRole('button', { name: 'Keep editing' }).click()
  await expect(form.getByLabel('Title')).toHaveValue('Half typed')
  await form.getByRole('button', { name: 'Cancel' }).click()
  await expect(question.getByRole('button', { name: 'Keep editing' })).toBeFocused()
  await question.getByRole('button', { name: 'Discard' }).click()
  await expect(form).toBeHidden()
})

/** A narrow screen shows the day over the month. A wide one has both side by side. */
async function closeDayPanel(page: Page) {
  if (isWide(page)) return
  await page.locator('.day-panel').getByRole('button', { name: 'Close' }).click()
  await expect(page.locator('.day-panel')).toBeHidden()
}

test('Back and reloading return to the same month and entry', async ({ page }) => {
  const later = new Date()
  later.setDate(MIDDLE_OF_MONTH)
  later.setMonth(later.getMonth() + 2)
  const date = `${later.getFullYear()}-${String(later.getMonth() + 1).padStart(2, '0')}-${MIDDLE_OF_MONTH}`
  const heading = later.toLocaleDateString('en-GB', { month: 'long', year: 'numeric' })
  await signIn(page)
  await create(page.request, { title: 'Far away', date, type: 'REMINDER' })
  await page.reload()
  const month = page.getByRole('heading', { level: 2, name: heading, exact: true })
  await page.getByRole('button', { name: 'Next month' }).click()
  await page.getByRole('button', { name: 'Next month' }).click()
  await expect(month).toBeVisible()

  const day = await openDay(page, date)
  await day.getByRole('button', { name: /^Far away/ }).click()
  const panel = page.getByRole('region', { name: 'Far away' })
  await expect(panel).toBeVisible()
  await page.reload()
  await expect(panel).toBeVisible()
  await page.goBack()
  await expect(panel).toBeHidden()
  await expect(month).toBeVisible()
  await expect(dayCell(page, date)).toBeVisible()
  await closeDayPanel(page)
  await expect(month).toBeVisible()
})

test('the calendar works with the keyboard alone', async ({ page }) => {
  await page.goto('/')
  await expect(page.getByLabel('Password')).toBeFocused()
  await page.keyboard.type(password)
  await page.keyboard.press('Enter')
  const add = page.getByRole('button', { name: 'New', exact: true })
  await expect(add).toBeVisible()
  await add.focus()
  await page.keyboard.press('Enter')
  const form = page.getByRole('dialog', { name: 'New task' })
  await expect(form.getByLabel('Title')).toBeFocused()
  await page.keyboard.type('Keyboard task')
  await page.keyboard.press('Enter')
  await expect(form).toBeHidden()

  await dayCell(page, iso()).focus()
  await page.keyboard.press('ArrowRight')
  await expect(dayCell(page, iso(1))).toBeFocused()
  await page.keyboard.press('ArrowLeft')
  await page.keyboard.press('Enter')
  await expect(page.locator('.day-panel')).toContainText('Keyboard task')
})
