package pl.homepanel.app.data

import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

data class HaAuthTokens(
    val accessToken: String,
    val refreshToken: String = ""
)

data class StateChangeEvent(
    val entityId: String,
    val oldState: String?,
    val newState: String
)

class HomeAssistantClient {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val okHttp = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS) // WebSocket
        .pingInterval(25, TimeUnit.SECONDS)
        .build()

    private val restClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private var webSocket: WebSocket? = null
    private var reconnectJob: Job? = null
    private var flushJob: Job? = null
    private var currentUrl: String = ""
    private var currentToken: String = ""
    private var currentRefreshToken: String = ""
    private var shouldStayConnected: Boolean = false
    private val refreshInProgress = AtomicBoolean(false)

    private val messageId = AtomicInteger(1)
    private var getStatesRequestId: Int = -1
    private var getForecastRequestId: Int = -1
    private var areaRegistryRequestId: Int = -1
    private var deviceRegistryRequestId: Int = -1
    private var entityRegistryRequestId: Int = -1
    private var forecastEntityId: String = ""
    private var reconnectAttempts = 0

    // Rejestry pokoi (Areas) z Home Assistant
    private val areaNames = ConcurrentHashMap<String, String>()
    private val deviceAreas = ConcurrentHashMap<String, String>()
    private val entityAreas = ConcurrentHashMap<String, String>()

    // Buforowane aktualizacje stanów (batching co 200ms -> brak kopiowania mapy co pojedynczy event!)
    private val pendingEntityUpdates = ConcurrentHashMap<String, HaEntity>()
    private val entityLock = Any()

    private val _status = MutableStateFlow(ConnectionStatus.DISCONNECTED)
    val status: StateFlow<ConnectionStatus> = _status.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _entities = MutableStateFlow<Map<String, HaEntity>>(emptyMap())
    val entities: StateFlow<Map<String, HaEntity>> = _entities.asStateFlow()

    private val _forecasts = MutableStateFlow<List<DailyForecast>>(emptyList())
    val forecasts: StateFlow<List<DailyForecast>> = _forecasts.asStateFlow()

    private val _stateChanges = MutableSharedFlow<StateChangeEvent>(extraBufferCapacity = 64)
    val stateChanges: SharedFlow<StateChangeEvent> = _stateChanges.asSharedFlow()

    private val _refreshedTokens = MutableSharedFlow<HaAuthTokens>(extraBufferCapacity = 4)
    val refreshedTokens: SharedFlow<HaAuthTokens> = _refreshedTokens.asSharedFlow()

    fun connect(baseUrl: String, token: String, refreshToken: String = "") {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        val cleanToken = token.trim()
        if (cleanUrl.isEmpty() || cleanToken.isEmpty()) {
            _status.value = ConnectionStatus.ERROR
            _lastError.value = "Podaj adres URL Home Assistant oraz token lub zaloguj się."
            return
        }

        if (cleanUrl.startsWith("http://", ignoreCase = true) && !isPrivateLanUrl(cleanUrl)) {
            _lastError.value = "Uwaga: połączenie HTTP poza siecią lokalną jest nieszyfrowane — użyj HTTPS."
        } else {
            _lastError.value = null
        }

        currentUrl = cleanUrl
        currentToken = cleanToken
        currentRefreshToken = refreshToken.trim()
        shouldStayConnected = true
        reconnectAttempts = 0
        reconnectJob?.cancel()
        openWebSocket()
    }

    fun disconnect() {
        shouldStayConnected = false
        reconnectJob?.cancel()
        flushJob?.cancel()
        pendingEntityUpdates.clear()
        webSocket?.close(1000, "Rozłączono przez użytkownika")
        webSocket = null
        _status.value = ConnectionStatus.DISCONNECTED
    }

    private fun buildWebSocketUrl(baseUrl: String): String {
        val wsBase = when {
            baseUrl.startsWith("https://", ignoreCase = true) ->
                "wss://" + baseUrl.substringAfter("://")
            baseUrl.startsWith("http://", ignoreCase = true) ->
                "ws://" + baseUrl.substringAfter("://")
            baseUrl.startsWith("ws://", ignoreCase = true) ||
                baseUrl.startsWith("wss://", ignoreCase = true) -> baseUrl
            else -> "ws://$baseUrl"
        }
        return "${wsBase.trimEnd('/')}/api/websocket"
    }

    private fun openWebSocket() {
        webSocket?.cancel()
        _status.value = ConnectionStatus.CONNECTING

        val wsUrl = buildWebSocketUrl(currentUrl)
        val request = runCatching {
            Request.Builder().url(wsUrl).build()
        }.getOrElse { e ->
            _status.value = ConnectionStatus.ERROR
            _lastError.value = "Nieprawidłowy adres URL: ${e.message}"
            return
        }

        webSocket = okHttp.newWebSocket(request, object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                handleMessage(webSocket, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (shouldStayConnected) {
                    _status.value = ConnectionStatus.CONNECTING
                    scheduleReconnect()
                } else {
                    _status.value = ConnectionStatus.DISCONNECTED
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                Log.w(TAG, "WebSocket failure: ${t.message}")
                _status.value = ConnectionStatus.ERROR
                _lastError.value = t.message ?: "Błąd połączenia z Home Assistant"
                if (shouldStayConnected) {
                    scheduleReconnect()
                }
            }
        })
    }

    private fun scheduleReconnect() {
        reconnectJob?.cancel()
        reconnectJob = scope.launch {
            val delaySec = minOf(30L, (2L shl minOf(reconnectAttempts, 4)))
            reconnectAttempts++
            delay(delaySec * 1000L)
            if (shouldStayConnected) {
                openWebSocket()
            }
        }
    }

    private fun attemptTokenRefresh() {
        if (currentRefreshToken.isBlank()) {
            shouldStayConnected = false
            _status.value = ConnectionStatus.ERROR
            _lastError.value = "Token wygasł (auth_invalid) — zaloguj się ponownie."
            return
        }
        if (!refreshInProgress.compareAndSet(false, true)) return

        scope.launch {
            try {
                val res = refreshAccessToken(currentUrl, currentRefreshToken)
                res.onSuccess { tokens ->
                    currentToken = tokens.accessToken
                    if (tokens.refreshToken.isNotBlank()) {
                        currentRefreshToken = tokens.refreshToken
                    }
                    _refreshedTokens.tryEmit(tokens)
                    _lastError.value = null
                    Log.i(TAG, "Token Home Assistant został automatycznie odświeżony.")
                    if (shouldStayConnected) {
                        openWebSocket()
                    }
                }.onFailure { err ->
                    shouldStayConnected = false
                    _status.value = ConnectionStatus.ERROR
                    _lastError.value = "Nie udało się odświeżyć sesji HA: ${err.message}"
                }
            } finally {
                refreshInProgress.set(false)
            }
        }
    }

    private fun handleMessage(ws: WebSocket, text: String) {
        val json = runCatching { JSONObject(text) }.getOrNull() ?: return
        when (json.optString("type")) {
            "auth_required" -> {
                val auth = JSONObject().apply {
                    put("type", "auth")
                    put("access_token", currentToken)
                }
                ws.send(auth.toString())
            }

            "auth_ok" -> {
                reconnectAttempts = 0
                _status.value = ConnectionStatus.CONNECTED
                _lastError.value = null

                // Pobierz rejestry pokoi (Areas) z Home Assistant
                areaRegistryRequestId = messageId.getAndIncrement()
                ws.send(JSONObject().put("id", areaRegistryRequestId).put("type", "config/area_registry/list").toString())

                deviceRegistryRequestId = messageId.getAndIncrement()
                ws.send(JSONObject().put("id", deviceRegistryRequestId).put("type", "config/device_registry/list").toString())

                entityRegistryRequestId = messageId.getAndIncrement()
                ws.send(JSONObject().put("id", entityRegistryRequestId).put("type", "config/entity_registry/list").toString())

                // Pobierz aktualny stan wszystkich encji
                getStatesRequestId = messageId.getAndIncrement()
                ws.send(JSONObject().put("id", getStatesRequestId).put("type", "get_states").toString())

                // Subskrybuj zmiany stanów w czasie rzeczywistym
                ws.send(
                    JSONObject().apply {
                        put("id", messageId.getAndIncrement())
                        put("type", "subscribe_events")
                        put("event_type", "state_changed")
                    }.toString()
                )
            }

            "auth_invalid" -> {
                ws.close(1000, "auth_invalid")
                attemptTokenRefresh()
            }

            "result" -> {
                val id = json.optInt("id", -1)
                if (!json.optBoolean("success", false)) return
                when (id) {
                    areaRegistryRequestId -> {
                        val arr = json.optJSONArray("result") ?: return
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val aid = o.optString("area_id")
                            val name = o.optString("name")
                            if (aid.isNotBlank() && name.isNotBlank()) areaNames[aid] = name
                        }
                        applyAreasToLoadedEntities()
                    }

                    deviceRegistryRequestId -> {
                        val arr = json.optJSONArray("result") ?: return
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val did = o.optString("id")
                            val aid = o.optString("area_id")
                            if (did.isNotBlank() && aid.isNotBlank() && aid != "null") deviceAreas[did] = aid
                        }
                    }

                    entityRegistryRequestId -> {
                        val arr = json.optJSONArray("result") ?: return
                        for (i in 0 until arr.length()) {
                            val o = arr.optJSONObject(i) ?: continue
                            val eid = o.optString("entity_id")
                            val directArea = o.optString("area_id").takeIf { it.isNotBlank() && it != "null" }
                            val devArea = o.optString("device_id").takeIf { it.isNotBlank() && it != "null" }
                                ?.let { deviceAreas[it] }
                            val resolved = directArea ?: devArea
                            if (eid.isNotBlank() && !resolved.isNullOrBlank()) {
                                entityAreas[eid] = resolved
                            }
                        }
                        applyAreasToLoadedEntities()
                    }

                    getStatesRequestId -> {
                        val result = json.optJSONArray("result") ?: return
                        val map = LinkedHashMap<String, HaEntity>(result.length())
                        for (i in 0 until result.length()) {
                            val obj = result.optJSONObject(i) ?: continue
                            val entity = parseEntity(obj) ?: continue
                            map[entity.entityId] = entity
                        }
                        synchronized(entityLock) {
                            _entities.value = map
                        }
                    }

                    getForecastRequestId -> {
                        val resultObj = json.optJSONObject("result") ?: return
                        val responseObj = resultObj.optJSONObject("response") ?: resultObj
                        val weatherObj = responseObj.optJSONObject(forecastEntityId)
                            ?: run {
                                val keys = responseObj.keys()
                                if (keys.hasNext()) responseObj.optJSONObject(keys.next()) else null
                            }
                        val forecastArr = weatherObj?.optJSONArray("forecast")
                        if (forecastArr != null && forecastArr.length() > 0) {
                            _forecasts.value = parseForecastArray(forecastArr)
                        }
                    }
                }
            }

            "event" -> {
                val event = json.optJSONObject("event") ?: return
                if (event.optString("event_type") == "state_changed") {
                    val data = event.optJSONObject("data") ?: return
                    val entityId = data.optString("entity_id")
                    val oldStateObj = data.optJSONObject("old_state")
                    val newStateObj = data.optJSONObject("new_state") ?: return
                    val parsed = parseEntity(newStateObj) ?: return

                    // Buforujemy zmiany i publikujemy zbiorczo co 200ms (mniejsza liczba rekompozycji!)
                    pendingEntityUpdates[entityId] = parsed
                    scheduleBatchFlush()

                    _stateChanges.tryEmit(
                        StateChangeEvent(
                            entityId = entityId,
                            oldState = oldStateObj?.optString("state"),
                            newState = parsed.state
                        )
                    )
                }
            }
        }
    }

    private fun scheduleBatchFlush() {
        if (flushJob?.isActive == true) return
        flushJob = scope.launch(Dispatchers.Default) {
            delay(200L)
            if (pendingEntityUpdates.isEmpty()) return@launch
            val batch = HashMap<String, HaEntity>()
            val it = pendingEntityUpdates.entries.iterator()
            while (it.hasNext()) {
                val entry = it.next()
                batch[entry.key] = entry.value
                it.remove()
            }
            if (batch.isNotEmpty()) {
                synchronized(entityLock) {
                    val next = _entities.value.toMutableMap()
                    next.putAll(batch)
                    _entities.value = next
                }
            }
        }
    }

    private fun applyAreasToLoadedEntities() {
        if (areaNames.isEmpty() || entityAreas.isEmpty()) return
        synchronized(entityLock) {
            val current = _entities.value
            if (current.isEmpty()) return
            var changed = false
            val updated = current.toMutableMap()
            entityAreas.forEach { (eid, aid) ->
                val areaLabel = areaNames[aid] ?: return@forEach
                val e = updated[eid] ?: return@forEach
                if (e.area != areaLabel) {
                    updated[eid] = e.copy(area = areaLabel)
                    changed = true
                }
            }
            if (changed) _entities.value = updated
        }
    }

    private fun parseEntity(obj: JSONObject): HaEntity? {
        val entityId = obj.optString("entity_id").takeIf { it.isNotBlank() } ?: return null
        val state = obj.optString("state", "unknown")
        val attrs = obj.optJSONObject("attributes") ?: JSONObject()

        val friendlyName = attrs.optString("friendly_name").ifBlank {
            entityId.substringAfter(".").replace('_', ' ').replaceFirstChar { it.uppercase() }
        }
        val brightness = if (attrs.has("brightness") && !attrs.isNull("brightness")) {
            attrs.optInt("brightness")
        } else null
        val colorTempK = if (attrs.has("color_temp_kelvin") && !attrs.isNull("color_temp_kelvin")) {
            attrs.optInt("color_temp_kelvin")
        } else null
        val minKelvin = attrs.optInt("min_color_temp_kelvin", 2700).coerceAtLeast(1500)
        val maxKelvin = attrs.optInt("max_color_temp_kelvin", 6500).coerceAtLeast(minKelvin + 500)

        val currentPosition = if (attrs.has("current_position") && !attrs.isNull("current_position")) {
            attrs.optInt("current_position")
        } else null

        val currentTemp = when {
            attrs.has("current_temperature") && !attrs.isNull("current_temperature") ->
                attrs.optDouble("current_temperature")
            attrs.has("temperature") && !attrs.isNull("temperature") && entityId.startsWith("weather.") ->
                attrs.optDouble("temperature")
            else -> null
        }

        val targetTemp = if (attrs.has("temperature") && !attrs.isNull("temperature") && entityId.startsWith("climate.")) {
            attrs.optDouble("temperature")
        } else null

        val volumeLevel = if (attrs.has("volume_level") && !attrs.isNull("volume_level")) {
            attrs.optDouble("volume_level").toFloat().coerceIn(0f, 1f)
        } else null

        val attrMap = LinkedHashMap<String, String>()
        val keys = attrs.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = attrs.opt(k)
            if (v != null && v != JSONObject.NULL) {
                attrMap[k] = v.toString()
            }
        }

        val registryArea = entityAreas[entityId]?.let { areaNames[it] }.orEmpty()
        val area = registryArea.ifBlank { attrs.optString("area_name", "") }

        return HaEntity(
            entityId = entityId,
            state = state,
            friendlyName = friendlyName,
            domain = HaDomain.fromEntityId(entityId),
            brightness = brightness,
            colorTempKelvin = colorTempK,
            minColorTempKelvin = minKelvin,
            maxColorTempKelvin = maxKelvin,
            currentPosition = currentPosition,
            currentTemperature = currentTemp,
            targetTemperature = targetTemp,
            volumeLevel = volumeLevel,
            mediaTitle = attrs.optString("media_title", ""),
            mediaArtist = attrs.optString("media_artist", ""),
            unitOfMeasurement = attrs.optString("unit_of_measurement", ""),
            area = area,
            icon = attrs.optString("icon", "").ifBlank { null },
            lastChanged = obj.optString("last_changed", ""),
            attributes = attrMap
        )
    }

    fun callService(domain: String, service: String, data: Map<String, Any?> = emptyMap()) {
        val ws = webSocket
        val serviceData = JSONObject().apply {
            data.forEach { (k, v) ->
                if (v != null) put(k, v)
            }
        }

        if (ws != null && _status.value == ConnectionStatus.CONNECTED) {
            val payload = JSONObject().apply {
                put("id", messageId.getAndIncrement())
                put("type", "call_service")
                put("domain", domain)
                put("service", service)
                put("service_data", serviceData)
            }
            ws.send(payload.toString())
        } else if (currentUrl.isNotBlank() && currentToken.isNotBlank()) {
            scope.launch {
                callServiceRest(domain, service, serviceData)
            }
        }
    }

    private fun callServiceRest(domain: String, service: String, body: JSONObject) {
        if (!SAFE_ID_REGEX.matches(domain) || !SAFE_ID_REGEX.matches(service)) return
        runCatching {
            val url = "${currentUrl.trimEnd('/')}/api/services/$domain/$service"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $currentToken")
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .build()
            restClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) attemptTokenRefresh()
            }
        }.onFailure {
            Log.w(TAG, "REST callService failed: ${it.message}")
        }
    }

    suspend fun testConnection(baseUrl: String, token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = validateBaseUrl(baseUrl)
            val req = Request.Builder()
                .url("$clean/api/")
                .addHeader("Authorization", "Bearer ${token.trim()}")
                .get()
                .build()
            restClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}: ${resp.message}")
                }
                val text = resp.body?.string().orEmpty()
                val msg = runCatching { JSONObject(text).optString("message") }.getOrDefault("")
                msg.ifBlank { "Połączenie udane (HTTP ${resp.code})" }
            }
        }
    }

    suspend fun loginWithCredentials(
        baseUrl: String,
        username: String,
        password: String
    ): Result<HaAuthTokens> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = validateBaseUrl(baseUrl)
            if (username.isBlank() || password.isEmpty()) {
                error("Uzupełnij adres URL, login oraz hasło.")
            }
            val clientId = "$clean/"

            val startBody = JSONObject().apply {
                put("client_id", clientId)
                put("handler", JSONArray().put("homeassistant").put(JSONObject.NULL))
                put("redirect_uri", clientId)
            }
            val startReq = Request.Builder()
                .url("$clean/auth/login_flow")
                .post(startBody.toString().toRequestBody(JSON_MEDIA))
                .build()
            val flowId = restClient.newCall(startReq).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Nie udało się rozpocząć logowania (HTTP ${resp.code})")
                val id = JSONObject(text).optString("flow_id")
                if (!SAFE_FLOW_ID_REGEX.matches(id)) error("Nieprawidłowy flow_id z Home Assistant")
                id
            }

            val credsBody = JSONObject().apply {
                put("client_id", clientId)
                put("username", username.trim())
                put("password", password)
            }
            val stepReq = Request.Builder()
                .url("$clean/auth/login_flow/$flowId")
                .post(credsBody.toString().toRequestBody(JSON_MEDIA))
                .build()
            val authCode = restClient.newCall(stepReq).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Błąd autoryzacji (HTTP ${resp.code})")
                val obj = JSONObject(text)
                when (obj.optString("type")) {
                    "create_entry" -> obj.optString("result").ifBlank { error("Brak kodu autoryzacji.") }
                    "form" -> {
                        val stepId = obj.optString("step_id")
                        if (stepId.contains("mfa", ignoreCase = true)) {
                            error("Konto ma włączone 2FA/MFA — użyj logowania tokenem dostępu.")
                        } else {
                            error("Nieprawidłowy login lub hasło w Home Assistant.")
                        }
                    }
                    else -> error("Nieoczekiwana odpowiedź HA: ${obj.optString("type")}")
                }
            }

            val tokenForm = FormBody.Builder()
                .add("grant_type", "authorization_code")
                .add("code", authCode)
                .add("client_id", clientId)
                .build()
            val tokenReq = Request.Builder()
                .url("$clean/auth/token")
                .post(tokenForm)
                .build()
            restClient.newCall(tokenReq).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Błąd pobierania tokena (HTTP ${resp.code})")
                val obj = JSONObject(text)
                val access = obj.optString("access_token").ifBlank {
                    error("Home Assistant nie zwrócił access_token.")
                }
                HaAuthTokens(
                    accessToken = access,
                    refreshToken = obj.optString("refresh_token", "")
                )
            }
        }
    }

    suspend fun refreshAccessToken(
        baseUrl: String,
        refreshToken: String
    ): Result<HaAuthTokens> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = validateBaseUrl(baseUrl)
            val form = FormBody.Builder()
                .add("grant_type", "refresh_token")
                .add("refresh_token", refreshToken)
                .add("client_id", "$clean/")
                .build()
            val req = Request.Builder()
                .url("$clean/auth/token")
                .post(form)
                .build()
            restClient.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val obj = JSONObject(text)
                val access = obj.optString("access_token").ifBlank { error("Brak access_token") }
                HaAuthTokens(
                    accessToken = access,
                    refreshToken = obj.optString("refresh_token", refreshToken)
                )
            }
        }
    }

    suspend fun fetchEntityHistory24h(entityId: String): Result<List<HistoryPoint>> = withContext(Dispatchers.IO) {
        runCatching {
            if (currentUrl.isBlank() || currentToken.isBlank()) error("Brak połączenia z HA")
            val startIso = Instant.now().minusSeconds(24 * 3600).toString()
            val url = "${currentUrl.trimEnd('/')}/api/history/period/$startIso?filter_entity_id=$entityId&minimal_response=true&no_attributes=true"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $currentToken")
                .get()
                .build()
            restClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val root = JSONArray(resp.body?.string().orEmpty())
                val series = root.optJSONArray(0) ?: return@use emptyList()
                val fmt = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
                val step = maxOf(1, series.length() / 24)
                buildList {
                    var i = 0
                    while (i < series.length()) {
                        val pt = series.optJSONObject(i)
                        val v = pt?.optString("state")?.toDoubleOrNull()
                        val ts = pt?.optString("last_changed").orEmpty()
                        if (v != null) {
                            val label = runCatching { fmt.format(OffsetDateTime.parse(ts).toInstant()) }
                                .getOrDefault(ts.take(5))
                            add(HistoryPoint(label, v))
                        }
                        i += step
                    }
                }
            }
        }
    }

    suspend fun fetchCameraSnapshot(entityId: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            if (currentUrl.isBlank() || currentToken.isBlank()) error("Brak połączenia z HA")
            val url = "${currentUrl.trimEnd('/')}/api/camera_proxy/$entityId?time=${System.currentTimeMillis()}"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $currentToken")
                .get()
                .build()
            restClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                resp.body?.bytes() ?: error("Pusty obraz")
            }
        }
    }

    suspend fun publishSensorState(
        entityId: String,
        state: String,
        unitOfMeasurement: String,
        friendlyName: String
    ) = withContext(Dispatchers.IO) {
        if (currentUrl.isBlank() || currentToken.isBlank()) return@withContext
        runCatching {
            val payload = JSONObject().apply {
                put("state", state)
                put(
                    "attributes",
                    JSONObject().apply {
                        put("unit_of_measurement", unitOfMeasurement)
                        put("friendly_name", friendlyName)
                        put("state_class", "measurement")
                    }
                )
            }
            val req = Request.Builder()
                .url("${currentUrl.trimEnd('/')}/api/states/$entityId")
                .addHeader("Authorization", "Bearer $currentToken")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()
            restClient.newCall(req).execute().close()
        }
    }

    fun requestDailyForecast(entityId: String) {
        if (entityId.isBlank()) return
        forecastEntityId = entityId

        val ws = webSocket
        if (ws != null && _status.value == ConnectionStatus.CONNECTED) {
            getForecastRequestId = messageId.getAndIncrement()
            val payload = JSONObject().apply {
                put("id", getForecastRequestId)
                put("type", "call_service")
                put("domain", "weather")
                put("service", "get_forecasts")
                put("service_data", JSONObject().put("type", "daily"))
                put("target", JSONObject().put("entity_id", entityId))
                put("return_response", true)
            }
            ws.send(payload.toString())
        }

        val rawForecast = _entities.value[entityId]?.attributes?.get("forecast")
        if (!rawForecast.isNullOrBlank() && _forecasts.value.isEmpty()) {
            runCatching {
                _forecasts.value = parseForecastArray(JSONArray(rawForecast))
            }
        }
    }

    private fun parseForecastArray(arr: JSONArray): List<DailyForecast> {
        val pl = Locale("pl", "PL")
        val dayFmt = DateTimeFormatter.ofPattern("EEE, d MMM", pl)
        return buildList {
            for (i in 0 until minOf(7, arr.length())) {
                val o = arr.optJSONObject(i) ?: continue
                val dtRaw = o.optString("datetime", "")
                val dateLabel = runCatching {
                    when {
                        dtRaw.length >= 10 && !dtRaw.contains("T") ->
                            LocalDate.parse(dtRaw.take(10)).format(dayFmt)
                        dtRaw.contains("T") ->
                            OffsetDateTime.parse(dtRaw).toLocalDate().format(dayFmt)
                        else -> "Dzień ${i + 1}"
                    }
                }.getOrElse {
                    dtRaw.take(10).ifBlank { "Dzień ${i + 1}" }
                }.replaceFirstChar { it.uppercase(pl) }

                val high = if (o.has("temperature") && !o.isNull("temperature")) o.optDouble("temperature") else 0.0
                val low = if (o.has("templow") && !o.isNull("templow")) o.optDouble("templow") else high - 5.0
                add(
                    DailyForecast(
                        dateLabel = dateLabel,
                        condition = o.optString("condition", "partlycloudy"),
                        tempHigh = high,
                        tempLow = low,
                        precipitationProb = if (o.has("precipitation_probability") && !o.isNull("precipitation_probability")) o.optInt("precipitation_probability") else null,
                        precipitationMm = if (o.has("precipitation") && !o.isNull("precipitation")) o.optDouble("precipitation") else null,
                        windSpeed = if (o.has("wind_speed") && !o.isNull("wind_speed")) o.optDouble("wind_speed") else null,
                        windBearing = if (o.has("wind_bearing") && !o.isNull("wind_bearing")) bearingToCompass(o.optDouble("wind_bearing", Double.NaN)) else null,
                        humidity = if (o.has("humidity") && !o.isNull("humidity")) o.optInt("humidity") else null,
                        pressure = if (o.has("pressure") && !o.isNull("pressure")) o.optInt("pressure") else null,
                        cloudCoverage = if (o.has("cloud_coverage") && !o.isNull("cloud_coverage")) o.optInt("cloud_coverage") else null,
                        uvIndex = if (o.has("uv_index") && !o.isNull("uv_index")) o.optDouble("uv_index") else null,
                        feelsLikeHigh = if (o.has("apparent_temperature") && !o.isNull("apparent_temperature")) o.optDouble("apparent_temperature") else null
                    )
                )
            }
        }
    }

    private fun bearingToCompass(deg: Double): String? {
        if (deg.isNaN()) return null
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        val idx = (((deg % 360.0) + 360.0) % 360.0 / 45.0).let { kotlin.math.round(it).toInt() % 8 }
        return dirs[idx]
    }

    suspend fun pushAutomationToHa(
        automation: PanelAutomation,
        allClimateIds: List<String>,
        alarmEntityId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (currentUrl.isBlank() || currentToken.isBlank()) {
                error("Brak konfiguracji połączenia z Home Assistant.")
            }
            if (!SAFE_FLOW_ID_REGEX.matches(automation.id)) {
                error("Nieprawidłowe ID automatyzacji.")
            }
            val alarmTarget = alarmEntityId.ifBlank { "alarm_control_panel.dom" }

            val triggers = JSONArray()
            when (automation.triggerType) {
                TriggerType.TIME -> triggers.put(
                    JSONObject().put("platform", "time").put("at", "${automation.triggerTime}:00")
                )
                TriggerType.ENTITY_STATE -> triggers.put(
                    JSONObject()
                        .put("platform", "state")
                        .put("entity_id", automation.triggerEntityId)
                        .put("to", automation.triggerState)
                )
                TriggerType.ALARM_ARMED -> triggers.put(
                    JSONObject().put("platform", "state").put("entity_id", alarmTarget).put("to", "armed_away")
                )
                TriggerType.ALARM_DISARMED -> triggers.put(
                    JSONObject().put("platform", "state").put("entity_id", alarmTarget).put("to", "disarmed")
                )
                TriggerType.MODE_NIGHT -> triggers.put(
                    JSONObject().put("platform", "state").put("entity_id", alarmTarget).put("to", "armed_night")
                )
                else -> triggers.put(
                    JSONObject().put("platform", "event").put("event_type", "homepanel_${automation.id}")
                )
            }

            val actions = JSONArray()
            automation.actions.forEach { action ->
                when (action.type) {
                    ActionType.ALL_LIGHTS_OFF -> actions.put(
                        JSONObject().put("service", "light.turn_off").put("target", JSONObject().put("entity_id", "all"))
                    )
                    ActionType.LIGHT_ON -> actions.put(
                        JSONObject().apply {
                            put("service", "light.turn_on")
                            put("target", JSONObject().put("entity_id", action.targetEntityId))
                            action.value.toIntOrNull()?.let { pct ->
                                put("data", JSONObject().put("brightness_pct", pct))
                            }
                        }
                    )
                    ActionType.LIGHT_OFF -> actions.put(
                        JSONObject().put("service", "light.turn_off").put("target", JSONObject().put("entity_id", action.targetEntityId))
                    )
                    ActionType.SET_TEMPERATURE -> {
                        val targets = if (action.targetEntityId.isNotBlank()) listOf(action.targetEntityId) else allClimateIds
                        val temp = action.value.toDoubleOrNull() ?: 18.0
                        targets.forEach { cid ->
                            actions.put(
                                JSONObject()
                                    .put("service", "climate.set_temperature")
                                    .put("target", JSONObject().put("entity_id", cid))
                                    .put("data", JSONObject().put("temperature", temp))
                            )
                        }
                    }
                    ActionType.CLOSE_COVERS -> actions.put(
                        JSONObject().put("service", "cover.close_cover").put("target", JSONObject().put("entity_id", action.targetEntityId.ifBlank { "all" }))
                    )
                    ActionType.OPEN_COVERS -> actions.put(
                        JSONObject().put("service", "cover.open_cover").put("target", JSONObject().put("entity_id", action.targetEntityId.ifBlank { "all" }))
                    )
                    ActionType.RUN_SCENE -> actions.put(
                        JSONObject().put("service", "scene.turn_on").put("target", JSONObject().put("entity_id", action.targetEntityId))
                    )
                    ActionType.SWITCH_ON -> actions.put(
                        JSONObject().put("service", "switch.turn_on").put("target", JSONObject().put("entity_id", action.targetEntityId))
                    )
                    ActionType.SWITCH_OFF -> actions.put(
                        JSONObject().put("service", "switch.turn_off").put("target", JSONObject().put("entity_id", action.targetEntityId))
                    )
                    ActionType.ARM_ALARM -> actions.put(
                        JSONObject().put("service", "alarm_control_panel.alarm_arm_away").put("target", JSONObject().put("entity_id", action.targetEntityId.ifBlank { alarmTarget }))
                    )
                }
            }

            val payload = JSONObject().apply {
                put("alias", automation.name)
                put("description", "Utworzone z panelu tabletu HomePanel")
                put("mode", "single")
                put("trigger", triggers)
                put("action", actions)
            }

            val url = "${currentUrl.trimEnd('/')}/api/config/automation/config/${automation.id}"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $currentToken")
                .post(payload.toString().toRequestBody(JSON_MEDIA))
                .build()

            restClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}: ${resp.body?.string().orEmpty()}")
            }
            callService("automation", "reload")
        }
    }

    private fun validateBaseUrl(raw: String): String {
        val clean = raw.trim().trimEnd('/')
        if (!clean.startsWith("http://", ignoreCase = true) && !clean.startsWith("https://", ignoreCase = true)) {
            error("Adres URL musi zaczynać się od http:// lub https://")
        }
        return clean
    }

    companion object {
        private const val TAG = "HomeAssistantClient"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
        private val SAFE_ID_REGEX = Regex("^[a-z0-9_]+$")
        private val SAFE_FLOW_ID_REGEX = Regex("^[A-Za-z0-9_-]+$")

        fun isPrivateLanUrl(url: String): Boolean {
            val host = url.substringAfter("://").substringBefore("/").substringBefore(":").lowercase()
            return host == "localhost" ||
                host == "127.0.0.1" ||
                host.endsWith(".local") ||
                host.startsWith("192.168.") ||
                host.startsWith("10.") ||
                Regex("^172\\.(1[6-9]|2[0-9]|3[01])\\.").containsMatchIn(host)
        }
    }
}
