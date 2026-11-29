package at.trakuna.app.domain

/** Stable provider identifiers; labels and connection details belong to the integration layer. */
enum class CarrierId {
    AUSTRIAN_POST,
    DPD,
    GLS,
    HERMES,
    UPS,
    DHL,
    FEDEX,
    OTHER
}

enum class PartnerConnectionState {
    NOT_CONFIGURED,
    AWAITING_PARTNER_APPROVAL,
    CREDENTIALS_REQUIRED,
    TEST_CONNECTED,
    PRODUCTION_CONNECTED,
    TEMPORARILY_UNAVAILABLE,
    REVOKED
}

data class PartnerConnection(
    val carrierId: CarrierId,
    val state: PartnerConnectionState,
    val enabledOperations: Set<String> = emptySet(),
    val lastVerifiedAtEpochMillis: Long? = null
) {
    init {
        require(enabledOperations.none { it.isBlank() }) { "Operation identifiers must not be blank" }
        require(lastVerifiedAtEpochMillis == null || lastVerifiedAtEpochMillis >= 0L)
    }

    val isUsable: Boolean
        get() = state == PartnerConnectionState.TEST_CONNECTED ||
            state == PartnerConnectionState.PRODUCTION_CONNECTED
}

/** A shop is the shared workspace to which all employee devices belong. */
data class ShopWorkspace(
    val id: String,
    val displayName: String,
    val partnerConnections: List<PartnerConnection> = emptyList(),
    val printerId: String? = null
) {
    init {
        require(id.isNotBlank()) { "Shop id must not be blank" }
        require(displayName.isNotBlank()) { "Shop name must not be blank" }
        require(partnerConnections.map { it.carrierId }.distinct().size == partnerConnections.size) {
            "A carrier may only have one connection record per shop"
        }
        require(printerId == null || printerId.isNotBlank())
    }

    fun connectionFor(carrierId: CarrierId): PartnerConnection? =
        partnerConnections.firstOrNull { it.carrierId == carrierId }
}
