package app.taskcalendar.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.taskcalendar.R
import app.taskcalendar.ui.components.RowDivider
import app.taskcalendar.ui.components.RowGroup

@Composable
fun LicensesPage() {
    val entries =
        listOf(
            R.string.license_app to R.string.license_app_text,
            R.string.license_androidx to R.string.license_androidx_text,
            R.string.license_kotlin to R.string.license_kotlin_text,
        )
    RowGroup {
        entries.forEachIndexed { index, (name, license) ->
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(stringResource(name), style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(license),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (index < entries.lastIndex) RowDivider()
        }
    }
}
