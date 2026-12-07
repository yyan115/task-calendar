package app.taskcalendar.ui.settings

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.taskcalendar.BuildConfig
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.SyncStatus
import app.taskcalendar.notify.Notifications
import app.taskcalendar.R
import app.taskcalendar.sync.SyncError
import app.taskcalendar.ui.components.NavigationRow
import app.taskcalendar.ui.components.RowDivider
import app.taskcalendar.ui.components.RowGroup

/** The pages that open from the list of settings. */
private enum class Page(@StringRes val title: Int, val icon: Int) {
    APPEARANCE(R.string.appearance, R.drawable.ic_palette),
    NOTIFICATIONS(R.string.notifications, R.drawable.ic_bell),
    SERVER(R.string.server, R.drawable.ic_cloud),
    ABOUT(R.string.about, R.drawable.ic_info),
}

/** A list of settings. Each row opens a page, and going back returns to the list. */
@Composable
fun SettingsScreen(
    status: SyncStatus,
    appearance: Appearance,
    onAppearance: (Appearance) -> Unit,
    onSignIn: (String, String, (SyncError?) -> Unit) -> Unit,
    onSync: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    var allowed by remember { mutableStateOf(Notifications.enabled(context)) }
    // The permission may have changed in the system settings.
    LifecycleResumeEffect(Unit) {
        allowed = Notifications.enabled(context)
        onPauseOrDispose { }
    }
    BackHandler(enabled = page != null) { page = null }

    Column(
        modifier.fillMaxSize().imePadding().testTag("settings"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Header(page, onBack = { page = null })
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (page) {
                    null -> Home(
                        subtitles = mapOf(
                            Page.APPEARANCE to appearanceSummary(appearance),
                            Page.NOTIFICATIONS to stringResource(if (allowed) R.string.allowed else R.string.blocked),
                            Page.SERVER to (status.serverUrl.takeIf { status.signedIn } ?: stringResource(R.string.not_connected)),
                            Page.ABOUT to stringResource(R.string.version, BuildConfig.VERSION_NAME),
                        ),
                        onOpen = { page = it },
                    )
                    Page.APPEARANCE -> AppearancePage(appearance, onAppearance)
                    Page.NOTIFICATIONS -> NotificationsPage(allowed)
                    Page.SERVER -> Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = MaterialTheme.shapes.large,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            ServerPage(status, onSignIn, onSync, onSignOut)
                        }
                    }
                    Page.ABOUT -> AboutPage()
                }
            }
        }
    }
}

@Composable
private fun Header(page: Page?, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = if (page == null) 16.dp else 4.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (page != null) {
            IconButton(onClick = onBack) {
                Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
            }
        }
        Text(
            stringResource(page?.title ?: R.string.settings),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() },
        )
    }
}

@Composable
private fun Home(subtitles: Map<Page, String>, onOpen: (Page) -> Unit) {
    RowGroup {
        Page.entries.forEachIndexed { index, page ->
            NavigationRow(
                icon = page.icon,
                title = stringResource(page.title),
                subtitle = subtitles[page],
                onClick = { onOpen(page) },
                modifier = Modifier.testTag("settings-${page.name.lowercase()}"),
            )
            if (index < Page.entries.lastIndex) RowDivider()
        }
    }
}
