package at.trakuna.app

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private const val SETTINGS_FILE = "trakuna_shop_settings"

data class LocalShopSettings(
    val shopName: String,
    val role: String,
    val testMode: Boolean,
    val printerName: String
)

object LocalShopSettingsStore {
    fun load(context: Context): LocalShopSettings {
        val prefs = context.getSharedPreferences(SETTINGS_FILE, Context.MODE_PRIVATE)
        return LocalShopSettings(
            shopName = prefs.getString("shop_name", "Mein Paketshop") ?: "Mein Paketshop",
            role = prefs.getString("role", "ADMINISTRATOR") ?: "ADMINISTRATOR",
            testMode = prefs.getBoolean("test_mode", true),
            printerName = prefs.getString("printer_name", "") ?: ""
        )
    }

    fun save(context: Context, settings: LocalShopSettings): Boolean =
        context.getSharedPreferences(SETTINGS_FILE, Context.MODE_PRIVATE).edit()
            .putString("shop_name", settings.shopName.trim())
            .putString("role", settings.role)
            .putBoolean("test_mode", settings.testMode)
            .putString("printer_name", settings.printerName.trim())
            .commit()
}

@Composable
fun ShopSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var shopName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf("ADMINISTRATOR") }
    var testMode by remember { mutableStateOf(true) }
    var printerName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        LocalShopSettingsStore.load(context).let {
            shopName = it.shopName
            role = it.role
            testMode = it.testMode
            printerName = it.printerName
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SHOP-EINSTELLUNGEN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(shopName, { shopName = it }, label = { Text("Paketshop-Name") }, singleLine = true)
                Text("BENUTZERROLLE")
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = role == "ADMINISTRATOR", onClick = { role = "ADMINISTRATOR" }, label = { Text("Administrator") })
                    FilterChip(selected = role == "EMPLOYEE", onClick = { role = "EMPLOYEE" }, label = { Text("Mitarbeiter") })
                }
                OutlinedTextField(printerName, { printerName = it }, label = { Text("Bevorzugter Shopdrucker (Name)") }, singleLine = true)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Testmodus")
                        Text("Keine echten Partner- oder Druckaktionen", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = testMode, onCheckedChange = { testMode = it })
                }
                if (role != "ADMINISTRATOR") {
                    Text("Mitarbeiter dürfen keine Shop-, Partner- oder Benutzerverwaltung ändern.", style = MaterialTheme.typography.bodySmall)
                }
                if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (shopName.isBlank()) {
                    message = "Bitte einen Paketshop-Namen eingeben."
                } else if (LocalShopSettingsStore.save(context, LocalShopSettings(shopName, role, testMode, printerName))) {
                    onDismiss()
                } else message = "Einstellungen konnten nicht gespeichert werden."
            }) { Text("SPEICHERN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ABBRECHEN") } }
    )
}

@Composable
fun CustomerTasksDialog(
    parcels: List<ParcelEntry>,
    onAcceptParcel: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTask by remember { mutableStateOf("Paketannahme vom Zusteller") }
    var trackingCode by remember { mutableStateOf("") }
    var carrier by remember { mutableStateOf(providers.first()) }
    var carrierMenu by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val matchingParcel = parcels.firstOrNull { it.code.equals(trackingCode.trim(), ignoreCase = true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("KUNDEN- & PAKETAUFGABEN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Text("AUFGABE AUSWÄHLEN")
                listOf(
                    "Paketannahme vom Zusteller",
                    "Kundenpaket zur Abholung einlagern",
                    "Paket an Kunden ausgeben",
                    "Kundenretoure / Versand vorbereiten"
                ).forEach { task ->
                    FilterChip(
                        selected = selectedTask == task,
                        onClick = { selectedTask = task; message = "" },
                        label = { Text(task) }
                    )
                }
                OutlinedTextField(
                    value = trackingCode,
                    onValueChange = { trackingCode = it; message = "" },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Sendungsnummer scannen / eingeben") },
                    singleLine = true
                )
                if (selectedTask != "Paket an Kunden ausgeben") {
                    ExposedDropdownMenuBox(expanded = carrierMenu, onExpandedChange = { carrierMenu = !carrierMenu }) {
                        OutlinedTextField(
                            value = carrier,
                            onValueChange = {},
                            readOnly = true,
                            modifier = Modifier.menuAnchor().fillMaxWidth(),
                            label = { Text("Paketdienst") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(carrierMenu) }
                        )
                        ExposedDropdownMenu(expanded = carrierMenu, onDismissRequest = { carrierMenu = false }) {
                            providers.forEach { option ->
                                DropdownMenuItem(text = { Text(option) }, onClick = { carrier = option; carrierMenu = false })
                            }
                        }
                    }
                }
                if (selectedTask == "Paket an Kunden ausgeben") {
                    val found = matchingParcel
                    Text(
                        when {
                            trackingCode.isBlank() -> "Sendungsnummer eingeben, um das eingelagerte Paket zu suchen."
                            found == null -> "Kein passendes Paket in der lokalen Paketliste gefunden."
                            else -> "Gefunden: ${found.carrier} · ${found.code}. Kundenidentität und Abholberechtigung müssen vor der Ausgabe geprüft werden."
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(
                    "Hinweis: Dieser Ablauf erfasst die Shop-Aufgabe lokal. Carrier-Portale, Identitätsprüfung und echte Übergaben werden dadurch nicht automatisch ausgeführt.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val normalized = trackingCode.trim()
                when {
                    normalized.isBlank() -> message = "Bitte eine Sendungsnummer eingeben."
                    selectedTask == "Paket an Kunden ausgeben" -> {
                        if (matchingParcel == null) message = "Paket nicht gefunden. Bitte Sendungsnummer prüfen."
                        else message = "Paket gefunden. Vor der Ausgabe Ausweis und Abholberechtigung kontrollieren. Die Ausgabe ist noch nicht als erledigt verbucht."
                    }
                    selectedTask == "Kundenretoure / Versand vorbereiten" ->
                        message = "Sendung erfasst. Bitte im offiziellen Geschäftskundenportal die Retoure bzw. Frankierung durchführen; TRAKUNA bucht nichts automatisch."
                    else -> {
                        onAcceptParcel(normalized, carrier)
                        message = "Paketannahme wurde an die lokale Paketliste übergeben."
                    }
                }
            }) { Text("AUFGABE STARTEN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("SCHLIESSEN") } }
    )
}
