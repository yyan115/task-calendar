import { useEffect, useRef, useState, type KeyboardEvent } from 'react'
import { addDays, fromIso, longDate, monthGrid, monthOf, weekdayName } from './format'
import { text } from './strings'
import type { AgendaItem } from './types'

interface Props {
  month: string
  selected: string | null
  today: string
  items: AgendaItem[]
  /** Moves the calendar to a date, which may be in another month. */
  onAnchor: (date: string) => void
  onDay: (day: string) => void
}

/** How many names fit in a day, measured from the size of the cells. */
function useCapacity() {
  const grid = useRef<HTMLDivElement>(null)
  const [capacity, setCapacity] = useState(3)

  useEffect(() => {
    const element = grid.current
    if (!element) return
    const measure = () => {
      const cell = element.querySelector<HTMLElement>('.day')
      const number = element.querySelector<HTMLElement>('.number')
      if (!cell || !number) return
      const line = parseFloat(getComputedStyle(cell).getPropertyValue('--chip-line')) *
        parseFloat(getComputedStyle(document.documentElement).fontSize)
      const room = cell.clientHeight - number.offsetHeight - 8
      setCapacity(Math.max(1, Math.floor(room / (line + 2))))
    }
    const observer = new ResizeObserver(measure)
    observer.observe(element)
    return () => observer.disconnect()
  }, [])

  return { grid, capacity }
}

export function MonthView({ month, selected, today, items, onAnchor, onDay }: Props) {
  const { grid, capacity } = useCapacity()
  const days = monthGrid(month)
  const focusDay = useRef<string | null>(null)
  // One day is in the tab order. Arrow keys move between days.
  const tabbable = selected && days.includes(selected) ? selected : days.includes(today) ? today : `${month}-01`

  useEffect(() => {
    if (!focusDay.current) return
    grid.current?.querySelector<HTMLElement>(`[data-date="${focusDay.current}"]`)?.focus()
    focusDay.current = null
  })

  function move(event: KeyboardEvent, day: string) {
    const steps: Record<string, number> = { ArrowLeft: -1, ArrowRight: 1, ArrowUp: -7, ArrowDown: 7 }
    const step = steps[event.key]
    if (step === undefined) return
    event.preventDefault()
    const next = addDays(day, step)
    focusDay.current = next
    if (monthOf(next) !== month) onAnchor(next)
    else {
      grid.current?.querySelector<HTMLElement>(`[data-date="${next}"]`)?.focus()
      focusDay.current = null
    }
  }

  return (
    <section className="month" aria-label={text.calendar}>
      <div className="weekdays" aria-hidden="true">
        {days.slice(0, 7).map((day) => (
          <span key={day}>{weekdayName(day, 'short')}</span>
        ))}
      </div>
      <div className="grid" ref={grid}>
        {days.map((day) => {
          const own = items.filter((item) => item.date === day)
          const visible = own.length <= capacity ? own.length : capacity - 1
          const label = own.length
            ? `${longDate(day)}, ${text.dayItems(own.length)}: ${own.map((item) => item.title).join(', ')}`
            : longDate(day)
          const classes = ['day', monthOf(day) !== month && 'outside', day === today && 'is-today', day === selected && 'selected']
          return (
            <button
              key={day}
              data-date={day}
              className={classes.filter(Boolean).join(' ')}
              aria-pressed={day === selected}
              aria-current={day === today ? 'date' : undefined}
              tabIndex={day === tabbable ? 0 : -1}
              onClick={() => onDay(day)}
              onKeyDown={(event) => move(event, day)}
            >
              <span className="visually-hidden">{label}</span>
              <span className="number" aria-hidden="true">{fromIso(day).getDate()}</span>
              {own.slice(0, visible).map((item) => (
                <span key={`${item.entryId}:${item.date}`} className={`chip ${item.state.toLowerCase()}`} aria-hidden="true">
                  {item.title}
                </span>
              ))}
              {own.length > visible && <span className="more" aria-hidden="true">{text.more(own.length - visible)}</span>}
            </button>
          )
        })}
      </div>
    </section>
  )
}
