package at.trakuna.app

/**
 * Frame-level decisions do not invent a carrier, and a user-selected candidate
 * never authorizes automatic intake. Raw payloads live only in this scan dialog.
 */
internal data class ScanFrameCandidate(val raw: String, val source: String) {
    fun reviewDescription(): String {
        val match = CarrierCodeMatcher.resolvePayload(raw, source)
        val identifier = match?.code ?: CarrierCodeMatcher.gs1SsccFromPayload(raw)
            ?: raw.trim().takeIf {
                source.startsWith("Barcode:") && Regex("^[A-Z0-9%\\-]{5,120}$", RegexOption.IGNORE_CASE).matches(it)
            }
        val suffix = identifier?.takeLast(4)?.let { " · …$it" } ?: " · kein eindeutiger Identifier"
        val options = CarrierCodeMatcher.reviewCarrierOptions(raw, source)
        val carrier = when (options.size) {
            0 -> ""
            1 -> " · Vorschlag: ${options.first()}"
            else -> " · Mehrdeutig: ${options.sorted().joinToString(", ")}"
        }
        return "$source$suffix$carrier"
    }
}

internal sealed interface ScanFrameDecision {
    data object Empty : ScanFrameDecision
    data object RetailOnly : ScanFrameDecision
    data object ConflictingSymbology : ScanFrameDecision
    data object Invalid : ScanFrameDecision
    data class Single(val candidate: ScanFrameCandidate) : ScanFrameDecision
    data class Multiple(val candidates: List<ScanFrameCandidate>) : ScanFrameDecision
}

internal object ScanFrameRules {
    private const val MAX_CANDIDATES = 12

    fun classify(input: List<ScanFrameCandidate>): ScanFrameDecision {
        val candidates = input.filter { it.raw.isNotBlank() }.distinct()
        if (candidates.isEmpty()) return ScanFrameDecision.Empty
        if (candidates.size > MAX_CANDIDATES || candidates.any { candidate ->
            candidate.raw.length > 4096 || candidate.raw.any {
                it.isISOControl() && it !in setOf('\u001D', '\n', '\r', '\t')
            }
        }) return ScanFrameDecision.Invalid

        // Two scanner symbologies reporting the same payload cannot be resolved
        // by list order. Normalization here is only for comparing linear values,
        // never to turn a retail identifier into a shipment identifier.
        val conflicts = candidates.groupBy { candidate ->
            if (candidate.source.startsWith("Barcode:")) {
                ParcelCodeNormalizer.normalize(candidate.raw).ifBlank { candidate.raw.trim() }
            } else candidate.raw.trim()
        }.values.any { group -> group.map { it.source }.distinct().size > 1 }
        if (conflicts) return ScanFrameDecision.ConflictingSymbology

        val eligible = candidates.filterNot { CarrierCodeMatcher.isRetailBarcodeSource(it.source) }
        return when (eligible.size) {
            0 -> ScanFrameDecision.RetailOnly
            1 -> ScanFrameDecision.Single(eligible.first())
            else -> ScanFrameDecision.Multiple(eligible)
        }
    }
}
