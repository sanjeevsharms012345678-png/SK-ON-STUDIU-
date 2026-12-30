package com.example.ui.screens

import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BroadcastLifecycle
import com.example.model.CaptureSourceMode
import com.example.model.StudioUiState
import com.example.streaming.FacecamPreview
import com.example.ui.components.AudioVuMeter
import com.example.ui.components.ConnectionQualityIndicator
import com.example.ui.components.LiveStatusBadge
import com.example.ui.components.NeonActionButton
import com.example.ui.components.NeonBorderFrame
import com.example.ui.components.QuickToggleButton
import com.example.ui.components.SectionHeader
import com.example.ui.components.StudioCard
import com.example.ui.components.TelemetryStatTile
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElevatedDeck
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OxaniumFamily
import com.example.ui.theme.SignalExcellent
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack
import java.util.Locale

@Composable
fun StudioScreen(
    state: StudioUiState,
    isLandscape: Boolean,
    onStartLive: () -> Unit,
    onEndLive: () -> Unit,
    onToggleScreenCapture: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleGameAudio: () -> Unit,
    onToggleFacecam: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleLandscape: () -> Unit,
    onOpenBroadcastTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (isLandscape) {
        LandscapeGamingDeck(
            state = state,
            onStartLive = onStartLive,
            onEndLive = onEndLive,
            onToggleScreenCapture = onToggleScreenCapture,
            onToggleMic = onToggleMic,
            onToggleGameAudio = onToggleGameAudio,
            onToggleFacecam = onToggleFacecam,
            onSwitchCamera = onSwitchCamera,
            onToggleLandscape = onToggleLandscape,
            modifier = modifier
        )
    } else {
        PortraitStudioDeck(
            state = state,
            onStartLive = onStartLive,
            onEndLive = onEndLive,
            onToggleScreenCapture = onToggleScreenCapture,
            onToggleMic = onToggleMic,
            onToggleGameAudio = onToggleGameAudio,
            onToggleFacecam = onToggleFacecam,
            onSwitchCamera = onSwitchCamera,
            onToggleLandscape = onToggleLandscape,
            onOpenBroadcastTab = onOpenBroadcastTab,
            modifier = modifier
        )
    }
}

@Composable
private fun PortraitStudioDeck(
    state: StudioUiState,
    onStartLive: () -> Unit,
    onEndLive: () -> Unit,
    onToggleScreenCapture: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleGameAudio: () -> Unit,
    onToggleFacecam: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleLandscape: () -> Unit,
    onOpenBroadcastTab: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = state.broadcastLifecycle == BroadcastLifecycle.LIVE
    val isBusy = state.broadcastLifecycle == BroadcastLifecycle.PREPARING ||
        state.broadcastLifecycle == BroadcastLifecycle.ENDING

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Live Stream Preview Monitor
        LivePreviewMonitor(
            state = state,
            onSwitchCamera = onSwitchCamera,
            onToggleLandscape = onToggleLandscape,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9.5f)
        )

        // Primary Start Live / End Live RGB Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NeonActionButton(
                text = when (state.broadcastLifecycle) {
                    BroadcastLifecycle.LIVE -> stringResource(R.string.action_end_live)
                    BroadcastLifecycle.PREPARING -> "STARTING..."
                    BroadcastLifecycle.ENDING -> "ENDING..."
                    BroadcastLifecycle.TESTING -> "LIVE (SYNC)"
                    else -> stringResource(R.string.action_start_live)
                },
                icon = if (isLive) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                onClick = { if (isLive) onEndLive() else onStartLive() },
                isLiveState = isLive,
                isLoading = isBusy,
                tag = if (isLive) "end_live_button" else "start_live_button",
                modifier = Modifier.weight(1f)
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (state.telemetry.isCapturingScreen) CyberCyan.copy(alpha = 0.16f) else CardSlate,
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (state.telemetry.isCapturingScreen) CyberCyan else GlassBorder
                ),
                modifier = Modifier
                    .height(52.dp)
                    .clickable(onClick = onToggleScreenCapture)
                    .testTag("screen_capture_button")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cast,
                        contentDescription = stringResource(R.string.cd_toggle_screen_share),
                        tint = if (state.telemetry.isCapturingScreen) CyberCyan else TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (state.telemetry.isCapturingScreen) "STOP" else "CAPTURE",
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                        color = if (state.telemetry.isCapturingScreen) CyberCyan else TextPrimary
                    )
                }
            }
        }

        // Quick Control Deck
        StudioCard(contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                QuickToggleButton(
                    icon = if (state.streamConfig.micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                    label = if (state.streamConfig.micMuted) "MIC OFF" else "MIC ON",
                    active = !state.streamConfig.micMuted,
                    activeColor = SignalExcellent,
                    contentDescription = stringResource(R.string.cd_toggle_mic),
                    testTag = "quick_mic_toggle",
                    onClick = onToggleMic
                )
                QuickToggleButton(
                    icon = if (state.streamConfig.gameAudioMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                    label = if (state.streamConfig.gameAudioMuted) "GAME OFF" else "GAME ON",
                    active = !state.streamConfig.gameAudioMuted,
                    activeColor = CyberCyan,
                    contentDescription = stringResource(R.string.cd_toggle_game_audio),
                    testTag = "quick_game_audio_toggle",
                    onClick = onToggleGameAudio
                )
                QuickToggleButton(
                    icon = if (state.streamConfig.facecamEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                    label = if (state.streamConfig.facecamEnabled) "CAM ON" else "CAM OFF",
                    active = state.streamConfig.facecamEnabled,
                    activeColor = NeonPurple,
                    contentDescription = stringResource(R.string.cd_toggle_camera),
                    testTag = "quick_cam_toggle",
                    onClick = onToggleFacecam
                )
                QuickToggleButton(
                    icon = Icons.Rounded.ScreenRotation,
                    label = "LANDSCAPE",
                    active = state.streamConfig.landscapeGamingMode,
                    activeColor = NeonMagenta,
                    contentDescription = stringResource(R.string.cd_toggle_landscape),
                    testTag = "quick_landscape_toggle",
                    onClick = onToggleLandscape
                )
            }
        }

        // Live Viewer & Subscriber Telemetry Grid
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TelemetryStatTile(
                label = stringResource(R.string.label_viewers),
                value = formatCompactCount(state.concurrentViewers),
                accentColor = LiveRed,
                icon = Icons.Rounded.PeopleAlt,
                modifier = Modifier.weight(1f)
            )
            TelemetryStatTile(
                label = stringResource(R.string.label_subscribers),
                value = state.account?.let {
                    if (it.hiddenSubscriberCount) "HIDDEN" else formatCompactCount(it.subscriberCount)
                } ?: "—",
                accentColor = NeonPurple,
                icon = Icons.Rounded.Group,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            TelemetryStatTile(
                label = stringResource(R.string.label_bitrate),
                value = "${state.telemetry.encodedBitrateKbps} kbps",
                accentColor = CyberCyan,
                icon = Icons.Rounded.Wifi,
                modifier = Modifier.weight(1f)
            )
            TelemetryStatTile(
                label = stringResource(R.string.label_fps),
                value = "${state.telemetry.currentFps} / ${state.streamConfig.frameRate.fps}",
                accentColor = NeonMagenta,
                icon = Icons.Rounded.Speed,
                modifier = Modifier.weight(1f)
            )
        }

        // Mini Live Audio Levels Strip
        StudioCard(contentPadding = PaddingValues(14.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Signal & Audio Levels",
                    accentColor = CyberCyan,
                    trailing = {
                        ConnectionQualityIndicator(quality = state.telemetry.connectionQuality)
                    }
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.Mic,
                        contentDescription = null,
                        tint = SignalExcellent,
                        modifier = Modifier.size(16.dp)
                    )
                    AudioVuMeter(
                        level = state.telemetry.micLevel,
                        muted = state.streamConfig.micMuted,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        Icons.Rounded.GraphicEq,
                        contentDescription = null,
                        tint = CyberCyan,
                        modifier = Modifier.size(16.dp)
                    )
                    AudioVuMeter(
                        level = state.telemetry.gameAudioLevel,
                        muted = state.streamConfig.gameAudioMuted,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Active Stream Info Card
        StudioCard(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenBroadcastTab)
                .testTag("active_broadcast_card"),
            borderColor = NeonPurple.copy(alpha = 0.4f)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_default_thumbnail)
                } else null
                AsyncImage(
                    model = state.streamConfig.thumbnailUri?.let(Uri::parse) ?: R.drawable.img_default_thumbnail,
                    contentDescription = stringResource(R.string.cd_stream_thumbnail),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .width(96.dp)
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(8.dp))
                        .border(1.dp, GlassBorder, RoundedCornerShape(8.dp))
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = state.streamConfig.title.ifBlank { "Untitled Live Stream" },
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${state.streamConfig.resolution.label} • ${state.streamConfig.frameRate.label} • ${state.streamConfig.privacy.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = CyberCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (state.isAuthenticated) {
                            "Channel: ${state.account?.channelTitle}"
                        } else {
                            "Tap to connect YouTube & customize"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun LandscapeGamingDeck(
    state: StudioUiState,
    onStartLive: () -> Unit,
    onEndLive: () -> Unit,
    onToggleScreenCapture: () -> Unit,
    onToggleMic: () -> Unit,
    onToggleGameAudio: () -> Unit,
    onToggleFacecam: () -> Unit,
    onSwitchCamera: () -> Unit,
    onToggleLandscape: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = state.broadcastLifecycle == BroadcastLifecycle.LIVE
    val isBusy = state.broadcastLifecycle == BroadcastLifecycle.PREPARING ||
        state.broadcastLifecycle == BroadcastLifecycle.ENDING

    Row(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Large 16:9 Live Preview Monitor
        LivePreviewMonitor(
            state = state,
            onSwitchCamera = onSwitchCamera,
            onToggleLandscape = onToggleLandscape,
            modifier = Modifier
                .weight(1.7f)
                .fillMaxHeight()
        )

        // Compact Pro Gaming Control Rail
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            NeonActionButton(
                text = if (isLive) stringResource(R.string.action_end_live) else stringResource(R.string.action_start_live),
                icon = if (isLive) Icons.Rounded.Stop else Icons.Rounded.FiberManualRecord,
                onClick = { if (isLive) onEndLive() else onStartLive() },
                isLiveState = isLive,
                isLoading = isBusy,
                tag = if (isLive) "end_live_button" else "start_live_button",
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TelemetryStatTile(
                    label = stringResource(R.string.label_viewers),
                    value = formatCompactCount(state.concurrentViewers),
                    accentColor = LiveRed,
                    icon = Icons.Rounded.PeopleAlt,
                    modifier = Modifier.weight(1f)
                )
                TelemetryStatTile(
                    label = stringResource(R.string.label_subscribers),
                    value = state.account?.let { formatCompactCount(it.subscriberCount) } ?: "—",
                    accentColor = NeonPurple,
                    icon = Icons.Rounded.Group,
                    modifier = Modifier.weight(1f)
                )
            }

            StudioCard(contentPadding = PaddingValues(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QuickToggleButton(
                        icon = if (state.streamConfig.micMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                        label = "MIC",
                        active = !state.streamConfig.micMuted,
                        activeColor = SignalExcellent,
                        contentDescription = stringResource(R.string.cd_toggle_mic),
                        testTag = "land_mic_toggle",
                        onClick = onToggleMic
                    )
                    QuickToggleButton(
                        icon = if (state.streamConfig.gameAudioMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                        label = "GAME",
                        active = !state.streamConfig.gameAudioMuted,
                        activeColor = CyberCyan,
                        contentDescription = stringResource(R.string.cd_toggle_game_audio),
                        testTag = "land_game_toggle",
                        onClick = onToggleGameAudio
                    )
                    QuickToggleButton(
                        icon = Icons.Rounded.Cast,
                        label = "SCRN",
                        active = state.telemetry.isCapturingScreen,
                        activeColor = NeonPurple,
                        contentDescription = stringResource(R.string.cd_toggle_screen_share),
                        testTag = "land_screen_toggle",
                        onClick = onToggleScreenCapture
                    )
                    QuickToggleButton(
                        icon = if (state.streamConfig.facecamEnabled) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                        label = "CAM",
                        active = state.streamConfig.facecamEnabled,
                        activeColor = NeonMagenta,
                        contentDescription = stringResource(R.string.cd_toggle_camera),
                        testTag = "land_cam_toggle",
                        onClick = onToggleFacecam
                    )
                }
            }

            StudioCard(contentPadding = PaddingValues(10.dp)) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${state.telemetry.encodedBitrateKbps} kbps • ${state.telemetry.currentFps} FPS",
                            style = MaterialTheme.typography.labelMedium,
                            color = CyberCyan
                        )
                        ConnectionQualityIndicator(quality = state.telemetry.connectionQuality)
                    }
                    AudioVuMeter(level = state.telemetry.micLevel, muted = state.streamConfig.micMuted)
                    AudioVuMeter(level = state.telemetry.gameAudioLevel, muted = state.streamConfig.gameAudioMuted)
                }
            }
        }
    }
}

@Composable
private fun LivePreviewMonitor(
    state: StudioUiState,
    onSwitchCamera: () -> Unit,
    onToggleLandscape: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = state.broadcastLifecycle == BroadcastLifecycle.LIVE
    val isCapturing = state.telemetry.isCapturingScreen
    val showFullCam = state.streamConfig.captureMode == CaptureSourceMode.CAMERA_ONLY &&
        state.streamConfig.facecamEnabled && state.hasCameraPermission
    val showPipCam = state.streamConfig.captureMode == CaptureSourceMode.SCREEN_AND_FACECAM &&
        state.streamConfig.facecamEnabled && state.hasCameraPermission

    NeonBorderFrame(
        modifier = modifier,
        isLive = isLive,
        active = isLive || isCapturing,
        cornerRadius = 18.dp,
        borderWidth = 2.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(ObsidianSurface)
        ) {
            if (showFullCam) {
                FacecamPreview(
                    useFrontCamera = state.streamConfig.useFrontCamera,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val previewPainter = if (LocalInspectionMode.current) {
                    painterResource(R.drawable.img_default_thumbnail)
                } else null
                AsyncImage(
                    model = state.streamConfig.thumbnailUri?.let(Uri::parse)
                        ?: R.drawable.img_default_thumbnail,
                    contentDescription = stringResource(R.string.cd_preview_monitor),
                    placeholder = previewPainter,
                    error = previewPainter,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                // Dark scrim when screen capture is active so status telemetry reads cleanly
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    VoidBlack.copy(alpha = 0.65f),
                                    Color.Transparent,
                                    VoidBlack.copy(alpha = 0.72f)
                                )
                            )
                        )
                )
            }

            // Top HUD Overlay
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    LiveStatusBadge(
                        label = when {
                            isLive -> "LIVE ${formatDuration(state.telemetry.elapsedSeconds)}"
                            state.broadcastLifecycle == BroadcastLifecycle.PREPARING -> "SYNCING"
                            isCapturing -> "CAPTURING"
                            else -> "STANDBY"
                        },
                        isLive = isLive,
                        isConnecting = state.broadcastLifecycle == BroadcastLifecycle.PREPARING
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = VoidBlack.copy(alpha = 0.72f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                    ) {
                        Text(
                            text = "${state.streamConfig.resolution.label}•${state.streamConfig.frameRate.fps}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = CyberCyan,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = VoidBlack.copy(alpha = 0.72f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder)
                ) {
                    ConnectionQualityIndicator(
                        quality = state.telemetry.connectionQuality,
                        showLabel = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                    )
                }
            }

            // Center Capture Status Indicator
            if (!showFullCam) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = if (isCapturing) "SCREEN CAPTURE ACTIVE" else "PREVIEW MONITOR",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = OxaniumFamily,
                            letterSpacing = 1.5.sp
                        ),
                        color = if (isCapturing) CyberCyan else TextPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.telemetry.statusMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            // PiP Front Camera Facecam Overlay
            if (showPipCam) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .width(92.dp)
                        .height(112.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(2.dp, CyberCyan, RoundedCornerShape(12.dp))
                        .background(ElevatedDeck)
                ) {
                    FacecamPreview(
                        useFrontCamera = state.streamConfig.useFrontCamera,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Bottom Right Camera Flip & Landscape Gaming Mode Controls (48dp touch targets)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (state.hasCameraPermission && state.streamConfig.facecamEnabled) {
                    IconButton(
                        onClick = onSwitchCamera,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(VoidBlack.copy(alpha = 0.65f))
                            .testTag("switch_camera_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Cameraswitch,
                            contentDescription = stringResource(R.string.cd_switch_camera),
                            tint = TextPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onToggleLandscape,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(VoidBlack.copy(alpha = 0.65f))
                        .testTag("monitor_landscape_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ScreenRotation,
                        contentDescription = stringResource(R.string.cd_toggle_landscape),
                        tint = CyberCyan,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

fun formatDuration(seconds: Long): String {
    val h = seconds / 3600
    val m = (seconds % 3600) / 60
    val s = seconds % 60
    return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    else String.format(Locale.US, "%02d:%02d", m, s)
}

fun formatCompactCount(value: Long): String = when {
    value >= 1_000_000 -> String.format(Locale.US, "%.1fM", value / 1_000_000.0)
    value >= 1_000 -> String.format(Locale.US, "%.1fK", value / 1_000.0)
    else -> value.toString()
}
