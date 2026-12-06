import { useEffect, useState, type FormEvent } from 'react'
import { api } from './api'
import { Confirm, Dialog } from './Dialog'
import { shortTime } from './format'
import { Segmented } from './Segmented'
import { text } from './strings'
import type { Entry, EntryDraft, EntryType, NextDateRule, Repeat, RepeatUnit } from './types'

const unitDays: Record<RepeatUnit, number> = { DAY: 1, WEEK: 7, MONTH: 30, YEAR: 365 }

/** Same default as the server: four weeks or longer counts from the completion date. */
const defaultRule = (repeat: Repeat | null): NextDateRule =>
  repeat && unitDays[repeat.unit] * repeat.interval >= 28 ? 'FROM_COMPLETION' : 'FIXED'

type Choice = 'NONE' | RepeatUnit | 'CUSTOM'

const choiceOf = (repeat: Repeat | null | undefined): Choice =>
  !repeat ? 'NONE' : repeat.interval === 1 ? repeat.unit : 'CUSTOM'

interface Props {
  entry?: Entry
  /** Date shown in the form: the next due date, or the selected day for a new entry. */
  date: string
  onClose: () => void
  onSaved: () => void
}

export function EntryForm({ entry, date: initialDate, onClose, onSaved }: Props) {
  const [initial] = useState(() => ({
    title: entry?.title ?? '',
    type: (entry?.type ?? 'TASK') as EntryType,
    date: initialDate,
    allDay: !entry?.startTime,
    startTime: shortTime(entry?.startTime ?? '09:00'),
    endTime: entry?.endTime ? shortTime(entry.endTime) : '',
    choice: choiceOf(entry?.repeat),
    interval: String(entry?.repeat?.interval ?? 2),
    unit: (entry?.repeat?.unit ?? 'MONTH') as RepeatUnit,
    rule: (entry?.repeat ? entry.rule : null) as NextDateRule | null,
    notify: entry ? entry.alertTime !== null : true,
    alertTime: (entry?.alertTime ? shortTime(entry.alertTime) : null) as string | null,
    notes: entry?.notes ?? '',
  }))
  const [form, setForm] = useState(initial)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [discarding, setDiscarding] = useState(false)
  const set = <K extends keyof typeof initial>(key: K, value: (typeof initial)[K]) =>
    setForm((current) => ({ ...current, [key]: value }))

  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  const task = form.type === 'TASK'
  const repeat: Repeat | null =
    form.choice === 'NONE'
      ? null
      : form.choice === 'CUSTOM'
        ? { unit: form.unit, interval: Number(form.interval) }
        : { unit: form.choice, interval: 1 }
  const rule = form.rule ?? defaultRule(repeat)
  const alertTime = form.alertTime ?? (form.allDay ? '12:00' : form.startTime)
  const heading = entry ? (task ? text.editTask : text.editEvent) : task ? text.newTask : text.newEvent

  useEffect(() => {
    if (!dirty) return
    // Warns before the page is closed or reloaded with typed changes.
    const warn = (event: BeforeUnloadEvent) => event.preventDefault()
    window.addEventListener('beforeunload', warn)
    return () => window.removeEventListener('beforeunload', warn)
  }, [dirty])

  const close = () => (dirty ? setDiscarding(true) : onClose())

  async function submit(event: FormEvent) {
    event.preventDefault()
    const draft: EntryDraft = {
      title: form.title,
      type: form.type,
      date: form.date,
      startTime: form.allDay ? null : form.startTime,
      endTime: form.allDay || !form.endTime ? null : form.endTime,
      repeat,
      rule: task && repeat ? rule : 'FIXED',
      alertTime: form.notify ? alertTime : null,
      notes: form.notes,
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
    <Dialog title={heading} onClose={close}>
      <form onSubmit={submit}>
        <label className="field">
          {text.title}
          <input data-autofocus required maxLength={200} value={form.title} onChange={(e) => set('title', e.target.value)} />
        </label>
        <Segmented
          label={text.type}
          value={form.type}
          onChange={(value) => set('type', value)}
          options={[
            ['TASK', text.task],
            ['REMINDER', text.event],
          ]}
        />
        <div className="group">
          <label className="field">
            {entry && task ? text.nextDueDate : text.date}
            <input type="date" required value={form.date} onChange={(e) => set('date', e.target.value)} />
          </label>
          <label className="check-field">
            <input type="checkbox" checked={form.allDay} onChange={(e) => set('allDay', e.target.checked)} />
            {text.allDay}
          </label>
          {!form.allDay && (
            <div className="pair">
              <label className="field">
                {text.startTime}
                <input type="time" required value={form.startTime} onChange={(e) => set('startTime', e.target.value)} />
              </label>
              <label className="field">
                {text.endTime}
                <input type="time" value={form.endTime} onChange={(e) => set('endTime', e.target.value)} />
              </label>
            </div>
          )}
        </div>
        <div className="group">
          <label className="field">
            {text.repeat}
            <select value={form.choice} onChange={(e) => set('choice', e.target.value as Choice)}>
              <option value="NONE">{text.doesNotRepeat}</option>
              <option value="DAY">{text.everyDay}</option>
              <option value="WEEK">{text.everyWeek}</option>
              <option value="MONTH">{text.everyMonth}</option>
              <option value="YEAR">{text.everyYear}</option>
              <option value="CUSTOM">{text.custom}</option>
            </select>
          </label>
          {form.choice === 'CUSTOM' && (
            <div className="pair">
              <label className="field">
                {text.interval}
                <input type="number" required min={1} max={999} value={form.interval} onChange={(e) => set('interval', e.target.value)} />
              </label>
              <label className="field">
                {text.unit}
                <select value={form.unit} onChange={(e) => set('unit', e.target.value as RepeatUnit)}>
                  <option value="DAY">{text.days}</option>
                  <option value="WEEK">{text.weeks}</option>
                  <option value="MONTH">{text.months}</option>
                  <option value="YEAR">{text.years}</option>
                </select>
              </label>
            </div>
          )}
          {task && repeat && (
            <label className="field">
              {text.nextDate}
              <select value={rule} onChange={(e) => set('rule', e.target.value as NextDateRule)}>
                <option value="FIXED">{text.fixedSchedule}</option>
                <option value="FROM_COMPLETION">{text.afterCompletion}</option>
              </select>
            </label>
          )}
        </div>
        <div className="group">
          <label className="check-field">
            <input type="checkbox" checked={form.notify} onChange={(e) => set('notify', e.target.checked)} />
            {text.notification}
          </label>
          {form.notify && (
            <label className="field">
              {text.notificationTime}
              <input type="time" required value={alertTime} onChange={(e) => set('alertTime', e.target.value)} />
            </label>
          )}
        </div>
        <label className="field">
          {text.notes}
          <textarea maxLength={5000} rows={3} value={form.notes} onChange={(e) => set('notes', e.target.value)} />
        </label>
        {error && <p role="alert" className="error">{error}</p>}
        <div className="actions">
          <span className="spacer" />
          <button type="button" className="button" onClick={close}>{text.cancel}</button>
          <button type="submit" className="button primary" disabled={busy}>{text.save}</button>
        </div>
      </form>
      {discarding && (
        <Confirm
          title={text.unsavedChanges}
          message={text.unsavedChangesMessage}
          cancel={text.keepEditing}
          confirm={text.discard}
          onCancel={() => setDiscarding(false)}
          onConfirm={onClose}
        />
      )}
    </Dialog>
  )
}
