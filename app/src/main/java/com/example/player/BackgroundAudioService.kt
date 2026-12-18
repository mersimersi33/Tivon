package com.example.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.Uri
import android.os.Build
import androidx.annotation.OptIn
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.rtmp.RtmpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class BackgroundAudioState(
    val isActive: Boolean = false,
    val title: String = "",
    val streamUrl: String = "",
    val isPlaying: Boolean = false
)

@OptIn(UnstableApi::class)
class BackgroundAudioService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var mediaSession: MediaSession? = null
    private var currentTitle: String = "Tivon Arka Plan Sesi"
    private var currentUrl: String? = null
    private var currentUserAgent: String? = null
    private var currentReferer: String? = null
    private var currentForcedHlsMime: Boolean = false
    private var triedProgressiveFallback: Boolean = false

    override fun onCreate() {
        ensureForegroundStarted()
        super.onCreate()
        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val exo = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
            .apply {
                trackSelectionParameters = trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, true)
                    .build()
                addListener(object : Player.Listener {
                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _state.value = _state.value.copy(isPlaying = isPlaying)
                        if (_state.value.isActive) {
                            ensureForegroundStarted(
                                title = _state.value.title,
                                isPlaying = isPlaying
                            )
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                            seekToDefaultPosition()
                            prepare()
                            play()
                            return
                        }
                        val activeUrl = currentUrl
                        if (currentForcedHlsMime &&
                            !triedProgressiveFallback &&
                            error.errorCode == PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED &&
                            activeUrl != null
                        ) {
                            triedProgressiveFallback = true
                            startAudioStream(
                                title = currentTitle,
                                url = activeUrl,
                                userAgent = currentUserAgent,
                                referer = currentReferer,
                                forceHlsMime = false
                            )
                        }
                    }
                })
            }

        player = exo

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession.Builder(this, exo)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val incomingTitle = intent?.getStringExtra(EXTRA_TITLE)
        ensureForegroundStarted(
            title = incomingTitle,
            isPlaying = intent?.action == ACTION_PLAY_BACKGROUND
        )

        when (intent?.action) {
            ACTION_PLAY_BACKGROUND -> {
                val url = intent.getStringExtra(EXTRA_URL).orEmpty()
                val title = incomingTitle.orEmpty().ifBlank { "Tivon Arka Plan Sesi" }
                val userAgent = intent.getStringExtra(EXTRA_USER_AGENT)
                val referer = intent.getStringExtra(EXTRA_REFERER)
                if (url.isNotBlank()) {
                    ensureForegroundStarted(title = title, isPlaying = true)
                    startAudioStream(title, url, userAgent, referer)
                } else {
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }
            }
            ACTION_STOP_BACKGROUND -> {
                player?.stop()
                _state.value = BackgroundAudioState()
                stopForegroundAndSelf()
                return START_NOT_STICKY
            }
            null -> {
                val currentPlayer = player
                if (currentPlayer == null || currentPlayer.mediaItemCount == 0) {
                    stopForegroundAndSelf()
                    return START_NOT_STICKY
                }
            }
        }
        return super.onStartCommand(intent, flags, startId)
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        if (_state.value.isActive || startInForegroundRequired) {
            ensureForegroundStarted(
                title = _state.value.title,
                isPlaying = player?.isPlaying == true || _state.value.isPlaying
            )
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Tivon Arka Plan Sesi",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Tivon arka planda ses oynatma bildirimi"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun ensureForegroundStarted(
        title: String? = null,
        isPlaying: Boolean = _state.value.isPlaying
    ) {
        ensureNotificationChannel()
        val displayTitle = title?.takeIf { it.isNotBlank() }
            ?: _state.value.title.takeIf { it.isNotBlank() }
            ?: "Tivon Arka Plan Sesi"
        val contentText = if (isPlaying) {
            "Arka planda ses oynatılıyor"
        } else {
            "Arka plan ses oynatıcısı hazırlanıyor..."
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, BackgroundAudioService::class.java).apply {
            action = ACTION_STOP_BACKGROUND
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(displayTitle)
            .setContentText(contentText)
            .setContentIntent(contentPendingIntent)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "Durdur", stopPendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun stopForegroundAndSelf() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        stopSelf()
    }

    private fun startAudioStream(
        title: String,
        url: String,
        userAgent: String?,
        referer: String?,
        forceHlsMime: Boolean = IpTvPlayerEngine.shouldForceHlsMimeType(url)
    ) {
        val exo = player ?: return
        if (forceHlsMime) {
            triedProgressiveFallback = false
        }
        currentTitle = title
        currentUrl = url
        currentUserAgent = userAgent
        currentReferer = referer
        currentForcedHlsMime = forceHlsMime

        val uri = Uri.parse(url)
        val mediaItemBuilder = MediaItem.Builder()
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist("Tivon • Arka Plan Dinleme")
                    .build()
            )
        if (forceHlsMime) {
            mediaItemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        val mediaItem = mediaItemBuilder.build()

        val mediaSource = if (uri.scheme.equals("rtmp", ignoreCase = true) ||
            uri.scheme.equals("rtmps", ignoreCase = true)
        ) {
            ProgressiveMediaSource.Factory(RtmpDataSource.Factory()).createMediaSource(mediaItem)
        } else {
            val effectiveUa = userAgent
                ?.takeIf { it.isNotBlank() && !it.startsWith("Tivon/1.0") }
                ?: IpTvPlayerEngine.DEFAULT_BROWSER_USER_AGENT
            val httpFactory = DefaultHttpDataSource.Factory().apply {
                setAllowCrossProtocolRedirects(true)
                setConnectTimeoutMs(15_000)
                setReadTimeoutMs(25_000)
                setUserAgent(effectiveUa)
                val headers = LinkedHashMap<String, String>()
                headers["User-Agent"] = effectiveUa
                if (!referer.isNullOrBlank()) {
                    headers["Referer"] = referer
                }
                setDefaultRequestProperties(headers)
            }
            DefaultMediaSourceFactory(
                DefaultDataSource.Factory(this, httpFactory),
                DefaultExtractorsFactory()
            ).createMediaSource(mediaItem)
        }

        exo.setMediaSource(mediaSource)
        exo.prepare()
        exo.playWhenReady = true
        _state.value = BackgroundAudioState(
            isActive = true,
            title = title,
            streamUrl = url,
            isPlaying = true
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) {
            stopForegroundAndSelf()
        }
    }

    override fun onDestroy() {
        _state.value = BackgroundAudioState()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            stopForeground(STOP_FOREGROUND_REMOVE)
        } else {
            @Suppress("DEPRECATION")
            stopForeground(true)
        }
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        player = null
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "tivon_background_audio_channel"
        private const val NOTIFICATION_ID = 7002

        const val ACTION_PLAY_BACKGROUND = "com.example.player.PLAY_BACKGROUND"
        const val ACTION_STOP_BACKGROUND = "com.example.player.STOP_BACKGROUND"
        const val EXTRA_URL = "extra_url"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_USER_AGENT = "extra_ua"
        const val EXTRA_REFERER = "extra_ref"

        private val _state = MutableStateFlow(BackgroundAudioState())
        val state: StateFlow<BackgroundAudioState> = _state.asStateFlow()

        fun startBackgroundAudio(
            context: Context,
            title: String,
            streamUrl: String,
            userAgent: String? = null,
            referer: String? = null
        ) {
            val intent = Intent(context, BackgroundAudioService::class.java).apply {
                action = ACTION_PLAY_BACKGROUND
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_URL, streamUrl)
                putExtra(EXTRA_USER_AGENT, userAgent)
                putExtra(EXTRA_REFERER, referer)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stopBackgroundAudio(context: Context) {
            if (!_state.value.isActive) {
                context.stopService(Intent(context, BackgroundAudioService::class.java))
                return
            }
            val intent = Intent(context, BackgroundAudioService::class.java).apply {
                action = ACTION_STOP_BACKGROUND
            }
            runCatching { context.startService(intent) }
                .onFailure { ContextCompat.startForegroundService(context, intent) }
        }
    }
}
