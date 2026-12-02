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
import androidx.compose.foundation.background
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
import androidx.compose.ui.graphics.Brush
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
import java.security.MessageDigest

private val Forest = Color(0xFF0B3D24)
private val Gold = Color(0xFFD6A53A)
private val ElectricBlue = Color(0xFF397EAE)
private val Copper = Color(0xFFAD704B)
private val SteelGray = Color(0xFF66727A)
private val Night = SteelGray
private val Panel = Forest
private val TextMain = Gold
private val TextMuted = SteelGray
private val providers = listOf("Österreichische Post", "Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx")
private const val MAX_PARTNER_LABEL_BYTES = 20 * 1024 * 1024
private const val MAX_PARTNER_IMAGE_PIXELS = 8_000_000L

data class ParcelEntry(
    val id: String,
    val code: String,
    val carrier: String,
    val identifierType: String = "UNKNOWN",
    val symbology: String = "LEGACY",
    val matrixVersion: String = "UNRECORDED",
    val rawPayloadSha256: String = ""
)

object ParcelCodeNormalizer {
    fun normalize(raw: String): String {
        if (raw.toByteArray(Charsets.UTF_8).size > CarrierCodeMatcher.MAX_RAW_PAYLOAD_BYTES ||
            raw.any { it.isISOControl() }
        ) return ""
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
    private fun sha256Payload(raw: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(raw.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }

    private fun auditEvent(action: String, id: String = "", code: String = "", carrier: String = "", detail: String = "") {
        val row = listOf(System.currentTimeMillis().toString(), action, id, code, carrier, detail)
            .joinToString("\t") { it.replace("\t", " ").replace("\n", " ") } + "\n"
        runCatching {
            FileOutputStream(File(filesDir, "trakuna-history-v1.log"), true).use {
                it.write(row.toByteArray(Charsets.UTF_8)); it.fd.sync()
            }
        }
    }
    private fun audit(action: String, parcel: ParcelEntry, detail: String = "") =
        auditEvent(action, parcel.id, parcel.code, parcel.carrier, detail)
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
                if (parts[3].isNotBlank()) append("\nSendungsnummer: ").append(parts[3])
                if (parts[4].isNotBlank()) append("\nPaketpartner: ").append(parts[4])
                if (parts[5].isNotBlank()) append("\nInfo: ").append(parts[5])
            }
        }
        return "TRAKUNA – Paketverlauf\nExportiert: ${dateFormat.format(java.util.Date())}\n\n" +
            if (rows.isEmpty()) "Keine lesbaren Ereignisse vorhanden." else rows.joinToString("\n\n")
    }

    private fun loadBatch(): List<ParcelEntry> = try {
        AtomicFile(cacheFile()).openRead().bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.mapNotNull { line ->
                val parts = line.split('\t', limit = 7)
                when {
                    parts.size == 3 && parts[0].isNotBlank() && parts[1].length in 1..120 && parts[2] in providers ->
                        ParcelEntry(parts[0], parts[1], parts[2], matrixVersion = "UNRECORDED")
                    parts.size == 7 && parts[0].isNotBlank() && parts[1].length in 1..120 && parts[2] in providers ->
                        ParcelEntry(
                            parts[0], parts[1], parts[2],
                            parts[3].ifBlank { "UNKNOWN" },
                            parts[4].ifBlank { "UNKNOWN" },
                            parts[5].ifBlank { "UNRECORDED" },
                            parts[6]
                        )
                    else -> null
                }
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
            val content = entries.joinToString("\n") { entry ->
                listOf(
                    entry.id, entry.code, entry.carrier, entry.identifierType,
                    entry.symbology, entry.matrixVersion, entry.rawPayloadSha256
                ).joinToString("\t") { value -> value.replace("\t", " ").replace("\n", " ") }
            }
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
        var menu by remember { mutableStateOf(false) }
        var confirmed by remember { mutableStateOf(false) }
        var status by remember { mutableStateOf("") }
        var reviewVisible by remember { mutableStateOf(false) }
        var reviewEditing by remember { mutableStateOf(false) }
        var reviewCode by remember { mutableStateOf("") }
        var reviewCarrier by remember { mutableStateOf("") }
        var reviewSource by remember { mutableStateOf("Scan") }
        var reviewDetectedCarrier by remember { mutableStateOf("") }
        var reviewCandidateHint by remember { mutableStateOf("") }
        var reviewIdentifierType by remember { mutableStateOf("UNKNOWN") }
        var reviewRawPayloadSha256 by remember { mutableStateOf("") }
        var reviewMenu by remember { mutableStateOf(false) }
        var printConfirmVisible by remember { mutableStateOf(false) }
        var printSelectionConfirmVisible by remember { mutableStateOf(false) }
        var searchQuery by remember { mutableStateOf("") }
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
        val visibleBatch = batch.filter { ParcelSearchRules.matches(it, searchQuery) }

        LaunchedEffect(returnedLabel) {
            if (returnedLabel) {
                activePage = "DRUCKEN"
                returnedLabel = false
            }
        }

        fun reviewParcel(raw: String, explicitlySelectedCarrier: String = "", source: String = "Scan") {
            if (raw.toByteArray(Charsets.UTF_8).size > CarrierCodeMatcher.MAX_RAW_PAYLOAD_BYTES ||
                raw.any { it.isISOControl() }
            ) {
                status = "Barcode-Payload ist ungültig oder größer als 4 KB."
                return
            }
            CarrierCodeMatcher.rejectionReason(raw)?.let {
                status = it
                return
            }
            val payloadMatch = CarrierCodeMatcher.resolvePayload(raw, source)
            if (CarrierCodeMatcher.isUnresolved2dPayload(raw, source)) {
                status = "Der 2D-Code passt zu keinem vollständig unterstützten Anbieterschema. Bitte den gedruckten 1D-Sendungsbarcode scannen oder die sichtbare Sendungsnummer manuell eingeben. Unbekannte QR-/2D-Payloads werden nicht als Nummern durchsucht."
                return
            }
            val normalized = payloadMatch?.code
                ?: CarrierCodeMatcher.canonicalCandidateCode(raw, source)
                ?: ParcelCodeNormalizer.normalize(raw)
            if (normalized.isBlank() || normalized.length > 120) {
                status = "Kein gültiger Barcode-Inhalt."
                return
            }
            val candidateCarriers = CarrierCodeMatcher.candidates(raw, source)
                .sortedBy { providers.indexOf(it) }
            reviewDetectedCarrier = payloadMatch?.carrier
                ?: CarrierCodeMatcher.suggest(raw, source).orEmpty()
            val manualSelection = explicitlySelectedCarrier.takeIf { it in providers }
            val selectionConflict = manualSelection != null &&
                reviewDetectedCarrier.isNotBlank() &&
                manualSelection != reviewDetectedCarrier
            reviewCandidateHint = when {
                selectionConflict ->
                    "WIDERSPRUCH: Der Scan spricht für $reviewDetectedCarrier, ausgewählt wurde $manualSelection. Bitte Anbieter korrigieren; TRAKUNA speichert nichts, solange beides nicht übereinstimmt."
                payloadMatch?.carrier == "Hermes" ->
                    "Beobachteter Hermes-QR-Kandidat · ${CarrierCodeMatcher.identifierType(raw, source)}. Das ist kein allgemeingültiger Hermes-Formatnachweis; bitte Paketdienst und Sendungsnummer am Etikett kontrollieren."
                payloadMatch != null ->
                    "Strukturiertes Format: ${payloadMatch.carrier} · ${CarrierCodeMatcher.identifierType(raw, source)}. Bitte Nummer und Anbieter auf dem Etikett kontrollieren."
                candidateCarriers.size > 1 ->
                    "Mehrdeutige Formatkandidaten: ${candidateCarriers.joinToString(" / ")}. Bitte anhand des vollständigen Etiketts auswählen; die Nummer allein entscheidet nicht."
                candidateCarriers.size == 1 ->
                    "Formatkandidat: ${candidateCarriers.single()}. Das Format allein beweist den Anbieter nicht; bitte Etikettenkontext kontrollieren."
                else ->
                    "Kein eindeutig belegtes Format. Bitte Sendungsnummer und Anbieter anhand des Etiketts manuell prüfen."
            }
            reviewCode = normalized
            reviewCarrier = manualSelection
                ?: reviewDetectedCarrier.takeIf { it in providers }
                .orEmpty()
            reviewIdentifierType = CarrierCodeMatcher.identifierType(raw, source)
            reviewRawPayloadSha256 = if (source == "Manuelleingabe") "" else sha256Payload(raw)
            reviewSource = source
            reviewEditing = false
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
            val updatedParcel = previous.copy(
                code = normalized,
                carrier = editCarrier,
                identifierType = "MANUALLY_EDITED",
                symbology = "MANUAL",
                matrixVersion = CarrierCodeMatcher.MATRIX_VERSION,
                rawPayloadSha256 = ""
            )
            val updated = batch.map { if (it.id == editId) updatedParcel else it }
            try {
                saveBatch(updated)
                audit("SENDUNGSNUMMER_GEÄNDERT", updatedParcel, "Vorher: ${previous.code} / ${previous.carrier}; Matrix: ${updatedParcel.matrixVersion}; Kennung: MANUALLY_EDITED")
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
            val finalCarrier = reviewCarrier
            CarrierAssignmentRules.validateSelection(
                detectedCarrier = reviewDetectedCarrier.takeIf { it.isNotBlank() },
                selectedCarrier = finalCarrier,
                allowedCarriers = providers.toSet()
            )?.let {
                status = it
                reviewEditing = true
                return
            }
            val finalCode = ParcelCodeNormalizer.normalize(reviewCode)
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
            val newParcel = ParcelEntry(
                id = UUID.randomUUID().toString(),
                code = finalCode,
                carrier = finalCarrier,
                identifierType = reviewIdentifierType,
                symbology = reviewSource,
                matrixVersion = CarrierCodeMatcher.MATRIX_VERSION,
                rawPayloadSha256 = reviewRawPayloadSha256
            )
            val updated = batch + newParcel
            try {
                saveBatch(updated)
                audit(
                    "PAKET_HINZUGEFÜGT",
                    newParcel,
                    "$reviewSource bestätigt; Matrix ${newParcel.matrixVersion}; Typ ${newParcel.identifierType}; Symbologie ${newParcel.symbology}; Payload-SHA256 ${newParcel.rawPayloadSha256.ifBlank { "nicht vorhanden" }}"
                )
                batch = updated
                code = ""
                carrier = ""
                confirmed = false
                reviewVisible = false
                status = "Paket hinzugefügt · $finalCarrier. Nächstes Paket scannen."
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
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(
                        Modifier.fillMaxWidth()
                            .background(Forest, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text("TRAKUNA", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Gold)
                        Text("PAKETE SAMMELN", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Gold)
                        Text(
                            "Mehrere Pakete scannen. Gemeinsam prüfen. Mit deiner Bestätigung übergeben.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Gold
                        )
                    }
                    val pages = buildList {
                        add("START")
                        add("SENDUNGEN")
                        if (selectedHandoffReady) add("PORTAL")
                        if (incomingLabel != null) add("DRUCKEN")
                        add("MEHR")
                    }
                    Row(Modifier.fillMaxWidth().padding(horizontal = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        pages.forEach { page ->
                            val tint = if (activePage == page) Gold else SteelGray
                            Surface(onClick = { activePage = page }, modifier = Modifier.weight(1f), shape = RoundedCornerShape(10.dp),
                                color = if (activePage == page) Gold.copy(alpha = 0.14f) else Forest,
                                border = androidx.compose.foundation.BorderStroke(if (activePage == page) 2.dp else 1.dp, tint)) {
                                Text(when(page) { "SENDUNGEN" -> "LISTE"; "PORTAL" -> "PORTAL"; "DRUCKEN" -> "DRUCK"; else -> page },
                                    Modifier.padding(vertical = 12.dp), color = tint, fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                    if (activePage == "START") {
                    Button(onClick = {
                        try {
                            // Scan common parcel-label formats, including QR and 2D carrier codes.
                            // Carrier assignment remains conservative: unrecognized or ambiguous
                            // payloads are kept for manual partner selection.
                            val scannerOptions = GmsBarcodeScannerOptions.Builder()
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
                            GmsBarcodeScanning.getClient(this@MainActivity, scannerOptions).startScan()
                                .addOnSuccessListener { result ->
                                    val scanned = result.rawValue.orEmpty()
                                    val scanSource = when (result.format) {
                                        Barcode.FORMAT_CODE_128 -> "CODE_128"
                                        Barcode.FORMAT_CODE_39 -> "CODE_39"
                                        Barcode.FORMAT_QR_CODE -> "QR_CODE"
                                        Barcode.FORMAT_DATA_MATRIX -> "DATA_MATRIX"
                                        Barcode.FORMAT_PDF417 -> "PDF417"
                                        Barcode.FORMAT_AZTEC -> "AZTEC"
                                        else -> "UNKNOWN"
                                    }
                                    if (scanned.isNotBlank()) reviewParcel(scanned, source = scanSource)
                                    else status = "Kein Barcode gelesen."
                                }
                                .addOnFailureListener { status = "Scanner nicht verfügbar. Nummer manuell eingeben." }
                        } catch (_: Exception) { status = "Scanner nicht verfügbar. Nummer manuell eingeben." }
                    }, enabled = true,
                        modifier = Modifier.fillMaxWidth()
                            .background(Forest, RoundedCornerShape(12.dp)),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Gold)
                    ) {
                        Text("NÄCHSTES PAKET SCANNEN", fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(code, { code = it }, Modifier.fillMaxWidth(),
                        label = { Text("Paketnummer manuell eingeben") }, singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii))
                    ExposedDropdownMenuBox(expanded = menu, onExpandedChange = { menu = !menu }) {
                        OutlinedTextField(carrier.ifBlank { "Paketpartner auswählen" }, {}, Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                            readOnly = true, label = { Text("Zugehöriger Paketpartner") },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(menu) })
                        ExposedDropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            providers.forEach { p -> DropdownMenuItem(text = { Text(p) },
                                onClick = { carrier = p; menu = false }) }
                        }
                    }
                    OutlinedButton(onClick = { reviewParcel(code, carrier, "Manuelleingabe") }, enabled = code.isNotBlank(),
                        modifier = Modifier.fillMaxWidth()) { Text("MANUELL ZUR LISTE HINZUFÜGEN") }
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
                    OutlinedButton(onClick = {
                        val share = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "TRAKUNA – Paketliste")
                            putExtra(Intent.EXTRA_TEXT, exportHistory())
                        }
                        startActivity(Intent.createChooser(share, "Paketliste exportieren"))
                    }, modifier = Modifier.fillMaxWidth()) { Text("PAKETLISTE EXPORTIEREN") }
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
                        Text("${batch.size} Pakete", color = SteelGray, fontWeight = FontWeight.SemiBold)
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
                    } else {
                        LazyColumn(Modifier.height(260.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(visibleBatch, key = { it.id }) { item ->
                                Card(
                                    shape = RoundedCornerShape(10.dp),
                                    colors = CardDefaults.cardColors(containerColor = Panel),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, SteelGray)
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
                                            Text(item.carrier, style = MaterialTheme.typography.bodySmall, color = SteelGray)
                                        }
                                        TextButton(onClick = {
                                            editId = item.id
                                            editCode = item.code
                                            editCarrier = item.carrier
                                            editVisible = true
                                        }) { Text("Bearbeiten") }
                                        TextButton(onClick = {
                                            batch.firstOrNull { it.id == item.id }?.let { audit("PAKET_ENTFERNT", it) }
                                            batch = batch.filterNot { it.id == item.id }; saveBatch(batch); confirmed = false; selectedIds = selectedIds - item.id; selectedHandoffReady = false
                                        }) { Text("Entfernen") }
                                    }
                                }
                            }
                        }
                    }
                    }
                    if (selectedParcels.isNotEmpty() && activePage == "SENDUNGEN") {
                        Button(onClick = { selectedConfirmVisible = true }, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                            Text("AUFTRAG AUSFÜHREN · ${selectedParcels.size}", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (activePage == "PORTAL") {
                        Text("AUFTRAG ANBIETER ÜBERGEBEN", color = Gold, fontWeight = FontWeight.Bold)
                        Text("Sendungen sind nach Anbieter gruppiert. Öffne das passende Geschäftskundenportal; nach dem Etikettendownload kannst du es über Teilen an TRAKUNA zurückgeben.", color = TextMain)
                        if (selectedParcels.isEmpty()) {
                            Text("Keine Pakete ausgewählt.")
                            OutlinedButton(onClick = { activePage = "SENDUNGEN" }, modifier = Modifier.fillMaxWidth()) {
                                Text("ZURÜCK ZUR LISTE")
                            }
                        } else {
                            Text("${selectedParcels.size} Paket(e) · ${selectedParcels.map { it.carrier }.distinct().size} Anbieter", color = Gold)
                            ParcelBatchRules.groupByPartner(selectedParcels).forEach { (partner, parcels) ->
                                OutlinedButton(onClick = {
                                    val numbers = parcels.joinToString("\n") { it.code }
                                    parcels.forEach { audit("PARTNERÜBERGABE", it, "Nummer kopiert; Businessportal geöffnet") }
                                    val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("TRAKUNA – $partner", numbers))
                                    try {
                                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(PartnerPortalDirectory.urlFor(partner))))
                                        status = "${parcels.size} Nummer(n) für $partner kopiert. Geschäftskundenseite geöffnet – Nummern dort einfügen."
                                    } catch (_: Exception) {
                                        status = "${parcels.size} Nummer(n) kopiert; Geschäftskundenseite konnte nicht geöffnet werden."
                                    }
                                }, modifier = Modifier.fillMaxWidth()) {
                                    Text("${partner} · ${parcels.size} Paket(e) – Businessseite öffnen")
                                }
                            }
                            TextButton(onClick = { activePage = "SENDUNGEN" }) { Text("AUSWAHL BEARBEITEN") }
                        }
                    }
                    if (activePage == "DRUCKEN") {
                        OutlinedButton(onClick = { try { startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) } catch (_: Exception) { printMessage = "Druckdienste in Android-Einstellungen verwalten." } }, modifier = Modifier.fillMaxWidth()) { Text("DRUCKDIENSTE EINRICHTEN", color = ElectricBlue) }
                        if (printMessage.isNotBlank()) Text(printMessage, color = Copper)
                    }
                    if (activePage == "MEHR") { Text("TRAKUNA · LOKALE DATEN", color = Gold, fontWeight = FontWeight.Bold); Text("App-Version ${BuildConfig.VERSION_NAME} · Anbietermatrix ${BuildConfig.CARRIER_MATRIX_VERSION}", color = TextMuted, style = MaterialTheme.typography.bodySmall); Text("Paketdaten und Verlauf bleiben lokal auf diesem Gerät.", color = Copper) }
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
                                    Text("Die Übergabe erfolgt anschließend je Paketpartner einzeln.")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    selectedConfirmVisible = false
                                    selectedHandoffReady = true
                                    activePage = "PORTAL"
                                }) { Text("BESTÄTIGEN & WEITER") }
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
                        AlertDialog(
                            onDismissRequest = { reviewVisible = false },
                            title = { Text("SENDUNGSNUMMER PRÜFEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Vor dem Hinzufügen bitte die erkannte Sendungsnummer und den Paketpartner kontrollieren.")
                                    Text(reviewCandidateHint, color = Copper, style = MaterialTheme.typography.bodySmall)
                                    OutlinedTextField(
                                        value = reviewCode,
                                        onValueChange = { reviewCode = it },
                                        modifier = Modifier.fillMaxWidth(),
                                        label = { Text("Sendungsnummer") },
                                        singleLine = true,
                                        readOnly = !reviewEditing,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                                    )
                                    ExposedDropdownMenuBox(
                                        expanded = reviewMenu,
                                        onExpandedChange = { if (reviewEditing) reviewMenu = !reviewMenu }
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
                                            if (reviewEditing) providers.forEach { option ->
                                                DropdownMenuItem(
                                                    text = { Text(option) },
                                                    onClick = { reviewCarrier = option; reviewMenu = false }
                                                )
                                            }
                                        }
                                    }
                                    if (!reviewEditing) Text("Mit „Bearbeiten“ kannst du Nummer und Anbieter korrigieren.")
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    onClick = { confirmReviewedParcel() },
                                    enabled = reviewCode.isNotBlank() && reviewCarrier in providers
                                ) { Text("BESTÄTIGEN") }
                            },
                            dismissButton = {
                                Row {
                                    TextButton(onClick = {
                                        reviewEditing = true
                                    }) { Text("BEARBEITEN") }
                                    TextButton(onClick = {
                                        reviewVisible = false
                                        status = "Scan/Manuelleingabe abgebrochen. Nichts wurde hinzugefügt."
                                    }) { Text("ABBRECHEN") }
                                }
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