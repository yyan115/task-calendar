package app.taskcalendar.ui.settings

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
    val context = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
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
                modifier = Modifier.padding(top = 8.dp, start = 16.dp, end = 16.dp),
            )
        }
        RowGroup {
            NavigationRow(
                null,
                stringResource(R.string.source_code),
                null,
                { open(context, REPOSITORY) },
                trailing = R.drawable.ic_open,
            )
            RowDivider()
            NavigationRow(
                null,
                stringResource(R.string.release_notes),
                null,
                { open(context, "$REPOSITORY/releases") },
                trailing = R.drawable.ic_open,
            )
            RowDivider()
            NavigationRow(
                null,
                stringResource(R.string.report_issue),
                null,
                { open(context, "$REPOSITORY/issues") },
                trailing = R.drawable.ic_open,
            )
            RowDivider()
            NavigationRow(
                null,
                stringResource(R.string.licenses),
                null,
                onLicenses,
                modifier = Modifier.testTag("licenses"),
            )
        }
        GroupLabel(stringResource(R.string.privacy))
        Text(
            stringResource(R.string.privacy_text),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp),
        )
    }
}
