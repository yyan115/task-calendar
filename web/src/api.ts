import { text } from './strings'
import type { Action, AgendaItem, DueList, Entry, EntryDetail, EntryDraft } from './types'

export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  let response: Response
  try {
    response = await fetch(`/api${path}`, {
      method,
      headers: body === undefined ? undefined : { 'Content-Type': 'application/json' },
      body: body === undefined ? undefined : JSON.stringify(body),
    })
  } catch {
    throw new ApiError(0, text.serverUnreachable)
  }
  if (!response.ok) {
    const error = await response.json().catch(() => null)
    throw new ApiError(response.status, error?.error ?? text.requestFailed)
  }
  const answer = await response.text()
  return (answer ? JSON.parse(answer) : undefined) as T
}

export const api = {
  session: () => request<void>('GET', '/session'),
  login: (password: string) => request<void>('POST', '/login', { password }),
  logout: () => request<void>('POST', '/logout'),
  calendar: (from: string, to: string, today: string) =>
    request<AgendaItem[]>('GET', `/calendar?from=${from}&to=${to}&today=${today}`),
  due: (today: string) => request<DueList>('GET', `/due?today=${today}`),
  entry: (id: string) => request<EntryDetail>('GET', `/entries/${id}`),
  create: (draft: EntryDraft) => request<Entry>('POST', '/entries', draft),
  update: (id: string, draft: EntryDraft) => request<Entry>('PUT', `/entries/${id}`, draft),
  remove: (id: string) => request<void>('DELETE', `/entries/${id}`),
  record: (id: string, dueDate: string, action: Action, actedDate: string, remark: string) =>
    request<void>('POST', `/entries/${id}/records`, { dueDate, action, actedDate, remark }),
  removeRecord: (id: string, dueDate: string) => request<void>('DELETE', `/entries/${id}/records/${dueDate}`),
}
