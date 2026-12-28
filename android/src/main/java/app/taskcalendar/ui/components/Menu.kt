package app.taskcalendar.ui.components

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import app.taskcalendar.R

/** A menu entry with an icon in front of the text and a tick when it is [selected]. */
@Composable
fun AppMenuItem(
    text: String,
    icon: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    destructive: Boolean = false,
    selected: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val tint = if (destructive) colors.error else colors.onSurfaceVariant
    DropdownMenuItem(
        text = { Text(text) },
        onClick = onClick,
        modifier = modifier,
        leadingIcon = { Icon(painterResource(icon), contentDescription = null) },
        trailingIcon =
            if (selected) {
                {
                    Icon(
                        painterResource(R.drawable.ic_check),
                        contentDescription = null,
                        tint = colors.primary,
                    )
                }
            } else {
                null
            },
        colors =
            MenuDefaults.itemColors(
                textColor = if (destructive) colors.error else colors.onSurface,
                leadingIconColor = tint,
            ),
    )
}
