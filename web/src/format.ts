import { text } from './strings'
import type { Repeat } from './types'

const pad = (value: number) => String(value).padStart(2, '0')

export const toIso = (date: Date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`

export const fromIso = (iso: string) => {
  const [year, month, day] = iso.split('-').map(Number)
  return new Date(year, month - 1, day)
}

export const todayIso = () => toIso(new Date())

export const addDays = (iso: string, days: number) => {
  const date = fromIso(iso)
  date.setDate(date.getDate() + days)
  return toIso(date)
}

export const isIsoDate = (value: string) => /^\d{4}-\d{2}-\d{2}$/.test(value) && toIso(fromIso(value)) === value

/** "2026-12" */
export const monthOf = (iso: string) => iso.slice(0, 7)

export const addMonths = (month: string, by: number) => {
  const [year, number] = month.split('-').map(Number)
  const date = new Date(year, number - 1 + by, 1)
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}`
}

/** The six weeks, Monday first, that cover a month. */
export function monthGrid(month: string): string[] {
  const first = fromIso(`${month}-01`)
  const start = addDays(toIso(first), -((first.getDay() + 6) % 7))
  return Array.from({ length: 42 }, (_, index) => addDays(start, index))
}

export const monthTitle = (month: string) =>
  fromIso(`${month}-01`).toLocaleDateString('en-GB', { month: 'long', year: 'numeric' })

const withYear = (date: Date, value: string) =>
  date.getFullYear() === new Date().getFullYear() ? value : `${value} ${date.getFullYear()}`

/** "Sat 5 Dec", with the year only when it is not the current one. The phone app matches. */
export const shortDate = (iso: string) => {
  const date = fromIso(iso)
  const value = date.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short' })
  return withYear(date, value.replace(',', ''))
}

/** "Saturday 5 December" */
export const longDate = (iso: string) => {
  const date = fromIso(iso)
  const value = date.toLocaleDateString('en-GB', { weekday: 'long', day: 'numeric', month: 'long' })
  return withYear(date, value.replace(',', ''))
}

export const shortTime = (time: string) => time.slice(0, 5)

export const timeRange = (start: string | null, end: string | null) =>
  start ? shortTime(start) + (end ? `–${shortTime(end)}` : '') : ''

const unitName = { DAY: 'day', WEEK: 'week', MONTH: 'month', YEAR: 'year' } as const

export const repeatSummary = (repeat: Repeat | null) => {
  if (!repeat) return text.doesNotRepeat
  const unit = unitName[repeat.unit]
  return repeat.interval === 1 ? `Every ${unit}` : `Every ${repeat.interval} ${unit}s`
}
