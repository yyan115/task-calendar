import { inMonth, monthOf } from '../format/dates'
import { EntryForm } from '../entry-form/EntryForm'
import { MonthPicker } from '../MonthPicker'
import { ResultDialog } from '../ResultDialog'
import { SettingsDialog } from '../SettingsDialog'
import type { Dialogs } from './useDialogs'

interface Props {
  dialogs: Dialogs
  anchor: string
  today: string
  onSaved: () => void
  onAnchor: (date: string) => void
}

function Picker({ dialogs, anchor, today, onAnchor }: Omit<Props, 'onSaved'>) {
  const choose = (date: string) => {
    dialogs.setPicking(false)
    onAnchor(date)
  }
  return (
    <MonthPicker
      month={monthOf(anchor)}
      today={today}
      onMonth={(next) => choose(inMonth(anchor, next))}
      onDate={choose}
      onClose={() => dialogs.setPicking(false)}
    />
  )
}

export function PlannerDialogs(props: Props) {
  const { dialogs, onSaved } = props
  const { form, result } = dialogs
  const saved = () => {
    dialogs.setForm(null)
    dialogs.setResult(null)
    onSaved()
  }
  return (
    <>
      {form && (
        <EntryForm
          entry={form.detail?.entry}
          date={form.date}
          time={form.time}
          onClose={() => dialogs.setForm(null)}
          onSaved={saved}
        />
      )}
      {dialogs.picking && <Picker {...props} />}
      {dialogs.settings && <SettingsDialog onClose={() => dialogs.setSettings(false)} />}
      {result && <ResultDialog target={result} onClose={() => dialogs.setResult(null)} onSaved={saved} />}
    </>
  )
}
