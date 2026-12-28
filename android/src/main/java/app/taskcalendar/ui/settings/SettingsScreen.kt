package app.taskcalendar.ui.settings

import androidx.activity.compose.BackHandler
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
import app.taskcalendar.R
import app.taskcalendar.data.Appearance
import app.taskcalendar.data.ExportedFile
import app.taskcalendar.data.Formats
import app.taskcalendar.data.ImportOutcome
import app.taskcalendar.server.ServerSettings
import app.taskcalendar.ui.components.NavigationRow
import app.taskcalendar.ui.components.RowDivider
import app.taskcalendar.ui.components.RowGroup
import app.taskcalendar.ui.permissions.Permissions

/** The pages that open from the list of settings. */
private enum class Page(
    @StringRes val title: Int,
    val icon: Int,
    val parent: Page? = null,
) {
    APPEARANCE(R.string.appearance, R.drawable.ic_palette),
    DATE_TIME(R.string.date_time, R.drawable.ic_today),
    PERMISSIONS(R.string.permissions, R.drawable.ic_lock),
    SERVER(R.string.server, R.drawable.ic_cloud),
    DATA(R.string.data, R.drawable.ic_storage),
    ABOUT(R.string.about, R.drawable.ic_info),
    LICENSES(R.string.licenses, R.drawable.ic_info, parent = ABOUT),
    ;

    /** Pages that open from the list. The others open from another page. */
    val listed get() = parent == null
}

/** A list of settings. Each row opens a page, and going back returns to the list. */
@Composable
fun SettingsScreen(
    server: ServerSettings?,
    appearance: Appearance,
    onAppearance: (Appearance) -> Unit,
    formats: Formats,
    onFormats: (Formats) -> Unit,
    onExport: suspend () -> ExportedFile,
    onImport: suspend (String) -> ImportOutcome,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var page by rememberSaveable { mutableStateOf<Page?>(null) }
    var allowed by remember { mutableStateOf(Permissions.all(context)) }
    // The permissions may have changed in the system settings.
    LifecycleResumeEffect(Unit) {
        allowed = Permissions.all(context)
        onPauseOrDispose { }
    }
    BackHandler(enabled = page != null) { page = page?.parent }

    Column(
        modifier.fillMaxSize().imePadding().testTag("settings"),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Header(page, onBack = { page = page?.parent })
            Column(
                Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                when (page) {
                    null -> {
                        Home(
                            subtitles =
                                buildMap {
                                    put(Page.APPEARANCE, appearanceSummary(appearance))
                                    put(Page.DATE_TIME, dateTimeSummary(formats))
                                    put(
                                        Page.PERMISSIONS,
                                        stringResource(
                                            if (allowed) {
                                                R.string.permissions_all
                                            } else {
                                                R.string.permissions_some
                                            },
                                        ),
                                    )
                                    if (server != null) put(Page.SERVER, server.summary())
                                    put(Page.DATA, stringResource(R.string.data_summary))
                                    put(
                                        Page.ABOUT,
                                        stringResource(R.string.version, BuildConfig.VERSION_NAME),
                                    )
                                },
                            onOpen = { page = it },
                        )
                    }

                    Page.APPEARANCE -> {
                        AppearancePage(appearance, onAppearance)
                    }

                    Page.DATE_TIME -> {
                        DateTimePage(formats, onFormats)
                    }

                    Page.PERMISSIONS -> {
                        PermissionsPage()
                    }

                    Page.DATA -> {
                        DataPage(onExport, onImport)
                    }

                    Page.SERVER -> {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = MaterialTheme.shapes.large,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                server?.Content()
                            }
                        }
                    }

                    Page.ABOUT -> {
                        AboutPage(onLicenses = { page = Page.LICENSES })
                    }

                    Page.LICENSES -> {
                        LicensesPage()
                    }
                }
            }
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
                title = stringResource(page.title),
                subtitle = subtitles[page],
                onClick = { onOpen(page) },
                modifier = Modifier.testTag("settings-${page.name.lowercase()}"),
            )
            if (index < listed.lastIndex) RowDivider()
        }
    }
}
