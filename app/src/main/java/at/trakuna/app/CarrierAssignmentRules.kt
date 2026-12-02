package at.trakuna.app

/** Prevents saving a carrier that contradicts a distinctive scanner result. */
object CarrierAssignmentRules {
    fun validateSelection(
        detectedCarrier: String?,
        selectedCarrier: String,
        allowedCarriers: Set<String>
    ): String? {
        if (selectedCarrier !in allowedCarriers) {
            return "Bitte zuerst einen gültigen Paketpartner auswählen."
        }
        if (detectedCarrier != null && detectedCarrier !in allowedCarriers) {
            return "Der erkannte Paketdienst ist in dieser App nicht freigeschaltet."
        }
        if (detectedCarrier != null && detectedCarrier != selectedCarrier) {
            return "Der Scan spricht für $detectedCarrier, ausgewählt ist $selectedCarrier. Bitte Etikett und Paketdienst prüfen. Es wurde nichts gespeichert."
        }
        return null
    }
}