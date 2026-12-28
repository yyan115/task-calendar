import type { ReactNode } from 'react'

interface Props {
  wide: boolean
  /** The details of an entry, when one is open. */
  entry: ReactNode
  /** The list of the selected day, when the month shows one. */
  dayList: ((onClose?: () => void) => ReactNode) | null
  /** Whether a day was chosen, which opens its list on a narrow screen. */
  dayOpen: boolean
  onCloseDay: () => void
}

/** Beside the calendar on a wide screen, and over it on a narrow one. */
export function SidePanels({ wide, entry, dayList, dayOpen, onCloseDay }: Props) {
  if (wide) {
    const content = entry ?? dayList?.()
    return content ? <aside>{content}</aside> : null
  }
  if (entry) return <div className="cover">{entry}</div>
  if (!dayList || !dayOpen) return null
  return (
    <div className="sheet">
      {/* The Close button of the panel is the way to close it from the keyboard. */}
      <div className="scrim" aria-hidden="true" onClick={onCloseDay} />
      {dayList(onCloseDay)}
    </div>
  )
}
