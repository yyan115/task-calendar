package app.taskcalendar

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import java.io.File
import java.time.LocalDate
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val TOO_LARGE_BYTES = 21 * 1024 * 1024

/** The pages under Settings that device tests do not open, with a stand-in for the file picker. */
@RunWith(AndroidJUnit4::class)
class SettingsPagesTest {
    private val app = createApp()

    @get:Rule
    val rules = appRules(app)

    @get:Rule
    val files = TemporaryFolder()

    @Before
    fun openSettings() {
        app.openTab("SETTINGS")
    }

    private fun openPage(tag: String) {
        app.awaitTag(tag)
        app.onNodeWithTag(tag).performScrollTo()
        app.clickTag(tag)
    }

    /** Taps a row that opens the file picker, and answers as the picker would. */
    private fun pick(
        row: String,
        file: File?,
    ) {
        app.clickTag(row)
        app.waitForIdle()
        app.activityRule.scenario.onActivity { activity ->
            val shadow = shadowOf(activity)
            val asked = shadow.nextStartedActivityForResult.intent
            val code = if (file == null) Activity.RESULT_CANCELED else Activity.RESULT_OK
            shadow.receiveResult(asked, code, Intent().setData(file?.let(Uri::fromFile)))
        }
    }

    private fun export(text: String): File = files.newFile().apply { writeText(text) }

    private fun nextLink(): String? {
        var address: String? = null
        app.activityRule.scenario.onActivity {
            address = shadowOf(it).nextStartedActivity?.dataString
        }
        return address
    }

    @Test
    fun theAboutPageLinksToTheProject() {
        openPage("settings-about")
        app.awaitText(context.getString(R.string.privacy_text))
        app.click(context.getString(R.string.source_code))
        assertEquals("https://github.com/yyan115/task-calendar", nextLink())
        app.click(context.getString(R.string.release_notes))
        assertEquals("https://github.com/yyan115/task-calendar/releases", nextLink())
        app.click(context.getString(R.string.report_issue))
        assertEquals("https://github.com/yyan115/task-calendar/issues", nextLink())
    }

    @Test
    fun theLicensesPageOpensFromAboutAndGoesBack() {
        openPage("settings-about")
        openPage("licenses")
        app.awaitText(context.getString(R.string.license_androidx))
        app.back()
        app.awaitText(context.getString(R.string.privacy_text))
    }

    @Test
    fun anExportIsWrittenToTheChosenFile() {
        runBlocking { container.repository.create(draft("Water plants")) }
        openPage("settings-data")
        val file = files.newFile()
        pick("export", file)
        app.awaitText("Saved 1 entry")
        assertTrue("Water plants" in file.readText())
    }

    @Test
    fun anExportThatCannotBeWrittenIsReported() {
        openPage("settings-data")
        pick("export", files.newFolder())
        app.awaitText(context.getString(R.string.import_unreadable))
    }

    @Test
    fun aCancelledExportSaysNothing() {
        openPage("settings-data")
        pick("export", null)
        app.waitForIdle()
        app.onAllNodesWithTag("data-message").assertCountEquals(0)
    }

    @Test
    fun anImportAddsWhatTheFileHolds() {
        runBlocking { container.repository.create(draft("Water plants")) }
        val exported = runBlocking { container.repository.exportBackup() }
        runBlocking { container.database.clearAllTables() }
        openPage("settings-data")
        pick("import", export(exported.text))
        app.awaitText("Added 1 entry and 0 history records")
        pick("import", export(exported.text))
        app.awaitText(context.getString(R.string.import_nothing))
    }

    @Test
    fun anImportOfNewHistoryAloneSaysSo() {
        val today = LocalDate.now()
        val id = runBlocking { container.repository.create(draft("Water plants", date = today)) }
        val before = runBlocking { container.repository.exportBackup() }
        runBlocking { val _ = container.repository.record(id, today, Action.DONE, today, "") }
        val after = runBlocking { container.repository.exportBackup() }
        runBlocking { container.database.clearAllTables() }
        openPage("settings-data")
        pick("import", export(before.text))
        app.awaitText("Added 1 entry and 0 history records")
        pick("import", export(after.text))
        app.awaitText("Added 0 entries and 1 history record")
    }

    @Test
    fun aFileThatIsNotAnExportIsRefused() {
        openPage("settings-data")
        pick("import", export("not an export"))
        app.awaitText(context.getString(R.string.import_not_export))
    }

    @Test
    fun anExportOfANewerVersionIsRefused() {
        openPage("settings-data")
        pick(
            "import",
            export(
                """{"format":"task-calendar","version":99,"exportedAt":0,
                |"entries":[],"records":[]}
                """.trimMargin(),
            ),
        )
        app.awaitText(context.getString(R.string.import_newer))
    }

    @Test
    fun aDamagedExportIsRefused() {
        openPage("settings-data")
        val untitled =
            """{"format":"task-calendar","version":1,"exportedAt":0,"records":[],"entries":[
            |{"id":"a","title":" ","type":"TASK","date":"2027-01-02",
            |"scheduleFrom":0,"updatedAt":0}]}
            """.trimMargin()
        pick("import", export(untitled))
        app.awaitText(context.getString(R.string.import_invalid))
    }

    @Test
    fun aFileFarLargerThanAnExportIsNotRead() {
        openPage("settings-data")
        pick("import", export("x".repeat(TOO_LARGE_BYTES)))
        app.awaitText(context.getString(R.string.import_unreadable))
    }

    @Test
    fun aFileThatCannotBeOpenedIsReported() {
        openPage("settings-data")
        pick("import", File(files.root, "missing"))
        app.awaitText(context.getString(R.string.import_unreadable))
    }

    @Test
    fun aCancelledImportSaysNothing() {
        openPage("settings-data")
        pick("import", null)
        app.waitForIdle()
        app.onAllNodesWithTag("data-message").assertCountEquals(0)
    }
}
