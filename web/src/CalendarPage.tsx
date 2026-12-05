import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from './api'
import { EntryForm } from './EntryForm'
import { EntryView } from './EntryView'
import { fromIso, monthGrid, monthTitle, shortDate, stateLabel, todayIso } from './format'
import { ItemList } from './ItemList'
import { TickDialog, type TickTarget } from './TickDialog'
import type { AgendaItem, DueList, EntryDetail } from './types'

const weekdays = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun']
const noDue: DueList = { overdue: [], today: [], upcoming: [] }

export function CalendarPage({ onSignedOut }: { onSignedOut: () => void }) {
  const [today, setToday] = useState(todayIso)
  const [selected, setSelected] = useState(todayIso)
  const [month, setMonth] = useState(() => ({ year: new Date().getFullYear(), month: new Date().getMonth() }))
  const [items, setItems] = useState<AgendaItem[]>([])
  const [due, setDue] = useState<DueList>(noDue)
  const [version, setVersion] = useState(0)
  const [error, setError] = useState('')
  const [openId, setOpenId] = useState<string | null>(null)
  const [form, setForm] = useState<{ detail?: EntryDetail } | null>(null)
  const [ticking, setTicking] = useState<TickTarget | null>(null)

  const days = monthGrid(month.year, month.month)
  const [from, to] = [days[0], days[days.length - 1]]

  const reload = useCallback(() => {
    setToday(todayIso())
    setVersion((value) => value + 1)
  }, [])

  useEffect(() => {
    // Other devices change data, so reload when the page is looked at again.
    window.addEventListener('focus', reload)
    return () => window.removeEventListener('focus', reload)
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

  function shiftMonth(by: number) {
    const date = new Date(month.year, month.month + by, 1)
    setMonth({ year: date.getFullYear(), month: date.getMonth() })
  }

  function showToday() {
    const now = new Date()
    setMonth({ year: now.getFullYear(), month: now.getMonth() })
    setSelected(todayIso())
  }

  async function signOut() {
    await api.logout().catch(() => undefined)
    onSignedOut()
  }

  const saved = () => {
    setForm(null)
    setTicking(null)
    reload()
  }
  const dayItems = items.filter((item) => item.date === selected)
  const sections = [
    ['Overdue', due.overdue],
    ['Today', due.today],
    ['Upcoming', due.upcoming],
  ] as const

  return (
    <>
      <header className="bar">
        <h1>Task Calendar</h1>
        <span className="spacer" />
        <button className="primary" onClick={() => setForm({})}>New entry</button>
        <button onClick={() => void signOut()}>Sign out</button>
      </header>
      {error && <p role="alert" className="error banner">{error}</p>}
      <main>
        <section aria-label="Calendar">
          <div className="row month">
            <button aria-label="Previous month" onClick={() => shiftMonth(-1)}>‹</button>
            <h2>{monthTitle(month.year, month.month)}</h2>
            <button aria-label="Next month" onClick={() => shiftMonth(1)}>›</button>
            <span className="spacer" />
            <button onClick={showToday}>Today</button>
          </div>
          <div className="grid">
            {weekdays.map((name) => (
              <span key={name} className="weekday">{name}</span>
            ))}
            {days.map((day) => {
              const marks = items.filter((item) => item.date === day)
              const outside = fromIso(day).getMonth() !== month.month
              const classes = ['day', outside && 'outside', day === today && 'today', day === selected && 'selected']
              return (
                <button
                  key={day}
                  data-date={day}
                  className={classes.filter(Boolean).join(' ')}
                  aria-pressed={day === selected}
                  aria-label={`${shortDate(day)}, ${marks.length} entries`}
                  onClick={() => setSelected(day)}
                >
                  <span className="number">{fromIso(day).getDate()}</span>
                  {marks.slice(0, 3).map((item) => (
                    <span
                      key={`${item.entryId}:${item.date}`}
                      className={`chip ${item.state.toLowerCase()}`}
                      title={`${item.title}: ${stateLabel[item.state]}`}
                    >
                      {item.title}
                    </span>
                  ))}
                  {marks.length > 3 && <span className="muted">+{marks.length - 3}</span>}
                </button>
              )
            })}
          </div>
          <section aria-label="Selected day">
            <h3>{shortDate(selected)}</h3>
            {dayItems.length === 0 ? (
              <p className="muted">No entries</p>
            ) : (
              <ItemList items={dayItems} onOpen={setOpenId} onTick={setTicking} />
            )}
          </section>
        </section>
        <aside aria-label="Due list">
          {sections.map(([name, list]) => (
            <section key={name} aria-label={name}>
              <h3>{name}</h3>
              {list.length === 0 ? (
                <p className="muted">None</p>
              ) : (
                <ItemList items={list} showDate onOpen={setOpenId} onTick={setTicking} />
              )}
            </section>
          ))}
        </aside>
      </main>
      {openId && (
        <EntryView
          id={openId}
          version={version}
          onClose={() => setOpenId(null)}
          onEdit={(detail) => setForm({ detail })}
          onTick={setTicking}
          onDeleted={() => {
            setOpenId(null)
            reload()
          }}
        />
      )}
      {form && (
        <EntryForm
          entry={form.detail?.entry}
          date={form.detail?.formDate ?? selected}
          onClose={() => setForm(null)}
          onSaved={saved}
        />
      )}
      {ticking && <TickDialog target={ticking} onClose={() => setTicking(null)} onSaved={saved} />}
    </>
  )
}
