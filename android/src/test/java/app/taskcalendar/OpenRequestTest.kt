package app.taskcalendar

import android.content.Intent
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.taskcalendar.ui.MainActivity
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric

private const val TIMEOUT_MILLIS = 10_000L

/** A notification or the widget asks a running app to open an entry. */
@RunWith(AndroidJUnit4::class)
class OpenRequestTest {
    @get:Rule
    val permission = notificationPermission()

    @get:Rule
    val screen = createEmptyComposeRule()

    @Before
    fun empty() = reset()

    @Test
    fun theEntryOfANewRequestOpens() {
        val id = runBlocking { container.repository.create(draft("Water plants")) }
        val controller = onMain { Robolectric.buildActivity(MainActivity::class.java).setup() }
        // The request comes to an app that is running, with its data read.
        val shown = hasContentDescription("Water plants", substring = true)
        screen.waitUntil(TIMEOUT_MILLIS) {
            screen.onAllNodes(shown).fetchSemanticsNodes().isNotEmpty()
        }
        val system = InstrumentationRegistry.getInstrumentation()
        system.runOnMainSync {
            controller.newIntent(Intent(context, MainActivity::class.java))
            controller
                .newIntent(
                    Intent(context, MainActivity::class.java)
                        .putExtra(MainActivity.EXTRA_ENTRY, id),
                )
        }
        val detail = hasTestTag("detail")
        screen.waitUntil(TIMEOUT_MILLIS) {
            screen.onAllNodes(detail).fetchSemanticsNodes().isNotEmpty()
        }
        screen.onNode(detail).assertExists()
        system.runOnMainSync { controller.close() }
    }

    @Test
    fun aRequestWhileTheEditorIsOpenWaitsUnderIt() {
        val id = runBlocking { container.repository.create(draft("Water plants")) }
        val controller = onMain { Robolectric.buildActivity(MainActivity::class.java).setup() }
        val add = hasContentDescription("Add")
        screen.waitUntil(TIMEOUT_MILLIS) {
            screen.onAllNodes(add).fetchSemanticsNodes().isNotEmpty()
        }
        screen.onNode(add).performClick()
        screen.waitForIdle()
        val system = InstrumentationRegistry.getInstrumentation()
        system.runOnMainSync {
            val request = Intent(context, MainActivity::class.java)
            val _ = controller.newIntent(request.putExtra(MainActivity.EXTRA_ENTRY, id))
        }
        screen.waitForIdle()
        screen.onNodeWithTag("editor").assertExists()
        screen.onNodeWithTag("detail").assertDoesNotExist()
        system.runOnMainSync { controller.get().onBackPressedDispatcher.onBackPressed() }
        val detail = hasTestTag("detail")
        screen.waitUntil(TIMEOUT_MILLIS) {
            screen.onAllNodes(detail).fetchSemanticsNodes().isNotEmpty()
        }
        screen.onNode(detail).assertExists()
        system.runOnMainSync { controller.close() }
    }

    /** Activities are driven on the main thread, as the system drives them. */
    private fun <T : Any> onMain(action: () -> T): T {
        lateinit var result: T
        InstrumentationRegistry.getInstrumentation().runOnMainSync { result = action() }
        return result
    }
}
