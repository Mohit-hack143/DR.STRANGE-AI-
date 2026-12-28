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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.PrivacyTip
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.SanctumSettings
import com.example.service.WakeServiceStatus
import com.example.ui.components.SanctumGlassCard
import com.example.ui.components.SanctumSectionTitle
import com.example.ui.theme.AmberRune
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.MysticMagenta
import com.example.ui.theme.SanctumBorder
import com.example.ui.theme.ShieldEmerald

@Composable
fun SettingsScreen(
    settings: SanctumSettings,
    wakeStatus: WakeServiceStatus,
    historyCount: Int,
    shortcutCount: Int,
    spamRuleCount: Int,
    hasMicPermission: Boolean,
    hasNotifPermission: Boolean,
    hasContactsPermission: Boolean,
    hasCallPermission: Boolean,
    hasScreeningRole: Boolean,
    onUpdateWakeWord: (String) -> Unit,
    onToggleWakeService: (Boolean) -> Unit,
    onToggleLockListen: (Boolean) -> Unit,
    onToggleKeepCpuAwake: (Boolean) -> Unit,
    onSensitivityChange: (Float) -> Unit,
    onToggleOfflineSpeech: (Boolean) -> Unit,
    onToggleSfx: (Boolean) -> Unit,
    onToggleHaptics: (Boolean) -> Unit,
    onToggleTts: (Boolean) -> Unit,
    onTtsRateChange: (Float) -> Unit,
    onTtsPitchChange: (Float) -> Unit,
    onLanguageChange: (String) -> Unit,
    onPreviewSound: () -> Unit,
    onPreviewVoice: () -> Unit,
    onPreviewHindiVoice: () -> Unit,
    activeVoiceLabel: String,
    onClearHistory: () -> Unit,
    onRequestPermissions: () -> Unit,
    onRequestScreeningRole: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var wakeWordInput by remember(settings.wakeWord) { mutableStateOf(settings.wakeWord) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "SANCTUM CORE",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Custom wake word, lock-screen listening, sound effects & privacy controls.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // Custom Wake Word & Lock-Screen Always-Listening
        item {
            SanctumSectionTitle(title = "Wake Word & Lock Screen")
            Spacer(modifier = Modifier.height(6.dp))
            SanctumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (wakeStatus.isRunning) ShieldEmerald.copy(alpha = 0.6f) else SanctumBorder
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = wakeWordInput,
                        onValueChange = { wakeWordInput = it },
                        label = { Text("Custom Wake Word") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("wake_word_input")
                    )
                    Button(
                        onClick = { onUpdateWakeWord(wakeWordInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricAmethyst),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Save")
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                SettingToggleRow(
                    icon = Icons.Rounded.Mic,
                    title = "Background Wake Guard",
                    subtitle = if (wakeStatus.isRunning) "Listening live • ${wakeStatus.wakeHitCount} wake hits" else "Paused • foreground mic service off",
                    checked = wakeStatus.isRunning,
                    onCheckedChange = onToggleWakeService
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingToggleRow(
                    icon = Icons.Rounded.Lock,
                    title = "Listen When Phone Locked",
                    subtitle = "Keeps portal ready and wakes screen on trigger",
                    checked = settings.lockScreenListenEnabled,
                    onCheckedChange = onToggleLockListen
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingToggleRow(
                    icon = Icons.Rounded.BatterySaver,
                    title = "Hold Partial CPU Wake Lock",
                    subtitle = "Prevents sleep drop while screen is locked",
                    checked = settings.keepCpuAwakeWhenLocked,
                    onCheckedChange = onToggleKeepCpuAwake
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingToggleRow(
                    icon = Icons.Rounded.Security,
                    title = "Force Offline Speech Engine",
                    subtitle = "Requests local on-device recognition pack",
                    checked = settings.preferOfflineSpeech,
                    onCheckedChange = onToggleOfflineSpeech
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Wake Mic Sensitivity: ${(settings.wakeSensitivity * 100).toInt()}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Slider(
                    value = settings.wakeSensitivity,
                    onValueChange = onSensitivityChange,
                    valueRange = 0.1f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = MysticMagenta,
                        activeTrackColor = ElectricAmethyst
                    )
                )
            }
        }

        // Sound Effects & Voice Synthesis
        item {
            SanctumSectionTitle(title = "Immersive Audio & Voice")
            Spacer(modifier = Modifier.height(6.dp))
            SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
                SettingToggleRow(
                    icon = Icons.Rounded.MusicNote,
                    title = "Arcane Sound Effects",
                    subtitle = "Procedural glowing purple portal chimes & shield SFX",
                    checked = settings.soundEffectsEnabled,
                    onCheckedChange = onToggleSfx
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingToggleRow(
                    icon = Icons.Rounded.Vibration,
                    title = "Tactile Haptics",
                    subtitle = "Pulse feedback on wake, command & spam block",
                    checked = settings.hapticsEnabled,
                    onCheckedChange = onToggleHaptics
                )
                Spacer(modifier = Modifier.height(8.dp))
                SettingToggleRow(
                    icon = Icons.Rounded.RecordVoiceOver,
                    title = "Spoken AI Replies (TTS)",
                    subtitle = "Reads local answers aloud hands-free",
                    checked = settings.ttsEnabled,
                    onCheckedChange = onToggleTts
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "Voice Language (Hindi + English)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Active Voice: $activeVoiceLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = ShieldEmerald
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("AUTO" to "Hindi + EN", "EN" to "English", "HI" to "हिंदी").forEach { (code, label) ->
                        FilterChip(
                            selected = settings.voiceLanguage == code,
                            onClick = { onLanguageChange(code) },
                            label = { Text(label) }
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Speech Speed: ${"%.2f".format(settings.ttsSpeechRate)}x",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = settings.ttsSpeechRate,
                    onValueChange = onTtsRateChange,
                    valueRange = 0.75f..1.35f,
                    colors = SliderDefaults.colors(thumbColor = ElectricAmethyst, activeTrackColor = ElectricAmethyst)
                )
                Text(
                    text = "Natural Voice Pitch: ${"%.2f".format(settings.ttsPitch)}x",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Slider(
                    value = settings.ttsPitch,
                    onValueChange = onTtsPitchChange,
                    valueRange = 0.75f..1.25f,
                    colors = SliderDefaults.colors(thumbColor = MysticMagenta, activeTrackColor = MysticMagenta)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onPreviewVoice,
                        border = BorderStroke(1.dp, ElectricAmethyst),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_voice_button")
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test EN", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onPreviewHindiVoice,
                        border = BorderStroke(1.dp, AmberRune),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("preview_hindi_voice_button")
                    ) {
                        Icon(Icons.Rounded.RecordVoiceOver, contentDescription = null, modifier = Modifier.size(16.dp), tint = AmberRune)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Test हिंदी", color = AmberRune, maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedButton(
                    onClick = onPreviewSound,
                    border = BorderStroke(1.dp, SanctumBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preview_sfx_button")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play Arcane SFX")
                }
            }
        }

        // Permission Readiness Checklist
        item {
            SanctumSectionTitle(title = "Android Permissions & System")
            Spacer(modifier = Modifier.height(6.dp))
            SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
                PermissionRow("Microphone (Voice & Wake)", hasMicPermission, Icons.Rounded.Mic)
                PermissionRow("Notifications (Guard & Spam)", hasNotifPermission, Icons.Rounded.Notifications)
                PermissionRow("Contacts (Caller Readout)", hasContactsPermission, Icons.Rounded.Phone)
                PermissionRow("Direct Call Placement", hasCallPermission, Icons.Rounded.Phone)
                PermissionRow("Call Screening Role", hasScreeningRole, Icons.Rounded.Security)
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onRequestPermissions,
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricAmethyst),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Grant Perms", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onRequestScreeningRole,
                        border = BorderStroke(1.dp, ShieldEmerald),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Call Role", color = ShieldEmerald, maxLines = 1)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    border = BorderStroke(1.dp, SanctumBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.BatterySaver, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Battery Optimization (Keep Lock-Screen Alive)")
                }
            }
        }

        // Local Privacy Vault Summary
        item {
            SanctumSectionTitle(title = "Offline Privacy Vault")
            Spacer(modifier = Modifier.height(6.dp))
            SanctumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = ShieldEmerald.copy(alpha = 0.5f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.PrivacyTip, contentDescription = null, tint = ShieldEmerald)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "Zero Cloud Telemetry",
                            style = MaterialTheme.typography.titleMedium,
                            color = ShieldEmerald
                        )
                        Text(
                            text = "All shortcuts, rules & voice intents stay inside your phone's encrypted Room database.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = "$shortcutCount shortcuts • $spamRuleCount spam rules • $historyCount logged commands",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onClearHistory,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.65f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Clear Local Command History", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) ElectricAmethyst else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun PermissionRow(
    label: String,
    granted: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = if (granted) "Granted" else "Not granted",
            tint = if (granted) ShieldEmerald else AmberRune,
            modifier = Modifier.size(20.dp)
        )
    }
}
