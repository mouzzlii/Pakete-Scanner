package at.trakuna.app

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProviderPortalUrlsTest {
    @Test fun everySupportedCarrierHasAnOfficialBusinessPortalEntry() {
        listOf("Österreichische Post", "Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx").forEach {
            val url = ProviderPortalUrls.urlFor(it)
            assertNotNull("$it portal missing", url)
            assertTrue(url!!.startsWith("https://"))
        }
    }

    @Test fun unknownCarrierDoesNotOpenAnArbitraryUrl() {
        assertTrue(ProviderPortalUrls.urlFor("Unknown") == null)
    }
}
