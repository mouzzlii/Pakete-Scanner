package at.trakuna.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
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
import android.util.AtomicFile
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
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions
import com.google.mlkit.vision.codescanner.GmsBarcodeScanning
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID

private val Forest = Color(0xFF0B3D24)
private val Gold = Color(0xFFD6A53A)
private val ElectricBlue = Color(0xFF397EAE)
private val Copper = Color(0xFFAD704B)
private val Night = Color(0xFF050B07)
private val Panel = Color(0xFF0D1C12)
private val TextMain = Color(0xFFF2F3EC)
private val TextMuted = Color(0xFFB4C0B5)
private val providers = listOf("Österreichische Post", "Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx")
private const val MAX_PARTNER_LABEL_BYTES = 20 * 1024 * 1024
private const val MAX_PARTNER_IMAGE_PIXELS = 8_000_000L

data class ParcelEntry(val id: String, val code: String, val carrier: String)

object ParcelCodeNormalizer {
    fun normalize(raw: String): String {
        if (
            raw.toByteArray(Charsets.UTF_8).size > CarrierCodeMatcher.MAX_RAW_PAYLOAD_BYTES ||
            raw.any { it.isISOControl() }
        ) return ""
        var value = raw.trim().uppercase(Locale.ROOT)
        // AIM/ISO symbology identifiers may be prepended by some scanners.
        // Remove only recognized three-character identifiers, not arbitrary
        // text beginning with a bracket.
        value = value.replace(
            Regex("""(?i)^\](?:Q[0-6]|D[0-6]|Z[0-9A-C]|L[0-5]|C[0-4]|G0|F[024]|I[013]|A[013457]|E[034])"""),
            ""
        )
        if (value.startsWith("(00)")) value = value.removePrefix("(00)")
        return value.filterNot { it.isWhitespace() || it == '-' }
    }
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

        var source: File? = null
        try {
            val mime = (intent.type ?: contentResolver.getType(uri).orEmpty()).substringBefore(';').trim().lowercase(Locale.ROOT)
            val isPdf = mime == "application/pdf"
            val isImage = mime.startsWith("image/")
            require(isPdf || isImage) { "Nur PDF- oder Bildetiketten werden angenommen." }

            val sourceFile = File(cacheDir, "partner-label-${System.currentTimeMillis()}" + if (isPdf) ".pdf" else ".img")
            source = sourceFile
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(sourceFile).use { output ->
                    val buffer = ByteArray(8192)
                    var total = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        total += count
                        require(total <= MAX_PARTNER_LABEL_BYTES) { "Etikett ist größer als 20 MB." }
                        output.write(buffer, 0, count)
                    }
                    output.fd.sync()
                }
            } ?: throw IllegalStateException("Datei nicht lesbar")
            require(sourceFile.length() > 0L) { "Leere Datei" }

            val prepared = if (isPdf) {
                val signature = ByteArray(5)
                val count = FileInputStream(sourceFile).use { it.read(signature) }
                require(count == 5 && signature.contentEquals("%PDF-".toByteArray(Charsets.US_ASCII))) {
                    "PDF-Signatur ungültig."
                }
                sourceFile
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFile(sourceFile.absolutePath, bounds)
                val pixels = bounds.outWidth.toLong() * bounds.outHeight.toLong()
                require(bounds.outWidth > 0 && bounds.outHeight > 0 && pixels in 1..MAX_PARTNER_IMAGE_PIXELS) {
                    "Bildgröße nicht unterstützt (max. 8 Megapixel)."
                }
                imageToPdf(sourceFile).also { sourceFile.delete() }
            }

            val previous = incomingLabel
            incomingLabel = prepared
            if (previous != null && previous != prepared) previous.delete()
            incomingLabelName = if (isPdf) "Partneretikett (PDF)" else "Partneretikett (Bild → PDF)"
            printMessage = "Partneretikett übernommen. Vor dem Drucken Vorschau und Etikettengröße prüfen."
        } catch (_: Exception) {
            source?.delete()
            printMessage = "Etikett abgewiesen. Nur gültige PDF-/Bilddateien bis 20 MB und Bilder bis 8 MP werden angenommen."
        }
    }

    /** Converts an image to a 4×6 inch PDF page without cropping or changing its aspect ratio. */
    private fun imageToPdf(image: File): File {
        val bitmap = BitmapFactory.decodeFile(image.absolutePath) ?: error("Bild nicht lesbar")
        val document = PdfDocument()
        val output = File(cacheDir, "partner-label-${System.currentTimeMillis()}.pdf")
        try {
            val pageWidth = 288
            val pageHeight = 432
            val page = document.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
            page.canvas.drawColor(android.graphics.Color.WHITE)
            val scale = minOf(pageWidth.toFloat() / bitmap.width, pageHeight.toFloat() / bitmap.height)
            val drawWidth = bitmap.width * scale
            val drawHeight = bitmap.height * scale
            val left = (pageWidth - drawWidth) / 2f
            val top = (pageHeight - drawHeight) / 2f
            page.canvas.drawBitmap(
                bitmap,
                null,
                RectF(left, top, left + drawWidth, top + drawHeight),
                Paint(Paint.FILTER_BITMAP_FLAG)
            )
            document.finishPage(page)
            FileOutputStream(output).use {
                document.writeTo(it)
                it.fd.sync()
            }
            return output
        } catch (error: Exception) {
            output.delete()
            throw error
        } finally {
            document.close()
            bitmap.recycle()
        }
    }

    private fun printLabel() {
        val file = incomingLabel ?: return
        val manager = getSystemService(Context.PRINT_SERVICE) as PrintManager
        manager.print("TRAKUNA – Partneretikett", object : PrintDocumentAdapter() {
            override fun onLayout(
                oldAttributes: PrintAttributes?,
                newAttributes: PrintAttributes,
                cancellationSignal: CancellationSignal,
                callback: LayoutResultCallback,
                extras: Bundle?
            ) {
                if (cancellationSignal.isCanceled) {
                    callback.onLayoutCancelled()
                    return
                }
                val info = PrintDocumentInfo.Builder("Paketetikett.pdf")
                    .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                    .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                    .build()
                callback.onLayoutFinished(info, true)
            }

            override fun onWrite(
                pages: Array<out PageRange>,
                destination: ParcelFileDescriptor,
                cancellationSignal: CancellationSignal,
                callback: WriteResultCallback
            ) {
                if (cancellationSignal.isCanceled) {
                    runCatching { destination.close() }
                    callback.onWriteCancelled()
                    return
                }
                if (pages.isEmpty()) {
                    runCatching { destination.close() }
                    callback.onWriteFinished(emptyArray())
                    return
                }
                if (pages.size != 1 || pages[0] != PageRange.ALL_PAGES) {
                    runCatching { destination.close() }
                    callback.onWriteFailed("Teilseiten-Druck wird nicht unterstützt. Bitte „Alle Seiten“ auswählen.")
                    return
                }
                try {
                    FileInputStream(file).use { input ->
                        ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
                            val buffer = ByteArray(8192)
                            while (true) {
                                if (cancellationSignal.isCanceled) {
                                    callback.onWriteCancelled()
                                    return
                                }
                                val count = input.read(buffer)
                                if (count < 0) break
                                output.write(buffer, 0, count)
                            }
                            output.flush()
                        }
                    }
                    if (cancellationSignal.isCanceled) callback.onWriteCancelled()
                    else callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } catch (_: Exception) {
                    if (cancellationSignal.isCanceled) callback.onWriteCancelled()
                    else callback.onWriteFailed("Etikett konnte nicht an den Android-Druckdienst übergeben werden.")
                }
            }
        }, PrintAttributes.Builder().build())
    }

    private fun cacheFile(): File = ParcelStoreFile.resolve(cacheDir, filesDir)

    private fun loadBatch(): List<ParcelEntry> = try {
        AtomicFile(cacheFile()).openRead().bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.mapNotNull { line ->
                val parts = line.split('\t', limit = 3)
                if (parts.size == 3 && parts[0].isNotBlank() && parts[1].length in 1..120 && parts[2] in providers) {
                    ParcelEntry(parts[0], parts[1], parts[2])
                } else null
            }.toList()
        }
    } catch (_: Exception) {
        emptyList()
    }

    @Synchronized
    private fun saveBatch(entries: List<ParcelEntry>) {
        val atomic = AtomicFile(cacheFile())
        val output = atomic.startWrite()
        try {
            val content = entries.joinToString("\n") { "${it.id}\t${it.code}\t${it.carrier}" }
            output.write(content.toByteArray(Charsets.UTF_8))
            output.fd.sync()
            atomic.finishWrite(output)
        } catch (error: Exception) {
            atomic.failWrite(output)
            throw error
        }
    }

    @Composable
    private fun BatchScanScreen() {
        var batch by remember { mutableStateOf(loadBatch()) }
        var code by remember { mutableStateOf("") }
        var codeSource by remember { mutableStateOf<String?>(null) }
        var suggestedCarriers by remember { mutableStateOf(emptySet<String>()) }
        var carrier by remember { mutableStateOf("") }
        var menu by remember { mutableStateOf(false) }
        var confirmed by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf("") }
        var searchQuery by remember { mutableStateOf("") }
        val grouped = ParcelBatchRules.groupByPartner(batch)
        val visibleBatch = batch.filter { ParcelSearchRules.matches(it, searchQuery) }

        fun addParcel(raw: String, source: String? = null, manualCarrier: String? = null) {
            val assignment = CarrierAssignmentRules.resolve(
                raw = raw,
                source = source,
                manualCarrier = manualCarrier,
                allowedCarriers = providers.toSet()
            )
            when (assignment.status) {
                CarrierAssignmentStatus.INVALID -> {
                    // Keep a safe, short identifier and the scanner symbology for
                    // diagnosis. Never surface long 2D payloads here: they may
                    // contain recipient names, addresses or routing metadata.
                    code = assignment.code.takeIf {
                        it.length in 8..22 && it.matches(Regex("^[A-Z0-9]+$"))
                    }.orEmpty()
                    codeSource = source
                    suggestedCarriers = if (source != null) {
                        CarrierCodeMatcher.candidatesForScan(raw, source)
                    } else emptySet()
                    carrier = ""
                    status = if (source != null) {
                        "${assignment.message} (Scanformat: ${source.removePrefix("Barcode:")})"
                    } else assignment.message
                    return
                }
                CarrierAssignmentStatus.CONFLICT -> {
                    code = assignment.code
                    codeSource = source
                    suggestedCarriers = if (source != null) CarrierCodeMatcher.candidatesForScan(raw, source) else emptySet()
                    carrier = assignment.selectedCarrier.orEmpty()
                    status = assignment.message
                    return
                }
                CarrierAssignmentStatus.NEEDS_MANUAL -> {
                    code = assignment.code
                    codeSource = source
                    suggestedCarriers = if (source != null) CarrierCodeMatcher.candidatesForScan(raw, source) else CarrierCodeMatcher.candidates(assignment.code)
                    carrier = ""
                    status = assignment.message
                    return
                }
                CarrierAssignmentStatus.AUTOMATIC,
                CarrierAssignmentStatus.MANUAL -> Unit
            }

            val assignedCarrier = assignment.carrier ?: run {
                status = "Paketdienst konnte nicht sicher bestimmt werden."
                return
            }
            if (ParcelBatchRules.alreadyCollected(batch, assignment.code)) {
                status = "Dieses Paket ist bereits in der Sammelliste."
                return
            }
            val updated = batch + ParcelEntry(
                UUID.randomUUID().toString(),
                assignment.code,
                assignedCarrier
            )
            try {
                saveBatch(updated)
                batch = updated
                code = ""
                codeSource = null
                suggestedCarriers = emptySet()
                carrier = ""
                confirmed = false
                status = assignment.message
            } catch (_: Exception) {
                status = "Sammelliste konnte nicht sicher im App-Cache gespeichert werden. Bitte erneut versuchen."
            }
        }

        fun partnerUrl(provider: String): String = when (provider) {
            "Österreichische Post" -> "https://plc.post.at/"
            "Hermes" -> "https://www.myhermes.at/geschaeftskunden/uebersicht/"
            "DPD" -> "https://business.dpd.at/"
            "GLS" -> "https://gls-group.eu/authenticate?allowed_locales=en-AT%2Cde-AT&locale=de-AT"
            "UPS" -> "https://www.ups.com/at/de/business-solutions/business-shipping-tools/ups-campusship"
            "DHL" -> "https://www.dhl.com/at-de/home/anmelden.html"
            "FedEx" -> "https://www.fedex.com/de-at/shipping-tools/online-shipping.html"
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
                    Text("Mehrere Pakete scannen. Paketdienst automatisch erkennen, prüfen und erst nach Bestätigung übergeben.",
                        style = MaterialTheme.typography.bodyMedium)
                    Button(onClick = {
                        try {
                            val options = GmsBarcodeScannerOptions.Builder()
                                // Restrict camera decoding to parcel-label symbologies.
                                // Retail EAN/UPC, ITF, Codabar and Code 93 are excluded
                                // because they caused unrelated product/reference codes
                                // to enter the parcel review flow.
                                .setBarcodeFormats(
                                    Barcode.FORMAT_CODE_128,
                                    Barcode.FORMAT_CODE_39,
                                    Barcode.FORMAT_QR_CODE,
                                    Barcode.FORMAT_DATA_MATRIX,
                                    Barcode.FORMAT_PDF417,
                                    Barcode.FORMAT_AZTEC
                                )
                                .enableAutoZoom()
                                .build()
                            GmsBarcodeScanning.getClient(this@MainActivity, options).startScan()
                                .addOnSuccessListener { result ->
                                    val scanned = result.rawValue.orEmpty()
                                    val source = when (result.format) {
                                        Barcode.FORMAT_CODE_128 -> "Barcode:CODE_128"
                                        Barcode.FORMAT_CODE_39 -> "Barcode:CODE_39"
                                        Barcode.FORMAT_CODE_93 -> "Barcode:CODE_93"
                                        Barcode.FORMAT_CODABAR -> "Barcode:CODABAR"
                                        Barcode.FORMAT_EAN_13 -> "Barcode:EAN_13"
                                        Barcode.FORMAT_EAN_8 -> "Barcode:EAN_8"
                                        Barcode.FORMAT_ITF -> "Barcode:ITF"
                                        Barcode.FORMAT_UPC_A -> "Barcode:UPC_A"
                                        Barcode.FORMAT_UPC_E -> "Barcode:UPC_E"
                                        Barcode.FORMAT_QR_CODE -> "QR-Code"
                                        Barcode.FORMAT_DATA_MATRIX -> "DataMatrix"
                                        Barcode.FORMAT_PDF417 -> "PDF417"
                                        Barcode.FORMAT_AZTEC -> "Aztec"
                                        else -> null
                                    }
                                    if (scanned.isBlank()) {
                                        status = "Kein Barcode gelesen."
                                    } else if (source == null) {
                                        status = "Barcodeformat wird nicht als Paketetikett unterstützt."
                                    } else {
                                        addParcel(scanned, source = source, manualCarrier = null)
                                    }
                                }
                                .addOnFailureListener {
                                    status = "Google Code Scanner nicht verfügbar. Prüfe Google Play-Dienste oder gib die Nummer manuell ein."
                                }
                        } catch (_: Exception) {
                            status = "Google Code Scanner nicht verfügbar. Prüfe Google Play-Dienste oder gib die Nummer manuell ein."
                        }
                    }, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp)) {
                        Text("NÄCHSTES PAKET SCANNEN")
                    }
                    Text(
                        "Nur Paketlabel-Formate werden gelesen. GLS: möglichst den strukturierten 2D-Primärcode mittig scannen. Numerische 1D-Codes können eine manuelle Partnerbestätigung benötigen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextMuted
                    )
                    OutlinedTextField(code, {
                        code = it
                        codeSource = null
                        suggestedCarriers = CarrierCodeMatcher.candidates(it)
                    }, Modifier.fillMaxWidth(),
                        label = { Text("Paketnummer manuell eingeben") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
                    ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = !menu }) {
                        OutlinedTextField(carrier.ifBlank { "Paketpartner auswählen" }, {}, Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            readOnly = true, label = { Text("Zugehöriger Paketpartner") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) })
                        ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            (suggestedCarriers.sorted() + providers.filterNot { it in suggestedCarriers }).forEach { p ->
                                DropdownMenuItem(
                                    text = { Text(if (p in suggestedCarriers) "$p · möglicher Treffer" else p) },
                                    onClick = { carrier = p; menu = false }
                                )
                            }
                        }
                    }
                    OutlinedButton(onClick = { addParcel(code, source = codeSource, manualCarrier = carrier) }, enabled = code.isNotBlank() && carrier in providers,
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
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Sendung oder Anbieter suchen") },
                            singleLine = true
                        )
                        if (visibleBatch.isEmpty()) {
                            Text("Keine passenden Sendungen gefunden.", style = MaterialTheme.typography.bodySmall)
                        } else LazyColumn(Modifier.height(220.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(visibleBatch, key = { it.id }) { item ->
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
