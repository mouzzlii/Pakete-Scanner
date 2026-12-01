package at.trakuna.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * Thin adapter around Google's standard Code Scanner UI.
 * No custom camera preview, OCR, overlays, or multi-candidate selection.
 */
class GoogleBarcodeScannerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_ITF,
                Barcode.FORMAT_EAN_13,
                Barcode.FORMAT_EAN_8,
                Barcode.FORMAT_UPC_A,
                Barcode.FORMAT_UPC_E,
                Barcode.FORMAT_QR_CODE
            )
            .enableAutoZoom()
            .build()

        GmsBarcodeScanning.getClient(this, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue?.takeIf { it.isNotBlank() }
                val source = raw?.let { GoogleBarcodeSource.forFormat(barcode.format) }
                if (raw != null && source != null) {
                    setResult(Activity.RESULT_OK, Intent().apply {
                        putStringArrayListExtra(EXTRA_RAWS, arrayListOf(raw))
                        putStringArrayListExtra(EXTRA_SOURCES, arrayListOf(source))
                    })
                } else {
                    setResult(Activity.RESULT_OK, emptyResult())
                }
                finish()
            }
            .addOnCanceledListener {
                setResult(Activity.RESULT_CANCELED)
                finish()
            }
            .addOnFailureListener {
                setResult(Activity.RESULT_OK, emptyResult())
                finish()
            }
    }

    private fun emptyResult() = Intent().apply {
        putStringArrayListExtra(EXTRA_RAWS, arrayListOf())
        putStringArrayListExtra(EXTRA_SOURCES, arrayListOf())
    }

    companion object {
        const val EXTRA_RAWS = "trakuna.google_scan.raws"
        const val EXTRA_SOURCES = "trakuna.google_scan.sources"
    }
}

internal object GoogleBarcodeSource {
    fun forFormat(format: Int): String? = when (format) {
        Barcode.FORMAT_QR_CODE -> "QR-Code"
        Barcode.FORMAT_CODE_128 -> "Barcode:CODE_128"
        Barcode.FORMAT_CODE_39 -> "Barcode:CODE_39"
        Barcode.FORMAT_ITF -> "Barcode:ITF"
        Barcode.FORMAT_EAN_13 -> "Barcode:EAN_13"
        Barcode.FORMAT_EAN_8 -> "Barcode:EAN_8"
        Barcode.FORMAT_UPC_A -> "Barcode:UPC_A"
        Barcode.FORMAT_UPC_E -> "Barcode:UPC_E"
        else -> null
    }
}
