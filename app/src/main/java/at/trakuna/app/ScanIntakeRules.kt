package at.trakuna.app

/**
 * Decides whether a scanned parcel can be stored immediately or needs a human check.
 * A verified match must include both a carrier-specific identifier and supported
 * scanner symbology; manual choices and ambiguous formats always require review.
 */
internal enum class ScanIntakeDecision {
    AUTO_ADD,
    REVIEW,
    DUPLICATE
}

internal object ScanIntakeRules {
    fun shouldKeepLiveScanner(autoSaved: Boolean, continuousScanEnabled: Boolean): Boolean =
        autoSaved && continuousScanEnabled

    fun decide(
        hasVerifiedCarrierMatch: Boolean,
        hasExplicitCarrierSelection: Boolean,
        isManualEntry: Boolean,
        isDuplicate: Boolean,
        forceReview: Boolean = false
    ): ScanIntakeDecision = when {
        isDuplicate -> ScanIntakeDecision.DUPLICATE
        forceReview || isManualEntry || hasExplicitCarrierSelection || !hasVerifiedCarrierMatch ->
            ScanIntakeDecision.REVIEW
        else -> ScanIntakeDecision.AUTO_ADD
    }
}
