import { weekdayName } from '../format/text'
import { Segmented } from '../Segmented'
import { Select } from '../Select'
import { timeFormats, updateSettings, weekStarts, type Settings, type TimeFormat, type WeekStart } from '../settings'
import { text } from '../strings'

const timeNames: Record<TimeFormat, string> = { system: text.system, '12': text.format12, '24': text.format24 }

/** Days of a week in 2023, to get the name of a weekday in the language of the page. */
const dayNames: Record<WeekStart, () => string> = {
  system: () => text.system,
  sunday: () => weekdayName('2023-01-01', 'long'),
  monday: () => weekdayName('2023-01-02', 'long'),
  saturday: () => weekdayName('2023-01-07', 'long'),
}

function WeekStartField({ value }: { value: WeekStart }) {
  const choose = (chosen: string) => {
    const weekStart = weekStarts.find((candidate) => candidate === chosen)
    if (weekStart) updateSettings({ weekStart })
  }
  return (
    <label className="field">
      {text.weekStart}
      <Select value={value} onChange={(e) => choose(e.target.value)}>
        {weekStarts.map((option) => (
          <option key={option} value={option}>
            {dayNames[option]()}
          </option>
        ))}
      </Select>
    </label>
  )
}

export function TimeSettings({ settings }: { settings: Settings }) {
  return (
    <section aria-labelledby="settings-time">
      <h3 id="settings-time">{text.dateAndTime}</h3>
      <p className="label" aria-hidden="true">
        {text.timeFormat}
      </p>
      <Segmented
        label={text.timeFormat}
        value={settings.time}
        options={timeFormats.map((value): [TimeFormat, string] => [value, timeNames[value]])}
        onChange={(time) => updateSettings({ time })}
      />
      <WeekStartField value={settings.weekStart} />
    </section>
  )
}
