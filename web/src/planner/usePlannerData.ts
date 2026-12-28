import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from '../api'
import { HOUR_MILLIS } from '../constants'
import { todayIso } from '../format/dates'
import { messageOf } from '../errors'
import type { AgendaItem, DueList } from '../types'

const UNAUTHORIZED = 401
const noDue: DueList = { overdue: [], today: [], upcoming: [] }

/** Today and a version that grows on every reload. Other devices change data, so the page reloads. */
function useReload() {
  const [today, setToday] = useState(todayIso)
  const [version, setVersion] = useState(0)

  const reload = useCallback(() => {
    setToday(todayIso())
    setVersion((value) => value + 1)
  }, [])

  useEffect(() => {
    window.addEventListener('focus', reload)
    const hourly = window.setInterval(reload, HOUR_MILLIS)
    return () => {
      window.removeEventListener('focus', reload)
      window.clearInterval(hourly)
    }
  }, [reload])

  return { today, version, reload }
}

/** The items between two days and what is due, and changes that reload them. */
export function usePlannerData(from: string, to: string, onSignedOut: () => void) {
  const { today, version, reload } = useReload()
  const [items, setItems] = useState<AgendaItem[]>([])
  const [due, setDue] = useState<DueList>(noDue)
  const [error, setError] = useState('')

  useEffect(() => {
    let current = true
    Promise.all([api.calendar(from, to, today), api.due(today)]).then(
      ([calendar, dueList]) => {
        if (!current) return
        setItems(calendar)
        setDue(dueList)
        setError('')
      },
      (failure: unknown) => {
        if (!current) return
        if (failure instanceof ApiError && failure.status === UNAUTHORIZED) onSignedOut()
        else setError(messageOf(failure))
      },
    )
    return () => {
      current = false
    }
  }, [from, to, today, version, onSignedOut])

  const attempt = async (change: () => Promise<void>) => {
    try {
      await change()
      reload()
    } catch (failure) {
      setError(messageOf(failure))
    }
  }

  return { today, version, items, due, error, reload, attempt }
}

export type PlannerData = ReturnType<typeof usePlannerData>
