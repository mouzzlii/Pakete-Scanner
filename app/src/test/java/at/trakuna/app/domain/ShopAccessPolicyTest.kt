package at.trakuna.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShopAccessPolicyTest {
    private fun member(role: ShopRole, active: Boolean = true) =
        ShopMember(userId = "user-1", shopId = "shop-1", role = role, active = active)

    @Test fun employeeCanManageParcelsAndSubmitPrintJobs() {
        val permissions = ShopAccessPolicy.permissionsFor(member(ShopRole.EMPLOYEE))
        assertTrue(ShopPermission.VIEW_PARCELS in permissions)
        assertTrue(ShopPermission.SCAN_PARCELS in permissions)
        assertTrue(ShopPermission.MANAGE_PARCELS in permissions)
        assertTrue(ShopPermission.SUBMIT_PRINT_JOBS in permissions)
    }

    @Test fun employeeCannotManageShopOrMembers() {
        val employee = member(ShopRole.EMPLOYEE)
        assertFalse(ShopAccessPolicy.allows(employee, ShopPermission.MANAGE_SHOP_SETTINGS))
        assertFalse(ShopAccessPolicy.allows(employee, ShopPermission.MANAGE_MEMBERS))
        assertFalse(ShopAccessPolicy.allows(employee, ShopPermission.MANAGE_PARTNER_CONNECTIONS))
    }

    @Test fun administratorHasAllPermissions() {
        assertEquals(ShopPermission.entries.toSet(),
            ShopAccessPolicy.permissionsFor(member(ShopRole.ADMINISTRATOR)))
    }

    @Test fun inactiveMemberHasNoPermissions() {
        assertTrue(ShopAccessPolicy.permissionsFor(member(ShopRole.ADMINISTRATOR, active = false)).isEmpty())
    }
}
