package app.taskcalendar.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import app.taskcalendar.BuildConfig
import app.taskcalendar.R
import app.taskcalendar.ui.components.GroupLabel
import app.taskcalendar.ui.components.NavigationRow
import app.taskcalendar.ui.components.RowDivider
import app.taskcalendar.ui.components.RowGroup
import app.taskcalendar.ui.components.RowText
import app.taskcalendar.ui.components.readingWidth

private const val REPOSITORY = "https://github.com/yyan115/task-calendar"

private fun open(
    context: Context,
    address: String,
) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, address.toUri()))
    } catch (_: ActivityNotFoundException) {
        // A phone without a browser has nowhere to open the link.
    }
}

@Composable
fun AboutPage(onLicenses: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AppIdentity()
        Links(onLicenses)
        GroupLabel(stringResource(R.string.privacy))
        Text(
            stringResource(R.string.privacy_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier =
                Modifier
                    .padding(horizontal = 8.dp)
                    .widthIn(max = readingWidth(MaterialTheme.typography.bodyMedium)),
        )
    }
}

/** The icon, name and version, and what the app is for. */
@Composable
private fun AppIdentity() {
    Column(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Image(
            painterResource(R.drawable.ic_launcher_foreground),
            contentDescription = null,
            modifier = Modifier.size(88.dp).clip(RoundedCornerShape(22.dp)),
        )
        Text(
            stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            stringResource(R.string.version, BuildConfig.VERSION_NAME),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            stringResource(R.string.about_description),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier =
                Modifier
                    .padding(top = 8.dp, start = 16.dp, end = 16.dp)
                    .widthIn(max = readingWidth(MaterialTheme.typography.bodyLarge)),
        )
    }
}

@Composable
private fun Links(onLicenses: () -> Unit) {
    val context = LocalContext.current
    RowGroup {
        Link(R.string.source_code) { open(context, REPOSITORY) }
        RowDivider()
        Link(R.string.release_notes) { open(context, "$REPOSITORY/releases") }
        RowDivider()
        Link(R.string.report_issue) { open(context, "$REPOSITORY/issues") }
        RowDivider()
        NavigationRow(
            null,
            RowText(stringResource(R.string.licenses)),
            onLicenses,
            modifier = Modifier.testTag("licenses"),
        )
    }
}

/** A row that opens a page of the project in the browser. */
@Composable
private fun Link(
    @StringRes title: Int,
    onClick: () -> Unit,
) {
    NavigationRow(null, RowText(stringResource(title)), onClick, trailing = R.drawable.ic_open)
}
