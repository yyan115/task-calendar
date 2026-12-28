import { useState, type SubmitEvent } from 'react'
import { api } from './api'
import { messageOf } from './errors'
import { text } from './strings'

export function Login({ onSignedIn }: { onSignedIn: () => void }) {
  const [password, setPassword] = useState('')
  const [error, setError] = useState('')

  async function signIn() {
    try {
      await api.login(password)
      onSignedIn()
    } catch (failure) {
      setError(messageOf(failure))
    }
  }

  const submit = (event: SubmitEvent<HTMLFormElement>) => {
    event.preventDefault()
    void signIn()
  }

  return (
    <form className="login" onSubmit={submit}>
      <h1>{text.appName}</h1>
      <label className="field">
        {text.password}
        <input type="password" autoFocus required value={password} onChange={(e) => setPassword(e.target.value)} />
      </label>
      {error && (
        <p role="alert" className="error">
          {error}
        </p>
      )}
      <button type="submit" className="button primary">
        {text.signIn}
      </button>
    </form>
  )
}
