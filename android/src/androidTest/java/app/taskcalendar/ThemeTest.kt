package app.taskcalendar

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Palette
import app.taskcalendar.data.ThemeMode
import app.taskcalendar.ui.theme.colorSchemeFor
import app.taskcalendar.ui.theme.contrast
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale
import kotlin.test.assertTrue

/** The contrast that WCAG 2.2 asks of text, and of large text and graphics. */
private const val TEXT_CONTRAST = 4.5f
private const val GRAPHIC_CONTRAST = 3f

/** The pairs of colours that are too close in one scheme. */
internal fun problems(
    name: String,
    scheme: ColorScheme,
): List<String> {
    val problems = mutableListOf<String>()

    fun need(
        label: String,
        minimum: Float,
        foreground: Color,
        background: Color,
    ) {
        val ratio = contrast(foreground, background)
        val shown = String.format(Locale.ROOT, "%.2f", ratio)
        if (ratio < minimum) problems += "$name $label: $shown is under $minimum"
    }
    val surfaces =
        listOf(
            scheme.background,
            scheme.surfaceContainerLowest,
            scheme.surfaceContainerLow,
            scheme.surfaceContainer,
            scheme.surfaceContainerHigh,
            scheme.surfaceContainerHighest,
        )
    for (surface in surfaces) {
        need("text", TEXT_CONTRAST, scheme.onSurface, surface)
        need("secondary text", TEXT_CONTRAST, scheme.onSurfaceVariant, surface)
    }
    val pages = listOf(scheme.background, scheme.surfaceContainer, scheme.surfaceContainerHigh)
    for (surface in pages) {
        need("primary", TEXT_CONTRAST, scheme.primary, surface)
        need("error", TEXT_CONTRAST, scheme.error, surface)
    }
    need("event colour", GRAPHIC_CONTRAST, scheme.tertiary, scheme.background)
    need("outline", GRAPHIC_CONTRAST, scheme.outline, scheme.background)
    need("on primary", TEXT_CONTRAST, scheme.onPrimary, scheme.primary)
    need("task", TEXT_CONTRAST, scheme.onPrimaryContainer, scheme.primaryContainer)
    need("event", TEXT_CONTRAST, scheme.onTertiaryContainer, scheme.tertiaryContainer)
    need("overdue", TEXT_CONTRAST, scheme.onErrorContainer, scheme.errorContainer)
    return problems
}

/** Every palette, light, dark and black, keeps the text readable on every surface. */
@RunWith(AndroidJUnit4::class)
class ThemeTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** Light, dark and black, as the two settings that give them. */
    private val modes =
        listOf(
            Triple("light", false, false),
            Triple("dark", true, false),
            Triple("dark black", true, true),
        )

    /** The planted fault: a scheme with text of the colour of its page. */
    @Test
    fun aPaleSchemeIsReported() {
        val scheme = colorSchemeFor(Appearance(), false, context)
        val pale = scheme.copy(onSurface = scheme.background)
        val found = problems("pale", pale)
        assertTrue(found.any { it.startsWith("pale text") }, found.joinToString("\n"))
    }

    @Test
    fun everyPaletteIsReadable() {
        val found =
            Palette.entries
                .filter { it != Palette.DYNAMIC }
                .flatMap { palette ->
                    modes.flatMap { (tone, dark, black) ->
                        val appearance = Appearance(ThemeMode.SYSTEM, palette, black)
                        val scheme = colorSchemeFor(appearance, dark, context)
                        problems("${palette.code} $tone", scheme)
                    }
                }
        assertTrue(found.isEmpty(), found.joinToString("\n"))
    }
}
