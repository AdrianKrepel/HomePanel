package pl.homepanel.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Window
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.homepanel.app.data.HaDomain
import pl.homepanel.app.data.HaEntity
import pl.homepanel.app.ui.components.GlassCard
import pl.homepanel.app.ui.components.LightDetailDialog
import pl.homepanel.app.ui.theme.PanelColors
import java.util.Locale

@Composable
fun DevicesScreen(
    entities: Map<String, HaEntity>,
    selectedFilter: HaDomain?,
    onSelectFilter: (HaDomain?) -> Unit,
    onToggleEntity: (String) -> Unit,
    onSetLightBrightness: (String, Int, Int?) -> Unit,
    onSetCoverPosition: (String, Int) -> Unit,
    onStopCover: (String) -> Unit,
    onSetClimateTemperature: (String, Double) -> Unit,
    onMediaPlayPause: (String) -> Unit,
    onMediaNext: (String) -> Unit,
    onMediaPrevious: (String) -> Unit,
    onMediaSetVolume: (String, Float) -> Unit,
    onOpenCamera: (String) -> Unit,
    onOpenHistory: (HaEntity) -> Unit,
    onTurnOffAllLights: () -> Unit,
    onCloseAllCovers: () -> Unit,
    onOpenAllCovers: () -> Unit,
    modifier: Modifier = Modifier
) {
    var search by remember { mutableStateOf("") }
    var lightDetail by remember { mutableStateOf<HaEntity?>(null) }

    val supportedDomains = listOf(
        null to "Wszystkie",
        HaDomain.LIGHT to "Oświetlenie",
        HaDomain.SWITCH to "Przełączniki",
        HaDomain.COVER to "Rolety",
        HaDomain.CLIMATE to "Ogrzewanie",
        HaDomain.MEDIA_PLAYER to "Media",
        HaDomain.CAMERA to "Kamery",
        HaDomain.SENSOR to "Czujniki",
        HaDomain.BINARY_SENSOR to "Binarne"
    )

    val displayDomains = remember {
        setOf(
            HaDomain.LIGHT, HaDomain.SWITCH, HaDomain.COVER, HaDomain.CLIMATE,
            HaDomain.MEDIA_PLAYER, HaDomain.CAMERA, HaDomain.SENSOR, HaDomain.BINARY_SENSOR
        )
    }

    val filtered = remember(entities, selectedFilter, search) {
        val q = search.trim().lowercase()
        entities.values
            .filter { entity ->
                (if (selectedFilter == null) entity.domain in displayDomains else entity.domain == selectedFilter) &&
                    (q.isEmpty() || entity.friendlyName.lowercase().contains(q) || entity.area.lowercase().contains(q))
            }
            .sortedWith(compareBy({ it.area }, { it.friendlyName }))
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                placeholder = { Text("Szukaj urządzenia lub pokoju...", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier.width(240.dp)
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                items(supportedDomains) { (domain, label) ->
                    val active = selectedFilter == domain
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (active) PanelColors.AmberAccent else Color(0xAA21242B))
                            .border(1.dp, if (active) PanelColors.AmberAccent else PanelColors.CardBorder, RoundedCornerShape(12.dp))
                            .clickable { onSelectFilter(domain) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(label, color = if (active) Color.Black else PanelColors.TextPrimary, fontSize = 12.sp, fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(onClick = onTurnOffAllLights, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B2F39)), shape = RoundedCornerShape(10.dp)) {
                    Text("Zgaś", color = Color.White, fontSize = 11.sp)
                }
                Button(onClick = onCloseAllCovers, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B2F39)), shape = RoundedCornerShape(10.dp)) {
                    Text("Zamknij", color = Color.White, fontSize = 11.sp)
                }
                Button(onClick = onOpenAllCovers, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2B2F39)), shape = RoundedCornerShape(10.dp)) {
                    Text("Otwórz", color = Color.White, fontSize = 11.sp)
                }
            }
        }

        if (filtered.isEmpty()) {
            GlassCard(modifier = Modifier.fillMaxSize()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Brak urządzeń pasujących do filtra", color = PanelColors.TextSecondary)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 250.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { it.entityId }) { entity ->
                    DeviceEntityCard(
                        entity = entity,
                        onToggle = { onToggleEntity(entity.entityId) },
                        onOpenLightDetail = { lightDetail = entity },
                        onSetLightBrightness = { pct -> onSetLightBrightness(entity.entityId, pct, null) },
                        onSetCoverPosition = { pos -> onSetCoverPosition(entity.entityId, pos) },
                        onStopCover = { onStopCover(entity.entityId) },
                        onSetClimateTemperature = { t -> onSetClimateTemperature(entity.entityId, t) },
                        onMediaPlayPause = { onMediaPlayPause(entity.entityId) },
                        onMediaNext = { onMediaNext(entity.entityId) },
                        onMediaPrevious = { onMediaPrevious(entity.entityId) },
                        onMediaSetVolume = { v -> onMediaSetVolume(entity.entityId, v) },
                        onOpenCamera = { onOpenCamera(entity.entityId) },
                        onOpenHistory = { onOpenHistory(entity) }
                    )
                }
            }
        }
    }

    lightDetail?.let { light ->
        LightDetailDialog(
            entity = light,
            onDismiss = { lightDetail = null },
            onApply = { pct, kelvin -> onSetLightBrightness(light.entityId, pct, kelvin) }
        )
    }
}

@Composable
private fun DeviceEntityCard(
    entity: HaEntity,
    onToggle: () -> Unit,
    onOpenLightDetail: () -> Unit,
    onSetLightBrightness: (Int) -> Unit,
    onSetCoverPosition: (Int) -> Unit,
    onStopCover: () -> Unit,
    onSetClimateTemperature: (Double) -> Unit,
    onMediaPlayPause: () -> Unit,
    onMediaNext: () -> Unit,
    onMediaPrevious: () -> Unit,
    onMediaSetVolume: (Float) -> Unit,
    onOpenCamera: () -> Unit,
    onOpenHistory: () -> Unit
) {
    val active = entity.isOn
    val accent = when (entity.domain) {
        HaDomain.LIGHT -> if (active) PanelColors.AmberAccent else PanelColors.TextMuted
        HaDomain.SWITCH -> if (active) PanelColors.Success else PanelColors.TextMuted
        HaDomain.COVER -> if (active) PanelColors.Info else PanelColors.TextMuted
        HaDomain.CLIMATE -> PanelColors.SosOrangeBright
        HaDomain.MEDIA_PLAYER -> PanelColors.VioletEnd
        HaDomain.CAMERA -> PanelColors.Info
        else -> PanelColors.VioletEnd
    }

    val icon = when (entity.domain) {
        HaDomain.LIGHT -> Icons.Outlined.Lightbulb
        HaDomain.SWITCH -> Icons.Outlined.ToggleOn
        HaDomain.COVER -> Icons.Outlined.Window
        HaDomain.CLIMATE -> Icons.Outlined.Thermostat
        HaDomain.MEDIA_PLAYER -> Icons.Outlined.MusicNote
        HaDomain.CAMERA -> Icons.Outlined.Videocam
        else -> Icons.Outlined.Sensors
    }

    GlassCard(
        backgroundColor = if (active && entity.domain != HaDomain.SENSOR) Color(0xD0262A34) else PanelColors.CardSurface,
        borderColor = if (active && entity.domain != HaDomain.SENSOR) accent.copy(alpha = 0.45f) else PanelColors.CardBorder
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Box(
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) { Icon(icon, null, tint = accent, modifier = Modifier.size(20.dp)) }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(entity.friendlyName, color = PanelColors.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(entity.area.ifBlank { entity.domain.label }, color = PanelColors.TextMuted, fontSize = 11.sp)
                    }
                }

                when (entity.domain) {
                    HaDomain.LIGHT, HaDomain.SWITCH -> Switch(
                        checked = entity.isOn,
                        onCheckedChange = { onToggle() },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = accent)
                    )
                    HaDomain.COVER -> Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Button(onClick = onStopCover, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3A3032)), shape = RoundedCornerShape(8.dp)) {
                            Text("STOP", color = Color.White, fontSize = 10.sp)
                        }
                        Button(onClick = onToggle, colors = ButtonDefaults.buttonColors(containerColor = if (active) accent else Color(0xFF313540)), shape = RoundedCornerShape(8.dp)) {
                            Text(if (active) "Zamknij" else "Otwórz", color = if (active) Color.Black else Color.White, fontSize = 10.sp)
                        }
                    }
                    HaDomain.CAMERA -> Button(onClick = onOpenCamera, colors = ButtonDefaults.buttonColors(containerColor = accent), shape = RoundedCornerShape(10.dp)) {
                        Text("Podgląd", color = Color.Black, fontSize = 11.sp)
                    }
                    HaDomain.SENSOR -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("${entity.state}${entity.unitOfMeasurement}", color = PanelColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = onOpenHistory, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.ShowChart, contentDescription = "Wykres 24h", tint = PanelColors.AmberAccent, modifier = Modifier.size(18.dp))
                        }
                    }
                    HaDomain.BINARY_SENSOR -> Text(
                        if (entity.isOn) "Wykryto" else "Brak",
                        color = if (entity.isOn) PanelColors.AmberAccent else PanelColors.Success,
                        fontSize = 12.sp, fontWeight = FontWeight.Medium
                    )
                    else -> Unit
                }
            }

            when (entity.domain) {
                HaDomain.LIGHT -> {
                    val pct = entity.brightnessPercent
                    var valPct by remember(pct) { mutableFloatStateOf(pct.toFloat()) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Slider(
                            value = valPct, onValueChange = { valPct = it },
                            onValueChangeFinished = { onSetLightBrightness(valPct.toInt()) },
                            valueRange = 0f..100f, modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = PanelColors.AmberAccent)
                        )
                        Text("${valPct.toInt()}%", color = PanelColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.width(30.dp))
                        IconButton(onClick = onOpenLightDetail, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Outlined.Tune, contentDescription = "Barwa CCT", tint = PanelColors.TextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                HaDomain.COVER -> {
                    val pos = entity.currentPosition ?: if (entity.isOn) 100 else 0
                    var valPos by remember(pos) { mutableFloatStateOf(pos.toFloat()) }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Slider(
                            value = valPos, onValueChange = { valPos = it },
                            onValueChangeFinished = { onSetCoverPosition(valPos.toInt()) },
                            valueRange = 0f..100f, modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = PanelColors.Info)
                        )
                        Text("${valPos.toInt()}%", color = PanelColors.TextSecondary, fontSize = 11.sp, modifier = Modifier.width(32.dp))
                    }
                }
                HaDomain.CLIMATE -> {
                    val target = entity.targetTemperature ?: 21.0
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { onSetClimateTemperature(target - 0.5) }, modifier = Modifier.size(34.dp).clip(CircleShape).background(Color(0xFF2D313B))) {
                            Icon(Icons.Outlined.Remove, null, tint = Color.White)
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${String.format(Locale.US, "%.1f", target)}°C", color = PanelColors.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Light)
                            Text("Pokój: ${String.format(Locale.US, "%.1f", entity.currentTemperature ?: target)}°C", color = PanelColors.TextMuted, fontSize = 10.sp)
                        }
                        IconButton(onClick = { onSetClimateTemperature(target + 0.5) }, modifier = Modifier.size(34.dp).clip(CircleShape).background(PanelColors.AmberAccent)) {
                            Icon(Icons.Outlined.Add, null, tint = Color.Black)
                        }
                    }
                }
                HaDomain.MEDIA_PLAYER -> {
                    var vol by remember(entity.volumeLevel) { mutableFloatStateOf(entity.volumeLevel ?: 0.5f) }
                    Text(entity.mediaTitle.ifBlank { entity.state }, color = PanelColors.TextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onMediaPrevious, modifier = Modifier.size(32.dp)) { Icon(Icons.Outlined.SkipPrevious, null, tint = Color.White) }
                        IconButton(onClick = onMediaPlayPause, modifier = Modifier.size(34.dp).clip(CircleShape).background(PanelColors.AmberAccent)) {
                            Icon(if (entity.state.equals("playing", true)) Icons.Outlined.Pause else Icons.Outlined.PlayArrow, null, tint = Color.Black)
                        }
                        IconButton(onClick = onMediaNext, modifier = Modifier.size(32.dp)) { Icon(Icons.Outlined.SkipNext, null, tint = Color.White) }
                        Slider(
                            value = vol, onValueChange = { vol = it },
                            onValueChangeFinished = { onMediaSetVolume(vol) },
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = PanelColors.VioletEnd)
                        )
                    }
                }
                else -> Spacer(modifier = Modifier.height(2.dp))
            }
        }
    }
}
