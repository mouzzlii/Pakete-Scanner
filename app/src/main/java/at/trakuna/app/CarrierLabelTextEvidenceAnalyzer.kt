package at.trakuna.app

import java.text.Normalizer
import java.util.Locale
import kotlin.math.hypot

/** Normalized image coordinates (0..1), shared by barcode and OCR boxes. */
internal data class NormalizedLabelRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
) {
    init {
        require(left.isFinite() && top.isFinite() && right.isFinite() && bottom.isFinite())
        require(left in 0f..1f && top in 0f..1f && right in 0f..1f && bottom in 0f..1f)
        require(left <= right && top <= bottom)
    }

    fun gapDistance(other: NormalizedLabelRect): Float {
        val dx = maxOf(0f, maxOf(left - other.right, other.left - right))
        val dy = maxOf(0f, maxOf(top - other.bottom, other.top - bottom))
        return hypot(dx.toDouble(), dy.toDouble()).toFloat()
    }

    fun union(other: NormalizedLabelRect): NormalizedLabelRect = NormalizedLabelRect(
        minOf(left, other.left),
        minOf(top, other.top),
        maxOf(right, other.right),
        maxOf(bottom, other.bottom)
    )

    companion object {
        fun from(
            left: Float,
            top: Float,
            right: Float,
            bottom: Float,
            imageWidth: Int,
            imageHeight: Int
        ): NormalizedLabelRect? {
            if (imageWidth <= 0 || imageHeight <= 0) return null
            val l = (left / imageWidth).coerceIn(0f, 1f)
            val t = (top / imageHeight).coerceIn(0f, 1f)
            val r = (right / imageWidth).coerceIn(0f, 1f)
            val b = (bottom / imageHeight).coerceIn(0f, 1f)
            if (r <= l || b <= t) return null
            return NormalizedLabelRect(l, t, r, b)
        }
    }
}

internal data class LabelOcrRegion(
    val text: String,
    val bounds: NormalizedLabelRect
)

/**
 * Carrier OCR is supporting evidence, never a standalone tracking-number parser.
 * A carrier is returned only when its marker and a shipping cue form one nearby
 * text group which is also spatially close to the barcode. Conflicting groups
 * fail closed. The operator still confirms every parcel before it is stored.
 */
internal object CarrierLabelTextEvidenceAnalyzer {
    private const val MAX_MARKER_TO_CUE_GAP = 0.22f
    private const val MAX_LABEL_TO_BARCODE_GAP = 0.30f

    private val markerPatterns = mapOf(
        "GLS" to listOf(Regex("\\bGLS\\b"), Regex("\\bGENERAL LOGISTICS SYSTEMS?\\b")),
        "DPD" to listOf(Regex("\\bDPD\\b"), Regex("\\bGEOPOST\\b")),
        "Hermes" to listOf(Regex("\\bHERMES\\b"), Regex("\\bMYHERMES\\b"), Regex("\\bSHOP2SHOP\\b")),
        "UPS" to listOf(Regex("\\bUPS\\b"), Regex("\\bUNITED PARCEL SERVICE\\b")),
        "DHL" to listOf(Regex("\\bDHL\\b")),
        "FedEx" to listOf(Regex("\\bFEDEX\\b"), Regex("\\bFEDERAL EXPRESS\\b")),
        "Österreichische Post" to listOf(
            Regex("\\bOSTERREICHISCHE POST\\b"),
            Regex("\\bPOST AT\\b")
        )
    )

    private val shippingCuePattern = Regex(
        "\\b(SENDUNG|SENDUNGSNUMMER|PAKET|PARCEL|TRACKING|TRACK|SHIPMENT|WAYBILL|AWB|VERSAND|RECIPIENT|EMPFANGER|SHIP TO|ZUSTELLUNG)\\b"
    )

    fun inferCarrier(
        barcodeBounds: NormalizedLabelRect?,
        textRegions: List<LabelOcrRegion>
    ): String? {
        if (barcodeBounds == null || textRegions.isEmpty()) return null

        val markers = textRegions.flatMap { region ->
            val normalized = normalize(region.text)
            markerPatterns.filterValues { patterns ->
                patterns.any { it.containsMatchIn(normalized) }
            }.keys.map { carrier -> MarkerRegion(carrier, region.bounds) }
        }
        val cues = textRegions.filter { region ->
            shippingCuePattern.containsMatchIn(normalize(region.text))
        }
        if (markers.isEmpty() || cues.isEmpty()) return null

        val evidencedCarriers = markers.mapNotNull { marker ->
            val nearbyCues = cues.filter {
                marker.bounds.gapDistance(it.bounds) <= MAX_MARKER_TO_CUE_GAP
            }
            if (nearbyCues.isEmpty()) return@mapNotNull null

            val labelGroup = nearbyCues.fold(marker.bounds) { group, cue ->
                group.union(cue.bounds)
            }
            marker.carrier.takeIf {
                labelGroup.gapDistance(barcodeBounds) <= MAX_LABEL_TO_BARCODE_GAP
            }
        }.distinct()

        return evidencedCarriers.singleOrNull()
    }

    private fun normalize(value: String): String =
        Normalizer.normalize(value.uppercase(Locale.ROOT), Normalizer.Form.NFD)
            .replace("\\p{Mn}+".toRegex(), "")
            .replace("[^A-Z0-9]+".toRegex(), " ")
            .trim()

    private data class MarkerRegion(
        val carrier: String,
        val bounds: NormalizedLabelRect
    )
}
