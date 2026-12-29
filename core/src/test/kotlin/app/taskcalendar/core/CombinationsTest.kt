package app.taskcalendar.core

import org.junit.Test
import java.time.LocalTime
import kotlin.test.assertEquals

private const val LONGEST_USED = 2
private const val NOW = 1L

/** One choice of every setting of an entry and of the way an occurrence is handled. */
private data class Choice(
    val unit: RepeatUnit?,
    val interval: Int,
    val rule: NextDateRule,
    val type: EntryType,
    val start: LocalTime?,
    val alert: LocalTime?,
    val action: Action,
)

private val units = listOf(null) + RepeatUnit.entries
private val intervals = listOf(1, LONGEST_USED)
private val times = listOf(null, LocalTime.NOON)

/**
 * Every combination of the settings, so each group of up to all seven of them is tried together,
 * which covers the groups of one to six that faults come from.
 */
private val choices =
    units.flatMap { unit ->
        intervals.flatMap { interval ->
            NextDateRule.entries.flatMap { rule ->
                EntryType.entries.flatMap { type ->
                    times.flatMap { start ->
                        times.flatMap { alert ->
                            Action.entries.map { action ->
                                Choice(unit, interval, rule, type, start, alert, action)
                            }
                        }
                    }
                }
            }
        }
    }

class CombinationsTest {
    private val date = day("2027-01-02")

    /** Saves an entry of a choice, ticks it when it is a task, and reads back its export. */
    private fun survives(choice: Choice): Boolean {
        val draft =
            EntryDraft(
                title = "Water plants",
                type = choice.type,
                date = date,
                startTime = choice.start,
                repeat = choice.unit?.let { Repeat(it, choice.interval) },
                rule = choice.rule,
                alertTime = choice.alert,
            )
        val entry = createEntry("e1", draft, NOW)
        val records =
            listOf(entry)
                .filter { it.type == EntryType.TASK }
                .map { recordResult(it, emptyList(), date, Handling(choice.action, date, ""), NOW) }
        val read = readBackup(writeBackup(listOf(entry), records, NOW))
        return read.entries == listOf(entry) && read.records == records
    }

    @Test
    fun `every combination of the settings is saved ticked and exported`() {
        assertEquals(emptyList(), choices.filterNot(::survives))
    }

    @Test
    fun `the combinations are complete`() {
        val expected =
            units.size *
                intervals.size *
                NextDateRule.entries.size *
                EntryType.entries.size *
                times.size *
                times.size *
                Action.entries.size
        assertEquals(expected, choices.toSet().size)
    }
}
