package app.taskcalendar.core

import java.time.LocalDate

/** How one occurrence went. */
data class Handling(
    val action: Action,
    val actedDate: LocalDate,
    val remark: String = "",
)
