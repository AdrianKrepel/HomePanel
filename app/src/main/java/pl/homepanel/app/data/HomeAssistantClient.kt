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
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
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
    private var currentUrl: String = ""
    private var currentToken: String = ""
    private var shouldStayConnected: Boolean = false
    private val messageId = AtomicInteger(1)
    private var getStatesRequestId: Int = -1
    private var getForecastRequestId: Int = -1
    private var forecastEntityId: String = ""
    private var reconnectAttempts = 0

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

    fun connect(baseUrl: String, token: String) {
        val cleanUrl = baseUrl.trim().trimEnd('/')
        val cleanToken = token.trim()
        if (cleanUrl.isEmpty() || cleanToken.isEmpty()) {
            _status.value = ConnectionStatus.ERROR
            _lastError.value = "Podaj adres URL Home Assistant oraz Long-Lived Access Token."
            return
        }

        currentUrl = cleanUrl
        currentToken = cleanToken
        shouldStayConnected = true
        reconnectAttempts = 0
        reconnectJob?.cancel()
        openWebSocket()
    }

    fun disconnect() {
        shouldStayConnected = false
        reconnectJob?.cancel()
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
        _lastError.value = null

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

                // Pobierz aktualny stan wszystkich encji
                getStatesRequestId = messageId.getAndIncrement()
                ws.send(
                    JSONObject().apply {
                        put("id", getStatesRequestId)
                        put("type", "get_states")
                    }.toString()
                )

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
                shouldStayConnected = false
                _status.value = ConnectionStatus.ERROR
                _lastError.value = "Nieprawidłowy token Home Assistant (auth_invalid)."
                ws.close(1000, "auth_invalid")
            }

            "result" -> {
                val id = json.optInt("id", -1)
                if (id == getStatesRequestId && json.optBoolean("success", false)) {
                    val result = json.optJSONArray("result") ?: return
                    val map = LinkedHashMap<String, HaEntity>(result.length())
                    for (i in 0 until result.length()) {
                        val obj = result.optJSONObject(i) ?: continue
                        val entity = parseEntity(obj) ?: continue
                        map[entity.entityId] = entity
                    }
                    _entities.value = map
                } else if (id == getForecastRequestId && json.optBoolean("success", false)) {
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

            "event" -> {
                val event = json.optJSONObject("event") ?: return
                if (event.optString("event_type") == "state_changed") {
                    val data = event.optJSONObject("data") ?: return
                    val entityId = data.optString("entity_id")
                    val oldStateObj = data.optJSONObject("old_state")
                    val newStateObj = data.optJSONObject("new_state") ?: return
                    val parsed = parseEntity(newStateObj) ?: return

                    val updated = _entities.value.toMutableMap()
                    updated[entityId] = parsed
                    _entities.value = updated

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

        val attrMap = LinkedHashMap<String, String>()
        val keys = attrs.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = attrs.opt(k)
            if (v != null && v != JSONObject.NULL) {
                attrMap[k] = v.toString()
            }
        }

        return HaEntity(
            entityId = entityId,
            state = state,
            friendlyName = friendlyName,
            domain = HaDomain.fromEntityId(entityId),
            brightness = brightness,
            currentPosition = currentPosition,
            currentTemperature = currentTemp,
            targetTemperature = targetTemp,
            unitOfMeasurement = attrs.optString("unit_of_measurement", ""),
            area = attrs.optString("area_name", ""),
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
        runCatching {
            val url = "${currentUrl.trimEnd('/')}/api/services/$domain/$service"
            val req = Request.Builder()
                .url(url)
                .addHeader("Authorization", "Bearer $currentToken")
                .post(body.toString().toRequestBody(JSON_MEDIA))
                .build()
            restClient.newCall(req).execute().close()
        }.onFailure {
            Log.w(TAG, "REST callService failed: ${it.message}")
        }
    }

    suspend fun testConnection(baseUrl: String, token: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = baseUrl.trim().trimEnd('/')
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

    /**
     * Logowanie loginem i hasłem przez Home Assistant Login Flow API (/auth/login_flow + /auth/token).
     * Zwraca access_token i refresh_token gotowe do użycia z WebSocket/REST API.
     */
    suspend fun loginWithCredentials(
        baseUrl: String,
        username: String,
        password: String
    ): Result<HaAuthTokens> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = baseUrl.trim().trimEnd('/')
            if (clean.isEmpty() || username.isBlank() || password.isEmpty()) {
                error("Uzupełnij adres URL, login oraz hasło.")
            }
            val clientId = "$clean/"

            // Krok 1: rozpocznij login flow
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
                val obj = JSONObject(text)
                obj.optString("flow_id").ifBlank { error("Brak flow_id z Home Assistant") }
            }

            // Krok 2: wyślij login i hasło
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
                    "create_entry" -> obj.optString("result").ifBlank {
                        error("Brak kodu autoryzacji.")
                    }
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

            // Krok 3: wymień kod na access_token + refresh_token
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

    /**
     * Pobiera prognozę dzienną pogody z HA (nowe API weather.get_forecasts z return_response=true),
     * a w razie starszej wersji HA czyta atrybut `forecast` encji pogody.
     */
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

        // Fallback dla starszych wersji HA (atrybut forecast)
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

                val high = if (o.has("temperature") && !o.isNull("temperature")) {
                    o.optDouble("temperature")
                } else 0.0
                val low = if (o.has("templow") && !o.isNull("templow")) {
                    o.optDouble("templow")
                } else high - 5.0
                val precip = if (o.has("precipitation_probability") && !o.isNull("precipitation_probability")) {
                    o.optInt("precipitation_probability")
                } else null
                val precipMm = if (o.has("precipitation") && !o.isNull("precipitation")) {
                    o.optDouble("precipitation")
                } else null
                val wind = if (o.has("wind_speed") && !o.isNull("wind_speed")) {
                    o.optDouble("wind_speed")
                } else null
                val windBearing = if (o.has("wind_bearing") && !o.isNull("wind_bearing")) {
                    bearingToCompass(o.optDouble("wind_bearing", Double.NaN))
                } else null
                val humidity = if (o.has("humidity") && !o.isNull("humidity")) {
                    o.optInt("humidity")
                } else null
                val pressure = if (o.has("pressure") && !o.isNull("pressure")) {
                    o.optInt("pressure")
                } else null
                val clouds = if (o.has("cloud_coverage") && !o.isNull("cloud_coverage")) {
                    o.optInt("cloud_coverage")
                } else null
                val uv = if (o.has("uv_index") && !o.isNull("uv_index")) {
                    o.optDouble("uv_index")
                } else null
                val apparent = if (o.has("apparent_temperature") && !o.isNull("apparent_temperature")) {
                    o.optDouble("apparent_temperature")
                } else null

                add(
                    DailyForecast(
                        dateLabel = dateLabel,
                        condition = o.optString("condition", "partlycloudy"),
                        tempHigh = high,
                        tempLow = low,
                        precipitationProb = precip,
                        precipitationMm = precipMm,
                        windSpeed = wind,
                        windBearing = windBearing,
                        humidity = humidity,
                        pressure = pressure,
                        cloudCoverage = clouds,
                        uvIndex = uv,
                        feelsLikeHigh = apparent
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

    /**
     * Wysyła definicję automatyzacji utworzonej na tablecie bezpośrednio do Home Assistant
     * przez REST API: POST /api/config/automation/config/{id}
     */
    suspend fun pushAutomationToHa(
        automation: PanelAutomation,
        allClimateIds: List<String>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (currentUrl.isBlank() || currentToken.isBlank()) {
                error("Brak konfiguracji połączenia z Home Assistant.")
            }

            val triggers = JSONArray()
            when (automation.triggerType) {
                TriggerType.TIME -> triggers.put(
                    JSONObject().apply {
                        put("platform", "time")
                        put("at", "${automation.triggerTime}:00")
                    }
                )
                TriggerType.ENTITY_STATE -> triggers.put(
                    JSONObject().apply {
                        put("platform", "state")
                        put("entity_id", automation.triggerEntityId)
                        put("to", automation.triggerState)
                    }
                )
                TriggerType.ALARM_ARMED -> triggers.put(
                    JSONObject().apply {
                        put("platform", "state")
                        put("entity_id", "alarm_control_panel.dom")
                        put("to", "armed_away")
                    }
                )
                TriggerType.ALARM_DISARMED -> triggers.put(
                    JSONObject().apply {
                        put("platform", "state")
                        put("entity_id", "alarm_control_panel.dom")
                        put("to", "disarmed")
                    }
                )
                TriggerType.MODE_NIGHT -> triggers.put(
                    JSONObject().apply {
                        put("platform", "state")
                        put("entity_id", "alarm_control_panel.dom")
                        put("to", "armed_night")
                    }
                )
                else -> triggers.put(
                    JSONObject().apply {
                        put("platform", "event")
                        put("event_type", "homepanel_${automation.id}")
                    }
                )
            }

            val actions = JSONArray()
            automation.actions.forEach { action ->
                when (action.type) {
                    ActionType.ALL_LIGHTS_OFF -> actions.put(
                        JSONObject().apply {
                            put("service", "light.turn_off")
                            put("target", JSONObject().put("entity_id", "all"))
                        }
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
                        JSONObject().apply {
                            put("service", "light.turn_off")
                            put("target", JSONObject().put("entity_id", action.targetEntityId))
                        }
                    )
                    ActionType.SET_TEMPERATURE -> {
                        val targets = if (action.targetEntityId.isNotBlank()) {
                            listOf(action.targetEntityId)
                        } else allClimateIds
                        val temp = action.value.toDoubleOrNull() ?: 18.0
                        targets.forEach { cid ->
                            actions.put(
                                JSONObject().apply {
                                    put("service", "climate.set_temperature")
                                    put("target", JSONObject().put("entity_id", cid))
                                    put("data", JSONObject().put("temperature", temp))
                                }
                            )
                        }
                    }
                    ActionType.CLOSE_COVERS -> actions.put(
                        JSONObject().apply {
                            put("service", "cover.close_cover")
                            put(
                                "target",
                                JSONObject().put(
                                    "entity_id",
                                    action.targetEntityId.ifBlank { "all" }
                                )
                            )
                        }
                    )
                    ActionType.OPEN_COVERS -> actions.put(
                        JSONObject().apply {
                            put("service", "cover.open_cover")
                            put(
                                "target",
                                JSONObject().put(
                                    "entity_id",
                                    action.targetEntityId.ifBlank { "all" }
                                )
                            )
                        }
                    )
                    ActionType.RUN_SCENE -> actions.put(
                        JSONObject().apply {
                            put("service", "scene.turn_on")
                            put("target", JSONObject().put("entity_id", action.targetEntityId))
                        }
                    )
                    ActionType.SWITCH_ON -> actions.put(
                        JSONObject().apply {
                            put("service", "switch.turn_on")
                            put("target", JSONObject().put("entity_id", action.targetEntityId))
                        }
                    )
                    ActionType.SWITCH_OFF -> actions.put(
                        JSONObject().apply {
                            put("service", "switch.turn_off")
                            put("target", JSONObject().put("entity_id", action.targetEntityId))
                        }
                    )
                    ActionType.ARM_ALARM -> actions.put(
                        JSONObject().apply {
                            put("service", "alarm_control_panel.alarm_arm_away")
                            put(
                                "target",
                                JSONObject().put(
                                    "entity_id",
                                    action.targetEntityId.ifBlank { "alarm_control_panel.dom" }
                                )
                            )
                        }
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
                if (!resp.isSuccessful) {
                    val body = resp.body?.string().orEmpty()
                    error("HTTP ${resp.code}: $body")
                }
            }

            // Przeładuj automatyzacje w HA
            callService("automation", "reload")
        }
    }

    companion object {
        private const val TAG = "HomeAssistantClient"
        private val JSON_MEDIA = "application/json; charset=utf-8".toMediaType()
    }
}
