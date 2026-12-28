import { text } from '../strings'
import type { Message } from './useToast'

export function Toast({ message, onUndo }: { message: Message | null; onUndo: (message: Message) => void }) {
  return (
    <div role="status" className="toast-area">
      {message && (
        <div className="toast">
          <span>{message.label}</span>
          <button onClick={() => onUndo(message)}>{text.undo}</button>
        </div>
      )}
    </div>
  )
}
