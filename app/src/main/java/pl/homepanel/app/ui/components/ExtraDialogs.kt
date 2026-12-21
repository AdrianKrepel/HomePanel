package pl.homepanel.app.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import pl.homepanel.app.data.HaEntity
import pl.homepanel.app.data.HistoryPoint
import pl.homepanel.app.ui.theme.PanelColors
import java.util.Locale

@Composable
fun HistoryChartDialog(
    title: String,
    unit: String,
    points: List<HistoryPoint>,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1D24),
        title = {
            Column {
                Text(title, color = PanelColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text("Historia ostatnich 24 godzin", color = PanelColors.TextSecondary, fontSize = 12.sp)
            }
        },
        text = {
            if (points.size < 2) {
                Text("Brak wystarczającej liczby punktów historii.", color = PanelColors.TextSecondary)
            } else {
                val minVal = points.minOf { it.value }
                val maxVal = points.maxOf { it.value }
                val range = (maxVal - minVal).takeIf { it > 0.001 } ?: 1.0
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            "Min: ${String.format(Locale.US, "%.1f", minVal)} $unit",
                            color = PanelColors.Info,
                            fontSize = 12.sp
                        )
                        Text(
                            "Max: ${String.format(Locale.US, "%.1f", maxVal)} $unit",
                            color = PanelColors.AmberAccent,
                            fontSize = 12.sp
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0x8811131A))
                            .padding(12.dp)
                    ) {
                        val w = size.width
                        val h = size.height
                        val stepX = w / (points.size - 1)
                        val linePath = Path()
                        val fillPath = Path()

                        points.forEachIndexed { idx, pt ->
                            val x = idx * stepX
                            val norm = ((pt.value - minVal) / range).toFloat()
                            val y = h - (norm * h)
                            if (idx == 0) {
                                linePath.moveTo(x, y)
                                fillPath.moveTo(x, h)
                                fillPath.lineTo(x, y)
                            } else {
                                linePath.lineTo(x, y)
                                fillPath.lineTo(x, y)
                            }
                            if (idx == points.lastIndex) {
                                fillPath.lineTo(x, h)
                                fillPath.close()
                            }
                            drawCircle(PanelColors.AmberAccent, radius = 3.5f, center = Offset(x, y))
                        }

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                listOf(PanelColors.AmberAccent.copy(alpha = 0.35f), Color.Transparent)
                            )
                        )
                        drawPath(
                            path = linePath,
                            color = PanelColors.AmberAccent,
                            style = Stroke(width = 4f, cap = StrokeCap.Round)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(points.first().timestampLabel, color = PanelColors.TextMuted, fontSize = 11.sp)
                        Text(points[points.size / 2].timestampLabel, color = PanelColors.TextMuted, fontSize = 11.sp)
                        Text(points.last().timestampLabel, color = PanelColors.TextMuted, fontSize = 11.sp)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent)
            ) {
                Text("Zamknij", color = Color.Black, fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@Composable
fun LightDetailDialog(
    entity: HaEntity,
    onDismiss: () -> Unit,
    onApply: (brightnessPct: Int, colorTempKelvin: Int?) -> Unit
) {
    var bright by remember(entity.entityId) { mutableFloatStateOf(entity.brightnessPercent.toFloat()) }
    val hasCct = entity.colorTempKelvin != null
    var kelvin by remember(entity.entityId) {
        mutableFloatStateOf((entity.colorTempKelvin ?: 3500).toFloat())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1D24),
        title = {
            Text(entity.friendlyName, color = PanelColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Jasność: ${bright.toInt()}%", color = PanelColors.TextSecondary, fontSize = 13.sp)
                Slider(
                    value = bright,
                    onValueChange = { bright = it },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = PanelColors.AmberAccent
                    )
                )
                if (hasCct) {
                    Text(
                        "Temperatura barwowa: ${kelvin.toInt()} K (ciepła ↔ zimna)",
                        color = PanelColors.TextSecondary,
                        fontSize = 13.sp
                    )
                    Slider(
                        value = kelvin,
                        onValueChange = { kelvin = it },
                        valueRange = entity.minColorTempKelvin.toFloat()..entity.maxColorTempKelvin.toFloat(),
                        colors = SliderDefaults.colors(
                            thumbColor = Color.White,
                            activeTrackColor = Color(0xFFFFD080),
                            inactiveTrackColor = Color(0xFF7CB9FF)
                        )
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onApply(bright.toInt(), if (hasCct) kelvin.toInt() else null)
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent)
            ) {
                Text("Ustaw", color = Color.Black, fontWeight = FontWeight.SemiBold)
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
fun CameraFullscreenOverlay(
    cameraEntityId: String,
    cameraTitle: String,
    isDemoMode: Boolean,
    fetchSnapshot: suspend (String) -> ByteArray?,
    onDismiss: () -> Unit
) {
    var bitmapBytes by remember(cameraEntityId) { mutableStateOf<ByteArray?>(null) }

    LaunchedEffect(cameraEntityId, isDemoMode) {
        if (isDemoMode) return@LaunchedEffect
        while (true) {
            val bytes = fetchSnapshot(cameraEntityId)
            if (bytes != null) bitmapBytes = bytes
            delay(1500L)
        }
    }

    val imageBitmap = remember(bitmapBytes) {
        bitmapBytes?.let { b ->
            runCatching { BitmapFactory.decodeByteArray(b, 0, b.size)?.asImageBitmap() }.getOrNull()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xEE050609))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss
            ),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            backgroundColor = Color(0xE01B1E26),
            borderColor = PanelColors.AmberAccent.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxWidth(0.84f)
                .height(480.dp)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Outlined.Videocam, null, tint = PanelColors.AmberAccent)
                        Text(cameraTitle, color = PanelColors.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Text(
                        "Dotknij poza oknem, aby zamknąć",
                        color = PanelColors.TextMuted,
                        fontSize = 12.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF0A0B0F))
                        .border(1.dp, PanelColors.CardBorder, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (imageBitmap != null) {
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = cameraTitle,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Videocam, null, tint = PanelColors.TextMuted, modifier = Modifier.size(48.dp))
                            Text(
                                text = if (isDemoMode) {
                                    "Tryb demo: po połączeniu z Home Assistant zobaczysz tu obraz z $cameraEntityId"
                                } else {
                                    "Ładowanie obrazu z kamery $cameraEntityId..."
                                },
                                color = PanelColors.TextSecondary,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
