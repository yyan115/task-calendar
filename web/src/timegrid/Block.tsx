import type { CSSProperties } from 'react'
import { MINUTES_PER_HOUR } from '../constants'
import { timeRange } from '../format/time'
import type { Slot, Span } from '../layout'
import type { AgendaItem } from '../types'

/** The height of an hour and of a line of text, in rem. The stylesheet uses the same hour. */
const HOUR_REM = 3.75
const LINE_REM = 1.1
/** The time goes under the title in the day, when the block is this long. */
const TIME_LINE_MINUTES = 45
const PERCENT = 100

interface Props {
  item: AgendaItem
  span: Span
  slot: Slot
  week: boolean
  onOpen: (entryId: string) => void
}

function blockStyle({ start, end }: Span, { column, columns }: Slot, lines: number): CSSProperties {
  return {
    top: `calc(var(--hour) * ${start} / ${MINUTES_PER_HOUR})`,
    height: `calc(var(--hour) * ${end - start} / ${MINUTES_PER_HOUR})`,
    left: `${(column / columns) * PERCENT}%`,
    width: `${PERCENT / columns}%`,
    '--lines': lines,
  } as CSSProperties
}

export function Block({ item, span, slot, week, onOpen }: Props) {
  const length = span.end - span.start
  const showTime = !week && length >= TIME_LINE_MINUTES
  const fit = Math.floor(((length / MINUTES_PER_HOUR) * HOUR_REM) / LINE_REM)
  const lines = Math.max(1, fit - (showTime ? 1 : 0))
  return (
    <button
      className={`block ${item.state.toLowerCase()}`}
      style={blockStyle(span, slot, lines)}
      onClick={() => onOpen(item.entryId)}
    >
      {/* The name of the button is its text, so the time is there even when it is not drawn. */}
      <span className="block-title">{item.title}</span>{' '}
      <span className={showTime ? 'block-time' : 'visually-hidden'}>{timeRange(item.startTime, item.endTime)}</span>
    </button>
  )
}
