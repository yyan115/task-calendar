/** The colour roles of a palette in one of light and dark. */
export interface Spec {
  primary: string
  onPrimary: string
  primaryContainer: string
  onPrimaryContainer: string
  secondary: string
  onSecondary: string
  secondaryContainer: string
  onSecondaryContainer: string
  /** The colour of events. Tasks use the primary colour. */
  event: string
  onEvent: string
  eventContainer: string
  onEventContainer: string
  /** From the page to the highest surface. */
  background: string
  lowest: string
  low: string
  container: string
  high: string
  highest: string
  onSurface: string
  onSurfaceVariant: string
  outline: string
  outlineVariant: string
  inverseSurface: string
  inverseOnSurface: string
  inversePrimary: string
}

/** A palette in light and dark. */
export interface PaletteSpec {
  light: Spec
  dark: Spec
}
