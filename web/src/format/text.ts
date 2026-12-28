// Dates as they are shown.
import { DAYS_PER_WEEK } from '../constants'
import { addDays, fromIso } from './dates'
import { formatter } from './formatter'

const withYear = (date: Date, options: Intl.DateTimeFormatOptions): Intl.DateTimeFormatOptions =>
  date.getFullYear() === new Date().getFullYear() ? options : { ...options, year: 'numeric' }

export const monthTitle = (month: string) =>
  formatter({ month: 'long', year: 'numeric' }).format(fromIso(`${month}-01`))

/** "Sat 5 Dec", with the year only when it is not the current one. The phone app matches. */
export function shortDate(iso: string): string {
  const date = fromIso(iso)
  return formatter(withYear(date, { weekday: 'short', day: 'numeric', month: 'short' })).format(date)
}

/** "Saturday 5 December" */
export function longDate(iso: string): string {
  const date = fromIso(iso)
  return formatter(withYear(date, { weekday: 'long', day: 'numeric', month: 'long' })).format(date)
}

/** "Dec" */
export const monthName = (month: string) => formatter({ month: 'short' }).format(fromIso(`${month}-01`))

/** "30 Nov – 6 Dec 2026", the days that a week covers. */
export const weekTitle = (first: string) =>
  formatter({ day: 'numeric', month: 'short', year: 'numeric' }).formatRange(
    fromIso(first),
    fromIso(addDays(first, DAYS_PER_WEEK - 1)),
  )

export const weekdayName = (iso: string, style: 'short' | 'long' | 'narrow') =>
  formatter({ weekday: style }).format(fromIso(iso))
