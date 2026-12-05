import { shortDate, stateLabel, timeRange } from './format'
import type { TickTarget } from './TickDialog'
import type { AgendaItem } from './types'

interface Props {
  items: AgendaItem[]
  showDate?: boolean
  onOpen: (id: string) => void
  onTick: (target: TickTarget) => void
}

export function ItemList({ items, showDate, onOpen, onTick }: Props) {
  return (
    <ul className="items">
      {items.map((item) => {
        const open = item.state === 'DUE' || item.state === 'OVERDUE'
        const tick = (action: 'DONE' | 'SKIPPED') =>
          onTick({ entryId: item.entryId, title: item.title, dueDate: item.date, action })
        return (
          <li key={`${item.entryId}:${item.date}`} className={item.state.toLowerCase()}>
            <button className="plain title" onClick={() => onOpen(item.entryId)}>
              {item.title}
            </button>
            <span className="muted">
              {[showDate ? shortDate(item.date) : '', timeRange(item.startTime, item.endTime), stateLabel[item.state]]
                .filter(Boolean)
                .join(' · ')}
            </span>
            {item.remark && <span className="remark">{item.remark}</span>}
            {open && (
              <span className="row">
                <button onClick={() => tick('DONE')}>Done</button>
                <button onClick={() => tick('SKIPPED')}>Skip</button>
              </span>
            )}
          </li>
        )
      })}
    </ul>
  )
}
