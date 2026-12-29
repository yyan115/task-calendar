package app.taskcalendar

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import kotlin.test.assertTrue

private const val BEST = 100

/** A picture of each main screen, which is compared with the picture of the main branch. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ScreenPicturesTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    private val folder = File("build/screens")

    private fun seed() {
        runBlocking {
            val today = LocalDate.now()
            val _ = container.repository.create(draft("Water plants", date = today))
            val meeting = draft("Meeting", date = today).copy(startTime = LocalTime.of(9, 0))
            val _ = container.repository.create(meeting)
        }
    }

    /** Acts on a control without a touch, so no ripple of the system is left to draw. */
    private fun activate(matcher: SemanticsMatcher) {
        app.await(matcher)
        app.onNode(matcher).performSemanticsAction(SemanticsActions.OnClick)
        app.waitForIdle()
    }

    private fun picture(
        name: String,
        node: SemanticsNodeInteraction,
    ) {
        app.waitForIdle()
        folder.mkdirs()
        val file = File(folder, "android-$name.png")
        file.outputStream().use {
            val image = node.captureToImage().asAndroidBitmap()
            val _ = image.compress(Bitmap.CompressFormat.PNG, BEST, it)
        }
        assertTrue(file.length() > 0, "no picture of $name")
    }

    @Test
    fun theCalendarADayAndATaskArePictured() {
        seed()
        app.awaitTag("month-title")
        app.awaitText("Water plants")
        picture("calendar", app.onRoot())
        activate(hasTestTag("day-${LocalDate.now()}"))
        app.awaitTag("row-Water plants")
        picture("day", app.onNodeWithTag("day-sheet"))
        activate(hasTestTag("row-Water plants"))
        app.awaitTag("detail")
        picture("task", app.onNodeWithTag("detail"))
    }

    @Test
    fun theScheduleTheSettingsAndTheFormArePictured() {
        seed()
        activate(hasTestTag("tab-SCHEDULE"))
        app.awaitTag("schedule-list")
        picture("schedule", app.onNodeWithTag("schedule-list"))
        activate(hasTestTag("tab-SETTINGS"))
        app.awaitTag("settings")
        picture("settings", app.onNodeWithTag("settings"))
        activate(hasTestTag("tab-CALENDAR"))
        activate(hasContentDescription("Add"))
        app.awaitTag("editor")
        picture("form", app.onNodeWithTag("editor"))
    }
}
