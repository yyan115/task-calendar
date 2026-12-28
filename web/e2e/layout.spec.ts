import { expect, test } from '@playwright/test'
import { MINUTES_PER_DAY } from '../src/constants'
import { layoutSpans, MIN_MINUTES, spanOf, type Span } from '../src/layout'

// The same cases as core/.../TimeLayoutTest.kt, which tests the rules of the phone app.
// A span is written "id start-end" in minutes, and a slot "id column/columns".

function span(written: string): Span {
  const [id = '', range = ''] = written.split(' ')
  const [start = 0, end = 0] = range.split('-').map(Number)
  return { id, start, end }
}

const slots = (...spans: string[]) =>
  layoutSpans(spans.map(span))
    .map(({ id, column, columns }) => `${id} ${column}/${columns}`)
    .sort()

const minutesOf = ({ start, end }: Span) => `${start}-${end}`

const HALF_HOUR = 30
const times = { half3pm: 870, nine: 540, quarterPast11: 675, ten: 600, twentyTo12: 1420, halfPast11pm: 1410 }
/** How long before midnight the last case ends. */
const BEFORE_MIDNIGHT = 5

test('an item without an end time is half an hour long', () => {
  expect(minutesOf(spanOf('a', '14:30', null))).toBe(`${times.half3pm}-${times.half3pm + HALF_HOUR}`)
})

test('an item with an end time takes that time', () => {
  expect(minutesOf(spanOf('a', '09:00:00', '11:15:00'))).toBe(`${times.nine}-${times.quarterPast11}`)
})

test('a short item is drawn at least as long as the minimum', () => {
  const shortest = `${times.ten}-${times.ten + MIN_MINUTES}`
  expect(minutesOf(spanOf('a', '10:00', '10:05'))).toBe(shortest)
  expect(minutesOf(spanOf('a', '10:00', `10:${MIN_MINUTES}`))).toBe(shortest)
  expect(minutesOf(spanOf('a', '10:00', `10:${MIN_MINUTES + 1}`))).toBe(`${times.ten}-${times.ten + MIN_MINUTES + 1}`)
})

test('an item near midnight ends at midnight and keeps its minimum length', () => {
  const last = `${MINUTES_PER_DAY - MIN_MINUTES}-${MINUTES_PER_DAY}`
  expect(minutesOf(spanOf('a', '23:40', null))).toBe(`${times.twentyTo12}-${MINUTES_PER_DAY}`)
  expect(minutesOf(spanOf('a', '23:59', null))).toBe(last)
  expect(minutesOf(spanOf('a', '23:45', '23:50'))).toBe(last)
  expect(minutesOf(spanOf('a', '23:30', '23:55'))).toBe(`${times.halfPast11pm}-${MINUTES_PER_DAY - BEFORE_MIDNIGHT}`)
})

test('items that do not overlap each have the whole width', () => {
  expect(slots('a 0-60', 'b 60-120', 'c 200-260')).toEqual(['a 0/1', 'b 0/1', 'c 0/1'])
})

test('two items that overlap are side by side', () => {
  expect(slots('a 0-60', 'b 30-90')).toEqual(['a 0/2', 'b 1/2'])
})

test('an item that starts when another ends uses the freed column', () => {
  expect(slots('a 0-60', 'b 30-90', 'c 60-120')).toEqual(['a 0/2', 'b 1/2', 'c 0/2'])
})

test('items with the same time get a column each', () => {
  expect(slots('a 60-120', 'b 60-120', 'c 60-120')).toEqual(['a 0/3', 'b 1/3', 'c 2/3'])
})

test('a long item keeps its column while shorter ones pass beside it', () => {
  expect(slots('long 0-300', 'a 0-60', 'b 60-120', 'c 120-180')).toEqual(['a 1/2', 'b 1/2', 'c 1/2', 'long 0/2'])
})

test('a group lasts as long as its longest item', () => {
  expect(slots('long 0-300', 'short 10-20', 'later 100-120')).toEqual(['later 1/2', 'long 0/2', 'short 1/2'])
})

test('a new group starts when the earlier one is over', () => {
  expect(slots('a 0-60', 'b 30-90', 'c 90-150', 'd 100-120')).toEqual(['a 0/2', 'b 1/2', 'c 0/2', 'd 1/2'])
})

test('an item that starts when a group of two columns ends has the whole width', () => {
  expect(slots('a 0-60', 'b 30-90', 'c 90-120')).toEqual(['a 0/2', 'b 1/2', 'c 0/1'])
})

test('items with the same time are ordered by their id whatever the input order', () => {
  expect(slots('b 60-120', 'a 60-120')).toEqual(['a 0/2', 'b 1/2'])
})

test('the order of the input does not matter', () => {
  expect(slots('a 0-60', 'b 30-90', 'c 60-120')).toEqual(slots('c 60-120', 'b 30-90', 'a 0-60'))
})

test('no items give no slots, and a single item has one column', () => {
  expect(slots()).toEqual([])
  expect(slots('a 10-40')).toEqual(['a 0/1'])
})
