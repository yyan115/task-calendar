package app.taskcalendar.core

/** Stores what is newer and returns the stored versions of what was older. */
private fun <T> SyncStore.merge(
    incoming: List<T>,
    stored: (T) -> T?,
    updatedAt: (T) -> Long,
    save: (T) -> Unit,
): List<T> =
    incoming.mapNotNull { item ->
        val current = stored(item)
        if (current == null || incomingWins(updatedAt(item), updatedAt(current))) {
            save(item)
            null
        } else {
            current.takeIf { it != item }
        }
    }

/**
 * Answers a device: keeps the later version of each item it sent, and returns what changed since
 * its cursor together with the stored versions of the items it sent that lost.
 */
fun SyncStore.exchange(request: SyncRequest): SyncResponse {
    val otherServer = request.serverId != null && request.serverId != serverId
    val reset = otherServer || request.cursor > cursor()
    val since = if (reset || request.serverId == null) 0L else request.cursor
    val entries =
        merge(request.entries, { entry(it.id) }, Entry::updatedAt, ::save)
    val records =
        merge(request.records, { record(it.id) }, Record::updatedAt, ::save)
    return SyncResponse(
        serverId = serverId,
        cursor = cursor(),
        reset = reset,
        entries = (entriesAfter(since) + entries).distinctBy { it.id },
        records = (recordsAfter(since) + records).distinctBy { it.id },
    )
}
