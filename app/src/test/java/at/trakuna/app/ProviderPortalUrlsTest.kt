package at.trakuna.app

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderPortalUrlsTest {
    @Test fun everySupportedCarrierHasAnOfficialBusinessPortalEntry() {
        listOf("Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx").forEach {
            val url = ProviderPortalUrls.urlFor(it)
            assertNotNull("$it portal missing", url)
            assertTrue(url!!.startsWith("https://"))
        }
    }

    @Test fun austrianPostIsNotAnEnabledCarrierPortal() {
        assertNull(ProviderPortalUrls.urlFor("Österreichische Post"))
    }

    @Test fun unknownCarrierDoesNotOpenAnArbitraryUrl() {
        assertNull(ProviderPortalUrls.urlFor("Unknown"))
    }
}
