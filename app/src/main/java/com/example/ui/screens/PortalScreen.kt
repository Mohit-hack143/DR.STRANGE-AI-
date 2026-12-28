package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HearingDisabled
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.CommandHistoryEntity
import com.example.data.local.SanctumSettings
import com.example.service.OrbPhase
import com.example.service.WakeServiceStatus
import com.example.ui.PortalUiState
import com.example.ui.components.MysticMagicCircle
import com.example.ui.components.QuickOrbChip
import com.example.ui.components.SanctumGlassCard
import com.example.ui.components.StatusGlyphPill
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.MysticMagenta
import com.example.ui.theme.NebulaCyan
import com.example.ui.theme.SanctumBorder
import com.example.ui.theme.SanctumCard
import com.example.ui.theme.ShieldEmerald
import com.example.ui.theme.SoftLavender

@Composable
fun PortalScreen(
    portalState: PortalUiState,
    settings: SanctumSettings,
    wakeStatus: WakeServiceStatus,
    recentHistory: List<CommandHistoryEntity>,
    onOrbClick: () -> Unit,
    onToggleWakeService: () -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onToggleTorch: () -> Unit,
    onVolumeUp: () -> Unit,
    onVolumeDown: () -> Unit,
    onOpenWifi: () -> Unit,
    onOpenBluetooth: () -> Unit,
    onOpenCamera: () -> Unit,
    onOpenDialer: () -> Unit,
    modifier: Modifier = Modifier
) {
    var typedCommand by remember { mutableStateOf("") }
    val keyboard = LocalSoftwareKeyboardController.current

    val stateLabel = when (portalState.orbPhase) {
        OrbPhase.IDLE -> "OFFLINE CORE READY"
        OrbPhase.ARMED -> "WAKE GUARD • \"${settings.wakeWord.uppercase()}\""
        OrbPhase.LISTENING -> "LISTENING LOCALLY"
        OrbPhase.PROCESSING -> "NEURAL PARSING"
        OrbPhase.SPEAKING -> "RESPONDING"
    }
    val stateColor = when (portalState.orbPhase) {
        OrbPhase.IDLE -> ElectricAmethyst
        OrbPhase.ARMED -> ShieldEmerald
        OrbPhase.LISTENING -> MysticMagenta
        OrbPhase.PROCESSING -> NebulaCyan
        OrbPhase.SPEAKING -> SoftLavender
    }

    val samplePrompts = listOf(
        "टॉर्च चालू करो",
        "Turn on flashlight",
        "बैटरी कितनी है",
        "What time is it",
        "यूट्यूब खोलो",
        "आवाज़ बढ़ाओ"
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Futuristic Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "DR.STRANGE AI",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "100% On-Device • Zero Cloud",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                // Always-listen lock-screen toggle pill
                Surface(
                    onClick = onToggleWakeService,
                    shape = RoundedCornerShape(50),
                    color = if (wakeStatus.isRunning) ShieldEmerald.copy(alpha = 0.16f) else SanctumCard.copy(alpha = 0.88f),
                    border = BorderStroke(
                        1.dp,
                        if (wakeStatus.isRunning) ShieldEmerald else SanctumBorder
                    ),
                    modifier = Modifier.testTag("toggle_wake_guard_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (wakeStatus.isRunning) Icons.Rounded.Hearing else Icons.Rounded.HearingDisabled,
                            contentDescription = "Toggle wake word listener",
                            tint = if (wakeStatus.isRunning) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (wakeStatus.isRunning) "GUARD ON" else "GUARD OFF",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (wakeStatus.isRunning) ShieldEmerald else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Status Telemetry Pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatusGlyphPill(
                    label = stateLabel,
                    dotColor = stateColor,
                    pulsing = portalState.orbPhase != OrbPhase.IDLE
                )
                if (settings.lockScreenListenEnabled) {
                    StatusGlyphPill(
                        label = "LOCK MIC",
                        dotColor = if (wakeStatus.isRunning) ShieldEmerald else ElectricAmethyst
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Show-stopping Glowing Purple Magic Circle Orb
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                MysticMagicCircle(
                    phase = portalState.orbPhase,
                    audioLevel = portalState.audioLevel,
                    onClick = onOrbClick,
                    modifier = Modifier
                        .fillMaxWidth(0.76f)
                        .widthIn(max = 310.dp)
                )
            }
            Text(
                text = if (portalState.orbPhase == OrbPhase.LISTENING) "Tap orb to stop listening"
                else "Tap orb or say \"${settings.wakeWord}\"",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Live Transcript & AI Response Sanctum Card
        item {
            SanctumGlassCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = stateColor.copy(alpha = 0.65f)
            ) {
                AnimatedVisibility(
                    visible = portalState.liveTranscript.isNotBlank(),
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column {
                        Text(
                            text = "YOU SAID",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "\"${portalState.liveTranscript}\"",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "DR.STRANGE AI",
                        style = MaterialTheme.typography.labelSmall,
                        color = MysticMagenta
                    )
                    if (portalState.lastLatencyMs > 0L) {
                        Text(
                            text = "LOCAL ${portalState.lastLatencyMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = ShieldEmerald
                        )
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = portalState.aiReply,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!wakeStatus.lastError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = wakeStatus.lastError,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        // Direct Offline Command Input Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = typedCommand,
                    onValueChange = { typedCommand = it },
                    placeholder = {
                        Text(
                            text = "Type or speak Hindi / English...",
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricAmethyst,
                        unfocusedBorderColor = SanctumBorder,
                        focusedContainerColor = SanctumCard.copy(alpha = 0.85f),
                        unfocusedContainerColor = SanctumCard.copy(alpha = 0.72f)
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (typedCommand.isNotBlank()) {
                                onSubmitTextCommand(typedCommand)
                                typedCommand = ""
                                keyboard?.hide()
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_text_input")
                )
                IconButton(
                    onClick = {
                        if (typedCommand.isNotBlank()) {
                            onSubmitTextCommand(typedCommand)
                            typedCommand = ""
                            keyboard?.hide()
                        }
                    },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = ElectricAmethyst,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("command_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send command",
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
        }

        // Quick Tap Sample Prompt Pills
        item {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(samplePrompts) { prompt ->
                    Surface(
                        onClick = { onSubmitTextCommand(prompt) },
                        shape = RoundedCornerShape(50),
                        color = SanctumCard.copy(alpha = 0.78f),
                        border = BorderStroke(1.dp, SanctumBorder.copy(alpha = 0.7f))
                    ) {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Quick Device Control Grid
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickOrbChip(
                    label = if (portalState.torchOn) "Torch ON" else "Torch",
                    icon = if (portalState.torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                    active = portalState.torchOn,
                    onClick = onToggleTorch,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("quick_torch_button")
                )
                QuickOrbChip(
                    label = "Vol +",
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                    onClick = onVolumeUp,
                    modifier = Modifier.weight(1f)
                )
                QuickOrbChip(
                    label = "Vol -",
                    icon = Icons.AutoMirrored.Rounded.VolumeDown,
                    onClick = onVolumeDown,
                    modifier = Modifier.weight(1f)
                )
                QuickOrbChip(
                    label = "Dial",
                    icon = Icons.Rounded.Call,
                    onClick = onOpenDialer,
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickOrbChip(
                    label = "Wi-Fi",
                    icon = Icons.Rounded.Wifi,
                    onClick = onOpenWifi,
                    modifier = Modifier.weight(1f)
                )
                QuickOrbChip(
                    label = "Bluetooth",
                    icon = Icons.Rounded.Bluetooth,
                    onClick = onOpenBluetooth,
                    modifier = Modifier.weight(1f)
                )
                QuickOrbChip(
                    label = "Camera",
                    icon = Icons.Rounded.CameraAlt,
                    onClick = onOpenCamera,
                    modifier = Modifier.weight(1f)
                )
                QuickOrbChip(
                    label = if (portalState.batteryPercent >= 0) "${portalState.batteryPercent}%" else "Power",
                    icon = Icons.Rounded.BatteryChargingFull,
                    onClick = { onSubmitTextCommand("battery percentage") },
                    modifier = Modifier.weight(1f)
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Compact Security & Recent Activity Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SanctumGlassCard(
                    modifier = Modifier.weight(1f),
                    borderColor = ShieldEmerald.copy(alpha = 0.45f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = ShieldEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "SPAM SHIELD",
                            style = MaterialTheme.typography.labelSmall,
                            color = ShieldEmerald
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (settings.spamAutoBlockEnabled) "Armed" else "Paused",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                SanctumGlassCard(
                    modifier = Modifier.weight(1f),
                    borderColor = ElectricAmethyst.copy(alpha = 0.45f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = ElectricAmethyst,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "LOCK LISTEN",
                            style = MaterialTheme.typography.labelSmall,
                            color = ElectricAmethyst
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (settings.lockScreenListenEnabled) "Ready" else "Off",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
        }

        // Recent Local Command History Preview
        if (recentHistory.isNotEmpty()) {
            item {
                Text(
                    text = "RECENT LOCAL COMMANDS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                )
            }
            items(recentHistory.take(4), key = { it.id }) { entry ->
                SanctumGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = entry.transcript,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = ElectricAmethyst.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "${entry.latencyMs}ms",
                                style = MaterialTheme.typography.labelSmall,
                                color = ShieldEmerald,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = entry.response,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
