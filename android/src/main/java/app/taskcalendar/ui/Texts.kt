package app.taskcalendar.ui

import android.content.res.Resources
import app.taskcalendar.R
import app.taskcalendar.core.DraftError
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit

/** "Every week", "Every 3 months" or "Never". */
fun repeatSummary(
    resources: Resources,
    repeat: Repeat?,
): String {
    if (repeat == null) return resources.getString(R.string.never)
    if (repeat.interval == 1) {
        return resources.getString(
            when (repeat.unit) {
                RepeatUnit.DAY -> R.string.every_day
                RepeatUnit.WEEK -> R.string.every_week
                RepeatUnit.MONTH -> R.string.every_month
                RepeatUnit.YEAR -> R.string.every_year
            },
        )
    }
    val plural =
        when (repeat.unit) {
            RepeatUnit.DAY -> R.plurals.every_days
            RepeatUnit.WEEK -> R.plurals.every_weeks
            RepeatUnit.MONTH -> R.plurals.every_months
            RepeatUnit.YEAR -> R.plurals.every_years
        }
    return resources.getQuantityString(plural, repeat.interval, repeat.interval)
}

fun draftErrorText(
    resources: Resources,
    error: DraftError,
): String =
    resources.getString(
        when (error) {
            DraftError.TITLE_REQUIRED -> R.string.error_title_required
            DraftError.TITLE_TOO_LONG -> R.string.error_title_too_long
            DraftError.NOTES_TOO_LONG -> R.string.error_notes_too_long
            DraftError.DATE_OUT_OF_RANGE -> R.string.error_date_range
            DraftError.INTERVAL_OUT_OF_RANGE -> R.string.error_interval
            DraftError.START_TIME_REQUIRED -> R.string.error_start_required
            DraftError.END_NOT_AFTER_START -> R.string.error_end_before_start
        },
    )
