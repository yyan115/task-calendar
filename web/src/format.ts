import { getSettings } from './settings'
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

/** The date in a month on the same day of the month as [iso], or the last day of a shorter month. */
export function inMonth(iso: string, month: string) {
  const last = fromIso(`${addMonths(month, 1)}-01`)
  last.setDate(0)
  return `${month}-${pad(Math.min(Number(iso.slice(8)), last.getDate()))}`
}

/** The date a number of months away, on the same day of the month when it has one. */
export const shiftMonths = (iso: string, by: number) => inMonth(iso, addMonths(monthOf(iso), by))

// Dates and times are written the way the language of the browser writes them.

const formatters = new Map<string, Intl.DateTimeFormat>()

function formatter(options: Intl.DateTimeFormatOptions) {
  const key = JSON.stringify(options)
  let found = formatters.get(key)
  if (!found) {
    found = new Intl.DateTimeFormat(undefined, options)
    formatters.set(key, found)
  }
  return found
}

/** The hour cycle that the setting asks for. The language decides when it is left to the system. */
function hourCycle(): 'h12' | 'h23' | undefined {
  const { time } = getSettings()
  return time === '12' ? 'h12' : time === '24' ? 'h23' : undefined
}

/** Whether times are written on a 24-hour clock. */
export const uses24Hours = () => {
  const { time } = getSettings()
  if (time !== 'system') return time === '24'
  return !formatter({ hour: 'numeric' }).resolvedOptions().hour12
}

const withYear = (date: Date, options: Intl.DateTimeFormatOptions): Intl.DateTimeFormatOptions =>
  date.getFullYear() === new Date().getFullYear() ? options : { ...options, year: 'numeric' }

export const monthTitle = (month: string) =>
  formatter({ month: 'long', year: 'numeric' }).format(fromIso(`${month}-01`))

/** "Sat 5 Dec", with the year only when it is not the current one. The phone app matches. */
export const shortDate = (iso: string) => {
  const date = fromIso(iso)
  return formatter(withYear(date, { weekday: 'short', day: 'numeric', month: 'short' })).format(date)
}

/** "Saturday 5 December" */
export const longDate = (iso: string) => {
  const date = fromIso(iso)
  return formatter(withYear(date, { weekday: 'long', day: 'numeric', month: 'long' })).format(date)
}

/** "Dec" */
export const monthName = (month: string) => formatter({ month: 'short' }).format(fromIso(`${month}-01`))

/** "30 Nov – 6 Dec 2026", the days that a week covers. */
export const weekTitle = (first: string) =>
  formatter({ day: 'numeric', month: 'short', year: 'numeric' }).formatRange(fromIso(first), fromIso(addDays(first, 6)))

export const weekdayName = (iso: string, style: 'short' | 'long' | 'narrow') =>
  formatter({ weekday: style }).format(fromIso(iso))

/** The time as written in the data: "14:30". */
export const hhmm = (time: string) => time.slice(0, 5)

/** The time as it is shown: "14:30" or "2:30 pm". */
export const shortTime = (time: string) =>
  formatter({ hour: 'numeric', minute: '2-digit', hourCycle: hourCycle() }).format(
    new Date(2000, 0, 1, Number(time.slice(0, 2)), Number(time.slice(3, 5))),
  )

/** "14:00" or "2 pm", for the side of the hours. */
export const hourLabel = (hour: number) =>
  uses24Hours()
    ? shortTime(`${pad(hour)}:00`)
    : formatter({ hour: 'numeric', hourCycle: 'h12' }).format(new Date(2000, 0, 1, hour))

export const timeRange = (start: string | null, end: string | null) =>
  start ? shortTime(start) + (end ? `–${shortTime(end)}` : '') : ''

/** The words before and after noon in the language of the page, for a twelve hour clock. */
export function periodNames() {
  const parts = (hour: number) =>
    formatter({ hour: 'numeric', hourCycle: 'h12' })
      .formatToParts(new Date(2000, 0, 1, hour))
      .find((part) => part.type === 'dayPeriod')?.value ?? ''
  return { am: parts(1), pm: parts(13) }
}

/** The weeks of languages that start on a Sunday or a Saturday, for browsers that do not tell. */
const sundayRegions = new Set(
  'AG AS BD BR BS BT BW BZ CA CO DM DO ET GT GU HK HN ID IL IN JM JP KE KH KR LA MH MM MO MT MX MZ NI NP PA PE PH PK PR PT PY SA SG SV TH TT TW UM US VE VI WS YE ZA ZW'.split(' '),
)
const saturdayRegions = new Set('AE AF BH DJ DZ EG IQ IR JO KW LY OM QA SD SY'.split(' '))

interface WeekLocale extends Intl.Locale {
  getWeekInfo?: () => { firstDay: number }
  weekInfo?: { firstDay: number }
}

/** The first day of the week in the language of the browser, as the number that Date uses: 0 is Sunday. */
function languageFirstDay() {
  const locale = new Intl.Locale(formatter({}).resolvedOptions().locale).maximize() as WeekLocale
  const info = locale.getWeekInfo?.() ?? locale.weekInfo
  if (info) return info.firstDay % 7
  const region = locale.region ?? ''
  return sundayRegions.has(region) ? 0 : saturdayRegions.has(region) ? 6 : 1
}

/** The first day of the week as the number that Date uses: 0 is Sunday. */
export function firstDay() {
  switch (getSettings().weekStart) {
    case 'monday':
      return 1
    case 'sunday':
      return 0
    case 'saturday':
      return 6
    default:
      return languageFirstDay()
  }
}

/** The first day of the week that holds a date. */
export const startOfWeek = (iso: string) => addDays(iso, -((fromIso(iso).getDay() - firstDay() + 7) % 7))

export const weekDays = (iso: string) => {
  const first = startOfWeek(iso)
  return Array.from({ length: 7 }, (_, index) => addDays(first, index))
}

/** The six weeks that cover a month, starting on the first day of the week. */
export function monthGrid(month: string): string[] {
  const start = startOfWeek(`${month}-01`)
  return Array.from({ length: 42 }, (_, index) => addDays(start, index))
}

const unitName = { DAY: 'day', WEEK: 'week', MONTH: 'month', YEAR: 'year' } as const

export const repeatSummary = (repeat: Repeat | null) => {
  if (!repeat) return text.never
  const unit = unitName[repeat.unit]
  return repeat.interval === 1 ? `Every ${unit}` : `Every ${repeat.interval} ${unit}s`
}
