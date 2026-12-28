import { useEffect, useState } from 'react'
import { MINUTES_PER_HOUR, SECOND_MILLIS } from '../constants'

const REFRESH_SECONDS = 30

function read(): number {
  const now = new Date()
  return now.getHours() * MINUTES_PER_HOUR + now.getMinutes()
}

/** The time of day, in minutes, drawn again every half minute. */
export function useNow(): number {
  const [minutes, setMinutes] = useState(read)
  useEffect(() => {
    const timer = window.setInterval(() => {
      setMinutes(read())
    }, REFRESH_SECONDS * SECOND_MILLIS)
    return () => {
      window.clearInterval(timer)
    }
  }, [])
  return minutes
}
