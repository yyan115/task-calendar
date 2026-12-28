import { Segmented } from '../Segmented'
import { updateSettings, type Settings } from '../settings'
import { text } from '../strings'
import { paletteNames, palettes, type Mode, type Palette } from '../themes'

const modeNames: [Mode, string][] = [
  ['system', text.modeSystem],
  ['light', text.modeLight],
  ['dark', text.modeDark],
]

function Swatch({ name, checked }: { name: Palette; checked: boolean }) {
  const dark = document.documentElement.dataset['theme'] === 'dark'
  const colours = palettes[name][dark ? 'dark' : 'light']
  return (
    <label className="palette">
      <input type="radio" name="palette" checked={checked} onChange={() => updateSettings({ palette: name })} />
      <span className="swatches" aria-hidden="true">
        {[colours.primary, colours.event, colours.primaryContainer].map((colour) => (
          <span key={colour} style={{ background: colour }} />
        ))}
      </span>
      <span>{text[name]}</span>
    </label>
  )
}

function PureBlack({ checked }: { checked: boolean }) {
  return (
    <label className="check-field">
      <input type="checkbox" checked={checked} onChange={(e) => updateSettings({ pureBlack: e.target.checked })} />
      <span>
        {text.pureBlack}
        <small>{text.pureBlackText}</small>
      </span>
    </label>
  )
}

export function AppearanceSettings({ settings }: { settings: Settings }) {
  return (
    <section aria-labelledby="settings-appearance">
      <h3 id="settings-appearance">{text.appearance}</h3>
      <p className="label" aria-hidden="true">
        {text.theme}
      </p>
      <Segmented label={text.theme} value={settings.mode} options={modeNames} onChange={(mode) => updateSettings({ mode })} />
      <fieldset className="palettes">
        <legend className="label">{text.colours}</legend>
        {paletteNames.map((name) => (
          <Swatch key={name} name={name} checked={settings.palette === name} />
        ))}
      </fieldset>
      <PureBlack checked={settings.pureBlack} />
    </section>
  )
}
