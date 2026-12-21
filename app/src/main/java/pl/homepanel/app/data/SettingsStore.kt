package pl.homepanel.app.data

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest

class SettingsStore(context: Context) {

    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Tajne dane (tokeny HA, PIN-y) przechowywane w EncryptedSharedPreferences (Android Keystore)
    private val securePrefs: SharedPreferences = createSecurePrefs(context)

    private fun createSecurePrefs(context: Context): SharedPreferences {
        return runCatching {
            val masterKey = MasterKey.Builder(context)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                context,
                SECURE_PREFS_NAME,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse { e ->
            Log.w(TAG, "Brak wsparcia EncryptedSharedPreferences — używam trybu awaryjnego: ${e.message}")
            context.getSharedPreferences("${SECURE_PREFS_NAME}_fallback", Context.MODE_PRIVATE)
        }
    }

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

            // Bezpieczna migracja ze starszej wersji (gdy sekrety były w zwykłym JSON)
            val legacyToken = obj.optString("haToken", "")
            val legacyRefresh = obj.optString("haRefreshToken", "")
            val legacyAlarmPin = obj.optString("alarmPin", "")
            val haToken = securePrefs.getString(KEY_HA_TOKEN, null) ?: legacyToken
            val haRefreshToken = securePrefs.getString(KEY_HA_REFRESH_TOKEN, null) ?: legacyRefresh
            val alarmPin = securePrefs.getString(KEY_ALARM_PIN, null)
                ?: legacyAlarmPin.ifBlank { "1234" }
            val adminPin = securePrefs.getString(KEY_ADMIN_PIN, null) ?: alarmPin

            if (legacyToken.isNotBlank() || legacyRefresh.isNotBlank() ||
                legacyAlarmPin.isNotBlank() || obj.has("haPassword")
            ) {
                saveSecrets(haToken, haRefreshToken, alarmPin, adminPin)
                obj.remove("haPassword")
                obj.remove("haToken")
                obj.remove("haRefreshToken")
                obj.remove("alarmPin")
                prefs.edit().putString(KEY_SETTINGS, obj.toString()).apply()
            }

            AppSettings(
                haUrl = obj.optString("haUrl", "http://homeassistant.local:8123"),
                haAuthMode = authMode,
                haUsername = obj.optString("haUsername", ""),
                haToken = haToken,
                haRefreshToken = haRefreshToken,
                allowedEntityIds = allowedEntityIds,
                demoMode = obj.optBoolean("demoMode", true),
                alarmPin = alarmPin,
                adminPin = adminPin,
                alarmExitDelaySeconds = obj.optInt("alarmExitDelaySeconds", 10),
                alarmBeepEnabled = obj.optBoolean("alarmBeepEnabled", true),
                confirmNightMode = obj.optBoolean("confirmNightMode", true),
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
                featuredCameraEntityId = obj.optString("featuredCameraEntityId", "camera.wejscie"),
                doorbellEntityId = obj.optString("doorbellEntityId", "binary_sensor.dzwonek"),
                publishBatteryToHa = obj.optBoolean("publishBatteryToHa", true),
                kioskImmersiveMode = obj.optBoolean("kioskImmersiveMode", true),
                kioskAutoStartOnBoot = obj.optBoolean("kioskAutoStartOnBoot", true),
                kioskLockSettingsWithPin = obj.optBoolean("kioskLockSettingsWithPin", true),
                screensaverTimeoutSeconds = obj.optInt("screensaverTimeoutSeconds", 60),
                nightClockModeEnabled = obj.optBoolean("nightClockModeEnabled", true),
                dimmedBrightness = obj.optDouble("dimmedBrightness", 0.02).toFloat(),
                activeBrightness = obj.optDouble("activeBrightness", 0.90).toFloat(),
                wakeWithProximity = obj.optBoolean("wakeWithProximity", true),
                wakeWithLightSensor = obj.optBoolean("wakeWithLightSensor", true),
                wakeWithCameraMotion = obj.optBoolean("wakeWithCameraMotion", false),
                wakeWithAccelerometer = obj.optBoolean("wakeWithAccelerometer", false),
                cameraSensitivity = obj.optDouble("cameraSensitivity", 18.0).toFloat(),
                sosContactName = obj.optString("sosContactName", "Domownik / Ochrona"),
                sosContactPhone = obj.optString("sosContactPhone", "112"),
                remoteWebEnabled = obj.optBoolean("remoteWebEnabled", false),
                remoteWebPort = obj.optInt("remoteWebPort", 8080),
                remoteWebRequirePin = obj.optBoolean("remoteWebRequirePin", true),
                autoUpdateEnabled = obj.optBoolean("autoUpdateEnabled", true),
                autoUpdateSilentIfDeviceOwner = obj.optBoolean("autoUpdateSilentIfDeviceOwner", true),
                autoUpdateFeedUrl = obj.optString("autoUpdateFeedUrl", ""),
                autoUpdateIntervalHours = obj.optInt("autoUpdateIntervalHours", 6),
                dashboardLayout = parseDashboardLayout(obj.optJSONObject("dashboardLayout")),
                customModes = customModes
            )
        }.getOrDefault(AppSettings())
    }

    private fun saveSecrets(haToken: String, haRefreshToken: String, alarmPin: String, adminPin: String) {
        securePrefs.edit()
            .putString(KEY_HA_TOKEN, haToken.trim())
            .putString(KEY_HA_REFRESH_TOKEN, haRefreshToken.trim())
            .putString(KEY_ALARM_PIN, alarmPin.ifBlank { "1234" })
            .putString(KEY_ADMIN_PIN, adminPin.ifBlank { "1234" })
            .apply()
    }

    fun saveSettings(settings: AppSettings) {
        saveSecrets(settings.haToken, settings.haRefreshToken, settings.alarmPin, settings.adminPin)
        val obj = buildPublicSettingsJson(settings)
        prefs.edit().putString(KEY_SETTINGS, obj.toString()).apply()
    }

    private fun buildPublicSettingsJson(settings: AppSettings): JSONObject {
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
        // Uwaga: brak sekretów (haPassword / haToken / haRefreshToken / PIN-y) w jawnym JSON!
        return JSONObject().apply {
            put("haUrl", settings.haUrl.trim().trimEnd('/'))
            put("haAuthMode", settings.haAuthMode.name)
            put("haUsername", settings.haUsername)
            put("allowedEntityIds", allowedArr)
            put("demoMode", settings.demoMode)
            put("alarmExitDelaySeconds", settings.alarmExitDelaySeconds)
            put("alarmBeepEnabled", settings.alarmBeepEnabled)
            put("confirmNightMode", settings.confirmNightMode)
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
            put("featuredCameraEntityId", settings.featuredCameraEntityId)
            put("doorbellEntityId", settings.doorbellEntityId)
            put("publishBatteryToHa", settings.publishBatteryToHa)
            put("kioskImmersiveMode", settings.kioskImmersiveMode)
            put("kioskAutoStartOnBoot", settings.kioskAutoStartOnBoot)
            put("kioskLockSettingsWithPin", settings.kioskLockSettingsWithPin)
            put("screensaverTimeoutSeconds", settings.screensaverTimeoutSeconds)
            put("nightClockModeEnabled", settings.nightClockModeEnabled)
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
            put("dashboardLayout", serializeDashboardLayout(settings.dashboardLayout))
            put("customModes", modesArr)
        }
    }

    /**
     * Eksportuje konfigurację panelu (bez tajnych tokenów i PIN-ów!) jako JSON do kopii zapasowej.
     */
    fun exportBackupJson(settings: AppSettings, automations: List<PanelAutomation>): JSONObject {
        return JSONObject().apply {
            put("format", "homepanel_backup_v1")
            put("exportedAt", System.currentTimeMillis())
            put("settings", buildPublicSettingsJson(settings))
            put("automations", serializeAutomations(automations))
        }
    }

    /**
     * Importuje konfigurację z pliku kopii zapasowej (zachowując obecne tokeny i PIN-y).
     */
    fun importBackupJson(current: AppSettings, backup: JSONObject): Pair<AppSettings, List<PanelAutomation>?> {
        val sObj = backup.optJSONObject("settings") ?: error("Brak sekcji 'settings' w kopii zapasowej.")
        val tempPref = buildPublicSettingsJson(current)
        val keys = sObj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            if (k !in setOf("haToken", "haRefreshToken", "haPassword", "alarmPin", "adminPin")) {
                tempPref.put(k, sObj.opt(k))
            }
        }
        prefs.edit().putString(KEY_SETTINGS, tempPref.toString()).apply()
        val restoredSettings = loadSettings().copy(
            haToken = current.haToken,
            haRefreshToken = current.haRefreshToken,
            alarmPin = current.alarmPin,
            adminPin = current.adminPin
        )
        val autosArr = backup.optJSONArray("automations")
        val restoredAutos = autosArr?.let { parseAutomations(it) }
        if (restoredAutos != null) {
            saveAutomations(restoredAutos)
        }
        return restoredSettings to restoredAutos
    }

    fun loadAutomations(): List<PanelAutomation> {
        val raw = prefs.getString(KEY_AUTOMATIONS, null) ?: return defaultAutomations()
        return runCatching {
            parseAutomations(JSONArray(raw))
        }.getOrDefault(defaultAutomations())
    }

    private fun parseAutomations(arr: JSONArray): List<PanelAutomation> = buildList {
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

    private fun serializeAutomations(list: List<PanelAutomation>): JSONArray = JSONArray().apply {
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

    fun saveAutomations(list: List<PanelAutomation>) {
        prefs.edit().putString(KEY_AUTOMATIONS, serializeAutomations(list).toString()).apply()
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
        private const val TAG = "SettingsStore"
        private const val PREFS_NAME = "home_panel_prefs"
        private const val SECURE_PREFS_NAME = "home_panel_secure_prefs"
        private const val KEY_SETTINGS = "settings_json"
        private const val KEY_AUTOMATIONS = "automations_json"
        private const val KEY_ALARM_STATE = "alarm_state"
        private const val KEY_HOME_MODE = "home_mode"
        private const val KEY_HA_TOKEN = "ha_token"
        private const val KEY_HA_REFRESH_TOKEN = "ha_refresh_token"
        private const val KEY_ALARM_PIN = "alarm_pin"
        private const val KEY_ADMIN_PIN = "admin_pin"

        /**
         * Porównanie PIN-ów w stałym czasie (ochrona przed atakami timingowymi).
         */
        fun constantTimeEquals(a: String, b: String): Boolean {
            return MessageDigest.isEqual(
                a.toByteArray(Charsets.UTF_8),
                b.toByteArray(Charsets.UTF_8)
            )
        }

        fun serializeDashboardLayout(layout: DashboardLayoutConfig): JSONObject {
            val wArr = JSONArray().apply {
                layout.widgets.forEach { w ->
                    put(
                        JSONObject().apply {
                            put("id", w.id)
                            put("title", w.title)
                            put("subtitle", w.subtitle)
                            put("entityId", w.entityId)
                            put("column", w.column.coerceIn(0, 2))
                            put("order", w.order)
                            put("sizeWeight", w.sizeWeight.toDouble())
                            put("contentScale", w.contentScale.toDouble())
                            put("visible", w.visible)
                        }
                    )
                }
            }
            return JSONObject().apply {
                put("col1Weight", layout.col1Weight.toDouble())
                put("col2Weight", layout.col2Weight.toDouble())
                put("col3Weight", layout.col3Weight.toDouble())
                put("cardGapDp", layout.cardGapDp)
                put("cardCornerDp", layout.cardCornerDp)
                put("widgets", wArr)
            }
        }

        fun parseDashboardLayout(obj: JSONObject?): DashboardLayoutConfig {
            if (obj == null) return DashboardLayoutConfig()
            val defaults = DashboardLayoutConfig.defaultWidgets().associateBy { it.id }
            val parsedMap = LinkedHashMap<String, DashboardWidgetConfig>()
            val arr = obj.optJSONArray("widgets")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id").takeIf { it in defaults } ?: continue
                    val d = defaults.getValue(id)
                    parsedMap[id] = DashboardWidgetConfig(
                        id = id,
                        title = o.optString("title", d.title),
                        subtitle = o.optString("subtitle", d.subtitle),
                        entityId = o.optString("entityId", d.entityId),
                        column = o.optInt("column", d.column).coerceIn(0, 2),
                        order = o.optInt("order", d.order),
                        sizeWeight = o.optDouble("sizeWeight", d.sizeWeight.toDouble()).toFloat().coerceIn(0.3f, 2.5f),
                        contentScale = o.optDouble("contentScale", d.contentScale.toDouble()).toFloat().coerceIn(0.75f, 1.45f),
                        visible = o.optBoolean("visible", d.visible)
                    )
                }
            }
            defaults.forEach { (id, def) ->
                if (id !in parsedMap) parsedMap[id] = def
            }
            return DashboardLayoutConfig(
                col1Weight = obj.optDouble("col1Weight", 0.32).toFloat().coerceIn(0.18f, 0.55f),
                col2Weight = obj.optDouble("col2Weight", 0.31).toFloat().coerceIn(0.18f, 0.55f),
                col3Weight = obj.optDouble("col3Weight", 0.37).toFloat().coerceIn(0.18f, 0.55f),
                cardGapDp = obj.optInt("cardGapDp", 14).coerceIn(6, 28),
                cardCornerDp = obj.optInt("cardCornerDp", 22).coerceIn(8, 32),
                widgets = parsedMap.values.toList()
            )
        }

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
