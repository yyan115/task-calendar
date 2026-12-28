package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.random.Random

/** The random data is the same on every run. */
private const val ANCHOR_SEED = 1
private const val TICK_SEED = 2

private const val RANDOM_ANCHORS = 24
private const val ANCHOR_SPAN_DAYS = 20_000L
private const val TICKS_PER_SEQUENCE = 8
private const val FEWEST_SEQUENCES = 10_000

/**
 * Walks many combinations of start date, repeat, rule and tick pattern and checks
 * properties that hold for every one of them.
 */
class GeneratedScheduleTest {
    private val awkward =
        listOf(
            "2027-01-01",
            "2027-01-28",
            "2027-01-29",
            "2027-01-30",
            "2027-01-31",
            "2027-02-28",
            "2027-03-31",
            "2027-12-31",
            "2028-02-28",
            "2028-02-29",
            "2096-02-29",
            "2100-02-28",
        ).map(::day)

    private val anchors: List<LocalDate> =
        awkward +
            Random(ANCHOR_SEED).let { random ->
                List(RANDOM_ANCHORS) {
                    day("2020-01-01").plusDays(random.nextLong(0, ANCHOR_SPAN_DAYS))
                }
            }

    /** Days between the due date and the day it is ticked. Negative means early. */
    private val patterns: List<(Random) -> Long> =
        listOf(
            { 0L },
            { -1L },
            { 1L },
            { 10L },
            { 400L },
            { it.nextLong(-5, 45) },
        )

    private var sequences = 0

    private fun entryFor(
        anchor: LocalDate,
        repeat: Repeat?,
        rule: NextDateRule,
    ) = createEntry(
        "generated",
        EntryDraft(
            "Generated",
            EntryType.TASK,
            anchor,
            repeat = repeat,
            rule = rule,
            alertTime = null,
        ),
        now = 0,
    )

    @Test
    fun `every sequence of ticks keeps the rules`() {
        val random = Random(TICK_SEED)
        for (anchor in anchors) {
            for (repeat in generatedRepeats) {
                for (rule in NextDateRule.entries) {
                    for (pattern in patterns) {
                        walk(
                            entryFor(anchor, repeat, rule),
                            repeat,
                            pattern,
                            random,
                        )
                    }
                }
            }
        }
        assertTrue("only $sequences sequences ran", sequences > FEWEST_SEQUENCES)
    }

    private fun walk(
        task: Entry,
        repeat: Repeat,
        pattern: (Random) -> Long,
        random: Random,
    ) {
        sequences++
        var records = emptyList<Record>()
        var lastActed = LocalDate.MIN
        var now = 1L
        repeat(TICKS_PER_SEQUENCE) { step ->
            val where = "$repeat ${task.rule} from ${task.date}, step $step, history ${records.map {
                it.dueDate to it.actedDate
            }}"
            val due = checkNotNull(pendingDue(task, records)) { where }
            assertTrue("a ticked date came back: $where", records.none { it.dueDate == due })
            if (task.rule == NextDateRule.FIXED) {
                assertTrue(
                    "$due is not in the series: $where",
                    task.seriesBetween(due, due) == listOf(due),
                )
            }
            if (records.isEmpty()) assertEquals(where, task.date, due)

            // Time only moves forward.
            val acted = maxOf(due.plusDays(pattern(random)), lastActed)
            val action = if (random.nextInt(ONE_IN) == 0) Action.SKIPPED else Action.DONE
            val record = recordResult(task, records, due, action, acted, "", now++)
            val before = records
            records = records + record
            lastActed = acted

            val next = checkNotNull(pendingDue(task, records)) { where }
            assertTrue("$next was already ticked: $where", records.none { it.dueDate == next })
            if (task.rule == NextDateRule.FIXED) {
                val floor = records.maxOf { maxOf(it.dueDate, it.actedDate) }
                assertTrue("$next is not after $floor: $where", next > floor)
                // No date of the series between the floor and the next date is passed over.
                assertTrue(
                    "a date was passed over: $where",
                    task.seriesBetween(floor.plusDays(1), next.minusDays(1)).isEmpty(),
                )
            } else {
                val expected = repeat.addTo(records.maxOf { it.actedDate }, 1)
                assertTrue("$next is before $expected: $where", next >= expected)
                for (offset in 0L until ChronoUnit.DAYS.between(expected, next)) {
                    val between = expected.plusDays(offset)
                    assertTrue("$between was free: $where", records.any { it.dueDate == between })
                }
            }
            assertEquals("undo: $where", due, pendingDue(task, before + undo(record, now)))
        }
    }
}
