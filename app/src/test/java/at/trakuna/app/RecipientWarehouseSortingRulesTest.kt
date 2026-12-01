package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecipientWarehouseSortingRulesTest {
    private fun parcel(
        id: String,
        identity: String?,
        surname: String?,
        acceptedAt: Long?
    ) = WarehouseParcelForSorting(id, identity, surname, acceptedAt)

    @Test
    fun parcelsForSameVerifiedRecipientAcrossDifferentDaysStayTogetherAndChronological() {
        val result = RecipientWarehouseSortingRules.groupAndSort(
            listOf(
                parcel("newer", "recipient-42", "Müller", 200L),
                parcel("older", "recipient-42", "Müller", 100L)
            )
        )

        assertEquals(1, result.size)
        assertEquals(listOf("older", "newer"), result.single().parcels.map { it.parcelId })
        assertTrue(result.single().identityConfirmed)
        assertFalse(result.single().recipientNameConflict)
    }

    @Test
    fun equalSurnamesDoNotMergeDifferentVerifiedRecipients() {
        val result = RecipientWarehouseSortingRules.groupAndSort(
            listOf(
                parcel("a", "identity-a", "Huber", 100L),
                parcel("b", "identity-b", "Huber", 200L)
            )
        )

        assertEquals(2, result.size)
        assertEquals(setOf("identity-a", "identity-b"), result.mapNotNull { it.identityKey }.toSet())
    }

    @Test
    fun unknownIdentityNeverMergesEvenWhenSurnamesMatch() {
        val result = RecipientWarehouseSortingRules.groupAndSort(
            listOf(
                parcel("a", null, "Mayer", 100L),
                parcel("b", "   ", "Mayer", 200L)
            )
        )

        assertEquals(2, result.size)
        assertTrue(result.all { !it.identityConfirmed })
        assertTrue(result.all { it.identityKey == null })
        assertEquals(setOf("a", "b"), result.flatMap { it.parcels }.map { it.parcelId }.toSet())
    }

    @Test
    fun unknownIdentityRecordsRemainSeparateEvenWhenParcelIdsAreDuplicated() {
        val result = RecipientWarehouseSortingRules.groupAndSort(
            listOf(
                parcel("duplicate", null, "Mayer", 100L),
                parcel("duplicate", null, "Mayer", 200L)
            )
        )

        assertEquals(2, result.size)
        assertTrue(result.all { it.identityKey == null })
        assertTrue(result.all { !it.identityConfirmed })
    }

    @Test
    fun conflictingSurnamesForOneVerifiedIdentityAreFlaggedAndNotArbitrarilyDisplayed() {
        val result = RecipientWarehouseSortingRules.groupAndSort(
            listOf(
                parcel("a", "recipient-42", "Müller", 100L),
                parcel("b", "recipient-42", "Huber", 200L)
            )
        )

        assertEquals(1, result.size)
        assertTrue(result.single().identityConfirmed)
        assertTrue(result.single().recipientNameConflict)
        assertEquals("", result.single().recipientLastName)
        assertEquals(2, result.single().parcels.size)
    }

    @Test
    fun recipientGroupsUseGermanSurnameOrder() {
        val result = RecipientWarehouseSortingRules.groupAndSort(
            listOf(
                parcel("m", "m", "Müller", 1L),
                parcel("b", "b", "Bäcker", 1L),
                parcel("h", "h", "Huber", 1L)
            )
        )

        assertEquals(listOf("Bäcker", "Huber", "Müller"), result.map { it.recipientLastName })
    }

    @Test
    fun unknownDatesComeLastAndTiesAreStableByParcelId() {
        val result = RecipientWarehouseSortingRules.groupAndSort(
            listOf(
                parcel("z", "r", "Schmidt", null),
                parcel("b", "r", "Schmidt", 100L),
                parcel("a", "r", "Schmidt", 100L),
                parcel("c", "r", "Schmidt", null)
            )
        )

        assertEquals(listOf("a", "b", "c", "z"), result.single().parcels.map { it.parcelId })
    }

    @Test
    fun blankSurnameGroupsArePlacedAfterNamedGroups() {
        val result = RecipientWarehouseSortingRules.groupAndSort(
            listOf(
                parcel("unknown-name", "x", " ", 1L),
                parcel("named", "y", "Aigner", 1L)
            )
        )

        assertEquals("Aigner", result.first().recipientLastName)
        assertFalse(result.last().recipientLastName.isNotBlank())
    }

    @Test
    fun verifiedIdentityCannotCollideWithUnverifiedParcelGroup() {
        val result = RecipientWarehouseSortingRules.groupAndSort(
            listOf(
                parcel("same-id", "UNMATCHED:same-id", "Muster", 1L),
                parcel("same-id", null, "Muster", 2L)
            )
        )

        assertEquals(2, result.size)
        assertEquals(1, result.count { it.identityConfirmed })
        assertEquals(1, result.count { it.identityKey == null })
        assertNull(result.single { !it.identityConfirmed }.identityKey)
    }
}
