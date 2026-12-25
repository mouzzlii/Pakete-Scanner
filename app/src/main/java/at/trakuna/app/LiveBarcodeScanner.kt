package at.trakuna.app

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

@ExperimentalGetImage
@Composable
internal fun LiveBarcodeScannerDialog(
    enabled: Boolean,
    paused: Boolean,
    resumeToken: Int,
    onResume: () -> Unit,
    onDetected: (String, String, Boolean) -> Unit,
    onMultipleDetected: () -> Unit,
    onDismiss: () -> Unit
) {
    val configuration = LocalConfiguration.current
    val dialogMaxHeight = (configuration.screenHeightDp * 0.82f).dp
    val previewHeight = (configuration.screenHeightDp * 0.30f).toInt().coerceIn(160, 300).dp
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var permissionGranted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var permissionDenied by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        permissionDenied = !granted
    }
    val latestDetected by rememberUpdatedState(onDetected)
    val latestMultipleDetected by rememberUpdatedState(onMultipleDetected)
    var frameDecision by remember { mutableStateOf<ScanFrameDecision?>(null) }
    val pausedGate = remember { AtomicBoolean(!enabled) }
    val closedGate = remember { AtomicBoolean(false) }
    val closeDialog: () -> Unit = {
        closedGate.set(true)
        pausedGate.set(true)
        frameDecision = null
        onDismiss()
    }

    LaunchedEffect(Unit) {
        if (!permissionGranted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Dialog(onDismissRequest = closeDialog) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = dialogMaxHeight)
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("TRAKUNA LIVE-SCANNER", style = MaterialTheme.typography.titleLarge)
            when {
                permissionDenied -> {
                    Text("Kamerazugriff wurde verweigert. Du kannst weiterhin Nummern manuell eingeben.")
                    Button(onClick = closeDialog, modifier = Modifier.fillMaxWidth()) { Text("SCHLIESSEN") }
                }
                !permissionGranted -> {
                    Text("Kameraberechtigung wird benötigt, damit der Scanner lokal auf dem Gerät arbeiten kann.")
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.fillMaxWidth()) {
                        Text("KAMERAZUGRIFF ERLAUBEN")
                    }
                }
                cameraError != null -> {
                    Text(cameraError.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = closeDialog, modifier = Modifier.fillMaxWidth()) {
                        Text("MANUEL WEITERMACHEN")
                    }
                }
                else -> {
                    val previewView = remember {
                        PreviewView(context).apply {
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                        }
                    }
                    val scannerOptions = remember {
                        BarcodeScannerOptions.Builder()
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
                            ).build()
                    }
                    val scanner: BarcodeScanner = remember(scannerOptions) { BarcodeScanning.getClient(scannerOptions) }
                    val executor = remember { Executors.newSingleThreadExecutor() }
                    val processing = remember { AtomicBoolean(false) }
                    val lastCandidate = remember { arrayOfNulls<ScanFrameCandidate>(1) }
                    LaunchedEffect(enabled, resumeToken) {
                        if (!closedGate.get()) pausedGate.set(!enabled)
                    }

                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxWidth().height(previewHeight)
                    )

                    DisposableEffect(lifecycleOwner, permissionGranted, previewView, scanner) {
                        val providerFuture = ProcessCameraProvider.getInstance(context)
                        var provider: ProcessCameraProvider? = null
                        val sessionClosed = AtomicBoolean(false)
                        closedGate.set(false)
                        providerFuture.addListener({
                            if (sessionClosed.get() || closedGate.get()) return@addListener
                            try {
                                provider = providerFuture.get()
                                val preview = Preview.Builder().build().also {
                                    it.setSurfaceProvider(previewView.surfaceProvider)
                                }
                                val analysis = ImageAnalysis.Builder()
                                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                                    .setImageQueueDepth(1)
                                    .build()
                                analysis.setAnalyzer(executor) { imageProxy: ImageProxy ->
                                    if (sessionClosed.get() || closedGate.get() || pausedGate.get() || !processing.compareAndSet(false, true)) {
                                        imageProxy.close()
                                    } else {
                                        val mediaImage = imageProxy.image
                                        if (mediaImage == null) {
                                            processing.set(false)
                                            imageProxy.close()
                                        } else {
                                            try {
                                                val input = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
                                                scanner.process(input)
                                                    .addOnSuccessListener(ContextCompat.getMainExecutor(context)) { barcodes ->
                                                        if (!sessionClosed.get() && !closedGate.get() && !pausedGate.get()) {
                                                            val candidates = barcodes.mapNotNull { barcode ->
                                                                barcode.rawValue?.let { raw ->
                                                                    ScanFrameCandidate(raw, barcodeSource(barcode.format))
                                                                }
                                                            }
                                                            when (val decision = ScanFrameRules.classify(candidates)) {
                                                                ScanFrameDecision.Empty -> Unit
                                                                is ScanFrameDecision.Single -> {
                                                                    val hit = decision.candidate
                                                                    // A held label must not break continuous intake after a timeout.
                                                                    // A different candidate or a fresh dialog starts the next intake.
                                                                    if (hit != lastCandidate[0]) {
                                                                        lastCandidate[0] = hit
                                                                        pausedGate.set(true)
                                                                        latestDetected(hit.raw, hit.source, false)
                                                                    }
                                                                }
                                                                else -> {
                                                                    pausedGate.set(true)
                                                                    frameDecision = decision
                                                                    latestMultipleDetected()
                                                                }
                                                            }
                                                        }
                                                    }
                                                    .addOnCompleteListener {
                                                        imageProxy.close()
                                                        processing.set(false)
                                                    }
                                            } catch (_: Exception) {
                                                imageProxy.close()
                                                processing.set(false)
                                            }
                                        }
                                    }
                                }
                                provider?.unbindAll()
                                provider?.bindToLifecycle(
                                    lifecycleOwner,
                                    CameraSelector.DEFAULT_BACK_CAMERA,
                                    preview,
                                    analysis
                                )
                            } catch (_: Exception) {
                                cameraError = "Die Kamera konnte nicht gestartet werden. Prüfe Kameraberechtigung und andere Kamera-Apps. Du kannst den Scanner schließen und die Sendungsnummer manuell eingeben."
                            }
                        }, ContextCompat.getMainExecutor(context))

                        onDispose {
                            sessionClosed.set(true)
                            closedGate.set(true)
                            pausedGate.set(true)
                            runCatching { provider?.unbindAll() }
                            executor.shutdown()
                            runCatching { scanner.close() }
                        }
                    }

                    when (val decision = frameDecision) {
                        is ScanFrameDecision.Multiple -> {
                            Text(
                                "Mehrere Versandcodes erkannt. Wähle den zur Sendung gehörenden Code aus. Vor dem Speichern folgt eine Prüfung.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            decision.candidates.forEach { candidate ->
                                Button(
                                    onClick = {
                                        if (!closedGate.getAndSet(true)) {
                                            pausedGate.set(true)
                                            frameDecision = null
                                            latestDetected(candidate.raw, candidate.source, true)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text(candidate.reviewDescription()) }
                            }
                        }
                        ScanFrameDecision.RetailOnly ->
                            Text("Nur EAN/UPC-Produktcodes erkannt. Bitte den Versandcode scannen oder die gedruckte Sendungsnummer manuell prüfen.")
                        ScanFrameDecision.ConflictingSymbology ->
                            Text("Derselbe Wert wurde in verschiedenen Barcode-Formaten erkannt. Bitte den Versandcode einzeln ausrichten und erneut scannen.")
                        ScanFrameDecision.Invalid ->
                            Text("Zu viele oder ungültige Codes im Kamerabild. Bitte nur das Versandetikett ausrichten und erneut scannen.")
                        else -> Text(
                            if (paused) "Scan pausiert – prüfe die Sendung oder setze fort."
                            else "Versandcode ins Bild halten. EAN/UPC-Produktcodes werden nicht als Sendungen übernommen.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (paused) {
                            Button(
                                onClick = {
                                    frameDecision = null
                                    onResume()
                                },
                                modifier = Modifier.weight(1f)
                            ) { Text("NEU SCANNEN") }
                        }
                        TextButton(onClick = closeDialog, modifier = Modifier.weight(1f)) { Text("BEENDEN") }
                    }
                }
            }
        }
    }
}

private fun barcodeSource(format: Int): String = when (format) {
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
