package at.trakuna.app

/** Temporary in-memory scan entry. No recipient or warehouse data is stored. */
internal data class ScanBatchItem(
    val id: String,
    val code: String,
    val carrierId: String?
)

internal sealed interface ScanBatchAddResult {
    data class Added(val item: ScanBatchItem) : ScanBatchAddResult
    data object Duplicate : ScanBatchAddResult
    data class Rejected(val reason: String) : ScanBatchAddResult
}

/** Pure rules for the temporary multi-parcel scan batch. */
internal object ScanBatchWorkflow {
    fun add(existing: List<ScanBatchItem>, rawCode: String, id: String): ScanBatchAddResult {
        val raw = rawCode.trim()
        if (raw.isBlank()) return ScanBatchAddResult.Rejected("Leerer Barcode kann nicht übernommen werden.")
        if (raw.length > 160 || raw.any(Char::isISOControl)) {
            return ScanBatchAddResult.Rejected("Der Barcode ist ungültig oder zu lang.")
        }

        val detectedName = CarrierDetector.detect(raw)
        val detectedCarrierId = detectedName?.let { CarrierRegistry.byDisplayName(it)?.id }
        val code = if (detectedCarrierId == "gls") {
            CarrierDetector.extractGlsTrackId(raw) ?: CarrierDetector.normalize(raw)
        } else {
            CarrierDetector.normalize(raw)
        }
        if (code.isBlank() || code.length > 120) {
            return ScanBatchAddResult.Rejected("Der Barcode konnte nicht sicher normalisiert werden.")
        }
        if (existing.any { it.code.equals(code, ignoreCase = true) }) {
            return ScanBatchAddResult.Duplicate
        }
        return ScanBatchAddResult.Added(
            ScanBatchItem(id = id, code = code, carrierId = detectedCarrierId)
        )
    }

    fun assignCarrier(
        existing: List<ScanBatchItem>,
        itemId: String,
        carrierId: String
    ): List<ScanBatchItem> {
        if (CarrierRegistry.byId(carrierId) == null) return existing
        return existing.map { if (it.id == itemId) it.copy(carrierId = carrierId) else it }
    }

    fun remove(existing: List<ScanBatchItem>, itemId: String): List<ScanBatchItem> =
        existing.filterNot { it.id == itemId }

    fun canConfirm(items: List<ScanBatchItem>): Boolean =
        items.isNotEmpty() && items.all { it.carrierId != null && CarrierRegistry.byId(it.carrierId) != null }

    fun grouped(items: List<ScanBatchItem>): Map<String, List<ScanBatchItem>> =
        items.filter { it.carrierId != null }.groupBy { it.carrierId!! }
}
