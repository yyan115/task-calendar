// Colour arithmetic of the sRGB standard and the contrast formula of WCAG.

const HEX_RADIX = 16
const HEX_DIGITS = 2
const CHANNEL_MAX = 255
const RED = 0
const GREEN = 1
const BLUE = 2

const channel = (hex: string, index: number) => {
  const from = 1 + index * HEX_DIGITS
  return parseInt(hex.slice(from, from + HEX_DIGITS), HEX_RADIX)
}

// The transfer function of sRGB.
const LINEAR_LIMIT = 0.04045
const LINEAR_SLOPE = 12.92
const OFFSET = 0.055
const SCALE = 1.055
const GAMMA = 2.4

const linear = (value: number) => {
  const scaled = value / CHANNEL_MAX
  return scaled <= LINEAR_LIMIT ? scaled / LINEAR_SLOPE : ((scaled + OFFSET) / SCALE) ** GAMMA
}

// The weights of the channels in relative luminance, and the flare that WCAG adds.
const RED_WEIGHT = 0.2126
const GREEN_WEIGHT = 0.7152
const BLUE_WEIGHT = 0.0722
const FLARE = 0.05

export const luminance = (hex: string) =>
  RED_WEIGHT * linear(channel(hex, RED)) +
  GREEN_WEIGHT * linear(channel(hex, GREEN)) +
  BLUE_WEIGHT * linear(channel(hex, BLUE))

/** WCAG contrast ratio of two colours. 4.5 is the limit for text. */
export function contrast(first: string, second: string): number {
  const a = luminance(first)
  const b = luminance(second)
  return (Math.max(a, b) + FLARE) / (Math.min(a, b) + FLARE)
}

/** [amount] of [to] on top of [from]. */
export function mix(from: string, to: string, amount: number): string {
  const part = (index: number) =>
    Math.round(channel(from, index) + (channel(to, index) - channel(from, index)) * amount)
      .toString(HEX_RADIX)
      .padStart(HEX_DIGITS, '0')
  return `#${part(RED)}${part(GREEN)}${part(BLUE)}`.toUpperCase()
}
