// What the entry form holds, and what it sends.
import { DAYS_PER_WEEK } from '../constants'
import { hhmm } from '../format/time'
import { text } from '../strings'
import type { Entry, EntryDraft, EntryType, NextDateRule, Repeat, RepeatUnit } from '../types'

export type Choice = 'NONE' | RepeatUnit | 'CUSTOM'

export interface FormState {
  title: string
  type: EntryType
  date: string
  allDay: boolean
  startTime: string
  endTime: string
  choice: Choice
  interval: string
  unit: RepeatUnit
  rule: NextDateRule | null
  notify: boolean
  alertTime: string | null
  notes: string
}

const DEFAULT_START = '09:00'
const DEFAULT_ALERT = '12:00'
const DEFAULT_INTERVAL = '2'

/** Repeats of four weeks or longer count from the completion date unless changed. The server agrees. */
const FROM_COMPLETION_WEEKS = 4
const FROM_COMPLETION_DAYS = FROM_COMPLETION_WEEKS * DAYS_PER_WEEK
const unitDays: Record<RepeatUnit, number> = { DAY: 1, WEEK: 7, MONTH: 30, YEAR: 365 }

export const defaultRule = (repeat: Repeat | null): NextDateRule =>
  repeat && unitDays[repeat.unit] * repeat.interval >= FROM_COMPLETION_DAYS ? 'FROM_COMPLETION' : 'FIXED'

function timeFields(entry: Entry | undefined, time: string | undefined) {
  const start = entry?.startTime ?? time
  return {
    allDay: !start,
    startTime: hhmm(start ?? DEFAULT_START),
    endTime: entry?.endTime ? hhmm(entry.endTime) : '',
  }
}

function choiceOf(repeat: Repeat | null): Choice {
  if (!repeat) return 'NONE'
  return repeat.interval === 1 ? repeat.unit : 'CUSTOM'
}

function repeatFields(entry: Entry | undefined) {
  const repeat = entry?.repeat ?? null
  return {
    choice: choiceOf(repeat),
    interval: repeat ? String(repeat.interval) : DEFAULT_INTERVAL,
    unit: repeat?.unit ?? 'MONTH',
    rule: repeat ? (entry?.rule ?? null) : null,
  }
}

function alertFields(entry: Entry | undefined) {
  const alert = entry?.alertTime ?? null
  return { notify: !entry || alert !== null, alertTime: alert === null ? null : hhmm(alert) }
}

/** The form for [entry], or for a new entry on [date], started at [time] when a place on the hours was chosen. */
export const initialForm = (entry: Entry | undefined, date: string, time: string | undefined): FormState => ({
  title: entry?.title ?? '',
  type: entry?.type ?? 'TASK',
  notes: entry?.notes ?? '',
  date,
  ...timeFields(entry, time),
  ...repeatFields(entry),
  ...alertFields(entry),
})

export function repeatOf(form: FormState): Repeat | null {
  if (form.choice === 'NONE') return null
  if (form.choice !== 'CUSTOM') return { unit: form.choice, interval: 1 }
  return { unit: form.unit, interval: Number(form.interval) }
}

export const ruleOf = (form: FormState) => form.rule ?? defaultRule(repeatOf(form))

export const alertTimeOf = (form: FormState) => form.alertTime ?? (form.allDay ? DEFAULT_ALERT : form.startTime)

export function draftOf(form: FormState): EntryDraft {
  const repeat = repeatOf(form)
  const { title, type, date, allDay, notes } = form
  return {
    title,
    type,
    date,
    notes,
    repeat,
    startTime: allDay ? null : form.startTime,
    endTime: allDay || !form.endTime ? null : form.endTime,
    rule: type === 'TASK' && repeat ? ruleOf(form) : 'FIXED',
    alertTime: form.notify ? alertTimeOf(form) : null,
  }
}

export function headingOf(type: EntryType, editing: boolean): string {
  if (type === 'TASK') return editing ? text.editTask : text.newTask
  return editing ? text.editEvent : text.newEvent
}
