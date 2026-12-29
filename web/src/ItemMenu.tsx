import { useCallback, useEffect, useLayoutEffect, useRef, useState, type RefObject } from 'react'
import { Icon } from './Icon'
import { text } from './strings'
import type { ItemActions } from './actions'
import type { AgendaItem } from './types'

/** The least distance of the menu from the left edge of the window, in pixels. */
const EDGE_PIXELS = 8

/** Closes the menu on a click elsewhere, and when the row moves, since the menu is placed against the window. */
function useClosing(open: boolean, menu: RefObject<HTMLDivElement | null>, close: () => void) {
  useEffect(() => {
    if (!open) return undefined
    const outside = (event: Event) => {
      if (event.target instanceof Node && !menu.current?.contains(event.target)) close()
    }
    document.addEventListener('pointerdown', outside)
    window.addEventListener('scroll', close, true)
    window.addEventListener('resize', close)
    return () => {
      document.removeEventListener('pointerdown', outside)
      window.removeEventListener('scroll', close, true)
      window.removeEventListener('resize', close)
    }
  }, [open, menu, close])
}

/** Against the window, so that no list or sheet cuts the menu off. Upwards when there is no room below. */
function usePlacement(open: boolean) {
  const anchor = useRef<HTMLDivElement>(null)
  const list = useRef<HTMLDivElement>(null)

  useLayoutEffect(() => {
    const menu = list.current
    const holder = anchor.current
    if (!menu) return
    /* v8 ignore next -- The row that holds an open menu is always there. */
    if (!holder) return
    const button = holder.getBoundingClientRect()
    const below = button.bottom + menu.offsetHeight <= window.innerHeight
    menu.style.top = `${below ? button.bottom : Math.max(0, button.top - menu.offsetHeight)}px`
    menu.style.left = `${Math.max(EDGE_PIXELS, button.right - menu.offsetWidth)}px`
  }, [open])

  return { anchor, list }
}

/** Skip, and complete with a date and a remark. */
export function ItemMenu({ item, actions }: { item: AgendaItem; actions: ItemActions }) {
  const [open, setOpen] = useState(false)
  const close = useCallback(() => setOpen(false), [])
  const { anchor, list } = usePlacement(open)
  useClosing(open, anchor, close)

  const choose = (action: () => void) => () => {
    close()
    action()
  }

  return (
    <div
      className="menu"
      ref={anchor}
      onKeyDown={(event) => {
        if (event.key === 'Escape') close()
      }}
    >
      <button className="icon-button" aria-label={text.moreOptions} aria-expanded={open} onClick={() => setOpen(!open)}>
        <Icon name="more" />
      </button>
      {open && (
        <div className="menu-list" ref={list}>
          <button onClick={choose(() => actions.record(item, 'SKIPPED'))}>{text.skip}</button>
          <button onClick={choose(() => actions.edit(item, 'DONE'))}>{text.completeWithRemark}</button>
        </div>
      )}
    </div>
  )
}
