package at.trakuna.app

/**
 * Conservative barcode-to-carrier suggestions.
 *
 * A carrier is suggested automatically only when exactly one documented or
 * explicitly observed format matches. Overlapping formats stay unassigned.
 */

data class CarrierPayloadMatch(val carrier: String, val code: String)

object CarrierCodeMatcher {
    fun candidates(raw: String): Set<String> {
        // Scanner libraries may prepend AIM symbology identifiers (e.g. ]Q3 for QR).
        // Strip the identifier before normalization so the same shipment format
        // is recognized whether the scanner returns the raw value or AIM prefix.
        val withoutSymbology = raw.trim().removePrefix("]Q3")
        val code = ParcelCodeNormalizer.normalize(withoutSymbology)
        if (code.isBlank()) return emptySet()

        val matches = linkedSetOf<String>()

        // UPS published parcel formats: 1Z + 16 characters, 12 digits,
        // T + 10 digits, and 9 digits. Overlapping 12-digit formats remain
        // ambiguous instead of being assigned to UPS automatically.
        if (
            Regex("^1Z[A-Z0-9]{16}$").matches(code) ||
            Regex("^T[0-9]{10}$").matches(code) ||
            Regex("^[0-9]{9}$").matches(code) ||
            Regex("^[0-9]{12}$").matches(code)
        ) matches += "UPS"

        // Official GLS identifiers:
        // - TrackID: exactly 8 alphanumeric characters (GLS ShipIT field definition).
        // - ParcelNumber: 11 or 12 digits. Twelve digits overlap with other
        //   carriers and therefore remain ambiguous unless QR/context resolves it.
        if (Regex("^[A-Z0-9]{8}$").matches(code)) matches += "GLS"
        if (Regex("^[0-9]{11,12}$").matches(code)) matches += "GLS"

        // DPD's primary Code 128 barcode is 28 characters:
        // identifier(1) + destination postal code(7) + tracking number(14)
        // + service code(3) + destination country code(3).
        if (dpdTrackingNumberFromBarcode(code) != null) matches += "DPD"

        // DHL Express business waybills are typically 10 numeric digits
        // (DHL documents a maximum length of 11 for the AWB field).
        // DHL eCommerce/Parcel formats vary by product and country and are
        // deliberately not guessed from a generic numeric length.
        if (Regex("^[0-9]{10}$").matches(code)) matches += "DHL"

        // FedEx Express uses 12-digit tracking numbers; current label formats
        // can carry a 14-digit tracking number/Form ID. The 12-digit value
        // overlaps with GLS ParcelNumber and UPS tracking formats.
        if (Regex("^[0-9]{12}$").matches(code) || Regex("^[0-9]{14}$").matches(code)) {
            matches += "FedEx"
        }

        // DPD's 14-character tracking field can be read on its own when
        // its A4+N10 structure contains letters. Numeric-only 14-digit values
        // overlap Hermes and FedEx and must remain unassigned.
        if (Regex("^[A-Z0-9]{4}[0-9]{10}$").matches(code) && code.any { it.isLetter() }) {
            matches += "DPD"
        }
        if (Regex("^[0-9]{14}$").matches(code)) {
            matches += "DPD"
            matches += "Hermes"
        }

        // Observed Hermes business-label family from the user's test sample.
        if (Regex("^104160[0-9]{16}$").matches(code)) matches += "Hermes"
        // Hermes H-prefixed 19-digit family.
        if (Regex("^H[0-9]{19}$").matches(code)) matches += "Hermes"

        // Austrian Post business-label IdentCode: 22 digits, partnerkennung 10,
        // final digit is Post's Modulo-10 (3/1) check digit.
        if (isAustrianPostIdentCode(code)) matches += "Österreichische Post"

        return matches
    }

    /** Returns a carrier only if the format points to exactly one provider. */
    fun suggest(raw: String): String? = candidates(raw).singleOrNull()

    /**
     * A 2D shop-dropoff code is not necessarily a shipment tracking number.
     * Refuse to pass opaque QR/DataMatrix/PDF417 tokens into the parcel list
     * unless a complete, unambiguous carrier identifier can be extracted.
     */
    fun isUnresolved2dPayload(raw: String, source: String): Boolean {
        if (source !in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")) return false
        if (resolvePayload(raw) != null) return false
        return suggest(ParcelCodeNormalizer.normalize(raw)) == null
    }

    /**
     * Extracts an unambiguous parcel identifier from a QR/barcode payload.
     * URLs and structured text often wrap the actual tracking ID in other data.
     * Only complete tokens that independently match a known carrier format are accepted.
     */
    fun resolvePayload(raw: String, source: String = ""): CarrierPayloadMatch? {
        // A confirmed Austrian GLS label scan can contain a 13-digit numeric
        // Primary1D value. GLS successfully tracked the user's observed value
        // 8721335813708. Keep this exception tied to scanner-confirmed Code 128;
        // the same number in free text or another symbology stays unassigned.
        if (source == "Barcode:CODE_128") {
            val code128Value = ParcelCodeNormalizer.normalize(raw)
            if (Regex("^[0-9]{13}$").matches(code128Value)) {
                return CarrierPayloadMatch("GLS", code128Value)
            }
        }

        // GLS ShipIT QR payloads use the Primary2D structure. The official
        // samples place the 8-character TrackID immediately before the AA
        // marker (optionally followed by one service flag character).
        val glsQrTrackId = glsTrackIdFromQr(raw)
        if (glsQrTrackId != null) return CarrierPayloadMatch("GLS", glsQrTrackId)

        // Some Hermes QR payloads wrap the shipment ID in a URL or structured
        // text. Use a 14-digit Hermes ID only when the payload itself carries
        // explicit Hermes/Shop2Shop context; otherwise 14 digits overlap with
        // DPD and FedEx and must not be guessed.
        val hermesQrId = hermesIdFromQr(raw)
        if (hermesQrId != null) return CarrierPayloadMatch("Hermes", hermesQrId)

        val directCarrier = suggest(raw)
        if (directCarrier != null) {
            return CarrierPayloadMatch(directCarrier, parcelNumberFor(raw, directCarrier))
        }
        val tokens = Regex("[A-Z0-9]{7,28}")
            .findAll(raw.uppercase(java.util.Locale.ROOT))
            .map { it.value }
            .distinct()
        val matches = tokens.mapNotNull { token ->
            val carrier = suggest(token) ?: return@mapNotNull null
            CarrierPayloadMatch(carrier, parcelNumberFor(token, carrier))
        }.distinctBy { "${it.carrier}|${it.code}" }.toList()
        return matches.singleOrNull()
    }

    private fun hermesIdFromQr(raw: String): String? {
        val payload = raw.uppercase(java.util.Locale.ROOT)
        val hasHermesContext = listOf("HERMES", "MYHERMES", "SHOP2SHOP").any(payload::contains)
        if (!hasHermesContext) return null
        return Regex("(?<![A-Z0-9])(?:H[0-9]{19}|104160[0-9]{16}|[0-9]{14})(?![A-Z0-9])")
            .findAll(payload)
            .map { it.value }
            .distinct()
            .singleOrNull()
    }

    private fun glsTrackIdFromQr(raw: String): String? {
        val payload = raw.trim().uppercase(java.util.Locale.ROOT).removePrefix("]Q3").trim()
        // GLS uses country-specific Primary2D prefixes. Official ShipIT examples
        // include ADE (Germany) and AAT (Austria); accepting the A + ISO-country
        // prefix avoids rejecting valid Austrian labels before TrackID extraction.
        if (!Regex("^A[A-Z]{2}\\s").containsMatchIn(payload)) return null
        return Regex("([A-Z0-9]{8})AA(?:[A-Z])?(?=\\s|$)")
            .find(payload)
            ?.groupValues
            ?.get(1)
            ?.takeIf { Regex("^[A-Z0-9]{8}$").matches(it) }
    }

    /**
     * Extract the actual DPD tracking number from its complete 28-character
     * Code 128 payload before the code is saved or copied to the portal.
     */
    fun parcelNumberFor(raw: String, provider: String): String {
        val code = ParcelCodeNormalizer.normalize(raw)
        return if (provider == "DPD") dpdTrackingNumberFromBarcode(code) ?: code else code
    }

    private fun dpdTrackingNumberFromBarcode(code: String): String? {
        if (code.length != 28) return null
        // DPD reserves '%' and '!' as identification tags for its own
        // Code 128 labels. Customer-created barcodes must not start with them.
        // Accept these documented reserved tags as well as alphanumeric IDs.
        val identifier = code.first()
        if (!(identifier.isLetterOrDigit() || identifier == '%' || identifier == '!')) return null
        if (!code.substring(1, 8).all { it.isLetterOrDigit() }) return null
        val trackingNumber = code.substring(8, 22)
        // DPD defines the tracking field as 4 alphanumeric + 10 numeric characters.
        if (!Regex("^[A-Z0-9]{4}[0-9]{10}$").matches(trackingNumber)) return null
        if (!Regex("^[0-9]{6}$").matches(code.substring(22, 28))) return null
        return trackingNumber
    }

    private fun isAustrianPostIdentCode(code: String): Boolean {
        // The 104160-prefixed 22-digit family is an observed Hermes business-label
        // format. Do not let its checksum-shaped value also trigger Austrian Post.
        if (code.startsWith("104160")) return false
        if (code.length != 22 || !code.startsWith("10") || !code.all(Char::isDigit)) return false
        // Austrian Post product-process codes documented in the July 2025
        // Labelling & Pre-Advice Manual, Table 6.
        if (code.substring(15, 17) !in setOf("12", "10", "30", "39", "08", "01", "02", "07")) return false

        val payload = code.dropLast(1)
        var sum = 0
        var weight = 3
        // Post specifies weighting 3,1,3,1 from the first digit, left to right.
        // With 21 payload digits, iterating from the right also starts with weight 3.
        for (index in payload.lastIndex downTo 0) {
            sum += (payload[index] - '0') * weight
            weight = if (weight == 3) 1 else 3
        }
        val expectedCheckDigit = (10 - (sum % 10)) % 10
        return expectedCheckDigit == (code.last() - '0')
    }
}
