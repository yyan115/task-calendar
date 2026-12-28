// Where the calendar's arrows lead and what its title says, for each of its views.
import { DAYS_PER_WEEK } from '../constants'
import { addDays, monthOf, shiftMonths } from '../format/dates'
import { longDate, monthTitle, weekTitle } from '../format/text'
import { monthGrid, startOfWeek, weekDays } from '../format/week'
import type { CalendarMode } from '../settings'

interface View {
  /** The days drawn for an anchor date. */
  days: (anchor: string) => string[]
  step: (anchor: string, by: number) => string
  title: (anchor: string) => string
  /** Whether what is shown is away from today. */
  away: (anchor: string, today: string) => boolean
}

export const views: Record<CalendarMode, View> = {
  month: {
    days: (anchor) => monthGrid(monthOf(anchor)),
    step: shiftMonths,
    title: (anchor) => monthTitle(monthOf(anchor)),
    away: (anchor, today) => monthOf(anchor) !== monthOf(today),
  },
  week: {
    days: weekDays,
    step: (anchor, by) => addDays(anchor, DAYS_PER_WEEK * by),
    title: (anchor) => weekTitle(startOfWeek(anchor)),
    away: (anchor, today) => startOfWeek(anchor) !== startOfWeek(today),
  },
  day: {
    days: (anchor) => [anchor],
    step: addDays,
    title: longDate,
    away: (anchor, today) => anchor !== today,
  },
}
