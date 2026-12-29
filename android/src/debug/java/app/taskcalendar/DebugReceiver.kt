package app.taskcalendar

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import app.taskcalendar.core.EntryDraft
import app.taskcalendar.core.EntryType
import app.taskcalendar.core.Repeat
import app.taskcalendar.core.RepeatUnit
import kotlinx.coroutines.launch
import java.time.LocalDateTime

/**
 * SEED creates an entry whose notification is due after a delay. DUMP writes history to the log.
 * Used by scripts/check-device.sh, which cannot use instrumentation because it kills the app.
 */
class DebugReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val pending = goAsync()
        val container = context.app
        container.scope.launch {
            try {
                when (intent.action) {
                    "app.taskcalendar.SEED" -> {
                        val at =
                            LocalDateTime
                                .now()
                                .plusSeconds(intent.getIntExtra("delay", 60).toLong())
                                .withNano(0)
                        val title = checkNotNull(intent.getStringExtra("title"))
                        val id =
                            container.repository.create(
                                EntryDraft(
                                    title = title,
                                    type =
                                        EntryType
                                            .valueOf(checkNotNull(intent.getStringExtra("type"))),
                                    date = at.toLocalDate(),
                                    repeat = Repeat(RepeatUnit.WEEK, 1),
                                    alertTime = at.toLocalTime(),
                                ),
                            )
                        Log.i(TAG, "seeded $title $id")
                    }

                    "app.taskcalendar.DUMP" -> {
                        val data = container.repository.snapshot()
                        for (record in data.records) {
                            val title = data.entry(record.entryId)?.title.orEmpty()
                            Log.i(TAG, "record $title ${record.action} ${record.dueDate}")
                        }
                        Log.i(TAG, "dumped ${data.entries.size} entries")
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }

    private companion object {
        const val TAG = "TaskCalendarDebug"
    }
}
