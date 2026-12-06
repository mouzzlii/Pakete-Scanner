package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TcpEndpointValidatorTest {
    @Test fun acceptsHostnameAndStandardIppPort() {
        assertEquals(TcpEndpointValidation.Valid(TcpEndpoint("printer.local", 631)),
            TcpEndpointValidator.parse(" printer.local ", "631"))
    }
    @Test fun acceptsIpv4AndBoundaryPorts() {
        assertEquals(TcpEndpointValidation.Valid(TcpEndpoint("192.168.1.50", 1)),
            TcpEndpointValidator.parse("192.168.1.50", "1"))
        assertEquals(TcpEndpointValidation.Valid(TcpEndpoint("printer.local", 65535)),
            TcpEndpointValidator.parse("printer.local", "65535"))
    }
    @Test fun acceptsBracketedIpv6() {
        assertEquals(TcpEndpointValidation.Valid(TcpEndpoint("2001:db8::1", 631)),
            TcpEndpointValidator.parse("[2001:db8::1]", "631"))
    }
    @Test fun rejectsUrlsPathsAndMalformedHosts() {
        listOf("", "[2001:db8::1", "printer.local/path", "https://printer.local", "printer.local?x=1")
            .forEach { assertTrue(TcpEndpointValidator.parse(it, "631") is TcpEndpointValidation.Invalid) }
    }
    @Test fun rejectsInvalidPorts() {
        listOf("", "abc", "0", "65536", "-1")
            .forEach { assertTrue(TcpEndpointValidator.parse("printer.local", it) is TcpEndpointValidation.Invalid) }
    }
}
