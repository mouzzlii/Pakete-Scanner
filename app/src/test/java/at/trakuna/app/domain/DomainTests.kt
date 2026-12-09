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
    fun officialAustrianShipItPrimary2dSuggestsGlsOnlyAfterFullSevenFieldMatch() {
        val payload = "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001 "
        val result = CarrierDetector.assess(payload, BarcodeKind.QR)

        assertEquals("TEST5678", result.trackingNumber)
        assertEquals(Carrier.GLS, result.suggestedCarrier)
        assertTrue(result.requiresConfirmation)
        assertTrue(result.message.contains("ausdrücklich bestätigen"))
    }

    @Test
    fun austrianShipItPrimary2dSupportsTabsAndMatchingQrScannerAimPrefix() {
        val payload = "]Q3AAT\t520AT\t3201234567890040rrd554\tTEST5678AA\t0\t04018970\t02320001001"
        val result = CarrierDetector.assess(payload, BarcodeKind.QR)

        assertEquals("TEST5678", result.trackingNumber)
        assertEquals(Carrier.GLS, result.suggestedCarrier)
        assertTrue(result.requiresConfirmation)
    }

    @Test
    fun shipItPrimary2dAimPrefixesMustMatchDetectedSymbology() {
        val payload = "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001"
        val samples = listOf(
            BarcodeKind.QR to "]Q3",
            BarcodeKind.DATA_MATRIX to "]d2",
            BarcodeKind.PDF_417 to "]L0",
            BarcodeKind.AZTEC to "]z0"
        )

        for ((kind, prefix) in samples) {
            val result = CarrierDetector.assess(prefix + payload, kind)
            assertEquals("Wrong TrackID for $kind", "TEST5678", result.trackingNumber)
            assertEquals("Wrong carrier for $kind", Carrier.GLS, result.suggestedCarrier)
            assertTrue(result.requiresConfirmation)
        }

        val mismatched = CarrierDetector.assess("]Q3" + payload, BarcodeKind.DATA_MATRIX)
        assertNull(mismatched.trackingNumber)
        assertNull(mismatched.suggestedCarrier)
    }


    @Test
    fun foreignShipItCountryMarkerIsNotTreatedAsAustrianGlsMatrix() {
        val payload = "ADE 777DE 7771234567890 1234567890 TEST1234AA 3esa123465760 02320001001 "
        val result = CarrierDetector.assess(payload, BarcodeKind.QR)

        assertNull(result.trackingNumber)
        assertNull(result.suggestedCarrier)
    }

    @Test
    fun incompleteOrMalformedAustrianShipItMatrixIsNotAssigned() {
        val incomplete = "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970"
        val badTrackId = "AAT 520AT 3201234567890040rrd554 TEST5678AB 0 04018970 02320001001"
        val extraField = "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001 1"

        for (payload in listOf(incomplete, badTrackId, extraField)) {
            val result = CarrierDetector.assess(payload, BarcodeKind.QR)
            assertNull(result.trackingNumber)
            assertNull(result.suggestedCarrier)
            assertTrue(result.requiresConfirmation)
        }
    }

    @Test
    fun fullPrimary2dMatrixIsNotGuessedFromCode128Text() {
        val payload = "AAT 520AT 3201234567890040rrd554 TEST5678AA 0 04018970 02320001001"
        val result = CarrierDetector.assess(payload, BarcodeKind.CODE_128)

        assertNull(result.suggestedCarrier)
        assertTrue(result.requiresConfirmation)
    }

    @Test
    fun officialGlsShipItPrimary1dParcelNumberIsOnlyAConfirmationRequiredHint() {
        // GLS ShipIT REST sample: Primary1D = 206200100109.
        val result = CarrierDetector.assess("206200100109", BarcodeKind.CODE_128)

        assertEquals("206200100109", result.trackingNumber)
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
    fun conflictingQrTrackingParametersAreRejected() {
        val result = CarrierDetector.assess(
            "https://example.invalid/parcel?tracking=AB123456789&trackingNumber=CD987654321",
            BarcodeKind.QR
        )
        assertNull(result.trackingNumber)
    }

    @Test
    fun unsupportedQrUrlSchemesAreRejected() {
        val result = CarrierDetector.assess("ftp://example.invalid/parcel?tracking=AB123456789", BarcodeKind.QR)
        assertNull(result.trackingNumber)
    }

    @Test
    fun knownScannerAIMPrefixIsRemovedWithoutChangingTheNumber() {
        val result = CarrierDetector.assess("]C18721335813708", BarcodeKind.CODE_128)
        assertEquals("8721335813708", result.trackingNumber)
        assertEquals(Carrier.GLS, result.suggestedCarrier)
    }

    @Test
    fun officialDpdCode128BarcodeExtractsTheFourteenCharacterTrackingNumber() {
        // DPD Parcel Label Specification 2.4.1: tag + postcode + parcel number + service + country.
        val result = CarrierDetector.assess("%005432155550001234567101826", BarcodeKind.CODE_128)

        assertEquals("55550001234567", result.trackingNumber)
        assertEquals(Carrier.DPD, result.suggestedCarrier)
        assertTrue(result.requiresConfirmation)
    }

    @Test
    fun dpdRelabelWithoutIdentificationTagIsParsedFromExactTwentySevenCharacterLayout() {
        val result = CarrierDetector.assess("005432155550001234567101826", BarcodeKind.CODE_128)

        assertEquals("55550001234567", result.trackingNumber)
        assertEquals(Carrier.DPD, result.suggestedCarrier)
        assertTrue(result.requiresConfirmation)
    }

    @Test
    fun dpdCode128AIMPrefixAndWhitespaceAreNormalizedBeforeParsing() {
        val result = CarrierDetector.assess("]C0%0054321 55550001234567 101 826", BarcodeKind.CODE_128)

        assertEquals("55550001234567", result.trackingNumber)
        assertEquals(Carrier.DPD, result.suggestedCarrier)
        assertTrue(result.requiresConfirmation)
    }

    @Test
    fun malformedDpdCode128FieldLayoutIsNotAssignedToDpd() {
        val invalidService = CarrierDetector.assess("%005432155550001234567A01826", BarcodeKind.CODE_128)
        val invalidCountry = CarrierDetector.assess("%0054321555500012345671018A6", BarcodeKind.CODE_128)

        assertNull(invalidService.suggestedCarrier)
        assertNull(invalidCountry.suggestedCarrier)
    }

    @Test
    fun knownUpsFormatIsOnlyAConfirmationRequiredHint() {
        val result = CarrierDetector.assess("1Z999AA10123456784", BarcodeKind.CODE_128)
        assertEquals(Carrier.UPS, result.suggestedCarrier)
        assertTrue(result.requiresConfirmation)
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
        workType = WorkType.CUSTOMER_ACCEPTANCE,
        createdAt = 10L,
        updatedAt = 10L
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
        assertEquals(ParcelStatus.CANCELLED, ParcelWorkflow.cancel(parcel, 20L)?.status)
    }

    @Test
    fun activeParcelCannotBeArchived() {
        assertNull(ParcelWorkflow.archive(parcel, 30L))
    }

    @Test
    fun onlyTerminalParcelCanBeArchivedThenRestored() {
        val completed = ParcelWorkflow.complete(parcel, 20L)!!
        val archived = ParcelWorkflow.archive(completed, 30L)!!
        assertEquals(30L, archived.archivedAt)
        assertTrue(ParcelWorkflow.canPermanentlyDelete(archived))
        val restored = ParcelWorkflow.restore(archived, 40L)!!
        assertEquals(null, restored.archivedAt)
        assertEquals(ParcelStatus.COMPLETED, restored.status)
        assertFalse(ParcelWorkflow.canPermanentlyDelete(restored))
        assertEquals(ParcelEventType.RESTORED, restored.history.last().type)
    }


    @Test
    fun customerPickupOnlyCompletesCourierAcceptedParcelAndRecordsReason() {
        val courierParcel = parcel.copy(workType = WorkType.COURIER_ACCEPTANCE)
        val pickedUp = ParcelWorkflow.confirmCustomerPickup(courierParcel, 20L)
        assertEquals(ParcelStatus.COMPLETED, pickedUp?.status)
        assertEquals(ParcelEventType.CUSTOMER_PICKUP_CONFIRMED, pickedUp?.history?.last()?.type)
        assertNull(ParcelWorkflow.confirmCustomerPickup(parcel, 20L))
    }

    @Test
    fun courierHandoverOnlyCompletesEligibleOutboundParcelAndRecordsReason() {
        val handedOver = ParcelWorkflow.confirmCourierHandover(parcel, 20L)
        assertEquals(ParcelStatus.COMPLETED, handedOver?.status)
        assertEquals(ParcelEventType.COURIER_HANDOVER_CONFIRMED, handedOver?.history?.last()?.type)

        val returnParcel = parcel.copy(workType = WorkType.CUSTOMER_RETURN)
        assertEquals(
            ParcelEventType.COURIER_HANDOVER_CONFIRMED,
            ParcelWorkflow.confirmCourierHandover(returnParcel, 20L)?.history?.last()?.type
        )
        val courierInbound = parcel.copy(workType = WorkType.COURIER_ACCEPTANCE)
        assertNull(ParcelWorkflow.confirmCourierHandover(courierInbound, 20L))
    }

    @Test
    fun workflowRefusesToDiscardOldAuditEventsAtCapacity() {
        val fullHistory = parcel.copy(
            history = listOf(parcel.history.first()) + (1..99).map {
                ParcelEvent(10L, ParcelEventType.RESTORED)
            }
        )
        assertNull(ParcelWorkflow.archive(fullHistory, 20L))
        assertNull(ParcelWorkflow.complete(fullHistory, 20L))
    }

    @Test
    fun terminalParcelCannotBeCompletedOrCancelledAgain() {
        val completed = ParcelWorkflow.complete(parcel, 20L)!!
        assertNull(ParcelWorkflow.complete(completed, 30L))
        assertNull(ParcelWorkflow.cancel(completed, 30L))
    }

    @Test
    fun newRecordsMustStartAsPristineOpenTasks() {
        assertTrue(ParcelWorkflow.isNewRecord(parcel))
        assertFalse(ParcelWorkflow.isNewRecord(ParcelWorkflow.complete(parcel, 20L)!!))
        assertFalse(ParcelWorkflow.isNewRecord(parcel.copy(workType = WorkType.CUSTOMER_QR)))
        assertFalse(ParcelWorkflow.isNewRecord(parcel.copy(workType = WorkType.CUSTOMER_PICKUP)))
        assertFalse(ParcelWorkflow.isNewRecord(parcel.copy(workType = WorkType.COURIER_HANDOVER)))
        assertFalse(ParcelWorkflow.isNewRecord(parcel.copy(updatedAt = 11L)))
    }

    @Test
    fun onlyOneAppendOnlyLegalTransitionCanFollowLatestState() {
        val completed = ParcelWorkflow.complete(parcel, 20L)!!
        assertTrue(ParcelWorkflow.isAllowedSuccessor(parcel, completed))
        assertFalse(ParcelWorkflow.isAllowedSuccessor(completed, completed))
        assertFalse(ParcelWorkflow.isAllowedSuccessor(parcel, completed.copy(history = completed.history.dropLast(1))))
    }

    @Test
    fun staleConflictingTransitionCannotOverwriteCompletedParcel() {
        val completed = ParcelWorkflow.complete(parcel, 20L)!!
        val staleCancellation = ParcelWorkflow.cancel(parcel, 21L)!!
        assertFalse(ParcelWorkflow.isAllowedSuccessor(completed, staleCancellation))
    }

    @Test
    fun transitionCannotChangeParcelIdentityOrCarrier() {
        val completed = ParcelWorkflow.complete(parcel, 20L)!!
        assertFalse(ParcelWorkflow.isAllowedSuccessor(parcel, completed.copy(carrier = Carrier.GLS)))
        assertFalse(ParcelWorkflow.isAllowedSuccessor(parcel, completed.copy(trackingNumber = "CD987654321")))
        assertFalse(ParcelWorkflow.isAllowedSuccessor(parcel, completed.copy(workType = WorkType.CUSTOMER_RETURN)))
    }

    @Test
    fun pickupAndHandoverRequireTheirMatchingOriginalWorkflows() {
        val courierInbound = parcel.copy(workType = WorkType.COURIER_ACCEPTANCE)
        val customerPickup = ParcelWorkflow.confirmCustomerPickup(courierInbound, 20L)!!
        assertTrue(ParcelWorkflow.isAllowedSuccessor(courierInbound, customerPickup))
        assertFalse(ParcelWorkflow.isAllowedSuccessor(parcel, customerPickup))

        val handedOver = ParcelWorkflow.confirmCourierHandover(parcel, 20L)!!
        assertTrue(ParcelWorkflow.isAllowedSuccessor(parcel, handedOver))
        assertFalse(ParcelWorkflow.isAllowedSuccessor(courierInbound, handedOver))
    }
}
