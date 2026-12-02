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
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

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
    // Only shipment-label symbologies are analyzed. Retail EAN/UPC and generic
    // product formats are intentionally excluded before carrier classification.
    private val barcodeScannerDelegate = lazy {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_AZTEC
            )
            .build()
        BarcodeScanning.getClient(options)
    }
    private val barcodeScanner by barcodeScannerDelegate
    private val textRecognizerDelegate = lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val textRecognizer by textRecognizerDelegate
    private val frameProcessing = AtomicBoolean(false)
    @ExperimentalGetImage
    private val cameraPermissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (isFinishing || isDestroyed) return@registerForActivityResult
        if (granted) startCamera()
        else status.text = "Kamerazugriff verweigert. Du kannst die Nummer manuell eingeben."
    }
    private var cameraProvider: ProcessCameraProvider? = null
    private var lastSignature = ""
    @Volatile private var lastBarcodeDetectedAtMs = 0L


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
            text = "TRAKUNA KAMERA-SCANNER · GANZES ETIKETT"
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
                            android.util.Size(1280, 720),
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
                    } else if (!frameProcessing.compareAndSet(false, true)) {
                        proxy.close()
                    } else {
                        try {
                            val sourceTransform = imageTransformFactory.getOutputTransform(proxy)
                            val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                            barcodeScanner.process(input)
                                .addOnSuccessListener { barcodes ->
                                    if (barcodes.isEmpty()) {
                                        val lastSeen = lastBarcodeDetectedAtMs
                                        if (lastSeen > 0L && SystemClock.elapsedRealtime() - lastSeen >= 1_500L) {
                                            lastBarcodeDetectedAtMs = 0L
                                            runOnUiThread {
                                                if (!isFinishing && !isDestroyed) {
                                                    // Expire old frame candidates after the label leaves the camera view.
                                                    showCandidates(emptyList())
                                                }
                                            }
                                        }
                                        proxy.close()
                                        frameProcessing.set(false)
                                    } else {
                                        lastBarcodeDetectedAtMs = SystemClock.elapsedRealtime()
                                        val finishCandidates: (List<LabelOcrRegion>) -> Unit = { textRegions ->
                                            val candidates = barcodes.mapNotNull { barcode ->
                                                val raw = barcode.rawValue?.takeIf { it.isNotBlank() }
                                                    ?: return@mapNotNull null
                                                val source = sourceFor(barcode.format)
                                                val bounds = barcode.boundingBox
                                                val normalizedBounds = bounds?.let {
                                                    NormalizedLabelRect.from(
                                                        it.left.toFloat(), it.top.toFloat(),
                                                        it.right.toFloat(), it.bottom.toFloat(),
                                                        input.width, input.height
                                                    )
                                                }
                                                val textCarrier = CarrierLabelTextEvidenceAnalyzer
                                                    .inferCarrier(normalizedBounds, textRegions)
                                                if (!CarrierCodeMatcher.isSupportedParcelLabel(raw, source, textCarrier)) {
                                                    return@mapNotNull null
                                                }

                                                val parsedCarrier = CarrierCodeMatcher.resolvePayload(raw, source)?.carrier
                                                val formatCarrier = CarrierCodeMatcher.suggest(raw)
                                                val providerHint = parsedCarrier ?: formatCarrier ?: textCarrier
                                                val evidenceSource = when {
                                                    parsedCarrier != null -> "Sendungscode"
                                                    formatCarrier != null -> "Nummernformat"
                                                    textCarrier != null -> "Etikettentext"
                                                    else -> null
                                                }
                                                val previewBounds = bounds?.let { RectF(it) }?.also { rect ->
                                                    previewView.outputTransform?.let { target ->
                                                        CoordinateTransform(sourceTransform, target).mapRect(rect)
                                                    } ?: rect.setEmpty()
                                                }
                                                Candidate(raw, source, providerHint, evidenceSource, previewBounds)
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

                                        try {
                                            textRecognizer.process(input)
                                                .addOnSuccessListener { visionText ->
                                                    val textRegions = visionText.textBlocks.mapNotNull { block ->
                                                        val box = block.boundingBox ?: return@mapNotNull null
                                                        val normalized = NormalizedLabelRect.from(
                                                            box.left.toFloat(), box.top.toFloat(),
                                                            box.right.toFloat(), box.bottom.toFloat(),
                                                            input.width, input.height
                                                        ) ?: return@mapNotNull null
                                                        LabelOcrRegion(block.text, normalized)
                                                    }
                                                    finishCandidates(textRegions)
                                                }
                                                .addOnFailureListener {
                                                    // If OCR fails, only the existing deterministic carrier
                                                    // parsers may admit a code. No carrier is guessed.
                                                    finishCandidates(emptyList())
                                                }
                                                .addOnCompleteListener {
                                                    proxy.close()
                                                    frameProcessing.set(false)
                                                }
                                        } catch (_: Exception) {
                                            finishCandidates(emptyList())
                                            proxy.close()
                                            frameProcessing.set(false)
                                        }
                                    }
                                }
                                .addOnFailureListener {
                                    runOnUiThread {
                                        if (!isFinishing && !isDestroyed) {
                                            status.text = "Barcode konnte nicht gelesen werden. Bewege das Etikett langsam."
                                        }
                                    }
                                    proxy.close()
                                    frameProcessing.set(false)
                                }
                        } catch (_: Exception) {
                            proxy.close()
                            frameProcessing.set(false)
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
        val signature = candidates.joinToString("||") {
            "${it.source}|${it.raw}|${it.providerHint.orEmpty()}|${it.evidenceSource.orEmpty()}"
        }
        if (signature == lastSignature) return
        lastSignature = signature
        currentCandidates = candidates
        selectedCandidateKeys.clear()
        selectedCandidateKeys.addAll(candidates.map(::candidateKey))
        status.text = if (candidates.isEmpty()) {
            "Kein Code erkannt. Etikett vollständig, scharf und gut beleuchtet halten; bei Strichcodes näher herangehen."
        } else {
            "${candidates.size} Code(s) erkannt. Alle sind vorausgewählt; entferne bei Bedarf Häkchen."
        }
        candidateList.removeAllViews()
        candidates.forEachIndexed { index, candidate ->
            val format = candidate.source.removePrefix("Barcode:")
            val hint = candidate.providerHint?.let {
                " · $it${candidate.evidenceSource?.let { source -> " ($source)" }.orEmpty()}"
            } ?: " · Anbieter offen"
            val checkBox = CheckBox(this).apply {
                text = "${index + 1}. $format$hint\n${candidate.raw.take(80)}"
                setTextColor(Color.WHITE)
                isChecked = true
                setOnCheckedChangeListener { _, checked ->
                    val key = candidateKey(candidate)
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
            putStringArrayListExtra(EXTRA_CARRIERS, ArrayList(selected.map { it.providerHint.orEmpty() }))
            putStringArrayListExtra(EXTRA_EVIDENCE, ArrayList(selected.map { it.evidenceSource.orEmpty() }))
            putFloatArrayExtra(EXTRA_CENTER_XS, FloatArray(selected.size) { index ->
                selected[index].previewBounds?.let { (it.centerX() / previewView.width.coerceAtLeast(1)).coerceIn(0f, 1f) }
                    ?: Float.NaN
            })
            putFloatArrayExtra(EXTRA_CENTER_YS, FloatArray(selected.size) { index ->
                selected[index].previewBounds?.let { (it.centerY() / previewView.height.coerceAtLeast(1)).coerceIn(0f, 1f) }
                    ?: Float.NaN
            })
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
        val evidenceSource: String?,
        val previewBounds: RectF?
    )

    private fun sourceFor(format: Int): String = when (format) {
        Barcode.FORMAT_QR_CODE -> "QR-Code"
        Barcode.FORMAT_DATA_MATRIX -> "DataMatrix"
        Barcode.FORMAT_PDF417 -> "PDF417"
        Barcode.FORMAT_AZTEC -> "Aztec"
        Barcode.FORMAT_CODE_128 -> "Barcode:CODE_128"
        Barcode.FORMAT_CODE_39 -> "Barcode:CODE_39"
        else -> "Barcode:OTHER"
    }

    companion object {
        const val EXTRA_RAWS = "trakuna.google_scan.raws"
        const val EXTRA_SOURCES = "trakuna.google_scan.sources"
        const val EXTRA_CARRIERS = "trakuna.google_scan.carriers"
        const val EXTRA_EVIDENCE = "trakuna.google_scan.evidence"
        const val EXTRA_CENTER_XS = "trakuna.google_scan.center_xs"
        const val EXTRA_CENTER_YS = "trakuna.google_scan.center_ys"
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
