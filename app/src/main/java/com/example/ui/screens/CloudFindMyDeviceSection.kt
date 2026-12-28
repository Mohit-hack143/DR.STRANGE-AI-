package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhonelinkLock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.data.cloud.CloudCommandAction
import com.example.data.cloud.ManagedDevice
import com.example.engine.AntiTheftStatus
import com.example.ui.auth.launchInteractiveGoogleSignIn
import com.example.ui.auth.signOutGoogle
import com.example.ui.components.SanctumGlassCard
import com.example.ui.components.SanctumSectionTitle
import com.example.ui.components.StatusGlyphPill
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.AmberRune
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.MysticMagenta
import com.example.ui.theme.NebulaCyan
import com.example.ui.theme.SanctumBorder
import com.example.ui.theme.SanctumSurface
import com.example.ui.theme.ShieldEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CloudFindMyDeviceContent(
    signedInEmail: String?,
    currentDeviceId: String,
    devices: List<ManagedDevice>,
    isLoadingDevices: Boolean,
    cloudError: String?,
    isDeviceAdminActive: Boolean,
    hasLocationPermission: Boolean,
    antiTheftStatus: AntiTheftStatus,
    defaultAdminName: String,
    defaultAdminPhone: String,
    defaultLostMessage: String,
    onAuthChanged: () -> Unit,
    onBeforeSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onEnableDeviceAdmin: () -> Unit,
    onRequestLocationPermission: () -> Unit,
    onSendCloudCommand: (targetDeviceId: String, action: CloudCommandAction, message: String, adminName: String, adminPhone: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isSigningIn by remember { mutableStateOf(false) }
    var authError by remember { mutableStateOf<String?>(null) }
    var selectedDeviceId by rememberSaveable { mutableStateOf("") }
    val resolvedSelectedId = remember(devices, selectedDeviceId, currentDeviceId) {
        if (selectedDeviceId.isNotBlank() && devices.any { it.id == selectedDeviceId }) {
            selectedDeviceId
        } else {
            devices.firstOrNull { it.id != currentDeviceId }?.id
                ?: devices.firstOrNull()?.id
                ?: currentDeviceId
        }
    }
    var customMessage by rememberSaveable { mutableStateOf(defaultLostMessage) }
    var customAiCmd by rememberSaveable { mutableStateOf("") }
    var confirmEraseAction by remember { mutableStateOf<CloudCommandAction?>(null) }

    val targetDevice = devices.firstOrNull { it.id == resolvedSelectedId }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // 1. Google Account (Gmail) Sign-In Card
        SanctumGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = if (signedInEmail != null) ShieldEmerald.copy(alpha = 0.7f) else ElectricAmethyst
        ) {
            if (signedInEmail == null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.AccountCircle, contentDescription = null, tint = NebulaCyan, modifier = Modifier.size(28.dp))
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Gmail Find My Device Cloud",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Sign in with Google to track GPS, Lock, Talk-to-Admin popup & Erase your lost phone from ANYWHERE over the internet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        isSigningIn = true
                        authError = null
                        launchInteractiveGoogleSignIn(
                            context = context,
                            credentialManager = credentialManager,
                            scope = scope,
                            onSuccess = {
                                isSigningIn = false
                                onAuthChanged()
                            },
                            onCancelled = { isSigningIn = false },
                            onError = { msg ->
                                isSigningIn = false
                                authError = msg
                            }
                        )
                    },
                    enabled = !isSigningIn,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = NebulaCyan, contentColor = SanctumSurface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("cloud_google_sign_in_button")
                ) {
                    if (isSigningIn) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp, color = SanctumSurface)
                    } else {
                        Icon(Icons.Rounded.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign in with Google (Gmail)")
                    }
                }
                if (!authError.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(authError!!, color = AlertCrimson, style = MaterialTheme.typography.labelSmall)
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.CloudDone, contentDescription = null, tint = ShieldEmerald, modifier = Modifier.size(26.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "CLOUD SYNCED",
                                style = MaterialTheme.typography.labelSmall,
                                color = ShieldEmerald
                            )
                            Text(
                                text = signedInEmail,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    IconButton(onClick = onSyncNow, modifier = Modifier.testTag("cloud_sync_button")) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Sync device now", tint = NebulaCyan)
                    }
                    IconButton(
                        onClick = {
                            onBeforeSignOut()
                            signOutGoogle(credentialManager, scope) { onAuthChanged() }
                        },
                        modifier = Modifier.testTag("cloud_sign_out_button")
                    ) {
                        Icon(Icons.Rounded.Logout, contentDescription = "Sign out", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // 2. Device Admin & GPS Readiness (Required for true Lock / Erase / Locate)
        SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "PROTECTION PERMISSIONS",
                style = MaterialTheme.typography.labelMedium,
                color = NebulaCyan
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        if (isDeviceAdminActive) Icons.Rounded.CheckCircle else Icons.Rounded.AdminPanelSettings,
                        contentDescription = null,
                        tint = if (isDeviceAdminActive) ShieldEmerald else AmberRune,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Device Admin (Real Lock & Erase)", style = MaterialTheme.typography.bodyMedium)
                }
                if (!isDeviceAdminActive) {
                    OutlinedButton(
                        onClick = onEnableDeviceAdmin,
                        border = BorderStroke(1.dp, ElectricAmethyst)
                    ) { Text("Enable") }
                } else {
                    StatusGlyphPill(label = "ACTIVE", dotColor = ShieldEmerald)
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        if (hasLocationPermission) Icons.Rounded.CheckCircle else Icons.Rounded.LocationOn,
                        contentDescription = null,
                        tint = if (hasLocationPermission) ShieldEmerald else AmberRune,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("GPS Location (Find on Map)", style = MaterialTheme.typography.bodyMedium)
                }
                if (!hasLocationPermission) {
                    OutlinedButton(
                        onClick = onRequestLocationPermission,
                        border = BorderStroke(1.dp, NebulaCyan)
                    ) { Text("Allow", color = NebulaCyan) }
                } else {
                    StatusGlyphPill(label = "READY", dotColor = ShieldEmerald)
                }
            }
        }

        // 2B. Offline Shield, Network Fallback & Low-Battery Auto-Save Card
        SanctumGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = when {
                antiTheftStatus.isLowBattery -> AlertCrimson.copy(alpha = 0.7f)
                antiTheftStatus.pendingSync -> AmberRune.copy(alpha = 0.7f)
                antiTheftStatus.isOnline -> ShieldEmerald.copy(alpha = 0.55f)
                else -> AmberRune.copy(alpha = 0.7f)
            }
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = if (antiTheftStatus.isOnline) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = if (antiTheftStatus.isOnline) ShieldEmerald else AmberRune,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "OFFLINE SHIELD & AUTO-SYNC",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (antiTheftStatus.isOnline) ShieldEmerald else AmberRune
                    )
                }
                StatusGlyphPill(
                    label = when {
                        !antiTheftStatus.isOnline -> "QUEUED"
                        antiTheftStatus.pendingSync -> "SYNCING"
                        else -> "ARMED"
                    },
                    dotColor = if (antiTheftStatus.isOnline && !antiTheftStatus.pendingSync) ShieldEmerald else AmberRune
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = antiTheftStatus.lastEventNote,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.BatteryAlert,
                    contentDescription = null,
                    tint = if (antiTheftStatus.isLowBattery) AlertCrimson else NebulaCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (antiTheftStatus.isLowBattery) {
                        "Low battery detected — last location snapshot saved."
                    } else {
                        "Auto-saves GPS / Wi-Fi / Cell fix on low battery (≤15%) & auto-syncs online."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (antiTheftStatus.isLowBattery) AlertCrimson else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            antiTheftStatus.cachedLocation?.let { loc ->
                Spacer(modifier = Modifier.height(8.dp))
                val savedTime = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(loc.timestampMs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cached Fix (${loc.source}): ${"%.5f".format(loc.lat)}, ${"%.5f".format(loc.lng)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = ShieldEmerald
                        )
                        Text(
                            text = "Saved $savedTime${if (loc.accuracyMeters > 0f) " • ±${loc.accuracyMeters.toInt()}m" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            val uri = Uri.parse("https://maps.google.com/?q=${loc.lat},${loc.lng}")
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        },
                        modifier = Modifier.testTag("cloud_open_cached_map_button")
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = "Open cached location on Map", tint = ShieldEmerald)
                    }
                }
            }
        }

        // 2C. Cross-Platform (iOS & Android) Readiness Card
        SanctumGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = ElectricAmethyst.copy(alpha = 0.55f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Devices, contentDescription = null, tint = NebulaCyan, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "IOS & ANDROID READY",
                    style = MaterialTheme.typography.labelMedium,
                    color = NebulaCyan
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Cloud Find My Device uses a shared Firebase schema ready for both Android and iOS clients using the same Gmail account. On iPhone / iPad today, open the 'PC / LAN' tab URL in Safari and tap Share → Add to Home Screen for instant control.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        // 3. Linked Devices & Cloud Control Deck (shown when signed in)
        if (signedInEmail != null) {
            if (!cloudError.isNullOrBlank()) {
                SanctumGlassCard(modifier = Modifier.fillMaxWidth(), borderColor = AlertCrimson) {
                    Text(cloudError, color = AlertCrimson, style = MaterialTheme.typography.bodyMedium)
                }
            }

            SanctumSectionTitle(
                title = "My Gmail Devices (${devices.size})",
                subtitle = "Tap any phone to locate, lock, popup, ring or erase"
            )

            if (isLoadingDevices && devices.isEmpty()) {
                SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = NebulaCyan)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Syncing linked devices...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            } else {
                devices.forEach { dev ->
                    val selected = dev.id == resolvedSelectedId
                    val isThisPhone = dev.id == currentDeviceId
                    val lastSeenText = dev.lastSeenAt?.toDate()?.let {
                        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(it)
                    } ?: "Just now"

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedDeviceId = dev.id }
                            .testTag("cloud_device_${dev.id}"),
                        shape = RoundedCornerShape(18.dp),
                        color = if (selected) ElectricAmethyst.copy(alpha = 0.22f) else SanctumSurface.copy(alpha = 0.8f),
                        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) NebulaCyan else SanctumBorder)
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = if (dev.lostMode) AlertCrimson else if (selected) NebulaCyan else ElectricAmethyst,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${dev.deviceName}${if (isThisPhone) " (This Phone)" else ""}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Battery: ${if (dev.battery >= 0) "${dev.battery}%" else "N/A"} • ${dev.onlineStatus} • $lastSeenText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (dev.lat != null && dev.lng != null) {
                                    Text(
                                        text = "GPS: ${"%.5f".format(dev.lat)}, ${"%.5f".format(dev.lng)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = ShieldEmerald
                                    )
                                }
                            }
                            if (dev.lat != null && dev.lng != null) {
                                IconButton(
                                    onClick = {
                                        val uri = Uri.parse("https://maps.google.com/?q=${dev.lat},${dev.lng}")
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    }
                                ) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = "Open GPS in Maps", tint = ShieldEmerald)
                                }
                            }
                        }
                    }
                }
            }

            if (targetDevice != null) {
                SanctumGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = MysticMagenta.copy(alpha = 0.65f)
                ) {
                    Text(
                        text = "CONTROL: ${targetDevice.deviceName.uppercase()}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MysticMagenta
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = customMessage,
                        onValueChange = { customMessage = it },
                        label = { Text("Lost Mode / Speak Message") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Row 1: Locate + Lock Screen
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onSendCloudCommand(targetDevice.id, CloudCommandAction.LOCATE, "", defaultAdminName, defaultAdminPhone)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ShieldEmerald, contentColor = SanctumSurface),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_locate_button")
                        ) {
                            Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Locate", maxLines = 1)
                        }
                        Button(
                            onClick = {
                                onSendCloudCommand(targetDevice.id, CloudCommandAction.LOCK_DEVICE, "", defaultAdminName, defaultAdminPhone)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricAmethyst),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_lock_button")
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lock Now", maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    // Row 2: Lost Popup + Unlock
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onSendCloudCommand(
                                    targetDevice.id,
                                    CloudCommandAction.LOST_MODE_ON,
                                    customMessage,
                                    defaultAdminName,
                                    defaultAdminPhone
                                )
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_lost_popup_button")
                        ) {
                            Icon(Icons.Rounded.PhonelinkLock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Lost Popup", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                onSendCloudCommand(targetDevice.id, CloudCommandAction.LOST_MODE_OFF, "", "", "")
                            },
                            border = BorderStroke(1.dp, ShieldEmerald),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = null, tint = ShieldEmerald, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Unlock", color = ShieldEmerald, maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    // Row 3: Siren + Torch
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { onSendCloudCommand(targetDevice.id, CloudCommandAction.SIREN_ON, "", "", "") },
                            border = BorderStroke(1.dp, AlertCrimson),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, tint = AlertCrimson, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Siren", color = AlertCrimson, maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onSendCloudCommand(targetDevice.id, CloudCommandAction.SIREN_OFF, "", "", "") },
                            border = BorderStroke(1.dp, SanctumBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.VolumeOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Mute", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                val next = if (targetDevice.torchOn) CloudCommandAction.TORCH_OFF else CloudCommandAction.TORCH_ON
                                onSendCloudCommand(targetDevice.id, next, "", "", "")
                            },
                            border = BorderStroke(1.dp, NebulaCyan),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                if (targetDevice.torchOn) Icons.Rounded.FlashlightOff else Icons.Rounded.FlashlightOn,
                                contentDescription = null,
                                tint = NebulaCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(if (targetDevice.torchOn) "Off" else "Torch", color = NebulaCyan, maxLines = 1)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    // Speak Aloud + AI Command
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = customAiCmd,
                            onValueChange = { customAiCmd = it },
                            label = { Text("Speak text or run AI command") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                if (customAiCmd.isNotBlank()) {
                                    onSendCloudCommand(targetDevice.id, CloudCommandAction.SPEAK, customAiCmd, "", "")
                                    customAiCmd = ""
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = "Speak aloud", tint = NebulaCyan)
                        }
                        IconButton(
                            onClick = {
                                if (customAiCmd.isNotBlank()) {
                                    onSendCloudCommand(targetDevice.id, CloudCommandAction.AI_COMMAND, customAiCmd, "", "")
                                    customAiCmd = ""
                                }
                            }
                        ) {
                            Icon(Icons.Rounded.Send, contentDescription = "Run AI command", tint = MysticMagenta)
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    // Safe Quick Remote Command Presets
                    Text(
                        text = "QUICK REMOTE COMMANDS",
                        style = MaterialTheme.typography.labelSmall,
                        color = NebulaCyan
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val quickPresets = listOf(
                            "Mute" to { onSendCloudCommand(targetDevice.id, CloudCommandAction.AI_COMMAND, "mute", "", "") },
                            "Vol 100%" to { onSendCloudCommand(targetDevice.id, CloudCommandAction.AI_COMMAND, "volume 100", "", "") },
                            "Battery %" to { onSendCloudCommand(targetDevice.id, CloudCommandAction.AI_COMMAND, "battery", "", "") },
                            "Open Wi-Fi" to { onSendCloudCommand(targetDevice.id, CloudCommandAction.AI_COMMAND, "open wifi", "", "") },
                            "Bluetooth" to { onSendCloudCommand(targetDevice.id, CloudCommandAction.AI_COMMAND, "open bluetooth", "", "") },
                            "Settings" to { onSendCloudCommand(targetDevice.id, CloudCommandAction.AI_COMMAND, "open settings", "", "") },
                            "Torch ON" to { onSendCloudCommand(targetDevice.id, CloudCommandAction.TORCH_ON, "", "", "") },
                            "Torch OFF" to { onSendCloudCommand(targetDevice.id, CloudCommandAction.TORCH_OFF, "", "", "") }
                        )
                        quickPresets.forEach { (label, onTap) ->
                            AssistChip(
                                onClick = onTap,
                                label = { Text(label, maxLines = 1) },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = SanctumSurface,
                                    labelColor = MaterialTheme.colorScheme.onBackground
                                ),
                                border = BorderStroke(1.dp, SanctumBorder),
                                modifier = Modifier.testTag("cloud_quick_${label.lowercase().replace(" ", "_")}")
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Note: For privacy & Android security, Call Dump, SMS Dump, and silent Live Screen Mirroring are not supported.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    // Double-Confirmed Remote Erase Controls
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { confirmEraseAction = CloudCommandAction.ERASE_APP_DATA },
                            border = BorderStroke(1.dp, AmberRune),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_erase_app_button")
                        ) {
                            Icon(Icons.Rounded.DeleteForever, contentDescription = null, tint = AmberRune, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Erase App", color = AmberRune, maxLines = 1)
                        }
                        Button(
                            onClick = { confirmEraseAction = CloudCommandAction.FACTORY_RESET },
                            colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cloud_factory_wipe_button")
                        ) {
                            Icon(Icons.Rounded.WarningAmber, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Factory Wipe", maxLines = 1)
                        }
                    }
                }
            }
        }

        // 4. Built-in Complete Step-by-Step Control Guide (Hinglish + English)
        SanctumGlassCard(
            modifier = Modifier.fillMaxWidth(),
            borderColor = NebulaCyan.copy(alpha = 0.5f)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.MenuBook, contentDescription = null, tint = NebulaCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "HOW TO USE GUIDE (KAISE CONTROL KAREIN)",
                    style = MaterialTheme.typography.labelMedium,
                    color = NebulaCyan
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            GuideStep("1", "Same Gmail Login", "Dono phones (ya lost phone + apna backup phone) me DR.Strange Ai install karke SAME Gmail account se Sign in karein.")
            GuideStep("2", "Enable Permissions", "Is screen par 'Device Admin' (Lock & Factory Wipe ke liye) aur 'GPS Location' (Map location ke liye) ON rakhein.")
            GuideStep("3", "Control From Anywhere", "Phone kahin bhi kho jaye (internet ON ho), dusre phone me Cloud tab khol kar 'My Gmail Devices' se apna phone chunein.")
            GuideStep("4", "Locate, Lock, Popup & Erase", "Ek tap se fresh GPS/Network fix dekhein, screen Lock karein, 'Admin se baat karein' popup + loud Siren bajayein, ya data Erase/Factory Wipe karein.")
            GuideStep("5", "PC Browser Mode", "Same Wi-Fi/Hotspot par PC browser se control karne ke liye upar 'PC / LAN' mode chunein aur dikhaya gaya URL open karein.")
            GuideStep("6", "Offline / GPS Off Fallback", "GPS band ho to Wi-Fi/Cell network se approximate fix save hota hai, low battery (≤15%) par auto-save hota hai, aur internet wapas aate hi cloud par auto-sync ho jata hai.")
            GuideStep("7", "iPhone / iPad Control (Safari)", "iPhone se control karne ke liye 'PC / LAN' URL Safari me khol kar 'Add to Home Screen' karein. Cloud backend schema Android + iOS dono ke liye compatible hai.")
        }
    }

    confirmEraseAction?.let { action ->
        val isFactory = action == CloudCommandAction.FACTORY_RESET
        AlertDialog(
            onDismissRequest = { confirmEraseAction = null },
            containerColor = SanctumSurface,
            title = {
                Text(
                    text = if (isFactory) "CONFIRM FACTORY WIPE" else "CONFIRM APP DATA ERASE",
                    style = MaterialTheme.typography.headlineMedium,
                    color = AlertCrimson
                )
            },
            text = {
                Text(
                    text = if (isFactory) {
                        "WARNING: This sends a real factory reset command to ${targetDevice?.deviceName ?: "the selected phone"} (requires Device Admin enabled on that phone). All personal data on that phone will be permanently erased!"
                    } else {
                        "This clears all DR.Strange Ai shortcuts, spam rules, call logs, and command history on ${targetDevice?.deviceName ?: "the selected phone"}."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        targetDevice?.let {
                            onSendCloudCommand(it.id, action, "", "", "")
                        }
                        confirmEraseAction = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson)
                ) { Text(if (isFactory) "WIPE DEVICE" else "ERASE APP") }
            },
            dismissButton = {
                TextButton(onClick = { confirmEraseAction = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GuideStep(number: String, title: String, body: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = ElectricAmethyst.copy(alpha = 0.25f),
            border = BorderStroke(1.dp, ElectricAmethyst.copy(alpha = 0.6f))
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium,
                color = NebulaCyan,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
            Text(text = body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
