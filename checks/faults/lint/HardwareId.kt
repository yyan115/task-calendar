// expect: HardwareIds
package app.taskcalendar.faults

import android.content.Context
import android.provider.Settings

fun deviceId(context: Context): String? =
    Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
