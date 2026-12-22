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
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.provider.Settings
import android.view.MotionEvent
import android.view.PixelCopy
import android.view.View
import android.view.WindowManager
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.json.JSONObject
import pl.homepanel.app.data.AlarmState
import pl.homepanel.app.data.ConnectionStatus
import pl.homepanel.app.data.HomeMode
import pl.homepanel.app.data.NavTab
import pl.homepanel.app.kiosk.HomePanelDeviceAdminReceiver
import pl.homepanel.app.kiosk.KeepAliveService
import pl.homepanel.app.remote.RemoteWebHtml
import pl.homepanel.app.remote.RemoteWebServer
import pl.homepanel.app.sensors.PresenceConfig
import pl.homepanel.app.sensors.PresenceDetector
import pl.homepanel.app.ui.components.AmbientWallpaper
import pl.homepanel.app.ui.components.CameraFullscreenOverlay
import pl.homepanel.app.ui.components.HistoryChartDialog
import pl.homepanel.app.ui.screens.DashboardScreen
import pl.homepanel.app.ui.screens.DevicesScreen
import pl.homepanel.app.ui.screens.MoreSettingsScreen
import pl.homepanel.app.ui.screens.ScenesAutomationsScreen
import pl.homepanel.app.ui.screens.SecurityScreen
import pl.homepanel.app.ui.screens.WeatherFullscreenOverlay
import pl.homepanel.app.ui.theme.HomePanelTheme
import pl.homepanel.app.ui.theme.PanelColors
import java.io.ByteArrayOutputStream
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {

    private val viewModel: HomePanelViewModel by viewModels()
    private lateinit var presenceDetector: PresenceDetector
    private var remoteWebServer: RemoteWebServer? = null
    private var activeWebPort: Int = -1

    private val mainHandler = Handler(Looper.getMainLooper())
    private val captureThread = HandlerThread("HomePanelCapture").apply { start() }
    private val captureHandler = Handler(captureThread.looper)

    @Volatile
    private var cachedJpeg: ByteArray? = null
    @Volatile
    private var cachedJpegTimeMs: Long = 0L

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            presenceDetector.start(this, buildPresenceConfig())
        }
    }

    private fun buildPresenceConfig(): PresenceConfig {
        val s = viewModel.settings.value
        return PresenceConfig(
            wakeWithProximity = s.wakeWithProximity,
            wakeWithLightSensor = s.wakeWithLightSensor,
            wakeWithCameraMotion = s.wakeWithCameraMotion,
            wakeWithAccelerometer = s.wakeWithAccelerometer,
            cameraSensitivity = s.cameraSensitivity
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setShowWhenLocked(true)
        setTurnScreenOn(true)

        runCatching {
            ContextCompat.startForegroundService(this, Intent(this, KeepAliveService::class.java))
        }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                when {
                    viewModel.activeCameraEntityId.value != null -> viewModel.closeCameraPreview()
                    viewModel.historyModal.value != null -> viewModel.closeEntityHistory()
                    viewModel.selectedTab.value != NavTab.HOME -> viewModel.selectTab(NavTab.HOME)
                }
            }
        })

        enableLockTaskIfAllowed()

        presenceDetector = PresenceDetector(this) { reason ->
            runOnUiThread {
                viewModel.onPresenceDetectedFromSensor(reason)
                applyBrightness(viewModel.settings.value.activeBrightness)
            }
        }

        lifecycleScope.launch {
            presenceDetector.status.collectLatest { st -> viewModel.updateSensorStatus(st) }
        }

        // Rozdzielone strumienie distinctUntilChanged -> brak przeładowywania kamery przy klikaniu kafelków!
        lifecycleScope.launch {
            viewModel.settings
                .map {
                    PresenceConfig(
                        it.wakeWithProximity,
                        it.wakeWithLightSensor,
                        it.wakeWithCameraMotion,
                        it.wakeWithAccelerometer,
                        it.cameraSensitivity
                    )
                }
                .distinctUntilChanged()
                .collectLatest { cfg -> presenceDetector.updateConfig(cfg) }
        }

        lifecycleScope.launch {
            viewModel.automations
                .map { list -> list.any { it.enabled && it.triggerType == pl.homepanel.app.data.TriggerType.PRESENCE_DETECTED } }
                .distinctUntilChanged()
                .collectLatest { needed -> presenceDetector.setNeedsPresenceWhileAwake(needed) }
        }

        lifecycleScope.launch {
            viewModel.settings
                .map { it.kioskImmersiveMode to it.activeBrightness }
                .distinctUntilChanged()
                .collectLatest { (immersive, bright) ->
                    if (immersive) applyImmersiveFullscreen()
                    if (!viewModel.isDimmed.value) applyBrightness(bright)
                }
        }

        lifecycleScope.launch {
            viewModel.settings
                .map { it.remoteWebEnabled to it.remoteWebPort }
                .distinctUntilChanged()
                .collectLatest { (enabled, port) -> syncRemoteWebServer(enabled, port) }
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
                    onRequestCameraPermission = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                    onOpenHomeChooser = { openHomeLauncherChooser() },
                    onOpenAndroidSettings = { startActivity(Intent(Settings.ACTION_SETTINGS)) },
                    onVibrateSos = { vibrateAlert() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (viewModel.settings.value.kioskImmersiveMode) applyImmersiveFullscreen()
        viewModel.refreshUpdaterPermissions()
        presenceDetector.start(this, buildPresenceConfig())
    }

    override fun onPause() {
        presenceDetector.stop()
        super.onPause()
    }

    override fun onDestroy() {
        remoteWebServer?.stop()
        remoteWebServer = null
        captureThread.quitSafely()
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
                override fun getTabletHealth() = viewModel.tabletHealth.value
                override fun getHomeMode() = viewModel.homeMode.value
                override fun getAlarmState() = viewModel.alarmState.value
                override fun getArmCountdown() = viewModel.armCountdown.value
                override fun getConnectionStatus() = viewModel.connectionStatus.value
                override fun getAutomations() = viewModel.automations.value
                override fun isDimmed() = viewModel.isDimmed.value
                override fun isLayoutEditMode() = viewModel.isLayoutEditMode.value

                override fun onAction(json: JSONObject): String {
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
                    // Cache 450ms: wiele kart przeglądarki współdzieli jeden zrzut!
                    val now = System.currentTimeMillis()
                    val existing = cachedJpeg
                    if (existing != null && now - cachedJpegTimeMs < 450L) {
                        return existing
                    }

                    val decor = window.decorView
                    val srcW = decor.width
                    val srcH = decor.height
                    if (srcW <= 0 || srcH <= 0) return null

                    var result: ByteArray? = null
                    val latch = CountDownLatch(1)
                    // Kompresja JPEG wykonywana w wątku w tle `captureHandler` -> zero zacięć UI!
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
                                            Bitmap.createScaledBitmap(rawBitmap, maxW, (srcH * scale).toInt(), true)
                                        } else rawBitmap
                                        val baos = ByteArrayOutputStream()
                                        target.compress(Bitmap.CompressFormat.JPEG, 65, baos)
                                        val bytes = baos.toByteArray()
                                        result = bytes
                                        cachedJpeg = bytes
                                        cachedJpegTimeMs = System.currentTimeMillis()
                                        if (target !== rawBitmap) target.recycle()
                                    }
                                }
                                rawBitmap.recycle()
                                latch.countDown()
                            },
                            captureHandler
                        )
                    }.onFailure {
                        latch.countDown()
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

                override fun dispatchRemoteSwipe(
                    x1: Float,
                    y1: Float,
                    x2: Float,
                    y2: Float,
                    durationMs: Long
                ): Boolean {
                    val decor = window.decorView
                    val w = decor.width
                    val h = decor.height
                    if (w <= 0 || h <= 0) return false
                    val startX = x1.coerceIn(0f, 1f) * w
                    val startY = y1.coerceIn(0f, 1f) * h
                    val endX = x2.coerceIn(0f, 1f) * w
                    val endY = y2.coerceIn(0f, 1f) * h
                    val steps = 12
                    val stepDelayMs = (durationMs.coerceIn(80L, 1200L) / steps).coerceAtLeast(8L)

                    mainHandler.post {
                        viewModel.registerUserActivity()
                        val downTime = SystemClock.uptimeMillis()
                        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, startX, startY, 0)
                        window.superDispatchTouchEvent(down)
                        down.recycle()

                        for (step in 1..steps) {
                            val frac = step.toFloat() / steps
                            val mx = startX + (endX - startX) * frac
                            val my = startY + (endY - startY) * frac
                            val isLast = step == steps
                            val delayMs = step * stepDelayMs
                            mainHandler.postDelayed({
                                val now = SystemClock.uptimeMillis()
                                val move = MotionEvent.obtain(downTime, now, MotionEvent.ACTION_MOVE, mx, my, 0)
                                window.superDispatchTouchEvent(move)
                                move.recycle()
                                if (isLast) {
                                    val up = MotionEvent.obtain(downTime, now + 10L, MotionEvent.ACTION_UP, endX, endY, 0)
                                    window.superDispatchTouchEvent(up)
                                    up.recycle()
                                }
                            }, delayMs)
                        }
                    }
                    return true
                }

                override fun exportBackupJson(): JSONObject = viewModel.exportBackupJson()

                override fun getHtmlPageBytes(): ByteArray = RemoteWebHtml.loadBytes(this@MainActivity)

                override fun importBackupJson(json: JSONObject): String {
                    var msg = ""
                    val latch = CountDownLatch(1)
                    mainHandler.post {
                        msg = viewModel.importBackupJson(json)
                        latch.countDown()
                    }
                    latch.await(3, TimeUnit.SECONDS)
                    return msg
                }
            }
        ).also { it.start() }
    }

    override fun dispatchTouchEvent(ev: MotionEvent?): Boolean {
        if (ev?.action == MotionEvent.ACTION_DOWN) viewModel.registerUserActivity()
        return super.dispatchTouchEvent(ev)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && viewModel.settings.value.kioskImmersiveMode) applyImmersiveFullscreen()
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
        runCatching { startActivity(Intent(Settings.ACTION_HOME_SETTINGS)) }
            .onFailure {
                startActivity(Intent(Intent.ACTION_MAIN).apply {
                    addCategory(Intent.CATEGORY_HOME)
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                })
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
            } else v.vibrate(450)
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
    val isLayoutEditMode by viewModel.isLayoutEditMode.collectAsState()
    val updateState by viewModel.updateState.collectAsState()
    val tabletHealth by viewModel.tabletHealth.collectAsState()
    val connectionStatus by viewModel.connectionStatus.collectAsState()
    val connectionError by viewModel.connectionError.collectAsState()
    val homeMode by viewModel.homeMode.collectAsState()
    val alarmState by viewModel.alarmState.collectAsState()
    val armCountdown by viewModel.armCountdown.collectAsState()
    val automations by viewModel.automations.collectAsState()
    val sensorStatus by viewModel.sensorStatus.collectAsState()
    val activeCameraId by viewModel.activeCameraEntityId.collectAsState()
    val historyModal by viewModel.historyModal.collectAsState()
    val activityLog by viewModel.activityLog.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val lastInteractionMs by viewModel.lastInteractionMs.collectAsState()
    val isDimmed by viewModel.isDimmed.collectAsState()

    var showSosDialog by remember { mutableStateOf(false) }
    var showWeatherFullscreen by remember { mutableStateOf(false) }
    var showNightConfirmDialog by remember { mutableStateOf(false) }

    LaunchedEffect(lastInteractionMs, settings.screensaverTimeoutSeconds, alarmState) {
        if (alarmState == AlarmState.TRIGGERED) {
            viewModel.setScreenDimmed(false)
            return@LaunchedEffect
        }
        val timeoutMs = settings.screensaverTimeoutSeconds.coerceAtLeast(15) * 1000L
        delay(timeoutMs)
        viewModel.setScreenDimmed(true)
    }

    LaunchedEffect(toastMessage) {
        if (toastMessage != null) {
            delay(3200L)
            viewModel.clearToast()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientWallpaper()

        Row(modifier = Modifier.fillMaxSize()) {
            SidebarRail(
                selectedTab = selectedTab,
                alarmState = alarmState,
                updateAvailable = updateState.availableUpdate != null,
                onSelectTab = { viewModel.selectTab(it) }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = 16.dp, end = 22.dp, top = 16.dp, bottom = 14.dp)
            ) {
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
                        Text(connectionStatus.label, color = PanelColors.TextMuted, fontSize = 11.sp)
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
                                    text = if (alarmState == AlarmState.ARMING) "Uzbrajanie: $armCountdown s" else alarmState.label,
                                    color = Color.White,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(Brush.horizontalGradient(listOf(PanelColors.SosOrange, PanelColors.SosOrangeBright)))
                            .clickable { showSosDialog = true }
                            .padding(horizontal = 24.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("SOS", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (selectedTab) {
                        NavTab.HOME -> DashboardScreen(
                            settings = settings,
                            entities = visibleEntities,
                            weather = viewModel.currentWeather(),
                            tabletHealth = tabletHealth,
                            homeMode = homeMode,
                            alarmState = alarmState,
                            automations = automations,
                            sensorStatus = sensorStatus,
                            onSelectHomeMode = { mode ->
                                if (mode == HomeMode.NIGHT && settings.confirmNightMode) {
                                    showNightConfirmDialog = true
                                } else viewModel.setHomeMode(mode)
                            },
                            onToggleCustomMode = { viewModel.toggleCustomMode(it) },
                            onUpdateCustomMode = { viewModel.updateCustomMode(it) },
                            onOpenDevicesFilter = { viewModel.openDevicesWithFilter(it) },
                            onOpenScenes = { viewModel.selectTab(NavTab.SCENES) },
                            onOpenSecurity = { viewModel.selectTab(NavTab.SECURITY) },
                            onToggleEntity = { viewModel.toggleEntity(it) },
                            onSetCoverPosition = { id, pos -> viewModel.setCoverPosition(id, pos) },
                            onStopCover = { viewModel.stopCover(it) },
                            onSetLightBrightness = { id, pct, k -> viewModel.setLightBrightness(id, pct, k) },
                            onActivateScene = { viewModel.activateScene(it) },
                            onSetClimateTemperature = { id, t -> viewModel.setClimateTemperature(id, t) },
                            onMediaPlayPause = { viewModel.mediaPlayPause(it) },
                            onMediaNext = { viewModel.mediaNext(it) },
                            onMediaPrevious = { viewModel.mediaPrevious(it) },
                            onOpenCamera = { viewModel.openCameraPreview(it) },
                            onOpenHistory = { viewModel.openEntityHistory(it) },
                            onToggleAutomation = { viewModel.toggleAutomationEnabled(it) },
                            onRunAutomation = { viewModel.runAutomation(it) },
                            onOpenWeatherFullscreen = {
                                viewModel.refreshWeatherForecast()
                                showWeatherFullscreen = true
                            },
                            isEditMode = isLayoutEditMode,
                            onAdjustColumn = { col, delta -> viewModel.adjustColumnWeight(col, delta) },
                            onAdjustGap = { delta -> viewModel.adjustCardGap(delta) },
                            onAdjustWidgetSize = { id, d -> viewModel.adjustWidgetSize(id, d) },
                            onAdjustWidgetScale = { id, d -> viewModel.adjustWidgetScale(id, d) },
                            onMoveWidgetInColumn = { id, dir -> viewModel.moveWidgetInColumn(id, dir) },
                            onMoveWidgetNextColumn = { id -> viewModel.moveWidgetToNextColumn(id) },
                            onUpdateWidget = { w -> viewModel.updateDashboardWidget(w) },
                            onResetLayout = { viewModel.resetDashboardLayout() },
                            onExitEditMode = { viewModel.exitLayoutEditMode(lockAdminAfter = true) }
                        )

                        NavTab.SECURITY -> SecurityScreen(
                            settings = settings,
                            entities = visibleEntities,
                            alarmState = alarmState,
                            countdown = armCountdown,
                            activityLog = activityLog,
                            onArmAway = { viewModel.startArmingAway() },
                            onArmNight = { viewModel.setHomeMode(HomeMode.NIGHT) },
                            onCancelArming = { viewModel.cancelArming() },
                            onDisarmWithPin = { viewModel.disarmWithPin(it) }
                        )

                        NavTab.DEVICES -> DevicesScreen(
                            entities = visibleEntities,
                            selectedFilter = deviceFilter,
                            onSelectFilter = { viewModel.setDeviceFilter(it) },
                            onToggleEntity = { viewModel.toggleEntity(it) },
                            onSetLightBrightness = { id, pct, k -> viewModel.setLightBrightness(id, pct, k) },
                            onSetCoverPosition = { id, pos -> viewModel.setCoverPosition(id, pos) },
                            onStopCover = { viewModel.stopCover(it) },
                            onSetClimateTemperature = { id, t -> viewModel.setClimateTemperature(id, t) },
                            onMediaPlayPause = { viewModel.mediaPlayPause(it) },
                            onMediaNext = { viewModel.mediaNext(it) },
                            onMediaPrevious = { viewModel.mediaPrevious(it) },
                            onMediaSetVolume = { id, v -> viewModel.mediaSetVolume(id, v) },
                            onOpenCamera = { viewModel.openCameraPreview(it) },
                            onOpenHistory = { viewModel.openEntityHistory(it) },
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
                                    tabletHealth = tabletHealth,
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
                                    onEnterLayoutEditMode = { viewModel.enterLayoutEditMode() },
                                    onRestoreWidget = { w -> viewModel.updateDashboardWidget(w.copy(visible = true)) },
                                    onResetDashboardLayout = { viewModel.resetDashboardLayout() },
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

        AnimatedVisibility(
            visible = toastMessage != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 26.dp)
        ) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xEE1F232C))
                    .border(1.dp, PanelColors.AmberAccent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(horizontal = 20.dp, vertical = 10.dp)
            ) {
                Text(toastMessage.orEmpty(), color = PanelColors.TextPrimary, fontSize = 13.sp)
            }
        }

        AnimatedVisibility(visible = showWeatherFullscreen, enter = fadeIn(), exit = fadeOut()) {
            WeatherFullscreenOverlay(
                weather = viewModel.currentWeather(),
                forecast = dailyForecast,
                onDismiss = { showWeatherFullscreen = false }
            )
        }

        AnimatedVisibility(visible = activeCameraId != null, enter = fadeIn(), exit = fadeOut()) {
            val camId = activeCameraId.orEmpty()
            CameraFullscreenOverlay(
                cameraEntityId = camId,
                cameraTitle = allEntities[camId]?.friendlyName ?: "Podgląd kamery",
                isDemoMode = settings.demoMode,
                fetchSnapshot = { id -> viewModel.fetchCameraSnapshotBytes(id) },
                onDismiss = { viewModel.closeCameraPreview() }
            )
        }

        AnimatedVisibility(visible = isDimmed, enter = fadeIn(), exit = fadeOut()) {
            ScreensaverOverlay(
                nightClockMode = settings.nightClockModeEnabled,
                onWake = { viewModel.registerUserActivity() }
            )
        }
    }

    historyModal?.let { hm ->
        HistoryChartDialog(
            title = hm.title,
            unit = hm.unit,
            points = hm.points,
            onDismiss = { viewModel.closeEntityHistory() }
        )
    }

    if (showNightConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showNightConfirmDialog = false },
            containerColor = Color(0xFF1D2026),
            title = { Text("Włączyć tryb Noc?", color = PanelColors.TextPrimary) },
            text = {
                Text(
                    "Spowoduje to wyłączenie wszystkich świateł oraz ustawienie temperatury nocnej (${settings.alarmNightTemperature}°C).",
                    color = PanelColors.TextSecondary
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showNightConfirmDialog = false
                        viewModel.setHomeMode(HomeMode.NIGHT)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PanelColors.VioletStart)
                ) {
                    Text("Włącz Noc", color = Color.White)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNightConfirmDialog = false }) {
                    Text("Anuluj", color = PanelColors.TextSecondary)
                }
            }
        )
    }

    if (showSosDialog) {
        AlertDialog(
            onDismissRequest = { showSosDialog = false },
            containerColor = Color(0xFF1F1616),
            title = { Text("Uruchomić alarm SOS?", color = PanelColors.Danger, fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    "Spowoduje to natychmiastowe włączenie stanu alarmowego oraz wysłanie powiadomienia do Home Assistant.\nKontakt: ${settings.sosContactName} (${settings.sosContactPhone})",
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
    updateAvailable: Boolean,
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
        SidebarItem(Icons.Outlined.Dashboard, NavTab.HOME.label, selectedTab == NavTab.HOME) { onSelectTab(NavTab.HOME) }
        SidebarItem(
            Icons.Outlined.Shield, NavTab.SECURITY.label, selectedTab == NavTab.SECURITY,
            badgeColor = if (alarmState != AlarmState.DISARMED) PanelColors.Danger else null
        ) { onSelectTab(NavTab.SECURITY) }
        SidebarItem(Icons.Outlined.Devices, NavTab.DEVICES.label, selectedTab == NavTab.DEVICES) { onSelectTab(NavTab.DEVICES) }
        SidebarItem(Icons.Outlined.Movie, NavTab.SCENES.label, selectedTab == NavTab.SCENES) { onSelectTab(NavTab.SCENES) }
        SidebarItem(
            Icons.Outlined.GridView, NavTab.MORE.label, selectedTab == NavTab.MORE,
            badgeColor = if (updateAvailable) PanelColors.AmberAccent else null
        ) { onSelectTab(NavTab.MORE) }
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
            Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(28.dp))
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

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                Icon(Icons.Outlined.Lock, null, tint = PanelColors.AmberAccent, modifier = Modifier.size(30.dp))
            }
            Text("Dostęp administratora", color = PanelColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            Text(
                if (pinError) "Nieprawidłowy kod PIN!" else "Wpisz PIN administratora, aby otworzyć „Więcej”",
                color = if (pinError) PanelColors.Danger else PanelColors.TextSecondary,
                fontSize = 13.sp
            )
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                repeat(4) { idx ->
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    pinError -> PanelColors.Danger
                                    idx < pinInput.length -> PanelColors.AmberAccent
                                    else -> Color(0x33FFFFFF)
                                }
                            )
                    )
                }
            }
            val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"), listOf("DEL", "0", "OK"))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                rows.forEach { row ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { key ->
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(
                                        when (key) {
                                            "OK" -> PanelColors.Success.copy(alpha = 0.88f)
                                            "DEL" -> Color(0xFF2B2F39)
                                            else -> Color(0xCC242730)
                                        }
                                    )
                                    .border(1.dp, PanelColors.CardBorder, RoundedCornerShape(14.dp))
                                    .clickable {
                                        pinError = false
                                        when (key) {
                                            "DEL" -> if (pinInput.isNotEmpty()) pinInput = pinInput.dropLast(1)
                                            "OK" -> {
                                                if (!onUnlockWithPin(pinInput)) {
                                                    pinError = true
                                                    pinInput = ""
                                                }
                                            }
                                            else -> if (pinInput.length < 6) pinInput += key
                                        }
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                when (key) {
                                    "DEL" -> Icon(Icons.Outlined.Backspace, null, tint = Color.White)
                                    "OK" -> Icon(Icons.Outlined.Check, null, tint = Color.Black)
                                    else -> Text(key, color = PanelColors.TextPrimary, fontSize = 22.sp)
                                }
                            }
                        }
                    }
                }
            }
            TextButton(onClick = onCancel) { Text("Wróć na pulpit", color = PanelColors.TextSecondary) }
        }
    }
}

@Composable
private fun ScreensaverOverlay(
    nightClockMode: Boolean,
    onWake: () -> Unit
) {
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            val delayToNextMin = ((60 - now.second) * 1000L).coerceAtLeast(1000L)
            delay(delayToNextMin)
        }
    }

    val isNightHour = now.hour >= 22 || now.hour < 6
    val clockColor = if (nightClockMode && isNightHour) {
        Color(0x66B84A24) // przygaszony czerwono-bursztynowy zegar nocny
    } else {
        Color(0x38FFFFFF)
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
                text = now.format(DateTimeFormatter.ofPattern("HH:mm")),
                color = clockColor,
                fontSize = 88.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Dotknij ekran lub podejdź do panelu, aby wybudzić",
                color = Color(0x28FFFFFF),
                fontSize = 13.sp
            )
        }
    }
}
