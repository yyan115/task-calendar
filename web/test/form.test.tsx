import { fireEvent, screen, waitFor, within } from '@testing-library/react'
import { expect, test } from 'vitest'
import { updateSettings } from '../src/settings'
import { click, openPage } from './render'
import { detail } from './server'

const dialog = () => screen.getByRole('dialog')
const field = (label: string) => within(dialog()).getByLabelText(label)
const choose = (label: string, value: string) => fireEvent.change(field(label), { target: { value } })

test('adds a repeating task with times, a custom interval and notes', async () => {
  const { server, user } = await openPage()
  await click(user, 'New')
  await user.type(field('Title'), 'Water')
  await user.click(field('All day'))
  const start = within(screen.getByRole('group', { name: 'Start time' }))
  fireEvent.change(start.getByLabelText('Hour'), { target: { value: '10' } })
  fireEvent.change(start.getByLabelText('Minute'), { target: { value: '30' } })
  choose('Repeat', 'CUSTOM')
  await user.clear(field('Interval'))
  await user.type(field('Interval'), '5')
  choose('Unit', 'WEEK')
  expect(within(dialog()).getByLabelText<HTMLSelectElement>('Next date').value).toBe('FROM_COMPLETION')
  choose('Next date', 'FIXED')
  await user.type(field('Notes'), 'Both')
  fireEvent.change(field('Date'), { target: { value: '2027-02-03' } })
  await click(user, 'Save')
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
  expect(server.made('POST', '/entries')[0]?.body).toMatchObject({
    title: 'Water',
    date: '2027-02-03',
    repeat: { unit: 'WEEK', interval: 5 },
    rule: 'FIXED',
    notes: 'Both',
  })
})

test('adds an event that repeats every month, without a reminder', async () => {
  const { server, user } = await openPage()
  await click(user, 'New')
  await user.type(field('Title'), 'Rent')
  await user.click(within(dialog()).getByRole('radio', { name: 'Event' }))
  expect(screen.getByRole('dialog', { name: 'New event' })).toBeDefined()
  choose('Repeat', 'MONTH')
  choose('Repeat', 'NONE')
  await user.click(field('Reminder'))
  await click(user, 'Save')
  await waitFor(() => expect(server.made('POST', '/entries')).toHaveLength(1))
  expect(server.made('POST', '/entries')[0]?.body).toMatchObject({ type: 'REMINDER', repeat: null, alertTime: null })
})

test('keeps what was typed unless it is thrown away', async () => {
  const { user } = await openPage()
  await click(user, 'New')
  await click(user, 'Cancel')
  expect(screen.queryByRole('dialog')).toBeNull()
  await click(user, 'New')
  await user.type(field('Title'), 'Half')
  const leaving = new Event('beforeunload', { cancelable: true })
  window.dispatchEvent(leaving)
  expect(leaving.defaultPrevented).toBe(true)
  await click(user, 'Cancel')
  await click(user, 'Keep editing')
  await click(user, 'Cancel')
  await click(user, 'Discard')
  expect(screen.queryByRole('dialog')).toBeNull()
})

test('edits a task from its page and shows why it could not be saved', async () => {
  const { server, user } = await openPage((each) => {
    each.details.set(
      'e1',
      detail({
        entry: { ...detail().entry, startTime: '14:00', endTime: '15:00', repeat: { unit: 'MONTH', interval: 3 }, alertTime: '08:00' },
      }),
    )
    window.history.replaceState(null, '', '#/schedule?entry=e1')
  })
  await user.click(await screen.findByRole('button', { name: 'Edit' }))
  expect(screen.getByRole('dialog', { name: 'Edit task' })).toBeDefined()
  expect(field('Next due date')).toBeDefined()
  server.failures.set('PUT /entries/e1', { status: 400, error: 'Title required' })
  await click(user, 'Save')
  expect((await within(dialog()).findByRole('alert')).textContent).toBe('Title required')
  server.failures.clear()
  await click(user, 'Save')
  await waitFor(() => expect(screen.queryByRole('dialog')).toBeNull())
  expect(server.made('PUT', '/entries/e1')).toHaveLength(2)
})

test('types times on a twelve hour clock', async () => {
  updateSettings({ time: '12' })
  const { server, user } = await openPage()
  await click(user, 'New')
  await user.type(field('Title'), 'Lunch')
  await user.click(field('All day'))
  const start = within(screen.getByRole('group', { name: 'Start time' }))
  fireEvent.change(start.getByLabelText('AM or PM'), { target: { value: 'pm' } })
  fireEvent.change(start.getByLabelText('Hour'), { target: { value: '12' } })
  fireEvent.change(start.getByLabelText('AM or PM'), { target: { value: 'am' } })
  fireEvent.change(start.getByLabelText('Hour'), { target: { value: '1' } })
  const end = within(screen.getByRole('group', { name: 'End time' }))
  expect(end.getByLabelText<HTMLSelectElement>('Minute').disabled).toBe(true)
  fireEvent.change(end.getByLabelText('Hour'), { target: { value: '2' } })
  fireEvent.change(end.getByLabelText('Hour'), { target: { value: '' } })
  await click(user, 'Save')
  await waitFor(() => expect(server.made('POST', '/entries')).toHaveLength(1))
  expect(server.made('POST', '/entries')[0]?.body).toMatchObject({ startTime: '01:00', endTime: null })
  updateSettings({ time: 'system' })
})
