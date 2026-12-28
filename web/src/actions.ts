import type { Action, AgendaItem, HistoryRecord } from './types'

/** The occurrence that a result dialog is for. */
export interface ResultTarget {
  entryId: string
  title: string
  dueDate: string
  action: Action
  /** Present when a history record is being edited. */
  record?: HistoryRecord | undefined
}

/** What can be done with an item from a list. */
export interface ItemActions {
  open: (entryId: string) => void
  /** Records the result for today without asking anything. */
  record: (item: AgendaItem, action: Action) => void
  /** Opens the dialog with date and remark. */
  edit: (item: AgendaItem, action: Action) => void
}
