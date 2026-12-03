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
        val structured2d = source in twoDimensionalSources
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

        // GS1-128 AIM identifier ]C1 marks a GS1 element-string barcode,
        // not the proprietary DPD routing Code 128 payload. Reject it before
        // normalization: stripping the AIM prefix can otherwise make its
        // remaining 28 characters look like a manually confirmable DPD label.
        if (source == "Barcode:CODE_128" && raw.trimStart().startsWith("]C1", ignoreCase = true)) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID,
                "",
                message = "GS1-128-Referenzcode ist keine bestätigte Paket-Sendungsnummer."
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

        // Only user-entered values and explicitly supported parcel-label
        // symbologies reach this point. Retail and general-purpose linear
        // symbologies are rejected above rather than retained as candidates.
        // Code 39 is not accepted as shipment evidence. Code 128 is the only
        // supported linear format for carrier-specific shape-based rules.
        val allowsAutomaticShapeInference = source == null || source == "Barcode:CODE_128"
        val detected = parsed?.carrier?.takeIf { it != "GLS" } ?: if (!is2d && allowsAutomaticShapeInference) {
            CarrierCodeMatcher.suggest(canonicalCode)
        } else null
        if (manualCarrier == "GLS") {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID,
                canonicalCode,
                selectedCarrier = "GLS",
                message = "GLS-Erkennung und -Zuordnung werden neu aufgebaut und sind vorübergehend deaktiviert."
            )
        }

        val selected = manualCarrier?.takeIf { it in allowedCarriers }

        // A scanned code may only be manually assigned when its symbology and
        // payload are compatible with the selected carrier. Free-form manual
        // entry (source == null) remains available as an explicit override.
        if (
            source != null &&
            selected != null &&
            detected == null &&
            parsed == null &&
            !CarrierCodeMatcher.canManuallyConfirmScannedCode(raw, source, selected)
        ) {
            return CarrierAssignmentResult(
                CarrierAssignmentStatus.INVALID,
                canonicalCode,
                selectedCarrier = selected,
                message = "Dieser Barcode passt nicht zu einem unterstützten Sendungsformat für $selected. Bitte den Paketcode statt eines Referenz- oder Warenbarcodes scannen."
            )
        }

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
            val candidates = if (source != null) {
                CarrierCodeMatcher.candidatesForScan(raw, source).filter { it in allowedCarriers }.sorted()
            } else {
                CarrierCodeMatcher.candidates(canonicalCode).filter { it in allowedCarriers }.sorted()
            }
            if (source != null && candidates.isEmpty()) {
                return CarrierAssignmentResult(
                    CarrierAssignmentStatus.INVALID,
                    canonicalCode,
                    message = "Barcode erkannt, aber kein unterstützter Paketbarcode. Waren-, Referenz- und interne Sortiercodes werden ignoriert."
                )
            }
            val message = when {
                candidates.isNotEmpty() ->
                    "Barcode gelesen. Mögliche Paketpartner: ${candidates.joinToString(", ")}. Bitte den Dienst anhand des Versandetiketts bestätigen."
                else ->
                    "Keine eindeutige Sendungsnummer erkannt. Paketdienst und Nummer bei manueller Eingabe prüfen."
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