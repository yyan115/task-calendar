import { useEffect, useRef, useState, type CSSProperties, type MouseEvent } from 'react'
import { fromIso, hourLabel, longDate, timeRange, weekdayName } from './format'
import { DAY_MINUTES, layoutSpans, spanOf } from './layout'
import { text } from './strings'
import type { AgendaItem } from './types'

/** All-day items shown in a day of the week, before a count of the rest. */
const WEEK_ALL_DAY_ROWS = 3
/** A tap on an empty place starts an item at the half hour before it. */
const SNAP_MINUTES = 30
const FIRST_HOUR_SHOWN = 7
/** The height of an hour and of a line of text, in rem. The stylesheet uses the same hour. */
const HOUR_REM = 3.75
const LINE_REM = 1.1

interface Props {
  days: string[]
  items: AgendaItem[]
  today: string
  onOpen: (entryId: string) => void
  onAddAt: (date: string, time: string) => void
  onDay: (date: string) => void
}

const pad = (value: number) => String(value).padStart(2, '0')

/** The time of day, in minutes, drawn again every half minute. */
function useNow() {
  const read = () => {
    const now = new Date()
    return now.getHours() * 60 + now.getMinutes()
  }
  const [minutes, setMinutes] = useState(read)
  useEffect(() => {
    const timer = window.setInterval(() => setMinutes(read()), 30_000)
    return () => window.clearInterval(timer)
  }, [])
  return minutes
}

/** A week or a day with the hours of the day down the side. */
export function TimeGrid({ days, items, today, onOpen, onAddAt, onDay }: Props) {
  const week = days.length > 1
  const now = useNow()
  const scroller = useRef<HTMLDivElement>(null)
  const body = useRef<HTMLDivElement>(null)
  const placed = useRef(false)

  // The hours start a little before now when today is shown, and in the morning otherwise.
  useEffect(() => {
    const element = scroller.current
    const hours = body.current
    if (!element || !hours || placed.current) return
    placed.current = true
    const hour = days.includes(today) ? Math.max(0, Math.floor(now / 60) - 1) : FIRST_HOUR_SHOWN
    // The label of an hour is centred on its line, so the scrolling stops a little above the hour.
    element.scrollTop = Math.max(0, (hours.offsetHeight / 24) * hour - 12)
  }, [days, today, now])

  const byDay = days.map((day) => items.filter((item) => item.date === day))
  const allDay = byDay.map((own) => own.filter((item) => !item.startTime))
  const limit = week ? WEEK_ALL_DAY_ROWS : Infinity

  function add(event: MouseEvent<HTMLDivElement>, day: string) {
    // A click on a block opens the block. Only the empty part starts an item.
    if (event.target !== event.currentTarget) return
    const box = event.currentTarget.getBoundingClientRect()
    const minute = Math.floor(((event.clientY - box.top) / box.height) * DAY_MINUTES)
    const start = Math.min(DAY_MINUTES - SNAP_MINUTES, Math.max(0, Math.floor(minute / SNAP_MINUTES) * SNAP_MINUTES))
    onAddAt(day, `${pad(Math.floor(start / 60))}:${pad(start % 60)}`)
  }

  return (
    <section className={`timegrid ${week ? 'week' : 'day'}`} style={{ '--days': days.length } as CSSProperties} aria-label={week ? text.viewWeek : text.viewDay}>
      <div className="tg-scroll" ref={scroller} role="group" aria-label={text.hours} tabIndex={0}>
        <div className="tg-top">
          <div className="tg-head">
            <span className="tg-axis" />
            {days.map((day) => {
              const content = (
                <>
                  <span className="visually-hidden">{longDate(day)}</span>
                  <span className="tg-weekday" aria-hidden="true">{weekdayName(day, 'short')}</span>
                  <span className={`number${day === today ? ' is-today' : ''}`} aria-hidden="true">{fromIso(day).getDate()}</span>
                </>
              )
              return week ? (
                <button
                  key={day}
                  className="tg-day"
                  data-date={day}
                  aria-current={day === today ? 'date' : undefined}
                  onClick={() => onDay(day)}
                >
                  {content}
                </button>
              ) : (
                <div key={day} className="tg-day" data-date={day} aria-current={day === today ? 'date' : undefined}>
                  {content}
                </div>
              )
            })}
          </div>
          {allDay.some((own) => own.length > 0) && (
            <div className="tg-allday">
              <span className="tg-axis">{text.allDay}</span>
              {days.map((day, index) => {
                const own = allDay[index]
                const shown = own.length <= limit ? own : own.slice(0, limit - 1)
                return (
                  <ul key={day} data-all-day={day}>
                    {shown.map((item) => (
                      <li key={item.entryId}>
                        <button className={`chip ${item.state.toLowerCase()}`} onClick={() => onOpen(item.entryId)}>
                          {item.title}
                        </button>
                      </li>
                    ))}
                    {own.length > shown.length && (
                      <li>
                        <button className="more" aria-label={`${longDate(day)}, ${text.more(own.length - shown.length)}`} onClick={() => onDay(day)}>
                          {text.more(own.length - shown.length)}
                        </button>
                      </li>
                    )}
                  </ul>
                )
              })}
            </div>
          )}
        </div>
        <div className="tg-body" ref={body}>
          <div className="tg-axis" aria-hidden="true">
            {Array.from({ length: 23 }, (_, index) => index + 1).map((hour) => (
              <span key={hour} style={{ top: `calc(var(--hour) * ${hour})` }}>{hourLabel(hour)}</span>
            ))}
          </div>
          {days.map((day, index) => {
            const timed = byDay[index].filter((item) => item.startTime)
            const slots = layoutSpans(timed.map((item) => spanOf(item.entryId, item.startTime!, item.endTime)))
            return (
              <div key={day} className="tg-column" data-day={day} onClick={(event) => add(event, day)}>
                {timed.map((item) => {
                  const span = spanOf(item.entryId, item.startTime!, item.endTime)
                  const slot = slots.find((candidate) => candidate.id === item.entryId)!
                  const when = timeRange(item.startTime, item.endTime)
                  // The time goes under the title in the day, when the block is tall enough for both.
                  const showTime = !week && span.end - span.start >= 45
                  const lines = Math.max(1, Math.floor((((span.end - span.start) / 60) * HOUR_REM) / LINE_REM) - (showTime ? 1 : 0))
                  return (
                    <button
                      key={item.entryId}
                      className={`block ${item.state.toLowerCase()}`}
                      style={{
                        top: `calc(var(--hour) * ${span.start} / 60)`,
                        height: `calc(var(--hour) * ${span.end - span.start} / 60)`,
                        left: `${(slot.column / slot.columns) * 100}%`,
                        width: `${100 / slot.columns}%`,
                        '--lines': lines,
                      } as CSSProperties}
                      onClick={() => onOpen(item.entryId)}
                    >
                      {/* The name of the button is its text, so the time is there even when it is not drawn. */}
                      <span className="block-title">{item.title}</span>{' '}
                      <span className={showTime ? 'block-time' : 'visually-hidden'}>{when}</span>
                    </button>
                  )
                })}
                {day === today && (
                  <span className="tg-now" data-testid="now-line" style={{ top: `calc(var(--hour) * ${now} / 60)` }} />
                )}
              </div>
            )
          })}
        </div>
      </div>
    </section>
  )
}
