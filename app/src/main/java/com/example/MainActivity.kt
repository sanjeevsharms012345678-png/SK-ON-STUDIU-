package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ui.StudioViewModel
import com.example.ui.components.ConnectionQualityIndicator
import com.example.ui.components.StudioAtmosphereBackground
import com.example.ui.screens.BroadcastScreen
import com.example.ui.screens.LiveChatScreen
import com.example.ui.screens.MixerScreen
import com.example.ui.screens.SetupGuideSheet
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.StudioSplashScreen
import com.example.ui.theme.CardSlate
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.LiveRed
import com.example.ui.theme.NeonMagenta
import com.example.ui.theme.NeonPurple
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.OxaniumFamily
import com.example.ui.theme.SkLiveStudioTheme
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.VoidBlack

private enum class StudioTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    STUDIO(R.string.nav_studio, Icons.Rounded.LiveTv, Icons.Outlined.LiveTv, "nav_studio"),
    CHAT(R.string.nav_chat, Icons.Rounded.ChatBubble, Icons.Outlined.ChatBubbleOutline, "nav_chat"),
    MIXER(R.string.nav_mixer, Icons.Rounded.Tune, Icons.Outlined.Tune, "nav_mixer"),
    BROADCAST(R.string.nav_broadcast, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_broadcast")
}

class MainActivity : ComponentActivity() {

    private val viewModel: StudioViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)

        setContent {
            SkLiveStudioTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 400),
                    label = "splash_crossfade"
                ) { splashActive ->
                    if (splashActive) {
                        StudioSplashScreen(onFinished = { showSplash = false })
                    } else {
                        SkLiveStudioApp(
                            viewModel = viewModel,
                            onSetOrientationLandscape = { landscape ->
                                requestedOrientation = if (landscape) {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                                }
                            },
                            onLaunchIntent = { authIntent ->
                                runCatching { startActivity(authIntent) }
                            }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "com.aistudio.sklivestudio.vkmxrp" && uri.path == "/oauth2redirect") {
            viewModel.handleOAuthRedirect(uri)
        }
    }
}

@Composable
private fun SkLiveStudioApp(
    viewModel: StudioViewModel,
    onSetOrientationLandscape: (Boolean) -> Unit,
    onLaunchIntent: (Intent) -> Unit
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var pendingConnectOnCapture by remember { mutableStateOf(false) }

    val requiredPermissions = remember {
        buildList {
            add(Manifest.permission.CAMERA)
            add(Manifest.permission.RECORD_AUDIO)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
    }

    fun refreshPermissions() {
        val cam = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        val aud = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else true
        viewModel.updatePermissionStates(cam, aud, notif)
    }

    val permissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        refreshPermissions()
    }

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            viewModel.onScreenCapturePermissionGranted(
                resultCode = result.resultCode,
                data = result.data!!,
                connectToActiveBroadcast = pendingConnectOnCapture
            )
            pendingConnectOnCapture = false
        }
    }

    fun launchScreenCapture(connectLive: Boolean) {
        pendingConnectOnCapture = connectLive
        val pm = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        screenCaptureLauncher.launch(pm.createScreenCaptureIntent())
    }

    LaunchedEffect(Unit) {
        refreshPermissions()
    }

    LaunchedEffect(state.streamConfig.landscapeGamingMode) {
        onSetOrientationLandscape(state.streamConfig.landscapeGamingMode)
    }

    val tabs = StudioTab.entries
    val currentTab = tabs[selectedTabIndex]

    StudioAtmosphereBackground(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            topBar = {
                if (!isLandscape) {
                    StudioTopBar(
                        connectionQuality = state.telemetry.connectionQuality,
                        isAuthenticated = state.isAuthenticated,
                        onOpenSetup = { viewModel.setShowSetupGuide(true) }
                    )
                }
            },
            bottomBar = {
                if (!isLandscape) {
                    NavigationBar(
                        containerColor = ObsidianSurface.copy(alpha = 0.96f),
                        windowInsets = WindowInsets.navigationBars,
                        tonalElevation = 0.dp,
                        modifier = Modifier.border(
                            width = 0.5.dp,
                            color = GlassBorder,
                            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                        )
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = idx == selectedTabIndex
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTabIndex = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = OxaniumFamily,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = CyberCyan,
                                    selectedTextColor = CyberCyan,
                                    indicatorColor = NeonPurple.copy(alpha = 0.25f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .let { if (isLandscape) it.statusBarsPadding().windowInsetsPadding(WindowInsets.navigationBars) else it }
            ) {
                if (isLandscape) {
                    NavigationRail(
                        containerColor = ObsidianSurface.copy(alpha = 0.95f),
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(Modifier.height(6.dp))
                        tabs.forEachIndexed { idx, tab ->
                            val selected = idx == selectedTabIndex
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTabIndex = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = CyberCyan,
                                    selectedTextColor = CyberCyan,
                                    indicatorColor = NeonPurple.copy(alpha = 0.25f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("rail_${tab.testTag}")
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Dismissible Status / Error Banner
                    AnimatedVisibility(visible = state.errorMessage != null || state.bannerMessage != null) {
                        val isError = state.errorMessage != null
                        val message = state.errorMessage ?: state.bannerMessage.orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isError) LiveRed.copy(alpha = 0.18f)
                                    else CyberCyan.copy(alpha = 0.14f)
                                )
                                .border(
                                    1.dp,
                                    if (isError) LiveRed.copy(alpha = 0.6f) else CyberCyan.copy(alpha = 0.5f),
                                    RoundedCornerShape(12.dp)
                                )
                                .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = message,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { viewModel.dismissBanner() },
                                modifier = Modifier.testTag("dismiss_banner_button")
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Dismiss",
                                    tint = TextPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    when (currentTab) {
                        StudioTab.STUDIO -> StudioScreen(
                            state = state,
                            isLandscape = isLandscape,
                            onStartLive = {
                                if (!state.hasAudioPermission) {
                                    permissionsLauncher.launch(requiredPermissions)
                                }
                                viewModel.startLiveStream(
                                    onRequestScreenCaptureIfNeeded = {
                                        launchScreenCapture(connectLive = true)
                                    }
                                )
                            },
                            onEndLive = { viewModel.endLiveStream() },
                            onToggleScreenCapture = {
                                if (state.telemetry.isCapturingScreen) {
                                    viewModel.stopScreenCapture()
                                } else {
                                    if (!state.hasAudioPermission) {
                                        permissionsLauncher.launch(requiredPermissions)
                                    }
                                    launchScreenCapture(connectLive = state.activeBroadcast != null)
                                }
                            },
                            onToggleMic = { viewModel.toggleMicMute() },
                            onToggleGameAudio = { viewModel.toggleGameAudioMute() },
                            onToggleFacecam = {
                                if (!state.hasCameraPermission) {
                                    permissionsLauncher.launch(requiredPermissions)
                                } else {
                                    viewModel.toggleFacecam()
                                }
                            },
                            onSwitchCamera = { viewModel.toggleFrontCamera() },
                            onToggleLandscape = {
                                viewModel.setLandscapeGamingMode(!state.streamConfig.landscapeGamingMode)
                            },
                            onOpenBroadcastTab = { selectedTabIndex = StudioTab.BROADCAST.ordinal }
                        )

                        StudioTab.CHAT -> LiveChatScreen(
                            state = state,
                            onSendMessage = { viewModel.sendChatMessage(it) }
                        )

                        StudioTab.MIXER -> MixerScreen(
                            state = state,
                            onMicMuteToggle = { viewModel.toggleMicMute() },
                            onMicGainChange = { viewModel.updateMicGain(it) },
                            onGameMuteToggle = { viewModel.toggleGameAudioMute() },
                            onGameGainChange = { viewModel.updateGameAudioGain(it) },
                            onNoiseSuppressionToggle = { viewModel.toggleNoiseSuppression() },
                            onSelectResolution = { viewModel.updateResolution(it) },
                            onSelectFrameRate = { viewModel.updateFrameRate(it) },
                            onSelectCaptureMode = { viewModel.updateCaptureMode(it) }
                        )

                        StudioTab.BROADCAST -> BroadcastScreen(
                            state = state,
                            onConnectYouTube = { viewModel.startYouTubeSignIn(onLaunchIntent) },
                            onDisconnectYouTube = { viewModel.disconnectYouTube() },
                            onRefreshChannel = { viewModel.refreshChannelStats() },
                            onTitleChange = { viewModel.updateTitle(it) },
                            onDescriptionChange = { viewModel.updateDescription(it) },
                            onPrivacyChange = { viewModel.updatePrivacy(it) },
                            onToggleLowLatency = { viewModel.toggleLowLatency() },
                            onThumbnailPicked = { viewModel.setThumbnailUri(it) },
                            onOpenSetupGuide = { viewModel.setShowSetupGuide(true) }
                        )
                    }
                }
            }
        }

        if (state.showSetupGuide) {
            SetupGuideSheet(
                isOAuthConfigured = state.isOAuthClientConfigured,
                hasCameraPermission = state.hasCameraPermission,
                hasAudioPermission = state.hasAudioPermission,
                hasNotificationPermission = state.hasNotificationPermission,
                onRequestPermissions = { permissionsLauncher.launch(requiredPermissions) },
                onDismiss = { viewModel.setShowSetupGuide(false) }
            )
        }
    }
}

@Composable
private fun StudioTopBar(
    connectionQuality: com.example.model.ConnectionQuality,
    isAuthenticated: Boolean,
    onOpenSetup: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                        Brush.linearGradient(listOf(NeonPurple, NeonMagenta, CyberCyan))
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "SK",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = OxaniumFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    ),
                    color = VoidBlack
                )
            }
            Column {
                Text(
                    text = "SK LIVE STUDIO",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = OxaniumFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1
                )
                Text(
                    text = if (isAuthenticated) "YOUTUBE CONNECTED" else "PRO STREAM DECK",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 9.sp
                    ),
                    color = if (isAuthenticated) CyberCyan else TextSecondary,
                    maxLines = 1
                )
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = CardSlate.copy(alpha = 0.85f),
                border = androidx.compose.foundation.BorderStroke(1.dp, GlassBorder),
                modifier = Modifier.clickable(onClick = onOpenSetup)
            ) {
                ConnectionQualityIndicator(
                    quality = connectionQuality,
                    showLabel = true,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
            IconButton(
                onClick = onOpenSetup,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(CardSlate.copy(alpha = 0.7f))
                    .testTag("top_setup_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.HelpOutline,
                    contentDescription = stringResource(R.string.cd_open_setup),
                    tint = CyberCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
