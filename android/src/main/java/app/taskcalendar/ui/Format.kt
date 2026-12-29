package app.taskcalendar.ui

import android.text.format.DateFormat
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Any hour of each half of the day, to ask for its name. */
private const val A_MORNING_HOUR = 1
private const val AN_AFTERNOON_HOUR = 13

private val formatters = ConcurrentHashMap<Pair<Locale, String>, DateTimeFormatter>()

/** A formatter for the way that the language of the phone writes the parts in [skeleton]. */
private fun formatter(skeleton: String): DateTimeFormatter {
    val locale = Display.locale
    return formatters.getOrPut(locale to skeleton) {
        // Some languages write the time of day with letters that java.time does not know.
        val pattern =
            DateFormat.getBestDateTimePattern(locale, skeleton).replace('B', 'a').replace('b', 'a')
        try {
            DateTimeFormatter.ofPattern(pattern, locale)
        } catch (_: IllegalArgumentException) {
            DateTimeFormatter.ofPattern(plainPatterns.getValue(skeleton), locale)
        }
    }
}

/** Plain patterns for a language whose own pattern java.time cannot read, one for each skeleton. */
private val plainPatterns =
    mapOf(
        "Hm" to "HH:mm",
        "hm" to "h:mm a",
        "ha" to "h a",
        "dMMMHm" to "d MMM HH:mm",
        "dMMMhm" to "d MMM h:mm a",
        "EEEdMMM" to "EEE d MMM",
        "EEEdMMMy" to "EEE d MMM y",
        "EEEEdMMMM" to "EEEE d MMMM",
        "EEEEdMMMMy" to "EEEE d MMMM y",
        "MMMy" to "MMM y",
        "LLLL" to "LLLL",
        "LLL" to "LLL",
        "MMMMy" to "MMMM y",
    )

/** "Sat 5 Dec", with the year only when it is not the current one. */
fun shortDate(
    date: LocalDate,
    today: LocalDate = LocalDate.now(),
): String = date.format(formatter(if (date.year == today.year) "EEEdMMM" else "EEEdMMMy"))

/** "Saturday 5 December". */
fun longDate(
    date: LocalDate,
    today: LocalDate = LocalDate.now(),
): String = date.format(formatter(if (date.year == today.year) "EEEEdMMMM" else "EEEEdMMMMy"))

fun shortTime(time: LocalTime): String =
    time.format(formatter(if (Display.use24Hours) "Hm" else "hm"))

/** "14:00" or "2 PM". */
fun hourLabel(hour: Int): String =
    LocalTime.of(hour, 0).format(formatter(if (Display.use24Hours) "Hm" else "ha"))

/** The word before or after noon, such as "AM" or "PM". */
fun periodName(afternoon: Boolean): String =
    LocalTime
        .of(if (afternoon) AN_AFTERNOON_HOUR else A_MORNING_HOUR, 0)
        .format(DateTimeFormatter.ofPattern("a", Display.locale))

fun timeRange(
    start: LocalTime?,
    end: LocalTime?,
): String = if (start == null) "" else shortTime(start) + end?.let { "–${shortTime(it)}" }.orEmpty()

// The title of the calendar names the month that is shown. The dates are in the grid below it.

/**
 * The titles for the days from [first] to [last], longest first. The header shows the first that
 * fits.
 */
fun calendarTitles(
    first: LocalDate,
    last: LocalDate,
    today: LocalDate = LocalDate.now(),
): List<String> {
    val from = YearMonth.from(first)
    val to = YearMonth.from(last)
    if (from == to) {
        val current = from.year == today.year
        return listOf(
            from.format(formatter(if (current) "LLLL" else "MMMMy")),
            from.format(formatter(if (current) "LLL" else "MMMy")),
        )
    }
    // A week that runs into the next month, such as "Nov – Dec".
    val short = "${from.format(formatter("LLL"))} – ${to.format(formatter("LLL"))}"
    val long =
        when {
            from.year != to.year -> {
                "${from.format(formatter("MMMy"))} – ${to.format(formatter("MMMy"))}"
            }

            to.year != today.year -> {
                "${from.format(formatter("LLL"))} – ${to.format(formatter("MMMy"))}"
            }

            else -> {
                short
            }
        }
    return listOf(long, short)
}

/** "Sat 5 Dec 14:30", for a time in the past or the future such as the last sync. */
fun dateTime(moment: java.time.LocalDateTime): String =
    moment.format(formatter(if (Display.use24Hours) "dMMMHm" else "dMMMhm"))
