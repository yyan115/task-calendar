/** The media queries of the browser, which a test sets. */
const matching = new Set<string>()
const listeners = new Map<string, Set<() => void>>()

function listenersOf(query: string): Set<() => void> {
  const found = listeners.get(query) ?? new Set<() => void>()
  listeners.set(query, found)
  return found
}

export const media = {
  match: (query: string): MediaQueryList =>
    ({
      get matches() {
        return matching.has(query)
      },
      media: query,
      addEventListener: (_: string, listener: () => void) => listenersOf(query).add(listener),
      removeEventListener: (_: string, listener: () => void) => listenersOf(query).delete(listener),
    }) as unknown as MediaQueryList,
  set(query: string, matches: boolean) {
    if (matches) matching.add(query)
    else matching.delete(query)
    listenersOf(query).forEach((listener) => {
      listener()
    })
  },
  reset() {
    matching.clear()
  },
}

export const WIDE = '(min-width: 60rem)'
export const DARK = '(prefers-color-scheme: dark)'
