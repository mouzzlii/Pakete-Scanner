package at.trakuna.app

/**
 * Conservative barcode-to-carrier suggestions.
 *
 * A carrier is suggested automatically only when exactly one documented or
 * explicitly observed format matches. Overlapping formats stay unassigned.
 */

data class CarrierPayloadMatch(val carrier: String, val code: String)

object CarrierCodeMatcher {
    const val MAX_RAW_PAYLOAD_BYTES = 4096

    fun rejectionReason(raw: String): String? {
        val code = ParcelCodeNormalizer.normalize(raw)
        if (Regex("^P[0-9]{12}$").matches(code)) {
            return "Das ist eine DPD-PIN (P + 12 Ziffern), keine Sendungsnummer. Bitte den Paketbarcode scannen oder die tatsächliche Sendungsnummer manuell eingeben."
        }
        return null
    }

    fun candidates(raw: String): Set<String> {
        // Scanner libraries may prepend AIM symbology identifiers (e.g. ]Q3 for QR).
        // Strip the identifier before normalization so the same shipment format
        // is recognized whether the scanner returns the raw value or AIM prefix.
        val withoutSymbology = raw.trim().removePrefix("]Q3")
        val code = ParcelCodeNormalizer.normalize(withoutSymbology)
        if (code.isBlank()) return emptySet()

        val matches = linkedSetOf<String>()

        // UPS published parcel formats: 1Z + 16 characters, 12 digits,
        // T + 10 digits, and 9 digits. Twelve digits overlap GLS and FedEx,
        // so all applicable providers remain candidates.
        if (
            Regex("^1Z[A-Z0-9]{16}$").matches(code) ||
            Regex("^T[0-9]{10}$").matches(code) ||
            Regex("^[0-9]{9}$").matches(code) ||
            Regex("^[0-9]{12}$").matches(code)
        ) matches += "UPS"

        // In the createParcels response examples, GLS Primary1D is the numeric
        // ParcelNumber (11 or 12 digits). These values overlap other carriers
        // and therefore remain candidates for manual confirmation only.
        if (Regex("^[0-9]{11,12}$").matches(code)) matches += "GLS"
        // In this project, a standalone GLS TrackID candidate must contain
        // both letters and digits. This avoids treating all-numeric retail
        // barcodes as GLS. It remains a manual candidate without Primary2D.
        if (isMixedEightCharacterTrackId(code)) matches += "GLS"

        // DPD is not inferred from content length alone. Its complete Code 128
        // structure is evaluated only in resolvePayload(), where the scanner's
        // symbology is also known.

        // DHL Express business waybills are typically 10 numeric digits
        // (DHL documents a maximum length of 11 for the AWB field).
        // DHL eCommerce/Parcel formats vary by product and country and are
        // deliberately not guessed from a generic numeric length.
        if (Regex("^[0-9]{10,11}$").matches(code)) matches += "DHL"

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

        // Hermes business-label family with a 104160 prefix and 16 numeric suffix digits.
        if (Regex("^104160[0-9]{16}$").matches(code)) matches += "Hermes"
        // Hermes H-prefixed 19-digit family.
        if (Regex("^H[0-9]{19}$").matches(code)) matches += "Hermes"

        // Austrian Post business-label IdentCode: 22 digits, partnerkennung 10,
        // final digit is Post's Modulo-10 (3/1) check digit.
        if (isAustrianPostIdentCode(code)) matches += "Österreichische Post"

        return matches
    }

    /**
     * Candidate providers depend on scanner symbology. Only Code 128 carries
     * the supported carrier-specific linear formats. Code 39 may be a GLS
     * TrackID or a customer reference, so it remains a manual GLS candidate
     * only for the eight-character mixed alphanumeric TrackID shape.
     * Other linear symbologies are deliberately not parcel evidence.
     */
    fun candidatesForScan(raw: String, source: String): Set<String> {
        val code = ParcelCodeNormalizer.normalize(raw)
        return when (source) {
            "Barcode:CODE_128" -> {
                // A GS1-128 AIM prefix by itself is not a carrier proof.
                // GLS custom EAN-128 labels may contain either TrackID or
                // ShipmentReference, so keep only the exact known GLS shapes
                // as manual candidates and reject generic reference payloads.
                if (raw.trimStart().startsWith("]C1", ignoreCase = true)) {
                    if (isMixedEightCharacterTrackId(code) || Regex("^[0-9]{11,12}$").matches(code)) {
                        setOf("GLS")
                    } else emptySet()
                } else buildSet {
                    // GLS TrackID/Primary1D: keep only documented shapes as
                    // manual candidates; shape alone never triggers auto-assign.
                    if (isMixedEightCharacterTrackId(code) || Regex("^[0-9]{11,12}$").matches(code)) {
                        add("GLS")
                    }

                    // Strong carrier evidence only. Do not label arbitrary 9/10/12/14
                    // digit Code 128 values as UPS, DHL, FedEx, DPD or Hermes solely
                    // because their lengths overlap a public carrier format.
                    if (
                        Regex("^1Z[A-Z0-9]{16}$").matches(code) ||
                        Regex("^T[0-9]{10}$").matches(code)
                    ) add("UPS")

                    if (
                        Regex("^H[0-9]{19}$").matches(code) ||
                        Regex("^104160[0-9]{16}$").matches(code)
                    ) add("Hermes")

                    if (isAustrianPostIdentCode(code)) add("Österreichische Post")

                    // DPD Code 128 route data must have a valid complete 28-char
                    // field structure before it may be offered for manual review.
                    if (dpdTrackingNumberFromManuallyConfirmedBarcode(code) != null) add("DPD")
                }
            }
            "Barcode:CODE_39" ->
                if (isMixedEightCharacterTrackId(code)) setOf("GLS") else emptySet()
            else -> emptySet()
        }
    }

    fun canManuallyConfirmScannedCode(raw: String, source: String, carrier: String): Boolean =
        carrier in candidatesForScan(raw, source)

    private fun isMixedEightCharacterTrackId(code: String): Boolean =
        Regex("^(?=.*[A-Z])(?=.*[0-9])[A-Z0-9]{8}$").matches(code)

    /**
     * Returns a carrier only when the format is sufficiently distinctive.
     * An isolated eight-character mixed alphanumeric value is a GLS TrackID
     * candidate, but that shape is not unique enough for automatic assignment.
     */
    fun suggest(raw: String): String? {
        val code = ParcelCodeNormalizer.normalize(raw.trim().removePrefix("]Q3"))
        val looksLikeAmbiguousGlsTrackId = Regex("^[A-Z0-9]{8}$").matches(code)
        // Numeric carrier identifiers often overlap: a nine-digit UPS
        // format, ten-digit DHL AWB, and eleven-digit GLS/DHL parcel number
        // cannot be proven from length alone.
        val looksLikeAmbiguousNumericParcelNumber = Regex("^[0-9]{9,11}$").matches(code)
        if (looksLikeAmbiguousGlsTrackId || looksLikeAmbiguousNumericParcelNumber) return null
        return candidates(raw).singleOrNull()
    }

    /**
     * A 2D shop-dropoff code is not necessarily a shipment tracking number.
     * Refuse to pass opaque QR/DataMatrix/PDF417 tokens into the parcel list
     * unless a complete, unambiguous carrier identifier can be extracted.
     */
    fun isUnresolved2dPayload(raw: String, source: String): Boolean {
        if (source !in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")) return false
        // 2D payloads are unresolved unless a carrier-specific parser above
        // has positively extracted a shipment ID. A customer QR may contain
        // a substring that resembles UPS/DHL syntax; generic candidates are
        // deliberately irrelevant for 2D payloads.
        return resolvePayload(raw, source) == null
    }

    /**
     * Fail-closed gate for camera results: only carrier-shaped parcel-label
     * identifiers from parcel-label symbologies may enter the review queue.
     * Retail EAN/UPC and arbitrary QR/order/return codes are not parcels.
     */
    fun isSupportedParcelLabel(
        raw: String,
        source: String,
        evidenceCarrier: String? = null
    ): Boolean {
        val twoDimensionalFormats = setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")
        if (source in twoDimensionalFormats) return resolvePayload(raw, source) != null
        val scanCandidates = candidatesForScan(raw, source)
        return if (evidenceCarrier == null) scanCandidates.isNotEmpty()
        else evidenceCarrier in scanCandidates
    }

    /**
     * Extracts an unambiguous parcel identifier from a QR/barcode payload.
     * URLs and structured text often wrap the actual tracking ID in other data.
     * Only complete tokens that independently match a known carrier format are accepted.
     */
    fun resolvePayload(raw: String, source: String = ""): CarrierPayloadMatch? {
        // DPD prints its official Aztec payload as an ISO/IEC 15434 message.
        // Parse the structured ParcelNumber field before rejecting unknown
        // two-dimensional payloads or normalizing their control separators.
        if (source == "Aztec") {
            val dpdParcelNumber = dpdParcelNumberFromAztec(raw)
            if (dpdParcelNumber != null) return CarrierPayloadMatch("DPD", dpdParcelNumber)
        }

        // GLS ShipIT Primary2D is parsed only from its documented structural
        // header and TrackID marker. Never infer GLS merely from a text token
        // such as "GLS"/"ShipIT" or from an isolated eight-character string.
        if (source in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")) {
            val glsTrackId = glsTrackIdFromPrimary2d(raw)
            if (glsTrackId != null) return CarrierPayloadMatch("GLS", glsTrackId)
        }

        // DPD Code 128 must be confirmed by scanner symbology as well as
        // its complete 28-character structure. Unknown routing identifiers
        // are deliberately left unassigned.
        if (source in setOf("Barcode:CODE_128", "Barcode:CODE_39")) {
            val code128Value = ParcelCodeNormalizer.normalize(raw)
            val isGs1Code128 = raw.trimStart().startsWith("]C1", ignoreCase = true)

            if (source == "Barcode:CODE_128" && !isGs1Code128) {
                val dpdTrackingNumber = dpdTrackingNumberFromBarcode(code128Value)
                if (dpdTrackingNumber != null) {
                    return CarrierPayloadMatch("DPD", dpdTrackingNumber)
                }
            }
        }

        // Some Hermes QR payloads wrap the shipment ID in a URL or structured
        // text. Use a 14-digit Hermes ID only when the payload itself carries
        // explicit Hermes/Shop2Shop context; otherwise 14 digits overlap with
        // DPD and FedEx and must not be guessed.
        val mayContainHermes2dLabel = source.isEmpty() ||
            source in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")
        val hermesQrId = if (mayContainHermes2dLabel) hermesIdFromQr(raw) else null
        if (hermesQrId != null) {
            // Hermes context must not hide a second carrier token in the same
            // QR payload. Refuse mixed/ambiguous payloads instead of choosing
            // the Hermes-looking substring by priority.
            val otherCarrierMatch = Regex("[A-Z0-9]{7,28}")
                .findAll(raw.uppercase(java.util.Locale.ROOT))
                .map { it.value }
                .distinct()
                .any { token ->
                    token != hermesQrId && suggest(token) != null
                }
            if (otherCarrierMatch) return null
            return CarrierPayloadMatch("Hermes", hermesQrId)
        }

        // Do not interpret arbitrary 2D payloads as generic tracking numbers.
        // Customer/order/return QR codes can contain digit strings or even text
        // that accidentally matches a carrier's broad public format (e.g. UPS
        // 1Z or DHL 10-digit). Only the explicit, carrier-context parsers above
        // may extract a shipment ID from a 2D payload.
        if (source in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")) return null

        // Code 39 is a possible GLS TrackID/reference field but is never
        // sufficient for automatic carrier inference. Its candidate handling
        // is performed by candidatesForScan() and requires manual confirmation.
        if (source == "Barcode:CODE_39") return null

        // No other scanner symbology may fall through to generic number
        // inference. Only manual entry (source empty) and the validated
        // Code 128 path may use the general carrier shape rules below.
        if (source.isNotEmpty() && source != "Barcode:CODE_128") return null

        val directCarrier = suggest(raw)
        if (directCarrier != null) {
            return CarrierPayloadMatch(directCarrier, parcelNumberFor(raw, directCarrier))
        }
        val tokens = Regex("[A-Z0-9]{7,28}")
            .findAll(raw.uppercase(java.util.Locale.ROOT))
            .map { it.value }
            .distinct()
        val matches = tokens.mapNotNull { token ->
            val carrier = suggest(token) ?: return@mapNotNull null
            CarrierPayloadMatch(carrier, parcelNumberFor(token, carrier))
        }.distinctBy { "${it.carrier}|${it.code}" }.toList()
        return matches.singleOrNull()
    }

    private fun hermesIdFromQr(raw: String): String? {
        val payload = raw.uppercase(java.util.Locale.ROOT)
        val hasHermesContext = listOf("HERMES", "MYHERMES", "SHOP2SHOP").any(payload::contains)
        if (!hasHermesContext) return null
        return Regex("(?<![A-Z0-9])(?:H[0-9]{19}|104160[0-9]{16}|[0-9]{14})(?![A-Z0-9])")
            .findAll(payload)
            .map { it.value }
            .distinct()
            .singleOrNull()
    }

    /**
     * Extracts the GLS TrackID from official ShipIT Primary2D payloads.
     * GLS documents this as an eight-character alphanumeric parcel identifier.
     * The Primary2D field layout varies with shipment origin, destination and
     * services, so do not hard-code the Austrian seven-token sample layout.
     */
    private fun glsTrackIdFromPrimary2d(raw: String): String? {
        val payload = withoutAimIdentifier(raw)
            .replace('\u001d', ' ')
            .replace('\u001e', ' ')
            .replace('\u001f', ' ')
            .replace('\u0004', ' ')
            .trim()
            .uppercase(java.util.Locale.ROOT)
        val fields = payload.split(Regex("\\s+")).filter { it.isNotBlank() }
        if (fields.size < 5) return null
        if (!Regex("^A[A-Z]{2}$").matches(fields[0])) return null

        // GLS examples use both a compact routing field ("777") and a
        // country-qualified one ("777DE" / "520AT").
        if (!Regex("^[0-9]{3}(?:[A-Z]{2})?$").matches(fields[1])) return null

        // The TrackID marker belongs to one Primary2D field. Do not join
        // neighboring fields: that could create a false match across a
        // customer/reference field boundary.
        // The marker and its optional service suffix terminate the TrackID
        // token in every official example considered here. Anchoring at the
        // end of each field prevents extracting an accidental substring from
        // unrelated routing/reference text.
        val trackIdAtFieldEnd = Regex("([A-Z0-9]{8})(?:AA[A-Z]{0,2}|CC)$")
        val candidates = fields.drop(2)
            .mapNotNull { field -> trackIdAtFieldEnd.find(field)?.groupValues?.get(1) }
            .distinct()
        return candidates.singleOrNull()
    }

    /**
     * DPD's official Aztec label payload uses ISO/IEC 15434:
     * message header ]> + RS, format 01, version 02, then GS-separated
     * fields. Field 6 (after destination ZIP, country and service) is the
     * 14-character ParcelNumber. Control characters are structural here.
     */
    private fun dpdParcelNumberFromAztec(raw: String): String? {
        val payload = withoutAimIdentifier(raw)
        if (!payload.startsWith("[)>\u001e")) return null
        val body = payload.substring(4)
        val formatTrailer = body.indexOf('\u001e')
        if (formatTrailer < 0) return null

        val fields = body.substring(0, formatTrailer).split('\u001d')
        if (fields.size < 7) return null
        if (fields[0] != "01" || fields[1] != "02") return null
        if (!Regex("^[A-Z0-9]{1,9}$").matches(fields[2])) return null
        if (!Regex("^[0-9]{3}$").matches(fields[3])) return null
        if (!Regex("^[A-Z0-9]{1,3}$").matches(fields[4])) return null
        val parcelNumber = fields[5]
        if (!Regex("^[A-Z0-9]{14}$").matches(parcelNumber)) return null
        if (fields[6] != "GEOP") return null
        return parcelNumber
    }

    /** Removes known AIM symbology identifiers returned by some scanners. */
    private fun withoutAimIdentifier(raw: String): String =
        raw.trim().replace(
            Regex("""(?i)^\](?:Q[0-6]|D[0-6]|Z[0-9A-C]|L[0-5]|C[0-4]|G0|F[024]|I[013]|A[013457]|E[034])"""),
            ""
        )

    /**
     * Extract the actual DPD tracking number from its complete 28-character
     * Code 128 payload before the code is saved or copied to the portal.
     */
    fun parcelNumberFor(raw: String, provider: String): String {
        val code = ParcelCodeNormalizer.normalize(raw)
        if (provider != "DPD") return code
        val parsedDpdTrackingNumber = dpdTrackingNumberFromBarcode(code)
            ?: dpdTrackingNumberFromManuallyConfirmedBarcode(code)
        // Never save the entire 28-character routing barcode as the parcel
        // number. If its shape is invalid, require manual entry of the actual
        // tracking ID; a user-confirmed DPD selection may use an unknown but
        // structurally valid route-database BarcodeID.
        if (code.length == 28 && parsedDpdTrackingNumber == null) return ""
        return parsedDpdTrackingNumber ?: code
    }

    private fun dpdTrackingNumberFromBarcode(code: String): String? {
        if (code.length != 28) return null
        // The first character is a routing-database BarcodeID, not a
        // universal format marker. Without the customer's DPD routing table,
        // auto-parse only the two tag values already observed and tested here.
        // Unknown BarcodeIDs remain manual rather than becoming false DPD hits.
        val tag = code.first()
        if (tag !in setOf('%', 'A')) return null
        if (!code.substring(1, 8).all { it.isLetterOrDigit() }) return null
        val trackingNumber = code.substring(8, 22)
        if (!Regex("^[A-Z0-9]{4}[0-9]{10}$").matches(trackingNumber)) return null
        if (!code.substring(22, 25).all(Char::isDigit)) return null
        if (!code.substring(25, 28).all(Char::isDigit)) return null
        return trackingNumber
    }

    /**
     * Extract the DPD shipment field after the operator has explicitly selected
     * DPD. The route database decides whether an unknown BarcodeID belongs to
     * DPD; without that database it must not be assigned automatically, but
     * the visible 28-character field structure still lets the operator confirm
     * the embedded 14-character tracking number instead of storing the whole
     * barcode value.
     */
    private fun dpdTrackingNumberFromManuallyConfirmedBarcode(code: String): String? {
        if (code.length != 28) return null
        val tag = code.first()
        if (!(tag.isLetterOrDigit() || tag == '%' || tag == '!')) return null
        if (!code.substring(1, 8).all { it.isLetterOrDigit() }) return null
        val trackingNumber = code.substring(8, 22)
        if (!Regex("^[A-Z0-9]{4}[0-9]{10}$").matches(trackingNumber)) return null
        if (!code.substring(22, 25).all(Char::isDigit)) return null
        if (!code.substring(25, 28).all(Char::isDigit)) return null
        return trackingNumber
    }

    private fun isAustrianPostIdentCode(code: String): Boolean {
        // The Hermes 104160-prefixed 22-digit family must not also trigger Austrian Post.
        if (code.startsWith("104160")) return false
        if (code.length != 22 || !code.startsWith("10") || !code.all(Char::isDigit)) return false
        // Austrian Post product-process codes documented in the current
        // Labelling & Pre-Advice Manual v6.3, Table 6 (Nov 2025).
        if (code.substring(15, 17) !in setOf("12", "10", "30", "39", "08", "01", "02", "07")) return false

        val payload = code.dropLast(1)
        var sum = 0
        var weight = 3
        // Post specifies weighting 3,1,3,1 from the first digit, left to right.
        // With 21 payload digits, iterating from the right also starts with weight 3.
        for (index in payload.lastIndex downTo 0) {
            sum += (payload[index] - '0') * weight
            weight = if (weight == 3) 1 else 3
        }
        val expectedCheckDigit = (10 - (sum % 10)) % 10
        return expectedCheckDigit == (code.last() - '0')
    }
}
