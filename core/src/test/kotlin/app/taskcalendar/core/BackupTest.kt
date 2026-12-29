package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalTime

/** Times of an export and of edits made before and after it. */
private const val EXPORTED = 5L
private const val EDITED = 10L
private const val EDITED_EARLIER = EDITED - 1
private const val EDITED_LATER = EDITED + 1
private const val DELETED_AFTER = EDITED + EDITED

class BackupTest {
    private fun record(
        entryId: String = "e1",
        due: String = "2027-01-02",
        updatedAt: Long = EDITED,
        deleted: Boolean = false,
    ) = Record(
        entryId,
        day(due),
        Action.DONE,
        day(due),
        actedAt = 1,
        remark = "kept",
        updatedAt = updatedAt,
        deleted = deleted,
    )

    private fun stored(vararg entries: Entry) = entries.associateBy { it.id }

    private fun storedRecords(vararg records: Record) = records.associateBy { it.id }

    private fun problem(text: String) =
        assertThrows(BackupException::class.java) { val _ = readBackup(text) }.problem

    @Test
    fun `an export reads back as it was written`() {
        val entries =
            listOf(entry("2027-01-02", weekly), entry("2027-02-01").copy(id = "e2", title = "Rent"))
        val records = listOf(record(), record("e2", "2027-02-01"))
        val backup = readBackup(writeBackup(entries, records, now = EXPORTED))
        assertEquals(entries, backup.entries)
        assertEquals(records, backup.records)
        assertEquals(EXPORTED, backup.exportedAt)
        assertEquals("task-calendar", backup.format)
        assertEquals(1, backup.version)
    }

    @Test
    fun `deleted entries and history are not exported`() {
        val gone = entry("2027-01-02").copy(id = "gone", deleted = true)
        val backup =
            readBackup(
                writeBackup(
                    listOf(entry("2027-01-02"), gone),
                    listOf(record(), record(deleted = true, due = "2027-01-09")),
                    EXPORTED,
                ),
            )
        assertEquals(listOf("e1"), backup.entries.map { it.id })
        assertEquals(listOf(day("2027-01-02")), backup.records.map { it.dueDate })
    }

    @Test
    fun `text that is not an export is refused`() {
        assertEquals(BackupProblem.NOT_AN_EXPORT, problem("hello"))
        assertEquals(BackupProblem.NOT_AN_EXPORT, problem("""{"hello":1}"""))
        assertEquals(BackupProblem.NOT_AN_EXPORT, problem(""))
        assertEquals(
            BackupProblem.NOT_AN_EXPORT,
            problem(
                """{"format":"task-calendar","version":1,"exportedAt":"soon",""" +
                    """"entries":[],"records":[]}""",
            ),
        )
    }

    @Test
    fun `a date or a time that is not one is refused as no export`() {
        val timed = entry("2027-01-02").copy(startTime = LocalTime.NOON)
        val text = writeBackup(listOf(timed), emptyList(), EXPORTED)
        assertEquals(BackupProblem.NOT_AN_EXPORT, problem(text.replace("2027-01-02", "2027-13-02")))
        assertEquals(BackupProblem.NOT_AN_EXPORT, problem(text.replace("12:00", "25:00")))
    }

    @Test
    fun `an export of another program is refused`() {
        val text =
            writeBackup(emptyList(), emptyList(), EXPORTED)
                .replace("task-calendar", "something-else")
        assertEquals(BackupProblem.NOT_AN_EXPORT, problem(text))
    }

    @Test
    fun `a newer version is refused and the current one is read`() {
        val current = writeBackup(emptyList(), emptyList(), EXPORTED)
        assertEquals(BACKUP_VERSION, readBackup(current).version)
        assertEquals(
            BackupProblem.NEWER_VERSION,
            problem(
                current.replace("\"version\":$BACKUP_VERSION", "\"version\":${BACKUP_VERSION + 1}"),
            ),
        )
        val _ = readBackup(current.replace("\"version\":$BACKUP_VERSION", "\"version\":0"))
    }

    @Test
    fun `an entry that the rules refuse is refused`() {
        val blank = entry("2027-01-02").copy(title = "")
        assertEquals(
            BackupProblem.INVALID,
            problem(writeBackup(listOf(blank), emptyList(), EXPORTED)),
        )
        val badId = entry("2027-01-02").copy(id = "not valid!")
        assertEquals(
            BackupProblem.INVALID,
            problem(writeBackup(listOf(badId), emptyList(), EXPORTED)),
        )
        val longRemark = record().copy(remark = "x".repeat(MAX_REMARK + 1))
        assertEquals(
            BackupProblem.INVALID,
            problem(writeBackup(listOf(entry("2027-01-02")), listOf(longRemark), EXPORTED)),
        )
    }

    @Test
    fun `new entries and history are imported`() {
        val backup =
            Backup(
                exportedAt = EXPORTED,
                entries = listOf(entry("2027-01-02")),
                records = listOf(record()),
            )
        val plan = planImport(backup, emptyMap(), emptyMap())
        assertEquals(backup.entries, plan.entries)
        assertEquals(backup.records, plan.records)
    }

    @Test
    fun `an entry is replaced only by a later edit`() {
        val old = entry("2027-01-02").copy(updatedAt = EDITED)
        val backup = { updatedAt: Long ->
            Backup(
                exportedAt = EXPORTED,
                entries = listOf(old.copy(title = "Edited", updatedAt = updatedAt)),
                records = emptyList(),
            )
        }
        assertEquals(
            listOf("Edited"),
            planImport(backup(EDITED_LATER), stored(old), emptyMap()).entries.map { it.title },
        )
        assertEquals(
            emptyList<Entry>(),
            planImport(backup(EDITED), stored(old), emptyMap()).entries,
        )
        assertEquals(
            emptyList<Entry>(),
            planImport(backup(EDITED_EARLIER), stored(old), emptyMap()).entries,
        )
    }

    @Test
    fun `a deletion made after the export stays`() {
        val deleted = entry("2027-01-02").copy(deleted = true, updatedAt = DELETED_AFTER)
        val backup =
            Backup(
                exportedAt = EXPORTED,
                entries = listOf(entry("2027-01-02").copy(updatedAt = EDITED)),
                records = listOf(record(updatedAt = EDITED)),
            )
        val plan = planImport(backup, stored(deleted), emptyMap())
        assertEquals(emptyList<Entry>(), plan.entries)
        assertEquals(emptyList<Record>(), plan.records)
    }

    @Test
    fun `deleted items of an export are ignored`() {
        val backup =
            Backup(
                exportedAt = EXPORTED,
                entries = listOf(entry("2027-01-02").copy(deleted = true)),
                records = listOf(record(deleted = true)),
            )
        val plan = planImport(backup, stored(entry("2027-01-02")), emptyMap())
        assertEquals(emptyList<Entry>(), plan.entries)
        assertEquals(emptyList<Record>(), plan.records)
    }

    @Test
    fun `history is imported for an entry that is stored or imported`() {
        val keep = entry("2027-01-02").copy(id = "kept")
        val backup =
            Backup(
                exportedAt = EXPORTED,
                entries = listOf(entry("2027-02-01").copy(id = "e2")),
                records = listOf(record("kept"), record("e2", "2027-02-01"), record("nobody")),
            )
        val plan = planImport(backup, stored(keep), emptyMap())
        assertEquals(listOf("kept", "e2"), plan.records.map { it.entryId })
    }

    @Test
    fun `history is replaced only by a later edit`() {
        val old = record(updatedAt = EDITED)
        val entries = listOf(entry("2027-01-02"))
        val plan = { updatedAt: Long ->
            planImport(
                Backup(
                    exportedAt = EXPORTED,
                    entries = entries,
                    records = listOf(record(updatedAt = updatedAt)),
                ),
                stored(entries[0]),
                storedRecords(old),
            )
        }
        assertEquals(1, plan(EDITED_LATER).records.size)
        assertEquals(0, plan(EDITED).records.size)
        assertEquals(0, plan(EDITED_EARLIER).records.size)
    }
}
