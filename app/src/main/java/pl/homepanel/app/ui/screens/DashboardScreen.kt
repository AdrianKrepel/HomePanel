package pl.homepanel.app.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.homepanel.app.data.AlarmState
import pl.homepanel.app.data.AppSettings
import pl.homepanel.app.data.CustomModeTile
import pl.homepanel.app.data.DailyForecast
import pl.homepanel.app.data.HaDomain
import pl.homepanel.app.data.HaEntity
import pl.homepanel.app.data.HomeMode
import pl.homepanel.app.data.PanelAutomation
import pl.homepanel.app.data.SensorStatus
import pl.homepanel.app.data.TabletHealth
import pl.homepanel.app.data.WeatherInfo
import pl.homepanel.app.ui.components.AlarmWaveBadge
import pl.homepanel.app.ui.components.CurtainSwitchArt
import pl.homepanel.app.ui.components.GlassCard
import pl.homepanel.app.ui.components.LightDetailDialog
import pl.homepanel.app.ui.components.PendantLampArt
import pl.homepanel.app.ui.components.WeatherArt
import pl.homepanel.app.ui.theme.PanelColors
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun DashboardScreen(
    settings: AppSettings,
    entities: Map<String, HaEntity>,
    weather: WeatherInfo,
    tabletHealth: TabletHealth,
    homeMode: HomeMode,
    alarmState: AlarmState,
    automations: List<PanelAutomation>,
    sensorStatus: SensorStatus,
    onSelectHomeMode: (HomeMode) -> Unit,
    onToggleCustomMode: (String) -> Unit,
    onUpdateCustomMode: (CustomModeTile) -> Unit,
    onOpenDevicesFilter: (HaDomain?) -> Unit,
    onOpenScenes: () -> Unit,
    onOpenSecurity: () -> Unit,
    onToggleEntity: (String) -> Unit,
    onSetCoverPosition: (String, Int) -> Unit,
    onStopCover: (String) -> Unit,
    onSetLightBrightness: (String, Int, Int?) -> Unit,
    onActivateScene: (String) -> Unit,
    onSetClimateTemperature: (String, Double) -> Unit,
    onMediaPlayPause: (String) -> Unit,
    onMediaNext: (String) -> Unit,
    onMediaPrevious: (String) -> Unit,
    onOpenCamera: (String?) -> Unit,
    onOpenHistory: (HaEntity) -> Unit,
    onToggleAutomation: (String) -> Unit,
    onRunAutomation: (PanelAutomation) -> Unit,
    onOpenWeatherFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pagerState = rememberPagerState(pageCount = { 2 })

    var editingTile by remember { mutableStateOf<CustomModeTile?>(null) }
    var coverDialogEntity by remember { mutableStateOf<HaEntity?>(null) }
    var lightDialogEntity by remember { mutableStateOf<HaEntity?>(null) }

    Column(modifier = modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) { page ->
            when (page) {
                0 -> DashboardMainPage(
                    settings = settings,
                    entities = entities,
                    weather = weather,
                    homeMode = homeMode,
                    alarmState = alarmState,
                    onSelectHomeMode = onSelectHomeMode,
                    onToggleCustomMode = onToggleCustomMode,
                    onLongPressCustomMode = { editingTile = it },
                    onOpenDevicesFilter = onOpenDevicesFilter,
                    onOpenScenes = onOpenScenes,
                    onToggleEntity = onToggleEntity,
                    onOpenCoverDialog = { coverDialogEntity = it },
                    onOpenLightDialog = { lightDialogEntity = it },
                    onSetLightBrightness = { id, pct -> onSetLightBrightness(id, pct, null) },
                    onActivateScene = onActivateScene,
                    onWeatherClick = onOpenWeatherFullscreen
                )

                else -> DashboardSecondPage(
                    entities = entities,
                    tabletHealth = tabletHealth,
                    alarmState = alarmState,
                    automations = automations,
                    sensorStatus = sensorStatus,
                    onSetClimateTemperature = onSetClimateTemperature,
                    onMediaPlayPause = onMediaPlayPause,
                    onMediaNext = onMediaNext,
                    onMediaPrevious = onMediaPrevious,
                    onOpenCamera = { onOpenCamera(null) },
                    onOpenHistory = onOpenHistory,
                    onToggleAutomation = onToggleAutomation,
                    onRunAutomation = onRunAutomation,
                    onOpenSecurity = onOpenSecurity
                )
            }
        }

        // Dolny wskaźnik stron (bursztynowy aktywny pasek jak na zdjęciu)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp, bottom = 2.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(2) { index ->
                val isSelected = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .height(4.dp)
                        .width(if (isSelected) 34.dp else 18.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(
                            if (isSelected) PanelColors.AmberAccent else Color(0x55FFFFFF)
                        )
                )
            }
        }
    }

    // Dialog edycji trybu własnego (long-press)
    editingTile?.let { tile ->
        var title by remember(tile.id) { mutableStateOf(tile.title) }
        var sceneId by remember(tile.id) { mutableStateOf(tile.linkedSceneId) }
        var entityId by remember(tile.id) { mutableStateOf(tile.linkedEntityId) }
        AlertDialog(
            onDismissRequest = { editingTile = null },
            containerColor = Color(0xFF1D2026),
            title = { Text("Edytuj tryb własny", color = PanelColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Nazwa kafelka") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = sceneId,
                        onValueChange = { sceneId = it },
                        label = { Text("ID sceny HA (np. scene.kino_domowe)") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = entityId,
                        onValueChange = { entityId = it },
                        label = { Text("Opcjonalne ID encji HA") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateCustomMode(
                            tile.copy(
                                title = title.ifBlank { tile.title },
                                linkedSceneId = sceneId.trim(),
                                linkedEntityId = entityId.trim()
                            )
                        )
                        editingTile = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent)
                ) {
                    Text("Zapisz", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { editingTile = null }) {
                    Text("Anuluj", color = PanelColors.TextSecondary)
                }
            }
        )
    }

    // Dialog pozycji rolety / zasłony
    coverDialogEntity?.let { cover ->
        var pos by remember(cover.entityId) {
            mutableFloatStateOf((cover.currentPosition ?: if (cover.isOn) 100 else 0).toFloat())
        }
        AlertDialog(
            onDismissRequest = { coverDialogEntity = null },
            containerColor = Color(0xFF1D2026),
            title = { Text(cover.friendlyName, color = PanelColors.TextPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        "Pozycja otwarcia: ${pos.toInt()}%",
                        color = PanelColors.TextSecondary,
                        fontSize = 15.sp
                    )
                    Slider(
                        value = pos,
                        onValueChange = { pos = it },
                        valueRange = 0f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = PanelColors.AmberAccent,
                            activeTrackColor = PanelColors.AmberAccent
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSetCoverPosition(cover.entityId, 0)
                                coverDialogEntity = null
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF343842))
                        ) {
                            Text("Zamknij", color = Color.White, fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                onStopCover(cover.entityId)
                                coverDialogEntity = null
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = PanelColors.Danger.copy(alpha = 0.85f))
                        ) {
                            Text("STOP", color = Color.White, fontSize = 12.sp)
                        }
                        Button(
                            onClick = {
                                onSetCoverPosition(cover.entityId, 100)
                                coverDialogEntity = null
                            },
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent)
                        ) {
                            Text("Otwórz", color = Color.Black, fontSize = 12.sp)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSetCoverPosition(cover.entityId, pos.toInt())
                        coverDialogEntity = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent)
                ) {
                    Text("Ustaw", color = Color.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { coverDialogEntity = null }) {
                    Text("Zamknij okno", color = PanelColors.TextSecondary)
                }
            }
        )
    }

    lightDialogEntity?.let { light ->
        LightDetailDialog(
            entity = light,
            onDismiss = { lightDialogEntity = null },
            onApply = { pct, kelvin -> onSetLightBrightness(light.entityId, pct, kelvin) }
        )
    }
}

@Composable
private fun DashboardMainPage(
    settings: AppSettings,
    entities: Map<String, HaEntity>,
    weather: WeatherInfo,
    homeMode: HomeMode,
    alarmState: AlarmState,
    onSelectHomeMode: (HomeMode) -> Unit,
    onToggleCustomMode: (String) -> Unit,
    onLongPressCustomMode: (CustomModeTile) -> Unit,
    onOpenDevicesFilter: (HaDomain?) -> Unit,
    onOpenScenes: () -> Unit,
    onToggleEntity: (String) -> Unit,
    onOpenCoverDialog: (HaEntity) -> Unit,
    onOpenLightDialog: (HaEntity) -> Unit,
    onSetLightBrightness: (String, Int) -> Unit,
    onActivateScene: (String) -> Unit,
    onWeatherClick: () -> Unit
) {
    val activeSwitches = entities.values.count { it.domain == HaDomain.SWITCH && it.isOn }
    val openCovers = entities.values.count { it.domain == HaDomain.COVER && !it.state.equals("closed", ignoreCase = true) }
    val totalCovers = entities.values.count { it.domain == HaDomain.COVER }
    val activeLights = entities.values.count { it.domain == HaDomain.LIGHT && it.isOn }

    val featuredCover = entities[settings.featuredCoverEntityId]
        ?: entities.values.firstOrNull { it.domain == HaDomain.COVER }

    val featuredDimmer = entities[settings.featuredDimmerEntityId]
        ?: entities.values.firstOrNull { it.domain == HaDomain.LIGHT }

    val featuredScene = entities[settings.featuredSceneEntityId]
        ?: entities.values.firstOrNull { it.domain == HaDomain.SCENE }

    Row(
        modifier = Modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // === KOLUMNA 1: Zegar + Pogoda oraz liczniki ===
        Column(
            modifier = Modifier
                .weight(0.32f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            ClockWeatherCard(
                weather = weather,
                onClick = onWeatherClick,
                modifier = Modifier
                    .weight(0.67f)
                    .fillMaxWidth()
            )
            StatusCountersCard(
                switchesCount = activeSwitches,
                coversCount = if (totalCovers > 0) openCovers else 0,
                lightsCount = activeLights,
                onClickSwitches = { onOpenDevicesFilter(HaDomain.SWITCH) },
                onClickCovers = { onOpenDevicesFilter(HaDomain.COVER) },
                onClickLights = { onOpenDevicesFilter(HaDomain.LIGHT) },
                modifier = Modifier
                    .weight(0.33f)
                    .fillMaxWidth()
            )
        }

        // === KOLUMNA 2: Tryb Domu (złoty) + siatka 2x2 Customize Mode ===
        Column(
            modifier = Modifier
                .weight(0.31f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            HomeModeCard(
                currentMode = homeMode,
                alarmState = alarmState,
                onSelectMode = onSelectHomeMode,
                modifier = Modifier
                    .weight(0.36f)
                    .fillMaxWidth()
            )
            CustomModesGridCard(
                modes = settings.customModes.take(4),
                onToggleMode = onToggleCustomMode,
                onLongPressMode = onLongPressCustomMode,
                modifier = Modifier
                    .weight(0.64f)
                    .fillMaxWidth()
            )
        }

        // === KOLUMNA 3: Zasłony, Sceny, Ściemniacz ===
        Column(
            modifier = Modifier
                .weight(0.37f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            CoverFeatureCard(
                entity = featuredCover,
                onToggle = {
                    featuredCover?.let { onToggleEntity(it.entityId) }
                },
                onMore = {
                    featuredCover?.let(onOpenCoverDialog)
                },
                modifier = Modifier
                    .weight(0.31f)
                    .fillMaxWidth()
            )
            ScenesFeatureCard(
                sceneName = featuredScene?.friendlyName ?: "Ulubiona scena",
                onRunFavorite = {
                    featuredScene?.let { onActivateScene(it.entityId) } ?: onOpenScenes()
                },
                onOpenAll = onOpenScenes,
                modifier = Modifier
                    .weight(0.31f)
                    .fillMaxWidth()
            )
            DimmerFeatureCard(
                entity = featuredDimmer,
                onToggle = { featuredDimmer?.let { onToggleEntity(it.entityId) } },
                onMore = { featuredDimmer?.let(onOpenLightDialog) },
                onBrightnessChange = { pct -> featuredDimmer?.let { onSetLightBrightness(it.entityId, pct) } },
                modifier = Modifier
                    .weight(0.38f)
                    .fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ClockWeatherCard(
    weather: WeatherInfo,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalDateTime.now()
            val delayMs = ((60 - now.second) * 1000L).coerceAtLeast(1000L)
            delay(delayMs)
        }
    }

    val hourText = now.format(DateTimeFormatter.ofPattern("HH"))
    val minuteText = now.format(DateTimeFormatter.ofPattern("mm"))
    val dateText = now.format(DateTimeFormatter.ofPattern("d MMM EEEE", Locale("pl", "PL")))

    GlassCard(
        modifier = modifier.clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(20.dp)
        ) {
            // Ilustracja pogody po prawej stronie (dotknij, aby otworzyć prognozę)
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                WeatherArt(
                    condition = weather.condition,
                    modifier = Modifier.size(width = 122.dp, height = 100.dp)
                )
                Text(
                    text = "Prognoza ›",
                    color = PanelColors.AmberAccent.copy(alpha = 0.85f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            // Duży, pogrubiony zegar pionowy (HH nad mm)
            Column(
                modifier = Modifier.align(Alignment.TopStart),
                verticalArrangement = Arrangement.spacedBy((-18).dp)
            ) {
                Text(
                    text = hourText,
                    color = PanelColors.TextPrimary,
                    fontSize = 78.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-3).sp
                )
                Text(
                    text = minuteText,
                    color = PanelColors.TextPrimary,
                    fontSize = 78.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-3).sp
                )
            }

            // Data + temperatura na dole
            Column(
                modifier = Modifier.align(Alignment.BottomStart),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = dateText,
                    color = PanelColors.TextSecondary,
                    fontSize = 14.sp,
                    maxLines = 1
                )
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "${String.format(Locale.US, "%.1f", weather.temperature)}°",
                        color = PanelColors.TextPrimary,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (weather.outdoorTemperature != null &&
                        kotlin.math.abs(weather.outdoorTemperature - weather.temperature) >= 0.4
                    ) {
                        Text(
                            text = "zewn. ${String.format(Locale.US, "%.1f", weather.outdoorTemperature)}°",
                            color = PanelColors.TextSecondary,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Pełnoekranowy widok prognozy pogody na najbliższe dni z dużymi ikonami.
 * - Brak górnego bloku z temp. bieżącą i brak przycisku "Zamknij".
 * - Kliknięcie poza kartami dni (lub panelem szczegółów) zamyka prognozę i wraca na pulpit.
 * - Kliknięcie w dowolny dzień pokazuje szczegółowe informacje dla tego dnia.
 */
@Composable
fun WeatherFullscreenOverlay(
    weather: WeatherInfo,
    forecast: List<DailyForecast>,
    onDismiss: () -> Unit
) {
    var selectedDayIndex by remember { mutableStateOf<Int?>(null) }
    val selectedDay = selectedDayIndex?.let { forecast.getOrNull(it) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xF507080C))
            .clickable(
                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            )
    ) {
        // Delikatne ciepło-niebieskie poświaty w tle
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x36F5A132),
                            Color(0x203B5FD9),
                            Color.Transparent
                        ),
                        center = Offset(520f, 340f),
                        radius = 860f
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (forecast.isEmpty()) {
                GlassCard(
                    modifier = Modifier
                        .fillMaxWidth(0.6f)
                        .height(140.dp)
                        .clickable(
                            interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                            indication = null,
                            onClick = {}
                        )
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Brak danych prognozy z encji pogody Home Assistant.",
                            color = PanelColors.TextSecondary,
                            fontSize = 16.sp
                        )
                    }
                }
            } else {
                // Panel szczegółów dla klikniętego dnia
                if (selectedDay != null) {
                    GlassCard(
                        backgroundColor = Color(0xD91E222D),
                        borderColor = PanelColors.AmberAccent.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 18.dp)
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                                onClick = {}
                            )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 18.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(24.dp)
                        ) {
                            WeatherArt(
                                condition = selectedDay.condition,
                                modifier = Modifier.size(width = 112.dp, height = 94.dp)
                            )
                            Column(
                                modifier = Modifier.weight(0.95f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = selectedDay.dateLabel,
                                    color = PanelColors.AmberAccent,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = weatherConditionLabelPl(selectedDay.condition),
                                    color = PanelColors.TextPrimary,
                                    fontSize = 16.sp
                                )
                                Row(
                                    verticalAlignment = Alignment.Bottom,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.0f", selectedDay.tempHigh)}°",
                                        color = PanelColors.AmberAccent,
                                        fontSize = 36.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "/ ${String.format(Locale.US, "%.0f", selectedDay.tempLow)}°",
                                        color = PanelColors.TextSecondary,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Light
                                    )
                                    selectedDay.feelsLikeHigh?.let {
                                        Text(
                                            text = "odczuwalna ${String.format(Locale.US, "%.1f", it)}°",
                                            color = PanelColors.TextMuted,
                                            fontSize = 13.sp,
                                            modifier = Modifier.padding(bottom = 5.dp)
                                        )
                                    }
                                }
                            }

                            // Siatka szczegółowych parametrów
                            Column(
                                modifier = Modifier.weight(1.5f),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    WeatherDetailTile(
                                        label = "Opady",
                                        value = buildString {
                                            append(selectedDay.precipitationProb?.let { "$it%" } ?: "—")
                                            selectedDay.precipitationMm?.let {
                                                append(" (${String.format(Locale.US, "%.1f", it)} mm)")
                                            }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    WeatherDetailTile(
                                        label = "Wiatr",
                                        value = buildString {
                                            append(selectedDay.windSpeed?.let { "${it.toInt()} km/h" } ?: "—")
                                            selectedDay.windBearing?.let { append(" $it") }
                                        },
                                        modifier = Modifier.weight(1f)
                                    )
                                    WeatherDetailTile(
                                        label = "Wilgotność",
                                        value = selectedDay.humidity?.let { "$it%" } ?: "—",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    WeatherDetailTile(
                                        label = "Ciśnienie",
                                        value = selectedDay.pressure?.let { "$it hPa" } ?: "—",
                                        modifier = Modifier.weight(1f)
                                    )
                                    WeatherDetailTile(
                                        label = "Zachmurzenie",
                                        value = selectedDay.cloudCoverage?.let { "$it%" } ?: "—",
                                        modifier = Modifier.weight(1f)
                                    )
                                    WeatherDetailTile(
                                        label = "Indeks UV",
                                        value = selectedDay.uvIndex?.let { String.format(Locale.US, "%.1f", it) } ?: "—",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // 7 kafelków dni na całą szerokość ekranu (responsywna wysokość weight() dla 1024x600+)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .height(if (selectedDay != null) 225.dp else 300.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    forecast.take(7).forEachIndexed { index, day ->
                        val isSelected = selectedDayIndex == index
                        val isToday = index == 0
                        GlassCard(
                            backgroundColor = when {
                                isSelected -> Color(0xE0333545)
                                isToday -> Color(0xCC2C2E3A)
                                else -> PanelColors.CardSurface
                            },
                            borderColor = when {
                                isSelected -> PanelColors.AmberAccent
                                isToday -> PanelColors.AmberAccent.copy(alpha = 0.45f)
                                else -> PanelColors.CardBorder
                            },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                    indication = null,
                                    onClick = {
                                        selectedDayIndex = if (isSelected) null else index
                                    }
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = day.dateLabel,
                                    color = if (isSelected || isToday) PanelColors.AmberAccent else PanelColors.TextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                // Duża ikona pogody dla każdego dnia
                                WeatherArt(
                                    condition = day.condition,
                                    modifier = Modifier.size(
                                        width = if (selectedDay != null) 96.dp else 112.dp,
                                        height = if (selectedDay != null) 82.dp else 96.dp
                                    )
                                )

                                Text(
                                    text = weatherConditionLabelPl(day.condition),
                                    color = PanelColors.TextSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "${String.format(Locale.US, "%.0f", day.tempHigh)}°",
                                        color = PanelColors.AmberAccent,
                                        fontSize = 26.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.0f", day.tempLow)}°",
                                        color = PanelColors.TextSecondary,
                                        fontSize = 19.sp,
                                        fontWeight = FontWeight.Light
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherDetailTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x66272B36))
            .border(1.dp, PanelColors.CardBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(text = label, color = PanelColors.TextMuted, fontSize = 11.sp)
        Text(
            text = value,
            color = PanelColors.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun weatherConditionLabelPl(condition: String): String = when (condition.lowercase()) {
    "sunny", "clear-night" -> "Słonecznie"
    "partlycloudy" -> "Część. pochm."
    "cloudy" -> "Pochmurno"
    "rainy", "pouring" -> "Deszcz"
    "snowy", "snowy-rainy" -> "Śnieg"
    "lightning", "lightning-rainy" -> "Burza"
    "fog" -> "Mgła"
    "windy", "windy-variant" -> "Wietrznie"
    else -> "Zmiennie"
}

@Composable
private fun StatusCountersCard(
    switchesCount: Int,
    coversCount: Int,
    lightsCount: Int,
    onClickSwitches: () -> Unit,
    onClickCovers: () -> Unit,
    onClickLights: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            CounterCell(
                icon = Icons.Outlined.ToggleOn,
                count = switchesCount,
                onClick = onClickSwitches,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight(0.68f)
                    .background(PanelColors.CardBorder)
            )
            CounterCell(
                icon = Icons.Outlined.Window,
                count = coversCount,
                onClick = onClickCovers,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight(0.68f)
                    .background(PanelColors.CardBorder)
            )
            CounterCell(
                icon = Icons.Outlined.Lightbulb,
                count = lightsCount,
                onClick = onClickLights,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun CounterCell(
    icon: ImageVector,
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PanelColors.TextPrimary.copy(alpha = 0.88f),
            modifier = Modifier.size(30.dp)
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = count.toString(),
            color = PanelColors.TextPrimary,
            fontSize = 22.sp,
            fontWeight = FontWeight.Light
        )
    }
}

@Composable
private fun HomeModeCard(
    currentMode: HomeMode,
    alarmState: AlarmState,
    onSelectMode: (HomeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAlert = alarmState == AlarmState.TRIGGERED
    val shape = RoundedCornerShape(22.dp)
    val bgBrush = if (isAlert) {
        Brush.linearGradient(
            colors = listOf(Color(0xFFEF4E4E), Color(0xFFB71C1C)),
            start = Offset.Zero,
            end = Offset(500f, 300f)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(PanelColors.AmberStart, PanelColors.AmberEnd),
            start = Offset.Zero,
            end = Offset(500f, 320f)
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(1.dp, Color(0x44FFFFFF), shape)
            .padding(16.dp)
    ) {
        // Subtelny skośny połysk w tle (jak na zdjęciu)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0x28FFFFFF),
                            Color.Transparent,
                            Color(0x18FFFFFF)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Tryb Domu",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Normal
                    )
                    if (alarmState != AlarmState.DISARMED) {
                        Text(
                            text = alarmState.label,
                            color = Color(0xEEFFF5DF),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                AlarmWaveBadge(color = Color.White.copy(alpha = 0.9f))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeCircleButton(
                    icon = Icons.Outlined.Home,
                    contentDescription = "W domu",
                    active = currentMode == HomeMode.HOME && alarmState == AlarmState.DISARMED,
                    onClick = { onSelectMode(HomeMode.HOME) }
                )
                ModeCircleButton(
                    icon = Icons.Outlined.NightsStay,
                    contentDescription = "Noc",
                    active = currentMode == HomeMode.NIGHT,
                    onClick = { onSelectMode(HomeMode.NIGHT) }
                )
                ModeCircleButton(
                    icon = Icons.Outlined.DirectionsRun,
                    contentDescription = "Poza domem (Alarm)",
                    active = currentMode == HomeMode.AWAY || alarmState == AlarmState.ARMED_AWAY,
                    onClick = { onSelectMode(HomeMode.AWAY) }
                )
            }
        }
    }
}

@Composable
private fun ModeCircleButton(
    icon: ImageVector,
    contentDescription: String,
    active: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (active) Color.White else Color.Transparent,
        label = "mode_bg"
    )
    val tint by animateColorAsState(
        targetValue = if (active) PanelColors.AmberEnd else Color.White,
        label = "mode_tint"
    )
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(bg.copy(alpha = if (active) 0.92f else 0f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(28.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CustomModesGridCard(
    modes: List<CustomModeTile>,
    onToggleMode: (String) -> Unit,
    onLongPressMode: (CustomModeTile) -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier,
        backgroundColor = Color(0x9E191B21)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                modes.getOrNull(0)?.let { tile ->
                    CustomModeTileBox(
                        tile = tile,
                        onClick = { onToggleMode(tile.id) },
                        onLongClick = { onLongPressMode(tile) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                modes.getOrNull(1)?.let { tile ->
                    CustomModeTileBox(
                        tile = tile,
                        onClick = { onToggleMode(tile.id) },
                        onLongClick = { onLongPressMode(tile) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                modes.getOrNull(2)?.let { tile ->
                    CustomModeTileBox(
                        tile = tile,
                        onClick = { onToggleMode(tile.id) },
                        onLongClick = { onLongPressMode(tile) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
                modes.getOrNull(3)?.let { tile ->
                    CustomModeTileBox(
                        tile = tile,
                        onClick = { onToggleMode(tile.id) },
                        onLongClick = { onLongPressMode(tile) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CustomModeTileBox(
    tile: CustomModeTile,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val bgBrush = if (tile.isActive) {
        Brush.linearGradient(
            colors = listOf(PanelColors.VioletStart, PanelColors.VioletEnd)
        )
    } else {
        Brush.linearGradient(
            colors = listOf(Color(0xD824262C), Color(0xD81E2026))
        )
    }

    Box(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(
                width = 1.dp,
                color = if (tile.isActive) Color(0x55FFFFFF) else PanelColors.CardBorder,
                shape = shape
            )
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(10.dp)
    ) {
        AlarmWaveBadge(
            color = if (tile.isActive) Color.White.copy(alpha = 0.85f) else Color(0x66FFFFFF),
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(16.dp)
        )

        Column(
            modifier = Modifier.align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Favorite,
                contentDescription = null,
                tint = if (tile.isActive) Color.White.copy(alpha = 0.9f) else Color(0x66FFFFFF),
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = tile.title,
                color = if (tile.isActive) Color.White else PanelColors.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CoverFeatureCard(
    entity: HaEntity?,
    onToggle: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isOpen = entity?.let { !it.state.equals("closed", ignoreCase = true) } ?: false
    val pos = entity?.currentPosition
    GlassCard(
        modifier = modifier.clickable(onClick = onToggle)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.align(Alignment.TopStart)) {
                Text(
                    text = entity?.friendlyName ?: "Somfy Zasłony",
                    color = PanelColors.TextPrimary,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildString {
                        append(entity?.area?.ifBlank { "salon" } ?: "salon")
                        if (pos != null) append(" • $pos%")
                    },
                    color = PanelColors.TextSecondary,
                    fontSize = 13.sp
                )
            }

            IconButton(
                onClick = onMore,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(28.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.MoreHoriz,
                    contentDescription = "Ustaw pozycję",
                    tint = PanelColors.TextSecondary
                )
            }

            CurtainSwitchArt(
                isOpen = isOpen,
                size = 54.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp)
            )
        }
    }
}

@Composable
private fun ScenesFeatureCard(
    sceneName: String,
    onRunFavorite: () -> Unit,
    onOpenAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    GlassCard(
        modifier = modifier.clickable(onClick = onOpenAll)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(18.dp)
        ) {
            Column(modifier = Modifier.align(Alignment.TopStart)) {
                Text(
                    text = "Sceny",
                    color = PanelColors.TextPrimary,
                    fontSize = 18.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = sceneName,
                    color = PanelColors.TextSecondary,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Charakterystyczny złoty zaokrąglony kwadrat z sercem
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(end = 6.dp)
                    .size(54.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFFFFDDA0), PanelColors.SceneYellow)
                        )
                    )
                    .clickable(onClick = onRunFavorite),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Favorite,
                    contentDescription = "Uruchom scenę",
                    tint = Color(0xFF232018),
                    modifier = Modifier.size(28.dp)
                )
            }
        }
    }
}

@Composable
private fun DimmerFeatureCard(
    entity: HaEntity?,
    onToggle: () -> Unit,
    onMore: () -> Unit,
    onBrightnessChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val pct = entity?.brightnessPercent ?: 0
    val frac = pct / 100f
    var sliderVal by remember(pct) { mutableFloatStateOf(pct.toFloat()) }
    val shape = RoundedCornerShape(22.dp)

    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        PanelColors.CardSurface,
                        PanelColors.DimmerGlow.copy(alpha = 0.08f + 0.34f * frac)
                    )
                )
            )
            .border(1.dp, PanelColors.CardBorder, shape)
            .padding(18.dp)
    ) {
        IconButton(
            onClick = onMore,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(28.dp)
        ) {
            Icon(Icons.Outlined.MoreHoriz, contentDescription = "Jasność i barwa CCT", tint = PanelColors.TextSecondary)
        }

        // Lampa wisząca po prawej stronie (kliknięcie włącza/wyłącza)
        PendantLampArt(
            brightnessFraction = sliderVal / 100f,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(width = 92.dp, height = 96.dp)
                .clickable(onClick = onToggle)
        )

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = entity?.friendlyName ?: "Ściemniacz",
                    color = PanelColors.TextPrimary,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entity?.area?.ifBlank { "salon" } ?: "salon"} • ${sliderVal.toInt()}%",
                    color = PanelColors.TextSecondary,
                    fontSize = 13.sp
                )
            }

            // Pasek jasności w pigułce
            Row(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .height(42.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x52181A1E))
                    .border(1.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.WbSunny,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Slider(
                    value = sliderVal,
                    onValueChange = { sliderVal = it },
                    onValueChangeFinished = { onBrightnessChange(sliderVal.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = PanelColors.AmberAccent,
                        inactiveTrackColor = Color(0x44FFFFFF)
                    )
                )
            }
        }
    }
}

/**
 * Druga strona pulpitu: termostaty, energia/PV, odtwarzacz mediów, kamera,
 * kalendarz/zadania, automatyzacje, bateria tabletu i czujniki obecności.
 */
@Composable
private fun DashboardSecondPage(
    entities: Map<String, HaEntity>,
    tabletHealth: TabletHealth,
    alarmState: AlarmState,
    automations: List<PanelAutomation>,
    sensorStatus: SensorStatus,
    onSetClimateTemperature: (String, Double) -> Unit,
    onMediaPlayPause: (String) -> Unit,
    onMediaNext: (String) -> Unit,
    onMediaPrevious: (String) -> Unit,
    onOpenCamera: () -> Unit,
    onOpenHistory: (HaEntity) -> Unit,
    onToggleAutomation: (String) -> Unit,
    onRunAutomation: (PanelAutomation) -> Unit,
    onOpenSecurity: () -> Unit
) {
    val climates = entities.values.filter { it.domain == HaDomain.CLIMATE }
    val energySensors = entities.values.filter { it.isEnergySensor }.take(3)
    val mediaPlayer = entities.values.firstOrNull { it.domain == HaDomain.MEDIA_PLAYER }
    val calendarItem = entities.values.firstOrNull { it.domain == HaDomain.CALENDAR }
    val todoItem = entities.values.firstOrNull { it.domain == HaDomain.TODO }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Wiersz 1: Termostaty + Energia/PV
        Row(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            climates.take(2).forEach { climate ->
                val target = climate.targetTemperature ?: 21.0
                GlassCard(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(climate.friendlyName, color = PanelColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("Pokój: ${String.format(Locale.US, "%.1f", climate.currentTemperature ?: target)}°C", color = PanelColors.TextSecondary, fontSize = 12.sp)
                            }
                            Icon(Icons.Outlined.Thermostat, null, tint = PanelColors.AmberAccent)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = { onSetClimateTemperature(climate.entityId, target - 0.5) },
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(Color(0xFF2B2F38))
                            ) { Icon(Icons.Outlined.Remove, null, tint = Color.White) }
                            Text("${String.format(Locale.US, "%.1f", target)}°C", color = PanelColors.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Light)
                            IconButton(
                                onClick = { onSetClimateTemperature(climate.entityId, target + 0.5) },
                                modifier = Modifier.size(40.dp).clip(CircleShape).background(PanelColors.AmberAccent)
                            ) { Icon(Icons.Outlined.Add, null, tint = Color.Black) }
                        }
                    }
                }
            }

            // Karta Energii / Fotowoltaiki (kliknięcie otwiera wykres 24h)
            GlassCard(
                modifier = Modifier
                    .weight(1.1f)
                    .fillMaxHeight()
                    .clickable { energySensors.firstOrNull()?.let(onOpenHistory) }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Outlined.Bolt, null, tint = PanelColors.Success, modifier = Modifier.size(20.dp))
                        Text("Energia i PV (wykres 24h)", color = PanelColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                    if (energySensors.isEmpty()) {
                        Text("Brak czujników W / kW / kWh", color = PanelColors.TextMuted, fontSize = 12.sp)
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            energySensors.forEach { s ->
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onOpenHistory(s) }
                                        .padding(4.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("${s.state} ${s.unitOfMeasurement}", color = PanelColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(s.friendlyName, color = PanelColors.TextMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Wiersz 2: Media Player + Kalendarz/Zadania + Automatyzacje / Kamera / Bateria
        Row(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Lewa kolumna: Szybkie automatyzacje
            GlassCard(
                modifier = Modifier
                    .weight(0.45f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Bolt, null, tint = PanelColors.AmberAccent, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Automatyzacje", color = PanelColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                        }
                        IconButton(onClick = onOpenCamera, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Videocam, contentDescription = "Podgląd kamery", tint = PanelColors.Info)
                        }
                    }
                    automations.take(3).forEach { auto ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0x55292D36))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(auto.name, color = PanelColors.TextPrimary, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            IconButton(onClick = { onRunAutomation(auto) }, modifier = Modifier.size(30.dp)) {
                                Icon(Icons.Outlined.PlayArrow, null, tint = PanelColors.AmberAccent, modifier = Modifier.size(18.dp))
                            }
                            Switch(
                                checked = auto.enabled,
                                onCheckedChange = { onToggleAutomation(auto.id) },
                                colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PanelColors.AmberAccent)
                            )
                        }
                    }
                }
            }

            // Środkowa kolumna: Odtwarzacz mediów + Kalendarz / Lista zakupów
            Column(
                modifier = Modifier
                    .weight(0.30f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.MusicNote, null, tint = PanelColors.VioletEnd, modifier = Modifier.size(18.dp))
                            Text(
                                mediaPlayer?.mediaTitle?.ifBlank { mediaPlayer.friendlyName } ?: "Brak odtwarzacza",
                                color = PanelColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (mediaPlayer != null) {
                            Text(mediaPlayer.mediaArtist.ifBlank { mediaPlayer.state }, color = PanelColors.TextMuted, fontSize = 11.sp, maxLines = 1)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                                IconButton(onClick = { onMediaPrevious(mediaPlayer.entityId) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Outlined.SkipPrevious, null, tint = Color.White)
                                }
                                IconButton(
                                    onClick = { onMediaPlayPause(mediaPlayer.entityId) },
                                    modifier = Modifier.size(36.dp).clip(CircleShape).background(PanelColors.AmberAccent)
                                ) {
                                    Icon(
                                        if (mediaPlayer.state.equals("playing", true)) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                                        null, tint = Color.Black
                                    )
                                }
                                IconButton(onClick = { onMediaNext(mediaPlayer.entityId) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Outlined.SkipNext, null, tint = Color.White)
                                }
                            }
                        }
                    }
                }

                GlassCard(modifier = Modifier.weight(0.9f).fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.CalendarMonth, null, tint = PanelColors.AmberAccent, modifier = Modifier.size(17.dp))
                            Text("Domowy terminarz", color = PanelColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            calendarItem?.attributes?.get("message") ?: "Brak nadchodzących wydarzeń",
                            color = PanelColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            todoItem?.let { "Zakupy: ${it.attributes["summary"] ?: it.state}" } ?: "",
                            color = PanelColors.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // Prawa kolumna: Alarm + Bateria tabletu i czujniki
            Column(
                modifier = Modifier
                    .weight(0.25f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                GlassCard(modifier = Modifier.weight(0.9f).fillMaxWidth().clickable(onClick = onOpenSecurity)) {
                    Row(modifier = Modifier.fillMaxSize().padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Outlined.Shield, null, tint = if (alarmState == AlarmState.DISARMED) PanelColors.Success else PanelColors.Danger, modifier = Modifier.size(28.dp))
                        Column {
                            Text("Alarm", color = PanelColors.TextMuted, fontSize = 11.sp)
                            Text(alarmState.label, color = PanelColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                GlassCard(modifier = Modifier.weight(1.1f).fillMaxWidth()) {
                    Column(modifier = Modifier.fillMaxSize().padding(14.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.Start) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(
                                if (tabletHealth.isCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd,
                                null,
                                tint = if (tabletHealth.batteryPercent < 20) PanelColors.Danger else PanelColors.Success,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("Bateria ${tabletHealth.batteryPercent}%", color = PanelColors.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        Text("${String.format(Locale.US, "%.1f", tabletHealth.temperatureCelsius)}°C • ${tabletHealth.wifiSsid}", color = PanelColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Icon(Icons.Outlined.Sensors, null, tint = PanelColors.Info, modifier = Modifier.size(15.dp))
                            Text("${sensorStatus.lastLightLux?.toInt() ?: "—"} lx • ruch ${sensorStatus.lastMotionScore.toInt()}", color = PanelColors.TextMuted, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}
