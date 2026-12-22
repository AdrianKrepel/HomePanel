package pl.homepanel.app.remote

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import pl.homepanel.app.data.AlarmState
import pl.homepanel.app.data.AppSettings
import pl.homepanel.app.data.ConnectionStatus
import pl.homepanel.app.data.HaEntity
import pl.homepanel.app.data.HomeMode
import pl.homepanel.app.data.PanelAutomation
import pl.homepanel.app.data.SettingsStore
import pl.homepanel.app.data.TabletHealth
import pl.homepanel.app.data.WeatherInfo
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.SecureRandom
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Utwardzony wbudowany serwer HTTP dla zdalnego panelu WWW HomePanel:
 *  - Brak CORS wildcard (`*`) — wyłącznie same-origin
 *  - Losowe tokeny sesyjne w ciasteczku `HttpOnly; SameSite=Strict` (brak PIN-u w URL!)
 *  - Ograniczenie prób PIN na IP (5 prób -> blokada 60 s) + porównanie stałoczasowe
 *  - Ograniczona pula wątków (8), limity długości nagłówków (8 KB) i liczby nagłówków (64)
 *  - Endpointy backupu/przywracania konfiguracji JSON (bez sekretów)
 */
class RemoteWebServer(
    private val port: Int,
    private val provider: Provider
) {
    interface Provider {
        fun getSettings(): AppSettings
        fun getVisibleEntities(): Map<String, HaEntity>
        fun getWeather(): WeatherInfo
        fun getTabletHealth(): TabletHealth
        fun getHomeMode(): HomeMode
        fun getAlarmState(): AlarmState
        fun getArmCountdown(): Int
        fun getConnectionStatus(): ConnectionStatus
        fun getAutomations(): List<PanelAutomation>
        fun isDimmed(): Boolean
        fun isLayoutEditMode(): Boolean
        fun onAction(json: JSONObject): String
        fun captureScreenJpeg(): ByteArray?
        fun dispatchRemoteTap(normX: Float, normY: Float): Boolean
        fun dispatchRemoteSwipe(x1: Float, y1: Float, x2: Float, y2: Float, durationMs: Long): Boolean
        fun exportBackupJson(): JSONObject
        fun importBackupJson(json: JSONObject): String
        fun getHtmlPageBytes(): ByteArray
    }

    private data class FailureRecord(var count: Int = 0, var lockedUntilMs: Long = 0L)

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private val pool = Executors.newFixedThreadPool(MAX_WORKERS)
    private val secureRandom = SecureRandom()
    private val activeSessions = ConcurrentHashMap<String, Long>() // token -> expiryMs
    private val failedAttempts = ConcurrentHashMap<String, FailureRecord>()

    fun start() {
        if (running.getAndSet(true)) return
        pool.execute {
            runCatching {
                val ss = ServerSocket(port)
                ss.reuseAddress = true
                serverSocket = ss
                Log.i(TAG, "Utwardzony serwer WWW uruchomiony na porcie $port")
                while (running.get()) {
                    val client = runCatching { ss.accept() }.getOrNull() ?: break
                    pool.execute { handleClient(client) }
                }
            }.onFailure { e ->
                Log.w(TAG, "Nie udało się uruchomić serwera WWW (port $port): ${e.message}")
            }.also {
                running.set(false)
            }
        }
    }

    fun stop() {
        running.set(false)
        activeSessions.clear()
        runCatching { serverSocket?.close() }
        serverSocket = null
        pool.shutdownNow()
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 10_000
                val clientIp = s.inetAddress?.hostAddress ?: "unknown"
                val input = BufferedInputStream(s.getInputStream())
                val output = BufferedOutputStream(s.getOutputStream())

                val requestLine = readLineBounded(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val path = parts[1].substringBefore("?")

                val headers = HashMap<String, String>()
                var headerCount = 0
                while (headerCount < MAX_HEADERS) {
                    val line = readLineBounded(input) ?: break
                    if (line.isEmpty()) break
                    headerCount++
                    val idx = line.indexOf(":")
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase()] =
                            line.substring(idx + 1).trim()
                    }
                }

                val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
                if (contentLength < 0 || contentLength > MAX_BODY_BYTES) {
                    writeJson(output, 413, "Payload Too Large", JSONObject().put("error", "Za duże żądanie"))
                    return
                }
                val body = if (contentLength > 0) {
                    val buf = ByteArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val n = input.read(buf, read, contentLength - read)
                        if (n <= 0) break
                        read += n
                    }
                    String(buf, 0, read, Charsets.UTF_8)
                } else ""

                val settings = provider.getSettings()
                val cookieToken = parseCookieToken(headers["cookie"].orEmpty())
                val isAuthorized = !settings.remoteWebRequirePin || isValidSession(cookieToken)

                when {
                    method == "GET" && (path == "/" || path == "/index.html") -> {
                        writeResponse(
                            output, 200, "OK", "text/html; charset=utf-8",
                            provider.getHtmlPageBytes()
                        )
                    }

                    method == "GET" && path == "/api/info" -> {
                        writeJson(output, 200, "OK", JSONObject().put("requirePin", settings.remoteWebRequirePin))
                    }

                    method == "POST" && path == "/api/auth" -> {
                        handleAuth(output, clientIp, body, settings)
                    }

                    method == "POST" && path == "/api/logout" -> {
                        if (cookieToken.isNotBlank()) activeSessions.remove(cookieToken)
                        writeResponse(
                            output, 200, "OK", "application/json; charset=utf-8",
                            """{"ok":true}""".toByteArray(Charsets.UTF_8),
                            extraHeaders = listOf("Set-Cookie: $COOKIE_NAME=; Path=/; Max-Age=0; HttpOnly; SameSite=Strict")
                        )
                    }

                    !isAuthorized -> {
                        writeJson(output, 401, "Unauthorized", JSONObject().put("error", "Wymagane logowanie PIN"))
                    }

                    method == "GET" && path == "/api/state" -> {
                        writeJson(output, 200, "OK", buildStateJson())
                    }

                    method == "POST" && path == "/api/action" -> {
                        val req = runCatching { JSONObject(body) }.getOrNull()
                        if (req == null) {
                            writeJson(output, 400, "Bad Request", JSONObject().put("error", "Invalid JSON"))
                        } else {
                            val msg = provider.onAction(req)
                            writeJson(output, 200, "OK", JSONObject().put("ok", true).put("message", msg))
                        }
                    }

                    method == "GET" && path == "/api/screen.jpg" -> {
                        val jpeg = provider.captureScreenJpeg()
                        if (jpeg != null && jpeg.isNotEmpty()) {
                            writeResponse(output, 200, "OK", "image/jpeg", jpeg)
                        } else {
                            writeJson(output, 503, "Service Unavailable", JSONObject().put("error", "Podgląd chwilowo niedostępny"))
                        }
                    }

                    method == "POST" && path == "/api/tap" -> {
                        val req = runCatching { JSONObject(body) }.getOrNull()
                        val x = req?.optDouble("x", -1.0)?.toFloat() ?: -1f
                        val y = req?.optDouble("y", -1.0)?.toFloat() ?: -1f
                        if (x in 0f..1f && y in 0f..1f) {
                            val ok = provider.dispatchRemoteTap(x, y)
                            writeJson(output, 200, "OK", JSONObject().put("ok", ok))
                        } else {
                            writeJson(output, 400, "Bad Request", JSONObject().put("error", "Nieprawidłowe x/y"))
                        }
                    }

                    method == "POST" && path == "/api/swipe" -> {
                        val req = runCatching { JSONObject(body) }.getOrNull()
                        val x1 = req?.optDouble("x1", -1.0)?.toFloat() ?: -1f
                        val y1 = req?.optDouble("y1", -1.0)?.toFloat() ?: -1f
                        val x2 = req?.optDouble("x2", -1.0)?.toFloat() ?: -1f
                        val y2 = req?.optDouble("y2", -1.0)?.toFloat() ?: -1f
                        val dur = req?.optLong("durationMs", 280L)?.coerceIn(80L, 1200L) ?: 280L
                        if (x1 in 0f..1f && y1 in 0f..1f && x2 in 0f..1f && y2 in 0f..1f) {
                            val ok = provider.dispatchRemoteSwipe(x1, y1, x2, y2, dur)
                            writeJson(output, 200, "OK", JSONObject().put("ok", ok))
                        } else {
                            writeJson(output, 400, "Bad Request", JSONObject().put("error", "Nieprawidłowe współrzędne swipe"))
                        }
                    }

                    method == "GET" && path == "/api/backup" -> {
                        writeResponse(
                            output, 200, "OK", "application/json; charset=utf-8",
                            provider.exportBackupJson().toString(2).toByteArray(Charsets.UTF_8),
                            extraHeaders = listOf("Content-Disposition: attachment; filename=\"homepanel-backup.json\"")
                        )
                    }

                    method == "POST" && path == "/api/restore" -> {
                        val req = runCatching { JSONObject(body) }.getOrNull()
                        if (req == null) {
                            writeJson(output, 400, "Bad Request", JSONObject().put("error", "Nieprawidłowy plik JSON"))
                        } else {
                            val msg = provider.importBackupJson(req)
                            writeJson(output, 200, "OK", JSONObject().put("ok", true).put("message", msg))
                        }
                    }

                    else -> writeJson(output, 404, "Not Found", JSONObject().put("error", "Not found"))
                }
            }.onFailure {
                Log.w(TAG, "Błąd obsługi żądania HTTP: ${it.message}")
            }
        }
    }

    private fun handleAuth(
        output: BufferedOutputStream,
        clientIp: String,
        body: String,
        settings: AppSettings
    ) {
        val now = System.currentTimeMillis()
        val rec = failedAttempts.getOrPut(clientIp) { FailureRecord() }
        if (rec.lockedUntilMs > now) {
            val sec = ((rec.lockedUntilMs - now) / 1000L).coerceAtLeast(1L)
            writeJson(
                output, 429, "Too Many Requests",
                JSONObject().put("ok", false).put("error", "Zbyt wiele prób — odczekaj $sec s.")
            )
            return
        }

        val reqPin = runCatching { JSONObject(body).optString("pin") }.getOrDefault("")
        val ok = !settings.remoteWebRequirePin || SettingsStore.constantTimeEquals(reqPin, settings.adminPin)
        if (ok) {
            failedAttempts.remove(clientIp)
            val token = generateSessionToken()
            activeSessions[token] = now + SESSION_TTL_MS
            cleanupExpiredSessions(now)
            writeResponse(
                output, 200, "OK", "application/json; charset=utf-8",
                """{"ok":true}""".toByteArray(Charsets.UTF_8),
                extraHeaders = listOf(
                    "Set-Cookie: $COOKIE_NAME=$token; Path=/; Max-Age=${SESSION_TTL_MS / 1000L}; HttpOnly; SameSite=Strict"
                )
            )
        } else {
            rec.count++
            if (rec.count >= MAX_PIN_ATTEMPTS) {
                rec.lockedUntilMs = now + LOCKOUT_DURATION_MS
                rec.count = 0
                writeJson(
                    output, 429, "Too Many Requests",
                    JSONObject().put("ok", false).put("error", "Zablokowano na 60 s po 5 błędnych próbach.")
                )
            } else {
                writeJson(
                    output, 401, "Unauthorized",
                    JSONObject().put("ok", false).put("error", "Nieprawidłowy kod PIN (${rec.count}/$MAX_PIN_ATTEMPTS)")
                )
            }
        }
    }

    private fun generateSessionToken(): String {
        val bytes = ByteArray(32)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun isValidSession(token: String): Boolean {
        if (token.isBlank()) return false
        val expiry = activeSessions[token] ?: return false
        if (System.currentTimeMillis() > expiry) {
            activeSessions.remove(token)
            return false
        }
        return true
    }

    private fun cleanupExpiredSessions(now: Long) {
        val it = activeSessions.entries.iterator()
        while (it.hasNext()) {
            if (it.next().value < now) it.remove()
        }
    }

    private fun parseCookieToken(cookieHeader: String): String {
        if (cookieHeader.isBlank()) return ""
        return cookieHeader.split(";")
            .map { it.trim() }
            .firstOrNull { it.startsWith("$COOKIE_NAME=") }
            ?.substringAfter("=")
            .orEmpty()
    }

    private fun buildStateJson(): JSONObject {
        val weather = provider.getWeather()
        val health = provider.getTabletHealth()
        val settings = provider.getSettings()
        val entitiesArr = JSONArray().apply {
            provider.getVisibleEntities().values.sortedBy { it.friendlyName }.forEach { e ->
                put(
                    JSONObject().apply {
                        put("id", e.entityId)
                        put("name", e.friendlyName)
                        put("domain", e.domain.name)
                        put("state", e.state)
                        put("isOn", e.isOn)
                        put("brightnessPercent", e.brightnessPercent)
                        if (e.currentPosition != null) put("currentPosition", e.currentPosition)
                        if (e.currentTemperature != null) put("currentTemp", e.currentTemperature)
                        if (e.targetTemperature != null) put("targetTemp", e.targetTemperature)
                        if (e.mediaTitle.isNotBlank()) put("mediaTitle", e.mediaTitle)
                        if (e.mediaArtist.isNotBlank()) put("mediaArtist", e.mediaArtist)
                    }
                )
            }
        }
        val modesArr = JSONArray().apply {
            settings.customModes.forEach { m ->
                put(JSONObject().put("id", m.id).put("title", m.title).put("isActive", m.isActive))
            }
        }
        val autosArr = JSONArray().apply {
            provider.getAutomations().forEach { a ->
                put(
                    JSONObject()
                        .put("id", a.id)
                        .put("name", a.name)
                        .put("enabled", a.enabled)
                        .put("trigger", a.triggerType.label)
                )
            }
        }
        val alarm = provider.getAlarmState()
        val alarmLabel = if (alarm == AlarmState.ARMING) "Uzbrajanie (${provider.getArmCountdown()}s)" else alarm.label

        return JSONObject().apply {
            put("time", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
            put("connectionStatus", provider.getConnectionStatus().label)
            put("homeMode", provider.getHomeMode().name)
            put("alarmState", alarm.name)
            put("alarmStateLabel", alarmLabel)
            put("isDimmed", provider.isDimmed())
            put("isLayoutEditMode", provider.isLayoutEditMode())
            put("dashboardLayout", SettingsStore.serializeDashboardLayout(settings.dashboardLayout))
            put("weatherTemp", weather.temperature)
            put("weatherDescription", weather.description)
            put("batteryPercent", health.batteryPercent)
            put("isCharging", health.isCharging)
            put("batteryTemp", health.temperatureCelsius.toDouble())
            put("entities", entitiesArr)
            put("customModes", modesArr)
            put("automations", autosArr)
        }
    }

    private fun readLineBounded(input: BufferedInputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) return if (out.size() == 0) null else out.toString("UTF-8")
            if (b == '\n'.code) break
            if (b != '\r'.code) {
                if (out.size() >= MAX_LINE_BYTES) error("Nagłówek HTTP przekracza limit")
                out.write(b)
            }
        }
        return out.toString("UTF-8")
    }

    private fun writeJson(out: BufferedOutputStream, code: Int, reason: String, json: JSONObject) {
        writeResponse(out, code, reason, "application/json; charset=utf-8", json.toString().toByteArray(Charsets.UTF_8))
    }

    private fun writeResponse(
        out: BufferedOutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray,
        extraHeaders: List<String> = emptyList()
    ) {
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("X-Frame-Options: DENY\r\n")
            extraHeaders.forEach { append("$it\r\n") }
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))
        if (body.isNotEmpty()) out.write(body)
        out.flush()
    }

    companion object {
        private const val TAG = "RemoteWebServer"
        private const val COOKIE_NAME = "hp_session"
        private const val MAX_WORKERS = 8
        private const val MAX_HEADERS = 64
        private const val MAX_LINE_BYTES = 8192
        private const val MAX_BODY_BYTES = 512 * 1024
        private const val MAX_PIN_ATTEMPTS = 5
        private const val LOCKOUT_DURATION_MS = 60_000L
        private const val SESSION_TTL_MS = 8 * 3600_000L

        fun getLocalIpAddress(): String? {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            return addr.hostAddress
                        }
                    }
                }
                null
            }.getOrNull()
        }
    }
}
