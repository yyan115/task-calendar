// Times as they are stored and shown.
import { HOURS_PER_HALF_DAY, MINUTES_PER_HOUR } from '../constants'
import { getSettings } from '../settings'
import { pad } from './dates'
import { formatter } from './formatter'

/** Any day does for writing a time of day. */
const ANY_DATE = new Date(0).toISOString().slice(0, 'YYYY-MM-DD'.length)
const HHMM_LENGTH = 'HH:MM'.length

/** The time as written in the data: "14:30". */
export const hhmm = (time: string) => time.slice(0, HHMM_LENGTH)

export function minutesOf(time: string): number {
  const [hour = 0, minute = 0] = time.split(':').map(Number)
  return hour * MINUTES_PER_HOUR + minute
}

export const timeOfMinutes = (minutes: number) =>
  `${pad(Math.floor(minutes / MINUTES_PER_HOUR))}:${pad(minutes % MINUTES_PER_HOUR)}`

const at = (time: string) => new Date(`${ANY_DATE}T${hhmm(time)}`)

/** The hour cycle that the setting asks for. The language decides when it is left to the system. */
function hourCycle(): Intl.DateTimeFormatOptions {
  const { time } = getSettings()
  if (time === 'system') return {}
  return { hourCycle: time === '12' ? 'h12' : 'h23' }
}

/** Whether times are written on a 24-hour clock. */
export function uses24Hours(): boolean {
  const { time } = getSettings()
  if (time !== 'system') return time === '24'
  return formatter({ hour: 'numeric' }).resolvedOptions().hour12 !== true
}

/** The time as it is shown: "14:30" or "2:30 pm". */
export const shortTime = (time: string) =>
  formatter({ hour: 'numeric', minute: '2-digit', ...hourCycle() }).format(at(time))

/** "14:00" or "2 pm", for the side of the hours. */
export const hourLabel = (hour: number) =>
  uses24Hours()
    ? shortTime(`${pad(hour)}:00`)
    : formatter({ hour: 'numeric', hourCycle: 'h12' }).format(at(`${pad(hour)}:00`))

export function timeRange(start: string | null, end: string | null): string {
  if (!start) return ''
  return end ? `${shortTime(start)}–${shortTime(end)}` : shortTime(start)
}

/** The words before and after noon in the language of the page, for a twelve hour clock. */
export function periodNames(): { am: string; pm: string } {
  const period = (hour: number) =>
    formatter({ hour: 'numeric', hourCycle: 'h12' })
      .formatToParts(at(`${pad(hour)}:00`))
      .filter((part) => part.type === 'dayPeriod')
      .map((part) => part.value)
      .join('')
  return { am: period(1), pm: period(HOURS_PER_HALF_DAY + 1) }
}
