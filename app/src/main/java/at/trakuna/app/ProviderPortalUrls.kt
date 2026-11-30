package at.trakuna.app

object ProviderPortalUrls {
    private val portals = mapOf(
        "Österreichische Post" to "https://plc.post.at/",
        "Hermes" to "https://www.myhermes.at/geschaeftskunden/uebersicht/",
        "DPD" to "https://business.dpd.at/",
        "GLS" to "https://gls-group.eu/AT/de/home",
        "UPS" to "https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship",
        "DHL" to "https://www.dhl.com/at-de/home/anmelden.html",
        "FedEx" to "https://www.fedex.com/de-at/shipping-tools/online-shipping.html"
    )

    fun urlFor(carrier: String): String? = portals[carrier]
}
