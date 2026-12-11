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
    onDetected: (String, String) -> Unit,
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
    val latestDismiss by rememberUpdatedState(onDismiss)

    LaunchedEffect(Unit) {
        if (!permissionGranted) permissionLauncher.launch(Manifest.permission.CAMERA)
    }

    Dialog(onDismissRequest = onDismiss) {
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
                    Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) { Text("SCHLIESSEN") }
                }
                !permissionGranted -> {
                    Text("Kameraberechtigung wird benötigt, damit der Scanner lokal auf dem Gerät arbeiten kann.")
                    Button(onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) }, modifier = Modifier.fillMaxWidth()) {
                        Text("KAMERAZUGRIFF ERLAUBEN")
                    }
                }
                cameraError != null -> {
                    Text(cameraError.orEmpty(), style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = onDismiss, modifier = Modifier.fillMaxWidth()) {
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
                    val pausedGate = remember { AtomicBoolean(!enabled) }
                    val lastValue = remember { arrayOf("") }
                    val lastAt = remember { longArrayOf(0L) }
                    LaunchedEffect(enabled, resumeToken) { pausedGate.set(!enabled) }

                    AndroidView(
                        factory = { previewView },
                        modifier = Modifier.fillMaxWidth().height(previewHeight)
                    )

                    DisposableEffect(lifecycleOwner, permissionGranted, previewView, scanner) {
                        val providerFuture = ProcessCameraProvider.getInstance(context)
                        var provider: ProcessCameraProvider? = null
                        var disposed = false
                        providerFuture.addListener({
                            if (disposed) return@addListener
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
                                    if (pausedGate.get() || !processing.compareAndSet(false, true)) {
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
                                                        if (!pausedGate.get()) {
                                                            val candidates = barcodes
                                                                .filter { !it.rawValue.isNullOrBlank() }
                                                                .distinctBy { it.rawValue }
                                                            if (candidates.size > 1) {
                                                                // Never silently choose the first of several barcodes on one label.
                                                                pausedGate.set(true)
                                                                latestMultipleDetected()
                                                            } else {
                                                                val hit = candidates.singleOrNull()
                                                                val raw = hit?.rawValue
                                                                if (hit != null && raw != null) {
                                                                    val now = System.currentTimeMillis()
                                                                    if (raw != lastValue[0] || now - lastAt[0] > 1800L) {
                                                                        lastValue[0] = raw
                                                                        lastAt[0] = now
                                                                        pausedGate.set(true)
                                                                        latestDetected(raw, barcodeSource(hit.format))
                                                                    }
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
                            disposed = true
                            runCatching { provider?.unbindAll() }
                            executor.shutdown()
                            scanner.close()
                        }
                    }

                    Text(
                        if (paused) "Scan pausiert – prüfe die Sendung oder setze fort. Bei mehreren Codes: Etikett einzeln ausrichten."
                        else "Barcode ins Bild halten. Bei mehreren Codes wird nichts automatisch ausgewählt.",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (paused) {
                            Button(onClick = onResume, modifier = Modifier.weight(1f)) { Text("WEITER SCANNEN") }
                        }
                        TextButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("BEENDEN") }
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
