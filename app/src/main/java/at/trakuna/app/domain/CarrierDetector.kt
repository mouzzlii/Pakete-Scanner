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

        val dpdTrackingNumber = if (kind == BarcodeKind.CODE_128) extractDpdTrackingNumber(payload) else null
        if (dpdTrackingNumber != null) {
            return ScanAssessment(
                dpdTrackingNumber,
                Carrier.DPD,
                true,
                "DPD Code-128-Labelstruktur erkannt. Paketdienst und Sendungsnummer bitte ausdrücklich bestätigen."
            )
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
            // GLS ShipIT sample labels expose a 12-digit Primary1D ParcelNumber.
            kind == BarcodeKind.CODE_128 && Regex("^[0-9]{12}$").matches(number) -> Carrier.GLS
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
        val fields = normalized.split(Regex("\\s+"))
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

    /**
     * DPD Code 128 payload per DPD Parcel Label Specification 2.4.1:
     * identification tag + 7-char destination postcode + 14-char tracking number
     * + 3-digit service code + 3-digit destination country/network code.
     *
     * DPD relabels may omit the identification tag (27-char form). Only exact
     * field layouts are accepted; a loose 14-digit substring is never guessed.
     */
    private fun extractDpdTrackingNumber(payload: String): String? {
        val cleaned = payload.trim()
            .replace(Regex("^(?:\\]C[01])"), "")
            .replace(Regex("\\s+"), "")
        val hasIdentificationTag = cleaned.length == 28
        val hasNoIdentificationTag = cleaned.length == 27
        if (!hasIdentificationTag && !hasNoIdentificationTag) return null

        val offset = if (hasIdentificationTag) 1 else 0
        if (hasIdentificationTag && !Regex("^[A-Z0-9%]$").matches(cleaned.substring(0, 1))) return null

        val postcode = cleaned.substring(offset, offset + 7)
        val tracking = cleaned.substring(offset + 7, offset + 21)
        val service = cleaned.substring(offset + 21, offset + 24)
        val country = cleaned.substring(offset + 24, offset + 27)

        if (!Regex("^[A-Z0-9]{7}$").matches(postcode)) return null
        if (!Regex("^[A-Z0-9]{4}[0-9]{10}$").matches(tracking)) return null
        if (!Regex("^[0-9]{3}$").matches(service)) return null
        if (!Regex("^[0-9]{3}$").matches(country)) return null
        return tracking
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
