import { HOURS_PER_DAY, HOURS_PER_HALF_DAY, MINUTES_PER_HOUR } from './constants'
import { pad } from './format/dates'
import { periodNames, uses24Hours } from './format/time'
import { Select } from './Select'
import { text } from './strings'

const from = (first: number, length: number) => Array.from({ length }, (_, index) => first + index)

interface Props {
  label: string
  /** "14:30", or an empty string for no time. */
  value: string
  onChange: (value: string) => void
  /** Allows no time at all. */
  optional?: boolean
}

interface Time {
  hour: number
  minute: number
  empty: boolean
}

function parse(value: string): Time {
  const [hour = 0, minute = 0] = value === '' ? [] : value.split(':').map(Number)
  return { hour, minute, empty: value === '' }
}

/** On a twelve hour clock the hour is 1 to 12, and the period decides which half of the day it is. */
const clockOf = (hour: number) => hour % HOURS_PER_HALF_DAY || HOURS_PER_HALF_DAY
const fromClock = (clock: number, pm: boolean) => (clock % HOURS_PER_HALF_DAY) + (pm ? HOURS_PER_HALF_DAY : 0)
const afternoon = (hour: number) => hour >= HOURS_PER_HALF_DAY

interface PartProps {
  time: Time
  twentyFour: boolean
  onChange: (value: string) => void
}

const set = (onChange: (value: string) => void, hour: number, minute: number) => onChange(`${pad(hour)}:${pad(minute)}`)

function Hour({ time, twentyFour, onChange, optional }: PartProps & { optional: boolean }) {
  const shown = twentyFour ? time.hour : clockOf(time.hour)
  const choose = (chosen: string) => {
    if (chosen === '') onChange('')
    else set(onChange, twentyFour ? Number(chosen) : fromClock(Number(chosen), afternoon(time.hour)), time.minute)
  }
  const choices = twentyFour ? from(0, HOURS_PER_DAY) : from(1, HOURS_PER_HALF_DAY)
  return (
    <Select aria-label={text.hour} value={time.empty ? '' : String(shown)} onChange={(e) => choose(e.target.value)}>
      {optional && <option value="">–</option>}
      {choices.map((choice) => (
        <option key={choice} value={choice}>
          {twentyFour ? pad(choice) : choice}
        </option>
      ))}
    </Select>
  )
}

function Minute({ time, onChange }: PartProps) {
  return (
    <Select
      aria-label={text.minute}
      value={time.empty ? '' : String(time.minute)}
      disabled={time.empty}
      onChange={(e) => set(onChange, time.hour, Number(e.target.value))}
    >
      {time.empty && <option value="">–</option>}
      {from(0, MINUTES_PER_HOUR).map((choice) => (
        <option key={choice} value={choice}>
          {pad(choice)}
        </option>
      ))}
    </Select>
  )
}

function Period({ time, onChange }: PartProps) {
  const names = periodNames()
  return (
    <Select
      aria-label={text.period}
      value={afternoon(time.hour) ? 'pm' : 'am'}
      disabled={time.empty}
      onChange={(e) => set(onChange, fromClock(clockOf(time.hour), e.target.value === 'pm'), time.minute)}
    >
      <option value="am">{names.am}</option>
      <option value="pm">{names.pm}</option>
    </Select>
  )
}

/**
 * A time of day as a choice of hour and minute, with before or after noon on a twelve hour clock.
 * The browser draws its own time field in the format of the system, so this one follows the
 * time format of the settings instead.
 */
export function TimeField({ label, value, onChange, optional = false }: Props) {
  const parts = { time: parse(value), twentyFour: uses24Hours(), onChange }
  return (
    <fieldset className="time-field">
      <legend>{label}</legend>
      <div className="time-parts">
        <Hour {...parts} optional={optional} />
        <span aria-hidden="true">:</span>
        <Minute {...parts} />
        {!parts.twentyFour && <Period {...parts} />}
      </div>
    </fieldset>
  )
}
