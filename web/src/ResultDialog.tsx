import { useState, type FormEvent } from 'react'
import { api } from './api'
import { Dialog } from './Dialog'
import { shortDate, todayIso } from './format'
import { Segmented } from './Segmented'
import { text } from './strings'
import type { Action, HistoryRecord } from './types'

export interface ResultTarget {
  entryId: string
  title: string
  dueDate: string
  action: Action
  /** Present when a history record is being edited. */
  record?: HistoryRecord
}

/** Done or skipped, with the date and an optional remark. */
export function ResultDialog({ target, onClose, onSaved }: { target: ResultTarget; onClose: () => void; onSaved: () => void }) {
  const [action, setAction] = useState<Action>(target.record?.action ?? target.action)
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
    void run(() => api.record(target.entryId, target.dueDate, action, actedDate, remark))
  }

  return (
    <Dialog title={target.title} onClose={onClose}>
      <form onSubmit={submit}>
        <p className="empty">{text.dueOn(shortDate(target.dueDate))}</p>
        <Segmented
          label={text.result}
          value={action}
          onChange={setAction}
          options={[
            ['DONE', text.done],
            ['SKIPPED', text.skipped],
          ]}
        />
        <label className="field">
          {text.date}
          <input type="date" required max={todayIso()} value={actedDate} onChange={(e) => setActedDate(e.target.value)} />
        </label>
        <label className="field">
          {text.remark}
          <textarea maxLength={1000} rows={3} value={remark} onChange={(e) => setRemark(e.target.value)} />
        </label>
        {error && <p role="alert" className="error">{error}</p>}
        <div className="actions">
          {target.record && (
            <button
              type="button"
              className="button danger-text"
              disabled={busy}
              onClick={() => void run(() => api.removeRecord(target.entryId, target.dueDate))}
            >
              {text.removeFromHistory}
            </button>
          )}
          {/* Kept together, so that a narrow screen moves both to the next line. */}
          <div className="answers">
            <button type="button" className="button" onClick={onClose}>{text.cancel}</button>
            <button type="submit" className="button primary" data-autofocus disabled={busy}>{text.save}</button>
          </div>
        </div>
      </form>
    </Dialog>
  )
}
