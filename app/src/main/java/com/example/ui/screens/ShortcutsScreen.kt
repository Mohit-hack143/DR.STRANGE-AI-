package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.ShortcutActionType
import com.example.data.local.VoiceShortcutEntity
import com.example.ui.components.SanctumGlassCard
import com.example.ui.components.SanctumSectionTitle
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.MysticMagenta
import com.example.ui.theme.SanctumBorder
import com.example.ui.theme.SanctumCard
import com.example.ui.theme.SanctumSurface
import com.example.ui.theme.ShieldEmerald

@Composable
fun ShortcutsScreen(
    shortcuts: List<VoiceShortcutEntity>,
    onRunShortcut: (VoiceShortcutEntity) -> Unit,
    onSaveShortcut: (VoiceShortcutEntity) -> Unit,
    onToggleShortcut: (VoiceShortcutEntity, Boolean) -> Unit,
    onDeleteShortcut: (VoiceShortcutEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingShortcut by remember { mutableStateOf<VoiceShortcutEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingShortcut = null
                    showEditor = true
                },
                containerColor = ElectricAmethyst,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("add_shortcut_fab")
            ) {
                Icon(imageVector = Icons.Rounded.Add, contentDescription = "Add voice shortcut")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Text(
                    text = "VOICE SHORTCUTS",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Create custom English or Hinglish phrases mapped to instant offline actions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                SanctumSectionTitle(
                    title = "${shortcuts.count { it.isEnabled }} active spells",
                    subtitle = "Tap play to test immediately"
                )
            }

            if (shortcuts.isEmpty()) {
                item {
                    SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = ElectricAmethyst,
                                modifier = Modifier.size(44.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "No custom shortcuts yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Tap + to bind any custom phrase to an app, call, torch, or routine.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(shortcuts, key = { it.id }) { shortcut ->
                val actionType = runCatching { ShortcutActionType.valueOf(shortcut.actionType) }
                    .getOrDefault(ShortcutActionType.SPEAK_CUSTOM)
                val icon = when (actionType) {
                    ShortcutActionType.OPEN_APP -> Icons.Rounded.Launch
                    ShortcutActionType.TOGGLE_TORCH -> Icons.Rounded.FlashlightOn
                    ShortcutActionType.SET_VOLUME -> Icons.Rounded.VolumeUp
                    ShortcutActionType.SYSTEM_PANEL -> Icons.Rounded.Settings
                    ShortcutActionType.CALL_NUMBER -> Icons.Rounded.Call
                    ShortcutActionType.SPEAK_CUSTOM -> Icons.Rounded.RecordVoiceOver
                    ShortcutActionType.MULTI_ROUTINE -> Icons.Rounded.AutoAwesome
                }

                SanctumGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("shortcut_card_${shortcut.id}"),
                    borderColor = if (shortcut.isEnabled) ElectricAmethyst.copy(alpha = 0.6f) else SanctumBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ElectricAmethyst.copy(alpha = 0.18f),
                            modifier = Modifier.size(44.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (shortcut.isEnabled) ElectricAmethyst else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = shortcut.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Say \"${shortcut.triggerPhrase}\"",
                                style = MaterialTheme.typography.labelMedium,
                                color = MysticMagenta,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = shortcut.isEnabled,
                            onCheckedChange = { onToggleShortcut(shortcut, it) }
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "${actionType.label} • ${shortcut.actionPayload.ifBlank { "Custom speech" }}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (shortcut.spokenReply.isNotBlank()) {
                        Text(
                            text = "Reply: \"${shortcut.spokenReply}\"",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = SanctumCard,
                            border = BorderStroke(1.dp, SanctumBorder)
                        ) {
                            Text(
                                text = "Used ${shortcut.usageCount}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = ShieldEmerald,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = {
                                    editingShortcut = shortcut
                                    showEditor = true
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = "Edit shortcut",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            IconButton(onClick = { onDeleteShortcut(shortcut) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete shortcut",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            FilledTonalIconButton(
                                onClick = { onRunShortcut(shortcut) },
                                modifier = Modifier.testTag("run_shortcut_${shortcut.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Run shortcut now",
                                    tint = ElectricAmethyst
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditor) {
        ShortcutEditorDialog(
            initial = editingShortcut,
            onDismiss = { showEditor = false },
            onSave = {
                onSaveShortcut(it)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShortcutEditorDialog(
    initial: VoiceShortcutEntity?,
    onDismiss: () -> Unit,
    onSave: (VoiceShortcutEntity) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var trigger by remember { mutableStateOf(initial?.triggerPhrase ?: "") }
    var selectedType by remember {
        mutableStateOf(
            initial?.actionType?.let { runCatching { ShortcutActionType.valueOf(it) }.getOrNull() }
                ?: ShortcutActionType.OPEN_APP
        )
    }
    var payload by remember { mutableStateOf(initial?.actionPayload ?: "") }
    var reply by remember { mutableStateOf(initial?.spokenReply ?: "") }
    var dropdownExpanded by remember { mutableStateOf(false) }

    val payloadHint = when (selectedType) {
        ShortcutActionType.OPEN_APP -> "e.g., youtube, whatsapp, camera, spotify"
        ShortcutActionType.TOGGLE_TORCH -> "on, off, or toggle"
        ShortcutActionType.SET_VOLUME -> "0 to 100 (e.g., 80)"
        ShortcutActionType.SYSTEM_PANEL -> "wifi, bluetooth, brightness, airplane"
        ShortcutActionType.CALL_NUMBER -> "Phone number (e.g., 9876543210)"
        ShortcutActionType.SPEAK_CUSTOM -> "Text to announce"
        ShortcutActionType.MULTI_ROUTINE -> "e.g., torch_off|volume_20"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SanctumSurface,
        title = {
            Text(
                text = if (initial == null) "NEW VOICE SHORTCUT" else "EDIT SHORTCUT",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Shortcut Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = trigger,
                    onValueChange = { trigger = it },
                    label = { Text("Trigger Voice Phrase") },
                    placeholder = { Text("e.g., movie mode, torch jala") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                ExposedDropdownMenuBox(
                    expanded = dropdownExpanded,
                    onExpandedChange = { dropdownExpanded = !dropdownExpanded }
                ) {
                    OutlinedTextField(
                        value = selectedType.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Action Type") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = dropdownExpanded) },
                        modifier = Modifier
                            .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                            .fillMaxWidth()
                    )
                    ExposedDropdownMenu(
                        expanded = dropdownExpanded,
                        onDismissRequest = { dropdownExpanded = false }
                    ) {
                        ShortcutActionType.entries.forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.label) },
                                onClick = {
                                    selectedType = type
                                    dropdownExpanded = false
                                }
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = payload,
                    onValueChange = { payload = it },
                    label = { Text("Action Target / Value") },
                    placeholder = { Text(payloadHint) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = reply,
                    onValueChange = { reply = it },
                    label = { Text("Custom Spoken AI Reply") },
                    placeholder = { Text("Optional TTS confirmation phrase") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                if (selectedType == ShortcutActionType.TOGGLE_TORCH) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("on", "off", "toggle").forEach { mode ->
                            FilterChip(
                                selected = payload.equals(mode, ignoreCase = true),
                                onClick = { payload = mode },
                                label = { Text(mode.uppercase()) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val entity = (initial ?: VoiceShortcutEntity(
                        title = "",
                        triggerPhrase = "",
                        actionType = selectedType.name,
                        actionPayload = "",
                        spokenReply = ""
                    )).copy(
                        title = title.trim().ifBlank { "Custom Spell" },
                        triggerPhrase = trigger.trim().lowercase(),
                        actionType = selectedType.name,
                        actionPayload = payload.trim(),
                        spokenReply = reply.trim()
                    )
                    onSave(entity)
                },
                enabled = trigger.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ElectricAmethyst)
            ) {
                Text("SAVE")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
