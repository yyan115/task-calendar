package app.taskcalendar.server

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TransportTest {
    @Test
    fun `plain HTTP is accepted from the local network only`() {
        assertTrue(isTransportAllowed("http", null, "192.168.1.20"))
        assertFalse(isTransportAllowed("http", null, "203.0.113.7"))
        assertFalse(isTransportAllowed("http", "http", "203.0.113.7"))
    }

    @Test
    fun `HTTPS is accepted from anywhere`() {
        assertTrue(isTransportAllowed("https", null, "203.0.113.7"))
        assertTrue(isTransportAllowed("http", "https", "203.0.113.7"))
    }
}
