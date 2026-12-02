package at.trakuna.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class StandardLabelFormatTest {
    @Test fun exactTargetRatioFillsTheWholeLabel() {
        val fit = StandardLabelFormat.fit(283f, 425f)
        assertNotNull(fit)
        assertEquals(0f, fit!!.left, 0.001f)
        assertEquals(0f, fit.top, 0.001f)
        assertEquals(283f, fit.width, 0.001f)
        assertEquals(425f, fit.height, 0.001f)
    }

    @Test fun wideLabelIsLetterboxedWithoutCroppingOrDistortion() {
        val fit = StandardLabelFormat.fit(2f, 1f)!!
        assertEquals(283f, fit.width, 0.001f)
        assertEquals(141.5f, fit.height, 0.001f)
        assertEquals(141.75f, fit.top, 0.001f)
        assertEquals(0f, fit.left, 0.001f)
    }

    @Test fun tallLabelIsCenteredHorizontally() {
        val fit = StandardLabelFormat.fit(1f, 2f)!!
        assertEquals(212.5f, fit.width, 0.001f)
        assertEquals(425f, fit.height, 0.001f)
        assertEquals(35.25f, fit.left, 0.001f)
        assertEquals(0f, fit.top, 0.001f)
    }

    @Test fun onlyRecognized100By150MmMediaKeywordsAreAccepted() {
        assertEquals("oe_4x6", StandardLabelFormat.findSupportedMedia(listOf("iso_a4_210x297mm", "oe_4x6")))
        assertEquals("custom_100x150mm", StandardLabelFormat.findSupportedMedia(listOf("custom_100x150mm")))
        assertNull(StandardLabelFormat.findSupportedMedia(listOf("iso_a4_210x297mm", "iso_a6_105x148mm")))
        assertNull(StandardLabelFormat.findSupportedMedia(listOf("../4x6")))
    }

    @Test fun invalidDimensionsAreRejected() {
        assertNull(StandardLabelFormat.fit(0f, 100f))
        assertNull(StandardLabelFormat.fit(-1f, 100f))
        assertNull(StandardLabelFormat.fit(Float.NaN, 100f))
        assertNull(StandardLabelFormat.fit(Float.POSITIVE_INFINITY, 100f))
    }
}
