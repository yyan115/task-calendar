// expect: PrivateApi
package app.taskcalendar.faults

fun hiddenProperties(): Class<*> = Class.forName("android.os.SystemProperties")
