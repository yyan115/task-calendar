import { useCallback, useEffect, useState, type SubmitEvent } from 'react'
import { api } from '../api'
import { messageOf } from '../errors'
import { toIso } from '../format/dates'
import { shortDate } from '../format/text'
import { text } from '../strings'
import type { SessionInfo } from '../types'

/** Asks for the password again, then signs a device out. */
function EndForm({ session, onEnded }: { session: SessionInfo; onEnded: () => void }) {
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')

  async function end() {
    try {
      await api.endSession(session.id, password)
      onEnded()
    } catch (failure) {
      setError(messageOf(failure))
    }
  }

  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    void end()
  }

  return (
    <form className="device-end" onSubmit={submit}>
      <label className="field">
        {text.confirmPassword}
        <input type="password" autoFocus required value={password} onChange={(e) => setPassword(e.target.value)} />
      </label>
      {error && (
        <p role="alert" className="error">
          {error}
        </p>
      )}
      <button type="submit" className="button danger">
        {text.signOut}
      </button>
    </form>
  )
}

const kinds: Record<SessionInfo['device'], string> = { APP: text.phoneApp, BROWSER: text.browser }

function Device({ session, onEnded }: { session: SessionInfo; onEnded: () => void }) {
  const [ending, setEnding] = useState(false)
  const name = `${kinds[session.device]} at ${session.client}`
  return (
    <li>
      <div className="device">
        <div>
          <p>{name}</p>
          <p className="label">
            {session.current ? text.thisDevice : text.lastUsed(shortDate(toIso(new Date(session.used))))}
          </p>
        </div>
        {!session.current && !ending && (
          <button type="button" className="button outlined" onClick={() => setEnding(true)}>
            {text.signOutDevice(name)}
          </button>
        )}
      </div>
      {ending && <EndForm session={session} onEnded={onEnded} />}
    </li>
  )
}

/** The devices and browsers that are signed in to the server. */
export function DeviceSettings() {
  const [sessions, setSessions] = useState<SessionInfo[]>([])
  const [error, setError] = useState('')

  const load = useCallback(() => {
    api.sessions().then(setSessions, (failure: unknown) => setError(messageOf(failure)))
  }, [])

  useEffect(load, [load])

  return (
    <section aria-labelledby="settings-devices">
      <h3 id="settings-devices">{text.devices}</h3>
      {error && (
        <p role="alert" className="error">
          {error}
        </p>
      )}
      <ul className="devices">
        {sessions.map((session) => (
          <Device key={session.id} session={session} onEnded={load} />
        ))}
      </ul>
    </section>
  )
}
