package pl.homepanel.app

import android.app.Application
import android.media.AudioManager
import android.media.ToneGenerator
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import pl.homepanel.app.data.ActionType
import pl.homepanel.app.data.ActivityLogEntry
import pl.homepanel.app.data.AlarmState
import pl.homepanel.app.data.AppSettings
import pl.homepanel.app.data.AutomationAction
import pl.homepanel.app.data.ConnectionStatus
import pl.homepanel.app.data.CustomModeTile
import pl.homepanel.app.data.DailyForecast
import pl.homepanel.app.data.DashboardLayoutConfig
import pl.homepanel.app.data.DashboardWidgetConfig
import pl.homepanel.app.data.DemoDataProvider
import pl.homepanel.app.data.HaAuthMode
import pl.homepanel.app.data.HaDomain
import pl.homepanel.app.data.HaEntity
import pl.homepanel.app.data.HistoryPoint
import pl.homepanel.app.data.HomeAssistantClient
import pl.homepanel.app.data.HomeMode
import pl.homepanel.app.data.NavTab
import pl.homepanel.app.data.PanelAutomation
import pl.homepanel.app.data.SensorStatus
import pl.homepanel.app.data.SettingsStore
import pl.homepanel.app.data.TabletHealth
import pl.homepanel.app.data.TriggerType
import pl.homepanel.app.data.WeatherInfo
import pl.homepanel.app.sensors.BatteryMonitor
import pl.homepanel.app.updater.AutoUpdater
import pl.homepanel.app.updater.UpdateState
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class HistoryModalState(
    val title: String,
    val unit: String,
    val points: List<HistoryPoint>
)

class HomePanelViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SettingsStore(application)
    private val haClient = HomeAssistantClient()
    private val autoUpdater = AutoUpdater(application)
    private val batteryMonitor = BatteryMonitor(application)

    private val _settings = MutableStateFlow(store.loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _updateState = MutableStateFlow(
        autoUpdater.currentVersionInfo().let { (code, name) ->
            UpdateState(
                currentVersionCode = code,
                currentVersionName = name,
                isDeviceOwner = autoUpdater.isDeviceOwner(),
                canRequestPackageInstalls = autoUpdater.canInstallPackages()
            )
        }
    )
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _tabletHealth = MutableStateFlow(batteryMonitor.readHealth())
    val tabletHealth: StateFlow<TabletHealth> = _tabletHealth.asStateFlow()

    private val _selectedTab = MutableStateFlow(NavTab.HOME)
    val selectedTab: StateFlow<NavTab> = _selectedTab.asStateFlow()

    private val _selectedDeviceFilter = MutableStateFlow<HaDomain?>(null)
    val selectedDeviceFilter: StateFlow<HaDomain?> = _selectedDeviceFilter.asStateFlow()

    private val _entities = MutableStateFlow<Map<String, HaEntity>>(DemoDataProvider.initialEntities())
    val entities: StateFlow<Map<String, HaEntity>> = _entities.asStateFlow()

    private val _dailyForecast = MutableStateFlow<List<DailyForecast>>(DemoDataProvider.demoForecast())
    val dailyForecast: StateFlow<List<DailyForecast>> = _dailyForecast.asStateFlow()

    private val _isAdminUnlocked = MutableStateFlow(false)
    val isAdminUnlocked: StateFlow<Boolean> = _isAdminUnlocked.asStateFlow()

    private val _isLayoutEditMode = MutableStateFlow(false)
    val isLayoutEditMode: StateFlow<Boolean> = _isLayoutEditMode.asStateFlow()

    private val _connectionStatus = MutableStateFlow(ConnectionStatus.DEMO)
    val connectionStatus: StateFlow<ConnectionStatus> = _connectionStatus.asStateFlow()

    private val _connectionError = MutableStateFlow<String?>(null)
    val connectionError: StateFlow<String?> = _connectionError.asStateFlow()

    private val _homeMode = MutableStateFlow(store.loadHomeMode())
    val homeMode: StateFlow<HomeMode> = _homeMode.asStateFlow()

    private val _alarmState = MutableStateFlow(store.loadAlarmState())
    val alarmState: StateFlow<AlarmState> = _alarmState.asStateFlow()

    private val _armCountdown = MutableStateFlow(0)
    val armCountdown: StateFlow<Int> = _armCountdown.asStateFlow()

    private val _automations = MutableStateFlow(store.loadAutomations())
    val automations: StateFlow<List<PanelAutomation>> = _automations.asStateFlow()

    private val _sensorStatus = MutableStateFlow(SensorStatus())
    val sensorStatus: StateFlow<SensorStatus> = _sensorStatus.asStateFlow()

    private val _activeCameraEntityId = MutableStateFlow<String?>(null)
    val activeCameraEntityId: StateFlow<String?> = _activeCameraEntityId.asStateFlow()

    private val _historyModal = MutableStateFlow<HistoryModalState?>(null)
    val historyModal: StateFlow<HistoryModalState?> = _historyModal.asStateFlow()

    private val _activityLog = MutableStateFlow<List<ActivityLogEntry>>(
        listOf(
            ActivityLogEntry(
                title = "System gotowy",
                details = "Panel uruchomiony (EncryptedSharedPreferences aktywne)."
            )
        )
    )
    val activityLog: StateFlow<List<ActivityLogEntry>> = _activityLog.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _lastInteractionMs = MutableStateFlow(System.currentTimeMillis())
    val lastInteractionMs: StateFlow<Long> = _lastInteractionMs.asStateFlow()

    private val _isDimmed = MutableStateFlow(false)
    val isDimmed: StateFlow<Boolean> = _isDimmed.asStateFlow()

    // Ochrona brute-force lokalnych prób PIN
    private var localPinFailedCount = 0
    private var localPinLockedUntilMs = 0L

    private var armJob: Job? = null
    private var updateLoopJob: Job? = null
    private var lastMinuteKey: String = ""
    private var savedTemperaturesBeforeAlarm: Map<String, Double> = emptyMap()

    init {
        autoUpdater.cleanupOldApks()

        viewModelScope.launch {
            haClient.status.collect { status ->
                if (!_settings.value.demoMode) _connectionStatus.value = status
            }
        }
        viewModelScope.launch {
            haClient.lastError.collect { err -> _connectionError.value = err }
        }
        viewModelScope.launch {
            haClient.refreshedTokens.collect { tokens ->
                val updated = _settings.value.copy(
                    haToken = tokens.accessToken,
                    haRefreshToken = tokens.refreshToken.ifBlank { _settings.value.haRefreshToken }
                )
                _settings.value = updated
                store.saveSettings(updated)
            }
        }
        viewModelScope.launch {
            haClient.entities.collect { map ->
                if (!_settings.value.demoMode && map.isNotEmpty()) {
                    _entities.value = map
                    if (_dailyForecast.value.isEmpty() || _dailyForecast.value == DemoDataProvider.demoForecast()) {
                        refreshWeatherForecast()
                    }
                }
            }
        }
        viewModelScope.launch {
            haClient.forecasts.collect { list ->
                if (!_settings.value.demoMode && list.isNotEmpty()) _dailyForecast.value = list
            }
        }
        viewModelScope.launch {
            haClient.stateChanges.collect { evt ->
                if (!_settings.value.demoMode) {
                    checkEntityAutomations(evt.entityId, evt.newState)
                    // Auto-podgląd kamery po naciśnięciu dzwonka!
                    val doorId = _settings.value.doorbellEntityId
                    val camId = _settings.value.featuredCameraEntityId
                    if (doorId.isNotBlank() && camId.isNotBlank() &&
                        evt.entityId.equals(doorId, ignoreCase = true) &&
                        evt.newState.equals("on", ignoreCase = true)
                    ) {
                        registerUserActivity()
                        _activeCameraEntityId.value = camId
                        log("Dzwonek do drzwi", "Otwarto podgląd kamery: $camId", isAlert = true)
                    }
                }
            }
        }

        if (!_settings.value.demoMode && _settings.value.haToken.isNotBlank()) {
            haClient.connect(_settings.value.haUrl, _settings.value.haToken, _settings.value.haRefreshToken)
        } else {
            _connectionStatus.value = ConnectionStatus.DEMO
        }

        // Harmonogram automatyzacji czasowych (co 15s)
        viewModelScope.launch {
            val fmt = DateTimeFormatter.ofPattern("HH:mm")
            while (isActive) {
                val key = LocalTime.now().format(fmt)
                if (key != lastMinuteKey) {
                    lastMinuteKey = key
                    checkTimeAutomations(key)
                }
                delay(15_000L)
            }
        }

        // Monitor baterii i Wi-Fi tabletu (odczyt co 60s, wysyłka do HA co 5 min)
        viewModelScope.launch {
            var tick = 0
            while (isActive) {
                val health = batteryMonitor.readHealth()
                _tabletHealth.value = health
                if (tick % 5 == 0 && !_settings.value.demoMode && _settings.value.publishBatteryToHa) {
                    haClient.publishSensorState(
                        "sensor.homepanel_bateria",
                        health.batteryPercent.toString(),
                        "%",
                        "HomePanel Bateria"
                    )
                    haClient.publishSensorState(
                        "sensor.homepanel_temperatura_baterii",
                        String.format(Locale.US, "%.1f", health.temperatureCelsius),
                        "°C",
                        "HomePanel Temperatura baterii"
                    )
                }
                tick++
                delay(60_000L)
            }
        }

        scheduleAutoUpdateLoop()
    }

    private fun scheduleAutoUpdateLoop() {
        updateLoopJob?.cancel()
        updateLoopJob = viewModelScope.launch {
            delay(8_000L)
            while (isActive) {
                val s = _settings.value
                if (s.autoUpdateEnabled && s.autoUpdateFeedUrl.isNotBlank()) {
                    checkForUpdate(manual = false)
                }
                val intervalMs = s.autoUpdateIntervalHours.coerceIn(1, 24) * 3_600_000L
                delay(intervalMs)
            }
        }
    }

    // === Ochrona PIN (stałoczasowa + lockout po 5 błędach) ===

    private fun verifyPinWithLockout(entered: String, expected: String, contextLabel: String): Boolean {
        val now = System.currentTimeMillis()
        if (localPinLockedUntilMs > now) {
            val sec = ((localPinLockedUntilMs - now) / 1000L).coerceAtLeast(1L)
            showToast("Zbyt wiele prób PIN — odczekaj $sec s.")
            return false
        }
        return if (SettingsStore.constantTimeEquals(entered, expected)) {
            localPinFailedCount = 0
            true
        } else {
            localPinFailedCount++
            if (localPinFailedCount >= 5) {
                localPinLockedUntilMs = now + 30_000L
                localPinFailedCount = 0
                log("Blokada PIN ($contextLabel)", "Zablokowano wpisywanie na 30 s po 5 błędach.", isAlert = true)
                showToast("Zablokowano na 30 s po 5 błędnych próbach.")
            } else {
                log("Błędny PIN ($contextLabel)", "Próba $localPinFailedCount/5", isAlert = true)
                showToast("Nieprawidłowy kod PIN ($localPinFailedCount/5)")
            }
            false
        }
    }

    // === Auto-Updater ===

    fun refreshUpdaterPermissions() {
        _updateState.value = _updateState.value.copy(
            isDeviceOwner = autoUpdater.isDeviceOwner(),
            canRequestPackageInstalls = autoUpdater.canInstallPackages()
        )
    }

    fun openUnknownSourcesSettings() = autoUpdater.openUnknownSourcesSettings()

    fun checkForUpdate(manual: Boolean = true, overrideFeedUrl: String? = null) {
        val url = (overrideFeedUrl ?: _settings.value.autoUpdateFeedUrl).trim()
        if (url.isBlank()) {
            if (manual) showToast("Podaj adres version.json lub repo GitHub w zakładce Więcej.")
            return
        }
        if (_updateState.value.checking || _updateState.value.downloading) return

        _updateState.value = _updateState.value.copy(
            checking = true,
            lastError = null,
            statusMessage = "Sprawdzanie dostępności nowej wersji..."
        )
        viewModelScope.launch {
            val res = autoUpdater.checkForUpdate(url)
            res.onSuccess { info ->
                if (info != null) {
                    _updateState.value = _updateState.value.copy(
                        checking = false,
                        availableUpdate = info,
                        statusMessage = "Dostępna nowa wersja: v${info.versionName} (kod ${info.versionCode})!"
                    )
                    log("Nowa wersja dostępna", "HomePanel v${info.versionName}")
                    showToast("Dostępna aktualizacja HomePanel v${info.versionName}!")
                    if (_settings.value.autoUpdateSilentIfDeviceOwner && autoUpdater.isDeviceOwner()) {
                        downloadAndInstallUpdate()
                    }
                } else {
                    _updateState.value = _updateState.value.copy(
                        checking = false,
                        availableUpdate = null,
                        statusMessage = "Masz najnowszą wersję (v${_updateState.value.currentVersionName})."
                    )
                    if (manual) showToast("Aplikacja jest aktualna!")
                }
            }.onFailure { err ->
                _updateState.value = _updateState.value.copy(
                    checking = false,
                    lastError = err.message,
                    statusMessage = "Błąd sprawdzania: ${err.message}"
                )
                if (manual) showToast("Błąd aktualizacji: ${err.message}")
            }
        }
    }

    fun downloadAndInstallUpdate() {
        val update = _updateState.value.availableUpdate ?: run {
            showToast("Brak dostępnej aktualizacji do pobrania.")
            return
        }
        if (_updateState.value.downloading) return

        _updateState.value = _updateState.value.copy(
            downloading = true,
            downloadProgress = 0,
            lastError = null,
            statusMessage = "Pobieranie v${update.versionName}..."
        )
        viewModelScope.launch {
            val dlRes = autoUpdater.downloadApk(update) { pct ->
                _updateState.value = _updateState.value.copy(
                    downloadProgress = pct,
                    statusMessage = "Pobieranie v${update.versionName}: $pct%"
                )
            }
            dlRes.onSuccess { file ->
                val instRes = autoUpdater.installApk(file, _settings.value.autoUpdateSilentIfDeviceOwner)
                instRes.onSuccess { msg ->
                    _updateState.value = _updateState.value.copy(
                        downloading = false,
                        downloadProgress = 100,
                        statusMessage = msg
                    )
                    log("Instalacja aktualizacji", msg)
                    showToast(msg)
                }.onFailure { err ->
                    _updateState.value = _updateState.value.copy(
                        downloading = false,
                        lastError = err.message,
                        statusMessage = err.message ?: "Błąd instalacji"
                    )
                    showToast(err.message ?: "Błąd instalacji")
                }
            }.onFailure { err ->
                _updateState.value = _updateState.value.copy(
                    downloading = false,
                    lastError = err.message,
                    statusMessage = "Błąd pobierania: ${err.message}"
                )
                showToast("Błąd pobierania: ${err.message}")
            }
        }
    }

    // === Nawigacja i widoczność encji ===

    fun selectTab(tab: NavTab) {
        if (_selectedTab.value == NavTab.MORE && tab != NavTab.MORE && !_isLayoutEditMode.value) {
            _isAdminUnlocked.value = false
        }
        _selectedTab.value = tab
        registerUserActivity()
    }

    fun enterLayoutEditMode() {
        if (!_isAdminUnlocked.value) {
            showToast("Zaloguj się jako administrator w zakładce Więcej.")
            _selectedTab.value = NavTab.MORE
            return
        }
        _isLayoutEditMode.value = true
        _selectedTab.value = NavTab.HOME
        registerUserActivity()
        showToast("Tryb edycji pulpitu aktywny — zmieniaj rozmiary i edytuj widgety.")
    }

    fun exitLayoutEditMode(lockAdminAfter: Boolean = true) {
        _isLayoutEditMode.value = false
        if (lockAdminAfter) _isAdminUnlocked.value = false
        log("Wygląd pulpitu", "Zapisano układ widgetów pulpitu.")
        showToast("Zapisano wygląd pulpitu")
    }

    fun updateDashboardLayout(layout: DashboardLayoutConfig) {
        saveSettings(_settings.value.copy(dashboardLayout = layout))
    }

    fun updateDashboardWidget(updated: DashboardWidgetConfig) {
        val cur = _settings.value.dashboardLayout
        val nextWidgets = cur.widgets.map { if (it.id == updated.id) updated else it }
        updateDashboardLayout(cur.copy(widgets = nextWidgets))
    }

    fun adjustWidgetSize(widgetId: String, deltaWeight: Float) {
        val cur = _settings.value.dashboardLayout
        val w = cur.widget(widgetId)
        updateDashboardWidget(w.copy(sizeWeight = (w.sizeWeight + deltaWeight).coerceIn(0.3f, 2.5f)))
    }

    fun adjustWidgetScale(widgetId: String, deltaScale: Float) {
        val cur = _settings.value.dashboardLayout
        val w = cur.widget(widgetId)
        updateDashboardWidget(w.copy(contentScale = (w.contentScale + deltaScale).coerceIn(0.75f, 1.45f)))
    }

    fun adjustColumnWeight(columnIndex: Int, delta: Float) {
        val cur = _settings.value.dashboardLayout
        val next = when (columnIndex) {
            0 -> cur.copy(col1Weight = (cur.col1Weight + delta).coerceIn(0.18f, 0.55f))
            1 -> cur.copy(col2Weight = (cur.col2Weight + delta).coerceIn(0.18f, 0.55f))
            else -> cur.copy(col3Weight = (cur.col3Weight + delta).coerceIn(0.18f, 0.55f))
        }
        updateDashboardLayout(next)
    }

    fun adjustCardGap(deltaDp: Int) {
        val cur = _settings.value.dashboardLayout
        updateDashboardLayout(cur.copy(cardGapDp = (cur.cardGapDp + deltaDp).coerceIn(6, 28)))
    }

    fun moveWidgetInColumn(widgetId: String, direction: Int) {
        val cur = _settings.value.dashboardLayout
        val target = cur.widget(widgetId)
        val colList = cur.widgets.filter { it.column == target.column }.sortedBy { it.order }.toMutableList()
        val idx = colList.indexOfFirst { it.id == widgetId }
        val newIdx = (idx + direction).coerceIn(0, colList.lastIndex)
        if (idx == -1 || newIdx == idx) return
        val item = colList.removeAt(idx)
        colList.add(newIdx, item)
        val reordered = colList.mapIndexed { i, w -> w.copy(order = i) }.associateBy { it.id }
        updateDashboardLayout(cur.copy(widgets = cur.widgets.map { reordered[it.id] ?: it }))
    }

    fun moveWidgetToNextColumn(widgetId: String) {
        val cur = _settings.value.dashboardLayout
        val target = cur.widget(widgetId)
        val nextCol = (target.column + 1) % 3
        val nextOrder = (cur.widgets.filter { it.column == nextCol }.maxOfOrNull { it.order } ?: -1) + 1
        updateDashboardWidget(target.copy(column = nextCol, order = nextOrder))
    }

    fun resetDashboardLayout() {
        updateDashboardLayout(DashboardLayoutConfig())
        log("Wygląd pulpitu", "Przywrócono domyślny układ widgetów.")
        showToast("Przywrócono domyślny układ pulpitu")
    }

    fun unlockAdminWithPin(pin: String): Boolean {
        registerUserActivity()
        return if (verifyPinWithLockout(pin, _settings.value.adminPin, "Admin")) {
            _isAdminUnlocked.value = true
            log("Panel administratora", "Odblokowano dostęp do ustawień Więcej.")
            true
        } else false
    }

    fun lockAdmin() {
        _isAdminUnlocked.value = false
        _isLayoutEditMode.value = false
        showToast("Zablokowano panel administratora")
    }

    fun visibleEntities(): Map<String, HaEntity> {
        val allowed = _settings.value.allowedEntityIds
        return if (allowed.isEmpty()) _entities.value else _entities.value.filterKeys { it in allowed }
    }

    private fun isEntityAllowed(entityId: String): Boolean {
        val allowed = _settings.value.allowedEntityIds
        return allowed.isEmpty() || entityId in allowed
    }

    fun updateAllowedEntities(allowedIds: Set<String>) {
        saveSettings(_settings.value.copy(allowedEntityIds = allowedIds))
        val info = if (allowedIds.isEmpty()) "wszystkie encje" else "${allowedIds.size} wybranych encji"
        log("Widoczność encji", "Zaktualizowano: $info.")
        showToast("Zapisano dostępne encje ($info)")
    }

    fun hasEnabledPresenceAutomation(): Boolean {
        return _automations.value.any { it.enabled && it.triggerType == TriggerType.PRESENCE_DETECTED }
    }

    fun openCameraPreview(cameraEntityId: String? = null) {
        val target = cameraEntityId?.takeIf { it.isNotBlank() }
            ?: _settings.value.featuredCameraEntityId.ifBlank {
                _entities.value.values.firstOrNull { it.domain == HaDomain.CAMERA }?.entityId.orEmpty()
            }
        if (target.isBlank()) {
            showToast("Brak skonfigurowanej kamery.")
            return
        }
        _activeCameraEntityId.value = target
    }

    fun closeCameraPreview() {
        _activeCameraEntityId.value = null
    }

    suspend fun fetchCameraSnapshotBytes(entityId: String): ByteArray? {
        return if (_settings.value.demoMode) null
        else haClient.fetchCameraSnapshot(entityId).getOrNull()
    }

    fun openEntityHistory(entity: HaEntity) {
        viewModelScope.launch {
            val points = if (_settings.value.demoMode) {
                DemoDataProvider.demoHistory(entity.entityId)
            } else {
                haClient.fetchEntityHistory24h(entity.entityId)
                    .getOrDefault(emptyList())
            }
            _historyModal.value = HistoryModalState(
                title = entity.friendlyName,
                unit = entity.unitOfMeasurement,
                points = points
            )
        }
    }

    fun closeEntityHistory() {
        _historyModal.value = null
    }

    fun refreshWeatherForecast() {
        if (_settings.value.demoMode) {
            _dailyForecast.value = DemoDataProvider.demoForecast()
            return
        }
        val weatherId = _settings.value.featuredWeatherEntityId.ifBlank {
            _entities.value.values.firstOrNull { it.domain == HaDomain.WEATHER }?.entityId.orEmpty()
        }
        if (weatherId.isNotBlank()) haClient.requestDailyForecast(weatherId)
    }

    fun openDevicesWithFilter(domain: HaDomain?) {
        _selectedDeviceFilter.value = domain
        _selectedTab.value = NavTab.DEVICES
        registerUserActivity()
    }

    fun setDeviceFilter(domain: HaDomain?) { _selectedDeviceFilter.value = domain }

    fun registerUserActivity() {
        _lastInteractionMs.value = System.currentTimeMillis()
        if (_isDimmed.value) _isDimmed.value = false
    }

    fun setScreenDimmed(dimmed: Boolean) { _isDimmed.value = dimmed }

    fun updateSensorStatus(status: SensorStatus) { _sensorStatus.value = status }

    fun onPresenceDetectedFromSensor(reason: String) {
        val wasDimmed = _isDimmed.value
        _lastInteractionMs.value = System.currentTimeMillis()
        _isDimmed.value = false
        if (wasDimmed) log("Wybudzenie ekranu", "Źródło: $reason")
        val hour = LocalTime.now().hour
        _automations.value
            .filter { it.enabled && it.triggerType == TriggerType.PRESENCE_DETECTED }
            .filter { isWithinHourWindow(hour, it.conditionAfterHour, it.conditionBeforeHour) }
            .forEach { auto ->
                if (System.currentTimeMillis() - auto.lastRunTimestamp > 60_000L) runAutomation(auto)
            }
    }

    fun clearToast() { _toastMessage.value = null }
    private fun showToast(message: String) { _toastMessage.value = message }

    private fun log(title: String, details: String, isAlert: Boolean = false) {
        val entry = ActivityLogEntry(title = title, details = details, isAlert = isAlert)
        _activityLog.value = (listOf(entry) + _activityLog.value).take(50)
    }

    fun currentWeather(): WeatherInfo {
        val s = _settings.value
        val w = _entities.value[s.featuredWeatherEntityId]
            ?: _entities.value.values.firstOrNull { it.domain == HaDomain.WEATHER }
        val indoor = _entities.value[s.indoorTempEntityId]?.state?.toDoubleOrNull()
        val outdoor = w?.currentTemperature
        val temp = indoor ?: outdoor ?: 23.0
        val cond = w?.state ?: "partlycloudy"
        val humidity = w?.attributes?.get("humidity")?.toIntOrNull()
        val desc = when (cond.lowercase()) {
            "sunny", "clear-night" -> "Słonecznie"
            "partlycloudy" -> "Częściowe zachmurzenie"
            "cloudy" -> "Pochmurno"
            "rainy", "pouring" -> "Deszczowo"
            "snowy" -> "Śnieg"
            "lightning", "lightning-rainy" -> "Burza"
            "fog" -> "Mgła"
            else -> "Komfortowo"
        }
        return WeatherInfo(condition = cond, temperature = temp, outdoorTemperature = outdoor, humidity = humidity, description = desc)
    }

    // === Alarm i tryby domu ===

    private fun playExitBeep() {
        if (!_settings.value.alarmBeepEnabled) return
        runCatching {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP, 120)
            tg.release()
        }
    }

    fun setHomeMode(mode: HomeMode) {
        registerUserActivity()
        when (mode) {
            HomeMode.HOME -> {
                if (_alarmState.value != AlarmState.DISARMED) {
                    showToast("Wpisz PIN w zakładce Alarm, aby rozbroić.")
                    _selectedTab.value = NavTab.SECURITY
                    return
                }
                _homeMode.value = HomeMode.HOME
                store.saveAlarmState(_alarmState.value, _homeMode.value)
                log("Tryb domu", "Aktywowano tryb: W domu")
            }

            HomeMode.NIGHT -> {
                armJob?.cancel()
                _armCountdown.value = 0
                _homeMode.value = HomeMode.NIGHT
                _alarmState.value = AlarmState.ARMED_NIGHT
                store.saveAlarmState(AlarmState.ARMED_NIGHT, HomeMode.NIGHT)
                executeAlarmActions(isNight = true)
                fireAutomationsByTrigger(TriggerType.MODE_NIGHT)
                showToast("Tryb Noc: światła wyłączone, temp. ${_settings.value.alarmNightTemperature}°C")
            }

            HomeMode.AWAY -> startArmingAway(_settings.value.alarmExitDelaySeconds)
        }
    }

    fun startArmingAway(delaySeconds: Int = _settings.value.alarmExitDelaySeconds) {
        registerUserActivity()
        armJob?.cancel()
        if (delaySeconds <= 0) {
            finalizeArmAway()
            return
        }
        _alarmState.value = AlarmState.ARMING
        _armCountdown.value = delaySeconds
        log("Uzbrajanie alarmu", "Odliczanie wyjścia: $delaySeconds s")

        armJob = viewModelScope.launch {
            var remaining = delaySeconds
            while (remaining > 0) {
                _armCountdown.value = remaining
                playExitBeep()
                delay(1000L)
                remaining--
            }
            _armCountdown.value = 0
            finalizeArmAway()
        }
    }

    private fun finalizeArmAway() {
        _homeMode.value = HomeMode.AWAY
        _alarmState.value = AlarmState.ARMED_AWAY
        store.saveAlarmState(AlarmState.ARMED_AWAY, HomeMode.AWAY)
        executeAlarmActions(isNight = false)
        fireAutomationsByTrigger(TriggerType.ALARM_ARMED)
        showToast("Alarm uzbrojony! Światła wyłączone, temp. ${_settings.value.alarmAwayTemperature}°C")
    }

    fun cancelArming() {
        armJob?.cancel()
        _armCountdown.value = 0
        _alarmState.value = AlarmState.DISARMED
        _homeMode.value = HomeMode.HOME
        store.saveAlarmState(AlarmState.DISARMED, HomeMode.HOME)
        log("Alarm", "Anulowano uzbrajanie alarmu.")
    }

    fun disarmWithPin(pin: String): Boolean {
        registerUserActivity()
        if (!verifyPinWithLockout(pin, _settings.value.alarmPin, "Alarm")) return false
        armJob?.cancel()
        _armCountdown.value = 0
        _alarmState.value = AlarmState.DISARMED
        _homeMode.value = HomeMode.HOME
        store.saveAlarmState(AlarmState.DISARMED, HomeMode.HOME)

        val alarmId = _settings.value.alarmEntityId.ifBlank {
            _entities.value.values.firstOrNull { it.domain == HaDomain.ALARM }?.entityId.orEmpty()
        }
        if (alarmId.isNotBlank()) {
            if (_settings.value.demoMode) updateLocalEntity(alarmId) { it.copy(state = "disarmed") }
            else haClient.callService("alarm_control_panel", "alarm_disarm", mapOf("entity_id" to alarmId, "code" to pin))
        }

        if (savedTemperaturesBeforeAlarm.isNotEmpty()) {
            savedTemperaturesBeforeAlarm.forEach { (entityId, temp) ->
                setClimateTemperature(entityId, temp, quiet = true)
            }
            log("Alarm rozbrojony", "Przywrócono poprzednie temperatury ogrzewania.")
            savedTemperaturesBeforeAlarm = emptyMap()
        } else {
            log("Alarm rozbrojony", "Powrót do trybu: W domu.")
        }

        fireAutomationsByTrigger(TriggerType.ALARM_DISARMED)
        showToast("Alarm rozbrojony")
        return true
    }

    private fun executeAlarmActions(isNight: Boolean) {
        val s = _settings.value
        val targetTemp = if (isNight) s.alarmNightTemperature else s.alarmAwayTemperature

        if (savedTemperaturesBeforeAlarm.isEmpty()) {
            savedTemperaturesBeforeAlarm = _entities.value.values
                .filter { it.domain == HaDomain.CLIMATE && it.targetTemperature != null }
                .associate { it.entityId to (it.targetTemperature ?: 21.0) }
        }

        val summary = mutableListOf<String>()
        if (s.alarmTurnOffAllLights) summary.add("wyłączono ${turnOffAllLights()} świateł")
        summary.add("temp. → ${String.format("%.1f", targetTemp)}°C (${setAllClimatesTemperature(targetTemp)} stref)")
        if (s.alarmCloseCovers && !isNight) {
            val coverCount = closeAllCovers()
            if (coverCount > 0) summary.add("zamknięto $coverCount rolet")
        }

        val alarmId = s.alarmEntityId.ifBlank {
            _entities.value.values.firstOrNull { it.domain == HaDomain.ALARM }?.entityId.orEmpty()
        }
        if (alarmId.isNotBlank()) {
            val service = if (isNight) "alarm_arm_night" else "alarm_arm_away"
            val newState = if (isNight) "armed_night" else "armed_away"
            if (s.demoMode) updateLocalEntity(alarmId) { it.copy(state = newState) }
            else haClient.callService("alarm_control_panel", service, mapOf("entity_id" to alarmId, "code" to s.alarmPin))
        }

        log(
            title = if (isNight) "Alarm NOC aktywowany" else "Alarm POZA DOMEM aktywowany",
            details = summary.joinToString(" • "),
            isAlert = true
        )
    }

    fun triggerSos() {
        registerUserActivity()
        _isDimmed.value = false
        _alarmState.value = AlarmState.TRIGGERED
        store.saveAlarmState(AlarmState.TRIGGERED, _homeMode.value)
        log("ALERT SOS!", "Kontakt: ${_settings.value.sosContactName} (${_settings.value.sosContactPhone})", isAlert = true)
        if (!_settings.value.demoMode) {
            haClient.callService("persistent_notification", "create", mapOf("title" to "ALERT SOS HomePanel", "message" to "Aktywowano przycisk SOS!"))
            haClient.callService("notify", "notify", mapOf("title" to "ALERT SOS", "message" to "Aktywowano alarm SOS na panelu ściennym!"))
        }
        showToast("ALERT SOS został uruchomiony!")
    }

    // === Sterowanie urządzeniami (światła + CCT, rolety + STOP, media_player, termostaty) ===

    fun turnOffAllLights(): Int {
        val lights = _entities.value.values.filter { it.domain == HaDomain.LIGHT }
        if (_settings.value.demoMode) {
            val updated = _entities.value.toMutableMap()
            lights.forEach { updated[it.entityId] = it.copy(state = "off", brightness = 0) }
            _entities.value = updated
        } else {
            haClient.callService("light", "turn_off", mapOf("entity_id" to "all"))
        }
        return lights.size
    }

    fun setAllClimatesTemperature(temperature: Double): Int {
        val climates = _entities.value.values.filter { it.domain == HaDomain.CLIMATE }
        climates.forEach { setClimateTemperature(it.entityId, temperature, quiet = true) }
        return climates.size
    }

    fun closeAllCovers(): Int {
        val covers = _entities.value.values.filter { it.domain == HaDomain.COVER }
        if (_settings.value.demoMode) {
            val updated = _entities.value.toMutableMap()
            covers.forEach { updated[it.entityId] = it.copy(state = "closed", currentPosition = 0) }
            _entities.value = updated
        } else {
            haClient.callService("cover", "close_cover", mapOf("entity_id" to "all"))
        }
        return covers.size
    }

    fun openAllCovers(): Int {
        val covers = _entities.value.values.filter { it.domain == HaDomain.COVER }
        if (_settings.value.demoMode) {
            val updated = _entities.value.toMutableMap()
            covers.forEach { updated[it.entityId] = it.copy(state = "open", currentPosition = 100) }
            _entities.value = updated
        } else {
            haClient.callService("cover", "open_cover", mapOf("entity_id" to "all"))
        }
        return covers.size
    }

    fun stopCover(entityId: String) {
        registerUserActivity()
        if (!_settings.value.demoMode) {
            haClient.callService("cover", "stop_cover", mapOf("entity_id" to entityId))
        }
        showToast("Zatrzymano roletę")
    }

    fun toggleEntity(entityId: String) {
        registerUserActivity()
        val entity = _entities.value[entityId] ?: return
        when (entity.domain) {
            HaDomain.LIGHT -> {
                val turnOn = !entity.isOn
                if (_settings.value.demoMode) {
                    updateLocalEntity(entityId) {
                        it.copy(
                            state = if (turnOn) "on" else "off",
                            brightness = if (turnOn) (it.brightness?.takeIf { b -> b > 10 } ?: 180) else 0
                        )
                    }
                } else {
                    haClient.callService("light", if (turnOn) "turn_on" else "turn_off", mapOf("entity_id" to entityId))
                }
            }
            HaDomain.SWITCH -> {
                val turnOn = !entity.isOn
                if (_settings.value.demoMode) updateLocalEntity(entityId) { it.copy(state = if (turnOn) "on" else "off") }
                else haClient.callService("switch", if (turnOn) "turn_on" else "turn_off", mapOf("entity_id" to entityId))
            }
            HaDomain.COVER -> {
                val open = entity.state.equals("closed", ignoreCase = true) || (entity.currentPosition ?: 0) < 10
                if (_settings.value.demoMode) {
                    updateLocalEntity(entityId) { it.copy(state = if (open) "open" else "closed", currentPosition = if (open) 100 else 0) }
                } else {
                    haClient.callService("cover", if (open) "open_cover" else "close_cover", mapOf("entity_id" to entityId))
                }
            }
            HaDomain.MEDIA_PLAYER -> mediaPlayPause(entityId)
            HaDomain.CAMERA -> openCameraPreview(entityId)
            HaDomain.SCENE -> activateScene(entityId)
            HaDomain.AUTOMATION -> {
                if (!_settings.value.demoMode) {
                    haClient.callService("automation", if (!entity.isOn) "turn_on" else "turn_off", mapOf("entity_id" to entityId))
                }
            }
            else -> Unit
        }
    }

    fun setLightBrightness(entityId: String, brightnessPct: Int, colorTempKelvin: Int? = null) {
        registerUserActivity()
        val pct = brightnessPct.coerceIn(0, 100)
        val raw = (pct * 255) / 100
        if (_settings.value.demoMode) {
            updateLocalEntity(entityId) {
                it.copy(
                    state = if (pct > 0) "on" else "off",
                    brightness = raw,
                    colorTempKelvin = colorTempKelvin ?: it.colorTempKelvin
                )
            }
        } else {
            if (pct == 0) {
                haClient.callService("light", "turn_off", mapOf("entity_id" to entityId))
            } else {
                val data = mutableMapOf<String, Any?>("entity_id" to entityId, "brightness_pct" to pct)
                if (colorTempKelvin != null) data["color_temp_kelvin"] = colorTempKelvin
                haClient.callService("light", "turn_on", data)
            }
        }
    }

    fun setCoverPosition(entityId: String, position: Int) {
        registerUserActivity()
        val pos = position.coerceIn(0, 100)
        if (_settings.value.demoMode) {
            updateLocalEntity(entityId) { it.copy(state = if (pos > 0) "open" else "closed", currentPosition = pos) }
        } else {
            haClient.callService("cover", "set_cover_position", mapOf("entity_id" to entityId, "position" to pos))
        }
    }

    fun setClimateTemperature(entityId: String, temp: Double, quiet: Boolean = false) {
        if (!quiet) registerUserActivity()
        val clamped = temp.coerceIn(10.0, 30.0)
        if (_settings.value.demoMode) updateLocalEntity(entityId) { it.copy(targetTemperature = clamped) }
        else haClient.callService("climate", "set_temperature", mapOf("entity_id" to entityId, "temperature" to clamped))
    }

    fun mediaPlayPause(entityId: String) {
        registerUserActivity()
        if (_settings.value.demoMode) {
            updateLocalEntity(entityId) { it.copy(state = if (it.state == "playing") "paused" else "playing") }
        } else {
            haClient.callService("media_player", "media_play_pause", mapOf("entity_id" to entityId))
        }
    }

    fun mediaNext(entityId: String) {
        registerUserActivity()
        if (!_settings.value.demoMode) haClient.callService("media_player", "media_next_track", mapOf("entity_id" to entityId))
        else showToast("Następny utwór")
    }

    fun mediaPrevious(entityId: String) {
        registerUserActivity()
        if (!_settings.value.demoMode) haClient.callService("media_player", "media_previous_track", mapOf("entity_id" to entityId))
        else showToast("Poprzedni utwór")
    }

    fun mediaSetVolume(entityId: String, volume: Float) {
        registerUserActivity()
        val clamped = volume.coerceIn(0f, 1f)
        if (_settings.value.demoMode) updateLocalEntity(entityId) { it.copy(volumeLevel = clamped) }
        else haClient.callService("media_player", "volume_set", mapOf("entity_id" to entityId, "volume_level" to clamped))
    }

    fun activateScene(sceneEntityId: String) {
        registerUserActivity()
        val name = _entities.value[sceneEntityId]?.friendlyName ?: sceneEntityId
        if (_settings.value.demoMode) {
            when (sceneEntityId) {
                "scene.dobranoc" -> {
                    turnOffAllLights()
                    setAllClimatesTemperature(_settings.value.alarmNightTemperature)
                }
                "scene.kino_domowe" -> {
                    updateLocalEntity("light.salon_lampa_glowna") { it.copy(state = "on", brightness = 45) }
                    updateLocalEntity("cover.salon_zaslony") { it.copy(state = "closed", currentPosition = 0) }
                }
                "scene.wieczorny_relaks" -> {
                    updateLocalEntity("light.salon_lampa_glowna") { it.copy(state = "on", brightness = 135) }
                    updateLocalEntity("light.salon_kinkiety") { it.copy(state = "on", brightness = 110) }
                }
                "scene.tryb_pracy" -> {
                    updateLocalEntity("light.salon_lampa_glowna") { it.copy(state = "on", brightness = 255) }
                    updateLocalEntity("cover.salon_zaslony") { it.copy(state = "open", currentPosition = 100) }
                }
            }
        } else {
            haClient.callService("scene", "turn_on", mapOf("entity_id" to sceneEntityId))
        }
        log("Scena uruchomiona", name)
        showToast("Uruchomiono: $name")
    }

    fun toggleCustomMode(tileId: String) {
        registerUserActivity()
        val updated = _settings.value.customModes.map { tile ->
            if (tile.id == tileId) {
                val nowActive = !tile.isActive
                if (nowActive && tile.linkedSceneId.isNotBlank()) activateScene(tile.linkedSceneId)
                else if (tile.linkedEntityId.isNotBlank()) toggleEntity(tile.linkedEntityId)
                tile.copy(isActive = nowActive, accentBlue = nowActive)
            } else tile
        }
        saveSettings(_settings.value.copy(customModes = updated))
    }

    fun updateCustomMode(updatedTile: CustomModeTile) {
        val updated = _settings.value.customModes.map { if (it.id == updatedTile.id) updatedTile else it }
        saveSettings(_settings.value.copy(customModes = updated))
        showToast("Zapisano kafel: ${updatedTile.title}")
    }

    private fun updateLocalEntity(entityId: String, transform: (HaEntity) -> HaEntity) {
        val current = _entities.value[entityId] ?: return
        val updated = _entities.value.toMutableMap()
        updated[entityId] = transform(current)
        _entities.value = updated
    }

    // === Automatyzacje ===

    fun addOrUpdateAutomation(automation: PanelAutomation) {
        registerUserActivity()
        val existing = _automations.value
        val updated = if (existing.any { it.id == automation.id }) {
            existing.map { if (it.id == automation.id) automation else it }
        } else listOf(automation) + existing
        _automations.value = updated
        store.saveAutomations(updated)
        log("Automatyzacja zapisana", "${automation.name} (${automation.triggerType.label})")
        showToast("Zapisano automatyzację: ${automation.name}")
    }

    fun toggleAutomationEnabled(id: String) {
        val updated = _automations.value.map { if (it.id == id) it.copy(enabled = !it.enabled) else it }
        _automations.value = updated
        store.saveAutomations(updated)
    }

    fun deleteAutomation(id: String) {
        val updated = _automations.value.filterNot { it.id == id }
        _automations.value = updated
        store.saveAutomations(updated)
        showToast("Usunięto automatyzację")
    }

    fun syncAutomationToHomeAssistant(automation: PanelAutomation) {
        if (_settings.value.demoMode) {
            showToast("Wyłącz tryb demo i połącz z Home Assistant, aby wysłać automatyzację.")
            return
        }
        viewModelScope.launch {
            val climateIds = _entities.value.values.filter { it.domain == HaDomain.CLIMATE }.map { it.entityId }
            val alarmId = _settings.value.alarmEntityId.ifBlank {
                _entities.value.values.firstOrNull { it.domain == HaDomain.ALARM }?.entityId.orEmpty()
            }
            haClient.pushAutomationToHa(automation, climateIds, alarmId).onSuccess {
                val updated = _automations.value.map {
                    if (it.id == automation.id) it.copy(syncedToHomeAssistant = true) else it
                }
                _automations.value = updated
                store.saveAutomations(updated)
                log("Synchronizacja z HA", "Wysłano automatyzację: ${automation.name}")
                showToast("Wysłano automatyzację do Home Assistant!")
            }.onFailure { err ->
                log("Błąd synchronizacji HA", err.message ?: "Nieznany błąd", isAlert = true)
                showToast("Błąd wysyłania do HA: ${err.message}")
            }
        }
    }

    fun runAutomation(automation: PanelAutomation) {
        val now = System.currentTimeMillis()
        automation.actions.forEach { executeAction(it) }
        val updated = _automations.value.map { if (it.id == automation.id) it.copy(lastRunTimestamp = now) else it }
        _automations.value = updated
        store.saveAutomations(updated)
        log("Automatyzacja uruchomiona", automation.name)
    }

    private fun executeAction(action: AutomationAction) {
        when (action.type) {
            ActionType.ALL_LIGHTS_OFF -> turnOffAllLights()
            ActionType.LIGHT_ON -> if (action.targetEntityId.isNotBlank()) setLightBrightness(action.targetEntityId, action.value.toIntOrNull() ?: 80)
            ActionType.LIGHT_OFF -> if (action.targetEntityId.isNotBlank()) setLightBrightness(action.targetEntityId, 0)
            ActionType.SET_TEMPERATURE -> {
                val temp = action.value.toDoubleOrNull() ?: 18.0
                if (action.targetEntityId.isNotBlank()) setClimateTemperature(action.targetEntityId, temp, quiet = true)
                else setAllClimatesTemperature(temp)
            }
            ActionType.CLOSE_COVERS -> if (action.targetEntityId.isNotBlank()) setCoverPosition(action.targetEntityId, 0) else closeAllCovers()
            ActionType.OPEN_COVERS -> if (action.targetEntityId.isNotBlank()) setCoverPosition(action.targetEntityId, 100) else openAllCovers()
            ActionType.RUN_SCENE -> if (action.targetEntityId.isNotBlank()) activateScene(action.targetEntityId)
            ActionType.SWITCH_ON -> if (action.targetEntityId.isNotBlank()) {
                if (_settings.value.demoMode) updateLocalEntity(action.targetEntityId) { it.copy(state = "on") }
                else haClient.callService("switch", "turn_on", mapOf("entity_id" to action.targetEntityId))
            }
            ActionType.SWITCH_OFF -> if (action.targetEntityId.isNotBlank()) {
                if (_settings.value.demoMode) updateLocalEntity(action.targetEntityId) { it.copy(state = "off") }
                else haClient.callService("switch", "turn_off", mapOf("entity_id" to action.targetEntityId))
            }
            ActionType.ARM_ALARM -> startArmingAway(0)
        }
    }

    private fun fireAutomationsByTrigger(trigger: TriggerType) {
        val hour = LocalTime.now().hour
        _automations.value
            .filter { it.enabled && it.triggerType == trigger }
            .filter { isWithinHourWindow(hour, it.conditionAfterHour, it.conditionBeforeHour) }
            .forEach { runAutomation(it) }
    }

    private fun checkTimeAutomations(currentHm: String) {
        _automations.value
            .filter { it.enabled && it.triggerType == TriggerType.TIME && it.triggerTime == currentHm }
            .forEach { runAutomation(it) }
    }

    private fun checkEntityAutomations(entityId: String, newState: String) {
        val hour = LocalTime.now().hour
        _automations.value
            .filter {
                it.enabled &&
                    it.triggerType == TriggerType.ENTITY_STATE &&
                    it.triggerEntityId.equals(entityId, ignoreCase = true) &&
                    it.triggerState.equals(newState, ignoreCase = true)
            }
            .filter { isWithinHourWindow(hour, it.conditionAfterHour, it.conditionBeforeHour) }
            .forEach { runAutomation(it) }
    }

    private fun isWithinHourWindow(hour: Int, after: Int?, before: Int?): Boolean {
        if (after == null && before == null) return true
        val start = after ?: 0
        val end = before ?: 23
        return if (start <= end) hour in start..end else (hour >= start || hour <= end)
    }

    // === Ustawienia, logowanie HA i backup ===

    fun saveSettings(newSettings: AppSettings) {
        val old = _settings.value
        _settings.value = newSettings
        store.saveSettings(newSettings)

        if (old.autoUpdateIntervalHours != newSettings.autoUpdateIntervalHours ||
            old.autoUpdateEnabled != newSettings.autoUpdateEnabled
        ) {
            scheduleAutoUpdateLoop()
        }

        if (newSettings.demoMode) {
            haClient.disconnect()
            _connectionStatus.value = ConnectionStatus.DEMO
            _connectionError.value = null
            _dailyForecast.value = DemoDataProvider.demoForecast()
            if (!old.demoMode) _entities.value = DemoDataProvider.initialEntities()
        } else if (old.demoMode || old.haUrl != newSettings.haUrl || old.haToken != newSettings.haToken) {
            if (newSettings.haToken.isNotBlank()) {
                haClient.connect(newSettings.haUrl, newSettings.haToken, newSettings.haRefreshToken)
            } else {
                _connectionStatus.value = ConnectionStatus.ERROR
                _connectionError.value = "Zaloguj się loginem i hasłem lub podaj token Home Assistant."
            }
        }
    }

    fun loginHaWithCredentials(
        url: String,
        username: String,
        password: String,
        onResult: (Result<String>) -> Unit
    ) {
        viewModelScope.launch {
            haClient.loginWithCredentials(url, username, password).onSuccess { tokens ->
                // Bezpieczeństwo: NIE zapisujemy surowego hasła — tylko szyfrowane tokeny!
                val updated = _settings.value.copy(
                    haUrl = url.trim().trimEnd('/'),
                    haAuthMode = HaAuthMode.LOGIN_PASSWORD,
                    haUsername = username.trim(),
                    haToken = tokens.accessToken,
                    haRefreshToken = tokens.refreshToken,
                    demoMode = false
                )
                saveSettings(updated)
                log("Home Assistant", "Zalogowano jako ${username.trim()} (token z auto-odświeżaniem).")
                onResult(Result.success("Zalogowano! Sesja będzie się automatycznie odświeżać."))
            }.onFailure { err ->
                onResult(Result.failure(err))
            }
        }
    }

    fun testHaConnection(url: String, token: String, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch { onResult(haClient.testConnection(url, token)) }
    }

    fun exportBackupJson(): JSONObject = store.exportBackupJson(_settings.value, _automations.value)

    fun importBackupJson(json: JSONObject): String {
        return runCatching {
            val (restoredSettings, restoredAutos) = store.importBackupJson(_settings.value, json)
            _settings.value = restoredSettings
            if (restoredAutos != null) _automations.value = restoredAutos
            log("Kopia zapasowa", "Przywrócono konfigurację z pliku JSON.")
            "Przywrócono konfigurację (tokeny i PIN-y zachowane)"
        }.getOrElse { "Błąd importu: ${it.message}" }
    }

    /**
     * Obsługuje polecenia z panelu WWW z pełnym respektowaniem listy allowedEntityIds.
     */
    fun handleRemoteAction(json: JSONObject): String {
        val type = json.optString("type")
        val id = json.optString("id")

        val entityBoundTypes = setOf(
            "toggle_entity", "set_brightness", "set_cover", "cover_stop",
            "set_temp", "activate_scene", "media_play_pause", "media_next", "media_previous"
        )
        if (type in entityBoundTypes && id.isNotBlank() && !isEntityAllowed(id)) {
            return "Encja zablokowana przez administratora"
        }

        return when (type) {
            "set_mode" -> {
                val mode = runCatching { HomeMode.valueOf(json.optString("mode")) }.getOrNull()
                if (mode != null) { setHomeMode(mode); "Ustawiono tryb: ${mode.label}" } else "Nieznany tryb"
            }
            "cancel_arm" -> { cancelArming(); "Anulowano uzbrajanie alarmu" }
            "disarm" -> if (disarmWithPin(json.optString("pin"))) "Alarm rozbrojony" else "Nieprawidłowy kod PIN"
            "sos" -> { triggerSos(); "ALERT SOS uruchomiony!" }
            "toggle_entity" -> { toggleEntity(id); "Przełączono $id" }
            "set_brightness" -> { val v = json.optInt("value", 0); setLightBrightness(id, v); "Jasność $v%" }
            "set_cover" -> { val v = json.optInt("value", 0); setCoverPosition(id, v); "Pozycja rolety $v%" }
            "cover_stop" -> { stopCover(id); "Zatrzymano roletę" }
            "set_temp" -> {
                val t = json.optDouble("value", 21.0)
                setClimateTemperature(id, t)
                "Ustawiono ${String.format(Locale.US, "%.1f", t)}°C"
            }
            "activate_scene" -> { activateScene(id); "Uruchomiono scenę" }
            "media_play_pause" -> { mediaPlayPause(id); "Odtwarzacz przełączony" }
            "media_next" -> { mediaNext(id); "Następny utwór" }
            "media_previous" -> { mediaPrevious(id); "Poprzedni utwór" }
            "toggle_custom_mode" -> { toggleCustomMode(id); "Przełączono tryb własny" }
            "run_automation" -> {
                val auto = _automations.value.firstOrNull { it.id == id }
                if (auto != null) { runAutomation(auto); "Uruchomiono: ${auto.name}" } else "Nie znaleziono automatyzacji"
            }
            "toggle_automation" -> { toggleAutomationEnabled(id); "Zmieniono status automatyzacji" }
            "all_lights_off" -> "Wyłączono świateł: ${turnOffAllLights()}"
            "close_covers" -> "Zamknięto rolet: ${closeAllCovers()}"
            "open_covers" -> "Otwarto rolet: ${openAllCovers()}"
            "select_tab" -> {
                val tab = runCatching { NavTab.valueOf(json.optString("tab")) }.getOrNull()
                if (tab != null) { selectTab(tab); "Otwarto: ${tab.label}" } else "Nieznana zakładka"
            }
            "wake" -> { registerUserActivity(); "Ekran wybudzony" }
            "dim" -> { setScreenDimmed(true); "Wygaszacz aktywny" }
            "check_update" -> { checkForUpdate(manual = true); "Sprawdzanie aktualizacji..." }
            "install_update" -> { downloadAndInstallUpdate(); "Rozpoczęto pobieranie aktualizacji" }
            "update_layout" -> {
                val layoutObj = json.optJSONObject("layout")
                if (layoutObj != null) {
                    val parsed = SettingsStore.parseDashboardLayout(layoutObj)
                    updateDashboardLayout(parsed)
                    "Zaktualizowano wygląd pulpitu na tablecie"
                } else "Brak obiektu layout"
            }
            "reset_layout" -> {
                resetDashboardLayout()
                "Przywrócono domyślny układ pulpitu"
            }
            "set_edit_mode" -> {
                val enabled = json.optBoolean("enabled", false)
                _isLayoutEditMode.value = enabled
                if (enabled) {
                    _isAdminUnlocked.value = true
                    _selectedTab.value = NavTab.HOME
                } else {
                    _isAdminUnlocked.value = false
                }
                if (enabled) "Włączono tryb edycji na tablecie" else "Wyłączono tryb edycji na tablecie"
            }
            else -> "Nieznana akcja: $type"
        }
    }

    override fun onCleared() {
        haClient.disconnect()
        super.onCleared()
    }
}
