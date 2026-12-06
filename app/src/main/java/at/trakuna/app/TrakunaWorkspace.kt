package at.trakuna.app

import android.content.Context
import android.content.ContextWrapper
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import at.trakuna.app.domain.*
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val WorkspaceNight = Color(0xFF050B07)
private val WorkspaceForest = Color(0xFF0B3D24)
private val WorkspaceGold = Color(0xFFD6A53A)
private val WorkspacePanel = Color(0xFF0D1C12)
private val WorkspaceCarriers = listOf("DPD", "GLS", "Hermes", "UPS", "DHL", "FedEx")

@Composable
fun TrakunaWorkspace(existingPackages: @Composable () -> Unit) {
    var page by remember { mutableStateOf("HOME") }
    MaterialTheme(colorScheme = darkColorScheme(
        primary = WorkspaceGold, onPrimary = WorkspaceNight, secondary = WorkspaceForest,
        background = WorkspaceNight, surface = WorkspacePanel, onSurface = Color(0xFFF2F3EC)
    )) {
        when (page) {
            "TASKS" -> CustomerTasksScreen(onBack = { page = "HOME" })
            "SETTINGS" -> ShopSettingsScreen(onBack = { page = "HOME" })
            "PACKAGES" -> Column(Modifier.fillMaxSize()) {
                TextButton(onClick = { page = "HOME" }) { Text("← ZUR STARTSEITE") }
                existingPackages()
            }
            else -> WorkspaceHome(
                onTasks = { page = "TASKS" },
                onPackages = { page = "PACKAGES" },
                onSettings = { page = "SETTINGS" }
            )
        }
    }
}

@Composable
private fun WorkspaceHome(onTasks: () -> Unit, onPackages: () -> Unit, onSettings: () -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("TRAKUNA", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = WorkspaceGold)
        Text("PAKETSHOP-ARBEITSPLATZ", color = Color.LightGray)
        Card(colors = CardDefaults.cardColors(containerColor = WorkspaceForest)) {
            Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Willkommen im Paketshop", fontWeight = FontWeight.Bold, color = WorkspaceGold)
                Text("Kundenaufgaben, Sendungen und Shopverwaltung an einem Ort.")
                Text("TESTMODUS · Keine echten Buchungen oder Partneraktionen", color = WorkspaceGold)
            }
        }
        WorkspaceAction("KUNDENPAKET-AUFGABEN", "Annahme · Abholung · Retoure · neuer Versand", onTasks)
        WorkspaceAction("PAKETE & SCANNER", "Sendungen erfassen, prüfen und verwalten", onPackages)
        WorkspaceAction("EINSTELLUNGEN", "Shop · Mitarbeiter · Paketdienste · Drucker", onSettings)
        Text("TRAKUNA 2.0 · Lokaler Testarbeitsplatz", color = Color.LightGray, fontSize = 12.sp)
    }
}

@Composable
private fun WorkspaceAction(title: String, subtitle: String, action: () -> Unit) {
    OutlinedCard(onClick = action, modifier = Modifier.fillMaxWidth(), border = androidx.compose.foundation.BorderStroke(1.dp, WorkspaceGold)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, fontWeight = FontWeight.Bold, color = WorkspaceGold)
            Text(subtitle, color = Color.LightGray)
        }
    }
}

private data class LocalTask(
    val id: String,
    val type: WorkflowType,
    val parcelCode: String,
    val carrier: String,
    val customer: String,
    val status: WorkflowStatus,
    val updatedAt: Long
)

private fun Context.findComponentActivity(): ComponentActivity? {
    val visited = mutableSetOf<Context>()
    var current: Context? = this
    while (current != null && visited.add(current)) {
        if (current is ComponentActivity) return current
        current = (current as? ContextWrapper)?.baseContext
    }
    return null
}

private fun loadLocalTasks(context: Context): List<LocalTask> =
    context.getSharedPreferences("trakuna-customer-tasks", Context.MODE_PRIVATE)
        .getString("items", "").orEmpty().lineSequence().mapNotNull { line ->
            val p = line.split('|')
            if (p.size != 7) return@mapNotNull null
            runCatching {
                LocalTask(p[0], WorkflowType.valueOf(p[1]), p[2], p[3], p[4],
                    WorkflowStatus.valueOf(p[5]), p[6].toLong())
            }.getOrNull()
        }.toList()

private fun saveLocalTasks(context: Context, tasks: List<LocalTask>) {
    val safe = tasks.joinToString("\n") { t ->
        listOf(t.id, t.type.name, t.parcelCode, t.carrier, t.customer, t.status.name, t.updatedAt.toString())
            .joinToString("|") { it.replace("|", " ").replace("\n", " ") }
    }
    context.getSharedPreferences("trakuna-customer-tasks", Context.MODE_PRIVATE)
        .edit().putString("items", safe).apply()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CustomerTasksScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val hostActivity = remember(context) { context.findComponentActivity() }
    val tasks = remember { mutableStateListOf<LocalTask>().apply { addAll(loadLocalTasks(context)) } }
    var selectedType by remember { mutableStateOf(WorkflowType.SHIPMENT_ACCEPT) }
    var code by remember { mutableStateOf("") }
    val defaultCarrier = remember(context) {
        context.getSharedPreferences("trakuna-shop-settings", Context.MODE_PRIVATE)
            .getString("default_carrier", "DPD")
            .orEmpty()
            .takeIf { it in WorkspaceCarriers } ?: "DPD"
    }
    var carrier by remember(defaultCarrier) { mutableStateOf(defaultCarrier) }
    var qrDetectedCarrier by remember { mutableStateOf<String?>(null) }
    var customer by remember { mutableStateOf("") }
    var recipient by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf("") }
    var carrierMenu by remember { mutableStateOf(false) }
    var qrScanInProgress by remember { mutableStateOf(false) }
    val carriers = WorkspaceCarriers

    fun persist() = saveLocalTasks(context, tasks.toList())
    fun addTask() {
        val needsCode = selectedType != WorkflowType.SHIPMENT_CREATE_AT_COUNTER
        if (needsCode && code.trim().isBlank()) {
            statusMessage = "Bitte Sendungsnummer oder Paketcode eingeben."
            return
        }
        if (selectedType == WorkflowType.SHIPMENT_CREATE_AT_COUNTER &&
            (recipient.isBlank() || address.isBlank())) {
            statusMessage = "Für einen neuen Versand Empfänger und Adresse eintragen."
            return
        }
        if (qrDetectedCarrier != null && carrier != qrDetectedCarrier) {
            statusMessage = "Der Paketdienst wurde aus dem Kunden-QR erkannt und darf für diese Aufgabe nicht überschrieben werden."
            return
        }
        val now = System.currentTimeMillis()
        val newTask = LocalTask(
            UUID.randomUUID().toString(), selectedType, code.trim().take(120), carrier,
            (if (selectedType == WorkflowType.SHIPMENT_CREATE_AT_COUNTER) "$recipient · $address" else customer).take(160),
            WorkflowStateMachine.initialStatus(selectedType), now
        )
        tasks.add(0, newTask)
        persist()
        code = ""
        customer = ""
        recipient = ""
        address = ""
        qrDetectedCarrier = null
        carrier = defaultCarrier
        statusMessage = "Aufgabe angelegt. Nächsten Schritt in der Aufgabenkarte ausführen."
    }
    fun advance(task: LocalTask) {
        val next = when (task.type) {
            WorkflowType.PARCEL_PICKUP -> when (task.status) {
                WorkflowStatus.SCANNED -> WorkflowStatus.NEEDS_REVIEW
                WorkflowStatus.NEEDS_REVIEW -> WorkflowStatus.READY
                WorkflowStatus.READY -> WorkflowStatus.PICKUP_PENDING
                WorkflowStatus.PICKUP_PENDING -> WorkflowStatus.AUTHORIZED
                WorkflowStatus.AUTHORIZED -> WorkflowStatus.HANDED_TO_CUSTOMER
                else -> null
            }
            WorkflowType.CARRIER_DELIVERY -> when (task.status) {
                WorkflowStatus.SCANNED -> WorkflowStatus.NEEDS_REVIEW
                WorkflowStatus.NEEDS_REVIEW -> WorkflowStatus.READY
                WorkflowStatus.READY -> WorkflowStatus.RECEIVED
                else -> null
            }
            WorkflowType.CARRIER_COLLECTION -> when (task.status) {
                WorkflowStatus.SCANNED -> WorkflowStatus.NEEDS_REVIEW
                WorkflowStatus.NEEDS_REVIEW -> WorkflowStatus.READY
                WorkflowStatus.READY -> WorkflowStatus.HANDOVER_READY
                WorkflowStatus.HANDOVER_READY -> WorkflowStatus.HANDED_TO_CARRIER
                else -> null
            }
            WorkflowType.SHIPMENT_ACCEPT, WorkflowType.CUSTOMER_RETURN -> when (task.status) {
                WorkflowStatus.SCANNED -> WorkflowStatus.NEEDS_REVIEW
                WorkflowStatus.NEEDS_REVIEW -> WorkflowStatus.READY
                WorkflowStatus.READY -> WorkflowStatus.ACCEPTED
                WorkflowStatus.ACCEPTED -> WorkflowStatus.AWAITING_CARRIER
                else -> null
            }
            WorkflowType.SHIPMENT_CREATE_FROM_QR, WorkflowType.SHIPMENT_CREATE_AT_COUNTER -> when (task.status) {
                WorkflowStatus.SCANNED -> WorkflowStatus.NEEDS_REVIEW
                WorkflowStatus.NEEDS_REVIEW -> WorkflowStatus.READY
                WorkflowStatus.DATA_REQUIRED -> WorkflowStatus.READY
                WorkflowStatus.READY -> WorkflowStatus.SUBMITTED
                WorkflowStatus.SUBMITTED -> WorkflowStatus.LABEL_RECEIVED
                WorkflowStatus.LABEL_RECEIVED -> WorkflowStatus.PRINT_SUBMITTED
                WorkflowStatus.PRINT_SUBMITTED -> WorkflowStatus.PRINT_CONFIRMED
                WorkflowStatus.PRINT_CONFIRMED -> WorkflowStatus.ACCEPTED
                WorkflowStatus.ACCEPTED -> WorkflowStatus.AWAITING_CARRIER
                else -> null
            }
        }
        if (next == null) {
            statusMessage = "Diese Aufgabe ist abgeschlossen oder benötigt einen eigenen Partnerprozess."
            return
        }
        val updated = runCatching {
            WorkflowStateMachine.transition(
                WorkflowInstance(task.id, task.type, task.status, listOf(task.id), task.updatedAt, task.updatedAt),
                next, maxOf(System.currentTimeMillis(), task.updatedAt)
            )
        }.getOrNull()
        if (updated == null) {
            statusMessage = "Ungültiger Statuswechsel wurde verhindert."
            return
        }
        val index = tasks.indexOfFirst { it.id == task.id }
        if (index >= 0) tasks[index] = task.copy(status = updated.status, updatedAt = updated.updatedAtEpochMillis)
        persist()
        statusMessage = when (next) {
            WorkflowStatus.AUTHORIZED -> "Freigabe im Testablauf simuliert. Erst danach ist die Kundenausgabe möglich."
            WorkflowStatus.HANDED_TO_CUSTOMER -> "Ausgabe an Kunden im Testablauf dokumentiert."
            WorkflowStatus.PRINT_CONFIRMED -> "Etikettendruck im Testablauf bestätigt; kein echter Druckauftrag."
            WorkflowStatus.SUBMITTED -> "Partnerübergabe nur simuliert; kein Portal wurde angesprochen."
            else -> "Aufgabe aktualisiert: $next"
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onBack) { Text("← STARTSEITE") }
        Text("KUNDENPAKET-AUFGABEN", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = WorkspaceGold)
        Text("Wähle zuerst den tatsächlichen Kundenauftrag. Alle Abläufe laufen derzeit ausdrücklich im Testmodus.")
        Text("AUFGABE AUSWÄHLEN", color = WorkspaceGold, fontWeight = FontWeight.Bold)
        val options = listOf(
            WorkflowType.SHIPMENT_ACCEPT to "Kundenpaket annehmen (bereits frankiert)",
            WorkflowType.CUSTOMER_RETURN to "Kundenretoure annehmen",
            WorkflowType.PARCEL_PICKUP to "Paket an Kunden ausgeben (Abholung)",
            WorkflowType.SHIPMENT_CREATE_FROM_QR to "Versandlabel aus Kunden-QR starten",
            WorkflowType.SHIPMENT_CREATE_AT_COUNTER to "Neuen Versand am Schalter erfassen",
            WorkflowType.CARRIER_DELIVERY to "Pakete vom Zusteller übernehmen",
            WorkflowType.CARRIER_COLLECTION to "Pakete an Zusteller übergeben"
        )
        options.forEach { (type, title) ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(selected = selectedType == type, onClick = {
                    selectedType = type
                    code = ""
                    qrDetectedCarrier = null
                    carrier = defaultCarrier
                    carrierMenu = false
                    statusMessage = ""
                })
                Text(title, modifier = Modifier.weight(1f))
            }
        }
        if (selectedType != WorkflowType.SHIPMENT_CREATE_AT_COUNTER) {
            OutlinedTextField(code, { value ->
                code = value
                if (qrDetectedCarrier != null) {
                    qrDetectedCarrier = null
                    carrier = defaultCarrier
                    statusMessage = "Sendungsnummer manuell geändert. Bitte den Paketdienst erneut prüfen."
                }
            }, Modifier.fillMaxWidth(), label = {
                Text(
                    when (selectedType) {
                        WorkflowType.PARCEL_PICKUP -> "Abholcode / Sendungsnummer"
                        WorkflowType.SHIPMENT_CREATE_FROM_QR -> "Sendungsnummer (manuelle Eingabe)"
                        else -> "Sendungsnummer"
                    }
                )
            }, singleLine = true)
        } else {
            OutlinedTextField(recipient, { recipient = it }, Modifier.fillMaxWidth(), label = { Text("Empfängername") }, singleLine = true)
            OutlinedTextField(address, { address = it }, Modifier.fillMaxWidth(), label = { Text("Empfängeradresse") })
        }
        if (selectedType == WorkflowType.SHIPMENT_CREATE_FROM_QR) {
            Button(
                onClick = {
                    val activity = hostActivity
                    if (activity == null) {
                        statusMessage = "Kamera-Scanner kann in diesem App-Kontext nicht gestartet werden."
                    } else {
                        qrScanInProgress = true
                        code = ""
                        qrDetectedCarrier = null
                        carrier = defaultCarrier
                        carrierMenu = false
                        statusMessage = "Kunden-QR wird geprüft …"
                        try {
                            val options = GmsBarcodeScannerOptions.Builder()
                                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                                .enableAutoZoom()
                                .build()
                            GmsBarcodeScanning.getClient(activity, options).startScan()
                                .addOnSuccessListener { scannedBarcode ->
                                    qrScanInProgress = false
                                    val rawPayload = scannedBarcode.rawValue.orEmpty()
                                    if (rawPayload.isBlank()) {
                                        statusMessage = "Der QR-Code enthält keinen lesbaren Inhalt."
                                    } else {
                                        val resolved = CarrierAssignmentRules.resolve(
                                            raw = rawPayload,
                                            source = "QR-Code",
                                            allowedCarriers = carriers.toSet()
                                        )
                                        if (
                                            resolved.status == CarrierAssignmentStatus.AUTOMATIC &&
                                            !resolved.carrier.isNullOrBlank()
                                        ) {
                                            code = resolved.code
                                            qrDetectedCarrier = resolved.carrier.orEmpty()
                                            carrier = resolved.carrier.orEmpty()
                                            statusMessage = "Kunden-QR eindeutig erkannt: ${resolved.carrier}. Paketdienstauswahl ist für diese Aufgabe gesperrt; nur die extrahierte Sendungsnummer wird übernommen."
                                        } else {
                                            code = ""
                                            qrDetectedCarrier = null
                                            carrier = defaultCarrier
                                            statusMessage = resolved.message
                                        }
                                    }
                                }
                                .addOnCanceledListener {
                                    qrScanInProgress = false
                                    statusMessage = "QR-Scan abgebrochen."
                                }
                                .addOnFailureListener {
                                    qrScanInProgress = false
                                    statusMessage = "QR-Scan fehlgeschlagen. Prüfe Google Play-Dienste oder gib die Sendungsnummer manuell ein."
                                }
                        } catch (_: Exception) {
                            qrScanInProgress = false
                            statusMessage = "QR-Scanner konnte nicht gestartet werden. Gib die Sendungsnummer manuell ein."
                        }
                    }
                },
                enabled = hostActivity != null && !qrScanInProgress,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (qrScanInProgress) "QR-SCAN LÄUFT …" else "KUNDEN-QR MIT KAMERA SCANNEN")
            }
            Text(
                "Es werden nur eindeutig erkannte Paketdienst-QRs übernommen. Unbekannte QR-Inhalte werden nicht gespeichert.",
                color = Color.LightGray
            )
        }
        if (selectedType in setOf(WorkflowType.SHIPMENT_ACCEPT, WorkflowType.CUSTOMER_RETURN, WorkflowType.SHIPMENT_CREATE_FROM_QR,
                WorkflowType.SHIPMENT_CREATE_AT_COUNTER, WorkflowType.CARRIER_DELIVERY, WorkflowType.CARRIER_COLLECTION)) {
            ExposedDropdownMenuBox(
                expanded = carrierMenu,
                onExpandedChange = {
                    if (qrDetectedCarrier == null) carrierMenu = !carrierMenu
                }
            ) {
                OutlinedTextField(
                    carrier,
                    {},
                    Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                    readOnly = true,
                    label = { Text("Paketdienst") },
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(carrierMenu) }
                )
                ExposedDropdownMenu(expanded = carrierMenu, onDismissRequest = { carrierMenu = false }) {
                    carriers.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option) },
                            enabled = qrDetectedCarrier == null,
                            onClick = { carrier = option; carrierMenu = false }
                        )
                    }
                }
            }
            if (qrDetectedCarrier != null) {
                Text("Paketdienst durch QR-Erkennung festgelegt: $qrDetectedCarrier", color = WorkspaceGold)
            }
        }
        if (selectedType == WorkflowType.PARCEL_PICKUP) {
            OutlinedTextField(customer, { customer = it }, Modifier.fillMaxWidth(), label = { Text("Name des Abholers (optional)") })
            Text("Wichtig: Die Freigabe ist hier nur ein Testschritt. Eine echte Identitäts- oder Abholberechtigungsprüfung ist nicht angebunden.", color = WorkspaceGold)
        }
        Button(onClick = { addTask() }, modifier = Modifier.fillMaxWidth()) { Text("KUNDENAUFGABE ANLEGEN") }
        if (statusMessage.isNotBlank()) Text(statusMessage, color = WorkspaceGold)
        HorizontalDivider()
        Text("OFFENE & ABGESCHLOSSENE AUFGABEN · ${tasks.size}", color = WorkspaceGold, fontWeight = FontWeight.Bold)
        if (tasks.isEmpty()) Text("Noch keine Kundenaufgaben angelegt.")
        tasks.forEach { task ->
            Card(colors = CardDefaults.cardColors(containerColor = WorkspacePanel), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text(options.first { it.first == task.type }.second, fontWeight = FontWeight.Bold)
                    if (task.parcelCode.isNotBlank()) Text("Sendung: ${task.parcelCode}")
                    if (task.customer.isNotBlank()) Text("Kunde/Empfänger: ${task.customer}")
                    Text("Paketdienst: ${task.carrier} · Status: ${task.status}", color = WorkspaceGold)
                    if (task.status !in setOf(WorkflowStatus.HANDED_TO_CUSTOMER, WorkflowStatus.HANDED_TO_CARRIER,
                            WorkflowStatus.AWAITING_CARRIER, WorkflowStatus.RECEIVED)) {
                        Button(onClick = { advance(task) }, modifier = Modifier.fillMaxWidth()) {
                            Text("NÄCHSTEN TESTSCHRITT AUSFÜHREN")
                        }
                    } else Text("Aufgabe abgeschlossen / an nächsten Prozess übergeben.", color = Color.LightGray)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShopSettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val prefs = remember { context.getSharedPreferences("trakuna-shop-settings", Context.MODE_PRIVATE) }
    var shopName by remember { mutableStateOf(prefs.getString("shop_name", "Mein Paketshop").orEmpty()) }
    var staffName by remember { mutableStateOf(prefs.getString("staff_name", "").orEmpty()) }
    var printerName by remember { mutableStateOf(prefs.getString("printer_name", "").orEmpty()) }
    var printerHost by remember { mutableStateOf(prefs.getString("printer_host", "").orEmpty()) }
    var printerPort by remember { mutableStateOf(prefs.getString("printer_port", "631").orEmpty()) }
    var printerPath by remember { mutableStateOf(prefs.getString("printer_path", "/ipp/print").orEmpty()) }
    var printerSecure by remember { mutableStateOf(prefs.getBoolean("printer_secure", false)) }
    var printerStatus by remember { mutableStateOf("Noch kein Netzwerkdrucker geprüft.") }
    var probeBusy by remember { mutableStateOf(false) }
    var probeSummary by remember { mutableStateOf("") }
    var discoveredPrinters by remember { mutableStateOf(emptyList<DiscoveredPrinter>()) }
    var defaultCarrier by remember { mutableStateOf(prefs.getString("default_carrier", "DPD").orEmpty().takeIf { it in WorkspaceCarriers } ?: "DPD") }
    var carrierMenu by remember { mutableStateOf(false) }
    var role by remember { mutableStateOf(prefs.getString("local_role", "ADMINISTRATOR").orEmpty()) }
    var message by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val discovery = remember(context) {
        PrinterDiscovery(
            context = context,
            onPrinterFound = { found -> discoveredPrinters = (discoveredPrinters + found).distinctBy { it.key } },
            onStatus = { printerStatus = it }
        )
    }
    DisposableEffect(discovery) {
        onDispose { discovery.close() }
    }

    fun selectPrinter(found: DiscoveredPrinter) {
        printerName = found.name
        printerHost = found.host
        printerPort = found.port.toString()
        printerSecure = found.metadata.secure
        printerPath = found.metadata.resourcePath ?: "/ipp/print"
        probeSummary = ""
        printerStatus = if (found.serviceType in setOf("_ipp._tcp.", "_ipps._tcp.")) {
            "Druckerdienst ausgewählt. Fähigkeiten können jetzt read-only geprüft werden."
        } else {
            "Dienst erkannt (${found.metadata.protocolLabel}); das ist kein bestätigter IPP-/IPPS-Endpunkt."
        }
    }

    fun probePrinter() {
        val endpoint = TcpEndpointValidator.parse(printerHost, printerPort)
        if (endpoint !is TcpEndpointValidation.Valid) {
            printerStatus = (endpoint as TcpEndpointValidation.Invalid).reason
            return
        }
        probeBusy = true
        probeSummary = ""
        printerStatus = "Prüfe Druckerfähigkeiten read-only …"
        val host = endpoint.endpoint.host
        val port = endpoint.endpoint.port
        val path = printerPath
        val secure = printerSecure
        scope.launch {
            try {
                val result = withContext(Dispatchers.IO) {
                    IppPrinterProbe.probe(host, port, path, secure)
                }
                probeSummary = result.summary()
                printerStatus = "IPP-/IPPS-Fähigkeitsabfrage abgeschlossen. Es wurde kein Druckauftrag gesendet."
                printerName = result.printerName?.takeIf { it.isNotBlank() } ?: printerName
            } catch (error: Exception) {
                printerStatus = "Druckerprüfung fehlgeschlagen: ${error.message ?: "Protokollfehler"}"
            } finally {
                probeBusy = false
            }
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TextButton(onClick = onBack) { Text("← STARTSEITE") }
        Text("EINSTELLUNGEN", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = WorkspaceGold)
        Text("SHOP")
        OutlinedTextField(shopName, { shopName = it }, Modifier.fillMaxWidth(), label = { Text("Paketshop-Name") }, singleLine = true)
        OutlinedTextField(staffName, { staffName = it }, Modifier.fillMaxWidth(), label = { Text("Mitarbeiter / Gerätebezeichnung") }, singleLine = true)
        Text("LOKALE ANSICHTSROLLE")
        listOf("ADMINISTRATOR", "EMPLOYEE").forEach { option ->
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                RadioButton(selected = role == option, onClick = { role = option })
                Text(if (option == "ADMINISTRATOR") "Administrator" else "Mitarbeiter")
            }
        }
        Text("Die Rollenwahl ist in dieser Testversion nur eine lokale Ansichtsumschaltung. Es gibt noch keine echte Anmeldung, Benutzerverwaltung oder serverseitige Zugriffskontrolle.", color = WorkspaceGold)
        HorizontalDivider()
        Text("PAKETDIENSTE")
        ExposedDropdownMenuBox(expanded = carrierMenu, onExpandedChange = { carrierMenu = !carrierMenu }) {
            OutlinedTextField(defaultCarrier, {}, Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                readOnly = true, label = { Text("Bevorzugter Paketdienst") },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(carrierMenu) })
            ExposedDropdownMenu(expanded = carrierMenu, onDismissRequest = { carrierMenu = false }) {
                WorkspaceCarriers.forEach { option ->
                    DropdownMenuItem(text = { Text(option) }, onClick = {
                        defaultCarrier = option
                        carrierMenu = false
                    })
                }
            }
        }
        Text("Auswahl: DPD · GLS · Hermes · UPS · DHL · FedEx. Österreichische Post ist nicht enthalten.", color = Color.LightGray)
        Text("Partnerkonten und Freischaltungen werden hier noch nicht verbunden. Keine Zugangsdaten eingeben.")
        HorizontalDivider()
        Text("EIN SHOPDRUCKER · WLAN / LAN")
        Text("Suche im lokalen Netzwerk nach IPP-/IPPS- und anderen Druckerdiensten. Die Anzeige ist nur ein Fundhinweis; erst die separate IPP-Abfrage bestätigt technische Fähigkeiten.")
        Button(onClick = { discoveredPrinters = emptyList(); discovery.start() }, modifier = Modifier.fillMaxWidth()) {
            Text("NETZWERKDRUCKER SUCHEN")
        }
        OutlinedButton(onClick = { discovery.stop() }, modifier = Modifier.fillMaxWidth()) { Text("SUCHE BEENDEN") }
        discoveredPrinters.forEach { found ->
            OutlinedButton(onClick = { selectPrinter(found) }, modifier = Modifier.fillMaxWidth()) {
                Text(listOf(found.name, found.metadata.model, "${found.host}:${found.port}", found.metadata.protocolLabel)
                    .filterNotNull().joinToString(" · "))
            }
        }
        OutlinedTextField(printerName, { printerName = it }, Modifier.fillMaxWidth(), label = { Text("Druckername") }, singleLine = true)
        OutlinedTextField(printerHost, { printerHost = it; probeSummary = "" }, Modifier.fillMaxWidth(), label = { Text("Drucker-IP / Hostname") }, singleLine = true)
        OutlinedTextField(printerPort, { printerPort = it.filter(Char::isDigit).take(5); probeSummary = "" }, Modifier.fillMaxWidth(), label = { Text("IPP-Port (meist 631)") }, singleLine = true)
        OutlinedTextField(printerPath, { printerPath = it; probeSummary = "" }, Modifier.fillMaxWidth(), label = { Text("IPP-Ressourcenpfad") }, singleLine = true)
        OutlinedButton(onClick = { printerSecure = !printerSecure; probeSummary = "" }, modifier = Modifier.fillMaxWidth()) {
            Text(if (printerSecure) "IPPS / TLS aktiv – zu IPP wechseln" else "IPP aktiv – zu IPPS / TLS wechseln")
        }
        Button(onClick = { probePrinter() }, enabled = printerHost.isNotBlank() && !probeBusy, modifier = Modifier.fillMaxWidth()) {
            Text(if (probeBusy) "DRUCKER WIRD GEPRÜFT …" else "DRUCKERFÄHIGKEITEN READ-ONLY PRÜFEN")
        }
        Text(printerStatus, color = WorkspaceGold)
        if (probeSummary.isNotBlank()) Text(probeSummary, color = Color.LightGray)
        Text("WICHTIG: Testmodus. Diese Version sendet keine Druckaufträge. Die IPP-Abfrage liest ausschließlich Gerätestatus und unterstützte Formate/Medien. Nur private oder lokale Netzwerkadressen sind zugelassen.", color = WorkspaceGold)
        Text("BLUETOOTH")
        Text("Bluetooth-Kopplung ist noch keine Druckintegration. SPP, BLE/GATT und Herstellerprotokolle sind nicht aktiviert; dafür muss zuerst das konkrete Druckermodell und seine Druckersprache geprüft werden.")
        HorizontalDivider()
        Text("SICHERHEIT & DATEN")
        Text("Testmodus ist verpflichtend aktiv. Keine Buchungen, echten Portalaktionen oder Druckaufträge.")
        Text("Paketdaten bleiben lokal auf diesem Gerät. Mehrgeräte-Synchronisierung ist noch nicht eingerichtet.")
        Button(onClick = {
            prefs.edit()
                .putString("shop_name", shopName.trim())
                .putString("staff_name", staffName.trim())
                .putString("printer_name", printerName.trim())
                .putString("printer_host", printerHost.trim())
                .putString("printer_port", printerPort.trim())
                .putString("printer_path", printerPath.trim())
                .putBoolean("printer_secure", printerSecure)
                .putString("default_carrier", defaultCarrier.trim())
                .putString("local_role", role)
                .apply()
            message = "Lokale Einstellungen gespeichert."
        }, modifier = Modifier.fillMaxWidth()) { Text("EINSTELLUNGEN SPEICHERN") }
        if (message.isNotBlank()) Text(message, color = WorkspaceGold)
    }
}
