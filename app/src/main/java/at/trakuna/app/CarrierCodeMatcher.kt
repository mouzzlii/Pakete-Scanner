package at.trakuna.app

/**
 * Conservative barcode-to-carrier suggestions.
 *
 * A match is only a preselection: the operator must still review the batch
 * and explicitly confirm before any partner portal is opened.
 */
object CarrierCodeMatcher {
    fun suggest(raw: String): String? {
        val code = ParcelCodeNormalizer.normalize(raw)
        if (code.isBlank()) return null

        return when {
            // UPS standard 1Z format: 18 alphanumeric characters.
            Regex("^1Z[A-Z0-9]{16}$").matches(code) -> "UPS"

            // Observed GLS parcel ID shape: eight characters with letters and digits.
            // Numeric-only 8xxxxx codes are deliberately not accepted as GLS.
            code.length == 8 && code.any { it.isLetter() } && code.any { it.isDigit() } &&
                code.all { it.isLetterOrDigit() } -> "GLS"

            // Known Hermes business-label family sample: 104160 + 16 digits.
            // Kept as a suggestion only; partner can be corrected in the batch.
            Regex("^104160[0-9]{16}$").matches(code) -> "Hermes"

            else -> null
        }
    }
}
