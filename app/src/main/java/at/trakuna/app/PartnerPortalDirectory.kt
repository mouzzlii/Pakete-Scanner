package at.trakuna.app

/**
 * Official Austrian business shipping destinations.
 *
 * Hermes exposes its business portal from the official Geschäftskunden page;
 * that page is used instead of the consumer myHermes login.
 */
object PartnerPortalDirectory {
    private val businessUrls = mapOf(
        "Österreichische Post" to "https://plc.post.at/",
        "Hermes" to "https://www.myhermes.at/geschaeftskunden/uebersicht/",
        "DPD" to "https://business.dpd.at/",
        "GLS" to "https://gls-group.eu/authenticate?allowed_locales=en-AT,de-AT&locale=de-AT",
        "UPS" to "https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship",
        "DHL" to "https://www.dhl.com/at-de/home/login.html",
        "FedEx" to "https://www.fedex.com/de-at/shipping-tools/online-shipping.html"
    )

    fun urlFor(provider: String): String =
        businessUrls[provider] ?: throw IllegalArgumentException("Unbekannter Paketpartner: $provider")
}
