package pl.homepanel.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import pl.homepanel.app.data.DashboardLayoutConfig
import pl.homepanel.app.data.DashboardWidgetConfig
import pl.homepanel.app.ui.theme.PanelColors
import java.util.Locale

@Composable
fun DashboardEditToolbar(
    layout: DashboardLayoutConfig,
    onAdjustColumn: (colIndex: Int, delta: Float) -> Unit,
    onAdjustGap: (deltaDp: Int) -> Unit,
    onReset: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xE81C2029))
            .border(1.dp, PanelColors.AmberAccent.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "Tryb edycji",
                color = PanelColors.AmberAccent,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
            MiniAdjustChip("Kol.1 ${(layout.col1Weight * 100).toInt()}%", { onAdjustColumn(0, -0.03f) }, { onAdjustColumn(0, 0.03f) })
            MiniAdjustChip("Kol.2 ${(layout.col2Weight * 100).toInt()}%", { onAdjustColumn(1, -0.03f) }, { onAdjustColumn(1, 0.03f) })
            MiniAdjustChip("Kol.3 ${(layout.col3Weight * 100).toInt()}%", { onAdjustColumn(2, -0.03f) }, { onAdjustColumn(2, 0.03f) })
            MiniAdjustChip("Odstęp ${layout.cardGapDp}", { onAdjustGap(-2) }, { onAdjustGap(2) })
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = onReset, shape = RoundedCornerShape(10.dp)) {
                Text("Reset", fontSize = 11.sp)
            }
            Button(
                onClick = onDone,
                colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent),
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Gotowe", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun MiniAdjustChip(
    label: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0xFF282C36))
            .border(1.dp, PanelColors.CardBorder, RoundedCornerShape(8.dp))
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            "−",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onMinus)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
        Text(label, color = PanelColors.TextSecondary, fontSize = 10.sp)
        Text(
            "+",
            color = PanelColors.AmberAccent,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier
                .clip(RoundedCornerShape(6.dp))
                .clickable(onClick = onPlus)
                .padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun EditableWidgetFrame(
    widget: DashboardWidgetConfig,
    isEditMode: Boolean,
    cornerRadius: Dp,
    onResizeHeight: (delta: Float) -> Unit,
    onResizeScale: (delta: Float) -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onMoveColumn: () -> Unit,
    onEdit: () -> Unit,
    onHide: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .then(
                if (isEditMode) {
                    Modifier.border(2.dp, PanelColors.AmberAccent.copy(alpha = 0.85f), shape)
                } else {
                    Modifier
                }
            )
    ) {
        Box(modifier = Modifier.fillMaxSize(), content = content)

        if (isEditMode) {
            // Półprzezroczysta nakładka edycji widgetu (tylko Administrator)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(shape)
                    .background(Color(0x5508090C))
            ) {
                // Górny pasek: tytuł widgetu + edytuj + ukryj
                Row(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .background(Color(0xCC151821))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = widget.title.ifBlank { DashboardLayoutConfig.defaultLabel(widget.id) },
                        color = PanelColors.AmberAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        SmallOverlayBtn(onClick = onMoveUp) {
                            Icon(Icons.Outlined.ArrowUpward, "Wyżej", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                        SmallOverlayBtn(onClick = onMoveDown) {
                            Icon(Icons.Outlined.ArrowDownward, "Niżej", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                        SmallOverlayBtn(onClick = onMoveColumn) {
                            Icon(Icons.Outlined.SwapHoriz, "Przenieś do kolumny", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                        SmallOverlayBtn(onClick = onEdit, bg = PanelColors.AmberAccent) {
                            Icon(Icons.Outlined.Edit, "Edytuj", tint = Color.Black, modifier = Modifier.size(14.dp))
                        }
                        SmallOverlayBtn(onClick = onHide, bg = PanelColors.Danger.copy(alpha = 0.85f)) {
                            Icon(Icons.Outlined.Close, "Ukryj", tint = Color.White, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // Dolny pasek: szybkie zwiększanie/zmniejszanie wysokości i skali!
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xDD171A22))
                        .border(1.dp, PanelColors.CardBorderStrong, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Wys−",
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { onResizeHeight(-0.12f) }.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                    Text(
                        "Wys+",
                        color = PanelColors.AmberAccent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onResizeHeight(0.12f) }.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        "A−",
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier.clickable { onResizeScale(-0.08f) }.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                    Text(
                        "A+",
                        color = PanelColors.Info,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { onResizeScale(0.08f) }.padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SmallOverlayBtn(
    onClick: () -> Unit,
    bg: Color = Color(0xFF2B2F3B),
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(24.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
fun WidgetEditorDialog(
    widget: DashboardWidgetConfig,
    onDismiss: () -> Unit,
    onSave: (DashboardWidgetConfig) -> Unit
) {
    var title by remember(widget.id) { mutableStateOf(widget.title) }
    var subtitle by remember(widget.id) { mutableStateOf(widget.subtitle) }
    var entityId by remember(widget.id) { mutableStateOf(widget.entityId) }
    var column by remember(widget.id) { mutableIntStateOf(widget.column) }
    var sizeWeight by remember(widget.id) { mutableFloatStateOf(widget.sizeWeight) }
    var contentScale by remember(widget.id) { mutableFloatStateOf(widget.contentScale) }
    var visible by remember(widget.id) { mutableStateOf(widget.visible) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1D24),
        title = {
            Text(
                "Edytuj widget: ${DashboardLayoutConfig.defaultLabel(widget.id)}",
                color = PanelColors.TextPrimary,
                fontSize = 17.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Własny tytuł (opcjonalny)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Podtytuł / pokój (opcjonalny)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (widget.id in setOf(
                        DashboardLayoutConfig.WIDGET_COVER,
                        DashboardLayoutConfig.WIDGET_DIMMER,
                        DashboardLayoutConfig.WIDGET_SCENES,
                        DashboardLayoutConfig.WIDGET_CLOCK
                    )
                ) {
                    OutlinedTextField(
                        value = entityId,
                        onValueChange = { entityId = it },
                        label = { Text("Powiązana encja HA (opcjonalnie)") },
                        placeholder = { Text("np. light.kuchnia_led / cover.salon_zaslony") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Text("Kolumna na pulpicie:", color = PanelColors.TextSecondary, fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    listOf(0 to "Kol. 1", 1 to "Kol. 2", 2 to "Kol. 3").forEach { (idx, lbl) ->
                        val sel = column == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (sel) PanelColors.AmberAccent else Color(0xFF282C36))
                                .clickable { column = idx }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = if (sel) Color.Black else Color.White, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        }
                    }
                }

                Text("Wysokość widgetu: ${String.format(Locale.US, "%.2f", sizeWeight)}×", color = PanelColors.TextSecondary, fontSize = 12.sp)
                Slider(
                    value = sizeWeight,
                    onValueChange = { sizeWeight = it },
                    valueRange = 0.35f..2.2f,
                    colors = SliderDefaults.colors(thumbColor = PanelColors.AmberAccent, activeTrackColor = PanelColors.AmberAccent)
                )

                Text("Skala czcionek i ikon: ${String.format(Locale.US, "%.2f", contentScale)}×", color = PanelColors.TextSecondary, fontSize = 12.sp)
                Slider(
                    value = contentScale,
                    onValueChange = { contentScale = it },
                    valueRange = 0.75f..1.45f,
                    colors = SliderDefaults.colors(thumbColor = PanelColors.Info, activeTrackColor = PanelColors.Info)
                )

                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Widget widoczny na pulpicie", color = PanelColors.TextPrimary, fontSize = 13.sp)
                    Switch(
                        checked = visible,
                        onCheckedChange = { visible = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = PanelColors.AmberAccent)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        widget.copy(
                            title = title.trim(),
                            subtitle = subtitle.trim(),
                            entityId = entityId.trim(),
                            column = column,
                            sizeWeight = sizeWeight,
                            contentScale = contentScale,
                            visible = visible
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent)
            ) {
                Text("Zapisz", color = Color.Black, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj", color = PanelColors.TextSecondary)
            }
        }
    )
}
