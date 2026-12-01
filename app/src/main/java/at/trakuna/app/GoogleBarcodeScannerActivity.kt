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
import com.google.android.gms.tasks.Tasks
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
    private val textRecognizerDelegate = lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val textRecognizer by textRecognizerDelegate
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
                        runOnUiThread {
                            if (!isFinishing && !isDestroyed) showCandidates(emptyList())
                        }
                    } else {
                        try {
                            val sourceTransform = imageTransformFactory.getOutputTransform(proxy)
                            val input = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                            // Barcode and full-label OCR analyze the same camera frame in parallel.
                            // Keep ImageProxy open until both on-device ML Kit tasks have completed.
                            val barcodeTask = barcodeScanner.process(input)
                            val textTask = textRecognizer.process(input)
                            Tasks.whenAllComplete(barcodeTask, textTask).addOnCompleteListener {
                                val candidates = mutableListOf<Candidate>()
                                if (barcodeTask.isSuccessful) {
                                    barcodeTask.result.orEmpty().mapNotNullTo(candidates) { barcode ->
                                        val raw = barcode.rawValue?.takeIf { it.isNotBlank() } ?: return@mapNotNullTo null
                                        val source = sourceFor(barcode.format) ?: return@mapNotNullTo null
                                        // A machine-readable code must match a supported shipment format.
                                        val match = CarrierCodeMatcher.resolvePayload(raw, source)
                                            ?: return@mapNotNullTo null
                                        val previewBounds = barcode.boundingBox?.let { RectF(it) }?.also { rect ->
                                            previewView.outputTransform?.let { target ->
                                                CoordinateTransform(sourceTransform, target).mapRect(rect)
                                            } ?: rect.setEmpty()
                                        }
                                        Candidate(raw, source, match.carrier, match.code, previewBounds)
                                    }
                                }
                                if (textTask.isSuccessful) {
                                    textTask.result?.textBlocks.orEmpty()
                                        .flatMap { it.lines }
                                        .mapNotNullTo(candidates) { line ->
                                            val raw = line.text.trim()
                                            if (raw.length !in 7..128) return@mapNotNullTo null
                                            // OCR is evidence only when the complete recognized line
                                            // independently resolves to one known carrier identifier.
                                            // Arbitrary product numbers and ambiguous digit strings are rejected.
                                            val match = CarrierCodeMatcher.resolvePayload(raw, "OCR-Text")
                                                ?: return@mapNotNullTo null
                                            val previewBounds = line.boundingBox?.let { RectF(it) }?.also { rect ->
                                                previewView.outputTransform?.let { target ->
                                                    CoordinateTransform(sourceTransform, target).mapRect(rect)
                                                } ?: rect.setEmpty()
                                            }
                                            Candidate(match.code, "OCR-Text", match.carrier, match.code, previewBounds)
                                        }
                                }
                                val distinctCandidates = candidates
                                    // For the same resolved shipment ID, keep the strongest evidence:
                                    // linear barcode, then QR, then OCR. This priority is per ID,
                                    // never global across the camera frame.
                                    .sortedBy { priorityFor(it.source) }
                                    .distinctBy { "${it.providerHint}|${it.resolvedCode}" }
                                    .sortedWith(
                                        compareBy<Candidate> { it.previewBounds?.top ?: Float.MAX_VALUE }
                                            .thenBy { it.previewBounds?.left ?: Float.MAX_VALUE }
                                            .thenBy { priorityFor(it.source) }
                                            .thenBy { it.raw }
                                    )
                                runOnUiThread {
                                    if (!isFinishing && !isDestroyed) {
                                        if (barcodeTask.isSuccessful || textTask.isSuccessful) {
                                            showCandidates(distinctCandidates)
                                        } else {
                                            showCandidates(emptyList())
                                            status.text = "Etikett konnte nicht gelesen werden. Bitte ruhiger halten oder manuell eingeben."
                                        }
                                    }
                                }
                                proxy.close()
                            }
                        } catch (_: Exception) {
                            proxy.close()
                            runOnUiThread {
                                if (!isFinishing && !isDestroyed) {
                                    showCandidates(emptyList())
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
        // Keep a brief grace period for intermittent frame-to-frame ML Kit
        // misses, but never carry a code indefinitely into the next parcel.
        val now = SystemClock.elapsedRealtime()
        val mergedByKey = linkedMapOf<String, Candidate>()
        currentCandidates
            .filter { now - it.lastSeenAt <= CANDIDATE_RETENTION_MS }
            .forEach { mergedByKey[candidateKey(it)] = it }
        candidates.forEach { candidate ->
            val key = candidateKey(candidate)
            val previous = mergedByKey[key]
            if (
                previous == null ||
                candidate.source == previous.source ||
                priorityFor(candidate.source) < priorityFor(previous.source)
            ) {
                // Refresh the timestamp when the same evidence source sees this ID
                // again. Lower-priority evidence does not extend a stale barcode's
                // lifetime; it can take over after the 1.8-second grace period.
                mergedByKey[key] = candidate
            }
        }

        // Never apply a global source priority to the camera frame: separate
        // parcels may legitimately expose different symbologies side by side.
        val merged = mergedByKey.values.sortedWith(
            compareBy<Candidate> { it.previewBounds?.top ?: Float.MAX_VALUE }
                .thenBy { it.previewBounds?.left ?: Float.MAX_VALUE }
                .thenBy { priorityFor(it.source) }
                .thenBy { it.raw }
        )
        val currentKeys = merged.map(::candidateKey).toSet()
        selectedCandidateKeys.retainAll(currentKeys)
        // Never preselect every newly detected code: on a label with both a
        // barcode and OCR, that would disable confirmation or invite mistakes.
        // The worker explicitly chooses one candidate until shipment grouping exists.
        currentCandidates = merged

        overlayView.setBoxes(merged.mapIndexedNotNull { index, candidate ->
            candidate.previewBounds?.takeUnless(RectF::isEmpty)?.let { (index + 1) to it }
        })
        val signature = merged.joinToString("||") { "${it.source}|${it.raw}" }
        if (signature == lastSignature) {
            updateAcceptButton()
            return
        }
        lastSignature = signature
        if (merged.isEmpty()) {
            status.text = "Keine passende Sendungskennung im Bild. Halte das Etikett ruhig oder gib die Nummer manuell ein."
        } else {
            val sourceCount = merged.map { it.source }.distinct().size
            status.text = "${merged.size} passende Kennung(en) aus ${sourceCount} Erkennungsart(en). Jede Auswahl einzeln prüfen."
        }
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

    private fun candidateKey(candidate: Candidate): String =
        "${candidate.providerHint.orEmpty()}|${candidate.resolvedCode}"

    private fun updateAcceptButton() {
        val count = selectedCandidateKeys.size
        // Until spatial label grouping exists, only one code may enter the
        // single-parcel review flow. This prevents sibling service/reference
        // codes from one label being saved as separate shipments.
        acceptButton.isEnabled = count == 1
        acceptButton.text = if (count == 1) {
            "EINE SENDUNG PRÜFEN"
        } else {
            "GENAU EINEN CODE AUSWÄHLEN · $count"
        }
    }

    private fun acceptSelectedCandidates() {
        val selected = currentCandidates.filter { candidateKey(it) in selectedCandidateKeys }
        if (selected.size != 1) {
            status.text = "Bitte genau eine Sendungskennung auswählen. Mehrfachcodes eines Etiketts werden erst nach sicherer Etikett-Gruppierung gemeinsam verarbeitet."
            return
        }
        setResult(Activity.RESULT_OK, Intent().apply {
            putStringArrayListExtra(EXTRA_RAWS, arrayListOf(selected.single().raw))
            putStringArrayListExtra(EXTRA_SOURCES, arrayListOf(selected.single().source))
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
        val resolvedCode: String,
        val previewBounds: RectF?,
        val lastSeenAt: Long = SystemClock.elapsedRealtime()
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
        private const val CANDIDATE_RETENTION_MS = 1_800L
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
