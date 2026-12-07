import { useSyncExternalStore } from 'react'
import { applyTheme, defaultAppearance, paletteNames, type Appearance, type Mode, type Palette } from './themes'

export type TimeFormat = 'system' | '12' | '24'
export type WeekStart = 'system' | 'monday' | 'sunday' | 'saturday'
export type CalendarMode = 'month' | 'week' | 'day'

/** The settings of this browser. They are not sent to the server. */
export interface Settings extends Appearance {
  time: TimeFormat
  weekStart: WeekStart
  /** The view that the calendar was last left in. */
  view: CalendarMode
}

export const modes: Mode[] = ['system', 'light', 'dark']
export const timeFormats: TimeFormat[] = ['system', '12', '24']
export const weekStarts: WeekStart[] = ['system', 'monday', 'sunday', 'saturday']
export const calendarModes: CalendarMode[] = ['month', 'week', 'day']

const key = 'task-calendar.settings'

const defaults: Settings = { ...defaultAppearance, time: 'system', weekStart: 'system', view: 'month' }

function pick<T extends string>(value: unknown, allowed: readonly T[], fallback: T): T {
  return allowed.includes(value as T) ? (value as T) : fallback
}

function read(): Settings {
  let stored: Record<string, unknown> = {}
  try {
    stored = JSON.parse(localStorage.getItem(key) ?? '{}') as Record<string, unknown>
  } catch {
    // Unreadable settings are replaced by the defaults.
  }
  return {
    mode: pick(stored.mode, modes, defaults.mode),
    palette: pick<Palette>(stored.palette, paletteNames, defaults.palette),
    pureBlack: stored.pureBlack === true,
    time: pick(stored.time, timeFormats, defaults.time),
    weekStart: pick(stored.weekStart, weekStarts, defaults.weekStart),
    view: pick(stored.view, calendarModes, defaults.view),
  }
}

let current = read()
const listeners = new Set<() => void>()
const systemDark = () => window.matchMedia('(prefers-color-scheme: dark)').matches

function publish() {
  applyTheme(current, systemDark())
  listeners.forEach((listener) => listener())
}

export const getSettings = () => current

export function updateSettings(change: Partial<Settings>) {
  current = { ...current, ...change }
  try {
    localStorage.setItem(key, JSON.stringify(current))
  } catch {
    // Storage may be blocked. The settings then last until the page closes.
  }
  publish()
}

function subscribe(listener: () => void) {
  listeners.add(listener)
  return () => listeners.delete(listener)
}

/** The settings, and a render when they change. */
export const useSettings = () => useSyncExternalStore(subscribe, getSettings)

/** Applies the theme before the first render, and follows the system and other tabs afterwards. */
export function startSettings() {
  applyTheme(current, systemDark())
  window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', publish)
  window.addEventListener('storage', (event) => {
    if (event.key !== key) return
    current = read()
    publish()
  })
}
