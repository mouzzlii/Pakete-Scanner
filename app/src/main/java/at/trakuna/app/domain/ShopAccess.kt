package at.trakuna.app.domain

/** Roles are assigned by the shop administrator, never selected by an untrusted client. */
enum class ShopRole {
    ADMINISTRATOR,
    EMPLOYEE
}

enum class ShopPermission {
    VIEW_PARCELS,
    SCAN_PARCELS,
    MANAGE_PARCELS,
    SUBMIT_PRINT_JOBS,
    VIEW_SHOP_SETTINGS,
    MANAGE_SHOP_SETTINGS,
    MANAGE_MEMBERS,
    MANAGE_PARTNER_CONNECTIONS,
    MANAGE_PRINTER,
    VIEW_AUDIT_LOG
}

data class ShopMember(
    val userId: String,
    val shopId: String,
    val role: ShopRole,
    val active: Boolean = true
) {
    init {
        require(userId.isNotBlank()) { "User id must not be blank" }
        require(shopId.isNotBlank()) { "Shop id must not be blank" }
    }
}

object ShopAccessPolicy {
    private val employeePermissions = setOf(
        ShopPermission.VIEW_PARCELS,
        ShopPermission.SCAN_PARCELS,
        ShopPermission.MANAGE_PARCELS,
        ShopPermission.SUBMIT_PRINT_JOBS
    )

    private val administratorPermissions = ShopPermission.entries.toSet()

    fun permissionsFor(member: ShopMember): Set<ShopPermission> =
        if (!member.active) emptySet()
        else when (member.role) {
            ShopRole.ADMINISTRATOR -> administratorPermissions
            ShopRole.EMPLOYEE -> employeePermissions
        }

    fun allows(member: ShopMember, permission: ShopPermission): Boolean =
        permission in permissionsFor(member)
}
