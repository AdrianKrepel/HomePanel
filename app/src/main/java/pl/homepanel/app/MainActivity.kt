package pl.homepanel.app

import android.Manifest
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.View
import android.view.WindowManager
import java.io.ByteArrayOutputStream
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import pl.homepanel.app.data.AlarmState
import pl.homepanel.app.data.ConnectionStatus
import pl.homepanel.app.data.NavTab
import pl.homepanel.app.kiosk.HomePanelDeviceAdminReceiver
import pl.homepanel.app.kiosk.KeepAliveService
import pl.homepanel.app.remote.RemoteWebServer
import pl.homepanel.app.sensors.PresenceDetector
import pl.homepanel.app.ui.components.AmbientWallpaper
import pl.homepanel.app.ui.screens.DashboardScreen
import pl.homepanel.app.ui.screens.DevicesScreen
import pl.homepanel.app.ui.screens.MoreSettingsScreen
import pl.homepanel.app.ui.screens.ScenesAutomationsScreen
import pl.homepanel.app.ui.screens.SecurityScreen
import pl.homepanel.app.ui.screens.WeatherFullscreenOverlay
import pl.homepanel.app.ui.theme.HomePanelTheme
import pl.homepanel.app.ui.theme.PanelColors
import java.time.LocalTime
import java.time.format.DateTimeFormatter

class MainActivity : ComponentActivity() {

    private val viewModel: HomePanelViewModel by viewModels()
    private lateinit var presenceDetector: PresenceDetector
    private var remoteWebServer: RemoteWebServer? = null
    private var activeWebPort: Int = -1
    private val mainHandler = Handler(Looper.getMainLooper())

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            presenceDetector.start(this, viewModel.settings.value)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Zawsze włączony ekran i widoczność nad blokadą (kiosk ścienny)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        // Usługa utrzymująca ciągłą pracę w tle na Android 10
        runCatching {
            ContextCompat.startForegroundService(
                this,
                Intent(this, KeepAliveService::class.java)
            )
        }

        // Przechwycenie przycisku Wstecz — zamiast wychodzić z pulpitu, wraca na ekran główny
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (viewModel.selectedTab.value != NavTab.HOME) {
                    viewModel.selectTab(NavTab.HOME)
                }
            }
        })

        // Opcjonalny Lock Task Mode (jeśli użytkownik nada Device Owner przez ADB)
        enableLockTaskIfAllowed()

        // Detektor obecności z czujników tabletu + przedniej kamery
        presenceDetector = PresenceDetector(this) { reason ->
            runOnUiThread {
                viewModel.onPresenceDetectedFromSensor(reason)
                applyBrightness(viewModel.settings.value.activeBrightness)
            }
        }

        lifecycleScope.launch {
            presenceDetector.status.collectLatest { st ->
                viewModel.updateSensorStatus(st)
            }
        }

        lifecycleScope.launch {
            viewModel.settings.collectLatest { settings ->
                if (settings.kioskImmersiveMode) applyImmersiveFullscreen()
                presenceDetector.updateSettings(settings)
                if (!viewModel.isDimmed.value) {
                    applyBrightness(settings.activeBrightness)
                }
                syncRemoteWebServer(settings.remoteWebEnabled, settings.remoteWebPort)
            }
        }

        lifecycleScope.launch {
            viewModel.isDimmed.collectLatest { dimmed ->
                presenceDetector.setDimmed(dimmed)
                val s = viewModel.settings.value
                applyBrightness(if (dimmed) s.dimmedBrightness else s.activeBrightness)
            }
        }

        setContent {
            HomePanelTheme {
                HomePanelRoot(
                    viewModel = viewModel,
                    onRequestCameraPermission = {
                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    onOpenHomeChooser = { openHomeLauncherChooser() },
                    onOpenAndroidSettings = {
                        startActivity(Intent(Settings.ACTION_SETTINGS))
                    },
                    onVibrateSos = { vibrateAlert() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (viewModel.settings.value.kioskImmersiveMode) {
            applyImmersiveFullscreen()
        }
        viewModel.refreshUpdaterPermissions()
        presenceDetector.start(this, viewModel.settings.value)
    }

    override fun onPause() {
        presenceDetector.stop()
        super.onPause()
    }

    override fun onDestroy() {
        remoteWebServer?.stop()
        remoteWebServer = null
        presenceDetector.release()
        super.onDestroy()
    }

    private fun syncRemoteWebServer(enabled: Boolean, port: Int) {
        val safePort = port.coerceIn(1024, 65535)
        if (!enabled) {
            remoteWebServer?.stop()
            remoteWebServer = null
            activeWebPort = -1
            return
        }
        if (remoteWebServer != null && activeWebPort == safePort) return

        remoteWebServer?.stop()
        activeWebPort = safePort
        remoteWebServer = RemoteWebServer(
            port = safePort,
            provider = object : RemoteWebServer.Provider {
                override fun getSettings() = viewModel.settings.value
                override fun getVisibleEntities() = viewModel.visibleEntities()
                override fun getWeather() = viewModel.currentWeather()
                override fun getHomeMode() = viewModel.homeMode.value
                override fun getAlarmState() = viewModel.alarmState.value
                override fun getArmCountdown() = viewModel.armCountdown.value
                override fun getConnectionStatus() = viewModel.connectionStatus.value
                override fun getAutomations() = viewModel.automations.value
                override fun isDimmed() = viewModel.isDimmed.value

                override fun onAction(json: org.json.JSONObject): String {
                    var message = ""
                    val latch = CountDownLatch(1)
                    mainHandler.post {
                        message = viewModel.handleRemoteAction(json)
                        latch.countDown()
                    }
                    latch.await(3, TimeUnit.SECONDS)
                    return message
                }

                override fun captureScreenJpeg(): ByteArray? {
                    val decor = window.decorView
                    val srcW = decor.width
                    val srcH = decor.height
                    if (srcW <= 0 || srcH <= 0) return null

                    var result: ByteArray? = null
                    val latch = CountDownLatch(1)
                    mainHandler.post {
                        runCatching {
                            val rawBitmap = Bitmap.createBitmap(srcW, srcH, Bitmap.Config.ARGB_8888)
                            PixelCopy.request(
                                window,
                                rawBitmap,
                                { copyResult ->
                                    if (copyResult == PixelCopy.SUCCESS) {
                                        runCatching {
                                            val maxW = 960
                                            val target = if (srcW > maxW) {
                                                val scale = maxW.toFloat() / srcW
                                                Bitmap.createScaledBitmap(
                                                    rawBitmap,
                                                    maxW,
                                                    (srcH * scale).toInt(),
                                                    true
                                                )
                                            } else rawBitmap
                                            val baos = ByteArrayOutputStream()
                                            target.compress(Bitmap.CompressFormat.JPEG, 68, baos)
                                            result = baos.toByteArray()
                                            if (target !== rawBitmap) target.recycle()
                                        }
                                    }
                                    rawBitmap.recycle()
                                    latch.countDown()
                                },
                                mainHandler
                            )
                        }.onFailure {
                            latch.countDown()
                        }
                    }
                    latch.await(2, TimeUnit.SECONDS)
                    return result
                }

                override fun dispatchRemoteTap(normX: Float, normY: Float): Boolean {
                    val decor = window.decorView
                    if (decor.width <= 0 || decor.height <= 0) return false
                    val px = normX.coerceIn(0f, 1f) * decor.width
                    val py = normY.coerceIn(0f, 1f) * decor.height
                    mainHandler.post {
                        viewModel.registerUserActivity()
                        val downTime = SystemClock.uptimeMillis()
                        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, px, py, 0)
                        val up = MotionEvent.obtain(downTime, downTime + 45L, MotionEvent.ACTION_UP, px, py, 0)
                        window.superDispatchTouchEvent(down)
                        window.superDispatchTouchEvent(up)
                        down.recycle()
                        up.recycle()
                    }
                    return true
                }
            }
        ).also { it.start() }
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (ev?.action == MotionEvent.ACTION_DOWN) {
            viewModel.registerUserActivity()
        }
        return super.dispatchTouchEvent(ev)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && viewModel.settings.value.kioskImmersiveMode) {
            applyImmersiveFullscreen()
        }
    }

    private fun applyBrightness(value: Float) {
        val lp = window.attributes
        lp.screenBrightness = value.coerceIn(0.01f, 1.0f)
        window.attributes = lp
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveFullscreen() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
            )
    }

    private fun openHomeLauncherChooser() {
        runCatching {
            val intent = Intent(Settings.ACTION_HOME_SETTINGS)
            startActivity(intent)
        }.onFailure {
            val fallback = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            startActivity(fallback)
        }
    }

    private fun enableLockTaskIfAllowed() {
        runCatching {
            val dpm = getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
            val admin = ComponentName(this, HomePanelDeviceAdminReceiver::class.java)
            if (dpm.isDeviceOwnerApp(packageName)) {
                dpm.setLockTaskPackages(admin, arrayOf(packageName))
                startLockTask()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun vibrateAlert() {
        runCatching {
            val v = getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                v.vibrate(VibrationEffect.createOneShot(450, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                v.vibrate(450)
            }
        }
    }
}

@Composable
private fun HomePanelRoot(
    viewModel: HomePanelViewModel,
    onRequestCameraPermission: () -> Unit,
    onOpenHomeChooser: () -> Unit,
    onOpenAndroidSettings: () -> Unit,
    onVibrateSos: () -> Unit
) {
    val settings by viewModel.settings.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val deviceFilter by viewModel.selectedDeviceFilter.collectAsState()
    val allEntities by viewModel.entities.collectAsState()
    val visibleEntities = remember(allEntities, settings.allowedEntityIds) {
        if (settings.allowedEntityIds.isEmpty()) allEntities
        else allEntities.filterKeys { it in settings.allowedEntityIds }
    }
    val dailyForecast by viewModel.dailyForecast.collectAsState()
    val isAdminUnlocked by viewModel.isAdminUnlocked.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val connectionStatus by viewModel.connectionStatus.collectAsState()
    val connectionError by viewModel.connectionError.collectAsState()
    val homeMode by viewModel.homeMode.collectAsState()
    val alarmState by viewModel.alarmState.collectAsState()
    val armCountdown by viewModel.armCountdown.collectAsState()
    val automations by viewModel.automations.collectAsState()
    val sensorStatus by viewModel.sensorStatus.collectAsState()
    val activityLog by viewModel.activityLog.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val lastInteractionMs by viewModel.lastInteractionMs.collectAsState()
    val isDimmed by viewModel.isDimmed.collectAsState()

    var showSosDialog by remember { mutableStateOf(false) }
    var showWeatherFullscreen by remember { mutableStateOf(false) }

    // Automatyczne przyciemnienie po bezczynności (wygaszacz wybudzany czujnikami)
    LaunchedEffect(lastInteractionMs, settings.screensaverTimeoutSeconds, alarmState) {
        if (alarmState == AlarmState.TRIGGERED) {
            viewModel.setScreenDimmed(false)
            return@LaunchedEffect
        }
        val timeoutMs = settings.screensaverTimeoutSeconds.coerceAtLeast(15) * 1000L
        delay(timeoutMs)
        viewModel.setScreenDimmed(true)
    }

    // Automatyczne chowanie powiadomienia toast
    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3200L)
            viewModel.clearToast()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Bogate ciemne tło ambientowe
        AmbientWallpaper()

        Row(modifier = Modifier.fillMaxSize()) {
            // === LEWY PASEK NAWIGACJI (jak na zdjęciu) ===
            SidebarRail(
                selectedTab = selectedTab,
                alarmState = alarmState,
                onSelectTab = { viewModel.selectTab(it) }
            )

            // === GŁÓWNA PRZESTRZEŃ ROBOCZA ===
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 16.dp, end = 22.dp, top = 16.dp, bottom = 14.dp)
            ) {
                // Górny pasek: dyskretny status HA + przycisk SOS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(42.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val dotColor = when (connectionStatus) {
                            ConnectionStatus.CONNECTED -> PanelColors.Success
                            ConnectionStatus.DEMO -> PanelColors.AmberAccent
                            ConnectionStatus.CONNECTING -> PanelColors.Info
                            else -> PanelColors.Danger
                        }
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor)
                        )
                        Text(
                            text = connectionStatus.label,
                            color = PanelColors.TextMuted,
                            fontSize = 11.sp
                        )
                        if (alarmState != AlarmState.DISARMED) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (alarmState == AlarmState.TRIGGERED) PanelColors.Danger
                                        else PanelColors.SosOrange.copy(alpha = 0.85f)
                                    )
                                    .clickable { viewModel.selectTab(NavTab.SECURITY) }
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (alarmState == AlarmState.ARMING) {
                                        "Uzbrajanie: $armCountdown s"
                                    } else {
                                        alarmState.label
                                    },
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Przycisk SOS (pomarańczowa pigułka w prawym górnym rogu)
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(
                                Brush.horizontalGradient(
                                    listOf(PanelColors.SosOrange, PanelColors.SosOrangeBright)
                                )
                            )
                            .clickable { showSosDialog = true }
                            .padding(horizontal = 24.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "SOS",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 0.8.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Zawartość wybranej zakładki
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (selectedTab) {
                        NavTab.HOME -> DashboardScreen(
                            settings = settings,
                            entities = visibleEntities,
                            weather = viewModel.currentWeather(),
                            homeMode = homeMode,
                            alarmState = alarmState,
                            automations = automations,
                            sensorStatus = sensorStatus,
                            onSelectHomeMode = { viewModel.setHomeMode(it) },
                            onToggleCustomMode = { viewModel.toggleCustomMode(it) },
                            onUpdateCustomMode = { viewModel.updateCustomMode(it) },
                            onOpenDevicesFilter = { viewModel.openDevicesWithFilter(it) },
                            onOpenScenes = { viewModel.selectTab(NavTab.SCENES) },
                            onOpenSecurity = { viewModel.selectTab(NavTab.SECURITY) },
                            onToggleEntity = { viewModel.toggleEntity(it) },
                            onSetCoverPosition = { id, pos -> viewModel.setCoverPosition(id, pos) },
                            onSetLightBrightness = { id, pct -> viewModel.setLightBrightness(id, pct) },
                            onActivateScene = { viewModel.activateScene(it) },
                            onSetClimateTemperature = { id, t -> viewModel.setClimateTemperature(id, t) },
                            onToggleAutomation = { viewModel.toggleAutomationEnabled(it) },
                            onRunAutomation = { viewModel.runAutomation(it) },
                            onOpenWeatherFullscreen = {
                                viewModel.refreshWeatherForecast()
                                showWeatherFullscreen = true
                            }
                        )

                        NavTab.SECURITY -> SecurityScreen(
                            settings = settings,
                            entities = visibleEntities,
                            alarmState = alarmState,
                            countdown = armCountdown,
                            activityLog = activityLog,
                            onArmAway = { viewModel.startArmingAway() },
                            onArmNight = { viewModel.setHomeMode(pl.homepanel.app.data.HomeMode.NIGHT) },
                            onCancelArming = { viewModel.cancelArming() },
                            onDisarmWithPin = { viewModel.disarmWithPin(it) }
                        )

                        NavTab.DEVICES -> DevicesScreen(
                            entities = visibleEntities,
                            selectedFilter = deviceFilter,
                            onSelectFilter = { viewModel.setDeviceFilter(it) },
                            onToggleEntity = { viewModel.toggleEntity(it) },
                            onSetLightBrightness = { id, pct -> viewModel.setLightBrightness(id, pct) },
                            onSetCoverPosition = { id, pos -> viewModel.setCoverPosition(id, pos) },
                            onSetClimateTemperature = { id, t -> viewModel.setClimateTemperature(id, t) },
                            onTurnOffAllLights = { viewModel.turnOffAllLights() },
                            onCloseAllCovers = { viewModel.closeAllCovers() },
                            onOpenAllCovers = { viewModel.openAllCovers() }
                        )

                        NavTab.SCENES -> ScenesAutomationsScreen(
                            entities = visibleEntities,
                            automations = automations,
                            isDemoMode = settings.demoMode,
                            onActivateScene = { viewModel.activateScene(it) },
                            onSaveAutomation = { viewModel.addOrUpdateAutomation(it) },
                            onToggleAutomation = { viewModel.toggleAutomationEnabled(it) },
                            onDeleteAutomation = { viewModel.deleteAutomation(it) },
                            onRunAutomation = { viewModel.runAutomation(it) },
                            onSyncAutomationToHa = { viewModel.syncAutomationToHomeAssistant(it) }
                        )

                        NavTab.MORE -> {
                            if (settings.kioskLockSettingsWithPin && !isAdminUnlocked) {
                                AdminPinGateScreen(
                                    onUnlockWithPin = { pin -> viewModel.unlockAdminWithPin(pin) },
                                    onCancel = { viewModel.selectTab(NavTab.HOME) }
                                )
                            } else {
                                MoreSettingsScreen(
                                    settings = settings,
                                    allEntities = allEntities,
                                    connectionStatus = connectionStatus,
                                    connectionError = connectionError,
                                    sensorStatus = sensorStatus,
                                    updateState = updateState,
                                    onSaveSettings = { viewModel.saveSettings(it) },
                                    onUpdateAllowedEntities = { viewModel.updateAllowedEntities(it) },
                                    onLoginWithCredentials = { url, user, pass, cb ->
                                        viewModel.loginHaWithCredentials(url, user, pass, cb)
                                    },
                                    onTestConnection = { url, token, cb ->
                                        viewModel.testHaConnection(url, token, cb)
                                    },
                                    onCheckUpdate = { feedUrl ->
                                        viewModel.checkForUpdate(manual = true, overrideFeedUrl = feedUrl)
                                    },
                                    onInstallUpdate = { viewModel.downloadAndInstallUpdate() },
                                    onOpenUnknownSources = { viewModel.openUnknownSourcesSettings() },
                                    onLockAdmin = { viewModel.lockAdmin() },
                                    onRequestCameraPermission = onRequestCameraPermission,
                                    onOpenHomeChooser = onOpenHomeChooser,
                                    onOpenAndroidSettings = onOpenAndroidSettings,
                                    onTestScreensaver = { viewModel.setScreenDimmed(true) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Pływający toast
        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 26.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xEE1F232C))
                    .border(1.dp, PanelColors.AmberAccent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(
                    text = toastMessage.orEmpty(),
                    color = PanelColors.TextPrimary,
                    fontSize = 13.sp
                )
            }
        }

        // Pełnoekranowa prognoza pogody na najbliższe dni
        AnimatedVisibility(
            visible = showWeatherFullscreen,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            WeatherFullscreenOverlay(
                weather = viewModel.currentWeather(),
                forecast = dailyForecast,
                onDismiss = { showWeatherFullscreen = false }
            )
        }

        // Wygaszacz ekranu (wybudzany dotykiem lub dowolnym czujnikiem obecności)
        AnimatedVisibility(
            visible = isDimmed,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            ScreensaverOverlay(
                onWake = { viewModel.registerUserActivity() }
            )
        }
    }

    // Dialog potwierdzenia SOS
    if (showSosDialog) {
        AlertDialog(
            onDismissRequest = { showSosDialog = false },
            containerColor = Color(0xFF1F1616),
            title = {
                Text("Uruchomić alarm SOS?", color = PanelColors.Danger, fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Spowoduje to natychmiastowe włączenie stanu alarmowego oraz wysłanie " +
                        "powiadomienia do Home Assistant.\nKontakt: ${settings.sosContactName} (${settings.sosContactPhone})",
                    color = PanelColors.TextPrimary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSosDialog = false
                        onVibrateSos()
                        viewModel.triggerSos()
                        viewModel.selectTab(NavTab.SECURITY)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PanelColors.Danger)
                ) {
                    Text("URUCHOM SOS", color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSosDialog = false }) {
                    Text("Anuluj", color = PanelColors.TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun SidebarRail(
    selectedTab: NavTab,
    alarmState: AlarmState,
    onSelectTab: (NavTab) -> Unit
) {
    Column(
        modifier = Modifier
            .width(86.dp)
            .fillMaxHeight()
            .background(PanelColors.SidebarBg)
            .padding(vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        SidebarItem(
            icon = Icons.Outlined.Dashboard,
            label = NavTab.HOME.label,
            selected = selectedTab == NavTab.HOME,
            onClick = { onSelectTab(NavTab.HOME) }
        )
        SidebarItem(
            icon = Icons.Outlined.Shield,
            label = NavTab.SECURITY.label,
            selected = selectedTab == NavTab.SECURITY,
            badgeColor = if (alarmState != AlarmState.DISARMED) PanelColors.Danger else null,
            onClick = { onSelectTab(NavTab.SECURITY) }
        )
        SidebarItem(
            icon = Icons.Outlined.Devices,
            label = NavTab.DEVICES.label,
            selected = selectedTab == NavTab.DEVICES,
            onClick = { onSelectTab(NavTab.DEVICES) }
        )
        SidebarItem(
            icon = Icons.Outlined.Movie,
            label = NavTab.SCENES.label,
            selected = selectedTab == NavTab.SCENES,
            onClick = { onSelectTab(NavTab.SCENES) }
        )
        SidebarItem(
            icon = Icons.Outlined.GridView,
            label = NavTab.MORE.label,
            selected = selectedTab == NavTab.MORE,
            onClick = { onSelectTab(NavTab.MORE) }
        )
    }
}

@Composable
private fun SidebarItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    badgeColor: Color? = null,
    onClick: () -> Unit
) {
    val tint = if (selected) PanelColors.AmberAccent else Color(0xFFE0E2E7)
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Box {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(28.dp)
            )
            if (badgeColor != null) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(badgeColor)
                        .align(Alignment.TopEnd)
                )
            }
        }
        Text(
            text = label,
            color = if (selected) PanelColors.AmberAccent else PanelColors.TextSecondary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            maxLines = 1
        )
    }
}

@Composable
private fun AdminPinGateScreen(
    onUnlockWithPin: (String) -> Boolean,
    onCancel: () -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .width(380.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(PanelColors.CardSurfaceStrong)
                .border(1.dp, PanelColors.CardBorderStrong, RoundedCornerShape(24.dp))
                .padding(26.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(PanelColors.AmberAccent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = PanelColors.AmberAccent,
                    modifier = Modifier.size(30.dp)
                )
            }

            Text(
                text = "Dostęp administratora",
                color = PanelColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = if (pinError) "Nieprawidłowy kod PIN!" else "Wpisz PIN, aby otworzyć „Więcej”",
                color = if (pinError) PanelColors.Danger else PanelColors.TextSecondary,
                fontSize = 13.sp
            )

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { idx ->
                    val filled = idx < pinInput.length
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    pinError -> PanelColors.Danger
                                    filled -> PanelColors.AmberAccent
                                    else -> Color(0x33FFFFFF)
                                }
                            )
                    )
                }
            }

            val rows = listOf(
                listOf("1", "2", "3"),
                listOf("4", "5", "6"),
                listOf("7", "8", "9"),
                listOf("DEL", "0", "OK")
            )
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        row.forEach { key ->
                            val isOk = key == "OK"
                            val isDel = key == "DEL"
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when {
                                            isOk -> PanelColors.Success.copy(alpha = 0.88f)
                                            isDel -> Color(0xFF2B2F39)
                                            else -> Color(0xCC242730)
                                        }
                                    )
                                    .border(1.dp, PanelColors.CardBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        pinError = false
                                        when (key) {
                                            "DEL" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                            "OK" -> {
                                                val ok = onUnlockWithPin(pinInput)
                                                if (!ok) {
                                                    pinError = true
                                                    pinInput = ""
                                                }
                                            }
                                            else -> if (pinInput.length < 6) pinInput += key
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when {
                                    isDel -> Icon(Icons.Outlined.Backspace, null, tint = Color.White)
                                    isOk -> Icon(Icons.Outlined.Check, null, tint = Color.Black)
                                    else -> Text(key, color = PanelColors.TextPrimary, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                }
            }

            TextButton(onClick = onCancel) {
                Text("Wróć na pulpit", color = PanelColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun ScreensaverOverlay(onWake: () -> Unit) {
    var timeText by remember { mutableStateOf(LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))) }
    LaunchedEffect(Unit) {
        while (true) {
            timeText = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            delay(10_000L)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF5000000))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onWake
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = timeText,
                color = Color(0x38FFFFFF),
                fontSize = 84.sp,
                fontWeight = FontWeight.Thin
            )
            Text(
                text = "Dotknij ekran lub podejdź do panelu, aby wybudzić",
                color = Color(0x28FFFFFF),
                fontSize = 13.sp
            )
        }
    }
}
