// Every colour of the page is chosen here and in theme/. The palettes hold the values of the phone app
// (android/.../ui/theme/Palettes.kt), and scripts/check-colours.py fails when they differ.
import { forest } from './theme/palettes/forest'
import { graphite } from './theme/palettes/graphite'
import { indigo } from './theme/palettes/indigo'
import { navy } from './theme/palettes/navy'
import { rose } from './theme/palettes/rose'
import type { PaletteSpec } from './theme/spec'
import { themeVariables } from './theme/variables'

export { contrast, luminance } from './theme/colour'

export type Mode = 'system' | 'light' | 'dark'

export const palettes = { navy, indigo, forest, rose, graphite } satisfies Record<string, PaletteSpec>

export type Palette = keyof typeof palettes

export const paletteNames = Object.keys(palettes) as Palette[]

export interface Appearance {
  mode: Mode
  palette: Palette
  pureBlack: boolean
}

export const defaultAppearance: Appearance = { mode: 'system', palette: 'navy', pureBlack: false }

export const isDark = (mode: Mode, systemDark: boolean) => (mode === 'system' ? systemDark : mode === 'dark')

export const variables = (appearance: Appearance, dark: boolean) =>
  themeVariables(palettes[appearance.palette][dark ? 'dark' : 'light'], dark, appearance.pureBlack)

const cacheKey = 'task-calendar.background'

/** Puts the theme on the page, and remembers the background so that the next load starts with it. */
export function applyTheme(appearance: Appearance, systemDark: boolean): void {
  const dark = isDark(appearance.mode, systemDark)
  const values = variables(appearance, dark)
  const root = document.documentElement
  for (const [name, value] of Object.entries(values)) root.style.setProperty(name, value)
  root.style.colorScheme = dark ? 'dark' : 'light'
  root.style.background = values['--bg']
  root.dataset['theme'] = dark ? 'dark' : 'light'
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', values['--bg'])
  try {
    localStorage.setItem(cacheKey, values['--bg'])
  } catch {
    // Storage may be blocked. The theme still applies.
  }
}
