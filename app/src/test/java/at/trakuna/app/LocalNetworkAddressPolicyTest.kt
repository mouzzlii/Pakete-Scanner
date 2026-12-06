package at.trakuna.app

import java.net.InetAddress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalNetworkAddressPolicyTest {
    @Test fun allowsPrivateAndLinkLocalLanTargets() {
        listOf("192.168.1.20", "10.0.0.8", "172.20.1.4", "169.254.1.2", "fc00::1", "fe80::1")
            .forEach { assertTrue("$it should be local", LocalNetworkAddressPolicy.isAllowed(InetAddress.getByName(it))) }
    }
    @Test fun rejectsLoopbackPublicAnyAndMulticastTargets() {
        listOf("127.0.0.1", "0.0.0.0", "224.0.0.1", "8.8.8.8", "::1", "ff02::1", "2001:4860:4860::8888")
            .forEach { assertFalse("$it must not be a printer target", LocalNetworkAddressPolicy.isAllowed(InetAddress.getByName(it))) }
    }
}
