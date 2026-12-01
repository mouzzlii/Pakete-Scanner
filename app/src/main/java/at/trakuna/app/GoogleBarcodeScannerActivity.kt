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
import android.os.SystemClock
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.CheckBox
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
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.camera.view.TransformExperimental
import androidx.camera.view.transform.CoordinateTransform
import androidx.camera.view.transform.ImageProxyTransformFactory
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * The single TRAKUNA Google ML Kit scanner. All detected label codes are
 * collected on-device; the employee confirms the selected codes before intake.
 */
class GoogleBarcodeScannerActivity : ComponentActivity() {
    private lateinit var previewView: PreviewView
    private lateinit var overlayView: BarcodeOverlayView
    // ML Kit returns boxes in the rotation-adjusted input-image coordinate space.
    // Keep the transform factory's rotation/crop flags false to avoid double rotation/cropping.
    @TransformExperimental
    private val imageTransformFactory = ImageProxyTransformFactory()
    private lateinit var status: TextView
    private lateinit var candidateList: LinearLayout
    private lateinit var acceptButton: Button
    private var currentCandidates: List<Candidate> = emptyList()
    private val selectedCandidateKeys = linkedSetOf<String>()
    private lateinit var cameraExecutor: ExecutorService
    private val barcodeScannerDelegate = lazy {
        val options = BarcodeScannerOptions.Builder()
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
            .build()
        BarcodeScanning.getClient(options)
    }
    private val barcodeScanner by barcodeScannerDelegate
    private val textRecognizerDelegate = lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }
    private val textRecognizer by textRecognizerDelegate
    private val ocrInFlight = AtomicBoolean(false)
    @Volatile private var lastOcrAt = 0L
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
            text = "GOOGLE SCANNER · GANZES ETIKETT"
            setTextColor(Color.rgb(214, 165, 58))
            textSize = 18f
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 12)
        }
        previewView = PreviewView(this).apply {
            scaleType = PreviewView.ScaleType.FIT_CENTER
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
            text = "Halte das vollständige Etikett ruhig und scharf im Bild. Bei schmalen Strichcodes näher herangehen."
            setTextColor(Color.WHITE)
            textSize = 14f
            setPadding(0, 12, 0, 8)
        }
        candidateList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply { addView(candidateList) }
        acceptButton = Button(this).apply {
            text = "AUSGEWÄHLTE CODES ÜBERNEHMEN · 0"
            isEnabled = false
            setOnClickListener { acceptSelectedCandidates() }
        }
        val cancel = Button(this).apply {
            text = "ABBRECHEN"
            setOnClickListener { setResult(Activity.RESULT_CANCELED); finish() }
        }
        root.addView(heading)
        root.addView(cameraFrame, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 1.35f
        ))
        root.addView(status)
        root.addView(scroll, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, 0, 0.65f
        ))
        root.addView(acceptButton)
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
                val analysisResolution = ResolutionSelector.Builder()
                    .setResolutionStrategy(
                        ResolutionStrategy(
                            android.util.Size(1920, 1080),
                            ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                        )
                    )
                    .build()
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(analysisResolution)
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
                                        val source = sourceFor(barcode.format) ?: return@mapNotNull null
                                        // Do not display arbitrary label text encoded in a barcode.
                                        // A 1D/QR candidate must yield a supported shipment identifier.
                                        val match = CarrierCodeMatcher.resolvePayload(raw, source)
                                            ?: return@mapNotNull null
                                        val bounds = barcode.boundingBox
                                        val previewBounds = bounds?.let { RectF(it) }?.also { rect ->
                                            previewView.outputTransform?.let { target ->
                                                CoordinateTransform(sourceTransform, target).mapRect(rect)
                                            } ?: rect.setEmpty()
                                        }
                                        Candidate(raw, source, match.carrier, previewBounds)
                                    }.distinctBy { "${it.source}|${it.raw}" }
                                        .sortedWith(
                                            compareBy<Candidate> { it.previewBounds?.top ?: Float.MAX_VALUE }
                                                .thenBy { it.previewBounds?.left ?: Float.MAX_VALUE }
                                                .thenBy { it.raw }
                                        )
                                    if (candidates.isNotEmpty()) {
                                        runOnUiThread {
                                            if (!isFinishing && !isDestroyed) showCandidates(candidates)
                                        }
                                        proxy.close()
                                    } else if (ocrInFlight.compareAndSet(false, true) &&
                                        SystemClock.elapsedRealtime() - lastOcrAt >= 900L) {
                                        lastOcrAt = SystemClock.elapsedRealtime()
                                        textRecognizer.process(input)
                                            .addOnSuccessListener { visionText ->
                                                val ocrCandidates = TrackingNumberOcrExtractor.extract(visionText.text)
                                                    .map { number ->
                                                        Candidate(number, "OCR-Text", CarrierCodeMatcher.suggest(number), null)
                                                    }
                                                if (ocrCandidates.isNotEmpty()) {
                                                    runOnUiThread {
                                                        if (!isFinishing && !isDestroyed) showCandidates(ocrCandidates)
                                                    }
                                                }
                                            }
                                            .addOnFailureListener {
                                                runOnUiThread {
                                                    if (!isFinishing && !isDestroyed) {
                                                        status.text = "Keine passende Sendungsnummer erkannt. Etikett scharf halten oder manuell eingeben."
                                                    }
                                                }
                                            }
                                            .addOnCompleteListener {
                                                ocrInFlight.set(false)
                                                proxy.close()
                                            }
                                    } else {
                                        proxy.close()
                                    }
                                }
                                .addOnFailureListener {
                                    runOnUiThread {
                                        if (!isFinishing && !isDestroyed) {
                                            status.text = "Barcode konnte nicht gelesen werden. Bewege das Etikett langsam."
                                        }
                                    }
                                    proxy.close()
                                }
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
        if (candidates.isEmpty()) return
        // Strict priority: confirmed linear barcode > confirmed QR payload > OCR fallback.
        // A newly discovered higher-priority source replaces lower-priority results;
        // lower-priority noise can never be added beside a better shipment identifier.
        val incomingPriority = candidates.minOf { priorityFor(it.source) }
        val currentPriority = currentCandidates.minOfOrNull { priorityFor(it.source) } ?: Int.MAX_VALUE
        if (incomingPriority > currentPriority) return
        val replaceLowerPriority = incomingPriority < currentPriority
        val mergedByKey = linkedMapOf<String, Candidate>()
        if (!replaceLowerPriority) currentCandidates.forEach { mergedByKey[candidateKey(it)] = it }
        candidates.forEach { mergedByKey[candidateKey(it)] = it }
        val merged = mergedByKey.values.sortedWith(
            compareBy<Candidate> { it.previewBounds?.top ?: Float.MAX_VALUE }
                .thenBy { it.previewBounds?.left ?: Float.MAX_VALUE }
                .thenBy { it.raw }
        )
        overlayView.setBoxes(merged.mapIndexedNotNull { index, candidate ->
            candidate.previewBounds?.takeUnless(RectF::isEmpty)?.let { (index + 1) to it }
        })
        val signature = merged.joinToString("||") { "${it.source}|${it.raw}" }
        if (signature == lastSignature) return
        val previousKeys = if (replaceLowerPriority) emptySet() else currentCandidates.map(::candidateKey).toSet()
        if (replaceLowerPriority) selectedCandidateKeys.clear()
        currentCandidates = merged
        // Only newly discovered codes start selected. Existing manual choices
        // remain intact even when ML Kit's per-frame detections fluctuate.
        merged.filter { candidateKey(it) !in previousKeys }
            .forEach { selectedCandidateKeys.add(candidateKey(it)) }
        lastSignature = signature
        val tierLabel = when (priorityFor(merged.first().source)) {
            0 -> "Strichcode"
            1 -> "QR-Code"
            else -> "gedruckte Sendungsnummer"
        }
        status.text = "$tierLabel priorisiert · ${merged.size} passende Kennung(en). Andere Erkennungsarten werden nur bei Bedarf verwendet."
        candidateList.removeAllViews()
        merged.forEachIndexed { index, candidate ->
            val format = candidate.source.removePrefix("Barcode:")
            val hint = candidate.providerHint?.let { " · $it" } ?: " · Anbieter offen"
            val key = candidateKey(candidate)
            val checkBox = CheckBox(this).apply {
                text = "${index + 1}. $format$hint\n${candidate.raw.take(80)}"
                setTextColor(Color.WHITE)
                isChecked = key in selectedCandidateKeys
                setOnCheckedChangeListener { _, checked ->
                    if (checked) selectedCandidateKeys.add(key) else selectedCandidateKeys.remove(key)
                    updateAcceptButton()
                }
            }
            candidateList.addView(checkBox, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ))
        }
        updateAcceptButton()
    }

    private fun priorityFor(source: String): Int = when {
        source.startsWith("Barcode:") -> 0
        source == "QR-Code" -> 1
        source == "OCR-Text" -> 2
        else -> 99
    }

    private fun candidateKey(candidate: Candidate): String = "${candidate.source}|${candidate.raw}"

    private fun updateAcceptButton() {
        val count = selectedCandidateKeys.size
        acceptButton.isEnabled = count > 0
        acceptButton.text = "AUSGEWÄHLTE CODES ÜBERNEHMEN · $count"
    }

    private fun acceptSelectedCandidates() {
        val selected = currentCandidates.filter { candidateKey(it) in selectedCandidateKeys }
        if (selected.isEmpty()) return
        setResult(Activity.RESULT_OK, Intent().apply {
            putStringArrayListExtra(EXTRA_RAWS, ArrayList(selected.map { it.raw }))
            putStringArrayListExtra(EXTRA_SOURCES, ArrayList(selected.map { it.source }))
        })
        finish()
    }

    override fun onDestroy() {
        cameraProvider?.unbindAll()
        if (::cameraExecutor.isInitialized) cameraExecutor.shutdown()
        if (barcodeScannerDelegate.isInitialized()) barcodeScanner.close()
        if (textRecognizerDelegate.isInitialized()) textRecognizer.close()
        super.onDestroy()
    }

    private data class Candidate(
        val raw: String,
        val source: String,
        val providerHint: String?,
        val previewBounds: RectF?
    )

    private fun sourceFor(format: Int): String? = when (format) {
        Barcode.FORMAT_QR_CODE -> "QR-Code"
        Barcode.FORMAT_CODE_128 -> "Barcode:CODE_128"
        Barcode.FORMAT_CODE_39 -> "Barcode:CODE_39"
        Barcode.FORMAT_ITF -> "Barcode:ITF"
        Barcode.FORMAT_EAN_13 -> "Barcode:EAN_13"
        Barcode.FORMAT_EAN_8 -> "Barcode:EAN_8"
        Barcode.FORMAT_UPC_A -> "Barcode:UPC_A"
        Barcode.FORMAT_UPC_E -> "Barcode:UPC_E"
        else -> null // Ignore DataMatrix, PDF417, Aztec and non-priority symbologies.
    }

    companion object {
        const val EXTRA_RAWS = "trakuna.google_scan.raws"
        const val EXTRA_SOURCES = "trakuna.google_scan.sources"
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
