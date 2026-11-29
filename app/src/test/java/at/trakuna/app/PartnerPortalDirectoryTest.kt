package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PartnerPortalDirectoryTest {
    @Test fun everyProviderOpensItsAustrianBusinessDestination() {
        assertEquals("https://plc.post.at/", PartnerPortalDirectory.urlFor("Österreichische Post"))
        assertTrue(PartnerPortalDirectory.urlFor("Hermes").contains("/geschaeftskunden/"))
        assertEquals("https://business.dpd.at/", PartnerPortalDirectory.urlFor("DPD"))
        assertTrue(PartnerPortalDirectory.urlFor("GLS").contains("gls-group.eu/authenticate"))
        assertTrue(PartnerPortalDirectory.urlFor("UPS").contains("/business-solutions/"))
        assertEquals("https://www.dhl.com/at-de/home/login.html", PartnerPortalDirectory.urlFor("DHL"))
        assertTrue(PartnerPortalDirectory.urlFor("FedEx").contains("/shipping-tools/online-shipping.html"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownProviderCannotOpenAnUnverifiedDestination() {
        PartnerPortalDirectory.urlFor("Unknown")
    }
}
