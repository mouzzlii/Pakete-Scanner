package at.trakuna.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CarrierDetectorTest {
    @Test
    fun exactGlsSampleIsOnlyASuggestionForCode128() {
        val result = CarrierDetector.assess("8721335813708", BarcodeKind.CODE_128)
        assertEquals("8721335813708", result.trackingNumber)
        assertEquals(Carrier.GLS, result.suggestedCarrier)
        assertTrue(result.requiresConfirmation)
    }

    @Test
    fun thirteenDigitNumberIsNotGenericallyClassifiedAsGls() {
        val result = CarrierDetector.assess("1234567890123", BarcodeKind.CODE_128)
        assertNull(result.suggestedCarrier)
        assertTrue(result.requiresConfirmation)
    }

    @Test
    fun sameDigitsInQrAreNotAutomaticallyAssignedToGls() {
        val result = CarrierDetector.assess("8721335813708", BarcodeKind.QR)
        assertNull(result.suggestedCarrier)
        assertEquals("8721335813708", result.trackingNumber)
    }

    @Test
    fun qrUrlExtractsOnlyAnExplicitTrackingQueryParameter() {
        val result = CarrierDetector.assess(
            "https://example.invalid/parcel?trackingNumber=AB123456789",
            BarcodeKind.QR
        )
        assertEquals("AB123456789", result.trackingNumber)
        assertNull(result.suggestedCarrier)
    }

    @Test
    fun addressLikeOrAmbiguousQrContentIsRejected() {
        val result = CarrierDetector.assess(
            "Name=Max Mustermann;Address=Hauptstrasse 1;City=Vienna",
            BarcodeKind.QR
        )
        assertNull(result.trackingNumber)
        assertTrue(result.requiresConfirmation)
    }

    @Test
    fun oversizedPayloadIsRejectedWithoutReturningItsContents() {
        val result = CarrierDetector.assess("x".repeat(5000), BarcodeKind.QR)
        assertNull(result.trackingNumber)
        assertFalse(result.message.contains("x".repeat(50)))
    }
}

class ParcelWorkflowTest {
    private val parcel = ParcelRecord(
        id = "test-1",
        trackingNumber = "AB123456789",
        carrier = Carrier.DPD,
        workType = WorkType.CUSTOMER_ACCEPTANCE
    )

    @Test
    fun openParcelCanBeCompleted() {
        assertEquals(ParcelStatus.COMPLETED, ParcelWorkflow.complete(parcel)?.status)
    }

    @Test
    fun completedParcelCannotBeCompletedAgainOrCancelled() {
        val completed = parcel.copy(status = ParcelStatus.COMPLETED)
        assertNull(ParcelWorkflow.complete(completed))
        assertNull(ParcelWorkflow.cancel(completed))
    }

    @Test
    fun openParcelCanBeCancelled() {
        assertEquals(ParcelStatus.CANCELLED, ParcelWorkflow.cancel(parcel)?.status)
    }
}
