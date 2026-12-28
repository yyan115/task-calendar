package app.taskcalendar.server

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

private const val OUTSIDE = "203.0.113.7"
private const val PROXY = "192.168.1.2"

class TransportTest {
    @Test
    fun `plain HTTP is allowed from the local network only`() {
        assertTrue(Peer("192.168.1.20", "http").isAllowed)
        assertTrue(Peer("127.0.0.1", "http").isAllowed)
        assertFalse(Peer(OUTSIDE, "http").isAllowed)
    }

    @Test
    fun `HTTPS is accepted from anywhere`() {
        assertTrue(Peer(OUTSIDE, "https").isAllowed)
        assertTrue(Peer(PROXY, "http", forwardedFor = OUTSIDE, forwardedProto = "https").isSecure)
    }

    @Test
    fun `forwarded headers from outside are ignored`() {
        val peer = Peer(OUTSIDE, "http", forwardedFor = "127.0.0.1", forwardedProto = "https")
        assertFalse(peer.isAllowed)
        assertFalse(peer.isSecure)
        assertEquals(OUTSIDE, peer.client)
    }

    @Test
    fun `the client behind the local proxy is the one it reports`() {
        val peer = Peer(PROXY, "http", forwardedFor = "198.51.100.1, $OUTSIDE")
        assertEquals(OUTSIDE, peer.client)
    }
}
