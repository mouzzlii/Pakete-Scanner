package at.trakuna.app

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintAttributes
import java.io.ByteArrayOutputStream
import java.io.FileNotFoundException
import java.io.InputStream

internal const val MAX_LABEL_PDF_BYTES = 20 * 1024 * 1024

/** Reads a user-selected PDF label with a strict size limit and basic PDF signature check. */
internal fun readPdfLabel(input: InputStream, maxBytes: Int = MAX_LABEL_PDF_BYTES): ByteArray {
    require(maxBytes >= 5) { "PDF-Grenze ist ungültig." }
    val output = ByteArrayOutputStream()
    val buffer = ByteArray(8192)
    while (true) {
        val count = input.read(buffer)
        if (count < 0) break
        require(output.size() + count <= maxBytes) {
            "Das PDF-Etikett ist größer als das erlaubte Limit von 20 MB."
        }
        output.write(buffer, 0, count)
    }
    val bytes = output.toByteArray()
    require(bytes.size >= 5 && bytes.copyOfRange(0, 5).contentEquals("%PDF-".toByteArray(Charsets.US_ASCII))) {
        "Die ausgewählte Datei ist kein gültiges PDF-Etikett."
    }
    return bytes
}

/** Passes the original PDF bytes to Android's print framework. */
internal class PdfLabelPrintAdapter(
    private val pdfBytes: ByteArray,
    private val documentName: String
) : PrintDocumentAdapter() {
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
        val safeName = documentName
            .substringAfterLast('/')
            .filter { it.isLetterOrDigit() || it == '-' || it == '_' || it == '.' }
            .take(80)
            .ifBlank { "TRAKUNA-Versandlabel.pdf" }
        val info = PrintDocumentInfo.Builder(safeName)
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
            callback.onWriteCancelled()
            return
        }
        try {
            ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
                output.write(pdfBytes)
                output.flush()
            }
            callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (_: FileNotFoundException) {
            callback.onWriteFailed("PDF-Zieldatei konnte nicht geöffnet werden.")
        } catch (_: Exception) {
            callback.onWriteFailed("PDF-Etikett konnte nicht an den Android-Druckdienst übergeben werden.")
        }
    }
}
