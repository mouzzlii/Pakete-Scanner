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
            .putString("role", "ADMINISTRATOR")
            .putBoolean("test_mode", true)
            .putString("printer_name", settings.printerName.trim())
            .commit()
}

@Composable
fun ShopSettingsDialog(onDismiss: () -> Unit) {
    val context = LocalContext.current
    var shopName by remember { mutableStateOf("") }
    var printerName by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        LocalShopSettingsStore.load(context).let {
            shopName = it.shopName
            printerName = it.printerName
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("SHOP-EINSTELLUNGEN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(shopName, { shopName = it }, label = { Text("Paketshop-Name") }, singleLine = true)
                Text("BENUTZERROLLE: wird künftig zentral vom Shop-Administrator zugewiesen.")
                OutlinedTextField(printerName, { printerName = it }, label = { Text("Bevorzugter Drucker (Name / Notiz)") }, singleLine = true)
                Text("TESTMODUS IST FEST AKTIVIERT. Echte Partneraktionen und Druckaufträge bleiben gesperrt, bis die Integrationen geprüft und freigegeben sind.", style = MaterialTheme.typography.bodySmall)
                Text("Die Druckerangabe speichert nur deine Auswahl/Notiz. Eine Geräteverbindung ist noch nicht eingerichtet.", style = MaterialTheme.typography.bodySmall)
                if (message.isNotBlank()) Text(message, style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                if (shopName.isBlank()) {
                    message = "Bitte einen Paketshop-Namen eingeben."
                } else if (LocalShopSettingsStore.save(context, LocalShopSettings(shopName, "ADMINISTRATOR", true, printerName))) {
                    onDismiss()
                } else message = "Einstellungen konnten nicht gespeichert werden."
            }) { Text("SPEICHERN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("ABBRECHEN") } }
    )
}

@Composable
object CustomerPickupLedger {
    private const val FILE = "trakuna_customer_pickups"
    fun isPickedUp(context: Context, code: String): Boolean =
        context.getSharedPreferences(FILE, Context.MODE_PRIVATE).getStringSet("codes", emptySet()).orEmpty().contains(code)
    fun markPickedUp(context: Context, code: String): Boolean {
        val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)
        val updated = prefs.getStringSet("codes", emptySet()).orEmpty().toMutableSet().apply { add(code) }
        return prefs.edit().putStringSet("codes", updated).commit()
    }
}

@Composable
fun CustomerTasksDialog(
    parcels: List<ParcelEntry>,
    onAcceptParcel: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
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
                            CustomerPickupLedger.isPickedUp(context, found.code) -> "Dieses Paket wurde auf diesem Gerät bereits als ausgegeben protokolliert."
                            else -> "Gefunden: ${found.carrier} · ${found.code}. Vor der Ausgabe Ausweis und Abholberechtigung prüfen."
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
                        when {
                            matchingParcel == null -> message = "Paket nicht gefunden. Bitte Sendungsnummer prüfen."
                            CustomerPickupLedger.isPickedUp(context, matchingParcel.code) -> message = "Dieses Paket ist bereits als ausgegeben protokolliert."
                            !CustomerPickupLedger.markPickedUp(context, matchingParcel.code) -> message = "Ausgabe konnte nicht sicher gespeichert werden."
                            else -> message = "Ausgabe protokolliert. Voraussetzung: Identität und Abholberechtigung wurden vor Ort geprüft."
                        }
                    }
                    else -> {
                        onAcceptParcel(normalized, carrier)
                        message = if (selectedTask == "Kundenretoure / Versand vorbereiten")
                            "Sendung zur Vorbereitung in die lokale Paketliste übernommen. Frankierung und Buchung erfolgen ausschließlich im offiziellen Partnerportal."
                        else "Paketannahme wurde an die lokale Paketliste übergeben."
                    }
                }
            }) { Text("AUFGABE STARTEN") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("SCHLIESSEN") } }
    )
}
