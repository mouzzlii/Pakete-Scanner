package at.trakuna.app.domain

enum class CarrierOperation {
    RESOLVE_SHIPMENT_QR, CREATE_SHIPMENT, FETCH_LABEL, TRACK_SHIPMENT,
    ACCEPT_PARCEL, AUTHORIZE_PICKUP, CONFIRM_PICKUP, REGISTER_SHOP_DELIVERY,
    CREATE_COLLECTION_MANIFEST, CONFIRM_CARRIER_COLLECTION
}

enum class IntegrationState {
    NOT_AVAILABLE, ACCESS_UNVERIFIED, TEST_ACCESS, PRODUCTION_ENABLED
}

/** Capabilities must be based on verified account/API access, never inferred from a carrier name. */
data class CarrierCapabilities(
    val carrierId: String,
    val integrationState: IntegrationState,
    val operations: Set<CarrierOperation>
) {
    init {
        require(carrierId.isNotBlank()) { "Carrier id must not be blank" }
        require(
            integrationState == IntegrationState.TEST_ACCESS ||
                integrationState == IntegrationState.PRODUCTION_ENABLED ||
                operations.isEmpty()
        ) { "Unverified integrations cannot advertise enabled operations" }
    }

    fun supports(operation: CarrierOperation): Boolean =
        operation in operations &&
            (integrationState == IntegrationState.TEST_ACCESS ||
                integrationState == IntegrationState.PRODUCTION_ENABLED)
}
