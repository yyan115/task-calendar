import { longDate } from './format/text'
import { Icon } from './Icon'
import type { ItemActions } from './actions'
import { ItemRow } from './ItemRow'
import { text } from './strings'
import type { AgendaItem } from './types'

interface Props {
  day: string
  items: AgendaItem[]
  actions: ItemActions
  onAdd: () => void
  /** Present when the list covers the calendar and can be closed. */
  onClose?: (() => void) | undefined
}

export function DayPanel({ day, items, actions, onAdd, onClose }: Props) {
  return (
    <section className="panel day-panel" aria-label={longDate(day)}>
      <header className="panel-bar">
        <h2>{longDate(day)}</h2>
        <button className="icon-button tonal" aria-label={text.add} onClick={onAdd}>
          <Icon name="add" />
        </button>
        {onClose && (
          <button className="icon-button" aria-label={text.close} onClick={onClose}>
            <Icon name="close" />
          </button>
        )}
      </header>
      {items.length === 0 ? (
        <p className="empty">{text.nothingScheduled}</p>
      ) : (
        <ul className="rows">
          {items.map((item) => (
            <ItemRow key={`${item.entryId}:${item.date}`} item={item} actions={actions} />
          ))}
        </ul>
      )}
    </section>
  )
}
