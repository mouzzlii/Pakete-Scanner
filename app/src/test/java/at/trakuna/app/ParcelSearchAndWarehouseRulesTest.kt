package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParcelSearchAndWarehouseRulesTest {
    private val parcel = ParcelEntry(
        id = "parcel-test-1",
        code = "1Z9999999999999999",
        carrier = "UPS"
    )

    @Test
    fun searchMatchesTrackingNumbersWithDifferentSpacingAndHyphens() {
        assertTrue(ParcelSearchRules.matches(parcel, "1Z 9999-9999 9999-9999"))
        assertTrue(ParcelSearchRules.matches(parcel, "99999999"))
    }

    @Test
    fun searchMatchesCarrierNamesAndWarehouseLocations() {
        assertTrue(ParcelSearchRules.matches(parcel, "ups"))
        assertTrue(ParcelSearchRules.matches(parcel, "A-03-Fach 2", "A-03-Fach 2"))
        assertFalse(ParcelSearchRules.matches(parcel, "A-04", "A-03-Fach 2"))
    }

    @Test
    fun blankSearchKeepsAllEntriesVisible() {
        assertTrue(ParcelSearchRules.matches(parcel, "   "))
    }

    @Test
    fun invalidOversizedOrControlCharacterSearchDoesNotMatchEverything() {
        assertFalse(ParcelSearchRules.matches(parcel, "X".repeat(161)))
        assertFalse(ParcelSearchRules.matches(parcel, "UPS\n"))
    }

    @Test
    fun warehouseLocationIsSanitizedAndLimitedToSixtyCharacters() {
        assertEquals("A-03-Fach 2", WarehouseRules.normalizeLocation(" A-03-Fach 2\t\n"))
        assertEquals(60, WarehouseRules.normalizeLocation("X".repeat(80)).length)
    }

    @Test
    fun warehouseStatusesAreExplicitAndStable() {
        assertEquals(listOf("EINGELAGERT", "ABHOLBEREIT", "ABGEHOLT"), WarehouseRules.statuses)
    }
}
