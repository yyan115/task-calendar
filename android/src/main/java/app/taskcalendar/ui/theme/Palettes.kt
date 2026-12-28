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
import kotlin.math.max
import kotlin.math.min

// Every colour of the app is chosen here, and nowhere else. The web page uses the same values (web/src/themes.ts).
// The fixed palettes are Material 3 tonal palettes. Each role has the tone that Material 3 assigns to it.

private fun c(rgb: Long) = Color(0xFF000000 or rgb)

/** WCAG contrast ratio of two colours. 4.5 is the limit for text. */
fun contrast(
    first: Color,
    second: Color,
): Float {
    val a = first.luminance()
    val b = second.luminance()
    return (max(a, b) + 0.05f) / (min(a, b) + 0.05f)
}

/** The colour roles of a palette in one of light and dark. */
private class Spec(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    /** The colour of events. Tasks use the primary colour. */
    val event: Color,
    val onEvent: Color,
    val eventContainer: Color,
    val onEventContainer: Color,
    /** From the page to the highest surface. */
    val background: Color,
    val lowest: Color,
    val low: Color,
    val container: Color,
    val high: Color,
    val highest: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val inverseSurface: Color,
    val inverseOnSurface: Color,
    val inversePrimary: Color,
)

private val navyLight =
    Spec(
        primary = c(0x006B60),
        onPrimary = c(0xFFFFFF),
        primaryContainer = c(0x9EF2E4),
        onPrimaryContainer = c(0x00201C),
        secondary = c(0x4A635E),
        onSecondary = c(0xFFFFFF),
        secondaryContainer = c(0xCCE8E2),
        onSecondaryContainer = c(0x05201C),
        event = c(0x2556C7),
        onEvent = c(0xFFFFFF),
        eventContainer = c(0xDBE1FF),
        onEventContainer = c(0x00174B),
        background = c(0xF9F9FF),
        lowest = c(0xFFFFFF),
        low = c(0xF3F3FA),
        container = c(0xEDEDF4),
        high = c(0xE8E7EE),
        highest = c(0xE2E2E9),
        onSurface = c(0x1A1B20),
        onSurfaceVariant = c(0x44474F),
        outline = c(0x74777F),
        outlineVariant = c(0xC4C6D0),
        inverseSurface = c(0x2F3036),
        inverseOnSurface = c(0xF0F0F7),
        inversePrimary = c(0x82D5C8),
    )

private val navyDark =
    Spec(
        primary = c(0x82D5C8),
        onPrimary = c(0x003731),
        primaryContainer = c(0x005048),
        onPrimaryContainer = c(0x9EF2E4),
        secondary = c(0xB1CCC6),
        onSecondary = c(0x1C3531),
        secondaryContainer = c(0x334B47),
        onSecondaryContainer = c(0xCCE8E2),
        event = c(0xB4C5FF),
        onEvent = c(0x002A77),
        eventContainer = c(0x003EA7),
        onEventContainer = c(0xDBE1FF),
        background = c(0x0C1322),
        lowest = c(0x070E1C),
        low = c(0x141B2A),
        container = c(0x18202F),
        high = c(0x232A39),
        highest = c(0x2E3545),
        onSurface = c(0xE2E2E9),
        onSurfaceVariant = c(0xC4C6D0),
        outline = c(0x8891A7),
        outlineVariant = c(0x3E475A),
        inverseSurface = c(0xE2E2E9),
        inverseOnSurface = c(0x2F3036),
        inversePrimary = c(0x006B60),
    )

private val indigoLight =
    Spec(
        primary = c(0x5A5892),
        onPrimary = c(0xFFFFFF),
        primaryContainer = c(0xE2DFFF),
        onPrimaryContainer = c(0x16134A),
        secondary = c(0x5E5C71),
        onSecondary = c(0xFFFFFF),
        secondaryContainer = c(0xE3E0F9),
        onSecondaryContainer = c(0x1A1A2C),
        event = c(0x006A63),
        onEvent = c(0xFFFFFF),
        eventContainer = c(0x72F7EA),
        onEventContainer = c(0x00201D),
        background = c(0xF9F9FF),
        lowest = c(0xFFFFFF),
        low = c(0xF3F3FA),
        container = c(0xEDEDF4),
        high = c(0xE7E8EE),
        highest = c(0xE1E2E9),
        onSurface = c(0x191C20),
        onSurfaceVariant = c(0x43474E),
        outline = c(0x74777F),
        outlineVariant = c(0xC4C6CF),
        inverseSurface = c(0x2E3035),
        inverseOnSurface = c(0xF0F0F7),
        inversePrimary = c(0xC3C0FF),
    )

private val indigoDark =
    Spec(
        primary = c(0xC3C0FF),
        onPrimary = c(0x2B2A60),
        primaryContainer = c(0x424178),
        onPrimaryContainer = c(0xE2DFFF),
        secondary = c(0xC7C4DD),
        onSecondary = c(0x2F2E42),
        secondaryContainer = c(0x464559),
        onSecondaryContainer = c(0xE3E0F9),
        event = c(0x51DBCE),
        onEvent = c(0x003733),
        eventContainer = c(0x00504A),
        onEventContainer = c(0x72F7EA),
        background = c(0x111318),
        lowest = c(0x0C0E13),
        low = c(0x191C20),
        container = c(0x1D2024),
        high = c(0x282A2F),
        highest = c(0x33353A),
        onSurface = c(0xE1E2E9),
        onSurfaceVariant = c(0xC4C6CF),
        outline = c(0x8E9199),
        outlineVariant = c(0x43474E),
        inverseSurface = c(0xE1E2E9),
        inverseOnSurface = c(0x2E3035),
        inversePrimary = c(0x5A5892),
    )

private val forestLight =
    Spec(
        primary = c(0x316A42),
        onPrimary = c(0xFFFFFF),
        primaryContainer = c(0xB3F1BE),
        onPrimaryContainer = c(0x00210C),
        secondary = c(0x506352),
        onSecondary = c(0xFFFFFF),
        secondaryContainer = c(0xD3E8D3),
        onSecondaryContainer = c(0x0E1F12),
        event = c(0x006494),
        onEvent = c(0xFFFFFF),
        eventContainer = c(0xCBE6FF),
        onEventContainer = c(0x001E30),
        background = c(0xF5FBF5),
        lowest = c(0xFFFFFF),
        low = c(0xF0F5EF),
        container = c(0xEAEFE9),
        high = c(0xE4EAE4),
        highest = c(0xDEE4DE),
        onSurface = c(0x171D19),
        onSurfaceVariant = c(0x404943),
        outline = c(0x707973),
        outlineVariant = c(0xC0C9C1),
        inverseSurface = c(0x2C322E),
        inverseOnSurface = c(0xEDF2EC),
        inversePrimary = c(0x98D4A4),
    )

private val forestDark =
    Spec(
        primary = c(0x98D4A4),
        onPrimary = c(0x003919),
        primaryContainer = c(0x16512C),
        onPrimaryContainer = c(0xB3F1BE),
        secondary = c(0xB7CCB7),
        onSecondary = c(0x233426),
        secondaryContainer = c(0x394B3B),
        onSecondaryContainer = c(0xD3E8D3),
        event = c(0x8FCDFF),
        onEvent = c(0x00344F),
        eventContainer = c(0x004B71),
        onEventContainer = c(0xCBE6FF),
        background = c(0x0E1511),
        lowest = c(0x09100C),
        low = c(0x161D19),
        container = c(0x1A211D),
        high = c(0x252C27),
        highest = c(0x2F3632),
        onSurface = c(0xDEE4DE),
        onSurfaceVariant = c(0xC0C9C1),
        outline = c(0x89938B),
        outlineVariant = c(0x3F4943),
        inverseSurface = c(0xDEE4DE),
        inverseOnSurface = c(0x2C322E),
        inversePrimary = c(0x316A42),
    )

private val roseLight =
    Spec(
        primary = c(0x8E4957),
        onPrimary = c(0xFFFFFF),
        primaryContainer = c(0xFFD9DE),
        onPrimaryContainer = c(0x3B0716),
        secondary = c(0x75565B),
        onSecondary = c(0xFFFFFF),
        secondaryContainer = c(0xFFD9DE),
        onSecondaryContainer = c(0x2C1519),
        event = c(0x00696E),
        onEvent = c(0xFFFFFF),
        eventContainer = c(0x6FF6FF),
        onEventContainer = c(0x002022),
        background = c(0xFFF8F8),
        lowest = c(0xFFFFFF),
        low = c(0xFFF0F4),
        container = c(0xF9EAEE),
        high = c(0xF4E4E9),
        highest = c(0xEEDFE3),
        onSurface = c(0x21191D),
        onSurfaceVariant = c(0x504348),
        outline = c(0x827379),
        outlineVariant = c(0xD4C2C8),
        inverseSurface = c(0x372E31),
        inverseOnSurface = c(0xFCEDF1),
        inversePrimary = c(0xFFB2BE),
    )

private val roseDark =
    Spec(
        primary = c(0xFFB2BE),
        onPrimary = c(0x561D2A),
        primaryContainer = c(0x713340),
        onPrimaryContainer = c(0xFFD9DE),
        secondary = c(0xE4BDC2),
        onSecondary = c(0x43292E),
        secondaryContainer = c(0x5C3F44),
        onSecondaryContainer = c(0xFFD9DE),
        event = c(0x4CD9E2),
        onEvent = c(0x00373A),
        eventContainer = c(0x004F53),
        onEventContainer = c(0x6FF6FF),
        background = c(0x191114),
        lowest = c(0x130C0F),
        low = c(0x21191D),
        container = c(0x251D21),
        high = c(0x30282B),
        highest = c(0x3B3236),
        onSurface = c(0xEEDFE3),
        onSurfaceVariant = c(0xD4C2C8),
        outline = c(0x9D8D92),
        outlineVariant = c(0x504348),
        inverseSurface = c(0xEEDFE3),
        inverseOnSurface = c(0x372E31),
        inversePrimary = c(0x8E4957),
    )

private val graphiteLight =
    Spec(
        primary = c(0x595E6C),
        onPrimary = c(0xFFFFFF),
        primaryContainer = c(0xDEE2F2),
        onPrimaryContainer = c(0x161B27),
        secondary = c(0x5C5E66),
        onSecondary = c(0xFFFFFF),
        secondaryContainer = c(0xE1E2EC),
        onSecondaryContainer = c(0x191B22),
        event = c(0x545F71),
        onEvent = c(0xFFFFFF),
        eventContainer = c(0xD8E3F8),
        onEventContainer = c(0x111C2B),
        background = c(0xFBF9FA),
        lowest = c(0xFFFFFF),
        low = c(0xF5F3F4),
        container = c(0xF0EDEE),
        high = c(0xEAE7E9),
        highest = c(0xE4E2E3),
        onSurface = c(0x1B1B1D),
        onSurfaceVariant = c(0x474648),
        outline = c(0x787778),
        outlineVariant = c(0xC8C6C7),
        inverseSurface = c(0x303031),
        inverseOnSurface = c(0xF3F0F1),
        inversePrimary = c(0xC2C6D6),
    )

private val graphiteDark =
    Spec(
        primary = c(0xC2C6D6),
        onPrimary = c(0x2B303C),
        primaryContainer = c(0x424753),
        onPrimaryContainer = c(0xDEE2F2),
        secondary = c(0xC4C6D0),
        onSecondary = c(0x2E3038),
        secondaryContainer = c(0x44474F),
        onSecondaryContainer = c(0xE1E2EC),
        event = c(0xBCC7DC),
        onEvent = c(0x273141),
        eventContainer = c(0x3D4758),
        onEventContainer = c(0xD8E3F8),
        background = c(0x131314),
        lowest = c(0x0E0E0F),
        low = c(0x1B1B1D),
        container = c(0x1F1F21),
        high = c(0x2A2A2B),
        highest = c(0x353536),
        onSurface = c(0xE4E2E3),
        onSurfaceVariant = c(0xC8C6C7),
        outline = c(0x919092),
        outlineVariant = c(0x474648),
        inverseSurface = c(0xE4E2E3),
        inverseOnSurface = c(0x303031),
        inversePrimary = c(0x595E6C),
    )

private fun spec(
    palette: Palette,
    dark: Boolean,
): Spec =
    when (palette) {
        Palette.INDIGO -> if (dark) indigoDark else indigoLight
        Palette.FOREST -> if (dark) forestDark else forestLight
        Palette.ROSE -> if (dark) roseDark else roseLight
        Palette.GRAPHITE -> if (dark) graphiteDark else graphiteLight
        else -> if (dark) navyDark else navyLight
    }

private fun build(
    spec: Spec,
    dark: Boolean,
): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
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
        error = if (dark) c(0xFFB4AB) else c(0xBA1A1A),
        onError = if (dark) c(0x690005) else c(0xFFFFFF),
        errorContainer = if (dark) c(0x93000A) else c(0xFFDAD6),
        onErrorContainer = if (dark) c(0xFFDAD6) else c(0x410002),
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
    val highest = lerp(black, scheme.surfaceContainerHighest, 0.8f)
    return scheme.copy(
        background = black,
        surface = black,
        surfaceVariant = highest,
        surfaceDim = black,
        surfaceBright = highest,
        surfaceContainerLowest = black,
        surfaceContainerLow = lerp(black, scheme.surfaceContainerLow, 0.45f),
        surfaceContainer = lerp(black, scheme.surfaceContainer, 0.6f),
        surfaceContainerHigh = lerp(black, scheme.surfaceContainerHigh, 0.7f),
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
