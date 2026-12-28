package app.taskcalendar.ui.permissions

import android.app.AlarmManager
import android.content.Context
import android.os.Build
import android.os.PowerManager
import app.taskcalendar.notify.Notifications

/** What the app needs from the person who uses it, and whether it has it. */
object Permissions {
    fun notifications(context: Context) = Notifications.enabled(context)

    /** With battery use unrestricted, reminders arrive on time when the phone has been idle. */
    fun battery(context: Context) =
        context
            .getSystemService(PowerManager::class.java)
            .isIgnoringBatteryOptimizations(context.packageName)

    /** Android 12 lets a person take back the permission to set alarms at exact times. */
    fun alarmsApply() = Build.VERSION.SDK_INT in Build.VERSION_CODES.S..Build.VERSION_CODES.S_V2

    fun alarms(context: Context) =
        !alarmsApply() ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    fun all(context: Context) = notifications(context) && battery(context) && alarms(context)
}
