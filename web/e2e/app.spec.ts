import { expect, test, type Page } from '@playwright/test'

const password = process.env.APP_PASSWORD ?? 'test-password'

const iso = (offset: number) => {
  const date = new Date()
  date.setDate(date.getDate() + offset)
  const pad = (value: number) => String(value).padStart(2, '0')
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`
}

async function signIn(page: Page) {
  await page.goto('/')
  await page.getByLabel('Password').fill(password)
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('button', { name: 'New entry' })).toBeVisible()
}

const section = (page: Page, name: string) => page.getByRole('complementary').getByRole('region', { name })

async function addEntry(
  page: Page,
  options: { title: string; type?: 'Task' | 'Reminder'; date?: string; repeat?: string },
) {
  await page.getByRole('button', { name: 'New entry' }).click()
  const form = page.getByRole('dialog', { name: 'New entry' })
  await form.getByLabel('Title').fill(options.title)
  await form.getByRole('radio', { name: options.type ?? 'Task' }).check()
  await form.getByLabel('Date').fill(options.date ?? iso(0))
  if (options.repeat) await form.getByLabel('Repeat').selectOption(options.repeat)
  await form.getByRole('button', { name: 'Save' }).click()
  await expect(form).toBeHidden()
}

async function showDay(page: Page, date: string) {
  const cell = page.locator(`[data-date="${date}"]`)
  if (!(await cell.isVisible())) await page.getByRole('button', { name: 'Previous month' }).click()
  await cell.click()
  return page.getByRole('region', { name: 'Selected day' })
}

test('the calendar needs the password', async ({ page }) => {
  await page.goto('/')
  await page.getByLabel('Password').fill('wrong')
  await page.getByRole('button', { name: 'Sign in' }).click()
  await expect(page.getByRole('alert')).toHaveText('Wrong password')
  await expect(page.getByRole('button', { name: 'New entry' })).toBeHidden()
  expect((await page.request.get('/api/due?today=2027-01-01')).status()).toBe(401)
})

test('a task is added, done with a remark, and kept in history', async ({ page }, info) => {
  const title = `Water plants ${info.project.name}`
  await signIn(page)
  await addEntry(page, { title, repeat: 'WEEK' })

  const today = section(page, 'Today')
  await expect(today.getByRole('button', { name: title })).toBeVisible()
  await today.getByRole('listitem').filter({ hasText: title }).getByRole('button', { name: 'Done' }).click()
  const tick = page.getByRole('dialog', { name: title })
  await tick.getByLabel('Remark').fill('Used rain water')
  await tick.getByRole('button', { name: 'Save' }).click()

  await expect(today.getByRole('button', { name: title })).toBeHidden()
  await expect(section(page, 'Upcoming').getByRole('button', { name: title })).toBeVisible()

  const day = await showDay(page, iso(0))
  const done = day.getByRole('listitem').filter({ hasText: title })
  await expect(done).toContainText('Done')
  await expect(done).toContainText('Used rain water')

  await done.getByRole('button', { name: title }).click()
  const view = page.getByRole('dialog', { name: title })
  await expect(view.getByRole('row').filter({ hasText: 'Used rain water' })).toContainText('Done')

  // Removing the record makes the occurrence due again.
  await view.getByRole('button', { name: 'Edit record' }).click()
  await page.getByRole('button', { name: 'Remove record' }).click()
  await expect(view.getByText('No history')).toBeVisible()
  await expect(today.getByRole('button', { name: title })).toBeAttached()
})

test('a missed task is overdue until skipped, and past days show the result', async ({ page }, info) => {
  const title = `Clean filter ${info.project.name}`
  await signIn(page)
  await addEntry(page, { title, date: iso(-1), repeat: 'WEEK' })

  const overdue = section(page, 'Overdue')
  await overdue.getByRole('listitem').filter({ hasText: title }).getByRole('button', { name: 'Skip' }).click()
  const tick = page.getByRole('dialog', { name: title })
  await tick.getByLabel('Remark').fill('Away')
  await tick.getByRole('button', { name: 'Save' }).click()
  await expect(overdue.getByRole('button', { name: title })).toBeHidden()

  const day = await showDay(page, iso(-1))
  const skipped = day.getByRole('listitem').filter({ hasText: title })
  await expect(skipped).toContainText('Skipped')
  await expect(skipped).toContainText('Away')
})

test('a reminder has no tick buttons and can be edited and deleted', async ({ page }, info) => {
  const title = `Birthday ${info.project.name}`
  await signIn(page)
  await addEntry(page, { title, type: 'Reminder', repeat: 'YEAR' })

  const item = section(page, 'Today').getByRole('listitem').filter({ hasText: title })
  await expect(item).toBeVisible()
  await expect(item.getByRole('button', { name: 'Done' })).toHaveCount(0)

  await item.getByRole('button', { name: title }).click()
  await page.getByRole('dialog', { name: title }).getByRole('button', { name: 'Edit' }).click()
  const form = page.getByRole('dialog', { name: 'Edit entry' })
  await form.getByLabel('Title').fill(`${title} renamed`)
  await form.getByLabel('Notes').fill('Send a card')
  await form.getByRole('button', { name: 'Save' }).click()

  const view = page.getByRole('dialog', { name: `${title} renamed` })
  await expect(view).toContainText('Send a card')
  await view.getByRole('button', { name: 'Delete' }).click()
  await view.getByRole('button', { name: 'Confirm delete' }).click()
  await expect(view).toBeHidden()
  await expect(page.getByText(`${title} renamed`)).toHaveCount(0)
})

test('a timed one-off entry shows its times', async ({ page }, info) => {
  const title = `Appointment ${info.project.name}`
  await signIn(page)
  await page.getByRole('button', { name: 'New entry' }).click()
  const form = page.getByRole('dialog', { name: 'New entry' })
  await form.getByLabel('Title').fill(title)
  await form.getByRole('radio', { name: 'Reminder' }).check()
  await form.getByLabel('All day').uncheck()
  await form.getByLabel('Start time').fill('14:30')
  await form.getByLabel('End time').fill('15:15')
  await form.getByRole('button', { name: 'Save' }).click()
  await expect(section(page, 'Today').getByRole('listitem').filter({ hasText: title })).toContainText('14:30–15:15')
})
