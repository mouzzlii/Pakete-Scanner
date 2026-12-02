package at.trakuna.app

/**
 * Conservative provider parser for TRAKUNA 2.0.
 *
 * Matrix v1.1.0 separates format candidates from confirmed carrier identity.
 * No ambiguous number is assigned solely by length or prefix.
 */
data class CarrierPayloadMatch(val carrier: String, val code: String)

object CarrierCodeMatcher {
    const val MATRIX_VERSION = "1.1.0"
    const val MAX_RAW_PAYLOAD_BYTES = 4096

    private val twoDimensionalSources = setOf("QR_CODE", "DATA_MATRIX", "PDF417", "AZTEC")

    /**
     * Candidate providers only. A candidate is not an identity proof.
     * For 2D symbols only complete known schemas may produce candidates.
     */
    fun candidates(raw: String, source: String = ""): Set<String> {
        val structured = resolvePayload(raw, source)
        if (structured != null) return linkedSetOf(structured.carrier)
        if (source in twoDimensionalSources) return emptySet()
        val code = ParcelCodeNormalizer.normalize(raw.trim().removePrefix("]Q3"))
        if (code.isBlank()) return emptySet()

        val matches = linkedSetOf<String>()
        if (Regex("^1Z[A-Z0-9]{16}$").matches(code)) matches += "UPS"

        // A GLS TrackID is eight alphanumeric characters; an all-numeric
        // eight-character value is not accepted as a TrackID candidate.
        if (Regex("^[A-Z0-9]{8}$").matches(code) &&
            code.any(Char::isLetter) && code.any(Char::isDigit)
        ) matches += "GLS"

        if (Regex("^[0-9]{11}$").matches(code)) {
            matches += "GLS"
            matches += "DHL"
        }
        if (Regex("^[0-9]{12}$").matches(code)) {
            matches += "GLS"
            matches += "UPS"
            matches += "FedEx"
        }
        if (Regex("^[0-9]{9}$").matches(code) || Regex("^T[0-9]{10}$").matches(code)) {
            matches += "UPS"
        }

        // A bare 14-digit number is DPD/FedEx-ambiguous. There is no
        // Austria-wide Hermes 14-digit schema in the public evidence.
        if (Regex("^[0-9]{14}$").matches(code)) {
            matches += "DPD"
            matches += "FedEx"
        }
        if (Regex("^[A-Z0-9]{4}[0-9]{10}$").matches(code) && code.any(Char::isLetter)) {
            matches += "DPD"
        }
        if (Regex("^[0-9]{10,11}$").matches(code)) matches += "DHL"

        // Locally observed Hermes sample family; it remains a candidate only.
        if (Regex("^104160[0-9]{16}$").matches(code)) matches += "Hermes"
        if (isAustrianPostIdentCode(code)) matches += "Österreichische Post"
        return matches
    }

    /** Only complete, structured payloads can be resolved automatically. */
    fun suggest(raw: String, source: String = "", evidenceCarrier: String? = null): String? {
        resolvePayload(raw, source, evidenceCarrier)?.let { return it.carrier }
        val code = ParcelCodeNormalizer.normalize(raw.trim().removePrefix("]Q3"))
        return "UPS".takeIf {
            source !in twoDimensionalSources && Regex("^1Z[A-Z0-9]{16}$").matches(code)
        }
    }

    fun rejectionReason(raw: String, source: String = ""): String? {
        val code = ParcelCodeNormalizer.normalize(raw.trim().removePrefix("]Q3"))
        if (Regex("^P[0-9]{12}$").matches(code)) {
            return "Das ist eine DPD-PIN (P + 12 Ziffern), keine Sendungsnummer. Bitte den Paketbarcode scannen oder die tatsächliche Sendungsnummer manuell eingeben."
        }
        return null
    }

    fun identifierType(raw: String, source: String = ""): String {
        if (source.equals("Manuelleingabe", true) || source.equals("MANUAL", true)) {
            return "MANUAL_TRACKING_NUMBER"
        }
        val parsed = resolvePayload(raw, source)
        if (parsed != null) {
            return when (parsed.carrier) {
                "GLS" -> "GLS_TRACK_ID"
                "DPD" -> "DPD_PARCEL_NUMBER"
                "Hermes" -> "HERMES_OBSERVED_QR_CANDIDATE"
                "UPS" -> "UPS_1Z_TRACKING_NUMBER"
                "Österreichische Post" -> "POST_IDENT_CODE"
                else -> "PROVIDER_STRUCTURED_IDENTIFIER"
            }
        }
        val code = ParcelCodeNormalizer.normalize(raw.trim().removePrefix("]Q3"))
        return when {
            Regex("^P[0-9]{12}$").matches(code) -> "DPD_PIN_NOT_TRACKING"
            Regex("^[A-Z0-9]{8}$").matches(code) &&
                code.any(Char::isLetter) && code.any(Char::isDigit) -> "GLS_TRACK_ID_CANDIDATE"
            Regex("^[0-9]{11}$").matches(code) -> "AMBIGUOUS_GLS_DHL_NUMBER"
            Regex("^[0-9]{12}$").matches(code) -> "AMBIGUOUS_GLS_UPS_FEDEX_NUMBER"
            Regex("^[0-9]{14}$").matches(code) -> "AMBIGUOUS_DPD_FEDEX_NUMBER"
            Regex("^104160[0-9]{16}$").matches(code) -> "AMBIGUOUS_OBSERVED_HERMES_POST_NUMBER"
            isAustrianPostIdentCode(code) -> "POST_IDENT_CODE_CANDIDATE"
            Regex("^[0-9]{10}$").matches(code) -> "DHL_AWB_CANDIDATE"
            Regex("^[0-9]{9}$").matches(code) -> "UPS_NUMBER_CANDIDATE"
            Regex("^T[0-9]{10}$").matches(code) -> "UPS_T_NUMBER_CANDIDATE"
            else -> "UNCLASSIFIED_OR_MANUAL"
        }
    }

    fun resolvePayload(
        raw: String,
        source: String = "",
        evidenceCarrier: String? = null
    ): CarrierPayloadMatch? {
        val payload = raw.trim().removePrefix("]Q3").trim().uppercase(java.util.Locale.ROOT)

        if (source in twoDimensionalSources) {
            glsTrackIdFromAustrianPrimary2d(payload)?.let {
                return CarrierPayloadMatch("GLS", it)
            }
            hermesIdFromQr(payload)?.let {
                return CarrierPayloadMatch("Hermes", it)
            }
            // DPD Aztec and FedEx PDF417 need full field parsers; do not
            // search arbitrary 2D text for number-shaped substrings.
            return null
        }

        val code = ParcelCodeNormalizer.normalize(payload)
        if (code.isBlank()) return null

        if (source == "CODE_128") {
            dpdTrackingNumberFromBarcode(code)?.let {
                return CarrierPayloadMatch("DPD", it)
            }
            if (evidenceCarrier == "GLS" &&
                (Regex("^[A-Z0-9]{8}$").matches(code) && code.any(Char::isLetter) && code.any(Char::isDigit) ||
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
        val trackField = Regex("^([A-Z0-9]{8})AA[A-Z]?$").matchEntire(fields[3]) ?: return null
        if (!fields[4].all(Char::isDigit)) return null
        if (!fields[5].all(Char::isDigit)) return null
        if (!fields[6].all(Char::isDigit)) return null
        return trackField.groupValues[1]
    }

    private fun hermesIdFromQr(payload: String): String? {
        val hasHermesContext = listOf("HERMES", "MYHERMES", "SHOP2SHOP").any(payload::contains)
        if (!hasHermesContext) return null
        return Regex("(?<![A-Z0-9])(104160[0-9]{16})(?![A-Z0-9])")
            .findAll(payload)
            .map { it.groupValues[1] }
            .distinct()
            .singleOrNull()
    }

    private fun dpdTrackingNumberFromBarcode(code: String): String? {
        if (code.length != 28) return null
        // The complete DPD ROUTES.TAB is not present in the repository.
        // These are only route identifiers represented by local anonymized
        // sample fixtures; unknown IDs must remain unresolved.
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
