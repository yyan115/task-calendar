package app.taskcalendar.core

private const val FIRST_DELAY_MILLIS = 15_000L
private const val LONGEST_DELAY_MILLIS = 120_000L

/** Tries that follow a failed sync. The periodic sync goes on after the last one. */
const val MOST_RETRIES = 5

/** A wait is lengthened by up to this share of it, so that phones do not come back together. */
private const val SPREAD_SHARE = 4
private const val HTTP_REQUEST_TIMEOUT = 408
private const val HTTP_TOO_MANY_REQUESTS = 429
private const val HTTP_SERVER_ERRORS = 500

/** Whether a later try could succeed: there was no answer, or the server could not serve. */
fun isTemporary(status: Int?): Boolean =
    status == null ||
        status == HTTP_REQUEST_TIMEOUT ||
        status == HTTP_TOO_MANY_REQUESTS ||
        status >= HTTP_SERVER_ERRORS

/** A part of [window] that differs between phones and stays the same on one. */
fun spreadMillis(
    seed: Long,
    window: Long,
): Long = Math.floorMod(seed, window)

/**
 * The wait before try number [retry] of a failed sync, counted from 1, or null when none follows.
 * The waits double up to a limit. [status] is the answer of the server, or null without one.
 */
fun retryDelayMillis(
    retry: Int,
    status: Int?,
    seed: Long,
): Long? {
    if (retry > MOST_RETRIES || !isTemporary(status)) return null
    val wait = minOf(LONGEST_DELAY_MILLIS, FIRST_DELAY_MILLIS shl (retry - 1))
    return wait + spreadMillis(seed, wait / SPREAD_SHARE)
}
