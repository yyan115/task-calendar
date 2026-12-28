import { useState } from 'react'
import { Confirm } from '../Dialog'
import { longDate } from '../format/text'
import { timeRange } from '../format/time'
import { Icon } from '../Icon'
import type { ResultTarget } from '../ResultDialog'
import { text } from '../strings'
import type { Action, EntryDetail, HistoryRecord } from '../types'
import { DueCard } from './DueCard'
import { EntryFacts } from './EntryFacts'
import { EntryHistory } from './EntryHistory'
import { useEntry } from './useEntry'

interface Props {
  id: string
  /** Changes whenever data changes, so the panel reloads. */
  version: number
  today: string
  onClose: () => void
  onEdit: (detail: EntryDetail) => void
  onResult: (target: ResultTarget) => void
  onDeleted: () => void
}

function Bar({ onClose, children }: { onClose: () => void; children?: React.ReactNode }) {
  return (
    <header className="panel-bar">
      <button className="icon-button" aria-label={text.back} onClick={onClose}>
        <Icon name="back" />
      </button>
      <span className="spacer" />
      {children}
    </header>
  )
}

function subtitle({ entry, pending }: EntryDetail): string {
  const event = entry.type === 'REMINDER'
  const settled = pending ? '' : text.completed
  return [event ? longDate(entry.date) : settled, timeRange(entry.startTime, entry.endTime)]
    .filter(Boolean)
    .join(' · ')
}

type BodyProps = Pick<Props, 'today' | 'onResult'> & { detail: EntryDetail }

function Body({ detail, today, onResult }: BodyProps) {
  const { entry, pending, records } = detail
  const task = entry.type === 'TASK'
  const target = (dueDate: string, action: Action, record?: HistoryRecord) =>
    onResult({ entryId: entry.id, title: entry.title, dueDate, action, record })
  return (
    <>
      <span className={`tag ${task ? 'task' : 'event'}`}>{task ? text.task : text.event}</span>
      <h2>{entry.title}</h2>
      <p className="subtitle">{subtitle(detail)}</p>
      {pending && (
        <DueCard
          pending={pending}
          today={today}
          repeats={entry.repeat !== null}
          onResult={(action) => target(pending, action)}
        />
      )}
      <EntryFacts entry={entry} />
      {task && (
        <EntryHistory records={records} onRecord={(record) => target(record.dueDate, record.action, record)} />
      )}
    </>
  )
}

interface DeleteProps {
  task: boolean
  onCancel: () => void
  onConfirm: () => void
}

const DeleteQuestion = ({ task, onCancel, onConfirm }: DeleteProps) => (
  <Confirm
    title={task ? text.deleteTask : text.deleteEvent}
    message={task ? text.deleteTaskMessage : text.deleteEventMessage}
    cancel={text.cancel}
    confirm={text.delete}
    onCancel={onCancel}
    onConfirm={onConfirm}
  />
)

function Loading({ error, onClose }: { error: string; onClose: () => void }) {
  return (
    <section className="panel entry-panel" aria-label={text.loading}>
      <Bar onClose={onClose} />
      <p className={error ? 'error' : 'empty'} role={error ? 'alert' : undefined}>
        {error || text.loading}
      </p>
    </section>
  )
}

export function EntryPanel({ id, version, today, onClose, onEdit, onResult, onDeleted }: Props) {
  const { detail, error, remove } = useEntry(id, version, onDeleted)
  const [confirming, setConfirming] = useState(false)
  if (!detail) return <Loading error={error} onClose={onClose} />

  const confirm = () => {
    setConfirming(false)
    void remove()
  }
  return (
    <section className="panel entry-panel" aria-label={detail.entry.title}>
      <Bar onClose={onClose}>
        <button className="button" onClick={() => onEdit(detail)}>
          {text.edit}
        </button>
        <button className="button danger-text" onClick={() => setConfirming(true)}>
          {text.delete}
        </button>
      </Bar>
      <Body detail={detail} today={today} onResult={onResult} />
      {error && (
        <p role="alert" className="error">
          {error}
        </p>
      )}
      {confirming && (
        <DeleteQuestion task={detail.entry.type === 'TASK'} onCancel={() => setConfirming(false)} onConfirm={confirm} />
      )}
    </section>
  )
}
