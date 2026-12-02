package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PartnerPortalDirectoryTest {
    @Test fun everyProviderOpensItsAustrianBusinessDestination() {
        assertEquals("https://plc.post.at/", PartnerPortalDirectory.urlFor("Österreichische Post"))
        assertTrue(PartnerPortalDirectory.urlFor("Hermes").contains("/geschaeftskunden/"))
        assertEquals("https://business.dpd.at/", PartnerPortalDirectory.urlFor("DPD"))
        assertEquals("https://gls-group.eu/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT", PartnerPortalDirectory.urlFor("GLS"))
        assertTrue(PartnerPortalDirectory.urlFor("UPS").contains("/business-solutions/"))
        assertEquals("https://www.dhl.com/at-de/home/login.html", PartnerPortalDirectory.urlFor("DHL"))
        assertTrue(PartnerPortalDirectory.urlFor("FedEx").contains("/shipping-tools/online-shipping.html"))
    }

    @Test fun onlyVerifiedDpdPartnerAppHasALaunchTarget() {
        assertEquals("at.itpro.doorman", PartnerPortalDirectory.partnerAppPackageFor("DPD"))
        assertEquals(null, PartnerPortalDirectory.partnerAppPackageFor("GLS"))
        assertEquals(null, PartnerPortalDirectory.partnerAppPackageFor("Hermes"))
        assertEquals(null, PartnerPortalDirectory.partnerAppPackageFor("Österreichische Post"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unknownProviderCannotOpenAnUnverifiedDestination() {
        PartnerPortalDirectory.urlFor("Unknown")
    }
}
