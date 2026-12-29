package app.taskcalendar.ui.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import app.taskcalendar.BuildConfig
import app.taskcalendar.R
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.ExportedFile
import app.taskcalendar.data.Formats
import app.taskcalendar.data.ImportOutcome
import app.taskcalendar.server.ServerSettings
import app.taskcalendar.ui.components.NavigationRow
import app.taskcalendar.ui.components.RowDivider
import app.taskcalendar.ui.components.RowGroup
import app.taskcalendar.ui.components.RowText
import app.taskcalendar.ui.instantly
import app.taskcalendar.ui.permissions.Permissions
import kotlinx.serialization.Serializable

/** A screen of the Settings tab: the list, when [page] is null, or one of its pages. */
@Serializable
internal data class SettingsRoute(
    val page: Page?,
) : NavKey

/** The pages that open from the list of settings. */
internal enum class Page(
    @StringRes val title: Int,
    val icon: Int,
    /** Pages that open from the list. The others open from another page. */
    val listed: Boolean = true,
) {
    APPEARANCE(R.string.appearance, R.drawable.ic_palette),
    DATE_TIME(R.string.date_time, R.drawable.ic_today),
    PERMISSIONS(R.string.permissions, R.drawable.ic_lock),
    SERVER(R.string.server, R.drawable.ic_cloud),
    DATA(R.string.data, R.drawable.ic_storage),
    ABOUT(R.string.about, R.drawable.ic_info),
    LICENSES(R.string.licenses, R.drawable.ic_info, listed = false),
}

/** The values that the pages show, and the ways to change them. */
data class SettingsModel(
    val server: ServerSettings?,
    val appearance: Appearance,
    val onAppearance: (Appearance) -> Unit,
    val formats: Formats,
    val onFormats: (Formats) -> Unit,
    val onExport: suspend () -> ExportedFile,
    val onImport: suspend (String) -> ImportOutcome,
    /** Replans notifications and exchanges changes with the server. */
    val onSync: suspend () -> Unit,
)

private val ReadableWidth = 640.dp

/** A list of settings. Each row opens a page, and going back returns to the list. */
@Composable
fun SettingsScreen(
    model: SettingsModel,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val routes = rememberNavBackStack(SettingsRoute(null))
    var allowed by remember { mutableStateOf(Permissions.all(context)) }
    // The permissions may have changed in the system settings.
    LifecycleResumeEffect(Unit) {
        allowed = Permissions.all(context)
        onPauseOrDispose { }
    }
    // The pages of the stack show the latest values, however long ago they were opened.
    val current by rememberUpdatedState(model)

    fun back() {
        val _ = routes.removeLastOrNull()
    }

    Column(
        modifier.fillMaxSize().imePadding().testTag("settings"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = ReadableWidth).fillMaxSize()) {
            Header((routes.last() as SettingsRoute).page, onBack = ::back)
            NavDisplay(
                backStack = routes,
                modifier = Modifier.weight(1f),
                onBack = ::back,
                transitionSpec = { instantly() },
                popTransitionSpec = { instantly() },
                predictivePopTransitionSpec = { instantly() },
                entryProvider =
                    entryProvider {
                        entry<SettingsRoute> { route ->
                            Scrolled {
                                PageContent(route.page, current, allowed) {
                                    routes.add(SettingsRoute(it))
                                }
                            }
                        }
                    },
            )
        }
    }
}

/** A page that scrolls, and keeps its place while another is open. */
@Composable
private fun Scrolled(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun PageContent(
    page: Page?,
    model: SettingsModel,
    allowed: Boolean,
    onOpen: (Page) -> Unit,
) {
    when (page) {
        null -> Home(summaries(model, allowed), onOpen)
        Page.APPEARANCE -> AppearancePage(model.appearance, model.onAppearance)
        Page.DATE_TIME -> DateTimePage(model.formats, model.onFormats)
        Page.PERMISSIONS -> PermissionsPage()
        Page.DATA -> DataPage(model.onExport, model.onImport)
        Page.SERVER -> ServerCard(model.server, model.onSync)
        Page.ABOUT -> AboutPage(onLicenses = { onOpen(Page.LICENSES) })
        Page.LICENSES -> LicensesPage()
    }
}

/** What each row of the list says under its title. A page without a summary has no row. */
@Composable
private fun summaries(
    model: SettingsModel,
    allowed: Boolean,
): Map<Page, String> {
    val permissions = if (allowed) R.string.permissions_all else R.string.permissions_some
    val rows =
        mutableMapOf(
            Page.APPEARANCE to appearanceSummary(model.appearance),
            Page.DATE_TIME to dateTimeSummary(),
            Page.PERMISSIONS to stringResource(permissions),
            Page.DATA to stringResource(R.string.data_summary),
            Page.ABOUT to stringResource(R.string.version, BuildConfig.VERSION_NAME),
        )
    model.server?.let { rows[Page.SERVER] = it.summary() }
    return rows
}

@Composable
private fun ServerCard(
    server: ServerSettings?,
    sync: suspend () -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            server?.Content(sync)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Header(
    page: Page?,
    onBack: () -> Unit,
) {
    TopAppBar(
        title = {
            Text(stringResource(page?.title ?: R.string.settings), Modifier.semantics { heading() })
        },
        navigationIcon = {
            if (page != null) {
                IconButton(onClick = onBack) {
                    Icon(painterResource(R.drawable.ic_back), stringResource(R.string.back))
                }
            }
        },
    )
}

@Composable
private fun Home(
    subtitles: Map<Page, String>,
    onOpen: (Page) -> Unit,
) {
    // A version without server support has no summary for the server, and no entry.
    val listed = Page.entries.filter { it.listed && it in subtitles }
    RowGroup {
        listed.forEachIndexed { index, page ->
            NavigationRow(
                icon = page.icon,
                text = RowText(stringResource(page.title), subtitles[page]),
                onClick = { onOpen(page) },
                modifier = Modifier.testTag("settings-${page.name.lowercase()}"),
            )
            if (index < listed.lastIndex) RowDivider()
        }
    }
}
