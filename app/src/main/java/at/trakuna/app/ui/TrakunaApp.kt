package at.trakuna.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Typography
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import at.trakuna.app.data.BackupEncryption
import at.trakuna.app.data.ParcelStore
import at.trakuna.app.domain.BackupValidation
import at.trakuna.app.domain.BarcodeKind
import at.trakuna.app.domain.Carrier
import at.trakuna.app.domain.CarrierDetector
import at.trakuna.app.domain.OperatorRole
import at.trakuna.app.domain.ParcelEvent
import at.trakuna.app.domain.ParcelEventType
import at.trakuna.app.domain.ParcelRecord
import at.trakuna.app.domain.ParcelStatus
import at.trakuna.app.domain.ParcelWorkflow
import at.trakuna.app.domain.PrinterMode
import at.trakuna.app.domain.ShopSettings
import at.trakuna.app.domain.WorkType
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

private val Forest = Color(0xFF12382F)
private val Gold = Color(0xFFD0AE58)
private val ElectricBlue = Color(0xFF2676C8)
private val Copper = Color(0xFFB66B45)
private val Steel = Color(0xFF69777B)

@Composable
fun TrakunaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Forest,
            onPrimary = Color.White,
            secondary = Gold,
            onSecondary = Color(0xFF1E241F),
            tertiary = ElectricBlue,
            background = Color(0xFFF3F5F4),
            surface = Color.White,
            onSurface = Color(0xFF18221F),
            outline = Steel
        ),
        typography = Typography(),
        content = content
    )
}

private enum class AppScreen(val label: String) {
    TASKS("Aufgaben"),
    SCAN("Erfassen"),
    PARCELS("Pakete"),
    PARTNERS("Partner"),
    SETTINGS("Einstellungen")
}

@Composable
fun TrakunaApp(store: ParcelStore) {
    var screenName by rememberSaveable { mutableStateOf(AppScreen.TASKS.name) }
    var parcels by remember { mutableStateOf(store.loadParcels()) }
    var settings by remember { mutableStateOf(store.loadSettings()) }
    var storageError by remember { mutableStateOf(store.storageError()) }
    var selectedWorkName by rememberSaveable { mutableStateOf(WorkType.CUSTOMER_ACCEPTANCE.name) }
    var trackingInput by rememberSaveable { mutableStateOf("") }
    var selectedCarrierName by rememberSaveable { mutableStateOf(settings.defaultCarrier.name) }
    var suggestedCarrierName by rememberSaveable { mutableStateOf<String?>(null) }
    var message by rememberSaveable { mutableStateOf("Nur lokale Erfassung. Kein Carrier-Auftrag und kein echter Druck.") }
    var roleMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var pendingPermanentDelete by remember { mutableStateOf<ParcelRecord?>(null) }

    val screen = runCatching { AppScreen.valueOf(screenName) }.getOrDefault(AppScreen.TASKS)
    val activeScreen = if (
        screen == AppScreen.SETTINGS && settings.operatorRole != OperatorRole.ADMIN
    ) AppScreen.TASKS else screen
    val selectedWork = runCatching { WorkType.valueOf(selectedWorkName) }.getOrDefault(WorkType.CUSTOMER_ACCEPTANCE)
    val selectedCarrier = runCatching { Carrier.valueOf(selectedCarrierName) }.getOrDefault(Carrier.UNKNOWN)
    val suggestedCarrier = suggestedCarrierName?.let { name ->
        runCatching { Carrier.valueOf(name) }.getOrNull()
    }

    fun saveParcel() {
        val number = CarrierDetector.normalizeTrackingNumber(trackingInput)
        if (!CarrierDetector.isValidTrackingNumber(number)) {
            message = "Bitte eine gültige Sendungsnummer mit mindestens einer Ziffer eingeben."
            return
        }

        if (selectedWork == WorkType.CUSTOMER_QR) {
            message = "Ein Kunden-QR wird nur lokal geprüft. Bitte die Suchfunktion verwenden; es wird kein neuer Paketvorgang angelegt."
            return
        }

        if (selectedWork == WorkType.CUSTOMER_PICKUP || selectedWork == WorkType.COURIER_HANDOVER) {
            val existing = store.findOpenParcelByTrackingNumber(number)
            if (existing == null) {
                storageError = store.storageError()
                message = "Kein offener lokaler Paketvorgang mit dieser Sendungsnummer gefunden. Es wurde nichts angelegt oder verändert."
                return
            }
            val completed = when (selectedWork) {
                WorkType.CUSTOMER_PICKUP -> ParcelWorkflow.confirmCustomerPickup(existing)
                WorkType.COURIER_HANDOVER -> ParcelWorkflow.confirmCourierHandover(existing)
                else -> null
            }
            if (completed == null) {
                message = when (selectedWork) {
                    WorkType.CUSTOMER_PICKUP ->
                        "Dieser lokale Vorgang ist keine zuvor erfasste Zustellerannahme. Er wurde nicht verändert."
                    WorkType.COURIER_HANDOVER ->
                        "Nur eine zuvor angenommene Kundensendung, Retoure oder ein neuer Versand kann dem Zusteller übergeben werden."
                    else -> "Dieser Vorgang kann in diesem Arbeitsablauf nicht abgeschlossen werden."
                }
                return
            }
            if (!store.upsertParcel(completed)) {
                storageError = store.storageError() ?: "Übergabe konnte nicht sicher dokumentiert werden."
                message = storageError ?: "Übergabe fehlgeschlagen."
                return
            }
            parcels = store.loadParcels()
            storageError = store.storageError()
            trackingInput = ""
            suggestedCarrierName = null
            message = if (selectedWork == WorkType.CUSTOMER_PICKUP) {
                "Kundenabholung lokal dokumentiert. Keine externe Carrier-Bestätigung."
            } else {
                "Zustellerübergabe lokal dokumentiert. Keine externe Carrier-Bestätigung."
            }
            screenName = AppScreen.PARCELS.name
            return
        }

        if (selectedCarrier == Carrier.UNKNOWN) {
            message = "Bitte DPD, GLS, Hermes oder UPS ausdrücklich auswählen."
            return
        }
        val parcel = ParcelRecord(
            id = UUID.randomUUID().toString(),
            trackingNumber = number,
            carrier = selectedCarrier,
            workType = selectedWork
        )
        if (!store.upsertParcel(parcel)) {
            storageError = store.storageError() ?: "Aufgabe konnte nicht sicher gespeichert werden."
            message = storageError ?: "Speichern fehlgeschlagen."
            return
        }
        parcels = store.loadParcels()
        storageError = store.storageError()
        trackingInput = ""
        suggestedCarrierName = null
        message = "Aufgabe lokal verschlüsselt im Testmodus gespeichert."
        screenName = AppScreen.PARCELS.name
    }

    fun changeLocalRole(role: OperatorRole) {
        roleMenuExpanded = false
        if (role == settings.operatorRole) return
        val saved = store.saveSettings(settings.copy(operatorRole = role))
        if (saved) {
            settings = store.loadSettings()
            storageError = store.storageError()
            screenName = AppScreen.TASKS.name
            message = if (role == OperatorRole.ADMIN) {
                "Administrator-Testansicht aktiviert. Dies ist keine sichere Anmeldung."
            } else {
                "Mitarbeiter-Testansicht aktiviert. Dies ist keine sichere Anmeldung."
            }
        } else {
            storageError = store.storageError() ?: "Ansicht konnte nicht geändert werden."
        }
    }

    fun lookupCustomerQr() {
        val number = CarrierDetector.normalizeTrackingNumber(trackingInput)
        if (!CarrierDetector.isValidTrackingNumber(number)) {
            message = "Der QR enthält keine unterstützte Sendungsnummer. Es wurden keine QR-Rohdaten gespeichert."
            return
        }
        val existing = store.findOpenParcelByTrackingNumber(number)
        storageError = store.storageError()
        message = if (existing == null) {
            "Keine passende offene Sendung im lokalen Bestand. Der QR wurde nicht gespeichert."
        } else {
            "Lokaler Treffer: ${existing.carrier.label} · ${existing.workType.label} · ${existing.status.label}. Der Vorgang wurde nicht verändert."
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Forest)
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TRAKUNA",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = settings.shopName,
                        color = Gold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
                Box {
                    TextButton(onClick = { roleMenuExpanded = true }) {
                        Text(
                            if (settings.operatorRole == OperatorRole.ADMIN) "ADMIN" else "MITARBEITER",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    DropdownMenu(
                        expanded = roleMenuExpanded,
                        onDismissRequest = { roleMenuExpanded = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Mitarbeiteransicht") },
                            onClick = { changeLocalRole(OperatorRole.EMPLOYEE) }
                        )
                        DropdownMenuItem(
                            text = { Text("Administratoransicht") },
                            onClick = { changeLocalRole(OperatorRole.ADMIN) }
                        )
                    }
                }
            }

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("TESTMODUS IST FEST AKTIV", color = Forest, fontWeight = FontWeight.Bold)
                    Text(
                        "Keine Buchungen, keine automatischen Portalaktionen, keine echten Druckaufträge. Die Rollenwahl wechselt nur die Testansicht und schützt nicht vor unberechtigtem Zugriff.",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            if (storageError != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp)
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("SPEICHERHINWEIS", color = Copper, fontWeight = FontWeight.Bold)
                        Text(storageError.orEmpty(), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                when (activeScreen) {
                    AppScreen.TASKS -> TasksPanel(
                        records = parcels,
                        onChoose = { work ->
                            selectedWorkName = work.name
                            trackingInput = ""
                            selectedCarrierName = Carrier.UNKNOWN.name
                            suggestedCarrierName = null
                            message = if (settings.defaultCarrier == Carrier.UNKNOWN) {
                                "Bitte Paketdienst für diese Sendung auswählen."
                            } else {
                                "Shop-Standard ist ${settings.defaultCarrier.label}. Für diese Sendung bitte ausdrücklich bestätigen."
                            }
                            screenName = AppScreen.SCAN.name
                        }
                    )
                    AppScreen.SCAN -> ScanPanel(
                        selectedTask = selectedWork,
                        trackingInput = trackingInput,
                        onTrackingChange = { trackingInput = it },
                        selectedCarrier = selectedCarrier,
                        defaultCarrier = settings.defaultCarrier,
                        onUseDefaultCarrier = { carrier ->
                            selectedCarrierName = carrier.name
                            message = "${carrier.label} als Paketdienst für diese Sendung bestätigt."
                        },
                        onCarrierChange = {
                            selectedCarrierName = it.name
                            suggestedCarrierName = null
                        },
                        suggestedCarrier = suggestedCarrier,
                        onConfirmSuggestion = {
                            selectedCarrierName = it.name
                            suggestedCarrierName = null
                            message = "${it.label} ausdrücklich bestätigt. Bitte vor dem Speichern die Sendungsnummer prüfen."
                        },
                        message = message,
                        onMessage = { message = it },
                        onAssessment = { assessment ->
                            trackingInput = assessment.trackingNumber.orEmpty()
                            suggestedCarrierName = assessment.suggestedCarrier?.name
                            message = if (selectedWork == WorkType.CUSTOMER_QR) {
                                if (assessment.trackingNumber == null) {
                                    "QR erkannt, aber keine unterstützte Sendungsnummer extrahiert. Rohdaten werden nicht gespeichert."
                                } else {
                                    "Sendungsnummer aus QR erkannt. Jetzt im lokalen Bestand prüfen; der QR wird nicht gespeichert."
                                }
                            } else {
                                assessment.message
                            }
                        },
                        onSave = ::saveParcel,
                        onLookup = ::lookupCustomerQr
                    )
                    AppScreen.PARTNERS -> PartnerAccessPanel()
                    AppScreen.PARCELS -> ParcelsPanel(
                        parcels = parcels,
                        onComplete = { parcel ->
                            ParcelWorkflow.complete(parcel)?.let {
                                if (store.upsertParcel(it)) {
                                    parcels = store.loadParcels()
                                    storageError = store.storageError()
                                } else {
                                    storageError = store.storageError() ?: "Status konnte nicht gespeichert werden."
                                }
                            }
                        },
                        onCancel = { parcel ->
                            ParcelWorkflow.cancel(parcel)?.let {
                                if (store.upsertParcel(it)) {
                                    parcels = store.loadParcels()
                                    storageError = store.storageError()
                                } else {
                                    storageError = store.storageError() ?: "Status konnte nicht gespeichert werden."
                                }
                            }
                        },
                        onArchive = { parcel ->
                            if (store.archiveParcel(parcel.id)) {
                                parcels = store.loadParcels()
                                storageError = store.storageError()
                            } else storageError = store.storageError() ?: "Archivieren fehlgeschlagen."
                        },
                        onRestore = { parcel ->
                            if (store.restoreParcel(parcel.id)) {
                                parcels = store.loadParcels()
                                storageError = store.storageError()
                            } else storageError = store.storageError() ?: "Wiederherstellen fehlgeschlagen."
                        },
                        onDelete = { parcel -> pendingPermanentDelete = parcel }
                    )
                    AppScreen.SETTINGS -> SettingsPanel(
                        settings = settings,
                        store = store,
                        onSave = { updated ->
                            val saved = store.saveSettings(updated)
                            if (saved) {
                                settings = store.loadSettings()
                                storageError = store.storageError()
                                selectedCarrierName = settings.defaultCarrier.name
                                message = "Einstellungen verschlüsselt gespeichert."
                            } else {
                                storageError = store.storageError() ?: "Einstellungen konnten nicht gespeichert werden."
                            }
                            saved
                        },
                        onVaultChanged = {
                            parcels = store.loadParcels()
                            settings = store.loadSettings()
                            storageError = store.storageError()
                            selectedCarrierName = settings.defaultCarrier.name
                        }
                    )
                }
            }

            NavigationBar {
                AppScreen.values()
                    .filter { it != AppScreen.SETTINGS || settings.operatorRole == OperatorRole.ADMIN }
                    .forEach { item ->
                        NavigationBarItem(
                            selected = activeScreen == item,
                            onClick = { screenName = item.name },
                            icon = { Text(item.label.take(1), fontWeight = FontWeight.Bold) },
                            label = { Text(item.label) }
                        )
                    }
            }

            val deleteCandidate = pendingPermanentDelete
            if (deleteCandidate != null) {
                AlertDialog(
                    onDismissRequest = { pendingPermanentDelete = null },
                    title = { Text("Paket endgültig löschen?") },
                    text = {
                        Text(
                            "Der archivierte Vorgang ${deleteCandidate.trackingNumber} wird dauerhaft von diesem Gerät entfernt. Diese Aktion kann nicht rückgängig gemacht werden."
                        )
                    },
                    confirmButton = {
                        Button(onClick = {
                            if (store.permanentlyDeleteArchivedParcel(deleteCandidate.id)) {
                                parcels = store.loadParcels()
                                storageError = store.storageError()
                                message = "Archivierter Vorgang endgültig gelöscht."
                            } else {
                                storageError = store.storageError() ?: "Löschen fehlgeschlagen."
                            }
                            pendingPermanentDelete = null
                        }) {
                            Text("Endgültig löschen")
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { pendingPermanentDelete = null }) {
                            Text("Abbrechen")
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun TasksPanel(
    records: List<ParcelRecord>,
    onChoose: (WorkType) -> Unit
) {
    var selectedArea by rememberSaveable { mutableStateOf<String?>(null) }
    val openCount = records.count { it.status == ParcelStatus.OPEN }
    val areaTasks = when (selectedArea) {
        "Kunden" -> listOf(WorkType.CUSTOMER_ACCEPTANCE, WorkType.CUSTOMER_RETURN, WorkType.CUSTOMER_PICKUP, WorkType.CUSTOMER_QR)
        "Zusteller" -> listOf(WorkType.COURIER_ACCEPTANCE, WorkType.COURIER_HANDOVER)
        "Versand" -> listOf(WorkType.NEW_SHIPMENT)
        else -> emptyList()
    }
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (selectedArea == null) {
            Text("Arbeitsbereiche", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Text("$openCount offene Aufgaben · Bereich auswählen", color = Steel, style = MaterialTheme.typography.bodySmall)
            listOf(
                "Kunden" to "Annahme, Retouren, Abholung und Kunden-QR",
                "Zusteller" to "Eingehende und ausgehende Zustellerpakete",
                "Versand" to "Neuen Versand am Schalter erfassen"
            ).forEach { (area, description) ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(area, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            Text(description, color = Steel, style = MaterialTheme.typography.bodySmall)
                        }
                        OutlinedButton(onClick = { selectedArea = area }) { Text("Öffnen") }
                    }
                }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { selectedArea = null }) { Text("‹ Bereiche") }
                Text(selectedArea.orEmpty(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            }
            areaTasks.forEach { work ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(work.label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                            Text(work.description, style = MaterialTheme.typography.bodySmall, color = Steel)
                        }
                        Button(onClick = { onChoose(work) }) { Text("Start") }
                    }
                }
            }
        }
    }
}

@Composable
private fun PartnerAccessPanel() {
    val context = LocalContext.current
    var portalMessage by rememberSaveable { mutableStateOf("Partnerseiten werden separat geöffnet. Anmeldung jeweils mit dem eigenen Partnerkonto.") }
    val portals = listOf(
        "DPD Business" to "https://business.dpd.at/auth/login",
        "GLS YourGLS" to "https://gls-group.com/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT",
        "Hermes Geschäftskunden" to "https://www.myhermes.at/geschaeftskunden/uebersicht/",
        "UPS Business" to "https://www.ups.com/mychoicebusiness?loc=de_AT"
    )
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Partnerzugänge", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            "Hier erreichst du die Partnerportale direkt. TRAKUNA meldet dich nicht automatisch an: Für DPD, GLS, Hermes und UPS gelten jeweils eigene Zugangsdaten. Eine gemeinsame Anmeldung ist nur möglich, wenn der jeweilige Anbieter eine offizielle SSO- oder Schnittstellenfreigabe bereitstellt.",
            color = Steel,
            style = MaterialTheme.typography.bodySmall
        )
        portals.forEach { (label, url) ->
            OutlinedButton(
                onClick = {
                    portalMessage = runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        "$label wurde im Browser geöffnet."
                    }.getOrElse { "Browser konnte nicht geöffnet werden." }
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text(label) }
        }
        Text(portalMessage, color = Steel, style = MaterialTheme.typography.labelSmall)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Sicherheitshinweis", fontWeight = FontWeight.Bold, color = Forest)
                Text("Partnerpasswörter nicht in TRAKUNA eingeben oder speichern. Die jeweilige Anmeldung erfolgt direkt auf der Website des Anbieters.")
            }
        }
    }
}

@Composable
private fun ScanPanel(
    selectedTask: WorkType,
    trackingInput: String,
    onTrackingChange: (String) -> Unit,
    selectedCarrier: Carrier,
    defaultCarrier: Carrier,
    onUseDefaultCarrier: (Carrier) -> Unit,
    onCarrierChange: (Carrier) -> Unit,
    suggestedCarrier: Carrier?,
    onConfirmSuggestion: (Carrier) -> Unit,
    message: String,
    onMessage: (String) -> Unit,
    onAssessment: (at.trakuna.app.domain.ScanAssessment) -> Unit,
    onSave: () -> Unit,
    onLookup: () -> Unit
) {
    val context = LocalContext.current
    val isCustomerQr = selectedTask == WorkType.CUSTOMER_QR
    val isExistingParcelAction = selectedTask == WorkType.CUSTOMER_PICKUP ||
        selectedTask == WorkType.COURIER_HANDOVER
    val options = remember(selectedTask) {
        val builder = GmsBarcodeScannerOptions.Builder()
        if (isCustomerQr) {
            builder.setBarcodeFormats(Barcode.FORMAT_QR_CODE)
        } else {
            builder.setBarcodeFormats(
                Barcode.FORMAT_CODE_128,
                Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_QR_CODE,
                Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_PDF417,
                Barcode.FORMAT_AZTEC
            )
        }
        builder.enableAutoZoom().build()
    }
    val scanner = remember(context, options) { GmsBarcodeScanning.getClient(context, options) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(selectedTask.label, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Text(
            when {
                isCustomerQr -> "Kunden-QR lesen und ausschließlich mit offenen lokalen Sendungen abgleichen."
                isExistingParcelAction -> "Vorhandene Sendung suchen. Die lokale Übergabe wird erst nach eindeutiger Übereinstimmung dokumentiert."
                else -> "Scannen oder Sendungsnummer manuell eingeben."
            },
            color = Steel
        )
        Button(
            onClick = {
                scanner.startScan()
                    .addOnSuccessListener { barcode ->
                        val kind = when (barcode.format) {
                            Barcode.FORMAT_CODE_128 -> BarcodeKind.CODE_128
                            Barcode.FORMAT_CODE_39 -> BarcodeKind.CODE_39
                            Barcode.FORMAT_QR_CODE -> BarcodeKind.QR
                            Barcode.FORMAT_DATA_MATRIX -> BarcodeKind.DATA_MATRIX
                            Barcode.FORMAT_PDF417 -> BarcodeKind.PDF_417
                            Barcode.FORMAT_AZTEC -> BarcodeKind.AZTEC
                            else -> BarcodeKind.OTHER
                        }
                        onAssessment(CarrierDetector.assess(barcode.rawValue.orEmpty(), kind))
                    }
                    .addOnCanceledListener { onMessage("Scan wurde abgebrochen.") }
                    .addOnFailureListener { onMessage("Scanner nicht verfügbar. Bitte Sendungsnummer manuell eingeben.") }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (isCustomerQr) "Kunden-QR-Code scannen" else "Barcode / QR-Code scannen")
        }
        OutlinedTextField(
            value = trackingInput,
            onValueChange = onTrackingChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(if (isCustomerQr) "Sendungsnummer aus Kunden-QR (optional)" else "Sendungsnummer") },
            singleLine = true
        )
        if (!isCustomerQr && !isExistingParcelAction) {
            CarrierChoice(
                label = "Paketdienst",
                selected = selectedCarrier,
                values = Carrier.values().toList(),
                onSelected = onCarrierChange
            )
        }
        if (!isCustomerQr && !isExistingParcelAction &&
            selectedCarrier == Carrier.UNKNOWN && defaultCarrier != Carrier.UNKNOWN
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Shop-Standard: ${defaultCarrier.label}", fontWeight = FontWeight.Bold)
                    Text("Der Standard wird nicht stillschweigend zugewiesen.")
                    Button(onClick = { onUseDefaultCarrier(defaultCarrier) }) {
                        Text("${defaultCarrier.label} für diese Sendung bestätigen")
                    }
                }
            }
        }
        if (!isCustomerQr && !isExistingParcelAction && suggestedCarrier != null) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text("Erkennungsvorschlag: ${suggestedCarrier.label}", color = Forest, fontWeight = FontWeight.Bold)
                    Text("Der Vorschlag wird nicht automatisch übernommen.")
                    Button(onClick = { onConfirmSuggestion(suggestedCarrier) }) {
                        Text("${suggestedCarrier.label} ausdrücklich bestätigen")
                    }
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Text(message, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall)
        }
        when {
            isCustomerQr -> Button(onClick = onLookup, modifier = Modifier.fillMaxWidth()) {
                Text("Im lokalen Paketbestand suchen")
            }
            isExistingParcelAction -> Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (selectedTask == WorkType.CUSTOMER_PICKUP) {
                        "Sendung finden und Kundenabholung dokumentieren"
                    } else {
                        "Sendung finden und Zustellerübergabe dokumentieren"
                    }
                )
            }
            else -> Button(onClick = onSave, modifier = Modifier.fillMaxWidth()) {
                Text("Lokal im Testmodus speichern")
            }
        }
        Text(
            "Der Scan-Rohinhalt wird nicht gespeichert. Unbekannte oder mehrdeutige Codes bleiben ungeordnet.",
            style = MaterialTheme.typography.bodySmall,
            color = Steel
        )
    }
}

@Composable
private fun ParcelsPanel(
    parcels: List<ParcelRecord>,
    onComplete: (ParcelRecord) -> Unit,
    onCancel: (ParcelRecord) -> Unit,
    onArchive: (ParcelRecord) -> Unit,
    onRestore: (ParcelRecord) -> Unit,
    onDelete: (ParcelRecord) -> Unit
) {
    var showArchive by rememberSaveable { mutableStateOf(false) }
    var searchText by rememberSaveable { mutableStateOf("") }
    val visible = parcels
        .filter { (it.archivedAt != null) == showArchive }
        .filter {
            searchText.isBlank() ||
                it.trackingNumber.contains(searchText.trim(), ignoreCase = true) ||
                it.carrier.label.contains(searchText.trim(), ignoreCase = true) ||
                it.workType.label.contains(searchText.trim(), ignoreCase = true)
        }
    Column(modifier = Modifier.fillMaxSize()) {
        Text("Paketaufgaben", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = { showArchive = false }) {
                Text("Aktiv / erledigt (${parcels.count { it.archivedAt == null }})")
            }
            TextButton(onClick = { showArchive = true }) {
                Text("Archiv (${parcels.count { it.archivedAt != null }})")
            }
        }
        OutlinedTextField(
            value = searchText,
            onValueChange = { searchText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Sendungsnummer, Paketdienst oder Aufgabe suchen") },
            singleLine = true
        )
        if (visible.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    when {
                        searchText.isNotBlank() -> "Keine passenden Vorgänge gefunden."
                        showArchive -> "Das Archiv ist leer."
                        else -> "Noch keine Paketaufgaben."
                    },
                    color = Steel
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(visible, key = { it.id }) { parcel ->
                    var historyExpanded by rememberSaveable(parcel.id) { mutableStateOf(false) }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(parcel.trackingNumber, fontWeight = FontWeight.Bold)
                            Text("${parcel.carrier.label} · ${parcel.workType.label}")
                            Text(
                                "${parcel.status.label} · erstellt ${formatTimestamp(parcel.createdAt)}",
                                color = Steel,
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (parcel.archivedAt != null) {
                                Text("Archiviert: ${formatTimestamp(parcel.archivedAt)}", color = Steel, style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onRestore(parcel) }) { Text("Wiederherstellen") }
                                    TextButton(onClick = { onDelete(parcel) }) { Text("Endgültig löschen") }
                                }
                            } else if (parcel.status == ParcelStatus.OPEN) {
                                when (parcel.workType) {
                                    WorkType.COURIER_ACCEPTANCE -> Text(
                                        "Nächster Schritt: Kundenabholung über die Aufgabe „Kundenabholung“ dokumentieren.",
                                        color = Steel,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    WorkType.CUSTOMER_ACCEPTANCE,
                                    WorkType.CUSTOMER_RETURN,
                                    WorkType.NEW_SHIPMENT -> Text(
                                        "Nächster Schritt: Übergabe über die Aufgabe „Zustellerübergabe“ dokumentieren.",
                                        color = Steel,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                    else -> Button(onClick = { onComplete(parcel) }) { Text("Lokal erledigt") }
                                }
                                TextButton(onClick = { onCancel(parcel) }) { Text("Abbrechen") }
                            } else {
                                TextButton(onClick = { onArchive(parcel) }) { Text("Ins Archiv verschieben") }
                            }
                            TextButton(onClick = { historyExpanded = !historyExpanded }) {
                                Text(
                                    if (historyExpanded) "Historie ausblenden"
                                    else "Historie anzeigen (${parcel.history.size})"
                                )
                            }
                            if (historyExpanded) {
                                parcel.history.asReversed().forEach { event ->
                                    Text(
                                        "${formatTimestamp(event.at)} · ${describeParcelEvent(event)}",
                                        color = Steel,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsPanel(
    settings: ShopSettings,
    store: ParcelStore,
    onSave: (ShopSettings) -> Boolean,
    onVaultChanged: () -> Unit
) {
    val context = LocalContext.current
    var shopName by remember(settings) { mutableStateOf(settings.shopName) }
    var deviceName by remember(settings) { mutableStateOf(settings.deviceName) }
    var defaultCarrier by remember(settings) { mutableStateOf(settings.defaultCarrier) }
    var printerMode by remember(settings) { mutableStateOf(settings.printerMode) }
    var printerName by remember(settings) { mutableStateOf(settings.printerName) }
    var backupMessage by rememberSaveable { mutableStateOf("") }
    var pendingBackup by remember { mutableStateOf<String?>(null) }
    var pendingBackupCount by remember { mutableStateOf<Int?>(null) }
    var pendingBackupPassword by remember { mutableStateOf("") }
    var exportPassphrase by remember { mutableStateOf("") }
    var exportPassphraseConfirm by remember { mutableStateOf("") }
    var importPassphrase by remember { mutableStateOf("") }
    var pendingExportPassphrase by remember { mutableStateOf("") }
    var showExportPassphraseDialog by rememberSaveable { mutableStateOf(false) }
    var showImportPassphraseDialog by rememberSaveable { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        if (uri == null) {
            pendingExportPassphrase = ""
            backupMessage = "Export abgebrochen."
        } else {
            backupMessage = runCatching {
                val encrypted = store.exportBackup(pendingExportPassphrase.toCharArray())
                val output = context.contentResolver.openOutputStream(uri, "wt")
                    ?: error("Datei konnte nicht geöffnet werden.")
                output.use { it.write(encrypted.toByteArray(Charsets.UTF_8)) }
                "Verschlüsselte Sicherung mit ${store.loadParcels().size} Datensätzen exportiert. Passphrase separat und sicher aufbewahren."
            }.getOrElse { "Export fehlgeschlagen: ${it.message ?: "unbekannter Fehler"}" }
            pendingExportPassphrase = ""
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) {
            backupMessage = "Import abgebrochen."
        } else {
            val result = runCatching {
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Datei konnte nicht geöffnet werden.")
                input.use { stream ->
                    val output = java.io.ByteArrayOutputStream()
                    val buffer = ByteArray(8192)
                    var total = 0
                    while (true) {
                        val count = stream.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= BackupEncryption.MAX_BACKUP_BYTES) { "Sicherungsdatei ist größer als 4 MiB." }
                        output.write(buffer, 0, count)
                    }
                    output.toString(Charsets.UTF_8.name())
                }
            }
            if (result.isFailure) {
                backupMessage = "Importprüfung fehlgeschlagen: ${result.exceptionOrNull()?.message ?: "Datei nicht lesbar"}"
            } else {
                pendingBackup = result.getOrThrow()
                importPassphrase = ""
                showImportPassphraseDialog = true
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Shop-Einstellungen", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        OutlinedTextField(shopName, { shopName = it.take(100) }, modifier = Modifier.fillMaxWidth(), label = { Text("Shopname") }, singleLine = true)
        OutlinedTextField(deviceName, { deviceName = it.take(100) }, modifier = Modifier.fillMaxWidth(), label = { Text("Gerätebezeichnung") }, singleLine = true)
        ChoiceDropdown("Bevorzugter Paketdienst", defaultCarrier, Carrier.values().toList(), { it.label }, { defaultCarrier = it })
        Text("Druckerprofil")
        ChoiceDropdown("Verbindungstyp", printerMode, PrinterMode.values().toList(), { it.label }, { printerMode = it })
        OutlinedTextField(printerName, { printerName = it.take(100) }, modifier = Modifier.fillMaxWidth(), label = { Text("Druckername / Modell") }, singleLine = true)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Drucker noch nicht verbunden", color = Copper, fontWeight = FontWeight.Bold)
                Text("Das Profil speichert nur deine Auswahl. WLAN-/Bluetooth-Verbindung und echte Druckaufträge sind noch nicht aktiv.")
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Lokale Verschlüsselung", color = Forest, fontWeight = FontWeight.Bold)
                Text("Paketdaten und Einstellungen liegen AES-GCM-verschlüsselt im privaten App-Speicher. Der Schlüssel wird vom Android Keystore verwaltet. Beschädigte Daten werden nicht als leerer Bestand überschrieben.")
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Datensicherung", fontWeight = FontWeight.Bold)
                Text("Backups werden mit AES-256-GCM und einer eigenen Passphrase verschlüsselt. Ohne diese Passphrase ist eine Wiederherstellung nicht möglich. Die Passphrase niemals zusammen mit der Sicherungsdatei speichern.")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = {
                        exportPassphrase = ""
                        exportPassphraseConfirm = ""
                        showExportPassphraseDialog = true
                    }) { Text("Verschlüsselt exportieren") }
                    TextButton(onClick = { importLauncher.launch(arrayOf("*/*")) }) { Text("Importieren") }
                }
                if (backupMessage.isNotBlank()) {
                    Text(backupMessage, style = MaterialTheme.typography.bodySmall, color = Steel)
                }
            }
        }
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Testmodus: dauerhaft aktiv", color = Forest, fontWeight = FontWeight.Bold)
                Text("Kein Schalter zum Deaktivieren. Keine Buchung, keine echte Partnerübergabe und kein echter Druck.")
            }
        }
        Button(
            onClick = {
                onSave(
                    ShopSettings(
                        shopName = shopName,
                        operatorRole = settings.operatorRole,
                        deviceName = deviceName,
                        defaultCarrier = defaultCarrier,
                        printerMode = printerMode,
                        printerName = printerName,
                        testMode = true
                    )
                )
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Einstellungen speichern")
        }
        Text(
            "Die Mitarbeiteransicht blendet die Shop-Einstellungen aus. Die Rollenwahl oben ist nur eine lokale Testansicht, keine Anmeldung und keine Zugriffskontrolle.",
            color = Steel,
            style = MaterialTheme.typography.bodySmall
        )
    }

    if (showExportPassphraseDialog) {
        AlertDialog(
            onDismissRequest = {
                showExportPassphraseDialog = false
                exportPassphrase = ""
                exportPassphraseConfirm = ""
            },
            title = { Text("Sicherung verschlüsseln") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lege eine eigene Passphrase mit mindestens 12 Zeichen fest. Ohne sie kann die Sicherung später nicht geöffnet werden.")
                    OutlinedTextField(
                        value = exportPassphrase,
                        onValueChange = { exportPassphrase = it.take(BackupEncryption.MAX_PASSPHRASE_LENGTH) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = exportPassphraseConfirm,
                        onValueChange = { exportPassphraseConfirm = it.take(BackupEncryption.MAX_PASSPHRASE_LENGTH) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Passphrase wiederholen") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = exportPassphrase.length >= BackupEncryption.MIN_PASSPHRASE_LENGTH &&
                        exportPassphrase == exportPassphraseConfirm,
                    onClick = {
                        pendingExportPassphrase = exportPassphrase
                        exportPassphrase = ""
                        exportPassphraseConfirm = ""
                        showExportPassphraseDialog = false
                        exportLauncher.launch("TRAKUNA-Sicherung.trakuna")
                    }
                ) { Text("Sicherung erstellen") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showExportPassphraseDialog = false
                    exportPassphrase = ""
                    exportPassphraseConfirm = ""
                }) { Text("Abbrechen") }
            }
        )
    }

    if (showImportPassphraseDialog && pendingBackup != null) {
        AlertDialog(
            onDismissRequest = {
                showImportPassphraseDialog = false
                pendingBackup = null
                importPassphrase = ""
            },
            title = { Text("Sicherung entsperren") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Gib die Passphrase ein, die beim Export verwendet wurde.")
                    OutlinedTextField(
                        value = importPassphrase,
                        onValueChange = { importPassphrase = it.take(BackupEncryption.MAX_PASSPHRASE_LENGTH) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Passphrase") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true
                    )
                    if (backupMessage.isNotBlank()) {
                        Text(backupMessage, style = MaterialTheme.typography.bodySmall, color = Copper)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = importPassphrase.length >= BackupEncryption.MIN_PASSPHRASE_LENGTH,
                    onClick = {
                        val validation = store.validateBackup(
                            pendingBackup.orEmpty(),
                            importPassphrase.toCharArray()
                        )
                        when (validation) {
                            is BackupValidation.Valid -> {
                                pendingBackupPassword = importPassphrase
                                importPassphrase = ""
                                pendingBackupCount = validation.recordCount
                                showImportPassphraseDialog = false
                                backupMessage = ""
                            }
                            is BackupValidation.Invalid -> {
                                importPassphrase = ""
                                backupMessage = "Sicherung konnte nicht geöffnet werden: ${validation.reason}"
                            }
                        }
                    }
                ) { Text("Prüfen") }
            },
            dismissButton = {
                TextButton(onClick = {
                    showImportPassphraseDialog = false
                    pendingBackup = null
                    importPassphrase = ""
                }) { Text("Abbrechen") }
            }
        )
    }

    if (pendingBackup != null && pendingBackupCount != null) {
        AlertDialog(
            onDismissRequest = {
                pendingBackup = null
                pendingBackupCount = null
                pendingBackupPassword = ""
            },
            title = { Text("Sicherung wiederherstellen?") },
            text = {
                Text("Die verschlüsselte, geprüfte Sicherung enthält ${pendingBackupCount} Pakete. Sie ersetzt den gesamten aktuellen lokalen Paketbestand und die Shop-Einstellungen.")
            },
            confirmButton = {
                Button(onClick = {
                    val restored = store.restoreBackup(
                        pendingBackup.orEmpty(),
                        pendingBackupPassword.toCharArray()
                    )
                    backupMessage = if (restored) {
                        "Verschlüsselte Sicherung erfolgreich wiederhergestellt."
                    } else {
                        store.storageError() ?: "Wiederherstellung fehlgeschlagen."
                    }
                    pendingBackup = null
                    pendingBackupCount = null
                    pendingBackupPassword = ""
                    if (restored) onVaultChanged()
                }) {
                    Text("Ersetzen und wiederherstellen")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    pendingBackup = null
                    pendingBackupCount = null
                    pendingBackupPassword = ""
                }) {
                    Text("Abbrechen")
                }
            }
        )
    }
}

@Composable
private fun <T> ChoiceDropdown(
    label: String,
    selected: T,
    values: List<T>,
    display: (T) -> String,
    onSelected: (T) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) {
                Text(display(selected))
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                values.forEach { value ->
                    DropdownMenuItem(
                        text = { Text(display(value)) },
                        onClick = {
                            onSelected(value)
                            expanded = false
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun CarrierChoice(
    label: String,
    selected: Carrier,
    values: List<Carrier>,
    onSelected: (Carrier) -> Unit
) {
    ChoiceDropdown(label, selected, values, { it.label }, onSelected)
}

private fun describeParcelEvent(event: ParcelEvent): String =
    when (event.type) {
        ParcelEventType.CREATED -> "Vorgang angelegt"
        ParcelEventType.STATUS_CHANGED -> when (event.toStatus) {
            ParcelStatus.COMPLETED -> "Lokal abgeschlossen"
            ParcelStatus.CANCELLED -> "Abgebrochen"
            ParcelStatus.OPEN -> "Wieder geöffnet"
            null -> "Status geändert"
        }
        ParcelEventType.CUSTOMER_PICKUP_CONFIRMED -> "Kundenabholung dokumentiert"
        ParcelEventType.COURIER_HANDOVER_CONFIRMED -> "Zustellerübergabe dokumentiert"
        ParcelEventType.ARCHIVED -> "Ins Archiv verschoben"
        ParcelEventType.RESTORED -> "Aus Archiv wiederhergestellt"
    }

private fun formatTimestamp(value: Long): String =
    SimpleDateFormat("dd.MM.yyyy HH:mm", Locale.GERMANY).format(Date(value))
