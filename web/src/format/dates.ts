// Dates are YYYY-MM-DD strings and months YYYY-MM strings, in the time of the browser.
import { DAYS_PER_WEEK } from '../constants'

const DIGITS = 2
const MONTH_LENGTH = 'YYYY-MM'.length
const DAY_OFFSET = 'YYYY-MM-'.length

export const pad = (value: number) => String(value).padStart(DIGITS, '0')

export const toIso = (date: Date) => `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}`

export function fromIso(iso: string): Date {
  const [year = 0, month = 1, day = 1] = iso.split('-').map(Number)
  return new Date(year, month - 1, day)
}

export const todayIso = () => toIso(new Date())

export function addDays(iso: string, days: number): string {
  const date = fromIso(iso)
  date.setDate(date.getDate() + days)
  return toIso(date)
}

export const isIsoDate = (value: string) => /^\d{4}-\d{2}-\d{2}$/.test(value) && toIso(fromIso(value)) === value

/** "2026-12" */
export const monthOf = (iso: string) => iso.slice(0, MONTH_LENGTH)

export const dayOfMonth = (iso: string) => Number(iso.slice(DAY_OFFSET))

export const yearOf = (iso: string) => fromIso(iso).getFullYear()

export function addMonths(month: string, by: number): string {
  const [year = 0, number = 1] = month.split('-').map(Number)
  const date = new Date(year, number - 1 + by, 1)
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}`
}

/** The date in a month on the same day of the month as [iso], or the last day of a shorter month. */
export function inMonth(iso: string, month: string): string {
  const last = fromIso(`${addMonths(month, 1)}-01`)
  last.setDate(0)
  return `${month}-${pad(Math.min(dayOfMonth(iso), last.getDate()))}`
}

/** The date a number of months away, on the same day of the month when it has one. */
export const shiftMonths = (iso: string, by: number) => inMonth(iso, addMonths(monthOf(iso), by))

/** The days of the week from [first]. */
export const sevenDaysFrom = (first: string) =>
  Array.from({ length: DAYS_PER_WEEK }, (_, index) => addDays(first, index))
