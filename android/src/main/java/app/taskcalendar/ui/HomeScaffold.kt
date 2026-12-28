package app.taskcalendar.ui

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemColors
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.taskcalendar.ui.components.AddButton

/** The tab navigation, at the side or at the bottom, around the content of the chosen tab. */
@Composable
internal fun HomeScaffold(
    places: Places,
    layout: HomeLayout,
    snackbar: SnackbarHostState,
    content: @Composable (Modifier) -> Unit,
) {
    // While the sheet is open, messages appear inside it.
    val messages: @Composable () -> Unit = { if (layout.sheetDay == null) SnackbarHost(snackbar) }
    val add: @Composable () -> Unit = { FloatingAdd(places, layout) }
    Row(Modifier.fillMaxSize()) {
        if (layout.rail) TabRail(places)
        Scaffold(
            snackbarHost = messages,
            floatingActionButton = add,
            bottomBar = { if (!layout.rail) TabBar(places) },
        ) { padding ->
            content(Modifier.padding(padding).consumeWindowInsets(padding))
        }
    }
}

@Composable
private fun FloatingAdd(
    places: Places,
    layout: HomeLayout,
) {
    val day = layout.addDay ?: return
    // The button stays in view behind the open sheet, whose own button is the announced one.
    val hidden = if (layout.sheetDay != null) Modifier.clearAndSetSemantics { } else Modifier
    AddButton(onClick = { places.editor = newTarget(day) }, modifier = hidden)
}

@Composable
private fun TabRail(places: Places) {
    NavigationRail(
        Modifier.testTag("rail"),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Tab.entries.forEach {
            NavigationRailItem(
                selected = places.tab == it,
                onClick = { places.tab = it },
                icon = { Icon(painterResource(it.icon), contentDescription = null) },
                label = { Text(stringResource(it.label)) },
                colors = railColors(),
                modifier = Modifier.testTag("tab-${it.name}"),
            )
        }
    }
}

@Composable
private fun TabBar(places: Places) {
    NavigationBar(
        Modifier.testTag("bar"),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp,
    ) {
        Tab.entries.forEach {
            NavigationBarItem(
                selected = places.tab == it,
                onClick = { places.tab = it },
                icon = { Icon(painterResource(it.icon), contentDescription = null) },
                label = { Text(stringResource(it.label)) },
                colors = barColors(),
                modifier = Modifier.testTag("tab-${it.name}"),
            )
        }
    }
}

/** The selected tab sits in a pill of the primary container colour. */
@Composable
private fun barColors(): NavigationBarItemColors {
    val colors = MaterialTheme.colorScheme
    return NavigationBarItemDefaults.colors(
        selectedIconColor = colors.onPrimaryContainer,
        selectedTextColor = colors.onSurface,
        indicatorColor = colors.primaryContainer,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant,
    )
}

@Composable
private fun railColors(): NavigationRailItemColors {
    val colors = MaterialTheme.colorScheme
    return NavigationRailItemDefaults.colors(
        selectedIconColor = colors.onPrimaryContainer,
        selectedTextColor = colors.onSurface,
        indicatorColor = colors.primaryContainer,
        unselectedIconColor = colors.onSurfaceVariant,
        unselectedTextColor = colors.onSurfaceVariant,
    )
}
