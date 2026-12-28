import { repeatSummary } from '../format/repeat'
import { shortTime } from '../format/time'
import { text } from '../strings'
import type { Entry } from '../types'

function ruleText(entry: Entry): string {
  const repeat = repeatSummary(entry.repeat)
  if (entry.type !== 'TASK' || !entry.repeat) return repeat
  return `${repeat} · ${entry.rule === 'FIXED' ? text.fixedSchedule : text.afterCompletion}`
}

/** Repeat, reminder and notes. */
export function EntryFacts({ entry }: { entry: Entry }) {
  return (
    <dl>
      {entry.repeat && (
        <>
          <dt>{text.repeat}</dt>
          <dd>{ruleText(entry)}</dd>
        </>
      )}
      <dt>{text.reminder}</dt>
      <dd>{entry.alertTime ? shortTime(entry.alertTime) : text.off}</dd>
      {entry.notes && (
        <>
          <dt>{text.notes}</dt>
          <dd className="wrap">{entry.notes}</dd>
        </>
      )}
    </dl>
  )
}
