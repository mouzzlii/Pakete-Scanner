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
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Passes the carrier-generated PDF through unchanged. Page geometry remains the
 * manufacturer's source of truth; the app must not enlarge Hermes labels to a
 * generic DPD/GLS format or crop any carrier label.
 */
class PartnerLabelPrintAdapter(private val source: File) : PrintDocumentAdapter() {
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
            val pages = pageCount()
            require(pages > 0) { "PDF contains no pages" }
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
        try {
            FileInputStream(source).use { input ->
                FileOutputStream(destination.fileDescriptor).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        if (cancellationSignal?.isCanceled == true) {
                            callback?.onWriteCancelled()
                            return
                        }
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                    }
                    output.flush()
                }
            }
            callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
        } catch (_: Exception) {
            callback?.onWriteFailed("Hersteller-PDF konnte nicht an den Druckdienst übergeben werden.")
        }
    }
}
