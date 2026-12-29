package app.taskcalendar

import android.system.Os
import android.system.OsConstants
import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import kotlin.test.assertFalse

/** What a device keeps from other apps, and what it writes to its log. */
@RunWith(AndroidJUnit4::class)
class DataProtectionTest {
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
}
