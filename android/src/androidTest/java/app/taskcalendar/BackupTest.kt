package app.taskcalendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.BackupException
import app.taskcalendar.core.BackupProblem
import app.taskcalendar.core.readBackup
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
class BackupTest {
    private val today = LocalDate.now()

    @Before
    fun empty() = reset()

    @Test
    fun anExportComesBackAfterTheDataIsGone() =
        runBlocking {
            val repository = container.repository
            val id = repository.create(draft("Water plants", date = today.minusDays(1)))
            val _ =
                repository.record(id, today.minusDays(1), Action.SKIPPED, today, "Away that week")
            val _ = repository.create(draft("Rent", date = today.plusDays(9)))
            val before = data()

            val file = repository.exportBackup()
            assertEquals(2, file.entries)
            reset()
            assertEquals(0, data().entries.size)

            val plan = repository.importBackup(readBackup(file.text))
            assertEquals(2, plan.entries.size)
            assertEquals(1, plan.records.size)
            assertEquals(before.entries.sortedBy { it.id }, data().entries.sortedBy { it.id })
            assertEquals(before.records, data().records)
        }

    @Test
    fun importingTheSameFileTwiceChangesNothing() =
        runBlocking {
            val repository = container.repository
            val _ = repository.create(draft("Water plants"))
            val file = repository.exportBackup()
            assertEquals(0, repository.importBackup(readBackup(file.text)).entries.size)
            assertEquals(1, data().entries.size)
        }

    @Test
    fun aFileThatIsNotAnExportIsRefused() {
        val problem =
            assertThrows(BackupException::class.java) {
                val _ = readBackup("""{"hello":"world"}""")
            }.problem
        assertEquals(BackupProblem.NOT_AN_EXPORT, problem)
    }
}
