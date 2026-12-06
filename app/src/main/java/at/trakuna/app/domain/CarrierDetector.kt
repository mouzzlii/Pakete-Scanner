package at.trakuna.app.domain

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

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

    private fun extractBarcodeNumber(payload: String): String? {
        // Strip only known scanner symbology identifiers at the very beginning.
        val cleaned = payload.trim().replace(Regex("^(?:\\]C[0-9]|\\]d[0-9]|\\]Q[0-9])"), "").trim()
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
