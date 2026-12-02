package at.trakuna.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.util.Size
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Live multi-barcode scanner. The operator chooses the exact barcode that
 * should enter TRAKUNA's existing carrier-assignment rules.
 */
class MultiBarcodeScannerActivity : ComponentActivity() {
    private data class Candidate(val rawValue: String, val format: Int, val bounds: String?)

    private lateinit var previewView: PreviewView
    private lateinit var statusView: TextView
    private lateinit var candidateList: LinearLayout
    private lateinit var scanner: BarcodeScanner
    private lateinit var cameraExecutor: ExecutorService
    private var cameraProvider: ProcessCameraProvider? = null
    private val candidates = LinkedHashMap<String, Candidate>()

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) startCamera() else {
                statusView.text = "Kamerazugriff wurde nicht erlaubt."
                finish()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .enableAllPotentialBarcodes()
            .build()
        scanner = BarcodeScanning.getClient(options)
        buildScreen()

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(AndroidColor.rgb(5, 11, 7))
            setPadding(16, 12, 16, 12)
        }
        val heading = TextView(this).apply {
            text = "ETIKETT SCANNEN"
            textSize = 20f
            setTextColor(AndroidColor.rgb(214, 165, 58))
            setPadding(0, 0, 0, 8)
        }
        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
        statusView = TextView(this).apply {
            text = "Etikett vollständig ins Bild halten. Erkannte Codes erscheinen darunter."
            textSize = 13f
            setTextColor(AndroidColor.WHITE)
            setPadding(0, 8, 0, 8)
        }
        candidateList = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val scroll = ScrollView(this).apply {
            addView(candidateList)
        }
        val cancel = Button(this).apply {
            text = "ABBRECHEN"
            setOnClickListener { setResult(Activity.RESULT_CANCELED); finish() }
        }
        root.addView(heading, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(previewView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.0f
        ).apply { height = 0 })
        root.addView(statusView, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.75f
        ).apply { height = 0 })
        root.addView(cancel, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
        ))
        setContentView(root)
    }

    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            try {
                val provider = providerFuture.get()
                cameraProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val resolutionSelector = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            Size(1280, 720),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(resolutionSelector)
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(cameraExecutor, BarcodeImageAnalyzer(scanner) { found ->
                    runOnUiThread { addCandidates(found) }
                })
                provider.unbindAll()
                provider.bindToLifecycle(
                    this,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
                statusView.text = "Kamera aktiv. Erkannte Barcodes werden gesammelt – bitte den passenden Code auswählen."
            } catch (_: Exception) {
                statusView.text = "Kamera konnte nicht gestartet werden. Bitte Berechtigung und Kamerazugriff prüfen."
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun addCandidates(found: List<Candidate>) {
        var changed = false
        found.forEach { candidate ->
            if (candidates.size < MAX_CANDIDATES) {
                val key = "${candidate.format}:${candidate.rawValue}"
                if (!candidates.containsKey(key)) {
                    candidates[key] = candidate
                    changed = true
                }
            }
        }
        if (changed) {
            candidateList.removeAllViews()
            candidates.values.forEach { candidate ->
                val position = candidate.bounds?.let { " · Position $it" }.orEmpty()
                val label = "${formatName(candidate.format)} · ${candidate.rawValue.replace('\n', ' ').take(56)}$position"
                val choose = Button(this).apply {
                    text = label
                    isAllCaps = false
                    setOnClickListener {
                        val result = Intent().apply {
                            putExtra(EXTRA_RAW_VALUE, candidate.rawValue)
                            putExtra(EXTRA_SOURCE, sourceName(candidate.format))
                        }
                        setResult(Activity.RESULT_OK, result)
                        finish()
                    }
                }
                candidateList.addView(choose, LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ))
            }
            statusView.text = "${candidates.size} unterschiedliche Barcode(s) gefunden. Wähle genau den Sendungscode aus."
        }
    }

    private fun formatName(format: Int): String = when (format) {
        Barcode.FORMAT_CODE_128 -> "Code 128"
        Barcode.FORMAT_CODE_39 -> "Code 39"
        Barcode.FORMAT_QR_CODE -> "QR"
        Barcode.FORMAT_DATA_MATRIX -> "Data Matrix"
        Barcode.FORMAT_PDF417 -> "PDF417"
        Barcode.FORMAT_AZTEC -> "Aztec"
        Barcode.FORMAT_EAN_13 -> "EAN-13"
        Barcode.FORMAT_EAN_8 -> "EAN-8"
        Barcode.FORMAT_UPC_A -> "UPC-A"
        Barcode.FORMAT_UPC_E -> "UPC-E"
        Barcode.FORMAT_ITF -> "ITF"
        Barcode.FORMAT_CODABAR -> "Codabar"
        else -> "Barcode"
    }

    private fun sourceName(format: Int): String = when (format) {
        Barcode.FORMAT_CODE_128 -> "Barcode:CODE_128"
        Barcode.FORMAT_CODE_39 -> "Barcode:CODE_39"
        Barcode.FORMAT_QR_CODE -> "QR-Code"
        Barcode.FORMAT_DATA_MATRIX -> "DataMatrix"
        Barcode.FORMAT_PDF417 -> "PDF417"
        Barcode.FORMAT_AZTEC -> "Aztec"
        Barcode.FORMAT_EAN_13 -> "Barcode:EAN_13"
        Barcode.FORMAT_EAN_8 -> "Barcode:EAN_8"
        Barcode.FORMAT_UPC_A -> "Barcode:UPC_A"
        Barcode.FORMAT_UPC_E -> "Barcode:UPC_E"
        Barcode.FORMAT_ITF -> "Barcode:ITF"
        Barcode.FORMAT_CODABAR -> "Barcode:CODABAR"
        else -> "Barcode:UNKNOWN"
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        if (::scanner.isInitialized) scanner.close()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
        super.onDestroy()
    }

    private class BarcodeImageAnalyzer(
        private val scanner: BarcodeScanner,
        private val onBarcodes: (List<Candidate>) -> Unit
    ) : ImageAnalysis.Analyzer {
        @OptIn(ExperimentalGetImage::class)
        override fun analyze(imageProxy: androidx.camera.core.ImageProxy) {
            val mediaImage = imageProxy.image
            if (mediaImage == null) {
                imageProxy.close()
                return
            }
            val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
            scanner.process(image)
                .addOnSuccessListener { barcodes ->
                    val found = barcodes.mapNotNull { barcode ->
                        val raw = barcode.rawValue ?: return@mapNotNull null
                        if (raw.isBlank() || raw.toByteArray(Charsets.UTF_8).size > MAX_RAW_BYTES) {
                            return@mapNotNull null
                        }
                        val bounds = barcode.boundingBox?.let { "${it.left},${it.top},${it.right},${it.bottom}" }
                        Candidate(raw, barcode.format, bounds)
                    }
                    if (found.isNotEmpty()) onBarcodes(found)
                }
                .addOnCompleteListener { imageProxy.close() }
        }
    }

    companion object {
        const val EXTRA_RAW_VALUE = "at.trakuna.app.EXTRA_RAW_VALUE"
        const val EXTRA_SOURCE = "at.trakuna.app.EXTRA_SOURCE"
        private const val MAX_CANDIDATES = 20
        private const val MAX_RAW_BYTES = 8192
    }
}
