import { useState, type SubmitEvent } from 'react'
import { MONTHS_PER_YEAR } from './constants'
import { Dialog } from './Dialog'
import { monthOf, pad, yearOf } from './format/dates'
import { monthName } from './format/text'
import { Icon } from './Icon'
import { text } from './strings'

const FIRST_YEAR = 1900
const LAST_YEAR = 2200

interface Props {
  month: string
  today: string
  onMonth: (month: string) => void
  onDate: (date: string) => void
  onClose: () => void
}

function Years({ year, onYear }: { year: number; onYear: (year: number) => void }) {
  return (
    <div className="picker-year">
      <button
        className="icon-button"
        aria-label={text.previousYear}
        disabled={year <= FIRST_YEAR}
        onClick={() => onYear(year - 1)}
      >
        <Icon name="left" />
      </button>
      <strong aria-live="polite">{year}</strong>
      <button
        className="icon-button"
        aria-label={text.nextYear}
        disabled={year >= LAST_YEAR}
        onClick={() => onYear(year + 1)}
      >
        <Icon name="right" />
      </button>
    </div>
  )
}

function Months({ year, month, today, onMonth }: Pick<Props, 'month' | 'today' | 'onMonth'> & { year: number }) {
  const choices = Array.from({ length: MONTHS_PER_YEAR }, (_, index) => `${year}-${pad(index + 1)}`)
  return (
    <div className="picker-months">
      {choices.map((choice) => (
        <button
          key={choice}
          className={`picker-month${choice === monthOf(today) ? ' is-today' : ''}`}
          aria-pressed={choice === month}
          data-autofocus={choice === month ? true : undefined}
          onClick={() => onMonth(choice)}
        >
          {monthName(choice)}
        </button>
      ))}
    </div>
  )
}

function GoToDate({ month, onDate }: Pick<Props, 'month' | 'onDate'>) {
  const [date, setDate] = useState(`${month}-01`)
  const go = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    if (date) onDate(date)
  }
  return (
    <form className="goto" onSubmit={go}>
      <label className="field">
        {text.goToDate}
        <input
          type="date"
          required
          min={`${FIRST_YEAR}-01-01`}
          max={`${LAST_YEAR}-12-31`}
          value={date}
          onChange={(e) => setDate(e.target.value)}
        />
      </label>
      <button type="submit" className="button primary">
        {text.go}
      </button>
    </form>
  )
}

/** A year and its twelve months, to jump to one in a single step, and a field to go to a date. */
export function MonthPicker({ month, today, onMonth, onDate, onClose }: Props) {
  const [year, setYear] = useState(() => yearOf(`${month}-01`))
  return (
    <Dialog title={text.chooseMonth} onClose={onClose}>
      <Years year={year} onYear={setYear} />
      <Months year={year} month={month} today={today} onMonth={onMonth} />
      <GoToDate month={month} onDate={onDate} />
    </Dialog>
  )
}
