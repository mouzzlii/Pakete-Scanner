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
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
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

private val Forest = Color(0xFF103B2E)
private val Gold = Color(0xFFD7B56D)
private val ElectricBlue = Color(0xFF4A9BCB)
private val Copper = Color(0xFFB87955)
private val SteelGray = Color(0xFF82919A)
private val Night = Color(0xFF0D141A)
private val Panel = Color(0xFF202C34)
private val TextMain = Color(0xFFE8EDF0)
private val TextMuted = Color(0xFFA8B4BA)
private val providers = listOf("Österreichische Post", "Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx")
private const val MAX_PARTNER_LABEL_BYTES = 20 * 1024 * 1024
private const val MAX_PARTNER_IMAGE_PIXELS = 8_000_000L

data class ParcelEntry(val id: String, val code: String, val carrier: String)

data class WarehouseEntry(
    val parcelId: String,
    val location: String,
    val status: String,
    val updatedAt: Long
)

object WarehouseRules {
    val statuses = listOf("EINGELAGERT", "ABHOLBEREIT", "ABGEHOLT")

    fun normalizeLocation(raw: String): String =
        raw.filterNot { it.isISOControl() }.trim().take(60)
}

internal object AuditHistorySanitizer {
    fun sanitize(lines: List<String>): List<String> = lines.mapNotNull { line ->
        val parts = line.split('\t', limit = 6)
        if (parts.size != 6 || parts[0].toLongOrNull() == null) return@mapNotNull null
        val safeDetail = if (parts[1] == "SENDUNGSNUMMER_GEÄNDERT") "" else parts[5]
        listOf(parts[0], parts[1], parts[2], "", parts[4], safeDetail)
            .joinToString("\t") { it.replace("\n", " ").replace("\r", " ") }
    }
}

object ParcelCodeNormalizer {
    fun normalize(raw: String): String {
        if (raw.length > 160 || raw.any { it.isISOControl() }) return ""
        var value = raw.trim().uppercase(Locale.ROOT)
        listOf("]C1", "]C0", "]D2", "(00)").forEach { prefix ->
            if (value.startsWith(prefix)) value = value.removePrefix(prefix)
        }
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
    private var returnedLabel by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedLabel = getSharedPreferences("trakuna-print", MODE_PRIVATE)
            .getString("incoming-label-path", null)?.let(::File)
        if (savedLabel?.isFile == true) {
            incomingLabel = savedLabel
            incomingLabelName = getSharedPreferences("trakuna-print", MODE_PRIVATE)
                .getString("incoming-label-name", "Partneretikett (gespeichert)") ?: "Partneretikett (gespeichert)"
        }
        receivePartnerPrintJob(intent)
        sanitizeLegacyAuditLog()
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

            val sourceFile = File(filesDir, "partner-label-${System.currentTimeMillis()}" + if (isPdf) ".pdf" else ".img")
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
            getSharedPreferences("trakuna-print", MODE_PRIVATE).edit()
                .putString("incoming-label-path", prepared.absolutePath)
                .putString("incoming-label-name", incomingLabelName)
                .apply()
            auditEvent("ETIKETT_IMPORTIERT", detail = incomingLabelName)
            printMessage = "Etikett empfangen. Druckbereit – bitte Etikettenvorschau und Format prüfen."
            returnedLabel = true
        } catch (_: Exception) {
            source?.delete()
            printMessage = "Etikett abgewiesen. Nur gültige PDF-/Bilddateien bis 20 MB und Bilder bis 8 MP werden angenommen."
        }
    }

    /** Converts an image to a 4×6 inch PDF page without cropping or changing its aspect ratio. */
    private fun imageToPdf(image: File): File {
        val bitmap = BitmapFactory.decodeFile(image.absolutePath) ?: error("Bild nicht lesbar")
        val document = PdfDocument()
        val output = File(filesDir, "partner-label-${System.currentTimeMillis()}.pdf")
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
        auditEvent("DRUCKAUFTRAG_GESTARTET", detail = incomingLabelName)
        val manager = getSystemService(Context.PRINT_SERVICE) as PrintManager
        manager.print("TRAKUNA – Partneretikett", object : PrintDocumentAdapter() {
            override fun onLayout(                oldAttributes: PrintAttributes?,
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
                    else {
                        auditEvent("DRUCKAUFTRAG_AN_ANDROID_UEBERGEBEN", detail = incomingLabelName)
                        callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                    }
                } catch (_: Exception) {
                    if (cancellationSignal.isCanceled) callback.onWriteCancelled()
                    else {
                        auditEvent("DRUCKAUFTRAG_FEHLGESCHLAGEN", detail = incomingLabelName)
                        callback.onWriteFailed("Etikett konnte nicht an den Android-Druckdienst übergeben werden.")
                    }
                }
            }
        }, PrintAttributes.Builder().build())
    }

    private fun cacheFile(): File {
        val target = File(filesDir, "trakuna-parcels-v2.txt")
        val legacy = File(cacheDir, "trakuna-parcels-v2.txt")
        if (!target.exists() && legacy.exists()) runCatching { legacy.copyTo(target, overwrite = false) }
        return target
    }
    private fun auditEvent(action: String, id: String = "", carrier: String = "", detail: String = "") {
        // Tracking numbers must never be persisted in the exportable audit log.
        val row = listOf(System.currentTimeMillis().toString(), action, id, "", carrier, detail)
            .joinToString("\t") { it.replace("\t", " ").replace("\n", " ") } + "\n"
        runCatching {
            FileOutputStream(File(filesDir, "trakuna-history-v1.log"), true).use {
                it.write(row.toByteArray(Charsets.UTF_8)); it.fd.sync()
            }
        }
    }
    private fun audit(action: String, parcel: ParcelEntry, detail: String = "") =
        auditEvent(action, parcel.id, parcel.carrier, detail)
    /** Removes legacy tracking numbers from audit storage, including old edit details. */
    private fun sanitizeLegacyAuditLog() {
        val file = File(filesDir, "trakuna-history-v1.log")
        if (!file.isFile) return
        runCatching {
            val sanitized = AuditHistorySanitizer.sanitize(file.readLines(Charsets.UTF_8))
            val atomic = AtomicFile(file)
            val output = atomic.startWrite()
            try {
                output.write(sanitized.joinToString("\n").toByteArray(Charsets.UTF_8))
                output.fd.sync()
                atomic.finishWrite(output)
            } catch (error: Exception) {
                atomic.failWrite(output)
                throw error
            }
        }
    }

    private fun exportHistory(): String {
        val file = File(filesDir, "trakuna-history-v1.log")
        if (!file.exists()) return "Noch keine Ereignisse protokolliert."
        val dateFormat = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY)
        val labels = mapOf(
            "PAKET_HINZUGEFÜGT" to "Paket zur Liste hinzugefügt",
            "PARTNER_GEÄNDERT" to "Paketpartner geändert",
            "SENDUNGSNUMMER_GEÄNDERT" to "Sendungsnummer/Paketpartner bearbeitet",
            "PAKET_ENTFERNT" to "Paket aus Liste entfernt",
            "PARTNERÜBERGABE" to "Geschäftskundenportal geöffnet / Nummer kopiert",
            "LISTE_GELEERT" to "Paket aus abgeschlossener Liste geleert",
            "ETIKETT_IMPORTIERT" to "Etikett importiert",
            "DRUCKAUFTRAG_GESTARTET" to "Druckauftrag gestartet",
            "DRUCKAUFTRAG_AN_ANDROID_UEBERGEBEN" to "Datei an Android-Druckdienst übergeben",
            "DRUCKAUFTRAG_FEHLGESCHLAGEN" to "Übergabe an Druckdienst fehlgeschlagen"
        )
        val rows = file.readLines(Charsets.UTF_8).mapNotNull { line ->
            val parts = line.split('\t', limit = 6)
            if (parts.size < 6) return@mapNotNull null
            val timestamp = parts[0].toLongOrNull() ?: return@mapNotNull null
            buildString {
                append(dateFormat.format(java.util.Date(timestamp)))
                append(" · ")
                append(labels[parts[1]] ?: parts[1])
                if (parts[4].isNotBlank()) append("\nPaketpartner: ").append(parts[4])
                if (parts[5].isNotBlank()) append("\nInfo: ").append(parts[5])
            }
        }
        return "TRAKUNA – Paketverlauf\nExportiert: ${dateFormat.format(java.util.Date())}\n\n" +
            if (rows.isEmpty()) "Keine lesbaren Ereignisse vorhanden." else rows.joinToString("\n\n")
    }

    private fun warehouseFile() = File(filesDir, "trakuna-warehouse-v1.tsv")

    private fun loadWarehouse(): Map<String, WarehouseEntry> = try {
        warehouseFile().takeIf { it.isFile }?.readLines(Charsets.UTF_8)
            ?.mapNotNull { line ->
                val parts = line.split('\t', limit = 4)
                if (parts.size != 4 || parts[0].isBlank() || parts[2] !in WarehouseRules.statuses) {
                    null
                } else {
                    val location = WarehouseRules.normalizeLocation(parts[1])
                    val updatedAt = parts[3].toLongOrNull() ?: return@mapNotNull null
                    WarehouseEntry(parts[0], location, parts[2], updatedAt)
                }
            }?.associateBy { it.parcelId } ?: emptyMap()
    } catch (_: Exception) {
        emptyMap()
    }

    @Synchronized
    private fun saveWarehouse(entries: Map<String, WarehouseEntry>) {
        val atomic = AtomicFile(warehouseFile())
        val output = atomic.startWrite()
        try {
            val content = entries.values.joinToString("\n") {
                listOf(it.parcelId, WarehouseRules.normalizeLocation(it.location), it.status, it.updatedAt.toString())
                    .joinToString("\t") { value -> value.replace("\t", " ").replace("\n", " ") }
            }
            output.write(content.toByteArray(Charsets.UTF_8))
            output.fd.sync()
            atomic.finishWrite(output)
        } catch (error: Exception) {
            atomic.failWrite(output)
            throw error
        }
    }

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
        var carrier by remember { mutableStateOf("") }
        var labelCarrier by remember { mutableStateOf("") }
        var labelMenu by remember { mutableStateOf(false) }
        var menu by remember { mutableStateOf(false) }
        var confirmed by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf("") }
        var reviewVisible by remember { mutableStateOf(false) }
        var reviewCode by remember { mutableStateOf("") }
        var reviewCarrier by remember { mutableStateOf("") }
        var reviewSource by remember { mutableStateOf("Scan") }
        var reviewMenu by remember { mutableStateOf(false) }
        var printConfirmVisible by remember { mutableStateOf(false) }
        var printSelectionConfirmVisible by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
        var warehouseEntries by remember { mutableStateOf(loadWarehouse()) }
        var warehouseEnabled by remember {
            mutableStateOf(getSharedPreferences("trakuna-warehouse", MODE_PRIVATE).getBoolean("enabled", false))
        }
        var warehouseEditParcel by remember { mutableStateOf<ParcelEntry?>(null) }
        var warehouseLocation by remember { mutableStateOf("") }
        var warehouseStatus by remember { mutableStateOf("EINGELAGERT") }
        var warehouseStatusMenu by remember { mutableStateOf(false) }
        var selectedIds by remember { mutableStateOf(setOf<String>()) }
        var activePage by remember { mutableStateOf("START") }
        var selectedConfirmVisible by remember { mutableStateOf(false) }
        var selectedHandoffReady by remember { mutableStateOf(false) }
        var editVisible by remember { mutableStateOf(false) }
        var editId by remember { mutableStateOf("") }
        var editCode by remember { mutableStateOf("") }
        var editCarrier by remember { mutableStateOf("") }
        var editMenu by remember { mutableStateOf(false) }
        val selectedParcels = batch.filter { it.id in selectedIds }
        val normalizedSearch = ParcelCodeNormalizer.normalize(searchQuery)
        val visibleBatch = batch.filter {
            searchQuery.isBlank() || (
                normalizedSearch.isNotBlank() && (
                    ParcelCodeNormalizer.normalize(it.code).contains(normalizedSearch, ignoreCase = true) ||
                        it.carrier.contains(searchQuery.trim(), ignoreCase = true)
                )
            )
        }
        val groupedVisibleBatch = visibleBatch
            .groupBy { it.carrier }
            .toSortedMap(compareBy { partner -> providers.indexOf(partner).let { if (it < 0) Int.MAX_VALUE else it } })
            .mapValues { (_, parcels) -> parcels.sortedBy { it.code } }

        LaunchedEffect(returnedLabel) {
            if (returnedLabel) {
                activePage = "DRUCKEN"
                returnedLabel = false
            }
        }

        fun openProviderPortal(partner: String, parcels: List<ParcelEntry>): Boolean {
            if (parcels.isEmpty() || partner !in providers) return false
            val numbers = parcels.joinToString("\n") { it.code }
            return try {
                val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("TRAKUNA – $partner", numbers))

                val partnerPackage = PartnerPortalDirectory.partnerAppPackageFor(partner)
                val partnerIntent = partnerPackage?.let { packageManager.getLaunchIntentForPackage(it) }
                val openedPartnerApp = partnerIntent?.let { runCatching { startActivity(it) }.isSuccess } == true

                if (openedPartnerApp) {
                    parcels.forEach { audit("PARTNERÜBERGABE", it, "Nummer kopiert; offizielle Partner-App geöffnet") }
                    status = parcels.size.toString() + " Nummer(n) kopiert. Offizielle " + partner + "-Partner-App geöffnet. Die Abwicklung dort abschließen."
                } else {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PartnerPortalDirectory.urlFor(partner))))
                    parcels.forEach { audit("PARTNERÜBERGABE", it, "Nummer kopiert; offizielles Geschäftskundenportal geöffnet") }
                    status = if (partnerPackage != null) {
                        partner + "-Partner-App nicht gefunden. Offizielles Geschäftskundenportal geöffnet; Nummer(n) dort einfügen."
                    } else {
                        "Offizielles Geschäftskundenportal für " + partner + " geöffnet; Nummer(n) dort einfügen."
                    }
                }
                true
            } catch (_: Exception) {
                status = "Nummer(n) kopiert; offizielles Partnerprogramm für " + partner + " konnte nicht geöffnet werden."
                false
            }
        }
        fun reviewParcel(raw: String, explicitlySelectedCarrier: String = "", source: String = "Scan") {
            // QR/DataMatrix labels can contain structured routing data and GS1
            // separators. Allow bounded payloads instead of rejecting valid long
            // Shop2Shop/2D codes at the old 160-character limit.
            if (raw.length > 4096 || raw.any { it.isISOControl() && it !in setOf('\u001D', '\n', '\r', '\t') }) {
                status = "Barcode-/QR-Payload ist ungültig oder größer als 4 KB."
                return
            }
            val payloadMatch = CarrierCodeMatcher.resolvePayload(raw)
            if (CarrierCodeMatcher.isUnresolved2dPayload(raw, source)) {
                status = "2D-Code erkannt, aber kein eindeutig verifizierter Sendungs-Identifier. Ein Shop2Shop-Abgabecode ist nicht automatisch eine Trackingnummer. Bitte direkt im offiziellen Partnerprogramm verarbeiten."
                return
            }
            val normalized = payloadMatch?.code ?: ParcelCodeNormalizer.normalize(raw)
            if (normalized.isBlank() || normalized.length > 120) {
                status = if (source == "QR-Code" || source == "DataMatrix" || source == "PDF417") {
                    "2D-Code gelesen, aber keine eindeutige Sendungsnummer erkannt. Es wird nichts falsch weitergeleitet."
                } else {
                    "Kein gültiger Barcode-Inhalt."
                }
                return
            }
            reviewCode = normalized
            reviewCarrier = explicitlySelectedCarrier.takeIf { it in providers }
                ?: payloadMatch?.carrier
                ?: CarrierCodeMatcher.suggest(normalized).orEmpty()
            reviewSource = source
            reviewVisible = true
            status = ""
        }

        fun saveEditedParcel() {
            val normalized = ParcelCodeNormalizer.normalize(editCode)
            if (normalized.isBlank() || normalized.length > 120 || editCarrier !in providers) {
                status = "Bitte eine gültige Sendungsnummer und einen Paketpartner auswählen."
                return
            }
            if (batch.any { it.id != editId && it.code.equals(normalized, ignoreCase = true) }) {
                status = "Diese Sendungsnummer ist bereits in der Sammelliste."
                return
            }
            val previous = batch.firstOrNull { it.id == editId } ?: return
            val updatedParcel = previous.copy(code = normalized, carrier = editCarrier)
            val updated = batch.map { if (it.id == editId) updatedParcel else it }
            try {
                saveBatch(updated)
                audit("SENDUNGSNUMMER_GEÄNDERT", previous, "Paketpartner geändert: $editCarrier")
                batch = updated
                confirmed = false
                selectedHandoffReady = false
                editVisible = false
                status = "Sendungsnummer und Paketpartner wurden aktualisiert."
            } catch (_: Exception) {
                status = "Änderung konnte nicht sicher gespeichert werden."
            }
        }

        fun confirmReviewedParcel() {
            val finalCode = ParcelCodeNormalizer.normalize(reviewCode)
            val finalCarrier = reviewCarrier
            if (finalCode.isBlank() || finalCode.length > 120) {
                status = "Bitte eine gültige Sendungsnummer eingeben."
                return
            }
            if (finalCarrier !in providers) {
                status = "Bitte zuerst den Paketpartner auswählen."
                return
            }
            if (ParcelBatchRules.alreadyCollected(batch, finalCode)) {
                status = "Dieses Paket ist bereits in der Sammelliste."
                reviewVisible = false
                return
            }
            val newParcel = ParcelEntry(UUID.randomUUID().toString(), finalCode, finalCarrier)
            val updated = batch + newParcel
            try {
                saveBatch(updated)
                audit("PAKET_HINZUGEFÜGT", newParcel, "$reviewSource bestätigt")
                batch = updated
                selectedIds = selectedIds + newParcel.id
                code = ""
                carrier = ""
                confirmed = false
                reviewVisible = false
                status = "Paket hinzugefügt · $finalCarrier. Du kannst weiter scannen oder die Auswahl übergeben."
            } catch (_: Exception) {
                status = "Sammelliste konnte nicht sicher gespeichert werden. Bitte erneut versuchen."
            }
        }

        MaterialTheme(colorScheme = darkColorScheme(
            primary = Gold, onPrimary = Night, secondary = Forest, onSecondary = TextMain,
            tertiary = ElectricBlue, background = Night, onBackground = TextMain,
            surface = Panel, onSurface = TextMain, surfaceVariant = Forest.copy(alpha = 0.72f),
            onSurfaceVariant = Copper, outline = SteelGray
        )) {
            Surface(Modifier.fillMaxSize(), color = Night) {
                Column(
                    Modifier.fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color(0xFF111A21), Color(0xFF25323A), Color(0xFF0B1116))))
                        .verticalScroll(rememberScrollState())
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(
                                Brush.linearGradient(listOf(Color(0xFF103B2E), Color(0xFF35434A), Color(0xFF18252C))),
                                RoundedCornerShape(18.dp)
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Image(
                                painter = painterResource(id = R.drawable.w_signature_gold_forest),
                                contentDescription = "Originale W-Signatur",
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(Forest)
                                    .padding(5.dp),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text("TRAKUNA ${BuildConfig.VERSION_NAME}", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Gold)
                                Text("METALLIC PARCEL SYSTEM", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ElectricBlue)
                            }
                        }
                        Text("PAKETE SAMMELN", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Gold)
                        Text(
                            "Scannen. Sicher zuordnen. Anbieterweise übergeben.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMain
                        )
                    }
                    // Keep the persistent navigation to three primary destinations.
                    // Portal and print are contextual workflow screens, not permanent tabs.
                    val pages = listOf("START", "SENDUNGEN", "MEHR")
                    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pages.forEach { page ->
                            val tint = if (activePage == page) Gold else SteelGray
                            Surface(onClick = { activePage = page }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp),
                                color = if (activePage == page) Gold.copy(alpha = 0.16f) else Panel,
                                border = androidx.compose.foundation.BorderStroke(if (activePage == page) 2.dp else 1.dp, tint)) {
                                Text(when(page) { "SENDUNGEN" -> "LISTE"; "PORTAL" -> "PORTAL"; "DRUCKEN" -> "DRUCK"; "MEHR" -> "EINST."; else -> page },
                                    Modifier.padding(vertical = 12.dp), color = tint, fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                    if (activePage == "START") {
                        Text("WAS MÖCHTEST DU TUN?", color = Gold, fontWeight = FontWeight.Bold)
                        Surface(
                            onClick = { activePage = "ANNAHME" },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Panel,
                            border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.65f))
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("▣", color = Gold, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("KUNDENANNAHME", color = Gold, fontWeight = FontWeight.Bold)
                                    Text("QR-Code oder Paketaufkleber scannen und Sendung zuordnen.", color = TextMain, style = MaterialTheme.typography.bodySmall)
                                }
                                Text("›", color = Gold, fontSize = 28.sp)
                            }
                        }
                        Surface(
                            onClick = { activePage = "LABEL" },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = Panel,
                            border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.7f))
                        ) {
                            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                                Text("＋", color = ElectricBlue, fontSize = 28.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("VERSANDLABEL ERSTELLEN", color = Gold, fontWeight = FontWeight.Bold)
                                    Text("Anbieter auswählen und Label im Geschäftskundenportal erstellen.", color = TextMain, style = MaterialTheme.typography.bodySmall)
                                }
                                Text("›", color = ElectricBlue, fontSize = 28.sp)
                            }
                        }
                        if (incomingLabel != null) {
                            OutlinedButton(onClick = { activePage = "DRUCKEN" }, modifier = Modifier.fillMaxWidth()) {
                                Text("▤  IMPORTIERTES ETIKETT DRUCKEN")
                            }
                        }
                        Text("Sendungsliste und Einstellungen findest du in der Navigation.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    if (activePage == "ANNAHME") {
                        TextButton(onClick = { activePage = "START" }) { Text("← ZURÜCK", color = ElectricBlue) }
                        Text("▣  KUNDENANNAHME", color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Scanne den QR-Code / DataMatrix oder den Barcode am vollständigen Paketaufkleber. TRAKUNA wertet den gelesenen Inhalt aus und fragt bei Mehrdeutigkeit nach dem Anbieter.", color = TextMain, style = MaterialTheme.typography.bodySmall)
                        Button(onClick = {
                            try {
                                val scannerOptions = GmsBarcodeScannerOptions.Builder()
                                    .setBarcodeFormats(
                                        Barcode.FORMAT_CODE_128,
                                        Barcode.FORMAT_CODE_39,
                                        Barcode.FORMAT_CODE_93,
                                        Barcode.FORMAT_CODABAR,
                                        Barcode.FORMAT_EAN_13,
                                        Barcode.FORMAT_EAN_8,
                                        Barcode.FORMAT_ITF,
                                        Barcode.FORMAT_UPC_A,
                                        Barcode.FORMAT_UPC_E,
                                        Barcode.FORMAT_QR_CODE,
                                        Barcode.FORMAT_DATA_MATRIX,
                                        Barcode.FORMAT_PDF417,
                                        Barcode.FORMAT_AZTEC
                                    )
                                    .enableAutoZoom()
                                    .build()
                                GmsBarcodeScanning.getClient(this@MainActivity, scannerOptions).startScan()
                                    .addOnSuccessListener { result ->
                                        val scanned = result.rawValue.orEmpty()
                                        val scanSource = when (result.format) {
                                            Barcode.FORMAT_QR_CODE -> "QR-Code"
                                            Barcode.FORMAT_DATA_MATRIX -> "DataMatrix"
                                            Barcode.FORMAT_PDF417 -> "PDF417"
                                            Barcode.FORMAT_AZTEC -> "Aztec"
                                            Barcode.FORMAT_CODE_128 -> "Barcode:CODE_128"
                                            Barcode.FORMAT_CODE_39 -> "Barcode:CODE_39"
                                            Barcode.FORMAT_CODE_93 -> "Barcode:CODE_93"
                                            Barcode.FORMAT_CODABAR -> "Barcode:CODABAR"
                                            Barcode.FORMAT_EAN_13 -> "Barcode:EAN_13"
                                            Barcode.FORMAT_EAN_8 -> "Barcode:EAN_8"
                                            Barcode.FORMAT_ITF -> "Barcode:ITF"
                                            Barcode.FORMAT_UPC_A -> "Barcode:UPC_A"
                                            Barcode.FORMAT_UPC_E -> "Barcode:UPC_E"
                                            else -> "Barcode:OTHER"
                                        }
                                        if (scanned.isNotBlank()) reviewParcel(scanned, source = scanSource) else status = "Kein Barcode gelesen."
                                    }
                                    .addOnFailureListener { status = "Scanner nicht verfügbar. Nummer manuell eingeben." }
                            } catch (_: Exception) { status = "Scanner nicht verfügbar. Nummer manuell eingeben." }
                        }, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)
                        ) { Text("KAMERA ÖFFNEN · QR / PAKETAUFKLEBER", fontWeight = FontWeight.Bold) }
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Sendungsnummer manuell eingeben") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                        )
                        ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = !menu }) {
                            OutlinedTextField(
                                value = carrier.ifBlank { "Paketpartner auswählen" },
                                onValueChange = {},
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                                readOnly = true,
                                label = { Text("Paketpartner – falls bekannt") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) }
                            )
                            ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                providers.forEach { p ->
                                    DropdownMenuItem(text = { Text(p) }, onClick = { carrier = p; menu = false })
                                }
                            }
                        }
                        OutlinedButton(
                            onClick = { reviewParcel(code, carrier, "Manuelleingabe") },
                            enabled = code.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("SENDUNG PRÜFEN & HINZUFÜGEN") }
                        if (selectedParcels.isNotEmpty()) {
                            Button(onClick = { selectedConfirmVisible = true }, modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = Forest, contentColor = TextMain)) {
                                Text("AUSGEWÄHLTE SENDUNGEN ÜBERGEBEN · ${selectedParcels.size}")
                            }
                        }
                    }
                    if (activePage == "LABEL") {
                        TextButton(onClick = { activePage = "START" }) { Text("← ZURÜCK", color = ElectricBlue) }
                        Text("＋  VERSANDLABEL ERSTELLEN", color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Wähle den Versandpartner. TRAKUNA öffnet dessen österreichisches Geschäftskundenportal. Absender, Empfänger, Paketdaten und Versandprodukt werden dort erfasst; das gültige Etikett wird vom Anbieter erstellt.", color = TextMain, style = MaterialTheme.typography.bodySmall)
                        ExposedDropdownMenuBox(expanded = labelMenu, onExpandedChange = { labelMenu = !labelMenu }) {
                            OutlinedTextField(
                                value = labelCarrier.ifBlank { "Versandpartner auswählen" },
                                onValueChange = {},
                                modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                                readOnly = true,
                                label = { Text("Versandpartner") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(labelMenu) }
                            )
                            ExposedDropdownMenu(expanded = labelMenu, onDismissRequest = { labelMenu = false }) {
                                providers.forEach { p ->
                                    DropdownMenuItem(text = { Text(p) }, onClick = { labelCarrier = p; labelMenu = false })
                                }
                            }
                        }
                        Button(onClick = {
                            try {
                                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PartnerPortalDirectory.urlFor(labelCarrier))))
                                status = "$labelCarrier-Geschäftskundenportal geöffnet. Versandauftrag und Etikett dort erstellen und anschließend über Teilen → TRAKUNA importieren."
                            } catch (_: Exception) {
                                status = "Das $labelCarrier-Geschäftskundenportal konnte nicht geöffnet werden."
                            }
                        }, enabled = labelCarrier in providers, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                            Text("GESCHÄFTSKUNDENPORTAL ÖFFNEN", fontWeight = FontWeight.Bold)
                        }
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("ETIKETT ZURÜCK IN TRAKUNA", color = Gold, fontWeight = FontWeight.SemiBold)
                                Text("Nach der Erstellung das PDF oder Bild im Anbieterportal herunterladen und über Android „Teilen → TRAKUNA“ zurückgeben. Danach erscheint es im Druckbereich.", color = TextMain, style = MaterialTheme.typography.bodySmall)
                                Text("Hinweis: Die direkte automatische Versandbuchung per Anbieter-API ist noch nicht freigeschaltet. Dieser Schritt erfolgt derzeit im Geschäftskundenportal.", color = Copper, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (activePage == "DRUCKEN") {
                    Button(onClick = {
                        if (incomingLabel != null) {
                            if (selectedParcels.isNotEmpty()) printSelectionConfirmVisible = true
                            else printConfirmVisible = true
                        } else printMessage = "Bitte zuerst das PDF-/Bildetikett im Geschäftskundenportal herunterladen und über Teilen → TRAKUNA importieren."
                    }, modifier = Modifier.fillMaxWidth()
                        .background(Gold, RoundedCornerShape(12.dp)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Night)
                    ) { Text("ETIKETT DRUCKEN", fontWeight = FontWeight.Bold) }
                    }
                    if (activePage == "MEHR") {
                    Text("EINSTELLUNGEN", color = Gold, fontWeight = FontWeight.Bold)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Panel)
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("DRUCKER & VERBINDUNG", color = Gold, fontWeight = FontWeight.SemiBold)
                            Text(
                                "WLAN- und Bluetooth-Drucker werden über einen installierten Android-Druckdienst eingerichtet. TRAKUNA übergibt heruntergeladene Etiketten anschließend über den Android-Systemdruckdialog.",
                                color = TextMain,
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(
                                onClick = {
                                    try {
                                        startActivity(Intent(Settings.ACTION_PRINT_SETTINGS))
                                    } catch (_: Exception) {
                                        status = "Android-Druckeinstellungen konnten nicht geöffnet werden."
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("DRUCKER EINRICHTEN") }
                        }
                    }
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Panel)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("OPTIONALES PAKETLAGER", color = Gold, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Lagerplätze und Abholstatus für angenommene Sendungen verwalten. Ohne Aktivierung bleibt TRAKUNA im normalen Paketlisten-Modus.",
                                color = TextMain,
                                style = MaterialTheme.typography.bodySmall
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Lagerfunktion aktiv", color = TextMain, modifier = Modifier.weight(1f))
                                Switch(
                                    checked = warehouseEnabled,
                                    onCheckedChange = { enabled ->
                                        warehouseEnabled = enabled
                                        getSharedPreferences("trakuna-warehouse", MODE_PRIVATE)
                                            .edit().putBoolean("enabled", enabled).apply()
                                        if (!enabled && activePage == "LAGER") activePage = "MEHR"
                                    }
                                )
                            }
                            if (warehouseEnabled) {
                                OutlinedButton(onClick = { activePage = "LAGER" }, modifier = Modifier.fillMaxWidth()) {
                                    Text("PAKETLAGER ÖFFNEN")
                                }
                            }
                        }
                    }
                    OutlinedButton(onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "TRAKUNA – Paketliste")
                            putExtra(Intent.EXTRA_TEXT, exportHistory())
                        }
                        startActivity(Intent.createChooser(share, "Paketliste exportieren"))
                    }, modifier = Modifier.fillMaxWidth()) { Text("PAKETLISTE EXPORTIEREN") }
                    }
                    if (activePage == "LAGER" && warehouseEnabled) {
                        TextButton(onClick = { activePage = "MEHR" }) {
                            Text("← ZURÜCK ZU EINSTELLUNGEN", color = ElectricBlue)
                        }
                        Text("PAKETLAGER", color = Gold, fontWeight = FontWeight.Bold)
                        Text("Nur lokal auf diesem Gerät gespeichert · keine automatische Übergabe an externe Systeme.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Sendungsnummer oder Lagerplatz suchen") },
                            singleLine = true
                        )
                        val warehouseVisible = batch.filter { parcel ->
                            val entry = warehouseEntries[parcel.id]
                            searchQuery.isBlank() || (
                                normalizedSearch.isNotBlank() && (
                                    ParcelCodeNormalizer.normalize(parcel.code).contains(normalizedSearch, ignoreCase = true) ||
                                        (entry?.location ?: "").contains(searchQuery.trim(), ignoreCase = true) ||
                                        parcel.carrier.contains(searchQuery.trim(), ignoreCase = true)
                                )
                            )
                        }
                        Text("${warehouseVisible.size} / ${batch.size} Sendungen", color = SteelGray)
                        if (batch.isEmpty()) {
                            Text("Noch keine Sendungen vorhanden. Zuerst Pakete über Kundenannahme erfassen.", color = TextMuted)
                        } else if (warehouseVisible.isEmpty()) {
                            Text("Keine passende Sendung oder kein Lagerplatz gefunden.", color = TextMuted)
                        } else {
                            LazyColumn(Modifier.height(360.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(warehouseVisible, key = { "warehouse-${it.id}" }) { parcel ->
                                    val entry = warehouseEntries[parcel.id]
                                    Card(
                                        colors = CardDefaults.cardColors(containerColor = Panel),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, SteelGray.copy(alpha = 0.6f))
                                    ) {
                                        Row(
                                            Modifier.fillMaxWidth().padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(Modifier.weight(1f)) {
                                                Text(parcel.code, fontWeight = FontWeight.SemiBold, color = TextMain)
                                                Text(parcel.carrier, color = SteelGray, style = MaterialTheme.typography.bodySmall)
                                                Text(
                                                    if (entry == null) "NICHT EINGELAGERT" else "${entry.location.ifBlank { "OHNE PLATZ" }} · ${entry.status}",
                                                    color = if (entry == null) Copper else Gold,
                                                    style = MaterialTheme.typography.bodySmall
                                                )
                                            }
                                            TextButton(onClick = {
                                                warehouseEditParcel = parcel
                                                warehouseLocation = entry?.location ?: ""
                                                warehouseStatus = entry?.status ?: "EINGELAGERT"
                                            }) { Text(if (entry == null) "EINLAGERN" else "BEARBEITEN") }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    if (warehouseEditParcel != null) {
                        AlertDialog(
                            onDismissRequest = { warehouseEditParcel = null },
                            title = { Text("LAGERPLATZ ZUWEISEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(warehouseEditParcel?.code.orEmpty(), color = Gold, fontWeight = FontWeight.SemiBold)
                                    OutlinedTextField(
                                        value = warehouseLocation,
                                        onValueChange = { warehouseLocation = it.take(100) },
                                        label = { Text("Regal / Fach / Lagerplatz") },
                                        placeholder = { Text("z. B. A-03-Fach 2") },
                                        singleLine = true
                                    )
                                    Box {
                                        OutlinedButton(onClick = { warehouseStatusMenu = true }, modifier = Modifier.fillMaxWidth()) {
                                            Text("STATUS: $warehouseStatus")
                                        }
                                        DropdownMenu(
                                            expanded = warehouseStatusMenu,
                                            onDismissRequest = { warehouseStatusMenu = false }
                                        ) {
                                            WarehouseRules.statuses.forEach { value ->
                                                DropdownMenuItem(
                                                    text = { Text(value) },
                                                    onClick = {
                                                        warehouseStatus = value
                                                        warehouseStatusMenu = false
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    val parcel = warehouseEditParcel
                                    if (parcel != null) {
                                        val location = WarehouseRules.normalizeLocation(warehouseLocation)
                                        val updated = warehouseEntries.toMutableMap()
                                        if (location.isBlank() && warehouseStatus == "EINGELAGERT") {
                                            updated.remove(parcel.id)
                                        } else {
                                            updated[parcel.id] = WarehouseEntry(
                                                parcelId = parcel.id,
                                                location = location,
                                                status = warehouseStatus,
                                                updatedAt = System.currentTimeMillis()
                                            )
                                        }
                                        runCatching { saveWarehouse(updated) }
                                            .onSuccess {
                                                warehouseEntries = updated
                                                warehouseEditParcel = null
                                                status = "Lagerdaten gespeichert."
                                            }
                                            .onFailure { status = "Lagerdaten konnten nicht gespeichert werden." }
                                    }
                                }) { Text("SPEICHERN") }
                            },
                            dismissButton = {
                                TextButton(onClick = { warehouseEditParcel = null }) { Text("ABBRECHEN") }
                            }
                        )
                    }
                    if (activePage == "SENDUNGEN") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Sendungsnummer suchen") },
                        singleLine = true
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SAMMELLISTE", fontWeight = FontWeight.Bold, color = Gold)
                        Spacer(Modifier.weight(1f))
                        Text("${visibleBatch.size} / ${batch.size} Pakete", color = SteelGray, fontWeight = FontWeight.SemiBold)
                    }
                    val allSelected = batch.isNotEmpty() && batch.all { it.id in selectedIds }
                    OutlinedButton(onClick = {
                        selectedIds = if (allSelected) emptySet() else batch.map { it.id }.toSet()
                        selectedHandoffReady = false
                    }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (allSelected) "AUSWAHL AUFHEBEN" else "ALLE AUSWÄHLEN")
                    }
                    if (batch.isEmpty()) {
                        Text("Noch keine Pakete gescannt.", style = MaterialTheme.typography.bodySmall)
                    } else if (visibleBatch.isEmpty()) {
                        Text("Keine Sendung zu „${searchQuery.trim()}“ gefunden.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        LazyColumn(Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            groupedVisibleBatch.forEach { (partner, parcels) ->
                                item(key = "partner-$partner") {
                                    Row(
                                        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(partner.uppercase(Locale.ROOT), fontWeight = FontWeight.Bold, color = Gold)
                                        Spacer(Modifier.weight(1f))
                                        Text("${parcels.size}", color = SteelGray, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                                items(parcels, key = { it.id }) { item ->
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Panel),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, SteelGray.copy(alpha = 0.7f))
                                    ) {
                                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = item.id in selectedIds,
                                                onCheckedChange = { checked ->
                                                    selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                                                    selectedHandoffReady = false
                                                }
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(item.code, fontWeight = FontWeight.SemiBold)
                                            }
                                            var itemMenuExpanded by remember(item.id) { mutableStateOf(false) }
                                            Box {
                                                TextButton(onClick = { itemMenuExpanded = true }) { Text("⋮") }
                                                DropdownMenu(
                                                    expanded = itemMenuExpanded,
                                                    onDismissRequest = { itemMenuExpanded = false }
                                                ) {
                                                    DropdownMenuItem(
                                                        text = { Text("Bearbeiten") },
                                                        onClick = {
                                                            itemMenuExpanded = false
                                                            editId = item.id
                                                            editCode = item.code
                                                            editCarrier = item.carrier
                                                            editVisible = true
                                                        }
                                                    )
                                                    DropdownMenuItem(
                                                        text = { Text("Entfernen") },
                                                        onClick = {
                                                            itemMenuExpanded = false
                                                            batch.firstOrNull { it.id == item.id }?.let { audit("PAKET_ENTFERNT", it) }
                                                            batch = batch.filterNot { it.id == item.id }
                                                            saveBatch(batch)
                                                            val updatedWarehouse = warehouseEntries - item.id
                                                            saveWarehouse(updatedWarehouse)
                                                            warehouseEntries = updatedWarehouse
                                                            confirmed = false
                                                            selectedIds = selectedIds - item.id
                                                            selectedHandoffReady = false
                                                        }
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
                    if (selectedParcels.isNotEmpty() && activePage == "SENDUNGEN") {
                        Button(onClick = { selectedConfirmVisible = true }, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                            Text("IM BUSINESSPORTAL FORTFAHREN · ${selectedParcels.size}", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (activePage == "PORTAL") {
                        TextButton(onClick = { activePage = "SENDUNGEN" }) { Text("← ZURÜCK ZUR SENDUNGSLISTE", color = ElectricBlue) }
                        Text("ANBIETERPORTAL", color = Gold, fontWeight = FontWeight.Bold)
                        Text("TRAKUNA kopiert die ausgewählten Nummern und öffnet das offizielle Geschäftskundenportal. Dort musst du die Sendungen selbst prüfen und verarbeiten. Ein Portalstart bestätigt keine Buchung oder Annahme.", color = TextMain)
                        if (selectedParcels.isEmpty()) {
                            Text("Keine Pakete ausgewählt.")
                            OutlinedButton(onClick = { activePage = "SENDUNGEN" }, modifier = Modifier.fillMaxWidth()) {
                                Text("ZURÜCK ZUR LISTE")
                            }
                        } else {
                            Text("${selectedParcels.size} Paket(e) · ${selectedParcels.map { it.carrier }.distinct().size} Anbieter", color = Gold)
                            ParcelBatchRules.groupByPartner(selectedParcels).forEach { (partner, parcels) ->
                                OutlinedButton(onClick = {
                                    // Opening a portal is not proof of parcel processing.
                                    // Keep the selection until the employee explicitly changes it.
                                    openProviderPortal(partner, parcels)
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text("${partner} · ${parcels.size} Paket(e) – Businessseite öffnen")
                                }
                            }
                            TextButton(onClick = { activePage = "SENDUNGEN" }) { Text("AUSWAHL BEARBEITEN") }
                        }
                    }
                    if (activePage == "DRUCKEN") {
                        TextButton(onClick = { activePage = "START" }) { Text("← ZURÜCK", color = ElectricBlue) }
                        OutlinedButton(onClick = { try { startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) } catch (_: Exception) { printMessage = "Druckdienste in Android-Einstellungen verwalten." } }, modifier = Modifier.fillMaxWidth()) { Text("DRUCKDIENSTE EINRICHTEN", color = ElectricBlue) }
                        if (printMessage.isNotBlank()) Text(printMessage, color = Copper)
                    }
                    if (activePage == "MEHR") { Text("TRAKUNA · LOKALE DATEN", color = Gold, fontWeight = FontWeight.Bold); Text("Paketdaten und Verlauf bleiben lokal auf diesem Gerät.", color = Copper) }
                    if (selectedConfirmVisible) {
                        AlertDialog(
                            onDismissRequest = { selectedConfirmVisible = false },
                            title = { Text("AUSGEWÄHLTE PAKETE PRÜFEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("${selectedParcels.size} Paket(e) wurden ausgewählt.")
                                    selectedParcels.forEach { parcel ->
                                        Text("${parcel.code} · ${parcel.carrier}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("Anschließend öffnest du je Anbieter das Geschäftskundenportal. Die Verarbeitung erfolgt dort manuell; TRAKUNA erhält keine automatische Bestätigung.")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    selectedConfirmVisible = false
                                    val grouped = ParcelBatchRules.groupByPartner(selectedParcels)
                                    if (grouped.size == 1) {
                                        val (partner, parcels) = grouped.entries.first()
                                        openProviderPortal(partner, parcels)
                                        // Clipboard/portal launch is only a handoff aid, never a completion signal.
                                        selectedHandoffReady = true
                                        activePage = "PORTAL"
                                    } else {
                                        selectedHandoffReady = true
                                        activePage = "PORTAL"
                                    }
                                }) { Text("PORTALE ANZEIGEN") }
                            },
                            dismissButton = {
                                Row {
                                    TextButton(onClick = { selectedConfirmVisible = false; activePage = "SENDUNGEN" }) { Text("BEARBEITEN") }
                                    TextButton(onClick = { selectedConfirmVisible = false }) { Text("ABBRECHEN") }
                                }
                            }
                        )
                    }
                    if (editVisible) {
                        AlertDialog(
                            onDismissRequest = { editVisible = false },
                            title = { Text("SENDUNGSNUMMER BEARBEITEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedTextField(
                                        value = editCode,
                                        onValueChange = { editCode = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Sendungsnummer") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                                    )
                                    ExposedDropdownMenuBox(expanded = editMenu, onExpandedChange = { editMenu = !editMenu }) {
                                        OutlinedTextField(
                                            value = editCarrier,
                                            onValueChange = {},
                                            readOnly = true,
                                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                                            label = { Text("Paketpartner") },
                                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(editMenu) }
                                        )
                                        ExposedDropdownMenu(expanded = editMenu, onDismissRequest = { editMenu = false }) {
                                            providers.forEach { option ->
                                                DropdownMenuItem(text = { Text(option) }, onClick = {
                                                    editCarrier = option
                                                    editMenu = false
                                                })
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = { TextButton(onClick = { saveEditedParcel() }) { Text("SPEICHERN") } },
                            dismissButton = { TextButton(onClick = { editVisible = false }) { Text("ABBRECHEN") } }
                        )
                    }
                    if (reviewVisible) {
                        val candidateCarriers = CarrierCodeMatcher.candidates(reviewCode)
                        val orderedCandidates = providers.filter { it in candidateCarriers }.sortedBy { if (it == "GLS") 0 else 1 }
                        val providerOptions = orderedCandidates + providers.filterNot { it in orderedCandidates }
                        AlertDialog(
                            onDismissRequest = { reviewVisible = false },
                            title = { Text("SENDUNGSNUMMER PRÜFEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Vor dem Hinzufügen bitte die erkannte Sendungsnummer und den Paketpartner kontrollieren.")
                                    Text(
                                        "Erkannt als: $reviewSource",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                    if (reviewCode.matches(Regex("^[0-9]{12}$")) && "GLS" in candidateCarriers) {
                                        Text(
                                            "GLS-Geschäftskunden verwenden eine 11- oder 12-stellige ParcelNumber. Diese Nummer passt zum GLS-Format; weil 12 Ziffern auch bei anderen Anbietern vorkommen, bitte GLS anhand des Paketlabels bestätigen.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Gold
                                        )
                                    }
                                    if (reviewCarrier.isBlank() && orderedCandidates.size > 1) {
                                        Text(
                                            "Mehrdeutiges Nummernformat. Mögliche Anbieter: ${orderedCandidates.joinToString(", ")}. GLS wird als passender Geschäftskunden-Kandidat zuerst angezeigt. Bitte anhand des Paketlabels bestätigen.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Copper
                                        )
                                    } else if (reviewCarrier.isBlank()) {
                                        Text(
                                            "Anbieter nicht sicher erkannt. Bitte den Paketpartner anhand des Paketlabels auswählen.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = TextMuted
                                        )
                                    }
                                    OutlinedTextField(
                                        value = reviewCode,
                                        onValueChange = { reviewCode = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Sendungsnummer") },
                                        singleLine = true,
                                        readOnly = false,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                                    )
                                    ExposedDropdownMenuBox(
                                        expanded = reviewMenu,
                                        onExpandedChange = { reviewMenu = !reviewMenu }
                                    ) {
                                        OutlinedTextField(
                                            value = reviewCarrier.ifBlank { "Paketpartner auswählen" },
                                            onValueChange = {},
                                            readOnly = true,
                                            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                                            label = { Text("Paketpartner") },
                                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(reviewMenu) }
                                        )
                                        ExposedDropdownMenu(
                                            expanded = reviewMenu,
                                            onDismissRequest = { reviewMenu = false }
                                        ) {
                                            providerOptions.forEach { option ->
                                                DropdownMenuItem(
                                                    text = { Text(option) },
                                                    onClick = { reviewCarrier = option; reviewMenu = false }
                                                )
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = { confirmReviewedParcel() },
                                    enabled = reviewCode.isNotBlank() && reviewCarrier in providers
                                ) { Text("BESTÄTIGEN") }
                            },
                            dismissButton = {
                                TextButton(onClick = {
                                    reviewVisible = false
                                    status = "Scan/Manuelleingabe abgebrochen. Nichts wurde hinzugefügt."
                                }) { Text("ABBRECHEN") }
                            }
                        )
                    }
                    if (printSelectionConfirmVisible) {
                        AlertDialog(
                            onDismissRequest = { printSelectionConfirmVisible = false },
                            title = { Text("MEHRERE DRUCKAUFTRÄGE PRÜFEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${selectedParcels.size} Paket(e) wurden zum Drucken ausgewählt:")
                                    selectedParcels.forEach { parcel ->
                                        Text("${parcel.code} · ${parcel.carrier}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("Importiertes Dokument: $incomingLabelName")
                                    Text("Bitte nur ein kombiniertes PDF mit genau den ausgewählten Etiketten in passender Reihenfolge verwenden. TRAKUNA kann die Zuordnung der PDF-Seiten zu den Sendungsnummern nicht automatisch prüfen.")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    printSelectionConfirmVisible = false
                                    selectedParcels.forEach { parcel ->
                                        audit("DRUCKAUSWAHL_BESTÄTIGT", parcel, "Ausgewählte Sendung; gemeinsames Dokument: $incomingLabelName")
                                    }
                                    printLabel()
                                }) { Text("BESTÄTIGEN & DRUCKEN") }
                            },
                            dismissButton = {
                                Row {
                                    TextButton(onClick = { printSelectionConfirmVisible = false; activePage = "SENDUNGEN" }) { Text("AUSWAHL BEARBEITEN") }
                                    TextButton(onClick = { printSelectionConfirmVisible = false }) { Text("ABBRECHEN") }
                                }
                            }
                        )
                    }
                    if (printConfirmVisible) {
                        AlertDialog(
                            onDismissRequest = { printConfirmVisible = false },
                            title = { Text("DRUCKAUFTRAG PRÜFEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {                                    Text("Soll dieses Etikett jetzt an den Android-Druckdienst übergeben werden?")
                                    Text(incomingLabelName, fontWeight = FontWeight.SemiBold)
                                    Text("Drucker, Papierformat und weitere Druckoptionen kannst du im nächsten Android-Dialog kontrollieren.")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    printConfirmVisible = false
                                    printLabel()
                                }) { Text("BESTÄTIGEN & DRUCKEN") }
                            },
                            dismissButton = {
                                Row {
                                    TextButton(onClick = {
                                        printConfirmVisible = false
                                        try { startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) }
                                        catch (_: Exception) { printMessage = "Druckeinstellungen konnten nicht geöffnet werden." }
                                    }) { Text("BEARBEITEN") }
                                    TextButton(onClick = { printConfirmVisible = false }) { Text("ABBRECHEN") }
                                }
                            }
                        )
                    }
                    if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}