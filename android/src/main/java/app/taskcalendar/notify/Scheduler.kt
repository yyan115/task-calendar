package app.taskcalendar.notify

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.updateAll
import app.taskcalendar.core.planNotifications
import app.taskcalendar.data.AppDatabase
import app.taskcalendar.data.Repository
import app.taskcalendar.data.Settings
import app.taskcalendar.data.ShownRow
import app.taskcalendar.widget.DueWidget
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * Shows what is due and sets one alarm for the next moment something changes. Everything is
 * recalculated each time, so it is safe to run after any change, restart or clock change.
 */
class Scheduler(
    private val context: Context,
    private val database: AppDatabase,
    private val repository: Repository,
    private val settings: Settings,
    private val today: MutableStateFlow<LocalDate>,
) {
    private val mutex = Mutex()

    suspend fun refresh() {
        mutex.withLock {
            val shown = database.shownDao()
            val data = repository.snapshot()
            val zone = ZoneId.systemDefault()
            val now = LocalDateTime.now()
            val setUpAt = LocalDateTime.ofInstant(Instant.ofEpochMilli(settings.setUpAt), zone)
            val plan =
                planNotifications(
                    data.entries,
                    data.records,
                    shown.keys().toSet(),
                    now,
                    setUpAt,
                    zone,
                    settings.expectedAlerts,
                )

            Notifications.cancelStale(context, plan.current)
            // Not marked as shown while notifications are blocked, so they appear once allowed.
            if (Notifications.enabled(context)) {
                plan.post.forEach { Notifications.post(context, it, now.toLocalDate()) }
                shown.add(plan.post.map { ShownRow(it.key) })
                settings.expectedAlerts = plan.ahead
            } else {
                settings.expectedAlerts = plan.ahead + plan.post.map { it.key }
            }

            // Midnight at the latest, so the widget and overdue state follow the date.
            val midnight = now.toLocalDate().plusDays(1).atStartOfDay()
            setAlarm(
                listOfNotNull(plan.next, midnight)
                    .min()
                    .atZone(zone)
                    .toInstant()
                    .toEpochMilli(),
            )
            today.value = now.toLocalDate()
        }
        DueWidget().updateAll(context)
    }

    private fun setAlarm(time: Long) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val intent =
            PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, AlarmReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
        if (alarms.canScheduleExactAlarms()) {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
        } else {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, time, intent)
        }
    }
}
