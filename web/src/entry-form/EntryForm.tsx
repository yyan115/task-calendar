import { useState } from 'react'
import { Confirm, Dialog } from '../Dialog'
import { Segmented } from '../Segmented'
import { text } from '../strings'
import { TimeField } from '../TimeField'
import type { Entry } from '../types'
import { alertTimeOf, headingOf, type FormState } from './draft'
import { RepeatSection } from './RepeatSection'
import { TimeSection } from './TimeSection'
import { useEntryForm, type SetField } from './useEntryForm'

const MAX_TITLE = 200
const MAX_NOTES = 5000
const NOTES_ROWS = 3

interface Props {
  entry?: Entry | undefined
  /** Date shown in the form: the next due date, or the selected day for a new entry. */
  date: string
  /** The start time of a new entry, when it was started from a place on the hours. */
  time?: string | undefined
  onClose: () => void
  onSaved: () => void
}

function ReminderSection({ form, set }: { form: FormState; set: SetField }) {
  return (
    <div className="group">
      <label className="check-field">
        <input type="checkbox" checked={form.notify} onChange={(e) => set('notify', e.target.checked)} />
        {text.reminder}
      </label>
      {form.notify && (
        <TimeField label={text.reminderTime} value={alertTimeOf(form)} onChange={(v) => set('alertTime', v)} />
      )}
    </div>
  )
}

function TitleAndType({ form, set }: { form: FormState; set: SetField }) {
  return (
    <>
      <label className="field">
        {text.title}
        <input
          data-autofocus
          required
          maxLength={MAX_TITLE}
          value={form.title}
          onChange={(e) => set('title', e.target.value)}
        />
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
    </>
  )
}

function Buttons({ busy, onCancel }: { busy: boolean; onCancel: () => void }) {
  return (
    <div className="actions">
      <span className="spacer" />
      <button type="button" className="button" onClick={onCancel}>
        {text.cancel}
      </button>
      <button type="submit" className="button primary" disabled={busy}>
        {text.save}
      </button>
    </div>
  )
}

export function EntryForm({ entry, date, time, onClose, onSaved }: Props) {
  const { form, set, error, busy, dirty, submit } = useEntryForm(entry, date, time, onSaved)
  const [discarding, setDiscarding] = useState(false)
  const close = () => {
    if (dirty) setDiscarding(true)
    else onClose()
  }
  const nextDue = Boolean(entry?.repeat) && form.type === 'TASK'

  return (
    <Dialog title={headingOf(form.type, entry !== undefined)} onClose={close}>
      <form onSubmit={submit}>
        <TitleAndType form={form} set={set} />
        <TimeSection form={form} set={set} nextDue={nextDue} />
        <RepeatSection form={form} set={set} />
        <ReminderSection form={form} set={set} />
        <label className="field">
          {text.notes}
          <textarea
            maxLength={MAX_NOTES}
            rows={NOTES_ROWS}
            value={form.notes}
            onChange={(e) => set('notes', e.target.value)}
          />
        </label>
        {error && (
          <p role="alert" className="error">
            {error}
          </p>
        )}
        <Buttons busy={busy} onCancel={close} />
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
