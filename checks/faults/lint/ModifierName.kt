// expect: ModifierParameter
package app.taskcalendar.faults

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

@Composable
fun Heading(
    text: String,
    styling: Modifier = Modifier,
) {
    Text(text, styling)
}
