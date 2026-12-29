// expect: react-hooks/rules-of-hooks
import { useState } from 'react'

export function Branch({ show }: { show: boolean }) {
  if (show) {
    const [count] = useState(0)
    return <p>{count}</p>
  }
  return null
}
