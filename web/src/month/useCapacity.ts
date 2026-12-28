import { useEffect, useRef, useState } from 'react'

const DEFAULT_CAPACITY = 3
/** The space under the number of the day, and between two names, in pixels. */
const NUMBER_GAP = 8
const CHIP_GAP = 2

function capacityOf(grid: HTMLElement): number | null {
  const cell = grid.querySelector<HTMLElement>('.day')
  const number = grid.querySelector<HTMLElement>('.number')
  if (!cell || !number) return null
  const line =
    parseFloat(getComputedStyle(cell).getPropertyValue('--chip-line')) *
    parseFloat(getComputedStyle(document.documentElement).fontSize)
  const room = cell.clientHeight - number.offsetHeight - NUMBER_GAP
  return Math.max(1, Math.floor(room / (line + CHIP_GAP)))
}

/** How many names fit in a day, measured from the size of the cells. */
export function useCapacity() {
  const grid = useRef<HTMLDivElement>(null)
  const [capacity, setCapacity] = useState(DEFAULT_CAPACITY)

  useEffect(() => {
    const element = grid.current
    if (!element) return undefined
    const observer = new ResizeObserver(() => {
      setCapacity((previous) => capacityOf(element) ?? previous)
    })
    observer.observe(element)
    return () => {
      observer.disconnect()
    }
  }, [])

  return { grid, capacity }
}
