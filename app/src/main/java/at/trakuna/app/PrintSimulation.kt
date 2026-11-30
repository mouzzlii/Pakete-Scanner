package at.trakuna.app

/**
 * Pure, side-effect-free assessment for TRAKUNA's test-only print flow.
 *
 * It deliberately never opens Android Print Framework, a printer socket,
 * Bluetooth, or a provider portal. UNKNOWN is a first-class result: without
 * a real (forbidden in V4) print job, printer delivery and physical output
 * cannot be proven.
 */
internal enum class SimulationStatus { PASS, FAIL, UNKNOWN }

internal data class PrintSimulationInput(
    val labelFilePresent: Boolean,
    val labelFileNonEmpty: Boolean,
    val validPdfSignature: Boolean,
    val selectedParcelCount: Int,
    val selectedCarrier: String?,
    val labelCarrier: String?,
    val exactlyOnePrinterSelected: Boolean,
    val printerServiceConfigured: Boolean,
    val printerConnectionVerified: Boolean,
    val labelPageCount: Int?,
    val expectedPageCount: Int?
)

internal data class PrintSimulationReport(
    val fileStatus: SimulationStatus,
    val routingStatus: SimulationStatus,
    val labelStatus: SimulationStatus,
    val overallStatus: SimulationStatus,
    val details: List<String>
)

internal object PrintSimulation {
    fun evaluate(input: PrintSimulationInput): PrintSimulationReport {
        val details = mutableListOf<String>()
        val fileStatus = when {
            !input.labelFilePresent -> SimulationStatus.FAIL.also { details += "Kein Etikett ausgewählt." }
            !input.labelFileNonEmpty -> SimulationStatus.FAIL.also { details += "Die Etikettdatei ist leer." }
            !input.validPdfSignature -> SimulationStatus.FAIL.also { details += "Die PDF-Signatur ist ungültig." }
            else -> SimulationStatus.PASS.also { details += "PDF-Datei vorhanden und Signatur plausibel." }
        }

        details += if (input.labelPageCount != null) {
            "PDF-Seitenzahl lokal ausgelesen: ${input.labelPageCount}."
        } else {
            "PDF-Seitenzahl konnte nicht ausgelesen werden."
        }
        val routingStatus = when {
            !input.exactlyOnePrinterSelected -> SimulationStatus.UNKNOWN.also {
                details += "Es ist nicht nachgewiesen, dass genau ein Ziel-Drucker ausgewählt ist."
            }
            !input.printerServiceConfigured -> SimulationStatus.UNKNOWN.also {
                details += "Ein aktiver Android-Druckdienst wurde nicht nachgewiesen."
            }
            !input.printerConnectionVerified -> SimulationStatus.UNKNOWN.also {
                details += "Die Druckerverbindung wurde nicht durch einen echten Geräte-Handshake bestätigt."
            }
            else -> SimulationStatus.PASS.also {
                details += "Druckdienst und Verbindung sind laut Testdaten verfügbar; die tatsächliche Übertragung bleibt ungetestet."
            }
        }

        val labelStatus = when {
            input.selectedParcelCount <= 0 -> SimulationStatus.UNKNOWN.also {
                details += "Keine konkrete Sendung für den Etikettenabgleich ausgewählt."
            }
            input.selectedCarrier.isNullOrBlank() -> SimulationStatus.UNKNOWN.also {
                details += "Paketdienst der ausgewählten Sendung ist nicht eindeutig."
            }
            input.labelCarrier.isNullOrBlank() -> SimulationStatus.UNKNOWN.also {
                details += "Paketdienst/Sendungszuordnung im Etikett selbst ist nicht auslesbar oder hinterlegt."
            }
            !input.selectedCarrier.equals(input.labelCarrier, ignoreCase = true) -> SimulationStatus.FAIL.also {
                details += "Etikett und ausgewählte Sendung gehören zu unterschiedlichen Paketdiensten."
            }
            input.labelPageCount == null -> SimulationStatus.UNKNOWN.also {
                details += "Die PDF-Seitenzahl konnte nicht zuverlässig ausgelesen werden."
            }
            input.expectedPageCount == null -> SimulationStatus.UNKNOWN.also {
                details += "PDF-Seiten erkannt: ${input.labelPageCount}. Das erwartete Seitenlayout ist nicht festgelegt; Seitenzahl allein beweist weder Paketdienst noch Sendungszuordnung."
            }
            input.labelPageCount != input.expectedPageCount -> SimulationStatus.FAIL.also {
                details += "Die Seiten-/Etikettenanzahl stimmt nicht mit der Auswahl überein."
            }
            else -> SimulationStatus.PASS.also {
                details += "Paketdienst und Etikettenanzahl stimmen mit den Testdaten überein."
            }
        }

        val overall = when {
            SimulationStatus.FAIL in listOf(fileStatus, routingStatus, labelStatus) -> SimulationStatus.FAIL
            SimulationStatus.UNKNOWN in listOf(fileStatus, routingStatus, labelStatus) -> SimulationStatus.UNKNOWN
            else -> SimulationStatus.PASS
        }
        details += when (overall) {
            SimulationStatus.PASS -> "Simulation vollständig bestanden; kein realer Druck wurde ausgeführt."
            SimulationStatus.FAIL -> "Simulation fehlgeschlagen; kein realer Druck wurde ausgeführt."
            SimulationStatus.UNKNOWN -> "Ergebnis nicht vollständig überprüfbar; Erfolg wird nicht behauptet. Kein realer Druck wurde ausgeführt."
        }
        return PrintSimulationReport(fileStatus, routingStatus, labelStatus, overall, details)
    }
}
