import { act, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { expect, test, vi } from 'vitest'
import { App } from '../src/App'
import { api, ApiError } from '../src/api'
import { messageOf } from '../src/errors'
import { longDate } from '../src/format/text'
import { isSupportedBrowser } from '../src/support'
import { media, WIDE } from './media'
import { click, openPage, today } from './render'
import { HOUR_MILLIS } from '../src/constants'
import { found } from './found'
import { FakeServer } from './server'

const UNAVAILABLE = 503

test('signs in with the password and says when it is wrong', async () => {
  const server = new FakeServer().install()
  server.signedIn = false
  const user = userEvent.setup()
  render(<App />)
  await user.type(await screen.findByLabelText('Password'), 'nope')
  await click(user, 'Sign in')
  expect((await screen.findByRole('alert')).textContent).toBe('Wrong password')
  await user.clear(screen.getByLabelText('Password'))
  await user.type(screen.getByLabelText('Password'), server.password)
  await click(user, 'Sign in')
  expect(await screen.findByRole('button', { name: 'New' })).toBeDefined()
})

test('says that the server cannot be reached', async () => {
  new FakeServer().install().failures.set('GET /session', 'offline')
  render(<App />)
  expect((await screen.findByRole('alert')).textContent).toBe('Server unreachable')
})

test('shows a failure without words of its own', async () => {
  const server = new FakeServer().install()
  server.failures.set('GET /session', { status: 500 })
  render(<App />)
  expect((await screen.findByRole('alert')).textContent).toBe('Request failed')
  server.failures.set('GET /session', { status: UNAVAILABLE, error: 'Restarting' })
  await expect(api.session()).rejects.toEqual(new ApiError(UNAVAILABLE, 'Restarting'))
  expect(messageOf('plain')).toBe('plain')
})

test('goes to the sign in page on signing out, even when the server is gone', async () => {
  const { server, user } = await openPage()
  server.failures.set('POST /logout', 'offline')
  await click(user, 'Sign out')
  expect(await screen.findByLabelText('Password')).toBeDefined()
})

test('goes to the sign in page when the session has ended', async () => {
  const { server } = await openPage()
  server.signedIn = false
  act(() => {
    window.dispatchEvent(new Event('focus'))
  })
  expect(await screen.findByLabelText('Password')).toBeDefined()
})

test('says when the calendar cannot be loaded and loads it again after a while', async () => {
  vi.useFakeTimers({ shouldAdvanceTime: true })
  try {
    const { server } = await openPage((each) => each.failures.set('GET /calendar', { status: 500 }))
    expect((await screen.findByRole('alert')).textContent).toBe('Request failed')
    server.failures.clear()
    const before = server.made('GET', '/calendar').length
    await act(() => vi.advanceTimersByTimeAsync(HOUR_MILLIS))
    await waitFor(() => expect(server.made('GET', '/calendar').length).toBeGreaterThan(before))
    expect(screen.queryByRole('alert')).toBeNull()
  } finally {
    vi.useRealTimers()
  }
})

test('opens the list of a day over the calendar on a narrow screen', async () => {
  const { user, container } = await openPage(undefined, false)
  expect(container.querySelector('.day-panel')).toBeNull()
  await user.click(found(container.querySelector<HTMLElement>(`[data-date="${today}"]`)))
  expect(screen.getByRole('region', { name: longDate(today) })).toBeDefined()
  await click(user, 'Close')
  await waitFor(() => expect(container.querySelector('.day-panel')).toBeNull())
  await user.click(found(container.querySelector<HTMLElement>(`[data-date="${today}"]`)))
  await user.click(found(container.querySelector('.scrim')))
  await waitFor(() => expect(container.querySelector('.day-panel')).toBeNull())
  act(() => media.set(WIDE, true))
  expect(container.querySelector('aside .day-panel')).not.toBeNull()
})

test('knows which browsers are new enough', () => {
  expect(isSupportedBrowser()).toBe(false)
  Object.assign(HTMLScriptElement, { supports: (type: string) => type === 'importmap' })
  expect(isSupportedBrowser()).toBe(true)
  Reflect.deleteProperty(HTMLScriptElement, 'supports')
})
