package com.example.ui

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.SecureStudioStore
import com.example.data.YouTubeLiveRepository
import com.example.model.BroadcastLifecycle
import com.example.model.CaptureSourceMode
import com.example.model.FrameRateOption
import com.example.model.LiveChatEntry
import com.example.model.StreamConfig
import com.example.model.StreamPrivacy
import com.example.model.StreamResolution
import com.example.model.StudioUiState
import com.example.streaming.StreamingForegroundService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val store = SecureStudioStore(application.applicationContext)
    val repository = YouTubeLiveRepository(application.applicationContext, store)

    private val _uiState = MutableStateFlow(
        StudioUiState(isOAuthClientConfigured = repository.isOAuthConfigured())
    )
    val uiState: StateFlow<StudioUiState> = _uiState.asStateFlow()

    private var statsPollingJob: Job? = null
    private var chatPollingJob: Job? = null
    private var chatNextPageToken: String? = null
    private var pendingCaptureResultCode: Int? = null
    private var pendingCaptureResultData: Intent? = null

    init {
        viewModelScope.launch {
            val savedConfig = store.streamConfigFlow.first()
            _uiState.update { it.copy(streamConfig = savedConfig) }
            syncServiceAudioMix(savedConfig)
        }
        viewModelScope.launch {
            StreamingForegroundService.telemetry.collect { telemetry ->
                _uiState.update { it.copy(telemetry = telemetry) }
            }
        }
        viewModelScope.launch {
            restoreYouTubeSession()
        }
    }

    private suspend fun restoreYouTubeSession() {
        _uiState.update { it.copy(isAuthLoading = true) }
        repository.restoreSession()
            .onSuccess { account ->
                _uiState.update {
                    it.copy(
                        account = account,
                        isAuthenticated = account != null,
                        isAuthLoading = false
                    )
                }
            }
            .onFailure {
                _uiState.update { it.copy(isAuthLoading = false) }
            }
    }

    fun updatePermissionStates(camera: Boolean, audio: Boolean, notifications: Boolean) {
        _uiState.update {
            it.copy(
                hasCameraPermission = camera,
                hasAudioPermission = audio,
                hasNotificationPermission = notifications
            )
        }
    }

    fun startYouTubeSignIn(onLaunchIntent: (Intent) -> Unit) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, errorMessage = null) }
            repository.buildOAuthLoginIntent()
                .onSuccess { intent ->
                    _uiState.update { it.copy(isAuthLoading = false) }
                    onLaunchIntent(intent)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            errorMessage = err.message ?: "Unable to start Google Sign-In.",
                            showSetupGuide = !repository.isOAuthConfigured()
                        )
                    }
                }
        }
    }

    fun handleOAuthRedirect(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isAuthLoading = true, errorMessage = null) }
            repository.handleOAuthRedirect(uri)
                .onSuccess { account ->
                    _uiState.update {
                        it.copy(
                            account = account,
                            isAuthenticated = true,
                            isAuthLoading = false,
                            bannerMessage = "Connected to ${account.channelTitle}"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isAuthLoading = false,
                            errorMessage = err.message ?: "YouTube OAuth sign-in failed."
                        )
                    }
                }
        }
    }

    fun refreshChannelStats() {
        if (!_uiState.value.isAuthenticated) return
        viewModelScope.launch {
            repository.fetchMyChannel()
                .onSuccess { account ->
                    _uiState.update { it.copy(account = account) }
                }
                .onFailure { err ->
                    _uiState.update { it.copy(errorMessage = err.message) }
                }
        }
    }

    fun disconnectYouTube() {
        viewModelScope.launch {
            stopPolling()
            repository.signOut()
            _uiState.update {
                it.copy(
                    account = null,
                    isAuthenticated = false,
                    activeBroadcast = null,
                    broadcastLifecycle = BroadcastLifecycle.IDLE,
                    chatMessages = emptyList(),
                    concurrentViewers = 0L,
                    likeCount = 0L,
                    bannerMessage = "Disconnected from YouTube"
                )
            }
        }
    }

    // ---------- Stream Config Updates ----------

    fun updateTitle(title: String) = updateConfig { it.copy(title = title.take(100)) }
    fun updateDescription(desc: String) = updateConfig { it.copy(description = desc.take(5000)) }
    fun updatePrivacy(privacy: StreamPrivacy) = updateConfig { it.copy(privacy = privacy) }
    fun updateResolution(resolution: StreamResolution) = updateConfig { it.copy(resolution = resolution) }
    fun updateFrameRate(fps: FrameRateOption) = updateConfig { it.copy(frameRate = fps) }
    fun updateCaptureMode(mode: CaptureSourceMode) = updateConfig {
        it.copy(
            captureMode = mode,
            facecamEnabled = mode != CaptureSourceMode.SCREEN_ONLY
        )
    }
    fun toggleLowLatency() = updateConfig { it.copy(lowLatencyEnabled = !it.lowLatencyEnabled) }
    fun toggleMicMute() = updateConfig { it.copy(micMuted = !it.micMuted) }
    fun updateMicGain(gain: Float) = updateConfig { it.copy(micGain = gain) }
    fun toggleGameAudioMute() = updateConfig { it.copy(gameAudioMuted = !it.gameAudioMuted) }
    fun updateGameAudioGain(gain: Float) = updateConfig { it.copy(gameAudioGain = gain) }
    fun toggleNoiseSuppression() = updateConfig { it.copy(noiseSuppressionEnabled = !it.noiseSuppressionEnabled) }
    fun toggleFrontCamera() = updateConfig { it.copy(useFrontCamera = !it.useFrontCamera) }
    fun toggleFacecam() = updateConfig { it.copy(facecamEnabled = !it.facecamEnabled) }
    fun setLandscapeGamingMode(enabled: Boolean) = updateConfig { it.copy(landscapeGamingMode = enabled) }
    fun setShowSetupGuide(show: Boolean) = _uiState.update { it.copy(showSetupGuide = show) }
    fun dismissBanner() = _uiState.update { it.copy(bannerMessage = null, errorMessage = null) }

    fun setThumbnailUri(uri: Uri?) {
        _uiState.update {
            it.copy(
                streamConfig = it.streamConfig.copy(thumbnailUri = uri?.toString()),
                thumbnailUploaded = false
            )
        }
        val broadcastId = _uiState.value.activeBroadcast?.broadcastId
        if (uri != null && broadcastId != null && _uiState.value.isAuthenticated) {
            uploadThumbnailToBroadcast(broadcastId, uri)
        }
    }

    private fun updateConfig(transform: (StreamConfig) -> StreamConfig) {
        val next = transform(_uiState.value.streamConfig)
        _uiState.update { it.copy(streamConfig = next) }
        syncServiceAudioMix(next)
        viewModelScope.launch { store.saveStreamConfig(next) }
    }

    private fun syncServiceAudioMix(config: StreamConfig) {
        StreamingForegroundService.updateAudioMix(
            micMuted = config.micMuted,
            micGain = config.micGain,
            gameMuted = config.gameAudioMuted,
            gameGain = config.gameAudioGain,
            noiseSuppression = config.noiseSuppressionEnabled
        )
    }

    // ---------- Screen Capture (MediaProjection) ----------

    fun onScreenCapturePermissionGranted(resultCode: Int, data: Intent, connectToActiveBroadcast: Boolean) {
        pendingCaptureResultCode = resultCode
        pendingCaptureResultData = data
        val cfg = _uiState.value.streamConfig
        val broadcast = if (connectToActiveBroadcast) _uiState.value.activeBroadcast else null

        val serviceIntent = Intent(getApplication(), StreamingForegroundService::class.java).apply {
            action = StreamingForegroundService.ACTION_START_CAPTURE
            putExtra(StreamingForegroundService.EXTRA_RESULT_CODE, resultCode)
            putExtra(StreamingForegroundService.EXTRA_RESULT_DATA, data)
            putExtra(StreamingForegroundService.EXTRA_WIDTH, cfg.resolution.width)
            putExtra(StreamingForegroundService.EXTRA_HEIGHT, cfg.resolution.height)
            putExtra(StreamingForegroundService.EXTRA_FPS, cfg.frameRate.fps)
            putExtra(StreamingForegroundService.EXTRA_BITRATE_KBPS, cfg.resolution.videoBitrateKbps)
            if (broadcast?.ingestionAddress != null && broadcast.streamKey != null) {
                putExtra(StreamingForegroundService.EXTRA_RTMP_URL, broadcast.ingestionAddress)
                putExtra(StreamingForegroundService.EXTRA_STREAM_KEY, broadcast.streamKey)
            }
        }
        ContextCompat.startForegroundService(getApplication(), serviceIntent)
        _uiState.update { it.copy(bannerMessage = "Screen & audio capture started") }
    }

    fun stopScreenCapture() {
        val intent = Intent(getApplication(), StreamingForegroundService::class.java).apply {
            action = StreamingForegroundService.ACTION_STOP_CAPTURE
        }
        getApplication<Application>().startService(intent)
        pendingCaptureResultCode = null
        pendingCaptureResultData = null
    }

    // ---------- YouTube Live Broadcast Lifecycle ----------

    fun startLiveStream(onRequestScreenCaptureIfNeeded: () -> Unit) {
        val state = _uiState.value
        if (!state.isAuthenticated) {
            _uiState.update {
                it.copy(
                    errorMessage = "Connect your Google/YouTube account first to go live.",
                    showSetupGuide = !repository.isOAuthConfigured()
                )
            }
            return
        }
        if (state.broadcastLifecycle == BroadcastLifecycle.PREPARING ||
            state.broadcastLifecycle == BroadcastLifecycle.LIVE
        ) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(broadcastLifecycle = BroadcastLifecycle.PREPARING, errorMessage = null)
            }

            repository.createAndBindBroadcast(state.streamConfig)
                .onSuccess { broadcast ->
                    _uiState.update {
                        it.copy(
                            activeBroadcast = broadcast,
                            bannerMessage = "Broadcast created. Starting RTMP ingest..."
                        )
                    }

                    // Upload custom thumbnail if selected
                    state.streamConfig.thumbnailUri?.let { uriStr ->
                        uploadThumbnailToBroadcast(broadcast.broadcastId, Uri.parse(uriStr))
                    }

                    // Connect foreground service RTMP encoder
                    if (state.telemetry.isCapturingScreen &&
                        broadcast.ingestionAddress != null &&
                        broadcast.streamKey != null
                    ) {
                        val connectIntent = Intent(
                            getApplication(),
                            StreamingForegroundService::class.java
                        ).apply {
                            action = StreamingForegroundService.ACTION_CONNECT_RTMP
                            putExtra(StreamingForegroundService.EXTRA_RTMP_URL, broadcast.ingestionAddress)
                            putExtra(StreamingForegroundService.EXTRA_STREAM_KEY, broadcast.streamKey)
                        }
                        getApplication<Application>().startService(connectIntent)
                    } else if (state.streamConfig.captureMode != CaptureSourceMode.CAMERA_ONLY) {
                        onRequestScreenCaptureIfNeeded()
                    }

                    // Attempt transition to testing -> live
                    delay(2000L)
                    repository.transitionBroadcast(broadcast.broadcastId, "testing")
                    delay(1500L)
                    repository.transitionBroadcast(broadcast.broadcastId, "live")
                        .onSuccess {
                            _uiState.update {
                                it.copy(
                                    broadcastLifecycle = BroadcastLifecycle.LIVE,
                                    bannerMessage = "You are LIVE on YouTube!"
                                )
                            }
                        }
                        .onFailure { err ->
                            // Broadcast is bound & ready even if RTMP stream hasn't warmed up yet
                            _uiState.update {
                                it.copy(
                                    broadcastLifecycle = BroadcastLifecycle.TESTING,
                                    bannerMessage = "Stream bound & waiting for RTMP signal",
                                    errorMessage = err.message
                                )
                            }
                        }
                    startPolling(broadcast.broadcastId, broadcast.liveChatId)
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            broadcastLifecycle = BroadcastLifecycle.ERROR,
                            errorMessage = err.message ?: "Failed to create YouTube broadcast."
                        )
                    }
                }
        }
    }

    fun endLiveStream() {
        val broadcast = _uiState.value.activeBroadcast
        viewModelScope.launch {
            _uiState.update { it.copy(broadcastLifecycle = BroadcastLifecycle.ENDING) }
            stopPolling()

            val disconnectIntent = Intent(getApplication(), StreamingForegroundService::class.java).apply {
                action = StreamingForegroundService.ACTION_DISCONNECT_RTMP
            }
            getApplication<Application>().startService(disconnectIntent)

            if (broadcast != null) {
                repository.transitionBroadcast(broadcast.broadcastId, "complete")
                    .onFailure { err ->
                        _uiState.update { it.copy(errorMessage = err.message) }
                    }
            }
            _uiState.update {
                it.copy(
                    broadcastLifecycle = BroadcastLifecycle.IDLE,
                    concurrentViewers = 0L,
                    bannerMessage = "Live stream ended"
                )
            }
        }
    }

    private fun uploadThumbnailToBroadcast(broadcastId: String, uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isUploadingThumbnail = true) }
            repository.uploadThumbnail(broadcastId, uri)
                .onSuccess {
                    _uiState.update {
                        it.copy(
                            isUploadingThumbnail = false,
                            thumbnailUploaded = true,
                            bannerMessage = "Custom thumbnail uploaded to YouTube"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isUploadingThumbnail = false,
                            errorMessage = "Thumbnail upload failed: ${err.message}"
                        )
                    }
                }
        }
    }

    // ---------- Live Stats & Chat Polling ----------

    private fun startPolling(broadcastId: String, initialChatId: String?) {
        stopPolling()
        chatNextPageToken = null

        statsPollingJob = viewModelScope.launch {
            var activeChatId = initialChatId
            while (isActive) {
                repository.fetchLiveStats(broadcastId)
                    .onSuccess { stats ->
                        if (activeChatId == null && stats.activeLiveChatId != null) {
                            activeChatId = stats.activeLiveChatId
                            _uiState.update {
                                it.copy(activeBroadcast = it.activeBroadcast?.copy(liveChatId = activeChatId))
                            }
                            launchChatPolling(activeChatId!!)
                        }
                        _uiState.update {
                            it.copy(
                                concurrentViewers = stats.concurrentViewers,
                                likeCount = stats.likeCount
                            )
                        }
                    }
                // Refresh subscriber count periodically
                repository.fetchMyChannel().onSuccess { acct ->
                    _uiState.update { it.copy(account = acct) }
                }
                delay(10_000L)
            }
        }

        if (!initialChatId.isNullOrBlank()) {
            launchChatPolling(initialChatId)
        }
    }

    private fun launchChatPolling(liveChatId: String) {
        chatPollingJob?.cancel()
        chatPollingJob = viewModelScope.launch {
            while (isActive) {
                val result = repository.pollLiveChat(liveChatId, chatNextPageToken)
                var nextDelay = 4000L
                result.onSuccess { page ->
                    chatNextPageToken = page.nextPageToken
                    nextDelay = page.pollingIntervalMs
                    if (page.messages.isNotEmpty()) {
                        _uiState.update { current ->
                            val existingIds = current.chatMessages.mapTo(mutableSetOf()) { it.id }
                            val merged = (current.chatMessages + page.messages.filter { it.id !in existingIds })
                                .takeLast(200)
                            current.copy(chatMessages = merged)
                        }
                    }
                }
                delay(nextDelay)
            }
        }
    }

    fun sendChatMessage(text: String) {
        val chatId = _uiState.value.activeBroadcast?.liveChatId
        if (chatId.isNullOrBlank()) {
            _uiState.update { it.copy(errorMessage = "Start a YouTube Live broadcast to chat.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingChat = true) }
            repository.sendChatMessage(chatId, text)
                .onSuccess {
                    _uiState.update { current ->
                        val localEcho = LiveChatEntry(
                            id = "local_${System.currentTimeMillis()}",
                            authorName = current.account?.channelTitle ?: "You",
                            authorPhotoUrl = current.account?.avatarUrl,
                            message = text.trim(),
                            publishedAt = "now",
                            isChatOwner = true
                        )
                        current.copy(
                            isSendingChat = false,
                            chatMessages = (current.chatMessages + localEcho).takeLast(200)
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isSendingChat = false,
                            errorMessage = err.message ?: "Failed to send chat message."
                        )
                    }
                }
        }
    }

    private fun stopPolling() {
        statsPollingJob?.cancel()
        statsPollingJob = null
        chatPollingJob?.cancel()
        chatPollingJob = null
    }

    override fun onCleared() {
        stopPolling()
        super.onCleared()
    }
}
