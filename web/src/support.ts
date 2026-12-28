/**
 * Whether the browser is new enough for the security features that the page relies on. Import maps
 * came to every engine no earlier than those features did.
 */
export function isSupportedBrowser(): boolean {
  const supports = Reflect.get(HTMLScriptElement, 'supports') as
    | ((type: string) => boolean)
    | undefined
  return supports?.call(HTMLScriptElement, 'importmap') === true
}
