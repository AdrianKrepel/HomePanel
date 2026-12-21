package pl.homepanel.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.homepanel.app.data.AppSettings
import pl.homepanel.app.data.ConnectionStatus
import pl.homepanel.app.data.DashboardLayoutConfig
import pl.homepanel.app.data.DashboardWidgetConfig
import pl.homepanel.app.data.HaAuthMode
import pl.homepanel.app.data.HaDomain
import pl.homepanel.app.data.HaEntity
import pl.homepanel.app.data.SensorStatus
import pl.homepanel.app.data.TabletHealth
import pl.homepanel.app.remote.RemoteWebServer
import pl.homepanel.app.updater.UpdateState
import pl.homepanel.app.ui.components.GlassCard
import pl.homepanel.app.ui.theme.PanelColors
import java.util.Locale

@Composable
fun MoreSettingsScreen(
    settings: AppSettings,
    allEntities: Map<String, HaEntity>,
    tabletHealth: TabletHealth,
    connectionStatus: ConnectionStatus,
    connectionError: String?,
    sensorStatus: SensorStatus,
    updateState: UpdateState,
    onSaveSettings: (AppSettings) -> Unit,
    onUpdateAllowedEntities: (Set<String>) -> Unit,
    onLoginWithCredentials: (url: String, username: String, password: String, onResult: (Result<String>) -> Unit) -> Unit,
    onTestConnection: (url: String, token: String, onResult: (Result<String>) -> Unit) -> Unit,
    onCheckUpdate: (feedUrl: String) -> Unit,
    onInstallUpdate: () -> Unit,
    onOpenUnknownSources: () -> Unit,
    onEnterLayoutEditMode: () -> Unit,
    onRestoreWidget: (DashboardWidgetConfig) -> Unit,
    onResetDashboardLayout: () -> Unit,
    onLockAdmin: () -> Unit,
    onRequestCameraPermission: () -> Unit,
    onOpenHomeChooser: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onTestScreensaver: () -> Unit,
    modifier: Modifier = Modifier
) {
    var haUrl by remember(settings.haUrl) { mutableStateOf(settings.haUrl) }
    var haAuthMode by remember(settings.haAuthMode) { mutableStateOf(settings.haAuthMode) }
    var haUsername by remember(settings.haUsername) { mutableStateOf(settings.haUsername) }
    var haPassword by remember { mutableStateOf("") } // nigdy nie zapisywane w pamięci trwałej!
    var haToken by remember(settings.haToken) { mutableStateOf(settings.haToken) }
    var demoMode by remember(settings.demoMode) { mutableStateOf(settings.demoMode) }
    var testResultText by remember { mutableStateOf<String?>(null) }
    var showEntitySelector by remember { mutableStateOf(false) }

    var alarmPin by remember(settings.alarmPin) { mutableStateOf(settings.alarmPin) }
    var adminPin by remember(settings.adminPin) { mutableStateOf(settings.adminPin) }
    var alarmBeep by remember(settings.alarmBeepEnabled) { mutableStateOf(settings.alarmBeepEnabled) }
    var confirmNight by remember(settings.confirmNightMode) { mutableStateOf(settings.confirmNightMode) }
    var alarmDelay by remember(settings.alarmExitDelaySeconds) {
        mutableStateOf(settings.alarmExitDelaySeconds.toString())
    }
    var awayTemp by remember(settings.alarmAwayTemperature) {
        mutableStateOf(settings.alarmAwayTemperature.toString())
    }
    var nightTemp by remember(settings.alarmNightTemperature) {
        mutableStateOf(settings.alarmNightTemperature.toString())
    }
    var alarmOffLights by remember(settings.alarmTurnOffAllLights) {
        mutableStateOf(settings.alarmTurnOffAllLights)
    }
    var alarmCloseCovers by remember(settings.alarmCloseCovers) {
        mutableStateOf(settings.alarmCloseCovers)
    }
    var alarmEntityId by remember(settings.alarmEntityId) { mutableStateOf(settings.alarmEntityId) }
    var sosName by remember(settings.sosContactName) { mutableStateOf(settings.sosContactName) }
    var sosPhone by remember(settings.sosContactPhone) { mutableStateOf(settings.sosContactPhone) }

    var featuredCover by remember(settings.featuredCoverEntityId) {
        mutableStateOf(settings.featuredCoverEntityId)
    }
    var featuredDimmer by remember(settings.featuredDimmerEntityId) {
        mutableStateOf(settings.featuredDimmerEntityId)
    }
    var featuredScene by remember(settings.featuredSceneEntityId) {
        mutableStateOf(settings.featuredSceneEntityId)
    }
    var featuredWeather by remember(settings.featuredWeatherEntityId) {
        mutableStateOf(settings.featuredWeatherEntityId)
    }
    var indoorTempEntity by remember(settings.indoorTempEntityId) {
        mutableStateOf(settings.indoorTempEntityId)
    }
    var featuredCamera by remember(settings.featuredCameraEntityId) {
        mutableStateOf(settings.featuredCameraEntityId)
    }
    var doorbellEntity by remember(settings.doorbellEntityId) {
        mutableStateOf(settings.doorbellEntityId)
    }
    var publishBattery by remember(settings.publishBatteryToHa) {
        mutableStateOf(settings.publishBatteryToHa)
    }
    var nightClockMode by remember(settings.nightClockModeEnabled) {
        mutableStateOf(settings.nightClockModeEnabled)
    }

    var wakeProx by remember(settings.wakeWithProximity) { mutableStateOf(settings.wakeWithProximity) }
    var wakeLight by remember(settings.wakeWithLightSensor) { mutableStateOf(settings.wakeWithLightSensor) }
    var wakeCamera by remember(settings.wakeWithCameraMotion) { mutableStateOf(settings.wakeWithCameraMotion) }
    var wakeAccel by remember(settings.wakeWithAccelerometer) { mutableStateOf(settings.wakeWithAccelerometer) }
    var camSens by remember(settings.cameraSensitivity) { mutableFloatStateOf(settings.cameraSensitivity) }
    var screensaverSec by remember(settings.screensaverTimeoutSeconds) {
        mutableFloatStateOf(settings.screensaverTimeoutSeconds.toFloat())
    }
    var activeBrightness by remember(settings.activeBrightness) {
        mutableFloatStateOf(settings.activeBrightness)
    }
    var dimmedBrightness by remember(settings.dimmedBrightness) {
        mutableFloatStateOf(settings.dimmedBrightness)
    }

    var kioskImmersive by remember(settings.kioskImmersiveMode) { mutableStateOf(settings.kioskImmersiveMode) }
    var kioskBoot by remember(settings.kioskAutoStartOnBoot) { mutableStateOf(settings.kioskAutoStartOnBoot) }
    var kioskPinLock by remember(settings.kioskLockSettingsWithPin) {
        mutableStateOf(settings.kioskLockSettingsWithPin)
    }

    var webEnabled by remember(settings.remoteWebEnabled) { mutableStateOf(settings.remoteWebEnabled) }
    var webPort by remember(settings.remoteWebPort) { mutableStateOf(settings.remoteWebPort.toString()) }
    var webRequirePin by remember(settings.remoteWebRequirePin) {
        mutableStateOf(settings.remoteWebRequirePin)
    }
    val localIp = remember { RemoteWebServer.getLocalIpAddress() ?: "IP_TABLETU" }

    var updateEnabled by remember(settings.autoUpdateEnabled) {
        mutableStateOf(settings.autoUpdateEnabled)
    }
    var updateSilent by remember(settings.autoUpdateSilentIfDeviceOwner) {
        mutableStateOf(settings.autoUpdateSilentIfDeviceOwner)
    }
    var updateFeedUrl by remember(settings.autoUpdateFeedUrl) {
        mutableStateOf(settings.autoUpdateFeedUrl)
    }

    val saveAll = {
        onSaveSettings(
            settings.copy(
                haUrl = haUrl.trim(),
                haAuthMode = haAuthMode,
                haUsername = haUsername.trim(),
                haToken = haToken.trim(),
                demoMode = demoMode,
                alarmPin = alarmPin.ifBlank { "1234" },
                adminPin = adminPin.ifBlank { "1234" },
                alarmExitDelaySeconds = alarmDelay.toIntOrNull()?.coerceIn(0, 120) ?: 10,
                alarmBeepEnabled = alarmBeep,
                confirmNightMode = confirmNight,
                alarmAwayTemperature = awayTemp.replace(',', '.').toDoubleOrNull() ?: 18.0,
                alarmNightTemperature = nightTemp.replace(',', '.').toDoubleOrNull() ?: 19.5,
                alarmTurnOffAllLights = alarmOffLights,
                alarmCloseCovers = alarmCloseCovers,
                alarmEntityId = alarmEntityId.trim(),
                sosContactName = sosName.trim(),
                sosContactPhone = sosPhone.trim(),
                featuredCoverEntityId = featuredCover.trim(),
                featuredDimmerEntityId = featuredDimmer.trim(),
                featuredSceneEntityId = featuredScene.trim(),
                featuredWeatherEntityId = featuredWeather.trim(),
                indoorTempEntityId = indoorTempEntity.trim(),
                featuredCameraEntityId = featuredCamera.trim(),
                doorbellEntityId = doorbellEntity.trim(),
                publishBatteryToHa = publishBattery,
                wakeWithProximity = wakeProx,
                wakeWithLightSensor = wakeLight,
                wakeWithCameraMotion = wakeCamera,
                wakeWithAccelerometer = wakeAccel,
                cameraSensitivity = camSens,
                screensaverTimeoutSeconds = screensaverSec.toInt(),
                nightClockModeEnabled = nightClockMode,
                activeBrightness = activeBrightness,
                dimmedBrightness = dimmedBrightness,
                kioskImmersiveMode = kioskImmersive,
                kioskAutoStartOnBoot = kioskBoot,
                kioskLockSettingsWithPin = kioskPinLock,
                remoteWebEnabled = webEnabled,
                remoteWebPort = webPort.toIntOrNull()?.coerceIn(1024, 65535) ?: 8080,
                remoteWebRequirePin = webRequirePin,
                autoUpdateEnabled = updateEnabled,
                autoUpdateSilentIfDeviceOwner = updateSilent,
                autoUpdateFeedUrl = updateFeedUrl.trim()
            )
        )
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Pasek nagłówkowy z przyciskiem Zapisz
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Ustawienia panelu, Home Assistant i czujników",
                    color = PanelColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    "Status HA: ${connectionStatus.label}" +
                        if (!connectionError.isNullOrBlank()) " — $connectionError" else "",
                    color = when (connectionStatus) {
                        ConnectionStatus.CONNECTED -> PanelColors.Success
                        ConnectionStatus.DEMO -> PanelColors.AmberAccent
                        ConnectionStatus.ERROR -> PanelColors.Danger
                        else -> PanelColors.TextSecondary
                    },
                    fontSize = 12.sp
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onLockAdmin,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Zablokuj")
                }
                Button(
                    onClick = saveAll,
                    colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Zapisz ustawienia", color = Color.Black, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // Dwie kolumny przewijane dla wygodnej konfiguracji na tablecie 10"
        Row(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // LEWA KOLUMNA: Home Assistant + Alarm + Encje na pulpicie
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingsSection(title = "Połączenie Home Assistant", icon = Icons.Outlined.Router) {
                    ToggleRow("Tryb demo (bez połączenia z HA)", demoMode) { demoMode = it }
                    OutlinedTextField(
                        value = haUrl,
                        onValueChange = { haUrl = it },
                        label = { Text("Adres URL Home Assistant") },
                        placeholder = { Text("http://192.168.1.50:8123") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    // Przełącznik sposobu logowania: Login i hasło / Token dostępu
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x8814171D))
                            .border(1.dp, PanelColors.CardBorder, RoundedCornerShape(12.dp))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        HaAuthMode.entries.forEach { mode ->
                            val selected = haAuthMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) PanelColors.AmberAccent else Color.Transparent)
                                    .clickable { haAuthMode = mode }
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    color = if (selected) Color.Black else PanelColors.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                )
                            }
                        }
                    }

                    if (haAuthMode == HaAuthMode.LOGIN_PASSWORD) {
                        OutlinedTextField(
                            value = haUsername,
                            onValueChange = { haUsername = it },
                            label = { Text("Login Home Assistant") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = haPassword,
                            onValueChange = { haPassword = it },
                            label = { Text("Hasło Home Assistant") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                testResultText = "Logowanie do Home Assistant..."
                                onLoginWithCredentials(haUrl, haUsername, haPassword) { res ->
                                    testResultText = res.fold(
                                        onSuccess = { "OK: $it" },
                                        onFailure = { "Błąd: ${it.message}" }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Zaloguj i połącz z HA", color = Color.Black, fontWeight = FontWeight.SemiBold)
                        }
                    } else {
                        OutlinedTextField(
                            value = haToken,
                            onValueChange = { haToken = it },
                            label = { Text("Long-Lived Access Token") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = {
                                    testResultText = "Testowanie..."
                                    onTestConnection(haUrl, haToken) { res ->
                                        testResultText = res.fold(
                                            onSuccess = { "OK: $it" },
                                            onFailure = { "Błąd: ${it.message}" }
                                        )
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Testuj połączenie")
                            }
                            Button(
                                onClick = {
                                    demoMode = false
                                    saveAll()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Połącz z HA", color = Color.Black)
                            }
                        }
                    }

                    testResultText?.let {
                        Text(
                            it,
                            color = if (it.startsWith("OK")) PanelColors.Success else PanelColors.AmberAccent,
                            fontSize = 12.sp
                        )
                    }
                }

                // Sekcja wyboru dostępnych encji (tylko administrator)
                SettingsSection(title = "Dostępne encje na panelu (Administrator)", icon = Icons.Outlined.Checklist) {
                    val countInfo = if (settings.allowedEntityIds.isEmpty()) {
                        "Aktualnie widoczne: wszystkie encje (${allEntities.size})"
                    } else {
                        "Aktualnie wybrane: ${settings.allowedEntityIds.size} z ${allEntities.size} encji"
                    }
                    Text(countInfo, color = PanelColors.TextSecondary, fontSize = 12.sp)
                    Button(
                        onClick = { showEntitySelector = true },
                        colors = ButtonDefaults.buttonColors(containerColor = PanelColors.VioletStart),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Checklist, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Wybierz dostępne encje", color = Color.White)
                    }
                }

                // Sekcja edycji wyglądu pulpitu i widgetów (tylko administrator)
                SettingsSection(title = "Wygląd pulpitu i widgety (Administrator)", icon = Icons.Outlined.DashboardCustomize) {
                    val hiddenWidgets = settings.dashboardLayout.widgets.filter { !it.visible }
                    Text(
                        text = "Układ: kolumny ${(settings.dashboardLayout.col1Weight * 100).toInt()}% / " +
                            "${(settings.dashboardLayout.col2Weight * 100).toInt()}% / " +
                            "${(settings.dashboardLayout.col3Weight * 100).toInt()}% • " +
                            "odstęp ${settings.dashboardLayout.cardGapDp} dp • " +
                            "rogi ${settings.dashboardLayout.cardCornerDp} dp",
                        color = PanelColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onEnterLayoutEditMode,
                            colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent),
                            modifier = Modifier.weight(1.3f)
                        ) {
                            Icon(Icons.Outlined.DashboardCustomize, null, tint = Color.Black, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Edytuj pulpit na żywo", color = Color.Black, fontWeight = FontWeight.SemiBold)
                        }
                        OutlinedButton(
                            onClick = onResetDashboardLayout,
                            modifier = Modifier.weight(0.7f)
                        ) {
                            Text("Reset")
                        }
                    }
                    if (hiddenWidgets.isNotEmpty()) {
                        Text("Ukryte widgety (kliknij, aby przywrócić):", color = PanelColors.AmberAccent, fontSize = 11.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            hiddenWidgets.forEach { hw ->
                                OutlinedButton(onClick = { onRestoreWidget(hw) }) {
                                    Text("+ ${hw.title.ifBlank { DashboardLayoutConfig.defaultLabel(hw.id) }}", fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }

                SettingsSection(title = "Funkcja Alarmu, PIN-y i bezpieczeństwo", icon = Icons.Outlined.Shield) {
                    if (alarmPin == "1234" || adminPin == "1234") {
                        Text(
                            "⚠ Zalecane: zmień domyślny PIN 1234 na własny!",
                            color = PanelColors.Danger,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = alarmPin,
                            onValueChange = { alarmPin = it.filter { c -> c.isDigit() }.take(8) },
                            label = { Text("PIN alarmu") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = adminPin,
                            onValueChange = { adminPin = it.filter { c -> c.isDigit() }.take(8) },
                            label = { Text("PIN administratora (Więcej / WWW)") },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = alarmDelay,
                        onValueChange = { alarmDelay = it.filter { c -> c.isDigit() } },
                        label = { Text("Opóźnienie wyjścia (s)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ToggleRow("Dźwięk odliczania wyjścia (beep)", alarmBeep) { alarmBeep = it }
                    ToggleRow("Potwierdzenie przed włączeniem trybu Noc", confirmNight) { confirmNight = it }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = awayTemp,
                            onValueChange = { awayTemp = it },
                            label = { Text("Temp. Poza domem (°C)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = nightTemp,
                            onValueChange = { nightTemp = it },
                            label = { Text("Temp. Noc (°C)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ToggleRow("Wyłącz wszystkie światła po alarmie", alarmOffLights) { alarmOffLights = it }
                    ToggleRow("Zamknij rolety po uzbrojeniu (Poza domem)", alarmCloseCovers) { alarmCloseCovers = it }
                    OutlinedTextField(
                        value = alarmEntityId,
                        onValueChange = { alarmEntityId = it },
                        label = { Text("Encja centrali HA (opcjonalnie)") },
                        placeholder = { Text("alarm_control_panel.dom") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = sosName,
                            onValueChange = { sosName = it },
                            label = { Text("Kontakt SOS") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = sosPhone,
                            onValueChange = { sosPhone = it },
                            label = { Text("Telefon SOS") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                SettingsSection(title = "Encje na głównym pulpicie", icon = Icons.Outlined.Home) {
                    OutlinedTextField(
                        value = featuredCover,
                        onValueChange = { featuredCover = it },
                        label = { Text("Karta zasłon (cover.*)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = featuredDimmer,
                        onValueChange = { featuredDimmer = it },
                        label = { Text("Karta ściemniacza (light.*)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = featuredScene,
                        onValueChange = { featuredScene = it },
                        label = { Text("Ulubiona scena (scene.*)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = featuredWeather,
                        onValueChange = { featuredWeather = it },
                        label = { Text("Pogoda (weather.*)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = indoorTempEntity,
                        onValueChange = { indoorTempEntity = it },
                        label = { Text("Czujnik temp. w domu (sensor.*)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = featuredCamera,
                        onValueChange = { featuredCamera = it },
                        label = { Text("Kamera przy wejściu (camera.*)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = doorbellEntity,
                        onValueChange = { doorbellEntity = it },
                        label = { Text("Czujnik dzwonka (auto-podgląd kamery)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // PRAWA KOLUMNA: Czujniki obecności + Tryb kiosku / Domyślny pulpit
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingsSection(title = "Czujniki obecności i wybudzanie ekranu", icon = Icons.Outlined.Sensors) {
                    Text(
                        text = buildString {
                            append("Sprzęt w tym tablecie: ")
                            append("Zbliżeniowy: ${if (sensorStatus.hasProximitySensor) "TAK" else "NIE"} • ")
                            append("Światła: ${if (sensorStatus.hasLightSensor) "TAK" else "NIE"} • ")
                            append("Akcelerometr: ${if (sensorStatus.hasAccelerometer) "TAK" else "NIE"} • ")
                            append("Kamera przód: ${if (sensorStatus.hasFrontCamera) "TAK" else "NIE"}")
                        },
                        color = PanelColors.TextSecondary,
                        fontSize = 12.sp
                    )

                    ToggleRow(
                        "Wybudzaj czujnikiem zbliżeniowym (machnięcie ręką)",
                        wakeProx,
                        enabled = sensorStatus.hasProximitySensor
                    ) { wakeProx = it }

                    ToggleRow(
                        "Wybudzaj zmianą oświetlenia (cień / zapalenie lampy)",
                        wakeLight,
                        enabled = sensorStatus.hasLightSensor
                    ) { wakeLight = it }

                    ToggleRow("Wybudzaj dotknięciem obudowy (akcelerometr)", wakeAccel, enabled = sensorStatus.hasAccelerometer) { wakeAccel = it }
                    ToggleRow("Nocny przygaszony zegar bursztynowy (22:00–06:00)", nightClockMode) { nightClockMode = it }
                    ToggleRow("Wysyłaj baterię i temp. tabletu do HA (co 5 min)", publishBattery) { publishBattery = it }
                    Text(
                        "Zdrowie tabletu: Bateria ${tabletHealth.batteryPercent}% " +
                            "${if (tabletHealth.isCharging) "(ładowanie)" else ""} • " +
                            "${String.format(Locale.US, "%.1f", tabletHealth.temperatureCelsius)}°C • " +
                            "Wi-Fi: ${tabletHealth.wifiSsid}${tabletHealth.wifiRssiDbm?.let { " ($it dBm)" } ?: ""}",
                        color = PanelColors.Info,
                        fontSize = 11.sp
                    )

                    ToggleRow(
                        "Wybudzaj ruchem przed przednią kamerą",
                        wakeCamera,
                        enabled = sensorStatus.hasFrontCamera
                    ) {
                        wakeCamera = it
                        if (it && !sensorStatus.cameraPermissionGranted) {
                            onRequestCameraPermission()
                        }
                    }

                    if (sensorStatus.hasFrontCamera && !sensorStatus.cameraPermissionGranted) {
                        OutlinedButton(
                            onClick = onRequestCameraPermission,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Przyznaj uprawnienie do kamery")
                        }
                    }

                    if (wakeCamera) {
                        Text(
                            "Czułość kamery (niżej = bardziej czuła): ${camSens.toInt()}",
                            color = PanelColors.TextSecondary,
                            fontSize = 12.sp
                        )
                        Slider(
                            value = camSens,
                            onValueChange = { camSens = it },
                            valueRange = 6f..45f,
                            colors = SliderDefaults.colors(
                                thumbColor = PanelColors.AmberAccent,
                                activeTrackColor = PanelColors.AmberAccent
                            )
                        )
                    }

                    Text(
                        "Przyciemnij ekran po bezczynności: ${screensaverSec.toInt()} s",
                        color = PanelColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Slider(
                        value = screensaverSec,
                        onValueChange = { screensaverSec = it },
                        valueRange = 15f..600f,
                        colors = SliderDefaults.colors(
                            thumbColor = PanelColors.AmberAccent,
                            activeTrackColor = PanelColors.AmberAccent
                        )
                    )

                    Text(
                        "Jasność aktywna: ${(activeBrightness * 100).toInt()}%  •  Wygaszona: ${String.format(Locale.US, "%.0f", dimmedBrightness * 100)}%",
                        color = PanelColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Slider(
                            value = activeBrightness,
                            onValueChange = { activeBrightness = it },
                            valueRange = 0.2f..1.0f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.White,
                                activeTrackColor = PanelColors.AmberAccent
                            )
                        )
                        Slider(
                            value = dimmedBrightness,
                            onValueChange = { dimmedBrightness = it },
                            valueRange = 0.01f..0.2f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = Color.Gray,
                                activeTrackColor = PanelColors.Info
                            )
                        )
                    }

                    OutlinedButton(
                        onClick = onTestScreensaver,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Przetestuj wygaszacz i wybudzenie czujnikiem")
                    }
                }

                SettingsSection(title = "Domyślny pulpit i tryb kiosku (Android 10)", icon = Icons.Outlined.Lock) {
                    ToggleRow("Tryb pełnoekranowy (ukryj pasek stanu i nawigacji)", kioskImmersive) {
                        kioskImmersive = it
                    }
                    ToggleRow("Auto-uruchamianie po włączeniu tabletu", kioskBoot) {
                        kioskBoot = it
                    }
                    ToggleRow("Wymagaj kodu PIN przy wejściu do „Więcej”", kioskPinLock) {
                        kioskPinLock = it
                    }

                    Button(
                        onClick = onOpenHomeChooser,
                        colors = ButtonDefaults.buttonColors(containerColor = PanelColors.VioletStart),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Home, null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Ustaw HomePanel jako domyślny pulpit", color = Color.White)
                    }

                    OutlinedButton(
                        onClick = onOpenAndroidSettings,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Outlined.Settings, null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Otwórz ustawienia Android")
                    }

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x55292D36))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            "Pełne zablokowanie aplikacji (opcjonalnie przez ADB):",
                            color = PanelColors.AmberAccent,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            "adb shell dpm set-device-owner pl.homepanel.app/.kiosk.HomePanelDeviceAdminReceiver",
                            color = PanelColors.TextSecondary,
                            fontSize = 11.sp
                        )
                    }
                }

                SettingsSection(title = "Zdalny dostęp przez panel WWW", icon = Icons.Outlined.Router) {
                    ToggleRow("Włącz zdalny panel WWW (w sieci lokalnej / VPN)", webEnabled) {
                        webEnabled = it
                    }
                    ToggleRow("Wymagaj kodu PIN przy logowaniu przez WWW", webRequirePin) {
                        webRequirePin = it
                    }
                    OutlinedTextField(
                        value = webPort,
                        onValueChange = { webPort = it.filter { c -> c.isDigit() }.take(5) },
                        label = { Text("Port serwera WWW") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x55292D36))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (webEnabled) "Otwórz w przeglądarce (telefon / komputer):" else "Serwer WWW jest wyłączony",
                            color = if (webEnabled) PanelColors.Success else PanelColors.TextMuted,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium
                        )
                        if (webEnabled) {
                            Text(
                                text = "http://$localIp:${webPort.toIntOrNull() ?: 8080}",
                                color = PanelColors.AmberAccent,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Dostępne tryby: interaktywny panel sterowania ORAZ podgląd ekranu tabletu na żywo z klikaniem.",
                                color = PanelColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                SettingsSection(title = "Aktualizacje aplikacji (Auto-Updater)", icon = Icons.Outlined.SystemUpdate) {
                    Text(
                        text = "Zainstalowana wersja: v${updateState.currentVersionName} (kod ${updateState.currentVersionCode}) • " +
                            "Device Owner (cicha aktualizacja): ${if (updateState.isDeviceOwner) "TAK" else "NIE"}",
                        color = PanelColors.TextSecondary,
                        fontSize = 12.sp
                    )
                    ToggleRow("Automatycznie sprawdzaj aktualizacje w tle", updateEnabled) {
                        updateEnabled = it
                    }
                    ToggleRow("Cicha instalacja bez klikania (wymaga Device Owner)", updateSilent) {
                        updateSilent = it
                    }
                    OutlinedTextField(
                        value = updateFeedUrl,
                        onValueChange = { updateFeedUrl = it },
                        label = { Text("URL version.json lub repo GitHub (user/repo)") },
                        placeholder = { Text("jan/HomePanel lub http://192.168.1.50:8123/local/version.json") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        text = updateState.statusMessage,
                        color = when {
                            updateState.lastError != null -> PanelColors.Danger
                            updateState.availableUpdate != null -> PanelColors.AmberAccent
                            else -> PanelColors.Success
                        },
                        fontSize = 12.sp
                    )
                    if (updateState.downloading) {
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgress / 100f },
                            modifier = Modifier.fillMaxWidth(),
                            color = PanelColors.AmberAccent,
                            trackColor = Color(0x33FFFFFF)
                        )
                    }
                    if (!updateState.isDeviceOwner && !updateState.canRequestPackageInstalls) {
                        OutlinedButton(
                            onClick = onOpenUnknownSources,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Zezwól na instalację nieznanych aplikacji (Android 10)")
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onCheckUpdate(updateFeedUrl) },
                            enabled = !updateState.checking && !updateState.downloading,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Sprawdź teraz")
                        }
                        Button(
                            onClick = onInstallUpdate,
                            enabled = updateState.availableUpdate != null && !updateState.downloading,
                            colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Pobierz i zainstaluj", color = Color.Black, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }
    }

    if (showEntitySelector) {
        EntitySelectorDialog(
            allEntities = allEntities,
            currentAllowed = settings.allowedEntityIds,
            onDismiss = { showEntitySelector = false },
            onSave = { selected ->
                onUpdateAllowedEntities(selected)
                showEntitySelector = false
            }
        )
    }
}

@Composable
private fun EntitySelectorDialog(
    allEntities: Map<String, HaEntity>,
    currentAllowed: Set<String>,
    onDismiss: () -> Unit,
    onSave: (Set<String>) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var filterDomain by remember { mutableStateOf<HaDomain?>(null) }

    // Jeśli currentAllowed było puste (= wszystkie), zaznacz wszystkie jako punkt wyjścia
    val selected = remember {
        mutableStateListOf<String>().apply {
            if (currentAllowed.isEmpty()) addAll(allEntities.keys)
            else addAll(currentAllowed)
        }
    }

    val domains = listOf(
        null to "Wszystkie",
        HaDomain.LIGHT to "Światła",
        HaDomain.SWITCH to "Przełączniki",
        HaDomain.COVER to "Rolety",
        HaDomain.CLIMATE to "Ogrzewanie",
        HaDomain.SCENE to "Sceny",
        HaDomain.SENSOR to "Czujniki",
        HaDomain.BINARY_SENSOR to "Binarne",
        HaDomain.WEATHER to "Pogoda",
        HaDomain.ALARM to "Alarm"
    )

    val filteredList = remember(allEntities, search, filterDomain) {
        val q = search.trim().lowercase()
        allEntities.values
            .filter { filterDomain == null || it.domain == filterDomain }
            .filter {
                q.isEmpty() ||
                    it.friendlyName.lowercase().contains(q) ||
                    it.entityId.lowercase().contains(q)
            }
            .sortedBy { it.friendlyName }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1D24),
        title = {
            Column {
                Text(
                    "Wybierz dostępne encje (Administrator)",
                    color = PanelColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    "Zaznaczone: ${selected.size} / ${allEntities.size}",
                    color = PanelColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    label = { Text("Szukaj nazwy lub entity_id") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(domains) { (dom, label) ->
                        val active = filterDomain == dom
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (active) PanelColors.AmberAccent else Color(0xFF282C36))
                                .clickable { filterDomain = dom }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                label,
                                color = if (active) Color.Black else PanelColors.TextPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            filteredList.forEach { e ->
                                if (!selected.contains(e.entityId)) selected.add(e.entityId)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Zaznacz widoczne", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val ids = filteredList.map { it.entityId }.toSet()
                            selected.removeAll(ids)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Odznacz widoczne", fontSize = 11.sp)
                    }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(filteredList, key = { it.entityId }) { entity ->
                        val isChecked = selected.contains(entity.entityId)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x66272B35))
                                .clickable {
                                    if (isChecked) selected.remove(entity.entityId)
                                    else selected.add(entity.entityId)
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = isChecked,
                                onCheckedChange = { checked ->
                                    if (checked) {
                                        if (!selected.contains(entity.entityId)) selected.add(entity.entityId)
                                    } else {
                                        selected.remove(entity.entityId)
                                    }
                                },
                                colors = CheckboxDefaults.colors(
                                    checkedColor = PanelColors.AmberAccent,
                                    checkmarkColor = Color.Black
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    entity.friendlyName,
                                    color = PanelColors.TextPrimary,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    entity.entityId,
                                    color = PanelColors.TextMuted,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val resultSet = if (selected.size == allEntities.size) emptySet() else selected.toSet()
                    onSave(resultSet)
                },
                colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent)
            ) {
                Text("Zapisz wybór", color = Color.Black, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj", color = PanelColors.TextSecondary)
            }
        }
    )
}

@Composable
private fun SettingsSection(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    GlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, tint = PanelColors.AmberAccent)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title,
                    color = PanelColors.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            content()
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = if (enabled) PanelColors.TextPrimary else PanelColors.TextMuted,
            fontSize = 13.sp,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = PanelColors.AmberAccent
            )
        )
    }
}
