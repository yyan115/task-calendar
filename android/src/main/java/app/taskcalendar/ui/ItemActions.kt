package app.taskcalendar.ui

import app.taskcalendar.core.Action
import app.taskcalendar.core.AgendaItem

/** What can be done with an item from a list. */
class ItemActions(
    val open: (entryId: String) -> Unit,
    /** Records the result for today without asking anything. */
    val record: (item: AgendaItem, action: Action) -> Unit,
    /** Opens the dialog with date and remark. */
    val edit: (item: AgendaItem, action: Action) -> Unit,
)
