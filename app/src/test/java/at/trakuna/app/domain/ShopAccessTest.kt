package at.trakuna.app.domain

import org.junit.Assert.*
import org.junit.Test

class ShopAccessTest {
    @Test fun employeeCanManageParcelsAndPrintButCannotChangeSettings() {
        val employee = ShopMember("user-1", "shop-1", ShopRole.EMPLOYEE)
        assertTrue(ShopAccessPolicy.allows(employee, ShopPermission.SCAN_PARCELS))
        assertTrue(ShopAccessPolicy.allows(employee, ShopPermission.MANAGE_PARCELS))
        assertTrue(ShopAccessPolicy.allows(employee, ShopPermission.SUBMIT_PRINT_JOBS))
        assertFalse(ShopAccessPolicy.allows(employee, ShopPermission.MANAGE_SHOP_SETTINGS))
        assertFalse(ShopAccessPolicy.allows(employee, ShopPermission.MANAGE_MEMBERS))
        assertFalse(ShopAccessPolicy.allows(employee, ShopPermission.MANAGE_PARTNER_CONNECTIONS))
        assertFalse(ShopAccessPolicy.allows(employee, ShopPermission.MANAGE_PRINTER))
    }

    @Test fun administratorHasAllPermissions() {
        val admin = ShopMember("admin-1", "shop-1", ShopRole.ADMINISTRATOR)
        assertEquals(ShopPermission.entries.toSet(), ShopAccessPolicy.permissionsFor(admin))
    }

    @Test fun deactivatedMemberHasNoPermissionsEvenIfAdministrator() {
        val formerAdmin = ShopMember("admin-1", "shop-1", ShopRole.ADMINISTRATOR, active = false)
        assertTrue(ShopAccessPolicy.permissionsFor(formerAdmin).isEmpty())
    }

    @Test fun memberCannotHaveBlankIdentity() {
        assertThrows(IllegalArgumentException::class.java) {
            ShopMember("", "shop-1", ShopRole.EMPLOYEE)
        }
    }
}
