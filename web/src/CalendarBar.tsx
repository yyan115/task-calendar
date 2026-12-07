import { fromIso } from './format'
import { Icon } from './Icon'
import { Segmented } from './Segmented'
import { calendarModes, type CalendarMode } from './settings'
import { text } from './strings'

const names: Record<CalendarMode, string> = { month: text.viewMonth, week: text.viewWeek, day: text.viewDay }

const labels = {
  month: [text.previousMonth, text.nextMonth],
  week: [text.previousWeek, text.nextWeek],
  day: [text.previousDay, text.nextDay],
} as const

interface Props {
  title: string
  mode: CalendarMode
  /** Whether what is shown is away from today, which is when the Today button appears. */
  away: boolean
  today: string
  onTitle: () => void
  onStep: (by: number) => void
  onToday: () => void
  onMode: (mode: CalendarMode) => void
}

/** The title that opens the picker, the arrows, Today, and the choice of view. */
export function CalendarBar({ title, mode, away, today, onTitle, onStep, onToday, onMode }: Props) {
  const [previous, next] = labels[mode]
  return (
    <header className="month-bar">
      <h2 aria-live="polite">
        <button className="title-button" aria-haspopup="dialog" onClick={onTitle}>
          {title}
          <Icon name="expand" />
        </button>
      </h2>
      <button className="icon-button" aria-label={previous} onClick={() => onStep(-1)}>
        <Icon name="left" />
      </button>
      <button className="icon-button" aria-label={next} onClick={() => onStep(1)}>
        <Icon name="right" />
      </button>
      {away && (
        <button className="icon-button today-button" aria-label={text.today} onClick={onToday}>
          <span className="today-icon" aria-hidden="true">{fromIso(today).getDate()}</span>
        </button>
      )}
      <Segmented
        label={text.view}
        value={mode}
        onChange={onMode}
        options={calendarModes.map((value) => [value, names[value]] as [CalendarMode, string])}
      />
    </header>
  )
}
