package at.trakuna.app

import android.app.Activity
import android.content.Intent
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.common.InputImage
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.ParcelFileDescriptor
import android.util.AtomicFile
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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

/** A barcode candidate with its center point normalized to the source image (0..1). */
internal data class MultiScanCandidate(
    val rawValue: String,
    val source: String,
    val centerX: Float?,
    val centerY: Float?,
    val carrierHint: String? = null,
    val carrierEvidence: String? = null
) {
    fun positionLabel(): String {
        if (centerX == null || centerY == null) return "Position unbekannt"
        val horizontal = when {
            centerX < 0.34f -> "links"
            centerX < 0.67f -> "mittig"
            else -> "rechts"
        }
        val vertical = when {
            centerY < 0.34f -> "oben"
            centerY < 0.67f -> "Mitte"
            else -> "unten"
        }
        return "$vertical · $horizontal (${(centerX * 100).toInt()}%, ${(centerY * 100).toInt()}%)"
    }
}

internal object MultiScanCandidateRules {
    fun ordered(candidates: List<MultiScanCandidate>): List<MultiScanCandidate> =
        candidates.sortedWith(
            compareBy<MultiScanCandidate> { it.centerY ?: Float.POSITIVE_INFINITY }
                .thenBy { it.centerX ?: Float.POSITIVE_INFINITY }
        )
}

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

object ParcelSearchRules {
    fun matches(parcel: ParcelEntry, rawQuery: String, warehouseLocation: String = ""): Boolean {
        if (rawQuery.isBlank()) return true
        val normalized = ParcelCodeNormalizer.normalize(rawQuery)
        if (normalized.isBlank()) return false
        return ParcelCodeNormalizer.normalize(parcel.code).contains(normalized, ignoreCase = true) ||
            parcel.carrier.contains(rawQuery.trim(), ignoreCase = true) ||
            warehouseLocation.contains(rawQuery.trim(), ignoreCase = true)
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
                normalizePdfToStandardSize(sourceFile).also { sourceFile.delete() }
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
            incomingLabelName = if (isPdf) "Partneretikett (PDF · 100 × 150 mm)" else "Partneretikett (Bild → PDF · 100 × 150 mm)"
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

    /**
     * Re-renders every page of an imported PDF onto the same 100 × 150 mm
     * target page. The source aspect ratio is preserved and centered; no
     * address, barcode or QR content is cropped or stretched.
     */
    private fun normalizePdfToStandardSize(source: File): File {
        val output = File(filesDir, "partner-label-${System.currentTimeMillis()}-normalized.pdf")
        val document = PdfDocument()
        try {
            val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor.use { parcelFileDescriptor ->
                PdfRenderer(parcelFileDescriptor).use { renderer ->
                    require(renderer.pageCount in 1..50) { "PDF-Seitenzahl nicht unterstützt." }
                    for (index in 0 until renderer.pageCount) {
                        renderer.openPage(index).use { sourcePage ->
                            val pixelScale = minOf(
                                (StandardLabelFormat.WIDTH_POINTS * StandardLabelFormat.RENDER_SCALE) / sourcePage.width,
                                (StandardLabelFormat.HEIGHT_POINTS * StandardLabelFormat.RENDER_SCALE) / sourcePage.height
                            )
                            val bitmapWidth = (sourcePage.width * pixelScale).toInt().coerceAtLeast(1)
                            val bitmapHeight = (sourcePage.height * pixelScale).toInt().coerceAtLeast(1)
                            val bitmap = android.graphics.Bitmap.createBitmap(
                                bitmapWidth,
                                bitmapHeight,
                                android.graphics.Bitmap.Config.ARGB_8888
                            )
                            try {
                                sourcePage.render(
                                    bitmap,
                                    null,
                                    null,
                                    PdfRenderer.Page.RENDER_MODE_FOR_PRINT
                                )
                                val fit = StandardLabelFormat.fit(
                                    sourcePage.width.toFloat(),
                                    sourcePage.height.toFloat()
                                ) ?: error("Ungültiges PDF-Seitenformat.")
                                val page = document.startPage(
                                    PdfDocument.PageInfo.Builder(
                                        StandardLabelFormat.WIDTH_POINTS,
                                        StandardLabelFormat.HEIGHT_POINTS,
                                        index + 1
                                    ).create()
                                )
                                page.canvas.drawColor(android.graphics.Color.WHITE)
                                page.canvas.drawBitmap(
                                    bitmap,
                                    null,
                                    RectF(
                                        fit.left,
                                        fit.top,
                                        fit.left + fit.width,
                                        fit.top + fit.height
                                    ),
                                    Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
                                )
                                document.finishPage(page)
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                }
            }
            FileOutputStream(output).use {
                document.writeTo(it)
                it.fd.sync()
            }
            require(output.isFile && output.length() > 0L) { "Normalisiertes PDF ist leer." }
            return output
        } catch (error: Exception) {
            output.delete()
            throw error
        } finally {
            document.close()
        }
    }

    /** Converts an image to the same 100 × 150 mm page used for PDF labels. */
    private fun imageToPdf(image: File): File {
        val bitmap = BitmapFactory.decodeFile(image.absolutePath) ?: error("Bild nicht lesbar")
        val document = PdfDocument()
        val output = File(filesDir, "partner-label-${System.currentTimeMillis()}.pdf")
        try {
            val page = document.startPage(
                PdfDocument.PageInfo.Builder(
                    StandardLabelFormat.WIDTH_POINTS,
                    StandardLabelFormat.HEIGHT_POINTS,
                    1
                ).create()
            )
            page.canvas.drawColor(android.graphics.Color.WHITE)
            val fit = StandardLabelFormat.fit(bitmap.width.toFloat(), bitmap.height.toFloat())
                ?: error("Ungültiges Etikettenbild.")
            page.canvas.drawBitmap(
                bitmap,
                null,
                RectF(
                    fit.left,
                    fit.top,
                    fit.left + fit.width,
                    fit.top + fit.height
                ),
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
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

    private fun readPdfPageCount(file: File?): Int? {
        if (file == null || !file.isFile || file.length() <= 0L) return null
        return runCatching {
            val descriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            descriptor.use { parcelFileDescriptor ->
                PdfRenderer(parcelFileDescriptor).use { renderer ->
                    renderer.pageCount.takeIf { it > 0 }
                }
            }
        }.getOrNull()
    }
    private fun printLabel(parcels: List<ParcelEntry>) {
        // V4 safety barrier: side-effect-free only; never invoke PrintManager.print().
        val file = incomingLabel
        val signature = ByteArray(5)
        val validPdf = runCatching {
            file != null && file.isFile && FileInputStream(file).use { it.read(signature) == 5 } &&
                signature.contentEquals("%PDF-".toByteArray(Charsets.US_ASCII))
        }.getOrDefault(false)
        val actualPdfPageCount = readPdfPageCount(file)
        val selectedCarrier = parcels.map { it.carrier }.distinct().singleOrNull()
        val report = PrintSimulation.evaluate(
            PrintSimulationInput(
                labelFilePresent = file?.isFile == true,
                labelFileNonEmpty = file?.isFile == true && file.length() > 0L,
                validPdfSignature = validPdf,
                selectedParcelCount = parcels.size,
                selectedCarrier = selectedCarrier,
                labelCarrier = null,
                exactlyOnePrinterSelected = false,
                printerServiceConfigured = false,
                printerConnectionVerified = false,
                labelPageCount = actualPdfPageCount,
                // Partner labels may use one page per parcel or multiple labels per sheet.
                // Do not assume one page equals one parcel without a verified provider format.
                expectedPageCount = null
            )
        )
        val summary = when (report.overallStatus) {
            SimulationStatus.PASS -> "SIMULATION BESTANDEN"
            SimulationStatus.FAIL -> "SIMULATION FEHLGESCHLAGEN"
            SimulationStatus.UNKNOWN -> "ERGEBNIS NICHT VOLLSTÄNDIG PRÜFBAR"
        }
        printMessage = "TRAKUNA 3.0 V4 · DRUCKTEST · $summary\n" + report.details.joinToString("\n")
        auditEvent("DRUCKSIMULATION", detail = summary)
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
        AtomicFile(warehouseFile()).openRead().bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.mapNotNull { line ->
                val parts = line.split('\t', limit = 4)
                if (parts.size != 4 || parts[0].isBlank() || parts[2] !in WarehouseRules.statuses) {
                    null
                } else {
                    val location = WarehouseRules.normalizeLocation(parts[1])
                    val updatedAt = parts[3].toLongOrNull() ?: return@mapNotNull null
                    WarehouseEntry(parts[0], location, parts[2], updatedAt)
                }
            }.associateBy { it.parcelId }
        }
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
        var scannerBusy by remember { mutableStateOf(false) }
        var multiScanCandidates by remember { mutableStateOf(emptyList<MultiScanCandidate>()) }
        var activeMultiScanCandidate by remember { mutableStateOf<MultiScanCandidate?>(null) }
        var multiScanQueue by remember { mutableStateOf(emptyList<MultiScanCandidate>()) }
        var multiScanDialogVisible by remember { mutableStateOf(false) }
        var multiScanBusy by remember { mutableStateOf(false) }
        val multiBarcodeOptions = remember {
            BarcodeScannerOptions.Builder().setBarcodeFormats(
                Barcode.FORMAT_CODE_128, Barcode.FORMAT_CODE_39,
                Barcode.FORMAT_QR_CODE, Barcode.FORMAT_DATA_MATRIX,
                Barcode.FORMAT_PDF417, Barcode.FORMAT_AZTEC
            ).build()
        }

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
        val visibleBatch = batch.filter { ParcelSearchRules.matches(it, searchQuery) }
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
            // V4 TEST ONLY: validate the exact business destination, but never
            // copy parcel data or launch a live portal/app from this build.
            val businessUrl = runCatching { PartnerPortalDirectory.urlFor(partner) }.getOrNull()
            val validGroup = parcels.isNotEmpty() &&
                partner in providers &&
                businessUrl?.startsWith("https://") == true &&
                parcels.all { it.carrier == partner && ParcelCodeNormalizer.normalize(it.code).isNotBlank() }
            if (!validGroup) {
                status = "Simulation abgebrochen: Paketdienst, Businessziel oder Sendungsgruppe ist nicht eindeutig."
                return false
            }
            parcels.forEach {
                audit("PORTAL_SIMULATION", it, "TESTMODUS – Businessziel geprüft; kein Portal geöffnet, keine Buchung übermittelt")
            }
            status = "TESTSIMULATION: Für ${parcels.size} Sendung(en) wäre die Geschäftskundenseite von $partner geöffnet worden: ${businessUrl.orEmpty()}. Keine Daten wurden übertragen; keine Buchung wurde ausgeführt."
            return true
        }

        fun reviewParcel(raw: String, explicitlySelectedCarrier: String = "", source: String = "Scan", multiCandidate: MultiScanCandidate? = null) {
            // Clear any previous review before validating the new scan. Otherwise
            // an invalid/ambiguous scan could leave stale provider state available
            // to the success callback and accidentally confirm the previous parcel.
            reviewVisible = false
            reviewCode = ""
            reviewCarrier = ""
            reviewSource = source
            activeMultiScanCandidate = multiCandidate
            // QR/DataMatrix labels can contain structured routing data and GS1
            // separators. Allow bounded payloads instead of rejecting valid long
            // Shop2Shop/2D codes at the old 160-character limit.
            if (raw.length > 4096 || raw.any { it.isISOControl() && it !in setOf('\u001D', '\n', '\r', '\t') }) {
                status = "Barcode-/QR-Payload ist ungültig oder größer als 4 KB."
                return
            }
            val payloadMatch = CarrierCodeMatcher.resolvePayload(raw, source)
            if (
                source != "Manuelleingabe" &&
                !CarrierCodeMatcher.isSupportedParcelLabel(raw, source, multiCandidate?.carrierHint)
            ) {
                status = "Kein gültiges Paketlabel erkannt. Produktcodes, fremde QR-Codes und unbekannte Barcodes werden ignoriert. Bitte den vollständigen Paketaufkleber scannen."
                return
            }
            // Unknown 2D payloads were already rejected by the parcel-label gate.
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

        fun openNextMultiScanCandidate() {
            var skipped = 0
            while (multiScanQueue.isNotEmpty()) {
                val nextCandidate = multiScanQueue.first()
                multiScanQueue = multiScanQueue.drop(1)
                reviewParcel(
                    nextCandidate.rawValue,
                    explicitlySelectedCarrier = nextCandidate.carrierHint.orEmpty(),
                    source = nextCandidate.source,
                    multiCandidate = nextCandidate
                )
                if (reviewVisible) {
                    if (skipped > 0) {
                        status = "$skipped nicht sicher prüfbare(r) Code(s) übersprungen. Der nächste lesbare Code wird einzeln geprüft."
                    } else {
                        status = "Nächster erkannter Code wird einzeln geprüft."
                    }
                    return
                }
                skipped++
            }
            if (skipped > 0) {
                status = "$skipped Code(s) konnten nicht sicher als Sendungsnummer geprüft werden. Bitte diese Codes am Etikett manuell kontrollieren."
            }
        }

        val cameraScannerLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            scannerBusy = false
            if (result.resultCode == Activity.RESULT_OK) {
                val data = result.data
                val scannerError = data?.getStringExtra(GoogleBarcodeScannerActivity.EXTRA_ERROR)
                if (!scannerError.isNullOrBlank()) {
                    status = scannerError
                    return@rememberLauncherForActivityResult
                }
                val rawValues = data?.getStringArrayListExtra(GoogleBarcodeScannerActivity.EXTRA_RAWS).orEmpty()
                val sources = data?.getStringArrayListExtra(GoogleBarcodeScannerActivity.EXTRA_SOURCES).orEmpty()
                val carriers = data?.getStringArrayListExtra(GoogleBarcodeScannerActivity.EXTRA_CARRIERS).orEmpty()
                val evidence = data?.getStringArrayListExtra(GoogleBarcodeScannerActivity.EXTRA_EVIDENCE).orEmpty()
                val centerXs = data?.getFloatArrayExtra(GoogleBarcodeScannerActivity.EXTRA_CENTER_XS)
                val centerYs = data?.getFloatArrayExtra(GoogleBarcodeScannerActivity.EXTRA_CENTER_YS)

                val found = rawValues.mapIndexedNotNull { index, raw ->
                    val source = sources.getOrNull(index) ?: return@mapIndexedNotNull null
                    val carrierHint = carriers.getOrNull(index)?.takeIf { it in providers }
                    if (!CarrierCodeMatcher.isSupportedParcelLabel(raw, source, carrierHint)) {
                        return@mapIndexedNotNull null
                    }
                    val x = centerXs?.getOrNull(index)?.takeIf { it.isFinite() && it in 0f..1f }
                    val y = centerYs?.getOrNull(index)?.takeIf { it.isFinite() && it in 0f..1f }
                    MultiScanCandidate(
                        raw, source, x, y, carrierHint,
                        evidence.getOrNull(index)?.takeIf { it.isNotBlank() }
                    )
                }.distinctBy { it.source + "|" + it.rawValue }

                val ordered = MultiScanCandidateRules.ordered(found)
                multiScanCandidates = ordered
                multiScanQueue = ordered
                if (ordered.isEmpty()) {
                    status = "Kein sicher zuordenbarer Paketlabel-Code erkannt. Bitte das vollständige Etikett ruhig halten oder die Sendungsnummer manuell eingeben."
                } else {
                    multiScanDialogVisible = true
                    val textHints = ordered.count { it.carrierEvidence == "Etikettentext" }
                    status = "${ordered.size} passende Sendungs-Code(s) erkannt. ${if (textHints > 0) "$textHints Anbieterhinweis(e) stammen aus dem räumlich zugeordneten Etikettentext." else "Die Zuordnung basiert auf dem erkannten Sendungscode."} Jeder Eintrag wird einzeln geprüft."
                }
            } else {
                status = "Scan abgebrochen. Du kannst die Nummer manuell eingeben oder erneut scannen."
            }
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
                openNextMultiScanCandidate()
                return
            }
            val newParcel = ParcelEntry(UUID.randomUUID().toString(), finalCode, finalCarrier)
            val updated = batch + newParcel
            try {
                saveBatch(updated)
                audit("PAKET_HINZUGEFÜGT", newParcel, "$reviewSource bestätigt")
                batch = updated
                // A scan confirmation only records the parcel locally.
                // Handoff selection remains a separate, explicit operator action.
                code = ""
                carrier = ""
                confirmed = false
                reviewVisible = false
                if (multiScanQueue.isNotEmpty()) {
                    openNextMultiScanCandidate()
                    if (reviewVisible) {
                        status = "Paket hinzugefügt · $finalCarrier. Der nächste erkannte Code wird jetzt einzeln geprüft (${multiScanQueue.size} danach noch offen)."
                    }
                } else {
                    status = "Paket hinzugefügt · $finalCarrier. Du kannst weiter scannen oder die Auswahl übergeben."
                }
            } catch (_: Exception) {
                status = "Sammelliste konnte nicht sicher gespeichert werden. Bitte erneut versuchen."
            }
        }

        val labelImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri == null) {
                status = "Etikettenauswahl abgebrochen."
            } else {
                multiScanBusy = true
                status = "Etikett wird lokal auf Sendungscodes und Anbieterhinweise untersucht …"
                try {
                    val image = InputImage.fromFilePath(this@MainActivity, uri)
                    val scanner = BarcodeScanning.getClient(multiBarcodeOptions)
                    val textRecognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

                    fun buildFoundCandidates(
                        barcodes: List<Barcode>,
                        textRegions: List<LabelOcrRegion>
                    ): List<MultiScanCandidate> = barcodes.mapNotNull { barcode ->
                        val value = barcode.rawValue ?: barcode.displayValue
                        if (value.isNullOrBlank()) return@mapNotNull null
                        val source = barcode.format.toSourceLabel()
                        val bounds = barcode.boundingBox
                        val normalizedBounds = bounds?.let {
                            NormalizedLabelRect.from(
                                it.left.toFloat(), it.top.toFloat(),
                                it.right.toFloat(), it.bottom.toFloat(),
                                image.width, image.height
                            )
                        }
                        val textCarrier = CarrierLabelTextEvidenceAnalyzer
                            .inferCarrier(normalizedBounds, textRegions)
                        if (!CarrierCodeMatcher.isSupportedParcelLabel(value, source, textCarrier)) {
                            return@mapNotNull null
                        }
                        val parsedCarrier = CarrierCodeMatcher.resolvePayload(value, source)?.carrier
                        val formatCarrier = CarrierCodeMatcher.suggest(value)
                        val hint = parsedCarrier ?: formatCarrier ?: textCarrier
                        val evidenceSource = when {
                            parsedCarrier != null -> "Sendungscode"
                            formatCarrier != null -> "Nummernformat"
                            textCarrier != null -> "Etikettentext"
                            else -> null
                        }
                        val centerX = bounds?.let { (it.exactCenterX() / image.width).coerceIn(0f, 1f) }
                        val centerY = bounds?.let { (it.exactCenterY() / image.height).coerceIn(0f, 1f) }
                        MultiScanCandidate(value, source, centerX, centerY, hint, evidenceSource)
                    }.distinctBy { it.source + "|" + it.rawValue }

                    fun publishCandidates(found: List<MultiScanCandidate>) {
                        val orderedFound = MultiScanCandidateRules.ordered(found)
                        multiScanCandidates = orderedFound
                        multiScanQueue = orderedFound
                        if (orderedFound.isEmpty()) {
                            status = "Kein sicher zuordenbarer Paketlabel-Code erkannt. Produkt-, Kunden-, Auftrags- und Retourencodes bleiben ausgeschlossen."
                        } else {
                            multiScanDialogVisible = true
                            val textHints = orderedFound.count { it.carrierEvidence == "Etikettentext" }
                            status = "${orderedFound.size} passende Sendungscode(s) erkannt. ${if (textHints > 0) "$textHints Anbieterhinweis(e) durch Etikettentext gestützt." else "Kein zusätzlicher OCR-Anbieterhinweis nötig."} Jeder Code wird einzeln geprüft."
                        }
                    }

                    scanner.process(image)
                        .addOnSuccessListener { barcodes ->
                            if (barcodes.isEmpty()) {
                                publishCandidates(emptyList())
                                multiScanBusy = false
                                scanner.close()
                                textRecognizer.close()
                            } else {
                                try {
                                    textRecognizer.process(image)
                                        .addOnSuccessListener { visionText ->
                                            val regions = visionText.textBlocks.mapNotNull { block ->
                                                val box = block.boundingBox ?: return@mapNotNull null
                                                val normalized = NormalizedLabelRect.from(
                                                    box.left.toFloat(), box.top.toFloat(),
                                                    box.right.toFloat(), box.bottom.toFloat(),
                                                    image.width, image.height
                                                ) ?: return@mapNotNull null
                                                LabelOcrRegion(block.text, normalized)
                                            }
                                            publishCandidates(buildFoundCandidates(barcodes, regions))
                                        }
                                        .addOnFailureListener {
                                            // OCR is optional: without it, only deterministic code parsing is accepted.
                                            publishCandidates(buildFoundCandidates(barcodes, emptyList()))
                                        }
                                        .addOnCompleteListener {
                                            multiScanBusy = false
                                            scanner.close()
                                            textRecognizer.close()
                                        }
                                } catch (_: Exception) {
                                    publishCandidates(buildFoundCandidates(barcodes, emptyList()))
                                    multiScanBusy = false
                                    scanner.close()
                                    textRecognizer.close()
                                }
                            }
                        }
                        .addOnFailureListener {
                            multiScanBusy = false
                            scanner.close()
                            textRecognizer.close()
                            status = "Etikett konnte nicht zuverlässig gelesen werden. Bitte ein schärferes Bild versuchen."
                        }
                } catch (_: Exception) {
                    multiScanBusy = false
                    status = "Bild konnte nicht geöffnet werden. Bitte ein anderes Etikettenfoto auswählen."
                }
            }
        }
        fun startBarcodeScan() {
            if (scannerBusy || multiScanBusy) return
            scannerBusy = true
            status = "Google Code Scanner wird geöffnet …"
            try {
                cameraScannerLauncher.launch(
                    Intent(this@MainActivity, GoogleBarcodeScannerActivity::class.java)
                )
            } catch (_: Exception) {
                scannerBusy = false
                status = "Google Code Scanner konnte nicht gestartet werden. Prüfe Google Play-Dienste oder gib die Nummer manuell ein."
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
                        Button(
                            onClick = { startBarcodeScan() },
                            enabled = !scannerBusy && !multiScanBusy,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)
                        ) {
                            Text(if (scannerBusy) "SCANNER WIRD GEÖFFNET …" else "BARCODE / QR-CODE SCANNEN", fontWeight = FontWeight.Bold)
                        }
                        Text("Paketlabel-Modus · Code 128/39 sowie carrier-geprüfte QR-, DataMatrix-, PDF417- und Aztec-Codes. Produktcodes und unbekannte Barcodes werden verworfen.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                        OutlinedButton(
                            onClick = { labelImagePicker.launch("image/*") },
                            enabled = !scannerBusy && !multiScanBusy,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(if (multiScanBusy) "ETIKETT WIRD ANALYSIERT …" else "ETIKETTENFOTO · CODES ERKENNEN")
                        }
                        Text("Mehrfachscan aus einem Etikettenfoto · zeigt erkannte Codes einzeln zur Prüfung. Data-Matrix: ML Kit erkennt pro Bild nur einen Code; mehrere Data-Matrix-Etiketten bitte einzeln fotografieren. Kein automatisches Übernehmen.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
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
                        Text("TEST ONLY: Wähle einen Paketdienst, um den Portalablauf nur zu simulieren. Es wird kein echtes Geschäftskundenportal geöffnet und kein Versandauftrag erstellt.", color = TextMain, style = MaterialTheme.typography.bodySmall)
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
                            status = "TESTSIMULATION: Das $labelCarrier-Geschäftskundenportal würde geöffnet. Es wurde kein Portal gestartet und kein Versandauftrag übermittelt."
                        }, enabled = labelCarrier in providers, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                            Text("PORTALABLAUF SIMULIEREN", fontWeight = FontWeight.Bold)
                        }
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("ETIKETT ZURÜCK IN TRAKUNA", color = Gold, fontWeight = FontWeight.SemiBold)
                                Text("Ein vorhandenes PDF oder Bild kann lokal über Android „Teilen → TRAKUNA“ für die Simulation importiert werden. Es wird nicht an einen Druckdienst übergeben.", color = TextMain, style = MaterialTheme.typography.bodySmall)
                                Text("Keine Live-Portalaktion, keine API-Aufrufe, keine Buchung und kein Druckauftrag in dieser Testversion.", color = Copper, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (activePage == "DRUCKEN") {
                    Button(
                        onClick = {
                            if (incomingLabel != null) {
                                if (selectedParcels.isNotEmpty()) printSelectionConfirmVisible = true
                                else printConfirmVisible = true
                            } else printMessage = "Bitte zuerst ein PDF-/Bildetikett aus dem Geschäftskundenportal importieren."
                        },
                        enabled = incomingLabel != null,
                        modifier = Modifier.fillMaxWidth().background(Gold, RoundedCornerShape(12.dp)),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Night)
                    ) { Text("DRUCKSIMULATION AUSFÜHREN", fontWeight = FontWeight.Bold) }
                    if (printMessage.isNotBlank()) Text(printMessage, color = Copper)
                    }
                    if (activePage == "MEHR") {
                    Text("EINSTELLUNGEN", color = Gold, fontWeight = FontWeight.Bold)
                    PrinterSetupSection()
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
                            ParcelSearchRules.matches(parcel, searchQuery, warehouseEntries[parcel.id]?.location.orEmpty())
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
                        Text("TEST ONLY: Der Portalablauf wird nur simuliert. Keine Sendungsnummer wird kopiert, kein Geschäftskundenportal geöffnet und keine Buchung ausgeführt.", color = TextMain)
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
                                        // TEST ONLY: the selected parcel group is used only as simulation input.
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
                    if (multiScanDialogVisible) {
                        AlertDialog(
                            onDismissRequest = { multiScanDialogVisible = false },
                            title = { Text("ALLE ERKANNTEN CODES") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("Alle erkannten Codes werden nacheinander einzeln geprüft. Jeder bestätigte Sendungscode wird als eigener Eintrag gespeichert. Kunden-, Auftrags- und Rücksende-QR-Codes bitte nicht als Sendungsnummer übernehmen.", style = MaterialTheme.typography.bodySmall, color = Copper)
                                    LazyColumn(modifier = Modifier.heightIn(max = 300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        items(multiScanCandidates) { candidate ->
                                            Card(colors = CardDefaults.cardColors(containerColor = Panel)) {
                                                Column(Modifier.fillMaxWidth().padding(10.dp)) {
                                                    Text("${candidate.source} · ${candidate.positionLabel()}", style = MaterialTheme.typography.labelSmall, color = Gold)
                                                    candidate.carrierHint?.let { hint ->
                                                        Text(
                                                            "Anbieterhinweis: $hint ${candidate.carrierEvidence.orEmpty()}",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = Copper
                                                        )
                                                    }
                                                    Text(candidate.rawValue, style = MaterialTheme.typography.bodyMedium, color = TextMain)
                                                }
                                            }
                                        }
                                    }
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    multiScanDialogVisible = false
                                    if (multiScanQueue.isNotEmpty()) {
                                        openNextMultiScanCandidate()
                                        if (reviewVisible) {
                                            status = "Erster lesbarer Code aus ${multiScanCandidates.size} erkannten Codes einzeln zur Prüfung geöffnet. Nach Übernahme oder Überspringen folgt automatisch der nächste."
                                        }
                                    }
                                }) { Text("ALLE EINZELN PRÜFEN") }
                            },
                            dismissButton = {
                                TextButton(onClick = { multiScanDialogVisible = false; multiScanQueue = emptyList() }) { Text("ABBRECHEN") }
                            }
                        )
                    }
                    if (reviewVisible) {
                        val isTwoDimensionalReview = reviewSource in setOf("QR-Code", "DataMatrix", "PDF417", "Aztec")
                        val candidateCarriers = if (isTwoDimensionalReview) emptySet() else CarrierCodeMatcher.candidates(reviewCode)
                        val orderedCandidates = providers.filter { it in candidateCarriers }.sortedBy { if (it == "GLS") 0 else 1 }
                        val providerOptions = orderedCandidates + providers.filterNot { it in orderedCandidates }
                        AlertDialog(
                            onDismissRequest = {
                                reviewVisible = false
                                multiScanQueue = emptyList()
                            },
                            title = { Text("SENDUNGSNUMMER PRÜFEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Noch nicht übernommen. Prüfe die Sendungsnummer Zeichen für Zeichen und vergleiche den Paketpartner mit dem Etikett. Erst mit „ÜBERNEHMEN“ wird der Eintrag lokal gespeichert. Es wird nichts automatisch weitergeleitet oder an ein Portal gesendet.")
                                    Text(
                                        "Erkannt als: $reviewSource",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
                                    activeMultiScanCandidate?.let { candidate ->
                                        Text(
                                            "Position auf dem Etikett: ${candidate.positionLabel()}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Gold
                                        )
                                        candidate.carrierHint?.let { hint ->
                                            Text(
                                                "Anbieterhinweis: $hint (${candidate.carrierEvidence ?: "Prüfung erforderlich"}). Bitte trotzdem mit dem vollständigen Etikett vergleichen.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Copper
                                            )
                                        }
                                    }
                                    if (isTwoDimensionalReview) {
                                        Text(
                                            "Paketdienstbezogener 2D-Code erkannt. Prüfe die extrahierte Sendungsnummer und vergleiche den Paketpartner mit dem vollständigen Etikett.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Copper
                                        )
                                    }
                                    if (reviewCarrier.isBlank() && orderedCandidates.size > 1) {
                                        Text(
                                            "Mehrdeutiges Nummernformat. Mögliche Anbieter: ${orderedCandidates.joinToString(", ")}. Bitte den Anbieter anhand des Paketlabels auswählen.",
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
                                ) { Text("ÜBERNEHMEN") }
                            },
                            dismissButton = {
                                Row {
                                    if (multiScanQueue.isNotEmpty()) {
                                        TextButton(onClick = {
                                            reviewVisible = false
                                            openNextMultiScanCandidate()
                                        }) { Text("ÜBERSPRINGEN") }
                                    }
                                    TextButton(onClick = {
                                        reviewVisible = false
                                        multiScanQueue = emptyList()
                                        status = "Scan/Manuelleingabe abgebrochen. Nichts wurde hinzugefügt."
                                    }) { Text("REST ABBRECHEN") }
                                }
                            }
                        )
                    }
                    if (printSelectionConfirmVisible) {
                        AlertDialog(
                            onDismissRequest = { printSelectionConfirmVisible = false },
                            title = { Text("ETIKETTENDRUCK BESTÄTIGEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${selectedParcels.size} Paket(e) sind ausgewählt. TEST ONLY: Es wird kein Druckauftrag gesendet. Die Simulation prüft nur die verfügbaren Testdaten:")
                                    selectedParcels.forEach { parcel ->
                                        Text("${parcel.code} · ${parcel.carrier}", style = MaterialTheme.typography.bodySmall)
                                    }
                                    Text("Importiertes Etikett: $incomingLabelName")
                                    Text("Anbieter: ${selectedParcels.map { it.carrier }.distinct().singleOrNull() ?: "nicht eindeutig"}")
                                    Text("Bitte prüfen, ob das importierte Etikett zum Anbieter und zur Auswahl gehört. TRAKUNA kann die Zuordnung des PDF-Inhalts noch nicht automatisch beweisen.")
                                    Text("Das Etikett wurde für den Test auf ca. 100 × 150 mm normalisiert. Es wird kein Drucker angesprochen.")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    printSelectionConfirmVisible = false
                                    selectedParcels.forEach { parcel ->
                                        audit("DRUCKAUSWAHL_BESTÄTIGT", parcel, "Ausgewählte Sendung; gemeinsames Dokument: $incomingLabelName")
                                    }
                                    printLabel(selectedParcels)
                                }) { Text("DRUCKSIMULATION AUSFÜHREN") }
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
                            title = { Text("ETIKETTENDRUCK BESTÄTIGEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {                                    Text("TEST ONLY: Es wird kein Netzwerkdrucker angesprochen und kein Druckauftrag gesendet. Es läuft ausschließlich eine lokale Simulation.")
                                    Text(incomingLabelName, fontWeight = FontWeight.SemiBold)
                                    Text("Bitte selbst prüfen, ob das PDF zum gewünschten Paketdienst gehört. Die Anbieterzuordnung des PDF-Inhalts wird noch nicht automatisch erkannt.")
                                    Text("Ein realer Drucker, eine Verbindung und ein physischer Ausdruck werden in diesem Testbuild nicht geprüft.")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = {
                                    printConfirmVisible = false
                                    printLabel(selectedParcels)
                                }) { Text("DRUCKSIMULATION AUSFÜHREN") }
                            },
                            dismissButton = {
                                Row {
                                    TextButton(onClick = {
                                        printConfirmVisible = false
                                        status = "Druckvorgang abgebrochen. Es wurde nichts gesendet."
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

private fun Int.toSourceLabel(): String = when (this) {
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
