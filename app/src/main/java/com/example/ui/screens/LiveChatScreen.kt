package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PeopleAlt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.model.BroadcastLifecycle
import com.example.model.LiveChatEntry
import com.example.model.StudioUiState
import com.example.ui.components.LiveStatusBadge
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
fun LiveChatScreen(
    state: StudioUiState,
    onSendMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var draftMessage by remember { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isLive = state.broadcastLifecycle == BroadcastLifecycle.LIVE

    LaunchedEffect(state.chatMessages.size) {
        if (state.chatMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.chatMessages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header strip with live chat status + counters
        StudioCard(contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                LiveStatusBadge(
                    label = if (isLive) "CHAT LIVE" else "CHAT IDLE",
                    isLive = isLive
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.PeopleAlt,
                            contentDescription = null,
                            tint = LiveRed,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = formatCompactCount(state.concurrentViewers),
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Group,
                            contentDescription = null,
                            tint = NeonPurple,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = state.account?.let { formatCompactCount(it.subscriberCount) } ?: "—",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        // Chat Message Feed
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(ElevatedDeck.copy(alpha = 0.7f))
                .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
        ) {
            if (state.chatMessages.isEmpty()) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(NeonPurple.copy(alpha = 0.14f))
                            .border(1.dp, NeonPurple.copy(alpha = 0.4f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubbleOutline,
                            contentDescription = null,
                            tint = NeonPurple,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = if (isLive) "Waiting for viewer messages..." else "Live Chat Ready",
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = if (state.isAuthenticated) {
                            "Messages from your YouTube Live broadcast stream in real time once you go live."
                        } else {
                            "Connect your YouTube account in Broadcast to receive live viewer comments and reply as host."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.chatMessages, key = { it.id }) { entry ->
                        ChatMessageRow(entry = entry)
                    }
                }
            }
        }

        // Composer Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = draftMessage,
                onValueChange = { draftMessage = it.take(200) },
                placeholder = {
                    Text(
                        text = if (state.activeBroadcast?.liveChatId != null) {
                            "Reply to live chat..."
                        } else {
                            "Go live to enable host chat"
                        },
                        color = TextMuted
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CyberCyan,
                    unfocusedBorderColor = GlassBorder,
                    focusedContainerColor = CardSlate,
                    unfocusedContainerColor = ElevatedDeck,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary,
                    cursorColor = CyberCyan
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_message_input")
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (draftMessage.isNotBlank() && state.activeBroadcast?.liveChatId != null) {
                    NeonPurple
                } else CardSlate,
                modifier = Modifier.size(52.dp)
            ) {
                IconButton(
                    onClick = {
                        if (draftMessage.isNotBlank()) {
                            onSendMessage(draftMessage)
                            draftMessage = ""
                        }
                    },
                    enabled = draftMessage.isNotBlank() && !state.isSendingChat && state.activeBroadcast?.liveChatId != null,
                    modifier = Modifier.testTag("send_chat_button")
                ) {
                    if (state.isSendingChat) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = TextPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = stringResource(R.string.cd_send_message),
                            tint = if (draftMessage.isNotBlank() && state.activeBroadcast?.liveChatId != null) {
                                VoidBlack
                            } else TextMuted
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageRow(entry: LiveChatEntry) {
    val accent = when {
        entry.isSuperChat -> SignalFair
        entry.isChatOwner -> NeonMagenta
        entry.isChatModerator -> CyberCyan
        entry.isChatSponsor -> SignalExcellent
        else -> GlassBorder
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (entry.isSuperChat) SignalFair.copy(alpha = 0.14f)
                else CardSlate.copy(alpha = 0.8f)
            )
            .border(
                width = if (entry.isSuperChat || entry.isChatOwner) 1.dp else 0.5.dp,
                color = accent.copy(alpha = if (entry.isSuperChat) 0.7f else 0.45f),
                shape = RoundedCornerShape(12.dp)
            )
            .padding(horizontal = 10.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.Top
    ) {
        val previewPainter = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_streamer_avatar)
        } else null
        AsyncImage(
            model = entry.authorPhotoUrl ?: R.drawable.img_streamer_avatar,
            contentDescription = null,
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(30.dp)
                .clip(CircleShape)
                .border(1.dp, accent, CircleShape)
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = entry.authorName,
                    style = MaterialTheme.typography.titleSmall.copy(fontSize = 12.sp),
                    color = when {
                        entry.isChatOwner -> NeonMagenta
                        entry.isChatModerator -> CyberCyan
                        entry.isChatSponsor -> SignalExcellent
                        else -> NeonPurple
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.isChatOwner) {
                    BadgeChip(label = "HOST", color = NeonMagenta)
                } else if (entry.isChatModerator) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = CyberCyan,
                        modifier = Modifier.size(13.dp)
                    )
                } else if (entry.isChatSponsor) {
                    Icon(
                        Icons.Rounded.Star,
                        contentDescription = null,
                        tint = SignalExcellent,
                        modifier = Modifier.size(13.dp)
                    )
                }
                entry.superChatAmount?.let { amount ->
                    BadgeChip(label = amount, color = SignalFair)
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodyMedium,
                color = TextPrimary
            )
        }
    }
}

@Composable
private fun BadgeChip(label: String, color: Color) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = JetBrainsMonoFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp
        ),
        color = VoidBlack,
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color)
            .padding(horizontal = 5.dp, vertical = 1.dp)
    )
}
