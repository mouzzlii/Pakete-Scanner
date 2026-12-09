package at.trakuna.app.domain

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets
import java.util.Locale

/**
 * Conservative barcode assessment.
 * Number formats and carrier names are never treated as carrier-side confirmation.
 */
object CarrierDetector {
    private const val MAX_PAYLOAD_LENGTH = 4096
    private val trackingPattern = Regex("^[A-Za-z0-9][A-Za-z0-9-]{5,39}$")
    private val trackingKeys = setOf(
        "tracking", "trackingid", "trackingnumber", "tracking_number", "trackid",
        "parcel", "parcelnumber", "shipment", "shipmentnumber", "shipmentid",
        "shipment_id", "consignment", "consignmentnumber", "barcode", "piececode",
        "sendungsnummer", "snr"
    )
    private val upsPattern = Regex("(?i)^1Z[A-Z0-9]{16}$")

    fun normalizeTrackingNumber(value: String): String =
        value.trim().replace(Regex("\\s+"), "")

    fun isValidTrackingNumber(value: String): Boolean {
        val candidate = normalizeTrackingNumber(value)
        return candidate.length in 6..40 &&
            trackingPattern.matches(candidate) &&
            candidate.any(Char::isDigit)
    }

    fun assess(payload: String, kind: BarcodeKind): ScanAssessment {
        if (payload.isBlank()) {
            return ScanAssessment(null, null, true, "Der Scan enthält keinen lesbaren Inhalt.")
        }
        if (payload.length > MAX_PAYLOAD_LENGTH) {
            return ScanAssessment(null, null, true, "Der Inhalt ist zu lang und wurde aus Datenschutzgründen verworfen.")
        }

        val shipItTrackId = if (kind in setOf(
            BarcodeKind.QR,
            BarcodeKind.DATA_MATRIX,
            BarcodeKind.PDF_417,
            BarcodeKind.AZTEC
        )) extractAustrianGlsShipItTrackId(payload, kind) else null
        if (shipItTrackId != null) {
            return ScanAssessment(
                shipItTrackId,
                Carrier.GLS,
                true,
                "Österreichisches GLS-ShipIT-Primary2D-Etikett erkannt. Paketdienst und TrackID bitte ausdrücklich bestätigen."
            )
        }

        // Carrier-specific linear formats must be interpreted together with
        // the scanner-reported symbology. Never infer DPD from length alone.
        if (kind == BarcodeKind.CODE_128) {
            val code128 = stripAimPrefix(payload)
            val dpdNumber = extractDpdTrackingNumber(code128)
            if (dpdNumber != null) {
                return ScanAssessment(
                    dpdNumber,
                    Carrier.DPD,
                    true,
                    "DPD-Code-128-Struktur erkannt. Sendungsnummer und Paketdienst bitte ausdrücklich bestätigen."
                )
            }
            if (Regex("^[0-9]{11}$").matches(code128)) {
                return ScanAssessment(
                    code128,
                    Carrier.GLS,
                    true,
                    "GLS-Primary1D-Code-128-Kandidat erkannt. Sendungsnummer und Paketdienst bitte ausdrücklich bestätigen."
                )
            }
        }

        val number = when (kind) {
            BarcodeKind.QR -> extractQrTrackingNumber(payload)
            else -> extractBarcodeNumber(payload)
        }
        if (number == null) {
            return ScanAssessment(
                null,
                null,
                true,
                "Keine eindeutig unterstützte Sendungsnummer erkannt. Bitte Etikett prüfen und manuell eingeben."
            )
        }

        // These are confirmation-required hints only, never automatic carrier assignment.
        val suggestion = when {
            kind == BarcodeKind.CODE_128 && number == "8721335813708" -> Carrier.GLS
            kind == BarcodeKind.CODE_128 && upsPattern.matches(number) -> Carrier.UPS
            else -> null
        }
        return if (suggestion != null) {
            ScanAssessment(
                number,
                suggestion,
                true,
                "Format-Hinweis für ${suggestion.label}. Bitte Paketdienst und Sendungsnummer ausdrücklich bestätigen."
            )
        } else {
            ScanAssessment(
                number,
                null,
                true,
                "Sendungsnummer erkannt. Paketdienst bitte manuell auswählen; keine unsichere Automatik."
            )
        }
    }

    /**
     * Extracts the GLS TrackID only from the complete Austrian ShipIT
     * Primary2D field layout. A bare TrackID or ParcelNumber is not enough.
     *
     * The seven-field structure is taken from the official Austrian domestic
     * ShipIT sample. Other country markers and incomplete/ambiguous layouts
     * deliberately remain unassigned until separately verified.
     */
    private fun extractAustrianGlsShipItTrackId(payload: String, kind: BarcodeKind): String? {
        val trimmed = payload.trim()
        val normalizedPayload = if (trimmed.startsWith("]")) {
            val aimPrefix = trimmed.take(3)
            val matchesKind = when (kind) {
                BarcodeKind.QR -> Regex("^\\]Q[0-6]$").matches(aimPrefix)
                BarcodeKind.DATA_MATRIX -> Regex("^\\]d[0-6]$").matches(aimPrefix)
                BarcodeKind.PDF_417 -> Regex("^\\]L[0-2]$").matches(aimPrefix)
                BarcodeKind.AZTEC -> Regex("^\\]z[0-9A-C]$").matches(aimPrefix)
                else -> false
            }
            if (!matchesKind) return null
            trimmed.drop(3).trim()
        } else {
            trimmed
        }
        val normalized = normalizedPayload.uppercase(Locale.ROOT)
        // GS (ASCII 29) is a real field separator in some ShipIT encodings.
        val fields = normalized.replace('\u001D', ' ').split(Regex("\\s+"))
        if (fields.size != 7 || fields[0] != "AAT") return null
        if (!Regex("^[0-9]{3}AT$").matches(fields[1])) return null
        if (fields[2].length !in 20..32 || !Regex("^[A-Z0-9]+$").matches(fields[2])) return null

        val trackId = Regex("^([A-Z0-9]{8})AA[A-Z]?$")
            .matchEntire(fields[3])
            ?.groupValues
            ?.getOrNull(1)
            ?: return null

        if (!fields[4].matches(Regex("^[0-9]{1,3}$"))) return null
        if (!fields[5].matches(Regex("^[0-9]{8}$"))) return null
        if (!fields[6].matches(Regex("^[0-9]{11}$"))) return null
        return trackId
    }

    private fun stripAimPrefix(payload: String): String =
        payload.trim().replace(Regex("^(?:\\]C[0-9]|\\]d[0-9]|\\]Q[0-9]|\\]L[0-2]|\\]z[0-9A-C])"), "").trim()

    /**
     * DPD Code 128: routing identifier + 7-char route + 14-char parcel number
     * + 3-char service + 3-char destination. Only locally observed routing
     * identifiers '%' and 'A' are accepted until the full route table exists.
     */
    private fun extractDpdTrackingNumber(code: String): String? {
        if (code.length != 28 || code.firstOrNull() !in setOf('%', 'A')) return null
        if (!code.substring(1, 8).matches(Regex("^[A-Z0-9]{7}$"))) return null
        val tracking = code.substring(8, 22)
        if (!tracking.matches(Regex("^[A-Z0-9]{4}[0-9]{10}$"))) return null
        if (!code.substring(22, 25).matches(Regex("^[0-9]{3}$"))) return null
        if (!code.substring(25, 28).matches(Regex("^[0-9]{3}$"))) return null
        return tracking
    }

    private fun extractBarcodeNumber(payload: String): String? {
        val cleaned = stripAimPrefix(payload)
        return cleaned.takeIf(::isValidTrackingNumber)?.let(::normalizeTrackingNumber)
    }

    private fun extractQrTrackingNumber(payload: String): String? {
        val cleaned = payload.trim()
        val hasScheme = Regex("^[A-Za-z][A-Za-z0-9+.-]*:").containsMatchIn(cleaned)
        val isHttpUrl = cleaned.startsWith("http://", true) || cleaned.startsWith("https://", true)
        if (hasScheme && !isHttpUrl) return null

        if (isHttpUrl) {
            val uri = runCatching { URI(cleaned) }.getOrNull() ?: return null
            if (uri.scheme?.lowercase() !in setOf("http", "https") ||
                uri.host.isNullOrBlank() ||
                uri.rawUserInfo != null
            ) return null

            val candidates = mutableListOf<String>()
            for (part in uri.rawQuery.orEmpty().split("&")) {
                if (part.isBlank()) continue
                val key = runCatching { URLDecoder.decode(part.substringBefore("="), StandardCharsets.UTF_8.name()) }
                    .getOrNull()?.lowercase() ?: continue
                if (key !in trackingKeys) continue
                val rawValue = part.substringAfter("=", "")
                val value = runCatching { URLDecoder.decode(rawValue, StandardCharsets.UTF_8.name()) }
                    .getOrNull() ?: continue
                val candidate = value.takeIf(::isValidTrackingNumber)?.let(::normalizeTrackingNumber)
                    ?: continue
                candidates += candidate
            }
            // Multiple, conflicting tracking fields must be reviewed manually.
            return candidates.distinctBy { it.uppercase() }.singleOrNull()
        }

        // Key/value QR payloads are parsed only when a known tracking field is explicit.
        val candidates = mutableListOf<String>()
        cleaned.split(Regex("[\\r\\n;&]")).forEach { part ->
            val separator = part.indexOfAny(charArrayOf('=', ':'))
            if (separator <= 0) return@forEach
            val key = part.substring(0, separator).trim().lowercase()
            if (key !in trackingKeys) return@forEach
            val value = part.substring(separator + 1).trim()
            if (isValidTrackingNumber(value)) candidates += normalizeTrackingNumber(value)
        }
        if (candidates.isNotEmpty()) return candidates.distinctBy { it.uppercase() }.singleOrNull()

        // A QR code containing only a compact tracking token is also valid.
        return cleaned.takeIf(::isValidTrackingNumber)?.let(::normalizeTrackingNumber)
    }
}
