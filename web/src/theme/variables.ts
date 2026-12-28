// The custom properties that the stylesheet reads.
import { mix } from './colour'
import type { Spec } from './spec'

const BLACK = '#000000'

/** How much of each surface stays on the pure black background, so that the surfaces keep their order. */
const ON_BLACK = { low: 0.45, container: 0.6, high: 0.7, highest: 0.8 }

const errors = {
  light: { error: '#BA1A1A', onError: '#FFFFFF', container: '#FFDAD6', onContainer: '#410002' },
  dark: { error: '#FFB4AB', onError: '#690005', container: '#93000A', onContainer: '#FFDAD6' },
}

/** The surfaces from the page to the highest one. */
function surfaces(spec: Spec, black: boolean) {
  if (!black) {
    const { background, lowest, low, container, high, highest } = spec
    return { background, lowest, low, container, high, highest }
  }
  return {
    background: BLACK,
    lowest: BLACK,
    low: mix(BLACK, spec.low, ON_BLACK.low),
    container: mix(BLACK, spec.container, ON_BLACK.container),
    high: mix(BLACK, spec.high, ON_BLACK.high),
    highest: mix(BLACK, spec.highest, ON_BLACK.highest),
  }
}

function roleVariables(spec: Spec) {
  return {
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
    '--on-quiet': spec.onSurfaceVariant,
    '--today': spec.primary,
    '--on-today': spec.onPrimary,
    '--toast': spec.inverseSurface,
    '--on-toast': spec.inverseOnSurface,
    '--toast-action': spec.inversePrimary,
  }
}

export function themeVariables(spec: Spec, dark: boolean, pureBlack: boolean) {
  const surface = surfaces(spec, dark && pureBlack)
  const error = errors[dark ? 'dark' : 'light']
  return {
    ...roleVariables(spec),
    '--bg': surface.background,
    '--panel': surface.container,
    '--raised': dark ? surface.high : surface.lowest,
    '--field': dark ? surface.low : surface.lowest,
    '--quiet': surface.high,
    '--overdue': error.container,
    '--on-overdue': error.onContainer,
    '--alert': error.error,
    '--on-alert': error.onError,
    '--scrim': 'rgb(0 0 0 / 0.45)',
    '--shadow': dark ? '0 12px 32px rgb(0 0 0 / 0.55)' : '0 12px 32px rgb(15 26 46 / 0.18)',
  }
}
