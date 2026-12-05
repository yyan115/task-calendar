package app.taskcalendar.notify

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import app.taskcalendar.R
import app.taskcalendar.core.Action
import app.taskcalendar.core.Alert
import app.taskcalendar.core.EntryType
import app.taskcalendar.ui.MainActivity
import app.taskcalendar.ui.shortDate
import app.taskcalendar.ui.shortTime
import java.time.LocalDate

object Notifications {
    private const val CHANNEL = "due"

    /** One id with a different tag per notification. */
    private const val ID = 1

    fun createChannel(context: Context) {
        val channel = NotificationChannel(CHANNEL, "Due entries", NotificationManager.IMPORTANCE_DEFAULT)
        manager(context).createNotificationChannel(channel)
    }

    fun enabled(context: Context): Boolean {
        val granted = android.os.Build.VERSION.SDK_INT < 33 ||
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return granted && manager(context).areNotificationsEnabled()
    }

    fun post(context: Context, alert: Alert, today: LocalDate) {
        val task = alert.type == EntryType.TASK
        val text = when {
            alert.date < today -> (if (task) "Overdue since " else "Missed on ") + shortDate(alert.date, today)
            alert.startTime != null -> shortTime(alert.startTime!!)
            else -> if (task) "Due today" else "Today"
        }
        val open = Intent(context, MainActivity::class.java)
            .setData(Uri.parse("taskcalendar://entry/${alert.entryId}"))
            .putExtra(MainActivity.EXTRA_ENTRY, alert.entryId)
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(alert.title)
            .setContentText(text)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setContentIntent(PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
        if (task) {
            builder.addAction(action(context, alert, Action.DONE, "Done"))
            builder.addAction(action(context, alert, Action.SKIPPED, "Skip"))
        }
        manager(context).notify(alert.key, ID, builder.build())
    }

    fun cancel(context: Context, key: String) = manager(context).cancel(key, ID)

    /** Removes notifications for occurrences that were ticked, moved or deleted. */
    fun cancelStale(context: Context, current: Set<String>) {
        manager(context).activeNotifications
            .mapNotNull { it.tag }
            .filter { '|' in it && it !in current }
            .forEach { cancel(context, it) }
    }

    private fun action(context: Context, alert: Alert, action: Action, label: String): Notification.Action {
        val intent = Intent(context, ActionReceiver::class.java)
            // The data makes each pending intent distinct.
            .setData(Uri.parse("taskcalendar://action/${action.name}/${alert.entryId}/${alert.date}"))
            .putExtra(ActionReceiver.EXTRA_ENTRY, alert.entryId)
            .putExtra(ActionReceiver.EXTRA_DATE, alert.date.toString())
            .putExtra(ActionReceiver.EXTRA_ACTION, action.name)
            .putExtra(ActionReceiver.EXTRA_KEY, alert.key)
        val pending = PendingIntent.getBroadcast(
            context, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val icon = Icon.createWithResource(context, R.drawable.ic_notification)
        return Notification.Action.Builder(icon, label, pending).build()
    }

    private fun manager(context: Context) = context.getSystemService(NotificationManager::class.java)
}
