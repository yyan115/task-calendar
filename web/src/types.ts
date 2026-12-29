// Mirrors the server's JSON. Dates are YYYY-MM-DD, times are HH:MM[:SS].

/** Events are stored as REMINDER, the name used since 0.1.0. */
/** A signed in device or browser. */
export interface SessionInfo {
  id: string
  client: string
  device: 'APP' | 'BROWSER'
  created: number
  used: number
  current: boolean
}

export type EntryType = 'REMINDER' | 'TASK'
export type RepeatUnit = 'DAY' | 'WEEK' | 'MONTH' | 'YEAR'
export type NextDateRule = 'FIXED' | 'FROM_COMPLETION'
export type Action = 'DONE' | 'SKIPPED'
export type ItemState = 'EVENT' | 'DUE' | 'OVERDUE' | 'PLANNED' | 'DONE' | 'SKIPPED'

export interface Repeat {
  unit: RepeatUnit
  interval: number
}

export interface EntryDraft {
  title: string
  type: EntryType
  date: string
  startTime: string | null
  endTime: string | null
  repeat: Repeat | null
  rule: NextDateRule
  alertTime: string | null
  notes: string
}

export interface Entry extends EntryDraft {
  id: string
}

export interface HistoryRecord {
  entryId: string
  dueDate: string
  action: Action
  actedDate: string
  remark: string
}

export interface EntryDetail {
  entry: Entry
  pending: string | null
  formDate: string
  records: HistoryRecord[]
}

export interface AgendaItem {
  entryId: string
  title: string
  type: EntryType
  date: string
  startTime: string | null
  endTime: string | null
  state: ItemState
  actedDate: string | null
  remark: string
  repeat: Repeat | null
}

export interface DueList {
  overdue: AgendaItem[]
  today: AgendaItem[]
  upcoming: AgendaItem[]
}
