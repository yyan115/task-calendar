import { useCallback, useEffect, useState } from 'react'
import { isIsoDate, monthOf, todayIso } from './format/dates'
import { calendarModes, getSettings, type CalendarMode } from './settings'

/** What is shown, kept in the address, so that Back and reloading return to the same place. */
export interface Route {
  view: 'calendar' | 'schedule'
  /** Month, week or day. */
  mode: CalendarMode
  /** A date inside what the calendar shows. */
  anchor: string
  /** The selected day. */
  day: string | null
  /** The entry whose details are open. */
  entry: string | null
}

type Selection = Pick<Route, 'day' | 'entry'>

const isMonth = (value: string) => /^\d{4}-(0[1-9]|1[0-2])$/.test(value)

const dateOr = (value: string | undefined, fallback: string) => (value && isIsoDate(value) ? value : fallback)

function calendarRoute(selection: Selection, first: string | undefined, second: string | undefined): Route {
  const today = todayIso()
  // Earlier versions had the month only: calendar/2026-12.
  if (first !== undefined && isMonth(first)) {
    const anchor = monthOf(today) === first ? today : `${first}-01`
    return { ...selection, view: 'calendar', mode: 'month', anchor }
  }
  const mode = calendarModes.find((value) => value === first) ?? getSettings().view
  return { ...selection, view: 'calendar', mode, anchor: dateOr(second, today) }
}

export function parseRoute(hash: string): Route {
  const [path = '', query] = hash.replace(/^#\/?/, '').split('?')
  const [view, first, second] = path.split('/')
  const params = new URLSearchParams(query)
  const day = params.get('day')
  const selection = { day: day && isIsoDate(day) ? day : null, entry: params.get('entry') }
  // Earlier versions called the schedule the agenda.
  if (view === 'schedule' || view === 'agenda') {
    return { ...selection, view: 'schedule', mode: getSettings().view, anchor: todayIso() }
  }
  return calendarRoute(selection, first, second)
}

export function formatRoute(route: Route): string {
  const params = new URLSearchParams()
  if (route.day) params.set('day', route.day)
  if (route.entry) params.set('entry', route.entry)
  const path = route.view === 'calendar' ? `calendar/${route.mode}/${route.anchor}` : 'schedule'
  const query = params.size === 0 ? '' : `?${params.toString()}`
  return `#/${path}${query}`
}

/** What [go] leaves in the history when it adds a step. */
interface Pushed {
  pushed: true
}

const wasPushed = (state: unknown): state is Pushed =>
  typeof state === 'object' && state !== null && 'pushed' in state

function useAddress() {
  const [route, setRoute] = useState(() => parseRoute(window.location.hash))

  useEffect(() => {
    const read = () => {
      setRoute(parseRoute(window.location.hash))
    }
    window.addEventListener('popstate', read)
    window.addEventListener('hashchange', read)
    // The address may have changed between the first drawing of the page and now.
    read()
    return () => {
      window.removeEventListener('popstate', read)
      window.removeEventListener('hashchange', read)
    }
  }, [])

  return [route, setRoute] as const
}

export function useRoute() {
  const [route, setRoute] = useAddress()

  /** [push] adds a history entry, so that Back undoes the step. */
  const go = useCallback(
    (change: Partial<Route>, push = false) => {
      const next = { ...parseRoute(window.location.hash), ...change }
      if (push) window.history.pushState({ pushed: true } satisfies Pushed, '', formatRoute(next))
      else window.history.replaceState(window.history.state, '', formatRoute(next))
      setRoute(next)
    },
    [setRoute],
  )

  /** Closes something opened with [go]: the same as Back when there is a step to undo. */
  const close = useCallback(
    (change: Partial<Route>) => {
      if (wasPushed(window.history.state)) window.history.back()
      else go(change)
    },
    [go],
  )

  return { route, go, close }
}
