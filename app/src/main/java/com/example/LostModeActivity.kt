package com.example

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.service.RemoteGuardService
import com.example.service.RemoteGuardStateBus
import com.example.ui.components.CosmicBackground
import com.example.ui.components.SanctumGlassCard
import com.example.ui.theme.AlertCrimson
import com.example.ui.theme.DrStrangeAiTheme
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.MysticMagenta
import com.example.ui.theme.SanctumSurface
import com.example.ui.theme.ShieldEmerald
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

class LostModeActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        val app = application as DrStrangeApp
        val initialPin = runBlocking { app.repository.settings.first().adminPin }

        setContent {
            DrStrangeAiTheme {
                val bus by RemoteGuardStateBus.state.collectAsStateWithLifecycle()
                val msg = bus.lostMessage.ifBlank {
                    intent.getStringExtra(RemoteGuardService.EXTRA_MESSAGE)
                        ?: "This phone is lost. Please contact the admin immediately."
                }
                val adminName = bus.adminName.ifBlank {
                    intent.getStringExtra(RemoteGuardService.EXTRA_ADMIN_NAME) ?: "Device Admin"
                }
                val adminPhone = bus.adminPhone.ifBlank {
                    intent.getStringExtra(RemoteGuardService.EXTRA_ADMIN_PHONE).orEmpty()
                }

                LostModePopupScreen(
                    message = msg,
                    adminName = adminName,
                    adminPhone = adminPhone,
                    expectedPin = initialPin,
                    onTalkToAdmin = {
                        app.sirenEngine.stopSiren()
                        RemoteGuardStateBus.update { it.copy(isSirenPlaying = false) }
                        if (adminPhone.isNotBlank()) {
                            app.deviceController.placeCall(adminPhone, directIfPermitted = true)
                        } else {
                            app.deviceController.launchAppByName("dialer")
                        }
                    },
                    onUnlockSuccess = {
                        app.sirenEngine.stopSiren()
                        RemoteGuardStateBus.update {
                            it.copy(isLostModeActive = false, isSirenPlaying = false)
                        }
                        RemoteGuardStateBus.addLog("LOST_MODE_UNLOCKED", "Unlocked via Admin PIN on device", "DEVICE")
                        finish()
                    }
                )
            }
        }
    }
}

@Composable
private fun LostModePopupScreen(
    message: String,
    adminName: String,
    adminPhone: String,
    expectedPin: String,
    onTalkToAdmin: () -> Unit,
    onUnlockSuccess: () -> Unit
) {
    var showPinDialog by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    // Keep user aware this is Lost Mode popup unless unlocked with PIN
    BackHandler { showPinDialog = true }

    val transition = rememberInfiniteTransition(label = "lost_pulse")
    val pulse by transition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse"
    )

    CosmicBackground {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Pulsing Warning Portal Emblem
                Box(
                    modifier = Modifier.size(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2f, size.height / 2f)
                        val r = size.minDimension / 2f
                        drawCircle(
                            brush = Brush.radialGradient(
                                listOf(AlertCrimson.copy(alpha = 0.45f * pulse), MysticMagenta.copy(alpha = 0.16f), Color.Transparent),
                                center = c,
                                radius = r
                            ),
                            radius = r,
                            center = c
                        )
                        drawCircle(
                            color = AlertCrimson.copy(alpha = pulse),
                            radius = r * 0.76f,
                            center = c,
                            style = Stroke(width = 4f)
                        )
                        drawCircle(
                            color = ElectricAmethyst.copy(alpha = 0.7f),
                            radius = r * 0.62f,
                            center = c,
                            style = Stroke(width = 2.5f)
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = "Lost phone alert",
                        tint = AlertCrimson,
                        modifier = Modifier.size(64.dp)
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = "PHONE LOCKED BY ADMIN",
                    style = MaterialTheme.typography.headlineLarge,
                    color = AlertCrimson,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "ADMIN SE BAAT KAREIN",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(20.dp))
                SanctumGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = AlertCrimson.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Rounded.SupportAgent,
                                contentDescription = null,
                                tint = ShieldEmerald,
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = adminName,
                                style = MaterialTheme.typography.titleLarge,
                                color = ShieldEmerald
                            )
                            Text(
                                text = adminPhone.ifBlank { "Tap Talk to Admin to open dialer" },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))
                Button(
                    onClick = onTalkToAdmin,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ShieldEmerald,
                        contentColor = SanctumSurface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("lost_mode_talk_admin_button")
                ) {
                    Icon(imageVector = Icons.Rounded.Call, contentDescription = null)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("TALK TO ADMIN", style = MaterialTheme.typography.titleMedium)
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showPinDialog = true },
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, ElectricAmethyst.copy(alpha = 0.8f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("lost_mode_unlock_button")
                ) {
                    Icon(imageVector = Icons.Rounded.LockOpen, contentDescription = null, tint = ElectricAmethyst)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Admin PIN Unlock / Stop Alarm", color = MaterialTheme.colorScheme.onBackground)
                }
            }
        }
    }

    if (showPinDialog) {
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            containerColor = SanctumSurface,
            title = {
                Text("ENTER ADMIN PIN", style = MaterialTheme.typography.headlineMedium, color = ElectricAmethyst)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { pinInput = it; pinError = null },
                        label = { Text("Admin PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!pinError.isNullOrBlank()) {
                        Text(pinError!!, color = AlertCrimson, style = MaterialTheme.typography.labelSmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (pinInput.trim() == expectedPin.trim()) {
                            onUnlockSuccess()
                        } else {
                            pinError = "Wrong PIN. Try again."
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ShieldEmerald, contentColor = SanctumSurface)
                ) {
                    Text("UNLOCK")
                }
            },
            dismissButton = {
                TextButton(onClick = { showPinDialog = false }) { Text("Cancel") }
            }
        )
    }
}
