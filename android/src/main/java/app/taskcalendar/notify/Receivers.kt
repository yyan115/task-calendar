package app.taskcalendar.notify

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import app.taskcalendar.AppContainer
import app.taskcalendar.app
import app.taskcalendar.core.Action
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Runs [block] after onReceive returns, keeping the process alive until it finishes. */
internal fun BroadcastReceiver.runInBackground(
    context: Context,
    block: suspend AppContainer.() -> Unit,
) {
    val pending = goAsync()
    val container = context.app
    container.scope.launch {
        try {
            container.block()
        } finally {
            pending.finish()
        }
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) = runInBackground(context) { scheduler.refresh() }
}

/** Restores the alarm after a restart, an update or a clock change, and shows what was missed. */
class SystemEventReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        if (intent.action in EVENTS) runInBackground(context) { scheduler.refresh() }
    }

    private companion object {
        /** The events in the manifest, all of which only the system can send. */
        val EVENTS =
            setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_MY_PACKAGE_REPLACED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED,
                AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED,
            )
    }
}

/** The Done and Skip buttons. The app is not opened. */
class ActionReceiver : BroadcastReceiver() {
    override fun onReceive(
        context: Context,
        intent: Intent,
    ) {
        val entryId = intent.getStringExtra(EXTRA_ENTRY) ?: return
        val date = intent.getStringExtra(EXTRA_DATE)?.let(LocalDate::parse) ?: return
        val action = intent.getStringExtra(EXTRA_ACTION)?.let(Action::valueOf) ?: return
        val key = intent.getStringExtra(EXTRA_KEY) ?: return
        runInBackground(context) {
            // An occurrence handled elsewhere is no longer due, and its notification goes too.
            val _ = repository.record(entryId, date, action, LocalDate.now(), "")
            Notifications.cancel(context.applicationContext, key)
        }
    }

    companion object {
        const val EXTRA_ENTRY = "entry"
        const val EXTRA_DATE = "date"
        const val EXTRA_ACTION = "action"
        const val EXTRA_KEY = "key"
    }
}
