package at.trakuna.app

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

internal data class IppHttpResponse(val statusCode: Int, val headers: Map<String, String>, val body: ByteArray)

/** Strict, bounded HTTP framing for the small IPP response body. */
internal object IppHttpResponseParser {
    private const val MAX_HEADER_BYTES = 16 * 1024
    private const val MAX_BODY_BYTES = 1024 * 1024

    fun parse(input: InputStream): IppHttpResponse {
        val headerBytes = ByteArrayOutputStream()
        var matched = 0
        val terminator = byteArrayOf(13, 10, 13, 10)
        while (headerBytes.size() < MAX_HEADER_BYTES) {
            val next = input.read()
            if (next < 0) throw IllegalArgumentException("HTTP response ended before headers were complete.")
            headerBytes.write(next)
            if (next == (terminator[matched].toInt() and 0xFF)) {
                matched++
                if (matched == terminator.size) break
            } else {
                matched = if (next == 13) 1 else 0
            }
        }
        if (matched != terminator.size) throw IllegalArgumentException("HTTP response headers exceed the allowed size.")

        val headerText = String(headerBytes.toByteArray(), Charsets.ISO_8859_1).removeSuffix("\r\n\r\n")
        val lines = headerText.split("\r\n")
        val status = Regex("""^HTTP/1\.[01] ([0-9]{3})(?: .*)?$""")
            .matchEntire(lines.firstOrNull().orEmpty())?.groupValues?.get(1)?.toIntOrNull()
            ?: throw IllegalArgumentException("Printer returned an invalid HTTP status line.")
        val headers = linkedMapOf<String, String>()
        lines.drop(1).forEach { line ->
            val colon = line.indexOf(':')
            require(colon > 0) { "Printer returned a malformed HTTP header." }
            val key = line.substring(0, colon).trim().lowercase()
            val value = line.substring(colon + 1).trim()
            require(key.isNotBlank() && key !in headers) { "Printer returned duplicate or empty HTTP headers." }
            headers[key] = value
        }

        val transferEncoding = headers["transfer-encoding"].orEmpty()
        val contentLength = headers["content-length"]?.toLongOrNull()
        val body = when {
            transferEncoding.equals("chunked", ignoreCase = true) -> readChunked(input)
            transferEncoding.isNotBlank() -> throw IllegalArgumentException("Unsupported HTTP transfer encoding.")
            contentLength != null -> {
                require(contentLength in 1..MAX_BODY_BYTES.toLong()) { "IPP response body has an invalid size." }
                readExactly(input, contentLength.toInt())
            }
            headers.containsKey("content-length") -> throw IllegalArgumentException("IPP response has an invalid Content-Length.")
            else -> readUntilEnd(input)
        }
        require(body.isNotEmpty()) { "Printer returned an empty IPP response." }
        return IppHttpResponse(status, headers, body)
    }

    private fun readChunked(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        while (true) {
            val sizeText = readLine(input, 128).substringBefore(';').trim()
            val size = sizeText.toLongOrNull(16)
                ?: throw IllegalArgumentException("Printer returned an invalid HTTP chunk size.")
            if (size == 0L) {
                while (readLine(input, 4096).isNotEmpty()) Unit
                break
            }
            require(size in 1..MAX_BODY_BYTES.toLong() && out.size().toLong() + size <= MAX_BODY_BYTES) {
                "IPP response body exceeds the allowed size."
            }
            out.write(readExactly(input, size.toInt()))
            require(readLine(input, 2).isEmpty()) { "Malformed HTTP chunk terminator." }
        }
        return out.toByteArray()
    }

    private fun readLine(input: InputStream, maxBytes: Int): String {
        val out = ByteArrayOutputStream()
        var previous = -1
        while (out.size() <= maxBytes) {
            val next = input.read()
            if (next < 0) throw IllegalArgumentException("HTTP response ended inside a line.")
            if (previous == 13 && next == 10) {
                val bytes = out.toByteArray()
                return String(bytes.copyOf(bytes.size - 1), Charsets.ISO_8859_1)
            }
            out.write(next)
            previous = next
        }
        throw IllegalArgumentException("HTTP response line exceeds the allowed size.")
    }

    private fun readExactly(input: InputStream, count: Int): ByteArray {
        val out = ByteArray(count)
        var offset = 0
        while (offset < count) {
            val read = input.read(out, offset, count - offset)
            if (read < 0) throw IllegalArgumentException("HTTP response body is truncated.")
            offset += read
        }
        return out
    }

    private fun readUntilEnd(input: InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(4096)
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            require(out.size() + count <= MAX_BODY_BYTES) { "IPP response body exceeds the allowed size." }
            out.write(buffer, 0, count)
        }
        return out.toByteArray()
    }
}

internal data class IppPrinterProbeResult(
    val httpStatus: Int,
    val ippStatus: Int,
    val printerName: String?,
    val makeAndModel: String?,
    val printerState: Int?,
    val stateReasons: List<String>,
    val acceptingJobs: Boolean?,
    val documentFormats: List<String>,
    val media: List<String>
) {
    fun summary(): String {
        val state = when (printerState) {
            3 -> "Bereit/Leerlauf"
            4 -> "Verarbeitet"
            5 -> "Angehalten"
            null -> "unbekannt"
            else -> "Status $printerState"
        }
        val ippStatusText = when (ippStatus) {
            0x0000 -> "OK"
            0x0001 -> "OK (Attribute angepasst)"
            0x0002 -> "OK (Attribute mit Konflikten)"
            else -> "IPP-Status 0x%04X".format(ippStatus)
        }
        return buildList {
            add("IPP-Abfrage: $ippStatusText · HTTP $httpStatus")
            printerName?.let { add("Drucker: $it") }
            makeAndModel?.let { add("Modell: $it") }
            add("Gerätestatus: $state")
            acceptingJobs?.let { add(if (it) "Nimmt Druckaufträge an" else "Nimmt derzeit keine Druckaufträge an") }
            if (stateReasons.isNotEmpty()) add("Statushinweise: ${stateReasons.joinToString(", ")}")
            if (documentFormats.isNotEmpty()) add("Formate: ${documentFormats.take(8).joinToString(", ")}")
            if (media.isNotEmpty()) add("Medien: ${media.take(8).joinToString(", ")}")
        }.joinToString("\n")
    }
}

/** User-initiated Get-Printer-Attributes only. No print jobs or trusted device URLs. */
internal object IppPrinterProbe {
    fun probe(
        host: String,
        port: Int,
        resourcePath: String,
        secure: Boolean,
        connectTimeoutMs: Int = 5000,
        readTimeoutMs: Int = 5000
    ): IppPrinterProbeResult {
        require(port in 1..65535) { "Ungültiger IPP-Port." }
        require(resourcePath.startsWith("/") && resourcePath.length <= 200 &&
            !resourcePath.contains("..") && !resourcePath.contains('\\') &&
            !resourcePath.contains('?') && !resourcePath.contains('#') &&
            !resourcePath.contains('%') && resourcePath.none { it.isISOControl() }) {
            "Der IPP-Ressourcenpfad ist ungültig."
        }
        require(!host.contains('%')) { "IPv6-Zonenkennungen werden für IPP derzeit nicht unterstützt." }

        val resolved = InetAddress.getAllByName(host).toList()
        require(resolved.isNotEmpty() && resolved.all(LocalNetworkAddressPolicy::isAllowed)) {
            "Aus Sicherheitsgründen sind nur lokale/private Druckeradressen erlaubt."
        }

        val scheme = if (secure) "ipps" else "ipp"
        val authorityHost = if (host.contains(':')) "[$host]" else host
        val printerUri = "$scheme://$authorityHost:$port$resourcePath"
        val requestId = 71
        val request = IppProtocolCodec.buildGetPrinterAttributesRequest(printerUri, requestId)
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
                append("Content-Length: ${request.size}\r\n")
                append("Connection: close\r\n\r\n")
            }.toByteArray(Charsets.ISO_8859_1)
            active.getOutputStream().apply {
                write(header)
                write(request)
                flush()
            }

            val http = IppHttpResponseParser.parse(active.getInputStream())
            require(http.statusCode == 200) { "IPP-Endpunkt antwortete mit HTTP ${http.statusCode}." }
            val contentType = http.headers["content-type"].orEmpty()
            require(contentType.substringBefore(';').trim().equals("application/ipp", true)) {
                "Der Endpunkt liefert keine application/ipp-Antwort."
            }
            val ipp = IppProtocolCodec.parseResponse(http.body)
            require(ipp.requestId == requestId) { "IPP-Antwort gehört nicht zu dieser Anfrage." }
            require(ipp.statusCode < 0x0400) {
                "Drucker hat die IPP-Fähigkeitsabfrage abgelehnt (Status 0x%04X).".format(ipp.statusCode)
            }
            return IppPrinterProbeResult(
                httpStatus = http.statusCode,
                ippStatus = ipp.statusCode,
                printerName = ipp.first("printer-name"),
                makeAndModel = ipp.first("printer-make-and-model"),
                printerState = ipp.firstInteger("printer-state"),
                stateReasons = ipp.typedAttributes["printer-state-reasons"].orEmpty().mapNotNull { it.textValue }.distinct(),
                acceptingJobs = ipp.firstBoolean("printer-is-accepting-jobs"),
                documentFormats = ipp.typedAttributes["document-format-supported"].orEmpty().mapNotNull { it.textValue }.distinct(),
                media = ipp.typedAttributes["media-supported"].orEmpty().mapNotNull { it.textValue }.distinct()
            )
        } finally {
            try { active.close() } catch (_: Exception) {}
            if (active !== rawSocket) try { rawSocket.close() } catch (_: Exception) {}
        }
    }
}
