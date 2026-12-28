package app.taskcalendar

import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.ThemeMode
import app.taskcalendar.ui.theme.colorSchemeFor
import app.taskcalendar.ui.theme.contrast
import app.taskcalendar.ui.theme.fixedPalettes
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Every palette, light, dark and black, keeps the text readable on every surface. */
@RunWith(AndroidJUnit4::class)
class ThemeTest {
    private val context get() = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyPaletteIsReadable() {
        val problems = mutableListOf<String>()

        fun need(
            label: String,
            minimum: Float,
            foreground: Color,
            background: Color,
        ) {
            val ratio = contrast(foreground, background)
            if (ratio < minimum) problems += "$label: ${"%.2f".format(ratio)} is under $minimum"
        }
        for (palette in fixedPalettes()) {
            for (dark in listOf(false, true)) {
                for (black in listOf(false, true)) {
                    if (black && !dark) continue
                    val appearance = Appearance(ThemeMode.SYSTEM, palette, black)
                    val scheme = colorSchemeFor(appearance, dark, context)
                    val tone = if (dark) "dark" else "light"
                    val name = "${palette.code} $tone${if (black) " black" else ""}"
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
                        need("$name text", 4.5f, scheme.onSurface, surface)
                        need("$name secondary text", 4.5f, scheme.onSurfaceVariant, surface)
                    }
                    for (surface in listOf(
                        scheme.background,
                        scheme.surfaceContainer,
                        scheme.surfaceContainerHigh,
                    )) {
                        need("$name primary", 4.5f, scheme.primary, surface)
                        need("$name error", 4.5f, scheme.error, surface)
                    }
                    need("$name event colour", 3f, scheme.tertiary, scheme.background)
                    need("$name outline", 3f, scheme.outline, scheme.background)
                    need("$name on primary", 4.5f, scheme.onPrimary, scheme.primary)
                    need("$name task", 4.5f, scheme.onPrimaryContainer, scheme.primaryContainer)
                    need("$name event", 4.5f, scheme.onTertiaryContainer, scheme.tertiaryContainer)
                    need("$name overdue", 4.5f, scheme.onErrorContainer, scheme.errorContainer)
                }
            }
        }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }
}
