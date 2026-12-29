import { useEffect, useRef, type ReactNode } from 'react'
import { Icon } from './Icon'
import { text } from './strings'

/** A modal built on the native dialog element, which handles focus and the Escape key. */
export function Dialog({ title, onClose, children }: { title: string; onClose: () => void; children: ReactNode }) {
  const ref = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = ref.current
    /* v8 ignore next -- React sets the ref before it runs the effect. */
    if (!dialog) return
    if (dialog.open) return
    dialog.showModal()
    // showModal focuses the first control, so move on to the one that asks for it.
    dialog.querySelector<HTMLElement>('[data-autofocus]')?.focus()
  }, [])

  return (
    <dialog
      ref={ref}
      aria-label={title}
      onCancel={(event) => {
        event.preventDefault()
        // A dialog opened over this one handles its own Escape.
        event.stopPropagation()
        onClose()
      }}
    >
      <div className="dialog-bar">
        <h2>{title}</h2>
        <button type="button" className="icon-button" aria-label={text.close} onClick={onClose}>
          <Icon name="close" />
        </button>
      </div>
      {children}
    </dialog>
  )
}

/** A short question with a safe and a destructive answer. */
export function Confirm(props: {
  title: string
  message: string
  confirm: string
  cancel: string
  onConfirm: () => void
  onCancel: () => void
}) {
  return (
    <Dialog title={props.title} onClose={props.onCancel}>
      <p>{props.message}</p>
      <div className="actions">
        <button type="button" className="button" data-autofocus onClick={props.onCancel}>
          {props.cancel}
        </button>
        <button type="button" className="button danger" onClick={props.onConfirm}>
          {props.confirm}
        </button>
      </div>
    </Dialog>
  )
}
