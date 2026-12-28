import { longDate, shortDate } from '../format/text'
import { text } from '../strings'
import type { Action } from '../types'

interface Props {
  pending: string
  today: string
  repeats: boolean
  onResult: (action: Action) => void
}

/** The next occurrence of a task, with the two ways to settle it. */
export function DueCard({ pending, today, repeats, onResult }: Props) {
  const overdue = pending < today
  return (
    <div className="card">
      <span className="label">{repeats ? text.nextDue : text.due}</span>
      <strong className={overdue ? 'alert' : undefined}>
        {overdue ? text.overdueSince(shortDate(pending)) : longDate(pending)}
      </strong>
      <div className="pair">
        <button className="button primary" onClick={() => onResult('DONE')}>
          {text.done}
        </button>
        <button className="button outlined" onClick={() => onResult('SKIPPED')}>
          {text.skip}
        </button>
      </div>
    </div>
  )
}
