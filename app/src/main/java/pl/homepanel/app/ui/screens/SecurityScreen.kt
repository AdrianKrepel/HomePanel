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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backspace
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.DirectionsRun
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.NightsStay
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Thermostat
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material.icons.outlined.Window
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.homepanel.app.data.ActivityLogEntry
import pl.homepanel.app.data.AlarmState
import pl.homepanel.app.data.AppSettings
import pl.homepanel.app.data.HaDomain
import pl.homepanel.app.data.HaEntity
import pl.homepanel.app.ui.components.GlassCard
import pl.homepanel.app.ui.theme.PanelColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun SecurityScreen(
    settings: AppSettings,
    entities: Map<String, HaEntity>,
    alarmState: AlarmState,
    countdown: Int,
    activityLog: List<ActivityLogEntry>,
    onArmAway: () -> Unit,
    onArmNight: () -> Unit,
    onCancelArming: () -> Unit,
    onDisarmWithPin: (String) -> Boolean,
    modifier: Modifier = Modifier
) {
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf(false) }

    val lightCount = entities.values.count { it.domain == HaDomain.LIGHT }
    val climateCount = entities.values.count { it.domain == HaDomain.CLIMATE }
    val coverCount = entities.values.count { it.domain == HaDomain.COVER }

    val statusColor = when (alarmState) {
        AlarmState.DISARMED -> PanelColors.Success
        AlarmState.ARMING -> PanelColors.AmberAccent
        AlarmState.ARMED_NIGHT -> PanelColors.VioletEnd
        AlarmState.ARMED_AWAY -> PanelColors.SosOrange
        AlarmState.TRIGGERED -> PanelColors.Danger
    }

    Row(
        modifier = modifier.fillMaxSize(),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Lewa kolumna: Status alarmu, scenariusze uzbrojenia i dziennik zdarzeń
        Column(
            modifier = Modifier
                .weight(0.56f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Karta statusu
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                statusColor.copy(alpha = 0.34f),
                                PanelColors.CardSurface
                            )
                        )
                    )
                    .border(1.dp, statusColor.copy(alpha = 0.55f), RoundedCornerShape(22.dp))
                    .padding(22.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(statusColor.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (alarmState == AlarmState.TRIGGERED) {
                                Icons.Outlined.Warning
                            } else {
                                Icons.Outlined.Shield
                            },
                            contentDescription = null,
                            tint = statusColor,
                            modifier = Modifier.size(38.dp)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Centrala alarmowa",
                            color = PanelColors.TextSecondary,
                            fontSize = 13.sp
                        )
                        Text(
                            text = if (alarmState == AlarmState.ARMING) {
                                "Uzbrajanie za $countdown s..."
                            } else {
                                alarmState.label
                            },
                            color = PanelColors.TextPrimary,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (alarmState == AlarmState.ARMING) {
                        Button(
                            onClick = onCancelArming,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF393D47))
                        ) {
                            Text("Anuluj", color = Color.White)
                        }
                    }
                }
            }

            // Podsumowanie akcji po aktywacji alarmu
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        "Po aktywacji alarmu panel wykona:",
                        color = PanelColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AlarmEffectBadge(
                            icon = Icons.Outlined.Lightbulb,
                            text = if (settings.alarmTurnOffAllLights) {
                                "Zgaś światła ($lightCount)"
                            } else "Światła bez zmian",
                            active = settings.alarmTurnOffAllLights,
                            modifier = Modifier.weight(1f)
                        )
                        AlarmEffectBadge(
                            icon = Icons.Outlined.Thermostat,
                            text = "Temp. ${String.format(Locale.US, "%.1f", settings.alarmAwayTemperature)}°C ($climateCount)",
                            active = true,
                            modifier = Modifier.weight(1f)
                        )
                        AlarmEffectBadge(
                            icon = Icons.Outlined.Window,
                            text = if (settings.alarmCloseCovers) {
                                "Zamknij rolety ($coverCount)"
                            } else "Rolety bez zmian",
                            active = settings.alarmCloseCovers,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = onArmAway,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PanelColors.SosOrange)
                        ) {
                            Icon(Icons.Outlined.DirectionsRun, null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Uzbrój (Poza domem)", color = Color.White, fontSize = 14.sp)
                        }
                        Button(
                            onClick = onArmNight,
                            modifier = Modifier
                                .weight(1f)
                                .height(52.dp),
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PanelColors.VioletStart)
                        ) {
                            Icon(Icons.Outlined.NightsStay, null, tint = Color.White)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Tryb Noc (${String.format(Locale.US, "%.1f", settings.alarmNightTemperature)}°C)",
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }

            // Dziennik zdarzeń
            GlassCard(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp)
                ) {
                    Text(
                        "Ostatnie zdarzenia",
                        color = PanelColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(activityLog.take(15)) { entry ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(
                                        if (entry.isAlert) PanelColors.Danger.copy(alpha = 0.14f)
                                        else Color(0x442A2D36)
                                    )
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = fmt.format(Date(entry.timestamp)),
                                    color = PanelColors.TextMuted,
                                    fontSize = 12.sp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = entry.title,
                                        color = if (entry.isAlert) Color(0xFFFFB2B2) else PanelColors.TextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = entry.details,
                                        color = PanelColors.TextSecondary,
                                        fontSize = 11.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Prawa kolumna: Klawiatura PIN do rozbrojenia
        GlassCard(
            modifier = Modifier
                .weight(0.44f)
                .fillMaxHeight()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (alarmState == AlarmState.DISARMED) {
                            "Kod PIN panelu"
                        } else {
                            "Wpisz PIN, aby rozbroić"
                        },
                        color = PanelColors.TextPrimary,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = if (pinError) "Nieprawidłowy kod PIN!" else "Domyślny PIN: ustawisz w Więcej",
                        color = if (pinError) PanelColors.Danger else PanelColors.TextMuted,
                        fontSize = 12.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    // Kropki PIN
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        repeat(4) { idx ->
                            val filled = idx < pinInput.length
                            Box(
                                modifier = Modifier
                                    .size(18.dp)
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
                }

                // Klawiatura numeryczna
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("DEL", "0", "OK")
                )
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    rows.forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            row.forEach { key ->
                                val isOk = key == "OK"
                                val isDel = key == "DEL"
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(64.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            when {
                                                isOk -> PanelColors.Success.copy(alpha = 0.85f)
                                                isDel -> Color(0xFF2B2F39)
                                                else -> Color(0xCC242730)
                                            }
                                        )
                                        .border(1.dp, PanelColors.CardBorder, RoundedCornerShape(16.dp))
                                        .clickable {
                                            pinError = false
                                            when (key) {
                                                "DEL" -> if (pinInput.isNotEmpty()) {
                                                    pinInput = pinInput.dropLast(1)
                                                }
                                                "OK" -> {
                                                    val ok = onDisarmWithPin(pinInput)
                                                    if (ok) {
                                                        pinInput = ""
                                                    } else {
                                                        pinError = true
                                                        pinInput = ""
                                                    }
                                                }
                                                else -> if (pinInput.length < 6) {
                                                    pinInput += key
                                                }
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        isDel -> Icon(
                                            Icons.Outlined.Backspace,
                                            contentDescription = "Usuń",
                                            tint = Color.White
                                        )
                                        isOk -> Icon(
                                            Icons.Outlined.Check,
                                            contentDescription = "Potwierdź",
                                            tint = Color.Black,
                                            modifier = Modifier.size(28.dp)
                                        )
                                        else -> Text(
                                            text = key,
                                            color = PanelColors.TextPrimary,
                                            fontSize = 24.sp,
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
}

@Composable
private fun AlarmEffectBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    text: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (active) PanelColors.AmberAccent.copy(alpha = 0.14f) else Color(0x44292D36)
            )
            .border(
                1.dp,
                if (active) PanelColors.AmberAccent.copy(alpha = 0.35f) else PanelColors.CardBorder,
                RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (active) PanelColors.AmberAccent else PanelColors.TextMuted,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = text,
            color = if (active) PanelColors.TextPrimary else PanelColors.TextMuted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
