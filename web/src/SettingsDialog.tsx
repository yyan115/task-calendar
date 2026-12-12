import { Dialog } from './Dialog'
import { weekdayName } from './format'
import { Segmented } from './Segmented'
import { Select } from './Select'
import {
  timeFormats,
  updateSettings,
  useSettings,
  weekStarts,
  type TimeFormat,
  type WeekStart,
} from './settings'
import { text } from './strings'
import { paletteNames, palettes, type Mode, type Palette } from './themes'

const modeNames: [Mode, string][] = [
  ['system', text.modeSystem],
  ['light', text.modeLight],
  ['dark', text.modeDark],
]

const timeNames: Record<TimeFormat, string> = { system: text.system, '12': text.format12, '24': text.format24 }

/** The days of 2023, which started on a Sunday, to get the name of a weekday in the language of the page. */
const dayNames: Record<WeekStart, () => string> = {
  system: () => text.system,
  sunday: () => weekdayName('2023-01-01', 'long'),
  monday: () => weekdayName('2023-01-02', 'long'),
  saturday: () => weekdayName('2023-01-07', 'long'),
}

/** The settings of this browser: the look of the page, and how dates and times are written. */
export function SettingsDialog({ onClose }: { onClose: () => void }) {
  const settings = useSettings()
  const dark = document.documentElement.dataset.theme === 'dark'

  return (
    <Dialog title={text.settings} onClose={onClose}>
      <div className="settings">
        <section aria-labelledby="settings-appearance">
          <h3 id="settings-appearance">{text.appearance}</h3>
          <p className="label" aria-hidden="true">{text.theme}</p>
          <Segmented label={text.theme} value={settings.mode} options={modeNames} onChange={(mode) => updateSettings({ mode })} />
          <fieldset className="palettes">
            <legend className="label">{text.colours}</legend>
            {paletteNames.map((name: Palette) => {
              const colours = palettes[name][dark ? 'dark' : 'light']
              return (
                <label key={name} className="palette">
                  <input
                    type="radio"
                    name="palette"
                    checked={settings.palette === name}
                    onChange={() => updateSettings({ palette: name })}
                  />
                  <span className="swatches" aria-hidden="true">
                    {[colours.primary, colours.event, colours.primaryContainer].map((colour) => (
                      <span key={colour} style={{ background: colour }} />
                    ))}
                  </span>
                  <span>{text[name]}</span>
                </label>
              )
            })}
          </fieldset>
          <label className="check-field">
            <input type="checkbox" checked={settings.pureBlack} onChange={(e) => updateSettings({ pureBlack: e.target.checked })} />
            <span>
              {text.pureBlack}
              <small>{text.pureBlackText}</small>
            </span>
          </label>
        </section>
        <section aria-labelledby="settings-time">
          <h3 id="settings-time">{text.dateAndTime}</h3>
          <p className="label" aria-hidden="true">{text.timeFormat}</p>
          <Segmented
            label={text.timeFormat}
            value={settings.time}
            options={timeFormats.map((value) => [value, timeNames[value]] as [TimeFormat, string])}
            onChange={(time) => updateSettings({ time })}
          />
          <label className="field">
            {text.weekStart}
            <Select value={settings.weekStart} onChange={(e) => updateSettings({ weekStart: e.target.value as WeekStart })}>
              {weekStarts.map((value) => (
                <option key={value} value={value}>{dayNames[value]()}</option>
              ))}
            </Select>
          </label>
        </section>
      </div>
    </Dialog>
  )
}
