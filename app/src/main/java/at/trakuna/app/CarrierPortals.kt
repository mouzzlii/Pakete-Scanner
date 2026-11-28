package at.trakuna.app

/**
 * Carrier-specific business entry points.
 *
 * Business portals often require an authenticated account and do not expose
 * a supported tracking-number URL parameter. TRAKUNA therefore opens the
 * official B2B destination and copies the scanned number for manual pasting.
 */
internal interface CarrierAdapter {
    val id: String
    val displayName: String
    val portalUrl: String
    val businessTrackingUrl: String
}

private data class PortalCarrierAdapter(
    override val id: String,
    override val displayName: String,
    override val portalUrl: String,
    override val businessTrackingUrl: String
) : CarrierAdapter

internal object CarrierRegistry {
    val all: List<CarrierAdapter> = listOf(
        PortalCarrierAdapter(
            "dpd",
            "DPD Business",
            "https://business.dpd.at/",
            "https://www.dpd.com/at/de/versenden/standard-paketservices/paketverfolgung-businesskunden/"
        ),
        PortalCarrierAdapter(
            "gls",
            "GLS / YourGLS",
            "https://gls-group.eu/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT",
            "https://gls-group.eu/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT"
        ),
        PortalCarrierAdapter(
            "hermes",
            "Hermes Geschäftskundenbereich",
            "https://www.myhermes.at/geschaeftskunden/uebersicht/",
            "https://www.myhermes.at/geschaeftskunden/uebersicht/"
        ),
        PortalCarrierAdapter(
            "ups",
            "UPS Business / My Choice for Business",
            "https://www.ups.com/at/de/business-solutions/inbound-outbound-shipments",
            "https://www.ups.com/at/de/business-solutions/inbound-outbound-shipments"
        ),
        PortalCarrierAdapter(
            "dhl",
            "DHL Geschäftskunden / MyDHL+",
            "https://www.dhl.com/at-de/home/login.html",
            "https://mydhl.express.dhl/at/de/home.html?cid=xbu_1.0_portal_login_exp"
        ),
        PortalCarrierAdapter(
            "at-post",
            "Österreichische Post Geschäftskunden",
            "https://ella.post.at/",
            "https://www.post.at/g/c/sendungsverfolgung-geschaeftlich"
        )
    )

    fun byId(id: String): CarrierAdapter? = all.firstOrNull { it.id == id }
    fun byDisplayName(name: String): CarrierAdapter? = all.firstOrNull { it.displayName == name }
    fun businessTrackingUrl(id: String): String? = byId(id)?.businessTrackingUrl

    /**
     * No direct tracking handoff is currently verified for the supported
     * business portals. In particular, Hermes' public tracking result URL is
     * a consumer-facing page, not the Hermes Geschäftskundenportal.
     *
     * Return null until an official B2B form/action is verified. The caller
     * then copies the number locally and opens the provider's B2B destination.
     */
    @Suppress("UNUSED_PARAMETER")
    fun trackingUrl(id: String, trackingNumber: String): String? = null
}

/** Compatibility view used by the current portal-selection UI. */
internal data class CarrierPortal(val name: String, val url: String)

internal object CarrierPortals {
    val all: List<CarrierPortal>
        get() = CarrierRegistry.all.map { CarrierPortal(it.displayName, it.portalUrl) }
}
