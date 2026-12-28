import type { KeyboardEvent } from 'react'
import { dayOfMonth } from '../format/dates'
import { longDate } from '../format/text'
import { text } from '../strings'
import type { AgendaItem } from '../types'

export interface DayState {
  outside: boolean
  today: boolean
  selected: boolean
  /** One day is in the tab order. */
  tabbable: boolean
}

interface Props {
  day: string
  state: DayState
  items: AgendaItem[]
  capacity: number
  onDay: (day: string) => void
  onKeyDown: (event: KeyboardEvent, day: string) => void
}

function label(day: string, items: AgendaItem[]): string {
  if (items.length === 0) return longDate(day)
  const names = items.map((item) => item.title).join(', ')
  return `${longDate(day)}, ${text.dayItems(items.length)}: ${names}`
}

function classesOf({ outside, today, selected }: DayState): string {
  return ['day', outside && 'outside', today && 'is-today', selected && 'selected'].filter(Boolean).join(' ')
}

/** The names that fit, and a count of the rest. */
function Chips({ items, capacity }: { items: AgendaItem[]; capacity: number }) {
  const visible = items.length <= capacity ? items.length : capacity - 1
  return (
    <>
      {items.slice(0, visible).map((item) => (
        <span key={`${item.entryId}:${item.date}`} className={`chip ${item.state.toLowerCase()}`} aria-hidden="true">
          {item.title}
        </span>
      ))}
      {items.length > visible && (
        <span className="more" aria-hidden="true">
          {text.more(items.length - visible)}
        </span>
      )}
    </>
  )
}

export function DayCell({ day, state, items, capacity, onDay, onKeyDown }: Props) {
  return (
    <button
      data-date={day}
      className={classesOf(state)}
      aria-pressed={state.selected}
      aria-current={state.today ? 'date' : undefined}
      tabIndex={state.tabbable ? 0 : -1}
      onClick={() => onDay(day)}
      onKeyDown={(event) => onKeyDown(event, day)}
    >
      <span className="visually-hidden">{label(day, items)}</span>
      <span className="number" aria-hidden="true">
        {dayOfMonth(day)}
      </span>
      <Chips items={items} capacity={capacity} />
    </button>
  )
}
