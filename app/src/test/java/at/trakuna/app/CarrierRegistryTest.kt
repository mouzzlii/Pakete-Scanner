package at.trakuna.app

import org.junit.Assert.*
import org.junit.Test

class CarrierRegistryTest {
    @Test fun providerIdsAreUniqueAndStable() {
        val ids = CarrierRegistry.all.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.containsAll(listOf("dpd", "gls", "hermes", "ups", "dhl", "at-post")))
    }

    @Test fun everyProviderHasHttpsBusinessEntryPoints() {
        assertTrue(CarrierRegistry.all.all { it.portalUrl.startsWith("https://") })
        assertTrue(CarrierRegistry.all.all { it.businessTrackingUrl.startsWith("https://") })
    }

    @Test fun providersCanBeLookedUpWithoutDisplayNameCoupling() {
        assertEquals("DPD Business", CarrierRegistry.byId("dpd")?.displayName)
        assertNull(CarrierRegistry.byId("not-installed"))
    }

    @Test fun legacyPortalUiUsesTheAdapterRegistry() {
        assertEquals(CarrierRegistry.all.map { it.displayName }, CarrierPortals.all.map { it.name })
    }

    @Test fun allTrackingDestinationsAreBusinessFacing() {
        assertTrue(CarrierRegistry.businessTrackingUrl("dpd")!!.contains("paketverfolgung-businesskunden"))
        assertTrue(CarrierRegistry.businessTrackingUrl("gls")!!.contains("gls-group.eu/authenticate"))
        assertTrue(CarrierRegistry.businessTrackingUrl("hermes")!!.contains("/geschaeftskunden/"))
        assertTrue(CarrierRegistry.businessTrackingUrl("ups")!!.contains("inbound-outbound-shipments"))
        assertTrue(CarrierRegistry.businessTrackingUrl("dhl")!!.contains("mydhl.express.dhl"))
        assertTrue(CarrierRegistry.businessTrackingUrl("at-post")!!.contains("sendungsverfolgung-geschaeftlich"))
    }

    @Test fun hermesUsesTheOfficialTrackingFormAndPrefillsTheNumber() {
        val number = "1040000000000000000000"
        val url = CarrierRegistry.trackingUrl("hermes", number)!!
        assertTrue(url.startsWith("https://www.myhermes.at/sendungsverfolgung/?"))
        assertTrue(url.contains("tx_webservices_tracking%5Bid%5D=$number"))
        assertTrue(url.contains("tx_webservices_tracking%5Baction%5D=getTracking"))
        assertNull(CarrierRegistry.trackingUrl("gls", "P3L11002"))
    }

    @Test fun glsEntryUsesTheCanonicalYourGlsLoginHost() {
        assertTrue(CarrierRegistry.byId("gls")!!.portalUrl.startsWith("https://gls-group.eu/"))
        assertFalse(CarrierRegistry.byId("gls")!!.portalUrl.contains("assistantapi"))
    }
}
