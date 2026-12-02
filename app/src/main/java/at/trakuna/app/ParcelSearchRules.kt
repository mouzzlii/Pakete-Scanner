package at.trakuna.app

import java.util.Locale

/** Safe, normalized search for the local parcel list. */
object ParcelSearchRules {
    private const val MAX_QUERY_BYTES = 120

    fun matches(parcel: ParcelEntry, rawQuery: String): Boolean {
        if (rawQuery.isBlank()) return true
        if (
            rawQuery.toByteArray(Charsets.UTF_8).size > MAX_QUERY_BYTES ||
            rawQuery.any { it.isISOControl() }
        ) return false

        val query = normalize(rawQuery)
        if (query.isBlank()) return false

        return normalize(parcel.code).contains(query) ||
            normalize(parcel.carrier).contains(query)
    }

    private fun normalize(value: String): String =
        value.trim()
            .uppercase(Locale.ROOT)
            .filterNot { it.isWhitespace() || it == '-' }
}