import { Dialog } from './Dialog'
import { AppearanceSettings } from './settings-dialog/AppearanceSettings'
import { TimeSettings } from './settings-dialog/TimeSettings'
import { useSettings } from './settings'
import { text } from './strings'

/** The settings of this browser: the look of the page, and how dates and times are written. */
export function SettingsDialog({ onClose }: { onClose: () => void }) {
  const settings = useSettings()
  return (
    <Dialog title={text.settings} onClose={onClose}>
      <div className="settings">
        <AppearanceSettings settings={settings} />
        <TimeSettings settings={settings} />
      </div>
    </Dialog>
  )
}
