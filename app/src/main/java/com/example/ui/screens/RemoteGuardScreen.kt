package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.OpenInBrowser
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.cloud.CloudCommandAction
import com.example.data.cloud.ManagedDevice
import com.example.data.local.SanctumSettings
import com.example.engine.AntiTheftStatus
import com.example.engine.RemoteDeviceTelemetry
import com.example.service.RemoteGuardState
import com.example.ui.components.SanctumGlassCard
import com.example.ui.components.SanctumSectionTitle
import com.example.ui.components.StatusGlyphPill
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.MysticMagenta
import com.example.ui.theme.NebulaCyan
import com.example.ui.theme.SanctumBorder
import com.example.ui.theme.SanctumSurface
import com.example.ui.theme.ShieldEmerald

data class AdminClientUiState(
    val isConnecting: Boolean = false,
    val isConnected: Boolean = false,
    val telemetry: RemoteDeviceTelemetry? = null,
    val statusMessage: String = "Enter the other phone's portal URL and Admin PIN."
)

@Composable
fun RemoteGuardScreen(
    settings: SanctumSettings,
    guardState: RemoteGuardState,
    adminClientState: AdminClientUiState,
    signedInEmail: String?,
    currentDeviceId: String,
    cloudDevices: List<ManagedDevice>,
    isLoadingCloudDevices: Boolean,
    cloudError: String?,
    isDeviceAdminActive: Boolean,
    hasLocationPermission: Boolean,
    antiTheftStatus: AntiTheftStatus,
    onAuthChanged: () -> Unit,
    onBeforeSignOut: () -> Unit,
    onCloudSyncNow: () -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    onSendCloudCommand: (targetDeviceId: String, action: CloudCommandAction, message: String, adminName: String, adminPhone: String) -> Unit,
    onToggleServer: (Boolean) -> Unit,
    onSavePin: (String) -> Unit,
    onRegeneratePin: () -> Unit,
    onSaveAdminProfile: (String, String, String) -> Unit,
    onTestLostPopup: (Boolean) -> Unit,
    onStopSiren: () -> Unit,
    onClearLogs: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onAdminConnect: (String, String) -> Unit,
    onAdminSendAction: (String, String, String, String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var mode by rememberSaveable { mutableStateOf("CLOUD") } // CLOUD, HOST, or ADMIN

    // HOST editor states
    var showPin by remember { mutableStateOf(false) }
    var pinInput by remember(settings.adminPin) { mutableStateOf(settings.adminPin) }
    var adminName by remember(settings.adminName) { mutableStateOf(settings.adminName) }
    var adminPhone by remember(settings.adminPhone) { mutableStateOf(settings.adminPhone) }
    var lostMessage by remember(settings.lostRecoveryMessage) { mutableStateOf(settings.lostRecoveryMessage) }

    // ADMIN remote controller states
    var remoteUrl by remember(settings.lastRemoteHostUrl) { mutableStateOf(settings.lastRemoteHostUrl.ifBlank { "http://192.168.1." }) }
    var remotePin by remember { mutableStateOf("") }
    var remoteSpeakText by remember { mutableStateOf("") }
    var remoteAiCmd by remember { mutableStateOf("") }
    var remoteLostMsg by remember { mutableStateOf("This phone is lost. Please tap Talk to Admin to call the owner.") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 600.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "ADMIN LINK",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Control your lost phone from another phone or PC browser with Talk-to-Admin lock popup.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = mode == "CLOUD",
                    onClick = { mode = "CLOUD" },
                    leadingIcon = { Icon(Icons.Rounded.Cloud, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Cloud", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ShieldEmerald.copy(alpha = 0.22f),
                        selectedLabelColor = ShieldEmerald
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_mode_cloud")
                )
                FilterChip(
                    selected = mode == "HOST",
                    onClick = { mode = "HOST" },
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("PC / LAN", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricAmethyst.copy(alpha = 0.25f),
                        selectedLabelColor = NebulaCyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_mode_host")
                )
                FilterChip(
                    selected = mode == "ADMIN",
                    onClick = { mode = "ADMIN" },
                    leadingIcon = { Icon(Icons.Rounded.Computer, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("LAN Client", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = NebulaCyan.copy(alpha = 0.22f),
                        selectedLabelColor = NebulaCyan
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("remote_mode_admin")
                )
            }
        }

        if (mode == "CLOUD") {
            item {
                CloudFindMyDeviceContent(
                    signedInEmail = signedInEmail,
                    currentDeviceId = currentDeviceId,
                    devices = cloudDevices,
                    isLoadingDevices = isLoadingCloudDevices,
                    cloudError = cloudError,
                    isDeviceAdminActive = isDeviceAdminActive,
                    hasLocationPermission = hasLocationPermission,
                    antiTheftStatus = antiTheftStatus,
                    defaultAdminName = settings.adminName,
                    defaultAdminPhone = settings.adminPhone,
                    defaultLostMessage = settings.lostRecoveryMessage,
                    onAuthChanged = onAuthChanged,
                    onBeforeSignOut = onBeforeSignOut,
                    onSyncNow = onCloudSyncNow,
                    onEnableDeviceAdmin = onEnableDeviceAdmin,
                    onRequestLocationPermission = onRequestLocationPermission,
                    onSendCloudCommand = onSendCloudCommand
                )
            }
        } else if (mode == "HOST") {
            // Host PC/Phone Web Server Control Card
            item {
                SanctumGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (guardState.isServerRunning) ShieldEmerald else ElectricAmethyst
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            StatusGlyphPill(
                                label = if (guardState.isServerRunning) "PORTAL ONLINE" else "PORTAL STANDBY",
                                dotColor = if (guardState.isServerRunning) ShieldEmerald else ElectricAmethyst,
                                pulsing = guardState.isServerRunning
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "PC & Phone Control Server",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "Open this link on your PC or another phone's browser on the same Wi-Fi/Hotspot.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = guardState.isServerRunning,
                            onCheckedChange = onToggleServer,
                            modifier = Modifier.testTag("remote_server_switch")
                        )
                    }

                    if (guardState.isServerRunning && guardState.serverUrl.isNotBlank()) {
                        Spacer(modifier = Modifier.height(12.dp))
                        SanctumGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = NebulaCyan.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = "OPEN IN PC / PHONE BROWSER",
                                style = MaterialTheme.typography.labelSmall,
                                color = NebulaCyan
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = guardState.serverUrl,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val cm = context.getSystemService(ClipboardManager::class.java)
                                        cm?.setPrimaryClip(ClipData.newPlainText("DR.Strange Remote URL", guardState.serverUrl))
                                    },
                                    border = BorderStroke(1.dp, NebulaCyan),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp), tint = NebulaCyan)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy URL", color = NebulaCyan)
                                }
                                OutlinedButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(guardState.serverUrl)))
                                        }
                                    },
                                    border = BorderStroke(1.dp, ElectricAmethyst),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.OpenInBrowser, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Preview")
                                }
                            }
                        }
                    }

                    if (!guardState.lastError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = guardState.lastError,
                            style = MaterialTheme.typography.labelSmall,
                            color = AlertCrimson
                        )
                    }
                }
            }

            // Admin Security PIN Card
            item {
                SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Key, contentDescription = null, tint = MysticMagenta)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Admin Security PIN",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pinInput,
                            onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(8) },
                            label = { Text("6-Digit PIN") },
                            singleLine = true,
                            visualTransformation = if (showPin) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { showPin = !showPin }) {
                                    Icon(
                                        imageVector = if (showPin) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle PIN visibility"
                                    )
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("admin_pin_input")
                        )
                        Button(
                            onClick = { onSavePin(pinInput) },
                            enabled = pinInput.length >= 4,
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricAmethyst)
                        ) { Text("Save") }
                        IconButton(onClick = onRegeneratePin) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Generate new PIN", tint = NebulaCyan)
                        }
                    }
                }
            }

            // Lost Mode "Talk to Admin" Popup Setup
            item {
                SanctumGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = AlertCrimson.copy(alpha = 0.55f)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = AlertCrimson)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Lost Mode — \"Talk to Admin\" Popup",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = adminName,
                        onValueChange = { adminName = it },
                        label = { Text("Admin Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = adminPhone,
                        onValueChange = { adminPhone = it },
                        label = { Text("Admin Callback Number") },
                        placeholder = { Text("+91 9876543210") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = lostMessage,
                        onValueChange = { lostMessage = it },
                        label = { Text("Popup Message Shown on Lost Phone") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onSaveAdminProfile(adminName, adminPhone, lostMessage) },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricAmethyst),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Save Admin Recovery Info") }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                onSaveAdminProfile(adminName, adminPhone, lostMessage)
                                onTestLostPopup(false)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_lost_popup_button")
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Popup", maxLines = 1)
                        }
                        if (guardState.isSirenPlaying) {
                            Button(
                                onClick = onStopSiren,
                                colors = ButtonDefaults.buttonColors(containerColor = ShieldEmerald, contentColor = SanctumSurface),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Stop Siren")
                            }
                        } else {
                            OutlinedButton(
                                onClick = onRequestLocationPermission,
                                border = BorderStroke(1.dp, if (hasLocationPermission) ShieldEmerald else NebulaCyan),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = if (hasLocationPermission) ShieldEmerald else NebulaCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    if (hasLocationPermission) "GPS On" else "Allow GPS",
                                    color = if (hasLocationPermission) ShieldEmerald else NebulaCyan,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Live Remote Event Feed
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SanctumSectionTitle(title = "Live Remote Activity (${guardState.eventLogs.size})")
                    if (guardState.eventLogs.isNotEmpty()) {
                        TextButton(onClick = onClearLogs) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(16.dp))
                            Text("Clear", color = AlertCrimson)
                        }
                    }
                }
            }
            if (guardState.eventLogs.isEmpty()) {
                item {
                    SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "No remote commands received yet. Turn on the portal above and open the URL on your PC or second phone.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(guardState.eventLogs.take(12), key = { it.id }) { item ->
                    SanctumGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = if (item.action.contains("LOST") || item.action.contains("BLOCK")) AlertCrimson.copy(alpha = 0.5f) else SanctumBorder
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = item.action,
                                style = MaterialTheme.typography.labelMedium,
                                color = NebulaCyan
                            )
                            Text(
                                text = item.timestamp,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = item.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            // ADMIN MODE: Control another phone running DR.Strange Ai
            item {
                SanctumGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (adminClientState.isConnected) ShieldEmerald else NebulaCyan.copy(alpha = 0.6f)
                ) {
                    Text(
                        text = "Connect to Your Other Phone",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = remoteUrl,
                        onValueChange = { remoteUrl = it },
                        label = { Text("Remote Phone Portal URL") },
                        placeholder = { Text("http://192.168.1.25:8080") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_remote_url_input")
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = remotePin,
                        onValueChange = { remotePin = it.filter { ch -> ch.isDigit() }.take(8) },
                        label = { Text("Remote Admin PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_remote_pin_input")
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = { onAdminConnect(remoteUrl, remotePin) },
                        enabled = !adminClientState.isConnecting && remoteUrl.isNotBlank() && remotePin.length >= 4,
                        colors = ButtonDefaults.buttonColors(containerColor = NebulaCyan, contentColor = SanctumSurface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_connect_button")
                    ) {
                        Text(if (adminClientState.isConnecting) "Connecting..." else "CONNECT & SYNC")
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = adminClientState.statusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (adminClientState.isConnected) ShieldEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            adminClientState.telemetry?.let { t ->
                item {
                    SanctumGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = ShieldEmerald.copy(alpha = 0.6f)
                    ) {
                        Text(text = t.model, style = MaterialTheme.typography.titleMedium, color = NebulaCyan)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Battery: ${if (t.battery >= 0) "${t.battery}%" else "N/A"} • Vol: ${t.volume}% • Torch: ${if (t.torchOn) "ON" else "OFF"} • ${if (t.lostMode) "LOST MODE" else "PROTECTED"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (t.latitude != null && t.longitude != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val uri = Uri.parse("https://maps.google.com/?q=${t.latitude},${t.longitude}")
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                },
                                border = BorderStroke(1.dp, ShieldEmerald)
                            ) {
                                Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = ShieldEmerald, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open Last GPS on Map", color = ShieldEmerald)
                            }
                        }
                    }
                }
            }

            item {
                SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Remote Admin Command Deck",
                        style = MaterialTheme.typography.titleMedium,
                        color = MysticMagenta
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = remoteLostMsg,
                        onValueChange = { remoteLostMsg = it },
                        label = { Text("Lost Mode Popup Message") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onAdminSendAction(remoteUrl, remotePin, "lost_mode_on", remoteLostMsg, "", adminPhone) },
                            colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.PhonelinkLock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lost Popup", maxLines = 1)
                        }
                        Button(
                            onClick = { onAdminSendAction(remoteUrl, remotePin, "lost_mode_off", "", "", "") },
                            colors = ButtonDefaults.buttonColors(containerColor = ShieldEmerald, contentColor = SanctumSurface),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unlock", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onAdminSendAction(remoteUrl, remotePin, "siren_on", "", "", "") },
                            border = BorderStroke(1.dp, AlertCrimson),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Siren ON", color = AlertCrimson, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onAdminSendAction(remoteUrl, remotePin, "siren_off", "", "", "") },
                            border = BorderStroke(1.dp, SanctumBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Siren OFF", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onAdminSendAction(remoteUrl, remotePin, "torch_on", "", "", "") },
                            border = BorderStroke(1.dp, NebulaCyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FlashlightOn, contentDescription = null, tint = NebulaCyan, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Torch ON", color = NebulaCyan, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onAdminSendAction(remoteUrl, remotePin, "torch_off", "", "", "") },
                            border = BorderStroke(1.dp, SanctumBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.FlashlightOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Torch OFF", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = remoteSpeakText,
                            onValueChange = { remoteSpeakText = it },
                            label = { Text("Speak aloud on remote phone") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (remoteSpeakText.isNotBlank()) {
                                    onAdminSendAction(remoteUrl, remotePin, "speak", remoteSpeakText, "", "")
                                    remoteSpeakText = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricAmethyst)
                        ) { Icon(Icons.Rounded.Send, contentDescription = "Send speech") }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = remoteAiCmd,
                            onValueChange = { remoteAiCmd = it },
                            label = { Text("Send AI voice command remotely") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (remoteAiCmd.isNotBlank()) {
                                    onAdminSendAction(remoteUrl, remotePin, "command", "", remoteAiCmd, "")
                                    remoteAiCmd = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = MysticMagenta)
                        ) { Icon(Icons.Rounded.Send, contentDescription = "Send command") }
                    }
                }
            }
        }
        item { Spacer(modifier = Modifier.height(16.dp)) }
    }
}
