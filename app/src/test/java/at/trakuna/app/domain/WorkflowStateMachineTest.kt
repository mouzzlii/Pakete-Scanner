package at.trakuna.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkflowStateMachineTest {
    private fun workflow(type: WorkflowType, status: WorkflowStatus) = WorkflowInstance(
        id = "wf-1", type = type, status = status, parcelIds = listOf("parcel-1"),
        createdAtEpochMillis = 100L
    )

    @Test fun shipmentFromQrRequiresLabelBeforeAcceptance() {
        assertTrue(WorkflowStateMachine.canTransition(WorkflowType.SHIPMENT_CREATE_FROM_QR, WorkflowStatus.SUBMITTED, WorkflowStatus.LABEL_RECEIVED))
        assertFalse(WorkflowStateMachine.canTransition(WorkflowType.SHIPMENT_CREATE_FROM_QR, WorkflowStatus.SUBMITTED, WorkflowStatus.ACCEPTED))
    }

    @Test fun pickupCannotBeHandedOverBeforeAuthorization() {
        assertFalse(WorkflowStateMachine.canTransition(WorkflowType.PARCEL_PICKUP, WorkflowStatus.PICKUP_PENDING, WorkflowStatus.HANDED_TO_CUSTOMER))
        assertTrue(WorkflowStateMachine.canTransition(WorkflowType.PARCEL_PICKUP, WorkflowStatus.AUTHORIZED, WorkflowStatus.HANDED_TO_CUSTOMER))
    }

    @Test fun customerReturnMustBeReviewedBeforeAcceptance() {
        assertTrue(WorkflowStateMachine.canTransition(WorkflowType.CUSTOMER_RETURN, WorkflowStatus.SCANNED, WorkflowStatus.NEEDS_REVIEW))
        assertTrue(WorkflowStateMachine.canTransition(WorkflowType.CUSTOMER_RETURN, WorkflowStatus.READY, WorkflowStatus.ACCEPTED))
        assertFalse(WorkflowStateMachine.canTransition(WorkflowType.CUSTOMER_RETURN, WorkflowStatus.SCANNED, WorkflowStatus.ACCEPTED))
    }

    @Test fun carrierCollectionRequiresHandoverReady() {
        assertFalse(WorkflowStateMachine.canTransition(WorkflowType.CARRIER_COLLECTION, WorkflowStatus.READY, WorkflowStatus.HANDED_TO_CARRIER))
        assertTrue(WorkflowStateMachine.canTransition(WorkflowType.CARRIER_COLLECTION, WorkflowStatus.HANDOVER_READY, WorkflowStatus.HANDED_TO_CARRIER))
    }

    @Test fun shipmentCannotBeAcceptedUntilPrintIsConfirmed() {
        assertTrue(WorkflowStateMachine.canTransition(WorkflowType.SHIPMENT_CREATE_FROM_QR, WorkflowStatus.PRINT_SUBMITTED, WorkflowStatus.PRINT_CONFIRMED))
        assertFalse(WorkflowStateMachine.canTransition(WorkflowType.SHIPMENT_CREATE_FROM_QR, WorkflowStatus.PRINT_SUBMITTED, WorkflowStatus.ACCEPTED))
        assertTrue(WorkflowStateMachine.canTransition(WorkflowType.SHIPMENT_CREATE_AT_COUNTER, WorkflowStatus.PRINT_CONFIRMED, WorkflowStatus.ACCEPTED))
    }

    @Test fun terminalStatesCannotBeReopened() {
        assertTrue(WorkflowStateMachine.canTransition(WorkflowType.SHIPMENT_ACCEPT, WorkflowStatus.READY, WorkflowStatus.FAILED))
        assertFalse(WorkflowStateMachine.canTransition(WorkflowType.SHIPMENT_ACCEPT, WorkflowStatus.FAILED, WorkflowStatus.READY))
    }

    @Test fun initialStatusIsDefinedForEveryWorkflow() {
        assertEquals(WorkflowStatus.SCANNED, WorkflowStateMachine.initialStatus(WorkflowType.SHIPMENT_CREATE_FROM_QR))
        assertEquals(WorkflowStatus.SCANNED, WorkflowStateMachine.initialStatus(WorkflowType.SHIPMENT_ACCEPT))
        assertEquals(WorkflowStatus.SCANNED, WorkflowStateMachine.initialStatus(WorkflowType.CUSTOMER_RETURN))
        assertEquals(WorkflowStatus.DATA_REQUIRED, WorkflowStateMachine.initialStatus(WorkflowType.SHIPMENT_CREATE_AT_COUNTER))
        assertEquals(WorkflowStatus.SCANNED, WorkflowStateMachine.initialStatus(WorkflowType.PARCEL_PICKUP))
        assertEquals(WorkflowStatus.SCANNED, WorkflowStateMachine.initialStatus(WorkflowType.CARRIER_DELIVERY))
        assertEquals(WorkflowStatus.SCANNED, WorkflowStateMachine.initialStatus(WorkflowType.CARRIER_COLLECTION))
    }

    @Test fun transitionReturnsUpdatedCopyWithoutMutatingOriginal() {
        val original = workflow(WorkflowType.SHIPMENT_ACCEPT, WorkflowStatus.SCANNED)
        val updated = WorkflowStateMachine.transition(original, WorkflowStatus.NEEDS_REVIEW, 200L)
        assertEquals(WorkflowStatus.SCANNED, original.status)
        assertEquals(WorkflowStatus.NEEDS_REVIEW, updated.status)
        assertEquals(200L, updated.updatedAtEpochMillis)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidTransitionIsRejected() {
        WorkflowStateMachine.transition(workflow(WorkflowType.PARCEL_PICKUP, WorkflowStatus.READY), WorkflowStatus.HANDED_TO_CUSTOMER, 200L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun timeCannotMoveBackwards() {
        WorkflowStateMachine.transition(workflow(WorkflowType.SHIPMENT_ACCEPT, WorkflowStatus.SCANNED), WorkflowStatus.NEEDS_REVIEW, 99L)
    }
}
