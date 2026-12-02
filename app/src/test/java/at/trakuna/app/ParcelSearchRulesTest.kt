package at.trakuna.app

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParcelSearchRulesTest {
    private val gls = ParcelEntry("1", "31220879741", "GLS")
    private val post = ParcelEntry("2", "1012345123456780110103", "Österreichische Post")

    @Test
    fun findsTrackingNumbersWithDifferentSpacingAndHyphens() {
        assertTrue(ParcelSearchRules.matches(gls, "3122 087-9741"))
        assertTrue(ParcelSearchRules.matches(gls, "31220879741"))
    }

    @Test
    fun findsProviderNamesWithoutCaseSensitivity() {
        assertTrue(ParcelSearchRules.matches(gls, "gls"))
        assertTrue(ParcelSearchRules.matches(post, "österreichische post"))
    }

    @Test
    fun blankQueryShowsAllEntries() {
        assertTrue(ParcelSearchRules.matches(gls, "   "))
    }

    @Test
    fun invalidOrExcessivelyLongQueriesDoNotMatch() {
        assertFalse(ParcelSearchRules.matches(gls, "A".repeat(121)))
        assertFalse(ParcelSearchRules.matches(gls, "GLS\n"))
        assertFalse(ParcelSearchRules.matches(gls, "---"))
    }

    @Test
    fun unknownProviderQueryDoesNotMatch() {
        assertFalse(ParcelSearchRules.matches(gls, "HERMES"))
    }
}