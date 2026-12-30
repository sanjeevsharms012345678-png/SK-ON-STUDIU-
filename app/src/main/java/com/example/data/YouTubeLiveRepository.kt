package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.example.BuildConfig
import com.example.model.LiveBroadcastInfo
import com.example.model.LiveChatEntry
import com.example.model.StreamConfig
import com.example.model.YouTubeAccount
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID
import java.util.concurrent.TimeUnit

data class LiveStatsResult(
    val concurrentViewers: Long,
    val likeCount: Long,
    val activeLiveChatId: String?
)

data class ChatPollResult(
    val messages: List<LiveChatEntry>,
    val nextPageToken: String?,
    val pollingIntervalMs: Long
)

class YouTubeLiveRepository(
    private val context: Context,
    val store: SecureStudioStore
) {
    companion object {
        const val REDIRECT_URI = "com.aistudio.sklivestudio.vkmxrp:/oauth2redirect"
        private const val AUTH_ENDPOINT = "https://accounts.google.com/o/oauth2/v2/auth"
        private val SCOPES = listOf(
            "https://www.googleapis.com/auth/youtube",
            "https://www.googleapis.com/auth/youtube.force-ssl",
            "https://www.googleapis.com/auth/userinfo.profile",
            "https://www.googleapis.com/auth/userinfo.email"
        ).joinToString(" ")
    }

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val okHttp: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .addInterceptor(
            HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC
                else HttpLoggingInterceptor.Level.NONE
            }
        )
        .build()

    private val oauthService: GoogleOAuthService = Retrofit.Builder()
        .baseUrl("https://oauth2.googleapis.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(GoogleOAuthService::class.java)

    private val apiService: YouTubeApiService = Retrofit.Builder()
        .baseUrl("https://www.googleapis.com/")
        .client(okHttp)
        .addConverterFactory(MoshiConverterFactory.create(moshi))
        .build()
        .create(YouTubeApiService::class.java)

    private val errorAdapter = moshi.adapter(YouTubeErrorWrapper::class.java)

    fun oauthClientId(): String {
        val raw = runCatching { BuildConfig.YOUTUBE_OAUTH_CLIENT_ID }.getOrDefault("")
        return raw.trim()
    }

    fun isOAuthConfigured(): Boolean {
        val id = oauthClientId()
        return id.isNotBlank() &&
            !id.startsWith("YOUR_") &&
            id.contains(".apps.googleusercontent.com")
    }

    /**
     * Generates a cryptographically random PKCE code verifier, S256 challenge, and CSRF state,
     * and returns the browser authorization Intent.
     */
    suspend fun buildOAuthLoginIntent(): Result<Intent> = runCatching {
        val clientId = oauthClientId()
        require(isOAuthConfigured()) {
            "YouTube OAuth Client ID is not configured yet. Add YOUTUBE_OAUTH_CLIENT_ID in the AI Studio Secrets panel (see Setup Guide)."
        }

        val verifierBytes = ByteArray(48)
        SecureRandom().nextBytes(verifierBytes)
        val codeVerifier = Base64.encodeToString(
            verifierBytes,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val challengeDigest = MessageDigest.getInstance("SHA-256")
            .digest(codeVerifier.toByteArray(Charsets.US_ASCII))
        val codeChallenge = Base64.encodeToString(
            challengeDigest,
            Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP
        )
        val state = UUID.randomUUID().toString()

        store.saveOAuthSessionPending(codeVerifier, state)

        val authUri = Uri.parse(AUTH_ENDPOINT).buildUpon()
            .appendQueryParameter("client_id", clientId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", SCOPES)
            .appendQueryParameter("code_challenge", codeChallenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .appendQueryParameter("state", state)
            .build()

        Intent(Intent.ACTION_VIEW, authUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    suspend fun handleOAuthRedirect(uri: Uri): Result<YouTubeAccount> = withContext(Dispatchers.IO) {
        runCatching {
            val errorParam = uri.getQueryParameter("error")
            if (!errorParam.isNullOrBlank()) {
                error("Google Sign-In declined: $errorParam")
            }
            val code = uri.getQueryParameter("code")
                ?: error("Missing authorization code in OAuth callback.")
            val returnedState = uri.getQueryParameter("state")
            val (verifier, expectedState) = store.consumeOAuthSessionPending()

            require(!verifier.isNullOrBlank() && returnedState == expectedState) {
                "OAuth security check (PKCE/state) failed. Please retry sign-in."
            }

            val tokenResp = oauthService.exchangeCode(
                code = code,
                clientId = oauthClientId(),
                redirectUri = REDIRECT_URI,
                codeVerifier = verifier
            )
            val body = tokenResp.body()
            if (!tokenResp.isSuccessful || body == null) {
                error("Token exchange failed (${tokenResp.code()}): ${tokenResp.errorBody()?.string().orEmpty()}")
            }
            store.saveTokens(body.accessToken, body.refreshToken, body.expiresIn)
            fetchMyChannelInternal("Bearer ${body.accessToken}")
        }
    }

    suspend fun restoreSession(): Result<YouTubeAccount?> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = getValidAuthHeader() ?: return@runCatching null
            fetchMyChannelInternal(auth)
        }
    }

    suspend fun signOut() = withContext(Dispatchers.IO) {
        runCatching {
            val tokens = store.getTokens()
            tokens?.accessToken?.let { oauthService.revokeToken(it) }
        }
        store.clearTokens()
    }

    private suspend fun getValidAuthHeader(): String? {
        val tokens = store.getTokens() ?: return null
        if (!tokens.isExpired) return "Bearer ${tokens.accessToken}"
        val refresh = tokens.refreshToken ?: return null
        val resp = oauthService.refreshToken(refresh, oauthClientId())
        val body = resp.body()
        return if (resp.isSuccessful && body != null) {
            store.saveTokens(body.accessToken, body.refreshToken ?: refresh, body.expiresIn)
            "Bearer ${body.accessToken}"
        } else {
            store.clearTokens()
            null
        }
    }

    suspend fun fetchMyChannel(): Result<YouTubeAccount> = withContext(Dispatchers.IO) {
        runCatching {
            val auth = getValidAuthHeader() ?: error("Not signed in to YouTube.")
            fetchMyChannelInternal(auth)
        }
    }

    private suspend fun fetchMyChannelInternal(authHeader: String): YouTubeAccount {
        val resp = apiService.getMyChannel(authHeader)
        if (!resp.isSuccessful) error(parseApiError(resp.code(), resp.errorBody()?.string()))
        val item = resp.body()?.items?.firstOrNull()
            ?: error("No YouTube channel found on this Google account.")
        val snippet = item.snippet
        val stats = item.statistics
        return YouTubeAccount(
            channelId = item.id,
            channelTitle = snippet?.title?.ifBlank { "YouTube Creator" } ?: "YouTube Creator",
            handle = snippet?.customUrl ?: "@creator",
            avatarUrl = snippet?.thumbnails?.high?.url
                ?: snippet?.thumbnails?.medium?.url
                ?: snippet?.thumbnails?.default?.url,
            subscriberCount = stats?.subscriberCount?.toLongOrNull() ?: 0L,
            hiddenSubscriberCount = stats?.hiddenSubscriberCount == true,
            viewCount = stats?.viewCount?.toLongOrNull() ?: 0L,
            videoCount = stats?.videoCount?.toLongOrNull() ?: 0L
        )
    }

    suspend fun createAndBindBroadcast(config: StreamConfig): Result<LiveBroadcastInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val auth = getValidAuthHeader() ?: error("Sign in to YouTube before going live.")

                val startIso = isoTimestampPlusSeconds(10)
                val createBroadcastResp = apiService.createBroadcast(
                    authHeader = auth,
                    body = CreateBroadcastRequest(
                        snippet = BroadcastSnippetRequest(
                            title = config.title.ifBlank { "SK LIVE STUDIO Stream" },
                            description = config.description,
                            scheduledStartTime = startIso
                        ),
                        status = BroadcastStatusRequest(
                            privacyStatus = config.privacy.apiValue,
                            selfDeclaredMadeForKids = false
                        ),
                        contentDetails = BroadcastContentDetailsRequest(
                            enableAutoStart = false,
                            enableAutoStop = false,
                            latencyPreference = if (config.lowLatencyEnabled) "ultraLow" else "normal"
                        )
                    )
                )
                if (!createBroadcastResp.isSuccessful) {
                    error(parseApiError(createBroadcastResp.code(), createBroadcastResp.errorBody()?.string()))
                }
                val broadcast = createBroadcastResp.body()
                    ?: error("Empty broadcast response from YouTube API.")

                val createStreamResp = apiService.createLiveStream(
                    authHeader = auth,
                    body = CreateLiveStreamRequest(
                        snippet = LiveStreamSnippetRequest(
                            title = "SK Live Stream ${config.resolution.label} ${config.frameRate.label}"
                        ),
                        cdn = LiveStreamCdnRequest(
                            frameRate = config.frameRate.ytFrameRateKey,
                            ingestionType = "rtmp",
                            resolution = config.resolution.ytResolutionKey
                        )
                    )
                )
                if (!createStreamResp.isSuccessful) {
                    error(parseApiError(createStreamResp.code(), createStreamResp.errorBody()?.string()))
                }
                val streamItem = createStreamResp.body()
                    ?: error("Empty liveStream response from YouTube API.")

                val bindResp = apiService.bindBroadcastToStream(
                    authHeader = auth,
                    broadcastId = broadcast.id,
                    streamId = streamItem.id
                )
                if (!bindResp.isSuccessful) {
                    error(parseApiError(bindResp.code(), bindResp.errorBody()?.string()))
                }
                val bound = bindResp.body() ?: broadcast

                LiveBroadcastInfo(
                    broadcastId = broadcast.id,
                    streamId = streamItem.id,
                    liveChatId = bound.snippet?.liveChatId ?: broadcast.snippet?.liveChatId,
                    title = config.title,
                    description = config.description,
                    privacyStatus = config.privacy.apiValue,
                    lifeCycleStatus = bound.status?.lifeCycleStatus ?: "ready",
                    ingestionAddress = streamItem.cdn?.ingestionInfo?.ingestionAddress,
                    streamKey = streamItem.cdn?.ingestionInfo?.streamName,
                    watchUrl = "https://www.youtube.com/watch?v=${broadcast.id}"
                )
            }
        }

    suspend fun transitionBroadcast(broadcastId: String, targetStatus: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                val auth = getValidAuthHeader() ?: error("Not authenticated.")
                val resp = apiService.transitionBroadcast(
                    authHeader = auth,
                    broadcastStatus = targetStatus,
                    broadcastId = broadcastId
                )
                if (!resp.isSuccessful) {
                    error(parseApiError(resp.code(), resp.errorBody()?.string()))
                }
                resp.body()?.status?.lifeCycleStatus ?: targetStatus
            }
        }

    suspend fun fetchLiveStats(broadcastId: String): Result<LiveStatsResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val auth = getValidAuthHeader() ?: error("Not authenticated.")
                val resp = apiService.getVideoLiveStats(authHeader = auth, videoId = broadcastId)
                if (!resp.isSuccessful) {
                    error(parseApiError(resp.code(), resp.errorBody()?.string()))
                }
                val item = resp.body()?.items?.firstOrNull()
                LiveStatsResult(
                    concurrentViewers = item?.liveStreamingDetails?.concurrentViewers?.toLongOrNull() ?: 0L,
                    likeCount = item?.statistics?.likeCount?.toLongOrNull() ?: 0L,
                    activeLiveChatId = item?.liveStreamingDetails?.activeLiveChatId
                )
            }
        }

    suspend fun pollLiveChat(liveChatId: String, pageToken: String?): Result<ChatPollResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val auth = getValidAuthHeader() ?: error("Not authenticated.")
                val resp = apiService.getLiveChatMessages(
                    authHeader = auth,
                    liveChatId = liveChatId,
                    pageToken = pageToken
                )
                if (!resp.isSuccessful) {
                    error(parseApiError(resp.code(), resp.errorBody()?.string()))
                }
                val body = resp.body()
                val entries = body?.items.orEmpty().mapNotNull { item ->
                    val text = item.snippet?.displayMessage ?: return@mapNotNull null
                    val author = item.authorDetails
                    LiveChatEntry(
                        id = item.id,
                        authorName = author?.displayName ?: "Viewer",
                        authorPhotoUrl = author?.profileImageUrl,
                        message = text,
                        publishedAt = item.snippet.publishedAt.orEmpty(),
                        isChatOwner = author?.isChatOwner == true,
                        isChatModerator = author?.isChatModerator == true,
                        isChatSponsor = author?.isChatSponsor == true,
                        isSuperChat = item.snippet.type == "superChatEvent",
                        superChatAmount = item.snippet.superChatDetails?.amountDisplayString
                    )
                }
                ChatPollResult(
                    messages = entries,
                    nextPageToken = body?.nextPageToken,
                    pollingIntervalMs = (body?.pollingIntervalMillis ?: 3500L).coerceAtLeast(2500L)
                )
            }
        }

    suspend fun sendChatMessage(liveChatId: String, text: String): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val auth = getValidAuthHeader() ?: error("Sign in to send live chat messages.")
                val clean = text.trim()
                require(clean.isNotEmpty() && clean.length <= 200) {
                    "Message must be between 1 and 200 characters."
                }
                val resp = apiService.sendLiveChatMessage(
                    authHeader = auth,
                    body = SendLiveChatMessageRequest(
                        snippet = SendLiveChatSnippet(
                            liveChatId = liveChatId,
                            textMessageDetails = TextMessageDetails(messageText = clean)
                        )
                    )
                )
                if (!resp.isSuccessful) {
                    error(parseApiError(resp.code(), resp.errorBody()?.string()))
                }
            }
        }

    suspend fun uploadThumbnail(broadcastId: String, thumbnailUri: Uri): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val auth = getValidAuthHeader() ?: error("Not authenticated.")
                val mimeType = context.contentResolver.getType(thumbnailUri) ?: "image/jpeg"
                val bytes = context.contentResolver.openInputStream(thumbnailUri)?.use {
                    it.readBytes()
                } ?: error("Could not read selected thumbnail image.")
                require(bytes.size <= 2 * 1024 * 1024) {
                    "YouTube thumbnails must be 2 MB or smaller."
                }
                val body = bytes.toRequestBody(mimeType.toMediaTypeOrNull())
                val resp = apiService.uploadThumbnail(
                    authHeader = auth,
                    videoId = broadcastId,
                    imageBody = body
                )
                if (!resp.isSuccessful) {
                    error(parseApiError(resp.code(), resp.errorBody()?.string()))
                }
            }
        }

    private fun parseApiError(code: Int, rawBody: String?): String {
        val parsedMsg = runCatching {
            rawBody?.let { errorAdapter.fromJson(it)?.error?.message }
        }.getOrNull()
        return when {
            parsedMsg?.contains("liveStreamingNotEnabled", ignoreCase = true) == true ->
                "Live streaming isn't enabled on this YouTube channel yet. Enable it in YouTube Studio (takes 24h on first activation)."
            code == 401 -> "YouTube session expired. Please reconnect your account."
            code == 403 && parsedMsg?.contains("quota", ignoreCase = true) == true ->
                "YouTube API daily quota exceeded for this Cloud project."
            !parsedMsg.isNullOrBlank() -> "YouTube API ($code): $parsedMsg"
            else -> "YouTube API request failed (HTTP $code)."
        }
    }

    private fun isoTimestampPlusSeconds(secondsAhead: Long): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        fmt.timeZone = TimeZone.getTimeZone("UTC")
        return fmt.format(Date(System.currentTimeMillis() + secondsAhead * 1000L))
    }
}
