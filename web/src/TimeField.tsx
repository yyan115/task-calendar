import { periodNames, uses24Hours } from './format'
import { Select } from './Select'
import { text } from './strings'

const pad = (value: number) => String(value).padStart(2, '0')

const hours = (from: number, to: number) => Array.from({ length: to - from + 1 }, (_, index) => from + index)

interface Props {
  label: string
  /** "14:30", or an empty string for no time. */
  value: string
  onChange: (value: string) => void
  /** Allows no time at all. */
  optional?: boolean
}

/**
 * A time of day as a choice of hour and minute, with before or after noon on a twelve hour clock.
 * The browser draws its own time field in the format of the system, so this one follows the
 * time format of the settings instead.
 */
export function TimeField({ label, value, onChange, optional }: Props) {
  const twentyFour = uses24Hours()
  const empty = value === ''
  const [hour, minute] = empty ? [0, 0] : value.split(':').map(Number)
  const afternoon = hour >= 12
  const names = periodNames()

  const set = (nextHour: number, nextMinute: number) => onChange(`${pad(nextHour)}:${pad(nextMinute)}`)
  // On a twelve hour clock the hour is 1 to 12, and the period decides which half of the day it is.
  const fromClock = (clock: number, pm: boolean) => (clock % 12) + (pm ? 12 : 0)

  return (
    <fieldset className="time-field">
      <legend>{label}</legend>
      <div className="time-parts">
        <Select
          aria-label={text.hour}
          value={empty ? '' : String(twentyFour ? hour : hour % 12 || 12)}
          onChange={(event) => {
            if (event.target.value === '') return onChange('')
            const chosen = Number(event.target.value)
            set(twentyFour ? chosen : fromClock(chosen, afternoon), minute)
          }}
        >
          {optional && <option value="">{text.none}</option>}
          {(twentyFour ? hours(0, 23) : hours(1, 12)).map((choice) => (
            <option key={choice} value={choice}>{twentyFour ? pad(choice) : choice}</option>
          ))}
        </Select>
        <span aria-hidden="true">:</span>
        <Select
          aria-label={text.minute}
          value={empty ? '' : String(minute)}
          disabled={empty}
          onChange={(event) => set(hour, Number(event.target.value))}
        >
          {empty && <option value="">–</option>}
          {hours(0, 59).map((choice) => (
            <option key={choice} value={choice}>{pad(choice)}</option>
          ))}
        </Select>
        {!twentyFour && (
          <Select
            aria-label={text.period}
            value={afternoon ? 'pm' : 'am'}
            disabled={empty}
            onChange={(event) => set(fromClock(hour % 12 || 12, event.target.value === 'pm'), minute)}
          >
            <option value="am">{names.am}</option>
            <option value="pm">{names.pm}</option>
          </Select>
        )}
      </div>
    </fieldset>
  )
}
