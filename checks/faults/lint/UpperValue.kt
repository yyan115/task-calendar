// expect: ComposableNaming
package app.taskcalendar.faults

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity

@Composable
fun Answer(): Int = LocalDensity.current.density.toInt()
