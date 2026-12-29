package app.taskcalendar

import androidx.test.ext.junit.runners.AndroidJUnit4
import app.taskcalendar.core.Action
import app.taskcalendar.core.Entry
import app.taskcalendar.core.Record
import app.taskcalendar.core.SyncResponse
import app.taskcalendar.sync.SyncResult
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.net.HttpURLConnection.HTTP_OK
import java.time.LocalDate
import kotlin.test.assertEquals

private const val TOKEN = """{"token":"t"}"""

/** What the phone does with its rows when the answer of a sync arrives. */
@RunWith(AndroidJUnit4::class)
class SyncRowsTest {
    private val client get() = syncFeature.client

    @Before
    fun empty() = reset()

    private fun signIn(address: String) = runBlocking { client.signIn(address, "test-password") }

    private fun sync() = runBlocking { client.sync() }

    /** Signs in to a server whose answers to a sync come from [answers] in turn. */
    private fun answeringInTurn(vararg answers: () -> String): Answering {
        val left = ArrayDeque(answers.toList())
        val server =
            Answering { path ->
                HTTP_OK to if (path == "/api/login") TOKEN else left.removeFirst().invoke()
            }
        assertEquals(null, signIn(server.url))
        return server
    }

    private fun sent(
        entries: List<Entry> = emptyList(),
        records: List<Record> = emptyList(),
        reset: Boolean = false,
    ) = Json.encodeToString(
        SyncResponse.serializer(),
        SyncResponse("server", 1, reset, entries, records),
    )

    private fun dirty() =
        runBlocking {
            container.database
                .entryDao()
                .dirty()
                .size
        }

    private fun dirtyRecords() =
        runBlocking {
            container.database
                .recordDao()
                .dirty()
                .size
        }

    private fun ticked(): String =
        runBlocking {
            val today = LocalDate.now()
            val id = container.repository.create(draft("Water plants", date = today))
            val _ = container.repository.record(id, today, Action.DONE, today, "")
            id
        }

    @Test
    fun aServerThatForgotThePhoneGetsEverythingAgain() {
        val _ = ticked()
        answeringInTurn({ sent(reset = true) }, { sent() }).use {
            assertEquals(SyncResult.Done, sync())
        }
        assertEquals(0, dirty())
        assertEquals(0, dirtyRecords())
    }

    @Test
    fun signingInToTheSameServerAgainSendsNothingAgain() {
        val _ = ticked()
        answeringInTurn({ sent() }).use { server ->
            assertEquals(SyncResult.Done, sync())
            assertEquals(null, signIn(server.url))
        }
        assertEquals(0, dirty())
    }

    @Test
    fun anOlderCopyFromTheServerDoesNotReplaceAChange() {
        val id = ticked()
        val entry = data().entries.single()
        val record = data().records.single()
        val older = listOf(entry.copy(title = "Old", updatedAt = 1))
        val olderRecords = listOf(record.copy(remark = "old", updatedAt = 1))
        answeringInTurn({ sent(older, olderRecords) }).use {
            runBlocking { val _ = container.repository.update(id, draft("New")) }
            assertEquals(SyncResult.Done, sync())
        }
        assertEquals("New", data().entries.single().title)
    }

    @Test
    fun aRecordUndoneWhileItWasSentStaysToBeSent() {
        val id = ticked()
        val undo = {
            runBlocking { val _ = container.repository.undo(id, LocalDate.now()) }
            sent()
        }
        answeringInTurn(undo).use { assertEquals(SyncResult.Done, sync()) }
        assertEquals(1, dirtyRecords())
    }

    @Test
    fun rowsRemovedWhileTheyWereSentAreLeftOut() {
        val _ = ticked()
        val clear = {
            container.database.clearAllTables()
            sent()
        }
        answeringInTurn(clear).use { assertEquals(SyncResult.Done, sync()) }
        assertEquals(0, dirty())
    }

    @Test
    fun aRowEditedWhileItWasSentStaysToBeSent() {
        val id =
            runBlocking { container.repository.create(draft("Before", date = LocalDate.now())) }
        val server =
            Answering { path ->
                if (path == "/api/login") {
                    HTTP_OK to TOKEN
                } else {
                    runBlocking { val _ = container.repository.update(id, draft("After")) }
                    HTTP_OK to sent()
                }
            }
        server.use {
            assertEquals(null, signIn(it.url))
            assertEquals(SyncResult.Done, sync())
        }
        val dirty = runBlocking { container.database.entryDao().dirty() }
        assertEquals(1, dirty.size)
    }
}
