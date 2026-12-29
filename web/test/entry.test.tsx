import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import { expect, test } from 'vitest'
import { longDate, shortDate } from '../src/format/text'
import { click, openPage, today } from './render'
import { detail, type FakeServer } from './server'

const history = (server: FakeServer) => {
  server.details.set(
    'e1',
    detail({
      entry: { ...detail().entry, date: '2026-01-02', repeat: { unit: 'WEEK', interval: 1 }, alertTime: '12:00', notes: 'Both pots' },
      pending: today,
      formDate: today,
      records: [
        { entryId: 'e1', dueDate: '2026-12-19', action: 'DONE', actedDate: '2026-12-19', remark: 'Rain' },
        { entryId: 'e1', dueDate: '2026-12-26', action: 'SKIPPED', actedDate: '2026-12-26', remark: '' },
      ],
    }),
  )
  server.details.set(
    'e2',
    detail({
      entry: {
        ...detail().entry,
        id: 'e2',
        title: 'Dentist',
        type: 'REMINDER',
        date: today,
        startTime: '09:00',
        endTime: '10:00',
        repeat: { unit: 'YEAR', interval: 1 },
        rule: 'FROM_COMPLETION',
      },
      pending: null,
    }),
  )
}

const openRow = async (title: string) => {
  const page = await openPage(history)
  await page.user.click(screen.getByRole('button', { name: 'Schedule' }))
  await page.user.click(within(screen.getByRole('region', { name: 'Today' })).getByText(title))
  return page
}

test('shows a task with its next date, facts and history', async () => {
  const { user } = await openRow('Water plants')
  const panel = await screen.findByRole('region', { name: 'Water plants' })
  expect(within(panel).getByText('Next due')).toBeDefined()
  expect(within(panel).getByText('Every week · Fixed schedule')).toBeDefined()
  expect(within(panel).getByText('Both pots')).toBeDefined()
  await user.click(within(panel).getByRole('button', { name: /Done .*Rain/ }))
  expect(screen.getByRole('dialog', { name: 'Water plants' })).toBeDefined()
  await click(user, 'Cancel')
  await user.click(within(panel).getByRole('button', { name: new RegExp(`Skipped ${shortDate('2026-12-26')}`) }))
  await click(user, 'Cancel')
  await user.click(within(panel).getByRole('button', { name: 'Skip' }))
  await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
  await user.click(within(panel).getByRole('button', { name: 'Done' }))
  await click(user, 'Cancel')
  await click(user, 'Back')
  await waitFor(() => expect(screen.queryByRole('region', { name: 'Water plants' })).toBeNull())
})

test('deletes a task after asking, and shows why it could not', async () => {
  const { user, server } = await openRow('Water plants')
  await screen.findByRole('region', { name: 'Water plants' })
  server.failures.set('DELETE /entries/e1', { status: 500, error: 'Locked' })
  await click(user, 'Delete')
  await user.click(within(screen.getByRole('dialog', { name: 'Delete task' })).getByRole('button', { name: 'Cancel' }))
  await click(user, 'Delete')
  await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Delete' }))
  expect((await screen.findByRole('alert')).textContent).toBe('Locked')
  server.failures.clear()
  await click(user, 'Delete')
  await user.click(within(screen.getByRole('dialog')).getByRole('button', { name: 'Delete' }))
  await waitFor(() => expect(screen.queryByRole('region', { name: 'Water plants' })).toBeNull())
})

test('shows an event, deletes it with its own question, and an entry that is gone', async () => {
  const page = await openPage((server) => {
    history(server)
    window.history.replaceState(null, '', '#/schedule?entry=e2')
  })
  const panel = await screen.findByRole('region', { name: 'Dentist' })
  expect(within(panel).getByText(new RegExp(longDate(today)))).toBeDefined()
  expect(within(panel).getByText('Every year')).toBeDefined()
  expect(within(panel).getByText('Off')).toBeDefined()
  await click(page.user, 'Delete')
  expect(screen.getByRole('dialog', { name: 'Delete event' })).toBeDefined()
  act(() => {
    window.history.pushState(null, '', '#/schedule?entry=missing')
    window.dispatchEvent(new PopStateEvent('popstate'))
  })
  expect((await screen.findByRole('alert')).textContent).toBe('Not found')
  await click(page.user, 'Back')
  await waitFor(() => expect(screen.queryByRole('alert')).toBeNull())
})

test('says a finished task is completed, on a narrow screen', async () => {
  await openPage((server) => {
    server.details.set('e1', detail({ pending: null }))
    window.history.replaceState(null, '', '#/schedule?entry=e1')
  }, false)
  const panel = await screen.findByRole('region', { name: 'Water plants' })
  expect(within(panel).getByText('Completed')).toBeDefined()
  expect(within(panel).getByText('No history yet')).toBeDefined()
  fireEvent.click(within(panel).getByRole('button', { name: 'Edit' }))
  expect(screen.getByRole('dialog', { name: 'Edit task' })).toBeDefined()
})

test('says that a task counts its next date from the completion', async () => {
  await openPage((server) => {
    const entry = { ...detail().entry, repeat: { unit: 'MONTH' as const, interval: 1 }, rule: 'FROM_COMPLETION' as const }
    server.details.set('e1', detail({ entry }))
    window.history.replaceState(null, '', '#/schedule?entry=e1')
  })
  const panel = await screen.findByRole('region', { name: 'Water plants' })
  expect(within(panel).getByText('Every month · After completion')).toBeDefined()
})

test('shows an overdue task in red with the day it was due', async () => {
  await openPage((server) => {
    server.details.set('e1', detail({ pending: '2026-01-02' }))
    window.history.replaceState(null, '', '#/schedule?entry=e1')
  })
  const panel = await screen.findByRole('region', { name: 'Water plants' })
  expect(within(panel).getByText(`Overdue since ${shortDate('2026-01-02')}`)).toBeDefined()
  expect(within(panel).getByText('Due')).toBeDefined()
})
