package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.random.Random
import kotlin.test.assertTrue

/** The random data is the same on every run. */
private const val DATA_SEED = 3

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

/** One round of random data. */
private data class Sample(
    val round: Int,
    val today: LocalDate,
    val entries: List<Entry>,
    val records: List<Record>,
)

/** The calendar, the due list and the notifications agree about many random calendars. */
class GeneratedAgendaTest {
    @Test
    fun `calendar, agenda and notifications agree for random data`() {
        assertAgreement(Random(DATA_SEED))
    }

    private fun assertAgreement(random: Random) {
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
        val repeat = if (random.nextInt(ONE_IN) == 0) null else generatedRepeats.random(random)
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
                    val done = Handling(Action.DONE, due)
                    records = records + recordResult(entry, records, due, done, now = 1)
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
        assertTrue(items.all { it.date in from..to }, where)
        val distinct = items.map { it.entryId to it.date }.distinct()
        assertEquals("duplicates, $where", items.size, distinct.size)
        assertEquals("order, $where", items.map { it.date }.sorted(), items.map { it.date })
        for (entry in sample.entries) {
            val own = items.filter { it.entryId == entry.id }
            val pending = pendingDue(entry, sample.records)
            checkStates(own, pending, sample.today, where)
            if (pending != null && pending in from..to) {
                assertTrue(own.any { it.date == pending }, "pending missing, $where")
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
        assertTrue(waiting.size <= 1, where)
        assertTrue(waiting.all { it.date == pending }, where)
        assertTrue(waiting.all { (it.date < today) == (it.state == ItemState.OVERDUE) }, where)
        val planned = own.filter { it.state == ItemState.PLANNED }
        assertTrue(
            planned.all { it.date > today && it.date > requireNotNull(pending) },
            "planned too early, $where",
        )
    }

    private fun checkDueList(sample: Sample) {
        val where = "round ${sample.round}"
        val today = sample.today
        val due = dueList(sample.entries, sample.records, today)
        val all = due.overdue + due.today + due.upcoming
        assertEquals(where, all.size, all.map { it.entryId }.distinct().size)
        assertTrue(due.overdue.all { it.date < today && it.type == EntryType.TASK }, where)
        assertTrue(due.today.all { it.date == today }, where)
        assertTrue(due.upcoming.all { it.date > today }, where)
    }

    private fun checkNotifications(
        sample: Sample,
        random: Random,
    ) {
        val where = "round ${sample.round}"
        val now = sample.today.atTime(random.nextInt(HOURS), random.nextInt(MINUTES))
        val setUp = now.minusDays(random.nextLong(0, SETUP_SPAN_DAYS))

        fun plan(shown: Set<String>) =
            planNotifications(
                sample.entries,
                sample.records,
                PlanningMoment(shown, now, setUp, ZoneOffset.UTC),
            )

        val first = plan(emptySet())
        assertEquals(
            where,
            first.post.size,
            first.post
                .map { it.entryId }
                .distinct()
                .size,
        )
        assertTrue(first.post.all { it.date.atTime(it.time) in setUp..now }, where)
        assertTrue(first.next?.let { it > now } ?: true, where)
        assertTrue(first.post.all { it.key in first.current }, where)
        val again = plan(first.post.map { it.key }.toSet())
        assertTrue(again.post.isEmpty(), "repeated, $where")
    }
}
