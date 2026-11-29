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

            // Observed GLS parcel formats: seven-digit IDs beginning with 8,
            // or eight-character IDs containing both letters and digits.
            // Longer numeric codes are intentionally not classified as GLS.
            Regex("^8[0-9]{6}$").matches(code) -> "GLS"
            code.length == 8 && code.any { it.isLetter() } && code.any { it.isDigit() } &&
                code.all { it.isLetterOrDigit() } -> "GLS"

            // Known Hermes business-label family sample: 104160 + 16 digits.
            // Kept as a suggestion only; partner can be corrected in the batch.
            Regex("^104160[0-9]{16}$").matches(code) -> "Hermes"

            else -> null
        }
    }
}
