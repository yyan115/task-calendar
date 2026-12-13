// Every colour of the page is chosen here. The values are the ones of the phone app
// (android/.../ui/theme/Palettes.kt), and scripts/check-colours.py fails when they differ.

export type Mode = 'system' | 'light' | 'dark'
export type Palette = 'navy' | 'indigo' | 'forest' | 'rose' | 'graphite'

export interface Appearance {
  mode: Mode
  palette: Palette
  pureBlack: boolean
}

/** The colour roles of a palette in one of light and dark. */
export interface Spec {
  primary: string
  onPrimary: string
  primaryContainer: string
  onPrimaryContainer: string
  secondary: string
  onSecondary: string
  secondaryContainer: string
  onSecondaryContainer: string
  /** The colour of events. Tasks use the primary colour. */
  event: string
  onEvent: string
  eventContainer: string
  onEventContainer: string
  /** From the page to the highest surface. */
  background: string
  lowest: string
  low: string
  container: string
  high: string
  highest: string
  onSurface: string
  onSurfaceVariant: string
  outline: string
  outlineVariant: string
  inverseSurface: string
  inverseOnSurface: string
  inversePrimary: string
}

export const palettes: Record<Palette, { light: Spec; dark: Spec }> = {
  navy: {
    light: {
      primary: '#006B60',
      onPrimary: '#FFFFFF',
      primaryContainer: '#9EF2E4',
      onPrimaryContainer: '#00201C',
      secondary: '#4A635E',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#CCE8E2',
      onSecondaryContainer: '#05201C',
      event: '#2556C7',
      onEvent: '#FFFFFF',
      eventContainer: '#DBE1FF',
      onEventContainer: '#00174B',
      background: '#F9F9FF',
      lowest: '#FFFFFF',
      low: '#F3F3FA',
      container: '#EDEDF4',
      high: '#E8E7EE',
      highest: '#E2E2E9',
      onSurface: '#1A1B20',
      onSurfaceVariant: '#44474F',
      outline: '#74777F',
      outlineVariant: '#C4C6D0',
      inverseSurface: '#2F3036',
      inverseOnSurface: '#F0F0F7',
      inversePrimary: '#82D5C8',
    },
    dark: {
      primary: '#82D5C8',
      onPrimary: '#003731',
      primaryContainer: '#005048',
      onPrimaryContainer: '#9EF2E4',
      secondary: '#B1CCC6',
      onSecondary: '#1C3531',
      secondaryContainer: '#334B47',
      onSecondaryContainer: '#CCE8E2',
      event: '#B4C5FF',
      onEvent: '#002A77',
      eventContainer: '#003EA7',
      onEventContainer: '#DBE1FF',
      background: '#0C1322',
      lowest: '#070E1C',
      low: '#141B2A',
      container: '#18202F',
      high: '#232A39',
      highest: '#2E3545',
      onSurface: '#E2E2E9',
      onSurfaceVariant: '#C4C6D0',
      outline: '#8891A7',
      outlineVariant: '#3E475A',
      inverseSurface: '#E2E2E9',
      inverseOnSurface: '#2F3036',
      inversePrimary: '#006B60',
    },
  },
  indigo: {
    light: {
      primary: '#5A5892',
      onPrimary: '#FFFFFF',
      primaryContainer: '#E2DFFF',
      onPrimaryContainer: '#16134A',
      secondary: '#5E5C71',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#E3E0F9',
      onSecondaryContainer: '#1A1A2C',
      event: '#006A63',
      onEvent: '#FFFFFF',
      eventContainer: '#72F7EA',
      onEventContainer: '#00201D',
      background: '#F9F9FF',
      lowest: '#FFFFFF',
      low: '#F3F3FA',
      container: '#EDEDF4',
      high: '#E7E8EE',
      highest: '#E1E2E9',
      onSurface: '#191C20',
      onSurfaceVariant: '#43474E',
      outline: '#74777F',
      outlineVariant: '#C4C6CF',
      inverseSurface: '#2E3035',
      inverseOnSurface: '#F0F0F7',
      inversePrimary: '#C3C0FF',
    },
    dark: {
      primary: '#C3C0FF',
      onPrimary: '#2B2A60',
      primaryContainer: '#424178',
      onPrimaryContainer: '#E2DFFF',
      secondary: '#C7C4DD',
      onSecondary: '#2F2E42',
      secondaryContainer: '#464559',
      onSecondaryContainer: '#E3E0F9',
      event: '#51DBCE',
      onEvent: '#003733',
      eventContainer: '#00504A',
      onEventContainer: '#72F7EA',
      background: '#111318',
      lowest: '#0C0E13',
      low: '#191C20',
      container: '#1D2024',
      high: '#282A2F',
      highest: '#33353A',
      onSurface: '#E1E2E9',
      onSurfaceVariant: '#C4C6CF',
      outline: '#8E9199',
      outlineVariant: '#43474E',
      inverseSurface: '#E1E2E9',
      inverseOnSurface: '#2E3035',
      inversePrimary: '#5A5892',
    },
  },
  forest: {
    light: {
      primary: '#316A42',
      onPrimary: '#FFFFFF',
      primaryContainer: '#B3F1BE',
      onPrimaryContainer: '#00210C',
      secondary: '#506352',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#D3E8D3',
      onSecondaryContainer: '#0E1F12',
      event: '#006494',
      onEvent: '#FFFFFF',
      eventContainer: '#CBE6FF',
      onEventContainer: '#001E30',
      background: '#F5FBF5',
      lowest: '#FFFFFF',
      low: '#F0F5EF',
      container: '#EAEFE9',
      high: '#E4EAE4',
      highest: '#DEE4DE',
      onSurface: '#171D19',
      onSurfaceVariant: '#404943',
      outline: '#707973',
      outlineVariant: '#C0C9C1',
      inverseSurface: '#2C322E',
      inverseOnSurface: '#EDF2EC',
      inversePrimary: '#98D4A4',
    },
    dark: {
      primary: '#98D4A4',
      onPrimary: '#003919',
      primaryContainer: '#16512C',
      onPrimaryContainer: '#B3F1BE',
      secondary: '#B7CCB7',
      onSecondary: '#233426',
      secondaryContainer: '#394B3B',
      onSecondaryContainer: '#D3E8D3',
      event: '#8FCDFF',
      onEvent: '#00344F',
      eventContainer: '#004B71',
      onEventContainer: '#CBE6FF',
      background: '#0E1511',
      lowest: '#09100C',
      low: '#161D19',
      container: '#1A211D',
      high: '#252C27',
      highest: '#2F3632',
      onSurface: '#DEE4DE',
      onSurfaceVariant: '#C0C9C1',
      outline: '#89938B',
      outlineVariant: '#3F4943',
      inverseSurface: '#DEE4DE',
      inverseOnSurface: '#2C322E',
      inversePrimary: '#316A42',
    },
  },
  rose: {
    light: {
      primary: '#8E4957',
      onPrimary: '#FFFFFF',
      primaryContainer: '#FFD9DE',
      onPrimaryContainer: '#3B0716',
      secondary: '#75565B',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#FFD9DE',
      onSecondaryContainer: '#2C1519',
      event: '#00696E',
      onEvent: '#FFFFFF',
      eventContainer: '#6FF6FF',
      onEventContainer: '#002022',
      background: '#FFF8F8',
      lowest: '#FFFFFF',
      low: '#FFF0F4',
      container: '#F9EAEE',
      high: '#F4E4E9',
      highest: '#EEDFE3',
      onSurface: '#21191D',
      onSurfaceVariant: '#504348',
      outline: '#827379',
      outlineVariant: '#D4C2C8',
      inverseSurface: '#372E31',
      inverseOnSurface: '#FCEDF1',
      inversePrimary: '#FFB2BE',
    },
    dark: {
      primary: '#FFB2BE',
      onPrimary: '#561D2A',
      primaryContainer: '#713340',
      onPrimaryContainer: '#FFD9DE',
      secondary: '#E4BDC2',
      onSecondary: '#43292E',
      secondaryContainer: '#5C3F44',
      onSecondaryContainer: '#FFD9DE',
      event: '#4CD9E2',
      onEvent: '#00373A',
      eventContainer: '#004F53',
      onEventContainer: '#6FF6FF',
      background: '#191114',
      lowest: '#130C0F',
      low: '#21191D',
      container: '#251D21',
      high: '#30282B',
      highest: '#3B3236',
      onSurface: '#EEDFE3',
      onSurfaceVariant: '#D4C2C8',
      outline: '#9D8D92',
      outlineVariant: '#504348',
      inverseSurface: '#EEDFE3',
      inverseOnSurface: '#372E31',
      inversePrimary: '#8E4957',
    },
  },
  graphite: {
    light: {
      primary: '#595E6C',
      onPrimary: '#FFFFFF',
      primaryContainer: '#DEE2F2',
      onPrimaryContainer: '#161B27',
      secondary: '#5C5E66',
      onSecondary: '#FFFFFF',
      secondaryContainer: '#E1E2EC',
      onSecondaryContainer: '#191B22',
      event: '#545F71',
      onEvent: '#FFFFFF',
      eventContainer: '#D8E3F8',
      onEventContainer: '#111C2B',
      background: '#FBF9FA',
      lowest: '#FFFFFF',
      low: '#F5F3F4',
      container: '#F0EDEE',
      high: '#EAE7E9',
      highest: '#E4E2E3',
      onSurface: '#1B1B1D',
      onSurfaceVariant: '#474648',
      outline: '#787778',
      outlineVariant: '#C8C6C7',
      inverseSurface: '#303031',
      inverseOnSurface: '#F3F0F1',
      inversePrimary: '#C2C6D6',
    },
    dark: {
      primary: '#C2C6D6',
      onPrimary: '#2B303C',
      primaryContainer: '#424753',
      onPrimaryContainer: '#DEE2F2',
      secondary: '#C4C6D0',
      onSecondary: '#2E3038',
      secondaryContainer: '#44474F',
      onSecondaryContainer: '#E1E2EC',
      event: '#BCC7DC',
      onEvent: '#273141',
      eventContainer: '#3D4758',
      onEventContainer: '#D8E3F8',
      background: '#131314',
      lowest: '#0E0E0F',
      low: '#1B1B1D',
      container: '#1F1F21',
      high: '#2A2A2B',
      highest: '#353536',
      onSurface: '#E4E2E3',
      onSurfaceVariant: '#C8C6C7',
      outline: '#919092',
      outlineVariant: '#474648',
      inverseSurface: '#E4E2E3',
      inverseOnSurface: '#303031',
      inversePrimary: '#595E6C',
    },
  },
}

export const paletteNames = Object.keys(palettes) as Palette[]

export const defaultAppearance: Appearance = { mode: 'system', palette: 'navy', pureBlack: false }

const channel = (hex: string, index: number) => parseInt(hex.slice(1 + index * 2, 3 + index * 2), 16)

const linear = (value: number) => {
  const scaled = value / 255
  return scaled <= 0.04045 ? scaled / 12.92 : ((scaled + 0.055) / 1.055) ** 2.4
}

export const luminance = (hex: string) =>
  0.2126 * linear(channel(hex, 0)) + 0.7152 * linear(channel(hex, 1)) + 0.0722 * linear(channel(hex, 2))

/** WCAG contrast ratio of two colours. 4.5 is the limit for text. */
export function contrast(first: string, second: string) {
  const a = luminance(first)
  const b = luminance(second)
  return (Math.max(a, b) + 0.05) / (Math.min(a, b) + 0.05)
}

/** [amount] of [to] on top of [from]. */
function mix(from: string, to: string, amount: number) {
  const part = (index: number) =>
    Math.round(channel(from, index) + (channel(to, index) - channel(from, index)) * amount)
      .toString(16)
      .padStart(2, '0')
  return `#${part(0)}${part(1)}${part(2)}`.toUpperCase()
}

const errors = {
  light: { error: '#BA1A1A', onError: '#FFFFFF', container: '#FFDAD6', onContainer: '#410002' },
  dark: { error: '#FFB4AB', onError: '#690005', container: '#93000A', onContainer: '#FFDAD6' },
}

/** The surfaces from the page to the highest one. On black they keep their order, a little closer to black. */
function surfaces(spec: Spec, dark: boolean, pureBlack: boolean) {
  if (!(dark && pureBlack)) {
    return { background: spec.background, lowest: spec.lowest, low: spec.low, container: spec.container, high: spec.high, highest: spec.highest }
  }
  const black = '#000000'
  return {
    background: black,
    lowest: black,
    low: mix(black, spec.low, 0.45),
    container: mix(black, spec.container, 0.6),
    high: mix(black, spec.high, 0.7),
    highest: mix(black, spec.highest, 0.8),
  }
}

export const isDark = (mode: Mode, systemDark: boolean) => (mode === 'system' ? systemDark : mode === 'dark')

/** The custom properties that the stylesheet reads. */
export function variables(appearance: Appearance, dark: boolean): Record<string, string> {
  const spec = palettes[appearance.palette][dark ? 'dark' : 'light']
  const surface = surfaces(spec, dark, appearance.pureBlack)
  const error = errors[dark ? 'dark' : 'light']
  return {
    '--bg': surface.background,
    '--panel': surface.container,
    '--raised': dark ? surface.high : surface.lowest,
    '--field': dark ? surface.low : surface.lowest,
    '--text': spec.onSurface,
    '--muted': spec.onSurfaceVariant,
    '--faint': spec.outline,
    '--line': spec.outlineVariant,
    '--accent': spec.primary,
    '--on-accent': spec.onPrimary,
    '--task': spec.primaryContainer,
    '--on-task': spec.onPrimaryContainer,
    '--selected': spec.secondaryContainer,
    '--on-selected': spec.onSecondaryContainer,
    '--event': spec.eventContainer,
    '--on-event': spec.onEventContainer,
    '--event-dot': spec.event,
    '--overdue': error.container,
    '--on-overdue': error.onContainer,
    '--quiet': surface.high,
    '--on-quiet': spec.onSurfaceVariant,
    '--alert': error.error,
    '--on-alert': error.onError,
    '--today': spec.primary,
    '--on-today': spec.onPrimary,
    '--toast': spec.inverseSurface,
    '--on-toast': spec.inverseOnSurface,
    '--toast-action': spec.inversePrimary,
    '--scrim': 'rgb(0 0 0 / 0.45)',
    '--shadow': dark ? '0 12px 32px rgb(0 0 0 / 0.55)' : '0 12px 32px rgb(15 26 46 / 0.18)',
  }
}

const cacheKey = 'task-calendar.background'

/** Puts the theme on the page, and remembers the background so that the next load starts with it. */
export function applyTheme(appearance: Appearance, systemDark: boolean) {
  const dark = isDark(appearance.mode, systemDark)
  const values = variables(appearance, dark)
  const root = document.documentElement
  for (const [name, value] of Object.entries(values)) root.style.setProperty(name, value)
  root.style.colorScheme = dark ? 'dark' : 'light'
  root.style.background = values['--bg']
  root.dataset.theme = dark ? 'dark' : 'light'
  document.querySelector('meta[name="theme-color"]')?.setAttribute('content', values['--bg'])
  try {
    localStorage.setItem(cacheKey, values['--bg'])
  } catch {
    // Storage may be blocked. The theme still applies.
  }
}
