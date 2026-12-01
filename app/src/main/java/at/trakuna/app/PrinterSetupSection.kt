package at.trakuna.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PrinterSetupSection(
    host: String,
    port: String,
    resourcePath: String,
    secure: Boolean,
    status: String,
    discoveredPrinters: List<DiscoveredPrinter>,
    pdfSupported: Boolean,
    standardMedia: String?,
    acceptingJobs: Boolean?,
    onSearch: () -> Unit,
    onStopSearch: () -> Unit,
    onSelect: (DiscoveredPrinter) -> Unit,
    onHostChange: (String) -> Unit,
    onPortChange: (String) -> Unit,
    onPathChange: (String) -> Unit,
    onToggleSecure: () -> Unit,
    onProbe: () -> Unit,
    onPrint: () -> Unit,
    onBluetoothSettings: () -> Unit
) {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202C34))) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("DRUCKER EINRICHTEN", color = Color(0xFFD7B56D), fontWeight = FontWeight.Bold)
            Text(
                "Ein Netzwerkdrucker wird direkt in TRAKUNA gesucht. Ein Druckauftrag ist erst möglich, wenn der Drucker PDF ausdrücklich unterstützt und Aufträge annimmt.",
                color = Color(0xFFE8EDF0),
                fontSize = 12.sp
            )
            Button(onClick = onSearch, modifier = Modifier.fillMaxWidth()) {
                Text("WLAN-/LAN-DRUCKER SUCHEN")
            }
            OutlinedButton(onClick = onStopSearch, modifier = Modifier.fillMaxWidth()) {
                Text("SUCHE BEENDEN")
            }
            discoveredPrinters.forEach { found ->
                OutlinedButton(
                    onClick = { onSelect(found) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val identity = listOfNotNull(found.metadata.manufacturer, found.metadata.model)
                        .joinToString(" ").takeIf { it.isNotBlank() }
                    Text(
                        listOfNotNull(
                            found.name,
                            identity,
                            "${found.host}:${found.port}",
                            found.metadata.protocolLabel
                        ).joinToString(" · ")
                    )
                }
            }
            OutlinedTextField(
                value = host,
                onValueChange = onHostChange,
                label = { Text("Drucker-IP / Hostname") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = port,
                onValueChange = onPortChange,
                label = { Text("IPP-Port (meist 631)") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedTextField(
                value = resourcePath,
                onValueChange = onPathChange,
                label = { Text("IPP-Pfad") },
                placeholder = { Text("/ipp/print") },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true
            )
            OutlinedButton(onClick = onToggleSecure, modifier = Modifier.fillMaxWidth()) {
                Text(if (secure) "IPPS / TLS aktiv – zu IPP wechseln" else "IPP aktiv – zu IPPS / TLS wechseln")
            }
            OutlinedButton(
                onClick = onProbe,
                enabled = host.isNotBlank(),
                modifier = Modifier.fillMaxWidth()
            ) { Text("DRUCKER PRÜFEN") }
            Text(status, color = Color(0xFFE8EDF0), fontSize = 12.sp)
            if (pdfSupported && standardMedia != null && acceptingJobs == true) {
                Text("Etikettenformat bestätigt: 100 × 150 mm (${standardMedia})", color = Color(0xFFE8EDF0), fontSize = 11.sp)
                Button(onClick = onPrint, modifier = Modifier.fillMaxWidth()) {
                    Text("ZUM DRUCKEN")
                }
            } else {
                Text(
                    "Direktdruck gesperrt: PDF, 100 × 150 mm und Annahmebereitschaft müssen bestätigt sein.",
                    color = Color(0xFFD7B56D),
                    fontSize = 11.sp
                )
            }
            Spacer(Modifier.height(2.dp))
            Text("BLUETOOTH", color = Color(0xFFD7B56D), fontWeight = FontWeight.SemiBold)
            Text(
                "Bluetooth-SPP kann in TRAKUNA geprüft werden. Der eigentliche Druck hängt von der Druckersprache (z. B. ZPL oder CPCL) ab; ohne bestätigtes Modell wird kein inkompatibler Druckauftrag gesendet.",
                color = Color(0xFFE8EDF0),
                fontSize = 11.sp
            )
            OutlinedButton(onClick = onBluetoothSettings, modifier = Modifier.fillMaxWidth()) {
                Text("BLUETOOTH-KOPPLUNG ÖFFNEN")
            }
        }
    }
}
