import { expect, type Page } from '@playwright/test'

/** The least size of a control in pixels, from WCAG 2.2 target size. */
const MIN_TARGET = 24
/** Rounding leaves a pixel of overlap. */
const TOLERANCE = 1
/** How far inside an open menu's choice the pointer is probed. */
const PROBE = 2
/** The characters of an element's text named in a finding. */
const NAMED_TEXT = 40

/** Elements that the page shortens with an ellipsis on purpose. */
const SHORTENED = '.chip, .more, .block, .block *'

/** Every element of the top layer that takes up room on screen. */
const SCOPE = 'dialog[open], .cover, .sheet'

interface Limits {
  minTarget: number
  tolerance: number
  probe: number
  namedText: number
  shortened: string
  scope: string
}

const limits: Limits = {
  minTarget: MIN_TARGET,
  tolerance: TOLERANCE,
  probe: PROBE,
  namedText: NAMED_TEXT,
  shortened: SHORTENED,
  scope: SCOPE,
}

/** Runs in the page: puts the helpers that the checks share on the window. */
function prepare({ scope, namedText }: Limits) {
  const describe = (element: Element) =>
    `${element.tagName.toLowerCase()}.${[...element.classList].join('.')} "${element.textContent.trim().slice(0, namedText)}"`
  const shown = () => {
    const top = document.querySelector('dialog[open]') ?? document.querySelector(scope) ?? document.body
    return [...top.querySelectorAll<HTMLElement>('*')].filter((element) => {
      const box = element.getBoundingClientRect()
      const style = getComputedStyle(element)
      const hidden = element.closest('.visually-hidden') !== null || style.clipPath === 'inset(50%)'
      return box.width > 0 && box.height > 0 && style.visibility !== 'hidden' && !hidden
    })
  }
  Object.assign(window, { layoutHelpers: { describe, shown } })
}

interface Helpers {
  describe: (element: Element) => string
  shown: () => HTMLElement[]
}

type Prepared = Window & { layoutHelpers: Helpers }

function outside({ tolerance, shortened }: Limits): string[] {
  const { describe, shown } = (window as unknown as Prepared).layoutHelpers
  const width = document.documentElement.clientWidth
  const sideways = document.documentElement.scrollWidth > width ? ['the page scrolls sideways'] : []
  const beyond = shown().filter((element) => {
    const box = element.getBoundingClientRect()
    return !element.matches(shortened) && (box.right > width + tolerance || box.left < -tolerance)
  })
  return [...sideways, ...beyond.map((element) => `outside the window: ${describe(element)}`)]
}

function cutOff({ tolerance, shortened }: Limits): string[] {
  const { describe, shown } = (window as unknown as Prepared).layoutHelpers
  const holdsText = (element: Element) =>
    [...element.childNodes].some((node) => node.nodeType === Node.TEXT_NODE && node.textContent?.trim() !== '')
  const clipped = shown().filter((element) => {
    if (!holdsText(element) || element.matches(shortened) || element.matches('option, select, textarea, input')) {
      return false
    }
    const style = getComputedStyle(element)
    const sideways = element.scrollWidth > element.clientWidth + tolerance && style.overflowX !== 'visible'
    return sideways || (element.scrollHeight > element.clientHeight + tolerance && style.overflowY === 'hidden')
  })
  return clipped.map((element) => `text cut off: ${describe(element)}`)
}

function tooSmall({ minTarget }: Limits): string[] {
  const { describe, shown } = (window as unknown as Prepared).layoutHelpers
  const controls = 'button:not(.scrim):not(.day), input[type=date], input[type=time], select'
  return shown().flatMap((element) => {
    const { width, height } = element.getBoundingClientRect()
    const small = element.matches(controls) && (height < minTarget || width < minTarget)
    return small ? [`too small: ${describe(element)} ${Math.round(width)}x${Math.round(height)}`] : []
  })
}

/** The day number is never hidden by its cell, and nothing clips or covers the choices of an open menu. */
function hidden({ tolerance, probe }: Limits): string[] {
  const { describe, shown } = (window as unknown as Prepared).layoutHelpers
  const numbers = shown().filter((element) => {
    const number = element.matches('.day') ? element.querySelector('.number') : null
    if (!number) return false
    const box = element.getBoundingClientRect()
    const inner = number.getBoundingClientRect()
    return inner.bottom > box.bottom + tolerance || inner.right > box.right + tolerance
  })
  const choices = [...document.querySelectorAll<HTMLElement>('.menu-list button')].filter((choice) => {
    const box = choice.getBoundingClientRect()
    const middle = box.left + box.width / 2
    return [box.top + probe, box.bottom - probe].some((y) => !choice.contains(document.elementFromPoint(middle, y)))
  })
  return [
    ...numbers.map((element) => `day number cut off: ${describe(element)}`),
    ...choices.map((choice) => `menu cut off: ${describe(choice)}`),
  ]
}

/**
 * Nothing scrolls sideways, no text is cut off except the shortened names in the month,
 * everything stays inside the window and controls are large enough.
 */
export async function checkLayout(page: Page, screen: string) {
  await page.evaluate(prepare, limits)
  const faults = [
    ...(await page.evaluate(outside, limits)),
    ...(await page.evaluate(cutOff, limits)),
    ...(await page.evaluate(tooSmall, limits)),
    ...(await page.evaluate(hidden, limits)),
  ]
  expect(faults, `layout of ${screen}`).toEqual([])
}
