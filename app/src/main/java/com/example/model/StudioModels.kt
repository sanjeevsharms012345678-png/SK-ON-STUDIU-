package com.example.model

enum class StreamResolution(
    val label: String,
    val width: Int,
    val height: Int,
    val videoBitrateKbps: Int,
    val ytResolutionKey: String
) {
    P480("480p", 854, 480, 1_800, "480p"),
    P720("720p", 1280, 720, 4_000, "720p"),
    P1080("1080p", 1920, 1080, 6_500, "1080p")
}

enum class FrameRateOption(val fps: Int, val label: String, val ytFrameRateKey: String) {
    FPS_30(30, "30 FPS", "30fps"),
    FPS_60(60, "60 FPS", "60fps")
}

enum class StreamPrivacy(val apiValue: String, val label: String) {
    PUBLIC("public", "Public"),
    UNLISTED("unlisted", "Unlisted"),
    PRIVATE("private", "Private")
}

enum class CaptureSourceMode(val label: String, val shortLabel: String) {
    SCREEN_AND_FACECAM("Screen + Facecam", "GAME+CAM"),
    SCREEN_ONLY("Screen Share Only", "SCREEN"),
    CAMERA_ONLY("Front Camera Only", "CAM")
}

enum class BroadcastLifecycle {
    IDLE,
    PREPARING,
    TESTING,
    LIVE,
    ENDING,
    ERROR
}

enum class ConnectionQuality(val label: String) {
    EXCELLENT("EXCELLENT"),
    GOOD("GOOD"),
    FAIR("FAIR"),
    POOR("POOR"),
    OFFLINE("OFFLINE")
}

data class YouTubeAccount(
    val channelId: String,
    val channelTitle: String,
    val handle: String,
    val avatarUrl: String?,
    val subscriberCount: Long,
    val hiddenSubscriberCount: Boolean,
    val viewCount: Long,
    val videoCount: Long
)

data class LiveBroadcastInfo(
    val broadcastId: String,
    val streamId: String?,
    val liveChatId: String?,
    val title: String,
    val description: String,
    val privacyStatus: String,
    val lifeCycleStatus: String,
    val ingestionAddress: String?,
    val streamKey: String?,
    val watchUrl: String
)

data class LiveChatEntry(
    val id: String,
    val authorName: String,
    val authorPhotoUrl: String?,
    val message: String,
    val publishedAt: String,
    val isChatOwner: Boolean = false,
    val isChatModerator: Boolean = false,
    val isChatSponsor: Boolean = false,
    val isSuperChat: Boolean = false,
    val superChatAmount: String? = null
)

data class StreamTelemetry(
    val isCapturingScreen: Boolean = false,
    val isRtmpConnected: Boolean = false,
    val encodedBitrateKbps: Int = 0,
    val currentFps: Int = 0,
    val droppedFrames: Int = 0,
    val elapsedSeconds: Long = 0L,
    val micLevel: Float = 0f,
    val gameAudioLevel: Float = 0f,
    val connectionQuality: ConnectionQuality = ConnectionQuality.OFFLINE,
    val statusMessage: String = "Standby",
    val isInternalAudioSupported: Boolean = true,
    val lastError: String? = null
)

data class StreamConfig(
    val title: String = "SK LIVE GAMING • Ranked Push!",
    val description: String = "Live gaming stream powered by SK LIVE STUDIO. Drop a like and join the chat!",
    val privacy: StreamPrivacy = StreamPrivacy.PUBLIC,
    val resolution: StreamResolution = StreamResolution.P720,
    val frameRate: FrameRateOption = FrameRateOption.FPS_30,
    val captureMode: CaptureSourceMode = CaptureSourceMode.SCREEN_AND_FACECAM,
    val lowLatencyEnabled: Boolean = true,
    val micMuted: Boolean = false,
    val micGain: Float = 1.0f,
    val gameAudioMuted: Boolean = false,
    val gameAudioGain: Float = 0.85f,
    val noiseSuppressionEnabled: Boolean = true,
    val useFrontCamera: Boolean = true,
    val facecamEnabled: Boolean = true,
    val thumbnailUri: String? = null,
    val landscapeGamingMode: Boolean = false
)

data class StudioUiState(
    val account: YouTubeAccount? = null,
    val isAuthenticated: Boolean = false,
    val isAuthLoading: Boolean = false,
    val isOAuthClientConfigured: Boolean = false,
    val activeBroadcast: LiveBroadcastInfo? = null,
    val broadcastLifecycle: BroadcastLifecycle = BroadcastLifecycle.IDLE,
    val concurrentViewers: Long = 0L,
    val likeCount: Long = 0L,
    val chatMessages: List<LiveChatEntry> = emptyList(),
    val isSendingChat: Boolean = false,
    val streamConfig: StreamConfig = StreamConfig(),
    val telemetry: StreamTelemetry = StreamTelemetry(),
    val isUploadingThumbnail: Boolean = false,
    val thumbnailUploaded: Boolean = false,
    val hasCameraPermission: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val bannerMessage: String? = null,
    val errorMessage: String? = null,
    val showSetupGuide: Boolean = false
)
