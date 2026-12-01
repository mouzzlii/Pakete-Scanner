package at.trakuna.app

/**
 * One physical target size for every provider label.
 * PDF dimensions use points (1 pt = 1/72 inch); 283 × 425 pt is
 * approximately 100 × 150 mm.
 */
internal object StandardLabelFormat {
    const val WIDTH_POINTS = 283
    const val HEIGHT_POINTS = 425
    const val RENDER_SCALE = 4 // 288 dpi at PDF's 72-point coordinate scale.

    data class Fit(
        val left: Float,
        val top: Float,
        val width: Float,
        val height: Float
    )

    /**
     * Finds an IPP media keyword that explicitly represents 100 × 150 mm / 4 × 6 in.
     * Unknown or generic media names are deliberately not accepted.
     */
    fun findSupportedMedia(supported: List<String>): String? =
        supported.firstOrNull { value ->
            value.length <= 128 &&
                value.matches(Regex("[A-Za-z0-9._-]+")) &&
                Regex("(?i).*(100.?x.?150|4.?x.?6).*").matches(value)
        }

    /** Fit without cropping or stretching; unused space is centered. */
    fun fit(sourceWidth: Float, sourceHeight: Float): Fit? {
        if (!sourceWidth.isFinite() || !sourceHeight.isFinite() ||
            sourceWidth <= 0f || sourceHeight <= 0f
        ) return null

        val scale = minOf(
            WIDTH_POINTS / sourceWidth,
            HEIGHT_POINTS / sourceHeight
        )
        val width = sourceWidth * scale
        val height = sourceHeight * scale
        return Fit(
            left = (WIDTH_POINTS - width) / 2f,
            top = (HEIGHT_POINTS - height) / 2f,
            width = width,
            height = height
        )
    }
}
