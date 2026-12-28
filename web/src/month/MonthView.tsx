import { DAYS_PER_WEEK } from '../constants'
import { monthOf } from '../format/dates'
import { weekdayName } from '../format/text'
import { monthGrid } from '../format/week'
import { text } from '../strings'
import type { AgendaItem } from '../types'
import { DayCell } from './DayCell'
import { useArrowKeys } from './useArrowKeys'
import { useCapacity } from './useCapacity'

interface Props {
  month: string
  selected: string | null
  today: string
  items: AgendaItem[]
  /** Moves the calendar to a date, which may be in another month. */
  onAnchor: (date: string) => void
  onDay: (day: string) => void
}

/** The day that is in the tab order: the selected one, today, or the first of the month. */
function tabbableDay(days: string[], month: string, selected: string | null, today: string): string {
  if (selected && days.includes(selected)) return selected
  return days.includes(today) ? today : `${month}-01`
}

export function MonthView({ month, selected, today, items, onAnchor, onDay }: Props) {
  const { grid, capacity } = useCapacity()
  const days = monthGrid(month)
  const move = useArrowKeys(grid, month, onAnchor)
  const tabbable = tabbableDay(days, month, selected, today)

  return (
    <section className="month" aria-label={text.calendar}>
      <div className="weekdays" aria-hidden="true">
        {days.slice(0, DAYS_PER_WEEK).map((day) => (
          <span key={day}>{weekdayName(day, 'short')}</span>
        ))}
      </div>
      <div className="grid" ref={grid}>
        {days.map((day) => (
          <DayCell
            key={day}
            day={day}
            state={{
              outside: monthOf(day) !== month,
              today: day === today,
              selected: day === selected,
              tabbable: day === tabbable,
            }}
            items={items.filter((item) => item.date === day)}
            capacity={capacity}
            onDay={onDay}
            onKeyDown={move}
          />
        ))}
      </div>
    </section>
  )
}
