package at.trakuna.app

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning

/**
 * TRAKUNA uses Google's standard Code Scanner UI.
 * Camera access is delegated to Google Play services; this app requests no
 * CAMERA permission and does not run a custom camera preview.
 */
class GoogleBarcodeScannerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val options = GmsBarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_AZTEC
            )
            .enableAutoZoom()
            .build()

        GmsBarcodeScanning.getClient(this, options)
            .startScan()
            .addOnSuccessListener { barcode ->
                val raw = barcode.rawValue?.takeIf { it.isNotBlank() && it.length <= 4096 }
                val source = raw?.let { GoogleBarcodeSource.forFormat(barcode.format) }
                if (raw != null && source != null) {
                    setResult(Activity.RESULT_OK, resultIntent(raw, source))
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
                // Fail closed and distinguish a missing/unavailable Play Services
                // scanner module from a valid scan that simply found no barcode.
                setResult(
                    Activity.RESULT_OK,
                    emptyResult("Google Code Scanner ist nicht verfügbar. Prüfe Google Play-Dienste und die Internetverbindung für den ersten Modul-Download.")
                )
                finish()
            }
    }

    private fun resultIntent(raw: String, source: String) = Intent().apply {
        putStringArrayListExtra(EXTRA_RAWS, arrayListOf(raw))
        putStringArrayListExtra(EXTRA_SOURCES, arrayListOf(source))
        // Carrier assignment remains in CarrierCodeMatcher and the review step.
        putStringArrayListExtra(EXTRA_CARRIERS, arrayListOf(""))
        putStringArrayListExtra(EXTRA_EVIDENCE, arrayListOf(""))
    }

    private fun emptyResult(error: String? = null) = Intent().apply {
        putStringArrayListExtra(EXTRA_RAWS, arrayListOf())
        putStringArrayListExtra(EXTRA_SOURCES, arrayListOf())
        putStringArrayListExtra(EXTRA_CARRIERS, arrayListOf())
        putStringArrayListExtra(EXTRA_EVIDENCE, arrayListOf())
        error?.let { putExtra(EXTRA_ERROR, it) }
    }

    companion object {
        const val EXTRA_RAWS = "trakuna.google_scan.raws"
        const val EXTRA_SOURCES = "trakuna.google_scan.sources"
        const val EXTRA_CARRIERS = "trakuna.google_scan.carriers"
        const val EXTRA_EVIDENCE = "trakuna.google_scan.evidence"
        const val EXTRA_ERROR = "trakuna.google_scan.error"
    }
}

/** Pure symbology mapping, kept separate so unsupported retail codes stay excluded. */
internal object GoogleBarcodeSource {
    fun forFormat(format: Int): String? = when (format) {
        Barcode.FORMAT_CODE_128 -> "Barcode:CODE_128"
        Barcode.FORMAT_CODE_39 -> "Barcode:CODE_39"
        Barcode.FORMAT_QR_CODE -> "QR-Code"
        Barcode.FORMAT_DATA_MATRIX -> "DataMatrix"
        Barcode.FORMAT_PDF417 -> "PDF417"
        Barcode.FORMAT_AZTEC -> "Aztec"
        else -> null
    }
}
