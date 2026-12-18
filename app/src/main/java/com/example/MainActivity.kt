package com.example

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.PictureInPictureModeChangedInfo
import androidx.core.util.Consumer
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.data.local.ChannelEntity
import com.example.player.BackgroundAudioService
import com.example.ui.components.EpgScheduleDialog
import com.example.ui.screens.ChannelBrowserScreen
import com.example.ui.screens.FileManagerScreen
import com.example.ui.screens.PlayerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.AppIcons
import com.example.ui.theme.IpTvTheme
import com.example.ui.theme.PureBlack
import com.example.ui.theme.TivonTheme
import com.example.ui.viewmodel.FileManagerViewModel
import com.example.ui.viewmodel.IpTvViewModel
import kotlinx.coroutines.delay
import kotlinx.serialization.Serializable

@Serializable
object ChannelsRoute

@Serializable
object FilesRoute

@Serializable
object SettingsRoute

@Serializable
data class PlayerRoute(
    val title: String,
    val url: String,
    val channelIndex: Int = 0,
    val isSingleMedia: Boolean = false
)

class MainActivity : ComponentActivity() {

    private var pendingExternalUri by mutableStateOf<Pair<Uri, String?>?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        captureViewIntent(intent)

        setContent {
            val ipTvViewModel: IpTvViewModel = viewModel()
            val settings by ipTvViewModel.settings.collectAsStateWithLifecycle()

            IpTvTheme(
                accentColor = settings.themeColor,
                iconStyle = settings.iconStyle
            ) {
                IpTvRootApp(
                    ipTvViewModel = ipTvViewModel,
                    pendingExternalUri = pendingExternalUri,
                    onConsumeExternalUri = { pendingExternalUri = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        captureViewIntent(intent)
    }

    private fun captureViewIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_VIEW) {
            val data = intent.data ?: return
            pendingExternalUri = data to intent.type
        }
    }
}

@Composable
private fun IpTvRootApp(
    ipTvViewModel: IpTvViewModel,
    pendingExternalUri: Pair<Uri, String?>?,
    onConsumeExternalUri: () -> Unit
) {
    val navController = rememberNavController()
    val fileManagerViewModel: FileManagerViewModel = viewModel()

    val uiState by ipTvViewModel.uiState.collectAsStateWithLifecycle()
    val settings by ipTvViewModel.settings.collectAsStateWithLifecycle()
    val latestWatchHistory by ipTvViewModel.latestWatchHistory.collectAsStateWithLifecycle()
    val recentWatchHistory by ipTvViewModel.recentWatchHistory.collectAsStateWithLifecycle()
    val sqlStats by ipTvViewModel.sqlStats.collectAsStateWithLifecycle()
    val sqlQueryResult by ipTvViewModel.sqlQueryResult.collectAsStateWithLifecycle()
    val epgChannel by ipTvViewModel.epgSheetChannel.collectAsStateWithLifecycle()
    val epgPrograms by ipTvViewModel.epgSheetPrograms.collectAsStateWithLifecycle()
    val palette = TivonTheme.colors

    val snackbarHostState = remember { SnackbarHostState() }
    var activePlayerPlaylist by remember { mutableStateOf<List<ChannelEntity>>(emptyList()) }
    var didAutoResume by rememberSaveable { mutableStateOf(false) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val activity = remember(context) { context as ComponentActivity }
    var isInPipMode by remember { mutableStateOf(false) }

    var showSplash by rememberSaveable { mutableStateOf(pendingExternalUri == null) }
    LaunchedEffect(showSplash, pendingExternalUri, isInPipMode) {
        if (pendingExternalUri != null || isInPipMode) {
            showSplash = false
        } else if (showSplash) {
            delay(1700L)
            showSplash = false
        }
    }

    LaunchedEffect(showSplash, settings.rememberLastWatched, settings.autoResumeLastWatched, latestWatchHistory, pendingExternalUri) {
        if (!showSplash && !didAutoResume && pendingExternalUri == null &&
            settings.rememberLastWatched && settings.autoResumeLastWatched
        ) {
            val last = latestWatchHistory ?: return@LaunchedEffect
            didAutoResume = true
            activePlayerPlaylist = emptyList()
            navController.navigate(
                PlayerRoute(
                    title = last.title,
                    url = last.streamUrl,
                    channelIndex = 0,
                    isSingleMedia = last.isSingleMedia
                )
            )
        }
    }

    DisposableEffect(activity) {
        val listener = Consumer<PictureInPictureModeChangedInfo> { info ->
            isInPipMode = info.isInPictureInPictureMode
        }
        activity.addOnPictureInPictureModeChangedListener(listener)
        onDispose {
            activity.removeOnPictureInPictureModeChangedListener(listener)
        }
    }

    DisposableEffect(settings.keepScreenOn) {
        if (settings.keepScreenOn) {
            activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {}
    }

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            ipTvViewModel.clearFeedback()
        }
    }

    LaunchedEffect(pendingExternalUri, settings.autoDetectExternalMedia) {
        val pair = pendingExternalUri ?: return@LaunchedEffect
        val (uri, mimeType) = pair
        onConsumeExternalUri()
        if (!settings.autoDetectExternalMedia) return@LaunchedEffect

        val resolvedName = resolveDisplayName(activity, uri) ?: "Harici Medya"
        val ext = resolvedName.substringAfterLast('.', "").lowercase()
        val isM3u = ext == "m3u" || ext == "m3u8" ||
            mimeType?.contains("mpegurl", ignoreCase = true) == true

        if (isM3u && ("m3u" in settings.allowedMediaExtensions || "m3u8" in settings.allowedMediaExtensions)) {
            if (uri.scheme == "http" || uri.scheme == "https") {
                ipTvViewModel.importPlaylistFromUrl(resolvedName.substringBeforeLast('.'), uri.toString())
            } else {
                ipTvViewModel.importPickedM3uUri(uri, resolvedName)
            }
            navController.navigate(ChannelsRoute) {
                launchSingleTop = true
            }
        } else if (ext.isEmpty() || ext in settings.allowedMediaExtensions || mimeType?.startsWith("video/") == true || mimeType?.startsWith("audio/") == true) {
            activePlayerPlaylist = emptyList()
            navController.navigate(
                PlayerRoute(
                    title = resolvedName,
                    url = uri.toString(),
                    channelIndex = 0,
                    isSingleMedia = true
                )
            )
        }
    }

    val navBackStack by navController.currentBackStackEntryAsState()
    val currentRouteName = navBackStack?.destination?.route.orEmpty()
    val isPlayerRoute = currentRouteName.contains("PlayerRoute")
    val isFilesRoute = currentRouteName.contains("FilesRoute")
    val bgAudioState by BackgroundAudioService.state.collectAsStateWithLifecycle()

    LaunchedEffect(settings.fullScreenMode, isPlayerRoute, isInPipMode) {
        val window = activity.window
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        if (settings.fullScreenMode || isPlayerRoute) {
            controller.hide(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        } else {
            controller.show(WindowInsetsCompat.Type.statusBars() or WindowInsetsCompat.Type.navigationBars())
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlack)
        ) {
            val useNavRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = PureBlack,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                snackbarHost = {
                    SnackbarHost(hostState = snackbarHostState) { data ->
                        Snackbar(
                            snackbarData = data,
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.primary,
                            actionColor = palette.primary
                        )
                    }
                },
                bottomBar = {
                    if (!isPlayerRoute && !isInPipMode) {
                        Column {
                            if (bgAudioState.isActive) {
                                Surface(
                                    color = palette.container,
                                    border = BorderStroke(1.dp, palette.primary),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            navController.navigate(
                                                PlayerRoute(
                                                    title = bgAudioState.title,
                                                    url = bgAudioState.streamUrl,
                                                    channelIndex = 0,
                                                    isSingleMedia = true
                                                )
                                            )
                                        }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(AppIcons.headphones, contentDescription = null, tint = palette.primary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Arka Planda: ${bgAudioState.title}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = palette.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        IconButton(onClick = { BackgroundAudioService.stopBackgroundAudio(activity) }) {
                                            Icon(AppIcons.close, contentDescription = "Arka Plan Sesini Durdur", tint = palette.primary)
                                        }
                                    }
                                }
                            }
                            if (!useNavRail) {
                                IpTvBottomBar(
                                    currentRoute = currentRouteName,
                                    onNavigate = { route ->
                                        navController.navigate(route) {
                                            popUpTo(ChannelsRoute) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    }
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
                ) {
                    if (!isPlayerRoute && !isInPipMode && useNavRail) {
                        IpTvNavRail(
                            currentRoute = currentRouteName,
                            onNavigate = { route ->
                                navController.navigate(route) {
                                    popUpTo(ChannelsRoute) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        )
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ChannelsRoute,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable<ChannelsRoute> {
                            ChannelBrowserScreen(
                                uiState = uiState,
                                settings = settings,
                                latestWatchHistory = latestWatchHistory,
                                viewModel = ipTvViewModel,
                                onPlayChannel = { channel, activeList ->
                                    activePlayerPlaylist = activeList
                                    val idx = activeList.indexOfFirst { it.id == channel.id }.coerceAtLeast(0)
                                    navController.navigate(
                                        PlayerRoute(
                                            title = channel.name,
                                            url = channel.streamUrl,
                                            channelIndex = idx,
                                            isSingleMedia = false
                                        )
                                    )
                                },
                                onResumeHistory = { entry ->
                                    activePlayerPlaylist = emptyList()
                                    navController.navigate(
                                        PlayerRoute(
                                            title = entry.title,
                                            url = entry.streamUrl,
                                            channelIndex = 0,
                                            isSingleMedia = entry.isSingleMedia
                                        )
                                    )
                                }
                            )
                        }

                        composable<FilesRoute> {
                            FileManagerScreen(
                                viewModel = fileManagerViewModel,
                                onOpenPlaylistFile = { name, uriOrPath ->
                                    ipTvViewModel.importPlaylistFromLocalUri(name, uriOrPath)
                                    navController.navigate(ChannelsRoute) {
                                        popUpTo(ChannelsRoute) { inclusive = true }
                                    }
                                },
                                onPlayLocalMedia = { title, uriOrPath ->
                                    activePlayerPlaylist = emptyList()
                                    navController.navigate(
                                        PlayerRoute(
                                            title = title,
                                            url = uriOrPath,
                                            channelIndex = 0,
                                            isSingleMedia = true
                                        )
                                    )
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }

                        composable<SettingsRoute> {
                            SettingsScreen(
                                settings = settings,
                                playlists = uiState.playlists,
                                selectedPlaylist = uiState.selectedPlaylist,
                                categories = uiState.categories,
                                hiddenChannels = uiState.hiddenChannels,
                                recentWatchHistory = recentWatchHistory,
                                sqlStats = sqlStats,
                                sqlQueryResult = sqlQueryResult,
                                viewModel = ipTvViewModel,
                                onResumeHistory = { entry ->
                                    activePlayerPlaylist = emptyList()
                                    navController.navigate(
                                        PlayerRoute(
                                            title = entry.title,
                                            url = entry.streamUrl,
                                            channelIndex = 0,
                                            isSingleMedia = entry.isSingleMedia
                                        )
                                    )
                                },
                                onOpenFiles = {
                                    navController.navigate(FilesRoute) {
                                        launchSingleTop = true
                                    }
                                }
                            )
                        }

                        composable<PlayerRoute> { entry ->
                            val args = entry.toRoute<PlayerRoute>()
                            val listForPlayer = if (args.isSingleMedia) emptyList() else activePlayerPlaylist
                            PlayerScreen(
                                initialTitle = args.title,
                                initialUrl = args.url,
                                channelList = listForPlayer,
                                initialChannelIndex = args.channelIndex,
                                epgMap = uiState.epgMap,
                                settings = settings,
                                isInPipMode = isInPipMode,
                                onCycleDecoderMode = { ipTvViewModel.cycleDecoderMode() },
                                onOpenEpgForChannel = { ch -> ipTvViewModel.openEpgSheet(ch) },
                                onSaveDefaultExternalPlayer = { pkg -> ipTvViewModel.setExternalPlayerPackage(pkg) },
                                onAddCustomExternalPlayer = { pkg -> ipTvViewModel.addCustomExternalPlayerPackage(pkg) },
                                onResolveStreamUrl = { ch -> ipTvViewModel.resolvePlayableUrl(ch.streamUrl) },
                                onStreamStarted = { title, url, channel ->
                                    ipTvViewModel.recordWatchHistory(
                                        title = title,
                                        streamUrl = url,
                                        channel = channel,
                                        isSingleMedia = args.isSingleMedia
                                    )
                                },
                                onBack = { navController.popBackStack() }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = showSplash && !isInPipMode,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            SplashScreen()
        }
    }

    epgChannel?.let { channel ->
        EpgScheduleDialog(
            channel = channel,
            programs = epgPrograms,
            onDismiss = { ipTvViewModel.closeEpgSheet() }
        )
    }
}

@Composable
private fun IpTvBottomBar(
    currentRoute: String,
    onNavigate: (Any) -> Unit
) {
    val palette = TivonTheme.colors
    val itemColors = NavigationBarItemDefaults.colors(
        selectedIconColor = palette.primary,
        selectedTextColor = palette.primary,
        indicatorColor = palette.container,
        unselectedIconColor = palette.textDim,
        unselectedTextColor = palette.textDim
    )
    NavigationBar(
        containerColor = palette.surfaceElevated,
        contentColor = palette.primary,
        modifier = Modifier.navigationBarsPadding()
    ) {
        NavigationBarItem(
            selected = currentRoute.contains("ChannelsRoute"),
            onClick = { onNavigate(ChannelsRoute) },
            icon = { Icon(AppIcons.liveTv, contentDescription = "Kanallar") },
            label = { Text("Kanallar") },
            colors = itemColors,
            modifier = Modifier.testTag("nav_channels")
        )
        NavigationBarItem(
            selected = currentRoute.contains("SettingsRoute") || currentRoute.contains("FilesRoute"),
            onClick = { onNavigate(SettingsRoute) },
            icon = { Icon(AppIcons.settings, contentDescription = "Ayarlar") },
            label = { Text("Ayarlar") },
            colors = itemColors,
            modifier = Modifier.testTag("nav_settings")
        )
    }
}

@Composable
private fun IpTvNavRail(
    currentRoute: String,
    onNavigate: (Any) -> Unit
) {
    val palette = TivonTheme.colors
    val itemColors = NavigationRailItemDefaults.colors(
        selectedIconColor = palette.primary,
        selectedTextColor = palette.primary,
        indicatorColor = palette.container,
        unselectedIconColor = palette.textDim,
        unselectedTextColor = palette.textDim
    )
    NavigationRail(
        containerColor = palette.surfaceElevated,
        contentColor = palette.primary
    ) {
        NavigationRailItem(
            selected = currentRoute.contains("ChannelsRoute"),
            onClick = { onNavigate(ChannelsRoute) },
            icon = { Icon(AppIcons.liveTv, contentDescription = "Kanallar") },
            label = { Text("Kanallar") },
            colors = itemColors
        )
        NavigationRailItem(
            selected = currentRoute.contains("SettingsRoute") || currentRoute.contains("FilesRoute"),
            onClick = { onNavigate(SettingsRoute) },
            icon = { Icon(AppIcons.settings, contentDescription = "Ayarlar") },
            label = { Text("Ayarlar") },
            colors = itemColors
        )
    }
}

private fun resolveDisplayName(activity: ComponentActivity, uri: Uri): String? {
    if (uri.scheme == "content") {
        activity.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) {
                return cursor.getString(idx)
            }
        }
    }
    return uri.lastPathSegment
}
