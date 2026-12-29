import { act, fireEvent, screen, waitFor, within } from '@testing-library/react'
import { expect, test } from 'vitest'
import { getSettings, startSettings, updateSettings } from '../src/settings'
import { contrast, luminance } from '../src/themes'
import { DARK, media } from './media'
import { click, openPage } from './render'
import { found } from './found'
import type { FakeServer } from './server'

const BLACK_ON_WHITE = 21

const signedIn = (server: FakeServer) => {
  server.sessions = [
    { id: 'a', client: '10.0.0.1', device: 'BROWSER', created: 0, used: 0, current: true },
    { id: 'b', client: '10.0.0.2', device: 'APP', created: 0, used: Date.now(), current: false },
  ]
}

const openSettings = async () => {
  const page = await openPage(signedIn)
  await click(page.user, 'Settings')
  return { ...page, dialog: screen.getByRole('dialog', { name: 'Settings' }) }
}

test('changes the theme, colours and formats of this browser', async () => {
  const { user, dialog } = await openSettings()
  const radio = (name: string) => within(dialog).getByRole('radio', { name })
  const theme = within(within(dialog).getByRole('group', { name: 'Theme' }))
  await user.click(theme.getByRole('radio', { name: 'Dark' }))
  await user.click(radio('Forest'))
  await user.click(within(dialog).getByRole('checkbox', { name: /Pure black/ }))
  await user.click(radio('24-hour'))
  fireEvent.change(within(dialog).getByLabelText('First day of the week'), { target: { value: 'sunday' } })
  fireEvent.change(within(dialog).getByLabelText('First day of the week'), { target: { value: 'never' } })
  expect(getSettings()).toMatchObject({ mode: 'dark', palette: 'forest', pureBlack: true, time: '24', weekStart: 'sunday' })
  expect(document.documentElement.dataset['theme']).toBe('dark')
  await user.click(theme.getByRole('radio', { name: 'Light' }))
  await user.click(theme.getByRole('radio', { name: 'System' }))
  await click(user, 'Close')
  updateSettings({ time: 'system', weekStart: 'system', mode: 'system', palette: 'navy', pureBlack: false })
})

test('signs another device out after the password', async () => {
  const { user, dialog, server } = await openSettings()
  await user.click(await within(dialog).findByRole('button', { name: 'Sign out Phone app at 10.0.0.2' }))
  server.failures.set('DELETE /sessions/b', { status: 403, error: 'Wrong password' })
  await user.type(within(dialog).getByLabelText('Password to confirm'), 'x')
  await user.click(within(dialog).getByRole('button', { name: 'Sign out' }))
  expect((await within(dialog).findByRole('alert')).textContent).toBe('Wrong password')
  server.failures.clear()
  server.sessions = server.sessions.slice(0, 1)
  await user.click(within(dialog).getByRole('button', { name: 'Sign out' }))
  await waitFor(() => expect(within(dialog).queryByText('Phone app at 10.0.0.2')).toBeNull())
  expect(within(dialog).getByText('This device')).toBeDefined()
})

test('says when the devices cannot be listed', async () => {
  const { user, server } = await openPage()
  server.failures.set('GET /sessions', 'offline')
  await click(user, 'Settings')
  expect((await screen.findByRole('alert')).textContent).toBe('Server unreachable')
})

test('follows the system and other tabs', () => {
  startSettings()
  act(() => media.set(DARK, true))
  expect(document.documentElement.dataset['theme']).toBe('dark')
  localStorage.setItem('task-calendar.settings', JSON.stringify({ mode: 'light' }))
  window.dispatchEvent(new StorageEvent('storage', { key: 'other' }))
  expect(getSettings().mode).toBe('system')
  window.dispatchEvent(new StorageEvent('storage', { key: 'task-calendar.settings' }))
  expect(getSettings().mode).toBe('light')
  localStorage.setItem('task-calendar.settings', '{broken')
  window.dispatchEvent(new StorageEvent('storage', { key: 'task-calendar.settings' }))
  expect(getSettings().mode).toBe('system')
  localStorage.setItem('task-calendar.settings', '5')
  window.dispatchEvent(new StorageEvent('storage', { key: 'task-calendar.settings' }))
  expect(getSettings().palette).toBe('navy')
})

test('keeps settings for the page when storage is blocked', () => {
  const store = found(Object.getOwnPropertyDescriptor(Storage.prototype, 'setItem'))
  Object.defineProperty(Storage.prototype, 'setItem', {
    configurable: true,
    value: () => {
      throw new DOMException('blocked')
    },
  })
  try {
    updateSettings({ mode: 'dark' })
    expect(getSettings().mode).toBe('dark')
  } finally {
    Object.defineProperty(Storage.prototype, 'setItem', store)
    updateSettings({ mode: 'system' })
  }
})

test('measures contrast as WCAG does', () => {
  expect(luminance('#FFFFFF')).toBeCloseTo(1)
  expect(contrast('#000000', '#FFFFFF')).toBeCloseTo(BLACK_ON_WHITE)
})
