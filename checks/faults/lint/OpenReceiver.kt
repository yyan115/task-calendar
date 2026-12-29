// expect: UnspecifiedRegisterReceiverFlag
package app.taskcalendar.faults

import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter

fun listen(
    context: Context,
    receiver: BroadcastReceiver,
) = context.registerReceiver(receiver, IntentFilter("app.taskcalendar.faults.PING"))
