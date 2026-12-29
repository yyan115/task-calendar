import { useEffect, useRef } from 'react'
import { HOURS_PER_DAY, MINUTES_PER_HOUR } from '../constants'

const MORNING_HOUR = 7
/** The label of an hour is centred on its line, so the scrolling stops a little above the hour. */
const ABOVE_PIXELS = 12

/** Scrolls once: a little before now when today is shown, and to the morning otherwise. */
export function useScrollToHour(showsToday: boolean, now: number) {
  const scroller = useRef<HTMLDivElement>(null)
  const body = useRef<HTMLDivElement>(null)
  const placed = useRef(false)

  useEffect(() => {
    const element = scroller.current
    const hours = body.current
    /* v8 ignore next -- React sets both refs before it runs the effect. */
    if (!element || !hours) return
    if (placed.current) return
    placed.current = true
    const hour = showsToday ? Math.max(0, Math.floor(now / MINUTES_PER_HOUR) - 1) : MORNING_HOUR
    element.scrollTop = Math.max(0, (hours.offsetHeight / HOURS_PER_DAY) * hour - ABOVE_PIXELS)
  }, [showsToday, now])

  return { scroller, body }
}
