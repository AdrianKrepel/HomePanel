package pl.homepanel.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class SettingsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching {
            val obj = JSONObject(raw)
            val customModesJson = obj.optJSONArray("customModes")
            val customModes = if (customModesJson != null && customModesJson.length() > 0) {
                buildList {
                    for (i in 0 until customModesJson.length()) {
                        val m = customModesJson.getJSONObject(i)
                        add(
                            CustomModeTile(
                                id = m.optString("id", "mode_$i"),
                                title = m.optString("title", "Tryb ${i + 1}"),
                                isActive = m.optBoolean("isActive", false),
                                linkedSceneId = m.optString("linkedSceneId", ""),
                                linkedEntityId = m.optString("linkedEntityId", ""),
                                accentBlue = m.optBoolean("accentBlue", false)
                            )
                        )
                    }
                }
            } else {
                AppSettings.defaultCustomModes()
            }

            val allowedArr = obj.optJSONArray("allowedEntityIds")
            val allowedEntityIds = if (allowedArr != null) {
                buildSet {
                    for (i in 0 until allowedArr.length()) {
                        val id = allowedArr.optString(i, "")
                        if (id.isNotBlank()) add(id)
                    }
                }
            } else {
                emptySet()
            }
            val authMode = runCatching {
                HaAuthMode.valueOf(obj.optString("haAuthMode", HaAuthMode.TOKEN.name))
            }.getOrDefault(HaAuthMode.TOKEN)

            AppSettings(
                haUrl = obj.optString("haUrl", "http://homeassistant.local:8123"),
                haAuthMode = authMode,
                haUsername = obj.optString("haUsername", ""),
                haPassword = obj.optString("haPassword", ""),
                haToken = obj.optString("haToken", ""),
                haRefreshToken = obj.optString("haRefreshToken", ""),
                allowedEntityIds = allowedEntityIds,
                demoMode = obj.optBoolean("demoMode", true),
                alarmPin = obj.optString("alarmPin", "1234"),
                alarmExitDelaySeconds = obj.optInt("alarmExitDelaySeconds", 10),
                alarmAwayTemperature = obj.optDouble("alarmAwayTemperature", 18.0),
                alarmNightTemperature = obj.optDouble("alarmNightTemperature", 19.5),
                alarmTurnOffAllLights = obj.optBoolean("alarmTurnOffAllLights", true),
                alarmCloseCovers = obj.optBoolean("alarmCloseCovers", true),
                alarmEntityId = obj.optString("alarmEntityId", ""),
                featuredCoverEntityId = obj.optString("featuredCoverEntityId", "cover.salon_zaslony"),
                featuredDimmerEntityId = obj.optString("featuredDimmerEntityId", "light.salon_lampa_glowna"),
                featuredSceneEntityId = obj.optString("featuredSceneEntityId", "scene.wieczorny_relaks"),
                featuredWeatherEntityId = obj.optString("featuredWeatherEntityId", "weather.dom"),
                indoorTempEntityId = obj.optString("indoorTempEntityId", "sensor.temperatura_salon"),
                kioskImmersiveMode = obj.optBoolean("kioskImmersiveMode", true),
                kioskAutoStartOnBoot = obj.optBoolean("kioskAutoStartOnBoot", true),
                kioskLockSettingsWithPin = obj.optBoolean("kioskLockSettingsWithPin", true),
                screensaverTimeoutSeconds = obj.optInt("screensaverTimeoutSeconds", 60),
                dimmedBrightness = obj.optDouble("dimmedBrightness", 0.02).toFloat(),
                activeBrightness = obj.optDouble("activeBrightness", 0.90).toFloat(),
                wakeWithProximity = obj.optBoolean("wakeWithProximity", true),
                wakeWithLightSensor = obj.optBoolean("wakeWithLightSensor", true),
                wakeWithCameraMotion = obj.optBoolean("wakeWithCameraMotion", false),
                wakeWithAccelerometer = obj.optBoolean("wakeWithAccelerometer", false),
                cameraSensitivity = obj.optDouble("cameraSensitivity", 18.0).toFloat(),
                sosContactName = obj.optString("sosContactName", "Domownik / Ochrona"),
                sosContactPhone = obj.optString("sosContactPhone", "112"),
                remoteWebEnabled = obj.optBoolean("remoteWebEnabled", true),
                remoteWebPort = obj.optInt("remoteWebPort", 8080),
                remoteWebRequirePin = obj.optBoolean("remoteWebRequirePin", true),
                autoUpdateEnabled = obj.optBoolean("autoUpdateEnabled", true),
                autoUpdateSilentIfDeviceOwner = obj.optBoolean("autoUpdateSilentIfDeviceOwner", true),
                autoUpdateFeedUrl = obj.optString("autoUpdateFeedUrl", ""),
                autoUpdateIntervalHours = obj.optInt("autoUpdateIntervalHours", 6),
                customModes = customModes
            )
        }.getOrDefault(AppSettings())
    }

    fun saveSettings(settings: AppSettings) {
        val modesArr = JSONArray().apply {
            settings.customModes.forEach { m ->
                put(
                    JSONObject().apply {
                        put("id", m.id)
                        put("title", m.title)
                        put("isActive", m.isActive)
                        put("linkedSceneId", m.linkedSceneId)
                        put("linkedEntityId", m.linkedEntityId)
                        put("accentBlue", m.accentBlue)
                    }
                )
            }
        }
        val allowedArr = JSONArray().apply {
            settings.allowedEntityIds.forEach { put(it) }
        }
        val obj = JSONObject().apply {
            put("haUrl", settings.haUrl.trim().trimEnd('/'))
            put("haAuthMode", settings.haAuthMode.name)
            put("haUsername", settings.haUsername)
            put("haPassword", settings.haPassword)
            put("haToken", settings.haToken.trim())
            put("haRefreshToken", settings.haRefreshToken.trim())
            put("allowedEntityIds", allowedArr)
            put("demoMode", settings.demoMode)
            put("alarmPin", settings.alarmPin)
            put("alarmExitDelaySeconds", settings.alarmExitDelaySeconds)
            put("alarmAwayTemperature", settings.alarmAwayTemperature)
            put("alarmNightTemperature", settings.alarmNightTemperature)
            put("alarmTurnOffAllLights", settings.alarmTurnOffAllLights)
            put("alarmCloseCovers", settings.alarmCloseCovers)
            put("alarmEntityId", settings.alarmEntityId)
            put("featuredCoverEntityId", settings.featuredCoverEntityId)
            put("featuredDimmerEntityId", settings.featuredDimmerEntityId)
            put("featuredSceneEntityId", settings.featuredSceneEntityId)
            put("featuredWeatherEntityId", settings.featuredWeatherEntityId)
            put("indoorTempEntityId", settings.indoorTempEntityId)
            put("kioskImmersiveMode", settings.kioskImmersiveMode)
            put("kioskAutoStartOnBoot", settings.kioskAutoStartOnBoot)
            put("kioskLockSettingsWithPin", settings.kioskLockSettingsWithPin)
            put("screensaverTimeoutSeconds", settings.screensaverTimeoutSeconds)
            put("dimmedBrightness", settings.dimmedBrightness.toDouble())
            put("activeBrightness", settings.activeBrightness.toDouble())
            put("wakeWithProximity", settings.wakeWithProximity)
            put("wakeWithLightSensor", settings.wakeWithLightSensor)
            put("wakeWithCameraMotion", settings.wakeWithCameraMotion)
            put("wakeWithAccelerometer", settings.wakeWithAccelerometer)
            put("cameraSensitivity", settings.cameraSensitivity.toDouble())
            put("sosContactName", settings.sosContactName)
            put("sosContactPhone", settings.sosContactPhone)
            put("remoteWebEnabled", settings.remoteWebEnabled)
            put("remoteWebPort", settings.remoteWebPort)
            put("remoteWebRequirePin", settings.remoteWebRequirePin)
            put("autoUpdateEnabled", settings.autoUpdateEnabled)
            put("autoUpdateSilentIfDeviceOwner", settings.autoUpdateSilentIfDeviceOwner)
            put("autoUpdateFeedUrl", settings.autoUpdateFeedUrl.trim())
            put("autoUpdateIntervalHours", settings.autoUpdateIntervalHours)
            put("customModes", modesArr)
        }
        prefs.edit().putString(KEY_SETTINGS, obj.toString()).apply()
    }

    fun loadAutomations(): List<PanelAutomation> {
        val raw = prefs.getString(KEY_AUTOMATIONS, null) ?: return defaultAutomations()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val actionsArr = o.optJSONArray("actions") ?: JSONArray()
                    val actions = buildList {
                        for (j in 0 until actionsArr.length()) {
                            val a = actionsArr.getJSONObject(j)
                            val type = runCatching {
                                ActionType.valueOf(a.getString("type"))
                            }.getOrNull() ?: continue
                            add(
                                AutomationAction(
                                    type = type,
                                    targetEntityId = a.optString("targetEntityId", ""),
                                    value = a.optString("value", "")
                                )
                            )
                        }
                    }
                    val triggerType = runCatching {
                        TriggerType.valueOf(o.getString("triggerType"))
                    }.getOrDefault(TriggerType.MANUAL)

                    add(
                        PanelAutomation(
                            id = o.optString("id", "hp_$i"),
                            name = o.optString("name", "Automatyzacja ${i + 1}"),
                            enabled = o.optBoolean("enabled", true),
                            triggerType = triggerType,
                            triggerTime = o.optString("triggerTime", "22:30"),
                            triggerEntityId = o.optString("triggerEntityId", ""),
                            triggerState = o.optString("triggerState", "on"),
                            conditionAfterHour = if (o.has("conditionAfterHour") && !o.isNull("conditionAfterHour")) o.getInt("conditionAfterHour") else null,
                            conditionBeforeHour = if (o.has("conditionBeforeHour") && !o.isNull("conditionBeforeHour")) o.getInt("conditionBeforeHour") else null,
                            actions = actions,
                            syncedToHomeAssistant = o.optBoolean("syncedToHomeAssistant", false),
                            lastRunTimestamp = o.optLong("lastRunTimestamp", 0L)
                        )
                    )
                }
            }
        }.getOrDefault(defaultAutomations())
    }

    fun saveAutomations(list: List<PanelAutomation>) {
        val arr = JSONArray().apply {
            list.forEach { auto ->
                val actionsArr = JSONArray().apply {
                    auto.actions.forEach { a ->
                        put(
                            JSONObject().apply {
                                put("type", a.type.name)
                                put("targetEntityId", a.targetEntityId)
                                put("value", a.value)
                            }
                        )
                    }
                }
                put(
                    JSONObject().apply {
                        put("id", auto.id)
                        put("name", auto.name)
                        put("enabled", auto.enabled)
                        put("triggerType", auto.triggerType.name)
                        put("triggerTime", auto.triggerTime)
                        put("triggerEntityId", auto.triggerEntityId)
                        put("triggerState", auto.triggerState)
                        if (auto.conditionAfterHour != null) put("conditionAfterHour", auto.conditionAfterHour)
                        if (auto.conditionBeforeHour != null) put("conditionBeforeHour", auto.conditionBeforeHour)
                        put("actions", actionsArr)
                        put("syncedToHomeAssistant", auto.syncedToHomeAssistant)
                        put("lastRunTimestamp", auto.lastRunTimestamp)
                    }
                )
            }
        }
        prefs.edit().putString(KEY_AUTOMATIONS, arr.toString()).apply()
    }

    fun saveAlarmState(state: AlarmState, mode: HomeMode) {
        prefs.edit()
            .putString(KEY_ALARM_STATE, state.name)
            .putString(KEY_HOME_MODE, mode.name)
            .apply()
    }

    fun loadAlarmState(): AlarmState {
        val raw = prefs.getString(KEY_ALARM_STATE, null) ?: return AlarmState.DISARMED
        return runCatching { AlarmState.valueOf(raw) }.getOrDefault(AlarmState.DISARMED)
    }

    fun loadHomeMode(): HomeMode {
        val raw = prefs.getString(KEY_HOME_MODE, null) ?: return HomeMode.HOME
        return runCatching { HomeMode.valueOf(raw) }.getOrDefault(HomeMode.HOME)
    }

    companion object {
        private const val PREFS_NAME = "home_panel_prefs"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_AUTOMATIONS = "automations_json"
        private const val KEY_ALARM_STATE = "alarm_state"
        private const val KEY_HOME_MODE = "home_mode"

        fun defaultAutomations(): List<PanelAutomation> = listOf(
            PanelAutomation(
                id = "hp_alarm_eco",
                name = "Alarm: zgaś światła i obniż temperaturę",
                enabled = true,
                triggerType = TriggerType.ALARM_ARMED,
                actions = listOf(
                    AutomationAction(ActionType.ALL_LIGHTS_OFF),
                    AutomationAction(ActionType.SET_TEMPERATURE, targetEntityId = "", value = "18.0"),
                    AutomationAction(ActionType.CLOSE_COVERS)
                )
            ),
            PanelAutomation(
                id = "hp_night_save",
                name = "Nocne oszczędzanie energii",
                enabled = true,
                triggerType = TriggerType.TIME,
                triggerTime = "23:30",
                actions = listOf(
                    AutomationAction(ActionType.ALL_LIGHTS_OFF),
                    AutomationAction(ActionType.SET_TEMPERATURE, targetEntityId = "", value = "19.5")
                )
            ),
            PanelAutomation(
                id = "hp_presence_welcome",
                name = "Powitanie po wykryciu obecności wieczorem",
                enabled = false,
                triggerType = TriggerType.PRESENCE_DETECTED,
                conditionAfterHour = 18,
                conditionBeforeHour = 23,
                actions = listOf(
                    AutomationAction(
                        ActionType.LIGHT_ON,
                        targetEntityId = "light.salon_lampa_glowna",
                        value = "60"
                    )
                )
            )
        )
    }
}
