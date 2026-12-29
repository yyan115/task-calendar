/** The value, which a test needs to be there. */
export function found<T>(value: T | null | undefined): T {
  if (value === null || value === undefined) throw new Error('It is not on the page')
  return value
}
