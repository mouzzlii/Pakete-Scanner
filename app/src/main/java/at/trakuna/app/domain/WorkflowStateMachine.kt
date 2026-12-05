package at.trakuna.app.domain

/** Explicit transition policy prevents repeated or invalid shipment, pickup and handover actions. */
object WorkflowStateMachine {
    private val terminalStates = setOf(WorkflowStatus.FAILED, WorkflowStatus.CANCELLED)

    private val transitions: Map<WorkflowType, Map<WorkflowStatus, Set<WorkflowStatus>>> = mapOf(
        WorkflowType.SHIPMENT_CREATE_FROM_QR to mapOf(
            WorkflowStatus.SCANNED to setOf(WorkflowStatus.NEEDS_REVIEW),
            WorkflowStatus.NEEDS_REVIEW to setOf(WorkflowStatus.READY, WorkflowStatus.CANCELLED),
            WorkflowStatus.READY to setOf(WorkflowStatus.DATA_REQUIRED, WorkflowStatus.SUBMITTED, WorkflowStatus.CANCELLED),
            WorkflowStatus.DATA_REQUIRED to setOf(WorkflowStatus.SUBMITTED, WorkflowStatus.CANCELLED),
            WorkflowStatus.SUBMITTED to setOf(WorkflowStatus.LABEL_RECEIVED, WorkflowStatus.FAILED),
            WorkflowStatus.LABEL_RECEIVED to setOf(WorkflowStatus.PRINT_SUBMITTED, WorkflowStatus.FAILED),
            WorkflowStatus.PRINT_SUBMITTED to setOf(WorkflowStatus.PRINT_CONFIRMED, WorkflowStatus.FAILED),
            WorkflowStatus.PRINT_CONFIRMED to setOf(WorkflowStatus.ACCEPTED, WorkflowStatus.FAILED),
            WorkflowStatus.ACCEPTED to setOf(WorkflowStatus.AWAITING_CARRIER)
        ),
        WorkflowType.SHIPMENT_CREATE_AT_COUNTER to mapOf(
            WorkflowStatus.DATA_REQUIRED to setOf(WorkflowStatus.READY, WorkflowStatus.CANCELLED),
            WorkflowStatus.READY to setOf(WorkflowStatus.SUBMITTED, WorkflowStatus.CANCELLED),
            WorkflowStatus.SUBMITTED to setOf(WorkflowStatus.LABEL_RECEIVED, WorkflowStatus.FAILED),
            WorkflowStatus.LABEL_RECEIVED to setOf(WorkflowStatus.PRINT_SUBMITTED, WorkflowStatus.FAILED),
            WorkflowStatus.PRINT_SUBMITTED to setOf(WorkflowStatus.PRINT_CONFIRMED, WorkflowStatus.FAILED),
            WorkflowStatus.PRINT_CONFIRMED to setOf(WorkflowStatus.ACCEPTED, WorkflowStatus.FAILED),
            WorkflowStatus.ACCEPTED to setOf(WorkflowStatus.AWAITING_CARRIER)
        ),
        WorkflowType.SHIPMENT_ACCEPT to mapOf(
            WorkflowStatus.SCANNED to setOf(WorkflowStatus.NEEDS_REVIEW),
            WorkflowStatus.NEEDS_REVIEW to setOf(WorkflowStatus.READY, WorkflowStatus.CANCELLED),
            WorkflowStatus.READY to setOf(WorkflowStatus.ACCEPTED, WorkflowStatus.CANCELLED),
            WorkflowStatus.ACCEPTED to setOf(WorkflowStatus.AWAITING_CARRIER)
        ),
        WorkflowType.PARCEL_PICKUP to mapOf(
            WorkflowStatus.SCANNED to setOf(WorkflowStatus.NEEDS_REVIEW),
            WorkflowStatus.NEEDS_REVIEW to setOf(WorkflowStatus.READY, WorkflowStatus.CANCELLED),
            WorkflowStatus.READY to setOf(WorkflowStatus.PICKUP_PENDING, WorkflowStatus.CANCELLED),
            WorkflowStatus.PICKUP_PENDING to setOf(WorkflowStatus.AUTHORIZED, WorkflowStatus.FAILED),
            WorkflowStatus.AUTHORIZED to setOf(WorkflowStatus.HANDED_TO_CUSTOMER, WorkflowStatus.FAILED)
        ),
        WorkflowType.CUSTOMER_RETURN to mapOf(
            WorkflowStatus.SCANNED to setOf(WorkflowStatus.NEEDS_REVIEW),
            WorkflowStatus.NEEDS_REVIEW to setOf(WorkflowStatus.READY, WorkflowStatus.CANCELLED),
            WorkflowStatus.READY to setOf(WorkflowStatus.ACCEPTED, WorkflowStatus.CANCELLED),
            WorkflowStatus.ACCEPTED to setOf(WorkflowStatus.AWAITING_CARRIER)
        ),
        WorkflowType.CARRIER_DELIVERY to mapOf(
            WorkflowStatus.EXPECTED to setOf(WorkflowStatus.SCANNED),
            WorkflowStatus.SCANNED to setOf(WorkflowStatus.NEEDS_REVIEW),
            WorkflowStatus.NEEDS_REVIEW to setOf(WorkflowStatus.READY, WorkflowStatus.CANCELLED),
            WorkflowStatus.READY to setOf(WorkflowStatus.RECEIVED, WorkflowStatus.CANCELLED)
        ),
        WorkflowType.CARRIER_COLLECTION to mapOf(
            WorkflowStatus.SCANNED to setOf(WorkflowStatus.NEEDS_REVIEW),
            WorkflowStatus.NEEDS_REVIEW to setOf(WorkflowStatus.READY, WorkflowStatus.CANCELLED),
            WorkflowStatus.READY to setOf(WorkflowStatus.HANDOVER_READY, WorkflowStatus.CANCELLED),
            WorkflowStatus.HANDOVER_READY to setOf(WorkflowStatus.HANDED_TO_CARRIER, WorkflowStatus.FAILED)
        )
    )

    fun initialStatus(type: WorkflowType): WorkflowStatus = when (type) {
        WorkflowType.SHIPMENT_CREATE_AT_COUNTER -> WorkflowStatus.DATA_REQUIRED
        else -> WorkflowStatus.SCANNED
    }

    fun canTransition(type: WorkflowType, from: WorkflowStatus, to: WorkflowStatus): Boolean {
        if (from in terminalStates) return false
        if (to in terminalStates) return true
        return transitions[type]?.get(from)?.contains(to) == true
    }

    fun transition(workflow: WorkflowInstance, to: WorkflowStatus, nowEpochMillis: Long): WorkflowInstance {
        require(nowEpochMillis >= workflow.updatedAtEpochMillis) { "Transition time cannot move backwards" }
        require(canTransition(workflow.type, workflow.status, to)) {
            "Invalid " + workflow.type + " transition: " + workflow.status + " -> " + to
        }
        return workflow.copy(status = to, updatedAtEpochMillis = nowEpochMillis)
    }
}
