package at.trakuna.app

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.print.PrintManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.util.UUID
import java.io.Closeable

private val Forest = Color(0xFF174D39)
private val Pale = Color(0xFFF1F5F2)
private val Gold = Color(0xFFC6A15B)

private data class BluetoothConnectResult(val socket: BluetoothSocket?, val message: String)

private suspend fun connectBluetoothSpp(context: Context, device: BluetoothDevice): BluetoothConnectResult {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
        return BluetoothConnectResult(null, "Bluetooth-Zugriff nicht freigegeben. Bitte Berechtigung erteilen und erneut versuchen.")
    }
    return suspendCancellableCoroutine { continuation ->
        val socket = try {
            device.createRfcommSocketToServiceRecord(
                UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
            )
        } catch (_: Exception) {
            continuation.resume(BluetoothConnectResult(null, "SPP-Verbindung fehlgeschlagen: Profil nicht unterstützt oder Gerät nicht erreichbar."))
            return@suspendCancellableCoroutine
        }
        continuation.invokeOnCancellation { try { socket.close() } catch (_: Exception) {} }
        Thread({
            val result = try {
                socket.connect()
                BluetoothConnectResult(socket, "Bluetooth-SPP verbunden. Die Verbindung bleibt bis zum Trennen geöffnet; es wurden keine Druckdaten gesendet.")
            } catch (_: Exception) {
                try { socket.close() } catch (_: Exception) {}
                BluetoothConnectResult(null, "SPP-Verbindung fehlgeschlagen: Profil nicht unterstützt oder Gerät nicht erreichbar.")
            }
            if (continuation.isActive) continuation.resume(result)
            else try { result.socket?.close() } catch (_: Exception) {}
        }, "trakuna-bluetooth-spp").start()
    }
}

class MainActivity : ComponentActivity() {
    private var activePrinterConnection: Closeable? = null

    override fun onDestroy() {
        try { activePrinterConnection?.close() } catch (_: Exception) {}
        activePrinterConnection = null
        super.onDestroy()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        DiagnosticLog.record(applicationContext, "INFO", "App", "TRAKUNA 3.0 gestartet.")
        setContent { TrakunaApp() }
    }

    @Composable
    private fun TrakunaApp() {
        var selected by remember { mutableStateOf("") }
        var scannedCode by remember { mutableStateOf("") }
        var status by remember { mutableStateOf("Bereit. Paket scannen oder Anbieter auswählen.") }
        var detected by remember { mutableStateOf(false) }
        var printerHost by remember { mutableStateOf("") }
        var printerPort by remember { mutableStateOf("9100") }
        var printerIppPort by remember { mutableStateOf("631") }
        var printerIppPath by remember { mutableStateOf("/ipp/print") }
        var printerIppSecure by remember { mutableStateOf(false) }
        var printerStatus by remember { mutableStateOf("Noch keine Druckerverbindung hergestellt.") }
        var printerConnected by remember { mutableStateOf(false) }
        var printerConnectionAttempt by remember { mutableIntStateOf(0) }
        var printerIppAttempt by remember { mutableIntStateOf(0) }
        var showManualCarrier by remember { mutableStateOf(false) }
        var showParcelShop by remember { mutableStateOf(false) }
        var showPrinterSettings by remember { mutableStateOf(false) }
        var pairedPrinters by remember { mutableStateOf(listOf<Pair<BluetoothDevice, String>>()) }
        var discoveredPrinters by remember { mutableStateOf(listOf<DiscoveredPrinter>()) }
        val coroutineScope = rememberCoroutineScope()
        val pdfLabelPicker = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                printerStatus = "Lese ausgewähltes PDF-Etikett …"
                coroutineScope.launch {
                    val pdfResult = withContext(Dispatchers.IO) {
                        runCatching {
                            this@MainActivity.contentResolver.openInputStream(uri)?.use { input ->
                                readPdfLabel(input)
                            } ?: error("PDF-Datei konnte nicht geöffnet werden.")
                        }
                    }
                    pdfResult.fold(
                        onSuccess = { pdfBytes ->
                            try {
                                val name = uri.lastPathSegment?.substringAfterLast('/') ?: "TRAKUNA-Versandlabel.pdf"
                                val printManager = getSystemService(Context.PRINT_SERVICE) as PrintManager
                                printManager.print(
                                    "TRAKUNA-Versandlabel",
                                    PdfLabelPrintAdapter(pdfBytes, name),
                                    null
                                )
                                printerStatus = "Android-Druckdialog geöffnet. Drucker auswählen und Etikettengröße sowie Skalierung in der Vorschau prüfen."
                                DiagnosticLog.record(this@MainActivity, "INFO", "Drucker-PDF", "Vom Nutzer ausgewähltes PDF-Etikett an Android-Druckdienst übergeben.")
                            } catch (_: Exception) {
                                printerStatus = "Android-Druckdienst konnte nicht gestartet werden. Prüfe, ob ein Druckdienst eingerichtet ist."
                                DiagnosticLog.record(this@MainActivity, "WARN", "Drucker-PDF", "Übergabe des PDF-Etiketts an Android-Druckdienst fehlgeschlagen.")
                            }
                        },
                        onFailure = { error ->
                            printerStatus = error.message ?: "PDF-Etikett konnte nicht gelesen werden."
                            DiagnosticLog.record(this@MainActivity, "WARN", "Drucker-PDF", "PDF-Etikett wurde abgewiesen oder konnte nicht gelesen werden.")
                        }
                    )
                }
            }
        }
        val printerDiscovery = remember {
            PrinterDiscovery(
                applicationContext,
                onPrinterFound = { found ->
                    discoveredPrinters = (discoveredPrinters.filterNot { it.key == found.key } + found).take(30)
                },
                onStatus = { printerStatus = it }
            )
        }
        DisposableEffect(printerDiscovery) {
            onDispose { printerDiscovery.close() }
        }

        val bluetoothPermissionLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                try {
                    val adapter = (getSystemService(BLUETOOTH_SERVICE) as android.bluetooth.BluetoothManager).adapter
                    pairedPrinters = adapter?.bondedDevices?.toList()?.map { device -> device to (device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth-Gerät (${device.address})") }?.sortedBy { it.second } ?: emptyList()
                    printerStatus = if (pairedPrinters.isEmpty()) "Keine gekoppelten Bluetooth-Geräte gefunden. Kopple den Drucker zuerst in den Android-Einstellungen."
                        else "Gekoppelte Geräte geladen. Wähle einen Drucker für die SPP-Verbindung."
                } catch (_: SecurityException) {
                    printerStatus = "Bluetooth-Berechtigung fehlt."
                }
            } else {
                printerStatus = "Bluetooth-Zugriff wurde nicht freigegeben."
                DiagnosticLog.record(this@MainActivity, "WARN", "Berechtigung", "Bluetooth-Zugriff nicht freigegeben.")
            }
        }

        fun loadPairedPrinters() {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                return
            }
            try {
                val adapter = (getSystemService(BLUETOOTH_SERVICE) as android.bluetooth.BluetoothManager).adapter
                pairedPrinters = adapter?.bondedDevices?.toList()?.map { device -> device to (device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth-Gerät (${device.address})") }?.sortedBy { it.second } ?: emptyList()
                printerStatus = if (pairedPrinters.isEmpty()) "Keine gekoppelten Bluetooth-Geräte gefunden. Kopple den Drucker zuerst in den Android-Einstellungen."
                    else "Gekoppelte Geräte geladen. Wähle einen Drucker für den SPP-Verbindungstest."
            } catch (_: SecurityException) {
                printerStatus = "Bluetooth-Berechtigung fehlt."
            }
        }

        fun startNetworkPrinterDiscovery() {
            discoveredPrinters = emptyList()
            printerDiscovery.start()
        }

        fun stopNetworkPrinterDiscovery() {
            printerDiscovery.stop()
        }

        fun probeIppPrinter() {
            val attempt = ++printerIppAttempt
            val validation = TcpEndpointValidator.parse(printerHost, printerIppPort)
            if (validation is TcpEndpointValidation.Invalid) {
                printerStatus = validation.reason
                return
            }
            val endpoint = (validation as TcpEndpointValidation.Valid).endpoint
            val path = printerIppPath.trim()
            if (!path.startsWith("/") || path.length > 200 || path.contains("..") ||
                path.contains('\\') || path.contains('?') || path.contains('#') ||
                path.any { it.isISOControl() }) {
                printerStatus = "IPP-Pfad ungültig. Erlaubt ist ein sicherer Ressourcenpfad wie /ipp/print."
                return
            }
            val secure = printerIppSecure
            printerStatus = if (secure) "Prüfe IPPS-Druckerfähigkeiten (verschlüsselt) …"
                else "Prüfe IPP-Druckerfähigkeiten …"
            DiagnosticLog.record(this@MainActivity, "INFO", "Drucker-IPP", "IPP-Fähigkeitsabfrage gestartet.")
            coroutineScope.launch {
                val result = withContext(Dispatchers.IO) {
                    runCatching {
                        IppPrinterProbe.probe(endpoint.host, endpoint.port, path, secure).summary()
                    }.getOrElse { error ->
                        "IPP-Abfrage fehlgeschlagen: ${error.message ?: "Protokollfehler"}"
                    }
                }
                if (attempt != printerIppAttempt) return@launch
                printerStatus = result
                DiagnosticLog.record(
                    this@MainActivity,
                    if (result.startsWith("IPP-Abfrage:")) "INFO" else "WARN",
                    "Drucker-IPP",
                    if (result.startsWith("IPP-Abfrage:")) "IPP-Fähigkeitsabfrage abgeschlossen." else "IPP-Fähigkeitsabfrage fehlgeschlagen; Details nicht protokolliert."
                )
            }
        }

        fun connectWifiEndpoint() {
            val attempt = ++printerConnectionAttempt
            val validation = TcpEndpointValidator.parse(printerHost, printerPort)
            if (validation is TcpEndpointValidation.Invalid) {
                printerStatus = validation.reason
                DiagnosticLog.record(this@MainActivity, "WARN", "Drucker-Netzwerk", validation.reason)
                return
            }
            val endpoint = (validation as TcpEndpointValidation.Valid).endpoint
            try { activePrinterConnection?.close() } catch (_: Exception) {}
            activePrinterConnection = null
            printerConnected = false
            printerStatus = "Verbinde mit Netzwerk-Drucker …"
            DiagnosticLog.record(this@MainActivity, "INFO", "Drucker-Netzwerk", "Netzwerk-Verbindungstest gestartet.")
            coroutineScope.launch {
                val result = withContext(Dispatchers.IO) {
                    try {
                        val resolved = InetAddress.getAllByName(endpoint.host).toList()
                        if (resolved.isEmpty() || resolved.any { !LocalNetworkAddressPolicy.isAllowed(it) }) {
                            return@withContext "Aus Sicherheitsgründen sind nur lokale/private Netzwerkadressen als Druckerziel erlaubt."
                        }
                        // Connect to the already-validated address; do not resolve the hostname again.
                        val socket = Socket()
                        try {
                            socket.connect(InetSocketAddress(resolved.first(), endpoint.port), 5000)
                            socket
                        } catch (e: Exception) {
                            try { socket.close() } catch (_: Exception) {}
                            throw e
                        }
                    } catch (e: Exception) {
                        "Netzwerk-Endpunkt nicht erreichbar: ${e.message ?: "Verbindung fehlgeschlagen"}"
                    }
                }
                if (attempt != printerConnectionAttempt) {
                    if (result is Socket) try { result.close() } catch (_: Exception) {}
                    return@launch
                }
                if (result is Socket) {
                    activePrinterConnection = result
                    printerConnected = true
                    printerStatus = "Mit ${endpoint.host}:${endpoint.port} verbunden. TCP-Verbindung bleibt geöffnet. Druckerprotokoll und Druckbereitschaft sind noch nicht geprüft."
                } else {
                    printerConnected = false
                    printerStatus = result as String
                }
                DiagnosticLog.record(this@MainActivity, if (printerConnected) "INFO" else "WARN", "Drucker-Netzwerk", if (printerConnected) "Netzwerk-Druckerverbindung hergestellt; Zieladresse ausgeblendet." else "Netzwerk-Druckerverbindung fehlgeschlagen; Zieladresse und Systemdetails nicht protokolliert.")
            }
        }

        fun connectBluetoothSppToDevice(device: BluetoothDevice) {
            val attempt = ++printerConnectionAttempt
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) {
                bluetoothPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                return
            }
            try { activePrinterConnection?.close() } catch (_: Exception) {}
            activePrinterConnection = null
            printerConnected = false
            printerStatus = "Verbinde per Bluetooth-SPP …"
            DiagnosticLog.record(this@MainActivity, "INFO", "Drucker-Bluetooth", "Bluetooth-SPP-Verbindungsaufbau gestartet.")
            coroutineScope.launch {
                val result = try {
                    withTimeoutOrNull(12_000) {
                        connectBluetoothSpp(this@MainActivity, device)
                    } ?: BluetoothConnectResult(null, "SPP-Verbindung nach 12 Sekunden abgebrochen. Gerät und Profil prüfen.")
                } catch (_: SecurityException) {
                    BluetoothConnectResult(null, "Bluetooth-Zugriff verweigert. Berechtigung erneut prüfen.")
                }
                if (attempt != printerConnectionAttempt) {
                    try { result.socket?.close() } catch (_: Exception) {}
                    return@launch
                }
                activePrinterConnection = result.socket
                printerConnected = result.socket != null
                printerStatus = result.message
                DiagnosticLog.record(this@MainActivity, if (printerConnected) "INFO" else "WARN", "Drucker-Bluetooth", result.message)
            }
        }

        

        fun detectCode(raw: String): String? {
            val glsTrackId = CarrierDetector.extractGlsTrackId(raw)
            scannedCode = glsTrackId ?: raw.trim()
            val match = CarrierDetector.detect(raw)
            if (match != null) {
                DiagnosticLog.record(this@MainActivity, "INFO", "Scanner", "Barcode-Muster erkannt; Anbieter-Kandidat zugeordnet.")
                selected = match
                detected = true
                status = "Anbieter-Kandidat erkannt: $match. Die Sendungsnummer wird lokal kopiert; das Geschäftskundenportal wird beim Verfolgen geöffnet."
                return match
            } else {
                DiagnosticLog.record(this@MainActivity, "WARN", "Scanner", "Barcode erfasst, Anbieter nicht eindeutig zuordenbar.")
                selected = ""
                detected = false
                status = "Anbieter nicht eindeutig erkannt. Bitte Paketdienst manuell auswählen."
                return null
            }
        }

        fun openPortal(provider: String = selected) {
            val portalUrl = CarrierPortals.all.firstOrNull { it.name == provider }?.url
            if (portalUrl == null) {
                status = "Bitte zuerst einen Paketdienst auswählen."
                DiagnosticLog.record(this@MainActivity, "WARN", "Portal", "Portalöffnung ohne ausgewählten Anbieter angefordert.")
                return
            }
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl)))
                status = "$provider wird im externen Android-Browser geöffnet. Anmeldung und Vorgänge erfolgen ausschließlich beim Anbieter."
                DiagnosticLog.record(this@MainActivity, "INFO", "Portal", "Anbieterportal an Android-Browser übergeben.")
            } catch (_: ActivityNotFoundException) {
                status = "Kein Browser zum Öffnen des Anbieterportals gefunden."
                DiagnosticLog.record(this@MainActivity, "ERROR", "Portal", "Kein kompatibler Browser zum Öffnen gefunden.")
            }
        }

        fun openTracking(provider: String, rawCode: String) {
            val adapter = CarrierRegistry.byDisplayName(provider)
            val trackingNumber = if (adapter?.id == "gls") {
                CarrierDetector.extractGlsTrackId(rawCode).orEmpty()
            } else {
                CarrierDetector.normalize(rawCode)
            }
            if (adapter == null || trackingNumber.length !in 5..60 || trackingNumber.any { it.isISOControl() } ||
                (adapter.id == "gls" && (
                    trackingNumber.length != 8 ||
                        trackingNumber.none(Char::isLetter) ||
                        trackingNumber.none(Char::isDigit)
                    ))) {
                status = if (adapter?.id == "gls") {
                    "GLS benötigt die 8-stellige TrackID mit Buchstaben und Zahlen (z. B. P3L11002). Eine reine 8-/12-stellige Zahl wird nicht als TrackID verwendet."
                } else {
                    "Anbieter oder Sendungsnummer ist ungültig. Bitte Eingabe prüfen."
                }
                return
            }
            val directTrackingUrl = CarrierRegistry.trackingUrl(adapter.id, trackingNumber)
            val targetUrl = directTrackingUrl ?: adapter.businessTrackingUrl
            try {
                if (directTrackingUrl == null) {
                    // For carriers without a documented handoff, copy the ID
                    // before opening their B2B page; never invent URL parameters.
                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    clipboard.setPrimaryClip(ClipData.newPlainText("TRAKUNA Sendungsnummer", trackingNumber))
                    android.widget.Toast.makeText(
                        this@MainActivity,
                        "Sendungsnummer kopiert – nach der Anmeldung im Suchfeld einfügen.",
                        android.widget.Toast.LENGTH_LONG
                    ).show()
                }
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                status = if (directTrackingUrl != null) {
                    "$provider wurde mit übergebener Sendungsnummer geöffnet."
                } else {
                    "$provider-Businessseite geöffnet. Sendungsnummer liegt in der Zwischenablage und kann nach der Anmeldung im Suchfeld eingefügt werden."
                }
                DiagnosticLog.record(
                    this@MainActivity,
                    "INFO",
                    "Sendungsverfolgung",
                    if (directTrackingUrl != null) "Offizielle Sendungsnummern-Übergabe an Anbieter geöffnet."
                    else "Businessportal geöffnet; Sendungsnummer in Zwischenablage kopiert und nicht protokolliert."
                )
            } catch (_: ActivityNotFoundException) {
                status = "Kein Browser zum Öffnen der Businessseite gefunden."
                DiagnosticLog.record(this@MainActivity, "ERROR", "Sendungsverfolgung", "Kein kompatibler Browser zum Öffnen gefunden.")
            } catch (_: SecurityException) {
                status = "Businessseite konnte nicht geöffnet oder Sendungsnummer nicht kopiert werden."
                DiagnosticLog.record(this@MainActivity, "ERROR", "Sendungsverfolgung", "Zugriff auf Browser oder Zwischenablage fehlgeschlagen.")
            }
        }

        fun scan() {
            GmsBarcodeScanning.getClient(this@MainActivity)
                .startScan()
                .addOnSuccessListener { result ->
                    val rawCode = result.rawValue.orEmpty()
                    detectCode(rawCode)?.let { provider ->
                        if (CarrierDetector.isExplicitlyIdentified(rawCode, provider)) {
                            openTracking(provider, rawCode)
                        } else {
                            status = "$provider ist ein Format-Kandidat. Der Code allein beweist den Anbieter nicht; bitte vor dem Öffnen kurz bestätigen."
                        }
                    }
                }
                .addOnFailureListener {
                    status = "Scan nicht möglich. Code kann auch über einen externen Scanner eingegeben werden."
                    DiagnosticLog.record(this@MainActivity, "WARN", "Scanner", "Kamera-Scan fehlgeschlagen.")
                }
        }

        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = Forest,
                secondary = Gold,
                background = Pale,
                surface = Color.White
            )
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = Pale) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(24.dp))
                    Image(
                        painter = painterResource(id = R.drawable.w_signature_gold_forest),
                        contentDescription = "Originale W-Signatur – Gold auf Waldgrün",
                        modifier = Modifier.size(112.dp),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.height(10.dp))
                    Text("TRAKUNA 3.0", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Forest)
                    Text("PAKETDIENSTE. EIN BROWSER.", fontSize = 11.sp, color = Gold)
                    Spacer(Modifier.height(28.dp))
                    Text("Paketdienst weiterleiten", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Barcode scannen. TRAKUNA erkennt mögliche Anbieterformate. Nur bei expliziter Anbieterkennung wird automatisch geöffnet; reine Nummern müssen kurz bestätigt werden.",
                        color = Color.DarkGray
                    )
                    Spacer(Modifier.height(20.dp))
                    Button(
                        onClick = { scan() },
                        modifier = Modifier.fillMaxWidth().height(58.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("▦  PAKET SCANNEN", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = scannedCode,
                        onValueChange = {
                            scannedCode = it
                            selected = ""
                            detected = false
                            status = "Sendungsnummer übernommen. Anbieter bitte erneut erkennen oder manuell auswählen."
                        },
                        label = { Text("Barcode / Zebra-Scanner") },
                        placeholder = { Text("Code scannen oder eingeben") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedButton(
                        onClick = { detectCode(scannedCode)?.let { openTracking(it, scannedCode) } },
                        enabled = scannedCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("ANBIETER ERKENNEN & SENDUNG VERFOLGEN") }
                    if (scannedCode.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text("Erfasster Code: $scannedCode", fontSize = 12.sp, color = Color.DarkGray)
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedButton(
                        onClick = { showManualCarrier = !showManualCarrier },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (showManualCarrier) "PAKETDIENST-AUSWAHL SCHLIESSEN" else "PAKETDIENST MANUELL AUSWÄHLEN") }
                    if (showManualCarrier) {
                        Text("Paketdienst auswählen", fontWeight = FontWeight.SemiBold, color = Forest)
                        CarrierPortals.all.forEach { portal ->
                        val active = selected == portal.name
                        OutlinedButton(
                            onClick = {
                                selected = portal.name
                                detected = false
                                status = "${portal.name} ausgewählt."
                            },
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (active) Color(0xFFE1EEE6) else Color.White,
                                contentColor = Forest
                            )
                        ) {
                            Text(
                                if (active) "✓  ${portal.name}" else portal.name,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { openTracking(selected, scannedCode) },
                        enabled = selected.isNotBlank() && scannedCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("SENDUNGSNUMMER AN AUSGEWÄHLTEN ANBIETER ÜBERGEBEN", fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = { openPortal() },
                        enabled = selected.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) { Text("GESCHÄFTSKUNDEN-EINSTIEG ÖFFNEN", fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.height(12.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("Status", fontWeight = FontWeight.Bold, color = Forest)
                            Text(status, fontSize = 13.sp)
                            if (detected) {
                                Text("Die Erkennung nutzt bekannte Barcode-Kandidaten. Bei Unsicherheit bitte Anbieter manuell korrigieren.", fontSize = 11.sp, color = Color.DarkGray)
                            }
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = { showParcelShop = !showParcelShop },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (showParcelShop) "PAKETSHOP-SUCHE SCHLIESSEN" else "PAKETSHOP-SUCHE ÖFFNEN") }
                    if (showParcelShop) {
                        Spacer(Modifier.height(8.dp))
                        ParcelShopSection()
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = { showPrinterSettings = !showPrinterSettings },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(if (showPrinterSettings) "DRUCKER-EINSTELLUNGEN SCHLIESSEN" else "DRUCKER & VERBINDUNG") }
                    if (showPrinterSettings) {
                    Spacer(Modifier.height(8.dp))
                    PrinterConnectionSection(
                        host = printerHost,
                        port = printerPort,
                        ippPort = printerIppPort,
                        ippPath = printerIppPath,
                        ippSecure = printerIppSecure,
                        status = printerStatus,
                        onIppPortChange = { printerIppPort = it.filter(Char::isDigit).take(5) },
                        onIppPathChange = { printerIppPath = it },
                        onToggleIppSecure = { printerIppSecure = !printerIppSecure },
                        onProbeIpp = { probeIppPrinter() },
                        onSelectPdfLabel = { pdfLabelPicker.launch(arrayOf("application/pdf")) },
                        pairedPrinters = pairedPrinters,
                        discoveredPrinters = discoveredPrinters,
                        onDiscoverNetwork = { startNetworkPrinterDiscovery() },
                        onStopDiscovery = { stopNetworkPrinterDiscovery() },
                        onSelectDiscoveredPrinter = { found ->
                            printerHost = found.host
                            when (found.serviceType.lowercase()) {
                                "_ipp._tcp." -> {
                                    printerIppPort = found.port.toString()
                                    printerIppPath = found.metadata.resourcePath ?: "/ipp/print"
                                    printerIppSecure = false
                                }
                                "_ipps._tcp." -> {
                                    printerIppPort = found.port.toString()
                                    printerIppPath = found.metadata.resourcePath ?: "/ipp/print"
                                    printerIppSecure = true
                                }
                            }
                            // Only the PDL datastream service advertises a direct print-data TCP endpoint.
                            if (found.serviceType.equals("_pdl-datastream._tcp.", ignoreCase = true)) {
                                printerPort = found.port.toString()
                                printerStatus = "${found.name} gefunden. Host und PDL-Datastream-Port übernommen; Druckersprache bleibt zu prüfen."
                            } else {
                                // IPP/IPPS and LPR-style service ports are not RAW-TCP ports.
                                printerStatus = "${found.name} gefunden (${found.serviceType}, Port ${found.port}). Host übernommen; RAW-TCP-Port bleibt separat."
                            }
                        },
                        onHostChange = { printerHost = it },
                        onPortChange = { printerPort = it.filter(Char::isDigit).take(5) },
                        onTestNetwork = { connectWifiEndpoint() },
                        onLoadBluetooth = { loadPairedPrinters() },
                        onTestBluetooth = { device -> connectBluetoothSppToDevice(device) },
                        isConnected = printerConnected,
                        onDisconnect = {
                            printerConnectionAttempt++
                            try { activePrinterConnection?.close() } catch (_: Exception) {}
                            activePrinterConnection = null
                            printerConnected = false
                            printerStatus = "Druckerverbindung getrennt."
                            DiagnosticLog.record(this@MainActivity, "INFO", "Drucker", "Druckerverbindung manuell getrennt.")
                        }
                    )
                    }
                    Spacer(Modifier.height(18.dp))
                    Text(
                        "Browser-Modus: Anbieterportal im externen Browser. TRAKUNA speichert keine Passwörter und führt keine Buchung, Labelbestellung oder Druckaktion aus.",
                        fontSize = 12.sp,
                        color = Color.DarkGray
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "TRAKUNA benötigt die Internetberechtigung ausschließlich für den manuellen WLAN/LAN-Verbindungstest zum selbst eingegebenen Drucker-Endpunkt. Paketcodes werden nicht an einen TRAKUNA-Server übertragen; Anmeldung und Vorgänge erfolgen im externen Browser direkt beim Anbieter.",
                        fontSize = 11.sp,
                        color = Color.Gray
                    )
                }
            }
        }
    }
}