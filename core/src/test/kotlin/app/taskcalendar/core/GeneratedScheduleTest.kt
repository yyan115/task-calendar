package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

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
            Random(1).let { random ->
                List(24) { day("2020-01-01").plusDays(random.nextLong(0, 20_000)) }
            }

    private val repeats =
        RepeatUnit.entries
            .flatMap { unit ->
                listOf(1, 2, 3, 4, 6, 12, 28, 52, 90).map { Repeat(unit, it) }
            }.filter { it.unit != RepeatUnit.YEAR || it.interval <= 12 }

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
        val random = Random(2)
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
        assertTrue("only $sequences sequences ran", sequences > 10_000)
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
        repeat(8) { step ->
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
            val action = if (random.nextInt(4) == 0) Action.SKIPPED else Action.DONE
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
        val random = Random(3)
        repeat(1_500) { round ->
            val today = day("2027-01-01").plusDays(random.nextLong(0, 700))
            val entries =
                List(random.nextInt(1, 7)) { index ->
                    val type = if (random.nextBoolean()) EntryType.TASK else EntryType.EVENT
                    val repeat = if (random.nextInt(4) == 0) null else repeats.random(random)
                    createEntry(
                        "e$index",
                        EntryDraft(
                            "Item $index",
                            type,
                            today.plusDays(random.nextLong(-120, 60)),
                            repeat = repeat,
                            rule = NextDateRule.entries.random(random),
                            alertTime = java.time.LocalTime.NOON,
                        ),
                        now = 0,
                    )
                }
            var records = emptyList<Record>()
            for (entry in entries.filter { it.type == EntryType.TASK }) {
                repeat(random.nextInt(0, 4)) {
                    val due = pendingDue(entry, records) ?: return@repeat
                    if (due <=
                        today
                    ) {
                        records =
                            records + recordResult(entry, records, due, Action.DONE, due, "", 1)
                    }
                }
            }
            val from = today.minusDays(random.nextLong(0, 60))
            val to = from.plusDays(random.nextLong(0, 90))
            val where = "round $round"

            val items = calendarItems(entries, records, from, to, today)
            assertTrue(where, items.all { it.date in from..to })
            assertEquals(
                "duplicates, $where",
                items.size,
                items.map { it.entryId to it.date }.distinct().size,
            )
            assertEquals("order, $where", items.map { it.date }.sorted(), items.map { it.date })
            for (entry in entries) {
                val own = items.filter { it.entryId == entry.id }
                val pending = pendingDue(entry, records)
                assertTrue(
                    where,
                    own.count { it.state == ItemState.DUE || it.state == ItemState.OVERDUE } <= 1,
                )
                assertTrue(
                    "planned too early, $where",
                    own.filter { it.state == ItemState.PLANNED }.all {
                        it.date > today && it.date > pending!!
                    },
                )
                assertTrue(
                    where,
                    own.filter { it.state == ItemState.OVERDUE }.all {
                        it.date == pending && it.date < today
                    },
                )
                assertTrue(
                    where,
                    own.filter { it.state == ItemState.DUE }.all {
                        it.date == pending && it.date >= today
                    },
                )
                if (pending != null &&
                    pending in from..to
                ) {
                    assertTrue("pending missing, $where", own.any { it.date == pending })
                }
            }

            val due = dueList(entries, records, today)
            val all = due.overdue + due.today + due.upcoming
            assertEquals(where, all.size, all.map { it.entryId }.distinct().size)
            assertTrue(where, due.overdue.all { it.date < today && it.type == EntryType.TASK })
            assertTrue(where, due.today.all { it.date == today })
            assertTrue(where, due.upcoming.all { it.date > today })

            val now = today.atTime(random.nextInt(24), random.nextInt(60))
            val setUp = now.minusDays(random.nextLong(0, 200))
            val plan =
                planNotifications(
                    entries,
                    records,
                    emptySet(),
                    now,
                    setUp,
                    java.time.ZoneOffset.UTC,
                )
            assertEquals(
                where,
                plan.post.size,
                plan.post
                    .map { it.entryId }
                    .distinct()
                    .size,
            )
            assertTrue(
                where,
                plan.post.all {
                    val due = it.date.atTime(it.time)
                    due <= now && due >= setUp
                },
            )
            assertTrue(where, plan.next?.let { it > now } ?: true)
            assertTrue(where, plan.post.all { it.key in plan.current })
            val again =
                planNotifications(
                    entries,
                    records,
                    plan.post.map { it.key }.toSet(),
                    now,
                    setUp,
                    java.time.ZoneOffset.UTC,
                )
            assertTrue("repeated, $where", again.post.isEmpty())
        }
    }
}
