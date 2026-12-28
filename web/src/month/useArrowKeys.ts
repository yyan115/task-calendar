import { useEffect, useRef, type KeyboardEvent, type RefObject } from 'react'
import { DAYS_PER_WEEK } from '../constants'
import { addDays, monthOf } from '../format/dates'

const steps: Record<string, number> = {
  ArrowLeft: -1,
  ArrowRight: 1,
  ArrowUp: -DAYS_PER_WEEK,
  ArrowDown: DAYS_PER_WEEK,
}

/** Arrow keys move the focus between days, into the next month when needed. */
export function useArrowKeys(grid: RefObject<HTMLDivElement | null>, month: string, onAnchor: (date: string) => void) {
  const wanted = useRef<string | null>(null)

  const focusWanted = () => {
    if (!wanted.current) return
    const found = grid.current?.querySelector<HTMLElement>(`[data-date="${wanted.current}"]`)
    found?.focus()
    wanted.current = null
  }
  useEffect(focusWanted)

  return (event: KeyboardEvent, day: string) => {
    const step = steps[event.key]
    if (step === undefined) return
    event.preventDefault()
    const next = addDays(day, step)
    wanted.current = next
    if (monthOf(next) !== month) onAnchor(next)
    else focusWanted()
  }
}
