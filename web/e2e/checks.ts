import AxeBuilder from '@axe-core/playwright'
import type { Locator, Page } from '@playwright/test'

/** Rules of WCAG 2.2 and of labels that axe leaves off unless asked. */
const ALSO_ASKED = ['target-size', 'label-content-name-mismatch']

/** The number of faulty elements named in a finding. */
const TARGETS_NAMED = 4

/** Presses of Tab beyond one for each control, for the parts of the browser between them. */
const EXTRA_PRESSES = 5

/** What the automatic accessibility rules find on the page, each as the rule and its elements. */
export async function accessibilityFaults(page: Page): Promise<string[]> {
  const rules = Object.fromEntries(ALSO_ASKED.map((rule) => [rule, { enabled: true }]))
  const result = await new AxeBuilder({ page }).options({ rules }).analyze()
  // axe leaves a page without a way past its top for a person to judge. No screen here may be one.
  const found = [...result.violations, ...result.incomplete.filter((check) => check.id === 'bypass')]
  return found.map((violation) => {
    const targets = violation.nodes.map((node) => node.target.join(' ')).slice(0, TARGETS_NAMED)
    return `${violation.id}: ${targets.join(', ')}`
  })
}

/** Numbers the controls of the topmost layer that Tab must reach, and returns how many there are. */
function markControls() {
  const layer = [...document.querySelectorAll('dialog[open]')].pop() ?? document.body
  const all = [...layer.querySelectorAll<HTMLElement>('button, a[href], input, select, textarea, [role=button], [tabindex]')]
  const checkedGroups = new Set(
    [...layer.querySelectorAll<HTMLInputElement>('input[type=radio]:checked')].map((radio) => radio.name),
  )
  const controls = all.filter((element) => {
    const style = getComputedStyle(element)
    const shown = element.getClientRects().length > 0 && style.visibility !== 'hidden'
    // Arrow keys move inside a group of choices and inside a grid: Tab stops once in each.
    const other = element instanceof HTMLInputElement && element.type === 'radio' && !element.checked
    const passed = element.tabIndex < 0 && element.hasAttribute('tabindex')
    return shown && !element.matches(':disabled') && !passed && !(other && checkedGroups.has(element.name))
  })
  for (const [index, element] of controls.entries()) element.dataset['control'] = String(index)
  return controls.length
}

/** The focused control, with the number that marks it and a name for a finding. */
function focused() {
  const element = document.activeElement as HTMLElement
  const text = element.getAttribute('aria-label') ?? element.textContent
  return { control: element.dataset['control'], name: `${element.tagName.toLowerCase()} "${text.trim()}"` }
}

/** Whether the focused control shows an outline, on itself or on what stands for it. */
function outlined() {
  const element = document.activeElement as HTMLElement
  // A choice drawn by its label carries its outline there.
  const drawn = [element, element.nextElementSibling, element.closest('label')].filter((target) => target !== null)
  return drawn.some((target) => {
    const style = getComputedStyle(target)
    return style.outlineStyle !== 'none' || style.boxShadow !== 'none'
  })
}

/** Whether the middle of the focused control shows the control itself. */
function uncovered() {
  const element = document.activeElement as HTMLElement
  const box = element.getBoundingClientRect()
  const hit = document.elementFromPoint(box.left + box.width / 2, box.top + box.height / 2)
  const own = [element, element.closest('label')]
  return hit !== null && own.some((part) => part !== null && (part.contains(hit) || hit.contains(part)))
}

/** Walks the page with Tab: every control is reached, shows an outline and is not covered. */
export async function keyboardFaults(page: Page): Promise<string[]> {
  const count = await page.evaluate(markControls)
  const reached = new Set<string>()
  const faults = new Set<string>()
  for (let press = 0; press < count + EXTRA_PRESSES && reached.size < count; press++) {
    await page.keyboard.press('Tab')
    const { control, name } = await page.evaluate(focused)
    if (control === undefined) continue
    reached.add(control)
    if (!(await page.evaluate(outlined))) faults.add(`no outline: ${name}`)
    if (!(await page.evaluate(uncovered))) faults.add(`covered: ${name}`)
  }
  if (reached.size < count) faults.add(`not reached with Tab: ${count - reached.size} controls`)
  return [...faults]
}

/** Escape leaves the topmost dialog. */
export async function escapeFaults(page: Page): Promise<string[]> {
  const open = page.locator('dialog[open]')
  const before = await open.count()
  await page.keyboard.press('Escape')
  const after = await open.count()
  // A form with changes answers Escape with a question, which is one dialog more.
  return before > 0 && after === before ? ['the dialog stays open after Escape'] : []
}

/** Whether a field refuses a paste, as password managers and people need it not to. */
export const pasteRefused = (field: Locator) =>
  field.evaluate((element) => !element.dispatchEvent(new ClipboardEvent('paste', { bubbles: true, cancelable: true })))

/** The text of the error that a refused form shows, or null when it shows none. */
export async function errorText(form: Locator): Promise<string | null> {
  const alert = form.getByRole('alert')
  return (await alert.count()) > 0 ? ((await alert.first().textContent()) ?? '').trim() || null : null
}

/** Presses a delete button and tells whether a question came before anything was removed. */
export async function asksBeforeDeleting(page: Page, button: Locator, item: Locator): Promise<boolean> {
  await button.click()
  return (await page.getByRole('dialog').count()) > 0 && (await item.count()) > 0
}
