package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipientWarehouseMetadataCodecTest {
    @Test
    fun roundTripsUnicodeAndOptionalMetadata() {
        val records = listOf(
            RecipientWarehouseMetadata(
                parcelId = "parcel-1",
                recipientGroupId = "recipient-group-42",
                recipientLastName = "Müller-Öztürk",
                acceptedAtEpochMillis = 1_798_800_000_000L
            ),
            RecipientWarehouseMetadata(
                parcelId = "parcel-2",
                recipientGroupId = null,
                recipientLastName = null,
                acceptedAtEpochMillis = null
            )
        )

        val decoded = RecipientWarehouseMetadataCodec.decode(
            RecipientWarehouseMetadataCodec.encode(records)
        )

        assertEquals(records, decoded)
        assertNull(decoded.last().recipientGroupId)
        assertNull(decoded.last().acceptedAtEpochMillis)
    }

    @Test
    fun emptyFileMeansNoOptionalMetadata() {
        assertTrue(RecipientWarehouseMetadataCodec.decode("").isEmpty())
    }

    @Test
    fun codecOutputIsDeterministic() {
        val record = RecipientWarehouseMetadata("parcel-1", "group-1", "Schröder", 123L)
        assertEquals(
            RecipientWarehouseMetadataCodec.encode(listOf(record)),
            RecipientWarehouseMetadataCodec.encode(listOf(record))
        )
    }

    @Test
    fun rejectsUnknownFileVersionInsteadOfDroppingData() {
        expectFailure {
            RecipientWarehouseMetadataCodec.decode("#TRAKUNA-RECIPIENT-METADATA\t2")
        }
    }

    @Test
    fun rejectsMalformedRows() {
        expectFailure {
            RecipientWarehouseMetadataCodec.decode(
                "#TRAKUNA-RECIPIENT-METADATA\t1\n70617263656c2d31\t-\tzz\t100"
            )
        }
    }

    @Test
    fun rejectsDuplicateParcelIds() {
        val duplicate = listOf(
            RecipientWarehouseMetadata("same", "group-a", "Muster", 1L),
            RecipientWarehouseMetadata("same", "group-b", "Muster", 2L)
        )
        expectFailure { RecipientWarehouseMetadataCodec.encode(duplicate) }
    }

    @Test
    fun rejectsNegativeAcceptanceTimestamps() {
        expectFailure {
            RecipientWarehouseMetadataCodec.encode(
                listOf(RecipientWarehouseMetadata("parcel-1", null, null, -1L))
            )
        }
    }

    @Test
    fun sortingProjectionUsesOnlyExplicitGroupIdentity() {
        val known = RecipientWarehouseMetadata("a", "group-a", "Mayer", 100L).toSortingParcel()
        val unknown = RecipientWarehouseMetadata("b", null, "Mayer", 200L).toSortingParcel()

        val groups = RecipientWarehouseSortingRules.groupAndSort(listOf(known, unknown))

        assertEquals(2, groups.size)
        assertEquals(1, groups.count { it.identityConfirmed })
        assertEquals(setOf("a", "b"), groups.flatMap { it.parcels }.map { it.parcelId }.toSet())
    }

    private fun expectFailure(block: () -> Unit) {
        try {
            block()
            throw AssertionError("Expected validation to fail")
        } catch (_: IllegalArgumentException) {
            // Expected.
        } catch (_: java.nio.charset.CharacterCodingException) {
            // Invalid UTF-8 is rejected as well.
        }
    }
}
