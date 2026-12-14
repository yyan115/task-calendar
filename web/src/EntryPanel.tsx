import { useEffect, useState } from 'react'
import { api } from './api'
import { Confirm } from './Dialog'
import { longDate, repeatSummary, shortDate, shortTime, timeRange } from './format'
import { Icon } from './Icon'
import type { ResultTarget } from './ResultDialog'
import { text } from './strings'
import type { Entry, EntryDetail } from './types'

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

function ruleText(entry: Entry) {
  const repeat = repeatSummary(entry.repeat)
  if (entry.type !== 'TASK' || !entry.repeat) return repeat
  return `${repeat} · ${entry.rule === 'FIXED' ? text.fixedSchedule : text.afterCompletion}`
}

export function EntryPanel({ id, version, today, onClose, onEdit, onResult, onDeleted }: Props) {
  const [detail, setDetail] = useState<EntryDetail | null>(null)
  const [error, setError] = useState('')
  const [confirming, setConfirming] = useState(false)

  useEffect(() => {
    let current = true
    api.entry(id).then(
      (value) => {
        if (!current) return
        setDetail(value)
        setError('')
      },
      (failure: Error) => current && setError(failure.message),
    )
    return () => {
      current = false
    }
  }, [id, version])

  const bar = (actions?: boolean) => (
    <header className="panel-bar">
      <button className="icon-button" aria-label={text.back} onClick={onClose}>
        <Icon name="back" />
      </button>
      <span className="spacer" />
      {actions && detail && (
        <>
          <button className="button" onClick={() => onEdit(detail)}>{text.edit}</button>
          <button className="button danger-text" onClick={() => setConfirming(true)}>{text.delete}</button>
        </>
      )}
    </header>
  )

  if (!detail || detail.entry.id !== id) {
    return (
      <section className="panel entry-panel" aria-label={text.loading}>
        {bar()}
        <p className={error ? 'error' : 'empty'} role={error ? 'alert' : undefined}>{error || text.loading}</p>
      </section>
    )
  }

  const { entry, pending, records } = detail
  const task = entry.type === 'TASK'

  async function remove() {
    setConfirming(false)
    try {
      await api.remove(id)
      onDeleted()
    } catch (failure) {
      setError((failure as Error).message)
    }
  }

  const result = (action: 'DONE' | 'SKIPPED') => () =>
    onResult({ entryId: id, title: entry.title, dueDate: pending!, action })

  return (
    <section className="panel entry-panel" aria-label={entry.title}>
      {bar(true)}
      <span className={`tag ${task ? 'task' : 'event'}`}>{task ? text.task : text.event}</span>
      <h2>{entry.title}</h2>
      <p className="subtitle">
        {[
          !task ? longDate(entry.date) : pending ? '' : text.completed,
          timeRange(entry.startTime, entry.endTime),
        ].filter(Boolean).join(' · ')}
      </p>
      {pending && (
        <div className="card">
          <span className="label">{entry.repeat ? text.nextDue : text.due}</span>
          <strong className={pending < today ? 'alert' : undefined}>
            {pending < today ? text.overdueSince(shortDate(pending)) : longDate(pending)}
          </strong>
          <div className="pair">
            <button className="button primary" onClick={result('DONE')}>{text.done}</button>
            <button className="button outlined" onClick={result('SKIPPED')}>{text.skip}</button>
          </div>
        </div>
      )}
      <dl>
        {entry.repeat && (
          <>
            <dt>{text.repeat}</dt>
            <dd>{ruleText(entry)}</dd>
          </>
        )}
        <dt>{text.reminder}</dt>
        <dd>{entry.alertTime ? shortTime(entry.alertTime) : text.off}</dd>
        {entry.notes && (
          <>
            <dt>{text.notes}</dt>
            <dd className="wrap">{entry.notes}</dd>
          </>
        )}
      </dl>
      {task && (
        <>
          <h3>{text.history}</h3>
          {records.length === 0 ? (
            <p className="empty">{text.noHistory}</p>
          ) : (
            <ol className="timeline">
              {records.map((record) => (
                <li key={record.dueDate} className={record.action.toLowerCase()}>
                  <Icon name={record.action === 'DONE' ? 'checkCircle' : 'skipCircle'} />
                  <button
                    onClick={() =>
                      onResult({ entryId: id, title: entry.title, dueDate: record.dueDate, action: record.action, record })
                    }
                  >
                    <strong>
                      {record.action === 'DONE'
                        ? text.doneOn(shortDate(record.actedDate))
                        : text.skippedOn(shortDate(record.actedDate))}
                    </strong>
                    <span className="row-meta">{text.dueOn(shortDate(record.dueDate))}</span>
                    {record.remark && <span className="row-remark">{record.remark}</span>}
                  </button>
                </li>
              ))}
            </ol>
          )}
        </>
      )}
      {error && <p role="alert" className="error">{error}</p>}
      {confirming && (
        <Confirm
          title={task ? text.deleteTask : text.deleteEvent}
          message={task ? text.deleteTaskMessage : text.deleteEventMessage}
          cancel={text.cancel}
          confirm={text.delete}
          onCancel={() => setConfirming(false)}
          onConfirm={() => void remove()}
        />
      )}
    </section>
  )
}
