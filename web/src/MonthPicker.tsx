import { useState, type FormEvent } from 'react'
import { Dialog } from './Dialog'
import { monthName } from './format'
import { Icon } from './Icon'
import { text } from './strings'

const FIRST_YEAR = 1900
const LAST_YEAR = 2200

/** A year and its twelve months, to jump to one in a single step, and a field to go to a date. */
export function MonthPicker({ month, today, onMonth, onDate, onClose }: {
  month: string
  today: string
  onMonth: (month: string) => void
  onDate: (date: string) => void
  onClose: () => void
}) {
  const [year, setYear] = useState(Number(month.slice(0, 4)))
  const [date, setDate] = useState(`${month}-01`)

  function go(event: FormEvent) {
    event.preventDefault()
    if (date) onDate(date)
  }

  return (
    <Dialog title={text.chooseMonth} onClose={onClose}>
      <div className="picker-year">
        <button className="icon-button" aria-label={text.previousYear} disabled={year <= FIRST_YEAR} onClick={() => setYear(year - 1)}>
          <Icon name="left" />
        </button>
        <strong aria-live="polite">{year}</strong>
        <button className="icon-button" aria-label={text.nextYear} disabled={year >= LAST_YEAR} onClick={() => setYear(year + 1)}>
          <Icon name="right" />
        </button>
      </div>
      <div className="picker-months">
        {Array.from({ length: 12 }, (_, index) => `${year}-${String(index + 1).padStart(2, '0')}`).map((choice) => (
          <button
            key={choice}
            className={`picker-month${choice === today.slice(0, 7) ? ' is-today' : ''}`}
            aria-pressed={choice === month}
            data-autofocus={choice === month ? true : undefined}
            onClick={() => onMonth(choice)}
          >
            {monthName(choice)}
          </button>
        ))}
      </div>
      <form className="goto" onSubmit={go}>
        <label className="field">
          {text.goToDate}
          <input type="date" required min={`${FIRST_YEAR}-01-01`} max={`${LAST_YEAR}-12-31`} value={date} onChange={(e) => setDate(e.target.value)} />
        </label>
        <button type="submit" className="button primary">{text.go}</button>
      </form>
    </Dialog>
  )
}
