import { useCallback, useEffect, useState } from 'react'
import { api, ApiError } from './api'
import { CalendarPage } from './CalendarPage'
import { Login } from './Login'

type Session = 'checking' | 'signed-in' | 'signed-out'

export function App() {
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

  if (session === 'checking') return <p className="muted banner">Loading</p>
  if (session === 'signed-out') {
    return (
      <>
        {error && <p role="alert" className="error banner">{error}</p>}
        <Login onSignedIn={() => setSession('signed-in')} />
      </>
    )
  }
  return <CalendarPage onSignedOut={signedOut} />
}
