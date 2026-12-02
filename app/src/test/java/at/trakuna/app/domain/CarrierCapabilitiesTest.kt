package at.trakuna.app.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierCapabilitiesTest {
    @Test fun unverifiedIntegrationCannotAdvertiseOperations() {
        assertFalse(CarrierCapabilities(
            "gls", IntegrationState.ACCESS_UNVERIFIED, emptySet()
        ).supports(CarrierOperation.CREATE_SHIPMENT))
    }

    @Test fun testAccessOnlyEnablesDeclaredOperations() {
        val capabilities = CarrierCapabilities(
            "dpd", IntegrationState.TEST_ACCESS, setOf(CarrierOperation.FETCH_LABEL)
        )
        assertTrue(capabilities.supports(CarrierOperation.FETCH_LABEL))
        assertFalse(capabilities.supports(CarrierOperation.CREATE_SHIPMENT))
    }

    @Test(expected = IllegalArgumentException::class)
    fun unverifiedIntegrationCannotDeclareOperations() {
        CarrierCapabilities("hermes", IntegrationState.ACCESS_UNVERIFIED, setOf(CarrierOperation.CREATE_SHIPMENT))
    }
}
