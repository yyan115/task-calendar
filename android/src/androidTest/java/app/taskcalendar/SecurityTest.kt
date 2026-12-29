package app.taskcalendar

import android.content.pm.ActivityInfo
import android.content.pm.ComponentInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ProviderInfo
import android.content.pm.ServiceInfo
import android.os.Build
import android.system.Os
import android.system.OsConstants
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.BackupException
import app.taskcalendar.core.MAX_TITLE
import app.taskcalendar.core.readBackup
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

/** Holds the empty activity that Compose tests start in, which only debug builds have. */
private const val TEST_HOST = "androidx.activity.ComponentActivity"

/** The permission that others need to reach a part of the app. */
internal val ComponentInfo.guard: String?
    get() =
        when (this) {
            is ActivityInfo -> permission
            is ServiceInfo -> permission
            is ProviderInfo -> readPermission
            else -> null
        }

/** The data stays with the app, and only the parts meant for others can be reached. */
@RunWith(AndroidJUnit4::class)
class SecurityTest {
    private val today = LocalDate.now()

    @Before
    fun empty() = reset()

    @Test
    fun dataIsPrivateToTheApp() {
        runBlocking {
            val _ = container.repository.create(draft("Water plants"))
        }
        val others =
            context.dataDir
                .walkTopDown()
                .filter { it.isFile }
                .filter { Os.stat(it.path).st_mode and OsConstants.S_IRWXO != 0 }
                .toList()
        assertEquals(emptyList<Any>(), others)
        val external = context.getExternalFilesDir(null)?.walkTopDown()?.filter { it.isFile }
        assertEquals(emptyList<Any>(), external?.toList().orEmpty())
    }

    @Test
    fun nothingPersonalIsLogged() {
        val secret = "Private${System.nanoTime()}"
        val _ = shell("logcat -c")
        runBlocking {
            val id = container.repository.create(draft(secret))
            val _ =
                container.repository.record(id, today, Action.DONE, today, "Remark about $secret")
            container.scheduler.refresh()
        }
        assertFalse(shell("logcat -d").contains(secret))
    }

    private fun packageInfo(): PackageInfo {
        val parts =
            PackageManager.GET_ACTIVITIES or PackageManager.GET_RECEIVERS or
                PackageManager.GET_SERVICES or PackageManager.GET_PROVIDERS
        val manager = context.packageManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.getPackageInfo(
                context.packageName,
                PackageManager.PackageInfoFlags.of(parts.toLong()),
            )
        } else {
            // The only way to ask before Android 13.
            @Suppress("DEPRECATION")
            manager.getPackageInfo(context.packageName, parts)
        }
    }

    @Test
    fun onlyIntendedComponentsAreExported() {
        val info = packageInfo()
        val components: List<ComponentInfo> =
            listOf(info.activities, info.receivers, info.services, info.providers)
                .flatMap { it?.toList().orEmpty() }
        // A part that asks for a permission is open only to the system and to the shell.
        val open =
            components
                .filter { it.exported && it.guard == null && it.name != TEST_HOST }
                .map { it.name }
                .toSet()
        val intended =
            setOf("app.taskcalendar.ui.MainActivity", "app.taskcalendar.widget.DueWidgetReceiver")
        assertEquals(intended, open)
    }

    @Test
    fun importedFilesAreValidated() {
        val tooLong = "a".repeat(MAX_TITLE + 1)
        val refused =
            listOf(
                "not an export",
                """{"format":"other","version":1,"exportedAt":0,"entries":[],"records":[]}""",
                """{"format":"task-calendar","version":99,"exportedAt":0,
                |"entries":[],"records":[]}
                """.trimMargin(),
                """{"format":"task-calendar","version":1,"exportedAt":0,"records":[],"entries":[
                |{"id":"a","title":"$tooLong","type":"TASK","date":"2027-01-02",
                |"scheduleFrom":0,"updatedAt":0}]}
                """.trimMargin(),
                """{"format":"task-calendar","version":1,"exportedAt":0,"records":[],"entries":[
                |{"id":"../a","title":"A","type":"TASK","date":"2027-01-02",
                |"scheduleFrom":0,"updatedAt":0}]}
                """.trimMargin(),
            )
        for (file in refused) {
            assertThrows(file.take(MAX_TITLE), BackupException::class.java) {
                val _ = readBackup(file)
            }
        }
    }

    @Test
    fun dataCanBeExportedAndDeleted() =
        runBlocking {
            val repository = container.repository
            val id = repository.create(draft("Water plants"))
            assertTrue("Water plants" in repository.exportBackup().text)
            val _ = repository.delete(id)
            assertEquals(0, repository.exportBackup().entries)
            assertFalse("Water plants" in repository.exportBackup().text)
        }
}
