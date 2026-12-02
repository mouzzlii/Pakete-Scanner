package at.trakuna.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParcelSearchRulesTest {
    private val parcel = ParcelEntry("1", "31220879741", "GLS")
    private val postParcel = ParcelEntry("2", "1012345123456780110103", "Österreichische Post")

    @Test
    fun findsTrackingNumberWithDifferentSpacingAndHyphens() {
        assertTrue(ParcelSearchRules.matches(parcel, "3122 087-9741"))
        assertTrue(ParcelSearchRules.matches(parcel, "31220879741"))
    }

    @Test
    fun findsProviderNamesWithoutCaseSensitivity() {
        assertTrue(ParcelSearchRules.matches(parcel, "gls"))
        assertTrue(ParcelSearchRules.matches(postParcel, "österreichische post"))
    }

    @Test
    fun blankQueryShowsAllEntries() {
        assertTrue(ParcelSearchRules.matches(parcel, "   "))
    }

    @Test
    fun invalidOrExcessivelyLongQueriesDoNotMatchEverything() {
        assertFalse(ParcelSearchRules.matches(parcel, "A".repeat(121)))
        assertFalse(ParcelSearchRules.matches(parcel, "GLS\n"))
        assertFalse(ParcelSearchRules.matches(parcel, "---"))
    }

    @Test
    fun unknownQueryDoesNotMatch() {
        assertFalse(ParcelSearchRules.matches(parcel, "HERMES"))
    }
}