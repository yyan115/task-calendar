import { useState } from 'react'
import type { ResultTarget } from '../ResultDialog'
import type { EntryDetail } from '../types'

export interface FormTarget {
  detail?: EntryDetail | undefined
  date: string
  time?: string | undefined
}

/** Which dialog is open. */
export function useDialogs() {
  const [form, setForm] = useState<FormTarget | null>(null)
  const [result, setResult] = useState<ResultTarget | null>(null)
  const [picking, setPicking] = useState(false)
  const [settings, setSettings] = useState(false)
  return { form, setForm, result, setResult, picking, setPicking, settings, setSettings }
}

export type Dialogs = ReturnType<typeof useDialogs>
