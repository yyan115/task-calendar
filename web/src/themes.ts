// Every colour of the page is chosen here. The values are the ones of the phone app
// (android/.../ui/theme/Palettes.kt), and scripts/check-colours.py fails when they differ.

export type Mode = 'system' | 'light' | 'dark'
export type Palette = 'navy' | 'indigo' | 'forest' | 'rose' | 'graphite'

export interface Appearance {
  mode: Mode
  palette: Palette
  pureBlack: boolean
}

/** What a palette chooses for one of light and dark. The rest follows from it. */
export interface Spec {
  primary: string
  primaryContainer: string
  onPrimaryContainer: string
  /** The colour of events. Tasks use the primary colour. */
  event: string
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
  today: string
}

export const palettes: Record<Palette, { light: Spec; dark: Spec }> = {
  navy: {
    light: {
      primary: '#0A6F64',
      primaryContainer: '#CDF3EC',
      onPrimaryContainer: '#053B35',
      event: '#2456C7',
      eventContainer: '#DCE7FF',
      onEventContainer: '#112E6E',
      background: '#F4F7FB',
      lowest: '#FFFFFF',
      low: '#FAFBFE',
      container: '#EFF3F9',
      high: '#E8EDF5',
      highest: '#E0E7F1',
      onSurface: '#0F1A2E',
      onSurfaceVariant: '#4B5B75',
      outline: '#75839B',
      outlineVariant: '#D7DFEB',
      today: '#D4700A',
    },
    dark: {
      primary: '#2DD4BF',
      primaryContainer: '#0F3F3A',
      onPrimaryContainer: '#BFF5EC',
      event: '#8DB6FF',
      eventContainer: '#1B3562',
      onEventContainer: '#D5E3FF',
      background: '#0B1220',
      lowest: '#080D18',
      low: '#0F1729',
      container: '#131C31',
      high: '#19243D',
      highest: '#202D4A',
      onSurface: '#E6ECF5',
      onSurfaceVariant: '#9DAEC7',
      outline: '#6E7F99',
      outlineVariant: '#223052',
      today: '#FBBF24',
    },
  },
  indigo: {
    light: {
      primary: '#4F46E5',
      primaryContainer: '#E0E7FF',
      onPrimaryContainer: '#312E81',
      event: '#0F766E',
      eventContainer: '#CCFBF1',
      onEventContainer: '#115E59',
      background: '#FFFFFF',
      lowest: '#FFFFFF',
      low: '#F9FAFB',
      container: '#F5F6F9',
      high: '#F0F1F5',
      highest: '#EAECF1',
      onSurface: '#111827',
      onSurfaceVariant: '#4B5563',
      outline: '#6B7280',
      outlineVariant: '#E5E7EB',
      today: '#D4700A',
    },
    dark: {
      primary: '#A5B4FC',
      primaryContainer: '#3730A3',
      onPrimaryContainer: '#E0E7FF',
      event: '#5EEAD4',
      eventContainer: '#134E4A',
      onEventContainer: '#CCFBF1',
      background: '#0E1014',
      lowest: '#0B0D10',
      low: '#14171D',
      container: '#181B22',
      high: '#1E222A',
      highest: '#252A33',
      onSurface: '#E5E7EB',
      onSurfaceVariant: '#A8AFBB',
      outline: '#7C8494',
      outlineVariant: '#262B34',
      today: '#FBBF24',
    },
  },
  forest: {
    light: {
      primary: '#1F6B3B',
      primaryContainer: '#D3F0DC',
      onPrimaryContainer: '#0A3A1D',
      event: '#2B6A94',
      eventContainer: '#D9EBF8',
      onEventContainer: '#0E3753',
      background: '#F5F8F4',
      lowest: '#FFFFFF',
      low: '#FAFCF9',
      container: '#F0F4EE',
      high: '#E9EFE6',
      highest: '#E2E9DE',
      onSurface: '#14201A',
      onSurfaceVariant: '#4C5E52',
      outline: '#7A8B7F',
      outlineVariant: '#DAE3D7',
      today: '#D4700A',
    },
    dark: {
      primary: '#86DDA1',
      primaryContainer: '#14452A',
      onPrimaryContainer: '#C9F2D6',
      event: '#86BEE6',
      eventContainer: '#17405E',
      onEventContainer: '#D3E9F8',
      background: '#0D1410',
      lowest: '#090F0C',
      low: '#121A15',
      container: '#161F19',
      high: '#1C2720',
      highest: '#243128',
      onSurface: '#E4EBE6',
      onSurfaceVariant: '#9BAFA1',
      outline: '#6C8073',
      outlineVariant: '#26342B',
      today: '#FBBF24',
    },
  },
  rose: {
    light: {
      primary: '#B3224F',
      primaryContainer: '#FFD9E3',
      onPrimaryContainer: '#5C0B25',
      event: '#0F7A80',
      eventContainer: '#CFF1F2',
      onEventContainer: '#053F43',
      background: '#FBF6F7',
      lowest: '#FFFFFF',
      low: '#FDF9FA',
      container: '#F7F0F2',
      high: '#F1E8EB',
      highest: '#EBDFE3',
      onSurface: '#26151B',
      onSurfaceVariant: '#6B4D57',
      outline: '#957982',
      outlineVariant: '#E8D9DE',
      today: '#D4700A',
    },
    dark: {
      primary: '#F7A1BD',
      primaryContainer: '#5E1830',
      onPrimaryContainer: '#FFD9E3',
      event: '#6FD0D6',
      eventContainer: '#0F4A4E',
      onEventContainer: '#CDF4F6',
      background: '#150E11',
      lowest: '#100A0C',
      low: '#1B1216',
      container: '#20161B',
      high: '#281C22',
      highest: '#31242B',
      onSurface: '#F1E4E8',
      onSurfaceVariant: '#BFA3AD',
      outline: '#8A6E78',
      outlineVariant: '#3A2A31',
      today: '#FBBF24',
    },
  },
  graphite: {
    light: {
      primary: '#2A2E38',
      primaryContainer: '#E3E5EA',
      onPrimaryContainer: '#1B1E26',
      event: '#4D6A94',
      eventContainer: '#DDE5F2',
      onEventContainer: '#1C2E4A',
      background: '#F6F6F7',
      lowest: '#FFFFFF',
      low: '#FAFAFB',
      container: '#F1F1F3',
      high: '#EBEBEE',
      highest: '#E4E4E8',
      onSurface: '#17181B',
      onSurfaceVariant: '#55575E',
      outline: '#82858D',
      outlineVariant: '#DEDEE2',
      today: '#D4700A',
    },
    dark: {
      primary: '#DADDE4',
      primaryContainer: '#343842',
      onPrimaryContainer: '#ECEEF2',
      event: '#9DB6DC',
      eventContainer: '#2A3F5F',
      onEventContainer: '#DCE6F5',
      background: '#101113',
      lowest: '#0B0C0D',
      low: '#151618',
      container: '#1A1B1E',
      high: '#212226',
      highest: '#292B30',
      onSurface: '#E8E9EC',
      onSurfaceVariant: '#A3A6AE',
      outline: '#767A83',
      outlineVariant: '#2B2D33',
      today: '#FBBF24',
    },
  },
}

export const paletteNames = Object.keys(palettes) as Palette[]

export const defaultAppearance: Appearance = { mode: 'system', palette: 'navy', pureBlack: false }

/** Text on a coloured background: the one of near black and white that is easier to read. */
const ink = '#0E1218'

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

export const onColor = (background: string) => (contrast(background, ink) >= contrast(background, '#FFFFFF') ? ink : '#FFFFFF')

/** [amount] of [to] on top of [from]. */
function mix(from: string, to: string, amount: number) {
  const part = (index: number) =>
    Math.round(channel(from, index) + (channel(to, index) - channel(from, index)) * amount)
      .toString(16)
      .padStart(2, '0')
  return `#${part(0)}${part(1)}${part(2)}`.toUpperCase()
}

const errors = {
  light: { error: '#B42318', onError: '#FFFFFF', container: '#FDE3E1', onContainer: '#7A130B' },
  dark: { error: '#FF9B90', onError: '#4A0D08', container: '#5E1B16', onContainer: '#FFD9D5' },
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
    '--on-accent': onColor(spec.primary),
    '--task': spec.primaryContainer,
    '--on-task': spec.onPrimaryContainer,
    '--event': spec.eventContainer,
    '--on-event': spec.onEventContainer,
    '--event-dot': spec.event,
    '--overdue': error.container,
    '--on-overdue': error.onContainer,
    '--quiet': surface.high,
    '--on-quiet': spec.onSurfaceVariant,
    '--alert': error.error,
    '--on-alert': error.onError,
    '--today': spec.today,
    '--on-today': onColor(spec.today),
    '--scrim': 'rgb(0 0 0 / 0.45)',
    '--shadow': dark ? '0 12px 32px rgb(0 0 0 / 0.55)' : '0 12px 32px rgb(15 26 46 / 0.18)',
    '--shadow-small': dark ? '0 1px 4px rgb(0 0 0 / 0.5)' : '0 1px 4px rgb(15 26 46 / 0.16)',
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
