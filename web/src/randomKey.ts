const KEY_BYTES = 16
const HEX = 16
/** The byte that carries the version, and the values that its high half may take. */
const VERSION_AT = 6
const VERSION_4 = 0x40
const VERSION_VALUES = 0x10
/** The byte that carries the variant, and the values of its other six bits. */
const VARIANT_AT = 8
const VARIANT_1 = 0x80
const VARIANT_VALUES = 0x40
const GROUPS = /^(.{8})(.{4})(.{4})(.{4})(.{12})$/

/**
 * A random identifier in the form of a version 4 UUID. `crypto.randomUUID` exists only over HTTPS,
 * and the page is also used over plain HTTP on the local network.
 */
export function randomKey(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(KEY_BYTES))
  bytes[VERSION_AT] = ((bytes[VERSION_AT] ?? 0) % VERSION_VALUES) + VERSION_4
  bytes[VARIANT_AT] = ((bytes[VARIANT_AT] ?? 0) % VARIANT_VALUES) + VARIANT_1
  const digits = Array.from(bytes, (byte) => byte.toString(HEX).padStart(2, '0')).join('')
  return digits.replace(GROUPS, '$1-$2-$3-$4-$5')
}
