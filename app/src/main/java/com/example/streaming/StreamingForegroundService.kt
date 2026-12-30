package com.example.streaming

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioPlaybackCaptureConfiguration
import android.media.AudioRecord
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaRecorder
import android.media.audiofx.NoiseSuppressor
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.DisplayMetrics
import android.util.Log
import android.view.Display
import android.view.Surface
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.model.ConnectionQuality
import com.example.model.StreamTelemetry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Foreground service hosting MediaProjection screen capture, H.264 MediaCodec encoding,
 * microphone + game internal audio capture with live VU metering, AAC encoding,
 * and RTMP publishing to YouTube Live.
 */
class StreamingForegroundService : Service() {

    companion object {
        private const val TAG = "StreamingService"
        private const val CHANNEL_ID = "sk_live_studio_stream_channel"
        private const val NOTIFICATION_ID = 4201

        const val ACTION_START_CAPTURE = "com.example.action.START_CAPTURE"
        const val ACTION_STOP_CAPTURE = "com.example.action.STOP_CAPTURE"
        const val ACTION_CONNECT_RTMP = "com.example.action.CONNECT_RTMP"
        const val ACTION_DISCONNECT_RTMP = "com.example.action.DISCONNECT_RTMP"

        const val EXTRA_RESULT_CODE = "extra_result_code"
        const val EXTRA_RESULT_DATA = "extra_result_data"
        const val EXTRA_WIDTH = "extra_width"
        const val EXTRA_HEIGHT = "extra_height"
        const val EXTRA_FPS = "extra_fps"
        const val EXTRA_BITRATE_KBPS = "extra_bitrate_kbps"
        const val EXTRA_RTMP_URL = "extra_rtmp_url"
        const val EXTRA_STREAM_KEY = "extra_stream_key"

        private val _telemetry = MutableStateFlow(
            StreamTelemetry(isInternalAudioSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        )
        val telemetry: StateFlow<StreamTelemetry> = _telemetry.asStateFlow()

        @Volatile var micMuted: Boolean = false
        @Volatile var micGain: Float = 1.0f
        @Volatile var gameAudioMuted: Boolean = false
        @Volatile var gameAudioGain: Float = 0.85f
        @Volatile var noiseSuppression: Boolean = true

        fun updateAudioMix(
            micMuted: Boolean,
            micGain: Float,
            gameMuted: Boolean,
            gameGain: Float,
            noiseSuppression: Boolean
        ) {
            this.micMuted = micMuted
            this.micGain = micGain.coerceIn(0f, 1.5f)
            this.gameAudioMuted = gameMuted
            this.gameAudioGain = gameGain.coerceIn(0f, 1.5f)
            this.noiseSuppression = noiseSuppression
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val rtmpPublisher = RtmpPublisher()

    private var mediaProjection: MediaProjection? = null
    private var virtualDisplay: VirtualDisplay? = null
    private var videoEncoder: MediaCodec? = null
    private var videoInputSurface: Surface? = null
    private var audioEncoder: MediaCodec? = null
    private var micRecord: AudioRecord? = null
    private var gameAudioRecord: AudioRecord? = null
    private var noiseSuppressor: NoiseSuppressor? = null
    private var wakeLock: PowerManager.WakeLock? = null

    private var videoLoopJob: Job? = null
    private var audioLoopJob: Job? = null
    private var telemetryJob: Job? = null
    private var streamStartTimeMs = 0L

    @Volatile private var bytesSentInWindow = 0L
    @Volatile private var framesEncodedInWindow = 0
    @Volatile private var droppedFramesTotal = 0
    @Volatile private var cachedSpsBytes: ByteArray? = null
    @Volatile private var cachedPpsBytes: ByteArray? = null
    private var targetWidth = 1280
    private var targetHeight = 720
    private var targetFps = 30
    private var targetBitrateKbps = 4000

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_CAPTURE -> {
                val resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0)
                @Suppress("DEPRECATION")
                val resultData = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA, Intent::class.java)
                } else {
                    intent.getParcelableExtra(EXTRA_RESULT_DATA)
                }
                targetWidth = intent.getIntExtra(EXTRA_WIDTH, 1280)
                targetHeight = intent.getIntExtra(EXTRA_HEIGHT, 720)
                targetFps = intent.getIntExtra(EXTRA_FPS, 30)
                targetBitrateKbps = intent.getIntExtra(EXTRA_BITRATE_KBPS, 4000)

                val rtmpUrl = intent.getStringExtra(EXTRA_RTMP_URL)
                val streamKey = intent.getStringExtra(EXTRA_STREAM_KEY)

                // Android 14+ mandates startForeground() BEFORE getMediaProjection()
                startForegroundCompat(isLive = !rtmpUrl.isNullOrBlank())

                if (resultData != null) {
                    startScreenCapturePipeline(resultCode, resultData, rtmpUrl, streamKey)
                }
            }

            ACTION_CONNECT_RTMP -> {
                val rtmpUrl = intent.getStringExtra(EXTRA_RTMP_URL)
                val streamKey = intent.getStringExtra(EXTRA_STREAM_KEY)
                if (!rtmpUrl.isNullOrBlank() && !streamKey.isNullOrBlank()) {
                    serviceScope.launch {
                        connectRtmp(rtmpUrl, streamKey)
                    }
                }
            }

            ACTION_DISCONNECT_RTMP -> {
                rtmpPublisher.disconnect()
                updateNotification(isLive = false)
                _telemetry.update {
                    it.copy(
                        isRtmpConnected = false,
                        statusMessage = if (it.isCapturingScreen) "Preview Active" else "Standby"
                    )
                }
            }

            ACTION_STOP_CAPTURE -> {
                stopEverything()
                stopSelf()
            }
        }
        return START_NOT_STICKY
    }

    private fun startForegroundCompat(isLive: Boolean) {
        val notification = buildNotification(isLive)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION or
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            } else {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
            }
            startForeground(NOTIFICATION_ID, notification, type)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun startScreenCapturePipeline(
        resultCode: Int,
        resultData: Intent,
        rtmpUrl: String?,
        streamKey: String?
    ) {
        stopEverything()
        acquireWakeLock()

        val projectionManager = getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
        val projection = runCatching {
            projectionManager.getMediaProjection(resultCode, resultData)
        }.onFailure { err ->
            Log.e(TAG, "getMediaProjection failed: ${err.message}")
            _telemetry.update {
                it.copy(
                    isCapturingScreen = false,
                    statusMessage = "Capture Error",
                    lastError = "Screen capture permission failed: ${err.message}"
                )
            }
        }.getOrNull() ?: return

        projection.registerCallback(object : MediaProjection.Callback() {
            override fun onStop() {
                Log.i(TAG, "MediaProjection stopped by system")
                stopEverything()
                stopSelf()
            }
        }, null)
        mediaProjection = projection
        streamStartTimeMs = System.currentTimeMillis()

        startVideoEncoder(projection)
        startAudioPipeline(projection)
        startTelemetryMonitor()

        if (!rtmpUrl.isNullOrBlank() && !streamKey.isNullOrBlank()) {
            serviceScope.launch {
                connectRtmp(rtmpUrl, streamKey)
            }
        } else {
            _telemetry.update {
                it.copy(
                    isCapturingScreen = true,
                    statusMessage = "Capturing (${targetHeight}p ${targetFps}fps)",
                    lastError = null
                )
            }
        }
    }

    private fun startVideoEncoder(projection: MediaProjection) {
        runCatching {
            val format = MediaFormat.createVideoFormat(
                MediaFormat.MIMETYPE_VIDEO_AVC,
                targetWidth,
                targetHeight
            ).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, targetBitrateKbps * 1000)
                setInteger(MediaFormat.KEY_FRAME_RATE, targetFps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 2)
                setInteger(
                    MediaFormat.KEY_BITRATE_MODE,
                    MediaCodecInfo.EncoderCapabilities.BITRATE_MODE_CBR
                )
            }

            val codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            val surface = codec.createInputSurface()
            codec.start()

            videoEncoder = codec
            videoInputSurface = surface

            val densityDpi = getDisplayDpi()
            virtualDisplay = projection.createVirtualDisplay(
                "SKLiveStudioDisplay",
                targetWidth,
                targetHeight,
                densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                surface,
                null,
                null
            )

            videoLoopJob = serviceScope.launch {
                drainVideoEncoder(codec)
            }
        }.onFailure { err ->
            Log.e(TAG, "Video encoder failed: ${err.message}")
            _telemetry.update {
                it.copy(lastError = "Hardware video encoder unavailable: ${err.message}")
            }
        }
    }

    private fun drainVideoEncoder(codec: MediaCodec) {
        val bufferInfo = MediaCodec.BufferInfo()

        while (serviceScope.isActive && videoEncoder != null) {
            val outIndex = runCatching {
                codec.dequeueOutputBuffer(bufferInfo, 10_000L)
            }.getOrDefault(MediaCodec.INFO_TRY_AGAIN_LATER)

            when {
                outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    val outFmt = codec.outputFormat
                    outFmt.getByteBuffer("csd-0")?.let { buf ->
                        val b = ByteArray(buf.remaining())
                        buf.get(b)
                        cachedSpsBytes = stripAnnexB(b)
                    }
                    outFmt.getByteBuffer("csd-1")?.let { buf ->
                        val b = ByteArray(buf.remaining())
                        buf.get(b)
                        cachedPpsBytes = stripAnnexB(b)
                    }
                    val sps = cachedSpsBytes
                    val pps = cachedPpsBytes
                    if (sps != null && pps != null && rtmpPublisher.isConnected) {
                        rtmpPublisher.sendAvcSequenceHeader(sps, pps, 0)
                    }
                }

                outIndex >= 0 -> {
                    val encodedBuf = codec.getOutputBuffer(outIndex)
                    if (encodedBuf != null && bufferInfo.size > 0) {
                        val data = ByteArray(bufferInfo.size)
                        encodedBuf.position(bufferInfo.offset)
                        encodedBuf.limit(bufferInfo.offset + bufferInfo.size)
                        encodedBuf.get(data)

                        val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                        val isKeyFrame = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME) != 0

                        if (!isConfig) {
                            framesEncodedInWindow++
                            val tsMs = (bufferInfo.presentationTimeUs / 1000L).toInt()
                            if (rtmpPublisher.isConnected) {
                                if (!rtmpPublisher.hasAvcHeader) {
                                    val sps = cachedSpsBytes
                                    val pps = cachedPpsBytes
                                    if (sps != null && pps != null) {
                                        rtmpPublisher.sendAvcSequenceHeader(sps, pps, tsMs)
                                    }
                                }
                                val sent = rtmpPublisher.sendAvcFrame(data, isKeyFrame, tsMs)
                                if (sent > 0) {
                                    bytesSentInWindow += sent
                                } else {
                                    droppedFramesTotal++
                                }
                            } else {
                                bytesSentInWindow += data.size
                            }
                        }
                    }
                    runCatching { codec.releaseOutputBuffer(outIndex, false) }
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun startAudioPipeline(projection: MediaProjection) {
        val sampleRate = 44100
        val channelConfig = AudioFormat.CHANNEL_IN_MONO
        val encoding = AudioFormat.ENCODING_PCM_16BIT
        val minBuf = AudioRecord.getMinBufferSize(sampleRate, channelConfig, encoding)
            .coerceAtLeast(4096)

        runCatching {
            val mic = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                sampleRate,
                channelConfig,
                encoding,
                minBuf * 2
            )
            if (mic.state == AudioRecord.STATE_INITIALIZED) {
                micRecord = mic
                if (noiseSuppression && NoiseSuppressor.isAvailable()) {
                    noiseSuppressor = NoiseSuppressor.create(mic.audioSessionId)?.apply {
                        enabled = true
                    }
                }
                mic.startRecording()
            }
        }.onFailure {
            Log.w(TAG, "Microphone capture unavailable: ${it.message}")
        }

        // Android 10+ Game / Internal Audio Capture via AudioPlaybackCaptureConfiguration
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val config = AudioPlaybackCaptureConfiguration.Builder(projection)
                    .addMatchingUsage(AudioAttributes.USAGE_GAME)
                    .addMatchingUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
                val fmt = AudioFormat.Builder()
                    .setEncoding(encoding)
                    .setSampleRate(sampleRate)
                    .setChannelMask(channelConfig)
                    .build()
                val gameRec = AudioRecord.Builder()
                    .setAudioFormat(fmt)
                    .setBufferSizeInBytes(minBuf * 2)
                    .setAudioPlaybackCaptureConfig(config)
                    .build()
                if (gameRec.state == AudioRecord.STATE_INITIALIZED) {
                    gameAudioRecord = gameRec
                    gameRec.startRecording()
                }
            }.onFailure {
                Log.w(TAG, "Internal game audio capture unavailable: ${it.message}")
            }
        }

        // Configure AAC-LC Encoder for RTMP stream
        runCatching {
            val aacFmt = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                sampleRate,
                2
            ).apply {
                setInteger(
                    MediaFormat.KEY_AAC_PROFILE,
                    MediaCodecInfo.CodecProfileLevel.AACObjectLC
                )
                setInteger(MediaFormat.KEY_BIT_RATE, 128_000)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 8192)
            }
            val aac = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            aac.configure(aacFmt, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            aac.start()
            audioEncoder = aac
        }

        audioLoopJob = serviceScope.launch {
            val chunkSamples = 1024
            val micBuf = ShortArray(chunkSamples)
            val gameBuf = ShortArray(chunkSamples)
            val mixedStereo = ByteArray(chunkSamples * 4)
            val aacInfo = MediaCodec.BufferInfo()

            while (isActive && (micRecord != null || gameAudioRecord != null)) {
                val micRead = micRecord?.read(micBuf, 0, chunkSamples) ?: 0
                val gameRead = gameAudioRecord?.read(gameBuf, 0, chunkSamples) ?: 0

                val micRms = if (micRead > 0 && !micMuted) computeRms(micBuf, micRead) * micGain else 0f
                val gameRms = if (gameRead > 0 && !gameAudioMuted) computeRms(gameBuf, gameRead) * gameAudioGain else 0f

                _telemetry.update {
                    it.copy(
                        micLevel = micRms.coerceIn(0f, 1f),
                        gameAudioLevel = gameRms.coerceIn(0f, 1f)
                    )
                }

                // Mix mono mic + mono game audio into stereo 16-bit PCM for AAC encoder
                val samples = maxOf(micRead, gameRead, 0)
                if (samples > 0 && audioEncoder != null) {
                    val mGain = if (micMuted) 0f else micGain
                    val gGain = if (gameAudioMuted) 0f else gameAudioGain
                    for (i in 0 until samples) {
                        val m = if (i < micRead) micBuf[i] * mGain else 0f
                        val g = if (i < gameRead) gameBuf[i] * gGain else 0f
                        val mixed = (m + g).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                        val lo = (mixed.toInt() and 0xFF).toByte()
                        val hi = ((mixed.toInt() shr 8) and 0xFF).toByte()
                        val idx = i * 4
                        mixedStereo[idx] = lo
                        mixedStereo[idx + 1] = hi
                        mixedStereo[idx + 2] = lo
                        mixedStereo[idx + 3] = hi
                    }
                    feedAndDrainAac(audioEncoder!!, mixedStereo, samples * 4, aacInfo)
                } else {
                    delay(20L)
                }
            }
        }
    }

    private fun feedAndDrainAac(
        codec: MediaCodec,
        pcmBytes: ByteArray,
        length: Int,
        info: MediaCodec.BufferInfo
    ) {
        val inIdx = runCatching { codec.dequeueInputBuffer(5_000L) }.getOrDefault(-1)
        if (inIdx >= 0) {
            codec.getInputBuffer(inIdx)?.let { buf ->
                buf.clear()
                buf.put(pcmBytes, 0, length.coerceAtMost(buf.remaining()))
                val ptsUs = (System.currentTimeMillis() - streamStartTimeMs) * 1000L
                codec.queueInputBuffer(inIdx, 0, length, ptsUs, 0)
            }
        }
        var outIdx = runCatching { codec.dequeueOutputBuffer(info, 0L) }.getOrDefault(-1)
        while (outIdx >= 0) {
            val outBuf = codec.getOutputBuffer(outIdx)
            if (outBuf != null && info.size > 0 && rtmpPublisher.isConnected) {
                val aacData = ByteArray(info.size)
                outBuf.position(info.offset)
                outBuf.limit(info.offset + info.size)
                outBuf.get(aacData)
                val tsMs = (info.presentationTimeUs / 1000L).toInt()
                bytesSentInWindow += rtmpPublisher.sendAacFrame(aacData, tsMs)
            }
            runCatching { codec.releaseOutputBuffer(outIdx, false) }
            outIdx = runCatching { codec.dequeueOutputBuffer(info, 0L) }.getOrDefault(-1)
        }
    }

    private fun connectRtmp(rtmpUrl: String, streamKey: String) {
        _telemetry.update { it.copy(statusMessage = "Connecting RTMP...") }
        val result = rtmpPublisher.connect(rtmpUrl, streamKey)
        if (result.isSuccess) {
            rtmpPublisher.sendAacSequenceHeader(44100, 2, 0)
            val sps = cachedSpsBytes
            val pps = cachedPpsBytes
            if (sps != null && pps != null) {
                rtmpPublisher.sendAvcSequenceHeader(sps, pps, 0)
            }
            updateNotification(isLive = true)
            _telemetry.update {
                it.copy(
                    isCapturingScreen = true,
                    isRtmpConnected = true,
                    statusMessage = "LIVE • YouTube RTMP",
                    lastError = null
                )
            }
        } else {
            _telemetry.update {
                it.copy(
                    isRtmpConnected = false,
                    statusMessage = "RTMP Error",
                    lastError = result.exceptionOrNull()?.message ?: "Could not reach YouTube RTMP server."
                )
            }
        }
    }

    private fun startTelemetryMonitor() {
        telemetryJob?.cancel()
        telemetryJob = serviceScope.launch {
            while (isActive) {
                delay(1000L)
                val kbps = ((bytesSentInWindow * 8L) / 1000L).toInt()
                val fps = framesEncodedInWindow
                bytesSentInWindow = 0L
                framesEncodedInWindow = 0
                val elapsedSec = if (streamStartTimeMs > 0L) {
                    (System.currentTimeMillis() - streamStartTimeMs) / 1000L
                } else 0L

                val quality = computeConnectionQuality(kbps)
                _telemetry.update {
                    it.copy(
                        isCapturingScreen = mediaProjection != null,
                        isRtmpConnected = rtmpPublisher.isConnected,
                        encodedBitrateKbps = kbps,
                        currentFps = fps,
                        droppedFrames = droppedFramesTotal,
                        elapsedSeconds = elapsedSec,
                        connectionQuality = quality
                    )
                }
            }
        }
    }

    private fun computeConnectionQuality(encodedKbps: Int): ConnectionQuality {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val active = cm.activeNetwork ?: return ConnectionQuality.OFFLINE
        val caps = cm.getNetworkCapabilities(active) ?: return ConnectionQuality.OFFLINE
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) {
            return ConnectionQuality.OFFLINE
        }
        val upKbps = caps.linkUpstreamBandwidthKbps
        val ratio = if (targetBitrateKbps > 0) encodedKbps.toFloat() / targetBitrateKbps else 0f
        return when {
            upKbps >= 8000 && (!rtmpPublisher.isConnected || ratio >= 0.72f) -> ConnectionQuality.EXCELLENT
            upKbps >= 4000 && (!rtmpPublisher.isConnected || ratio >= 0.45f) -> ConnectionQuality.GOOD
            upKbps >= 1800 -> ConnectionQuality.FAIR
            else -> ConnectionQuality.POOR
        }
    }

    private fun computeRms(buffer: ShortArray, count: Int): Float {
        var sum = 0.0
        for (i in 0 until count) {
            val s = abs(buffer[i].toInt()) / 32768.0
            sum += s * s
        }
        val rms = sqrt(sum / count.coerceAtLeast(1)).toFloat()
        return (rms * 4.5f).coerceIn(0f, 1f)
    }

    private fun stripAnnexB(data: ByteArray): ByteArray = when {
        data.size > 4 && data[0] == 0.toByte() && data[1] == 0.toByte() &&
            data[2] == 0.toByte() && data[3] == 1.toByte() -> data.copyOfRange(4, data.size)
        data.size > 3 && data[0] == 0.toByte() && data[1] == 0.toByte() &&
            data[2] == 1.toByte() -> data.copyOfRange(3, data.size)
        else -> data
    }

    private fun getDisplayDpi(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val dm = getSystemService(DisplayManager::class.java)
            dm?.getDisplay(Display.DEFAULT_DISPLAY)?.let { display ->
                val metrics = DisplayMetrics()
                @Suppress("DEPRECATION")
                display.getRealMetrics(metrics)
                metrics.densityDpi
            } ?: DisplayMetrics.DENSITY_HIGH
        } else {
            val wm = getSystemService(Context.WINDOW_SERVICE) as WindowManager
            val metrics = DisplayMetrics()
            @Suppress("DEPRECATION")
            wm.defaultDisplay?.getMetrics(metrics)
            metrics.densityDpi
        }
    }

    private fun acquireWakeLock() {
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SkLiveStudio::StreamLock").apply {
            acquire(4 * 60 * 60 * 1000L)
        }
    }

    private fun stopEverything() {
        telemetryJob?.cancel()
        videoLoopJob?.cancel()
        audioLoopJob?.cancel()
        rtmpPublisher.disconnect()

        runCatching { virtualDisplay?.release() }
        virtualDisplay = null
        runCatching { videoEncoder?.stop(); videoEncoder?.release() }
        videoEncoder = null
        runCatching { videoInputSurface?.release() }
        videoInputSurface = null
        runCatching { audioEncoder?.stop(); audioEncoder?.release() }
        audioEncoder = null
        runCatching { noiseSuppressor?.release() }
        noiseSuppressor = null
        runCatching { micRecord?.stop(); micRecord?.release() }
        micRecord = null
        runCatching { gameAudioRecord?.stop(); gameAudioRecord?.release() }
        gameAudioRecord = null
        runCatching { mediaProjection?.stop() }
        mediaProjection = null
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        wakeLock = null

        streamStartTimeMs = 0L
        bytesSentInWindow = 0L
        framesEncodedInWindow = 0
        droppedFramesTotal = 0
        cachedSpsBytes = null
        cachedPpsBytes = null

        _telemetry.update {
            StreamTelemetry(
                isCapturingScreen = false,
                isRtmpConnected = false,
                connectionQuality = ConnectionQuality.OFFLINE,
                statusMessage = "Standby",
                isInternalAudioSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
            )
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.notification_channel_desc)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(isLive: Boolean): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val pendingOpen = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stopIntent = Intent(this, StreamingForegroundService::class.java).apply {
            action = ACTION_STOP_CAPTURE
        }
        val pendingStop = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(
                getString(
                    if (isLive) R.string.notification_title_streaming
                    else R.string.notification_title_capture
                )
            )
            .setContentText(
                getString(
                    if (isLive) R.string.notification_text_streaming
                    else R.string.notification_text_capture
                )
            )
            .setContentIntent(pendingOpen)
            .setOngoing(true)
            .addAction(0, "STOP", pendingStop)
            .build()
    }

    private fun updateNotification(isLive: Boolean) {
        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification(isLive))
    }

    override fun onDestroy() {
        stopEverything()
        serviceScope.cancel()
        super.onDestroy()
    }
}
