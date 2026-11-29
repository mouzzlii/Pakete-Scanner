package at.trakuna.app

import android.Manifest
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.content.ActivityNotFoundException
import android.content.Context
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
        DiagnosticLog.record(applicationContext, "INFO", "App", "TRAKUNA gestartet.")
        setContent { TrakunaApp() }
    }

    @Composable
    private fun TrakunaApp() {
        var batchItems by remember { mutableStateOf(emptyList<ScanBatchItem>()) }
        var manualCode by remember { mutableStateOf("") }
        var status by remember { mutableStateOf("Bereit. Mehrere Pakete scannen und gesammelt übergeben.") }
        var batchConfirmed by remember { mutableStateOf(false) }
        var scanSeriesActive by remember { mutableStateOf(false) }
        var carrierMenuFor by remember { mutableStateOf<String?>(null) }
        var printerHost by remember { mutableStateOf("") }
        var printerPort by remember { mutableStateOf("9100") }
        var printerIppPort by remember { mutableStateOf("631") }
        var printerIppPath by remember { mutableStateOf("/ipp/print") }
        var printerIppSecure by remember { mutableStateOf(false) }
        var printerStatus by remember { mutableStateOf("Noch keine Druckerverbindung hergestellt.") }
        var printerConnected by remember { mutableStateOf(false) }
        var printerConnectionAttempt by remember { mutableIntStateOf(0) }
        var printerIppAttempt by remember { mutableIntStateOf(0) }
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

        

        fun addToBatch(rawCode: String) {
            when (val result = ScanBatchWorkflow.add(batchItems, rawCode, UUID.randomUUID().toString())) {
                is ScanBatchAddResult.Added -> {
                    batchItems = batchItems + result.item
                    batchConfirmed = false
                    val carrier = result.item.carrierId?.let { CarrierRegistry.byId(it)?.displayName }
                    status = if (carrier != null) {
                        "${result.item.code} erfasst · ${carrier} erkannt. Nächstes Paket scannen."
                    } else {
                        "${result.item.code} erfasst. Paketdienst bitte in der Liste zuordnen."
                    }
                    DiagnosticLog.record(this@MainActivity, "INFO", "Sammelscan", "Paketcode lokal zur temporären Sammelliste hinzugefügt.")
                }
                ScanBatchAddResult.Duplicate -> {
                    status = "Dieser Code ist bereits in der aktuellen Sammelliste enthalten."
                    DiagnosticLog.record(this@MainActivity, "WARN", "Sammelscan", "Doppelter Paketcode in aktueller Liste abgewiesen.")
                }
                is ScanBatchAddResult.Rejected -> status = result.reason
            }
        }

        fun scanNext() {
            GmsBarcodeScanning.getClient(this@MainActivity)
                .startScan()
                .addOnSuccessListener { result ->
                    val rawCode = result.rawValue.orEmpty()
                    if (rawCode.isNotBlank()) addToBatch(rawCode)
                    if (scanSeriesActive) scanNext()
                }
                .addOnFailureListener {
                    scanSeriesActive = false
                    status = if (batchItems.isEmpty()) {
                        "Scan-Serie beendet. Du kannst erneut starten oder einen Code manuell eingeben."
                    } else {
                        "Scan-Serie beendet · ${batchItems.size} Pakete in der temporären Liste."
                    }
                    DiagnosticLog.record(this@MainActivity, "INFO", "Sammelscan", "Scan-Serie beendet.")
                }
        }

        fun sharePartnerGroup(carrierId: String) {
            if (!batchConfirmed) {
                status = "Bitte die gesamte Sammelliste zuerst bestätigen."
                return
            }
            val carrier = CarrierRegistry.byId(carrierId) ?: return
            val entries = batchItems.filter { it.carrierId == carrierId }
            if (entries.isEmpty()) return
            val payload = buildString {
                appendLine("TRAKUNA – Paketliste")
                appendLine("Partner: ${carrier.displayName}")
                appendLine("Anzahl: ${entries.size}")
                appendLine()
                entries.forEach { appendLine(it.code) }
            }
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "TRAKUNA Paketliste – ${carrier.displayName}")
                putExtra(Intent.EXTRA_TEXT, payload)
            }
            try {
                startActivity(Intent.createChooser(sendIntent, "Paketliste an ${carrier.displayName} übergeben"))
                status = "Android-Teilen-Menü für ${carrier.displayName} geöffnet. Bitte ein kompatibles Partnerprogramm auswählen."
                DiagnosticLog.record(this@MainActivity, "INFO", "Partnerübergabe", "Paketgruppe über Android-Teilen-Menü angeboten; Zielbestätigung steht aus.")
            } catch (_: ActivityNotFoundException) {
                status = "Kein kompatibles Teilen-Ziel auf diesem Gerät gefunden."
                DiagnosticLog.record(this@MainActivity, "WARN", "Partnerübergabe", "Kein kompatibles Android-Teilen-Ziel gefunden.")
            }
        }

        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = Forest,
                secondary = Color(0xFF71947D),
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
                    Text("TRAKUNA", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Forest)
                    Text("PAKETDIENSTE. EIN BROWSER.", fontSize = 11.sp, color = Forest)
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
                    ) { Text("ANBIETER ER        MaterialTheme(
            colorScheme = lightColorScheme(
                primary = Forest,
                secondary = Color(0xFF71947D),
                background = Pale,
                surface = Color.White
            )
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = Pale) {
                Column(
                    modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Spacer(Modifier.height(20.dp))
                    Text("TRAKUNA", fontSize = 32.sp, fontWeight = FontWeight.Bold, color = Forest)
                    Text("PAKETE SAMMELN. PARTNER WEITERLEITEN.", fontSize = 11.sp, color = Forest)
                    Spacer(Modifier.height(24.dp))
                    Text("Mehrfachscan", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Scanne mehrere Pakete nacheinander. TRAKUNA sammelt die Codes vorübergehend, ordnet erkennbare Paketdienste zu und zeigt vor jeder Übergabe die vollständige Liste.",
                        color = Color.DarkGray
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = {
                            if (scanSeriesActive) {
                                scanSeriesActive = false
                                status = "Scan-Serie wird nach dem aktuellen Scan beendet."
                            } else {
                                scanSeriesActive = true
                                status = "Scan-Serie gestartet. Zum Beenden „Scan-Serie stoppen“ antippen."
                                scanNext()
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(58.dp),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            if (scanSeriesActive) "SCAN-SERIE STOPPEN" else "MEHRERE PAKETE SCANNEN",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = manualCode,
                        onValueChange = { manualCode = it },
                        label = { Text("Barcode manuell / externer Scanner") },
                        placeholder = { Text("Code eingeben oder HID-Scanner verwenden") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedButton(
                        onClick = {
                            addToBatch(manualCode)
                            manualCode = ""
                        },
                        enabled = manualCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("CODE ZUR SAMMELLISTE HINZUFÜGEN") }

                    Spacer(Modifier.height(18.dp))
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Color.White)
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text("AKTUELLE SAMMELLISTE · ${batchItems.size}", fontWeight = FontWeight.Bold, color = Forest)
                            if (batchItems.isEmpty()) {
                                Text("Noch keine Pakete erfasst.", color = Color.DarkGray)
                            } else {
                                batchItems.forEachIndexed { index, item ->
                                    Divider(color = Color(0xFFE2E8E4))
                                    Column(Modifier.fillMaxWidth().padding(vertical = 9.dp)) {
                                        Text("${index + 1}.  ${item.code}", fontWeight = FontWeight.SemiBold)
                                        val assigned = item.carrierId?.let { CarrierRegistry.byId(it)?.displayName }
                                        Box {
                                            OutlinedButton(
                                                onClick = { carrierMenuFor = item.id },
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Text(assigned ?: "PAKETDIENST ZUORDNEN")
                                            }
                                            DropdownMenu(
                                                expanded = carrierMenuFor == item.id,
                                                onDismissRequest = { carrierMenuFor = null }
                                            ) {
                                                CarrierRegistry.all.forEach { carrier ->
                                                    DropdownMenuItem(
                                                        text = { Text(carrier.displayName) },
                                                        onClick = {
                                                            batchItems = ScanBatchWorkflow.assignCarrier(batchItems, item.id, carrier.id)
                                                            batchConfirmed = false
                                                            carrierMenuFor = null
                                                            status = "${carrier.displayName} zugeordnet."
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                        TextButton(
                                            onClick = {
                                                batchItems = ScanBatchWorkflow.remove(batchItems, item.id)
                                                batchConfirmed = false
                                                status = "Paket aus der Sammelliste entfernt."
                                            }
                                        ) { Text("ENTFERNEN", color = Color(0xFF9A3412)) }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = {
                            if (ScanBatchWorkflow.canConfirm(batchItems)) {
                                batchConfirmed = true
                                status = "Sammelliste bestätigt. Paketgruppen können einzeln an die jeweiligen Partner weitergegeben werden."
                            } else {
                                status = "Bitte jedem Paket einen Paketdienst zuordnen, bevor du bestätigst."
                            }
                        },
                        enabled = ScanBatchWorkflow.canConfirm(batchItems) && !batchConfirmed,
                        modifier = Modifier.fillMaxWidth().height(54.dp)
                    ) { Text(if (batchConfirmed) "SAMMELLISTE BESTÄTIGT" else "SAMMELLISTE PRÜFEN & BESTÄTIGEN") }

                    if (batchConfirmed) {
                        Spacer(Modifier.height(14.dp))
                        Text("PARTNERGRUPPEN", fontWeight = FontWeight.Bold, color = Forest)
                        ScanBatchWorkflow.grouped(batchItems).forEach { (carrierId, items) ->
                            val carrierName = CarrierRegistry.byId(carrierId)?.displayName ?: carrierId
                            Card(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                colors = CardDefaults.cardColors(containerColor = Color.White)
                            ) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("$carrierName · ${items.size} Pakete", fontWeight = FontWeight.Bold)
                                    Button(
                                        onClick = { sharePartnerGroup(carrierId) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) { Text("PAKETLISTE AN PARTNER WEITERGEBEN") }
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                batchItems = emptyList()
                                batchConfirmed = false
                                status = "Neue leere Sammelliste bereit."
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("NEUE SAMMELLISTE STARTEN") }
                    }

                    Spacer(Modifier.height(12.dp))
                    Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                        Column(Modifier.padding(14.dp)) {
                            Text("STATUS", fontWeight = FontWeight.Bold, color = Forest)
                            Text(status, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Die Sammelliste bleibt nur vorübergehend im Arbeitsspeicher. Es gibt hier noch kein Lagersystem und keine Sendungsverfolgung. Die Partnerübergabe nutzt vorerst das Android-Teilen-Menü; eine direkte API-/Importanbindung wird nur mit bestätigter Partnerschnittstelle aktiviert.",
                        fontSize = 11.sp,
                        color = Color.DarkGray
                    )
                    Spacer(Modifier.height(18.dp))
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
                                if (found.serviceType.equals("_pdl-datastream._tcp.", ignoreCase = true)) {
                                    printerPort = found.port.toString()
                                    printerStatus = "${found.name} gefunden. PDL-Datastream-Port übernommen; Druckersprache bleibt zu prüfen."
                                } else {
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
                    Spacer(Modifier.height(14.dp))
                    Text(
                        "Druckaufträge aus Partnerprogrammen sollen künftig über TRAKUNA an den verbundenen Drucker gehen. Die aktuelle Version prüft Verbindungen und kann ein ausgewähltes PDF über den Android-Druckdialog übergeben; ein eigener Android-Druckdienst und direkter IPP-Druckauftrag sind noch nicht implementiert.",
                        fontSize = 11.sp,
                        color = Color.DarkGray
                    )
                }
            }
        }
    }
}