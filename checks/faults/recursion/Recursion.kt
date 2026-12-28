// expect: recursion:
package app.taskcalendar.faults

fun countDown(value: Int): Int = if (value == 0) 0 else countDown(value - 1)
