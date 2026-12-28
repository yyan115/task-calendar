import { text } from '../strings'
import { TimeField } from '../TimeField'
import type { FormState } from './draft'
import type { SetField } from './useEntryForm'

interface Props {
  form: FormState
  set: SetField
  /** A repeating task is edited by its next due date. */
  nextDue: boolean
}

export function TimeSection({ form, set, nextDue }: Props) {
  return (
    <div className="group">
      <label className="field">
        {nextDue ? text.nextDueDate : text.date}
        <input type="date" required value={form.date} onChange={(e) => set('date', e.target.value)} />
      </label>
      <label className="check-field">
        <input type="checkbox" checked={form.allDay} onChange={(e) => set('allDay', e.target.checked)} />
        {text.allDay}
      </label>
      {!form.allDay && (
        <div className="pair">
          <TimeField label={text.startTime} value={form.startTime} onChange={(value) => set('startTime', value)} />
          <TimeField label={text.endTime} value={form.endTime} optional onChange={(value) => set('endTime', value)} />
        </div>
      )}
    </div>
  )
}
