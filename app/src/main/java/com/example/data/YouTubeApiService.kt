package com.example.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import okhttp3.RequestBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.POST
import retrofit2.http.Query

// ---------- OAuth 2.0 Token Endpoint ----------

interface GoogleOAuthService {
    @FormUrlEncoded
    @POST("token")
    suspend fun exchangeCode(
        @Field("code") code: String,
        @Field("client_id") clientId: String,
        @Field("redirect_uri") redirectUri: String,
        @Field("code_verifier") codeVerifier: String,
        @Field("grant_type") grantType: String = "authorization_code"
    ): Response<OAuthTokenResponse>

    @FormUrlEncoded
    @POST("token")
    suspend fun refreshToken(
        @Field("refresh_token") refreshToken: String,
        @Field("client_id") clientId: String,
        @Field("grant_type") grantType: String = "refresh_token"
    ): Response<OAuthTokenResponse>

    @FormUrlEncoded
    @POST("revoke")
    suspend fun revokeToken(
        @Field("token") token: String
    ): Response<Unit>
}

@JsonClass(generateAdapter = true)
data class OAuthTokenResponse(
    @Json(name = "access_token") val accessToken: String,
    @Json(name = "expires_in") val expiresIn: Long = 3600,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "scope") val scope: String? = null,
    @Json(name = "token_type") val tokenType: String? = null
)

// ---------- Official YouTube Data API v3 ----------

interface YouTubeApiService {

    @GET("youtube/v3/channels")
    suspend fun getMyChannel(
        @Header("Authorization") authHeader: String,
        @Query("part") part: String = "snippet,statistics",
        @Query("mine") mine: Boolean = true
    ): Response<ChannelsListResponse>

    @GET("youtube/v3/liveBroadcasts")
    suspend fun listMyBroadcasts(
        @Header("Authorization") authHeader: String,
        @Query("part") part: String = "snippet,status,contentDetails",
        @Query("broadcastType") broadcastType: String = "all",
        @Query("mine") mine: Boolean = true,
        @Query("maxResults") maxResults: Int = 10
    ): Response<LiveBroadcastListResponse>

    @POST("youtube/v3/liveBroadcasts")
    suspend fun createBroadcast(
        @Header("Authorization") authHeader: String,
        @Query("part") part: String = "snippet,status,contentDetails",
        @Body body: CreateBroadcastRequest
    ): Response<LiveBroadcastItem>

    @POST("youtube/v3/liveStreams")
    suspend fun createLiveStream(
        @Header("Authorization") authHeader: String,
        @Query("part") part: String = "snippet,cdn,contentDetails,status",
        @Body body: CreateLiveStreamRequest
    ): Response<LiveStreamItem>

    @POST("youtube/v3/liveBroadcasts/bind")
    suspend fun bindBroadcastToStream(
        @Header("Authorization") authHeader: String,
        @Query("id") broadcastId: String,
        @Query("part") part: String = "id,contentDetails",
        @Query("streamId") streamId: String
    ): Response<LiveBroadcastItem>

    @POST("youtube/v3/liveBroadcasts/transition")
    suspend fun transitionBroadcast(
        @Header("Authorization") authHeader: String,
        @Query("broadcastStatus") broadcastStatus: String,
        @Query("id") broadcastId: String,
        @Query("part") part: String = "id,status"
    ): Response<LiveBroadcastItem>

    @GET("youtube/v3/videos")
    suspend fun getVideoLiveStats(
        @Header("Authorization") authHeader: String,
        @Query("part") part: String = "liveStreamingDetails,statistics",
        @Query("id") videoId: String
    ): Response<VideoListResponse>

    @GET("youtube/v3/liveChat/messages")
    suspend fun getLiveChatMessages(
        @Header("Authorization") authHeader: String,
        @Query("liveChatId") liveChatId: String,
        @Query("part") part: String = "id,snippet,authorDetails",
        @Query("pageToken") pageToken: String? = null,
        @Query("maxResults") maxResults: Int = 50
    ): Response<LiveChatMessagesResponse>

    @POST("youtube/v3/liveChat/messages")
    suspend fun sendLiveChatMessage(
        @Header("Authorization") authHeader: String,
        @Query("part") part: String = "snippet",
        @Body body: SendLiveChatMessageRequest
    ): Response<LiveChatMessageItem>

    @POST("upload/youtube/v3/thumbnails/set")
    suspend fun uploadThumbnail(
        @Header("Authorization") authHeader: String,
        @Query("videoId") videoId: String,
        @Query("uploadType") uploadType: String = "media",
        @Body imageBody: RequestBody
    ): Response<ThumbnailSetResponse>
}

// ---------- DTOs ----------

@JsonClass(generateAdapter = true)
data class ChannelsListResponse(
    val items: List<ChannelItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class ChannelItem(
    val id: String,
    val snippet: ChannelSnippet? = null,
    val statistics: ChannelStatistics? = null
)

@JsonClass(generateAdapter = true)
data class ChannelSnippet(
    val title: String = "",
    val customUrl: String? = null,
    val thumbnails: ThumbnailsMap? = null
)

@JsonClass(generateAdapter = true)
data class ThumbnailsMap(
    val default: ThumbnailInfo? = null,
    val medium: ThumbnailInfo? = null,
    val high: ThumbnailInfo? = null
)

@JsonClass(generateAdapter = true)
data class ThumbnailInfo(val url: String? = null)

@JsonClass(generateAdapter = true)
data class ChannelStatistics(
    val viewCount: String? = null,
    val subscriberCount: String? = null,
    val hiddenSubscriberCount: Boolean? = false,
    val videoCount: String? = null
)

@JsonClass(generateAdapter = true)
data class LiveBroadcastListResponse(
    val items: List<LiveBroadcastItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class CreateBroadcastRequest(
    val snippet: BroadcastSnippetRequest,
    val status: BroadcastStatusRequest,
    val contentDetails: BroadcastContentDetailsRequest
)

@JsonClass(generateAdapter = true)
data class BroadcastSnippetRequest(
    val title: String,
    val description: String,
    val scheduledStartTime: String
)

@JsonClass(generateAdapter = true)
data class BroadcastStatusRequest(
    val privacyStatus: String,
    val selfDeclaredMadeForKids: Boolean = false
)

@JsonClass(generateAdapter = true)
data class BroadcastContentDetailsRequest(
    val enableAutoStart: Boolean = false,
    val enableAutoStop: Boolean = false,
    val latencyPreference: String = "low"
)

@JsonClass(generateAdapter = true)
data class LiveBroadcastItem(
    val id: String,
    val snippet: LiveBroadcastSnippet? = null,
    val status: LiveBroadcastStatus? = null,
    val contentDetails: LiveBroadcastContentDetails? = null
)

@JsonClass(generateAdapter = true)
data class LiveBroadcastSnippet(
    val title: String = "",
    val description: String = "",
    val liveChatId: String? = null
)

@JsonClass(generateAdapter = true)
data class LiveBroadcastStatus(
    val lifeCycleStatus: String? = null,
    val privacyStatus: String? = null
)

@JsonClass(generateAdapter = true)
data class LiveBroadcastContentDetails(
    val boundStreamId: String? = null
)

@JsonClass(generateAdapter = true)
data class CreateLiveStreamRequest(
    val snippet: LiveStreamSnippetRequest,
    val cdn: LiveStreamCdnRequest
)

@JsonClass(generateAdapter = true)
data class LiveStreamSnippetRequest(
    val title: String
)

@JsonClass(generateAdapter = true)
data class LiveStreamCdnRequest(
    val frameRate: String,
    val ingestionType: String = "rtmp",
    val resolution: String
)

@JsonClass(generateAdapter = true)
data class LiveStreamItem(
    val id: String,
    val cdn: LiveStreamCdn? = null,
    val status: LiveStreamStatus? = null
)

@JsonClass(generateAdapter = true)
data class LiveStreamCdn(
    val ingestionInfo: IngestionInfo? = null
)

@JsonClass(generateAdapter = true)
data class IngestionInfo(
    val streamName: String? = null,
    val ingestionAddress: String? = null,
    val backupIngestionAddress: String? = null
)

@JsonClass(generateAdapter = true)
data class LiveStreamStatus(
    val streamStatus: String? = null
)

@JsonClass(generateAdapter = true)
data class VideoListResponse(
    val items: List<VideoItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class VideoItem(
    val id: String,
    val liveStreamingDetails: LiveStreamingDetails? = null,
    val statistics: VideoStatistics? = null
)

@JsonClass(generateAdapter = true)
data class LiveStreamingDetails(
    val concurrentViewers: String? = null,
    val activeLiveChatId: String? = null
)

@JsonClass(generateAdapter = true)
data class VideoStatistics(
    val viewCount: String? = null,
    val likeCount: String? = null
)

@JsonClass(generateAdapter = true)
data class LiveChatMessagesResponse(
    val pollingIntervalMillis: Long = 3500L,
    val nextPageToken: String? = null,
    val items: List<LiveChatMessageItem> = emptyList()
)

@JsonClass(generateAdapter = true)
data class LiveChatMessageItem(
    val id: String,
    val snippet: LiveChatMessageSnippet? = null,
    val authorDetails: LiveChatAuthorDetails? = null
)

@JsonClass(generateAdapter = true)
data class LiveChatMessageSnippet(
    val type: String? = null,
    val publishedAt: String? = null,
    val displayMessage: String? = null,
    val superChatDetails: SuperChatDetails? = null
)

@JsonClass(generateAdapter = true)
data class SuperChatDetails(
    val amountDisplayString: String? = null
)

@JsonClass(generateAdapter = true)
data class LiveChatAuthorDetails(
    val displayName: String? = null,
    val profileImageUrl: String? = null,
    val isChatOwner: Boolean? = false,
    val isChatModerator: Boolean? = false,
    val isChatSponsor: Boolean? = false
)

@JsonClass(generateAdapter = true)
data class SendLiveChatMessageRequest(
    val snippet: SendLiveChatSnippet
)

@JsonClass(generateAdapter = true)
data class SendLiveChatSnippet(
    val liveChatId: String,
    val type: String = "textMessageEvent",
    val textMessageDetails: TextMessageDetails
)

@JsonClass(generateAdapter = true)
data class TextMessageDetails(
    val messageText: String
)

@JsonClass(generateAdapter = true)
data class ThumbnailSetResponse(
    val items: List<ThumbnailsMap> = emptyList()
)

@JsonClass(generateAdapter = true)
data class YouTubeErrorWrapper(
    val error: YouTubeErrorBody? = null
)

@JsonClass(generateAdapter = true)
data class YouTubeErrorBody(
    val code: Int? = null,
    val message: String? = null
)
