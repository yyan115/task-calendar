import { expect, test } from '@playwright/test'
import { DAY_MINUTES, layoutSpans, MIN_MINUTES, spanOf, type Slot, type Span } from '../src/layout'

// The same cases as core/.../TimeLayoutTest.kt, which tests the rules of the phone app.

const span = (id: string, start: number, end: number): Span => ({ id, start, end })
const slots = (...spans: Span[]) => Object.fromEntries(layoutSpans(spans).map((slot) => [slot.id, slot]))
const slot = (id: string, column: number, columns: number): Slot => ({ id, column, columns })

test('an item without an end time is half an hour long', () => {
  expect(spanOf('a', '14:30', null)).toEqual(span('a', 14 * 60 + 30, 15 * 60))
})

test('an item with an end time takes that time', () => {
  expect(spanOf('a', '09:00:00', '11:15:00')).toEqual(span('a', 9 * 60, 11 * 60 + 15))
})

test('a short item is drawn at least as long as the minimum', () => {
  expect(spanOf('a', '10:00', '10:05')).toEqual(span('a', 600, 600 + MIN_MINUTES))
  expect(spanOf('a', '10:00', `10:${MIN_MINUTES}`)).toEqual(span('a', 600, 600 + MIN_MINUTES))
  expect(spanOf('a', '10:00', `10:${MIN_MINUTES + 1}`)).toEqual(span('a', 600, 600 + MIN_MINUTES + 1))
})

test('an item near midnight ends at midnight and keeps its minimum length', () => {
  expect(spanOf('a', '23:40', null)).toEqual(span('a', 23 * 60 + 40, DAY_MINUTES))
  expect(spanOf('a', '23:59', null)).toEqual(span('a', DAY_MINUTES - MIN_MINUTES, DAY_MINUTES))
  expect(spanOf('a', '23:45', '23:50')).toEqual(span('a', DAY_MINUTES - MIN_MINUTES, DAY_MINUTES))
  expect(spanOf('a', '23:30', '23:55')).toEqual(span('a', 23 * 60 + 30, DAY_MINUTES - 5))
})

test('items that do not overlap each have the whole width', () => {
  const result = slots(span('a', 0, 60), span('b', 60, 120), span('c', 200, 260))
  expect(result.a).toEqual(slot('a', 0, 1))
  expect(result.b).toEqual(slot('b', 0, 1))
  expect(result.c).toEqual(slot('c', 0, 1))
})

test('two items that overlap are side by side', () => {
  const result = slots(span('a', 0, 60), span('b', 30, 90))
  expect(result.a).toEqual(slot('a', 0, 2))
  expect(result.b).toEqual(slot('b', 1, 2))
})

test('an item that starts when another ends uses the freed column', () => {
  const result = slots(span('a', 0, 60), span('b', 30, 90), span('c', 60, 120))
  expect(result.a).toEqual(slot('a', 0, 2))
  expect(result.b).toEqual(slot('b', 1, 2))
  expect(result.c).toEqual(slot('c', 0, 2))
})

test('items with the same time get a column each', () => {
  const result = slots(span('a', 60, 120), span('b', 60, 120), span('c', 60, 120))
  expect(['a', 'b', 'c'].map((id) => result[id].column)).toEqual([0, 1, 2])
  expect(['a', 'b', 'c'].map((id) => result[id].columns)).toEqual([3, 3, 3])
})

test('a long item keeps its column while shorter ones pass beside it', () => {
  const result = slots(span('long', 0, 300), span('a', 0, 60), span('b', 60, 120), span('c', 120, 180))
  expect(result.long).toEqual(slot('long', 0, 2))
  expect([result.a.column, result.b.column, result.c.column]).toEqual([1, 1, 1])
  expect(result.c.columns).toBe(2)
})

test('a group lasts as long as its longest item', () => {
  const result = slots(span('long', 0, 300), span('short', 10, 20), span('later', 100, 120))
  expect(result.long).toEqual(slot('long', 0, 2))
  expect(result.short).toEqual(slot('short', 1, 2))
  expect(result.later).toEqual(slot('later', 1, 2))
})

test('a new group starts when the earlier one is over', () => {
  const result = slots(span('a', 0, 60), span('b', 30, 90), span('c', 90, 150), span('d', 100, 120))
  expect(result.a.columns).toBe(2)
  expect(result.c.columns).toBe(2)
  expect(result.d.column).toBe(1)
  expect(result.c.column).toBe(0)
})

test('an item that starts when a group of two columns ends has the whole width', () => {
  const result = slots(span('a', 0, 60), span('b', 30, 90), span('c', 90, 120))
  expect(result.a).toEqual(slot('a', 0, 2))
  expect(result.b).toEqual(slot('b', 1, 2))
  expect(result.c).toEqual(slot('c', 0, 1))
})

test('items with the same time are ordered by their id whatever the input order', () => {
  const result = slots(span('b', 60, 120), span('a', 60, 120))
  expect(result.a).toEqual(slot('a', 0, 2))
  expect(result.b).toEqual(slot('b', 1, 2))
})

test('the order of the input does not matter', () => {
  const forward = slots(span('a', 0, 60), span('b', 30, 90), span('c', 60, 120))
  const backward = slots(span('c', 60, 120), span('b', 30, 90), span('a', 0, 60))
  expect(forward).toEqual(backward)
})

test('no items give no slots, and a single item has one column', () => {
  expect(layoutSpans([])).toEqual([])
  expect(layoutSpans([span('a', 10, 40)])).toEqual([slot('a', 0, 1)])
})
