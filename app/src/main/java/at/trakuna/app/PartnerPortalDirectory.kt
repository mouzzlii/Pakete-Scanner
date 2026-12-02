package at.trakuna.app

/**
 * Official Austrian business destinations and verified partner-app launch targets.
 * Consumer apps are never treated as substitutes for partner software.
 */
object PartnerPortalDirectory {
    private val businessUrls = mapOf(
        "Österreichische Post" to "https://plc.post.at/",
        "Hermes" to "https://www.myhermes.at/geschaeftskunden/uebersicht/",
        "DPD" to "https://business.dpd.at/",
        "GLS" to "https://gls-group.eu/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT", // Official YourGLS login linked by GLS Austria.
        "UPS" to "https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship",
        "DHL" to "https://www.dhl.com/at-de/home/login.html",
        "FedEx" to "https://www.fedex.com/de-at/shipping-tools/online-shipping.html"
    )

    // Verified from DPD Austria official Doorman Play listing.
    private val partnerAppPackages = mapOf("DPD" to "at.itpro.doorman")

    fun urlFor(provider: String): String =
        businessUrls[provider] ?: throw IllegalArgumentException("Unbekannter Paketpartner: $provider")

    fun partnerAppPackageFor(provider: String): String? = partnerAppPackages[provider]
}