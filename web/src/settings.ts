import { useSyncExternalStore } from 'react'
import { applyTheme, defaultAppearance, paletteNames, type Appearance, type Mode } from './themes'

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

const pick = <T extends string>(value: unknown, allowed: readonly T[], fallback: T): T =>
  allowed.find((candidate) => candidate === value) ?? fallback

function stored(): Partial<Record<keyof Settings, unknown>> {
  try {
    const value: unknown = JSON.parse(localStorage.getItem(key) ?? '{}')
    return typeof value === 'object' && value !== null ? value : {}
  } catch {
    // Unreadable settings are replaced by the defaults.
    return {}
  }
}

function read(): Settings {
  const value = stored()
  return {
    mode: pick(value.mode, modes, defaults.mode),
    palette: pick(value.palette, paletteNames, defaults.palette),
    pureBlack: value.pureBlack === true,
    time: pick(value.time, timeFormats, defaults.time),
    weekStart: pick(value.weekStart, weekStarts, defaults.weekStart),
    view: pick(value.view, calendarModes, defaults.view),
  }
}

let current = read()
const listeners = new Set<() => void>()
const systemDark = () => window.matchMedia('(prefers-color-scheme: dark)').matches

function publish() {
  applyTheme(current, systemDark())
  listeners.forEach((listener) => {
    listener()
  })
}

export const getSettings = () => current

export function updateSettings(change: Partial<Settings>): void {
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
  return () => {
    listeners.delete(listener)
  }
}

/** The settings, and a render when they change. */
export const useSettings = () => useSyncExternalStore(subscribe, getSettings)

/** Applies the theme before the first render, and follows the system and other tabs afterwards. */
export function startSettings(): void {
  applyTheme(current, systemDark())
  window.matchMedia('(prefers-color-scheme: dark)').addEventListener('change', publish)
  window.addEventListener('storage', (event) => {
    if (event.key !== key) return
    current = read()
    publish()
  })
}
