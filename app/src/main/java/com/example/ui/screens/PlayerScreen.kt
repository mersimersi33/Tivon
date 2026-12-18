package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.media.projection.MediaProjectionManager
import android.os.Build
import android.util.Rational
import android.view.LayoutInflater
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ChannelEntity
import com.example.data.local.ChannelEpgStatus
import com.example.data.preferences.IpTvSettings
import com.example.data.preferences.RotationButtonPosition
import com.example.player.BackgroundAudioService
import com.example.player.ExternalPlayerHelper
import com.example.player.IpTvPlayerEngine
import com.example.recording.ScreenRecordService
import com.example.stalker.StalkerPortalClient
import com.example.ui.components.ExternalPlayerPickerDialog
import com.example.ui.components.tvFocusBorder
import com.example.ui.theme.AppIcons
import com.example.ui.theme.BoostOrange
import com.example.ui.theme.LiveRed
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

enum class VideoAspectMode(
    val label: String,
    val resizeMode: Int,
    val fixedRatio: Float?
) {
    FIT("Sığdır (Orijinal)", AspectRatioFrameLayout.RESIZE_MODE_FIT, null),
    FILL("Tam Ekran (Uzat)", AspectRatioFrameLayout.RESIZE_MODE_FILL, null),
    ZOOM("Yakınlaştır (Kırp)", AspectRatioFrameLayout.RESIZE_MODE_ZOOM, null),
    RATIO_16_9("16:9 Geniş Ekran", AspectRatioFrameLayout.RESIZE_MODE_FILL, 16f / 9f),
    RATIO_4_3("4:3 Klasik", AspectRatioFrameLayout.RESIZE_MODE_FILL, 4f / 3f),
    RATIO_21_9("21:9 Sinema", AspectRatioFrameLayout.RESIZE_MODE_FILL, 21f / 9f);

    fun next(): VideoAspectMode {
        val all = entries
        return all[(ordinal + 1) % all.size]
    }

    @Composable
    fun iconVector() = when (this) {
        FIT -> AppIcons.fitScreen
        FILL -> AppIcons.fullscreen
        ZOOM -> AppIcons.zoomOutMap
        RATIO_16_9 -> AppIcons.crop169
        RATIO_4_3 -> AppIcons.crop32
        RATIO_21_9 -> AppIcons.cropLandscape
    }
}

@OptIn(UnstableApi::class)
@Composable
fun PlayerScreen(
    initialTitle: String,
    initialUrl: String,
    channelList: List<ChannelEntity>,
    initialChannelIndex: Int,
    epgMap: Map<Long, ChannelEpgStatus>,
    settings: IpTvSettings,
    isInPipMode: Boolean,
    onCycleDecoderMode: () -> Unit,
    onOpenEpgForChannel: (ChannelEntity) -> Unit,
    onSaveDefaultExternalPlayer: (String) -> Unit,
    onAddCustomExternalPlayer: (String) -> Unit = {},
    onResolveStreamUrl: suspend (ChannelEntity) -> String = { it.streamUrl },
    onStreamStarted: (title: String, url: String, channel: ChannelEntity?) -> Unit = { _, _, _ -> },
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val palette = TivonTheme.colors
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }
    val projectionManager = remember(context) {
        context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as MediaProjectionManager
    }

    val engine = remember(context) { IpTvPlayerEngine(context) }
    val playerUiState by engine.uiState.collectAsStateWithLifecycle()
    val recordingState by ScreenRecordService.recordingState.collectAsStateWithLifecycle()

    var currentIndex by remember(initialChannelIndex) {
        mutableIntStateOf(initialChannelIndex.coerceAtLeast(0))
    }

    val activeChannel: ChannelEntity? = channelList.getOrNull(currentIndex)
    val activeTitle = activeChannel?.name ?: initialTitle
    val activeUrl = activeChannel?.streamUrl ?: initialUrl
    val activeEpg = activeChannel?.let { epgMap[it.id] }
    val coroutineScope = rememberCoroutineScope()
    var resolvedStreamUrl by remember(activeUrl) {
        mutableStateOf(
            if (StalkerPortalClient.isStalkerStreamRef(activeUrl)) {
                StalkerPortalClient.extractFallbackUrl(activeUrl)
            } else {
                activeUrl
            }
        )
    }

    var controlsVisible by remember { mutableStateOf(true) }
    var lastInteractionTick by remember { mutableIntStateOf(0) }
    var aspectMode by remember { mutableStateOf(VideoAspectMode.FIT) }
    var showAspectBadge by remember { mutableStateOf(false) }
    var aspectChangeTick by remember { mutableIntStateOf(0) }
    var showExternalDialog by remember { mutableStateOf(false) }

    // Brightness & Volume (%0-200) states with subtle far-left / far-right edge indicators (NO center popups)
    var brightnessFraction by remember {
        mutableFloatStateOf(
            activity.window.attributes.screenBrightness.takeIf { it in 0.01f..1f } ?: 0.55f
        )
    }
    val maxStreamVol = remember { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
    var volumePercentFloat by remember {
        mutableFloatStateOf(
            (audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxStreamVol.toFloat()) * 100f
        )
    }
    var showBrightnessEdgeIndicator by remember { mutableStateOf(false) }
    var brightnessChangeTick by remember { mutableIntStateOf(0) }
    var showVolumeEdgeIndicator by remember { mutableStateOf(false) }
    var volumeChangeTick by remember { mutableIntStateOf(0) }

    var channelSwitchBanner by remember { mutableStateOf<String?>(null) }
    val carouselListState = rememberLazyListState()

    val screenCaptureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            ScreenRecordService.startRecording(
                context = context,
                resultCode = result.resultCode,
                data = result.data!!,
                titleHint = activeTitle
            )
        } else {
            Toast.makeText(context, "Ekran kaydı izni verilmedi.", Toast.LENGTH_SHORT).show()
        }
    }

    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    fun registerInteraction() {
        lastInteractionTick++
    }

    fun toggleScreenOrientation() {
        registerInteraction()
        val currentlyLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        activity.requestedOrientation = if (currentlyLandscape) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    val bgAudioNotifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val streamForAudio = resolvedStreamUrl.ifBlank { StalkerPortalClient.extractFallbackUrl(activeUrl) }
            BackgroundAudioService.startBackgroundAudio(
                context = context,
                title = activeTitle,
                streamUrl = streamForAudio,
                userAgent = activeChannel?.userAgent ?: settings.customUserAgent,
                referer = activeChannel?.referer ?: settings.customReferer
            )
            Toast.makeText(context, "Arka planda ses oynatılıyor", Toast.LENGTH_SHORT).show()
            onBack()
        } else {
            Toast.makeText(
                context,
                "Arka planda oynatma bildirimi için bildirim izni gerekli.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    fun startBackgroundAudioFlow() {
        registerInteraction()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            bgAudioNotifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            val streamForAudio = resolvedStreamUrl.ifBlank { StalkerPortalClient.extractFallbackUrl(activeUrl) }
            BackgroundAudioService.startBackgroundAudio(
                context = context,
                title = activeTitle,
                streamUrl = streamForAudio,
                userAgent = activeChannel?.userAgent ?: settings.customUserAgent,
                referer = activeChannel?.referer ?: settings.customReferer
            )
            Toast.makeText(context, "Arka planda ses oynatılıyor", Toast.LENGTH_SHORT).show()
            onBack()
        }
    }

    fun startRecordingFlow() {
        registerInteraction()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
        } else {
            screenCaptureLauncher.launch(projectionManager.createScreenCaptureIntent())
        }
    }

    fun switchChannelTo(index: Int, showBanner: Boolean) {
        if (channelList.isEmpty()) return
        val bounded = (index + channelList.size) % channelList.size
        currentIndex = bounded
        registerInteraction()
        if (showBanner) {
            channelSwitchBanner = channelList[bounded].name
        }
    }

    fun switchChannel(delta: Int) {
        if (channelList.size <= 1) return
        switchChannelTo(currentIndex + delta, showBanner = !controlsVisible)
    }

    BackHandler {
        onBack()
    }

    LaunchedEffect(Unit) {
        BackgroundAudioService.stopBackgroundAudio(context)
    }

    DisposableEffect(settings.keepScreenOn) {
        if (settings.keepScreenOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
        DisposableEffect(settings.pipEnabled, settings.compactPipMode) {
            val onLeave = Runnable {
                if (settings.pipEnabled) {
                    runCatching {
                        val builder = PictureInPictureParams.Builder()
                        if (settings.compactPipMode) {
                            builder.setAspectRatio(Rational(235, 100))
                        }
                        activity.enterPictureInPictureMode(builder.build())
                    }
                }
            }
            activity.addOnUserLeaveHintListener(onLeave)
            onDispose {
                activity.removeOnUserLeaveHintListener(onLeave)
            }
        }
    }

    LaunchedEffect(settings) {
        engine.initialize(settings)
    }

    LaunchedEffect(activeUrl) {
        onStreamStarted(activeTitle, activeUrl, activeChannel)
        val playTarget = if (activeChannel != null && StalkerPortalClient.isStalkerStreamRef(activeUrl)) {
            onResolveStreamUrl(activeChannel)
        } else {
            activeUrl
        }
        resolvedStreamUrl = playTarget
        engine.playStream(
            url = playTarget,
            userAgent = activeChannel?.userAgent,
            referer = activeChannel?.referer
        )
    }

    LaunchedEffect(currentIndex, controlsVisible, channelList.size) {
        if (controlsVisible && channelList.isNotEmpty() && currentIndex in channelList.indices) {
            carouselListState.animateScrollToItem(currentIndex)
        }
    }

    LaunchedEffect(playerUiState.autoAdvanceNextTrigger) {
        if (playerUiState.autoAdvanceNextTrigger > 0 && channelList.size > 1) {
            delay(800L)
            switchChannel(+1)
        }
    }

    LaunchedEffect(controlsVisible, playerUiState.isPlaying, settings.controlsTimeoutSec, lastInteractionTick) {
        if (controlsVisible && playerUiState.isPlaying && !isInPipMode) {
            delay(settings.controlsTimeoutSec * 1000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(brightnessChangeTick) {
        if (brightnessChangeTick > 0) {
            showBrightnessEdgeIndicator = true
            delay(1250L)
            showBrightnessEdgeIndicator = false
        }
    }

    LaunchedEffect(volumeChangeTick) {
        if (volumeChangeTick > 0) {
            showVolumeEdgeIndicator = true
            delay(1250L)
            showVolumeEdgeIndicator = false
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            engine.updatePlaybackProgress()
            delay(1000L)
        }
    }

    LaunchedEffect(channelSwitchBanner) {
        if (channelSwitchBanner != null) {
            delay(1600L)
            channelSwitchBanner = null
        }
    }

    LaunchedEffect(aspectChangeTick) {
        if (aspectChangeTick > 0) {
            showAspectBadge = true
            delay(1100L)
            showAspectBadge = false
        }
    }

    LaunchedEffect(recordingState.lastCompletedPath) {
        val saved = recordingState.lastCompletedPath
        if (saved != null) {
            Toast.makeText(context, "Kayıt kaydedildi: ${saved.substringAfterLast('/')}", Toast.LENGTH_LONG).show()
            ScreenRecordService.clearMessages()
        }
    }

    LaunchedEffect(recordingState.errorMessage) {
        val err = recordingState.errorMessage
        if (err != null) {
            Toast.makeText(context, err, Toast.LENGTH_LONG).show()
            ScreenRecordService.clearMessages()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            engine.release()
        }
    }

    fun buildPipParams(coords: androidx.compose.ui.layout.LayoutCoordinates? = null): PictureInPictureParams {
        val builder = PictureInPictureParams.Builder()
        if (settings.compactPipMode) {
            builder.setAspectRatio(Rational(235, 100))
        } else {
            val p = engine.player
            if (p != null && p.videoSize != VideoSize.UNKNOWN && p.videoSize.width > 0 && p.videoSize.height > 0) {
                val ratio = (p.videoSize.width.toFloat() / p.videoSize.height.toFloat()).coerceIn(0.45f, 2.35f)
                builder.setAspectRatio(Rational((ratio * 100).toInt(), 100))
            } else {
                builder.setAspectRatio(Rational(16, 9))
            }
        }
        if (coords != null) {
            val bounds = coords.boundsInWindow()
            val rect = android.graphics.Rect(
                bounds.left.toInt(),
                bounds.top.toInt(),
                bounds.right.toInt(),
                bounds.bottom.toInt()
            )
            if (!rect.isEmpty) {
                builder.setSourceRectHint(rect)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder.setAutoEnterEnabled(settings.pipEnabled)
        }
        return builder.build()
    }

    fun enterPipManually() {
        registerInteraction()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            runCatching {
                activity.enterPictureInPictureMode(buildPipParams(null))
            }
        }
    }

    val pipModifier = Modifier.onGloballyPositioned { coords ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { activity.setPictureInPictureParams(buildPipParams(coords)) }
        }
    }

    Box(
        modifier = pipModifier
            .fillMaxSize()
            .background(PureBlack)
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.type == KeyEventType.KeyDown) {
                    registerInteraction()
                    when (keyEvent.key) {
                        Key.DirectionCenter, Key.Enter -> {
                            if (!controlsVisible) {
                                controlsVisible = true
                                true
                            } else {
                                false
                            }
                        }
                        Key.DirectionLeft -> {
                            if (!controlsVisible && channelList.size > 1) {
                                switchChannel(-1)
                                true
                            } else {
                                controlsVisible = true
                                false
                            }
                        }
                        Key.DirectionRight -> {
                            if (!controlsVisible && channelList.size > 1) {
                                switchChannel(+1)
                                true
                            } else {
                                controlsVisible = true
                                false
                            }
                        }
                        Key.DirectionUp, Key.DirectionDown -> {
                            controlsVisible = true
                            false
                        }
                        Key.MediaPlayPause -> {
                            engine.togglePlayPause()
                            true
                        }
                        Key.ChannelUp -> {
                            switchChannel(+1)
                            true
                        }
                        Key.ChannelDown -> {
                            switchChannel(-1)
                            true
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        // TextureView-backed PlayerView (eliminates first-frame black screen in Compose)
        AndroidView(
            factory = { ctx ->
                (LayoutInflater.from(ctx).inflate(R.layout.iptv_player_view, null, false) as PlayerView).apply {
                    player = engine.player
                }
            },
            update = { view ->
                if (view.player !== engine.player) {
                    view.player = engine.player
                }
                if (view.resizeMode != aspectMode.resizeMode) {
                    view.resizeMode = aspectMode.resizeMode
                }
                val contentFrame = view.findViewById<AspectRatioFrameLayout>(
                    androidx.media3.ui.R.id.exo_content_frame
                )
                if (contentFrame != null) {
                    val fixed = aspectMode.fixedRatio
                    if (fixed != null) {
                        contentFrame.setAspectRatio(fixed)
                    } else {
                        val vs = engine.player?.videoSize
                        if (vs != null && vs.width > 0 && vs.height > 0) {
                            val natural = (vs.width.toFloat() * vs.pixelWidthHeightRatio) / vs.height.toFloat()
                            if (natural > 0f) {
                                contentFrame.setAspectRatio(natural)
                            }
                        }
                    }
                }
                if (playerUiState.layoutTick > 0) {
                    view.requestLayout()
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Video touch surface: left vertical drag brightness, right vertical drag volume (0-200%), horizontal swipe channel switch
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(settings.touchGesturesEnabled, settings.swipeChannelSwitchEnabled, channelList.size) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            if (controlsVisible) registerInteraction()
                        },
                        onDoubleTap = { offset ->
                            registerInteraction()
                            if (!playerUiState.isLive) {
                                if (offset.x < size.width / 2f) {
                                    engine.seekBy(-10_000L)
                                } else {
                                    engine.seekBy(10_000L)
                                }
                            } else {
                                engine.togglePlayPause()
                            }
                        }
                    )
                }
                .pointerInput(settings.touchGesturesEnabled, settings.swipeChannelSwitchEnabled, channelList.size) {
                    var totalDragX = 0f
                    var totalDragY = 0f
                    var gestureMode = 0
                    var startX = 0f

                    detectDragGestures(
                        onDragStart = { startOffset ->
                            totalDragX = 0f
                            totalDragY = 0f
                            gestureMode = 0
                            startX = startOffset.x
                        },
                        onDragEnd = {
                            if (gestureMode == 1 && settings.swipeChannelSwitchEnabled && channelList.size > 1) {
                                if (totalDragX < -90f) {
                                    switchChannel(+1)
                                } else if (totalDragX > 90f) {
                                    switchChannel(-1)
                                }
                            }
                            gestureMode = 0
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            totalDragX += dragAmount.x
                            totalDragY += dragAmount.y

                            if (gestureMode == 0) {
                                if (abs(totalDragX) > 22f && abs(totalDragX) > abs(totalDragY)) {
                                    gestureMode = 1
                                } else if (abs(totalDragY) > 22f && settings.touchGesturesEnabled) {
                                    gestureMode = if (startX < size.width / 2f) 2 else 3
                                }
                            }

                            when (gestureMode) {
                                // Left vertical drag -> brightness + far-left numeric indicator
                                2 -> {
                                    val delta = -dragAmount.y / (size.height * 0.65f)
                                    brightnessFraction = (brightnessFraction + delta).coerceIn(0.01f, 1.0f)
                                    val lp = activity.window.attributes
                                    lp.screenBrightness = brightnessFraction
                                    activity.window.attributes = lp
                                    brightnessChangeTick++
                                }
                                // Right vertical drag -> volume (0%-200%) + far-right numeric indicator
                                3 -> {
                                    val deltaPercent = (-dragAmount.y / (size.height * 0.65f)) * 200f
                                    val next = (volumePercentFloat + deltaPercent).coerceIn(0f, 200f)
                                    volumePercentFloat = next

                                    val streamFraction = (next / 100f).coerceIn(0f, 1f)
                                    val targetVol = (streamFraction * maxStreamVol).toInt().coerceIn(0, maxStreamVol)
                                    audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    engine.applyVolumeBoostPercent(next.toInt())
                                    volumeChangeTick++
                                }
                            }
                        }
                    )
                }
        )

        // Far-Left Edge Brightness Numeric Indicator (no center popup box)
        AnimatedVisibility(
            visible = showBrightnessEdgeIndicator && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(start = 16.dp)
                .testTag("player_left_brightness_indicator")
        ) {
            val brightnessNum = (brightnessFraction * 100).toInt().coerceIn(1, 100)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(PureBlack.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = AppIcons.wbSunny,
                    contentDescription = "Parlaklık",
                    tint = palette.primary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "$brightnessNum",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = palette.primary
                )
            }
        }

        // Far-Right Edge Volume Numeric Indicator (no center popup box; 0 muted, 1-100 normal, 101-200 boost)
        AnimatedVisibility(
            visible = showVolumeEdgeIndicator && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 16.dp)
                .testTag("player_right_volume_indicator")
        ) {
            val volNum = volumePercentFloat.toInt().coerceIn(0, 200)
            val volIcon = when {
                volNum == 0 -> AppIcons.volumeOff
                volNum > 100 -> AppIcons.graphicEq
                else -> AppIcons.volumeUp
            }
            val volColor = if (volNum > 100) BoostOrange else palette.primary
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(PureBlack.copy(alpha = 0.55f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = volIcon,
                    contentDescription = "Ses",
                    tint = volColor,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "$volNum",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = volColor
                )
            }
        }

        // Buffering / Reconnecting Center Indicator
        if (playerUiState.isBuffering || playerUiState.statusMessage != null) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                CircularProgressIndicator(color = palette.primary, strokeWidth = 3.dp)
                playerUiState.statusMessage?.let { msg ->
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = PureBlack.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, palette.surfaceBorder)
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // Error Banner (shown when autoNextOnError is off or single media failed)
        playerUiState.errorMessage?.let { err ->
            if (!isInPipMode) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = palette.surfaceElevated.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, LiveRed),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = palette.primary,
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusBorder(CircleShape)
                                    .clickable { engine.retryCurrentStream() }
                                    .testTag("player_error_retry_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = AppIcons.refresh,
                                        contentDescription = "Tekrar Dene",
                                        tint = PureBlack,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = palette.container,
                                border = BorderStroke(1.dp, palette.primary),
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusBorder(CircleShape)
                                    .clickable { showExternalDialog = true }
                                    .testTag("player_error_external_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = AppIcons.openInNew,
                                        contentDescription = "Harici Oynatıcı",
                                        tint = palette.primary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Brief icon-only aspect ratio indicator when user cycles screen size
        AnimatedVisibility(
            visible = showAspectBadge && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp)
                .testTag("player_aspect_banner")
        ) {
            Surface(
                shape = CircleShape,
                color = PureBlack.copy(alpha = 0.8f),
                border = BorderStroke(1.dp, palette.primary)
            ) {
                Box(modifier = Modifier.padding(10.dp), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = aspectMode.iconVector(),
                        contentDescription = aspectMode.label,
                        tint = palette.primary,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // Brief minimal channel switch banner only when overlay is hidden
        AnimatedVisibility(
            visible = channelSwitchBanner != null && !controlsVisible && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = PureBlack.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, palette.primary)
            ) {
                Text(
                    text = channelSwitchBanner.orEmpty(),
                    style = MaterialTheme.typography.titleSmall,
                    color = palette.primary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                )
            }
        }

        // Player Overlay Controls (Hidden in PiP)
        AnimatedVisibility(
            visible = controlsVisible && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                // Top Bar: ICON-ONLY (No channel name, no info text)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(PureBlack.copy(alpha = 0.88f), Color.Transparent)
                            )
                        )
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .tvFocusBorder(CircleShape)
                            .testTag("player_back_button")
                    ) {
                        Icon(
                            imageVector = AppIcons.arrowBack,
                            contentDescription = "Geri",
                            tint = palette.primary
                        )
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // 1. Screen Recorder Icon (highlighted distinctly when active)
                        IconButton(
                            onClick = {
                                if (recordingState.isRecording) {
                                    registerInteraction()
                                    ScreenRecordService.stopRecording(context)
                                } else {
                                    startRecordingFlow()
                                }
                            },
                            modifier = Modifier
                                .tvFocusBorder(CircleShape)
                                .then(
                                    if (recordingState.isRecording) {
                                        Modifier
                                            .background(LiveRed.copy(alpha = 0.24f), CircleShape)
                                            .border(1.5.dp, LiveRed, CircleShape)
                                    } else Modifier
                                )
                                .testTag("player_record_button")
                        ) {
                            Icon(
                                imageVector = if (recordingState.isRecording) AppIcons.stopRecording else AppIcons.screenRecorder,
                                contentDescription = if (recordingState.isRecording) "Ekran Kaydını Durdur" else "Ekran Kaydı",
                                tint = if (recordingState.isRecording) LiveRed else palette.primary
                            )
                        }

                        // Optional Screen Orientation Rotate Button in Top Bar
                        if (settings.rotationButtonPosition == RotationButtonPosition.TOP_BAR) {
                            IconButton(
                                onClick = { toggleScreenOrientation() },
                                modifier = Modifier
                                    .tvFocusBorder(CircleShape)
                                    .testTag("player_rotate_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.screenRotation,
                                    contentDescription = "Ekran Yönünü Değiştir",
                                    tint = palette.primary
                                )
                            }
                        }

                        // 2. Decoder Mode Icon (OTO / HW / SW)
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .tvFocusBorder(RoundedCornerShape(6.dp))
                                .clickable {
                                    registerInteraction()
                                    onCycleDecoderMode()
                                }
                                .testTag("player_decoder_button")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = palette.container,
                                border = BorderStroke(1.dp, palette.primary)
                            ) {
                                Text(
                                    text = settings.decoderMode.badge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.primary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 5.dp)
                                )
                            }
                        }

                        // 3. Background Audio Icon (Headphones)
                        IconButton(
                            onClick = { startBackgroundAudioFlow() },
                            modifier = Modifier
                                .tvFocusBorder(CircleShape)
                                .testTag("player_background_audio_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.headphones,
                                contentDescription = "Arka Planda Oynat",
                                tint = palette.primary
                            )
                        }

                        // 4. Mini Screen (PiP) Icon
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && settings.pipEnabled) {
                            IconButton(
                                onClick = { enterPipManually() },
                                modifier = Modifier
                                    .tvFocusBorder(CircleShape)
                                    .testTag("player_pip_button")
                            ) {
                                Icon(
                                    imageVector = AppIcons.pip,
                                    contentDescription = "Mini Ekran (PiP)",
                                    tint = palette.primary
                                )
                            }
                        }

                        // 5. External Player Icon
                        IconButton(
                            onClick = {
                                registerInteraction()
                                if (settings.externalPlayerPackage != IpTvSettings.EXTERNAL_PLAYER_ASK) {
                                    coroutineScope.launch {
                                        val finalUrl = if (activeChannel != null && StalkerPortalClient.isStalkerStreamRef(activeUrl)) {
                                            onResolveStreamUrl(activeChannel)
                                        } else {
                                            resolvedStreamUrl.ifBlank { activeUrl }
                                        }
                                        ExternalPlayerHelper.openInExternalPlayer(
                                            context,
                                            finalUrl,
                                            activeTitle,
                                            settings.externalPlayerPackage
                                        )
                                    }
                                } else {
                                    showExternalDialog = true
                                }
                            },
                            modifier = Modifier
                                .tvFocusBorder(CircleShape)
                                .testTag("player_external_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.openInNew,
                                contentDescription = "Harici Oynatıcıda Aç",
                                tint = palette.primary
                            )
                        }

                        // 6. Share Stream Link Icon
                        IconButton(
                            onClick = {
                                registerInteraction()
                                coroutineScope.launch {
                                    val finalUrl = if (activeChannel != null && StalkerPortalClient.isStalkerStreamRef(activeUrl)) {
                                        onResolveStreamUrl(activeChannel)
                                    } else {
                                        resolvedStreamUrl.ifBlank { activeUrl }
                                    }
                                    ExternalPlayerHelper.shareStreamLink(context, activeTitle, finalUrl)
                                }
                            },
                            modifier = Modifier
                                .tvFocusBorder(CircleShape)
                                .testTag("player_share_link_button")
                        ) {
                            Icon(
                                imageVector = AppIcons.share,
                                contentDescription = "Yayın Linkini Paylaş",
                                tint = palette.primary
                            )
                        }
                    }
                }

                // Bottom Overlay: Seekbar + Bottom-Center Transport Controls + Horizontal Category Channel Carousel
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, PureBlack.copy(alpha = 0.94f))
                            )
                        )
                        .navigationBarsPadding()
                        .padding(top = 14.dp, bottom = 10.dp)
                ) {
                    if (!playerUiState.isLive && playerUiState.durationMs > 0L) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatDurationMs(playerUiState.currentPositionMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            Slider(
                                value = playerUiState.currentPositionMs.toFloat(),
                                onValueChange = {
                                    registerInteraction()
                                    engine.seekTo(it.toLong())
                                },
                                valueRange = 0f..playerUiState.durationMs.toFloat().coerceAtLeast(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = palette.primary,
                                    activeTrackColor = palette.primary,
                                    inactiveTrackColor = palette.surfaceBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(horizontal = 8.dp)
                            )
                            Text(
                                text = formatDurationMs(playerUiState.durationMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }
                    } else if (activeEpg != null) {
                        LinearProgressIndicator(
                            progress = { activeEpg.progressFraction() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp)
                                .height(3.dp),
                            color = palette.primary,
                            trackColor = palette.surfaceBorder
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }

                    // Bottom-Center Transport Row: Rewind 10s, Play/Pause, Forward 10s (+ optional Rotate in bottom bar)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.align(Alignment.CenterStart),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (activeChannel != null) {
                                IconButton(
                                    onClick = {
                                        registerInteraction()
                                        onOpenEpgForChannel(activeChannel)
                                    },
                                    modifier = Modifier
                                        .tvFocusBorder(CircleShape)
                                        .testTag("player_epg_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.eventNote,
                                        contentDescription = "Yayın Akışı (EPG)",
                                        tint = palette.primary
                                    )
                                }
                            }
                            if (settings.rotationButtonPosition == RotationButtonPosition.BOTTOM_BAR) {
                                IconButton(
                                    onClick = { toggleScreenOrientation() },
                                    modifier = Modifier
                                        .tvFocusBorder(CircleShape)
                                        .testTag("player_rotate_button")
                                ) {
                                    Icon(
                                        imageVector = AppIcons.screenRotation,
                                        contentDescription = "Ekran Yönünü Değiştir",
                                        tint = palette.primary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = PureBlack.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusBorder(CircleShape)
                                    .clickable {
                                        registerInteraction()
                                        engine.seekBy(-10_000L)
                                    }
                                    .testTag("player_bottom_rewind_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = AppIcons.replay10,
                                        contentDescription = "10 Saniye Geri Sar",
                                        tint = palette.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = PureBlack.copy(alpha = 0.85f),
                                border = BorderStroke(1.5.dp, palette.primary),
                                modifier = Modifier
                                    .size(56.dp)
                                    .tvFocusBorder(CircleShape)
                                    .clickable {
                                        registerInteraction()
                                        engine.togglePlayPause()
                                    }
                                    .testTag("player_bottom_play_pause_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (playerUiState.isPlaying) AppIcons.pause else AppIcons.playArrow,
                                        contentDescription = if (playerUiState.isPlaying) "Duraklat" else "Oynat",
                                        tint = palette.primary,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = CircleShape,
                                color = PureBlack.copy(alpha = 0.72f),
                                border = BorderStroke(1.dp, palette.primary.copy(alpha = 0.65f)),
                                modifier = Modifier
                                    .size(48.dp)
                                    .tvFocusBorder(CircleShape)
                                    .clickable {
                                        registerInteraction()
                                        engine.seekBy(10_000L)
                                    }
                                    .testTag("player_bottom_forward_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = AppIcons.forward10,
                                        contentDescription = "10 Saniye İleri Sar",
                                        tint = palette.primary,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        // Strictly icon-only aspect ratio button (no text label)
                        IconButton(
                            onClick = {
                                registerInteraction()
                                aspectMode = aspectMode.next()
                                aspectChangeTick++
                            },
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .tvFocusBorder(CircleShape)
                                .background(palette.container.copy(alpha = 0.72f), CircleShape)
                                .border(1.dp, palette.primary.copy(alpha = 0.65f), CircleShape)
                                .testTag("player_aspect_button")
                        ) {
                            Icon(
                                imageVector = aspectMode.iconVector(),
                                contentDescription = aspectMode.label,
                                tint = palette.primary
                            )
                        }
                    }

                    // Bottom Horizontal Category Channel Carousel (LazyRow)
                    if (channelList.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(
                            state = carouselListState,
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("player_channel_carousel")
                        ) {
                            itemsIndexed(
                                items = channelList,
                                key = { index, ch -> "${ch.id}_$index" }
                            ) { index, ch ->
                                val isActive = index == currentIndex
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (isActive) palette.container else palette.surfaceCard.copy(alpha = 0.9f),
                                    border = BorderStroke(
                                        width = if (isActive) 1.5.dp else 1.dp,
                                        color = if (isActive) palette.primary else palette.surfaceBorder
                                    ),
                                    modifier = Modifier
                                        .width(120.dp)
                                        .height(50.dp)
                                        .tvFocusBorder(RoundedCornerShape(8.dp))
                                        .clickable {
                                            switchChannelTo(index, showBanner = false)
                                        }
                                        .testTag("player_carousel_item_$index")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (ch.tvgLogo.isNotBlank()) {
                                            AsyncImage(
                                                model = ch.tvgLogo,
                                                contentDescription = null,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier
                                                    .size(24.dp)
                                                    .clip(RoundedCornerShape(4.dp))
                                            )
                                        } else {
                                            Icon(
                                                imageVector = AppIcons.liveTv,
                                                contentDescription = null,
                                                tint = if (isActive) palette.primary else palette.textSecondary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = ch.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isActive) palette.primary else palette.textPrimary,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Persistent small REC pill when overlay is hidden
        if (recordingState.isRecording && !controlsVisible && !isInPipMode) {
            Surface(
                shape = CircleShape,
                color = LiveRed.copy(alpha = 0.9f),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .clickable { ScreenRecordService.stopRecording(context) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(AppIcons.screenRecorder, null, tint = Color.White, modifier = Modifier.size(14.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "REC ${formatSeconds(recordingState.elapsedSeconds)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                }
            }
        }
    }

    if (showExternalDialog) {
        ExternalPlayerPickerDialog(
            streamUrl = resolvedStreamUrl.ifBlank { StalkerPortalClient.extractFallbackUrl(activeUrl) },
            streamTitle = activeTitle,
            savedCustomPackages = settings.customExternalPlayerPackages.toList().sorted(),
            onDismiss = { showExternalDialog = false },
            onSaveDefaultPackage = onSaveDefaultExternalPlayer,
            onAddCustomPackage = onAddCustomExternalPlayer
        )
    }
}

private fun formatDurationMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) String.format("%d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}

private fun formatSeconds(sec: Int): String {
    val m = sec / 60
    val s = sec % 60
    return String.format("%02d:%02d", m, s)
}

internal fun Context.findActivity(): ComponentActivity {
    var ctx = this
    while (ctx is ContextWrapper) {
        if (ctx is ComponentActivity) return ctx
        ctx = ctx.baseContext
    }
    throw IllegalStateException("Activity context not found")
}
