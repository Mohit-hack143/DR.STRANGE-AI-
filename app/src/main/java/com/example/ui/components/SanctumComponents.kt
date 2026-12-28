package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.AmberRune
import com.example.ui.theme.ArcaneViolet
import com.example.ui.theme.ElectricAmethyst
import com.example.ui.theme.NebulaCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SanctumBorder
import com.example.ui.theme.SanctumCard
import kotlin.math.sin

@Composable
fun CosmicBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_sanctum_realistic)
    } else {
        null
    }
    val infinite = rememberInfiniteTransition(label = "realistic_ambient")
    val drift by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Restart),
        label = "drift"
    )
    val breath by infinite.animateFloat(
        initialValue = 0.88f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(6000, easing = LinearEasing), RepeatMode.Reverse),
        label = "breath"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        // Photorealistic brushed dark aluminum & smoked glass architectural backdrop
        AsyncImage(
            model = R.drawable.img_sanctum_realistic,
            contentDescription = stringResource(R.string.cd_sanctum_bg),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            alpha = 0.88f,
            modifier = Modifier.fillMaxSize()
        )

        // Subtle volumetric overhead ambient light & ultra-fine floating dust motes
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (size.width <= 1f || size.height <= 1f) return@Canvas
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        ArcaneViolet.copy(alpha = 0.14f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.12f),
                    radius = (size.maxDimension * 0.50f * breath).coerceAtLeast(1f)
                ),
                radius = (size.maxDimension * 0.55f).coerceAtLeast(1f),
                center = Offset(size.width * 0.5f, size.height * 0.12f)
            )

            // Whisper-soft ambient dust catching the overhead light (realistic, never noisy)
            for (i in 0 until 10) {
                val px = ((i * 79 + 17) % 92 + 4) / 100f * size.width
                val speed = 0.25f + (i % 3) * 0.12f
                val py = ((((i * 43) / 100f) - drift * speed + 2f) % 1f) * size.height
                val twinkle = 0.15f + 0.45f * ((sin((drift * 6.283f * (1 + i % 2)) + i) + 1f) / 2f)
                val moteColor = if (i % 3 == 0) AmberRune else Color(0xFFD8DAE8)
                drawCircle(
                    color = moteColor.copy(alpha = twinkle * 0.30f),
                    radius = if (i % 4 == 0) 2.2f else 1.4f,
                    center = Offset(px, py)
                )
            }
        }

        // Natural soft vertical vignette so smoked glass cards have rich depth & crisp readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x5208090D),
                            Color(0x2808090D),
                            Color(0xBF08090D)
                        )
                    )
                )
        )
        content()
    }
}

@Composable
fun SanctumGlassCard(
    modifier: Modifier = Modifier,
    borderColor: Color = SanctumBorder,
    containerColor: Color = SanctumCard.copy(alpha = 0.80f),
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(20.dp)
    // Realistic hairline specular rim — subtle top sheen, natural smoked glass edge
    val realisticRim = Brush.verticalGradient(
        colors = listOf(
            Color(0xFFFFFFFF).copy(alpha = 0.16f),
            borderColor.copy(alpha = 0.70f),
            borderColor.copy(alpha = 0.38f)
        )
    )
    Surface(
        modifier = modifier.border(width = 0.85.dp, brush = realisticRim, shape = shape),
        shape = shape,
        color = containerColor,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFFFFFFFF).copy(alpha = 0.035f),
                            Color.Transparent
                        )
                    )
                )
                .padding(16.dp),
            content = content
        )
    }
}

@Composable
fun StatusGlyphPill(
    label: String,
    dotColor: Color,
    pulsing: Boolean = false,
    modifier: Modifier = Modifier
) {
    val alpha = if (pulsing) {
        val transition = rememberInfiniteTransition(label = "pill_pulse")
        val anim by transition.animateFloat(
            initialValue = 0.50f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
            label = "dot_alpha"
        )
        anim
    } else 1f

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = SanctumCard.copy(alpha = 0.86f),
        border = BorderStroke(0.8.dp, Color(0xFFFFFFFF).copy(alpha = 0.12f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.Center) {
                Box(
                    modifier = Modifier
                        .size(11.dp)
                        .clip(CircleShape)
                        .background(dotColor.copy(alpha = alpha * 0.20f))
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(dotColor.copy(alpha = alpha))
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun QuickOrbChip(
    label: String,
    icon: ImageVector,
    active: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderBrush = if (active) {
        Brush.verticalGradient(listOf(AmberRune.copy(alpha = 0.72f), ElectricAmethyst.copy(alpha = 0.55f)))
    } else {
        Brush.verticalGradient(listOf(Color(0xFFFFFFFF).copy(alpha = 0.13f), SanctumBorder.copy(alpha = 0.45f)))
    }
    val bg = if (active) {
        Brush.verticalGradient(listOf(ElectricAmethyst.copy(alpha = 0.24f), SanctumCard.copy(alpha = 0.90f)))
    } else {
        Brush.verticalGradient(listOf(SanctumCard.copy(alpha = 0.86f), Color(0xFF101218).copy(alpha = 0.90f)))
    }
    val tint = if (active) AmberRune else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(bg)
            .border(0.85.dp, borderBrush, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.size(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun SanctumSectionTitle(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(2.5.dp)
                .height(if (subtitle.isNullOrBlank()) 15.dp else 28.dp)
                .clip(RoundedCornerShape(50))
                .background(
                    Brush.verticalGradient(
                        listOf(AmberRune.copy(alpha = 0.85f), ElectricAmethyst.copy(alpha = 0.75f))
                    )
                )
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = NebulaCyan
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
