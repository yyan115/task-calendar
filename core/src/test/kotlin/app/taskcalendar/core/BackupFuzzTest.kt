package app.taskcalendar.core

import org.junit.Test
import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertTrue

private const val SEED = 1L
private const val FILES = 2_000
private const val LONGEST_NOISE = 400
private const val KINDS_OF_DAMAGE = 3

/** What the reader of an export does with text that nobody wrote on purpose. */
class BackupFuzzTest {
    private val random = Random(SEED)
    private val export =
        writeBackup(listOf(entry("2027-01-02", weekly)), emptyList(), now = 1)

    /** Reads a file, and returns why it was refused, or null when it was read. */
    private fun problemOf(text: String): BackupProblem? =
        try {
            val _ = readBackup(text)
            null
        } catch (refused: BackupException) {
            refused.problem
        }

    private fun noise() =
        String(
            CharArray(random.nextInt(LONGEST_NOISE)) { Char(random.nextInt(Char.MAX_VALUE.code)) },
        )

    /** The export with one piece of it removed, repeated or overwritten. */
    private fun damaged(): String {
        val from = random.nextInt(export.length)
        val to = random.nextInt(from, export.length) + 1
        return when (random.nextInt(KINDS_OF_DAMAGE)) {
            0 -> export.removeRange(from, to)
            1 -> export.substring(0, to) + export.substring(from)
            else -> export.replaceRange(from, to, noise())
        }
    }

    @Test
    fun `random text is refused as no export`() {
        val expected = List(FILES) { BackupProblem.NOT_AN_EXPORT }
        assertEquals(expected, List(FILES) { problemOf(noise()) })
    }

    @Test
    fun `a damaged export is read or refused and never breaks the reader`() {
        // Any other failure of the reader leaves this list unmade.
        val outcomes = List(FILES) { problemOf(damaged()) }
        assertTrue(BackupProblem.NOT_AN_EXPORT in outcomes)
    }
}
