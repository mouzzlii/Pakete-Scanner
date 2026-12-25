package at.trakuna.app

import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.graphics.pdf.PdfRenderer
import java.io.File
import java.io.FileOutputStream

/**
 * Passes the carrier-generated PDF through unchanged. Page geometry remains the
 * manufacturer's source of truth; the app must not enlarge Hermes labels to a
 * generic DPD/GLS format or crop any carrier label.
 */
class PartnerLabelPrintAdapter(
    private val source: File,
    private val expectedSha256: String,
    private val expectedPages: Int
) : PrintDocumentAdapter() {
    private fun pageCount(): Int {
        val descriptor = ParcelFileDescriptor.open(source, ParcelFileDescriptor.MODE_READ_ONLY)
        return descriptor.use { fd -> PdfRenderer(fd).use { renderer -> renderer.pageCount } }
    }

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onLayoutCancelled()
            return
        }
        try {
            PartnerLabelPdfIntegrity.readVerified(source, expectedSha256)
            val pages = pageCount()
            require(pages == expectedPages) { "PDF page count changed" }
            val info = PrintDocumentInfo.Builder(source.name)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pages)
                .build()
            callback?.onLayoutFinished(info, true)
        } catch (_: Exception) {
            callback?.onLayoutFailed("Hersteller-PDF kann nicht gelesen werden.")
        }
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?
    ) {
        if (destination == null || cancellationSignal?.isCanceled == true) {
            callback?.onWriteCancelled()
            return
        }
        if (!PartnerLabelArchiveRules.fullDocumentRequested(pages?.map { it.start..it.end }, expectedPages)) {
            callback?.onWriteFailed("Bitte alle Seiten auswählen. Ein Hersteller-Original-PDF darf nicht zugeschnitten werden.")
            return
        }
        try {
            // Buffer and verify the complete original first; never write a stale or altered PDF.
            val original = PartnerLabelPdfIntegrity.readVerified(source, expectedSha256)
            FileOutputStream(destination.fileDescriptor).use { output ->
                var offset = 0
                while (offset < original.size) {
                    if (cancellationSignal?.isCanceled == true) {
                        callback?.onWriteCancelled()
                        return
                    }
                    val count = minOf(16 * 1024, original.size - offset)
                    output.write(original, offset, count)
                    offset += count
                }
                output.flush()
            }
            if (cancellationSignal?.isCanceled == true) callback?.onWriteCancelled()
            else callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (_: Exception) {
            callback?.onWriteFailed("Hersteller-PDF konnte nicht an den Druckdienst übergeben werden.")
        }
    }
}
