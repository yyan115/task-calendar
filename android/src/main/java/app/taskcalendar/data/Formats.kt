package app.taskcalendar.data

/** How times are written. System follows the 12-hour or 24-hour setting of the phone. */
enum class TimeFormat(
    val code: String,
) {
    SYSTEM("system"),
    H12("12"),
    H24("24"),
    ;

    companion object {
        fun fromCode(code: String?) = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

/** The first day of the week in the calendar. System follows the language of the phone. */
enum class WeekStart(
    val code: String,
) {
    SYSTEM("system"),
    MONDAY("monday"),
    SUNDAY("sunday"),
    SATURDAY("saturday"),
    ;

    companion object {
        fun fromCode(code: String?) = entries.firstOrNull { it.code == code } ?: SYSTEM
    }
}

data class Formats(
    val time: TimeFormat = TimeFormat.SYSTEM,
    val weekStart: WeekStart = WeekStart.SYSTEM,
)

/** What the calendar shows: a month, a week with hours, or a day with hours. */
enum class CalendarView(
    val code: String,
) {
    MONTH("month"),
    WEEK("week"),
    DAY("day"),
    ;

    companion object {
        fun fromCode(code: String?) = entries.firstOrNull { it.code == code } ?: MONTH
    }
}
