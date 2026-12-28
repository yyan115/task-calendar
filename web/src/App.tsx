import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from './api'
import { messageOf } from './errors'
import { Login } from './Login'
import { Planner } from './planner/Planner'
import { useSettings } from './settings'
import { text } from './strings'

type Session = 'checking' | 'signed-in' | 'signed-out'

const UNAUTHORIZED = 401

function useSession() {
  const [session, setSession] = useState<Session>('checking')
  const [error, setError] = useState('')

  useEffect(() => {
    api.session().then(
      () => setSession('signed-in'),
      (failure: unknown) => {
        if (!(failure instanceof ApiError && failure.status === UNAUTHORIZED)) setError(messageOf(failure))
        setSession('signed-out')
      },
    )
  }, [])

  const signedOut = useCallback(() => setSession('signed-out'), [])
  const signedIn = () => setSession('signed-in')
  return { session, error, signedIn, signedOut }
}

export function App() {
  // Everything is drawn again when a setting changes, so that dates and times are written anew.
  useSettings()
  const { session, error, signedIn, signedOut } = useSession()

  if (session === 'checking') return <p className="empty banner">{text.loading}</p>
  if (session === 'signed-out') {
    return (
      <main className="login-page">
        {error && (
          <p role="alert" className="error">
            {error}
          </p>
        )}
        <Login onSignedIn={signedIn} />
      </main>
    )
  }
  return <Planner onSignedOut={signedOut} />
}
