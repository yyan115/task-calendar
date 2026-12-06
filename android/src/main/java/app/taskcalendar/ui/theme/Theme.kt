package app.taskcalendar.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape

// Every colour of the app is defined here. The web page uses the same values (web/src/styles.css).

internal val lightScheme = lightColorScheme(
    primary = Color(0xFF4F46E5),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE0E7FF),
    onPrimaryContainer = Color(0xFF312E81),
    secondary = Color(0xFF4F46E5),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF312E81),
    tertiary = Color(0xFF0F766E),
    tertiaryContainer = Color(0xFFCCFBF1),
    onTertiaryContainer = Color(0xFF115E59),
    error = Color(0xFFB91C1C),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF991B1B),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF111827),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFF3F4F6),
    onSurfaceVariant = Color(0xFF4B5563),
    outline = Color(0xFF6B7280),
    outlineVariant = Color(0xFFE5E7EB),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF9FAFB),
    surfaceContainer = Color(0xFFF5F6F9),
    surfaceContainerHigh = Color(0xFFF0F1F5),
    surfaceContainerHighest = Color(0xFFEAECF1),
    surfaceTint = Color(0xFF4F46E5),
    inverseSurface = Color(0xFF1F2937),
    inverseOnSurface = Color(0xFFF9FAFB),
    inversePrimary = Color(0xFFA5B4FC),
)

internal val darkScheme = darkColorScheme(
    primary = Color(0xFFA5B4FC),
    onPrimary = Color(0xFF1E1B4B),
    primaryContainer = Color(0xFF3730A3),
    onPrimaryContainer = Color(0xFFE0E7FF),
    secondary = Color(0xFFA5B4FC),
    onSecondary = Color(0xFF1E1B4B),
    secondaryContainer = Color(0xFF3730A3),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = Color(0xFF5EEAD4),
    tertiaryContainer = Color(0xFF134E4A),
    onTertiaryContainer = Color(0xFFCCFBF1),
    error = Color(0xFFFCA5A5),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
    background = Color(0xFF0E1014),
    onBackground = Color(0xFFE5E7EB),
    surface = Color(0xFF0E1014),
    onSurface = Color(0xFFE5E7EB),
    surfaceVariant = Color(0xFF1E222A),
    onSurfaceVariant = Color(0xFFA8AFBB),
    outline = Color(0xFF7C8494),
    outlineVariant = Color(0xFF262B34),
    surfaceContainerLowest = Color(0xFF0B0D10),
    surfaceContainerLow = Color(0xFF14171D),
    surfaceContainer = Color(0xFF181B22),
    surfaceContainerHigh = Color(0xFF1E222A),
    surfaceContainerHighest = Color(0xFF252A33),
    surfaceTint = Color(0xFFA5B4FC),
    inverseSurface = Color(0xFFE5E7EB),
    inverseOnSurface = Color(0xFF111827),
    inversePrimary = Color(0xFF4F46E5),
)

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
)

private fun tones(scheme: ColorScheme, done: Tone) = ItemTones(
    task = Tone(scheme.primaryContainer, scheme.onPrimaryContainer),
    event = Tone(scheme.tertiaryContainer, scheme.onTertiaryContainer),
    overdue = Tone(scheme.errorContainer, scheme.onErrorContainer),
    done = done,
    skipped = Tone(scheme.surfaceVariant, scheme.onSurfaceVariant),
    planned = Tone(scheme.surfaceVariant, scheme.onSurfaceVariant),
)

private val lightTones = tones(lightScheme, done = Tone(Color(0xFFDCFCE7), Color(0xFF166534)))
private val darkTones = tones(darkScheme, done = Tone(Color(0xFF14532D), Color(0xFFDCFCE7)))

val LocalItemTones = staticCompositionLocalOf { lightTones }

private val base = Typography()

private val typography = Typography(
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = TextStyle(
        fontSize = 10.sp, lineHeight = 13.sp, fontWeight = FontWeight.Medium, letterSpacing = 0.sp,
    ),
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    val isDark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalItemTones provides if (isDark) darkTones else lightTones) {
        MaterialTheme(
            colorScheme = if (isDark) darkScheme else lightScheme,
            typography = typography,
            shapes = shapes,
            content = content,
        )
    }
}
