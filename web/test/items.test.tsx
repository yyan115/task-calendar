import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import { expect, test, vi } from 'vitest'
import { click, openPage, today } from './render'
import { found } from './found'
import { item, type FakeServer } from './server'

const PAST_THE_TOAST_MILLIS = 7_000

const scheduled = (server: FakeServer) => {
  server.due = {
    overdue: [item({ entryId: 'late', title: 'Filter', state: 'OVERDUE', date: '2026-01-02' })],
    today: [item({ title: 'Plants', date: today, repeat: { unit: 'WEEK', interval: 2 } })],
    upcoming: [
      item({ entryId: 'e2', title: 'Dentist', type: 'REMINDER', state: 'EVENT', date: '2030-01-02', startTime: '09:00', endTime: '10:00' }),
      item({ entryId: 'e3', title: 'Plan', state: 'PLANNED', date: '2030-02-02', startTime: '09:00' }),
    ],
  }
  server.calendar = [
    item({ entryId: 'd', title: 'Rent', state: 'DONE', date: today, actedDate: today, remark: 'paid' }),
    item({ entryId: 's', title: 'Bins', state: 'SKIPPED', date: today, actedDate: null }),
  ]
}

test('groups the schedule and marks a task done, which can be undone', async () => {
  const { server, user } = await openPage(scheduled)
  await click(user, 'Schedule')
  expect(screen.getByRole('region', { name: 'Overdue' })).toBeDefined()
  await click(user, 'Mark Plants as done')
  expect(await screen.findByText('Marked as done')).toBeDefined()
  expect(server.made('POST', '/entries/e1/records')).toHaveLength(1)
  await click(user, 'Undo')
  await waitFor(() => expect(server.made('DELETE', '/entries/e1/records')).toHaveLength(1))
  expect(screen.queryByText('Marked as done')).toBeNull()
})

test('says when a day has nothing due and when nothing is scheduled at all', async () => {
  const { user, server } = await openPage((each) => {
    each.due = { overdue: [], today: [], upcoming: [item({ date: '2030-01-02' })] }
  })
  await click(user, 'Schedule')
  expect(screen.getByText('Nothing due today')).toBeDefined()
  server.due = { overdue: [], today: [], upcoming: [] }
  act(() => {
    window.dispatchEvent(new Event('focus'))
  })
  expect(await screen.findByText('Nothing scheduled')).toBeDefined()
})

test('skips a task from its menu and takes the toast away after a while', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  try {
    const { server, user } = await openPage(scheduled)
    await click(user, 'Schedule')
    const row = found(screen.getByText('Plants').closest('li'))
    await user.click(within(row).getByRole('button', { name: 'More options' }))
    await click(user, 'Skip')
    expect(await screen.findByText('Marked as skipped')).toBeDefined()
    expect(server.made('POST', '/entries/e1/records')[0]?.body).toMatchObject({ action: 'SKIPPED' })
    await act(() => vi.advanceTimersByTimeAsync(PAST_THE_TOAST_MILLIS))
    expect(screen.queryByText('Marked as skipped')).toBeNull()
  } finally {
    vi.useRealTimers()
  }
})

test('closes a menu on Escape, a click elsewhere, scrolling and resizing', async () => {
  const { user } = await openPage(scheduled)
  await click(user, 'Schedule')
  const more = within(found(screen.getByText('Plants').closest('li'))).getByRole('button', { name: 'More options' })
  const open = async () => {
    await user.click(more)
    expect(screen.getByRole('button', { name: 'Complete with remark' })).toBeDefined()
  }
  const closed = () => expect(screen.queryByRole('button', { name: 'Complete with remark' })).toBeNull()
  await open()
  fireEvent.keyDown(more, { key: 'a' })
  fireEvent.keyDown(more, { key: 'Escape' })
  closed()
  await open()
  fireEvent.pointerDown(more)
  fireEvent.pointerDown(document.body)
  closed()
  await open()
  fireEvent.scroll(window)
  closed()
  await open()
  fireEvent(window, new Event('resize'))
  closed()
  await open()
  await user.click(more)
  closed()
})

test('completes a task with a remark, and shows why it could not', async () => {
  const { server, user } = await openPage(scheduled)
  await click(user, 'Schedule')
  await user.click(within(found(screen.getByText('Plants').closest('li'))).getByRole('button', { name: 'More options' }))
  await click(user, 'Complete with remark')
  const dialog = screen.getByRole('dialog', { name: 'Plants' })
  server.failures.set('POST /entries/e1/records', { status: 400, error: 'No longer due' })
  await user.type(within(dialog).getByLabelText('Remark'), 'Rain water')
  await user.click(within(dialog).getByRole('radio', { name: 'Skipped' }))
  fireEvent.change(within(dialog).getByLabelText('Date'), { target: { value: today } })
  await user.click(within(dialog).getByRole('button', { name: 'Save' }))
  expect((await within(dialog).findByRole('alert')).textContent).toBe('No longer due')
  server.failures.clear()
  await user.click(within(dialog).getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
})

test('edits and removes a record, from the list of a day', async () => {
  const { server, user, container } = await openPage(scheduled)
  await user.click(found(container.querySelector<HTMLElement>(`[data-date="${today}"]`)))
  await click(user, 'Edit the record of Rent')
  const dialog = screen.getByRole('dialog', { name: 'Rent' })
  expect(within(dialog).getByDisplayValue('paid')).toBeDefined()
  await user.click(within(dialog).getByRole('button', { name: 'Remove from history' }))
  await waitFor(() => expect(server.made('DELETE', '/entries/d/records')).toHaveLength(1))
  await click(user, 'Edit the record of Bins')
  await user.click(within(screen.getByRole('dialog', { name: 'Bins' })).getByRole('button', { name: 'Close' }))
  expect(screen.queryByRole('dialog')).toBeNull()
  await click(user, 'Edit the record of Bins')
  fireEvent(screen.getByRole('dialog', { name: 'Bins' }), new Event('cancel', { cancelable: true }))
  expect(screen.queryByRole('dialog')).toBeNull()
})

test('says when a change could not be made', async () => {
  const { server, user } = await openPage(scheduled)
  server.failures.set('POST /entries/e1/records', 'offline')
  await click(user, 'Schedule')
  await click(user, 'Mark Plants as done')
  expect((await screen.findByRole('alert')).textContent).toBe('Server unreachable')
})
