import { expect, test } from '@playwright/test'
import { contrast, isDark, luminance, paletteNames, variables, type Appearance } from '../src/themes'

// The same limits as the ThemeTest of the phone app: every palette, light, dark and black, keeps the text readable.

/** WCAG 2.2: text needs 4.5 to 1, and marks and outlines 3 to 1. */
const TEXT = 4.5
const GRAPHICS = 3
const DECIMALS = 2

type Variables = ReturnType<typeof variables>
type Role = keyof Variables

const textSurfaces: Role[] = ['--bg', '--panel', '--raised', '--field', '--quiet']
const markSurfaces: Role[] = ['--bg', '--panel', '--raised']

/** Pairs of foreground, background and the limit they must reach. */
const pairs: [Role, Role, number][] = [
  ...textSurfaces.flatMap((surface): [Role, Role, number][] => [
    ['--text', surface, TEXT],
    ['--muted', surface, TEXT],
  ]),
  ...markSurfaces.flatMap((surface): [Role, Role, number][] => [
    ['--accent', surface, TEXT],
    ['--alert', surface, TEXT],
  ]),
  ['--event-dot', '--bg', GRAPHICS],
  ['--faint', '--bg', GRAPHICS],
  ['--on-accent', '--accent', TEXT],
  ['--on-task', '--task', TEXT],
  ['--on-selected', '--selected', TEXT],
  ['--on-toast', '--toast', TEXT],
  ['--toast-action', '--toast', TEXT],
  ['--on-event', '--event', TEXT],
  ['--on-overdue', '--overdue', TEXT],
  ['--on-quiet', '--quiet', TEXT],
  ['--on-alert', '--alert', TEXT],
  ['--today', '--bg', GRAPHICS],
  ['--on-today', '--today', TEXT],
]

const looks = [
  ['light', false],
  ['dark', false],
  ['dark', true],
] as const

function problemsOf(appearance: Appearance): string[] {
  const values = variables(appearance, isDark(appearance.mode, false))
  const name = `${appearance.palette} ${appearance.mode}${appearance.pureBlack ? ' black' : ''}`
  return pairs.flatMap(([foreground, background, minimum]) => {
    const ratio = contrast(values[foreground], values[background])
    const problem = `${name} ${foreground} on ${background}: ${ratio.toFixed(DECIMALS)} is under ${minimum}`
    return ratio < minimum ? [problem] : []
  })
}

test('every palette is readable in light, dark and black', () => {
  const problems = paletteNames.flatMap((palette) =>
    looks.flatMap(([mode, pureBlack]) => problemsOf({ mode, palette, pureBlack })),
  )
  expect(problems.join('\n')).toBe('')
})

for (const palette of paletteNames) {
  test(`black keeps the order of the surfaces of ${palette}`, () => {
    const values = variables({ mode: 'dark', palette, pureBlack: true }, true)
    expect(values['--bg']).toBe('#000000')
    expect(luminance(values['--panel'])).toBeGreaterThanOrEqual(luminance(values['--bg']))
    expect(luminance(values['--raised'])).toBeGreaterThanOrEqual(luminance(values['--panel']))
  })
}
