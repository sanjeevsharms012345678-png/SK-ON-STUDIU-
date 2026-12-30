package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.CaptureSourceMode
import com.example.model.FrameRateOption
import com.example.model.StreamResolution
import com.example.model.StudioUiState
import com.example.ui.components.AudioVuMeter
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElevatedDeck
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.OxaniumFamily
import com.example.ui.theme.SignalExcellent
import com.example.ui.theme.SignalFair
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import kotlin.math.roundToInt

@Composable
fun MixerScreen(
    state: StudioUiState,
    onMicMuteToggle: () -> Unit,
    onMicGainChange: (Float) -> Unit,
    onGameMuteToggle: () -> Unit,
    onGameGainChange: (Float) -> Unit,
    onNoiseSuppressionToggle: () -> Unit,
    onSelectResolution: (StreamResolution) -> Unit,
    onSelectFrameRate: (FrameRateOption) -> Unit,
    onSelectCaptureMode: (CaptureSourceMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val cfg = state.streamConfig

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Audio Mixer Deck
        SectionHeader(
            title = "Audio Mixer",
            subtitle = "Real-time dual-bus game & microphone controls",
            accentColor = CyberCyan
        )

        AudioChannelCard(
            title = "Game / Internal Audio",
            subtitle = if (state.telemetry.isInternalAudioSupported) {
                "Android AudioPlaybackCapture active"
            } else {
                "Requires Android 10+ (API 29) for internal audio"
            },
            level = state.telemetry.gameAudioLevel,
            gain = cfg.gameAudioGain,
            muted = cfg.gameAudioMuted,
            accentColor = CyberCyan,
            activeIcon = Icons.Rounded.VolumeUp,
            mutedIcon = Icons.Rounded.VolumeOff,
            muteTestTag = "mixer_game_mute",
            sliderTestTag = "mixer_game_slider",
            onMuteToggle = onGameMuteToggle,
            onGainChange = onGameGainChange
        )

        AudioChannelCard(
            title = "Microphone",
            subtitle = if (state.hasAudioPermission) "Voice input ready" else "Microphone permission needed",
            level = state.telemetry.micLevel,
            gain = cfg.micGain,
            muted = cfg.micMuted,
            accentColor = SignalExcellent,
            activeIcon = Icons.Rounded.Mic,
            mutedIcon = Icons.Rounded.MicOff,
            muteTestTag = "mixer_mic_mute",
            sliderTestTag = "mixer_mic_slider",
            onMuteToggle = onMicMuteToggle,
            onGainChange = onMicGainChange
        )

        StudioCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NoiseAware,
                        contentDescription = null,
                        tint = NeonPurple,
                        modifier = Modifier.size(22.dp)
                    )
                    Column {
                        Text(
                            text = "Voice Noise Suppression",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = "Hardware DSP filter on mic channel",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
                Switch(
                    checked = cfg.noiseSuppressionEnabled,
                    onCheckedChange = { onNoiseSuppressionToggle() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = NeonPurple
                    ),
                    modifier = Modifier.testTag("noise_suppression_switch")
                )
            }
        }

        // Video Quality Settings: 480p / 720p / 1080p
        Spacer(Modifier.height(2.dp))
        SectionHeader(
            title = "Stream Quality",
            subtitle = "Hardware H.264 encoder target & bitrate",
            accentColor = NeonPurple
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StreamResolution.entries.forEach { res ->
                val selected = cfg.resolution == res
                QualityOptionCard(
                    label = res.label,
                    detail = "${res.videoBitrateKbps / 1000.0} Mbps",
                    selected = selected,
                    accentColor = when (res) {
                        StreamResolution.P480 -> SignalFair
                        StreamResolution.P720 -> CyberCyan
                        StreamResolution.P1080 -> NeonMagenta
                    },
                    testTag = "quality_${res.label}",
                    onClick = { onSelectResolution(res) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Frame Rate Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FrameRateOption.entries.forEach { fps ->
                val selected = cfg.frameRate == fps
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) NeonPurple.copy(alpha = 0.22f) else ElevatedDeck,
                    border = androidx.compose.foundation.BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) NeonPurple else GlassBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { onSelectFrameRate(fps) }
                        .testTag("fps_${fps.fps}")
                ) {
                    Row(
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.HighQuality,
                            contentDescription = null,
                            tint = if (selected) NeonPurple else TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = fps.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) TextPrimary else TextSecondary
                        )
                    }
                }
            }
        }

        // Capture Source Mode
        Spacer(Modifier.height(2.dp))
        SectionHeader(
            title = "Capture Source",
            subtitle = "Choose gaming screen share, facecam, or both",
            accentColor = NeonMagenta
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            CaptureSourceMode.entries.forEach { mode ->
                val selected = cfg.captureMode == mode
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) NeonMagenta.copy(alpha = 0.16f) else ElevatedDeck,
                    border = androidx.compose.foundation.BorderStroke(
                        width = if (selected) 1.5.dp else 1.dp,
                        color = if (selected) NeonMagenta else GlassBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectCaptureMode(mode) }
                        .testTag("source_${mode.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = when (mode) {
                                CaptureSourceMode.SCREEN_AND_FACECAM -> Icons.Rounded.Cast
                                CaptureSourceMode.SCREEN_ONLY -> Icons.Rounded.GraphicEq
                                CaptureSourceMode.CAMERA_ONLY -> Icons.Rounded.Videocam
                            },
                            contentDescription = null,
                            tint = if (selected) NeonMagenta else TextSecondary,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = TextPrimary
                            )
                            Text(
                                text = when (mode) {
                                    CaptureSourceMode.SCREEN_AND_FACECAM -> "Share mobile gameplay with corner front camera PiP"
                                    CaptureSourceMode.SCREEN_ONLY -> "Full-screen gameplay capture with zero camera overlay"
                                    CaptureSourceMode.CAMERA_ONLY -> "Full-screen front camera stream for IRL or chat"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (selected) {
                            Text(
                                text = "ACTIVE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = NeonMagenta
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun AudioChannelCard(
    title: String,
    subtitle: String,
    level: Float,
    gain: Float,
    muted: Boolean,
    accentColor: Color,
    activeIcon: androidx.compose.ui.graphics.vector.ImageVector,
    mutedIcon: androidx.compose.ui.graphics.vector.ImageVector,
    muteTestTag: String,
    sliderTestTag: String,
    onMuteToggle: () -> Unit,
    onGainChange: (Float) -> Unit
) {
    StudioCard(
        borderColor = if (muted) LiveRed.copy(alpha = 0.45f) else accentColor.copy(alpha = 0.35f)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (muted) "MUTED" else "${(gain * 100).roundToInt()}%",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = if (muted) LiveRed else accentColor
                )
                Spacer(Modifier.width(6.dp))
                IconButton(
                    onClick = onMuteToggle,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (muted) LiveRed.copy(alpha = 0.2f) else accentColor.copy(alpha = 0.16f))
                        .testTag(muteTestTag)
                ) {
                    Icon(
                        imageVector = if (muted) mutedIcon else activeIcon,
                        contentDescription = title,
                        tint = if (muted) LiveRed else accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            AudioVuMeter(level = level, muted = muted)
            Slider(
                value = gain,
                onValueChange = onGainChange,
                valueRange = 0f..1.5f,
                colors = SliderDefaults.colors(
                    thumbColor = if (muted) LiveRed else accentColor,
                    activeTrackColor = if (muted) LiveRed.copy(alpha = 0.4f) else accentColor,
                    inactiveTrackColor = CardSlate
                ),
                modifier = Modifier.testTag(sliderTestTag)
            )
        }
    }
}

@Composable
private fun QualityOptionCard(
    label: String,
    detail: String,
    selected: Boolean,
    accentColor: Color,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) accentColor.copy(alpha = 0.18f) else ElevatedDeck)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accentColor else GlassBorder,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag(testTag)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontFamily = OxaniumFamily,
                    fontSize = 19.sp
                ),
                color = if (selected) accentColor else TextPrimary
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                color = TextSecondary
            )
        }
    }
}
