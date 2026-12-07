import { useCallback, useEffect, useState } from 'react'
import { isIsoDate, monthOf, todayIso } from './format'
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

const isMonth = (value: string | undefined): value is string => /^\d{4}-(0[1-9]|1[0-2])$/.test(value ?? '')

export function parseRoute(hash: string): Route {
  const [path, query] = hash.replace(/^#\/?/, '').split('?')
  const [view, first, second] = path.split('/')
  const params = new URLSearchParams(query)
  const day = params.get('day')
  const today = todayIso()
  const base = {
    day: day && isIsoDate(day) ? day : null,
    entry: params.get('entry'),
  }
  // Earlier versions called the schedule the agenda.
  if (view === 'schedule' || view === 'agenda') return { ...base, view: 'schedule', mode: getSettings().view, anchor: today }
  // Earlier versions had the month only: calendar/2026-12.
  if (isMonth(first)) {
    return { ...base, view: 'calendar', mode: 'month', anchor: monthOf(today) === first ? today : `${first}-01` }
  }
  const mode = calendarModes.find((value) => value === first) ?? getSettings().view
  return { ...base, view: 'calendar', mode, anchor: second && isIsoDate(second) ? second : today }
}

export function formatRoute(route: Route): string {
  const params = new URLSearchParams()
  if (route.day) params.set('day', route.day)
  if (route.entry) params.set('entry', route.entry)
  const path = route.view === 'calendar' ? `calendar/${route.mode}/${route.anchor}` : 'schedule'
  const query = params.toString()
  return `#/${path}${query ? `?${query}` : ''}`
}

export function useRoute() {
  const [route, setRoute] = useState(() => parseRoute(window.location.hash))

  useEffect(() => {
    const read = () => setRoute(parseRoute(window.location.hash))
    window.addEventListener('popstate', read)
    window.addEventListener('hashchange', read)
    // The address may have changed between the first drawing of the page and now.
    read()
    return () => {
      window.removeEventListener('popstate', read)
      window.removeEventListener('hashchange', read)
    }
  }, [])

  /** [push] adds a history entry, so that Back undoes the step. */
  const go = useCallback((change: Partial<Route>, push = false) => {
    const next = { ...parseRoute(window.location.hash), ...change }
    const state = push ? { pushed: true } : window.history.state
    if (push) window.history.pushState(state, '', formatRoute(next))
    else window.history.replaceState(state, '', formatRoute(next))
    setRoute(next)
  }, [])

  /** Closes something opened with [go]: the same as Back when there is a step to undo. */
  const close = useCallback(
    (change: Partial<Route>) => {
      if (window.history.state?.pushed) window.history.back()
      else go(change)
    },
    [go],
  )

  return { route, go, close }
}
