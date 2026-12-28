import type { ItemActions } from './actions'
import { ItemRow } from './ItemRow'
import { text } from './strings'
import type { AgendaItem, DueList } from './types'

function Group({ title, items, empty, actions, tone, showDate = true }: {
  title: string
  items: AgendaItem[]
  empty?: string | undefined
  actions: ItemActions
  tone?: 'alert' | undefined
  /** The rows under "Today" leave the date to the title of their section. */
  showDate?: boolean | undefined
}) {
  if (items.length === 0 && !empty) return null
  return (
    <section aria-label={title}>
      <h3 className={tone}>{title}</h3>
      {items.length === 0 ? (
        <p className="empty">{empty}</p>
      ) : (
        <ul className="rows grouped">
          {items.map((item) => (
            <ItemRow key={item.entryId} item={item} showDate={showDate} actions={actions} />
          ))}
        </ul>
      )}
    </section>
  )
}

/** The next occurrence of everything: overdue, today and upcoming. */
export function ScheduleView({ due, actions }: { due: DueList; actions: ItemActions }) {
  const nothing = due.overdue.length + due.today.length + due.upcoming.length === 0
  return (
    <div className="schedule">
      <h2>{text.schedule}</h2>
      {nothing ? (
        <p className="empty">{text.nothingScheduled}</p>
      ) : (
        <>
          <Group title={text.overdue} items={due.overdue} actions={actions} tone="alert" />
          <Group title={text.today} items={due.today} empty={text.nothingDueToday} actions={actions} showDate={false} />
          <Group title={text.upcoming} items={due.upcoming} actions={actions} />
        </>
      )}
    </div>
  )
}
