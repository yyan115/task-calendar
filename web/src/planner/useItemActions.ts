import { api } from '../api'
import type { ItemActions } from '../ItemRow'
import type { ResultTarget } from '../ResultDialog'
import { text } from '../strings'
import type { Action, AgendaItem } from '../types'
import type { PlannerData } from './usePlannerData'
import type { Message } from './useToast'

/** The history record behind an item that was done or skipped. */
function recordOf(item: AgendaItem, action: Action, today: string) {
  if (item.state !== 'DONE' && item.state !== 'SKIPPED') return undefined
  return {
    entryId: item.entryId,
    dueDate: item.date,
    action,
    actedDate: item.actedDate ?? today,
    remark: item.remark,
  }
}

interface Handlers {
  open: (entryId: string) => void
  show: (message: Message) => void
  ask: (target: ResultTarget) => void
}

export function itemActions({ today, attempt }: PlannerData, { open, show, ask }: Handlers): ItemActions {
  const record = (item: AgendaItem, action: Action) =>
    void attempt(async () => {
      await api.record(item.entryId, item.date, action, today, '')
      const label = action === 'DONE' ? text.markedDone : text.markedSkipped
      show({ label, entryId: item.entryId, dueDate: item.date })
    })
  const edit = (item: AgendaItem, action: Action) => {
    const { entryId, title, date } = item
    ask({ entryId, title, dueDate: date, action, record: recordOf(item, action, today) })
  }
  return { open, record, edit }
}
