package app.taskcalendar

import androidx.compose.ui.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Palette
import app.taskcalendar.data.ThemeMode
import app.taskcalendar.ui.theme.colorSchemeFor
import app.taskcalendar.ui.theme.contrast
import app.taskcalendar.ui.theme.swatch
import app.taskcalendar.widget.widgetColors
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

private const val BLACK_ON_WHITE = 21f
private const val ROUNDING = 0.01f

/** The colours of the palettes and of the widget. */
@RunWith(AndroidJUnit4::class)
class ThemeColoursTest {
    @Test
    fun contrastIsMeasuredAsWcagDoes() {
        assertEquals(BLACK_ON_WHITE, contrast(Color.Black, Color.White), ROUNDING)
        assertEquals(BLACK_ON_WHITE, contrast(Color.White, Color.Black), ROUNDING)
    }

    @Test
    fun pureBlackAppliesInTheDarkAlone() {
        val black = Appearance(palette = Palette.NAVY, pureBlack = true)
        assertEquals(Color.Black, colorSchemeFor(black, true, context).background)
        assertNotEquals(Color.Black, colorSchemeFor(black, false, context).background)
    }

    @Test
    fun theWallpaperPaletteHasTheSwatchOfTheFirst() {
        assertEquals(swatch(Palette.NAVY, false), swatch(Palette.DYNAMIC, false))
    }

    @Test
    fun theColoursOfTheWallpaperFollowLightAndDark() {
        val dynamic = Appearance(palette = Palette.DYNAMIC)
        val light = colorSchemeFor(dynamic, false, context)
        assertNotEquals(light.background, colorSchemeFor(dynamic, true, context).background)
    }

    @Test
    fun theWidgetKeepsToTheChosenTheme() {
        val light = widgetColors(context, Appearance(ThemeMode.LIGHT))
        val dark = widgetColors(context, Appearance(ThemeMode.DARK))
        val system = widgetColors(context, Appearance(ThemeMode.SYSTEM))
        assertEquals(light.primary.getColor(context), system.primary.getColor(context))
        assertNotEquals(light.primary.getColor(context), dark.primary.getColor(context))
    }
}
