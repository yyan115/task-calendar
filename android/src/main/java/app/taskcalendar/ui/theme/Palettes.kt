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

private fun c(rgb: Long) = Color(0xFF000000 or rgb)

/** Text on a coloured background: the one of near black and white that is easier to read. */
private val ink = c(0x0E1218)

internal fun onColor(background: Color) = if (contrast(background, ink) >= contrast(background, Color.White)) ink else Color.White

/** WCAG contrast ratio of two colours. 4.5 is the limit for text. */
fun contrast(first: Color, second: Color): Float {
    val a = first.luminance()
    val b = second.luminance()
    return (max(a, b) + 0.05f) / (min(a, b) + 0.05f)
}

/** What a palette chooses for one of light and dark. The rest of the scheme follows from it. */
private class Spec(
    val primary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    /** The colour of events. Tasks use the primary colour. */
    val event: Color,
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
    val today: Color,
)

private val navyLight = Spec(
    primary = c(0x0A6F64), primaryContainer = c(0xCDF3EC), onPrimaryContainer = c(0x053B35),
    event = c(0x2456C7), eventContainer = c(0xDCE7FF), onEventContainer = c(0x112E6E),
    background = c(0xF4F7FB), lowest = c(0xFFFFFF), low = c(0xFAFBFE), container = c(0xEFF3F9),
    high = c(0xE8EDF5), highest = c(0xE0E7F1),
    onSurface = c(0x0F1A2E), onSurfaceVariant = c(0x4B5B75), outline = c(0x75839B), outlineVariant = c(0xD7DFEB),
    today = c(0xD4700A),
)

private val navyDark = Spec(
    primary = c(0x2DD4BF), primaryContainer = c(0x0F3F3A), onPrimaryContainer = c(0xBFF5EC),
    event = c(0x8DB6FF), eventContainer = c(0x1B3562), onEventContainer = c(0xD5E3FF),
    background = c(0x0B1220), lowest = c(0x080D18), low = c(0x0F1729), container = c(0x131C31),
    high = c(0x19243D), highest = c(0x202D4A),
    onSurface = c(0xE6ECF5), onSurfaceVariant = c(0x9DAEC7), outline = c(0x6E7F99), outlineVariant = c(0x223052),
    today = c(0xFBBF24),
)

private val indigoLight = Spec(
    primary = c(0x4F46E5), primaryContainer = c(0xE0E7FF), onPrimaryContainer = c(0x312E81),
    event = c(0x0F766E), eventContainer = c(0xCCFBF1), onEventContainer = c(0x115E59),
    background = c(0xFFFFFF), lowest = c(0xFFFFFF), low = c(0xF9FAFB), container = c(0xF5F6F9),
    high = c(0xF0F1F5), highest = c(0xEAECF1),
    onSurface = c(0x111827), onSurfaceVariant = c(0x4B5563), outline = c(0x6B7280), outlineVariant = c(0xE5E7EB),
    today = c(0xD4700A),
)

private val indigoDark = Spec(
    primary = c(0xA5B4FC), primaryContainer = c(0x3730A3), onPrimaryContainer = c(0xE0E7FF),
    event = c(0x5EEAD4), eventContainer = c(0x134E4A), onEventContainer = c(0xCCFBF1),
    background = c(0x0E1014), lowest = c(0x0B0D10), low = c(0x14171D), container = c(0x181B22),
    high = c(0x1E222A), highest = c(0x252A33),
    onSurface = c(0xE5E7EB), onSurfaceVariant = c(0xA8AFBB), outline = c(0x7C8494), outlineVariant = c(0x262B34),
    today = c(0xFBBF24),
)

private val forestLight = Spec(
    primary = c(0x1F6B3B), primaryContainer = c(0xD3F0DC), onPrimaryContainer = c(0x0A3A1D),
    event = c(0x2B6A94), eventContainer = c(0xD9EBF8), onEventContainer = c(0x0E3753),
    background = c(0xF5F8F4), lowest = c(0xFFFFFF), low = c(0xFAFCF9), container = c(0xF0F4EE),
    high = c(0xE9EFE6), highest = c(0xE2E9DE),
    onSurface = c(0x14201A), onSurfaceVariant = c(0x4C5E52), outline = c(0x7A8B7F), outlineVariant = c(0xDAE3D7),
    today = c(0xD4700A),
)

private val forestDark = Spec(
    primary = c(0x86DDA1), primaryContainer = c(0x14452A), onPrimaryContainer = c(0xC9F2D6),
    event = c(0x86BEE6), eventContainer = c(0x17405E), onEventContainer = c(0xD3E9F8),
    background = c(0x0D1410), lowest = c(0x090F0C), low = c(0x121A15), container = c(0x161F19),
    high = c(0x1C2720), highest = c(0x243128),
    onSurface = c(0xE4EBE6), onSurfaceVariant = c(0x9BAFA1), outline = c(0x6C8073), outlineVariant = c(0x26342B),
    today = c(0xFBBF24),
)

private val roseLight = Spec(
    primary = c(0xB3224F), primaryContainer = c(0xFFD9E3), onPrimaryContainer = c(0x5C0B25),
    event = c(0x0F7A80), eventContainer = c(0xCFF1F2), onEventContainer = c(0x053F43),
    background = c(0xFBF6F7), lowest = c(0xFFFFFF), low = c(0xFDF9FA), container = c(0xF7F0F2),
    high = c(0xF1E8EB), highest = c(0xEBDFE3),
    onSurface = c(0x26151B), onSurfaceVariant = c(0x6B4D57), outline = c(0x957982), outlineVariant = c(0xE8D9DE),
    today = c(0xD4700A),
)

private val roseDark = Spec(
    primary = c(0xF7A1BD), primaryContainer = c(0x5E1830), onPrimaryContainer = c(0xFFD9E3),
    event = c(0x6FD0D6), eventContainer = c(0x0F4A4E), onEventContainer = c(0xCDF4F6),
    background = c(0x150E11), lowest = c(0x100A0C), low = c(0x1B1216), container = c(0x20161B),
    high = c(0x281C22), highest = c(0x31242B),
    onSurface = c(0xF1E4E8), onSurfaceVariant = c(0xBFA3AD), outline = c(0x8A6E78), outlineVariant = c(0x3A2A31),
    today = c(0xFBBF24),
)

private val graphiteLight = Spec(
    primary = c(0x2A2E38), primaryContainer = c(0xE3E5EA), onPrimaryContainer = c(0x1B1E26),
    event = c(0x4D6A94), eventContainer = c(0xDDE5F2), onEventContainer = c(0x1C2E4A),
    background = c(0xF6F6F7), lowest = c(0xFFFFFF), low = c(0xFAFAFB), container = c(0xF1F1F3),
    high = c(0xEBEBEE), highest = c(0xE4E4E8),
    onSurface = c(0x17181B), onSurfaceVariant = c(0x55575E), outline = c(0x82858D), outlineVariant = c(0xDEDEE2),
    today = c(0xD4700A),
)

private val graphiteDark = Spec(
    primary = c(0xDADDE4), primaryContainer = c(0x343842), onPrimaryContainer = c(0xECEEF2),
    event = c(0x9DB6DC), eventContainer = c(0x2A3F5F), onEventContainer = c(0xDCE6F5),
    background = c(0x101113), lowest = c(0x0B0C0D), low = c(0x151618), container = c(0x1A1B1E),
    high = c(0x212226), highest = c(0x292B30),
    onSurface = c(0xE8E9EC), onSurfaceVariant = c(0xA3A6AE), outline = c(0x767A83), outlineVariant = c(0x2B2D33),
    today = c(0xFBBF24),
)

private fun spec(palette: Palette, dark: Boolean): Spec = when (palette) {
    Palette.INDIGO -> if (dark) indigoDark else indigoLight
    Palette.FOREST -> if (dark) forestDark else forestLight
    Palette.ROSE -> if (dark) roseDark else roseLight
    Palette.GRAPHITE -> if (dark) graphiteDark else graphiteLight
    else -> if (dark) navyDark else navyLight
}

private fun build(spec: Spec, dark: Boolean): ColorScheme {
    val base = if (dark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = spec.primary,
        onPrimary = onColor(spec.primary),
        primaryContainer = spec.primaryContainer,
        onPrimaryContainer = spec.onPrimaryContainer,
        secondary = spec.primary,
        onSecondary = onColor(spec.primary),
        secondaryContainer = spec.primaryContainer,
        onSecondaryContainer = spec.onPrimaryContainer,
        tertiary = spec.event,
        onTertiary = onColor(spec.event),
        tertiaryContainer = spec.eventContainer,
        onTertiaryContainer = spec.onEventContainer,
        error = if (dark) c(0xFF9B90) else c(0xB42318),
        onError = if (dark) c(0x4A0D08) else Color.White,
        errorContainer = if (dark) c(0x5E1B16) else c(0xFDE3E1),
        onErrorContainer = if (dark) c(0xFFD9D5) else c(0x7A130B),
        background = spec.background,
        onBackground = spec.onSurface,
        surface = spec.background,
        onSurface = spec.onSurface,
        surfaceVariant = spec.high,
        onSurfaceVariant = spec.onSurfaceVariant,
        outline = spec.outline,
        outlineVariant = spec.outlineVariant,
        surfaceContainerLowest = spec.lowest,
        surfaceContainerLow = spec.low,
        surfaceContainer = spec.container,
        surfaceContainerHigh = spec.high,
        surfaceContainerHighest = spec.highest,
        surfaceTint = spec.primary,
        inverseSurface = spec.onSurface,
        inverseOnSurface = spec.background,
        inversePrimary = spec.primaryContainer,
    )
}

/** The dark scheme on black. The surfaces keep their order, a little closer to black. */
private fun onBlack(scheme: ColorScheme): ColorScheme {
    val black = Color.Black
    return scheme.copy(
        background = black,
        surface = black,
        surfaceVariant = lerp(black, scheme.surfaceVariant, 0.7f),
        surfaceContainerLowest = black,
        surfaceContainerLow = lerp(black, scheme.surfaceContainerLow, 0.45f),
        surfaceContainer = lerp(black, scheme.surfaceContainer, 0.6f),
        surfaceContainerHigh = lerp(black, scheme.surfaceContainerHigh, 0.7f),
        surfaceContainerHighest = lerp(black, scheme.surfaceContainerHighest, 0.8f),
    )
}

/** The colours for a palette in light or dark. Dynamic takes them from the wallpaper. */
fun colorSchemeFor(appearance: Appearance, dark: Boolean, context: Context): ColorScheme {
    val scheme = when {
        appearance.palette == Palette.DYNAMIC && dark -> dynamicDarkColorScheme(context)
        appearance.palette == Palette.DYNAMIC -> dynamicLightColorScheme(context)
        else -> build(spec(appearance.palette, dark), dark)
    }
    return if (dark && appearance.pureBlack) onBlack(scheme) else scheme
}

/** The colour of today. Every palette uses amber, which the other roles stay clear of. */
fun todayColor(appearance: Appearance, dark: Boolean): Color =
    if (appearance.palette == Palette.DYNAMIC) (if (dark) c(0xFBBF24) else c(0xD4700A)) else spec(appearance.palette, dark).today

/** The palettes that have a fixed set of colours, for tests and the picker. */
fun fixedPalettes() = Palette.entries.filter { it != Palette.DYNAMIC }

/** The colours of a fixed palette: the primary colour, the event colour and today. For the picker. */
fun swatch(palette: Palette, dark: Boolean): List<Color> {
    val s = spec(palette, dark)
    return listOf(s.primary, s.event, s.today)
}
