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
 * Raw payloads are bounded separately from the canonical tracking number:
 * a structured QR payload may be long while its extracted ID is short.
 */
object CarrierAssignmentRules {
    private val supportedSources = setOf(
        "Barcode:CODE_128",
        "Barcode:CODE_39",
        "Barcode:CODE_93",
        "Barcode:CODABAR",
        "Barcode:EAN_13",
        "Barcode:EAN_8",
        "Barcode:ITF",
        "Barcode:UPC_A",
        "Barcode:UPC_E",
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
        // ISO/IEC 15434 uses GS/RS/US/EOT as structural separators inside
        // DPD Aztec and some 2D label payloads. Permit only those known
        // separators for these symbologies; reject every other control byte.
        val structured2d = source in setOf("Aztec", "DataMatrix")
        val permittedSeparators = setOf('\u001d', '\u001e', '\u001f', '\u0004')
        val hasForbiddenControl = raw.any {
            it.isISOControl() && !(structured2d && it in permittedSeparators)
        }
        if (
            raw.toByteArray(Charsets.UTF_8).size > CarrierCodeMatcher.MAX_RAW_PAYLOAD_BYTES ||
            hasForbiddenControl
        ) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID, "", message = "Barcode-Payload ist ungültig oder größer als 4 KB."
            )
        }

        if (source != null && source !in supportedSources) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID, "", message = "Barcodeformat wird nicht als Paketetikett unterstützt."
            )
        }

        CarrierCodeMatcher.rejectionReason(raw)?.let {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID, "", message = it
            )
        }

        val is2d = source != null && source in twoDimensionalSources
        if (is2d && CarrierCodeMatcher.isUnresolved2dPayload(raw, source.orEmpty())) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID, "", message = "2D-Code enthält keine eindeutig bestätigte Sendungsnummer."
            )
        }

        // Parse the full scanner payload before enforcing the 120-character
        // limit on the extracted, canonical shipment number.
        val parsed = if (source != null) {
            CarrierCodeMatcher.resolvePayload(raw, source)
        } else {
            CarrierCodeMatcher.resolvePayload(raw)
        }
        val canonicalCode = parsed?.code ?: ParcelCodeNormalizer.normalize(raw)
        if (canonicalCode.isBlank() || canonicalCode.length > 120) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID,
                canonicalCode,
                message = "Keine gültige Sendungsnummer erkannt oder extrahiert."
            )
        }

        // Only use identifier inference for user-entered values and the
        // linear formats whose parcel payload rules are defined below. Other
        // symbologies are decoded and retained for manual carrier review, not
        // guessed from a coincidental digit length (e.g. retail EAN labels).
        val allowsAutomaticShapeInference = source == null ||
            source in setOf("Barcode:CODE_128", "Barcode:CODE_39")
        val detected = parsed?.carrier ?: if (!is2d && allowsAutomaticShapeInference) {
            CarrierCodeMatcher.suggest(canonicalCode)
        } else null
        val selected = manualCarrier?.takeIf { it in allowedCarriers }

        if (detected != null && detected !in allowedCarriers) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID,
                canonicalCode,
                detectedCarrier = detected,
                selectedCarrier = selected,
                message = "Erkannter Paketdienst ist in dieser App nicht freigeschaltet."
            )
        }

        if (detected != null && selected != null && detected != selected) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.CONFLICT,
                canonicalCode,
                detectedCarrier = detected,
                selectedCarrier = selected,
                message = "Erkennung ergibt $detected, ausgewählt ist $selected. Bitte Etikett prüfen; nichts gespeichert."
            )
        }

        val assigned = detected ?: selected
        if (assigned == null) {
            val candidates = if (!is2d) {
                CarrierCodeMatcher.candidates(canonicalCode).filter { it in allowedCarriers }.sorted()
            } else emptyList()
            val message = when {
                candidates.isNotEmpty() && "GLS" in candidates ->
                    "Barcode gelesen. Die GLS-Primärnummer (11/12 Ziffern) ist möglich, überschneidet sich aber mit ${candidates.filterNot { it == "GLS" }.joinToString(", ")}. Bitte Paketdienst bestätigen."
                candidates.isNotEmpty() ->
                    "Barcode gelesen. Mögliche Paketdienste: ${candidates.joinToString(", ")}. Bitte Paketdienst anhand des Etiketts auswählen."
                else ->
                    "Barcode gelesen, aber keine eindeutige Sendungsnummer oder Paketdienst-Zuordnung erkannt. Bitte Etikett prüfen."
            }
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.NEEDS_MANUAL,
                canonicalCode,
                message = message
            )
        }

        val finalCode = parsed?.code ?: CarrierCodeMatcher.parcelNumberFor(raw, assigned)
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