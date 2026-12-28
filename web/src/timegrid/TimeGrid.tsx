import type { CSSProperties } from 'react'
import { HOURS_PER_DAY } from '../constants'
import { hourLabel } from '../format/time'
import { text } from '../strings'
import type { AgendaItem } from '../types'
import { AllDayItems } from './AllDayItems'
import { DayColumn } from './DayColumn'
import { DayHeading } from './DayHeading'
import { useNow } from './useNow'
import { useScrollToHour } from './useScrollToHour'

/** All-day items shown in a day of the week, before a count of the rest. */
const WEEK_ALL_DAY_ROWS = 3

/** The hours that have a label: all but midnight. */
const labelledHours = Array.from({ length: HOURS_PER_DAY - 1 }, (_, index) => index + 1)

interface Props {
  days: string[]
  items: AgendaItem[]
  today: string
  onOpen: (entryId: string) => void
  onAddAt: (date: string, time: string) => void
  onDay: (date: string) => void
}

function Head({ days, items, today, onOpen, onDay }: Omit<Props, 'onAddAt'>) {
  const week = days.length > 1
  const allDay = days.map((day) => items.filter((item) => item.date === day && !item.startTime))
  return (
    <div className="tg-top">
      <div className="tg-head">
        <span className="tg-axis" />
        {days.map((day) => (
          <DayHeading key={day} day={day} today={day === today} onDay={week ? onDay : undefined} />
        ))}
      </div>
      {allDay.some((own) => own.length > 0) && (
        <div className="tg-allday">
          <span className="tg-axis">{text.allDay}</span>
          {days.map((day, index) => (
            <AllDayItems
              key={day}
              day={day}
              items={allDay[index] ?? []}
              limit={week ? WEEK_ALL_DAY_ROWS : Infinity}
              onOpen={onOpen}
              onDay={onDay}
            />
          ))}
        </div>
      )}
    </div>
  )
}

function Hours() {
  return (
    <div className="tg-axis" aria-hidden="true">
      {labelledHours.map((hour) => (
        <span key={hour} style={{ top: `calc(var(--hour) * ${hour})` }}>
          {hourLabel(hour)}
        </span>
      ))}
    </div>
  )
}

/** A week or a day with the hours of the day down the side. */
export function TimeGrid(props: Props) {
  const { days, items, today, onOpen, onAddAt } = props
  const week = days.length > 1
  const now = useNow()
  const { scroller, body } = useScrollToHour(days.includes(today), now)

  return (
    <section
      className={`timegrid ${week ? 'week' : 'day'}`}
      style={{ '--days': days.length } as CSSProperties}
      aria-label={week ? text.viewWeek : text.viewDay}
    >
      <div className="tg-scroll" ref={scroller} role="group" aria-label={text.hours} tabIndex={0}>
        <Head {...props} />
        <div className="tg-body" ref={body}>
          <Hours />
          {days.map((day) => (
            <DayColumn
              key={day}
              day={day}
              items={items.filter((item) => item.date === day)}
              week={week}
              now={day === today ? now : null}
              onOpen={onOpen}
              onAddAt={onAddAt}
            />
          ))}
        </div>
      </div>
    </section>
  )
}
