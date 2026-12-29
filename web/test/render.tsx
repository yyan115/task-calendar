import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { App } from '../src/App'
import { todayIso } from '../src/format/dates'
import { media, WIDE } from './media'
import { FakeServer, item } from './server'

export const today = todayIso()

/** The page with a signed in server that holds one task due today, on a wide or narrow screen. */
export async function openPage(
  change: (server: FakeServer) => void = () => undefined,
  wide = true,
) {
  const server = new FakeServer().install()
  server.calendar = [item({ date: today })]
  server.due = { overdue: [], today: [item({ date: today })], upcoming: [] }
  change(server)
  media.set(WIDE, wide)
  const user = userEvent.setup()
  const view = render(<App />)
  await screen.findByRole('button', { name: 'New' })
  return { server, user, ...view }
}

export const click = (user: ReturnType<typeof userEvent.setup>, name: string | RegExp) =>
  user.click(screen.getByRole('button', { name }))
