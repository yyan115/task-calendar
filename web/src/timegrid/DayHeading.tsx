import { dayOfMonth } from '../format/dates'
import { longDate, weekdayName } from '../format/text'

interface Props {
  day: string
  today: boolean
  /** Present in the week, where a heading opens its day. */
  onDay?: ((day: string) => void) | undefined
}

export function DayHeading({ day, today, onDay }: Props) {
  const content = (
    <>
      <span className="visually-hidden">{longDate(day)}</span>
      <span className="tg-weekday" aria-hidden="true">
        {weekdayName(day, 'short')}
      </span>
      <span className={`number${today ? ' is-today' : ''}`} aria-hidden="true">
        {dayOfMonth(day)}
      </span>
    </>
  )
  const current = today ? 'date' : undefined
  return onDay ? (
    <button className="tg-day" data-date={day} aria-current={current} onClick={() => onDay(day)}>
      {content}
    </button>
  ) : (
    <div className="tg-day" data-date={day} aria-current={current}>
      {content}
    </div>
  )
}
