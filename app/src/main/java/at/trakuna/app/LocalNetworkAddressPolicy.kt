package at.trakuna.app

import java.net.Inet6Address
import java.net.InetAddress

/** Restricts printer probes to private/link-local LAN addresses, never loopback or multicast. */
internal object LocalNetworkAddressPolicy {
    fun isAllowed(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isMulticastAddress) return false
        if (address.isLinkLocalAddress || address.isSiteLocalAddress) return true
        val bytes = address.address
        return address is Inet6Address && bytes.isNotEmpty() &&
            (bytes[0].toInt() and 0xFE) == 0xFC // IPv6 ULA fc00::/7
    }
}
