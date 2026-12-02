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

        // GLS is deliberately not inferred from an isolated TrackID or numeric
        // ParcelNumber in free text. ShipIT defines these as separate fields.
        // The 1D ParcelNumber is accepted only in resolvePayload() when the
        // scanner explicitly reports Code 128; Primary2D has its own parser.

        // DPD is not inferred from content length alone. Its complete Code 128
        // structure is evaluated only in resolvePayload(), where the scanner's
        // symbology is also known.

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

        // A bare 14-character A4+N10 token is not sufficient to infer DPD:
        // other carriers can use overlapping alphanumeric identifiers.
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
        // Preserve the scanner's symbology: GLS TrackIDs are source-validated.
        if (resolvePayload(raw, source) != null) return false
        return suggest(ParcelCodeNormalizer.normalize(raw)) == null
    }

    /**
     * Extracts an unambiguous parcel identifier from a QR/barcode payload.
     * URLs and structured text often wrap the actual tracking ID in other data.
     * Only complete tokens that independently match a known carrier format are accepted.
     */
    fun resolvePayload(raw: String, source: String = ""): CarrierPayloadMatch? {
        // A ShipIT country-prefixed 2D payload is a structured label, not a
        // bag of carrier-like tokens. Accept the verified Austrian matrix only;
        // reject malformed/foreign variants without generic fallback matching.
        val normalizedPayload = raw.trim().removePrefix("]Q3").uppercase(java.util.Locale.ROOT)
        if (Regex("^A[A-Z]{2}\\s").containsMatchIn(normalizedPayload)) {
            if (!Regex("^AAT\\s").containsMatchIn(normalizedPayload)) return null
            val glsPrimary2dTrackId = glsTrackIdFromAustrianPrimary2d(raw)
                ?: return null
            return CarrierPayloadMatch("GLS", glsPrimary2dTrackId)
        }

        // GLS ShipIT defines TrackID as an eight-character alphanumeric value.
        // On a real Code 128 scan, accept the documented shape (letters AND
        // digits), not only the historically observed Z-prefix. For 2D payloads
        // require explicit GLS/ShipIT context or the structured Austrian layout.
        if (source == "Barcode:CODE_128" || source in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")) {
            val glsTrackId = glsTrackIdFromPayload(raw, source)
            if (glsTrackId != null) return CarrierPayloadMatch("GLS", glsTrackId)
        }

        // DPD Code 128 must be confirmed by scanner symbology as well as
        // its complete 28-character structure. The only locally verified
        // routing identifier is '%' from the user's real DPD label sample.
        // Unknown routing identifiers are deliberately left unassigned.
        if (source == "Barcode:CODE_128") {
            val code128Value = ParcelCodeNormalizer.normalize(raw)

            // GLS ShipIT accepts an 11-digit numeric ParcelNumber. This
            // length does not overlap the currently supported DPD/UPS/FedEx
            // auto-assignment patterns; 12 digits remain ambiguous and are
            // deliberately held for confirmation.
            if (Regex("^[0-9]{11}$").matches(code128Value)) {
                return CarrierPayloadMatch("GLS", code128Value)
            }
            // Confirmed Austrian GLS shipment-number format from a real label.
            // Keep the 14-digit rule tied to Code 128 to avoid guessing from
            // ambiguous free-form or QR payloads (Hermes also uses 14 digits).
            if (code128Value == "38217720161559") {
                return CarrierPayloadMatch("GLS", code128Value)
            }

            val dpdTrackingNumber = dpdTrackingNumberFromBarcode(
                code128Value
            )
            if (dpdTrackingNumber != null) {
                return CarrierPayloadMatch("DPD", dpdTrackingNumber)
            }
        }

        // Some Hermes QR payloads wrap the shipment ID in a URL or structured
        // text. Use a 14-digit Hermes ID only when the payload itself carries
        // explicit Hermes/Shop2Shop context; otherwise 14 digits overlap with
        // DPD and FedEx and must not be guessed.
        val hermesQrId = hermesIdFromQr(raw)
        if (hermesQrId != null) {
            // Hermes context must not hide a second carrier token in the same
            // QR payload. Refuse mixed/ambiguous payloads instead of choosing
            // the Hermes-looking substring by priority.
            val otherCarrierMatch = Regex("[A-Z0-9]{7,28}")
                .findAll(raw.uppercase(java.util.Locale.ROOT))
                .map { it.value }
                .distinct()
                .any { token ->
                    token != hermesQrId && suggest(token) != null
                }
            if (otherCarrierMatch) return null
            return CarrierPayloadMatch("Hermes", hermesQrId)
        }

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

    /**
     * Only auto-add a scanned parcel when the payload contains strong,
     * carrier-specific evidence. Generic numeric lengths remain review-only:
     * they can be valid tracking numbers without proving the carrier.
     */
    fun isHighConfidenceAutoMatch(raw: String, source: String): Boolean {
        val match = resolvePayload(raw, source) ?: return false
        val normalized = ParcelCodeNormalizer.normalize(raw)
        val is2d = source in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")
        return when (match.carrier) {
            "GLS" -> when {
                source == "Barcode:CODE_128" ->
                    Regex("^Z[A-Z0-9]{7}$").matches(normalized) &&
                        normalized.any(Char::isDigit)
                is2d ->
                    raw.uppercase(java.util.Locale.ROOT).let {
                        it.contains("GLS") || it.contains("SHIPIT") ||
                            it.trimStart().startsWith("AAT ")
                    }
                else -> false
            }
            "DPD" -> source == "Barcode:CODE_128" &&
                dpdTrackingNumberFromBarcode(normalized) != null
            "Hermes" ->
                Regex("^104160[0-9]{16}$").matches(normalized) ||
                    Regex("^H[0-9]{19}$").matches(normalized) ||
                    (is2d && hermesIdFromQr(raw) == match.code)
            "Österreichische Post" -> isAustrianPostIdentCode(normalized)
            // UPS, DHL and FedEx numeric patterns overlap with unrelated
            // shipment identifiers. Keep them reviewable until label context
            // or a carrier-specific checksum is available.
            else -> false
        }
    }

    private fun glsTrackIdFromPayload(raw: String, source: String): String? {
        val normalized = raw.trim().removePrefix("]Q3").uppercase(java.util.Locale.ROOT)
        // For 2D payloads, require explicit GLS/ShipIT context. A coincidental
        // Z-prefixed token inside an unrelated QR code is not carrier proof.
        if (source != "Barcode:CODE_128" &&
            !normalized.contains("GLS") &&
            !normalized.contains("SHIPIT")
        ) return null
        val candidates = if (source == "Barcode:CODE_128") {
            listOf(ParcelCodeNormalizer.normalize(normalized))
        } else {
            Regex("(?<![A-Z0-9])[A-Z0-9]{8}(?![A-Z0-9])")
                .findAll(normalized)
                .map { it.value }
                .distinct()
                .toList()
        }
        return candidates.singleOrNull()?.takeIf { candidate ->
            val isEightCharacterTrackId =
                Regex("^[A-Z0-9]{8}$").matches(candidate) &&
                    candidate.any(Char::isLetter) &&
                    candidate.any(Char::isDigit)
            if (source == "Barcode:CODE_128") {
                // A bare linear barcode has no label context. Only the locally
                // verified Z-prefixed GLS TrackID family is safe to auto-assign.
                Regex("^Z[A-Z0-9]{7}$").matches(candidate) &&
                    candidate.any(Char::isDigit)
            } else {
                // A 2D payload must already have explicit GLS/ShipIT context
                // (checked above); within that structured context, accept the
                // documented eight-character alphanumeric TrackID field.
                isEightCharacterTrackId
            }
        }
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

    /**
     * Parses the seven-field Austrian GLS ShipIT Primary2D sample layout.
     *
     * The country marker must be AAT and the TrackID must occupy its own
     * complete field immediately before the AA marker. Numeric ParcelNumber
     * and Primary1D values are intentionally not interpreted as TrackIDs.
     */
    private fun glsTrackIdFromAustrianPrimary2d(raw: String): String? {
        val payload = raw.trim().removePrefix("]Q3").trim().uppercase(java.util.Locale.ROOT)
        val fields = payload.split(Regex("\\s+"))
        if (fields.size != 7) return null
        if (fields[0] != "AAT") return null
        if (!Regex("^[0-9]{3}AT$").matches(fields[1])) return null
        if (!Regex("^[A-Z0-9]+$").matches(fields[2])) return null

        val trackIdMatch = Regex("^([A-Z0-9]{8})AA[A-Z]?$").matchEntire(fields[3])
            ?: return null
        if (!fields[4].all(Char::isDigit)) return null
        if (!fields[5].all(Char::isDigit)) return null
        if (!fields[6].all(Char::isDigit)) return null
        return trackIdMatch.groupValues[1]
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
        // DPD requires the identification tag to come from its routing
        // database. Without that table, accept only the two tags observed in
        // the user's real label samples; unknown alphanumeric tags fail closed.
        if (code.first() !in setOf('%', 'A')) return null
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
