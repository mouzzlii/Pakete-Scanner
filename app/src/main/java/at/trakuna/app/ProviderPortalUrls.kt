package at.trakuna.app

/** Direct entry points for the supported Austrian partner portals. */
object ProviderPortalUrls {
    private val portals = mapOf(
        "Hermes" to "https://www.myhermes.at/geschaeftskunden/uebersicht/",
        "DPD" to "https://business.dpd.at/",
        "GLS" to "https://gls-group.eu/AT/de/home",
        "UPS" to "https://www.ups.com/at/de/business-solutions/business-shipping-tools",
        "DHL" to "https://www.dhl.com/at-de/home/login.html",
        "FedEx" to "https://www.fedex.com/de-at/shipping-tools/online-shipping.html"
    )

    fun urlFor(carrier: String): String? = portals[carrier]
}
