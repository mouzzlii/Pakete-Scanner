package at.trakuna.app.domain

import org.junit.Assert.*
import org.junit.Test

class ShopWorkspaceTest {
    @Test fun shopKeepsOneConnectionPerCarrierAndFindsIt() {
        val gls = PartnerConnection(CarrierId.GLS, PartnerConnectionState.TEST_CONNECTED, setOf("label"))
        val shop = ShopWorkspace("shop-1", "Pilotshop", listOf(gls), printerId = "printer-1")
        assertSame(gls, shop.connectionFor(CarrierId.GLS))
        assertNull(shop.connectionFor(CarrierId.HERMES))
        assertTrue(gls.isUsable)
    }

    @Test fun pendingApprovalIsNotReportedAsConnected() {
        val connection = PartnerConnection(CarrierId.HERMES, PartnerConnectionState.AWAITING_PARTNER_APPROVAL)
        assertFalse(connection.isUsable)
    }

    @Test fun duplicateCarrierConnectionsAreRejected() {
        assertThrows(IllegalArgumentException::class.java) {
            ShopWorkspace(
                "shop-1",
                "Pilotshop",
                listOf(
                    PartnerConnection(CarrierId.DPD, PartnerConnectionState.NOT_CONFIGURED),
                    PartnerConnection(CarrierId.DPD, PartnerConnectionState.TEST_CONNECTED)
                )
            )
        }
    }
}
