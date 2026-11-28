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
     * Official tracking handoff when the carrier's own page exposes a
     * submission form. Hermes Austria's business landing page includes this
     * exact GET form action and the tx_webservices_tracking[id] field.
     * Other carriers remain on their B2B entry point until a supported
     * tracking-number handoff is documented.
     */
    fun trackingUrl(id: String, trackingNumber: String): String? {
        if (id != "hermes") return null
        require(trackingNumber.isNotBlank() && trackingNumber.all { it.isLetterOrDigit() })
        val encoded = java.net.URLEncoder.encode(trackingNumber, Charsets.UTF_8.name())
        return "https://www.myhermes.at/sendungsverfolgung/?" +
            "tx_webservices_tracking%5Baction%5D=getTracking&" +
            "tx_webservices_tracking%5Bcontroller%5D=Tracking&" +
            "tx_webservices_tracking%5Bid%5D=$encoded&" +
            "cHash=5fbcdfc7851267c7463f6a43a7b14e00#trackingdetailsansicht"
    }
}

/** Compatibility view used by the current portal-selection UI. */
internal data class CarrierPortal(val name: String, val url: String)

internal object CarrierPortals {
    val all: List<CarrierPortal>
        get() = CarrierRegistry.all.map { CarrierPortal(it.displayName, it.portalUrl) }
}
