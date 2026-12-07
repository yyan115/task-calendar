import type { SelectHTMLAttributes } from 'react'

/** A drop-down list with an arrow in the colour of the theme. */
export function Select({ children, ...props }: SelectHTMLAttributes<HTMLSelectElement>) {
  return (
    <span className="select">
      <select {...props}>{children}</select>
    </span>
  )
}
