package pl.homepanel.app.data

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

data class HaEntity(
    val entityId: String,
    val state: String,
    val friendlyName: String,
    val domain: HaDomain = HaDomain.fromEntityId(entityId),
    val brightness: Int? = null, // 0..255
    val currentPosition: Int? = null, // 0..100 for covers
    val currentTemperature: Double? = null,
    val targetTemperature: Double? = null,
    val unitOfMeasurement: String = "",
    val area: String = "",
    val icon: String? = null,
    val lastChanged: String = "",
    val attributes: Map<String, String> = emptyMap()
) {
    val isOn: Boolean
        get() = state.equals("on", ignoreCase = true) ||
            state.equals("open", ignoreCase = true) ||
            state.equals("heat", ignoreCase = true) ||
            state.equals("auto", ignoreCase = true)

    val brightnessPercent: Int
        get() = ((brightness ?: if (isOn) 255 else 0) * 100) / 255
}

data class WeatherInfo(
    val condition: String = "partlycloudy",
    val temperature: Double = 23.0,
    val humidity: Int? = 48,
    val description: String = "Częściowe zachmurzenie"
)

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

enum class HaAuthMode(val label: String) {
    TOKEN("Token dostępu"),
    LOGIN_PASSWORD("Login i hasło")
}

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

data class AutomationAction(
    val type: ActionType,
    val targetEntityId: String = "",
    val value: String = "" // np. temperatura "18.0" lub jasność "80"
)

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

data class ActivityLogEntry(
    val timestamp: Long = System.currentTimeMillis(),
    val title: String,
    val details: String,
    val isAlert: Boolean = false
)

data class AppSettings(
    val haUrl: String = "http://homeassistant.local:8123",
    val haAuthMode: HaAuthMode = HaAuthMode.TOKEN,
    val haUsername: String = "",
    val haPassword: String = "",
    val haToken: String = "",
    val haRefreshToken: String = "",
    val allowedEntityIds: Set<String> = emptySet(), // puste = wszystkie dozwolone
    val demoMode: Boolean = true,
    val alarmPin: String = "1234",
    val alarmExitDelaySeconds: Int = 10,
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
    val kioskImmersiveMode: Boolean = true,
    val kioskAutoStartOnBoot: Boolean = true,
    val kioskLockSettingsWithPin: Boolean = true,
    val screensaverTimeoutSeconds: Int = 60,
    val dimmedBrightness: Float = 0.02f,
    val activeBrightness: Float = 0.90f,
    val wakeWithProximity: Boolean = true,
    val wakeWithLightSensor: Boolean = true,
    val wakeWithCameraMotion: Boolean = false,
    val wakeWithAccelerometer: Boolean = false,
    val cameraSensitivity: Float = 18f, // próg różnicy luminancji (niżej = bardziej czuła)
    val sosContactName: String = "Domownik / Ochrona",
    val sosContactPhone: String = "112",
    val remoteWebEnabled: Boolean = true,
    val remoteWebPort: Int = 8080,
    val remoteWebRequirePin: Boolean = true,
    val autoUpdateEnabled: Boolean = true,
    val autoUpdateSilentIfDeviceOwner: Boolean = true,
    val autoUpdateFeedUrl: String = "", // URL do version.json LUB "user/repo" GitHub
    val autoUpdateIntervalHours: Int = 6,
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
