import { repeatSummary } from './format/repeat'
import { shortDate } from './format/text'
import { timeRange } from './format/time'
import { Icon } from './Icon'
import { ItemMenu } from './ItemMenu'
import { text } from './strings'
import type { Action, AgendaItem } from './types'

export interface ItemActions {
  open: (entryId: string) => void
  /** Records the result for today without asking anything. */
  record: (item: AgendaItem, action: Action) => void
  /** Opens the dialog with date and remark. */
  edit: (item: AgendaItem, action: Action) => void
}

function dateOf(item: AgendaItem, showDate: boolean): string {
  if (item.state === 'OVERDUE') return text.overdueSince(shortDate(item.date))
  if (item.state === 'SKIPPED') return text.skipped
  return showDate ? shortDate(item.date) : ''
}

const restOf = (item: AgendaItem) =>
  [timeRange(item.startTime, item.endTime), item.repeat ? repeatSummary(item.repeat) : '']
    .filter(Boolean)
    .join(' · ')

const isPending = (item: AgendaItem) => item.state === 'DUE' || item.state === 'OVERDUE'

function Settled({ item, actions }: { item: AgendaItem; actions: ItemActions }) {
  const done = item.state === 'DONE'
  return (
    <button
      className="icon-button check"
      aria-label={text.editRecordOf(item.title)}
      onClick={() => actions.edit(item, done ? 'DONE' : 'SKIPPED')}
    >
      <Icon name={done ? 'checkCircle' : 'skipCircle'} />
    </button>
  )
}

function Leading({ item, actions }: { item: AgendaItem; actions: ItemActions }) {
  if (isPending(item)) {
    return (
      <button
        className="icon-button check"
        aria-label={text.markDone(item.title)}
        onClick={() => actions.record(item, 'DONE')}
      >
        <Icon name="circle" />
      </button>
    )
  }
  if (item.state === 'DONE' || item.state === 'SKIPPED') return <Settled item={item} actions={actions} />
  return <span className="marker" aria-hidden="true" />
}

function Meta({ item, showDate }: { item: AgendaItem; showDate: boolean }) {
  const date = dateOf(item, showDate)
  const rest = restOf(item)
  if (!date && !rest) return null
  return (
    <span className="row-meta">
      {/* Of an overdue task, the date alone is red. */}
      {date && <span className={item.state === 'OVERDUE' ? 'alert' : undefined}>{date}</span>}
      {date && rest && ' · '}
      {rest}
    </span>
  )
}

interface Props {
  item: AgendaItem
  showDate?: boolean
  actions: ItemActions
}

/** One task or event, with a round button that marks a due task as done. */
export function ItemRow({ item, showDate = false, actions }: Props) {
  return (
    <li className={`row ${item.state.toLowerCase()}`}>
      <Leading item={item} actions={actions} />
      <button className="row-text" onClick={() => actions.open(item.entryId)}>
        <span className="row-title">{item.title}</span>
        <Meta item={item} showDate={showDate} />
        {item.remark && <span className="row-remark">{item.remark}</span>}
      </button>
      {isPending(item) && <ItemMenu item={item} actions={actions} />}
    </li>
  )
}
