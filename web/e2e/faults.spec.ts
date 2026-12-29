import { expect, test, type Page } from '@playwright/test'
import { accessibilityFaults, asksBeforeDeleting, errorText, escapeFaults, keyboardFaults, pasteRefused } from './checks'
import { checkLayout } from './layout-rules'

// Each page here breaks one rule. The checks that run on every screen of the app must report it.

/** The narrowest width that a page has to fit, and a height to go with it. */
const NARROWEST = 320
const TALL = 640

const markup = (body: string, head = '<title>Page</title>', language = ' lang="en"') =>
  `<!doctype html><html${language}><head>${head}</head><body><main><h1>Page</h1>${body}</main></body></html>`

const show = (page: Page, body: string) => page.setContent(markup(body))

const unreadable = {
  'image-alt': markup('<img src="data:image/gif;base64,R0lGODlhAQABAAAAACw=">'),
  'aria-required-parent': markup('<div role="listitem">Item</div>'),
  'autocomplete-valid': markup('<label>Name <input autocomplete="every-name"></label>'),
  'link-in-text-block': markup(
    '<style>a { color: #222; text-decoration: none } p { color: #000 }</style><p>Read the <a href="#help">help</a> first.</p>',
  ),
  'color-contrast': markup('<p style="color: #aaa; background: #fff">Pale</p>'),
  'avoid-inline-spacing': markup('<p style="letter-spacing: 0.1px !important">Tight</p>'),
  'link-name': markup('<a href="#help"></a>'),
  'empty-heading': markup('<h2></h2>'),
  'label-content-name-mismatch': markup('<button aria-label="Remove">Delete</button>'),
  'target-size': markup(
    '<style>button { width: 10px; height: 10px; padding: 0; margin: 0; border: 0 }</style><button>a</button><button>b</button>',
  ),
  'valid-lang': markup('<p lang="zz">Text</p>'),
  label: markup('<input type="text">'),
  'button-name': markup('<button></button>'),
  'aria-allowed-attr': markup('<div role="status" aria-checked="true">Saved</div>'),
  // Links, but no heading, no landmark and no link to skip with: nothing to move past the top of the page.
  bypass: '<!doctype html><html lang="en"><head><title>Page</title></head><body><div><a href="elsewhere">Text</a></div></body></html>',
  'document-title': markup('<p>Text</p>', ''),
  'html-has-lang': markup('<p>Text</p>', '<title>Page</title>', ''),
}

for (const [rule, html] of Object.entries(unreadable)) {
  test(`the accessibility check reports ${rule}`, async ({ page }) => {
    await page.setContent(html)
    const found = await accessibilityFaults(page)
    expect(found.map((fault) => fault.split(':')[0])).toContain(rule)
  })
}

test('the layout check reports a page that needs reflow', async ({ page }) => {
  await page.setViewportSize({ width: NARROWEST, height: TALL })
  await show(page, '<div style="width: 2000px">Wide</div>')
  await expect(checkLayout(page, 'wide')).rejects.toThrow('the page scrolls sideways')
})

test('the keyboard check reports a control that Tab does not reach', async ({ page }) => {
  await show(page, '<div role="button" onclick="">Open</div>')
  expect(await keyboardFaults(page)).toContain('not reached with Tab: 1 controls')
})

test('the keyboard check reports a control with focus-visible turned off', async ({ page }) => {
  await show(page, '<style>button:focus-visible { outline: none }</style><button>Save</button>')
  expect(await keyboardFaults(page)).toContain('no outline: button "Save"')
})

test('the keyboard check reports a control with focus-hidden under another layer', async ({ page }) => {
  await show(page, '<button>Save</button><div style="position: fixed; inset: 0; background: white"></div>')
  expect(await keyboardFaults(page)).toContain('covered: button "Save"')
})

test('the dialog check reports a keyboard trap', async ({ page }) => {
  await show(page, '<dialog><button>Stay</button></dialog>')
  await page.locator('dialog').evaluate((dialog: HTMLDialogElement) => {
    dialog.addEventListener('keydown', (event) => event.preventDefault())
    dialog.showModal()
  })
  expect(await escapeFaults(page)).toEqual(['the dialog stays open after Escape'])
})

test('the form check reports a refusal without error-text', async ({ page }) => {
  await show(page, '<form><input aria-label="Title" style="border: 2px solid red"></form>')
  expect(await errorText(page.locator('form'))).toBeNull()
})

test('the delete check reports a delete-confirm that is missing', async ({ page }) => {
  await show(page, '<ul><li>Item <button onclick="this.parentElement.remove()">Delete</button></li></ul>')
  expect(await asksBeforeDeleting(page, page.getByRole('button', { name: 'Delete' }), page.locator('li'))).toBe(false)
})

test('the password check reports a field that refuses a paste', async ({ page }) => {
  await show(page, '<input type="password" aria-label="Password" onpaste="event.preventDefault()">')
  expect(await pasteRefused(page.getByLabel('Password'))).toBe(true)
})
