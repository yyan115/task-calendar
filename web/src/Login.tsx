import { useState, type FormEvent } from 'react'
import { api } from './api'
import { text } from './strings'

export function Login({ onSignedIn }: { onSignedIn: () => void }) {
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')

  async function submit(event: FormEvent) {
    event.preventDefault()
    try {
      await api.login(password)
      onSignedIn()
    } catch (failure) {
      setError((failure as Error).message)
    }
  }

  return (
    <form className="login" onSubmit={submit}>
      <h1>{text.appName}</h1>
      <label className="field">
        {text.password}
        <input type="password" autoFocus required value={password} onChange={(e) => setPassword(e.target.value)} />
      </label>
      {error && <p role="alert" className="error">{error}</p>}
      <button type="submit" className="button primary">{text.signIn}</button>
    </form>
  )
}
