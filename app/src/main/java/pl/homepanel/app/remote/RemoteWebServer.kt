package pl.homepanel.app.remote

import android.util.Log
import org.json.JSONArray
import org.json.JSONObject
import pl.homepanel.app.data.AlarmState
import pl.homepanel.app.data.AppSettings
import pl.homepanel.app.data.ConnectionStatus
import pl.homepanel.app.data.HaEntity
import pl.homepanel.app.data.HomeMode
import pl.homepanel.app.data.NavTab
import pl.homepanel.app.data.PanelAutomation
import pl.homepanel.app.data.WeatherInfo
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Lekki wbudowany serwer HTTP (bez dodatkowych zależności Gradle) umożliwiający
 * zdalny dostęp do aplikacji HomePanel z poziomu przeglądarki WWW w sieci lokalnej/VPN:
 *  - GET  /                -> interaktywny panel WWW
 *  - GET  /api/info        -> informacja czy wymagany jest PIN
 *  - POST /api/auth        -> weryfikacja PIN
 *  - GET  /api/state       -> bieżący stan aplikacji i encji (JSON)
 *  - POST /api/action      -> wywołanie akcji w ViewModel
 *  - GET  /api/screen.jpg  -> zrzut aktualnego ekranu aplikacji (PixelCopy JPEG)
 *  - POST /api/tap         -> zdalne kliknięcie w ekran aplikacji (x,y w 0..1)
 */
class RemoteWebServer(
    private val port: Int,
    private val provider: Provider
) {
    interface Provider {
        fun getSettings(): AppSettings
        fun getVisibleEntities(): Map<String, HaEntity>
        fun getWeather(): WeatherInfo
        fun getHomeMode(): HomeMode
        fun getAlarmState(): AlarmState
        fun getArmCountdown(): Int
        fun getConnectionStatus(): ConnectionStatus
        fun getAutomations(): List<PanelAutomation>
        fun isDimmed(): Boolean
        fun onAction(json: JSONObject): String
        fun captureScreenJpeg(): ByteArray?
        fun dispatchRemoteTap(normX: Float, normY: Float): Boolean
    }

    private val running = AtomicBoolean(false)
    private var serverSocket: ServerSocket? = null
    private val pool = Executors.newCachedThreadPool()

    fun start() {
        if (running.getAndSet(true)) return
        pool.execute {
            runCatching {
                val ss = ServerSocket(port)
                ss.reuseAddress = true
                serverSocket = ss
                Log.i(TAG, "Zdalny panel WWW uruchomiony na porcie $port")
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
        runCatching { serverSocket?.close() }
        serverSocket = null
        pool.shutdownNow()
    }

    private fun handleClient(socket: Socket) {
        socket.use { s ->
            runCatching {
                s.soTimeout = 10_000
                val input = BufferedInputStream(s.getInputStream())
                val output = BufferedOutputStream(s.getOutputStream())

                val requestLine = readLine(input) ?: return
                val parts = requestLine.split(" ")
                if (parts.size < 2) return
                val method = parts[0].uppercase()
                val rawTarget = parts[1]
                val path = rawTarget.substringBefore("?")
                val query = parseQuery(rawTarget.substringAfter("?", ""))

                val headers = HashMap<String, String>()
                while (true) {
                    val line = readLine(input) ?: break
                    if (line.isEmpty()) break
                    val idx = line.indexOf(":")
                    if (idx > 0) {
                        headers[line.substring(0, idx).trim().lowercase()] =
                            line.substring(idx + 1).trim()
                    }
                }

                val contentLength = headers["content-length"]?.toIntOrNull() ?: 0
                val body = if (contentLength > 0 && contentLength < 1_000_000) {
                    val buf = ByteArray(contentLength)
                    var read = 0
                    while (read < contentLength) {
                        val n = input.read(buf, read, contentLength - read)
                        if (n <= 0) break
                        read += n
                    }
                    String(buf, 0, read, Charsets.UTF_8)
                } else ""

                if (method == "OPTIONS") {
                    writeResponse(output, 204, "No Content", "text/plain", ByteArray(0))
                    return
                }

                val settings = provider.getSettings()
                val suppliedPin = headers["x-panel-pin"] ?: query["pin"].orEmpty()
                val isAuthorized = !settings.remoteWebRequirePin || suppliedPin == settings.alarmPin

                when {
                    method == "GET" && (path == "/" || path == "/index.html") -> {
                        writeResponse(
                            output, 200, "OK", "text/html; charset=utf-8",
                            RemoteWebHtml.PAGE.toByteArray(Charsets.UTF_8)
                        )
                    }

                    method == "GET" && path == "/api/info" -> {
                        val json = JSONObject().put("requirePin", settings.remoteWebRequirePin)
                        writeJson(output, 200, "OK", json)
                    }

                    method == "POST" && path == "/api/auth" -> {
                        val reqPin = runCatching { JSONObject(body).optString("pin") }.getOrDefault("")
                        if (!settings.remoteWebRequirePin || reqPin == settings.alarmPin) {
                            writeJson(output, 200, "OK", JSONObject().put("ok", true))
                        } else {
                            writeJson(output, 401, "Unauthorized", JSONObject().put("ok", false))
                        }
                    }

                    !isAuthorized -> {
                        writeJson(
                            output, 401, "Unauthorized",
                            JSONObject().put("error", "Wymagany poprawny kod PIN")
                        )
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
                            writeJson(
                                output, 503, "Service Unavailable",
                                JSONObject().put("error", "Podgląd ekranu chwilowo niedostępny")
                            )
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

                    else -> {
                        writeJson(output, 404, "Not Found", JSONObject().put("error", "Not found"))
                    }
                }
            }.onFailure {
                Log.w(TAG, "Błąd obsługi żądania HTTP: ${it.message}")
            }
        }
    }

    private fun buildStateJson(): JSONObject {
        val weather = provider.getWeather()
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
                    }
                )
            }
        }
        val modesArr = JSONArray().apply {
            settings.customModes.forEach { m ->
                put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("title", m.title)
                        put("isActive", m.isActive)
                    }
                )
            }
        }
        val autosArr = JSONArray().apply {
            provider.getAutomations().forEach { a ->
                put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("name", a.name)
                        put("enabled", a.enabled)
                        put("trigger", a.triggerType.label)
                    }
                )
            }
        }
        val alarm = provider.getAlarmState()
        val alarmLabel = if (alarm == AlarmState.ARMING) {
            "Uzbrajanie (${provider.getArmCountdown()}s)"
        } else {
            alarm.label
        }

        return JSONObject().apply {
            put("time", LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm")))
            put("connectionStatus", provider.getConnectionStatus().label)
            put("homeMode", provider.getHomeMode().name)
            put("alarmState", alarm.name)
            put("alarmStateLabel", alarmLabel)
            put("isDimmed", provider.isDimmed())
            put("weatherTemp", weather.temperature)
            put("weatherDescription", weather.description)
            put("entities", entitiesArr)
            put("customModes", modesArr)
            put("automations", autosArr)
        }
    }

    private fun readLine(input: BufferedInputStream): String? {
        val out = ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (out.size() == 0) null else out.toString("UTF-8")
            }
            if (b == '\n'.code) break
            if (b != '\r'.code) out.write(b)
        }
        return out.toString("UTF-8")
    }

    private fun parseQuery(q: String): Map<String, String> {
        if (q.isBlank()) return emptyMap()
        return q.split("&").mapNotNull { pair ->
            val idx = pair.indexOf("=")
            if (idx <= 0) null else {
                val k = URLDecoder.decode(pair.substring(0, idx), "UTF-8")
                val v = URLDecoder.decode(pair.substring(idx + 1), "UTF-8")
                k to v
            }
        }.toMap()
    }

    private fun writeJson(out: BufferedOutputStream, code: Int, reason: String, json: JSONObject) {
        writeResponse(
            out, code, reason, "application/json; charset=utf-8",
            json.toString().toByteArray(Charsets.UTF_8)
        )
    }

    private fun writeResponse(
        out: BufferedOutputStream,
        code: Int,
        reason: String,
        contentType: String,
        body: ByteArray
    ) {
        val header = buildString {
            append("HTTP/1.1 $code $reason\r\n")
            append("Content-Type: $contentType\r\n")
            append("Content-Length: ${body.size}\r\n")
            append("Cache-Control: no-store\r\n")
            append("Access-Control-Allow-Origin: *\r\n")
            append("Access-Control-Allow-Headers: Content-Type, X-Panel-Pin\r\n")
            append("Access-Control-Allow-Methods: GET, POST, OPTIONS\r\n")
            append("Connection: close\r\n\r\n")
        }
        out.write(header.toByteArray(Charsets.US_ASCII))
        if (body.isNotEmpty()) out.write(body)
        out.flush()
    }

    companion object {
        private const val TAG = "RemoteWebServer"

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
