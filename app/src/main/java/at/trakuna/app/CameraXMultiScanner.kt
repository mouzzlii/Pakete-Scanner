package at.trakuna.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Handler
import android.util.Size
import android.os.SystemClock
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Requires the same single, carrier-resolved shipment in consecutive frames.
 * Multiple recognized shipments reset the gate; repeated scans are throttled.
 */
internal class LiveCarrierScanGate(
    private val requiredStableFrames: Int = 3,
    private val repeatWindowMillis: Long = 5000L
) {
    private var stableKey = ""
    private var stableFrames = 0
    private var emittedKey = ""
    private var emittedAt = 0L

    fun observe(matches: List<CarrierPayloadMatch>, nowMillis: Long): CarrierPayloadMatch? {
        val unique = matches.distinctBy { "${it.carrier}|${it.code}" }
        if (unique.size != 1) {
            stableKey = ""
            stableFrames = 0
            return null
        }
        val match = unique.single()
        val key = "${match.carrier}|${match.code}"
        if (key == stableKey) stableFrames++ else {
            stableKey = key
            stableFrames = 1
        }
        if (stableFrames < requiredStableFrames) return null
        if (key == emittedKey && nowMillis - emittedAt <= repeatWindowMillis) return null
        emittedKey = key
        emittedAt = nowMillis
        stableFrames = 0
        return match
    }
}

@androidx.annotation.OptIn(markerClass = [ExperimentalGetImage::class])
private fun androidx.camera.core.ImageProxy.toMlKitInputImageOrNull(): InputImage? {
    val mediaImage = image ?: return null
    return InputImage.fromMediaImage(mediaImage, imageInfo.rotationDegrees)
}

/** Filters repeated frame results without conflating equal values from different barcode formats. */
internal class LiveBarcodeDeduplicator(
    private val duplicateWindowMillis: Long = 1800L,
    private val maxEntries: Int = 200
) {
    private val lastSeen = LinkedHashMap<String, Long>()

    @Synchronized
    fun filter(candidates: List<LiveBarcode>, nowMillis: Long): List<LiveBarcode> {
        val fresh = candidates.filter { item ->
            val key = "${item.source}|${item.rawValue}"
            val previous = lastSeen[key]
            if (previous != null && nowMillis - previous < duplicateWindowMillis) {
                false
            } else {
                lastSeen[key] = nowMillis
                true
            }
        }
        if (lastSeen.size > maxEntries) {
            val cutoff = nowMillis - 10_000L
            val iterator = lastSeen.entries.iterator()
            while (iterator.hasNext()) {
                if (iterator.next().value < cutoff) iterator.remove()
            }
            while (lastSeen.size > maxEntries) {
                val oldest = lastSeen.entries.iterator()
                if (oldest.hasNext()) {
                    oldest.next()
                    oldest.remove()
                }
            }
        }
        return fresh
    }
}

@androidx.annotation.OptIn(markerClass = [ExperimentalGetImage::class])
@Composable
internal fun CameraXMultiScanner(onDetected: (String, String) -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraStatus = remember { androidx.compose.runtime.mutableStateOf("Kamera wird gestartet …") }
    val permissionGranted = remember {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }
    val permissionState = remember { androidx.compose.runtime.mutableStateOf(permissionGranted) }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionState.value = granted
    }
    LaunchedEffect(Unit) {
        if (!permissionState.value) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    if (!permissionState.value) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Für den Live-Scanner wird Kamerazugriff benötigt.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }) {
                Text("KAMERAZUGRIFF ERLAUBEN")
            }
        }
        return
    }

    val previewView = remember { PreviewView(context).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember {
        BarcodeScanning.getClient(
            com.google.mlkit.vision.barcode.BarcodeScannerOptions.Builder()
                .setBarcodeFormats(
                    Barcode.FORMAT_CODE_128,
                    Barcode.FORMAT_CODE_39,
                    Barcode.FORMAT_CODE_93,
                    Barcode.FORMAT_CODABAR,
                    Barcode.FORMAT_EAN_13,
                    Barcode.FORMAT_EAN_8,
                    Barcode.FORMAT_ITF,
                    Barcode.FORMAT_UPC_A,
                    Barcode.FORMAT_UPC_E,
                    Barcode.FORMAT_QR_CODE,
                    Barcode.FORMAT_DATA_MATRIX,
                    Barcode.FORMAT_PDF417,
                    Barcode.FORMAT_AZTEC
                )
                .build()
        )
    }

    DisposableEffect(previewView, lifecycleOwner) {
        val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
        var cameraProvider: ProcessCameraProvider? = null
        var imageAnalysis: ImageAnalysis? = null
        val disposed = AtomicBoolean(false)
        val mainHandler = Handler(Looper.getMainLooper())
        val scanGate = LiveCarrierScanGate()
        cameraProviderFuture.addListener({
            runCatching {
                cameraProvider = cameraProviderFuture.get()
                if (disposed.get()) {
                    cameraProvider?.unbindAll()
                    return@addListener
                }
                val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(1280, 720),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER
                                )
                            )
                            .build()
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                imageAnalysis = analysis
                analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                    val input = imageProxy.toMlKitInputImageOrNull()
                    if (input == null) {
                        imageProxy.close()
                    } else {
                        scanner.process(input)
                            .addOnSuccessListener { barcodes ->
                                val now = SystemClock.elapsedRealtime()
                                val candidates = barcodes.mapNotNull { barcode ->
                                    val value = barcode.rawValue?.trim().orEmpty()
                                    if (value.isBlank()) return@mapNotNull null
                                    val source = barcode.format.toSourceLabel()
                                    val resolved = CarrierCodeMatcher.resolvePayload(value, source)
                                        ?: return@mapNotNull null
                                    resolved to source
                                }.distinctBy { it.first.carrier + "|" + it.first.code }
                                val stableMatch = scanGate.observe(candidates.map { it.first }, now)
                                when {
                                    candidates.size > 1 -> mainHandler.post {
                                        if (!disposed.get()) cameraStatus.value =
                                            "Mehrere Sendungen erkannt · bitte nur ein Paketlabel ins Kamerabild halten."
                                    }
                                    candidates.size == 1 -> {
                                        val match = candidates.single().first
                                        mainHandler.post {
                                            if (!disposed.get()) cameraStatus.value =
                                                "Erkannt: ${match.carrier} · übernehme Sendung …"
                                        }
                                        if (stableMatch != null) {
                                            val source = candidates.first { it.first == stableMatch }.second
                                            mainHandler.post {
                                                if (!disposed.get()) onDetected(stableMatch.code, source)
                                            }
                                        }
                                    }
                                    else -> mainHandler.post {
                                        if (!disposed.get()) cameraStatus.value =
                                            "Suche Sendungsbarcode … Anbieter wird automatisch geprüft."
                                    }
                                }
                            }
                            .addOnFailureListener {
                                mainHandler.post { if (!disposed.get()) cameraStatus.value = "Barcode-Auswertung fehlgeschlagen. Kamera neu ausrichten und erneut versuchen." }
                            }
                            .addOnCompleteListener { imageProxy.close() }
                    }
                }
                cameraProvider?.unbindAll()
                cameraProvider?.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis
                )
                cameraStatus.value = "Kamera aktiv · Live-Erkennung läuft"
            }.onFailure {
                cameraStatus.value = "Kamera konnte nicht gestartet werden. Bitte Berechtigung und Kamerazugriff prüfen."
            }
        }, ContextCompat.getMainExecutor(context))

        onDispose {
            disposed.set(true)
            imageAnalysis?.clearAnalyzer()
            runCatching { cameraProvider?.unbindAll() }
            scanner.close()
            cameraExecutor.shutdown()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("AUTOMATISCHER LIVE-SCAN", style = MaterialTheme.typography.titleMedium)
        Text("Paketlabel vor die Kamera halten. TRAKUNA erkennt den Anbieter und übernimmt die Sendungsnummer automatisch. Bitte jeweils nur ein Paketlabel ins Bild halten.", style = MaterialTheme.typography.bodySmall)
        Text(cameraStatus.value, style = MaterialTheme.typography.labelSmall)
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxWidth().height(340.dp)
        )
    }
}

private fun Int.toSourceLabel(): String = when (this) {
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
