import { useEffect, useState } from 'react'
import { api } from '../api'
import { messageOf } from '../errors'
import type { EntryDetail } from '../types'

/** The details of an entry, loaded again when [version] changes, and removing it. */
export function useEntry(id: string, version: number, onDeleted: () => void) {
  const [detail, setDetail] = useState<EntryDetail | null>(null)
  const [error, setError] = useState('')

  useEffect(() => {
    let current = true
    api.entry(id).then(
      (value) => {
        if (!current) return
        setDetail(value)
        setError('')
      },
      (failure: unknown) => {
        if (current) setError(messageOf(failure))
      },
    )
    return () => {
      current = false
    }
  }, [id, version])

  async function remove() {
    try {
      await api.remove(id)
      onDeleted()
    } catch (failure) {
      setError(messageOf(failure))
    }
  }

  return { detail: detail?.entry.id === id ? detail : null, error, remove }
}
