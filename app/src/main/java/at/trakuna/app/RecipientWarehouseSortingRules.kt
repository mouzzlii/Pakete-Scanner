package at.trakuna.app

import java.text.Normalizer
import java.util.Locale

/**
 * Read-only projection used to organize parcels in the warehouse.
 *
 * recipientIdentityKey must be an opaque, previously verified identity key.
 * A surname is deliberately never used as a grouping key.
 */
data class WarehouseParcelForSorting(
    val parcelId: String,
    val recipientIdentityKey: String?,
    val recipientLastName: String?,
    val acceptedAtEpochMillis: Long?
)

data class RecipientParcelGroup(
    /** Opaque identity key, or a parcel-specific key when identity is unknown. */
    val identityKey: String,
    val recipientLastName: String,
    val identityConfirmed: Boolean,
    /** Oldest accepted parcel first; unknown dates are always last. */
    val parcels: List<WarehouseParcelForSorting>
)

object RecipientWarehouseSortingRules {
    private data class GroupKey(val value: String, val confirmed: Boolean, val parcelId: String? = null)

    /**
     * Groups only by a non-blank verified identity key. Unknown identities are
     * isolated per parcel, even when surnames happen to be equal.
     *
     * Group order is German-friendly surname order. Within each group, parcels
     * are ordered by acceptance time ascending, then parcel ID for stable ties.
     * The input list and parcel records are never modified.
     */
    fun groupAndSort(parcels: List<WarehouseParcelForSorting>): List<RecipientParcelGroup> {
        return parcels
            .groupBy { parcel ->
                val verifiedKey = parcel.recipientIdentityKey?.trim()?.takeIf { it.isNotEmpty() }
                if (verifiedKey != null) GroupKey(verifiedKey, confirmed = true)
                else GroupKey("UNMATCHED", confirmed = false, parcelId = parcel.parcelId)
            }
            .map { (groupKey, groupParcels) ->
                val lastName = groupParcels
                    .mapNotNull { it.recipientLastName?.trim()?.takeIf(String::isNotEmpty) }
                    .minWithOrNull(compareBy<String> { surnameSortKey(it) }.thenBy { it.lowercase(Locale.ROOT) })
                    .orEmpty()

                RecipientParcelGroup(
                    identityKey = if (groupKey.confirmed) groupKey.value else "UNMATCHED:${groupKey.parcelId}",
                    recipientLastName = lastName,
                    identityConfirmed = groupKey.confirmed,
                    parcels = groupParcels.sortedWith(
                        compareBy<WarehouseParcelForSorting> { it.acceptedAtEpochMillis == null }
                            .thenBy { it.acceptedAtEpochMillis ?: Long.MAX_VALUE }
                            .thenBy { it.parcelId }
                    )
                )
            }
            .sortedWith(
                compareBy<RecipientParcelGroup> {
                    if (it.recipientLastName.isBlank()) "\uFFFF" else surnameSortKey(it.recipientLastName)
                }
                    .thenBy { it.recipientLastName.lowercase(Locale.ROOT) }
                    .thenBy { it.identityKey }
            )
    }

    /** German phonebook-style handling for umlauts and ß, independent of device locale. */
    private fun surnameSortKey(value: String): String {
        val germanized = value.trim().lowercase(Locale.ROOT)
            .replace("ä", "ae")
            .replace("ö", "oe")
            .replace("ü", "ue")
            .replace("ß", "ss")
        return Normalizer.normalize(germanized, Normalizer.Form.NFD)
            .filterNot { Character.getType(it) == Character.NON_SPACING_MARK.toInt() }
    }
}
