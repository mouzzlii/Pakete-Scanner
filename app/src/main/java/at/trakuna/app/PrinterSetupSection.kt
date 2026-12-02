package at.trakuna.app

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
internal fun PrinterSetupSection() {
    Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF202C34))) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("DRUCKER · TEST ONLY", color = Color(0xFFD7B56D), fontWeight = FontWeight.Bold)
            Text(
                "In diesem Testbuild sind Druckersuche, IPP/IPPS-Abfragen, Bluetooth-Verbindungen und echte Druckaufträge deaktiviert.",
                color = Color(0xFFE8EDF0),
                fontSize = 12.sp
            )
            Text(
                "Etiketten können lokal importiert und geprüft werden. Die Drucksimulation zeigt PASS, FAIL oder UNKNOWN, ohne einen Drucker anzusprechen.",
                color = Color(0xFFE8EDF0),
                fontSize = 12.sp
            )
            Text(
                "Für die spätere Produktivversion bleibt die modellunabhängige Unterstützung über WLAN und Bluetooth ein offener Abnahmepunkt.",
                color = Color(0xFFD7B56D),
                fontSize = 11.sp
            )
        }
    }
}
