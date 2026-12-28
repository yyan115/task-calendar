import { Dialog } from './Dialog'
import { AppearanceSettings } from './settings-dialog/AppearanceSettings'
import { DeviceSettings } from './settings-dialog/DeviceSettings'
import { TimeSettings } from './settings-dialog/TimeSettings'
import { useSettings } from './settings'
import { text } from './strings'

/** The settings of this browser, its look and formats, and the devices signed in to the server. */
export function SettingsDialog({ onClose }: { onClose: () => void }) {
  const settings = useSettings()
  return (
    <Dialog title={text.settings} onClose={onClose}>
      <div className="settings">
        <AppearanceSettings settings={settings} />
        <TimeSettings settings={settings} />
        <DeviceSettings />
      </div>
    </Dialog>
  )
}
