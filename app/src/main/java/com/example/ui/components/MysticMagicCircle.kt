package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.service.OrbPhase
import com.example.ui.theme.AmberRune
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.MysticMagenta
import com.example.ui.theme.NebulaCyan
import com.example.ui.theme.SoftLavender
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun MysticMagicCircle(
    phase: OrbPhase,
    audioLevel: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.94f else 1f,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = 400f),
        label = "orb_press_scale"
    )

    val primaryGlow by animateColorAsState(
        targetValue = when (phase) {
            OrbPhase.IDLE -> ArcaneViolet
            OrbPhase.ARMED -> ElectricAmethyst
            OrbPhase.LISTENING -> MysticMagenta
            OrbPhase.PROCESSING -> NebulaCyan
            OrbPhase.SPEAKING -> SoftLavender
        },
        animationSpec = tween(280),
        label = "orb_primary_glow"
    )

    val secondaryGlow by animateColorAsState(
        targetValue = when (phase) {
            OrbPhase.IDLE -> Color(0xFF6B21A8)
            OrbPhase.ARMED -> MysticMagenta.copy(alpha = 0.85f)
            OrbPhase.LISTENING -> ElectricAmethyst
            OrbPhase.PROCESSING -> ElectricAmethyst
            OrbPhase.SPEAKING -> MysticMagenta
        },
        animationSpec = tween(280),
        label = "orb_secondary_glow"
    )

    val smoothedAudio by animateFloatAsState(
        targetValue = audioLevel.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 90),
        label = "orb_audio_level"
    )

    val infinite = rememberInfiniteTransition(label = "magic_circle_infinite")
    val outerAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 24000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "outer_angle"
    )
    val innerAngle by infinite.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 15000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "inner_angle"
    )
    val fastAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "fast_angle"
    )
    val breathe by infinite.animateFloat(
        initialValue = 0.90f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathe"
    )
    val waveProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave"
    )

    val speedBoost = when (phase) {
        OrbPhase.IDLE -> 1f
        OrbPhase.ARMED -> 1.25f
        OrbPhase.LISTENING -> 2.1f
        OrbPhase.PROCESSING -> 3.4f
        OrbPhase.SPEAKING -> 1.7f
    }
    val cdText = stringResource(R.string.cd_magic_orb)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .aspectRatio(1f)
            .scale(pressScale)
            .testTag("magic_circle_orb")
            .semantics { contentDescription = cdText }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f
            if (maxR <= 1f) return@Canvas
            val energy = (smoothedAudio * 0.85f) + if (phase == OrbPhase.LISTENING || phase == OrbPhase.SPEAKING) 0.25f else 0f

            // 1. Soft Realistic Optical Ambient Aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        primaryGlow.copy(alpha = (0.24f + energy * 0.18f).coerceAtMost(0.46f)),
                        secondaryGlow.copy(alpha = 0.10f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = maxR * breathe
                ),
                radius = maxR,
                center = center
            )

            // 2. Expanding portal ripple waves when active
            if (phase == OrbPhase.LISTENING || phase == OrbPhase.PROCESSING || phase == OrbPhase.SPEAKING) {
                for (i in 0..1) {
                    val p = (waveProgress + i * 0.5f) % 1f
                    drawCircle(
                        color = primaryGlow.copy(alpha = (1f - p) * 0.45f),
                        radius = maxR * (0.34f + p * 0.64f),
                        center = center,
                        style = Stroke(width = (3f - p * 2f).coerceAtLeast(1f))
                    )
                }
            }

            // 3. Outer Glowing Double Perimeter Rings
            val rOuter = maxR * 0.90f
            drawCircle(
                color = primaryGlow.copy(alpha = 0.26f),
                radius = rOuter,
                center = center,
                style = Stroke(width = 10f)
            )
            drawCircle(
                color = primaryGlow.copy(alpha = 0.92f),
                radius = rOuter,
                center = center,
                style = Stroke(width = 2.4f)
            )
            drawCircle(
                color = secondaryGlow.copy(alpha = 0.68f),
                radius = rOuter * 0.91f,
                center = center,
                style = Stroke(width = 1.6f)
            )
            // Subtle outer holographic cyan dashed arc
            rotate(degrees = (-innerAngle * 0.5f) % 360f, pivot = center) {
                val holoR = maxR * 0.975f
                val holoTopLeft = Offset(center.x - holoR, center.y - holoR)
                val holoSize = Size(holoR * 2f, holoR * 2f)
                for (k in 0 until 3) {
                    drawArc(
                        color = NebulaCyan.copy(alpha = 0.42f),
                        startAngle = k * 120f + 16f,
                        sweepAngle = 36f,
                        useCenter = false,
                        topLeft = holoTopLeft,
                        size = holoSize,
                        style = Stroke(width = 2.0f, cap = StrokeCap.Round)
                    )
                }
            }

            // 4. Outer Rotating Runic Band & Tick Marks
            rotate(degrees = (outerAngle * speedBoost) % 360f, pivot = center) {
                val rBand = rOuter * 0.955f
                val count = 36
                for (i in 0 until count) {
                    val angleRad = (i * (360.0 / count)) * PI / 180.0
                    val isMajor = i % 3 == 0
                    val innerLen = if (isMajor) rOuter * 0.90f else rOuter * 0.93f
                    val outerLen = if (isMajor) rOuter * 0.995f else rOuter * 0.98f
                    val p1 = Offset(center.x + cos(angleRad).toFloat() * innerLen, center.y + sin(angleRad).toFloat() * innerLen)
                    val p2 = Offset(center.x + cos(angleRad).toFloat() * outerLen, center.y + sin(angleRad).toFloat() * outerLen)
                    drawLine(
                        color = if (isMajor) SoftLavender.copy(alpha = 0.85f) else primaryGlow.copy(alpha = 0.52f),
                        start = p1,
                        end = p2,
                        strokeWidth = if (isMajor) 2.8f else 1.4f,
                        cap = StrokeCap.Round
                    )

                    if (isMajor) {
                        val nodePos = Offset(
                            center.x + cos(angleRad + 0.08).toFloat() * (rBand - 1f),
                            center.y + sin(angleRad + 0.08).toFloat() * (rBand - 1f)
                        )
                        drawCircle(color = MysticMagenta.copy(alpha = 0.9f), radius = 3.2f, center = nodePos)
                    }
                }
            }

            // 5. Segmented Arcane Energy Arcs
            rotate(degrees = (fastAngle * if (phase == OrbPhase.PROCESSING) 2.4f else 0.7f) % 360f, pivot = center) {
                val arcR = maxR * 0.80f
                val topLeft = Offset(center.x - arcR, center.y - arcR)
                val arcSize = Size(arcR * 2f, arcR * 2f)
                val sweepColor = if (phase == OrbPhase.PROCESSING) NebulaCyan else primaryGlow
                for (a in 0 until 4) {
                    drawArc(
                        color = sweepColor.copy(alpha = 0.75f),
                        startAngle = a * 90f + 12f,
                        sweepAngle = 52f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = 3.4f, cap = StrokeCap.Round)
                    )
                }
            }

            // 6. Sacred Geometry Octagram (Two Counter-Rotated Squares)
            val rGeo = maxR * 0.72f
            rotate(degrees = (innerAngle * speedBoost) % 360f, pivot = center) {
                drawPolygon(center = center, radius = rGeo, sides = 4, color = primaryGlow.copy(alpha = 0.25f), stroke = 7f)
                drawPolygon(center = center, radius = rGeo, sides = 4, color = SoftLavender.copy(alpha = 0.80f), stroke = 2.1f)
                rotate(degrees = 45f, pivot = center) {
                    drawPolygon(center = center, radius = rGeo, sides = 4, color = secondaryGlow.copy(alpha = 0.26f), stroke = 7f)
                    drawPolygon(center = center, radius = rGeo, sides = 4, color = MysticMagenta.copy(alpha = 0.85f), stroke = 2.0f)
                }
            }

            // 7. Inner Sacred Hexagram (Two Interlaced Triangles)
            val rHex = maxR * 0.56f
            rotate(degrees = (outerAngle * speedBoost * 1.3f) % 360f, pivot = center) {
                drawPolygon(center = center, radius = rHex, sides = 3, color = primaryGlow.copy(alpha = 0.88f), stroke = 2.2f)
                rotate(degrees = 60f, pivot = center) {
                    drawPolygon(center = center, radius = rHex, sides = 3, color = SoftLavender.copy(alpha = 0.65f), stroke = 1.8f)
                }
            }

            // 7B. Eldritch Solar Gold Spark Ring (Signature Doctor Strange Accent)
            rotate(degrees = (-fastAngle * speedBoost * 0.9f) % 360f, pivot = center) {
                val sparkR = maxR * 0.64f
                val sparkTopLeft = Offset(center.x - sparkR, center.y - sparkR)
                val sparkSize = Size(sparkR * 2f, sparkR * 2f)
                for (s in 0 until 6) {
                    drawArc(
                        color = AmberRune.copy(alpha = if (phase == OrbPhase.IDLE) 0.32f else 0.72f),
                        startAngle = s * 60f + 8f,
                        sweepAngle = 22f,
                        useCenter = false,
                        topLeft = sparkTopLeft,
                        size = sparkSize,
                        style = Stroke(width = 2.0f, cap = StrokeCap.Round)
                    )
                    val nodeAngle = (s * 60.0) * PI / 180.0
                    val nx = center.x + cos(nodeAngle).toFloat() * sparkR
                    val ny = center.y + sin(nodeAngle).toFloat() * sparkR
                    drawCircle(color = AmberRune.copy(alpha = 0.75f), radius = 2.6f, center = Offset(nx, ny))
                }
            }

            // 8. Live Audio-Reactive Spectrum Equalizer Ring
            val specBars = 48
            val specBase = maxR * 0.41f
            for (i in 0 until specBars) {
                val angleDeg = i * (360f / specBars) + (fastAngle * 0.3f)
                val rad = angleDeg * PI / 180.0
                val harmonic = ((sin(rad * 6.0 + waveProgress * 2.0 * PI) + 1.0) / 2.0).toFloat()
                val idleLen = 4f + harmonic * 8f
                val activeBoost = energy * (14f + harmonic * 30f)
                val len = idleLen + activeBoost
                val start = Offset(
                    center.x + cos(rad).toFloat() * specBase,
                    center.y + sin(rad).toFloat() * specBase
                )
                val end = Offset(
                    center.x + cos(rad).toFloat() * (specBase + len),
                    center.y + sin(rad).toFloat() * (specBase + len)
                )
                drawLine(
                    brush = Brush.linearGradient(
                        colors = listOf(primaryGlow.copy(alpha = 0.9f), SoftLavender.copy(alpha = 0.95f)),
                        start = start,
                        end = end
                    ),
                    start = start,
                    end = end,
                    strokeWidth = if (phase == OrbPhase.LISTENING) 3.4f else 2.4f,
                    cap = StrokeCap.Round
                )
            }

            // 9. Realistic Smoked-Glass Optical Lens Core
            val rCore = maxR * (0.31f + (smoothedAudio * 0.042f)) * (if (phase == OrbPhase.SPEAKING) breathe else 1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF2B273F),
                        Color(0xFF181722),
                        Color(0xFF0E0F15)
                    ),
                    center = Offset(center.x - rCore * 0.18f, center.y - rCore * 0.22f),
                    radius = rCore * 1.2f
                ),
                radius = rCore,
                center = center
            )
            // Subtle specular lens rim
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFFFFFFFF).copy(alpha = 0.45f),
                        primaryGlow.copy(alpha = 0.72f),
                        Color(0xFF000000).copy(alpha = 0.40f)
                    )
                ),
                radius = rCore,
                center = center,
                style = Stroke(width = 2.0f)
            )

            // 10. Fine Precision Aperture Outline inside Core
            val eyeW = rCore * 1.20f
            val eyeH = rCore * 0.52f
            val eyePath = Path().apply {
                moveTo(center.x - eyeW / 2f, center.y)
                quadraticTo(center.x, center.y - eyeH, center.x + eyeW / 2f, center.y)
                quadraticTo(center.x, center.y + eyeH, center.x - eyeW / 2f, center.y)
                close()
            }
            drawPath(
                path = eyePath,
                color = SoftLavender.copy(alpha = 0.24f),
                style = Stroke(width = 1.2f)
            )
        }

        // Crisp center vector icon representing live state
        val icon = when (phase) {
            OrbPhase.LISTENING -> Icons.Rounded.GraphicEq
            OrbPhase.PROCESSING -> Icons.Rounded.AutoAwesome
            OrbPhase.SPEAKING -> Icons.Rounded.RecordVoiceOver
            OrbPhase.IDLE, OrbPhase.ARMED -> Icons.Rounded.Mic
        }
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = primaryGlow,
            modifier = Modifier.size(34.dp)
        )
    }
}

private fun DrawScope.drawPolygon(
    center: Offset,
    radius: Float,
    sides: Int,
    color: Color,
    stroke: Float
) {
    val path = Path()
    for (i in 0 until sides) {
        val angle = (i * (360.0 / sides) - 90.0) * PI / 180.0
        val x = center.x + cos(angle).toFloat() * radius
        val y = center.y + sin(angle).toFloat() * radius
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = stroke)
    )
}
