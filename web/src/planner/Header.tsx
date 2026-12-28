import { Icon } from '../Icon'
import { text } from '../strings'

interface Props {
  calendar: boolean
  onView: (view: 'calendar' | 'schedule') => void
  onNew: () => void
  onSettings: () => void
  onSignOut: () => void
}

function Views({ calendar, onView }: Pick<Props, 'calendar' | 'onView'>) {
  return (
    <nav aria-label={text.views}>
      <button aria-current={calendar ? 'page' : undefined} onClick={() => onView('calendar')}>
        {text.calendar}
      </button>
      <button aria-current={calendar ? undefined : 'page'} onClick={() => onView('schedule')}>
        {text.schedule}
      </button>
    </nav>
  )
}

export function Header({ calendar, onView, onNew, onSettings, onSignOut }: Props) {
  return (
    <header className="top">
      <h1>{text.appName}</h1>
      <Views calendar={calendar} onView={onView} />
      <span className="spacer" />
      <button className="button primary compact" onClick={onNew}>
        <Icon name="add" />
        <span>{text.newButton}</span>
      </button>
      <button className="button compact" onClick={onSettings}>
        <span className="narrow-only">
          <Icon name="settings" />
        </span>
        <span>{text.settings}</span>
      </button>
      <button className="button compact" onClick={onSignOut}>
        <span className="narrow-only">
          <Icon name="signOut" />
        </span>
        <span>{text.signOut}</span>
      </button>
    </header>
  )
}
