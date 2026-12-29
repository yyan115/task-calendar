import { expect, test } from 'vitest'
import { defaultRule, draftOf, headingOf, initialForm, repeatOf, ruleOf } from '../src/entry-form/draft'
import { repeatSummary } from '../src/format/repeat'
import { longDate, shortDate } from '../src/format/text'
import { hhmm, hourLabel, periodNames, shortTime, timeRange, uses24Hours } from '../src/format/time'
import { firstDay, startOfWeek } from '../src/format/week'
import { layoutSpans, spanOf } from '../src/layout'
import { randomKey } from '../src/randomKey'
import { formatRoute, parseRoute } from '../src/route'
import { updateSettings } from '../src/settings'
import { addDays, inMonth, isIsoDate, monthOf, shiftMonths, todayIso } from '../src/format/dates'
import { detail } from './server'

const AFTERNOON = 14
const OVERLAPPING = 3
const SATURDAY = 6
const EVERY = 3

test('keeps dates within their months', () => {
  expect(addDays('2027-01-31', 1)).toBe('2027-02-01')
  expect(inMonth('2027-01-31', '2027-02')).toBe('2027-02-28')
  expect(shiftMonths('2027-03-31', -1)).toBe('2027-02-28')
  expect(isIsoDate('2027-02-30')).toBe(false)
  expect(isIsoDate('soon')).toBe(false)
  expect(shortDate('1999-01-02')).toContain('1999')
  expect(longDate('1999-01-02')).toContain('1999')
})

test('writes times on either clock', () => {
  updateSettings({ time: '12' })
  expect(uses24Hours()).toBe(false)
  expect(shortTime('14:30:00')).toContain('2:30')
  expect(hourLabel(AFTERNOON)).toContain('2')
  expect(periodNames().am).not.toBe(periodNames().pm)
  updateSettings({ time: '24' })
  expect(uses24Hours()).toBe(true)
  expect(hourLabel(AFTERNOON)).toContain('14')
  expect(timeRange('09:00', null)).toBe(shortTime('09:00'))
  expect(timeRange(null, null)).toBe('')
  updateSettings({ time: 'system' })
  expect(typeof uses24Hours()).toBe('boolean')
  expect(hhmm('09:00:00')).toBe('09:00')
})

test('starts the week as the language or the setting says', () => {
  const Locale = Intl.Locale
  const regions = new Map([
    ['US', 0],
    ['EG', SATURDAY],
    ['DE', 1],
  ])
  for (const [region, day] of regions) {
    // A browser that knows nothing of weeks but the region.
    const Stub = class extends Locale {
      constructor() {
        super(`en-${region}`)
      }

      override maximize() {
        return this
      }
    }
    Object.defineProperty(Intl, 'Locale', { configurable: true, value: Stub })
    Object.defineProperty(Intl.Locale.prototype, 'getWeekInfo', { configurable: true, value: undefined })
    Object.defineProperty(Intl.Locale.prototype, 'weekInfo', { configurable: true, value: undefined })
    expect(firstDay()).toBe(day)
  }
  Object.defineProperty(Intl, 'Locale', { configurable: true, value: Locale })
  updateSettings({ weekStart: 'monday' })
  expect(startOfWeek('2027-01-03')).toBe('2026-12-28')
  updateSettings({ weekStart: 'system' })
})

test('lays overlapping items side by side', () => {
  const spans = [spanOf('a', '09:00', '10:00'), spanOf('b', '09:00', '10:00'), spanOf('c', '09:30', null), spanOf('d', '23:59', '23:59')]
  const slots = new Map(layoutSpans(spans).map((slot) => [slot.id, slot]))
  expect(slots.get('a')?.columns).toBe(OVERLAPPING)
  expect(slots.get('d')?.columns).toBe(1)
})

test('reads and writes the address of what is shown', () => {
  expect(parseRoute('#/calendar/2027-03').anchor).toBe('2027-03-01')
  expect(parseRoute('#/calendar/2027-03').mode).toBe('month')
  expect(parseRoute('#/agenda').view).toBe('schedule')
  expect(parseRoute('#/calendar/week/never?day=no').day).toBeNull()
  const route = parseRoute('#/calendar/day/2027-01-02?day=2027-01-02&entry=e1')
  expect(formatRoute(route)).toBe('#/calendar/day/2027-01-02?day=2027-01-02&entry=e1')
  expect(formatRoute(parseRoute(''))).toContain('#/calendar/month/')
  expect(parseRoute(`#/calendar/${monthOf(todayIso())}`).anchor).toBe(todayIso())
})

test('keeps a weekly repeat and a named one', () => {
  const weekly = initialForm({ ...detail().entry, repeat: { unit: 'WEEK', interval: 1 } }, '2027-01-02', undefined)
  expect(weekly.choice).toBe('WEEK')
  expect(repeatOf(weekly)).toEqual({ unit: 'WEEK', interval: 1 })
})

test('fills the form from an entry and sends what it holds', () => {
  const blank = initialForm(undefined, '2027-01-02', '10:00')
  expect(blank).toMatchObject({ allDay: false, startTime: '10:00', choice: 'NONE', notify: true })
  const custom = initialForm({ ...detail().entry, repeat: { unit: 'DAY', interval: EVERY } }, '2027-01-02', undefined)
  expect(custom).toMatchObject({ choice: 'CUSTOM', interval: '3', notify: false })
  expect(repeatOf(custom)).toEqual({ unit: 'DAY', interval: EVERY })
  expect(ruleOf(custom)).toBe('FIXED')
  expect(draftOf({ ...blank, endTime: '11:00' })).toMatchObject({ startTime: '10:00', endTime: '11:00', alertTime: '10:00' })
  expect(defaultRule({ unit: 'WEEK', interval: 4 })).toBe('FROM_COMPLETION')
  expect(headingOf('REMINDER', true)).toBe('Edit event')
  expect(repeatSummary({ unit: 'MONTH', interval: 2 })).toBe('Every 2 months')
  expect(repeatSummary(null)).toBe('Never')
})

test('makes a random identifier in the form of a UUID', () => {
  expect(randomKey()).toMatch(/^[0-9a-f]{8}-[0-9a-f]{4}-4[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/)
})
