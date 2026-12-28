import { longDate } from '../format/text'
import { text } from '../strings'
import type { AgendaItem } from '../types'

interface Props {
  day: string
  items: AgendaItem[]
  /** How many names are shown before a count of the rest. */
  limit: number
  onOpen: (entryId: string) => void
  onDay: (day: string) => void
}

export function AllDayItems({ day, items, limit, onOpen, onDay }: Props) {
  const shown = items.length <= limit ? items : items.slice(0, limit - 1)
  const rest = items.length - shown.length
  return (
    <ul data-all-day={day}>
      {shown.map((item) => (
        <li key={item.entryId}>
          <button className={`chip ${item.state.toLowerCase()}`} onClick={() => onOpen(item.entryId)}>
            {item.title}
          </button>
        </li>
      ))}
      {rest > 0 && (
        <li>
          <button className="more" aria-label={`${longDate(day)}, ${text.more(rest)}`} onClick={() => onDay(day)}>
            {text.more(rest)}
          </button>
        </li>
      )}
    </ul>
  )
}
