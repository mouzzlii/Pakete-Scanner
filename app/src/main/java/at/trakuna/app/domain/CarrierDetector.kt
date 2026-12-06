package at.trakuna.app.domain

import java.net.URI
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

/**
 * Conservative, explicit carrier matching.
 *
 * Only exact sample rules may suggest a carrier automatically. Unknown or ambiguous
 * values remain unassigned and must be confirmed by a staff member.
 */
object CarrierDetector {
    private const val MAX_PAYLOAD_LENGTH = 4096
    private val trackingPattern = Regex("^[A-Za-z0-9][A-Za-z0-9-]{5,39}$")
    private val trackingKeys = setOf(
        "tracking", "trackingid", "trackingnumber", "parcel", "parcelnumber",
        "shipment", "shipmentnumber", "sendungsnummer", "sendung"
    )

    fun isValidTrackingNumber(value: String): Boolean {
        val candidate = value.trim()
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

        val trackingNumber = when (kind) {
            BarcodeKind.QR -> extractQrTrackingNumber(payload)
            else -> payload.trim().takeIf(::isValidTrackingNumber)
        }

        if (trackingNumber == null) {
            return ScanAssessment(
                null,
                null,
                true,
                "Keine eindeutig unterstützte Sendungsnummer erkannt. Bitte Etikett prüfen und manuell eingeben."
            )
        }

        // This is one confirmed sample, not a general 13-digit GLS rule.
        val exactGlsSample = kind == BarcodeKind.CODE_128 && trackingNumber == "8721335813708"
        return if (exactGlsSample) {
            ScanAssessment(
                trackingNumber,
                Carrier.GLS,
                true,
                "Exakter GLS-Beispieltreffer. Bitte GLS vor dem Speichern ausdrücklich bestätigen."
            )
        } else {
            ScanAssessment(
                trackingNumber,
                null,
                true,
                "Sendungsnummer erkannt. Paketdienst bitte manuell auswählen; keine unsichere Automatik."
            )
        }
    }

    private fun extractQrTrackingNumber(payload: String): String? {
        val query = runCatching { URI(payload).rawQuery }.getOrNull()
        if (!query.isNullOrBlank()) {
            query.split("&").forEach { part ->
                val pair = part.split("=", limit = 2)
                if (pair.size == 2 && pair[0].lowercase() in trackingKeys) {
                    val decoded = runCatching {
                        URLDecoder.decode(pair[1], StandardCharsets.UTF_8.name())
                    }.getOrNull()
                    if (decoded != null && isValidTrackingNumber(decoded)) return decoded
                }
            }
        }

        // Some partner QR codes contain simple key/value lines rather than a URL.
        payload.split(Regex("[\\r\\n;&]")).forEach { part ->
            val pair = part.split("=", ":", limit = 2)
            if (pair.size == 2 && pair[0].trim().lowercase() in trackingKeys) {
                val candidate = pair[1].trim()
                if (isValidTrackingNumber(candidate)) return candidate
            }
        }

        return payload.trim().takeIf(::isValidTrackingNumber)
    }
}
