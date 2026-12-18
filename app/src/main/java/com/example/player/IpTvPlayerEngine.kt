package com.example.player

import android.content.Context
import android.media.audiofx.LoudnessEnhancer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.rtmp.RtmpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.mediacodec.MediaCodecInfo
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import com.example.crash.CrashLogger
import com.example.data.preferences.DecoderMode
import com.example.data.preferences.IpTvSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayerUiState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isLive: Boolean = false,
    val currentPositionMs: Long = 0L,
    val durationMs: Long = 0L,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val layoutTick: Int = 0,
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val reconnectAttempt: Int = 0,
    val autoAdvanceNextTrigger: Int = 0
)

@OptIn(UnstableApi::class)
class IpTvPlayerEngine(private val context: Context) {

    private var exoPlayer: ExoPlayer? = null
    private var loudnessEnhancer: LoudnessEnhancer? = null
    private var currentVolumeBoostPercent: Int = 100
    private var currentSettings: IpTvSettings = IpTvSettings()
    private var currentStreamUrl: String? = null
    private var currentUserAgent: String? = null
    private var currentReferer: String? = null
    private var currentForcedHlsMime: Boolean = false
    private var triedProgressiveFallback: Boolean = false

    private val mainHandler = Handler(Looper.getMainLooper())
    private var reconnectRunnable: Runnable? = null
    private var reconnectCount = 0
    private val maxReconnectAttempts = 3

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val player: ExoPlayer?
        get() = exoPlayer

    private val playerListener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            val p = exoPlayer ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _uiState.value = _uiState.value.copy(
                        isBuffering = true,
                        errorMessage = null
                    )
                }
                Player.STATE_READY -> {
                    reconnectCount = 0
                    _uiState.value = _uiState.value.copy(
                        isBuffering = false,
                        isPlaying = p.isPlaying,
                        isLive = p.isCurrentMediaItemLive,
                        durationMs = p.duration.takeIf { it != C.TIME_UNSET } ?: 0L,
                        errorMessage = null,
                        statusMessage = null,
                        reconnectAttempt = 0
                    )
                }
                Player.STATE_ENDED -> {
                    _uiState.value = _uiState.value.copy(
                        isBuffering = false,
                        isPlaying = false
                    )
                }
                Player.STATE_IDLE -> {
                    _uiState.value = _uiState.value.copy(isBuffering = false)
                }
            }
        }

        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.value = _uiState.value.copy(isPlaying = isPlaying)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _uiState.value = _uiState.value.copy(
                videoWidth = videoSize.width,
                videoHeight = videoSize.height,
                layoutTick = _uiState.value.layoutTick + 1
            )
        }

        override fun onRenderedFirstFrame() {
            _uiState.value = _uiState.value.copy(
                isBuffering = false,
                layoutTick = _uiState.value.layoutTick + 1
            )
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            attachLoudnessEnhancer(audioSessionId)
        }

        override fun onPlayerError(error: PlaybackException) {
            if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                val p = exoPlayer
                if (p != null) {
                    cancelReconnect()
                    reconnectCount = 0
                    _uiState.value = _uiState.value.copy(
                        isBuffering = true,
                        statusMessage = "Canlı yayına yetişiliyor...",
                        errorMessage = null
                    )
                    p.seekToDefaultPosition()
                    p.prepare()
                    p.play()
                }
                return
            }

            CrashLogger.logPlayerError(
                context = context,
                message = "Yayın hatası (${currentStreamUrl ?: "bilinmiyor"}): ${error.errorCodeName}",
                throwable = error,
                streamUrl = currentStreamUrl,
                errorCode = error.errorCodeName
            )

            val activeUrl = currentStreamUrl
            if (currentForcedHlsMime &&
                !triedProgressiveFallback &&
                error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED &&
                activeUrl != null
            ) {
                triedProgressiveFallback = true
                currentForcedHlsMime = false
                _uiState.value = _uiState.value.copy(
                    isBuffering = true,
                    statusMessage = "Yayın formatı yeniden deneniyor...",
                    errorMessage = null
                )
                prepareStreamSource(
                    url = activeUrl,
                    userAgent = currentUserAgent,
                    referer = currentReferer,
                    startPositionMs = 0L,
                    forceHlsMime = false
                )
                return
            }

            val isContainerError = error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED
            if (!isContainerError && currentSettings.autoReconnect && reconnectCount < maxReconnectAttempts && activeUrl != null) {
                reconnectCount++
                val delayMs = (1200L * reconnectCount).coerceAtMost(4000L)
                _uiState.value = _uiState.value.copy(
                    isBuffering = true,
                    reconnectAttempt = reconnectCount,
                    statusMessage = "Yeniden bağlanılıyor ($reconnectCount/$maxReconnectAttempts)...",
                    errorMessage = null
                )
                scheduleReconnect(delayMs)
            } else if (currentSettings.autoNextOnError) {
                _uiState.value = _uiState.value.copy(
                    isBuffering = false,
                    isPlaying = false,
                    statusMessage = "Yayın açılamadı, sonraki kanala geçiliyor...",
                    errorMessage = null,
                    autoAdvanceNextTrigger = _uiState.value.autoAdvanceNextTrigger + 1
                )
            } else {
                _uiState.value = _uiState.value.copy(
                    isBuffering = false,
                    isPlaying = false,
                    statusMessage = null,
                    errorMessage = "Yayın oynatılamadı: ${error.localizedMessage ?: error.errorCodeName}"
                )
            }
        }
    }

    fun initialize(settings: IpTvSettings) {
        val needsRebuild = exoPlayer == null ||
            currentSettings.bufferPreset != settings.bufferPreset ||
            currentSettings.decoderMode != settings.decoderMode ||
            currentSettings.customUserAgent != settings.customUserAgent ||
            currentSettings.customReferer != settings.customReferer

        currentSettings = settings
        if (!needsRebuild) return

        val prevPos = exoPlayer?.currentPosition ?: 0L
        val wasPlaying = exoPlayer?.playWhenReady ?: true
        releasePlayerOnly()

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                settings.bufferPreset.minBufferMs,
                settings.bufferPreset.maxBufferMs,
                settings.bufferPreset.playBufferMs,
                settings.bufferPreset.rebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(context).apply {
            setEnableDecoderFallback(true)
            when (settings.decoderMode) {
                DecoderMode.AUTO -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
                }
                DecoderMode.HW -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
                    setMediaCodecSelector(HardwareFirstMediaCodecSelector)
                }
                DecoderMode.SW -> {
                    setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER)
                    setMediaCodecSelector(SoftwareFirstMediaCodecSelector)
                }
            }
        }

        val httpDataSourceFactory = buildHttpFactory(
            userAgent = currentUserAgent,
            referer = currentReferer
        )
        val defaultDataSourceFactory = DefaultDataSource.Factory(context, httpDataSourceFactory)

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        exoPlayer = ExoPlayer.Builder(context, renderersFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .setMediaSourceFactory(DefaultMediaSourceFactory(defaultDataSourceFactory, DefaultExtractorsFactory()))
            .build()
            .apply {
                addListener(playerListener)
                playWhenReady = wasPlaying
            }

        currentStreamUrl?.let { url ->
            playStream(url, currentUserAgent, currentReferer, prevPos)
        }
    }

    fun playStream(
        url: String,
        userAgent: String? = null,
        referer: String? = null,
        startPositionMs: Long = 0L
    ) {
        cancelReconnect()
        reconnectCount = 0
        triedProgressiveFallback = false
        currentStreamUrl = url
        currentUserAgent = userAgent
        currentReferer = referer

        if (exoPlayer == null) {
            initialize(currentSettings)
        }

        _uiState.value = _uiState.value.copy(
            isBuffering = true,
            statusMessage = "Yayın hazırlanıyor...",
            errorMessage = null
        )

        prepareStreamSource(
            url = url,
            userAgent = userAgent,
            referer = referer,
            startPositionMs = startPositionMs,
            forceHlsMime = shouldForceHlsMimeType(url)
        )
    }

    private fun prepareStreamSource(
        url: String,
        userAgent: String?,
        referer: String?,
        startPositionMs: Long,
        forceHlsMime: Boolean
    ) {
        val p = exoPlayer ?: return
        currentForcedHlsMime = forceHlsMime

        val uri = Uri.parse(url)
        val mediaItemBuilder = MediaItem.Builder().setUri(uri)
        if (forceHlsMime) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        val mediaItem = mediaItemBuilder.build()
        val scheme = uri.scheme?.lowercase()

        val mediaSource: MediaSource = if (scheme == "rtmp" || scheme == "rtmps") {
            ProgressiveMediaSource.Factory(RtmpDataSource.Factory())
                .createMediaSource(mediaItem)
        } else {
            val httpFactory = buildHttpFactory(
                userAgent = userAgent,
                referer = referer
            )
            val dataSourceFactory = DefaultDataSource.Factory(context, httpFactory)
            DefaultMediaSourceFactory(dataSourceFactory, DefaultExtractorsFactory())
                .createMediaSource(mediaItem)
        }

        p.setMediaSource(mediaSource)
        if (startPositionMs > 0L) {
            p.seekTo(startPositionMs)
        }
        p.prepare()
        p.playWhenReady = true
    }

    fun retryCurrentStream() {
        val url = currentStreamUrl ?: return
        reconnectCount = 0
        playStream(url, currentUserAgent, currentReferer, 0L)
    }

    fun togglePlayPause() {
        val p = exoPlayer ?: return
        if (p.isPlaying) {
            p.pause()
        } else {
            if (p.playbackState == Player.STATE_ENDED) {
                p.seekTo(0)
            }
            p.play()
        }
    }

    fun seekBy(deltaMs: Long) {
        val p = exoPlayer ?: return
        if (p.isCurrentMediaItemLive) return
        val dur = p.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
        val target = (p.currentPosition + deltaMs).coerceIn(0L, dur)
        p.seekTo(target)
    }

    fun seekTo(positionMs: Long) {
        val p = exoPlayer ?: return
        if (!p.isCurrentMediaItemLive) {
            p.seekTo(positionMs.coerceAtLeast(0L))
        }
    }

    fun updatePlaybackProgress() {
        val p = exoPlayer ?: return
        _uiState.value = _uiState.value.copy(
            currentPositionMs = p.currentPosition.coerceAtLeast(0L),
            durationMs = p.duration.takeIf { it != C.TIME_UNSET } ?: 0L,
            isPlaying = p.isPlaying
        )
    }

    fun applyVolumeBoostPercent(percent: Int) {
        currentVolumeBoostPercent = percent.coerceIn(0, 200)
        val enhancer = loudnessEnhancer ?: return
        runCatching {
            if (currentVolumeBoostPercent > 100) {
                val extra = (currentVolumeBoostPercent - 100) / 100f
                val targetGainMb = (extra * 1500f).toInt().coerceIn(0, 1500)
                enhancer.setTargetGain(targetGainMb)
                enhancer.enabled = true
            } else {
                enhancer.setTargetGain(0)
                enhancer.enabled = false
            }
        }
    }

    private fun attachLoudnessEnhancer(audioSessionId: Int) {
        releaseLoudnessEnhancer()
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId <= 0) return
        runCatching {
            loudnessEnhancer = LoudnessEnhancer(audioSessionId)
            applyVolumeBoostPercent(currentVolumeBoostPercent)
        }
    }

    private fun releaseLoudnessEnhancer() {
        runCatching {
            loudnessEnhancer?.enabled = false
            loudnessEnhancer?.release()
        }
        loudnessEnhancer = null
    }

    private fun buildHttpFactory(userAgent: String?, referer: String?): DefaultHttpDataSource.Factory {
        val effectiveUa = userAgent
            ?.takeIf { it.isNotBlank() && !it.startsWith("Tivon/1.0") }
            ?: currentSettings.customUserAgent.takeIf { it.isNotBlank() && !it.startsWith("Tivon/1.0") }
            ?: DEFAULT_BROWSER_USER_AGENT
        val effectiveReferer = referer?.takeIf { it.isNotBlank() }
            ?: currentSettings.customReferer.takeIf { it.isNotBlank() }

        return DefaultHttpDataSource.Factory().apply {
            setAllowCrossProtocolRedirects(true)
            setConnectTimeoutMs(15_000)
            setReadTimeoutMs(25_000)
            setUserAgent(effectiveUa)

            val headers = LinkedHashMap<String, String>()
            headers["User-Agent"] = effectiveUa
            if (!effectiveReferer.isNullOrBlank()) {
                headers["Referer"] = effectiveReferer
            }
            setDefaultRequestProperties(headers)
        }
    }

    private fun scheduleReconnect(delayMs: Long) {
        cancelReconnect()
        val runnable = Runnable {
            val p = exoPlayer ?: return@Runnable
            p.prepare()
            p.playWhenReady = true
        }
        reconnectRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun cancelReconnect() {
        reconnectRunnable?.let { mainHandler.removeCallbacks(it) }
        reconnectRunnable = null
    }

    private fun releasePlayerOnly() {
        cancelReconnect()
        releaseLoudnessEnhancer()
        exoPlayer?.removeListener(playerListener)
        exoPlayer?.release()
        exoPlayer = null
    }

    fun release() {
        releasePlayerOnly()
    }

    private object SoftwareFirstMediaCodecSelector : MediaCodecSelector {
        override fun getDecoderInfos(
            mimeType: String,
            requiresSecureDecoder: Boolean,
            requiresTunnelingDecoder: Boolean
        ): MutableList<MediaCodecInfo> {
            val defaultList = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            return defaultList.sortedBy { info ->
                if (isSoftwareCodec(info)) 0 else 1
            }.toMutableList()
        }
    }

    private object HardwareFirstMediaCodecSelector : MediaCodecSelector {
        override fun getDecoderInfos(
            mimeType: String,
            requiresSecureDecoder: Boolean,
            requiresTunnelingDecoder: Boolean
        ): MutableList<MediaCodecInfo> {
            val defaultList = MediaCodecSelector.DEFAULT.getDecoderInfos(
                mimeType,
                requiresSecureDecoder,
                requiresTunnelingDecoder
            )
            return defaultList.sortedBy { info ->
                if (isSoftwareCodec(info)) 1 else 0
            }.toMutableList()
        }
    }

    companion object {
        const val DEFAULT_BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

        private val DIRECT_MEDIA_EXTENSIONS = setOf(
            "mp4", "mkv", "avi", "mov", "flv", "webm", "wmv", "m4v", "3gp",
            "mp3", "aac", "ogg", "flac", "wav", "m4a",
            "ts", "mts", "m2ts", "mpd"
        )

        fun shouldForceHlsMimeType(url: String): Boolean {
            val trimmed = url.trim()
            if (trimmed.isEmpty()) return false
            val schemeEnd = trimmed.indexOf("://")
            if (schemeEnd <= 0) return false
            val scheme = trimmed.substring(0, schemeEnd).lowercase()
            if (scheme != "http" && scheme != "https") return false

            val lowerUrl = trimmed.lowercase()
            if (lowerUrl.contains("m3u8")) return true

            val afterScheme = trimmed.substring(schemeEnd + 3)
            val pathStart = afterScheme.indexOf('/')
            val rawPath = if (pathStart >= 0) {
                afterScheme.substring(pathStart).substringBefore('?').substringBefore('#')
            } else {
                ""
            }
            val lastSegment = rawPath.substringAfterLast('/', "").lowercase()
            val ext = if ('.' in lastSegment) lastSegment.substringAfterLast('.', "") else ""
            return ext !in DIRECT_MEDIA_EXTENSIONS
        }

        private fun isSoftwareCodec(info: MediaCodecInfo): Boolean {
            val name = info.name.lowercase()
            return name.startsWith("c2.android.") ||
                name.startsWith("omx.google.") ||
                name.contains(".sw.") ||
                info.softwareOnly
        }
    }
}
