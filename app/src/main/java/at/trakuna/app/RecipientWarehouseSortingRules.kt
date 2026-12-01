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
    /** Empty when source records disagree about the recipient surname. */
    val recipientLastName: String,
    val identityConfirmed: Boolean,
    /** True when one verified identity key has conflicting surname values. */
    val recipientNameConflict: Boolean,
    /** Oldest accepted parcel first; unknown dates are always last. */
    val parcels: List<WarehouseParcelForSorting>
)

object RecipientWarehouseSortingRules {
    private data class GroupKey(
        val value: String,
        val confirmed: Boolean,
        val unmatchedIndex: Int? = null
    )

    /**
     * Groups only by a non-blank verified identity key. Unknown identities are
     * isolated per input record, even when surnames or parcel IDs happen to match.
     *
     * Group order is German-friendly surname order. A conflicting surname is
     * deliberately hidden and sorted last rather than choosing an arbitrary name.
     * Within each group, parcels are ordered by acceptance time ascending, then
     * parcel ID for stable ties. The input list and parcel records are never modified.
     */
    fun groupAndSort(parcels: List<WarehouseParcelForSorting>): List<RecipientParcelGroup> {
        val keyedParcels = parcels.mapIndexed { index, parcel ->
            val verifiedKey = parcel.recipientIdentityKey?.trim()?.takeIf { it.isNotEmpty() }
            val key = if (verifiedKey != null) {
                GroupKey(verifiedKey, confirmed = true)
            } else {
                GroupKey("UNMATCHED", confirmed = false, unmatchedIndex = index)
            }
            key to parcel
        }

        return keyedParcels
            .groupBy(keySelector = { it.first }, valueTransform = { it.second })
            .map { (groupKey, groupParcels) ->
                val surnames = groupParcels
                    .mapNotNull { it.recipientLastName?.trim()?.takeIf(String::isNotEmpty) }
                    .distinctBy { it.lowercase(Locale.ROOT) }
                val nameConflict = surnames.size > 1
                val lastName = if (nameConflict) "" else surnames.firstOrNull().orEmpty()

                RecipientParcelGroup(
                    identityKey = if (groupKey.confirmed) {
                        groupKey.value
                    } else {
                        "UNMATCHED:${groupKey.unmatchedIndex}:${groupParcels.first().parcelId}"
                    },
                    recipientLastName = lastName,
                    identityConfirmed = groupKey.confirmed,
                    recipientNameConflict = nameConflict,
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
