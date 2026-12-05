import { useState, type FormEvent } from 'react'
import { api } from './api'
import { Dialog } from './Dialog'
import { shortTime } from './format'
import type { Entry, EntryDraft, EntryType, NextDateRule, RepeatUnit } from './types'

const unitDays: Record<RepeatUnit, number> = { DAY: 1, WEEK: 7, MONTH: 30, YEAR: 365 }

/** Same default as the server: four weeks or longer counts from the completion date. */
const defaultRule = (unit: RepeatUnit | '', interval: number): NextDateRule =>
  unit && unitDays[unit] * interval >= 28 ? 'FROM_COMPLETION' : 'FIXED'

interface Props {
  entry?: Entry
  /** Date shown in the form: the next due date, or the selected day for a new entry. */
  date: string
  onClose: () => void
  onSaved: () => void
}

export function EntryForm({ entry, date: initialDate, onClose, onSaved }: Props) {
  const [title, setTitle] = useState(entry?.title ?? '')
  const [type, setType] = useState<EntryType>(entry?.type ?? 'TASK')
  const [date, setDate] = useState(initialDate)
  const [allDay, setAllDay] = useState(!entry?.startTime)
  const [startTime, setStartTime] = useState(shortTime(entry?.startTime ?? '09:00'))
  const [endTime, setEndTime] = useState(entry?.endTime ? shortTime(entry.endTime) : '')
  const [unit, setUnit] = useState<RepeatUnit | ''>(entry?.repeat?.unit ?? '')
  const [interval, setInterval] = useState(String(entry?.repeat?.interval ?? 1))
  const [chosenRule, setChosenRule] = useState<NextDateRule | null>(entry?.repeat ? entry.rule : null)
  const [notify, setNotify] = useState(entry ? entry.alertTime !== null : true)
  const [chosenAlert, setChosenAlert] = useState<string | null>(entry?.alertTime ? shortTime(entry.alertTime) : null)
  const [notes, setNotes] = useState(entry?.notes ?? '')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  const rule = chosenRule ?? defaultRule(unit, Number(interval))
  const alertTime = chosenAlert ?? (allDay ? '12:00' : startTime)

  async function submit(event: FormEvent) {
    event.preventDefault()
    const draft: EntryDraft = {
      title,
      type,
      date,
      startTime: allDay ? null : startTime,
      endTime: allDay || !endTime ? null : endTime,
      repeat: unit ? { unit, interval: Number(interval) } : null,
      rule: type === 'TASK' && unit ? rule : 'FIXED',
      alertTime: notify ? alertTime : null,
      notes,
    }
    setBusy(true)
    try {
      if (entry) await api.update(entry.id, draft)
      else await api.create(draft)
      onSaved()
    } catch (failure) {
      setError((failure as Error).message)
      setBusy(false)
    }
  }

  return (
    <Dialog title={entry ? 'Edit entry' : 'New entry'} onClose={onClose}>
      <form onSubmit={submit}>
        <label className="field">
          Title
          <input autoFocus required maxLength={200} value={title} onChange={(e) => setTitle(e.target.value)} />
        </label>
        <fieldset className="choices">
          <legend>Type</legend>
          <label>
            <input type="radio" checked={type === 'TASK'} onChange={() => setType('TASK')} /> Task
          </label>
          <label>
            <input type="radio" checked={type === 'REMINDER'} onChange={() => setType('REMINDER')} /> Reminder
          </label>
        </fieldset>
        <label className="field">
          {entry && type === 'TASK' ? 'Next due date' : 'Date'}
          <input type="date" required value={date} onChange={(e) => setDate(e.target.value)} />
        </label>
        <label className="check">
          <input type="checkbox" checked={allDay} onChange={(e) => setAllDay(e.target.checked)} /> All day
        </label>
        {!allDay && (
          <div className="row">
            <label className="field">
              Start time
              <input type="time" required value={startTime} onChange={(e) => setStartTime(e.target.value)} />
            </label>
            <label className="field">
              End time
              <input type="time" value={endTime} onChange={(e) => setEndTime(e.target.value)} />
            </label>
          </div>
        )}
        <div className="row">
          <label className="field">
            Repeat
            <select value={unit} onChange={(e) => setUnit(e.target.value as RepeatUnit | '')}>
              <option value="">No repeat</option>
              <option value="DAY">Days</option>
              <option value="WEEK">Weeks</option>
              <option value="MONTH">Months</option>
              <option value="YEAR">Years</option>
            </select>
          </label>
          {unit && (
            <label className="field">
              Interval
              <input type="number" required min={1} max={999} value={interval} onChange={(e) => setInterval(e.target.value)} />
            </label>
          )}
        </div>
        {type === 'TASK' && unit && (
          <label className="field">
            Next date
            <select value={rule} onChange={(e) => setChosenRule(e.target.value as NextDateRule)}>
              <option value="FIXED">Fixed schedule</option>
              <option value="FROM_COMPLETION">From completion date</option>
            </select>
          </label>
        )}
        <label className="check">
          <input type="checkbox" checked={notify} onChange={(e) => setNotify(e.target.checked)} /> Notification
        </label>
        {notify && (
          <label className="field">
            Notification time
            <input type="time" required value={alertTime} onChange={(e) => setChosenAlert(e.target.value)} />
          </label>
        )}
        <label className="field">
          Notes
          <textarea maxLength={5000} rows={3} value={notes} onChange={(e) => setNotes(e.target.value)} />
        </label>
        {error && <p role="alert" className="error">{error}</p>}
        <footer>
          <span className="spacer" />
          <button type="button" onClick={onClose}>Cancel</button>
          <button type="submit" className="primary" disabled={busy}>Save</button>
        </footer>
      </form>
    </Dialog>
  )
}
