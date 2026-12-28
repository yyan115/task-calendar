package app.taskcalendar.core

private const val LONGEST_YEARLY_INTERVAL = 12

/** One in this many ticks is a skip, and one in this many entries does not repeat. */
internal const val ONE_IN = 4

/** Every unit with short and long intervals. */
internal val generatedRepeats =
    RepeatUnit.entries
        .flatMap { unit ->
            listOf(1, 2, 3, 4, 6, 12, 28, 52, 90).map { Repeat(unit, it) }
        }.filter { it.unit != RepeatUnit.YEAR || it.interval <= LONGEST_YEARLY_INTERVAL }
