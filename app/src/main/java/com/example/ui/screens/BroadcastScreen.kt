package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.StreamPrivacy
import com.example.model.StudioUiState
import com.example.ui.components.NeonActionButton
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
import com.example.ui.theme.SignalExcellent
import com.example.ui.theme.SignalFair
import com.example.ui.theme.TextMuted
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@Composable
fun BroadcastScreen(
    state: StudioUiState,
    onConnectYouTube: () -> Unit,
    onDisconnectYouTube: () -> Unit,
    onRefreshChannel: () -> Unit,
    onTitleChange: (String) -> Unit,
    onDescriptionChange: (String) -> Unit,
    onPrivacyChange: (StreamPrivacy) -> Unit,
    onToggleLowLatency: () -> Unit,
    onThumbnailPicked: (Uri?) -> Unit,
    onOpenSetupGuide: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showStreamKey by remember { mutableStateOf(false) }

    // Zero-permission Android Photo Picker for custom live stream thumbnails
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onThumbnailPicked(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Google & YouTube Account Hero Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .border(
                    1.dp,
                    if (state.isAuthenticated) SignalExcellent.copy(alpha = 0.45f) else NeonPurple.copy(alpha = 0.5f),
                    RoundedCornerShape(18.dp)
                )
        ) {
            val bannerPainter = if (LocalInspectionMode.current) {
                painterResource(R.drawable.img_studio_banner)
            } else null
            AsyncImage(
                model = R.drawable.img_studio_banner,
                contentDescription = null,
                placeholder = bannerPainter,
                error = bannerPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.matchParentSize()
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                VoidBlack.copy(alpha = 0.58f),
                                VoidBlack.copy(alpha = 0.88f)
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.isAuthenticated && state.account != null) {
                    val acct = state.account
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val avatarPainter = if (LocalInspectionMode.current) {
                            painterResource(R.drawable.img_streamer_avatar)
                        } else null
                        AsyncImage(
                            model = acct.avatarUrl ?: R.drawable.img_streamer_avatar,
                            contentDescription = stringResource(R.string.cd_channel_avatar),
                            placeholder = avatarPainter,
                            error = avatarPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .border(2.dp, CyberCyan, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = acct.channelTitle,
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${acct.handle} • ${formatCompactCount(acct.subscriberCount)} subscribers",
                                style = MaterialTheme.typography.bodySmall,
                                color = CyberCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(
                            onClick = onRefreshChannel,
                            modifier = Modifier.testTag("refresh_channel_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = TextPrimary)
                        }
                        IconButton(
                            onClick = onDisconnectYouTube,
                            modifier = Modifier.testTag("disconnect_youtube_button")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.action_disconnect),
                                tint = LiveRed
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val avatarPainter = if (LocalInspectionMode.current) {
                            painterResource(R.drawable.img_streamer_avatar)
                        } else null
                        AsyncImage(
                            model = R.drawable.img_streamer_avatar,
                            contentDescription = null,
                            placeholder = avatarPainter,
                            error = avatarPainter,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(50.dp)
                                .clip(CircleShape)
                                .border(1.5.dp, NeonPurple, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "YouTube Live Account",
                                style = MaterialTheme.typography.titleLarge,
                                color = TextPrimary
                            )
                            Text(
                                text = if (state.isOAuthClientConfigured) {
                                    "Sign in with OAuth 2.0 PKCE to broadcast live"
                                } else {
                                    "Configure OAuth Client ID in Setup Guide to sign in"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (state.isOAuthClientConfigured) TextSecondary else SignalFair
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NeonActionButton(
                            text = stringResource(R.string.action_connect_youtube),
                            icon = Icons.Rounded.AccountCircle,
                            onClick = onConnectYouTube,
                            isLoading = state.isAuthLoading,
                            tag = "connect_youtube_button",
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = onOpenSetupGuide,
                            shape = RoundedCornerShape(14.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .height(52.dp)
                                .testTag("open_setup_button")
                        ) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = stringResource(R.string.cd_open_setup),
                                tint = CyberCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("SETUP", color = CyberCyan, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // Custom Stream Title, Description & Thumbnail
        SectionHeader(
            title = "Broadcast Details",
            subtitle = "Synced to YouTube Live API when going live",
            accentColor = NeonPurple
        )

        OutlinedTextField(
            value = state.streamConfig.title,
            onValueChange = onTitleChange,
            label = { Text(stringResource(R.string.label_stream_title)) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stream_title_input")
        )

        OutlinedTextField(
            value = state.streamConfig.description,
            onValueChange = onDescriptionChange,
            label = { Text(stringResource(R.string.label_stream_description)) },
            minLines = 3,
            maxLines = 5,
            shape = RoundedCornerShape(14.dp),
            colors = fieldColors(),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("stream_description_input")
        )

        // Custom Thumbnail Picker
        StudioCard(contentPadding = PaddingValues(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Custom Thumbnail (16:9)",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                    if (state.isUploadingThumbnail) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = CyberCyan,
                            strokeWidth = 2.dp
                        )
                    } else if (state.thumbnailUploaded) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SignalExcellent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Synced", style = MaterialTheme.typography.labelSmall, color = SignalExcellent)
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                        .clickable {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        }
                        .testTag("pick_thumbnail_button")
                ) {
                    val thumbPainter = if (LocalInspectionMode.current) {
                        painterResource(R.drawable.img_default_thumbnail)
                    } else null
                    AsyncImage(
                        model = state.streamConfig.thumbnailUri?.let(Uri::parse)
                            ?: R.drawable.img_default_thumbnail,
                        contentDescription = stringResource(R.string.cd_stream_thumbnail),
                        placeholder = thumbPainter,
                        error = thumbPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = VoidBlack.copy(alpha = 0.76f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, CyberCyan.copy(alpha = 0.6f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Rounded.AddPhotoAlternate,
                                contentDescription = null,
                                tint = CyberCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = stringResource(R.string.action_pick_thumbnail),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = CyberCyan
                            )
                        }
                    }
                }
            }
        }

        // Privacy Selector
        Text(
            text = stringResource(R.string.label_privacy).uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StreamPrivacy.entries.forEach { privacy ->
                val selected = state.streamConfig.privacy == privacy
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (selected) NeonPurple.copy(alpha = 0.22f) else ElevatedDeck,
                    border = androidx.compose.foundation.BorderStroke(
                        if (selected) 1.5.dp else 1.dp,
                        if (selected) NeonPurple else GlassBorder
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clickable { onPrivacyChange(privacy) }
                        .testTag("privacy_${privacy.apiValue}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = privacy.label,
                            style = MaterialTheme.typography.labelLarge.copy(fontSize = 12.sp),
                            color = if (selected) TextPrimary else TextSecondary
                        )
                    }
                }
            }
        }

        // Ultra-Low Latency Toggle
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
                    Icon(Icons.Rounded.Speed, contentDescription = null, tint = NeonMagenta)
                    Column {
                        Text("Ultra-Low Latency", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        Text("Faster live chat interaction for gaming", style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                    }
                }
                Switch(
                    checked = state.streamConfig.lowLatencyEnabled,
                    onCheckedChange = { onToggleLowLatency() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = VoidBlack,
                        checkedTrackColor = NeonMagenta
                    ),
                    modifier = Modifier.testTag("low_latency_switch")
                )
            }
        }

        // Active RTMP Ingest Telemetry Card (when a broadcast is created)
        state.activeBroadcast?.let { broadcast ->
            StudioCard(borderColor = CyberCyan.copy(alpha = 0.5f)) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = CyberCyan, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("YouTube RTMP Ingest", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                        }
                        IconButton(onClick = { showStreamKey = !showStreamKey }) {
                            Icon(
                                if (showStreamKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Toggle stream key",
                                tint = CyberCyan
                            )
                        }
                    }
                    Text(
                        text = "URL: ${broadcast.ingestionAddress ?: "Pending"}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = TextSecondary,
                        maxLines = 2
                    )
                    Text(
                        text = "Key: ${
                            if (showStreamKey) broadcast.streamKey ?: "Pending"
                            else "••••-••••-••••-••••"
                        }",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFamily),
                        color = CyberCyan
                    )
                    Text(
                        text = "Watch: ${broadcast.watchUrl}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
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
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = NeonPurple,
    unfocusedBorderColor = GlassBorder,
    focusedContainerColor = CardSlate,
    unfocusedContainerColor = ElevatedDeck,
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedLabelColor = CyberCyan,
    unfocusedLabelColor = TextSecondary,
    cursorColor = CyberCyan
)
