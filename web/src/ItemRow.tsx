import { useEffect, useLayoutEffect, useRef, useState } from 'react'
import { repeatSummary, shortDate, timeRange } from './format'
import { Icon } from './Icon'
import { text } from './strings'
import type { Action, AgendaItem } from './types'

export interface ItemActions {
  open: (entryId: string) => void
  /** Records the result for today without asking anything. */
  record: (item: AgendaItem, action: Action) => void
  /** Opens the dialog with date and remark. */
  edit: (item: AgendaItem, action: Action) => void
}

/** The date of an item, and its time and repeat. */
function details(item: AgendaItem, showDate: boolean) {
  const date =
    item.state === 'OVERDUE'
      ? text.overdueSince(shortDate(item.date))
      : item.state === 'SKIPPED'
        ? text.skipped
        : showDate
          ? shortDate(item.date)
          : ''
  const rest = [timeRange(item.startTime, item.endTime), item.repeat ? repeatSummary(item.repeat) : '']
    .filter(Boolean)
    .join(' · ')
  return { date, rest }
}

function Leading({ item, actions }: { item: AgendaItem; actions: ItemActions }) {
  if (item.state === 'DUE' || item.state === 'OVERDUE') {
    return (
      <button className="icon-button check" aria-label={text.markDone(item.title)} onClick={() => actions.record(item, 'DONE')}>
        <Icon name="circle" />
      </button>
    )
  }
  if (item.state === 'DONE' || item.state === 'SKIPPED') {
    const action = item.state === 'DONE' ? 'DONE' : 'SKIPPED'
    return (
      <button className="icon-button check" aria-label={text.editRecordOf(item.title)} onClick={() => actions.edit(item, action)}>
        <Icon name={item.state === 'DONE' ? 'checkCircle' : 'skipCircle'} />
      </button>
    )
  }
  return <span className="marker" aria-hidden="true" />
}

function Menu({ item, actions }: { item: AgendaItem; actions: ItemActions }) {
  const [open, setOpen] = useState(false)
  const ref = useRef<HTMLDivElement>(null)
  const list = useRef<HTMLDivElement>(null)

  useEffect(() => {
    if (!open) return
    const outside = (event: Event) => {
      if (!ref.current?.contains(event.target as Node)) setOpen(false)
    }
    // The menu is placed against the window, so it closes when the row moves.
    const moved = () => setOpen(false)
    document.addEventListener('pointerdown', outside)
    window.addEventListener('scroll', moved, true)
    window.addEventListener('resize', moved)
    return () => {
      document.removeEventListener('pointerdown', outside)
      window.removeEventListener('scroll', moved, true)
      window.removeEventListener('resize', moved)
    }
  }, [open])

  // Against the window, so that no list or sheet cuts the menu off. Upwards when there is no room below.
  useLayoutEffect(() => {
    const menu = list.current
    const button = ref.current?.getBoundingClientRect()
    if (!menu || !button) return
    const below = button.bottom + menu.offsetHeight <= window.innerHeight
    menu.style.top = `${below ? button.bottom : Math.max(0, button.top - menu.offsetHeight)}px`
    menu.style.left = `${Math.max(8, button.right - menu.offsetWidth)}px`
  }, [open])

  const choose = (action: () => void) => () => {
    setOpen(false)
    action()
  }

  return (
    <div
      className="menu"
      ref={ref}
      onKeyDown={(event) => {
        if (event.key === 'Escape') setOpen(false)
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

/** One task or event, with a round button that marks a due task as done. */
export function ItemRow({ item, showDate, actions }: { item: AgendaItem; showDate?: boolean; actions: ItemActions }) {
  const { date, rest } = details(item, showDate ?? false)
  const pending = item.state === 'DUE' || item.state === 'OVERDUE'
  return (
    <li className={`row ${item.state.toLowerCase()}`}>
      <Leading item={item} actions={actions} />
      <button className="row-text" onClick={() => actions.open(item.entryId)}>
        <span className="row-title">{item.title}</span>
        {(date || rest) && (
          <span className="row-meta">
            {/* Of an overdue task, the date alone is red. */}
            {date && <span className={item.state === 'OVERDUE' ? 'alert' : undefined}>{date}</span>}
            {date && rest && ' · '}
            {rest}
          </span>
        )}
        {item.remark && <span className="row-remark">{item.remark}</span>}
      </button>
      {pending && <Menu item={item} actions={actions} />}
    </li>
  )
}
