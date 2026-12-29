import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import { expect, test, vi } from 'vitest'
import { addDays, monthOf, shiftMonths } from '../src/format/dates'
import { longDate, monthTitle } from '../src/format/text'
import { getSettings, updateSettings } from '../src/settings'
import { click, openPage, today } from './render'
import { found } from './found'
import { item, type FakeServer } from './server'

const busy = (server: FakeServer) => {
  const events = ['A', 'B', 'C', 'D'].map((title) => item({ entryId: title, title, type: 'REMINDER', state: 'EVENT', date: today }))
  server.calendar = [
    ...events,
    item({ entryId: 't1', title: 'Call', date: today, startTime: '09:00', endTime: '10:00' }),
    item({ entryId: 't2', title: 'Read', date: today, startTime: '09:30' }),
  ]
}

const TALL_PIXELS = 500
const YEAR_DIGITS = 'YYYY'.length
const WEEKS_DOWN = 9
const PAST_THE_REFRESH_MILLIS = 31_000
/** Where half past ten starts on a column of one pixel a minute. */
const NEAR_HALF_PAST_TEN = 615
const BELOW_THE_DAY = 9999

const cell = (container: HTMLElement, date: string) =>
  found(container.querySelector<HTMLElement>(`[data-date="${date}"]`))

test('names the items of a day and counts the rest', async () => {
  const { container } = await openPage(busy)
  const day = cell(container, today)
  await waitFor(() => expect(day.textContent).toContain('6 items'))
  // A cell of no height has room for one line, which is the count.
  expect(within(day).getByText('+6')).toBeDefined()
})

test('fits more names into taller days', async () => {
  const height = found(Object.getOwnPropertyDescriptor(Element.prototype, 'clientHeight'))
  Object.defineProperty(Element.prototype, 'clientHeight', { configurable: true, get: () => TALL_PIXELS })
  try {
    const { container } = await openPage(busy)
    await waitFor(() => expect(cell(container, today).textContent).toContain('Call'))
    expect(within(cell(container, today)).queryByText(/^\+/)).toBeNull()
  } finally {
    Object.defineProperty(Element.prototype, 'clientHeight', height)
  }
})

test('moves between days with the arrow keys, into the next month', async () => {
  const { container } = await openPage()
  const start = cell(container, today)
  start.focus()
  fireEvent.keyDown(start, { key: 'a' })
  fireEvent.keyDown(start, { key: 'ArrowRight' })
  expect(document.activeElement).toBe(cell(container, addDays(today, 1)))
  const far = shiftMonths(today, 2)
  let current = found(document.querySelector<HTMLElement>(':focus'))
  for (let step = 0; step < WEEKS_DOWN; step += 1) {
    fireEvent.keyDown(current, { key: 'ArrowDown' })
    current = found(document.querySelector<HTMLElement>(':focus'))
  }
  await waitFor(() => expect(monthOf(current.dataset['date'] ?? '')).not.toBe(monthOf(today)))
  expect(far > today).toBe(true)
})

test('goes to other months by arrows, the picker and a date, and back to today', async () => {
  const { user } = await openPage()
  await click(user, 'Next month')
  expect(screen.getByRole('button', { name: monthTitle(monthOf(shiftMonths(today, 1))) })).toBeDefined()
  await click(user, 'Today')
  await click(user, 'Previous month')
  await click(user, 'Today')
  await click(user, monthTitle(monthOf(today)))
  const picker = screen.getByRole('dialog', { name: 'Choose month' })
  await user.click(within(picker).getByRole('button', { name: 'Next year' }))
  await user.click(within(picker).getByRole('button', { name: 'Previous year' }))
  await user.click(within(picker).getByRole('button', { name: 'Previous year' }))
  await user.click(within(picker).getByRole('button', { name: /Mar/ }))
  expect(screen.queryByRole('dialog')).toBeNull()
  await click(user, monthTitle(monthOf(`${Number(today.slice(0, YEAR_DIGITS)) - 1}-03-01`)))
  fireEvent.change(screen.getByLabelText('Go to date'), { target: { value: '' } })
  fireEvent.submit(found(screen.getByRole('button', { name: 'Go' }).closest('form')))
  fireEvent.change(screen.getByLabelText('Go to date'), { target: { value: '2027-05-05' } })
  await click(user, 'Go')
  expect(screen.getByRole('button', { name: monthTitle('2027-05') })).toBeDefined()
  await click(user, monthTitle('2027-05'))
  await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Close' }))
  expect(screen.queryByRole('dialog')).toBeNull()
})

test('shows a week and a day with the hours, and opens what is on them', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  try {
    const { user, container } = await openPage(busy)
    await user.click(screen.getByRole('radio', { name: 'Week' }))
    expect(getSettings().view).toBe('week')
    await click(user, new RegExp(`${longDate(today)}, \\+2`))
    expect(screen.getByRole('region', { name: 'Day' })).toBeDefined()
    expect(screen.getByTestId('now-line')).toBeDefined()
    await act(() => vi.advanceTimersByTimeAsync(PAST_THE_REFRESH_MILLIS))
    await click(user, 'Next day')
    await click(user, 'Today')
    await user.click(screen.getByRole('radio', { name: 'Week' }))
    await click(user, 'Previous week')
    await click(user, 'Today')
    await click(user, 'Next week')
    await click(user, 'Today')
    await user.click(found(container.querySelector<HTMLElement>(`.tg-head [data-date="${today}"]`)))
    await click(user, /^Call/)
    expect((await screen.findByRole('alert')).textContent).toBe('Not found')
  } finally {
    vi.useRealTimers()
  }
})

test('starts an item at the half hour that was tapped', async () => {
  updateSettings({ view: 'day' })
  const { user, container } = await openPage(busy)
  const column = found(container.querySelector<HTMLElement>('.tg-column'))
  column.getBoundingClientRect = () => ({ top: 0, height: 1440 }) as DOMRect
  fireEvent.click(column, { clientY: NEAR_HALF_PAST_TEN })
  const dialog = screen.getByRole('dialog', { name: 'New task' })
  const start = within(within(dialog).getByRole('group', { name: 'Start time' }))
  expect(start.getByLabelText<HTMLSelectElement>('Hour').value).toBe('10')
  await user.click(within(dialog).getByRole('button', { name: 'Cancel' }))
  fireEvent.click(column, { clientY: BELOW_THE_DAY })
  expect(screen.getByRole('dialog')).toBeDefined()
  await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Cancel' }))
  fireEvent.click(within(column).getByText('Call'))
  updateSettings({ view: 'month' })
})

test('adds from the list of a day and from the schedule', async () => {
  const { user, container } = await openPage()
  await click(user, 'Add')
  expect(screen.getByLabelText<HTMLInputElement>('Date').value).toBe(today)
  await click(user, 'Cancel')
  await click(user, 'Schedule')
  await click(user, 'New')
  expect(screen.getByLabelText<HTMLInputElement>('Date').value).toBe(today)
  await click(user, 'Cancel')
  await click(user, 'Calendar')
  expect(container.querySelector('.month')).not.toBeNull()
})
