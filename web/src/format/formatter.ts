// Dates and times are written the way the language of the browser writes them.

const formatters = new Map<string, Intl.DateTimeFormat>()

export function formatter(options: Intl.DateTimeFormatOptions): Intl.DateTimeFormat {
  const key = JSON.stringify(options)
  let found = formatters.get(key)
  if (!found) {
    found = new Intl.DateTimeFormat(undefined, options)
    formatters.set(key, found)
  }
  return found
}
