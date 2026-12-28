package app.taskcalendar.ui.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Palette
import app.taskcalendar.ui.theme.palettes.forestDark
import app.taskcalendar.ui.theme.palettes.forestLight
import app.taskcalendar.ui.theme.palettes.graphiteDark
import app.taskcalendar.ui.theme.palettes.graphiteLight
import app.taskcalendar.ui.theme.palettes.indigoDark
import app.taskcalendar.ui.theme.palettes.indigoLight
import app.taskcalendar.ui.theme.palettes.navyDark
import app.taskcalendar.ui.theme.palettes.navyLight
import app.taskcalendar.ui.theme.palettes.roseDark
import app.taskcalendar.ui.theme.palettes.roseLight
import kotlin.math.max
import kotlin.math.min

// The colours of the app are chosen in this package, and nowhere else. The web page uses the same
// values (web/src/theme). The fixed palettes are Material 3 tonal palettes. Each role has the tone
// that Material 3 assigns to it.

/** The flare that WCAG adds to both luminances. */
private const val FLARE = 0.05f

/** How much of each surface stays when the dark scheme is moved onto black. */
private const val LOW_ON_BLACK = 0.45f
private const val MIDDLE_ON_BLACK = 0.6f
private const val HIGH_ON_BLACK = 0.7f
private const val HIGHEST_ON_BLACK = 0.8f

/** The error roles, which are the same in every palette. */
private class Errors(
    val error: Color,
    val onError: Color,
    val container: Color,
    val onContainer: Color,
)

private val lightErrors = Errors(c(0xBA1A1A), c(0xFFFFFF), c(0xFFDAD6), c(0x410002))
private val darkErrors = Errors(c(0xFFB4AB), c(0x690005), c(0x93000A), c(0xFFDAD6))

/** WCAG contrast ratio of two colours. 4.5 is the limit for text. */
fun contrast(
    first: Color,
    second: Color,
): Float {
    val a = first.luminance()
    val b = second.luminance()
    return (max(a, b) + FLARE) / (min(a, b) + FLARE)
}

private fun spec(
    palette: Palette,
    dark: Boolean,
): Spec {
    val (light, darkened) =
        when (palette) {
            // The dynamic palette comes from the wallpaper. Without one, it looks like the first.
            Palette.NAVY, Palette.DYNAMIC -> navyLight to navyDark

            Palette.INDIGO -> indigoLight to indigoDark

            Palette.FOREST -> forestLight to forestDark

            Palette.ROSE -> roseLight to roseDark

            Palette.GRAPHITE -> graphiteLight to graphiteDark
        }
    return if (dark) darkened else light
}

private fun build(
    spec: Spec,
    dark: Boolean,
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    val errors = if (dark) darkErrors else lightErrors
    return base.copy(
        primary = spec.primary,
        onPrimary = spec.onPrimary,
        primaryContainer = spec.primaryContainer,
        onPrimaryContainer = spec.onPrimaryContainer,
        secondary = spec.secondary,
        onSecondary = spec.onSecondary,
        secondaryContainer = spec.secondaryContainer,
        onSecondaryContainer = spec.onSecondaryContainer,
        tertiary = spec.event,
        onTertiary = spec.onEvent,
        tertiaryContainer = spec.eventContainer,
        onTertiaryContainer = spec.onEventContainer,
        error = errors.error,
        onError = errors.onError,
        errorContainer = errors.container,
        onErrorContainer = errors.onContainer,
        background = spec.background,
        onBackground = spec.onSurface,
        surface = spec.background,
        onSurface = spec.onSurface,
        surfaceVariant = spec.highest,
        onSurfaceVariant = spec.onSurfaceVariant,
        outline = spec.outline,
        outlineVariant = spec.outlineVariant,
        // No screen uses the dim and bright surfaces. They take the nearest surface of the palette.
        surfaceDim = if (dark) spec.background else spec.highest,
        surfaceBright = if (dark) spec.highest else spec.background,
        surfaceContainerLowest = spec.lowest,
        surfaceContainerLow = spec.low,
        surfaceContainer = spec.container,
        surfaceContainerHigh = spec.high,
        surfaceContainerHighest = spec.highest,
        surfaceTint = spec.primary,
        inverseSurface = spec.inverseSurface,
        inverseOnSurface = spec.inverseOnSurface,
        inversePrimary = spec.inversePrimary,
    )
}

/** The dark scheme on black. The surfaces keep their order, a little closer to black. */
private fun onBlack(scheme: ColorScheme): ColorScheme {
    val black = Color.Black
    val highest = lerp(black, scheme.surfaceContainerHighest, HIGHEST_ON_BLACK)
    return scheme.copy(
        background = black,
        surface = black,
        surfaceVariant = highest,
        surfaceDim = black,
        surfaceBright = highest,
        surfaceContainerLowest = black,
        surfaceContainerLow = lerp(black, scheme.surfaceContainerLow, LOW_ON_BLACK),
        surfaceContainer = lerp(black, scheme.surfaceContainer, MIDDLE_ON_BLACK),
        surfaceContainerHigh = lerp(black, scheme.surfaceContainerHigh, HIGH_ON_BLACK),
        surfaceContainerHighest = highest,
    )
}

/** The colours for a palette in light or dark. Dynamic takes them from the wallpaper. */
fun colorSchemeFor(
    appearance: Appearance,
    dark: Boolean,
    context: Context,
): ColorScheme {
    val scheme =
        when {
            appearance.palette == Palette.DYNAMIC && dark -> dynamicDarkColorScheme(context)
            appearance.palette == Palette.DYNAMIC -> dynamicLightColorScheme(context)
            else -> build(spec(appearance.palette, dark), dark)
        }
    return if (dark && appearance.pureBlack) onBlack(scheme) else scheme
}

/** The palettes that have a fixed set of colours, for tests and the picker. */
fun fixedPalettes() = Palette.entries.filter { it != Palette.DYNAMIC }

/** The primary colour, the event colour and the task colour of a fixed palette. For the picker. */
fun swatch(
    palette: Palette,
    dark: Boolean,
): List<Color> {
    val s = spec(palette, dark)
    return listOf(s.primary, s.event, s.primaryContainer)
}
