package app.taskcalendar.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.ThemeMode

/** A background and the text colour drawn on it. */
@Immutable
data class Tone(val container: Color, val content: Color)

/** The colour of each kind of calendar item. */
@Immutable
data class ItemTones(
    val task: Tone,
    val event: Tone,
    val overdue: Tone,
    val done: Tone,
    val skipped: Tone,
    val planned: Tone,
    val today: Tone,
)

/** Items that are over, or not yet due, are muted. Today is amber in every palette. */
fun tonesFor(scheme: ColorScheme, today: Color): ItemTones {
    val muted = Tone(scheme.surfaceContainerHigh, scheme.onSurfaceVariant)
    return ItemTones(
        task = Tone(scheme.primaryContainer, scheme.onPrimaryContainer),
        event = Tone(scheme.tertiaryContainer, scheme.onTertiaryContainer),
        overdue = Tone(scheme.errorContainer, scheme.onErrorContainer),
        done = muted,
        skipped = muted,
        planned = muted,
        today = Tone(today, onColor(today)),
    )
}

val LocalItemTones = staticCompositionLocalOf<ItemTones> { error("Screens are drawn inside AppTheme") }

/** Whether the colours in use are the dark ones. */
val LocalDarkTheme = staticCompositionLocalOf { false }

@Composable
fun AppTheme(appearance: Appearance, content: @Composable () -> Unit) {
    val system = isSystemInDarkTheme()
    val dark = when (appearance.mode) {
        ThemeMode.SYSTEM -> system
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val context = LocalContext.current
    val scheme = remember(appearance, dark) { colorSchemeFor(appearance, dark, context) }
    val tones = remember(scheme, appearance, dark) { tonesFor(scheme, todayColor(appearance, dark)) }

    // The system bars and the window behind the first frame follow the theme, not only the system setting.
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.setBackgroundDrawable(ColorDrawable(scheme.background.toArgb()))
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(LocalItemTones provides tones, LocalDarkTheme provides dark) {
        MaterialTheme(
            colorScheme = scheme,
            typography = appTypography,
            shapes = appShapes,
            content = content,
        )
    }
}
