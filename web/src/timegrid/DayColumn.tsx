import type { MouseEvent } from 'react'
import { MINUTES_PER_DAY, MINUTES_PER_HOUR } from '../constants'
import { timeOfMinutes } from '../format/time'
import { layoutSpans, spanOf } from '../layout'
import type { AgendaItem } from '../types'
import { Block } from './Block'

/** A tap on an empty place starts an item at the half hour before it. */
const SNAP_MINUTES = 30

interface Props {
  day: string
  items: AgendaItem[]
  week: boolean
  /** The time of day in minutes, on the column of today. */
  now: number | null
  onOpen: (entryId: string) => void
  onAddAt: (date: string, time: string) => void
}

/** The time under the pointer, rounded down to the half hour. */
function timeAt(event: MouseEvent<HTMLDivElement>): string {
  const box = event.currentTarget.getBoundingClientRect()
  const minute = Math.floor(((event.clientY - box.top) / box.height) * MINUTES_PER_DAY)
  const snapped = Math.floor(minute / SNAP_MINUTES) * SNAP_MINUTES
  return timeOfMinutes(Math.min(MINUTES_PER_DAY - SNAP_MINUTES, Math.max(0, snapped)))
}

function blocks(items: AgendaItem[], week: boolean, onOpen: (entryId: string) => void) {
  const timed = items.flatMap((item) =>
    item.startTime ? [{ item, span: spanOf(item.entryId, item.startTime, item.endTime) }] : [],
  )
  const slots = new Map(layoutSpans(timed.map(({ span }) => span)).map((slot) => [slot.id, slot]))
  return timed.map(({ item, span }) => {
    const slot = slots.get(item.entryId)
    return slot && <Block key={item.entryId} item={item} span={span} slot={slot} week={week} onOpen={onOpen} />
  })
}

export function DayColumn({ day, items, week, now, onOpen, onAddAt }: Props) {
  // A click on a block opens the block. Only the empty part starts an item.
  const add = (event: MouseEvent<HTMLDivElement>) => {
    if (event.target === event.currentTarget) onAddAt(day, timeAt(event))
  }
  return (
    // The hours are also reachable through the New button, so the click has no keyboard twin.
    <div className="tg-column" data-day={day} onClick={add}>
      {blocks(items, week, onOpen)}
      {now !== null && (
        <span
          className="tg-now"
          data-testid="now-line"
          style={{ top: `calc(var(--hour) * ${now} / ${MINUTES_PER_HOUR})` }}
        />
      )}
    </div>
  )
}
