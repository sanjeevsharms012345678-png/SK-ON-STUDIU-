package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ConnectionQuality
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.DeepViolet
import com.example.ui.theme.ElevatedDeck
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LivePulseColors
import com.example.ui.theme.LiveRed
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OxaniumFamily
import com.example.ui.theme.RgbNeonColors
import com.example.ui.theme.SignalExcellent
import com.example.ui.theme.SignalFair
import com.example.ui.theme.SignalGood
import com.example.ui.theme.SignalPoor
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

/**
 * Full-screen atmospheric obsidian & subtle neon studio background.
 */
@Composable
fun StudioAtmosphereBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .background(VoidBlack)
            .drawBehind {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x389D4EDD),
                            Color(0x146D28D9),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.15f, size.height * 0.08f),
                        radius = size.width * 0.95f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x2200F5D4),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.25f),
                        radius = size.width * 0.72f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0x1EFF2A85),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.95f),
                        radius = size.width * 0.85f
                    )
                )
            },
        content = content
    )
}

/**
 * Dark glassmorphic studio panel with crisp purple rim border.
 */
@Composable
fun StudioCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 16.dp,
    borderColor: Color = GlassBorder,
    backgroundColor: Color = ElevatedDeck.copy(alpha = 0.88f),
    contentPadding: PaddingValues = PaddingValues(14.dp),
    content: @Composable BoxScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(backgroundColor)
            .border(1.dp, borderColor, shape)
            .padding(contentPadding),
        content = content
    )
}

/**
 * Animated rotating RGB neon border frame for active buttons & live monitor.
 */
@Composable
fun NeonBorderFrame(
    modifier: Modifier = Modifier,
    isLive: Boolean = false,
    active: Boolean = true,
    cornerRadius: Dp = 16.dp,
    borderWidth: Dp = 2.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "rgb_border")
    val angle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isLive) 2200 else 4200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rgb_angle"
    )
    val palette = if (isLive) LivePulseColors else RgbNeonColors
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .drawBehind {
                if (active) {
                    val strokePx = borderWidth.toPx()
                    rotate(degrees = angle) {
                        drawRoundRect(
                            brush = Brush.sweepGradient(palette),
                            topLeft = Offset(-size.width * 0.25f, -size.height * 0.25f),
                            size = Size(size.width * 1.5f, size.height * 1.5f),
                            style = Stroke(width = strokePx * 4f)
                        )
                    }
                }
            }
            .padding(borderWidth)
            .clip(shape)
            .background(ObsidianSurface),
        content = content
    )
}

/**
 * Animated RGB Neon Primary CTA Button (e.g., START LIVE / END LIVE).
 */
@Composable
fun NeonActionButton(
    text: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isLiveState: Boolean = false,
    isLoading: Boolean = false,
    enabled: Boolean = true,
    tag: String = "neon_action_button"
) {
    val transition = rememberInfiniteTransition(label = "cta_rgb")
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = if (isLiveState) 1800 else 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "cta_rotation"
    )
    val bgBrush = if (isLiveState) {
        Brush.horizontalGradient(listOf(LiveRed, NeonMagenta, Color(0xFFD50000)))
    } else if (enabled) {
        Brush.horizontalGradient(listOf(DeepViolet, NeonPurple, Color(0xFF7B2CBF), NeonMagenta))
    } else {
        Brush.horizontalGradient(listOf(CardSlate, CardSlate))
    }
    val shape = RoundedCornerShape(14.dp)

    Box(
        modifier = modifier
            .heightIn(min = 52.dp)
            .clip(shape)
            .drawBehind {
                if (enabled) {
                    rotate(degrees = rotation) {
                        drawRect(
                            brush = Brush.sweepGradient(
                                if (isLiveState) LivePulseColors else RgbNeonColors
                            ),
                            topLeft = Offset(-size.width * 0.5f, -size.height * 1.5f),
                            size = Size(size.width * 2f, size.height * 4f)
                        )
                    }
                } else {
                    drawRect(color = GlassBorder)
                }
            }
            .padding(2.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bgBrush)
            .clickable(enabled = enabled && !isLoading, onClick = onClick)
            .testTag(tag)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = TextPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) TextPrimary else TextMuted,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = OxaniumFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp,
                    fontSize = 14.sp
                ),
                color = if (enabled) TextPrimary else TextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Glowing LIVE / STANDBY / CONNECTING status badge.
 */
@Composable
fun LiveStatusBadge(
    label: String,
    isLive: Boolean,
    isConnecting: Boolean = false,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "live_dot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(650),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dot_alpha"
    )
    val badgeColor by animateColorAsState(
        targetValue = when {
            isLive -> LiveRed
            isConnecting -> SignalFair
            else -> CardSlate.copy(alpha = 0.9f)
        },
        label = "badge_color"
    )

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(badgeColor)
            .border(
                width = 1.dp,
                color = when {
                    isLive -> Color(0xFFFF8A80)
                    isConnecting -> SignalFair
                    else -> GlassBorder
                },
                shape = RoundedCornerShape(8.dp)
            )
            .padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(
                    when {
                        isLive -> Color.White.copy(alpha = dotAlpha)
                        isConnecting -> VoidBlack.copy(alpha = dotAlpha)
                        else -> TextMuted
                    }
                )
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp
            ),
            color = if (isConnecting) VoidBlack else TextPrimary,
            maxLines = 1
        )
    }
}

/**
 * Signal bars indicator for network & RTMP stream health.
 */
@Composable
fun ConnectionQualityIndicator(
    quality: ConnectionQuality,
    modifier: Modifier = Modifier,
    showLabel: Boolean = true
) {
    val activeColor = when (quality) {
        ConnectionQuality.EXCELLENT -> SignalExcellent
        ConnectionQuality.GOOD -> SignalGood
        ConnectionQuality.FAIR -> SignalFair
        ConnectionQuality.POOR -> SignalPoor
        ConnectionQuality.OFFLINE -> TextMuted
    }
    val activeBars = when (quality) {
        ConnectionQuality.EXCELLENT -> 4
        ConnectionQuality.GOOD -> 3
        ConnectionQuality.FAIR -> 2
        ConnectionQuality.POOR -> 1
        ConnectionQuality.OFFLINE -> 0
    }

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(modifier = Modifier.size(width = 18.dp, height = 14.dp)) {
            val barCount = 4
            val gap = 2.dp.toPx()
            val barWidth = (size.width - gap * (barCount - 1)) / barCount
            for (i in 0 until barCount) {
                val barHeight = size.height * ((i + 1) / barCount.toFloat())
                val x = i * (barWidth + gap)
                val y = size.height - barHeight
                drawRoundRect(
                    color = if (i < activeBars) activeColor else GlassBorder,
                    topLeft = Offset(x, y),
                    size = Size(barWidth, barHeight),
                    cornerRadius = CornerRadius(1.5.dp.toPx(), 1.5.dp.toPx())
                )
            }
        }
        if (showLabel) {
            Text(
                text = quality.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = activeColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Compact numeric stat readout tile (Viewers, Subscribers, Bitrate, FPS).
 */
@Composable
fun TelemetryStatTile(
    label: String,
    value: String,
    accentColor: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    StudioCard(
        modifier = modifier,
        cornerRadius = 12.dp,
        borderColor = accentColor.copy(alpha = 0.35f),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 9.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = value,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = OxaniumFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Segmented horizontal audio VU meter bar with green/cyan/purple/red peak segments.
 */
@Composable
fun AudioVuMeter(
    level: Float,
    muted: Boolean,
    modifier: Modifier = Modifier
) {
    val clampedLevel = if (muted) 0f else level.coerceIn(0f, 1f)
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val segments = 24
        val gap = 2.dp.toPx()
        val segWidth = (size.width - gap * (segments - 1)) / segments
        val litCount = (clampedLevel * segments).toInt()
        for (i in 0 until segments) {
            val ratio = i / segments.toFloat()
            val segColor = when {
                i >= litCount -> GlassBorder.copy(alpha = 0.45f)
                ratio > 0.85f -> LiveRed
                ratio > 0.68f -> SignalFair
                ratio > 0.4f -> CyberCyan
                else -> SignalExcellent
            }
            drawRoundRect(
                color = segColor,
                topLeft = Offset(i * (segWidth + gap), 0f),
                size = Size(segWidth, size.height),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

/**
 * Circular quick-toggle button (48dp minimum touch target guaranteed).
 */
@Composable
fun QuickToggleButton(
    icon: ImageVector,
    label: String,
    active: Boolean,
    activeColor: Color = CyberCyan,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = CircleShape,
            color = if (active) activeColor.copy(alpha = 0.2f) else CardSlate.copy(alpha = 0.75f),
            border = androidx.compose.foundation.BorderStroke(
                width = 1.2.dp,
                color = if (active) activeColor else GlassBorder
            ),
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (active) activeColor else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 10.sp
            ),
            color = if (active) activeColor else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Section label header inside studio panels.
 */
@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    accentColor: Color = NeonPurple,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(accentColor)
            )
            Spacer(Modifier.width(8.dp))
            Column {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        trailing?.invoke()
    }
}
