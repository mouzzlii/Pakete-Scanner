package at.trakuna.app

import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

internal data class IppPrintJobResult(
    val jobId: Int?,
    val jobState: Int?,
    val statusCode: Int
) {
    fun summary(): String = buildString {
        append("Druckauftrag vom Drucker angenommen (IPP-Status 0x%04X)".format(statusCode))
        jobId?.let { append(" · Auftragsnummer ${it}") }
        jobState?.let { append(" · Druckerstatus ${it}") }
    }
}

/**
 * Sends PDF only after the printer explicitly advertised application/pdf.
 * Network targets are restricted to local/private addresses and TLS uses the
 * platform trust store with hostname verification.
 */
internal object IppPrintJobSender {
    fun sendPdf(
        host: String,
        port: Int,
        resourcePath: String,
        secure: Boolean,
        mediaKeyword: String,
        pdfBytes: ByteArray,
        connectTimeoutMs: Int = 5000,
        readTimeoutMs: Int = 15000
    ): IppPrintJobResult {
        require(port in 1..65535) { "Ungültiger IPP-Port." }
        require(pdfBytes.size in 6..MAX_PDF_BYTES) { "PDF-Etikett hat eine ungültige Größe." }
        require(pdfBytes.copyOfRange(0, 5).contentEquals("%PDF-".toByteArray(Charsets.US_ASCII))) {
            "Die Druckdatei ist kein PDF-Etikett."
        }
        require(resourcePath.startsWith("/") && resourcePath.length <= 200 &&
            !resourcePath.contains("..") && !resourcePath.contains('\\') &&
            !resourcePath.contains('?') && !resourcePath.contains('#') &&
            resourcePath.none { it.isISOControl() }) {
            "Der IPP-Ressourcenpfad ist ungültig."
        }
        require(!host.contains('%')) { "IPv6-Zonenkennungen werden derzeit nicht unterstützt." }

        val resolved = InetAddress.getAllByName(host).toList()
        require(resolved.isNotEmpty() && resolved.all(LocalNetworkAddressPolicy::isAllowed)) {
            "Aus Sicherheitsgründen sind nur lokale/private Druckeradressen erlaubt."
        }

        val scheme = if (secure) "ipps" else "ipp"
        val authorityHost = if (host.contains(':')) "[$host]" else host
        val printerUri = "$scheme://$authorityHost:$port$resourcePath"
        val requestId = 72
        val ippRequest = IppProtocolCodec.buildPrintJobRequest(
            printerUri = printerUri,
            documentFormat = "application/pdf",
            jobName = "TRAKUNA Versandetikett",
            mediaKeyword = mediaKeyword,
            requestId = requestId
        )
        val bodyLength = ippRequest.size.toLong() + pdfBytes.size
        val rawSocket = Socket()
        var active: Socket = rawSocket
        try {
            rawSocket.connect(InetSocketAddress(resolved.first(), port), connectTimeoutMs)
            rawSocket.soTimeout = readTimeoutMs
            if (secure) {
                val tls = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                    .createSocket(rawSocket, host, port, true) as SSLSocket
                tls.soTimeout = readTimeoutMs
                tls.sslParameters = tls.sslParameters.apply { endpointIdentificationAlgorithm = "HTTPS" }
                tls.startHandshake()
                active = tls
            }
            val hostHeader = if (host.contains(':')) "[$host]" else host
            val header = buildString {
                append("POST $resourcePath HTTP/1.1\r\n")
                append("Host: $hostHeader:$port\r\n")
                append("Content-Type: application/ipp\r\n")
                append("Accept: application/ipp\r\n")
                append("Content-Length: $bodyLength\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.ISO_8859_1)
            active.getOutputStream().apply {
                write(header)
                write(ippRequest)
                write(pdfBytes)
                flush()
            }

            val http = IppHttpResponseParser.parse(active.getInputStream())
            require(http.statusCode == 200) {
                when (http.statusCode) {
                    401, 403 -> "Drucker verlangt eine Anmeldung, die TRAKUNA derzeit nicht unterstützt."
                    else -> "IPP-Drucker antwortete mit HTTP ${http.statusCode}."
                }
            }
            require(http.headers["content-type"].orEmpty().substringBefore(';').trim()
                .equals("application/ipp", true)) {
                "Der Drucker hat keine gültige IPP-Antwort zurückgegeben."
            }
            val response = IppProtocolCodec.parseResponse(http.body)
            require(response.requestId == requestId) { "IPP-Antwort gehört nicht zu diesem Druckauftrag." }
            require(response.statusCode == 0x0000) {
                "Drucker hat Attribute ignoriert, angepasst oder den Auftrag abgelehnt (IPP-Status 0x%04X).".format(response.statusCode)
            }
            val jobId = response.firstInteger("job-id")
            require(jobId != null && jobId > 0) {
                "Drucker hat keine gültige Auftragsnummer zurückgegeben; Annahme nicht bestätigt."
            }
            return IppPrintJobResult(
                jobId = jobId,
                jobState = response.firstInteger("job-state"),
                statusCode = response.statusCode
            )
        } finally {
            try { active.close() } catch (_: Exception) {}
            if (active !== rawSocket) try { rawSocket.close() } catch (_: Exception) {}
        }
    }

    private const val MAX_PDF_BYTES = 20 * 1024 * 1024
}
