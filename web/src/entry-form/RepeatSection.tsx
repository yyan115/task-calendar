import { Select } from '../Select'
import { text } from '../strings'
import type { NextDateRule, RepeatUnit } from '../types'
import { repeatOf, ruleOf, type Choice, type FormState } from './draft'
import type { SetField } from './useEntryForm'

const MAX_INTERVAL = 999

const choices: [Choice, string][] = [
  ['NONE', text.never],
  ['DAY', text.everyDay],
  ['WEEK', text.everyWeek],
  ['MONTH', text.everyMonth],
  ['YEAR', text.everyYear],
  ['CUSTOM', text.custom],
]

const units: [RepeatUnit, string][] = [
  ['DAY', text.days],
  ['WEEK', text.weeks],
  ['MONTH', text.months],
  ['YEAR', text.years],
]

const rules: [NextDateRule, string][] = [
  ['FIXED', text.fixedSchedule],
  ['FROM_COMPLETION', text.afterCompletion],
]

interface ChoiceFieldProps<T extends string> {
  label: string
  value: T
  options: [T, string][]
  onChange: (value: T) => void
}

function ChoiceField<T extends string>({ label, value, options, onChange }: ChoiceFieldProps<T>) {
  const choose = (chosen: string) => {
    const found = options.find(([option]) => option === chosen)
    if (found) onChange(found[0])
  }
  return (
    <label className="field">
      {label}
      <Select value={value} onChange={(e) => choose(e.target.value)}>
        {options.map(([option, title]) => (
          <option key={option} value={option}>
            {title}
          </option>
        ))}
      </Select>
    </label>
  )
}

function CustomInterval({ form, set }: { form: FormState; set: SetField }) {
  return (
    <div className="pair">
      <label className="field">
        {text.interval}
        <input
          type="number"
          required
          min={1}
          max={MAX_INTERVAL}
          value={form.interval}
          onChange={(e) => set('interval', e.target.value)}
        />
      </label>
      <ChoiceField label={text.unit} value={form.unit} options={units} onChange={(value) => set('unit', value)} />
    </div>
  )
}

export function RepeatSection({ form, set }: { form: FormState; set: SetField }) {
  return (
    <div className="group">
      <ChoiceField label={text.repeat} value={form.choice} options={choices} onChange={(v) => set('choice', v)} />
      {form.choice === 'CUSTOM' && <CustomInterval form={form} set={set} />}
      {form.type === 'TASK' && repeatOf(form) && (
        <ChoiceField label={text.nextDate} value={ruleOf(form)} options={rules} onChange={(v) => set('rule', v)} />
      )}
    </div>
  )
}
