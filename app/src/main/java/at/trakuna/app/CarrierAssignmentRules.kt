package at.trakuna.app

enum class CarrierAssignmentStatus {
    AUTOMATIC,
    MANUAL,
    NEEDS_MANUAL,
    CONFLICT,
    INVALID
}

data class CarrierAssignmentResult(
    val status: CarrierAssignmentStatus,
    val code: String,
    val carrier: String? = null,
    val detectedCarrier: String? = null,
    val selectedCarrier: String? = null,
    val message: String
)

/**
 * Single fail-closed entry point for scanner and manual parcel assignment.
 * Ambiguous formats remain unassigned until the operator explicitly selects
 * a carrier. A manual selection may not contradict a unique scanner match.
 */
object CarrierAssignmentRules {
    private val supportedSources = setOf(
        "Barcode:CODE_128",
        "Barcode:CODE_39",
        "QR-Code",
        "DataMatrix",
        "PDF417",
        "Aztec"
    )
    private val twoDimensionalSources = setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")

    fun resolve(
        raw: String,
        source: String? = null,
        manualCarrier: String? = null,
        allowedCarriers: Set<String>
    ): CarrierAssignmentResult {
        if (raw.length > 160 || raw.any { it.isISOControl() }) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID, "", message = "Barcode ist ungültig oder zu lang."
            )
        }

        val normalized = ParcelCodeNormalizer.normalize(raw)
        if (normalized.isBlank() || normalized.length > 120) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID, normalized, message = "Kein gültiger Barcode-Inhalt."
            )
        }

        if (source != null && source !in supportedSources) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID, normalized, message = "Barcodeformat wird nicht als Paketetikett unterstützt."
            )
        }

        val is2d = source != null && source in twoDimensionalSources
        if (is2d && CarrierCodeMatcher.isUnresolved2dPayload(raw, source.orEmpty())) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID, normalized, message = "2D-Code enthält keine eindeutig bestätigte Sendungsnummer."
            )
        }

        val parsed = if (source != null) {
            CarrierCodeMatcher.resolvePayload(raw, source)
        } else {
            CarrierCodeMatcher.resolvePayload(normalized)
        }
        val detected = parsed?.carrier ?: if (!is2d) CarrierCodeMatcher.suggest(normalized) else null
        val selected = manualCarrier?.takeIf { it in allowedCarriers }

        if (detected != null && detected !in allowedCarriers) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID,
                parsed?.code ?: normalized,
                detectedCarrier = detected,
                selectedCarrier = selected,
                message = "Erkannter Paketdienst ist in dieser App nicht freigeschaltet."
            )
        }

        if (detected != null && selected != null && detected != selected) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.CONFLICT,
                parsed?.code ?: normalized,
                detectedCarrier = detected,
                selectedCarrier = selected,
                message = "Erkennung ergibt $detected, ausgewählt ist $selected. Bitte Etikett prüfen; nichts gespeichert."
            )
        }

        val assigned = detected ?: selected
        if (assigned == null) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.NEEDS_MANUAL,
                parsed?.code ?: normalized,
                message = "Paketnummer erfasst, Paketdienst aber nicht eindeutig. Bitte manuell auswählen und prüfen."
            )
        }

        val finalCode = parsed?.code ?: CarrierCodeMatcher.parcelNumberFor(normalized, assigned)
        if (finalCode.isBlank() || finalCode.length > 120) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID, finalCode, message = "Erkannte Sendungsnummer ist ungültig."
            )
        }

        return CarrierAssignmentResult(
            status = if (detected != null) CarrierAssignmentStatus.AUTOMATIC else CarrierAssignmentStatus.MANUAL,
            code = finalCode,
            carrier = assigned,
            detectedCarrier = detected,
            selectedCarrier = selected,
            message = if (detected != null) "Automatisch erkannt: $assigned. Bitte Liste vor Übergabe prüfen."
                      else "Manuell zugeordnet: $assigned. Bitte Liste vor Übergabe prüfen."
        )
    }
}
