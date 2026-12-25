package at.trakuna.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.print.PrintAttributes
import android.print.PrintManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.os.ParcelFileDescriptor
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.camera.core.ExperimentalGetImage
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
import androidx.compose.ui.graphics.asImageBitmap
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
private val providers = listOf("Hermes", "DPD", "GLS", "UPS", "DHL", "FedEx")
// Retain historical Post entries already saved by older beta builds, but never offer Post for new records or portal actions.
private val legacyStoredProviders = setOf("Österreichische Post")
private const val MAX_PARTNER_LABEL_BYTES = 20 * 1024 * 1024
private const val MAX_PARTNER_LABEL_ARCHIVE_BYTES = 250 * 1024 * 1024L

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
            .joinToString("\t") { it.replace("\t", " ").replace("\n", " ").replace("\r", " ") }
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
    private var partnerLabelRecords by mutableStateOf<List<PartnerLabelRecord>>(emptyList())
    private var activeLabelRecordId by mutableStateOf<String?>(null)
    private val betaVault by lazy { BetaEncryptedVault(applicationContext) }
    private var vaultError by mutableStateOf<String?>(null)

    @OptIn(ExperimentalGetImage::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val savedLabel = getSharedPreferences("trakuna-print", MODE_PRIVATE)
            .getString("incoming-label-path", null)?.let(::File)
        if (savedLabel?.isFile == true) {
            incomingLabel = savedLabel
            incomingLabelName = getSharedPreferences("trakuna-print", MODE_PRIVATE)
                .getString("incoming-label-name", "Partneretikett (gespeichert)") ?: "Partneretikett (gespeichert)"
        }
        betaVault.initialize()
        vaultError = betaVault.storageError()
        restorePartnerLabelArchive()
        receivePartnerPrintJob(intent)
        setContent { BatchScanScreen() }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receivePartnerPrintJob(intent)
    }

    private fun restorePartnerLabelArchive() {
        partnerLabelRecords = runCatching { betaVault.loadPartnerLabels() }.getOrElse {
            vaultError = betaVault.storageError() ?: "Etikettenarchiv ist nicht lesbar."
            emptyList()
        }
        val preferences = getSharedPreferences("trakuna-print", MODE_PRIVATE)
        val legacyPath = preferences.getString("incoming-label-path", null)
        val legacyFile = legacyPath?.let(::File)
        if (legacyFile?.isFile == true && legacyFile.parentFile == filesDir &&
            partnerLabelRecords.none { it.fileName == legacyFile.name }) {
            val pages = readPdfPageCount(legacyFile)
            val digest = runCatching { PartnerLabelPdfIntegrity.digest(PartnerLabelPdfIntegrity.readVerified(legacyFile)) }.getOrNull()
            if (pages != null && pages in 1..100 && digest != null) {
                val legacyId = "legacy-${legacyFile.nameWithoutExtension.removePrefix("partner-label-")}"
                val legacy = PartnerLabelRecord(
                    id = legacyId,
                    fileName = legacyFile.name,
                    displayName = preferences.getString("incoming-label-name", "Herstelleretikett (Original-PDF)")
                        ?: "Herstelleretikett (Original-PDF)",
                    pageCount = pages,
                    importedAt = legacyFile.lastModified().takeIf { it > 0L } ?: System.currentTimeMillis(),
                    contentSha256 = digest
                )
                runCatching { betaVault.savePartnerLabels(partnerLabelRecords + legacy) }
                    .onSuccess { partnerLabelRecords = partnerLabelRecords + legacy }
                    .onFailure { vaultError = betaVault.storageError() ?: "Vorhandenes Etikett konnte nicht ins Archiv übernommen werden." }
            }
        }
        val preferredId = preferences.getString("incoming-label-id", null)
        val selected = partnerLabelRecords.firstOrNull { it.id == preferredId }
            ?: partnerLabelRecords.lastOrNull()
        activeLabelRecordId = selected?.id
        incomingLabel = selected?.let { File(filesDir, it.fileName) }?.takeIf { it.isFile }
        incomingLabelName = selected?.displayName.orEmpty()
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
        var archivedCommitted = false
        try {
            val mime = (intent.type ?: contentResolver.getType(uri).orEmpty()).substringBefore(';').trim().lowercase(Locale.ROOT)
            val isPdf = mime == "application/pdf"
            require(isPdf) { "Bitte das Original-PDF direkt im Herstellerportal herunterladen. Bildkonvertierung ist deaktiviert, damit das Etikettenformat unverändert bleibt." }

            val labelId = UUID.randomUUID().toString()
            val sourceFile = File(filesDir, "partner-label-$labelId.pdf")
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

            val signature = ByteArray(5)
            val count = FileInputStream(sourceFile).use { it.read(signature) }
            require(count == 5 && signature.contentEquals("%PDF-".toByteArray(Charsets.US_ASCII))) {
                "PDF-Signatur ungültig."
            }
            val archivedBytes = partnerLabelRecords.sumOf { record ->
                File(filesDir, record.fileName).takeIf { it.isFile }?.length() ?: 0L
            }
            require(archivedBytes + sourceFile.length() <= MAX_PARTNER_LABEL_ARCHIVE_BYTES) {
                "Etikettenarchiv ist voll (maximal 250 MB). Vorhandene Originale bleiben erhalten."
            }
            val pageCount = readPdfPageCount(sourceFile)
                ?: throw IllegalArgumentException("Hersteller-PDF enthält keine lesbaren Seiten.")
            require(pageCount in 1..100) { "PDF-Seitenzahl überschreitet die sichere Archivgrenze." }
            val prepared = sourceFile
            val record = PartnerLabelRecord(
                id = labelId,
                fileName = prepared.name,
                displayName = "Herstelleretikett (Original-PDF)",
                pageCount = pageCount,
                importedAt = System.currentTimeMillis(),
                contentSha256 = PartnerLabelPdfIntegrity.digest(PartnerLabelPdfIntegrity.readVerified(prepared))
            )
            PartnerLabelArchiveRules.validateRecord(record)
            val updatedArchive = partnerLabelRecords + record
            betaVault.savePartnerLabels(updatedArchive)
            archivedCommitted = true
            partnerLabelRecords = updatedArchive
            activeLabelRecordId = record.id
            incomingLabel = prepared
            incomingLabelName = record.displayName
            getSharedPreferences("trakuna-print", MODE_PRIVATE).edit()
                .putString("incoming-label-path", prepared.absolutePath)
                .putString("incoming-label-name", incomingLabelName)
                .putString("incoming-label-id", record.id)
                .apply()
            auditEvent("ETIKETT_IMPORTIERT", detail = "$incomingLabelName · $pageCount Seite(n) · Original archiviert")
            printMessage = "Original-PDF sicher archiviert ($pageCount Seite(n)). Bitte die Seiten manuell den Sendungen zuordnen."
            returnedLabel = true
        } catch (_: Exception) {
            if (!archivedCommitted) source?.delete()
            printMessage = "Etikett abgewiesen. Bitte ein gültiges Hersteller-Original-PDF bis 20 MB übergeben."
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
    /** Renders exactly one page in app memory; no PDF content is sent to any service. */
    private fun previewLabelPage(record: PartnerLabelRecord, pageIndex: Int, expectedDigest: String): Bitmap? =
        runCatching {
            val file = File(filesDir, record.fileName)
            PartnerLabelPdfIntegrity.readVerified(file, expectedDigest)
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    require(renderer.pageCount == record.pageCount && pageIndex in 0 until renderer.pageCount)
                    renderer.openPage(pageIndex).use { page ->
                        val scale = minOf(3.0f, 1200.0f / maxOf(page.width, page.height))
                        val bitmap = Bitmap.createBitmap(
                            (page.width * scale).toInt().coerceAtLeast(1),
                            (page.height * scale).toInt().coerceAtLeast(1),
                            Bitmap.Config.ARGB_8888
                        )
                        bitmap.eraseColor(android.graphics.Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            }
        }.getOrNull()

    private fun printLabel(record: PartnerLabelRecord, parcels: List<ParcelEntry>) {
        val file = File(filesDir, record.fileName)
        if (!file.isFile || file.length() <= 0L) {
            printMessage = "Das archivierte Original-PDF fehlt. Der Druck wurde nicht gestartet."
            auditEvent("DRUCKAUFTRAG_ABGEWIESEN", detail = "Archivdatei fehlt")
            return
        }
        val currentParcels = runCatching {
            val byId = betaVault.loadBatch().associateBy { it.id }
            record.pageParcelIds.mapNotNull(byId::get)
        }.getOrNull()
        if (currentParcels == null || !PartnerLabelArchiveRules.readyToPrint(record, currentParcels) ||
            !PartnerLabelArchiveRules.readyToPrint(record, parcels)) {
            printMessage = "Druck gesperrt: Sendungsnummer, Paketdienst oder Zuordnung hat sich geändert. Bitte jede Seite erneut prüfen."
            auditEvent("DRUCKAUFTRAG_ABGEWIESEN", detail = "Seitenzuordnung unvollständig oder inkonsistent")
            return
        }
        val digest = record.contentSha256 ?: return
        val validPdf = runCatching { PartnerLabelPdfIntegrity.readVerified(file, digest); true }.getOrDefault(false)
        val pageCount = readPdfPageCount(file)
        if (!validPdf || pageCount == null || pageCount != record.pageCount) {
            printMessage = "Original-PDF fehlt, wurde verändert oder die Seitenzahl stimmt nicht. Druck wurde gesperrt."
            auditEvent("DRUCKAUFTRAG_ABGEWIESEN", detail = "PDF-Prüfung fehlgeschlagen")
            return
        }
        val selectedCarrier = parcels.map { it.carrier }.distinct().singleOrNull()
        if (selectedCarrier == null) {
            printMessage = "Druck gesperrt: Ein Hersteller-PDF darf nur Sendungen eines Paketdienstes enthalten."
            return
        }
        try {
            val printManager = getSystemService(PRINT_SERVICE) as PrintManager
            printManager.print(
                "TRAKUNA Beta · $selectedCarrier · $pageCount Seite(n)",
                PartnerLabelPrintAdapter(file, digest, record.pageCount),
                PrintAttributes.Builder().build()
            )
            printMessage = "Druckdialog geöffnet. " + CarrierLabelFormatRules.handoffNote(selectedCarrier) + " Das archivierte Hersteller-PDF wird unverändert übergeben."
            auditEvent("DRUCKAUFTRAG_AN_ANDROID_UEBERGEBEN", detail = "$selectedCarrier · $pageCount PDF-Seite(n) · ${record.id}")
        } catch (_: Exception) {
            printMessage = "Android-Druckdienst konnte nicht geöffnet werden. Prüfe den installierten Druckdienst."
            auditEvent("DRUCKAUFTRAG_FEHLGESCHLAGEN", detail = "Android Print Framework nicht verfügbar")
        }
    }

    private fun auditEvent(action: String, id: String = "", carrier: String = "", detail: String = "") {
        // Tracking numbers must never be persisted in the encrypted audit history.
        val row = listOf(System.currentTimeMillis().toString(), action, id, "", carrier, detail)
            .joinToString("\t") { it.replace("\t", " ").replace("\n", " ") }
        runCatching { betaVault.appendAudit(row) }
            .onFailure {
                betaVault.storageError()?.let { storageProblem -> vaultError = storageProblem }
            }
    }

    private fun audit(action: String, parcel: ParcelEntry, detail: String = "") =
        auditEvent(action, parcel.id, parcel.carrier, detail)

    private fun exportHistory(): String {
        val lines = try {
            betaVault.loadAuditLines()
        } catch (_: Exception) {
            betaVault.storageError()?.let { storageProblem -> vaultError = storageProblem }
            return "TRAKUNA – Verlauf gesperrt. Es wurden keine Daten exportiert."
        }
        if (lines.isEmpty()) return "Noch keine Ereignisse protokolliert."
        val dateFormat = java.text.SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.GERMANY)
        val labels = mapOf(
            "PAKET_HINZUGEFÜGT" to "Paket zur Liste hinzugefügt",
            "PARTNER_GEÄNDERT" to "Paketpartner geändert",
            "SENDUNGSNUMMER_GEÄNDERT" to "Sendungsnummer/Paketpartner bearbeitet",
            "PAKET_ENTFERNT" to "Paket aus Liste entfernt",
            "PARTNERÜBERGABE" to "Geschäftskundenportal geöffnet / Nummer kopiert",
            "PARTNER_WARTESCHLANGE_GESTARTET" to "Partnerwarteschlange vorbereitet",
            "PARTNER_NUMMER_IN_ZWISCHENABLAGE" to "Sendungsnummer in Zwischenablage kopiert",
            "PARTNER_NUMMER_ERNEUT_KOPIERT" to "Sendungsnummer erneut kopiert",
            "SENDUNGSNUMMER_IN_ZWISCHENABLAGE" to "Sendungsnummer auf Tastendruck kopiert",
            "LISTE_GELEERT" to "Sendung aus Liste entfernt",
            "ETIKETT_IMPORTIERT" to "Etikett importiert",
            "DRUCKAUFTRAG_GESTARTET" to "Druckauftrag gestartet",
            "DRUCKAUFTRAG_AN_ANDROID_UEBERGEBEN" to "Datei an Android-Druckdienst übergeben",
            "DRUCKAUFTRAG_FEHLGESCHLAGEN" to "Übergabe an Druckdienst fehlgeschlagen"
        )
        val rows = lines.mapNotNull { line ->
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
        return "TRAKUNA – Arbeitsverlauf\nExportiert: ${dateFormat.format(java.util.Date())}\n\n" +
            if (rows.isEmpty()) "Keine lesbaren Ereignisse vorhanden." else rows.joinToString("\n\n")
    }

    private fun loadWarehouse(): Map<String, WarehouseEntry> = try {
        betaVault.loadWarehouse()
    } catch (_: Exception) {
        vaultError = betaVault.storageError()
            ?: "Geschützter Lagerbestand ist nicht lesbar."
        emptyMap()
    }

    @Synchronized
    private fun saveWarehouse(entries: Map<String, WarehouseEntry>) {
        try {
            betaVault.saveWarehouse(entries)
        } catch (error: Exception) {
            betaVault.storageError()?.let { storageProblem -> vaultError = storageProblem }
            throw error
        }
    }

    private fun loadBatch(): List<ParcelEntry> = try {
        betaVault.loadBatch()
    } catch (_: Exception) {
        vaultError = betaVault.storageError()
            ?: "Geschützter Paketbestand ist nicht lesbar."
        emptyList()
    }

    @Synchronized
    private fun saveBatch(entries: List<ParcelEntry>) {
        try {
            betaVault.saveBatch(entries)
        } catch (error: Exception) {
            betaVault.storageError()?.let { storageProblem -> vaultError = storageProblem }
            throw error
        }
    }

    private fun loadHandoverQueue(): List<PartnerHandoverRecord> = try {
        betaVault.loadHandoverQueue()
    } catch (_: Exception) {
        vaultError = betaVault.storageError() ?: "Partnerwarteschlange ist nicht lesbar."
        emptyList()
    }

    @Synchronized
    private fun saveHandoverQueue(entries: List<PartnerHandoverRecord>) {
        try {
            betaVault.saveHandoverQueue(entries)
        } catch (error: Exception) {
            betaVault.storageError()?.let { storageProblem -> vaultError = storageProblem }
            throw error
        }
    }

    @androidx.annotation.OptIn(markerClass = [ExperimentalGetImage::class])
    @Composable
    private fun BatchScanScreen() {
        var batch by remember { mutableStateOf(loadBatch()) }
        var handoverQueue by remember { mutableStateOf(loadHandoverQueue()) }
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
        var continuousScanEnabled by remember { mutableStateOf(false) }
        var scanNextAfterSave by remember { mutableStateOf(false) }
        var liveScannerVisible by remember { mutableStateOf(false) }
        var liveScannerPaused by remember { mutableStateOf(false) }
        var liveScannerResumeToken by remember { mutableIntStateOf(0) }
        var reviewMenu by remember { mutableStateOf(false) }
        var printConfirmVisible by remember { mutableStateOf(false) }
        var printTargetLabelId by remember { mutableStateOf<String?>(null) }
        var mappingLabelId by remember { mutableStateOf<String?>(null) }
        var mappingAssignments by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
        var mappingMenuPage by remember { mutableIntStateOf(-1) }
        var mappingPreviewPage by remember { mutableIntStateOf(-1) }
        var mappingVerifiedPages by remember { mutableStateOf<Map<Int, PartnerLabelParcelIdentity>>(emptyMap()) }
        var mappingDigest by remember { mutableStateOf<String?>(null) }
        var searchQuery by remember { mutableStateOf("") }
        var warehouseEntries by remember { mutableStateOf(loadWarehouse()) }
        var warehouseEnabled by remember {
            mutableStateOf(runCatching { betaVault.isWarehouseEnabled() }.getOrElse {
                vaultError = betaVault.storageError()
                    ?: "Lager-Einstellung ist nicht lesbar."
                false
            })
        }
        var warehouseEditParcel by remember { mutableStateOf<ParcelEntry?>(null) }
        var warehouseLocation by remember { mutableStateOf("") }
        var warehouseStatus by remember { mutableStateOf("EINGELAGERT") }
        var warehouseStatusMenu by remember { mutableStateOf(false) }
        var selectedIds by remember { mutableStateOf(setOf<String>()) }
        var openedPortalPartners by remember { mutableStateOf(setOf<String>()) }
        // Clipboard handoff is deliberately user-triggered and advances one parcel at a time.
        var activePage by remember { mutableStateOf("START") }
        var selectedConfirmVisible by remember { mutableStateOf(false) }
        var editVisible by remember { mutableStateOf(false) }
        var editId by remember { mutableStateOf("") }
        var editCode by remember { mutableStateOf("") }
        var editCarrier by remember { mutableStateOf("") }
        var editMenu by remember { mutableStateOf(false) }
        val selectedParcels = batch.filter { it.id in selectedIds }
        fun saveLabelPageAssignment(record: PartnerLabelRecord, pageParcelIds: List<String>): Boolean {
            val result = runCatching {
                val digest = requireNotNull(mappingDigest)
                require(mappingVerifiedPages.keys == (0 until record.pageCount).toSet())
                PartnerLabelPdfIntegrity.readVerified(File(filesDir, record.fileName), digest)
                val current = betaVault.loadBatch().associateBy { it.id }
                val parcelsInPageOrder = pageParcelIds.map { id -> requireNotNull(current[id]) }
                require(parcelsInPageOrder.map { PartnerLabelParcelIdentity.from(it) } ==
                    (0 until record.pageCount).map { mappingVerifiedPages[it] }) { "Sendung wurde nach Prüfung geändert." }
                val updated = PartnerLabelArchiveRules.bindPages(partnerLabelRecords, record.id, parcelsInPageOrder, digest)
                betaVault.savePartnerLabels(updated)
                updated
            }
            result.onSuccess { updated ->
                partnerLabelRecords = updated
                auditEvent("ETIKETT_SEITEN_ZUGEORDNET", detail = "${record.pageCount} Seite(n) manuell zugeordnet · ${record.id}")
                printMessage = "Seitenzuordnung gespeichert. Das Hersteller-PDF bleibt unverändert."
            }.onFailure {
                printMessage = "Zuordnung konnte nicht sicher gespeichert werden. Original und bisherige Zuordnung bleiben erhalten."
            }
            return result.isSuccess
        }
        val mappingRecord = partnerLabelRecords.firstOrNull { it.id == mappingLabelId }
        val printTargetRecord = partnerLabelRecords.firstOrNull { it.id == printTargetLabelId }
        val printTargetParcels = printTargetRecord?.pageParcelIds
            ?.mapNotNull { parcelId -> batch.firstOrNull { it.id == parcelId } }
            .orEmpty()
        val visibleBatch = batch.filter { ParcelSearchRules.matches(it, searchQuery) }
        val groupedVisibleBatch = visibleBatch
            .groupBy { it.carrier }
            .toSortedMap(compareBy { partner -> providers.indexOf(partner).let { if (it < 0) Int.MAX_VALUE else it } })
            .mapValues { (_, parcels) -> parcels.sortedBy { it.code } }
        val handoverParcelById = batch.associateBy { it.id }
        val handoverGroups = handoverQueue.mapNotNull { record ->
            handoverParcelById[record.parcelId]?.let { record to it }
        }.groupBy { it.second.carrier }
            .toSortedMap(compareBy { partner -> providers.indexOf(partner).let { if (it < 0) Int.MAX_VALUE else it } })

        LaunchedEffect(returnedLabel) {
            if (returnedLabel) {
                activePage = "DRUCKEN"
                returnedLabel = false
            }
        }

        fun openProviderPortal(partner: String, parcels: List<ParcelEntry>): Boolean {
            if (parcels.isEmpty() || partner !in providers) {
                status = "Portalübergabe abgebrochen: Paketdienst oder Sendung ist ungültig."
                return false
            }
            val portalUrl = ProviderPortalUrls.urlFor(partner)
            if (portalUrl == null) {
                status = "Kein verifiziertes Geschäftskundenportal für $partner hinterlegt."
                return false
            }
            return try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl)))
                openedPortalPartners = openedPortalPartners + partner
                parcels.forEach { audit("PARTNERPORTAL_GEÖFFNET", it, "Offizielles Geschäftskundenportal: $partner") }
                status = "$partner-Geschäftskundenportal geöffnet. Melde dich dort mit deinem Anbieter-Konto an und bearbeite den offenen Vorgang manuell."
                true
            } catch (_: Exception) {
                status = "Das Geschäftskundenportal von $partner konnte nicht geöffnet werden."
                false
            }
        }

        fun startHandoverQueue() {
            if (selectedParcels.isEmpty()) {
                status = "Bitte zuerst Sendungen auswählen."
                return
            }
            val updated = runCatching { PartnerHandoverRules.enqueue(handoverQueue, selectedParcels) }
                .getOrElse {
                    status = "Partnerwarteschlange konnte nicht vorbereitet werden."
                    return
                }
            runCatching { saveHandoverQueue(updated) }
                .onSuccess {
                    handoverQueue = updated
                    selectedIds = emptySet()
                    selectedConfirmVisible = false
                    activePage = "HANDOVER"
                    status = "Partnerwarteschlange sicher gespeichert. Keine Sendung ist abgeschlossen; jede wartet auf eine echte Partner-Systembestätigung."
                    auditEvent("PARTNER_WARTESCHLANGE_GESTARTET", detail = "${selectedParcels.size} Sendung(en)")
                }
                .onFailure {
                    status = "Partnerwarteschlange konnte nicht sicher gespeichert werden. Die Sendungen bleiben unverändert."
                }
        }

        fun copyNextForPartner(
            partner: String,
            reopenPortal: Boolean = false,
            partnerParcels: List<ParcelEntry> = emptyList()
        ) {
            val next = PartnerHandoverRules.nextReady(handoverQueue, batch, partner)
            if (next == null) {
                status = "Für $partner ist keine weitere Nummer zum Kopieren bereit. Offene Bestätigungen bleiben gespeichert."
                return
            }
            val parcel = batch.firstOrNull { it.id == next.parcelId }
            if (parcel == null) {
                status = "Sendung fehlt im geschützten Bestand. Übergabe wurde gestoppt."
                return
            }
            try {
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("TRAKUNA Sendungsnummer", parcel.code))
                val updated = PartnerHandoverRules.markCopied(handoverQueue, parcel.id, System.currentTimeMillis())
                saveHandoverQueue(updated)
                handoverQueue = updated
                audit("PARTNER_NUMMER_IN_ZWISCHENABLAGE", parcel, "Nummer kopiert; Partnerbestätigung ausstehend")
                status = if (partner in openedPortalPartners) {
                    "$partner: Nummer kopiert. Kehre zum geöffneten Partnerportal zurück. Auftrag bleibt bis zur Systembestätigung offen."
                } else {
                    "$partner: Nummer kopiert. Auftrag bleibt bis zur Systembestätigung offen."
                }
                if (reopenPortal) {
                    val opened = openProviderPortal(partner, partnerParcels)
                    status = if (opened) {
                        "$partner geöffnet. Die nächste Nummer liegt in der Zwischenablage und kann eingefügt werden. Auftrag bleibt bis zur Systembestätigung offen."
                    } else {
                        "Nummer wurde kopiert, aber das $partner-Portal konnte nicht geöffnet werden. Sendung bleibt offen."
                    }
                }
            } catch (_: Exception) {
                status = "Nummer wurde möglicherweise kopiert, aber der Übergabestatus konnte nicht sicher gespeichert werden. Sendung bleibt offen."
            }
        }

        fun copyAgain(parcel: ParcelEntry) {
            try {
                val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("TRAKUNA Sendungsnummer", parcel.code))
                audit("PARTNER_NUMMER_ERNEUT_KOPIERT", parcel, "Erneute Kopie; weiterhin keine Partnerbestätigung")
                status = "Nummer erneut kopiert. Die Sendung bleibt bis zur Systembestätigung offen."
            } catch (_: Exception) {
                status = "Sendungsnummer konnte nicht erneut in die Zwischenablage kopiert werden."
            }
        }

        fun addParcel(finalCode: String, finalCarrier: String, source: String, autoAccepted: Boolean): Boolean {
            val normalized = ParcelCodeNormalizer.normalize(finalCode)
            if (normalized.isBlank() || normalized.length > 120) {
                status = "Bitte eine gültige Sendungsnummer eingeben."
                scanNextAfterSave = false
                return false
            }
            if (finalCarrier !in providers) {
                status = "Bitte zuerst den Paketpartner auswählen."
                scanNextAfterSave = false
                return false
            }
            if (ParcelBatchRules.alreadyCollected(batch, normalized)) {
                status = if (autoAccepted) {
                    "Duplikat erkannt. Die Scanfolge wurde pausiert; es wurde nichts hinzugefügt."
                } else {
                    "Dieses Paket ist bereits in der Sammelliste."
                }
                reviewVisible = false
                scanNextAfterSave = false
                return false
            }
            val newParcel = ParcelEntry(UUID.randomUUID().toString(), normalized, finalCarrier)
            val updated = batch + newParcel
            try {
                saveBatch(updated)
                audit("PAKET_HINZUGEFÜGT", newParcel, "$source ${if (autoAccepted) "automatisch erkannt" else "bestätigt"}")
                batch = updated
                selectedIds = selectedIds + newParcel.id
                code = ""
                carrier = ""
                confirmed = false
                reviewVisible = false
                liveScannerPaused = false
                liveScannerResumeToken++
                status = if (autoAccepted) {
                    "$finalCarrier eindeutig erkannt und gespeichert. ${if (continuousScanEnabled) "Nächstes Paket wird gestartet." else "Du kannst weiter scannen oder die Auswahl übergeben."}"
                } else {
                    "Paket hinzugefügt · $finalCarrier. ${if (continuousScanEnabled) "Nächstes Paket wird gestartet." else "Du kannst weiter scannen oder die Auswahl übergeben."}"
                }
                scanNextAfterSave = continuousScanEnabled && !liveScannerVisible
                return true
            } catch (_: Exception) {
                scanNextAfterSave = false
                status = "Sammelliste konnte nicht sicher gespeichert werden. Bitte erneut versuchen."
                return false
            }
        }

        fun reviewParcel(raw: String, explicitlySelectedCarrier: String = "", source: String = "Scan", forceReview: Boolean = false): Boolean {
            if (CarrierCodeMatcher.isRetailBarcodeSource(source)) {
                scanNextAfterSave = false
                status = "EAN/UPC-Produktcode ist keine bestätigte Sendungsnummer. Bitte Versandcode erneut scannen oder gedruckte Sendungsnummer manuell prüfen."
                return false
            }
            // QR/DataMatrix labels can contain structured routing data and GS1
            // separators. Allow bounded payloads instead of rejecting valid long
            // Shop2Shop/2D codes at the old 160-character limit.
            if (raw.length > 4096 || raw.any { it.isISOControl() && it !in setOf('\u001D', '\n', '\r', '\t') }) {
                scanNextAfterSave = false
                status = "Barcode-/QR-Payload ist ungültig oder größer als 4 KB."
                return false
            }
            val payloadMatch = CarrierCodeMatcher.resolvePayload(raw, source)
            if (CarrierCodeMatcher.isUnresolved2dPayload(raw, source)) {
                scanNextAfterSave = false
                status = "2D-Code erkannt, aber kein eindeutig verifizierter Sendungs-Identifier. Ein Shop2Shop-Abgabecode ist nicht automatisch eine Trackingnummer. Bitte direkt im offiziellen Partnerprogramm verarbeiten."
                return false
            }
            // GS1 SSCC is a logistics-unit identifier, not a carrier-specific
            // tracking number. Show it for manual review but never auto-assign it.
            val normalized = payloadMatch?.code
                ?: CarrierCodeMatcher.gs1SsccFromPayload(raw)
                ?: ParcelCodeNormalizer.normalize(raw)
            if (normalized.isBlank() || normalized.length > 120) {
                scanNextAfterSave = false
                status = if (source == "QR-Code" || source == "DataMatrix" || source == "PDF417") {
                    "2D-Code gelesen, aber keine eindeutige Sendungsnummer erkannt. Es wird nichts falsch weitergeleitet."
                } else {
                    "Kein gültiger Barcode-Inhalt."
                }
                return false
            }
            val explicitlyChosen = explicitlySelectedCarrier in providers
            // Auto-save only when both the identifier and the scanner symbology
            // satisfy the carrier-specific parcel-label rules.
            val verifiedCarrierMatch = payloadMatch != null &&
                CarrierCodeMatcher.isAutoAcceptableMatch(raw, source, payloadMatch)
            val decision = ScanIntakeRules.decide(
                hasVerifiedCarrierMatch = verifiedCarrierMatch,
                hasExplicitCarrierSelection = explicitlyChosen,
                isManualEntry = source == "Manuelleingabe",
                isDuplicate = ParcelBatchRules.alreadyCollected(batch, normalized),
                forceReview = forceReview
            )
            return when (decision) {
                ScanIntakeDecision.DUPLICATE -> {
                    scanNextAfterSave = false
                    status = "Dieses Paket ist bereits in der Sammelliste. Die Scanfolge wurde pausiert."
                    false
                }
                ScanIntakeDecision.AUTO_ADD -> {
                    val match = payloadMatch ?: run {
                        scanNextAfterSave = false
                        status = "Erkennung nicht eindeutig. Bitte Sendung prüfen."
                        return false
                    }
                    addParcel(match.code, match.carrier, source, autoAccepted = true)
                }
                ScanIntakeDecision.REVIEW -> {
                    reviewCode = normalized
                    reviewCarrier = explicitlySelectedCarrier.takeIf { it in providers }
                        ?: CarrierCodeMatcher.reviewCarrierSuggestion(raw, source).orEmpty()
                    reviewSource = source
                    reviewVisible = true
                    scanNextAfterSave = false
                    status = ""
                    false
                }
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
                editVisible = false
                status = "Sendungsnummer und Paketpartner wurden aktualisiert."
            } catch (_: Exception) {
                status = "Änderung konnte nicht sicher gespeichert werden."
            }
        }

        fun confirmReviewedParcel() {
            val finalCode = ParcelCodeNormalizer.normalize(reviewCode)
            addParcel(finalCode, reviewCarrier, reviewSource, autoAccepted = false)
        }

        fun launchScanner() {
            if (vaultError != null) {
                status = "Lokaler Speicher ist gesperrt. Scannen ist bis zur Speicherprüfung deaktiviert."
                return
            }
            liveScannerPaused = false
            liveScannerVisible = true
        }

        LaunchedEffect(scanNextAfterSave, reviewVisible) {
            if (scanNextAfterSave && !reviewVisible) {
                scanNextAfterSave = false
                launchScanner()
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
                                Text("TRAKUNA", fontSize = 25.sp, fontWeight = FontWeight.Bold, color = Gold)
                                Text("METALLIC PARCEL SYSTEM", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = ElectricBlue)
                                Text("PAKETSHOP EDITION · ÖSTERREICH", fontSize = 9.sp, fontWeight = FontWeight.Medium, color = TextMuted)
                            }
                            Spacer(Modifier.weight(1f))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Gold.copy(alpha = 0.14f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, Gold.copy(alpha = 0.55f))
                            ) {
                                Text("BETA", modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    color = Gold, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("PAKETE SAMMELN", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Gold)
                            Spacer(Modifier.weight(1f))
                            Text("v${BuildConfig.VERSION_NAME}", fontSize = 10.sp, color = TextMuted)
                        }
                        Text(
                            "Scannen. Sicher zuordnen. Anbieterweise übergeben.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextMain
                        )
                    }
                    // Compact live overview; hidden when storage is locked so a failed read
                    // can never be mistaken for a genuinely empty parcel list.
                    if (vaultError == null) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(
                                Triple("PAKETE", batch.size.toString(), Gold),
                                Triple("AUSGEWÄHLT", selectedParcels.size.toString(), ElectricBlue),
                                Triple("PARTNER", batch.map { it.carrier }.distinct().size.toString(), Copper)
                            ).forEach { metric ->
                                Surface(
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(14.dp),
                                    color = Panel,
                                    border = androidx.compose.foundation.BorderStroke(1.dp, metric.third.copy(alpha = 0.35f))
                                ) {
                                    Column(Modifier.padding(horizontal = 10.dp, vertical = 11.dp),
                                        verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Text(metric.first, color = TextMuted, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
                                        Text(metric.second, color = metric.third, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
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
                                Text(when(page) { "SENDUNGEN" -> "LISTE"; "DRUCKEN" -> "DRUCK"; "MEHR" -> "EINST."; else -> page },
                                    Modifier.padding(vertical = 12.dp), color = tint, fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                    if (vaultError != null) {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = Copper.copy(alpha = 0.16f))
                        ) {
                            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("LOKALER SPEICHER GESPERRT", color = Copper, fontWeight = FontWeight.Bold)
                                Text(vaultError.orEmpty(), color = TextMain, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    "Der Bestand wird nicht als leer gewertet. Änderungen bleiben gesperrt; vorhandene Quelldaten werden nicht überschrieben.",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                    if (activePage == "START") {
                        Text("DEIN PAKETSHOP", color = Gold, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text("Wähle deinen nächsten Arbeitsschritt.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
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
                                Text("▤  IMPORTIERTES ETIKETT SIMULIEREN")
                            }
                        }
                        Text("Sendungsliste und Einstellungen findest du in der Navigation.", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                    }
                    if (activePage == "ANNAHME") {
                        TextButton(onClick = { activePage = "START" }) { Text("← ZURÜCK", color = ElectricBlue) }
                        Text("▣  KUNDENANNAHME", color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("Eindeutig formatverifizierte Barcodes werden direkt gespeichert. Mehrdeutige Codes und manuelle Eingaben prüfst du kurz. Der fortlaufende Modus startet danach automatisch den nächsten Scan.", color = TextMain, style = MaterialTheme.typography.bodySmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("FORTLAUFEND SCANNEN", color = Gold, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Nach jedem gespeicherten Paket automatisch weiter. Bei Unklarheit pausiert der Ablauf.",
                                    color = TextMuted,
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            Switch(
                                checked = continuousScanEnabled,
                                onCheckedChange = { enabled ->
                                    continuousScanEnabled = enabled
                                    if (!enabled) scanNextAfterSave = false
                                },
                                enabled = vaultError == null
                            )
                        }
                        Button(
                            onClick = { launchScanner() },
                            enabled = vaultError == null,
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)
                        ) {
                            Text(
                                if (continuousScanEnabled) "SCAN STARTEN · FORTLAUFEND" else "KAMERA ÖFFNEN · QR / PAKETAUFKLEBER",
                                fontWeight = FontWeight.Bold
                            )
                        }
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
                            enabled = code.isNotBlank() && vaultError == null,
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
                        Text("Wähle den Hersteller. TRAKUNA öffnet das offizielle Geschäftskundenportal. Dort den Versandauftrag erstellen und das fertige Etikett anschließend hierher zurückgeben.", color = TextMain, style = MaterialTheme.typography.bodySmall)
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
                            if (labelCarrier in providers) openProviderPortal(labelCarrier, listOf(ParcelEntry("label-${System.currentTimeMillis()}", "PORTAL", labelCarrier)))
                        }, enabled = labelCarrier in providers, modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)) {
                            Text("GESCHÄFTSKUNDENPORTAL ÖFFNEN", fontWeight = FontWeight.Bold)
                        }
                        Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("ETIKETT ZURÜCK IN TRAKUNA", color = Gold, fontWeight = FontWeight.SemiBold)
                                Text("Das vom Herstellerportal heruntergeladene PDF über Android „Teilen → TRAKUNA“ zurückgeben. Die Beta prüft das PDF und öffnet anschließend den Android-Druckdialog.", color = TextMain, style = MaterialTheme.typography.bodySmall)
                                Text("Die Versandbuchung bleibt vollständig im Herstellerportal. TRAKUNA übernimmt nur das fertige Etikett und den Druck.", color = Copper, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                    if (activePage == "DRUCKEN") {
                        Text("ORIGINAL-ETIKETTENARCHIV", color = Gold, fontWeight = FontWeight.Bold)
                        if (printMessage.isNotBlank()) {
                            Text(printMessage, color = ElectricBlue, style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "Original-PDFs bleiben unverändert. Ordne im Archiv jede Seite nach Vorschau genau einer vorhandenen Sendung zu – auch wenn sie bereits auf Partnerbestätigung wartet. Die normale Übergabeauswahl bleibt davon unberührt.",
                            color = TextMuted,
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (partnerLabelRecords.isEmpty()) {
                            Text("Noch keine Herstelleretiketten archiviert. Lade ein Original-PDF aus dem Partnerportal über Teilen → TRAKUNA.")
                        }
                        partnerLabelRecords.asReversed().forEach { record ->
                            val mappedParcels = record.pageParcelIds.mapNotNull { parcelId ->
                                batch.firstOrNull { it.id == parcelId }
                            }
                            val mappingComplete = PartnerLabelArchiveRules.readyToPrint(record, mappedParcels)
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = Panel)
                            ) {
                                Column(
                                    Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(7.dp)
                                ) {
                                    Text(record.displayName, color = Gold, fontWeight = FontWeight.SemiBold)
                                    Text("${record.pageCount} PDF-Seite(n) · Import ${java.text.SimpleDateFormat("dd.MM. HH:mm", Locale.GERMANY).format(java.util.Date(record.importedAt))}", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                                    if (record.pageParcelIds.isEmpty()) {
                                        Text("Noch nicht zugeordnet. Wähle im folgenden Dialog genau ${record.pageCount} Sendung(en) desselben Paketdienstes und prüfe jede PDF-Seite.", color = Copper, style = MaterialTheme.typography.bodySmall)
                                    } else {
                                        record.pageParcelIds.forEachIndexed { index, parcelId ->
                                            val parcel = batch.firstOrNull { it.id == parcelId }
                                            Text(
                                                "Seite ${index + 1} → " + (parcel?.let { "${it.carrier} · ${it.code}" } ?: "Sendung nicht mehr im Bestand"),
                                                color = if (parcel == null) Copper else TextMain,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            enabled = batch.size >= record.pageCount,
                                            onClick = {
                                                val digest = runCatching {
                                                    val file = File(filesDir, record.fileName)
                                                    require(readPdfPageCount(file) == record.pageCount)
                                                    PartnerLabelPdfIntegrity.digest(PartnerLabelPdfIntegrity.readVerified(file, record.contentSha256))
                                                }.getOrNull()
                                                if (digest == null) {
                                                    printMessage = "Original-PDF fehlt oder wurde verändert. Zuordnung wurde nicht geöffnet."
                                                } else {
                                                    mappingDigest = digest
                                                    mappingLabelId = record.id
                                                    mappingAssignments = emptyMap()
                                                    mappingMenuPage = -1
                                                    mappingPreviewPage = -1
                                                    mappingVerifiedPages = emptyMap()
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text(if (record.pageParcelIds.isEmpty()) "SEITEN ZUORDNEN" else "ZUORDNUNG PRÜFEN / ÄNDERN")
                                        }
                                        Button(
                                            enabled = mappingComplete,
                                            onClick = {
                                                printTargetLabelId = record.id
                                                activeLabelRecordId = record.id
                                                getSharedPreferences("trakuna-print", MODE_PRIVATE).edit()
                                                    .putString("incoming-label-id", record.id)
                                                    .putString("incoming-label-path", File(filesDir, record.fileName).absolutePath)
                                                    .putString("incoming-label-name", record.displayName)
                                                    .apply()
                                                printConfirmVisible = true
                                            },
                                            modifier = Modifier.weight(1f),
                                            colors = ButtonDefaults.buttonColors(containerColor = Gold, contentColor = Night)
                                        ) { Text("DRUCKEN / ERNEUT") }
                                    }
                                    if (!mappingComplete && record.pageParcelIds.isNotEmpty()) {
                                        Text("Druck gesperrt: Zuordnung fehlt, ist ungeprüft oder Sendungsdaten haben sich geändert. Bitte jede Seite erneut prüfen.", color = Copper, style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                    if (activePage == "MEHR") {
                    Text("EINSTELLUNGEN", color = Gold, fontWeight = FontWeight.Bold)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = Panel)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("PARTNERZUGÄNGE", color = Gold, fontWeight = FontWeight.SemiBold)
                            Text(
                                "Direkter Zugriff auf die österreichischen Geschäftskundenportale. Die Anmeldung erfolgt jeweils mit dem eigenen Konto des Paketdienstes.",
                                color = TextMain,
                                style = MaterialTheme.typography.bodySmall
                            )
                            OutlinedButton(
                                onClick = { activePage = "PARTNERPORTALE" },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("PARTNERPORTALE ÖFFNEN") }
                        }
                    }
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
                                    runCatching { startActivity(Intent(Settings.ACTION_PRINT_SETTINGS)) }.onFailure { status = "Android-Druckeinstellungen konnten nicht geöffnet werden." }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("ANDROID-DRUCKDIENSTE ÖFFNEN") }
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
                                    enabled = vaultError == null,
                                    onCheckedChange = { enabled ->
                                        runCatching { betaVault.saveWarehouseEnabled(enabled) }
                                            .onSuccess {
                                                warehouseEnabled = enabled
                                                if (!enabled && activePage == "LAGER") activePage = "MEHR"
                                            }
                                            .onFailure {
                                                betaVault.storageError()?.let { storageProblem -> vaultError = storageProblem }
                                                status = "Lager-Einstellung wurde nicht geändert."
                                            }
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
                            putExtra(Intent.EXTRA_SUBJECT, "TRAKUNA – Arbeitsverlauf")
                            putExtra(Intent.EXTRA_TEXT, exportHistory())
                        }
                        startActivity(Intent.createChooser(share, "Paketliste exportieren"))
                    }, modifier = Modifier.fillMaxWidth()) { Text("ARBEITSVERLAUF EXPORTIEREN") }
                    }
                    if (activePage == "PARTNERPORTALE") {
                        TextButton(onClick = { activePage = "MEHR" }) {
                            Text("← ZURÜCK ZU MEHR", color = ElectricBlue)
                        }
                        Text("PARTNERPORTALE", color = Gold, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text(
                            "Öffnet die offiziellen Geschäftsseiten der unterstützten Paketdienste. Jeder Anbieter verwaltet seine Anmeldung und Sitzung selbst.",
                            color = TextMain,
                            style = MaterialTheme.typography.bodySmall
                        )
                        providers.forEach { partner ->
                            OutlinedButton(
                                onClick = {
                                    val portalUrl = ProviderPortalUrls.urlFor(partner)
                                    if (portalUrl == null) {
                                        status = "Kein freigegebenes Portal für $partner hinterlegt."
                                    } else {
                                        runCatching {
                                            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(portalUrl)))
                                            openedPortalPartners = openedPortalPartners + partner
                                            status = "$partner geöffnet. Bitte direkt beim Anbieter anmelden."
                                        }.onFailure {
                                            status = "$partner konnte nicht geöffnet werden."
                                        }
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("$partner · Geschäftskundenportal öffnen") }
                        }
                        Text(
                            "TRAKUNA übernimmt keine Partnerpasswörter und meldet dich nicht automatisch an. Verwende ausschließlich die Login-Seite des jeweiligen Anbieters.",
                            color = Copper,
                            style = MaterialTheme.typography.bodySmall
                        )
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
                    if (handoverQueue.isNotEmpty()) {
                        OutlinedButton(onClick = { activePage = "HANDOVER" }, modifier = Modifier.fillMaxWidth()) {
                            Text("OFFENE PARTNERÜBERGABEN · ${handoverQueue.size}")
                        }
                    }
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
                    val queuedParcelIds = handoverQueue.map { it.parcelId }.toSet()
                    val selectableVisibleIds = visibleBatch.filterNot { it.id in queuedParcelIds }
                        .map { it.id }.toSet()
                    val allSelectableVisibleSelected = selectableVisibleIds.isNotEmpty() &&
                        selectableVisibleIds.all { it in selectedIds }
                    OutlinedButton(
                        onClick = {
                            selectedIds = ParcelSelectionRules.toggle(selectedIds, selectableVisibleIds)
                        },
                        enabled = selectableVisibleIds.isNotEmpty(),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (allSelectableVisibleSelected) "SICHTBARE AUSWAHL AUFHEBEN"
                            else "SICHTBARE PAKETE AUSWÄHLEN"
                        )
                    }
                    if (batch.isEmpty() && vaultError != null) {
                        Text(
                            "Paketbestand gesperrt – die Daten sind nicht als leer zu interpretieren.",
                            style = MaterialTheme.typography.bodySmall,
                            color = Copper
                        )
                    } else if (batch.isEmpty()) {
                        Text("Noch keine Pakete gescannt.", style = MaterialTheme.typography.bodySmall)
                    } else if (visibleBatch.isEmpty()) {
                        Text("Keine Sendung zu „${searchQuery.trim()}“ gefunden.", style = MaterialTheme.typography.bodySmall, color = TextMuted)
                    } else {
                        LazyColumn(Modifier.height(300.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            groupedVisibleBatch.forEach { (partner, parcels) ->
                                val selectableGroupIds = parcels.filterNot { it.id in queuedParcelIds }
                                    .map { it.id }.toSet()
                                val allSelectableGroupSelected = selectableGroupIds.isNotEmpty() &&
                                    selectableGroupIds.all { it in selectedIds }
                                item(key = "partner-$partner") {
                                    Row(
                                        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(partner.uppercase(Locale.ROOT), fontWeight = FontWeight.Bold, color = Gold)
                                        Spacer(Modifier.weight(1f))
                                        Text("${parcels.size}", color = SteelGray, style = MaterialTheme.typography.bodySmall)
                                        TextButton(
                                            enabled = selectableGroupIds.isNotEmpty(),
                                            onClick = {
                                                selectedIds = ParcelSelectionRules.toggle(selectedIds, selectableGroupIds)
                                            }
                                        ) {
                                            Text(if (allSelectableGroupSelected) "ABWÄHLEN" else "ALLE WÄHLEN")
                                        }
                                    }
                                }
                                items(parcels, key = { it.id }) { item ->
                                    val itemQueued = item.id in queuedParcelIds
                                    Card(
                                        shape = RoundedCornerShape(12.dp),
                                        colors = CardDefaults.cardColors(containerColor = Panel),
                                        border = androidx.compose.foundation.BorderStroke(1.dp, SteelGray.copy(alpha = 0.7f))
                                    ) {
                                        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Checkbox(
                                                checked = item.id in selectedIds,
                                                enabled = !itemQueued,
                                                onCheckedChange = { checked ->
                                                    selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                                                }
                                            )
                                            Column(Modifier.weight(1f)) {
                                                Text(item.code, fontWeight = FontWeight.SemiBold)
                                                if (itemQueued) {
                                                    Text(
                                                        "PARTNERÜBERGABE AUSSTEHEND",
                                                        color = Copper,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }
                                            var itemMenuExpanded by remember(item.id) { mutableStateOf(false) }
                                            Box {
                                                TextButton(onClick = { itemMenuExpanded = true }) { Text("⋮") }
                                                DropdownMenu(
                                                    expanded = itemMenuExpanded,
                                                    onDismissRequest = { itemMenuExpanded = false }
                                                ) {
                                                    DropdownMenuItem(
                                                        enabled = !PartnerHandoverRules.isQueued(handoverQueue, item.id),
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
                                                        enabled = !PartnerHandoverRules.isQueued(handoverQueue, item.id),
                                                        text = { Text("Entfernen") },
                                                        onClick = {
                                                            itemMenuExpanded = false
                                                            val removed = batch.firstOrNull { it.id == item.id }
                                                            val updatedBatch = batch.filterNot { it.id == item.id }
                                                            runCatching { saveBatch(updatedBatch) }
                                                                .onSuccess {
                                                                    removed?.let { audit("PAKET_ENTFERNT", it) }
                                                                    batch = updatedBatch
                                                                    warehouseEntries = warehouseEntries - item.id
                                                                    confirmed = false
                                                                    selectedIds = selectedIds - item.id
                                                                    status = "Paket sicher aus dem verschlüsselten Bestand entfernt."
                                                                }
                                                                .onFailure {
                                                                    status = "Paket konnte nicht sicher entfernt werden. Der gespeicherte Bestand bleibt erhalten."
                                                                }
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
                    if (activePage == "HANDOVER") {
                        TextButton(onClick = { activePage = "SENDUNGEN" }) { Text("← ZURÜCK ZUR SENDUNGSLISTE", color = ElectricBlue) }
                        Text("PARTNER-ÜBERGABE", color = Gold, fontWeight = FontWeight.Bold)
                        Text("Beim ersten Schritt öffnet TRAKUNA das Partnerportal. Danach kopierst du die nächsten Nummern einzeln und wechselst zurück in dieselbe Portalsitzung. Bei Bedarf kannst du das Portal ausdrücklich erneut öffnen. Jede Sendung bleibt bis zur echten Systembestätigung offen.", color = TextMain)
                        Text("${handoverQueue.size} Sendung(en) in der Warteschlange · ${handoverQueue.count { it.stage == PartnerHandoverRules.WAITING_FOR_PARTNER_CONFIRMATION }} Bestätigung(en) ausstehend", color = Copper)
                        if (handoverGroups.isEmpty()) Text("Keine aktiven Sendungen in der Warteschlange.")
                        handoverGroups.forEach { (partner, entries) ->
                            val partnerParcels = entries.map { it.second }
                            val readyCount = entries.count { it.first.stage == PartnerHandoverRules.READY_TO_COPY }
                            val waitingCount = entries.count { it.first.stage == PartnerHandoverRules.WAITING_FOR_PARTNER_CONFIRMATION }
                            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Panel)) {
                                Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                    Text(partner.uppercase(Locale.ROOT), color = Gold, fontWeight = FontWeight.Bold)
                                    Text("$readyCount bereit zum Kopieren · $waitingCount warten auf Partnerbestätigung", color = TextMuted, style = MaterialTheme.typography.bodySmall)
                                    if (partner in openedPortalPartners || readyCount == 0) {
                                        OutlinedButton(
                                            onClick = { openProviderPortal(partner, partnerParcels) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(if (partner in openedPortalPartners) "$partner-PORTAL ERNEUT ÖFFNEN" else "$partner-PORTAL ÖFFNEN")
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            copyNextForPartner(
                                                partner,
                                                reopenPortal = partner !in openedPortalPartners,
                                                partnerParcels = partnerParcels
                                            )
                                        },
                                        enabled = readyCount > 0,
                                        modifier = Modifier.fillMaxWidth(),
                                        colors = ButtonDefaults.buttonColors(containerColor = Forest, contentColor = TextMain)
                                    ) {
                                        Text(
                                            when {
                                                readyCount == 0 -> "KEINE WEITERE NUMMER BEREIT"
                                                partner in openedPortalPartners -> "NÄCHSTE NUMMER KOPIEREN"
                                                else -> "ERSTE NUMMER KOPIEREN & PORTAL ÖFFNEN"
                                            }
                                        )
                                    }
                                    entries.filter { it.first.stage == PartnerHandoverRules.WAITING_FOR_PARTNER_CONFIRMATION }.forEach { (_, parcel) ->
                                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Text("${parcel.code} · Bestätigung ausstehend", modifier = Modifier.weight(1f), color = Copper, style = MaterialTheme.typography.bodySmall)
                                            TextButton(onClick = { copyAgain(parcel) }) { Text("ERNEUT KOPIEREN") }
                                        }
                                    }
                                }
                            }
                        }
                        Text("WICHTIG: Kopieren, Einfügen, Portalöffnung und Absenden sind keine Bestätigung. TRAKUNA bietet hier absichtlich keine manuelle Erledigt-Schaltfläche. Erst ein verifizierter Rücklauf des Partners darf den Auftrag abschließen.", color = Copper, style = MaterialTheme.typography.bodySmall)
                    }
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
                                    Text("TRAKUNA speichert eine verschlüsselte Übergabewarteschlange. Die Nummern werden einzeln in die Zwischenablage kopiert; die Partner-App muss sie manuell übernehmen. Ohne verifizierte Systemrückmeldung bleibt jede Sendung offen.")
                                }
                            },
                            confirmButton = {
                                TextButton(onClick = { startHandoverQueue() }) { Text("ÜBERGABE VORBEREITEN") }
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
                        val candidateCarriers = CarrierCodeMatcher.reviewCarrierOptions(reviewCode, reviewSource)
                        val orderedCandidates = providers.filter { it in candidateCarriers }.sortedBy { if (it == "GLS") 0 else 1 }
                        val providerOptions = orderedCandidates + providers.filterNot { it in orderedCandidates }
                        AlertDialog(
                            onDismissRequest = { reviewVisible = false; scanNextAfterSave = false },
                            title = { Text("SENDUNGSNUMMER PRÜFEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Vor dem Hinzufügen bitte die erkannte Sendungsnummer und den Paketpartner kontrollieren.")
                                    Text(
                                        "Erkannt als: $reviewSource",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextMuted
                                    )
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
                                        onValueChange = {
                                            if (reviewCode != it) reviewCarrier = ""
                                            reviewCode = it
                                        },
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
                                Row {
                                    if (continuousScanEnabled) {
                                        TextButton(onClick = {
                                            continuousScanEnabled = false
                                            scanNextAfterSave = false
                                            reviewVisible = false
                                            status = "Fortlaufender Scan beendet. Die Sendung wurde nicht hinzugefügt."
                                        }) { Text("STOPP") }
                                    }
                                    TextButton(onClick = {
                                        reviewVisible = false
                                        scanNextAfterSave = false
                                        status = "Scan/Manuelleingabe abgebrochen. Nichts wurde hinzugefügt."
                                    }) { Text("ABBRECHEN") }
                                }
                            }
                        )
                    }
                    if (mappingLabelId != null) {
                        AlertDialog(
                            onDismissRequest = { mappingLabelId = null; mappingAssignments = emptyMap(); mappingMenuPage = -1; mappingPreviewPage = -1; mappingVerifiedPages = emptyMap(); mappingDigest = null },
                            title = { Text("PDF-SEITEN EINZELN ZUORDNEN") },
                            text = {
                                Column(
                                    Modifier.fillMaxWidth().heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    mappingRecord?.let { record ->
                                        Text(
                                            "${record.pageCount} Seiten. Wähle pro Seite eine vorhandene Sendung (auch nach Übergabe). Öffne die Vorschau, vergleiche Nummer und Anbieter und bestätige erst dann die Seite.",
                                            color = TextMuted,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        for (pageIndex in 0 until record.pageCount) {
                                            val selectedId = mappingAssignments[pageIndex]
                                            val selectedParcel = batch.firstOrNull { it.id == selectedId }
                                            val eligible = PartnerLabelArchiveRules.eligibleParcels(partnerLabelRecords, record.id, batch, mappingAssignments.values.toList(), selectedId)
                                            ExposedDropdownMenuBox(
                                                expanded = mappingMenuPage == pageIndex,
                                                onExpandedChange = {
                                                    mappingMenuPage = if (mappingMenuPage == pageIndex) -1 else pageIndex
                                                }
                                            ) {
                                                OutlinedTextField(
                                                    value = selectedParcel?.let { "${it.carrier} · ${it.code}" }
                                                        ?: "Sendung für Seite ${pageIndex + 1} auswählen",
                                                    onValueChange = {},
                                                    readOnly = true,
                                                    modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
                                                    label = { Text("PDF-Seite ${pageIndex + 1}") },
                                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(mappingMenuPage == pageIndex) }
                                                )
                                                ExposedDropdownMenu(
                                                    expanded = mappingMenuPage == pageIndex,
                                                    onDismissRequest = { mappingMenuPage = -1 }
                                                ) {
                                                    eligible.forEach { parcel ->
                                                            DropdownMenuItem(
                                                                text = { Text("${parcel.carrier} · ${parcel.code}") },
                                                                onClick = {
                                                                    mappingAssignments = mappingAssignments + (pageIndex to parcel.id)
                                                                    mappingVerifiedPages = mappingVerifiedPages - pageIndex
                                                                    mappingMenuPage = -1
                                                                }
                                                            )
                                                        }
                                                }
                                            }
                                            TextButton(onClick = {
                                                mappingPreviewPage = if (mappingPreviewPage == pageIndex) -1 else pageIndex
                                            }) { Text("PDF-SEITE ${pageIndex + 1} ANSEHEN") }
                                            if (mappingPreviewPage == pageIndex) {
                                                val preview = remember(record.id, pageIndex, mappingDigest) {
                                                    mappingDigest?.let { previewLabelPage(record, pageIndex, it) }
                                                }
                                                if (preview == null) {
                                                    Text("Vorschau nicht lesbar – Seite kann nicht bestätigt werden.", color = Copper)
                                                } else {
                                                    Image(
                                                        bitmap = preview.asImageBitmap(),
                                                        contentDescription = "Originaletikett Seite ${pageIndex + 1}",
                                                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                                                        contentScale = ContentScale.Fit
                                                    )
                                                    Button(
                                                        enabled = selectedParcel != null &&
                                                            eligible.any { it.id == selectedParcel.id },
                                                        onClick = {
                                                            selectedParcel?.let {
                                                                mappingVerifiedPages = mappingVerifiedPages +
                                                                    (pageIndex to PartnerLabelParcelIdentity.from(it))
                                                                mappingPreviewPage = -1
                                                            }
                                                        }
                                                    ) { Text("NUMMER & PAKETDIENST STIMMEN") }
                                                }
                                            }
                                            if (mappingVerifiedPages[pageIndex]?.let { verified ->
                                                selectedParcel?.let { PartnerLabelParcelIdentity.from(it) } == verified
                                            } == true) {
                                                Text("Seite ${pageIndex + 1} geprüft", color = Gold, style = MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    } ?: Text("Etikett ist nicht mehr im Archiv vorhanden.")
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    enabled = mappingRecord != null &&
                                        mappingAssignments.size == mappingRecord.pageCount &&
                                        mappingAssignments.values.distinct().size == mappingRecord.pageCount &&
                                        mappingVerifiedPages.keys == (0 until mappingRecord.pageCount).toSet(),
                                    onClick = {
                                        val record = mappingRecord
                                        if (record != null) {
                                            val ids = (0 until record.pageCount).mapNotNull { mappingAssignments[it] }
                                            if (saveLabelPageAssignment(record, ids)) {
                                                mappingLabelId = null
                                                mappingAssignments = emptyMap()
                                                mappingMenuPage = -1
                                                mappingPreviewPage = -1
                                                mappingVerifiedPages = emptyMap()
                                                mappingDigest = null
                                            }
                                        }
                                    }
                                ) { Text("ZUORDNUNG SICHER SPEICHERN") }
                            },
                            dismissButton = {
                                TextButton(onClick = { mappingLabelId = null; mappingAssignments = emptyMap(); mappingMenuPage = -1; mappingPreviewPage = -1; mappingVerifiedPages = emptyMap(); mappingDigest = null }) {
                                    Text("ABBRECHEN")
                                }
                            }
                        )
                    }
                    if (printConfirmVisible) {
                        AlertDialog(
                            onDismissRequest = { printConfirmVisible = false },
                            title = { Text("ORIGINAL-DRUCKAUFTRAG PRÜFEN") },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(printTargetRecord?.displayName ?: "Etikett nicht gefunden", fontWeight = FontWeight.SemiBold)
                                    Text("${printTargetRecord?.pageCount ?: 0} Original-PDF-Seite(n)")
                                    printTargetRecord?.pageParcelIds?.forEachIndexed { index, parcelId ->
                                        val parcel = batch.firstOrNull { it.id == parcelId }
                                        Text("Seite ${index + 1}: " + (parcel?.let { "${it.carrier} · ${it.code}" } ?: "Sendung fehlt"))
                                    }
                                    Text("Jede PDF-Seite wurde manuell einer Sendung zugeordnet. Das Original-PDF wird unverändert an Android Print Framework übergeben. Kontrolliere vor dem Druck die Vorschau und das Etikettenformat. Wähle im Druckdialog alle Seiten; ein Teilseitenauftrag wird zum Schutz des unveränderten Originals abgewiesen.")
                                }
                            },
                            confirmButton = {
                                TextButton(
                                    enabled = printTargetRecord != null &&
                                        PartnerLabelArchiveRules.readyToPrint(printTargetRecord, printTargetParcels),
                                    onClick = {
                                        printConfirmVisible = false
                                        val record = printTargetRecord
                                        if (record != null) printLabel(record, printTargetParcels)
                                    }
                                ) { Text("DRUCKDIALOG ÖFFNEN") }
                            },
                            dismissButton = {
                                Row {
                                    TextButton(onClick = {
                                        printConfirmVisible = false
                                        status = "Druckeinstellungen können im Android-Druckdialog gewählt werden."
                                    }) { Text("BEARBEITEN") }
                                    TextButton(onClick = { printConfirmVisible = false }) { Text("ABBRECHEN") }
                                }
                            }
                        )
                    }

                    if (liveScannerVisible) {
                        LiveBarcodeScannerDialog(
                            enabled = !liveScannerPaused && !reviewVisible,
                            paused = liveScannerPaused || reviewVisible,
                            resumeToken = liveScannerResumeToken,
                            onResume = { liveScannerPaused = false },
                            onDetected = { raw, source, forceReview ->
                                liveScannerPaused = false
                                val autoSaved = reviewParcel(raw, source = source, forceReview = forceReview)
                                // Keep CameraX mounted only after a genuinely saved, verified
                                // automatic intake. Review, rejection and failed persistence
                                // close it so the next required action is not obscured.
                                if (!ScanIntakeRules.shouldKeepLiveScanner(autoSaved, continuousScanEnabled)) {
                                    liveScannerVisible = false
                                }
                            },
                            onMultipleDetected = { liveScannerPaused = true },
                            onDismiss = {
                                liveScannerVisible = false
                                liveScannerPaused = false
                                scanNextAfterSave = false
                            }
                        )
                    }

                    if (status.isNotBlank()) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = ElectricBlue.copy(alpha = 0.10f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, ElectricBlue.copy(alpha = 0.38f))
                        ) {
                            Row(Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text("●", color = ElectricBlue, fontSize = 10.sp)
                                Spacer(Modifier.width(9.dp))
                                Text(status, color = TextMain, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }
    }
}