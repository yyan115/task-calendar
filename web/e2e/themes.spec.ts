import { expect, test } from '@playwright/test'
import { contrast, isDark, paletteNames, variables, type Appearance } from '../src/themes'

// The same limits as the ThemeTest of the phone app: every palette, light, dark and black, keeps the text readable.

test('every palette is readable in light, dark and black', () => {
  const problems: string[] = []
  const need = (label: string, minimum: number, foreground: string, background: string) => {
    const ratio = contrast(foreground, background)
    if (ratio < minimum) problems.push(`${label}: ${ratio.toFixed(2)} is under ${minimum}`)
  }
  for (const palette of paletteNames) {
    for (const [mode, pureBlack] of [['light', false], ['dark', false], ['dark', true]] as const) {
      const appearance: Appearance = { mode, palette, pureBlack }
      const dark = isDark(mode, false)
      const v = variables(appearance, dark)
      const name = `${palette} ${mode}${pureBlack ? ' black' : ''}`
      for (const surface of [v['--bg'], v['--panel'], v['--raised'], v['--field'], v['--quiet']]) {
        need(`${name} text on ${surface}`, 4.5, v['--text'], surface)
        need(`${name} secondary text on ${surface}`, 4.5, v['--muted'], surface)
      }
      for (const surface of [v['--bg'], v['--panel'], v['--raised']]) {
        need(`${name} accent on ${surface}`, 4.5, v['--accent'], surface)
        need(`${name} alert on ${surface}`, 4.5, v['--alert'], surface)
      }
      need(`${name} event colour`, 3, v['--event-dot'], v['--bg'])
      need(`${name} outline`, 3, v['--faint'], v['--bg'])
      need(`${name} on accent`, 4.5, v['--on-accent'], v['--accent'])
      need(`${name} task`, 4.5, v['--on-task'], v['--task'])
      need(`${name} selected`, 4.5, v['--on-selected'], v['--selected'])
      need(`${name} message`, 4.5, v['--on-toast'], v['--toast'])
      need(`${name} message action`, 4.5, v['--toast-action'], v['--toast'])
      need(`${name} event`, 4.5, v['--on-event'], v['--event'])
      need(`${name} overdue`, 4.5, v['--on-overdue'], v['--overdue'])
      need(`${name} muted`, 4.5, v['--on-quiet'], v['--quiet'])
      need(`${name} on alert`, 4.5, v['--on-alert'], v['--alert'])
      need(`${name} today`, 3, v['--today'], v['--bg'])
      need(`${name} on today`, 4.5, v['--on-today'], v['--today'])
    }
  }
  expect(problems.join('\n')).toBe('')
})

test('black keeps the order of the surfaces', () => {
  for (const palette of paletteNames) {
    const v = variables({ mode: 'dark', palette, pureBlack: true }, true)
    expect(v['--bg']).toBe('#000000')
    const lightness = (hex: string) => parseInt(hex.slice(1, 3), 16) + parseInt(hex.slice(3, 5), 16) + parseInt(hex.slice(5, 7), 16)
    expect(lightness(v['--panel'])).toBeGreaterThanOrEqual(lightness(v['--bg']))
    expect(lightness(v['--raised'])).toBeGreaterThanOrEqual(lightness(v['--panel']))
  }
})
