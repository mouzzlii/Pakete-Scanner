package at.trakuna.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

private val Forest = Color(0xFF0B3D24)
private val Gold = Color(0xFFD6A53A)
private val ElectricBlue = Color(0xFF397EAE)
private val Copper = Color(0xFFAD704B)
private val Night = Color(0xFF050B07)
private val Panel = Color(0xFF0D1C12)
private val TextMain = Color(0xFFF2F3EC)
private val TextMuted = Color(0xFFB4C0B5)
private val providers = listOf("Österreichische Post", "Hermes", "DPD", "GLS", "UPS")

data class ParcelEntry(val id: String, val code: String, val carrier: String)

object ParcelCodeNormalizer {
    fun normalize(raw: String): String = raw.trim().uppercase()
        .filterNot { it.isWhitespace() || it == '-' }
        .removePrefix("(00)")
        .removePrefix("]C1")
}

object ParcelBatchRules {
    fun alreadyCollected(entries: List<ParcelEntry>, normalizedCode: String): Boolean =
        entries.any { it.code.equals(normalizedCode, ignoreCase = true) }

    fun groupByPartner(entries: List<ParcelEntry>): Map<String, List<ParcelEntry>> =
        entries.groupBy { it.carrier }
}

@OptIn(ExperimentalMaterial3Api::class)
class MainActivity : ComponentActivity() {
    private var incomingLabel by mutableStateOf<File?>(null)
    private var incomingLabelName by mutableStateOf("")
    private var printMessage by mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        receivePartnerPrintJob(intent)
        setContent { BatchScanScreen() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receivePartnerPrintJob(intent)
    }

    private fun receivePartnerPrintJob(intent: Intent?) {
        if (intent == null) return
        val uri = when (intent.action) {
            Intent.ACTION_SEND -> {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM) ?: intent.clipData?.getItemAt(0)?.uri
            }
            Intent.ACTION_VIEW -> intent.data
            else -> null
        } ?: return
        try {
            val mime = intent.type ?: contentResolver.getType(uri).orEmpty()
            val isPdf = mime.equals("application/pdf", true)
            val source = File(cacheDir, "partner-label-${System.currentTimeMillis()}" + if (isPdf) ".pdf" else ".img")
            contentResolver.openInputStream(uri)?.use { input -> FileOutputStream(source).use { output -> input.copyTo(output) } }
                ?: throw IllegalStateException("Datei nicht lesbar")
            if (source.length() == 0L) throw IllegalStateException("Leere Datei")
            incomingLabel = if (isPdf) source else imageToPdf(source)
            incomingLabelName = source.name
            printMessage = "Partneretikett übernommen."
        } catch (_: Exception) {
            printMessage = "Etikett konnte nicht übernommen werden. PDF/Bild bitte über Teilen an TRAKUNA senden."
        }
    }

    private fun imageToPdf(image: File): File {
        val bitmap = BitmapFactory.decodeFile(image.absolutePath) ?: error("Bild nicht lesbar")
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(bitmap.width, bitmap.height, 1).create())
        page.canvas.drawBitmap(bitmap, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG))
        doc.finishPage(page)
        val output = File(cacheDir, "partner-label-${System.currentTimeMillis()}.pdf")
        FileOutputStream(output).use { doc.writeTo(it) }
        doc.close()
        bitmap.recycle()
        return output
    }

    private fun printLabel() {
        val file = incomingLabel ?: return
        val manager = getSystemService(Context.PRINT_SERVICE) as PrintManager
        manager.print("TRAKUNA – Partneretikett", object : PrintDocumentAdapter() {
            override fun onLayout(oldAttributes: PrintAttributes?, newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal, callback: LayoutResultCallback, extras: Bundle?) {
                if (cancellationSignal.isCanceled) { callback.onLayoutCancelled(); return }
                val info = PrintDocumentInfo.Builder("Paketetikett.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN).build()
                callback.onLayoutFinished(info, true)
            }
            override fun onWrite(pages: Array<out PageRange>, destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal, callback: WriteResultCallback) {
                try {
                    FileInputStream(file).use { input ->
                        FileOutputStream(destination.fileDescriptor).use { output -> input.copyTo(output) }
                    }
                    if (cancellationSignal.isCanceled) callback.onWriteCancelled()
                    else callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (e: Exception) { callback.onWriteFailed(e.message) }
            }
        }, PrintAttributes.Builder().build())
    }

    private fun cacheFile() = File(cacheDir, "trakuna-parcels-v2.txt")

    private fun loadBatch(): List<ParcelEntry> = try {
        cacheFile().readLines().mapNotNull { line ->
            val p = line.split('\t')
            if (p.size == 3 && p[1].isNotBlank() && p[2] in providers)
                ParcelEntry(p[0], p[1], p[2]) else null
        }
    } catch (_: Exception) { emptyList() }

    private fun saveBatch(entries: List<ParcelEntry>) {
        cacheFile().writeText(entries.joinToString("\n") { "${it.id}\t${it.code}\t${it.carrier}" })
    }

    @Composable
    private fun BatchScanScreen() {
        var batch by remember { mutableStateOf(loadBatch()) }
        var code by remember { mutableStateOf("") }
        var carrier by remember { mutableStateOf("") }
        var menu by remember { mutableStateOf(false) }
        var confirmed by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf("") }
        val grouped = ParcelBatchRules.groupByPartner(batch)

        fun addParcel(raw: String) {
            val normalized = ParcelCodeNormalizer.normalize(raw)
            if (normalized.isBlank()) { status = "Kein gültiger Barcode-Inhalt."; return }
            if (carrier !in providers) { status = "Bitte zuerst den richtigen Paketpartner auswählen."; return }
            if (ParcelBatchRules.alreadyCollected(batch, normalized)) { status = "Dieses Paket ist bereits in der Sammelliste."; return }
            batch = batch + ParcelEntry(UUID.randomUUID().toString(), normalized, carrier)
            saveBatch(batch)
            code = ""
            confirmed = false
            status = "Paket zur Sammelliste hinzugefügt."
        }

        fun partnerUrl(provider: String): String = when (provider) {
            "Österreichische Post" -> "https://plc.post.at/"
            "Hermes" -> "https://www.myhermes.at/geschaeftskunden/uebersicht/"
            "DPD" -> "https://business.dpd.at/"
            "GLS" -> "https://gls-group.com/AT/de/password-reset"
            "UPS" -> "https://www.campusship.ups.com/"
            else -> error("Unbekannter Paketpartner")
        }

        MaterialTheme(colorScheme = darkColorScheme(
            primary = Gold, onPrimary = Night, secondary = Forest, onSecondary = TextMain,
            tertiary = ElectricBlue, background = Night, onBackground = TextMain,
            surface = Panel, onSurface = TextMain, surfaceVariant = Color(0xFF17291C),
            onSurfaceVariant = TextMuted, outline = Color(0xFF35523B)
        )) {
            Surface(Modifier.fillMaxSize(), color = Night) {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("TRAKUNA", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Gold)
                    Text("PAKETE SAMMELN", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Gold)
                    Text("Mehrere Pakete scannen. Gemeinsam prüfen. Mit deiner Bestätigung übergeben.",
                        style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = {
                        try {
                            GmsBarcodeScanning.getClient(this@MainActivity).startScan()
                                .addOnSuccessListener { result ->
                                    val scanned = result.rawValue.orEmpty()
                                    if (scanned.isNotBlank()) addParcel(scanned) else status = "Kein Barcode gelesen."
                                }
                                .addOnFailureListener { status = "Scanner nicht verfügbar. Nummer manuell eingeben." }
                        } catch (_: Exception) { status = "Scanner nicht verfügbar. Nummer manuell eingeben." }
                    }, enabled = carrier in providers, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                        Text("NÄCHSTES PAKET SCANNEN")
                    }
                    OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(),
                        label = { Text("Paketnummer manuell eingeben") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
                    ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = !menu }) {
                        OutlinedTextField(carrier.ifBlank { "Paketpartner auswählen" }, {}, Modifier.menuAnchor().fillMaxWidth(),
                            readOnly = true, label = { Text("Zugehöriger Paketpartner") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) })
                        ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            providers.forEach { p -> DropdownMenuItem(text = { Text(p) },
                                onClick = { carrier = p; menu = false }) }
                        }
                    }
                    OutlinedButton(onClick = { addParcel(code) }, enabled = code.isNotBlank() && carrier in providers,
                        modifier = Modifier.fillMaxWidth()) { Text("MANUELL ZUR LISTE HINZUFÜGEN") }
                    HorizontalDivider(color = Gold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SAMMELLISTE", fontWeight = FontWeight.Bold, color = Gold)
                        Spacer(Modifier.weight(1f))
                        Text("${batch.size} Pakete", color = ElectricBlue, fontWeight = FontWeight.SemiBold)
                    }
                    if (batch.isEmpty()) {
                        Text("Noch keine Pakete gescannt.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        LazyColumn(Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(batch, key = { it.id }) { item ->
                                Card(shape = RoundedCornerShape(10.dp)) {
                                    Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                        var itemMenu by remember(item.id) { mutableStateOf(false) }
                                        Column(Modifier.weight(1f)) {
                                            Text(item.code, fontWeight = FontWeight.SemiBold)
                                            Text(item.carrier, style = MaterialTheme.typography.bodySmall, color = Gold)
                                        }
                                        Box {
                                            TextButton(onClick = { itemMenu = true }) { Text("Partner ändern") }
                                            DropdownMenu(expanded = itemMenu, onDismissRequest = { itemMenu = false }) {
                                                providers.forEach { option ->
                                                    DropdownMenuItem(text = { Text(option) }, onClick = {
                                                        batch = batch.map { if (it.id == item.id) it.copy(carrier = option) else it }
                                                        saveBatch(batch); confirmed = false; itemMenu = false
                                                    })
                                                }
                                            }
                                        }
                                        TextButton(onClick = {
                                            batch = batch.filterNot { it.id == item.id }; saveBatch(batch); confirmed = false
                                        }) { Text("Entfernen") }
                                    }
                                }
                            }
                        }
                        if (!confirmed) {
                            Button(onClick = { confirmed = true; status = "Sammelliste bestätigt. Übergabe an Partner jetzt je Partnergruppe starten." },
                                modifier = Modifier.fillMaxWidth(), colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                                Text("LISTE PRÜFEN & ÜBERGABE BESTÄTIGEN")
                            }
                        } else {
                            Text("BESTÄTIGT – PARTNERÜBERGABE", fontWeight = FontWeight.Bold, color = Forest)
                            Text("Öffne jede Partnergruppe. Die zugehörigen Paketnummern werden gemeinsam kopiert.",
                                style = MaterialTheme.typography.bodySmall)
                            grouped.forEach { (partner, parcels) ->
                                OutlinedButton(onClick = {
                                    val numbers = parcels.joinToString("\n") { it.code }
                                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("TRAKUNA – $partner", numbers))
                                    status = "${parcels.size} Nummer(n) für $partner kopiert. Partnerportal wird geöffnet."
                                    try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(partnerUrl(partner)))) }
                                    catch (_: Exception) { status = "Portal nicht geöffnet; Nummern bleiben kopiert." }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text("${partner} · ${parcels.size} Paket(e) übergeben")
                                }
                            }
                            OutlinedButton(onClick = {
                                batch = emptyList(); saveBatch(batch); confirmed = false
                                status = "Sammelliste geleert."
                            }, modifier = Modifier.fillMaxWidth()) { Text("ABGESCHLOSSENE LISTE LEEREN") }
                        }
                    }
                    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
                    HorizontalDivider(color = Gold)
                    Text("PARTNERETIKETT DRUCKEN", fontWeight = FontWeight.SemiBold, color = Gold)
                    if (incomingLabel != null) {
                        Text("Übernommen: $incomingLabelName", style = MaterialTheme.typography.bodySmall)
                        Button(onClick = { printLabel() }, modifier = Modifier.fillMaxWidth()) {
                            Text("DRUCKER AUSWÄHLEN & DRUCKEN")
                        }
                    } else Text("PDF/Bild aus dem Partnerprogramm über Teilen an TRAKUNA senden.",
                        style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        try { startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) }
                        catch (_: Exception) { printMessage = "Druckdienste in Android-Einstellungen verwalten." }
                    }, modifier = Modifier.fillMaxWidth()) { Text("DRUCKDIENSTE EINRICHTEN") }
                    if (printMessage.isNotBlank()) Text(printMessage, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
