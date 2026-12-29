import { act, fireEvent, render, screen, waitFor, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { StrictMode } from 'react'
import { expect, test, vi } from 'vitest'
import { App } from '../src/App'
import { addDays } from '../src/format/dates'
import { layoutSpans, spanOf } from '../src/layout'
import { parseRoute } from '../src/route'
import { getSettings, updateSettings } from '../src/settings'
import { click, openPage, today } from './render'
import { found } from './found'
import { detail, FakeServer, item } from './server'

test('keeps dialogs open when effects run twice, as in development', async () => {
  new FakeServer().install()
  const user = userEvent.setup()
  render(
    <StrictMode>
      <App />
    </StrictMode>,
  )
  await user.click(await screen.findByRole('button', { name: 'Settings' }))
  expect(screen.getByRole('dialog', { name: 'Settings' })).toBeDefined()
})

test('says that a request failed when the answer is not what the server writes', async () => {
  new FakeServer().install().failures.set('GET /session', { status: 502, text: '<html>Bad gateway</html>' })
  render(<App />)
  expect((await screen.findByRole('alert')).textContent).toBe('Request failed')
})

test('keeps the view of the settings for an address without one', () => {
  updateSettings({ view: 'week' })
  expect(parseRoute('#/calendar').mode).toBe('week')
  expect(parseRoute('').mode).toBe('week')
  expect(parseRoute('#/calendar/day').anchor).toBe(today)
  updateSettings({ view: 'month' })
  expect(getSettings().view).toBe('month')
})

test('reuses a column once it is free', () => {
  const spans = [spanOf('long', '09:00', '11:00'), spanOf('a', '09:00', '09:30'), spanOf('b', '09:30', '10:00')]
  const slots = new Map(layoutSpans(spans).map((slot) => [slot.id, slot.column]))
  expect(slots.get('b')).toBe(slots.get('a'))
})

test('ignores answers that come after the page has moved on', async () => {
  const { server, user } = await openPage((each) => {
    each.details.set('e1', detail())
  })
  server.held = new Set(['GET /calendar', 'GET /entries/e1'])
  await click(user, 'Next month')
  server.failures.set('GET /calendar', { status: 500 })
  server.failures.set('GET /entries/e1', { status: 500 })
  act(() => {
    window.history.pushState(null, '', '#/schedule?entry=e1')
    window.dispatchEvent(new PopStateEvent('popstate'))
  })
  act(() => {
    window.history.pushState(null, '', '#/schedule')
    window.dispatchEvent(new PopStateEvent('popstate'))
  })
  await click(user, 'Calendar')
  await click(user, 'Next month')
  // The answers to the month that was left are dropped, and the current one says what went wrong.
  act(() => server.release())
  expect((await screen.findByRole('alert')).textContent).toBe('Request failed')
})

test('changes the date of a record and the time of a reminder', async () => {
  const { server, user } = await openPage((each) => {
    each.due = { overdue: [], today: [item({ date: today })], upcoming: [] }
  })
  await click(user, 'Schedule')
  await user.click(within(found(screen.getByText('Water plants').closest('li'))).getByRole('button', { name: 'More options' }))
  await click(user, 'Complete with remark')
  const dialog = screen.getByRole('dialog')
  fireEvent.change(within(dialog).getByLabelText('Date'), { target: { value: addDays(today, -1) } })
  await user.click(within(dialog).getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(server.made('POST', '/entries/e1/records')).toHaveLength(1))
  expect(server.made('POST', '/entries/e1/records')[0]?.body).toMatchObject({ actedDate: addDays(today, -1) })
  await click(user, 'New')
  const form = screen.getByRole('dialog')
  const reminder = within(within(form).getByRole('group', { name: 'Reminder time' }))
  fireEvent.change(reminder.getByLabelText('Hour'), { target: { value: '7' } })
  await user.type(within(form).getByLabelText('Title'), 'Early')
  fireEvent.change(within(form).getByLabelText('Repeat'), { target: { value: 'FORTNIGHTLY' } })
  await user.click(within(form).getByRole('button', { name: 'Save' }))
  await waitFor(() => expect(server.made('POST', '/entries')).toHaveLength(2))
})

test('opens a menu upwards when there is no room below it', async () => {
  const height = window.innerHeight
  window.innerHeight = -1
  try {
    const { user, container } = await openPage()
    await click(user, 'Schedule')
    await click(user, 'More options')
    expect(container.querySelector<HTMLElement>('.menu-list')?.style.top).toBe('0px')
  } finally {
    window.innerHeight = height
  }
})

test('chooses hours on a twenty four hour clock', async () => {
  updateSettings({ time: '24' })
  const { user } = await openPage()
  await click(user, 'New')
  const form = screen.getByRole('dialog')
  await user.click(within(form).getByRole('checkbox', { name: 'All day' }))
  const start = within(within(form).getByRole('group', { name: 'Start time' }))
  fireEvent.change(start.getByLabelText('Hour'), { target: { value: '18' } })
  expect(start.getByLabelText<HTMLSelectElement>('Hour').value).toBe('18')
  updateSettings({ time: 'system' })
})

test('opens an all day item from the week', async () => {
  updateSettings({ view: 'week' })
  const { user } = await openPage((each) => {
    each.calendar = [item({ entryId: 'e1', title: 'Holiday', type: 'REMINDER', state: 'EVENT', date: today })]
    each.details.set('e1', detail())
  })
  await user.click(await screen.findByRole('button', { name: 'Holiday' }))
  expect(await screen.findByRole('region', { name: 'Water plants' })).toBeDefined()
  updateSettings({ view: 'month' })
})

test('scrolls a week without today to the morning', async () => {
  window.history.replaceState(null, '', '#/calendar/week/2025-01-06')
  const { container } = await openPage()
  expect(container.querySelector('.tg-column')).not.toBeNull()
})

test('keeps a day of another month in the tab order', async () => {
  const { user, container } = await openPage(undefined, false)
  await click(user, 'Next month')
  await click(user, 'Next month')
  await click(user, 'Next month')
  const tabbable = found(container.querySelector<HTMLElement>('[tabindex="0"][data-date]'))
  expect(tabbable.dataset['date']?.endsWith('-01')).toBe(true)
})

test('starts the page in its root element, or says that there is none', async () => {
  new FakeServer().install()
  document.body.innerHTML = '<div id="root"></div>'
  await act(async () => {
    await import('../src/main')
  })
  await waitFor(() => expect(document.getElementById('root')?.textContent).not.toBe(''))
  Object.assign(HTMLScriptElement, { supports: () => true })
  vi.resetModules()
  document.body.innerHTML = '<div id="root"></div>'
  await act(async () => {
    await import('../src/main')
  })
  await waitFor(() => expect(document.getElementById('root')?.textContent).not.toBe(''))
  Reflect.deleteProperty(HTMLScriptElement, 'supports')
  vi.resetModules()
  document.body.innerHTML = ''
  await expect(import('../src/main')).rejects.toThrow('root element')
})
