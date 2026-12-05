package app.taskcalendar.core

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class SyncTest {
    @Test
    fun `the latest change wins`() {
        assertTrue(incomingWins(2, null))
        assertTrue(incomingWins(2, 1))
        assertFalse(incomingWins(1, 1))
        assertFalse(incomingWins(1, 2))
    }

    @Test
    fun `a newer unsent local change is kept`() {
        assertFalse(serverReplacesLocal(serverUpdatedAt = 1, localUpdatedAt = 2, localDirty = true))
        assertTrue(serverReplacesLocal(serverUpdatedAt = 1, localUpdatedAt = 2, localDirty = false))
        assertTrue(serverReplacesLocal(serverUpdatedAt = 3, localUpdatedAt = 2, localDirty = true))
    }

    @Test
    fun `entries survive a JSON round trip`() {
        val original = entry("2027-01-02", quarterly, NextDateRule.FROM_COMPLETION)
        val json = AppJson.encodeToString(Entry.serializer(), original)
        assertEquals(original, AppJson.decodeFromString(Entry.serializer(), json))
    }

    @Test
    fun `malformed rows are rejected`() {
        val bad = entry("2027-01-02").copy(id = "a:b")
        assertThrows(IllegalArgumentException::class.java) { checkSyncRequest(SyncRequest(entries = listOf(bad))) }
    }
}
