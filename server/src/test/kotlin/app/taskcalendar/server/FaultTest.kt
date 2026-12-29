package app.taskcalendar.server

import app.taskcalendar.core.MAX_NOTES
import app.taskcalendar.core.createEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

/** Enough pages for the tables, and too few for many long notes. */
private const val PAGES = 24

/** Far more items with long notes than the pages hold. */
private const val MANY = 100

/** What happens to the data when a write fails. */
class FaultTest {
    @TempDir
    lateinit var dir: File

    private fun open(maxPages: Int? = null) = Store(File(dir, "test.db").path, maxPages)

    private fun item(
        id: String,
        notes: String = "",
    ) = createEntry(id, draft().copy(notes = notes), 1)

    private fun Store.saveMany(): Throwable? =
        runCatching {
            repeat(MANY) { save(item("large$it", "a".repeat(MAX_NOTES))) }
        }.exceptionOrNull()

    /** Writes to a database that may hold few pages, until a write finds no room. */
    private fun fill(): Throwable? =
        open(PAGES).use { store ->
            store.save(item("kept"))
            store.saveMany()
        }

    @Test
    fun aFullDiskIsReported() {
        val failure = fill()
        assertTrue("full" in failure?.message.orEmpty(), failure?.message)
    }

    @Test
    fun aFailedWriteLeavesTheDataWhole() {
        open().use { store ->
            val before = store.also { it.save(item("kept")) }.cursor()
            val failed =
                runCatching {
                    store.locked {
                        save(item("half"))
                        error("the second write fails")
                    }
                }
            assertTrue(failed.isFailure)
            assertNull(store.entry("half"))
            assertEquals(before, store.cursor())
        }
    }

    @Test
    fun aFailureDuringRecoveryIsHandled() {
        val _ = fill()
        // The database that hit its limit is opened again, and fails a second write at once.
        open(PAGES).use { store ->
            assertTrue(store.saveMany() != null)
            assertEquals("kept", store.entry("kept")?.id)
            assertNull(store.entry("large${MANY - 1}"))
        }
    }
}
