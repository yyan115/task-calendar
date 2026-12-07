// The same rules as the phone app (core/.../TimeLayout.kt).

/** An item without an end time is drawn this long. */
export const DEFAULT_MINUTES = 30

/** The shortest block that is drawn, so a short item can still be read and tapped. */
export const MIN_MINUTES = 20

export const DAY_MINUTES = 24 * 60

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

export const minutesOf = (time: string) => Number(time.slice(0, 2)) * 60 + Number(time.slice(3, 5))

/** The span of an item with a start time. A block never ends after midnight or gets shorter than [MIN_MINUTES]. */
export function spanOf(id: string, start: string, end: string | null): Span {
  const from = minutesOf(start)
  const to = end === null ? from + DEFAULT_MINUTES : minutesOf(end)
  const last = Math.min(DAY_MINUTES, Math.max(to, from + MIN_MINUTES))
  return { id, start: Math.min(from, DAY_MINUTES - MIN_MINUTES), end: last }
}

/**
 * Puts items that overlap in time side by side. Items that overlap each other, directly or through
 * another item, share the same number of columns, and an item takes the first column that is free.
 */
export function layoutSpans(spans: Span[]): Slot[] {
  const result: Slot[] = []
  let group: Span[] = []
  let groupEnd = 0

  const finish = () => {
    if (group.length === 0) return
    const columnEnds: number[] = []
    const columns = group.map((span) => {
      const free = columnEnds.findIndex((end) => end <= span.start)
      const column = free >= 0 ? free : columnEnds.length
      columnEnds[column] = span.end
      return column
    })
    group.forEach((span, index) => result.push({ id: span.id, column: columns[index], columns: columnEnds.length }))
    group = []
  }

  // The longer of two items that start together goes first, so it is the one on the left.
  const sorted = [...spans].sort((a, b) => a.start - b.start || b.end - a.end || (a.id < b.id ? -1 : a.id > b.id ? 1 : 0))
  for (const span of sorted) {
    if (span.start >= groupEnd) finish()
    groupEnd = group.length === 0 ? span.end : Math.max(groupEnd, span.end)
    group.push(span)
  }
  finish()
  return result
}
