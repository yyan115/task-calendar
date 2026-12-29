// What a browser gives the page and jsdom does not.
import { cleanup, configure } from '@testing-library/react'
import { afterEach, beforeEach } from 'vitest'
import { media } from './media'

class Observer implements ResizeObserver {
  private readonly report: ResizeObserverCallback

  constructor(report: ResizeObserverCallback) {
    this.report = report
  }

  observe() {
    this.report([], this)
  }

  unobserve() {
    this.disconnect()
  }

  disconnect() {
    // Nothing is watched after the first report.
  }
}

// The stylesheet is not loaded, so the sizes that the page reads from it are given here: a line of a
// day is one font size high.
const computed = window.getComputedStyle.bind(window)
window.getComputedStyle = (element, pseudo) =>
  element.matches('.day, html')
    ? ({
        fontSize: '16px',
        getPropertyValue: (name: string) => (name === '--chip-line' ? '1' : ''),
      } as CSSStyleDeclaration)
    : computed(element, pseudo)

window.ResizeObserver = Observer
window.matchMedia = media.match
HTMLDialogElement.prototype.showModal = function (this: HTMLDialogElement) {
  this.open = true
}

// A failed query names what it looked for, without the whole page.
configure({ getElementError: (message) => new Error(message?.split('\n').slice(0, 2).join(' ')) })

beforeEach(() => {
  media.reset()
  localStorage.clear()
  window.history.replaceState(null, '', '/')
})

afterEach(cleanup)
