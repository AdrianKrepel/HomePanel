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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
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
import pl.homepanel.app.data.ActionType
import pl.homepanel.app.data.AutomationAction
import pl.homepanel.app.data.HaDomain
import pl.homepanel.app.data.HaEntity
import pl.homepanel.app.data.PanelAutomation
import pl.homepanel.app.data.TriggerType
import pl.homepanel.app.ui.components.GlassCard
import pl.homepanel.app.ui.theme.PanelColors

@Composable
fun ScenesAutomationsScreen(
    entities: Map<String, HaEntity>,
    automations: List<PanelAutomation>,
    isDemoMode: Boolean,
    onActivateScene: (String) -> Unit,
    onSaveAutomation: (PanelAutomation) -> Unit,
    onToggleAutomation: (String) -> Unit,
    onDeleteAutomation: (String) -> Unit,
    onRunAutomation: (PanelAutomation) -> Unit,
    onSyncAutomationToHa: (PanelAutomation) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedSubTab by remember { mutableIntStateOf(1) } // 0 = Sceny, 1 = Automatyzacje
    var showBuilderDialog by remember { mutableStateOf(false) }

    val scenes = remember(entities) {
        entities.values.filter { it.domain == HaDomain.SCENE }.sortedBy { it.friendlyName }
    }

    Column(
        modifier = modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Górny pasek zakładek: Sceny / Automatyzacje + przycisk + Nowa automatyzacja
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xB81D2026))
                    .border(1.dp, PanelColors.CardBorder, RoundedCornerShape(16.dp))
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                SubTabPill(
                    label = "Sceny HA (${scenes.size})",
                    selected = selectedSubTab == 0,
                    onClick = { selectedSubTab = 0 }
                )
                SubTabPill(
                    label = "Automatyzacje panelu (${automations.size})",
                    selected = selectedSubTab == 1,
                    onClick = { selectedSubTab = 1 }
                )
            }

            if (selectedSubTab == 1) {
                Button(
                    onClick = { showBuilderDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Outlined.Add, null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Nowa automatyzacja", color = Color.Black, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        if (selectedSubTab == 0) {
            // Siatka scen Home Assistant
            if (scenes.isEmpty()) {
                GlassCard(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Brak scen (scene.*) w Home Assistant", color = PanelColors.TextSecondary)
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 230.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(scenes, key = { it.entityId }) { scene ->
                        GlassCard(
                            modifier = Modifier
                                .height(126.dp)
                                .clickable { onActivateScene(scene.entityId) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = scene.friendlyName,
                                        color = PanelColors.TextPrimary,
                                        fontSize = 17.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Dotknij, aby uruchomić",
                                        color = PanelColors.TextMuted,
                                        fontSize = 12.sp
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(Color(0xFFFFDDA0), PanelColors.SceneYellow)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Outlined.Favorite,
                                        contentDescription = null,
                                        tint = Color(0xFF232018),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Lista automatyzacji panelu
            if (automations.isEmpty()) {
                GlassCard(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            "Brak automatyzacji. Kliknij „Nowa automatyzacja”, aby utworzyć pierwszą.",
                            color = PanelColors.TextSecondary
                        )
                    }
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(automations, key = { it.id }) { auto ->
                        AutomationRowCard(
                            automation = auto,
                            isDemoMode = isDemoMode,
                            onToggle = { onToggleAutomation(auto.id) },
                            onRun = { onRunAutomation(auto) },
                            onSyncToHa = { onSyncAutomationToHa(auto) },
                            onDelete = { onDeleteAutomation(auto.id) }
                        )
                    }
                }
            }
        }
    }

    if (showBuilderDialog) {
        AutomationBuilderDialog(
            entities = entities,
            onDismiss = { showBuilderDialog = false },
            onSave = { newAuto ->
                onSaveAutomation(newAuto)
                showBuilderDialog = false
            }
        )
    }
}

@Composable
private fun SubTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) PanelColors.AmberAccent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp)
    ) {
        Text(
            text = label,
            color = if (selected) Color.Black else PanelColors.TextPrimary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

@Composable
private fun AutomationRowCard(
    automation: PanelAutomation,
    isDemoMode: Boolean,
    onToggle: () -> Unit,
    onRun: () -> Unit,
    onSyncToHa: () -> Unit,
    onDelete: () -> Unit
) {
    GlassCard(
        borderColor = if (automation.enabled) {
            PanelColors.AmberAccent.copy(alpha = 0.35f)
        } else {
            PanelColors.CardBorder
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (automation.enabled) PanelColors.AmberAccent.copy(alpha = 0.18f)
                        else Color(0xFF282B33)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (automation.triggerType == TriggerType.TIME) {
                        Icons.Outlined.Schedule
                    } else {
                        Icons.Outlined.Bolt
                    },
                    contentDescription = null,
                    tint = if (automation.enabled) PanelColors.AmberAccent else PanelColors.TextMuted
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = automation.name,
                        color = PanelColors.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (automation.syncedToHomeAssistant) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(PanelColors.Success.copy(alpha = 0.2f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("W HA", color = PanelColors.Success, fontSize = 10.sp)
                        }
                    }
                }

                val triggerDesc = when (automation.triggerType) {
                    TriggerType.TIME -> "Wyzwalacz: codziennie o ${automation.triggerTime}"
                    TriggerType.ENTITY_STATE -> "Wyzwalacz: ${automation.triggerEntityId} → ${automation.triggerState}"
                    else -> "Wyzwalacz: ${automation.triggerType.label}"
                }
                Text(triggerDesc, color = PanelColors.TextSecondary, fontSize = 12.sp)

                val actionsDesc = automation.actions.joinToString(" • ") { a ->
                    when (a.type) {
                        ActionType.SET_TEMPERATURE -> "Temp. ${a.value.ifBlank { "18.0" }}°C"
                        ActionType.LIGHT_ON -> "Włącz światło ${a.value.ifBlank { "80" }}%"
                        ActionType.RUN_SCENE -> "Scena: ${a.targetEntityId.substringAfter('.')}"
                        else -> a.type.label
                    }
                }
                Text(
                    "Akcje: ${actionsDesc.ifBlank { "brak" }}",
                    color = PanelColors.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = onRun) {
                Icon(Icons.Outlined.PlayArrow, contentDescription = "Testuj teraz", tint = PanelColors.AmberAccent)
            }

            if (!isDemoMode) {
                OutlinedButton(
                    onClick = onSyncToHa,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(Icons.Outlined.CloudUpload, null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Wyślij do HA", fontSize = 11.sp)
                }
            } else {
                IconButton(onClick = onSyncToHa) {
                    Icon(
                        Icons.Outlined.CloudUpload,
                        contentDescription = "Wyślij do HA",
                        tint = PanelColors.TextMuted
                    )
                }
            }

            IconButton(onClick = onDelete) {
                Icon(Icons.Outlined.Delete, contentDescription = "Usuń", tint = PanelColors.Danger.copy(alpha = 0.8f))
            }

            Switch(
                checked = automation.enabled,
                onCheckedChange = { onToggle() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = PanelColors.AmberAccent
                )
            )
        }
    }
}

@Composable
private fun AutomationBuilderDialog(
    entities: Map<String, HaEntity>,
    onDismiss: () -> Unit,
    onSave: (PanelAutomation) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var triggerType by remember { mutableStateOf(TriggerType.ALARM_ARMED) }
    var triggerTime by remember { mutableStateOf("22:30") }
    var triggerEntityId by remember { mutableStateOf("") }
    var triggerState by remember { mutableStateOf("on") }

    var actionTypeToAdd by remember { mutableStateOf(ActionType.ALL_LIGHTS_OFF) }
    var actionTarget by remember { mutableStateOf("") }
    var actionValue by remember { mutableStateOf("18.0") }
    val selectedActions = remember {
        mutableStateListOf(
            AutomationAction(ActionType.ALL_LIGHTS_OFF),
            AutomationAction(ActionType.SET_TEMPERATURE, value = "18.0")
        )
    }

    val entitySuggestions = remember(entities, actionTypeToAdd) {
        when (actionTypeToAdd) {
            ActionType.LIGHT_ON, ActionType.LIGHT_OFF ->
                entities.values.filter { it.domain == HaDomain.LIGHT }
            ActionType.SET_TEMPERATURE ->
                entities.values.filter { it.domain == HaDomain.CLIMATE }
            ActionType.CLOSE_COVERS, ActionType.OPEN_COVERS ->
                entities.values.filter { it.domain == HaDomain.COVER }
            ActionType.RUN_SCENE ->
                entities.values.filter { it.domain == HaDomain.SCENE }
            ActionType.SWITCH_ON, ActionType.SWITCH_OFF ->
                entities.values.filter { it.domain == HaDomain.SWITCH }
            else -> emptyList()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF1A1D24),
        title = {
            Text(
                "Utwórz automatyzację z panelu",
                color = PanelColors.TextPrimary,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nazwa automatyzacji") },
                    placeholder = { Text("np. Wieczorne wygaszenie domu") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("1. Wyzwalacz (KIEDY):", color = PanelColors.AmberAccent, fontSize = 13.sp)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TriggerType.entries) { type ->
                        val active = triggerType == type
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) PanelColors.AmberAccent else Color(0xFF282C36)
                                )
                                .clickable { triggerType = type }
                                .padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Text(
                                type.label,
                                color = if (active) Color.Black else PanelColors.TextPrimary,
                                fontSize = 11.sp
                            )
                        }
                    }
                }

                when (triggerType) {
                    TriggerType.TIME -> {
                        OutlinedTextField(
                            value = triggerTime,
                            onValueChange = { triggerTime = it },
                            label = { Text("Godzina (HH:mm)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    TriggerType.ENTITY_STATE -> {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = triggerEntityId,
                                onValueChange = { triggerEntityId = it },
                                label = { Text("ID encji HA") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f)
                            )
                            OutlinedTextField(
                                value = triggerState,
                                onValueChange = { triggerState = it },
                                label = { Text("Stan docelowy") },
                                singleLine = true,
                                modifier = Modifier.weight(0.6f)
                            )
                        }
                    }
                    else -> Unit
                }

                Spacer(modifier = Modifier.height(4.dp))
                Text("2. Akcje (CO ZROBIĆ):", color = PanelColors.AmberAccent, fontSize = 13.sp)

                selectedActions.forEachIndexed { idx, act ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0xFF252932))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            buildString {
                                append(act.type.label)
                                if (act.targetEntityId.isNotBlank()) append(" (${act.targetEntityId})")
                                if (act.value.isNotBlank()) append(" → ${act.value}")
                            },
                            color = PanelColors.TextPrimary,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { selectedActions.removeAt(idx) }) {
                            Icon(
                                Icons.Outlined.Delete,
                                null,
                                tint = PanelColors.Danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Dodawanie nowej akcji
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ActionType.entries) { type ->
                        val active = actionTypeToAdd == type
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) PanelColors.VioletStart else Color(0xFF282C36)
                                )
                                .clickable {
                                    actionTypeToAdd = type
                                    actionTarget = ""
                                    actionValue = when (type) {
                                        ActionType.SET_TEMPERATURE -> "18.0"
                                        ActionType.LIGHT_ON -> "70"
                                        else -> ""
                                    }
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(type.label, color = Color.White, fontSize = 11.sp)
                        }
                    }
                }

                if (entitySuggestions.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(entitySuggestions.take(8)) { e ->
                            val picked = actionTarget == e.entityId
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (picked) PanelColors.Info else Color(0xFF22252E))
                                    .clickable { actionTarget = e.entityId }
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Text(
                                    e.friendlyName,
                                    color = if (picked) Color.Black else PanelColors.TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                if (actionTypeToAdd == ActionType.SET_TEMPERATURE || actionTypeToAdd == ActionType.LIGHT_ON) {
                    OutlinedTextField(
                        value = actionValue,
                        onValueChange = { actionValue = it },
                        label = {
                            Text(
                                if (actionTypeToAdd == ActionType.SET_TEMPERATURE) "Temperatura (°C)"
                                else "Jasność (%)"
                            )
                        },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Button(
                    onClick = {
                        selectedActions.add(
                            AutomationAction(
                                type = actionTypeToAdd,
                                targetEntityId = actionTarget.trim(),
                                value = actionValue.trim()
                            )
                        )
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF333846)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Outlined.Add, null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Dodaj wybraną akcję", color = Color.White, fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalName = name.trim().ifBlank { "Automatyzacja: ${triggerType.label}" }
                    onSave(
                        PanelAutomation(
                            name = finalName,
                            enabled = true,
                            triggerType = triggerType,
                            triggerTime = triggerTime.trim(),
                            triggerEntityId = triggerEntityId.trim(),
                            triggerState = triggerState.trim(),
                            actions = selectedActions.toList()
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = PanelColors.AmberAccent)
            ) {
                Text("Zapisz", color = Color.Black)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Anuluj", color = PanelColors.TextSecondary)
            }
        }
    )
}
