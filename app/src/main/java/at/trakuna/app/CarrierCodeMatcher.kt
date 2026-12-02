package at.trakuna.app

/**
 * Carrier matrix parser for TRAKUNA 2.0, matrix version 1.0.0.
 *
 * Candidate detection is deliberately separate from automatic resolution.
 * Numeric length or an isolated alphanumeric token never proves a carrier.
 */
data class CarrierPayloadMatch(val carrier: String, val code: String)

object CarrierCodeMatcher {
    private val twoDimensionalSources = setOf("QR_CODE", "DATA_MATRIX", "PDF417", "AZTEC")

    fun candidates(raw: String): Set<String> {
        val code = ParcelCodeNormalizer.normalize(raw.trim().removePrefix("]Q3"))
        if (code.isBlank()) return emptySet()

        val matches = linkedSetOf<String>()

        if (Regex("^1Z[A-Z0-9]{16}$").matches(code)) matches += "UPS"

        // GLS TrackID (8 alphanumeric), 11/12-digit ParcelNumber:
        // these are candidates only; nearby, same-label GLS evidence is required.
        if (Regex("^[A-Z0-9]{8}$").matches(code)) matches += "GLS"
        if (Regex("^[0-9]{11}$").matches(code)) {
            matches += "GLS"
            matches += "DHL"
        }
        if (Regex("^[0-9]{12}$").matches(code)) {
            matches += "GLS"
            matches += "UPS"
            matches += "FedEx"
        }

        // UPS 9-digit and T+10 formats are possible candidates, not an
        // automatic assignment without label/product context.
        if (Regex("^[0-9]{9}$").matches(code) || Regex("^T[0-9]{10}$").matches(code)) {
            matches += "UPS"
        }

        // A bare 14-digit identifier overlaps DPD, Hermes and FedEx.
        if (Regex("^[0-9]{14}$").matches(code)) {
            matches += "DPD"
            matches += "Hermes"
            matches += "FedEx"
        }
        if (Regex("^[A-Z0-9]{4}[0-9]{10}$").matches(code) && code.any(Char::isLetter)) {
            matches += "DPD"
        }

        // DHL Express AWB is typically 10 digits and at most 11 characters;
        // length alone is still not sufficient for automatic assignment.
        if (Regex("^[0-9]{10,11}$").matches(code)) matches += "DHL"

        // Locally observed Austrian Hermes family. It is not a public,
        // carrier-wide schema and collides with the Austrian Post IdentCode.
        if (Regex("^104160[0-9]{16}$").matches(code)) matches += "Hermes"
        if (isAustrianPostIdentCode(code)) matches += "Österreichische Post"

        return matches
    }

    /**
     * Automatic suggestion is limited to a uniquely structured UPS 1Z token.
     * All other providers require a fully parsed label payload or explicit
     * same-label evidence, supplied separately.
     */
    fun suggest(
        raw: String,
        source: String = "",
        evidenceCarrier: String? = null
    ): String? {
        val resolved = resolvePayload(raw, source, evidenceCarrier)
        if (resolved != null) return resolved.carrier

        val code = ParcelCodeNormalizer.normalize(raw.trim().removePrefix("]Q3"))
        return "UPS".takeIf { Regex("^1Z[A-Z0-9]{16}$").matches(code) && source !in twoDimensionalSources }
    }

    /**
     * Resolves only complete, provider-specific structures. The source must
     * be the actual scanner symbology, not a generic "Scan" label.
     */
    fun resolvePayload(
        raw: String,
        source: String = "",
        evidenceCarrier: String? = null
    ): CarrierPayloadMatch? {
        val payload = raw.trim().removePrefix("]Q3").trim().uppercase(java.util.Locale.ROOT)

        // 2D payloads are parsed only by explicit provider parsers.
        // Never search arbitrary QR text for a substring that happens to look
        // like another provider's number.
        if (source in twoDimensionalSources) {
            glsTrackIdFromAustrianPrimary2d(payload)?.let {
                return CarrierPayloadMatch("GLS", it)
            }
            hermesIdFromQr(payload)?.let {
                return CarrierPayloadMatch("Hermes", it)
            }
            return null
        }

        val code = ParcelCodeNormalizer.normalize(payload)
        if (code.isBlank()) return null

        if (source == "CODE_128") {
            dpdTrackingNumberFromBarcode(code)?.let {
                return CarrierPayloadMatch("DPD", it)
            }

            // These are context-assisted formats only. The current 2.0 Google
            // scanner does not perform OCR, so these branches are reserved
            // for a future, independently validated label-evidence provider.
            if (evidenceCarrier == "GLS" &&
                (Regex("^[A-Z0-9]{8}$").matches(code) ||
                    Regex("^[0-9]{11,12}$").matches(code))
            ) return CarrierPayloadMatch("GLS", code)

            if (evidenceCarrier == "Österreichische Post" && isAustrianPostIdentCode(code)) {
                return CarrierPayloadMatch("Österreichische Post", code)
            }
            if (evidenceCarrier == "DHL" && Regex("^[0-9]{10,11}$").matches(code)) {
                return CarrierPayloadMatch("DHL", code)
            }
            if (evidenceCarrier == "Hermes" && Regex("^104160[0-9]{16}$").matches(code)) {
                return CarrierPayloadMatch("Hermes", code)
            }
        }

        // A standalone UPS 1Z tracking number has a distinctive published
        // shape and may be suggested even when the barcode type is unknown.
        if (Regex("^1Z[A-Z0-9]{16}$").matches(code)) {
            return CarrierPayloadMatch("UPS", code)
        }

        return null
    }

    fun isUnresolved2dPayload(raw: String, source: String): Boolean =
        source in twoDimensionalSources && resolvePayload(raw, source) == null

    /** Returns the canonical DPD 14-character tracking field from a full label barcode. */
    fun parcelNumberFor(raw: String, provider: String): String {
        val code = ParcelCodeNormalizer.normalize(raw)
        return if (provider == "DPD") dpdTrackingNumberFromBarcode(code) ?: code else code
    }

    private fun glsTrackIdFromAustrianPrimary2d(payload: String): String? {
        val fields = payload.split(Regex("\\s+"))
        if (fields.size != 7 || fields[0] != "AAT") return null
        if (!Regex("^[0-9]{3}AT$").matches(fields[1])) return null
        if (!Regex("^[A-Z0-9]+$").matches(fields[2])) return null

        val trackField = Regex("^([A-Z0-9]{8})AA[A-Z]?$").matchEntire(fields[3])
            ?: return null
        if (!fields[4].all(Char::isDigit)) return null
        if (!fields[5].all(Char::isDigit)) return null
        if (!fields[6].all(Char::isDigit)) return null
        return trackField.groupValues[1]
    }

    private fun hermesIdFromQr(payload: String): String? {
        val hasHermesContext = listOf("HERMES", "MYHERMES", "SHOP2SHOP").any(payload::contains)
        if (!hasHermesContext) return null

        // Only the observed Austrian 104160… family is supported here.
        // Its raw number alone is ambiguous with the Austrian Post IdentCode.
        return Regex("(?<![A-Z0-9])(104160[0-9]{16})(?![A-Z0-9])")
            .findAll(payload)
            .map { it.groupValues[1] }
            .distinct()
            .singleOrNull()
    }

    private fun dpdTrackingNumberFromBarcode(code: String): String? {
        if (code.length != 28) return null

        // Routing/BarcodeID values below are the only ones represented by
        // the currently available, locally verified Austrian test labels.
        // The complete DPD ROUTES.TAB remains unavailable; unknown IDs fail closed.
        if (code.first() !in setOf('%', 'A')) return null
        if (!Regex("^[A-Z0-9]{7}$").matches(code.substring(1, 8))) return null

        val tracking = code.substring(8, 22)
        if (!Regex("^[A-Z0-9]{4}[0-9]{10}$").matches(tracking)) return null
        if (!Regex("^[0-9]{6}$").matches(code.substring(22, 28))) return null
        return tracking
    }

    private fun isAustrianPostIdentCode(code: String): Boolean {
        if (code.length != 22 || !code.startsWith("10") || !code.all(Char::isDigit)) return false
        if (code.substring(15, 17) !in setOf("12", "10", "30", "39", "08", "01", "02", "07")) return false

        val payload = code.dropLast(1)
        var sum = 0
        for (index in payload.indices) {
            val weight = if (index % 2 == 0) 3 else 1
            sum += (payload[index] - '0') * weight
        }
        val expected = (10 - (sum % 10)) % 10
        return expected == (code.last() - '0')
    }
}
