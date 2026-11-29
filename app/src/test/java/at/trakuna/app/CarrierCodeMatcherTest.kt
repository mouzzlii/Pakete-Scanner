package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CarrierCodeMatcherTest {
    @Test fun recognizesObservedAlphanumericGlsCode() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("Z4EIOR5P"))
    }

    @Test fun recognizesSevenDigitGlsCodeBeginningWithEight() {
        assertEquals("GLS", CarrierCodeMatcher.suggest("8123456"))
    }

    @Test fun rejectsPreviouslyMisroutedNumericThirteenDigitCodeAsGls() {
        assertNull(CarrierCodeMatcher.suggest("8721335813708"))
    }

    @Test fun rejectsOtherNumericEightCharacterCodeAsGls() {
        assertNull(CarrierCodeMatcher.suggest("81234567"))
    }

    @Test fun recognizesKnownHermesBusinessCodeShape() {
        assertEquals("Hermes", CarrierCodeMatcher.suggest("1041606105947440140304"))
    }

    @Test fun recognizesUpsStandardCode() {
        assertEquals("UPS", CarrierCodeMatcher.suggest("1Z9999999999999999"))
    }

    @Test fun unknownCodesRequireManualPartnerSelection() {
        assertNull(CarrierCodeMatcher.suggest("123456789012345"))
    }
}
