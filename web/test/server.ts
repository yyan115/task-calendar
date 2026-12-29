// A server in memory, which the page reaches through fetch.
import type { AgendaItem, DueList, EntryDetail, SessionInfo } from '../src/types'

export interface Call {
  method: string
  path: string
  body: unknown
}

export interface Failure {
  status: number
  error?: string
  /** The answer as it is, in place of JSON. */
  text?: string
}

type Answer = (call: Call) => Response

const OK = 200
const CREATED = 201
const UNAUTHORIZED = 401
const NOT_FOUND = 404

const json = (body: unknown, status = OK) => new Response(JSON.stringify(body), { status })
const done = () => new Response(null, { status: 204 })

export const item = (change: Partial<AgendaItem> = {}): AgendaItem => ({
  entryId: 'e1',
  title: 'Water plants',
  type: 'TASK',
  date: '2027-01-02',
  startTime: null,
  endTime: null,
  state: 'DUE',
  actedDate: null,
  remark: '',
  repeat: null,
  ...change,
})

export const detail = (change: Partial<EntryDetail> = {}): EntryDetail => ({
  entry: {
    id: 'e1',
    title: 'Water plants',
    type: 'TASK',
    date: '2027-01-02',
    startTime: null,
    endTime: null,
    repeat: null,
    rule: 'FIXED',
    alertTime: null,
    notes: '',
  },
  pending: '2027-01-02',
  formDate: '2027-01-02',
  records: [],
  ...change,
})

export class FakeServer {
  signedIn = true
  password = 'correct horse'
  calendar: AgendaItem[] = []
  due: DueList = { overdue: [], today: [], upcoming: [] }
  details = new Map<string, EntryDetail>()
  sessions: SessionInfo[] = []
  calls: Call[] = []
  /** Requests that fail, by "METHOD /path", with a status or as a lost connection. */
  failures = new Map<string, Failure | 'offline'>()
  /** Requests whose answers wait until [release] is called. */
  held = new Set<string>()
  private waiting: (() => void)[] = []

  release() {
    this.held.clear()
    this.waiting.splice(0).forEach((send) => {
      send()
    })
  }

  install() {
    window.fetch = (input, init) => this.handle(input, init)
    return this
  }

  made(method: string, path: string): Call[] {
    return this.calls.filter((call) => call.method === method && call.path.startsWith(path))
  }

  private handle(input: RequestInfo | URL, init?: RequestInit): Promise<Response> {
    const url = new URL(input instanceof Request ? input.url : input, 'http://localhost')
    const method = init?.method ?? 'GET'
    const path = url.pathname.replace('/api', '')
    const body = typeof init?.body === 'string' ? (JSON.parse(init.body) as unknown) : undefined
    const call = { method, path, body }
    this.calls.push(call)
    const key = `${method} ${path}`
    if (!this.held.has(key)) return this.reply(call)
    return new Promise((resolve, reject) => {
      this.waiting.push(() => {
        this.reply(call).then(resolve, reject)
      })
    })
  }

  private reply(call: Call): Promise<Response> {
    const failure = this.failures.get(`${call.method} ${call.path}`)
    if (failure === 'offline') return Promise.reject(new TypeError('offline'))
    if (failure?.text) return Promise.resolve(new Response(failure.text, { status: failure.status }))
    if (failure) return Promise.resolve(json(failure.error ? { error: failure.error } : 'no', failure.status))
    return Promise.resolve(this.answer(call))
  }

  private answer(call: Call): Response {
    if (call.path === '/login') return this.login(call)
    if (!this.signedIn) return json({ error: 'Unauthorized' }, UNAUTHORIZED)
    const routes: [RegExp, Answer][] = [
      [/^GET \/session$/, done],
      [/^GET \/calendar$/, () => json(this.calendar)],
      [/^GET \/due$/, () => json(this.due)],
      [/^GET \/sessions$/, () => json(this.sessions)],
      [/^GET \/entries\//, ({ path }) => this.entry(path)],
      [/^PUT \/entries\//, ({ body }) => json(body)],
      [/^POST \/entries$/, ({ body }) => json(body, CREATED)],
    ]
    const found = routes.find(([route]) => route.test(`${call.method} ${call.path}`))
    return found ? found[1](call) : done()
  }

  private login(call: Call): Response {
    const given = (call.body as { password: string }).password
    if (given !== this.password) return json({ error: 'Wrong password' }, UNAUTHORIZED)
    this.signedIn = true
    return json({ token: 't' })
  }

  private entry(path: string): Response {
    const found = this.details.get(path.replace('/entries/', ''))
    return found ? json(found) : json({ error: 'Not found' }, NOT_FOUND)
  }
}
