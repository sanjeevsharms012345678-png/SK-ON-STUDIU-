package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.YouTubeLiveRepository
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.ElevatedDeck
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SignalExcellent
import com.example.ui.theme.SignalFair
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupGuideSheet(
    isOAuthConfigured: Boolean,
    hasCameraPermission: Boolean,
    hasAudioPermission: Boolean,
    hasNotificationPermission: Boolean,
    onRequestPermissions: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface,
        contentColor = TextPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "SK LIVE STUDIO SETUP GUIDE",
                style = MaterialTheme.typography.titleLarge,
                color = CyberCyan
            )
            Text(
                text = "Complete these steps to connect your real YouTube channel and enable live broadcasting.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            StatusRow(
                label = "YouTube OAuth Client ID",
                ok = isOAuthConfigured,
                detail = if (isOAuthConfigured) "Configured via BuildConfig" else "Missing YOUTUBE_OAUTH_CLIENT_ID"
            )
            StatusRow(
                label = "Camera Permission",
                ok = hasCameraPermission,
                detail = if (hasCameraPermission) "Granted for facecam" else "Required for front camera PiP"
            )
            StatusRow(
                label = "Microphone Permission",
                ok = hasAudioPermission,
                detail = if (hasAudioPermission) "Granted for voice & game mix" else "Required for audio capture"
            )
            StatusRow(
                label = "Notification Permission",
                ok = hasNotificationPermission,
                detail = if (hasNotificationPermission) "Granted for live status" else "Required on Android 13+"
            )

            if (!hasCameraPermission || !hasAudioPermission || !hasNotificationPermission) {
                Button(
                    onClick = onRequestPermissions,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonPurple),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(48.dp)
                ) {
                    Icon(Icons.Rounded.Security, contentDescription = null, tint = VoidBlack)
                    Spacer(Modifier.width(8.dp))
                    Text("Grant Runtime Permissions", color = VoidBlack, style = MaterialTheme.typography.labelLarge)
                }
            }

            SetupStepCard(
                step = "1",
                title = "Enable YouTube Data API v3",
                body = "Open Google Cloud Console, select or create a project, navigate to APIs & Services → Library, and enable 'YouTube Data API v3'."
            )
            SetupStepCard(
                step = "2",
                title = "Create OAuth 2.0 Client ID (PKCE)",
                body = "Under APIs & Services → Credentials, create an OAuth Client ID with package name:\ncom.aistudio.sklivestudio.vkmxrp\nAdd your debug/release SHA-1 fingerprint and configure the OAuth consent screen with scopes youtube and youtube.force-ssl."
            )
            SetupStepCard(
                step = "3",
                title = "Redirect URI & Secrets Panel",
                body = "Redirect URI used automatically:\n${YouTubeLiveRepository.REDIRECT_URI}\nAdd YOUTUBE_OAUTH_CLIENT_ID in the AI Studio Secrets panel (never hardcode keys in source code)."
            )
            SetupStepCard(
                step = "4",
                title = "Enable Live Streaming on YouTube",
                body = "Sign in to YouTube Studio on desktop, click Create → Go Live, and verify your channel. First-time activation takes up to 24 hours."
            )

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StatusRow(label: String, ok: Boolean, detail: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ElevatedDeck)
            .border(1.dp, if (ok) SignalExcellent.copy(alpha = 0.4f) else SignalFair.copy(alpha = 0.4f), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
            contentDescription = null,
            tint = if (ok) SignalExcellent else SignalFair,
            modifier = Modifier.size(20.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.titleMedium.copy(fontSize = 14.sp), color = TextPrimary)
            Text(detail, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
    }
}

@Composable
private fun SetupStepCard(step: String, title: String, body: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(CardSlate)
            .border(1.dp, GlassBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "STEP $step • $title",
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = JetBrainsMonoFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            ),
            color = NeonPurple
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}
