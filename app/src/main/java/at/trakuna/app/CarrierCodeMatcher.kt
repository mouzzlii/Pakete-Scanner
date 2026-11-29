package at.trakuna.app

/**
 * Conservative barcode-to-carrier suggestions.
 *
 * A carrier is suggested automatically only when exactly one documented or
 * explicitly observed format matches. Overlapping formats stay unassigned.
 */
object CarrierCodeMatcher {
    fun candidates(raw: String): Set<String> {
        val code = ParcelCodeNormalizer.normalize(raw)
        if (code.isBlank()) return emptySet()

        val matches = linkedSetOf<String>()

        // UPS standard tracking number: 1Z + 16 alphanumeric characters.
        if (Regex("^1Z[A-Z0-9]{16}$").matches(code)) matches += "UPS"

        // GLS ShipIT: 8-character alphanumeric TrackID or 11/12-digit ParcelNumber.
        // Keep the 7-digit 8xxxxxx pattern only as an observed, provisional format
        // from the user's real parcel tests. Numeric-only 8-character values stay excluded.
        if (
            (code.length == 8 && code.any { it.isLetter() } && code.all { it.isLetterOrDigit() }) ||
            Regex("^[0-9]{11,12}$").matches(code) ||
            Regex("^8[0-9]{6}$").matches(code)
        ) {
            matches += "GLS"
        }

        // DPD and Hermes both use numeric formats that can overlap at 14 digits.
        // Do not guess which carrier owns a 14-digit number.
        if (Regex("^[0-9]{14}$").matches(code)) {
            matches += "DPD"
            matches += "Hermes"
        }

        // Observed Hermes business-label family from the user's test sample.
        if (Regex("^104160[0-9]{16}$").matches(code)) matches += "Hermes"

        // Austrian Post business-label IdentCode: 22 digits, partner ID 10,
        // final digit is Post's Modulo-10 (3/1) check digit.
        if (isAustrianPostIdentCode(code)) matches += "Österreichische Post"

        return matches
    }

    /** Returns a carrier only if the format points to exactly one provider. */
    fun suggest(raw: String): String? = candidates(raw).singleOrNull()

    private fun isAustrianPostIdentCode(code: String): Boolean {
        if (code.length != 22 || !code.startsWith("10") || !code.all(Char::isDigit)) return false

        val payload = code.dropLast(1)
        var sum = 0
        var weight = 3
        for (index in payload.lastIndex downTo 0) {
            sum += (payload[index] - '0') * weight
            weight = if (weight == 3) 1 else 3
        }
        val expectedCheckDigit = (10 - (sum % 10)) % 10
        return expectedCheckDigit == (code.last() - '0')
    }
}
