package app.taskcalendar.ui.components

import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import app.taskcalendar.R

/**
 * The room that scrolling content keeps free at its end, so that its last row can move clear of the
 * add button: the button and the margin on both of its sides.
 */
val AddButtonSpace = 88.dp

/** The button that adds a task or an event. It floats above the content of a screen. */
@Composable
fun AddButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FloatingActionButton(onClick = onClick, modifier = modifier.testTag("add-button")) {
        Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add))
    }
}
