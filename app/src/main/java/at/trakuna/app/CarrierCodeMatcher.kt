package at.trakuna.app

/**
 * Conservative barcode-to-carrier suggestions.
 *
 * A carrier is suggested automatically only when exactly one documented or
 * explicitly observed format matches. Overlapping formats stay unassigned.
 */

data class CarrierPayloadMatch(val carrier: String, val code: String)

object CarrierCodeMatcher {
    fun candidates(raw: String): Set<String> {
        // Scanner libraries may prepend AIM symbology identifiers (e.g. ]Q3 for QR).
        // Strip the identifier before normalization so the same shipment format
        // is recognized whether the scanner returns the raw value or AIM prefix.
        val withoutSymbology = stripAim2dSymbologyIdentifier(raw)
        val code = ParcelCodeNormalizer.normalize(withoutSymbology)
        if (code.isBlank()) return emptySet()

        val matches = linkedSetOf<String>()

        // UPS published parcel formats: 1Z + 16 characters, 12 digits,
        // T + 10 digits, and 9 digits. Overlapping 12-digit formats remain
        // ambiguous instead of being assigned to UPS automatically.
        if (
            Regex("^1Z[A-Z0-9]{16}$").matches(code) ||
            Regex("^T[0-9]{10}$").matches(code) ||
            Regex("^[0-9]{9}$").matches(code) ||
            Regex("^[0-9]{12}$").matches(code)
        ) matches += "UPS"

        // GLS is deliberately not inferred from an isolated TrackID or numeric
        // ParcelNumber in free text. ShipIT defines these as separate fields.
        // The 1D ParcelNumber is accepted only in resolvePayload() when the
        // scanner explicitly reports Code 128; Primary2D has its own parser.

        // DPD is not inferred from content length alone. Its complete Code 128
        // structure is evaluated only in resolvePayload(), where the scanner's
        // symbology is also known.

        // DHL Express business waybills are typically 10 numeric digits
        // (DHL documents a maximum length of 11 for the AWB field).
        // DHL eCommerce/Parcel formats vary by product and country and are
        // deliberately not guessed from a generic numeric length.
        if (Regex("^[0-9]{10}$").matches(code)) matches += "DHL"

        // FedEx Express uses 12-digit tracking numbers; current label formats
        // can carry a 14-digit tracking number/Form ID. The 12-digit value
        // overlaps with GLS ParcelNumber and UPS tracking formats.
        if (Regex("^[0-9]{12}$").matches(code) || Regex("^[0-9]{14}$").matches(code)) {
            matches += "FedEx"
        }

        // A bare 14-character A4+N10 token is not sufficient to infer DPD:
        // other carriers can use overlapping alphanumeric identifiers.
        if (Regex("^[0-9]{14}$").matches(code)) {
            matches += "DPD"
            matches += "Hermes"
        }

        // Observed Hermes business-label family from the user's test sample.
        if (Regex("^104160[0-9]{16}$").matches(code)) matches += "Hermes"
        // Hermes H-prefixed 19-digit family.
        if (Regex("^H[0-9]{19}$").matches(code)) matches += "Hermes"

        return matches
    }

    /** Retail product barcodes are not parcel-tracking evidence. */
    fun isRetailBarcodeSource(source: String): Boolean = source in setOf(
        "Barcode:EAN_13", "Barcode:EAN_8", "Barcode:UPC_A", "Barcode:UPC_E"
    )

    /**
     * Review suggestions include all overlapping formats; never preselect a
     * carrier purely because the payload parser could extract a plausible ID.
     */
    fun reviewCarrierOptions(raw: String, source: String): Set<String> {
        if (isRetailBarcodeSource(source)) return emptySet()
        val match = resolvePayload(raw, source)
        if (match != null && isAutoAcceptableMatch(raw, source, match)) return setOf(match.carrier)
        return candidates(match?.code ?: raw) + listOfNotNull(match?.carrier)
    }

    fun reviewCarrierSuggestion(raw: String, source: String): String? =
        reviewCarrierOptions(raw, source).singleOrNull()

    /** Returns a carrier only if the format points to exactly one provider. */
    fun suggest(raw: String): String? = candidates(raw).singleOrNull()

    /**
     * A 2D shop-dropoff code is not necessarily a shipment tracking number.
     * Refuse to pass opaque QR/DataMatrix/PDF417 tokens into the parcel list
     * unless a complete, unambiguous carrier identifier can be extracted.
     */
    fun isUnresolved2dPayload(raw: String, source: String): Boolean {
        if (source !in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")) return false
        if (resolvePayload(raw, source) != null || gs1SsccFromPayload(raw) != null) return false
        return suggest(ParcelCodeNormalizer.normalize(raw)) == null
    }

    /**
     * Extract a GS1 SSCC (AI 00) for manual review only.
     *
     * AI 00 contains a fixed 18-digit SSCC. We validate its GS1 Mod-10 check
     * digit and require a clear field boundary. This deliberately does not
     * infer a carrier or auto-accept the SSCC: a GS1 logistics identifier is
     * not proof of which parcel-shop partner owns the shipment.
     */
    fun gs1SsccFromPayload(raw: String): String? {
        if (raw.length > 4096 || raw.any {
                it.isISOControl() && it != '\u001D' && it != '\n' && it != '\r' && it != '\t'
            }) return null

        var payload = raw.trim()
        if (payload.startsWith("]C1", ignoreCase = true)) payload = payload.drop(3)
        val offset = when {
            payload.startsWith("(00)") -> 4
            payload.startsWith("00") -> 2
            else -> return null
        }
        if (payload.length < offset + 18) return null
        val sscc = payload.substring(offset, offset + 18)
        if (!sscc.all(Char::isDigit) || !hasValidGs1Mod10(sscc)) return null

        val remainder = payload.substring(offset + 18)
        if (remainder.isNotEmpty() && remainder.first() != '\u001D' && remainder.first() != '(') {
            return null
        }
        return sscc
    }

    private fun hasValidGs1Mod10(value: String): Boolean {
        if (value.length != 18 || !value.all(Char::isDigit)) return false
        var weightedSum = 0
        value.dropLast(1).reversed().forEachIndexed { index, digit ->
            weightedSum += digit.digitToInt() * if (index % 2 == 0) 3 else 1
        }
        val expected = (10 - weightedSum % 10) % 10
        return value.last().digitToInt() == expected
    }

    /**
     * Extracts an unambiguous parcel identifier from a QR/barcode payload.
     * URLs and structured text often wrap the actual tracking ID in other data.
     * Only complete tokens that independently match a known carrier format are accepted.
     */
    fun resolvePayload(raw: String, source: String = ""): CarrierPayloadMatch? {
        if (isRetailBarcodeSource(source)) return null
        // A ShipIT country-prefixed 2D payload is a structured label, not a
        // bag of carrier-like tokens. Accept the verified Austrian matrix only;
        // reject malformed/foreign variants without generic fallback matching.
        val normalizedPayload = stripAim2dSymbologyIdentifier(raw).uppercase(java.util.Locale.ROOT)
        if (Regex("^A[A-Z]{2}\\s").containsMatchIn(normalizedPayload)) {
            if (!Regex("^AAT\\s").containsMatchIn(normalizedPayload)) return null
            val glsPrimary2dTrackId = glsTrackIdFromAustrianPrimary2d(raw)
                ?: return null
            return CarrierPayloadMatch("GLS", glsPrimary2dTrackId)
        }

        // DPD Code 128 must be confirmed by scanner symbology as well as
        // its complete 28-character structure. The specification allows an
        // alphanumeric routing identifier; '%' is present in the user's sample.
        if (source == "Barcode:CODE_128") {
            val code128Value = ParcelCodeNormalizer.normalize(raw)

            // GLS ShipIT Primary1D is the printed ParcelNumber. On the
            // photographed Austrian label it is 11 digits (38217720195).
            // Restrict recognition to a scanner-confirmed Code 128 value;
            // the same digits in free text remain unassigned.
            if (Regex("^[0-9]{11,12}$").matches(code128Value)) {
                return CarrierPayloadMatch("GLS", code128Value)
            }

            val dpdTrackingNumber = dpdTrackingNumberFromBarcode(
                code128Value
            )
            if (dpdTrackingNumber != null) {
                return CarrierPayloadMatch("DPD", dpdTrackingNumber)
            }
        }

        // Some Hermes QR payloads wrap the shipment ID in a URL or structured
        // text. Use a 14-digit Hermes ID only when the payload itself carries
        // explicit Hermes/Shop2Shop context; otherwise 14 digits overlap with
        // DPD and FedEx and must not be guessed.
        val hermesQrId = hermesIdFromQr(raw)
        if (hermesQrId != null) {
            // Hermes context must not hide a second carrier token in the same
            // QR payload. Refuse mixed/ambiguous payloads instead of choosing
            // the Hermes-looking substring by priority. An ambiguous secondary
            // carrier-shaped token is also enough to require manual handling.
            val otherCarrierMatch = Regex("(?<![A-Z0-9])[A-Z0-9]{7,28}(?![A-Z0-9])")
                .findAll(raw.uppercase(java.util.Locale.ROOT))
                .map { it.value }
                .distinct()
                .any { token ->
                    token != hermesQrId && candidates(token).isNotEmpty()
                }
            if (otherCarrierMatch) return null
            return CarrierPayloadMatch("Hermes", hermesQrId)
        }

        val directCarrier = suggest(raw)
        if (directCarrier != null) {
            return CarrierPayloadMatch(directCarrier, parcelNumberFor(raw, directCarrier))
        }
        val tokens = Regex("(?<![A-Z0-9])[A-Z0-9]{7,28}(?![A-Z0-9])")
            .findAll(raw.uppercase(java.util.Locale.ROOT))
            .map { it.value }
            .distinct()
        val matches = tokens.mapNotNull { token ->
            val carrier = suggest(token) ?: return@mapNotNull null
            CarrierPayloadMatch(carrier, parcelNumberFor(token, carrier))
        }.distinctBy { "${it.carrier}|${it.code}" }.toList()
        return matches.singleOrNull()
    }


    /**
     * True only for carrier/symbology combinations with a fully validated
     * extraction path. Generic format suggestions remain in the review dialog
     * until real label evidence supports automatic acceptance.
     */
    fun isAutoAcceptableMatch(raw: String, source: String, match: CarrierPayloadMatch): Boolean {
        if (resolvePayload(raw, source) != match) return false
        val normalized = ParcelCodeNormalizer.normalize(raw)
        val twoDimensional = source in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")
        return when {
            source == "Barcode:CODE_128" && match.carrier == "DPD" ->
                dpdTrackingNumberFromBarcode(normalized) == match.code
            source == "Barcode:CODE_128" && match.carrier == "GLS" ->
                // Eleven-digit Austrian GLS Primary1D is the observed label format.
                // Twelve digits overlap known UPS/FedEx formats, so keep them in
                // human review unless a stronger carrier-specific context is available.
                Regex("^[0-9]{11}$").matches(normalized) && normalized == match.code
            twoDimensional && match.carrier == "GLS" ->
                glsTrackIdFromAustrianPrimary2d(raw) == match.code
            twoDimensional && match.carrier == "Hermes" ->
                hasExplicitHermesMarker(raw) && hermesIdFromQr(raw) == match.code
            else -> false
        }
    }

    private fun hasExplicitHermesMarker(raw: String): Boolean =
        Regex("(?<![A-Z0-9])(?:MYHERMES|HERMES)(?![A-Z0-9])")
            .containsMatchIn(raw.uppercase(java.util.Locale.ROOT))

    private fun hermesIdFromQr(raw: String): String? {
        val payload = raw.uppercase(java.util.Locale.ROOT)
        // Generic Shop2Shop context may offer a review suggestion, but only a
        // complete Hermes/MyHermes marker can authorize automatic intake.
        val hasHermesContext = hasExplicitHermesMarker(payload) ||
            Regex("(?<![A-Z0-9])SHOP2SHOP(?![A-Z0-9])").containsMatchIn(payload)
        if (!hasHermesContext) return null
        return Regex("(?<![A-Z0-9])(?:H[0-9]{19}|104160[0-9]{16}|[0-9]{14})(?![A-Z0-9])")
            .findAll(payload)
            .map { it.value }
            .distinct()
            .singleOrNull()
    }

    /**
     * Parses the seven-field Austrian GLS ShipIT Primary2D sample layout.
     *
     * The country marker must be AAT and the TrackID must occupy its own
     * complete field immediately before the AA marker. Numeric ParcelNumber
     * and Primary1D values are intentionally not interpreted as TrackIDs.
     */
    private fun glsTrackIdFromAustrianPrimary2d(raw: String): String? {
        val payload = stripAim2dSymbologyIdentifier(raw).trim().uppercase(java.util.Locale.ROOT)
        val fields = payload.split(Regex("\\s+"))
        if (fields.size != 7) return null
        if (fields[0] != "AAT") return null
        if (!Regex("^[0-9]{3}AT$").matches(fields[1])) return null
        if (!Regex("^[A-Z0-9]+$").matches(fields[2])) return null

        val trackIdMatch = Regex("^([A-Z0-9]{8})AA[A-Z]?$").matchEntire(fields[3])
            ?: return null
        if (!fields[4].all(Char::isDigit)) return null
        if (!fields[5].all(Char::isDigit)) return null
        if (!fields[6].all(Char::isDigit)) return null
        return trackIdMatch.groupValues[1]
    }

    /**
     * Extract the actual DPD tracking number from a standard 28-character
     * Code 128 payload or a 27-character Relabel payload. DPD 2.4.1 defines
     * Relabel as the same fields without the leading identification tag.
     */
    fun parcelNumberFor(raw: String, provider: String): String {
        val code = ParcelCodeNormalizer.normalize(raw)
        return if (provider == "DPD") dpdTrackingNumberFromBarcode(code) ?: code else code
    }

    private fun dpdTrackingNumberFromBarcode(code: String): String? {
        val postalCode: String
        val trackingNumber: String
        val serviceAndCountry: String

        when (code.length) {
            28 -> {
                // Standard label: identification tag + 7-char postal code +
                // 14-char tracking number + 3-char service + 3-char country.
                if (!(code.first().isLetterOrDigit() || code.first() == '%')) return null
                postalCode = code.substring(1, 8)
                trackingNumber = code.substring(8, 22)
                serviceAndCountry = code.substring(22, 28)
            }
            27 -> {
                // Relabel: the identification tag is intentionally omitted.
                postalCode = code.substring(0, 7)
                trackingNumber = code.substring(7, 21)
                serviceAndCountry = code.substring(21, 27)
            }
            else -> return null
        }

        if (!postalCode.all { it.isLetterOrDigit() }) return null
        // DPD defines the tracking field as 4 alphanumeric + 10 numeric characters.
        if (!Regex("^[A-Z0-9]{4}[0-9]{10}$").matches(trackingNumber)) return null
        if (!Regex("^[0-9]{6}$").matches(serviceAndCountry)) return null
        return trackingNumber
    }

}

/**
 * Remove only recognized three-character AIM identifiers for 2D symbologies.
 * The scanner may return these prefixes with the decoded payload. Modifiers
 * are validated per symbology so arbitrary leading text is never stripped.
 */
private fun stripAim2dSymbologyIdentifier(raw: String): String {
    val value = raw.trim()
    if (value.length < 3 || value[0] != ']') return value

    val symbology = value[1].uppercaseChar()
    val modifier = value[2].uppercaseChar()
    val valid = when (symbology) {
        'D', 'Q' -> modifier in '0'..'6'
        'L' -> modifier in '0'..'2'
        'Z' -> modifier in '0'..'9' || modifier in 'A'..'C'
        else -> false
    }
    return if (valid) value.drop(3) else value
}
