import { useCallback, useEffect, useState } from 'react'
import { isIsoDate, monthOf, todayIso } from './format'

/** What is shown, kept in the address, so that Back and reloading return to the same place. */
export interface Route {
  view: 'calendar' | 'agenda'
  month: string
  /** The selected day. */
  day: string | null
  /** The entry whose details are open. */
  entry: string | null
}

export function parseRoute(hash: string): Route {
  const [path, query] = hash.replace(/^#\/?/, '').split('?')
  const [view, month] = path.split('/')
  const params = new URLSearchParams(query)
  const day = params.get('day')
  return {
    view: view === 'agenda' ? 'agenda' : 'calendar',
    month: /^\d{4}-(0[1-9]|1[0-2])$/.test(month ?? '') ? month : monthOf(todayIso()),
    day: day && isIsoDate(day) ? day : null,
    entry: params.get('entry'),
  }
}

export function formatRoute(route: Route): string {
  const params = new URLSearchParams()
  if (route.day) params.set('day', route.day)
  if (route.entry) params.set('entry', route.entry)
  const path = route.view === 'calendar' ? `calendar/${route.month}` : 'agenda'
  const query = params.toString()
  return `#/${path}${query ? `?${query}` : ''}`
}

export function useRoute() {
  const [route, setRoute] = useState(() => parseRoute(window.location.hash))

  useEffect(() => {
    const read = () => setRoute(parseRoute(window.location.hash))
    window.addEventListener('popstate', read)
    window.addEventListener('hashchange', read)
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
