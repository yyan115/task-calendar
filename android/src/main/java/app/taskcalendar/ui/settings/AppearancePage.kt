package app.taskcalendar.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.Palette
import app.taskcalendar.data.ThemeMode
import app.taskcalendar.ui.components.GroupLabel
import app.taskcalendar.ui.components.RowGroup
import app.taskcalendar.ui.components.SwitchRow
import app.taskcalendar.ui.theme.LocalDarkTheme
import app.taskcalendar.ui.theme.colorSchemeFor
import app.taskcalendar.ui.theme.swatch

private fun modeName(mode: ThemeMode) =
    when (mode) {
        ThemeMode.SYSTEM -> R.string.mode_system
        ThemeMode.LIGHT -> R.string.mode_light
        ThemeMode.DARK -> R.string.mode_dark
    }

private fun paletteName(palette: Palette) =
    when (palette) {
        Palette.NAVY -> R.string.palette_navy
        Palette.INDIGO -> R.string.palette_indigo
        Palette.FOREST -> R.string.palette_forest
        Palette.ROSE -> R.string.palette_rose
        Palette.GRAPHITE -> R.string.palette_graphite
        Palette.DYNAMIC -> R.string.palette_dynamic
    }

/** The line under "Appearance" in the list of settings. */
@Composable
fun appearanceSummary(appearance: Appearance): String {
    val palette = stringResource(paletteName(appearance.palette))
    return "$palette · ${stringResource(modeName(appearance.mode))}"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AppearancePage(
    appearance: Appearance,
    onChange: (Appearance) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupLabel(stringResource(R.string.theme))
        // Chips go on to the next line when the words need the room, as with large text.
        FlowRow(
            Modifier.fillMaxWidth().testTag("mode"),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ThemeMode.entries.forEach { mode ->
                FilterChip(
                    selected = appearance.mode == mode,
                    onClick = { onChange(appearance.copy(mode = mode)) },
                    label = { Text(stringResource(modeName(mode))) },
                )
            }
        }
        GroupLabel(stringResource(R.string.colours))
        Palette.entries.chunked(2).forEach { pair ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { palette ->
                    PaletteCard(
                        palette = palette,
                        selected = appearance.palette == palette,
                        onClick = { onChange(appearance.copy(palette = palette)) },
                        modifier = Modifier.weight(1f),
                    )
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
        Spacer(Modifier.size(4.dp))
        RowGroup {
            SwitchRow(
                title = stringResource(R.string.pure_black),
                subtitle = stringResource(R.string.pure_black_text),
                checked = appearance.pureBlack,
                onChange = { onChange(appearance.copy(pureBlack = it)) },
                modifier = Modifier.testTag("pure-black"),
            )
        }
    }
}

@Composable
private fun PaletteCard(
    palette: Palette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val dark = LocalDarkTheme.current
    val context = LocalContext.current
    val dots: List<Color> =
        if (palette == Palette.DYNAMIC) {
            val scheme = colorSchemeFor(Appearance(palette = Palette.DYNAMIC), dark, context)
            listOf(scheme.primary, scheme.tertiary, scheme.primaryContainer)
        } else {
            swatch(palette, dark)
        }
    Surface(
        color = colors.surfaceContainer,
        shape = MaterialTheme.shapes.medium,
        border =
            BorderStroke(
                if (selected) 2.dp else 1.dp,
                if (selected) colors.primary else colors.outlineVariant,
            ),
        modifier =
            modifier
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
                .testTag("palette-${palette.code}"),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    dots.forEach { Spacer(Modifier.size(22.dp).background(it, CircleShape)) }
                }
                Text(
                    stringResource(paletteName(palette)),
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            if (selected) {
                Icon(
                    painterResource(R.drawable.ic_check_circle),
                    contentDescription = null,
                    tint = colors.primary,
                )
            }
        }
    }
}
