package app.taskcalendar

import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.performClick
import androidx.test.espresso.Espresso

/** The unit tests have no window of the system, so back and the keyboard go to the app alone. */
fun App.back() {
    Espresso.pressBack()
    waitForIdle()
}

fun App.openKeyboard(field: SemanticsNodeInteraction) {
    val _ = awaitStill(field).performClick()
    waitForIdle()
}
