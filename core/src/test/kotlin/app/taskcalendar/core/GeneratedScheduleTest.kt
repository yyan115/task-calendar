package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.random.Random

/** The random data is the same on every run. */
private const val ANCHOR_SEED = 1
private const val TICK_SEED = 2
private const val DATA_SEED = 3

private const val RANDOM_ANCHORS = 24
private const val ANCHOR_SPAN_DAYS = 20_000L
private const val LONGEST_YEARLY_INTERVAL = 12
private const val TICKS_PER_SEQUENCE = 8
private const val FEWEST_SEQUENCES = 10_000

private const val ROUNDS = 1_500
private const val TODAY_SPAN_DAYS = 700L
private const val MOST_ENTRIES = 6
private const val DAYS_BEFORE_TODAY = 120L
private const val DAYS_AFTER_TODAY = 60L
private const val MOST_TICKS = 3
private const val LONGEST_RANGE_DAYS = 90L
private const val SETUP_SPAN_DAYS = 200L
private const val HOURS = 24
private const val MINUTES = 60

/** One in this many ticks is a skip, and one in this many entries does not repeat. */
private const val ONE_IN = 4

/** One round of random data. */
private data class Sample(
    val round: Int,
    val today: LocalDate,
    val entries: List<Entry>,
    val records: List<Record>,
)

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

    private val repeats =
        RepeatUnit.entries
            .flatMap { unit ->
                listOf(1, 2, 3, 4, 6, 12, 28, 52, 90).map { Repeat(unit, it) }
            }.filter { it.unit != RepeatUnit.YEAR || it.interval <= LONGEST_YEARLY_INTERVAL }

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
            for (repeat in repeats) {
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
                var between = expected
                while (between < next) {
                    assertTrue("$between was free: $where", records.any { it.dueDate == between })
                    between = between.plusDays(1)
                }
            }
            assertEquals("undo: $where", due, pendingDue(task, before + undo(record, now)))
        }
    }

    @Test
    fun `calendar, agenda and notifications agree for random data`() {
        val random = Random(DATA_SEED)
        repeat(ROUNDS) { round ->
            val sample = sample(round, random)
            checkCalendar(sample, random)
            checkDueList(sample)
            checkNotifications(sample, random)
        }
    }

    private fun randomEntry(
        index: Int,
        today: LocalDate,
        random: Random,
    ): Entry {
        val type = if (random.nextBoolean()) EntryType.TASK else EntryType.EVENT
        val repeat = if (random.nextInt(ONE_IN) == 0) null else repeats.random(random)
        val date = today.plusDays(random.nextLong(-DAYS_BEFORE_TODAY, DAYS_AFTER_TODAY))
        val draft =
            EntryDraft(
                "Item $index",
                type,
                date,
                repeat = repeat,
                rule = NextDateRule.entries.random(random),
                alertTime = LocalTime.NOON,
            )
        return createEntry("e$index", draft, now = 0)
    }

    private fun sample(
        round: Int,
        random: Random,
    ): Sample {
        val today = day("2027-01-01").plusDays(random.nextLong(0, TODAY_SPAN_DAYS))
        val entries =
            List(random.nextInt(1, MOST_ENTRIES + 1)) { randomEntry(it, today, random) }
        var records = emptyList<Record>()
        for (entry in entries.filter { it.type == EntryType.TASK }) {
            repeat(random.nextInt(0, MOST_TICKS + 1)) {
                val due = pendingDue(entry, records) ?: return@repeat
                if (due <= today) {
                    records =
                        records + recordResult(entry, records, due, Action.DONE, due, "", now = 1)
                }
            }
        }
        return Sample(round, today, entries, records)
    }

    private fun checkCalendar(
        sample: Sample,
        random: Random,
    ) {
        val from = sample.today.minusDays(random.nextLong(0, DAYS_AFTER_TODAY))
        val to = from.plusDays(random.nextLong(0, LONGEST_RANGE_DAYS))
        val where = "round ${sample.round}"
        val items = calendarItems(sample.entries, sample.records, from, to, sample.today)
        assertTrue(where, items.all { it.date in from..to })
        val distinct = items.map { it.entryId to it.date }.distinct()
        assertEquals("duplicates, $where", items.size, distinct.size)
        assertEquals("order, $where", items.map { it.date }.sorted(), items.map { it.date })
        for (entry in sample.entries) {
            val own = items.filter { it.entryId == entry.id }
            val pending = pendingDue(entry, sample.records)
            checkStates(own, pending, sample.today, where)
            if (pending != null && pending in from..to) {
                assertTrue("pending missing, $where", own.any { it.date == pending })
            }
        }
    }

    /** The items of one entry agree with its pending date. */
    private fun checkStates(
        own: List<AgendaItem>,
        pending: LocalDate?,
        today: LocalDate,
        where: String,
    ) {
        val waiting = own.filter { it.state == ItemState.DUE || it.state == ItemState.OVERDUE }
        assertTrue(where, waiting.size <= 1)
        assertTrue(where, waiting.all { it.date == pending })
        assertTrue(where, waiting.all { (it.date < today) == (it.state == ItemState.OVERDUE) })
        val planned = own.filter { it.state == ItemState.PLANNED }
        assertTrue(
            "planned too early, $where",
            planned.all { it.date > today && it.date > requireNotNull(pending) },
        )
    }

    private fun checkDueList(sample: Sample) {
        val where = "round ${sample.round}"
        val today = sample.today
        val due = dueList(sample.entries, sample.records, today)
        val all = due.overdue + due.today + due.upcoming
        assertEquals(where, all.size, all.map { it.entryId }.distinct().size)
        assertTrue(where, due.overdue.all { it.date < today && it.type == EntryType.TASK })
        assertTrue(where, due.today.all { it.date == today })
        assertTrue(where, due.upcoming.all { it.date > today })
    }

    private fun checkNotifications(
        sample: Sample,
        random: Random,
    ) {
        val where = "round ${sample.round}"
        val now = sample.today.atTime(random.nextInt(HOURS), random.nextInt(MINUTES))
        val setUp = now.minusDays(random.nextLong(0, SETUP_SPAN_DAYS))

        fun plan(shown: Set<String>) =
            planNotifications(sample.entries, sample.records, shown, now, setUp, ZoneOffset.UTC)

        val first = plan(emptySet())
        assertEquals(
            where,
            first.post.size,
            first.post
                .map { it.entryId }
                .distinct()
                .size,
        )
        assertTrue(where, first.post.all { it.date.atTime(it.time) in setUp..now })
        assertTrue(where, first.next?.let { it > now } ?: true)
        assertTrue(where, first.post.all { it.key in first.current })
        val again = plan(first.post.map { it.key }.toSet())
        assertTrue("repeated, $where", again.post.isEmpty())
    }
}
