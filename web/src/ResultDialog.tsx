import { useState, type SubmitEvent } from 'react'
import { api } from './api'
import { Dialog } from './Dialog'
import { messageOf } from './errors'
import { todayIso } from './format/dates'
import { shortDate } from './format/text'
import { Segmented } from './Segmented'
import { text } from './strings'
import type { Action, HistoryRecord } from './types'

const MAX_REMARK = 1000
const REMARK_ROWS = 3

export interface ResultTarget {
  entryId: string
  title: string
  dueDate: string
  action: Action
  /** Present when a history record is being edited. */
  record?: HistoryRecord | undefined
}

interface Answer {
  action: Action
  actedDate: string
  remark: string
}

interface Props {
  target: ResultTarget
  onClose: () => void
  onSaved: () => void
}

function firstAnswer({ record, action }: ResultTarget): Answer {
  return record
    ? { action: record.action, actedDate: record.actedDate, remark: record.remark }
    : { action, actedDate: todayIso(), remark: '' }
}

function useAnswer(target: ResultTarget, onSaved: () => void) {
  const [answer, setAnswer] = useState(() => firstAnswer(target))
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  async function run(change: () => Promise<void>) {
    setBusy(true)
    try {
      await change()
      onSaved()
    } catch (failure) {
      setError(messageOf(failure))
      setBusy(false)
    }
  }

  const set = (change: Partial<Answer>) => setAnswer((current) => ({ ...current, ...change }))
  const save = () => run(() => api.record(target.entryId, target.dueDate, answer.action, answer.actedDate, answer.remark))
  const remove = () => run(() => api.removeRecord(target.entryId, target.dueDate))
  return { answer, set, save, remove, error, busy }
}

type Form = ReturnType<typeof useAnswer>

function Fields({ answer, set }: Pick<Form, 'answer' | 'set'>) {
  return (
    <>
      <Segmented
        label={text.result}
        value={answer.action}
        onChange={(action) => set({ action })}
        options={[
          ['DONE', text.done],
          ['SKIPPED', text.skipped],
        ]}
      />
      <label className="field">
        {text.date}
        <input
          type="date"
          required
          max={todayIso()}
          value={answer.actedDate}
          onChange={(e) => set({ actedDate: e.target.value })}
        />
      </label>
      <label className="field">
        {text.remark}
        <textarea
          maxLength={MAX_REMARK}
          rows={REMARK_ROWS}
          value={answer.remark}
          onChange={(e) => set({ remark: e.target.value })}
        />
      </label>
    </>
  )
}

function Buttons({ form, editing, onClose }: { form: Form; editing: boolean; onClose: () => void }) {
  return (
    <div className="actions">
      {editing && (
        <button type="button" className="button danger-text" disabled={form.busy} onClick={() => void form.remove()}>
          {text.removeFromHistory}
        </button>
      )}
      {/* Kept together, so that a narrow screen moves both to the next line. */}
      <div className="answers">
        <button type="button" className="button" onClick={onClose}>
          {text.cancel}
        </button>
        <button type="submit" className="button primary" data-autofocus disabled={form.busy}>
          {text.save}
        </button>
      </div>
    </div>
  )
}

/** Done or skipped, with the date and an optional remark. */
export function ResultDialog({ target, onClose, onSaved }: Props) {
  const form = useAnswer(target, onSaved)
  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    void form.save()
  }
  return (
    <Dialog title={target.title} onClose={onClose}>
      <form onSubmit={submit}>
        <p className="empty">{text.dueOn(shortDate(target.dueDate))}</p>
        <Fields answer={form.answer} set={form.set} />
        {form.error && (
          <p role="alert" className="error">
            {form.error}
          </p>
        )}
        <Buttons form={form} editing={target.record !== undefined} onClose={onClose} />
      </form>
    </Dialog>
  )
}
