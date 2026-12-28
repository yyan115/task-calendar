package app.taskcalendar.core

import java.net.InetAddress

private const val IPV4_BYTES = 4
private const val BYTE_MASK = 0xFF

// 100.64.0.0/10, the shared range that private VPNs such as Tailscale use.
private const val SHARED_FIRST_OCTET = 100
private val SHARED_SECOND_OCTETS = 64..127

// fc00::/7, the unique local addresses of IPv6.
private const val UNIQUE_LOCAL_PREFIX = 0xFC
private const val UNIQUE_LOCAL_MASK = 0xFE

/** Whether plain HTTP may reach [address]: this machine, the local network or a private VPN. */
fun isLocalAddress(address: InetAddress): Boolean {
    val bytes = address.address.map { it.toInt() and BYTE_MASK }
    val shared =
        bytes.size == IPV4_BYTES &&
            bytes[0] == SHARED_FIRST_OCTET &&
            bytes[1] in SHARED_SECOND_OCTETS
    val uniqueLocal =
        bytes.size != IPV4_BYTES && bytes[0] and UNIQUE_LOCAL_MASK == UNIQUE_LOCAL_PREFIX
    return address.isLoopbackAddress ||
        address.isSiteLocalAddress ||
        address.isLinkLocalAddress ||
        shared ||
        uniqueLocal
}
