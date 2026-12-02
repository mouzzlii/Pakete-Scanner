package at.trakuna.app
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ParcelCodeNormalizerTest {
    @Test fun trimsWhitespaceAndSeparators() {
        assertEquals("1Z9999999999999999", ParcelCodeNormalizer.normalize("1z 9999-9999 9999-9999"))
    }

    @Test fun removesScannerSymbologyAndGs1Prefixes() {
        assertEquals("ABC123", ParcelCodeNormalizer.normalize("]C1ABC123"))
        assertEquals("ABC123", ParcelCodeNormalizer.normalize("]C0ABC123"))
        assertEquals("ABC123", ParcelCodeNormalizer.normalize("]D2ABC123"))
        assertEquals("ABC123", ParcelCodeNormalizer.normalize("(00)ABC123"))
        assertEquals("ABC123", ParcelCodeNormalizer.normalize("]C1(00)ABC123"))
        assertEquals("Z4EIOR5P", ParcelCodeNormalizer.normalize("]Q3Z4EIOR5P"))
        assertEquals("Z4EIOR5P", ParcelCodeNormalizer.normalize("]C0Z4EIOR5P"))
        assertEquals("Z4EIOR5P", ParcelCodeNormalizer.normalize("]A0Z4EIOR5P"))
        assertEquals("Z4EIOR5P", ParcelCodeNormalizer.normalize("]G0Z4EIOR5P"))
        assertEquals("Z4EIOR5P", ParcelCodeNormalizer.normalize("]F0Z4EIOR5P"))
        assertEquals("Z4EIOR5P", ParcelCodeNormalizer.normalize("]I0Z4EIOR5P"))
        assertEquals("Z4EIOR5P", ParcelCodeNormalizer.normalize("]d2Z4EIOR5P"))
        assertEquals("Z4EIOR5P", ParcelCodeNormalizer.normalize("]z0Z4EIOR5P"))
    }

    @Test fun enforcesFourKilobytesInUtf8Bytes() {
        assertEquals("", ParcelCodeNormalizer.normalize("ABC\n123"))
        assertEquals(CarrierCodeMatcher.MAX_RAW_PAYLOAD_BYTES,
            ParcelCodeNormalizer.normalize("A".repeat(CarrierCodeMatcher.MAX_RAW_PAYLOAD_BYTES)).length)
        assertEquals("", ParcelCodeNormalizer.normalize("A".repeat(CarrierCodeMatcher.MAX_RAW_PAYLOAD_BYTES + 1)))
        assertEquals("", ParcelCodeNormalizer.normalize("ä".repeat(2049)))
    }

    @Test fun duplicateIsDetectedAcrossTheWholeBatch() {
        val entries = listOf(ParcelEntry("1", "ABC123", "GLS"))
        assertTrue(ParcelBatchRules.alreadyCollected(entries, "ABC123"))
        assertFalse(ParcelBatchRules.alreadyCollected(entries, "XYZ789"))
    }

    @Test fun parcelsAreGroupedBySelectedPartner() {
        val entries = listOf(
            ParcelEntry("1", "A1", "GLS"),
            ParcelEntry("2", "B2", "Hermes"),
            ParcelEntry("3", "C3", "GLS")
        )
        val grouped = ParcelBatchRules.groupByPartner(entries)
        assertEquals(listOf("A1", "C3"), grouped["GLS"]?.map { it.code })
        assertEquals(listOf("B2"), grouped["Hermes"]?.map { it.code })
    }
}
