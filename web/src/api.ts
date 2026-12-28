import { text } from './strings'
import type { Action, AgendaItem, DueList, Entry, EntryDetail, EntryDraft } from './types'

export class ApiError extends Error {
  readonly status: number

  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

const UNREACHABLE = 0

const errorOf = async (response: Response): Promise<string> => {
  const body: unknown = await response.json().catch(() => null)
  const known = typeof body === 'object' && body !== null && 'error' in body
  return known && typeof body.error === 'string' ? body.error : text.requestFailed
}

async function send(method: string, path: string, body?: unknown): Promise<Response> {
  const request: RequestInit =
    body === undefined
      ? { method }
      : { method, headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
  const response = await fetch(`/api${path}`, request).catch(() => {
    throw new ApiError(UNREACHABLE, text.serverUnreachable)
  })
  if (!response.ok) throw new ApiError(response.status, await errorOf(response))
  return response
}

/** The answer of a request that returns something. The server's types are mirrored in types.ts. */
const answer = async (method: string, path: string, body?: unknown): Promise<unknown> =>
  (await send(method, path, body)).json()

const command = async (method: string, path: string, body?: unknown): Promise<void> => {
  await send(method, path, body)
}

export const api = {
  session: () => command('GET', '/session'),
  login: (password: string) => command('POST', '/login', { password }),
  logout: () => command('POST', '/logout'),
  calendar: async (from: string, to: string, today: string) =>
    (await answer('GET', `/calendar?from=${from}&to=${to}&today=${today}`)) as AgendaItem[],
  due: async (today: string) => (await answer('GET', `/due?today=${today}`)) as DueList,
  entry: async (id: string) => (await answer('GET', `/entries/${id}`)) as EntryDetail,
  create: async (draft: EntryDraft) => (await answer('POST', '/entries', draft)) as Entry,
  update: async (id: string, draft: EntryDraft) => (await answer('PUT', `/entries/${id}`, draft)) as Entry,
  remove: (id: string) => command('DELETE', `/entries/${id}`),
  record: (id: string, dueDate: string, action: Action, actedDate: string, remark: string) =>
    command('POST', `/entries/${id}/records`, { dueDate, action, actedDate, remark }),
  removeRecord: (id: string, dueDate: string) => command('DELETE', `/entries/${id}/records/${dueDate}`),
}
