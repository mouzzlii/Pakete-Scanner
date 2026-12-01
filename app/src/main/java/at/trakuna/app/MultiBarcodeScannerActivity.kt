package at.trakuna.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.camera.view.TransformExperimental
import androidx.camera.view.transform.CoordinateTransform
import androidx.camera.view.transform.ImageProxyTransformFactory
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * On-device multi-barcode camera. Nothing is transmitted or stored.
 * A candidate is returned only after the user taps its own selection row.
 */
class MultiBarcodeScannerActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var overlayView: BarcodeOverlayView
    // ML Kit returns boxes in the rotation-adjusted input-image coordinate space.
    // Keep the transform factory's rotation/crop flags false to avoid double rotation/cropping.
    @TransformExperimental
    private val imageTransformFactory = ImageProxyTransformFactory()
    private lateinit var status: TextView
    private lateinit var candidateList: LinearLayout
    private lateinit var cameraExecutor: ExecutorService
    private val barcodeScannerDelegate = lazy { BarcodeScanning.getClient() }
    private val barcodeScanner by barcodeScannerDelegate
    @ExperimentalGetImage
    private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (isFinishing || isDestroyed) return@registerForActivityResult
        if (granted) startCamera()
        else status.text = "Kamerazugriff verweigert. Du kannst die Nummer manuell eingeben."
    }
    private var cameraProvider: ProcessCameraProvider? = null
    private var lastSignature = ""

    @ExperimentalGetImage
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cameraExecutor = Executors.newSingleThreadExecutor()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(13, 20, 26))
            setPadding(16, 16, 16, 16)
        }
        val heading = TextView(this).apply {
            text = "TRAKUNA · GANZES ETIKETT SCANNEN"
            setTextColor(Color.rgb(214, 165, 58))
            textSize = 18f
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 12)
        }
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
        overlayView = BarcodeOverlayView(this)
        val cameraFrame = FrameLayout(this).apply {
            addView(previewView, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ))
            addView(overlayView, FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
            ))
        }
        status = TextView(this).apply {
            text = "Richte die Kamera auf das vollständige Etikett."
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(0, 12, 0, 8)
        }
        candidateList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(candidateList) }
        val cancel = Button(this).apply {
            text = "ABBRECHEN"
            setOnClickListener { setResult(Activity.RESULT_CANCELED); finish() }
        }
        root.addView(heading)
        root.addView(cameraFrame, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
        ))
        root.addView(status)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.8f
        ))
        root.addView(cancel)
        setContentView(root)

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED) {
            startCamera()
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    @ExperimentalGetImage
    @TransformExperimental
    private fun startCamera() {
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            // Camera provider initialization may finish after the user has left the scanner.
            if (isFinishing || isDestroyed) return@addListener
            val provider = try {
                providerFuture.get()
            } catch (_: Exception) {
                if (!isFinishing && !isDestroyed) {
                    status.text = "Kamera konnte nicht initialisiert werden. Bitte erneut versuchen oder manuell eingeben."
                }
                return@addListener
            }
            if (isFinishing || isDestroyed) return@addListener
            cameraProvider = provider
            try {
                val preview = Preview.Builder().build().also {
                    it.setSurfaceProvider(previewView.surfaceProvider)
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                analysis.setAnalyzer(cameraExecutor) { proxy ->
                    val mediaImage = proxy.image
                    if (mediaImage == null) {
                        proxy.close()
                    } else {
                        try {
                            val sourceTransform = imageTransformFactory.getOutputTransform(proxy)
                            val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                            barcodeScanner.process(input)
                                .addOnSuccessListener { barcodes ->
                                    val candidates = barcodes.mapNotNull { barcode ->
                                        val raw = barcode.rawValue?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                                        val bounds = barcode.boundingBox
                                        val previewBounds = bounds?.let { RectF(it) }?.also { rect ->
                                            previewView.outputTransform?.let { target ->
                                                CoordinateTransform(sourceTransform, target).mapRect(rect)
                                            } ?: rect.setEmpty()
                                        }
                                        val source = sourceFor(barcode.format)
                                        val providerHint = CarrierCodeMatcher.resolvePayload(raw, source)?.carrier
                                            ?: CarrierCodeMatcher.suggest(raw)
                                        Candidate(raw, source, providerHint, previewBounds)
                                    }.distinctBy { "${it.source}|${it.raw}" }
                                        .sortedWith(
                                            compareBy<Candidate> { it.previewBounds?.top ?: Float.MAX_VALUE }
                                                .thenBy { it.previewBounds?.left ?: Float.MAX_VALUE }
                                                .thenBy { it.raw }
                                        )
                                    runOnUiThread {
                                        if (!isFinishing && !isDestroyed) showCandidates(candidates)
                                    }
                                }
                                .addOnFailureListener {
                                    runOnUiThread {
                                        if (!isFinishing && !isDestroyed) {
                                            status.text = "Barcode konnte nicht gelesen werden. Bewege das Etikett langsam."
                                        }
                                    }
                                }
                                .addOnCompleteListener { proxy.close() }
                        } catch (_: Exception) {
                            proxy.close()
                            runOnUiThread {
                                if (!isFinishing && !isDestroyed) {
                                    status.text = "Kamerabild nicht lesbar. Bitte erneut ausrichten."
                                }
                            }
                        }
                    }
                }
                bindCameraUseCases(provider, preview, analysis)
            } catch (_: Exception) {
                runCatching { provider.unbindAll() }
                if (!isFinishing && !isDestroyed) {
                    status.text = "Kamera konnte nicht gestartet werden. Prüfe die Kameraberechtigung oder gib die Nummer manuell ein."
                }
            }
        }, ContextCompat.getMainExecutor(this))
    }


    @TransformExperimental
    private fun bindCameraUseCases(
        provider: ProcessCameraProvider,
        preview: Preview,
        analysis: ImageAnalysis
    ) {
        if (isFinishing || isDestroyed) return
        val viewPort = previewView.viewPort
        if (viewPort == null) {
            status.text = "Kameravorschau wird vorbereitet …"
            var waitingForViewPort = true
            val listener = object : View.OnLayoutChangeListener {
                override fun onLayoutChange(
                    view: View,
                    left: Int,
                    top: Int,
                    right: Int,
                    bottom: Int,
                    oldLeft: Int,
                    oldTop: Int,
                    oldRight: Int,
                    oldBottom: Int
                ) {
                    if (waitingForViewPort && previewView.viewPort != null) {
                        waitingForViewPort = false
                        previewView.removeOnLayoutChangeListener(this)
                        bindCameraUseCases(provider, preview, analysis)
                    }
                }
            }
            previewView.addOnLayoutChangeListener(listener)
            previewView.post {
                if (waitingForViewPort && previewView.viewPort != null) {
                    waitingForViewPort = false
                    previewView.removeOnLayoutChangeListener(listener)
                    bindCameraUseCases(provider, preview, analysis)
                }
            }
            return
        }

        val group = UseCaseGroup.Builder()
            .setViewPort(viewPort)
            .addUseCase(preview)
            .addUseCase(analysis)
            .build()
        try {
            provider.unbindAll()
            provider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, group)
        } catch (_: Exception) {
            if (!isFinishing && !isDestroyed) {
                status.text = "Kameravorschau konnte nicht gestartet werden. Bitte erneut versuchen oder manuell eingeben."
            }
        }
    }

    private fun showCandidates(candidates: List<Candidate>) {
        overlayView.setBoxes(candidates.mapIndexedNotNull { index, candidate ->
            candidate.previewBounds?.takeUnless(RectF::isEmpty)?.let { (index + 1) to it }
        })
        val signature = candidates.joinToString("||") { "${it.source}|${it.raw}" }
        if (signature == lastSignature) return
        lastSignature = signature
        status.text = if (candidates.isEmpty()) "Kein Code erkannt. Richte das vollständige Etikett erneut aus." else "${candidates.size} Code(s) erkannt. Wähle den gewünschten Code ausdrücklich aus:"
        candidateList.removeAllViews()
        candidates.forEachIndexed { index, candidate ->
            val format = candidate.source.removePrefix("Barcode:")
            val hint = candidate.providerHint?.let { " · Anbieter-Hinweis: $it" } ?: " · Anbieter nicht eindeutig"
            val button = Button(this).apply {
                text = "${index + 1}. $format$hint\n${candidate.raw.take(64)}"
                isAllCaps = false
                setOnClickListener {
                    setResult(Activity.RESULT_OK, Intent().apply {
                        putExtra(EXTRA_RAW, candidate.raw)
                        putExtra(EXTRA_SOURCE, candidate.source)
                    })
                    finish()
                }
            }
            candidateList.addView(button, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
        if (barcodeScannerDelegate.isInitialized()) barcodeScanner.close()
        super.onDestroy()
    }

    private data class Candidate(
        val raw: String,
        val source: String,
        val providerHint: String?,
        val previewBounds: RectF?
    )

    private fun sourceFor(format: Int): String = when (format) {
        Barcode.FORMAT_QR_CODE -> "QR-Code"
        Barcode.FORMAT_DATA_MATRIX -> "DataMatrix"
        Barcode.FORMAT_PDF417 -> "PDF417"
        Barcode.FORMAT_AZTEC -> "Aztec"
        Barcode.FORMAT_CODE_128 -> "Barcode:CODE_128"
        Barcode.FORMAT_CODE_39 -> "Barcode:CODE_39"
        Barcode.FORMAT_CODE_93 -> "Barcode:CODE_93"
        Barcode.FORMAT_CODABAR -> "Barcode:CODABAR"
        Barcode.FORMAT_EAN_13 -> "Barcode:EAN_13"
        Barcode.FORMAT_EAN_8 -> "Barcode:EAN_8"
        Barcode.FORMAT_ITF -> "Barcode:ITF"
        Barcode.FORMAT_UPC_A -> "Barcode:UPC_A"
        Barcode.FORMAT_UPC_E -> "Barcode:UPC_E"
        else -> "Barcode:OTHER"
    }

    companion object {
        const val EXTRA_RAW = "trakuna.multi_scan.raw"
        const val EXTRA_SOURCE = "trakuna.multi_scan.source"
    }
}

private class BarcodeOverlayView(context: Context) : View(context) {
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(214, 165, 58)
        style = Paint.Style.STROKE
        strokeWidth = 4f
    }
    private val label = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(214, 165, 58)
        textSize = 30f
        style = Paint.Style.FILL
    }
    private var boxes: List<Pair<Int, RectF>> = emptyList()

    fun setBoxes(value: List<Pair<Int, RectF>>) {
        boxes = value.map { (number, rect) -> number to RectF(rect) }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        boxes.forEach { (number, rect) ->
            canvas.drawRect(rect, outline)
            canvas.drawText(number.toString(), rect.left + 8f, rect.top + 32f, label)
        }
    }
}
