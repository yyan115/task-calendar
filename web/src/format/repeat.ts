import { text } from '../strings'
import type { Repeat } from '../types'

const unitName = { DAY: 'day', WEEK: 'week', MONTH: 'month', YEAR: 'year' } as const

export function repeatSummary(repeat: Repeat | null): string {
  if (!repeat) return text.never
  const unit = unitName[repeat.unit]
  return repeat.interval === 1 ? `Every ${unit}` : `Every ${repeat.interval} ${unit}s`
}
