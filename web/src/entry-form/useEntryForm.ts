import { useEffect, useState, type SubmitEvent } from 'react'
import { api } from '../api'
import { messageOf } from '../errors'
import { randomKey } from '../randomKey'
import type { Entry } from '../types'
import { draftOf, initialForm, type FormState } from './draft'

export type SetField = <K extends keyof FormState>(key: K, value: FormState[K]) => void

/** Warns before the page is closed or reloaded with typed changes. */
function useLeaveWarning(dirty: boolean) {
  useEffect(() => {
    if (!dirty) return undefined
    const warn = (event: BeforeUnloadEvent) => {
      event.preventDefault()
    }
    window.addEventListener('beforeunload', warn)
    return () => {
      window.removeEventListener('beforeunload', warn)
    }
  }, [dirty])
}

export function useEntryForm(entry: Entry | undefined, date: string, time: string | undefined, onSaved: () => void) {
  const [initial] = useState(() => initialForm(entry, date, time))
  const [form, setForm] = useState(initial)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)
  const [key] = useState(randomKey)
  const dirty = JSON.stringify(form) !== JSON.stringify(initial)
  useLeaveWarning(dirty)

  const set: SetField = (key, value) => {
    setForm((current) => ({ ...current, [key]: value }))
  }

  async function save() {
    setBusy(true)
    try {
      await (entry ? api.update(entry.id, draftOf(form)) : api.create(draftOf(form), key))
      onSaved()
    } catch (failure) {
      setError(messageOf(failure))
      setBusy(false)
    }
  }

  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    void save()
  }

  return { form, set, error, busy, dirty, submit }
}
