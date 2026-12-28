package app.taskcalendar.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

@Composable
internal fun ConfirmDialog(
    text: ConfirmText,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(text.title)) },
        // Scrolls when the text is large and the screen short.
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(text.message))
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(text.confirm), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(text.dismiss)) }
        },
    )
}
