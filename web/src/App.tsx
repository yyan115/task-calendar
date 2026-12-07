import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from './api'
import { Login } from './Login'
import { Planner } from './Planner'
import { useSettings } from './settings'
import { text } from './strings'

type Session = 'checking' | 'signed-in' | 'signed-out'

export function App() {
  // Everything is drawn again when a setting changes, so that dates and times are written anew.
  useSettings()
  const [session, setSession] = useState<Session>('checking')
  const [error, setError] = useState('')

  useEffect(() => {
    api.session().then(
      () => setSession('signed-in'),
      (failure: ApiError) => {
        if (failure.status !== 401) setError(failure.message)
        setSession('signed-out')
      },
    )
  }, [])

  const signedOut = useCallback(() => setSession('signed-out'), [])

  if (session === 'checking') return <p className="empty banner">{text.loading}</p>
  if (session === 'signed-out') {
    return (
      <main className="login-page">
        {error && <p role="alert" className="error">{error}</p>}
        <Login onSignedIn={() => setSession('signed-in')} />
      </main>
    )
  }
  return <Planner onSignedOut={signedOut} />
}
