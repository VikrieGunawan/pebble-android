package com.pebble.player.cast

import android.content.Context
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import com.pebble.player.data.Video
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.FileInputStream
import java.io.InputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URL
import java.nio.charset.StandardCharsets
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

const val CAST_HTTP_PORT = 8765
const val CAST_DISC_PORT = 8766
const val CAST_SERVICE_TYPE = "_pebbletv._tcp."
private const val CAST_DISCOVER_MSG = "PEBBLE_TV_DISCOVER"

data class CastDevice(
    val name: String,
    val host: String,
    val port: Int,
    val lastSeenMs: Long = System.currentTimeMillis(),
) {
    val id: String get() = "$host:$port"
}

data class CastPayload(
    val url: String,
    val title: String,
    val ext: String,
    val dur: Long,
    val size: Long,
    val w: Int,
    val h: Int,
) {
    fun toVideo(): Video = Video(
        id = url.hashCode().toLong(),
        uri = Uri.parse(url),
        name = title.ifBlank { "Video" },
        folder = "Cast",
        path = "",
        dur = dur.coerceAtLeast(0L),
        size = size.coerceAtLeast(0L),
        added = System.currentTimeMillis() / 1000L,
        ext = ext,
        w = w.coerceAtLeast(0),
        h = h.coerceAtLeast(0),
    )
}

/** Returns LAN / Hotspot IPv4 addresses on this device, prioritizing Wi-Fi and Hotspot interfaces. */
fun localIpv4Addresses(): List<String> {
    val scored = mutableListOf<Pair<Int, String>>()
    runCatching {
        val ifs = NetworkInterface.getNetworkInterfaces() ?: return emptyList()
        while (ifs.hasMoreElements()) {
            val nif = ifs.nextElement()
            if (!nif.isUp || nif.isLoopback || nif.isVirtual) continue
            val name = nif.name.orEmpty().lowercase(Locale.ROOT)
            if (name.startsWith("rmnet") || name.startsWith("ccmni") || name.startsWith("tun") || name.startsWith("p2p-")) {
                // Skip cellular/VPN; keep normal LAN/hotspot interfaces
                if (!name.startsWith("p2p-")) continue
            }
            val score = when {
                name.startsWith("ap") || name.startsWith("swlan") || name.startsWith("softap") -> 0
                name.startsWith("wlan") -> 1
                name.startsWith("eth") -> 2
                name.startsWith("rndis") || name.startsWith("usb") -> 3
                else -> 4
            }
            val addrs = nif.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    val host = addr.hostAddress ?: continue
                    scored += score to host
                }
            }
        }
    }
    return scored.sortedBy { it.first }.map { it.second }.distinct()
}

/** Picks the local IPv4 address best suited to reach [targetHost] (prefers matching /24 subnet). */
fun bestLocalIpFor(targetHost: String): String? {
    val ips = localIpv4Addresses()
    if (ips.isEmpty()) return null
    val prefix = targetHost.substringBeforeLast('.', missingDelimiterValue = "")
    if (prefix.isNotEmpty()) {
        ips.firstOrNull { it.startsWith("$prefix.") }?.let { return it }
    }
    return ips.firstOrNull()
}

private fun mimeForExt(ext: String): String = when (ext.lowercase(Locale.ROOT).trimStart('.')) {
    "mkv" -> "video/x-matroska"
    "mp4", "m4v", "mov" -> "video/mp4"
    "webm" -> "video/webm"
    "avi" -> "video/x-msvideo"
    "ts", "m2ts" -> "video/mp2t"
    "flv" -> "video/x-flv"
    "wmv" -> "video/x-ms-wmv"
    "3gp" -> "video/3gpp"
    "ogv" -> "video/ogg"
    "mpg", "mpeg" -> "video/mpeg"
    else -> "application/octet-stream"
}

private fun friendlyDeviceName(): String {
    val model = Build.MODEL.orEmpty().trim()
    val mfg = Build.MANUFACTURER.orEmpty().trim()
    return when {
        model.isBlank() -> "Pebble TV"
        mfg.isNotBlank() && !model.startsWith(mfg, ignoreCase = true) -> "$mfg $model"
        else -> model
    }
}

private fun readHttpHeaders(input: BufferedInputStream): Pair<String, Map<String, String>>? {
    val headerBytes = ByteArrayOutputStream(512)
    var prev3 = -1
    var prev2 = -1
    var prev1 = -1
    while (true) {
        val b = input.read()
        if (b == -1) return null
        headerBytes.write(b)
        if (headerBytes.size() > 16 * 1024) return null
        if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) break
        prev3 = prev2; prev2 = prev1; prev1 = b
    }
    val raw = headerBytes.toString(StandardCharsets.ISO_8859_1.name())
    val lines = raw.split("\r\n").filter { it.isNotEmpty() }
    if (lines.isEmpty()) return null
    val requestLine = lines.first()
    val headers = HashMap<String, String>(lines.size)
    for (i in 1 until lines.size) {
        val line = lines[i]
        val idx = line.indexOf(':')
        if (idx > 0) {
            headers[line.substring(0, idx).trim().lowercase(Locale.ROOT)] = line.substring(idx + 1).trim()
        }
    }
    return requestLine to headers
}

private fun readExactBytes(input: InputStream, count: Int): ByteArray {
    val buf = ByteArray(count)
    var off = 0
    while (off < count) {
        val n = input.read(buf, off, count - off)
        if (n <= 0) break
        off += n
    }
    return if (off == count) buf else buf.copyOf(off)
}

private fun writeJsonResponse(out: BufferedOutputStream, status: String, json: String) {
    val body = json.toByteArray(StandardCharsets.UTF_8)
    val head = buildString {
        append("HTTP/1.1 ").append(status).append("\r\n")
        append("Content-Type: application/json; charset=utf-8\r\n")
        append("Content-Length: ").append(body.size).append("\r\n")
        append("Connection: close\r\n")
        append("\r\n")
    }.toByteArray(StandardCharsets.ISO_8859_1)
    out.write(head)
    out.write(body)
    out.flush()
}

private fun isAllowedCastUrl(url: String): Boolean {
    val u = url.trim().lowercase(Locale.ROOT)
    return u.startsWith("http://") || u.startsWith("https://")
}

/**
 * Local LAN/Hotspot HTTP + UDP + NSD receiver running on Android TV.
 * Receives UTF-8 JSON video metadata pointing to the phone's HTTP Range stream URL
 * and launches the exact native Pebble Video Player with embedded subtitles intact.
 */
class TvCastReceiver(
    context: Context,
    private val onPlayPayload: (CastPayload) -> Unit,
) {
    private val appCtx = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val exec = Executors.newCachedThreadPool()
    private val nsd = runCatching { appCtx.getSystemService(Context.NSD_SERVICE) as? NsdManager }.getOrNull()
    private val wifi = runCatching { appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager }.getOrNull()
    private var multicastLock: WifiManager.MulticastLock? = null

    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var regListener: NsdManager.RegistrationListener? = null

    private val _running = MutableStateFlow(false)
    val running: StateFlow<Boolean> = _running.asStateFlow()

    private val _port = MutableStateFlow(CAST_HTTP_PORT)
    val port: StateFlow<Int> = _port.asStateFlow()

    private val _localIps = MutableStateFlow(localIpv4Addresses())
    val localIps: StateFlow<List<String>> = _localIps.asStateFlow()

    private val _lastReceived = MutableStateFlow<CastPayload?>(null)
    val lastReceived: StateFlow<CastPayload?> = _lastReceived.asStateFlow()

    val deviceName: String = friendlyDeviceName()

    @Synchronized
    fun refreshIps() {
        _localIps.value = localIpv4Addresses()
    }

    @Synchronized
    fun start() {
        if (_running.value) {
            refreshIps()
            return
        }
        refreshIps()
        val ss = runCatching {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(CAST_HTTP_PORT))
            }
        }.getOrElse {
            runCatching {
                ServerSocket().apply {
                    reuseAddress = true
                    bind(InetSocketAddress(0))
                }
            }.getOrNull()
        } ?: return

        serverSocket = ss
        _port.value = ss.localPort
        _running.value = true

        runCatching {
            multicastLock = wifi?.createMulticastLock("pebble_tv_cast")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }

        exec.execute { acceptHttpLoop(ss) }
        exec.execute { udpResponderLoop(ss.localPort) }
        registerNsd(ss.localPort)
    }

    @Synchronized
    fun stop() {
        _running.value = false
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { udpSocket?.close() }
        udpSocket = null
        regListener?.let { l -> runCatching { nsd?.unregisterService(l) } }
        regListener = null
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
    }

    fun shutdown() {
        stop()
        runCatching { exec.shutdownNow() }
    }

    private fun acceptHttpLoop(ss: ServerSocket) {
        while (_running.value && !ss.isClosed) {
            val client = runCatching { ss.accept() }.getOrNull() ?: break
            exec.execute { handleClient(client) }
        }
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 10_000
                val input = BufferedInputStream(s.getInputStream())
                val out = BufferedOutputStream(s.getOutputStream())
                val parsed = readHttpHeaders(input) ?: return
                val (reqLine, headers) = parsed
                val parts = reqLine.split(' ')
                if (parts.size < 2) {
                    writeJsonResponse(out, "400 Bad Request", """{"ok":false}""")
                    return
                }
                val method = parts[0].uppercase(Locale.ROOT)
                val path = parts[1].substringBefore('?')
                when {
                    method == "GET" && path == "/ping" -> {
                        val ips = localIpv4Addresses()
                        _localIps.value = ips
                        val resp = JSONObject().apply {
                            put("app", "pebble-tv")
                            put("name", deviceName)
                            put("port", _port.value)
                        }.toString()
                        writeJsonResponse(out, "200 OK", resp)
                    }
                    method == "POST" && path == "/play" -> {
                        val len = headers["content-length"]?.toIntOrNull()?.coerceIn(0, 64 * 1024) ?: 0
                        val rawBody = if (len > 0) String(readExactBytes(input, len), StandardCharsets.UTF_8) else ""
                        val obj = runCatching { JSONObject(rawBody) }.getOrNull()
                        val url = obj?.optString("url").orEmpty()
                        if (obj == null || !isAllowedCastUrl(url)) {
                            writeJsonResponse(out, "400 Bad Request", """{"ok":false,"error":"invalid_url"}""")
                            return
                        }
                        val payload = CastPayload(
                            url = url,
                            title = obj.optString("title", "Video"),
                            ext = obj.optString("ext", ""),
                            dur = obj.optLong("dur", 0L),
                            size = obj.optLong("size", 0L),
                            w = obj.optInt("w", 0),
                            h = obj.optInt("h", 0),
                        )
                        _lastReceived.value = payload
                        writeJsonResponse(out, "200 OK", """{"ok":true}""")
                        mainHandler.post { onPlayPayload(payload) }
                    }
                    else -> writeJsonResponse(out, "404 Not Found", """{"ok":false}""")
                }
            }
        }
    }

    private fun udpResponderLoop(httpPort: Int) {
        val sock = runCatching {
            DatagramSocket(null).apply {
                reuseAddress = true
                broadcast = true
                bind(InetSocketAddress(CAST_DISC_PORT))
            }
        }.getOrNull() ?: return
        udpSocket = sock
        val buf = ByteArray(512)
        while (_running.value && !sock.isClosed) {
            val pkt = DatagramPacket(buf, buf.size)
            val ok = runCatching { sock.receive(pkt); true }.getOrDefault(false)
            if (!ok) break
            val msg = String(pkt.data, pkt.offset, pkt.length, StandardCharsets.UTF_8).trim()
            if (msg == CAST_DISCOVER_MSG) {
                val reply = JSONObject().apply {
                    put("app", "pebble-tv")
                    put("name", deviceName)
                    put("port", httpPort)
                }.toString().toByteArray(StandardCharsets.UTF_8)
                runCatching {
                    sock.send(DatagramPacket(reply, reply.size, pkt.address, pkt.port))
                }
            }
        }
    }

    private fun registerNsd(httpPort: Int) {
        val mgr = nsd ?: return
        val info = NsdServiceInfo().apply {
            serviceName = "PebbleTV-$deviceName"
            serviceType = CAST_SERVICE_TYPE
            port = httpPort
        }
        val listener = object : NsdManager.RegistrationListener {
            override fun onServiceRegistered(serviceInfo: NsdServiceInfo) {}
            override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            override fun onServiceUnregistered(serviceInfo: NsdServiceInfo) {}
            override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
        }
        regListener = listener
        runCatching { mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener) }
    }
}

/**
 * Local LAN/Hotspot HTTP/1.1 Range streamer + TV discovery sender running on Phone/Tablet.
 * Streams the original video container bytes directly so embedded subtitles & instant seeking work.
 */
class PhoneCastSender(context: Context) {
    private val appCtx = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val exec = Executors.newCachedThreadPool()
    private val nsd = runCatching { appCtx.getSystemService(Context.NSD_SERVICE) as? NsdManager }.getOrNull()
    private val wifi = runCatching { appCtx.getSystemService(Context.WIFI_SERVICE) as? WifiManager }.getOrNull()
    private var multicastLock: WifiManager.MulticastLock? = null

    private var streamServer: ServerSocket? = null
    private var streamPort: Int = 0
    private var nsdDiscListener: NsdManager.DiscoveryListener? = null
    private val deviceMap = ConcurrentHashMap<String, CastDevice>()

    @Volatile private var activeToken: String = ""
    @Volatile private var activeUri: Uri? = null
    @Volatile private var activeMime: String = "application/octet-stream"
    @Volatile private var activeSize: Long = -1L

    private val _devices = MutableStateFlow<List<CastDevice>>(emptyList())
    val devices: StateFlow<List<CastDevice>> = _devices.asStateFlow()

    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning.asStateFlow()

    private val _selectedDevice = MutableStateFlow<CastDevice?>(null)
    val selectedDevice: StateFlow<CastDevice?> = _selectedDevice.asStateFlow()

    private val _activeVideo = MutableStateFlow<Video?>(null)
    val activeVideo: StateFlow<Video?> = _activeVideo.asStateFlow()

    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    private val _localIps = MutableStateFlow(localIpv4Addresses())
    val localIps: StateFlow<List<String>> = _localIps.asStateFlow()

    private val _statusMsg = MutableStateFlow<String?>(null)
    val statusMsg: StateFlow<String?> = _statusMsg.asStateFlow()

    private val _errorMsg = MutableStateFlow<String?>(null)
    val errorMsg: StateFlow<String?> = _errorMsg.asStateFlow()

    fun refreshIps() {
        _localIps.value = localIpv4Addresses()
    }

    fun selectDevice(device: CastDevice) {
        _selectedDevice.value = device
        _errorMsg.value = null
    }

    fun clearMessages() {
        _statusMsg.value = null
        _errorMsg.value = null
    }

    private fun upsertDevice(dev: CastDevice) {
        deviceMap[dev.id] = dev
        val list = deviceMap.values.sortedBy { it.name.lowercase(Locale.ROOT) }
        _devices.value = list
        if (_selectedDevice.value == null) _selectedDevice.value = dev
    }

    fun scan() {
        if (_scanning.value) return
        refreshIps()
        _scanning.value = true
        _errorMsg.value = null
        startNsdDiscovery()

        scope.launch {
            runCatching {
                multicastLock = wifi?.createMulticastLock("pebble_phone_cast")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
            val targets = buildSet {
                add("255.255.255.255")
                localIpv4Addresses().forEach { ip ->
                    val prefix = ip.substringBeforeLast('.', "")
                    if (prefix.isNotEmpty()) {
                        add("$prefix.255")
                        // Hotspot gateway / peer quick probe
                        if (!ip.endsWith(".1")) add("$prefix.1")
                    }
                }
            }
            runCatching {
                DatagramSocket().use { sock ->
                    sock.broadcast = true
                    sock.soTimeout = 600
                    val msg = CAST_DISCOVER_MSG.toByteArray(StandardCharsets.UTF_8)
                    repeat(2) {
                        for (t in targets) {
                            runCatching {
                                sock.send(DatagramPacket(msg, msg.size, InetAddress.getByName(t), CAST_DISC_PORT))
                            }
                        }
                        val until = System.currentTimeMillis() + 900L
                        val buf = ByteArray(1024)
                        while (System.currentTimeMillis() < until) {
                            val pkt = DatagramPacket(buf, buf.size)
                            val ok = runCatching { sock.receive(pkt); true }.getOrDefault(false)
                            if (!ok) break
                            val raw = String(pkt.data, pkt.offset, pkt.length, StandardCharsets.UTF_8)
                            val obj = runCatching { JSONObject(raw) }.getOrNull() ?: continue
                            if (obj.optString("app") != "pebble-tv") continue
                            val host = pkt.address?.hostAddress ?: continue
                            val port = obj.optInt("port", CAST_HTTP_PORT)
                            val name = obj.optString("name", "Pebble TV").ifBlank { "Pebble TV" }
                            upsertDevice(CastDevice(name = name, host = host, port = port))
                        }
                    }
                }
            }
            delay(400L)
            stopNsdDiscovery()
            runCatching {
                if (multicastLock?.isHeld == true) multicastLock?.release()
            }
            multicastLock = null
            _scanning.value = false
        }
    }

    fun pingAndAdd(rawInput: String, onResult: (Boolean) -> Unit = {}) {
        val cleaned = rawInput.trim().removePrefix("http://").removePrefix("https://").substringBefore('/')
        if (cleaned.isEmpty()) {
            _errorMsg.value = "ip_invalid"
            onResult(false)
            return
        }
        val host = cleaned.substringBefore(':').trim()
        val port = cleaned.substringAfter(':', "").toIntOrNull() ?: CAST_HTTP_PORT
        if (host.isEmpty() || port !in 1..65535) {
            _errorMsg.value = "ip_invalid"
            onResult(false)
            return
        }
        _errorMsg.value = null
        _scanning.value = true
        scope.launch {
            val ok = runCatching {
                val conn = (URL("http://$host:$port/ping").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 2500
                    readTimeout = 2500
                    requestMethod = "GET"
                }
                val code = conn.responseCode
                val body = conn.inputStream.bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
                conn.disconnect()
                if (code != 200) return@runCatching false
                val obj = JSONObject(body)
                val name = obj.optString("name", "Pebble TV").ifBlank { "Pebble TV" }
                val dev = CastDevice(name = name, host = host, port = obj.optInt("port", port))
                upsertDevice(dev)
                _selectedDevice.value = dev
                true
            }.getOrDefault(false)
            _scanning.value = false
            if (!ok) _errorMsg.value = "tv_unreachable"
            onResult(ok)
        }
    }

    fun castVideo(video: Video, onResult: (Boolean) -> Unit = {}) {
        val tv = _selectedDevice.value
        if (tv == null) {
            _errorMsg.value = "no_tv_selected"
            onResult(false)
            return
        }
        refreshIps()
        val myIp = bestLocalIpFor(tv.host)
        if (myIp == null) {
            _errorMsg.value = "no_local_network"
            onResult(false)
            return
        }
        _sending.value = true
        _errorMsg.value = null
        _statusMsg.value = null
        scope.launch {
            val ok = runCatching {
                ensureStreamServer()
                if (streamPort <= 0) return@runCatching false
                val token = UUID.randomUUID().toString().replace("-", "")
                val resolvedSize = resolveFileSize(video)
                activeToken = token
                activeUri = video.uri
                activeMime = mimeForExt(video.ext)
                activeSize = resolvedSize
                val url = "http://$myIp:$streamPort/video/$token"
                val json = JSONObject().apply {
                    put("url", url)
                    put("title", video.name)
                    put("ext", video.ext)
                    put("dur", video.dur)
                    put("size", if (resolvedSize > 0L) resolvedSize else video.size)
                    put("w", video.w)
                    put("h", video.h)
                }.toString().toByteArray(StandardCharsets.UTF_8)

                val conn = (URL("http://${tv.host}:${tv.port}/play").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 4000
                    readTimeout = 4000
                    requestMethod = "POST"
                    doOutput = true
                    setFixedLengthStreamingMode(json.size)
                    setRequestProperty("Content-Type", "application/json; charset=utf-8")
                }
                conn.outputStream.use { it.write(json) }
                val code = conn.responseCode
                conn.disconnect()
                code in 200..299
            }.getOrDefault(false)
            _sending.value = false
            if (ok) {
                _activeVideo.value = video
                _statusMsg.value = "cast_sent"
            } else {
                _errorMsg.value = "cast_failed"
            }
            onResult(ok)
        }
    }

    fun stopStream() {
        activeToken = ""
        activeUri = null
        _activeVideo.value = null
        _statusMsg.value = null
    }

    fun shutdown() {
        stopStream()
        stopNsdDiscovery()
        runCatching { streamServer?.close() }
        streamServer = null
        streamPort = 0
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock?.release()
        }
        multicastLock = null
        scope.cancel()
        runCatching { exec.shutdownNow() }
    }

    private fun resolveFileSize(video: Video): Long {
        if (video.size > 0L) return video.size
        runCatching {
            appCtx.contentResolver.openAssetFileDescriptor(video.uri, "r")?.use { afd ->
                if (afd.length >= 0L) return afd.length
            }
        }
        runCatching {
            appCtx.contentResolver.query(video.uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                if (c.moveToFirst() && !c.isNull(0)) return c.getLong(0)
            }
        }
        return -1L
    }

    @Synchronized
    private fun ensureStreamServer() {
        if (streamServer != null && streamServer?.isClosed == false && streamPort > 0) return
        val ss = ServerSocket().apply {
            reuseAddress = true
            bind(InetSocketAddress(0))
        }
        streamServer = ss
        streamPort = ss.localPort
        exec.execute {
            while (!ss.isClosed) {
                val client = runCatching { ss.accept() }.getOrNull() ?: break
                exec.execute { handleStreamClient(client) }
            }
        }
    }

    private fun handleStreamClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 30_000
                s.tcpNoDelay = true
                val input = BufferedInputStream(s.getInputStream())
                val out = BufferedOutputStream(s.getOutputStream())
                val parsed = readHttpHeaders(input) ?: return
                val (reqLine, headers) = parsed
                val parts = reqLine.split(' ')
                if (parts.size < 2) return
                val method = parts[0].uppercase(Locale.ROOT)
                val path = parts[1].substringBefore('?')
                val expectedToken = activeToken
                val uri = activeUri
                if (expectedToken.isEmpty() || uri == null || path != "/video/$expectedToken") {
                    writeJsonResponse(out, "404 Not Found", """{"ok":false}""")
                    return
                }
                if (method != "GET" && method != "HEAD") {
                    writeJsonResponse(out, "405 Method Not Allowed", """{"ok":false}""")
                    return
                }

                val totalLen = activeSize
                val rangeHeader = headers["range"]
                var start = 0L
                var end = if (totalLen > 0L) totalLen - 1L else -1L
                var isPartial = false

                if (!rangeHeader.isNullOrBlank() && rangeHeader.startsWith("bytes=")) {
                    val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
                    val dash = spec.indexOf('-')
                    if (dash >= 0) {
                        val sStr = spec.substring(0, dash).trim()
                        val eStr = spec.substring(dash + 1).trim()
                        if (sStr.isNotEmpty()) {
                            start = sStr.toLongOrNull() ?: 0L
                            if (eStr.isNotEmpty()) {
                                val parsedEnd = eStr.toLongOrNull()
                                if (parsedEnd != null) end = if (totalLen > 0L) minOf(parsedEnd, totalLen - 1L) else parsedEnd
                            }
                            isPartial = true
                        } else if (eStr.isNotEmpty() && totalLen > 0L) {
                            val suffix = eStr.toLongOrNull() ?: 0L
                            start = (totalLen - suffix).coerceAtLeast(0L)
                            end = totalLen - 1L
                            isPartial = true
                        }
                    }
                }

                if (totalLen > 0L && start >= totalLen) {
                    val head = buildString {
                        append("HTTP/1.1 416 Range Not Satisfiable\r\n")
                        append("Content-Range: bytes */").append(totalLen).append("\r\n")
                        append("Content-Length: 0\r\n")
                        append("Connection: close\r\n\r\n")
                    }.toByteArray(StandardCharsets.ISO_8859_1)
                    out.write(head)
                    out.flush()
                    return
                }

                val contentLen = if (end >= start && totalLen > 0L) (end - start + 1L) else -1L
                val head = buildString {
                    append(if (isPartial) "HTTP/1.1 206 Partial Content\r\n" else "HTTP/1.1 200 OK\r\n")
                    append("Content-Type: ").append(activeMime).append("\r\n")
                    append("Accept-Ranges: bytes\r\n")
                    if (contentLen >= 0L) append("Content-Length: ").append(contentLen).append("\r\n")
                    if (isPartial && totalLen > 0L && end >= start) {
                        append("Content-Range: bytes ").append(start).append('-').append(end).append('/').append(totalLen).append("\r\n")
                    }
                    append("Connection: close\r\n\r\n")
                }.toByteArray(StandardCharsets.ISO_8859_1)
                out.write(head)
                out.flush()
                if (method == "HEAD") return

                streamUriRange(uri, start, contentLen, out)
            }
        }
    }

    private fun streamUriRange(uri: Uri, start: Long, maxBytes: Long, out: BufferedOutputStream) {
        val buf = ByteArray(128 * 1024)
        var remaining = if (maxBytes >= 0L) maxBytes else Long.MAX_VALUE
        val pfd = runCatching { appCtx.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
        if (pfd != null) {
            pfd.use { fd ->
                FileInputStream(fd.fileDescriptor).use { fis ->
                    val ch = fis.channel
                    if (start > 0L) {
                        runCatching { ch.position(start) }.onFailure {
                            var skipped = 0L
                            while (skipped < start) {
                                val n = fis.skip(start - skipped)
                                if (n <= 0L) break
                                skipped += n
                            }
                        }
                    }
                    while (remaining > 0L) {
                        val want = minOf(buf.size.toLong(), remaining).toInt()
                        val read = fis.read(buf, 0, want)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        if (maxBytes >= 0L) remaining -= read
                    }
                    out.flush()
                }
            }
            return
        }
        // Fallback for non-seekable streams
        appCtx.contentResolver.openInputStream(uri)?.use { stream ->
            var skipped = 0L
            while (skipped < start) {
                val n = stream.skip(start - skipped)
                if (n <= 0L) break
                skipped += n
            }
            while (remaining > 0L) {
                val want = minOf(buf.size.toLong(), remaining).toInt()
                val read = stream.read(buf, 0, want)
                if (read <= 0) break
                out.write(buf, 0, read)
                if (maxBytes >= 0L) remaining -= read
            }
            out.flush()
        }
    }

    private fun startNsdDiscovery() {
        val mgr = nsd ?: return
        stopNsdDiscovery()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) {}
            override fun onServiceFound(service: NsdServiceInfo) {
                if (service.serviceType.contains("pebbletv")) {
                    runCatching {
                        mgr.resolveService(service, object : NsdManager.ResolveListener {
                            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                            override fun onServiceResolved(info: NsdServiceInfo) {
                                val host = info.host?.hostAddress ?: return
                                val name = info.serviceName.removePrefix("PebbleTV-").ifBlank { "Pebble TV" }
                                upsertDevice(CastDevice(name = name, host = host, port = info.port))
                            }
                        })
                    }
                }
            }
            override fun onServiceLost(service: NsdServiceInfo) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {}
            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {}
        }
        nsdDiscListener = listener
        runCatching { mgr.discoverServices(CAST_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener) }
    }

    private fun stopNsdDiscovery() {
        nsdDiscListener?.let { l -> runCatching { nsd?.stopServiceDiscovery(l) } }
        nsdDiscListener = null
    }
}
