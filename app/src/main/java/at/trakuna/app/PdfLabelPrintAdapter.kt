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

/**
 * Passes the original PDF bytes to Android's print framework.
 *
 * The adapter deliberately rejects partial page selections: without parsing and
 * rewriting the PDF it cannot safely remove unselected pages from the document.
 */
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
            closeDestination(destination)
            callback.onWriteCancelled()
            return
        }
        if (pages.isEmpty()) {
            closeDestination(destination)
            callback.onWriteFinished(emptyArray())
            return
        }
        val requestsAllPages = pages.size == 1 &&
            pages[0].start == PageRange.ALL_PAGES.start &&
            pages[0].end == PageRange.ALL_PAGES.end
        if (!requestsAllPages) {
            closeDestination(destination)
            callback.onWriteFailed(
                "Teilseitendruck wird für unveränderte PDFs nicht unterstützt. Bitte „Alle Seiten“ auswählen."
            )
            return
        }

        try {
            var cancelledDuringWrite = false
            ParcelFileDescriptor.AutoCloseOutputStream(destination).use { output ->
                var offset = 0
                while (offset < pdfBytes.size) {
                    if (cancellationSignal.isCanceled) {
                        cancelledDuringWrite = true
                        break
                    }
                    val count = minOf(8192, pdfBytes.size - offset)
                    output.write(pdfBytes, offset, count)
                    offset += count
                }
                if (!cancelledDuringWrite) output.flush()
            }
            if (cancelledDuringWrite || cancellationSignal.isCanceled) {
                callback.onWriteCancelled()
            } else {
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            }
        } catch (_: FileNotFoundException) {
            callback.onWriteFailed("PDF-Zieldatei konnte nicht geöffnet werden.")
        } catch (_: Exception) {
            if (cancellationSignal.isCanceled) {
                callback.onWriteCancelled()
            } else {
                callback.onWriteFailed("PDF-Etikett konnte nicht an den Android-Druckdienst übergeben werden.")
            }
        }
    }

    private fun closeDestination(destination: ParcelFileDescriptor) {
        try {
            destination.close()
        } catch (_: Exception) {
            // The framework may already have closed the descriptor.
        }
    }
}
