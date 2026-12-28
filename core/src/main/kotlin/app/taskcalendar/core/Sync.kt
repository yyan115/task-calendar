package app.taskcalendar.core

import kotlinx.serialization.Serializable

/** Local changes sent by a device, and how far it has read the server's changes. */
@Serializable
data class SyncRequest(
    val serverId: String? = null,
    val cursor: Long = 0,
    val entries: List<Entry> = emptyList(),
    val records: List<Record> = emptyList(),
)

@Serializable
data class SyncResponse(
    val serverId: String,
    val cursor: Long,
    /** The server does not know the device's cursor. The device must send everything again. */
    val reset: Boolean,
    val entries: List<Entry>,
    val records: List<Record>,
)

/** The latest change wins. A tie keeps the stored version. */
fun incomingWins(
    incomingUpdatedAt: Long,
    storedUpdatedAt: Long?,
): Boolean = storedUpdatedAt == null || incomingUpdatedAt > storedUpdatedAt

/** Whether a device should replace its own copy with the server's. */
fun serverReplacesLocal(
    serverUpdatedAt: Long,
    localUpdatedAt: Long?,
    localDirty: Boolean,
): Boolean = localUpdatedAt == null || !localDirty || serverUpdatedAt >= localUpdatedAt

private val idPattern = Regex("[A-Za-z0-9-]{1,64}")

/** Rejects rows a correct client cannot produce. */
fun checkSyncRequest(request: SyncRequest) {
    for (entry in request.entries) {
        require(idPattern.matches(entry.id)) { "Invalid entry id" }
        if (!entry.deleted) {
            val draft =
                EntryDraft(
                    entry.title,
                    entry.type,
                    entry.date,
                    entry.startTime,
                    entry.endTime,
                    entry.repeat,
                    entry.rule,
                    entry.alertTime,
                    entry.notes,
                )
            validate(draft)?.let { throw IllegalArgumentException(it.message) }
        }
    }
    for (record in request.records) {
        require(idPattern.matches(record.entryId)) { "Invalid entry id" }
        require(record.remark.length <= MAX_REMARK) { "Remark too long" }
    }
}
