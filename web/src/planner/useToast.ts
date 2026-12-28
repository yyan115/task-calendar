import { useRef, useState } from 'react'
import { SECOND_MILLIS } from '../constants'

const SHOWN_SECONDS = 6

export interface Message {
  label: string
  entryId: string
  dueDate: string
}

/** A message that goes away after a few seconds. */
export function useToast() {
  const [message, setMessage] = useState<Message | null>(null)
  const timer = useRef(0)

  const show = (next: Message | null) => {
    window.clearTimeout(timer.current)
    setMessage(next)
    if (!next) return
    timer.current = window.setTimeout(() => {
      setMessage(null)
    }, SHOWN_SECONDS * SECOND_MILLIS)
  }

  return { message, show }
}
