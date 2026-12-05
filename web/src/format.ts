import type { ItemState, Repeat } from './types'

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

/** The six weeks, Monday first, that cover a month. */
export function monthGrid(year: number, month: number): string[] {
  const first = new Date(year, month, 1)
  const start = addDays(toIso(first), -((first.getDay() + 6) % 7))
  return Array.from({ length: 42 }, (_, index) => addDays(start, index))
}

export const monthTitle = (year: number, month: number) =>
  new Date(year, month, 1).toLocaleDateString('en-GB', { month: 'long', year: 'numeric' })

/** "Sat 5 Dec", with the year only when it is not the current one. The phone app matches. */
export const shortDate = (iso: string) => {
  const date = fromIso(iso)
  const text = date.toLocaleDateString('en-GB', { weekday: 'short', day: 'numeric', month: 'short' }).replace(',', '')
  return date.getFullYear() === new Date().getFullYear() ? text : `${text} ${date.getFullYear()}`
}

export const shortTime = (time: string) => time.slice(0, 5)

export const timeRange = (start: string | null, end: string | null) =>
  start ? shortTime(start) + (end ? `–${shortTime(end)}` : '') : ''

export const stateLabel: Record<ItemState, string> = {
  REMINDER: 'Reminder',
  DUE: 'Due',
  OVERDUE: 'Overdue',
  PLANNED: 'Planned',
  DONE: 'Done',
  SKIPPED: 'Skipped',
}

const unitName = { DAY: 'day', WEEK: 'week', MONTH: 'month', YEAR: 'year' } as const

export const repeatSummary = (repeat: Repeat | null) => {
  if (!repeat) return 'No repeat'
  const unit = unitName[repeat.unit]
  return repeat.interval === 1 ? `Every ${unit}` : `Every ${repeat.interval} ${unit}s`
}
