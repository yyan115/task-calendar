import { shortDate } from '../format/text'
import { Icon } from '../Icon'
import { text } from '../strings'
import type { HistoryRecord } from '../types'

interface Props {
  records: HistoryRecord[]
  onRecord: (record: HistoryRecord) => void
}

function Entry({ record, onRecord }: { record: HistoryRecord; onRecord: (record: HistoryRecord) => void }) {
  const done = record.action === 'DONE'
  const acted = shortDate(record.actedDate)
  return (
    <li className={record.action.toLowerCase()}>
      <Icon name={done ? 'checkCircle' : 'skipCircle'} />
      <button onClick={() => onRecord(record)}>
        <strong>{done ? text.doneOn(acted) : text.skippedOn(acted)}</strong>
        <span className="row-meta">{text.dueOn(shortDate(record.dueDate))}</span>
        {record.remark && <span className="row-remark">{record.remark}</span>}
      </button>
    </li>
  )
}

export function EntryHistory({ records, onRecord }: Props) {
  return (
    <>
      <h3>{text.history}</h3>
      {records.length === 0 ? (
        <p className="empty">{text.noHistory}</p>
      ) : (
        <ol className="timeline">
          {records.map((record) => (
            <Entry key={record.dueDate} record={record} onRecord={onRecord} />
          ))}
        </ol>
      )}
    </>
  )
}
