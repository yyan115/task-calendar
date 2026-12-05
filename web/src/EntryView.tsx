import { useEffect, useState } from 'react'
import { api } from './api'
import { Dialog } from './Dialog'
import { repeatSummary, shortDate, shortTime, timeRange } from './format'
import type { TickTarget } from './TickDialog'
import type { EntryDetail } from './types'

interface Props {
  id: string
  /** Changes whenever data changes, so the view reloads. */
  version: number
  onClose: () => void
  onEdit: (detail: EntryDetail) => void
  onTick: (target: TickTarget) => void
  onDeleted: () => void
}

export function EntryView({ id, version, onClose, onEdit, onTick, onDeleted }: Props) {
  const [detail, setDetail] = useState<EntryDetail | null>(null)
  const [error, setError] = useState('')
  const [confirming, setConfirming] = useState(false)

  useEffect(() => {
    let current = true
    api.entry(id).then(
      (value) => current && setDetail(value),
      (failure: Error) => current && setError(failure.message),
    )
    return () => {
      current = false
    }
  }, [id, version])

  if (!detail) {
    return (
      <Dialog title="Entry" onClose={onClose}>
        <p className={error ? 'error' : 'muted'}>{error || 'Loading'}</p>
      </Dialog>
    )
  }

  const { entry, pending, records } = detail
  const target = (action: 'DONE' | 'SKIPPED'): TickTarget => ({ entryId: id, title: entry.title, dueDate: pending!, action })

  async function remove() {
    try {
      await api.remove(id)
      onDeleted()
    } catch (failure) {
      setError((failure as Error).message)
    }
  }

  return (
    <Dialog title={entry.title} onClose={onClose}>
      <dl>
        <dt>Type</dt>
        <dd>{entry.type === 'TASK' ? 'Task' : 'Reminder'}</dd>
        <dt>{entry.type === 'TASK' ? 'Next due' : 'Date'}</dt>
        <dd>{entry.type === 'TASK' ? (pending ? shortDate(pending) : 'Completed') : shortDate(entry.date)}</dd>
        {entry.startTime && (
          <>
            <dt>Time</dt>
            <dd>{timeRange(entry.startTime, entry.endTime)}</dd>
          </>
        )}
        <dt>Repeat</dt>
        <dd>
          {repeatSummary(entry.repeat)}
          {entry.type === 'TASK' && entry.repeat &&
            (entry.rule === 'FIXED' ? ', fixed schedule' : ', from completion date')}
        </dd>
        <dt>Notification</dt>
        <dd>{entry.alertTime ? shortTime(entry.alertTime) : 'Off'}</dd>
        {entry.notes && (
          <>
            <dt>Notes</dt>
            <dd className="notes">{entry.notes}</dd>
          </>
        )}
      </dl>
      {pending && (
        <div className="row actions">
          <button className="primary" onClick={() => onTick(target('DONE'))}>Done</button>
          <button onClick={() => onTick(target('SKIPPED'))}>Skip</button>
        </div>
      )}
      {entry.type === 'TASK' && (
        <section>
          <h3>History</h3>
          {records.length === 0 && <p className="muted">No history</p>}
          {records.length > 0 && (
            <table>
              <thead>
                <tr>
                  <th>Due</th>
                  <th>Result</th>
                  <th>Date</th>
                  <th>Remark</th>
                  <th />
                </tr>
              </thead>
              <tbody>
                {records.map((record) => (
                  <tr key={record.dueDate}>
                    <td>{shortDate(record.dueDate)}</td>
                    <td>{record.action === 'DONE' ? 'Done' : 'Skipped'}</td>
                    <td>{shortDate(record.actedDate)}</td>
                    <td className="notes">{record.remark}</td>
                    <td>
                      <button
                        className="plain"
                        onClick={() =>
                          onTick({ entryId: id, title: entry.title, dueDate: record.dueDate, action: record.action, record })
                        }
                      >
                        Edit record
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </section>
      )}
      {error && <p role="alert" className="error">{error}</p>}
      <footer>
        {confirming ? (
          <>
            <span>The entry and its history will be deleted.</span>
            <span className="spacer" />
            <button onClick={() => setConfirming(false)}>Cancel</button>
            <button className="danger" onClick={() => void remove()}>Confirm delete</button>
          </>
        ) : (
          <>
            <button className="danger" onClick={() => setConfirming(true)}>Delete</button>
            <span className="spacer" />
            <button onClick={() => onEdit(detail)}>Edit</button>
          </>
        )}
      </footer>
    </Dialog>
  )
}
