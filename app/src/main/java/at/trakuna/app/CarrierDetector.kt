package at.trakuna.app

import java.util.Locale

/**
 * Conservative barcode-to-carrier heuristics.
 *
 * Format matches are candidates, not proof of carrier ownership. Known
 * provider-specific formats are evaluated before the broader GLS alphanumeric
 * fallback to avoid stealing UPS, DHL, DPD, Hermes or Austrian Post numbers.
 */
internal object CarrierDetector {
    fun normalize(raw: String): String {
        var value = raw.trim().uppercase(Locale.ROOT)
        // Scanner AIM identifiers describe the barcode symbology, not the parcel ID.
        if (value.startsWith("]C1") || value.startsWith("]C0") || value.startsWith("]D2")) {
            value = value.drop(3)
        }
        return value.replace(Regex("""[\s-]"""), "")
    }

    fun detect(raw: String): String? {
        val value = raw.trim().uppercase(Locale.ROOT)
        val compact = normalize(value)
        return when {
            value.contains("HERMES") -> "Hermes Geschäftskundenbereich"
            value.contains("GLS") -> "GLS / YourGLS"
            value.contains("DPD") -> "DPD Business"
            value.contains("UPS") -> "UPS Business / My Choice for Business"
            value.contains("DHL") -> "DHL Geschäftskunden / MyDHL+"
            value.contains("POST") -> "Österreichische Post Geschäftskunden"
            // Hermes Austria parcel family.
            Regex("""^104\d{19}$""").matches(compact) -> "Hermes Geschäftskundenbereich"
            // DPD Austria: PIN P + 12 digits or 14-digit parcel number.
            Regex("""^P\d{12}$""").matches(compact) -> "DPD Business"
            Regex("""^\d{14}$""").matches(compact) -> "DPD Business"
            // UPS 1Z format.
            Regex("""^1Z[A-Z0-9]{16}$""").matches(compact) -> "UPS Business / My Choice for Business"
            // DHL Express shipment IDs commonly use JD + 18 digits.
            Regex("""^JD\d{18}$""").matches(compact) -> "DHL Geschäftskunden / MyDHL+"
            // Austrian Post domestic parcel numbers and S10 identifiers.
            Regex("""^10\d{20}$""").matches(compact) -> "Österreichische Post Geschäftskunden"
            Regex("""^[A-Z]{2}\d{9}AT$""").matches(compact) -> "Österreichische Post Geschäftskunden"
            // GLS labels can contain letters and digits (not digits only).
            // This is a fallback candidate after more specific carrier formats.
            Regex("""^(?=.*[A-Z]{2})(?=.*\d)[A-Z0-9]{10,30}$""").matches(compact) &&
                !compact.startsWith("JD") && !compact.startsWith("JJD") ->
                "GLS / YourGLS"
            else -> null
        }
    }
}
