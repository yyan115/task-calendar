package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.test.assertTrue

private const val QUARTER_HOUR_MILLIS = 900_000L

/** When a sync that failed is tried again. */
class SyncRetryTest {
    @Test
    fun `the waits double up to two minutes`() {
        val waits = (1..MOST_RETRIES).map { retryDelayMillis(it, null, 0) }
        val doubled = listOf(15_000L, 30_000L, 60_000L, 120_000L, 120_000L)
        assertEquals(doubled, waits)
    }

    @Test
    fun `retries stop after the limit`() {
        assertNotNull(retryDelayMillis(MOST_RETRIES, null, 0))
        assertNull(retryDelayMillis(MOST_RETRIES + 1, null, 0))
    }

    @Test
    fun `refused requests are not retried`() {
        val refused = listOf(400, 401, 403, 404, 405, 413)
        assertEquals(emptyList<Int>(), refused.filter { retryDelayMillis(1, it, 0) != null })
        val passing = listOf(408, 429, 500, 502, 503)
        assertEquals(emptyList<Int>(), passing.filter { retryDelayMillis(1, it, 0) == null })
    }

    @Test
    fun `periodic work is spread by the seed of the phone`() {
        val seeds = listOf(Long.MIN_VALUE, -1L, 7_919L, Long.MAX_VALUE)
        val offsets = seeds.map { spreadMillis(it, QUARTER_HOUR_MILLIS) }
        assertTrue(offsets.all { it in 0 until QUARTER_HOUR_MILLIS })
        assertEquals(offsets, seeds.map { spreadMillis(it, QUARTER_HOUR_MILLIS) })
        assertNotEquals(offsets.first(), offsets.last())
        assertNotEquals(retryDelayMillis(1, null, 1), retryDelayMillis(1, null, 2))
    }
}
