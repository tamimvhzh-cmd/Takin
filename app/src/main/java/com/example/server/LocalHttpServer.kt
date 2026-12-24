package com.example.server

import android.content.Context
import android.net.Uri
import com.example.data.HistoryRepository
import com.example.data.LinkStatus
import com.example.data.ServerState
import com.example.data.SharedLinkEntity
import com.example.data.computeStatus
import com.example.data.formatBytes
import com.example.data.formatCountdown
import com.example.data.isServeable
import com.example.data.sanitizeFileName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLEncoder
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger

class LocalHttpServer(
    private val context: Context,
    private val repository: HistoryRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val executor = Executors.newCachedThreadPool()
    private val activeTransfers = AtomicInteger(0)

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var running = false

    private val _state = MutableStateFlow(refreshNetworkInfo(ServerState()))
    val state: StateFlow<ServerState> = _state.asStateFlow()

    fun refreshIp() {
        _state.update { refreshNetworkInfo(it) }
    }

    @Synchronized
    fun start(preferredPort: Int = 8080): Boolean {
        if (running) {
            refreshIp()
            return true
        }
        _state.update { it.copy(isStarting = true, errorMessage = null) }

        var boundSocket: ServerSocket? = null
        var boundPort = preferredPort
        var lastError: Exception? = null

        for (candidate in preferredPort..(preferredPort + 8).coerceAtMost(65535)) {
            try {
                boundSocket = ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress("0.0.0.0", candidate))
                }
                boundPort = candidate
                break
            } catch (e: Exception) {
                lastError = e
            }
        }

        if (boundSocket == null) {
            _state.update {
                it.copy(
                    isRunning = false,
                    isStarting = false,
                    errorMessage = "Could not bind port $preferredPort: ${lastError?.localizedMessage ?: "busy"}"
                )
            }
            return false
        }

        serverSocket = boundSocket
        running = true
        val (ip, hasNetwork) = NetworkUtils.findLocalIpAddress()
        val isWifi = NetworkUtils.isWifiActive(context) || hasNetwork

        _state.value = ServerState(
            isRunning = true,
            isStarting = false,
            hostIp = ip,
            port = boundPort,
            activeTransfers = 0,
            errorMessage = null,
            isWifiConnected = isWifi
        )

        scope.launch {
            repository.logServerEvent(true, "Listening on http://$ip:$boundPort")
        }

        executor.execute {
            while (running) {
                try {
                    val client = boundSocket.accept()
                    executor.execute { handleClient(client) }
                } catch (_: Exception) {
                    if (!running) break
                }
            }
        }
        return true
    }

    @Synchronized
    fun stop() {
        if (!running && serverSocket == null) return
        running = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        activeTransfers.set(0)
        _state.update {
            refreshNetworkInfo(
                it.copy(isRunning = false, isStarting = false, activeTransfers = 0)
            )
        }
        scope.launch {
            repository.logServerEvent(false, "Server stopped by user")
        }
    }

    private fun refreshNetworkInfo(current: ServerState): ServerState {
        val (ip, hasNet) = NetworkUtils.findLocalIpAddress()
        val isWifi = NetworkUtils.isWifiActive(context) || hasNet
        return current.copy(hostIp = ip, isWifiConnected = isWifi)
    }

    private fun handleClient(socket: Socket) {
        socket.use { client ->
            runCatching {
                client.soTimeout = 30_000
                val reader = BufferedReader(InputStreamReader(client.getInputStream()))
                val output = client.getOutputStream()

                val requestLine = reader.readLine() ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) {
                    sendHtml(output, 400, "Bad Request", renderStatusPage("Invalid Request", "Malformed HTTP request line."))
                    return
                }
                val method = parts[0].uppercase()
                val rawTarget = parts[1]

                val headers = HashMap<String, String>()
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(':')
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase()] = line.substring(idx + 1).trim()
                    }
                }

                if (method != "GET" && method != "HEAD") {
                    sendHtml(output, 405, "Method Not Allowed", renderStatusPage("Method Not Allowed", "Only GET and HEAD are supported."))
                    return
                }

                val path = rawTarget.substringBefore('?')
                val query = if (rawTarget.contains('?')) rawTarget.substringAfter('?') else ""
                val isRawDownload = query.split('&').any { it == "raw=1" || it == "download=1" }
                val rangeHeader = headers["range"]
                val userAgent = parseFriendlyClient(headers["user-agent"])

                when {
                    path == "/" || path == "/index.html" -> {
                        val links = kotlinx.coroutines.runBlocking {
                            repository.allLinks.first().filter { it.isServeable() }
                        }
                        val html = renderIndexPage(links)
                        sendHtml(output, 200, "OK", html, headOnly = method == "HEAD")
                    }

                    path.startsWith("/d/") -> {
                        val token = path.removePrefix("/d/").substringBefore('/').trim()
                        if (token.isEmpty()) {
                            sendHtml(output, 404, "Not Found", renderStatusPage("Link Not Found", "No download token was provided."))
                            return
                        }
                        val link = kotlinx.coroutines.runBlocking { repository.getLinkByToken(token) }
                        if (link == null) {
                            sendHtml(output, 404, "Not Found", renderStatusPage("Link Not Found", "This download link was deleted or does not exist."))
                            return
                        }

                        val status = link.computeStatus()
                        when (status) {
                            LinkStatus.PAUSED -> {
                                sendHtml(
                                    output, 423, "Locked",
                                    renderStatusPage("Link Paused", "The owner temporarily paused downloads for \"${escapeHtml(link.displayTitle)}\"."),
                                    headOnly = method == "HEAD"
                                )
                                return
                            }
                            LinkStatus.EXPIRED -> {
                                sendHtml(
                                    output, 410, "Gone",
                                    renderStatusPage("Link Expired", "This link for \"${escapeHtml(link.displayTitle)}\" has expired."),
                                    headOnly = method == "HEAD"
                                )
                                return
                            }
                            LinkStatus.LIMIT_REACHED -> {
                                sendHtml(
                                    output, 410, "Gone",
                                    renderStatusPage("Download Limit Reached", "This link has reached its maximum of ${link.maxDownloads} downloads."),
                                    headOnly = method == "HEAD"
                                )
                                return
                            }
                            else -> Unit
                        }

                        if (!isRawDownload) {
                            val html = renderDownloadLandingPage(link)
                            sendHtml(output, 200, "OK", html, headOnly = method == "HEAD")
                        } else {
                            serveFile(
                                output = output,
                                link = link,
                                rangeHeader = rangeHeader,
                                headOnly = method == "HEAD",
                                clientInfo = userAgent
                            )
                        }
                    }

                    else -> {
                        sendHtml(
                            output, 404, "Not Found",
                            renderStatusPage("Not Found", "This path does not exist on Tamim Downloader."),
                            headOnly = method == "HEAD"
                        )
                    }
                }
            }
        }
    }

    private fun serveFile(
        output: OutputStream,
        link: SharedLinkEntity,
        rangeHeader: String?,
        headOnly: Boolean,
        clientInfo: String
    ) {
        val fileSource = resolveSource(link)
        if (fileSource == null) {
            sendHtml(
                output, 404, "Not Found",
                renderStatusPage("File Unavailable", "The original file could not be read from this device. It may have been moved or permission expired.")
            )
            return
        }

        val totalLength = fileSource.length
        var start = 0L
        var end = (totalLength - 1L).coerceAtLeast(0L)
        var isPartial = false

        if (rangeHeader != null && rangeHeader.startsWith("bytes=") && totalLength > 0L) {
            val rangeSpec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
            val dashIdx = rangeSpec.indexOf('-')
            if (dashIdx >= 0) {
                val startStr = rangeSpec.substring(0, dashIdx).trim()
                val endStr = rangeSpec.substring(dashIdx + 1).trim()
                val parsedStart = startStr.toLongOrNull()
                val parsedEnd = endStr.toLongOrNull()
                if (parsedStart != null) {
                    start = parsedStart.coerceIn(0L, totalLength - 1L)
                    end = (parsedEnd ?: (totalLength - 1L)).coerceIn(start, totalLength - 1L)
                    isPartial = true
                } else if (parsedEnd != null) {
                    val suffix = parsedEnd.coerceAtMost(totalLength)
                    start = (totalLength - suffix).coerceAtLeast(0L)
                    end = totalLength - 1L
                    isPartial = true
                }
            }
        }

        val contentLength = if (totalLength > 0L) (end - start + 1L) else -1L
        val safeName = sanitizeFileName(link.originalFileName).replace("\"", "")
        val encodedName = runCatching {
            URLEncoder.encode(safeName, "UTF-8").replace("+", "%20")
        }.getOrDefault(safeName)

        val statusLine = if (isPartial) "HTTP/1.1 206 Partial Content" else "HTTP/1.1 200 OK"
        val headers = StringBuilder().apply {
            append("$statusLine\r\n")
            append("Content-Type: ${link.mimeType.ifBlank { "application/octet-stream" }}\r\n")
            append("Content-Disposition: attachment; filename=\"$safeName\"; filename*=UTF-8''$encodedName\r\n")
            append("Accept-Ranges: bytes\r\n")
            if (contentLength >= 0L) {
                append("Content-Length: $contentLength\r\n")
            }
            if (isPartial && totalLength > 0L) {
                append("Content-Range: bytes $start-$end/$totalLength\r\n")
            }
            append("Cache-Control: no-store\r\n")
            append("Connection: close\r\n\r\n")
        }

        output.write(headers.toString().toByteArray(Charsets.UTF_8))
        output.flush()

        if (headOnly) {
            fileSource.streamFactory().close()
            return
        }

        val count = activeTransfers.incrementAndGet()
        _state.update { it.copy(activeTransfers = count) }
        var bytesWritten = 0L

        try {
            BufferedInputStream(fileSource.streamFactory(), 64 * 1024).use { input ->
                if (start > 0L) {
                    var toSkip = start
                    while (toSkip > 0L) {
                        val skipped = input.skip(toSkip)
                        if (skipped <= 0L) break
                        toSkip -= skipped
                    }
                }
                val buffer = ByteArray(64 * 1024)
                var remaining = if (contentLength >= 0L) contentLength else Long.MAX_VALUE
                while (remaining > 0L) {
                    val readMax = minOf(buffer.size.toLong(), remaining).toInt()
                    val read = input.read(buffer, 0, readMax)
                    if (read == -1) break
                    output.write(buffer, 0, read)
                    bytesWritten += read
                    if (contentLength >= 0L) remaining -= read
                }
                output.flush()
            }
        } finally {
            val left = activeTransfers.decrementAndGet().coerceAtLeast(0)
            _state.update { it.copy(activeTransfers = left) }
            // Count a full/meaningful download (skip tiny range probe 0-byte requests)
            val shouldRecord = bytesWritten > 0L && (!isPartial || start == 0L)
            if (shouldRecord) {
                scope.launch {
                    repository.recordDownload(link, bytesWritten, clientInfo)
                }
            }
        }
    }

    private data class FileSource(
        val length: Long,
        val streamFactory: () -> InputStream
    )

    private fun resolveSource(link: SharedLinkEntity): FileSource? {
        // 1. Prefer cached/direct file path when available
        link.cachedFilePath?.let { path ->
            val file = File(path)
            if (file.exists() && file.canRead()) {
                return FileSource(file.length()) { FileInputStream(file) }
            }
        }
        // 2. Fallback to persisted content:// URI
        link.sourceUri?.let { uriStr ->
            val uri = runCatching { Uri.parse(uriStr) }.getOrNull() ?: return null
            val testOk = runCatching {
                context.contentResolver.openInputStream(uri)?.use { true } ?: false
            }.getOrDefault(false)
            if (testOk) {
                val len = runCatching {
                    context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: link.sizeBytes
                }.getOrDefault(link.sizeBytes)
                return FileSource(if (len > 0L) len else link.sizeBytes) {
                    context.contentResolver.openInputStream(uri)
                        ?: throw IllegalStateException("URI stream unavailable")
                }
            }
        }
        return null
    }

    private fun sendHtml(
        output: OutputStream,
        code: Int,
        reason: String,
        html: String,
        headOnly: Boolean = false
    ) {
        val bytes = html.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.UTF_8))
        if (!headOnly) {
            output.write(bytes)
        }
        output.flush()
    }

    private fun parseFriendlyClient(userAgent: String?): String {
        if (userAgent.isNullOrBlank()) return "Browser"
        val os = when {
            userAgent.contains("Android", true) -> "Android"
            userAgent.contains("iPhone", true) || userAgent.contains("iPad", true) -> "iOS"
            userAgent.contains("Windows", true) -> "Windows"
            userAgent.contains("Mac OS", true) -> "macOS"
            userAgent.contains("Linux", true) -> "Linux"
            else -> "Device"
        }
        val browser = when {
            userAgent.contains("Edg", true) -> "Edge"
            userAgent.contains("Chrome", true) -> "Chrome"
            userAgent.contains("Firefox", true) -> "Firefox"
            userAgent.contains("Safari", true) -> "Safari"
            else -> "Browser"
        }
        return "$browser · $os"
    }

    private fun escapeHtml(input: String): String {
        return input
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
            .replace("'", "&#39;")
    }

    private fun renderBaseShell(title: String, bodyContent: String): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1" />
          <title>${escapeHtml(title)} · Tamim Downloader</title>
          <style>
            * { box-sizing: border-box; margin: 0; padding: 0; }
            body {
              min-height: 100vh;
              background: radial-gradient(circle at top right, #0E2338 0%, #070B12 58%);
              color: #F1F5F9;
              font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
              display: flex; align-items: center; justify-content: center; padding: 24px;
            }
            .card {
              width: 100%; max-width: 460px;
              background: rgba(15, 22, 35, 0.92);
              border: 1px solid #243249;
              border-radius: 24px;
              padding: 28px;
              box-shadow: 0 24px 64px rgba(0, 0, 0, 0.55);
            }
            .brand {
              display: inline-flex; align-items: center; gap: 8px;
              font-size: 12px; letter-spacing: 0.1em; text-transform: uppercase;
              color: #00E5FF; font-weight: 700; margin-bottom: 18px;
            }
            .dot { width: 8px; height: 8px; border-radius: 50%; background: #00E5FF; box-shadow: 0 0 10px #00E5FF; }
            h1 { font-size: 22px; line-height: 1.3; margin-bottom: 8px; word-break: break-word; }
            .sub { color: #94A3B8; font-size: 14px; line-height: 1.5; margin-bottom: 20px; }
            .meta {
              display: grid; grid-template-columns: 1fr 1fr; gap: 10px; margin-bottom: 22px;
            }
            .pill {
              background: #172133; border: 1px solid #243249; border-radius: 14px; padding: 12px;
            }
            .pill-label { font-size: 11px; color: #94A3B8; text-transform: uppercase; letter-spacing: 0.06em; }
            .pill-val { font-size: 14px; font-weight: 600; margin-top: 4px; color: #F1F5F9; word-break: break-word; }
            .btn {
              display: block; width: 100%; text-align: center; text-decoration: none;
              background: linear-gradient(135deg, #00E5FF 0%, #0EA5E9 100%);
              color: #04101A; font-weight: 800; font-size: 15px;
              padding: 15px 20px; border-radius: 16px;
              box-shadow: 0 10px 28px rgba(0, 229, 255, 0.28);
            }
            .item {
              display: flex; align-items: center; justify-content: space-between; gap: 12px;
              padding: 14px; background: #172133; border: 1px solid #243249;
              border-radius: 14px; margin-bottom: 10px; text-decoration: none; color: #F1F5F9;
            }
            .item:hover { border-color: #00E5FF; }
            .item-meta { color: #94A3B8; font-size: 12px; margin-top: 2px; }
            .chip {
              background: rgba(0, 229, 255, 0.14); color: #7CF3FF;
              border-radius: 999px; padding: 4px 10px; font-size: 11px; font-weight: 700;
            }
            .footer { margin-top: 18px; text-align: center; font-size: 12px; color: #64748B; }
          </style>
        </head>
        <body>
          <div class="card">
            <div class="brand"><span class="dot"></span> Tamim Downloader</div>
            $bodyContent
            <div class="footer">Direct Wi-Fi transfer · Zero compression</div>
          </div>
        </body>
        </html>
    """.trimIndent()

    private fun renderDownloadLandingPage(link: SharedLinkEntity): String {
        val safeTitle = escapeHtml(link.displayTitle)
        val safeFile = escapeHtml(link.originalFileName)
        val category = escapeHtml(link.fileCategory().label)
        val size = escapeHtml(formatBytes(link.sizeBytes))
        val expiry = escapeHtml(formatCountdown(link.expiresAt))
        val downloads = if (link.maxDownloads != null) {
            "${link.downloadCount} / ${link.maxDownloads}"
        } else {
            link.downloadCount.toString()
        }
        return renderBaseShell(
            link.displayTitle,
            """
            <h1>$safeTitle</h1>
            <p class="sub">$safeFile</p>
            <div class="meta">
              <div class="pill"><div class="pill-label">Category</div><div class="pill-val">$category</div></div>
              <div class="pill"><div class="pill-label">File Size</div><div class="pill-val">$size</div></div>
              <div class="pill"><div class="pill-label">Downloads</div><div class="pill-val">$downloads</div></div>
              <div class="pill"><div class="pill-label">Availability</div><div class="pill-val">$expiry</div></div>
            </div>
            <a class="btn" href="/d/${escapeHtml(link.token)}?raw=1" download>Download File</a>
            """.trimIndent()
        )
    }

    private fun renderStatusPage(heading: String, message: String): String {
        return renderBaseShell(
            heading,
            """
            <h1>${escapeHtml(heading)}</h1>
            <p class="sub">${escapeHtml(message)}</p>
            <a class="btn" href="/">View Active Links</a>
            """.trimIndent()
        )
    }

    private fun renderIndexPage(links: List<SharedLinkEntity>): String {
        val listHtml = if (links.isEmpty()) {
            "<p class=\"sub\">No active links are currently shared from this device.</p>"
        } else {
            links.joinToString("\n") { link ->
                """
                <a class="item" href="/d/${escapeHtml(link.token)}">
                  <div>
                    <div style="font-weight:600;font-size:14px;">${escapeHtml(link.displayTitle)}</div>
                    <div class="item-meta">${escapeHtml(link.fileCategory().label)} · ${escapeHtml(formatBytes(link.sizeBytes))}</div>
                  </div>
                  <span class="chip">Open</span>
                </a>
                """.trimIndent()
            }
        }
        return renderBaseShell(
            "Active Shares",
            """
            <h1>Active Share Links</h1>
            <p class="sub">${links.size} live file${if (links.size == 1) "" else "s"} ready for instant download.</p>
            $listHtml
            """.trimIndent()
        )
    }
}
