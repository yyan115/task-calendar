// The same rules as the phone app (core/.../TimeLayout.kt).
import { MINUTES_PER_DAY } from './constants'
import { minutesOf } from './format/time'

/** An item without an end time is drawn this long. */
export const DEFAULT_MINUTES = 30

/** The shortest block that is drawn, so a short item can still be read and tapped. */
export const MIN_MINUTES = 20

/** The part of a day that an item takes, in minutes from midnight. */
export interface Span {
  id: string
  start: number
  end: number
}

/** Where a block goes: [column] of [columns] side by side. */
export interface Slot {
  id: string
  column: number
  columns: number
}

/** The span of an item with a start time. A block never ends after midnight or gets shorter than [MIN_MINUTES]. */
export function spanOf(id: string, start: string, end: string | null): Span {
  const from = minutesOf(start)
  const to = end === null ? from + DEFAULT_MINUTES : minutesOf(end)
  const last = Math.min(MINUTES_PER_DAY, Math.max(to, from + MIN_MINUTES))
  return { id, start: Math.min(from, MINUTES_PER_DAY - MIN_MINUTES), end: last }
}

/** The columns of one group of items that overlap, each item in the first column that is free. */
function columnsOf(group: Span[]): Slot[] {
  const columnEnds: number[] = []
  const placed = group.map((span) => {
    const free = columnEnds.findIndex((end) => end <= span.start)
    const column = free >= 0 ? free : columnEnds.length
    columnEnds[column] = span.end
    return { id: span.id, column }
  })
  return placed.map((slot) => ({ ...slot, columns: columnEnds.length }))
}

const byId = (a: Span, b: Span) => a.id.localeCompare(b.id, 'en')

/** Items that overlap in time, directly or through another item, gathered in the order they start. */
function groupsOf(spans: Span[]): Span[][] {
  // The longer of two items that start together goes first, so it is the one on the left.
  const sorted = [...spans].sort((a, b) => a.start - b.start || b.end - a.end || byId(a, b))
  const groups: Span[][] = []
  let groupEnd = 0
  for (const span of sorted) {
    const group = groups.at(-1)
    if (!group || span.start >= groupEnd) {
      groups.push([span])
      groupEnd = span.end
    } else {
      group.push(span)
      groupEnd = Math.max(groupEnd, span.end)
    }
  }
  return groups
}

/** Puts items that overlap in time side by side. */
export const layoutSpans = (spans: Span[]): Slot[] => groupsOf(spans).flatMap(columnsOf)
