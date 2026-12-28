import { CalendarBar } from '../CalendarBar'
import { monthOf } from '../format/dates'
import { MonthView } from '../month/MonthView'
import type { Route } from '../route'
import { updateSettings, type CalendarMode } from '../settings'
import { TimeGrid } from '../timegrid/TimeGrid'
import type { AgendaItem } from '../types'
import { views } from './navigation'

interface Props {
  route: Route
  today: string
  items: AgendaItem[]
  wide: boolean
  selected: string
  go: (change: Partial<Route>, push?: boolean) => void
  onTitle: () => void
  onOpen: (entryId: string) => void
  onAddAt: (date: string, time: string) => void
}

function Bar({ route: { mode, anchor }, today, go, onTitle }: Props) {
  const view = views[mode]
  const chooseMode = (next: CalendarMode) => {
    updateSettings({ view: next })
    go({ mode: next, day: null, entry: null })
  }
  return (
    <CalendarBar
      title={view.title(anchor)}
      mode={mode}
      away={view.away(anchor, today)}
      today={today}
      onTitle={onTitle}
      onStep={(by) => go({ anchor: view.step(anchor, by), day: null })}
      onToday={() => go({ anchor: today, day: null })}
      onMode={chooseMode}
    />
  )
}

function Grid({ route, today, items, wide, selected, go, onOpen, onAddAt }: Props) {
  const { mode, anchor, day } = route
  if (mode === 'month') {
    return (
      <MonthView
        month={monthOf(anchor)}
        selected={day !== null || wide ? selected : null}
        today={today}
        items={items}
        onAnchor={(date) => go({ anchor: date, day: null })}
        onDay={(chosen) => go({ day: chosen, anchor: chosen, entry: null }, !wide && !day)}
      />
    )
  }
  const openDay = (chosen: string) => {
    updateSettings({ view: 'day' })
    go({ mode: 'day', anchor: chosen, day: null }, true)
  }
  return (
    <TimeGrid
      days={views[mode].days(anchor)}
      items={items}
      today={today}
      onOpen={onOpen}
      onAddAt={onAddAt}
      onDay={openDay}
    />
  )
}

export function CalendarPane(props: Props) {
  return (
    <>
      <Bar {...props} />
      <Grid {...props} />
    </>
  )
}
