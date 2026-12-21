package pl.homepanel.app.data

import androidx.compose.runtime.Immutable
import java.util.UUID

enum class NavTab(val label: String) {
    HOME("Pulpit"),
    SECURITY("Alarm"),
    DEVICES("Urządzenia"),
    SCENES("Sceny"),
    MORE("Więcej")
}

enum class HomeMode(val label: String) {
    HOME("W domu"),
    NIGHT("Noc"),
    AWAY("Poza domem")
}

enum class AlarmState(val label: String) {
    DISARMED("Rozbrojony"),
    ARMING("Uzbrajanie..."),
    ARMED_NIGHT("Uzbrojony (Noc)"),
    ARMED_AWAY("Uzbrojony (Poza domem)"),
    TRIGGERED("ALARM!")
}

enum class ConnectionStatus(val label: String) {
    DISCONNECTED("Rozłączony"),
    CONNECTING("Łączenie..."),
    CONNECTED("Połączono z HA"),
    DEMO("Tryb demo"),
    ERROR("Błąd połączenia")
}

enum class HaDomain(val prefix: String, val label: String) {
    LIGHT("light", "Oświetlenie"),
    SWITCH("switch", "Przełączniki"),
    COVER("cover", "Rolety i zasłony"),
    CLIMATE("climate", "Ogrzewanie"),
    MEDIA_PLAYER("media_player", "Media i audio"),
    CAMERA("camera", "Kamery"),
    CALENDAR("calendar", "Kalendarz"),
    TODO("todo", "Listy zadań"),
    SCENE("scene", "Sceny"),
    AUTOMATION("automation", "Automatyzacje"),
    SENSOR("sensor", "Czujniki"),
    BINARY_SENSOR("binary_sensor", "Czujniki binarne"),
    WEATHER("weather", "Pogoda"),
    ALARM("alarm_control_panel", "Centrala alarmowa"),
    OTHER("other", "Inne");

    companion object {
        fun fromEntityId(entityId: String): HaDomain {
            val prefix = entityId.substringBefore(".")
            return entries.firstOrNull { it.prefix == prefix } ?: OTHER
        }
    }
}

@Immutable
data class HaEntity(
    val entityId: String,
    val state: String,
    val friendlyName: String,
    val domain: HaDomain = HaDomain.fromEntityId(entityId),
    val brightness: Int? = null, // 0..255
    val colorTempKelvin: Int? = null, // np. 2700..6500
    val minColorTempKelvin: Int = 2700,
    val maxColorTempKelvin: Int = 6500,
    val currentPosition: Int? = null, // 0..100 for covers
    val currentTemperature: Double? = null,
    val targetTemperature: Double? = null,
    val volumeLevel: Float? = null, // 0f..1f for media_player
    val mediaTitle: String = "",
    val mediaArtist: String = "",
    val unitOfMeasurement: String = "",
    val area: String = "",
    val icon: String? = null,
    val lastChanged: String = "",
    val attributes: Map<String, String> = emptyMap()
) {
    val isOn: Boolean
        get() = state.equals("on", ignoreCase = true) ||
            state.equals("open", ignoreCase = true) ||
            state.equals("playing", ignoreCase = true) ||
            state.equals("heat", ignoreCase = true) ||
            state.equals("auto", ignoreCase = true)

    val brightnessPercent: Int
        get() = ((brightness ?: if (isOn) 255 else 0) * 100) / 255

    val isEnergySensor: Boolean
        get() = domain == HaDomain.SENSOR && (
            unitOfMeasurement.equals("W", ignoreCase = true) ||
                unitOfMeasurement.equals("kW", ignoreCase = true) ||
                unitOfMeasurement.equals("kWh", ignoreCase = true)
            )
}

@Immutable
data class WeatherInfo(
    val condition: String = "partlycloudy",
    val temperature: Double = 23.0,
    val outdoorTemperature: Double? = null,
    val humidity: Int? = 48,
    val description: String = "Częściowe zachmurzenie"
)

@Immutable
data class DailyForecast(
    val dateLabel: String, // np. "Pon, 21 gru"
    val condition: String,
    val tempHigh: Double,
    val tempLow: Double,
    val precipitationProb: Int? = null,
    val precipitationMm: Double? = null,
    val windSpeed: Double? = null,
    val windBearing: String? = null,
    val humidity: Int? = null,
    val pressure: Int? = null,
    val cloudCoverage: Int? = null,
    val uvIndex: Double? = null,
    val feelsLikeHigh: Double? = null
)

@Immutable
data class HistoryPoint(
    val timestampLabel: String,
    val value: Double
)

@Immutable
data class TabletHealth(
    val batteryPercent: Int = 100,
    val isCharging: Boolean = false,
    val temperatureCelsius: Float = 26.0f,
    val wifiSsid: String = "—",
    val wifiRssiDbm: Int? = null
)

enum class HaAuthMode(val label: String) {
    TOKEN("Token dostępu"),
    LOGIN_PASSWORD("Login i hasło")
}

@Immutable
data class DashboardWidgetConfig(
    val id: String,
    val title: String = "",
    val subtitle: String = "",
    val entityId: String = "",
    val column: Int = 0, // 0, 1, 2
    val order: Int = 0,
    val sizeWeight: Float = 1f, // wysokość względem innych widgetów w kolumnie (0.4f..2.5f)
    val contentScale: Float = 1f, // skala czcionki i ikon (0.75f..1.45f)
    val visible: Boolean = true
)

@Immutable
data class DashboardLayoutConfig(
    val col1Weight: Float = 0.32f,
    val col2Weight: Float = 0.31f,
    val col3Weight: Float = 0.37f,
    val cardGapDp: Int = 14,
    val cardCornerDp: Int = 22,
    val widgets: List<DashboardWidgetConfig> = defaultWidgets()
) {
    fun widget(id: String): DashboardWidgetConfig {
        return widgets.firstOrNull { it.id == id }
            ?: defaultWidgets().first { it.id == id }
    }

    companion object {
        const val WIDGET_CLOCK = "clock"
        const val WIDGET_COUNTERS = "counters"
        const val WIDGET_HOME_MODE = "home_mode"
        const val WIDGET_CUSTOM_MODES = "custom_modes"
        const val WIDGET_COVER = "cover"
        const val WIDGET_SCENES = "scenes"
        const val WIDGET_DIMMER = "dimmer"

        fun defaultLabel(id: String): String = when (id) {
            WIDGET_CLOCK -> "Zegar i pogoda"
            WIDGET_COUNTERS -> "Liczniki urządzeń"
            WIDGET_HOME_MODE -> "Tryb Domu"
            WIDGET_CUSTOM_MODES -> "Tryby własne (2×2)"
            WIDGET_COVER -> "Zasłony / Rolety"
            WIDGET_SCENES -> "Sceny"
            WIDGET_DIMMER -> "Ściemniacz"
            else -> id
        }

        fun defaultWidgets(): List<DashboardWidgetConfig> = listOf(
            DashboardWidgetConfig(id = WIDGET_CLOCK, title = "", subtitle = "", column = 0, order = 0, sizeWeight = 0.67f, contentScale = 1f),
            DashboardWidgetConfig(id = WIDGET_COUNTERS, title = "", subtitle = "", column = 0, order = 1, sizeWeight = 0.33f, contentScale = 1f),
            DashboardWidgetConfig(id = WIDGET_HOME_MODE, title = "Tryb Domu", subtitle = "", column = 1, order = 0, sizeWeight = 0.36f, contentScale = 1f),
            DashboardWidgetConfig(id = WIDGET_CUSTOM_MODES, title = "", subtitle = "", column = 1, order = 1, sizeWeight = 0.64f, contentScale = 1f),
            DashboardWidgetConfig(id = WIDGET_COVER, title = "", subtitle = "", column = 2, order = 0, sizeWeight = 0.31f, contentScale = 1f),
            DashboardWidgetConfig(id = WIDGET_SCENES, title = "Sceny", subtitle = "", column = 2, order = 1, sizeWeight = 0.31f, contentScale = 1f),
            DashboardWidgetConfig(id = WIDGET_DIMMER, title = "", subtitle = "", column = 2, order = 2, sizeWeight = 0.38f, contentScale = 1f)
        )
    }
}

@Immutable
data class CustomModeTile(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val isActive: Boolean = false,
    val linkedSceneId: String = "",
    val linkedEntityId: String = "",
    val accentBlue: Boolean = false
)

enum class TriggerType(val label: String) {
    TIME("Harmonogram (godzina)"),
    ALARM_ARMED("Aktywacja alarmu"),
    ALARM_DISARMED("Rozbrojenie alarmu"),
    MODE_NIGHT("Tryb Noc"),
    PRESENCE_DETECTED("Wykrycie obecności (tablet)"),
    ENTITY_STATE("Zmiana stanu encji HA"),
    MANUAL("Ręcznie / przycisk")
}

enum class ActionType(val label: String) {
    ALL_LIGHTS_OFF("Wyłącz wszystkie światła"),
    LIGHT_ON("Włącz światło"),
    LIGHT_OFF("Wyłącz światło"),
    SET_TEMPERATURE("Ustaw temperaturę"),
    CLOSE_COVERS("Zamknij rolety/zasłony"),
    OPEN_COVERS("Otwórz rolety/zasłony"),
    RUN_SCENE("Uruchom scenę HA"),
    SWITCH_ON("Włącz przełącznik"),
    SWITCH_OFF("Wyłącz przełącznik"),
    ARM_ALARM("Uzbrój alarm")
}

@Immutable
data class AutomationAction(
    val type: ActionType,
    val targetEntityId: String = "",
    val value: String = "" // np. temperatura "18.0" lub jasność "80"
)

@Immutable
data class PanelAutomation(
    val id: String = "hp_${UUID.randomUUID().toString().take(8)}",
    val name: String,
    val enabled: Boolean = true,
    val triggerType: TriggerType,
    val triggerTime: String = "22:30", // HH:mm
    val triggerEntityId: String = "",
    val triggerState: String = "on",
    val conditionAfterHour: Int? = null,
    val conditionBeforeHour: Int? = null,
    val actions: List<AutomationAction> = emptyList(),
    val syncedToHomeAssistant: Boolean = false,
    val lastRunTimestamp: Long = 0L
)

@Immutable
data class SensorStatus(
    val hasProximitySensor: Boolean = false,
    val hasLightSensor: Boolean = false,
    val hasAccelerometer: Boolean = false,
    val hasFrontCamera: Boolean = false,
    val cameraPermissionGranted: Boolean = false,
    val lastLightLux: Float? = null,
    val lastProximityCm: Float? = null,
    val lastMotionScore: Float = 0f,
    val lastWakeReason: String = "Brak",
    val isDimmed: Boolean = false
)

@Immutable
data class ActivityLogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val title: String,
    val details: String,
    val isAlert: Boolean = false
)

@Immutable
data class AppSettings(
    val haUrl: String = "http://homeassistant.local:8123",
    val haAuthMode: HaAuthMode = HaAuthMode.TOKEN,
    val haUsername: String = "",
    val haToken: String = "",
    val haRefreshToken: String = "",
    val allowedEntityIds: Set<String> = emptySet(), // puste = wszystkie dozwolone
    val demoMode: Boolean = true,
    val alarmPin: String = "1234",
    val adminPin: String = "1234",
    val alarmExitDelaySeconds: Int = 10,
    val alarmBeepEnabled: Boolean = true,
    val confirmNightMode: Boolean = true,
    val alarmAwayTemperature: Double = 18.0,
    val alarmNightTemperature: Double = 19.5,
    val alarmTurnOffAllLights: Boolean = true,
    val alarmCloseCovers: Boolean = true,
    val alarmEntityId: String = "",
    val featuredCoverEntityId: String = "cover.salon_zaslony",
    val featuredDimmerEntityId: String = "light.salon_lampa_glowna",
    val featuredSceneEntityId: String = "scene.wieczorny_relaks",
    val featuredWeatherEntityId: String = "weather.dom",
    val indoorTempEntityId: String = "sensor.temperatura_salon",
    val featuredCameraEntityId: String = "camera.wejscie",
    val doorbellEntityId: String = "binary_sensor.dzwonek",
    val publishBatteryToHa: Boolean = true,
    val kioskImmersiveMode: Boolean = true,
    val kioskAutoStartOnBoot: Boolean = true,
    val kioskLockSettingsWithPin: Boolean = true,
    val screensaverTimeoutSeconds: Int = 60,
    val nightClockModeEnabled: Boolean = true,
    val dimmedBrightness: Float = 0.02f,
    val activeBrightness: Float = 0.90f,
    val wakeWithProximity: Boolean = true,
    val wakeWithLightSensor: Boolean = true,
    val wakeWithCameraMotion: Boolean = false,
    val wakeWithAccelerometer: Boolean = false,
    val cameraSensitivity: Float = 18f,
    val sosContactName: String = "Domownik / Ochrona",
    val sosContactPhone: String = "112",
    val remoteWebEnabled: Boolean = false, // bezpieczny domyślny stan: wyłączony do czasu aktywacji
    val remoteWebPort: Int = 8080,
    val remoteWebRequirePin: Boolean = true,
    val autoUpdateEnabled: Boolean = true,
    val autoUpdateSilentIfDeviceOwner: Boolean = true,
    val autoUpdateFeedUrl: String = "",
    val autoUpdateIntervalHours: Int = 6,
    val dashboardLayout: DashboardLayoutConfig = DashboardLayoutConfig(),
    val customModes: List<CustomModeTile> = defaultCustomModes()
) {
    companion object {
        fun defaultCustomModes(): List<CustomModeTile> = listOf(
            CustomModeTile(
                id = "mode_evening",
                title = "Wieczór",
                isActive = true,
                linkedSceneId = "scene.wieczorny_relaks",
                accentBlue = true
            ),
            CustomModeTile(
                id = "mode_work",
                title = "Praca",
                isActive = false,
                linkedSceneId = "scene.tryb_pracy",
                accentBlue = false
            ),
            CustomModeTile(
                id = "mode_cinema",
                title = "Kino",
                isActive = true,
                linkedSceneId = "scene.kino_domowe",
                accentBlue = true
            ),
            CustomModeTile(
                id = "mode_guests",
                title = "Goście",
                isActive = false,
                linkedSceneId = "scene.goscie",
                accentBlue = false
            )
        )
    }
}
