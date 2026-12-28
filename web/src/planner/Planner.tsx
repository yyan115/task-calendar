import { api } from '../api'
import { DayPanel } from '../DayPanel'
import { EntryPanel } from '../entry-panel/EntryPanel'
import { monthOf } from '../format/dates'
import type { ItemActions } from '../actions'
import { useRoute } from '../route'
import { ScheduleView } from '../ScheduleView'
import { useMedia } from '../useMedia'
import { CalendarPane } from './CalendarPane'
import { Header } from './Header'
import { itemActions } from './useItemActions'
import { views } from './navigation'
import { PlannerDialogs } from './PlannerDialogs'
import { SidePanels } from './SidePanels'
import { Toast } from './Toast'
import { useDialogs, type Dialogs } from './useDialogs'
import { usePlannerData, type PlannerData } from './usePlannerData'
import { useToast, type Message } from './useToast'

type Navigation = ReturnType<typeof useRoute>

/** The first and last day that the calendar draws. */
function shownDays({ mode, anchor }: Navigation['route']) {
  const days = views[mode].days(anchor)
  return { from: days[0] ?? anchor, to: days.at(-1) ?? anchor }
}

/** The day whose list is shown: the chosen one, today, or the first of the month. */
function selectedDay({ anchor, day }: Navigation['route'], today: string): string {
  const month = monthOf(anchor)
  return day ?? (monthOf(today) === month ? today : `${month}-01`)
}

interface Parts {
  navigation: Navigation
  data: PlannerData
  dialogs: Dialogs
  actions: ItemActions
  selected: string
  wide: boolean
}

function Side({ navigation, data, dialogs, actions, selected, wide }: Parts) {
  const { route, close } = navigation
  const entry = route.entry && (
    <EntryPanel
      key={route.entry}
      id={route.entry}
      version={data.version}
      today={data.today}
      onClose={() => close({ entry: null })}
      onEdit={(detail) => dialogs.setForm({ detail, date: detail.formDate })}
      onResult={dialogs.setResult}
      onDeleted={() => {
        close({ entry: null })
        data.reload()
      }}
    />
  )
  const dayList = (onClose?: () => void) => (
    <DayPanel
      day={selected}
      items={data.items.filter((item) => item.date === selected)}
      actions={actions}
      onAdd={() => dialogs.setForm({ date: selected })}
      onClose={onClose}
    />
  )
  // The month has the list of the selected day beside it. The week and the day have no list.
  const withDay = route.view === 'calendar' && route.mode === 'month'
  return (
    <SidePanels
      wide={wide}
      entry={entry}
      dayList={withDay ? dayList : null}
      dayOpen={route.day !== null}
      onCloseDay={() => close({ day: null })}
    />
  )
}

function Main({ navigation, data, dialogs, actions, selected, wide }: Parts) {
  const { route, go } = navigation
  return (
    <main>
      {route.view === 'calendar' ? (
        <CalendarPane
          route={route}
          today={data.today}
          items={data.items}
          wide={wide}
          selected={selected}
          go={go}
          onTitle={() => dialogs.setPicking(true)}
          onOpen={actions.open}
          onAddAt={(date, time) => dialogs.setForm({ date, time })}
        />
      ) : (
        <ScheduleView due={data.due} actions={actions} />
      )}
    </main>
  )
}

function Top({ navigation: { route, go }, data, dialogs, selected, onSignedOut }: Parts & SignOut) {
  const calendar = route.view === 'calendar'
  const monthDay = route.mode === 'month' ? selected : route.anchor
  const signOut = async () => {
    await api.logout().catch(() => undefined)
    onSignedOut()
  }
  return (
    <Header
      calendar={calendar}
      onView={(view) => go(view === 'calendar' ? { view, entry: null } : { view, entry: null, day: null }, true)}
      onNew={() => dialogs.setForm({ date: calendar ? monthDay : data.today })}
      onSettings={() => dialogs.setSettings(true)}
      onSignOut={() => void signOut()}
    />
  )
}

interface SignOut {
  onSignedOut: () => void
}

/** The signed in page: the calendar by month, week or day, or the schedule, with the selected day or entry beside it. */
export function Planner({ onSignedOut }: SignOut) {
  const navigation = useRoute()
  const wide = useMedia('(min-width: 60rem)')
  const dialogs = useDialogs()
  const toast = useToast()
  const { from, to } = shownDays(navigation.route)
  const data = usePlannerData(from, to, onSignedOut)
  const actions = itemActions(data, {
    open: (entry) => navigation.go({ entry }, true),
    show: toast.show,
    ask: dialogs.setResult,
  })
  const selected = selectedDay(navigation.route, data.today)
  const parts = { navigation, data, dialogs, actions, selected, wide }
  const undo = (message: Message) => {
    toast.show(null)
    void data.attempt(() => api.removeRecord(message.entryId, message.dueDate))
  }

  return (
    <div className="app">
      <Top {...parts} onSignedOut={onSignedOut} />
      {data.error && (
        <p role="alert" className="error banner">
          {data.error}
        </p>
      )}
      <div className="body">
        <Main {...parts} />
        <Side {...parts} />
      </div>
      <PlannerDialogs
        dialogs={dialogs}
        anchor={navigation.route.anchor}
        today={data.today}
        onSaved={data.reload}
        onAnchor={(date) => navigation.go({ anchor: date, day: null })}
      />
      <Toast message={toast.message} onUndo={undo} />
    </div>
  )
}
