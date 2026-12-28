package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CallMade
import androidx.compose.material.icons.rounded.CallReceived
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.CallLogEntity
import com.example.data.local.SanctumSettings
import com.example.data.local.SpamRuleEntity
import com.example.ui.components.SanctumGlassCard
import com.example.ui.components.SanctumSectionTitle
import com.example.ui.components.StatusGlyphPill
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.MysticMagenta
import com.example.ui.theme.SanctumBorder
import com.example.ui.theme.SanctumSurface
import com.example.ui.theme.ShieldEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun CallManagerScreen(
    settings: SanctumSettings,
    spamRules: List<SpamRuleEntity>,
    callLogs: List<CallLogEntity>,
    hasScreeningRole: Boolean,
    hasContactsPermission: Boolean,
    onRequestScreeningRole: () -> Unit,
    onRequestContactsPermission: () -> Unit,
    onToggleCallerAnnouncer: (Boolean) -> Unit,
    onToggleSpamAutoBlock: (Boolean) -> Unit,
    onToggleBlockUnknown: (Boolean) -> Unit,
    onAddSpamRule: (String, String, Boolean) -> Unit,
    onToggleSpamRule: (SpamRuleEntity, Boolean) -> Unit,
    onDeleteSpamRule: (SpamRuleEntity) -> Unit,
    onClearCallLogs: () -> Unit,
    onTestAnnouncer: () -> Unit,
    onTestSpamShield: () -> Unit,
    onOpenDialer: () -> Unit,
    onCallBack: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddRule by remember { mutableStateOf(false) }
    val blockedCount = callLogs.count { it.disposition == "BLOCKED_SPAM" }
    val announcedCount = callLogs.count { it.disposition == "ANNOUNCED" }

    val previewShield = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_call_shield)
    } else null

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = Color.Transparent,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenDialer,
                containerColor = ShieldEmerald,
                contentColor = SanctumSurface,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.testTag("open_dialer_fab")
            ) {
                Icon(imageVector = Icons.Rounded.Dialpad, contentDescription = "Open Portal Dialer")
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
                    text = "CALL SHIELD",
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Incoming screening, caller name readout & local spam auto-block.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Hero Arcane Shield Banner
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 7.5f)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_call_shield,
                        contentDescription = stringResource(R.string.cd_call_shield_banner),
                        placeholder = previewShield,
                        error = previewShield,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xD806040D), Color(0x5506040D), Color(0xC006040D))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusGlyphPill(
                                label = if (hasScreeningRole) "ROLE ACTIVE" else "SETUP NEEDED",
                                dotColor = if (hasScreeningRole) ShieldEmerald else MysticMagenta,
                                pulsing = hasScreeningRole
                            )
                            StatusGlyphPill(
                                label = "$blockedCount BLOCKED",
                                dotColor = AlertCrimson
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = "$announcedCount Announced • ${spamRules.count { it.isEnabled }} Rules",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "On-device spam protection",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            // Role & Contacts Setup Cards (Honest Android permissions)
            if (!hasScreeningRole || !hasContactsPermission) {
                item {
                    SanctumGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MysticMagenta.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = "ACTIVATE REAL CALL CONTROL",
                            style = MaterialTheme.typography.labelMedium,
                            color = MysticMagenta
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        if (!hasScreeningRole) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Set as Call Screening app to auto-block spam",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Button(
                                    onClick = onRequestScreeningRole,
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricAmethyst),
                                    modifier = Modifier.testTag("grant_screening_role_button")
                                ) {
                                    Text("Enable")
                                }
                            }
                        }
                        if (!hasContactsPermission) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Contacts access to read caller names aloud",
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = onRequestContactsPermission,
                                    border = BorderStroke(1.dp, ElectricAmethyst)
                                ) {
                                    Text("Allow")
                                }
                            }
                        }
                    }
                }
            }

            // Protection Toggles Card
            item {
                SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
                    CallToggleRow(
                        icon = Icons.Rounded.RecordVoiceOver,
                        title = "Read Out Caller Names",
                        subtitle = "Speaks contact name aloud via TTS on incoming calls",
                        checked = settings.callerAnnouncerEnabled,
                        onCheckedChange = onToggleCallerAnnouncer
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CallToggleRow(
                        icon = Icons.Rounded.Shield,
                        title = "Auto-Block Spam Rules",
                        subtitle = "Automatically rejects matching spam prefixes & numbers",
                        checked = settings.spamAutoBlockEnabled,
                        onCheckedChange = onToggleSpamAutoBlock
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    CallToggleRow(
                        icon = Icons.Rounded.Block,
                        title = "Block Unknown Numbers",
                        subtitle = "Reject callers not saved in your contacts",
                        checked = settings.blockUnknownNumbers,
                        onCheckedChange = onToggleBlockUnknown
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onTestAnnouncer,
                            border = BorderStroke(1.dp, ElectricAmethyst.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_announcer_button")
                        ) {
                            Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Voice", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onTestSpamShield,
                            border = BorderStroke(1.dp, AlertCrimson.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("test_spam_shield_button")
                        ) {
                            Icon(Icons.Rounded.Shield, contentDescription = null, modifier = Modifier.size(16.dp), tint = AlertCrimson)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Test Shield", color = AlertCrimson, maxLines = 1)
                        }
                    }
                }
            }

            // Custom Spam Rules Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SanctumSectionTitle(
                        title = "Spam Blocklist Rules",
                        subtitle = "${spamRules.size} local rules"
                    )
                    Button(
                        onClick = { showAddRule = true },
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricAmethyst),
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("add_spam_rule_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Add Rule")
                    }
                }
            }

            items(spamRules, key = { it.id }) { rule ->
                SanctumGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = if (rule.isEnabled) AlertCrimson.copy(alpha = 0.45f) else SanctumBorder
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = rule.pattern,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "${rule.label} • ${if (rule.isPrefix) "Prefix" else "Exact"} • ${rule.hitCount} blocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Switch(
                            checked = rule.isEnabled,
                            onCheckedChange = { onToggleSpamRule(rule, it) }
                        )
                        IconButton(onClick = { onDeleteSpamRule(rule) }) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete spam rule",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            // Recent Screened Call Logs
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SanctumSectionTitle(title = "Screened Call Log")
                    if (callLogs.isNotEmpty()) {
                        TextButton(onClick = onClearCallLogs) {
                            Text("Clear", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }

            if (callLogs.isEmpty()) {
                item {
                    SanctumGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = ShieldEmerald,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = "No calls screened yet. Tap Test Voice or Test Shield above to preview caller readout and blocking.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(callLogs.take(15), key = { it.id }) { log ->
                    val (badgeColor, badgeIcon) = when (log.disposition) {
                        "BLOCKED_SPAM" -> AlertCrimson to Icons.Rounded.Block
                        "OUTGOING" -> ElectricAmethyst to Icons.Rounded.CallMade
                        "ANNOUNCED" -> ShieldEmerald to Icons.Rounded.CallReceived
                        else -> MaterialTheme.colorScheme.primary to Icons.Rounded.Call
                    }
                    SanctumGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = badgeColor.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = badgeColor.copy(alpha = 0.16f),
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = badgeIcon,
                                    contentDescription = null,
                                    tint = badgeColor,
                                    modifier = Modifier.padding(9.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = log.callerName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${log.phoneNumber} • ${log.reason}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(log.timestamp)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeColor
                                )
                            }
                            if (log.phoneNumber.any { it.isDigit() }) {
                                IconButton(onClick = { onCallBack(log.phoneNumber) }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "Call back",
                                        tint = ShieldEmerald
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddRule) {
        AddSpamRuleDialog(
            onDismiss = { showAddRule = false },
            onAdd = { pattern, label, isPrefix ->
                onAddSpamRule(pattern, label, isPrefix)
                showAddRule = false
            }
        )
    }
}

@Composable
private fun CallToggleRow(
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
            modifier = Modifier.size(22.dp)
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
private fun AddSpamRuleDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, Boolean) -> Unit
) {
    var pattern by remember { mutableStateOf("") }
    var label by remember { mutableStateOf("") }
    var isPrefix by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SanctumSurface,
        title = {
            Text(
                text = "ADD SPAM RULE",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Number or Prefix") },
                    placeholder = { Text("e.g., 140 or +919876543210") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label") },
                    placeholder = { Text("e.g., Bank promo robocall") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isPrefix,
                        onClick = { isPrefix = true },
                        label = { Text("Starts With") }
                    )
                    FilterChip(
                        selected = !isPrefix,
                        onClick = { isPrefix = false },
                        label = { Text("Exact Match") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(pattern, label, isPrefix) },
                enabled = pattern.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AlertCrimson)
            ) {
                Text("BLOCK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
