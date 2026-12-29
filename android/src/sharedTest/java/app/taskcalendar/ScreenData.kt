package app.taskcalendar

import app.taskcalendar.core.Action
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import kotlinx.coroutines.runBlocking
import java.time.LocalDate
import java.time.LocalTime

private const val LONG =
    "Annual check of the smoke alarms, the fire extinguisher and the first aid box"

private const val REMARK =
    "Away for the whole week, so a neighbour looked after the plants on the balcony instead"

private val quarterly = Repeat(RepeatUnit.MONTH, interval = 3)
private val yearly = Repeat(RepeatUnit.YEAR, interval = 1)

private suspend fun tasks(today: LocalDate) {
    val repository = container.repository
    val lastWeek = today.minusWeeks(1)
    val before = today.minusWeeks(2)
    val history = repository.create(draft("Water plants", date = before))
    val _ = repository.record(history, before, Action.DONE, before, "")
    // Skipped a day after it was due.
    val _ = repository.record(history, lastWeek, Action.SKIPPED, lastWeek.plusDays(1), REMARK)
    val overdue = draft("Replace air filter", date = today.minusDays(1), repeat = quarterly)
    val _ = repository.create(overdue)
    val _ = repository.create(draft(LONG, date = today, repeat = yearly))
    val _ = repository.create(draft("Take out recycling"))
    val later = today.plusYears(1)
    val _ = repository.create(draft("Passport renewal", date = later, repeat = null))
}

private fun event(
    title: String,
    date: LocalDate,
) = draft(title, EntryType.EVENT, date, null)

private suspend fun events(today: LocalDate) {
    val repository = container.repository
    val library =
        event("Library visit with a rather long title", today).copy(
            startTime = LocalTime.parse("14:30"),
            endTime = LocalTime.parse("15:30"),
            alertTime = LocalTime.parse("14:00"),
            notes = "Return the two books and ask about the reservation. $LONG",
        )
    val dentist =
        event("Dentist appointment", today).copy(
            startTime = LocalTime.parse("15:00"),
            endTime = LocalTime.parse("16:00"),
        )
    val bank = event("Call the bank", today).copy(startTime = LocalTime.parse("09:00"))
    for (draft in listOf(library, dentist, bank)) {
        val _ = repository.create(draft)
    }
    // More on one day than a cell of the month can name.
    for (title in listOf("🎂 Birthday", "عيد ميلاد", "Bins", "Rent", "Bank")) {
        val _ = repository.create(event(title, today.plusDays(2)))
    }
}

/** Entries of every kind, with long texts, other scripts and history. */
internal fun seedScreens(today: LocalDate) =
    runBlocking {
        tasks(today)
        events(today)
    }
