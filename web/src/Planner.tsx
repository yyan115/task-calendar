import { useCallback, useEffect, useRef, useState } from 'react'
import { api, ApiError } from './api'
import { CalendarBar } from './CalendarBar'
import { DayPanel } from './DayPanel'
import { EntryForm } from './EntryForm'
import { EntryPanel } from './EntryPanel'
import {
  addDays,
  inMonth,
  longDate,
  monthGrid,
  monthOf,
  monthTitle,
  shiftMonths,
  startOfWeek,
  todayIso,
  weekDays,
  weekTitle,
} from './format'
import { Icon } from './Icon'
import type { ItemActions } from './ItemRow'
import { MonthPicker } from './MonthPicker'
import { MonthView } from './MonthView'
import { ResultDialog, type ResultTarget } from './ResultDialog'
import { useRoute } from './route'
import { ScheduleView } from './ScheduleView'
import { SettingsDialog } from './SettingsDialog'
import { updateSettings, type CalendarMode } from './settings'
import { text } from './strings'
import { TimeGrid } from './TimeGrid'
import type { AgendaItem, DueList, EntryDetail } from './types'
import { useMedia } from './useMedia'

const noDue: DueList = { overdue: [], today: [], upcoming: [] }

interface Message {
  label: string
  entryId: string
  dueDate: string
}

/** The signed in page: the calendar by month, week or day, or the schedule, with the selected day or entry beside it. */
export function Planner({ onSignedOut }: { onSignedOut: () => void }) {
  const { route, go, close } = useRoute()
  const wide = useMedia('(min-width: 60rem)')
  const [today, setToday] = useState(todayIso)
  const [items, setItems] = useState<AgendaItem[]>([])
  const [due, setDue] = useState<DueList>(noDue)
  const [version, setVersion] = useState(0)
  const [error, setError] = useState('')
  const [form, setForm] = useState<{ detail?: EntryDetail; date: string; time?: string } | null>(null)
  const [picking, setPicking] = useState(false)
  const [settingsOpen, setSettingsOpen] = useState(false)
  const [result, setResult] = useState<ResultTarget | null>(null)
  const [message, setMessage] = useState<Message | null>(null)
  const timer = useRef(0)

  const { mode, anchor } = route
  const month = monthOf(anchor)
  const days = mode === 'month' ? monthGrid(month) : mode === 'week' ? weekDays(anchor) : [anchor]
  const [from, to] = [days[0], days[days.length - 1]]
  const selected = route.day ?? (monthOf(today) === month ? today : `${month}-01`)

  const reload = useCallback(() => {
    setToday(todayIso())
    setVersion((value) => value + 1)
  }, [])

  useEffect(() => {
    // Other devices change data, so reload when the page is looked at again.
    window.addEventListener('focus', reload)
    const hourly = window.setInterval(reload, 60 * 60 * 1000)
    return () => {
      window.removeEventListener('focus', reload)
      window.clearInterval(hourly)
    }
  }, [reload])

  useEffect(() => {
    let current = true
    Promise.all([api.calendar(from, to, today), api.due(today)]).then(
      ([calendar, dueList]) => {
        if (!current) return
        setItems(calendar)
        setDue(dueList)
        setError('')
      },
      (failure: ApiError) => {
        if (!current) return
        if (failure.status === 401) onSignedOut()
        else setError(failure.message)
      },
    )
    return () => {
      current = false
    }
  }, [from, to, today, version, onSignedOut])

  const show = (next: Message | null) => {
    window.clearTimeout(timer.current)
    setMessage(next)
    if (next) timer.current = window.setTimeout(() => setMessage(null), 6000)
  }

  const attempt = async (change: () => Promise<void>) => {
    try {
      await change()
      reload()
    } catch (failure) {
      setError((failure as Error).message)
    }
  }

  const actions: ItemActions = {
    open: (entry) => go({ entry }, true),
    record: (item, action) =>
      void attempt(async () => {
        await api.record(item.entryId, item.date, action, today, '')
        show({
          label: action === 'DONE' ? text.markedDone : text.markedSkipped,
          entryId: item.entryId,
          dueDate: item.date,
        })
      }),
    edit: (item, action) => {
      const record =
        item.state === 'DONE' || item.state === 'SKIPPED'
          ? {
              entryId: item.entryId,
              dueDate: item.date,
              action,
              actedDate: item.actedDate ?? today,
              remark: item.remark,
            }
          : undefined
      setResult({ entryId: item.entryId, title: item.title, dueDate: item.date, action, record })
    },
  }

  async function signOut() {
    await api.logout().catch(() => undefined)
    onSignedOut()
  }

  const add = (date: string, time?: string) => setForm({ date, time })
  const saved = () => {
    setForm(null)
    setResult(null)
    reload()
  }

  const dayItems = items.filter((item) => item.date === selected)
  const entry = route.entry && (
    <EntryPanel
      key={route.entry}
      id={route.entry}
      version={version}
      today={today}
      onClose={() => close({ entry: null })}
      onEdit={(detail) => setForm({ detail, date: detail.formDate })}
      onResult={setResult}
      onDeleted={() => {
        close({ entry: null })
        reload()
      }}
    />
  )
  const dayPanel = (onClose?: () => void) => (
    <DayPanel day={selected} items={dayItems} actions={actions} onAdd={() => add(selected)} onClose={onClose} />
  )
  const calendar = route.view === 'calendar'

  const step = (by: number) =>
    mode === 'month' ? shiftMonths(anchor, by) : addDays(anchor, mode === 'week' ? 7 * by : by)
  const away =
    mode === 'month' ? month !== monthOf(today) : mode === 'week' ? startOfWeek(anchor) !== startOfWeek(today) : anchor !== today
  const title = mode === 'month' ? monthTitle(month) : mode === 'week' ? weekTitle(startOfWeek(anchor)) : longDate(anchor)
  const chooseMode = (next: CalendarMode) => {
    updateSettings({ view: next })
    go({ mode: next, day: null, entry: null })
  }
  // The month has the list of the selected day beside it. The week and the day have no list.
  const withDay = calendar && mode === 'month'

  return (
    <div className="app">
      <header className="top">
        <h1>{text.appName}</h1>
        <nav aria-label={text.views}>
          <button aria-current={calendar ? 'page' : undefined} onClick={() => go({ view: 'calendar', entry: null }, true)}>
            {text.calendar}
          </button>
          <button aria-current={!calendar ? 'page' : undefined} onClick={() => go({ view: 'schedule', entry: null, day: null }, true)}>
            {text.schedule}
          </button>
        </nav>
        <span className="spacer" />
        <button className="button primary compact" onClick={() => add(!calendar ? today : mode === 'month' ? selected : anchor)}>
          <Icon name="add" />
          <span>{text.newButton}</span>
        </button>
        <button className="button compact" onClick={() => setSettingsOpen(true)}>
          <span className="narrow-only">
            <Icon name="settings" />
          </span>
          <span>{text.settings}</span>
        </button>
        <button className="button compact" onClick={() => void signOut()}>
          <span className="narrow-only">
            <Icon name="signOut" />
          </span>
          <span>{text.signOut}</span>
        </button>
      </header>
      {error && <p role="alert" className="error banner">{error}</p>}
      <div className="body">
        <main>
          {calendar ? (
            <>
              <CalendarBar
                title={title}
                mode={mode}
                away={away}
                today={today}
                onTitle={() => setPicking(true)}
                onStep={(by) => go({ anchor: step(by), day: null })}
                onToday={() => go({ anchor: today, day: null })}
                onMode={chooseMode}
              />
              {mode === 'month' ? (
                <MonthView
                  month={month}
                  selected={route.day || wide ? selected : null}
                  today={today}
                  items={items}
                  onAnchor={(date) => go({ anchor: date, day: null })}
                  onDay={(day) => go({ day, anchor: day, entry: null }, !wide && !route.day)}
                />
              ) : (
                <TimeGrid
                  days={days}
                  items={items}
                  today={today}
                  onOpen={actions.open}
                  onAddAt={add}
                  onDay={(day) => {
                    updateSettings({ view: 'day' })
                    go({ mode: 'day', anchor: day, day: null }, true)
                  }}
                />
              )}
            </>
          ) : (
            <ScheduleView due={due} actions={actions} />
          )}
        </main>
        {wide && (withDay || entry) && <aside>{entry || dayPanel()}</aside>}
      </div>
      {!wide && !entry && withDay && route.day && (
        <div className="sheet">
          {/* The Close button of the panel is the way to close it from the keyboard. */}
          <div className="scrim" aria-hidden="true" onClick={() => close({ day: null })} />
          {dayPanel(() => close({ day: null }))}
        </div>
      )}
      {!wide && entry && <div className="cover">{entry}</div>}
      {form && (
        <EntryForm entry={form.detail?.entry} date={form.date} time={form.time} onClose={() => setForm(null)} onSaved={saved} />
      )}
      {picking && (
        <MonthPicker
          month={month}
          today={today}
          onMonth={(next) => {
            setPicking(false)
            go({ anchor: inMonth(anchor, next), day: null })
          }}
          onDate={(date) => {
            setPicking(false)
            go({ anchor: date, day: null })
          }}
          onClose={() => setPicking(false)}
        />
      )}
      {settingsOpen && <SettingsDialog onClose={() => setSettingsOpen(false)} />}
      {result && <ResultDialog target={result} onClose={() => setResult(null)} onSaved={saved} />}
      <div role="status" className="toast-area">
        {message && (
          <div className="toast">
            <span>{message.label}</span>
            <button
              onClick={() => {
                show(null)
                void attempt(() => api.removeRecord(message.entryId, message.dueDate))
              }}
            >
              {text.undo}
            </button>
          </div>
        )}
      </div>
    </div>
  )
}
