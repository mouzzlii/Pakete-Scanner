package at.trakuna.app

import java.util.Locale

/**
 * Conservative barcode-to-carrier heuristics.
 *
 * Format matches are candidates, not proof of carrier ownership. Known
 * provider-specific formats are evaluated before the GLS TrackID fallback.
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

    /**
     * Extracts the printed GLS TrackID (8 characters, letters AND digits).
     * Numeric parcel numbers such as 8xxxxxxxxxxx are deliberately not
     * substituted for the TrackID when a label contains multiple identifiers.
     */
    fun extractGlsTrackId(raw: String): String? {
        val cleaned = raw.trim().uppercase(Locale.ROOT)
            .removePrefix("]C1").removePrefix("]C0").removePrefix("]D2")
        fun isTrackId(candidate: String): Boolean =
            candidate.length == 8 &&
                candidate.any(Char::isLetter) &&
                candidate.any(Char::isDigit)

        // Prefer a value explicitly associated with the printed Track-ID caption.
        val labelledCandidates = Regex(
            """(?:GLS\s*)?(?:TRACK[\s_-]*ID|TRACKING[\s_-]*ID)\s*[:#=-]?\s*([A-Z0-9]{8})(?![A-Z0-9])"""
        ).findAll(cleaned)
            .map { it.groupValues[1] }
            .distinct()
            .toList()
        if (labelledCandidates.isNotEmpty()) {
            // A labelled field is authoritative only when it is valid and unique.
            // Never fall back to another nearby code if the label itself is ambiguous.
            return labelledCandidates.singleOrNull()?.takeIf(::isTrackId)
        }

        // Several plausible references are ambiguous: never choose the first.
        val candidates = Regex("""(?<![A-Z0-9])[A-Z0-9]{8}(?![A-Z0-9])""")
            .findAll(cleaned)
            .map { it.value }
            .filter(::isTrackId)
            .distinct()
            .toList()
        return candidates.singleOrNull()
    }

    /**
     * A format match alone is only a candidate. Automatic portal handoff is
     * allowed only when the scanned payload itself explicitly names the
     * carrier; bare tracking-number patterns require the operator to confirm.
     */
    fun isExplicitlyIdentified(raw: String, provider: String): Boolean {
        val value = raw.trim().uppercase(Locale.ROOT)
        return when (provider) {
            "GLS / YourGLS" -> value.contains("GLS") && extractGlsTrackId(raw) != null
            "Hermes Geschäftskundenbereich" -> value.contains("HERMES")
            "DPD Business" -> value.contains("DPD")
            "UPS Business / My Choice for Business" -> value.contains("UPS")
            "DHL Geschäftskunden / MyDHL+" -> value.contains("DHL")
            "Österreichische Post Geschäftskunden" ->
                value.contains("ÖSTERREICHISCHE POST") || value.contains("AUSTRIAN POST")
            else -> false
        }
    }

    fun detect(raw: String): String? {
        val value = raw.trim().uppercase(Locale.ROOT)
        val compact = normalize(value)
        val glsTrackId = extractGlsTrackId(raw)
        return when {
            // Carrier text is only enough to identify GLS if the actual
            // alphanumeric TrackID is present; numeric label/barcode IDs
            // must not be mistaken for the TrackID.
            value.contains("GLS") && glsTrackId != null -> "GLS / YourGLS"
            value.contains("HERMES") -> "Hermes Geschäftskundenbereich"
            value.contains("DPD") -> "DPD Business"
            value.contains("UPS") -> "UPS Business / My Choice for Business"
            value.contains("DHL") -> "DHL Geschäftskunden / MyDHL+"
            value.contains("POST") -> "Österreichische Post Geschäftskunden"
            Regex("""^104\d{19}$""").matches(compact) -> "Hermes Geschäftskundenbereich"
            Regex("""^P\d{12}$""").matches(compact) -> "DPD Business"
            Regex("""^\d{14}$""").matches(compact) -> "DPD Business"
            Regex("""^1Z[A-Z0-9]{16}$""").matches(compact) -> "UPS Business / My Choice for Business"
            Regex("""^JD\d{18}$""").matches(compact) -> "DHL Geschäftskunden / MyDHL+"
            Regex("""^10\d{20}$""").matches(compact) -> "Österreichische Post Geschäftskunden"
            Regex("""^[A-Z]{2}\d{9}AT$""").matches(compact) -> "Österreichische Post Geschäftskunden"
            glsTrackId != null -> "GLS / YourGLS"
            else -> null
        }
    }
}
