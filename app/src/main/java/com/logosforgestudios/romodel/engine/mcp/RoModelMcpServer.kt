package com.logosforgestudios.romodel.engine.mcp

import android.app.Application
import android.util.Base64
import android.util.Log
import com.logosforgestudios.romodel.engine.io.CrashLogger
import com.logosforgestudios.romodel.engine.math.Vec3
import com.logosforgestudios.romodel.engine.scene.EnvironmentPreset
import com.logosforgestudios.romodel.engine.scene.NodeType
import com.logosforgestudios.romodel.ui.studio.StudioViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.OutputStream
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.net.URI
import java.security.SecureRandom
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory


class RoModelMcpServer(
    private val viewModel: StudioViewModel,
    initialSessionCode: String = generateSessionCode(),
    private val onStatusUpdate: (
        running: Boolean,
        localUrl: String,
        relayConnected: Boolean,
        publicUrl: String,
        requestCount: Int,
        lastAction: String?
    ) -> Unit
) {
    companion object {
        private const val TAG = "RoModelMCP"
        const val DEFAULT_PORT = 8765
        const val DEFAULT_CLOUD_RELAY_URL = "https://romodel-mcp-relay.asrobloxplayz.workers.dev"
        private const val PROTOCOL_VERSION = "2025-03-26"
        private const val SERVER_NAME = "romodel-mcp"
        private const val SERVER_VERSION = "1.3.0"
        private const val SESSION_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val ADD_OBJECT_TYPES: Set<String> = setOf(
            "cube", "box", "uvsphere", "sphere", "icosphere", "cylinder", "cone", "torus",
            "plane", "capsule", "pyramid", "wedge", "cornerwedge", "arch", "stairs", "pipe",
            "gear", "hollowbox", "terrain", "pointlight", "directionallight", "spotlight",
            "arealight", "hemispherelight", "camera", "emptygroup", "empty", "bone",
            "r6rig", "r15rig"
        )

        fun isKnownAddObjectType(type: String): Boolean =
            type.trim().lowercase(Locale.US) in ADD_OBJECT_TYPES

        fun generateSessionCode(length: Int = 6): String {
            val rng = SecureRandom()
            return buildString(length) {
                repeat(length) {
                    append(SESSION_ALPHABET[rng.nextInt(SESSION_ALPHABET.length)])
                }
            }
        }

        fun normalizeBaseUrl(raw: String): String {
            val trimmed = raw.trim().trimEnd('/')
            if (trimmed.isEmpty()) return ""
            return when {
                trimmed.startsWith("https://", ignoreCase = true) ||
                    trimmed.startsWith("http://", ignoreCase = true) -> trimmed
                trimmed.startsWith("wss://", ignoreCase = true) -> "https://" + trimmed.substring(6)
                trimmed.startsWith("ws://", ignoreCase = true) -> "http://" + trimmed.substring(5)
                else -> "https://$trimmed"
            }
        }

        fun buildPublicUrl(baseUrl: String, sessionCode: String): String {
            val base = normalizeBaseUrl(baseUrl).ifEmpty { DEFAULT_CLOUD_RELAY_URL }
            return "$base/mcp/${sessionCode.trim().uppercase(Locale.US)}"
        }

        fun getLocalIpAddress(): String {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val iface = interfaces.nextElement()
                    if (!iface.isUp || iface.isLoopback) continue
                    val addrs = iface.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val ip = addr.hostAddress
                            if (!ip.isNullOrBlank()) return ip
                        }
                    }
                }
                "127.0.0.1"
            }.getOrDefault("127.0.0.1")
        }

        fun buildClientConfigJson(url: String): String = """
{
  "mcpServers": {
    "romodel": {
      "url": "$url"
    }
  }
}
        """.trimIndent()
    }

    private var serverSocket: ServerSocket? = null
    private var scope: CoroutineScope? = null
    private var acceptJob: Job? = null
    private var relayJob: Job? = null
    private var relaySocket: Socket? = null
    private val lifecycleLock = Any()
    private val wsWriteLock = Any()
    private val rng = SecureRandom()

    @Volatile
    var isRunning: Boolean = false
        private set

    @Volatile
    var isRelayConnected: Boolean = false
        private set

    @Volatile
    var port: Int = DEFAULT_PORT
        private set

    @Volatile
    private var boundLoopbackOnly: Boolean = true

    @Volatile
    var sessionCode: String = initialSessionCode.trim().uppercase(Locale.US)
        private set

    @Volatile
    private var relayBaseUrl: String = DEFAULT_CLOUD_RELAY_URL

    private val requestCount = AtomicInteger(0)

    @Volatile
    private var lastAction: String? = null

    fun setSessionCode(newCode: String) {
        val cleaned = newCode.trim().uppercase(Locale.US)
        if (cleaned.length >= 4) {
            sessionCode = cleaned
        }
    }

    fun currentLocalUrl(): String {
        if (!isRunning) return ""
        val host = if (boundLoopbackOnly) "127.0.0.1" else getLocalIpAddress()
        return "http://$host:$port/mcp"
    }

    fun currentPublicUrl(): String = buildPublicUrl(relayBaseUrl, sessionCode)

    private fun ensureScope(): CoroutineScope {
        synchronized(lifecycleLock) {
            val existing = scope
            if (existing != null && existing.isActive) return existing
            return CoroutineScope(SupervisorJob() + Dispatchers.IO).also { scope = it }
        }
    }

    private fun emitStatus(action: String? = lastAction) {
        lastAction = action
        onStatusUpdate(
            isRunning,
            currentLocalUrl(),
            isRelayConnected,
            currentPublicUrl(),
            requestCount.get(),
            lastAction
        )
    }

    fun start(listenPort: Int = DEFAULT_PORT, bindAllInterfaces: Boolean = false): Result<String> {
        synchronized(lifecycleLock) {
            if (isRunning) return Result.success(currentLocalUrl())
            return runCatching {
                val socket = ServerSocket()
                socket.reuseAddress = true
                val bindAddr = if (bindAllInterfaces) {
                    InetSocketAddress(listenPort)
                } else {
                    InetSocketAddress(InetAddress.getByName("127.0.0.1"), listenPort)
                }
                socket.bind(bindAddr)
                serverSocket = socket
                port = socket.localPort
                boundLoopbackOnly = !bindAllInterfaces
                isRunning = true

                val s = ensureScope()
                val url = currentLocalUrl()
                CrashLogger.log("MCP Local Server started at $url")
                emitStatus("Listening on port $port")

                acceptJob = s.launch {
                    while (isActive && isRunning) {
                        try {
                            val client = socket.accept()
                            launch { handleClient(client) }
                        } catch (_: SocketException) {
                            break
                        } catch (e: Throwable) {
                            Log.w(TAG, "MCP accept error: ${e.message}")
                        }
                    }
                }
                url
            }.onFailure { err ->
                isRunning = false
                runCatching { serverSocket?.close() }
                serverSocket = null
                CrashLogger.recordError(viewModel.getApplication<Application>(), "MCP Server Start Failed", err)
                emitStatus("Start failed: ${err.message}")
            }
        }
    }

    fun stop() {
        synchronized(lifecycleLock) {
            isRunning = false
            runCatching { serverSocket?.close() }
            serverSocket = null
            acceptJob?.cancel()
            acceptJob = null
            disconnectRelay(silent = true)
            scope?.cancel()
            scope = null
        }
        CrashLogger.log("MCP Server stopped")
        emitStatus("Stopped")
    }


    fun connectRelay(
        rawBaseUrl: String = DEFAULT_CLOUD_RELAY_URL,
        customSessionCode: String? = null
    ): Result<String> {
        val normalized = normalizeBaseUrl(rawBaseUrl).ifEmpty { DEFAULT_CLOUD_RELAY_URL }
        if (!customSessionCode.isNullOrBlank()) {
            sessionCode = customSessionCode.trim().uppercase(Locale.US)
        }
        relayBaseUrl = normalized
        disconnectRelay(silent = true)

        val publicUrl = currentPublicUrl()
        val s = ensureScope()
        emitStatus("Connecting cloud relay...")

        relayJob = s.launch {
            var backoffMs = 1500L
            while (isActive) {
                try {
                    runRelayConnection(normalized, sessionCode)
                    backoffMs = 1500L
                } catch (e: Throwable) {
                    if (!isActive) break
                    isRelayConnected = false
                    Log.w(TAG, "Cloud relay disconnected: ${e.message}")
                    emitStatus("Relay reconnecting: ${e.message?.take(48) ?: "offline"}")
                }
                if (!isActive) break
                delay(backoffMs)
                backoffMs = (backoffMs * 2L).coerceAtMost(15_000L)
            }
        }
        return Result.success(publicUrl)
    }

    fun disconnectRelay(silent: Boolean = false) {
        relayJob?.cancel()
        relayJob = null
        isRelayConnected = false
        runCatching { relaySocket?.close() }
        relaySocket = null
        if (!silent) {
            CrashLogger.log("MCP Cloud Relay disconnected")
            emitStatus("Cloud relay disconnected")
        }
    }

    private suspend fun runRelayConnection(baseHttpsUrl: String, code: String) {
        val uri = URI(baseHttpsUrl)
        val isTls = uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("wss", ignoreCase = true)
        val host = uri.host ?: error("Invalid relay host")
        val targetPort = if (uri.port > 0) uri.port else if (isTls) 443 else 80
        val basePath = uri.rawPath.orEmpty().trimEnd('/')
        val wsPath = "$basePath/ws/$code"

        val sock: Socket = if (isTls) {
            (SSLSocketFactory.getDefault().createSocket(host, targetPort) as SSLSocket).apply {
                soTimeout = 60_000
                val params = sslParameters
                params.endpointIdentificationAlgorithm = "HTTPS"
                sslParameters = params
                startHandshake()
                val verifier = HttpsURLConnection.getDefaultHostnameVerifier()
                if (!verifier.verify(host, session)) {
                    close()
                    throw IOException("TLS hostname verification failed for $host")
                }
            }
        } else {
            Socket(host, targetPort).apply {
                soTimeout = 60_000
            }
        }
        relaySocket = sock

        try {
            val out = sock.getOutputStream()
            val input = BufferedInputStream(sock.getInputStream())

            val keyBytes = ByteArray(16).also { rng.nextBytes(it) }
            val secKey = Base64.encodeToString(keyBytes, Base64.NO_WRAP)
            val hostHeader = if ((isTls && targetPort == 443) || (!isTls && targetPort == 80)) host else "$host:$targetPort"
            val handshake = buildString {
                append("GET ").append(wsPath).append(" HTTP/1.1\r\n")
                append("Host: ").append(hostHeader).append("\r\n")
                append("Upgrade: websocket\r\n")
                append("Connection: Upgrade\r\n")
                append("Sec-WebSocket-Key: ").append(secKey).append("\r\n")
                append("Sec-WebSocket-Version: 13\r\n")
                append("User-Agent: RoModel-Android-MCP/1.3\r\n\r\n")
            }
            out.write(handshake.toByteArray(Charsets.US_ASCII))
            out.flush()

            val statusLine = readLine(input) ?: error("Relay closed during handshake")
            if (!statusLine.contains("101")) {
                error("WebSocket upgrade rejected: $statusLine")
            }
            while (true) {
                val h = readLine(input) ?: break
                if (h.isEmpty()) break
            }

            isRelayConnected = true
            CrashLogger.log("MCP Cloud Relay connected: ${currentPublicUrl()}")
            emitStatus("Cloud connected ($code)")

            val pingJob = scope?.launch {
                while (isActive && isRelayConnected) {
                    delay(20_000L)
                    try {
                        sendWsTextFrame(out, """{"type":"ping"}""")
                    } catch (_: Throwable) {
                        break
                    }
                }
            }

            try {
                val dataIn = DataInputStream(input)
                val fragmentBuf = ByteArrayOutputStream()
                while (isRelayConnected && !sock.isClosed) {
                    val b0 = dataIn.read()
                    if (b0 == -1) break
                    val b1 = dataIn.read()
                    if (b1 == -1) break

                    val fin = (b0 and 0x80) != 0
                    val opcode = b0 and 0x0F
                    val masked = (b1 and 0x80) != 0
                    var payloadLen = (b1 and 0x7F).toLong()
                    if (payloadLen == 126L) {
                        payloadLen = dataIn.readUnsignedShort().toLong()
                    } else if (payloadLen == 127L) {
                        payloadLen = dataIn.readLong()
                    }
                    if (payloadLen < 0 || payloadLen > 4_000_000L) {
                        error("Oversized WebSocket frame: $payloadLen")
                    }

                    val maskKey = if (masked) ByteArray(4).also { dataIn.readFully(it) } else null
                    val payload = ByteArray(payloadLen.toInt())
                    if (payload.isNotEmpty()) {
                        dataIn.readFully(payload)
                        if (maskKey != null) {
                            for (i in payload.indices) {
                                payload[i] = (payload[i].toInt() xor maskKey[i % 4].toInt()).toByte()
                            }
                        }
                    }

                    when (opcode) {
                        0x8 -> break
                        0x9 -> sendWsControlFrame(out, 0xA, payload)
                        0xA -> Unit
                        0x1, 0x0 -> {
                            if (fragmentBuf.size() + payload.size > 4_000_000) {
                                error("Oversized fragmented WebSocket message")
                            }
                            fragmentBuf.write(payload)
                            if (fin) {
                                val text = fragmentBuf.toString("UTF-8")
                                fragmentBuf.reset()
                                scope?.launch {
                                    handleRelayPayload(out, text)
                                }
                            }
                        }
                    }
                }
            } finally {
                pingJob?.cancel()
            }
        } finally {
            isRelayConnected = false
            runCatching { sock.close() }
            if (relaySocket === sock) relaySocket = null
        }
    }

    private suspend fun handleRelayPayload(out: OutputStream, text: String) {
        val envelope = runCatching { JSONObject(text) }.getOrNull() ?: return
        if (envelope.optString("type") == "pong") return
        val relayId = envelope.optString("relayId", "")
        val body = envelope.optString("body", "")
        if (relayId.isEmpty() || body.isEmpty()) return

        val rpcResponse = handleJsonRpc(body)
        val reply = JSONObject().apply {
            put("relayId", relayId)
            if (rpcResponse == null) {
                put("status", 202)
                put("body", "")
            } else {
                put("status", 200)
                put("body", rpcResponse.toString())
            }
        }
        runCatching {
            sendWsTextFrame(out, reply.toString())
        }.onFailure { err ->
            Log.w(TAG, "Failed sending relay response: ${err.message}")
        }
    }

    private fun sendWsTextFrame(out: OutputStream, text: String) {
        sendWsFrame(out, 0x1, text.toByteArray(Charsets.UTF_8))
    }

    private fun sendWsControlFrame(out: OutputStream, opcode: Int, payload: ByteArray) {
        sendWsFrame(out, opcode, payload)
    }

    private fun sendWsFrame(out: OutputStream, opcode: Int, payload: ByteArray) {
        synchronized(wsWriteLock) {
            val mask = ByteArray(4).also { rng.nextBytes(it) }
            val header = ByteArrayOutputStream(14)
            header.write(0x80 or (opcode and 0x0F))
            val len = payload.size
            when {
                len <= 125 -> header.write(0x80 or len)
                len <= 65535 -> {
                    header.write(0x80 or 126)
                    header.write((len ushr 8) and 0xFF)
                    header.write(len and 0xFF)
                }
                else -> {
                    header.write(0x80 or 127)
                    val len64 = len.toLong()
                    for (shift in 56 downTo 0 step 8) {
                        header.write(((len64 ushr shift) and 0xFFL).toInt())
                    }
                }
            }
            header.write(mask)
            val maskedPayload = ByteArray(len)
            for (i in 0 until len) {
                maskedPayload[i] = (payload[i].toInt() xor mask[i % 4].toInt()).toByte()
            }
            out.write(header.toByteArray())
            if (len > 0) out.write(maskedPayload)
            out.flush()
        }
    }


    private suspend fun handleClient(client: Socket) {
        client.use { sock ->
            sock.soTimeout = 15_000
            val input = BufferedInputStream(sock.getInputStream())
            val output = sock.getOutputStream()

            val requestLine = readLine(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase(Locale.US)
            val path = parts[1].substringBefore('?')

            val headers = HashMap<String, String>()
            var headerCount = 0
            while (true) {
                val line = readLine(input) ?: break
                if (line.isEmpty()) break
                headerCount++
                if (headerCount > 64) {
                    writeHttpResponse(output, 431, "Request Header Fields Too Large", JSONObject().put("error", "Too many headers").toString())
                    return
                }
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val key = line.substring(0, colon).trim().lowercase(Locale.US)
                    val value = line.substring(colon + 1).trim()
                    headers[key] = value
                }
            }

            val origin = headers["origin"]
            if (!origin.isNullOrBlank() && !isAllowedOrigin(origin)) {
                writeHttpResponse(output, 403, "Forbidden", JSONObject().put("error", "Disallowed Origin").toString())
                return
            }

            if (method == "OPTIONS") {
                writeHttpResponse(output, 204, "No Content", "", "text/plain")
                return
            }

            if (method == "GET" && (path == "/health" || path == "/")) {
                val health = JSONObject().apply {
                    put("status", "ok")
                    put("server", SERVER_NAME)
                    put("version", SERVER_VERSION)
                    put("protocol", PROTOCOL_VERSION)
                    put("endpoint", "/mcp")
                    put("relayConnected", isRelayConnected)
                    put("requests", requestCount.get())
                }
                writeHttpResponse(output, 200, "OK", health.toString())
                return
            }

            if (method != "POST" || (path != "/mcp" && path != "/")) {
                val err = JSONObject().put("error", "Use POST /mcp for MCP JSON-RPC requests")
                writeHttpResponse(output, 404, "Not Found", err.toString())
                return
            }

            if (!boundLoopbackOnly) {
                val authHeader = headers["authorization"].orEmpty()
                val expected = "Bearer $sessionCode"
                if (authHeader != expected) {
                    writeHttpResponse(output, 401, "Unauthorized", JSONObject().put("error", "Missing or invalid Bearer token").toString())
                    return
                }
            }

            val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 2_000_000) ?: 0
            val bodyBytes = ByteArray(contentLength)
            var offset = 0
            while (offset < contentLength) {
                val read = input.read(bodyBytes, offset, contentLength - offset)
                if (read <= 0) break
                offset += read
            }
            val bodyText = String(bodyBytes, 0, offset, Charsets.UTF_8).trim()
            if (bodyText.isEmpty()) {
                writeHttpResponse(output, 400, "Bad Request", jsonRpcError(JSONObject.NULL, -32700, "Empty body").toString())
                return
            }

            val rpcResponse = handleJsonRpc(bodyText)
            if (rpcResponse == null) {
                writeHttpResponse(output, 202, "Accepted", "", "application/json")
            } else {
                writeHttpResponse(output, 200, "OK", rpcResponse.toString())
            }
        }
    }

    private fun isAllowedOrigin(origin: String): Boolean {
        val lower = origin.trim().lowercase(Locale.US)
        return lower.startsWith("http://127.0.0.1") ||
            lower.startsWith("http://localhost") ||
            lower.startsWith("https://127.0.0.1") ||
            lower.startsWith("https://localhost")
    }

    private fun readLine(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream(128)
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else baos.toString("UTF-8")
            }
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, Charsets.UTF_8)
            }
            if (baos.size() >= 8192) {
                throw IOException("HTTP line exceeds 8192 bytes")
            }
            baos.write(b)
            prev = b
        }
    }

    private fun writeHttpResponse(
        output: OutputStream,
        status: Int,
        reason: String,
        body: String,
        contentType: String = "application/json; charset=utf-8"
    ) {
        val bodyBytes = body.toByteArray(Charsets.UTF_8)
        val header = buildString {
            append("HTTP/1.1 ").append(status).append(' ').append(reason).append("\r\n")
            append("Content-Type: ").append(contentType).append("\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(Charsets.US_ASCII))
        if (bodyBytes.isNotEmpty()) {
            output.write(bodyBytes)
        }
        output.flush()
    }


    private suspend fun handleJsonRpc(rawJson: String): JSONObject? {
        val req = runCatching { JSONObject(rawJson) }.getOrElse {
            return jsonRpcError(JSONObject.NULL, -32700, "Parse error: ${it.message}")
        }

        val hasId = req.has("id") && !req.isNull("id")
        val id: Any = if (hasId) req.get("id") else JSONObject.NULL
        val method = req.optString("method", "")
        val params = req.optJSONObject("params") ?: JSONObject()

        if (!hasId) {
            return null
        }

        return when (method) {
            "initialize" -> {
                val result = JSONObject().apply {
                    put("protocolVersion", PROTOCOL_VERSION)
                    put("capabilities", JSONObject().apply {
                        put("tools", JSONObject().put("listChanged", false))
                    })
                    put("serverInfo", JSONObject().apply {
                        put("name", SERVER_NAME)
                        put("version", SERVER_VERSION)
                    })
                }
                jsonRpcResult(id, result)
            }
            "ping" -> jsonRpcResult(id, JSONObject())
            "tools/list" -> jsonRpcResult(id, JSONObject().put("tools", buildToolDefinitions()))
            "tools/call" -> {
                val toolName = params.optString("name", "")
                val args = params.optJSONObject("arguments") ?: JSONObject()
                executeTool(id, toolName, args)
            }
            else -> jsonRpcError(id, -32601, "Method not found: $method")
        }
    }

    private suspend fun executeTool(id: Any, toolName: String, args: JSONObject): JSONObject {
        return try {
            val resultText = withContext(Dispatchers.Main) {
                dispatchStudioTool(toolName, args)
            }
            requestCount.incrementAndGet()
            emitStatus("Ran $toolName")

            val content = JSONArray().put(
                JSONObject().apply {
                    put("type", "text")
                    put("text", resultText)
                }
            )
            jsonRpcResult(id, JSONObject().apply {
                put("content", content)
                put("isError", false)
            })
        } catch (e: Throwable) {
            Log.w(TAG, "MCP tool '$toolName' error", e)
            val content = JSONArray().put(
                JSONObject().apply {
                    put("type", "text")
                    put("text", "Error executing $toolName: ${e.message ?: "unknown error"}")
                }
            )
            jsonRpcResult(id, JSONObject().apply {
                put("content", content)
                put("isError", true)
            })
        }
    }


    private fun dispatchStudioTool(name: String, args: JSONObject): String {
        return when (name) {
            "get_scene_info" -> {
                val state = viewModel.uiState.value
                val scene = state.scene
                val nodesArr = JSONArray()
                for (n in scene.nodes) {
                    nodesArr.put(JSONObject().apply {
                        put("id", n.id)
                        put("name", n.name)
                        put("type", n.type.name)
                        put("parentId", n.parentId ?: JSONObject.NULL)
                        put("visible", n.visible)
                        put("locked", n.locked)
                        put("position", vec3Json(n.transform.position))
                        put("rotationDeg", vec3Json(n.transform.rotationDeg))
                        put("scale", vec3Json(n.transform.scale))
                        if (n.mesh != null) {
                            put("vertexCount", n.mesh.vertexCount)
                            put("triangleCount", n.mesh.triangleCount)
                        }
                    })
                }
                val vfxArr = JSONArray()
                for (v in state.vfxEmitters) {
                    vfxArr.put(JSONObject().apply {
                        put("id", v.id)
                        put("name", v.name)
                        put("isPlaying", v.isPlaying)
                        put("attachedNodeId", v.attachedNodeId ?: JSONObject.NULL)
                        put("position", vec3Json(v.position))
                    })
                }
                JSONObject().apply {
                    put("projectName", scene.metadata.name)
                    put("selectedNodeId", state.selectedNodeId ?: JSONObject.NULL)
                    put("currentFrame", state.currentFrame)
                    put("totalFrames", state.totalFrames)
                    put("fps", state.fps)
                    put("autoKey", state.autoKey)
                    put("isPlaying", state.isPlaying)
                    put("nodeCount", scene.nodes.size)
                    put("nodes", nodesArr)
                    put("vfxEmitters", vfxArr)
                }.toString(2)
            }

            "add_object" -> {
                val type = args.optString("type", "cube")
                if (!isKnownAddObjectType(type)) {
                    error("Unknown object type '$type'. Valid: ${ADD_OBJECT_TYPES.sorted().joinToString()}")
                }
                val parentId = args.optString("parentId", "").trim().ifBlank { null }
                if (parentId != null && viewModel.uiState.value.scene.findNode(parentId) == null) {
                    error("Parent node not found: $parentId")
                }
                val existingIds = viewModel.uiState.value.scene.nodes.map { it.id }.toSet()
                if (parentId != null) {
                    viewModel.addChildPrimitive(parentId, type)
                } else {
                    viewModel.addPrimitive(type)
                }
                val newId = viewModel.uiState.value.selectedNodeId
                    ?.takeIf { it !in existingIds }
                    ?: error("Object of type '$type' was not created")
                val customName = args.optString("name", "").trim()
                if (customName.isNotEmpty()) {
                    viewModel.renameNode(newId, customName)
                }
                if (args.has("position") || args.has("rotationDeg") || args.has("scale")) {
                    viewModel.selectNode(newId)
                    viewModel.updateTransform(
                        pos = parseVec3(args.optJSONArray("position")),
                        rotDeg = parseVec3(args.optJSONArray("rotationDeg")),
                        scale = parseVec3(args.optJSONArray("scale")),
                        pushUndo = false
                    )
                }
                val created = viewModel.uiState.value.scene.findNode(newId)
                    ?: error("Object of type '$type' was not created")
                JSONObject().apply {
                    put("ok", true)
                    put("nodeId", created.id)
                    put("name", created.name)
                    put("type", created.type.name)
                }.toString()
            }

            "add_custom_part" -> {
                val partName = args.optString("name", "CustomPart")
                val shape = args.optString("shape", "box")
                val width = args.optDouble("width", 1.0).toFloat()
                val height = args.optDouble("height", 1.0).toFloat()
                val depth = args.optDouble("depth", 1.0).toFloat()
                val segments = args.optInt("segments", 16)
                val wall = args.optDouble("wallThickness", 0.15).toFloat()
                val parentId = args.optString("parentId", "").ifBlank { null }
                viewModel.addCustomPart(partName, shape, width, height, depth, segments, wall, parentId)
                val newId = viewModel.uiState.value.selectedNodeId
                JSONObject().put("ok", newId != null).put("nodeId", newId ?: JSONObject.NULL).toString()
            }

            "add_vfx" -> {
                val preset = args.optString("preset", "fire")
                val pos = parseVec3(args.optJSONArray("position"))
                val attachId = if (args.has("nodeId") || args.has("name")) {
                    resolveExplicitNodeId(args) ?: error("Node not found (pass a valid nodeId or name)")
                } else {
                    null
                }
                val emitterId = viewModel.addVfxPreset(
                    presetName = preset,
                    position = pos,
                    attachNodeId = attachId
                ) ?: error("Unknown VFX preset '$preset'. Valid: fire, smoke, sparkle, explosion, rain")
                JSONObject().apply {
                    put("ok", true)
                    put("emitterId", emitterId)
                    put("preset", preset)
                    put("attachedNodeId", attachId ?: JSONObject.NULL)
                }.toString()
            }

            "manage_vfx" -> {
                val action = args.optString("action", "list").lowercase(Locale.US)
                val emitterId = args.optString("emitterId", "").trim()
                when (action) {
                    "clear" -> {
                        viewModel.clearAllVfx()
                        JSONObject().put("ok", true).put("action", "clear").toString()
                    }
                    "remove" -> {
                        if (emitterId.isEmpty()) error("Missing emitterId")
                        viewModel.removeVfxEmitter(emitterId)
                        JSONObject().put("ok", true).put("removed", emitterId).toString()
                    }
                    "play", "replay" -> {
                        if (emitterId.isEmpty()) error("Missing emitterId")
                        viewModel.replayVfxEmitter(emitterId)
                        JSONObject().put("ok", true).put("playing", emitterId).toString()
                    }
                    "pause" -> {
                        if (emitterId.isEmpty()) error("Missing emitterId")
                        viewModel.pauseVfxEmitter(emitterId)
                        JSONObject().put("ok", true).put("paused", emitterId).toString()
                    }
                    "toggle" -> {
                        if (emitterId.isEmpty()) error("Missing emitterId")
                        viewModel.toggleVfxEmitterPlay(emitterId)
                        JSONObject().put("ok", true).put("toggled", emitterId).toString()
                    }
                    else -> {
                        val arr = JSONArray()
                        for (v in viewModel.uiState.value.vfxEmitters) {
                            arr.put(JSONObject().apply {
                                put("id", v.id)
                                put("name", v.name)
                                put("isPlaying", v.isPlaying)
                                put("attachedNodeId", v.attachedNodeId ?: JSONObject.NULL)
                                put("position", vec3Json(v.position))
                            })
                        }
                        JSONObject().put("ok", true).put("emitters", arr).toString(2)
                    }
                }
            }

            "select_node" -> {
                val nodeId = resolveExplicitNodeId(args) ?: error("Node not found")
                viewModel.selectNode(nodeId)
                JSONObject().put("ok", true).put("selectedNodeId", nodeId).toString()
            }

            "transform_node" -> {
                val nodeId = resolveExplicitNodeId(args) ?: error("Node not found (pass nodeId or name)")
                viewModel.selectNode(nodeId)
                viewModel.updateTransform(
                    pos = parseVec3(args.optJSONArray("position")),
                    rotDeg = parseVec3(args.optJSONArray("rotationDeg")),
                    scale = parseVec3(args.optJSONArray("scale")),
                    pushUndo = true
                )
                val updated = viewModel.uiState.value.scene.findNode(nodeId)
                JSONObject().apply {
                    put("ok", true)
                    put("nodeId", nodeId)
                    if (updated != null) {
                        put("position", vec3Json(updated.transform.position))
                        put("rotationDeg", vec3Json(updated.transform.rotationDeg))
                        put("scale", vec3Json(updated.transform.scale))
                    }
                }.toString()
            }

            "set_material" -> {
                val nodeId = resolveExplicitNodeId(args) ?: error("Node not found (pass a valid nodeId or name)")
                val targetNode = viewModel.uiState.value.scene.findNode(nodeId)
                    ?: error("Node not found")
                if (targetNode.type != NodeType.MESH || targetNode.mesh == null) error("Target node is not a MESH")
                if (targetNode.locked) error("Target node is locked")
                viewModel.selectNode(nodeId)
                viewModel.updateMaterial { mat ->
                    val bc = args.optJSONArray("baseColor")
                    val nextBase = if (bc != null && bc.length() >= 3) {
                        floatArrayOf(
                            bc.optDouble(0, 0.8).toFloat().coerceIn(0f, 1f),
                            bc.optDouble(1, 0.8).toFloat().coerceIn(0f, 1f),
                            bc.optDouble(2, 0.8).toFloat().coerceIn(0f, 1f),
                            bc.optDouble(3, 1.0).toFloat().coerceIn(0f, 1f)
                        )
                    } else mat.baseColor
                    val em = args.optJSONArray("emissiveColor")
                    val nextEm = if (em != null && em.length() >= 3) {
                        floatArrayOf(
                            em.optDouble(0, 0.0).toFloat().coerceIn(0f, 1f),
                            em.optDouble(1, 0.0).toFloat().coerceIn(0f, 1f),
                            em.optDouble(2, 0.0).toFloat().coerceIn(0f, 1f)
                        )
                    } else mat.emissiveColor
                    mat.copy(
                        baseColor = nextBase,
                        metallic = if (args.has("metallic")) args.optDouble("metallic").toFloat().coerceIn(0f, 1f) else mat.metallic,
                        roughness = if (args.has("roughness")) args.optDouble("roughness").toFloat().coerceIn(0.04f, 1f) else mat.roughness,
                        opacity = if (args.has("opacity")) args.optDouble("opacity").toFloat().coerceIn(0f, 1f) else mat.opacity,
                        emissiveColor = nextEm,
                        emissiveStrength = if (args.has("emissiveStrength")) args.optDouble("emissiveStrength").toFloat().coerceAtLeast(0f) else mat.emissiveStrength,
                        doubleSided = if (args.has("doubleSided")) args.optBoolean("doubleSided") else mat.doubleSided,
                        alphaMode = if (args.has("alphaMode")) {
                            when (args.optString("alphaMode").uppercase()) {
                                "OPAQUE" -> com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode.OPAQUE
                                "MASK" -> com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode.MASK
                                "BLEND" -> com.logosforgestudios.romodel.engine.scene.MaterialAlphaMode.BLEND
                                else -> error("Invalid alphaMode")
                            }
                        } else {
                            mat.alphaMode
                        },
                        alphaCutoff = if (args.has("alphaCutoff")) {
                            args.optDouble("alphaCutoff").toFloat().coerceIn(0f, 1f)
                        } else {
                            mat.alphaCutoff
                        }
                    ).sanitized()
                }
                val applied = viewModel.uiState.value.scene.findNode(nodeId)?.material
                    ?: error("Material update was not applied")
                JSONObject().apply {
                    put("ok", true)
                    put("nodeId", nodeId)
                    put("metallic", applied.metallic.toDouble())
                    put("roughness", applied.roughness.toDouble())
                    put("opacity", applied.opacity.toDouble())
                    put("alphaMode", applied.alphaMode.name)
                    put("emissiveStrength", applied.emissiveStrength.toDouble())
                    put("doubleSided", applied.doubleSided)
                }.toString()
            }

            "set_light" -> {
                val nodeId = resolveExplicitNodeId(args) ?: error("Light node not found")
                val node = viewModel.uiState.value.scene.findNode(nodeId)
                if (node?.type != NodeType.LIGHT) error("Target node is not a LIGHT")
                viewModel.selectNode(nodeId)
                viewModel.updateSelectedLight { light ->
                    val c = args.optJSONArray("color")
                    val nextColor = if (c != null && c.length() >= 3) {
                        floatArrayOf(
                            c.optDouble(0, 1.0).toFloat().coerceIn(0f, 1f),
                            c.optDouble(1, 1.0).toFloat().coerceIn(0f, 1f),
                            c.optDouble(2, 1.0).toFloat().coerceIn(0f, 1f)
                        )
                    } else light.color
                    light.copy(
                        color = nextColor,
                        intensity = if (args.has("intensity")) args.optDouble("intensity").toFloat().coerceAtLeast(0f) else light.intensity,
                        range = if (args.has("range")) args.optDouble("range").toFloat().coerceAtLeast(0.5f) else light.range,
                        castShadows = if (args.has("castShadows")) args.optBoolean("castShadows") else light.castShadows
                    )
                }
                JSONObject().put("ok", true).put("nodeId", nodeId).toString()
            }

            "run_mesh_op" -> {
                val nodeId = resolveExplicitNodeId(args) ?: error("Mesh node not found")
                val op = args.optString("operation", "")
                if (op.isBlank()) error("Missing 'operation'")
                viewModel.selectNode(nodeId)
                viewModel.runMeshOp(op)
                val updated = viewModel.uiState.value.scene.findNode(nodeId)
                JSONObject().apply {
                    put("ok", true)
                    put("nodeId", nodeId)
                    put("operation", op)
                    put("triangleCount", updated?.mesh?.triangleCount ?: 0)
                }.toString()
            }

            "duplicate_node" -> {
                val nodeId = resolveExplicitNodeId(args) ?: error("Node not found")
                viewModel.duplicateNode(nodeId)
                JSONObject().put("ok", true).put("newNodeId", viewModel.uiState.value.selectedNodeId ?: JSONObject.NULL).toString()
            }

            "delete_node" -> {
                val nodeId = resolveExplicitNodeId(args) ?: error("Node not found")
                viewModel.deleteNode(nodeId)
                JSONObject().put("ok", true).put("deletedNodeId", nodeId).toString()
            }

            "set_environment" -> {
                val presetName = args.optString("preset", "").trim().uppercase(Locale.US)
                if (presetName.isNotEmpty()) {
                    val preset = runCatching { EnvironmentPreset.valueOf(presetName) }
                        .getOrElse { error("Unknown preset '$presetName'. Valid: ${EnvironmentPreset.entries.joinToString()}") }
                    viewModel.applyEnvironmentPreset(preset)
                }
                JSONObject().put("ok", true).put("preset", presetName).toString()
            }

            "animation_keyframe" -> {
                val nodeId = resolveExplicitNodeId(args) ?: error("Node not found")
                val action = args.optString("action", "insert").lowercase(Locale.US)
                if (args.has("frame")) {
                    viewModel.setFrame(args.optDouble("frame", 0.0).toFloat())
                }
                viewModel.selectNode(nodeId)
                if (action == "delete") {
                    viewModel.deleteKeyframe()
                } else {
                    viewModel.insertKeyframe()
                }
                JSONObject().apply {
                    put("ok", true)
                    put("action", action)
                    put("nodeId", nodeId)
                    put("frame", viewModel.uiState.value.currentFrame)
                }.toString()
            }

            "animation_control" -> {
                if (args.has("fps")) viewModel.setClipFps(args.optInt("fps", 60))
                if (args.has("frame")) viewModel.setFrame(args.optDouble("frame", 0.0).toFloat())
                if (args.has("autoKey")) {
                    val want = args.optBoolean("autoKey")
                    if (viewModel.uiState.value.autoKey != want) viewModel.toggleAutoKey()
                }
                val playback = args.optString("playback", "").lowercase(Locale.US)
                if (playback == "play" && !viewModel.uiState.value.isPlaying) viewModel.togglePlay()
                if (playback == "pause" && viewModel.uiState.value.isPlaying) viewModel.togglePlay()
                val s = viewModel.uiState.value
                JSONObject().apply {
                    put("ok", true)
                    put("frame", s.currentFrame)
                    put("fps", s.fps)
                    put("isPlaying", s.isPlaying)
                    put("autoKey", s.autoKey)
                }.toString()
            }

            "export_scene" -> {
                val format = args.optString("format", "GLB").uppercase(Locale.US)
                val outFile = viewModel.exportScene(format)
                    ?: error("Export failed for format '$format'")
                JSONObject().apply {
                    put("ok", true)
                    put("format", format)
                    put("filePath", outFile.absolutePath)
                    put("sizeBytes", outFile.length())
                }.toString()
            }

            else -> error("Unknown MCP tool: $name")
        }
    }

    private fun resolveExplicitNodeId(args: JSONObject): String? {
        val scene = viewModel.uiState.value.scene
        val byId = args.optString("nodeId", "").trim()
        if (byId.isNotEmpty()) return byId.takeIf { scene.findNode(it) != null }
        val byName = args.optString("name", "").trim()
        if (byName.isNotEmpty()) {
            val matches = scene.nodes.filter { it.name.equals(byName, ignoreCase = true) }
            if (matches.size > 1) error("Ambiguous node name: $byName")
            return matches.firstOrNull()?.id
        }
        return null
    }

    private fun parseVec3(arr: JSONArray?): Vec3? {
        if (arr == null || arr.length() < 3) return null
        val x = arr.optDouble(0, 0.0).toFloat()
        val y = arr.optDouble(1, 0.0).toFloat()
        val z = arr.optDouble(2, 0.0).toFloat()
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return null
        return Vec3(x, y, z)
    }

    private fun vec3Json(v: Vec3): JSONArray = JSONArray().apply {
        put(v.x.toDouble())
        put(v.y.toDouble())
        put(v.z.toDouble())
    }


    private fun buildToolDefinitions(): JSONArray = JSONArray().apply {
        put(toolDef("get_scene_info", "Inspect the current RoModel 3D scene hierarchy, transforms, mesh counts, VFX emitters, and timeline state.", JSONObject()))
        put(toolDef("add_object", "Add a 3D primitive, light, camera, bone, or Roblox R6/R15 rig to the scene.", JSONObject().apply {
            put("type", prop("string", "Object type: cube, uvsphere, icosphere, cylinder, cone, torus, plane, capsule, pyramid, wedge, cornerwedge, arch, stairs, pipe, gear, hollowbox, terrain, pointlight, directionallight, spotlight, arealight, hemispherelight, camera, empty, bone, r6rig, r15rig"))
            put("name", prop("string", "Optional custom name"))
            put("parentId", prop("string", "Optional parent node ID"))
            put("position", vecProp("Optional [x, y, z] position"))
            put("rotationDeg", vecProp("Optional [x, y, z] Euler rotation in degrees"))
            put("scale", vecProp("Optional [x, y, z] scale"))
        }, listOf("type")))
        put(toolDef("add_custom_part", "Create a parametric custom 3D part.", JSONObject().apply {
            put("name", prop("string", "Part name"))
            put("shape", prop("string", "Shape identifier (box, cylinder, arch, pipe, gear, hollowbox, etc.)"))
            put("width", prop("number", "Width in units"))
            put("height", prop("number", "Height in units"))
            put("depth", prop("number", "Depth in units"))
            put("segments", prop("integer", "Radial/subdivision segments (3..64)"))
            put("wallThickness", prop("number", "Wall thickness for hollow shapes"))
        }, listOf("shape")))
        put(toolDef("add_vfx", "Spawn a live 3D particle VFX emitter (fire, smoke, sparkle, explosion, or rain).", JSONObject().apply {
            put("preset", prop("string", "VFX preset: fire, smoke, sparkle, explosion, or rain"))
            put("position", vecProp("Optional [x, y, z] world position"))
            put("nodeId", prop("string", "Optional node ID to attach the VFX emitter to"))
            put("name", prop("string", "Optional node name to attach the VFX emitter to"))
        }, listOf("preset")))
        put(toolDef("manage_vfx", "List, replay, pause/resume, remove, or clear active VFX emitters.", JSONObject().apply {
            put("action", prop("string", "list, play, pause, remove, or clear"))
            put("emitterId", prop("string", "Emitter ID (required for play, pause, remove)"))
        }, listOf("action")))
        put(toolDef("select_node", "Select a scene node by nodeId or name.", JSONObject().apply {
            put("nodeId", prop("string", "Node UUID"))
            put("name", prop("string", "Node name (case-insensitive)"))
        }))
        put(toolDef("transform_node", "Set position, rotationDeg, and/or scale on a node.", JSONObject().apply {
            put("nodeId", prop("string", "Node UUID (optional if name or selection is used)"))
            put("name", prop("string", "Node name"))
            put("position", vecProp("New [x, y, z] position"))
            put("rotationDeg", vecProp("New [x, y, z] Euler rotation in degrees"))
            put("scale", vecProp("New [x, y, z] scale"))
        }))
        put(toolDef("set_material", "Edit PBR material properties of a mesh node.", JSONObject().apply {
            put("nodeId", prop("string", "Node UUID"))
            put("name", prop("string", "Node name"))
            put("baseColor", vecProp("RGBA [r, g, b, a] in 0..1"))
            put("metallic", prop("number", "Metallic factor 0..1"))
            put("roughness", prop("number", "Roughness factor 0.04..1"))
            put("opacity", prop("number", "Opacity 0..1"))
            put("emissiveColor", vecProp("RGB [r, g, b] in 0..1"))
            put("emissiveStrength", prop("number", "Emission intensity >= 0"))
            put("doubleSided", prop("boolean", "Render both sides of faces"))
        }))
        put(toolDef("set_light", "Edit a light node's color, intensity, range, and shadow casting.", JSONObject().apply {
            put("nodeId", prop("string", "Light node UUID"))
            put("name", prop("string", "Light node name"))
            put("color", vecProp("RGB [r, g, b] in 0..1"))
            put("intensity", prop("number", "Light intensity"))
            put("range", prop("number", "Falloff range"))
            put("castShadows", prop("boolean", "Enable/disable shadows"))
        }))
        put(toolDef("run_mesh_op", "Run a modeling operation on a mesh node.", JSONObject().apply {
            put("nodeId", prop("string", "Mesh node UUID"))
            put("name", prop("string", "Mesh node name"))
            put("operation", prop("string", "extrude, inset, subdivide, bevel, smooth, flipnormals, mirrorx, arrayx, uvbox, uvspherical"))
        }, listOf("operation")))
        put(toolDef("duplicate_node", "Duplicate a node (and its children).", JSONObject().apply {
            put("nodeId", prop("string", "Node UUID"))
            put("name", prop("string", "Node name"))
        }))
        put(toolDef("delete_node", "Delete a node (and its children) from the scene.", JSONObject().apply {
            put("nodeId", prop("string", "Node UUID"))
            put("name", prop("string", "Node name"))
        }))
        put(toolDef("set_environment", "Apply a studio lighting & post-processing preset.", JSONObject().apply {
            put("preset", prop("string", "STUDIO_NEUTRAL, SUNSET_WARM, CYBERPUNK_NEON, NIGHT_MOON, or OVERCAST_SOFT"))
        }, listOf("preset")))
        put(toolDef("animation_keyframe", "Insert or delete a keyframe for a node at a frame.", JSONObject().apply {
            put("action", prop("string", "insert or delete"))
            put("nodeId", prop("string", "Node UUID"))
            put("name", prop("string", "Node name"))
            put("frame", prop("number", "Frame number"))
        }))
        put(toolDef("animation_control", "Seek frame, change FPS, toggle Auto-Key, or play/pause timeline.", JSONObject().apply {
            put("frame", prop("number", "Frame to seek to"))
            put("fps", prop("integer", "Timeline FPS (1..120)"))
            put("autoKey", prop("boolean", "Enable/disable Auto-Key"))
            put("playback", prop("string", "play or pause"))
        }))
        put(toolDef("export_scene", "Export the scene to OBJ, STL, GLB, RBXMX, or RBXM.", JSONObject().apply {
            put("format", prop("string", "OBJ, STL, GLB, RBXMX, or RBXM"))
        }, listOf("format")))
    }

    private fun toolDef(
        name: String,
        description: String,
        properties: JSONObject,
        required: List<String> = emptyList()
    ): JSONObject = JSONObject().apply {
        put("name", name)
        put("description", description)
        put("inputSchema", JSONObject().apply {
            put("type", "object")
            put("properties", properties)
            if (required.isNotEmpty()) {
                put("required", JSONArray(required))
            }
        })
    }

    private fun prop(type: String, description: String): JSONObject =
        JSONObject().put("type", type).put("description", description)

    private fun vecProp(description: String): JSONObject = JSONObject().apply {
        put("type", "array")
        put("items", JSONObject().put("type", "number"))
        put("description", description)
    }

    private fun jsonRpcResult(id: Any, result: JSONObject): JSONObject = JSONObject().apply {
        put("jsonrpc", "2.0")
        put("id", id)
        put("result", result)
    }

    private fun jsonRpcError(id: Any, code: Int, message: String): JSONObject = JSONObject().apply {
        put("jsonrpc", "2.0")
        put("id", id)
        put("error", JSONObject().apply {
            put("code", code)
            put("message", message)
        })
    }
}
