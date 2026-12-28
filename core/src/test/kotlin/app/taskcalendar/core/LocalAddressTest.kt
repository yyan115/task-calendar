package app.taskcalendar.core

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.InetAddress

class LocalAddressTest {
    private fun local(text: String) = isLocalAddress(InetAddress.getByName(text))

    @Test
    fun `addresses inside and next to each local range`() {
        val expected =
            mapOf(
                "127.0.0.1" to true,
                "9.255.255.255" to false,
                "10.0.0.0" to true,
                "10.255.255.255" to true,
                "11.0.0.0" to false,
                "100.63.255.255" to false,
                "100.64.0.0" to true,
                "100.127.255.255" to true,
                "100.128.0.0" to false,
                "169.254.0.1" to true,
                "172.15.255.255" to false,
                "172.16.0.0" to true,
                "172.31.255.255" to true,
                "172.32.0.0" to false,
                "192.167.255.255" to false,
                "192.168.0.0" to true,
                "192.169.0.0" to false,
                "8.8.8.8" to false,
                "::1" to true,
                "fe80::1" to true,
                "fc00::1" to true,
                "fdff::1" to true,
                "fe00::1" to false,
                "2001:db8::1" to false,
            )
        assertEquals(expected, expected.mapValues { (text, _) -> local(text) })
    }
}
