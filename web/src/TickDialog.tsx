import { useState, type FormEvent } from 'react'
import { api } from './api'
import { Dialog } from './Dialog'
import { shortDate, todayIso } from './format'
import type { Action, HistoryRecord } from './types'

export interface TickTarget {
  entryId: string
  title: string
  dueDate: string
  action: Action
  /** Present when an existing history record is being edited. */
  record?: HistoryRecord
}

export function TickDialog({ target, onClose, onSaved }: { target: TickTarget; onClose: () => void; onSaved: () => void }) {
  const [action, setAction] = useState<Action>(target.action)
  const [actedDate, setActedDate] = useState(target.record?.actedDate ?? todayIso())
  const [remark, setRemark] = useState(target.record?.remark ?? '')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function run(change: () => Promise<void>) {
    setBusy(true)
    try {
      await change()
      onSaved()
    } catch (failure) {
      setError((failure as Error).message)
      setBusy(false)
    }
  }

  function submit(event: FormEvent) {
    event.preventDefault()
    void run(() => api.tick(target.entryId, target.dueDate, action, actedDate, remark))
  }

  return (
    <Dialog title={target.title} onClose={onClose}>
      <form onSubmit={submit}>
        <p className="muted">Due {shortDate(target.dueDate)}</p>
        <fieldset className="choices">
          <legend>Result</legend>
          <label>
            <input type="radio" checked={action === 'DONE'} onChange={() => setAction('DONE')} /> Done
          </label>
          <label>
            <input type="radio" checked={action === 'SKIPPED'} onChange={() => setAction('SKIPPED')} /> Skipped
          </label>
        </fieldset>
        <label className="field">
          Date
          <input type="date" required max={todayIso()} value={actedDate} onChange={(e) => setActedDate(e.target.value)} />
        </label>
        <label className="field">
          Remark
          <textarea maxLength={1000} rows={3} value={remark} onChange={(e) => setRemark(e.target.value)} />
        </label>
        {error && <p role="alert" className="error">{error}</p>}
        <footer>
          {target.record && (
            <button
              type="button"
              className="danger"
              disabled={busy}
              onClick={() => void run(() => api.removeRecord(target.entryId, target.dueDate))}
            >
              Remove record
            </button>
          )}
          <span className="spacer" />
          <button type="button" onClick={onClose}>Cancel</button>
          <button type="submit" className="primary" disabled={busy}>Save</button>
        </footer>
      </form>
    </Dialog>
  )
}
