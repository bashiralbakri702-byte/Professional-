package com.example.php.engine

import com.example.data.local.ExecutionLogEntity
import com.example.data.local.LogLevel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.OutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.util.concurrent.ConcurrentHashMap

sealed class ServerRuntimeState {
    data object Stopped : ServerRuntimeState()
    data class Running(val projectId: String, val port: Int, val baseUrl: String) : ServerRuntimeState()
    data class Error(val message: String) : ServerRuntimeState()
}

class LocalPhpHttpServer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val sessionStore = ConcurrentHashMap<String, MutableMap<String, PhpValue>>()
    private val interpreter = PhpInterpreter(sessionStore)

    private var serverSocket: ServerSocket? = null
    private var acceptJob: Job? = null

    private val _state = MutableStateFlow<ServerRuntimeState>(ServerRuntimeState.Stopped)
    val state: StateFlow<ServerRuntimeState> = _state.asStateFlow()

    @Volatile
    private var activeProjectId: String = ""
    @Volatile
    private var activeProjectRoot: File = File("/")
    @Volatile
    private var activeEntryFile: String = "index.php"
    @Volatile
    private var activeDisplayErrors: Boolean = true
    @Volatile
    private var onLogCallback: ((ExecutionLogEntity) -> Unit)? = null

    fun start(
        projectId: String,
        projectRoot: File,
        entryFile: String,
        preferredPort: Int,
        displayErrors: Boolean,
        onLog: (ExecutionLogEntity) -> Unit,
    ): ServerRuntimeState {
        stop()

        activeProjectId = projectId
        activeProjectRoot = projectRoot.canonicalFile
        activeEntryFile = entryFile
        activeDisplayErrors = displayErrors
        onLogCallback = onLog

        val boundSocket = bindAvailableSocket(preferredPort)
        if (boundSocket == null) {
            val err = ServerRuntimeState.Error("تعذر فتح منفذ الشبكة المحلي")
            _state.value = err
            return err
        }

        serverSocket = boundSocket
        val actualPort = boundSocket.localPort
        val runningState = ServerRuntimeState.Running(
            projectId = projectId,
            port = actualPort,
            baseUrl = "http://127.0.0.1:$actualPort",
        )
        _state.value = runningState

        onLog(
            ExecutionLogEntity(
                projectId = projectId,
                level = LogLevel.CONSOLE.name,
                statusCode = 0,
                message = "تم تشغيل خادم PHP المحلي على http://127.0.0.1:$actualPort",
            ),
        )

        acceptJob = scope.launch {
            while (isActive && !boundSocket.isClosed) {
                try {
                    val client = boundSocket.accept()
                    launch { handleClient(client, actualPort) }
                } catch (_: Exception) {
                    if (boundSocket.isClosed) break
                }
            }
        }
        return runningState
    }

    fun updateProjectConfig(entryFile: String, displayErrors: Boolean) {
        activeEntryFile = entryFile
        activeDisplayErrors = displayErrors
    }

    fun stop() {
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        _state.value = ServerRuntimeState.Stopped
    }

    private fun bindAvailableSocket(preferredPort: Int): ServerSocket? {
        val candidates = listOf(preferredPort, preferredPort + 1, preferredPort + 2, 8088, 8090, 0)
        for (port in candidates) {
            try {
                return ServerSocket(port, 50, InetAddress.getByName("127.0.0.1"))
            } catch (_: Exception) {
                // try next
            }
        }
        return null
    }

    private fun handleClient(socket: Socket, port: Int) {
        socket.use { client ->
            client.soTimeout = 10_000
            val input = BufferedInputStream(client.getInputStream())
            val output = client.getOutputStream()

            val requestLine = readLineAscii(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val rawUri = parts[1]

            val headers = linkedMapOf<String, String>()
            while (true) {
                val line = readLineAscii(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    headers[line.substring(0, colon).trim().lowercase()] = line.substring(colon + 1).trim()
                }
            }

            val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 4 * 1024 * 1024) ?: 0
            val bodyBytes = ByteArray(contentLength)
            var totalRead = 0
            while (totalRead < contentLength) {
                val n = input.read(bodyBytes, totalRead, contentLength - totalRead)
                if (n <= 0) break
                totalRead += n
            }
            val rawBody = String(bodyBytes, 0, totalRead, Charsets.UTF_8)

            val qIdx = rawUri.indexOf('?')
            val pathPart = if (qIdx >= 0) rawUri.substring(0, qIdx) else rawUri
            val queryString = if (qIdx >= 0) rawUri.substring(qIdx + 1) else ""

            val queryParams = parseUrlEncoded(queryString)
            val contentType = headers["content-type"] ?: ""
            val postParams = when {
                method == "POST" && contentType.contains("application/x-www-form-urlencoded", true) ->
                    parseUrlEncoded(rawBody)
                method == "POST" && contentType.contains("multipart/form-data", true) ->
                    parseMultipartForm(rawBody, contentType)
                else -> emptyMap()
            }
            val cookies = parseCookies(headers["cookie"] ?: "")

            val startMs = System.currentTimeMillis()
            val cleanRelPath = URLDecoder.decode(pathPart, "UTF-8").trimStart('/')
            val targetFile = resolveTargetFile(cleanRelPath)

            if (targetFile == null || !targetFile.exists()) {
                val duration = System.currentTimeMillis() - startMs
                writeHttpResponse(
                    output = output,
                    statusCode = 404,
                    headers = mapOf("Content-Type" to "text/html; charset=UTF-8"),
                    setCookies = emptyList(),
                    body = "<html><body style='background:#0b0f17;color:#f87171;font-family:monospace;padding:24px;'><h2>404 Not Found</h2><p>File not found: /$cleanRelPath</p></body></html>".toByteArray(),
                )
                emitLog(LogLevel.HTTP, 404, "$method $rawUri — 404 ($duration ms)", cleanRelPath, null, duration)
                return
            }

            if (targetFile.extension.equals("php", ignoreCase = true)) {
                val phpReq = PhpHttpRequest(
                    method = method,
                    requestUri = rawUri,
                    scriptPath = targetFile.absolutePath,
                    queryParams = queryParams,
                    postParams = postParams,
                    cookies = cookies,
                    headers = headers,
                    rawBody = rawBody,
                    serverPort = port,
                )
                val execResult = interpreter.executeScript(
                    projectRoot = activeProjectRoot,
                    entryScript = targetFile,
                    request = phpReq,
                    displayErrors = activeDisplayErrors,
                )
                val duration = System.currentTimeMillis() - startMs

                writeHttpResponse(
                    output = output,
                    statusCode = execResult.statusCode,
                    headers = execResult.headers,
                    setCookies = execResult.setCookies,
                    body = execResult.body.toByteArray(Charsets.UTF_8),
                )

                val relScript = targetFile.relativeTo(activeProjectRoot).path.replace(File.separatorChar, '/')
                emitLog(LogLevel.HTTP, execResult.statusCode, "$method $rawUri — ${execResult.statusCode} (${duration}ms)", relScript, null, duration)
                execResult.errors.forEach { err ->
                    emitLog(
                        if (err.isError) LogLevel.PHP_ERROR else LogLevel.PHP_WARNING,
                        execResult.statusCode,
                        err.message,
                        err.fileRelativePath,
                        err.line,
                        0L,
                    )
                }
                execResult.consoleLogs.forEach { log ->
                    emitLog(LogLevel.CONSOLE, 0, log.message, log.fileRelativePath, log.line, 0L)
                }
                execResult.sqlLogs.forEach { sql ->
                    emitLog(LogLevel.SQL, 0, sql, relScript, null, 0L)
                }
            } else {
                val bytes = targetFile.readBytes()
                val mime = mimeTypeFor(targetFile.extension)
                val duration = System.currentTimeMillis() - startMs
                writeHttpResponse(
                    output = output,
                    statusCode = 200,
                    headers = mapOf("Content-Type" to mime),
                    setCookies = emptyList(),
                    body = bytes,
                )
                emitLog(LogLevel.HTTP, 200, "$method $rawUri — 200 (${duration}ms)", cleanRelPath, null, duration)
            }
        }
    }

    private fun resolveTargetFile(cleanRelPath: String): File? {
        val root = activeProjectRoot
        if (cleanRelPath.isEmpty()) {
            val entry = File(root, activeEntryFile).canonicalFile
            if (entry.path.startsWith(root.path) && entry.isFile) return entry
            val fallbackIndex = File(root, "index.php")
            if (fallbackIndex.isFile) return fallbackIndex
            val fallbackHtml = File(root, "index.html")
            if (fallbackHtml.isFile) return fallbackHtml
            return null
        }

        val candidate = File(root, cleanRelPath).canonicalFile
        if (!candidate.path.startsWith(root.path)) return null

        if (candidate.isFile) return candidate
        if (candidate.isDirectory) {
            val idxPhp = File(candidate, "index.php")
            if (idxPhp.isFile) return idxPhp
            val idxHtml = File(candidate, "index.html")
            if (idxHtml.isFile) return idxHtml
        }
        // Front-controller fallback (useful for Laravel/router-style clean URLs)
        val entry = File(root, activeEntryFile).canonicalFile
        if (entry.isFile) return entry
        return null
    }

    private fun emitLog(
        level: LogLevel,
        statusCode: Int,
        message: String,
        filePath: String?,
        line: Int?,
        durationMs: Long,
    ) {
        onLogCallback?.invoke(
            ExecutionLogEntity(
                projectId = activeProjectId,
                level = level.name,
                statusCode = statusCode,
                message = message,
                filePath = filePath,
                lineNumber = line,
                durationMs = durationMs,
            ),
        )
    }

    private fun writeHttpResponse(
        output: OutputStream,
        statusCode: Int,
        headers: Map<String, String>,
        setCookies: List<String>,
        body: ByteArray,
    ) {
        val reason = when (statusCode) {
            200 -> "OK"
            201 -> "Created"
            302 -> "Found"
            400 -> "Bad Request"
            404 -> "Not Found"
            500 -> "Internal Server Error"
            else -> "Status"
        }
        val sb = StringBuilder()
        sb.append("HTTP/1.1 $statusCode $reason\r\n")
        headers.forEach { (k, v) ->
            if (!k.equals("Content-Length", true) && !k.equals("Connection", true)) {
                sb.append("$k: $v\r\n")
            }
        }
        setCookies.forEach { cookie ->
            sb.append("Set-Cookie: $cookie\r\n")
        }
        sb.append("Content-Length: ${body.size}\r\n")
        sb.append("Connection: close\r\n\r\n")
        output.write(sb.toString().toByteArray(Charsets.US_ASCII))
        output.write(body)
        output.flush()
    }

    private fun readLineAscii(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else baos.toString("UTF-8")
            }
            if (b == '\n'.code) break
            if (b != '\r'.code) baos.write(b)
        }
        return baos.toString("UTF-8")
    }

    private fun parseUrlEncoded(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val map = linkedMapOf<String, String>()
        raw.split('&').forEach { pair ->
            if (pair.isNotBlank()) {
                val eq = pair.indexOf('=')
                if (eq >= 0) {
                    val k = URLDecoder.decode(pair.substring(0, eq), "UTF-8")
                    val v = URLDecoder.decode(pair.substring(eq + 1), "UTF-8")
                    map[k] = v
                } else {
                    map[URLDecoder.decode(pair, "UTF-8")] = ""
                }
            }
        }
        return map
    }

    private fun parseMultipartForm(raw: String, contentType: String): Map<String, String> {
        val boundary = contentType.substringAfter("boundary=", "").trim().trim('"')
        if (boundary.isBlank()) return emptyMap()
        val map = linkedMapOf<String, String>()
        raw.split("--$boundary").forEach { part ->
            val headerEnd = part.indexOf("\r\n\r\n")
            if (headerEnd > 0) {
                val partHeaders = part.substring(0, headerEnd)
                val nameMatch = Regex("""name="([^"]+)"""").find(partHeaders)
                if (nameMatch != null) {
                    val fieldName = nameMatch.groupValues[1]
                    val value = part.substring(headerEnd + 4).removeSuffix("\r\n")
                    map[fieldName] = value
                }
            }
        }
        return map
    }

    private fun parseCookies(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        val map = linkedMapOf<String, String>()
        raw.split(';').forEach { part ->
            val eq = part.indexOf('=')
            if (eq > 0) {
                map[part.substring(0, eq).trim()] = part.substring(eq + 1).trim()
            }
        }
        return map
    }

    private fun mimeTypeFor(ext: String): String = when (ext.lowercase()) {
        "html", "htm" -> "text/html; charset=UTF-8"
        "css" -> "text/css; charset=UTF-8"
        "js", "mjs" -> "application/javascript; charset=UTF-8"
        "json" -> "application/json; charset=UTF-8"
        "svg" -> "image/svg+xml"
        "png" -> "image/png"
        "jpg", "jpeg" -> "image/jpeg"
        "gif" -> "image/gif"
        "webp" -> "image/webp"
        "woff2" -> "font/woff2"
        "woff" -> "font/woff"
        "txt", "md", "sql", "xml" -> "text/plain; charset=UTF-8"
        else -> "application/octet-stream"
    }
}
