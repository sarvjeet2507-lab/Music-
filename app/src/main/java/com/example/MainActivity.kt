package com.example

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.view.Display
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.local.TrackEntity
import com.example.data.remote.SpotifyApi
import com.example.ui.components.DynamicAuraBackground
import com.example.ui.components.FloatingGlassMiniPlayer
import com.example.ui.components.LocalDisplayRefreshHz
import com.example.ui.components.LocalPlaybackPositionMsState
import com.example.ui.components.PureWaterLiquidDroplet
import com.example.ui.screens.AddAudioSourceDialog
import com.example.ui.screens.AddToPlaylistDialog
import com.example.ui.screens.AlbumDetailOverlay
import com.example.ui.screens.ArtistDetailOverlay
import com.example.ui.screens.CreatePlaylistDialog
import com.example.ui.screens.DiscoverScreen
import com.example.ui.screens.FullPlayerOverlay
import com.example.ui.screens.OfflineVaultScreen
import com.example.ui.screens.PlaylistsScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.AuraGlassTheme
import com.example.ui.theme.AuraIcons
import com.example.ui.theme.AuraPlayTheme
import com.example.ui.theme.*
import com.example.ui.theme.resolveDarkTheme
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MusicUiState
import com.example.ui.viewmodel.MusicViewModel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {
    private val sharedViewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        applyCurrentHighRefreshRate()
        handleIncomingSpotifyCallback(intent)
        setContent {
            AuraPlayRootHost(viewModel = sharedViewModel)
        }
    }

    override fun onResume() {
        super.onResume()
        applyCurrentHighRefreshRate()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyCurrentHighRefreshRate()
        }
    }

    private fun applyCurrentHighRefreshRate() {
        val eco = sharedViewModel.uiState.value.settings.ecoBatteryMode
        val powerSave = runCatching {
            (getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
        applyAdaptiveDisplayRefreshRate(this, isLowPowerMode = eco || powerSave)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingSpotifyCallback(intent)
    }

    private fun handleIncomingSpotifyCallback(intent: Intent?) {
        val data: Uri = intent?.data ?: return
        if (data.scheme == "auraplay" && data.host == "spotify-callback") {
            intent.data = null
            sharedViewModel.handleSpotifyCallbackUri(data)
        }
    }
}

private fun resolveActivityDisplay(activity: Activity): Display? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        activity.display
    } else {
        @Suppress("DEPRECATION")
        activity.windowManager.defaultDisplay
    }

private fun resolveHighestDisplayMode(activity: Activity): Display.Mode? {
    val display = resolveActivityDisplay(activity) ?: return null
    val current = display.mode
    val sameResolution = display.supportedModes.filter {
        it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
    }
    return (sameResolution.ifEmpty { display.supportedModes.toList() })
        .maxByOrNull { it.refreshRate }
}

private fun applyAdaptiveDisplayRefreshRate(activity: Activity, isLowPowerMode: Boolean) {
    val window = activity.window ?: return
    val bestMode = if (!isLowPowerMode) resolveHighestDisplayMode(activity) else null
    val desiredModeId = bestMode?.modeId ?: 0
    val desiredHz = bestMode?.refreshRate ?: 0f
    val lp = window.attributes
    if (lp.preferredDisplayModeId != desiredModeId || lp.preferredRefreshRate != desiredHz) {
        lp.preferredDisplayModeId = desiredModeId
        lp.preferredRefreshRate = desiredHz
        window.attributes = lp
    }
}

@Composable
private fun rememberLiveDisplayRefreshHz(): Float {
    val context = LocalContext.current
    val currentHz = remember {
        val activity = context as? Activity
        val activeDisplay = activity?.let { resolveActivityDisplay(it) }
        mutableFloatStateOf(activeDisplay?.refreshRate ?: 120f)
    }
    DisposableEffect(context) {
        val dm = context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val activity = context as? Activity
        fun updateHz() {
            val rate = activity?.let { resolveActivityDisplay(it)?.refreshRate }
                ?: dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate
                ?: 120f
            if (rate > 0f) currentHz.floatValue = rate
        }
        updateHz()
        val listener = object : DisplayManager.DisplayListener {
            override fun onDisplayAdded(displayId: Int) = updateHz()
            override fun onDisplayRemoved(displayId: Int) = updateHz()
            override fun onDisplayChanged(displayId: Int) = updateHz()
        }
        dm?.registerDisplayListener(listener, Handler(Looper.getMainLooper()))
        onDispose { dm?.unregisterDisplayListener(listener) }
    }
    return currentHz.floatValue
}

@Composable
private fun AuraPlayRootHost(
    viewModel: MusicViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val themeMode = uiState.settings.themeMode
    val isDark = resolveDarkTheme(themeMode)
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isSystemPowerSaver = remember(lifecycleState) {
        runCatching {
            (context.getSystemService(Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
    }
    val isLowPowerMode = uiState.settings.ecoBatteryMode || isSystemPowerSaver
    val liveDisplayHz = rememberLiveDisplayRefreshHz()

    LaunchedEffect(isDark, isLowPowerMode, lifecycleState, view) {
        val activity = view.context as? Activity ?: return@LaunchedEffect
        val window = activity.window
        window.setBackgroundDrawable(ColorDrawable(if (isDark) AndroidColor.BLACK else AndroidColor.WHITE))
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = !isDark
        insetsController.isAppearanceLightNavigationBars = !isDark

        // Unlock native highest display refresh rate (60 / 90 / 120 / 144 / 165 / 185 Hz) across whole UI
        applyAdaptiveDisplayRefreshRate(activity, isLowPowerMode)
    }

    CompositionLocalProvider(LocalDisplayRefreshHz provides liveDisplayHz) {
        AuraPlayTheme(
            themeMode = themeMode,
            liquidGlassEnabled = uiState.settings.dynamicBlurEnabled
        ) {
            AuraPlayRootApp(viewModel = viewModel, uiState = uiState)
        }
    }
}

@Composable
private fun AuraPlayRootApp(
    viewModel: MusicViewModel,
    uiState: MusicUiState
) {
    val playbackPosState = viewModel.playbackPositionMs.collectAsStateWithLifecycle()
    val searchFocusNonce by viewModel.searchFocusNonce.collectAsStateWithLifecycle()
    val isRefreshingArtist by viewModel.isRefreshingArtist.collectAsStateWithLifecycle()
    val isLoadingMoreArtist by viewModel.isLoadingMoreArtist.collectAsStateWithLifecycle()
    val hasMoreArtistSongs by viewModel.hasMoreArtistSongs.collectAsStateWithLifecycle()
    val colors = AuraGlassTheme.colors
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()

    fun launchSpotifyConnect() {
        uiScope.launch {
            viewModel.buildSpotifyAuthorizeIntent()
                .onSuccess { authIntent ->
                    runCatching { context.startActivity(authIntent) }
                        .onFailure { snackbarHostState.showSnackbar("No browser available to open Spotify sign-in") }
                }
                .onFailure { err ->
                    snackbarHostState.showSnackbar(err.message ?: "Configure SPOTIFY_CLIENT_ID in Secrets panel")
                }
        }
    }

    fun openTrackInSpotify(spotifyTrackId: String) {
        val safeId = spotifyTrackId.filter { it.isLetterOrDigit() }
        if (safeId.isEmpty()) return
        val webUri = Uri.parse(SpotifyApi.spotifyTrackWebUrl(safeId))
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, webUri))
        }.onFailure {
            uiScope.launch { snackbarHostState.showSnackbar("Unable to open Spotify link") }
        }
    }

    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var showAddAudioDialog by remember { mutableStateOf(false) }
    var trackPendingPlaylist by remember { mutableStateOf<TrackEntity?>(null) }
    var notificationRequested by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> viewModel.onForegroundChanged(true)
                Lifecycle.Event.ON_STOP -> viewModel.onForegroundChanged(false)
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val localAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importLocalAudio(it) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    fun ensureNotificationPermissionForPlayback() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !notificationRequested) {
            notificationRequested = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val activeArtworkKey = uiState.playback.currentTrack?.localArtworkKey ?: "aurora"
    val activeArtworkUrl = uiState.playback.currentTrack?.artworkUrl.orEmpty()
    val downloadCount = uiState.offlineTracks.size
    val isDownloadingAny = uiState.downloadProgress.isNotEmpty()
    val hasFullscreenOverlay = (uiState.isFullPlayerOpen && uiState.playback.currentTrack != null) ||
        uiState.displayedSelectedArtist != null ||
        uiState.displayedSelectedAlbum != null

    CompositionLocalProvider(LocalPlaybackPositionMsState provides playbackPosState) {
    Box(modifier = Modifier.fillMaxSize()) {
        DynamicAuraBackground(
            artworkKey = activeArtworkKey,
            artworkUrl = activeArtworkUrl,
            dynamicBlurEnabled = uiState.settings.dynamicBlurEnabled && !hasFullscreenOverlay,
            ecoMode = uiState.settings.ecoBatteryMode,
            isPlaying = uiState.playback.isPlaying && !hasFullscreenOverlay
        )

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isExpandedScreen = maxWidth >= 700.dp
            val hasMiniPlayer = uiState.playback.currentTrack != null
            val bottomContentPadding = when {
                isExpandedScreen && hasMiniPlayer -> 114.dp
                isExpandedScreen -> 28.dp
                hasMiniPlayer -> 190.dp
                else -> 112.dp
            }

            Row(modifier = Modifier.fillMaxSize()) {
                if (isExpandedScreen) {
                    GlassSideNavigationRail(
                        selectedTab = uiState.selectedTab,
                        downloadCount = downloadCount,
                        isDownloading = isDownloadingAny,
                        ecoMode = uiState.settings.ecoBatteryMode,
                        onSelectTab = { tab ->
                            if (uiState.selectedAlbum != null) viewModel.closeAlbum()
                            if (uiState.selectedArtist != null) viewModel.closeArtist()
                            viewModel.selectTab(tab)
                        }
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .statusBarsPadding()
                ) {
                    AnimatedContent(
                        targetState = uiState.selectedTab,
                        transitionSpec = {
                            fadeIn(tween(200)) togetherWith fadeOut(tween(150))
                        },
                        label = "tabTransition"
                    ) { tab ->
                        when (tab) {
                            MainTab.HOME -> DiscoverScreen(
                                uiState = uiState,
                                bottomInsetPadding = bottomContentPadding,
                                onOpenSearchTab = viewModel::openSearchFromHome,
                                onSelectCategory = viewModel::selectCategory,
                                onRefreshCategorySection = viewModel::refreshCategorySection,
                                onSelectEra = viewModel::selectEra,
                                onPlayTracks = { list, index, shuffle, albumTitle ->
                                    ensureNotificationPermissionForPlayback()
                                    viewModel.playTracks(list, index, shuffle, albumTitle)
                                },
                                onDownloadTrack = viewModel::downloadTrackForOffline,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onAddToPlaylistClick = { trackPendingPlaylist = it },
                                onClearPlayHistory = viewModel::clearPlayHistory,
                                onRefreshHome = viewModel::refreshCurrentCategory,
                                onRefreshRecommendations = viewModel::refreshCategoryRecommendations,
                                onAutoRefreshHome = viewModel::autoRefreshHomeFeedIfIdle,
                                onLoadMoreSongs = { viewModel.loadMoreCategoryTracks(silent = true) }
                            )

                            MainTab.SEARCH -> SearchScreen(
                                uiState = uiState,
                                bottomInsetPadding = bottomContentPadding,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSubmitSearch = viewModel::submitSearchQuery,
                                onSelectNetworkMode = viewModel::setNetworkMode,
                                onDeleteSearchHistory = viewModel::deleteSearchHistoryItem,
                                onClearSearchHistory = viewModel::clearSearchHistory,
                                onClearPlayHistory = viewModel::clearPlayHistory,
                                onSelectSingerGroup = viewModel::selectSingerGroup,
                                onOpenArtist = { artist, lofi ->
                                    viewModel.submitSearchQuery()
                                    viewModel.openArtist(artist, lofi)
                                },
                                onOpenAlbum = { album ->
                                    viewModel.submitSearchQuery()
                                    viewModel.openAlbum(album)
                                },
                                onPlayAlbum = { album ->
                                    viewModel.submitSearchQuery()
                                    ensureNotificationPermissionForPlayback()
                                    viewModel.playAlbum(album)
                                },
                                onPlayTracks = { list, index, shuffle, albumTitle ->
                                    viewModel.submitSearchQuery()
                                    ensureNotificationPermissionForPlayback()
                                    viewModel.playTracks(list, index, shuffle, albumTitle)
                                },
                                onDownloadTrack = viewModel::downloadTrackForOffline,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onAddToPlaylistClick = { trackPendingPlaylist = it },
                                autoFocusSearch = searchFocusNonce > 0,
                                onAutoFocusConsumed = viewModel::consumeSearchFocusRequest
                            )

                            MainTab.DOWNLOADS -> OfflineVaultScreen(
                                uiState = uiState,
                                bottomInsetPadding = bottomContentPadding,
                                onImportLocalAudio = { localAudioPicker.launch(arrayOf("audio/*")) },
                                onOpenAddAudioDialog = { showAddAudioDialog = true },
                                onPlayTracks = { list, index, shuffle, albumTitle ->
                                    ensureNotificationPermissionForPlayback()
                                    viewModel.playTracks(list, index, shuffle, albumTitle)
                                },
                                onRemoveOfflineTrack = viewModel::removeOfflineTrack,
                                onToggleFavorite = viewModel::toggleFavorite
                            )

                            MainTab.PLAYLISTS -> PlaylistsScreen(
                                uiState = uiState,
                                bottomInsetPadding = bottomContentPadding,
                                onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                                onOpenPlaylist = viewModel::openPlaylist,
                                onClosePlaylist = viewModel::closePlaylistDetail,
                                onDeletePlaylist = viewModel::deletePlaylist,
                                onDeletePlaylists = viewModel::deletePlaylists,
                                onPlayTracks = { list, index, shuffle ->
                                    ensureNotificationPermissionForPlayback()
                                    val title = uiState.selectedPlaylist?.playlist?.name ?: "Playlist"
                                    viewModel.playTracks(list, index, shuffle, title, matchTrackCategory = false)
                                },
                                onDownloadPlaylistOffline = viewModel::downloadPlaylistForOffline,
                                onDownloadTrack = viewModel::downloadTrackForOffline,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onAddTracksToPlaylist = viewModel::addTracksToPlaylist,
                                onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                                onRemoveTracksFromPlaylist = viewModel::removeTracksFromPlaylist,
                                onSearchSongsOnline = viewModel::searchSongsForPlaylistPicker
                            )

                            MainTab.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                bottomInsetPadding = bottomContentPadding,
                                onSelectThemeMode = viewModel::setThemeMode,
                                onToggleDynamicBlur = viewModel::setDynamicBlurEnabled,
                                onSelectSoundQuality = viewModel::setSoundQualityProfile,
                                onToggleDolbyAtmos = viewModel::setDolbyAtmosEnabled,
                                onToggleSmoothFade = viewModel::setSmoothFadeEnabled,
                                onToggleAutoNext = viewModel::setAutoNextEnabled,
                                onToggleShuffle = viewModel::setShuffleEnabled,
                                onSelectRepeatMode = viewModel::setRepeatMode,
                                onSelectPlaybackSpeed = viewModel::setPlaybackSpeed,
                                onSelectSleepTimer = viewModel::setSleepTimer,
                                onToggleEcoBattery = viewModel::setEcoBatteryMode,
                                onSelectNetworkMode = viewModel::setNetworkMode,
                                onToggleOfflineOnly = viewModel::setOfflineOnlyMode,
                                onImportLocalAudio = { localAudioPicker.launch(arrayOf("audio/*")) },
                                onOpenAddAudioDialog = { showAddAudioDialog = true }
                            )
                        }
                    }

                    // Singer / Artist Profile Overlay (New & Trending All Songs + Lo-Fi Versions)
                    val activeArtist = uiState.displayedSelectedArtist
                    androidx.compose.animation.AnimatedVisibility(
                        visible = activeArtist != null && uiState.displayedSelectedAlbum == null,
                        enter = slideInVertically(
                            initialOffsetY = { it / 3 },
                            animationSpec = spring(
                                dampingRatio = 0.86f,
                                stiffness = 420f,
                                visibilityThreshold = IntOffset.VisibilityThreshold
                            )
                        ) + fadeIn(tween(180)),
                        exit = slideOutVertically(
                            targetOffsetY = { it / 3 },
                            animationSpec = spring(
                                dampingRatio = 0.92f,
                                stiffness = 460f,
                                visibilityThreshold = IntOffset.VisibilityThreshold
                            )
                        ) + fadeOut(tween(150))
                    ) {
                        activeArtist?.let { artist ->
                            ArtistDetailOverlay(
                                artist = artist,
                                uiState = uiState,
                                bottomInsetPadding = bottomContentPadding,
                                isRefreshingArtist = isRefreshingArtist,
                                isLoadingMoreArtist = isLoadingMoreArtist,
                                hasMoreArtistSongs = hasMoreArtistSongs,
                                onDismiss = viewModel::closeArtist,
                                onRefreshArtist = viewModel::refreshSelectedArtist,
                                onLoadMoreArtistSongs = viewModel::loadMoreArtistTracks,
                                onToggleLofiFilter = viewModel::setArtistLofiFilter,
                                onPlayTracks = { list, index, shuffle, albumTitle ->
                                    ensureNotificationPermissionForPlayback()
                                    viewModel.playTracks(list, index, shuffle, albumTitle, matchTrackCategory = false)
                                },
                                onDownloadTrack = viewModel::downloadTrackForOffline,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onAddToPlaylistClick = { trackPendingPlaylist = it }
                            )
                        }
                    }

                    // Album Detail Overlay (appears cleanly above tab content while keeping Mini-Player accessible)
                    val activeAlbum = uiState.displayedSelectedAlbum
                    androidx.compose.animation.AnimatedVisibility(
                        visible = activeAlbum != null,
                        enter = slideInVertically(
                            initialOffsetY = { it / 3 },
                            animationSpec = spring(
                                dampingRatio = 0.86f,
                                stiffness = 420f,
                                visibilityThreshold = IntOffset.VisibilityThreshold
                            )
                        ) + fadeIn(tween(180)),
                        exit = slideOutVertically(
                            targetOffsetY = { it / 3 },
                            animationSpec = spring(
                                dampingRatio = 0.92f,
                                stiffness = 460f,
                                visibilityThreshold = IntOffset.VisibilityThreshold
                            )
                        ) + fadeOut(tween(150))
                    ) {
                        activeAlbum?.let { album ->
                            AlbumDetailOverlay(
                                album = album,
                                uiState = uiState,
                                bottomInsetPadding = bottomContentPadding,
                                onDismiss = viewModel::closeAlbum,
                                onPlayAlbum = { targetAlbum, index, shuffle ->
                                    ensureNotificationPermissionForPlayback()
                                    viewModel.playAlbum(targetAlbum, index, shuffle)
                                },
                                onDownloadAlbum = viewModel::downloadAlbumForOffline,
                                onDownloadTrack = viewModel::downloadTrackForOffline,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onAddToPlaylistClick = { trackPendingPlaylist = it }
                            )
                        }
                    }

                    // Floating Mini-Player + Ultra-Smooth Butter Water Liquid Glass Dock
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AnimatedVisibility(
                            visible = hasMiniPlayer,
                            enter = slideInVertically(
                                initialOffsetY = { it },
                                animationSpec = spring(
                                    dampingRatio = 0.84f,
                                    stiffness = 400f,
                                    visibilityThreshold = IntOffset.VisibilityThreshold
                                )
                            ) + fadeIn(tween(160)),
                            exit = slideOutVertically(
                                targetOffsetY = { it },
                                animationSpec = spring(
                                    dampingRatio = 0.92f,
                                    stiffness = 460f,
                                    visibilityThreshold = IntOffset.VisibilityThreshold
                                )
                            ) + fadeOut(tween(140))
                        ) {
                            FloatingGlassMiniPlayer(
                                playback = uiState.playback,
                                ecoMode = uiState.settings.ecoBatteryMode,
                                onOpenFullPlayer = viewModel::openFullPlayer,
                                onSkipPrevious = viewModel::skipPrevious,
                                onTogglePlayPause = viewModel::togglePlayPause,
                                onSkipNext = viewModel::skipNext
                            )
                        }

                        if (!isExpandedScreen) {
                            LiquidGlassFloatingDock(
                                selectedTab = uiState.selectedTab,
                                downloadCount = downloadCount,
                                isDownloading = isDownloadingAny,
                                ecoMode = uiState.settings.ecoBatteryMode,
                                onSelectTab = { tab ->
                                    if (uiState.selectedAlbum != null) viewModel.closeAlbum()
                                    if (uiState.selectedArtist != null) viewModel.closeArtist()
                                    viewModel.selectTab(tab)
                                }
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = uiState.isFullPlayerOpen && uiState.playback.currentTrack != null,
            enter = slideInVertically(
                initialOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = 380f,
                    visibilityThreshold = IntOffset.VisibilityThreshold
                )
            ) + fadeIn(tween(180)),
            exit = slideOutVertically(
                targetOffsetY = { it },
                animationSpec = spring(
                    dampingRatio = 0.92f,
                    stiffness = 440f,
                    visibilityThreshold = IntOffset.VisibilityThreshold
                )
            ) + fadeOut(tween(150))
        ) {
            FullPlayerOverlay(
                uiState = uiState,
                onDismiss = viewModel::closeFullPlayer,
                onTogglePlayPause = viewModel::togglePlayPause,
                onSkipNext = viewModel::skipNext,
                onSkipPrevious = viewModel::skipPrevious,
                onSeekToFraction = viewModel::seekToFraction,
                onToggleShuffle = viewModel::toggleShuffle,
                onCycleRepeat = viewModel::cycleRepeatMode,
                onCycleSpeed = {
                    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f)
                    val curIdx = speeds.indexOfFirst { abs(it - uiState.playback.playbackSpeed) < 0.05f }
                    val nextSpeed = speeds[(curIdx + 1) % speeds.size]
                    viewModel.setPlaybackSpeed(nextSpeed)
                },
                onCycleSoundQuality = viewModel::cycleSoundQualityProfile,
                onCycleSleepTimer = {
                    val nextMins = when {
                        uiState.playback.sleepTimerRemainingMs <= 0L -> 15
                        uiState.playback.sleepTimerRemainingMs <= 16 * 60_000L -> 30
                        uiState.playback.sleepTimerRemainingMs <= 31 * 60_000L -> 60
                        else -> 0
                    }
                    viewModel.setSleepTimer(nextMins)
                },
                onToggleFavorite = viewModel::toggleFavorite,
                onDownloadTrack = viewModel::downloadTrackForOffline,
                onAddToPlaylistClick = { trackPendingPlaylist = it },
                onJumpToQueueIndex = viewModel::seekToQueueIndex,
                onSelectLyricsLanguage = viewModel::selectLyricsLanguage,
                onToggleLyricsExpanded = viewModel::toggleHomeLyricsExpanded,
                onSeekToPosition = viewModel::seekToPosition
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 64.dp, start = 16.dp, end = 16.dp)
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.elevated.copy(alpha = 0.96f),
                contentColor = colors.textPrimary,
                actionColor = colors.accentPrimary
            )
        }
    }
    }

    if (showCreatePlaylistDialog) {
        CreatePlaylistDialog(
            onDismiss = { showCreatePlaylistDialog = false },
            onCreate = viewModel::createPlaylist
        )
    }

    if (showAddAudioDialog) {
        AddAudioSourceDialog(
            onDismiss = { showAddAudioDialog = false },
            onImportLocalAudio = { localAudioPicker.launch(arrayOf("audio/*")) },
            onAddStreamUrl = { title, artist, url ->
                ensureNotificationPermissionForPlayback()
                viewModel.addCustomStream(title, artist, url)
            }
        )
    }

    trackPendingPlaylist?.let { targetTrack ->
        AddToPlaylistDialog(
            track = targetTrack,
            playlists = listOf(uiState.likedSongsPlaylist) + uiState.playlists,
            onDismiss = { trackPendingPlaylist = null },
            onSelectPlaylist = { id, name ->
                viewModel.addTrackToPlaylist(id, name, targetTrack)
            },
            onCreateNewPlaylistClick = { showCreatePlaylistDialog = true }
        )
    }
}

private data class NavItemSpec(
    val tab: MainTab,
    val labelRes: Int,
    val icon: ImageVector,
    val pastelColor: Color,
    val pastelBg: Color,
    val pastelBorder: Color
)

/**
 * Ultra-smooth, GPU-composited 3D Soft Glass Neumorphism Floating Dock.
 * Supports both tap transitions and live thumb-drag scrubbing across Home, Search,
 * Downloads, Playlists, and Settings with raised circular active pad physics.
 */
@Composable
private fun LiquidGlassFloatingDock(
    selectedTab: MainTab,
    downloadCount: Int,
    isDownloading: Boolean,
    ecoMode: Boolean,
    onSelectTab: (MainTab) -> Unit
) {
    val colors = AuraGlassTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val items = remember {
        listOf(
            NavItemSpec(MainTab.HOME, R.string.nav_home, AuraIcons.Home, SoftLavender, SoftLavenderBg, SoftLavenderBorder),
            NavItemSpec(MainTab.SEARCH, R.string.nav_search, Icons.Filled.Search, SoftLightBlue, SoftLightBlueBg, SoftLightBlueBorder),
            NavItemSpec(MainTab.DOWNLOADS, R.string.nav_downloads, AuraIcons.Download, SoftGreen, SoftGreenBg, SoftGreenBorder),
            NavItemSpec(MainTab.PLAYLISTS, R.string.nav_playlists, AuraIcons.QueueMusic, SoftIndigo, SoftIndigoBg, SoftIndigoBorder),
            NavItemSpec(MainTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, SoftSlateBlue, SoftSlateBlueBg, Color(0xFFC4D1E2))
        )
    }
    val selectedIndex = items.indexOfFirst { it.tab == selectedTab }.coerceAtLeast(0)
    val dropletIndex = remember { Animatable(selectedIndex.toFloat()) }
    val dropletSquish = remember { Animatable(0f) }
    val touchFlex = remember { Animatable(0f) }
    val lensLift = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val dragVelocityBoostState = remember { mutableFloatStateOf(0f) }

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val isSystemPowerSaver = remember(lifecycleState) {
        runCatching {
            (context.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
    }
    val isLowPowerMode = ecoMode || isSystemPowerSaver
    val displayRefreshHz = LocalDisplayRefreshHz.current
    val hzScale = (displayRefreshHz / 120f).coerceIn(0.5f, 1.6f)

    // 8K ultra-flexible Liquid Glass droplet physics synced to device Display Hz (60/90/120/144/165/185 Hz)
    LaunchedEffect(selectedIndex, isDragging, isResumed, isLowPowerMode) {
        if (!isResumed) {
            isDragging = false
            dragVelocityBoostState.floatValue = 0f
            touchFlex.snapTo(0f)
            lensLift.snapTo(0f)
            dropletIndex.snapTo(selectedIndex.toFloat())
            dropletSquish.snapTo(0f)
        } else if (!isDragging) {
            if (isLowPowerMode) {
                dropletSquish.snapTo(0f)
                touchFlex.snapTo(0f)
                lensLift.snapTo(0f)
                dropletIndex.animateTo(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = tween(durationMillis = 150)
                )
            } else {
                val jumping = abs(selectedIndex.toFloat() - dropletIndex.value) > 0.08f
                if (jumping) {
                    launch {
                        lensLift.animateTo(
                            targetValue = 1.0f,
                            animationSpec = spring(dampingRatio = 0.72f, stiffness = 340f)
                        )
                        lensLift.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.56f, stiffness = 165f)
                        )
                    }
                    launch {
                        dropletSquish.animateTo(
                            targetValue = 0.86f,
                            animationSpec = tween(durationMillis = 75)
                        )
                        dropletSquish.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.36f, stiffness = 185f)
                        )
                    }
                }
                dropletIndex.animateTo(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = spring(
                        dampingRatio = 0.50f,
                        stiffness = 170f
                    )
                )
            }
        }
    }

    val dockShape = RoundedCornerShape(36.dp)
    val dockBackgroundBrush = remember(colors.isDark) {
        if (colors.isDark) {
            Brush.verticalGradient(
                listOf(Color.Black.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.94f))
            )
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.94f),
                    Color(0xFFF1F6FF).copy(alpha = 0.90f),
                    Color(0xFFE7EFFD).copy(alpha = 0.88f)
                )
            )
        }
    }
    val dockBorderBrush = remember(colors.isDark) {
        Brush.linearGradient(
            colors = if (colors.isDark) {
                listOf(
                    Color(0xFF3F3F46).copy(alpha = 0.56f),
                    Color(0xFF27272A).copy(alpha = 0.48f),
                    Color(0xFF18181B).copy(alpha = 0.45f)
                )
            } else {
                listOf(
                    Color.White.copy(alpha = 0.98f),
                    Color(0xFFE3ECFB).copy(alpha = 0.90f),
                    Color(0xFFC5D5EE).copy(alpha = 0.82f)
                )
            }
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(74.dp)
            .graphicsLayer {
                if (!isLowPowerMode) {
                    val flex = touchFlex.value
                    val rubberX = (dropletIndex.velocity * 0.28f).coerceIn(-6.5f, 6.5f)
                    translationX = rubberX
                    scaleX = 1f + flex * 0.022f
                    scaleY = 1f + flex * 0.026f
                }
            }
            .shadow(
                elevation = if (colors.isDark) 14.dp else 12.dp,
                shape = dockShape,
                ambientColor = if (colors.isDark) Color.Black.copy(alpha = 0.65f) else NeuShadowCool.copy(alpha = 0.54f),
                spotColor = if (colors.isDark) Color.Black.copy(alpha = 0.55f) else NeuShadowCool.copy(alpha = 0.42f)
            )
            .clip(dockShape)
            .background(dockBackgroundBrush)
            .border(1.2.dp, dockBorderBrush, dockShape)
            .testTag("liquid_glass_dock")
    ) {

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .pointerInput(items.size, isLowPowerMode, hzScale) {
                    val slotPx = (size.width.toFloat() / items.size).coerceAtLeast(1f)
                    val velocityTracker = VelocityTracker()
                    val dragFilter = (0.48f / hzScale).coerceIn(0.24f, 0.72f)
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            velocityTracker.resetTracking()
                            val target = ((offset.x / slotPx) - 0.5f).coerceIn(0f, (items.size - 1).toFloat())
                            scope.launch {
                                if (!isLowPowerMode) {
                                    launch {
                                        touchFlex.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(dampingRatio = 0.62f, stiffness = 360f)
                                        )
                                    }
                                    launch {
                                        lensLift.animateTo(
                                            targetValue = 1f,
                                            animationSpec = spring(dampingRatio = 0.66f, stiffness = 330f)
                                        )
                                    }
                                }
                                dropletIndex.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(dampingRatio = 0.70f, stiffness = 380f)
                                )
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val instantBoost = (abs(dragAmount) * hzScale / 12f).coerceIn(0f, 1.65f)
                            dragVelocityBoostState.floatValue =
                                dragVelocityBoostState.floatValue * (1f - dragFilter) + instantBoost * dragFilter
                            val nextPos = (dropletIndex.value + dragAmount / slotPx)
                                .coerceIn(-0.14f, (items.size - 0.86f))
                            scope.launch { dropletIndex.snapTo(nextPos) }
                        },
                        onDragEnd = {
                            isDragging = false
                            dragVelocityBoostState.floatValue = 0f
                            val velocityPxPerSec = velocityTracker.calculateVelocity().x
                            val velocitySlotsPerSec = (velocityPxPerSec / slotPx).coerceIn(-15f, 15f)
                            val projectedIndex = (dropletIndex.value + velocitySlotsPerSec * 0.095f)
                                .roundToInt()
                                .coerceIn(0, items.lastIndex)
                            onSelectTab(items[projectedIndex].tab)
                            scope.launch {
                                launch {
                                    touchFlex.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.56f, stiffness = 220f)
                                    )
                                }
                                launch {
                                    lensLift.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(dampingRatio = 0.56f, stiffness = 175f)
                                    )
                                }
                                if (!isLowPowerMode) {
                                    launch {
                                        dropletSquish.animateTo(
                                            targetValue = 0.84f,
                                            animationSpec = tween(durationMillis = 75)
                                        )
                                        dropletSquish.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.36f, stiffness = 185f)
                                        )
                                    }
                                }
                                dropletIndex.animateTo(
                                    targetValue = projectedIndex.toFloat(),
                                    initialVelocity = if (isLowPowerMode) 0f else velocitySlotsPerSec,
                                    animationSpec = if (isLowPowerMode) {
                                        tween(durationMillis = 140)
                                    } else {
                                        spring(
                                            dampingRatio = 0.50f,
                                            stiffness = 170f
                                        )
                                    }
                                )
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragVelocityBoostState.floatValue = 0f
                            scope.launch {
                                launch {
                                    touchFlex.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 240f))
                                }
                                launch {
                                    lensLift.animateTo(0f, spring(dampingRatio = 0.58f, stiffness = 200f))
                                }
                                dropletIndex.animateTo(
                                    targetValue = selectedIndex.toFloat(),
                                    animationSpec = if (isLowPowerMode) {
                                        tween(durationMillis = 140)
                                    } else {
                                        spring(dampingRatio = 0.50f, stiffness = 170f)
                                    }
                                )
                            }
                        }
                    )
                }
        ) {
            val slotWidthDp = maxWidth / items.size
            val slotWidthPx = with(density) { slotWidthDp.toPx() }

            val computeStretch = {
                if (isLowPowerMode) {
                    0f
                } else {
                    val pos = dropletIndex.value
                    val vel = (dropletIndex.velocity / 5.8f).coerceIn(-1.70f, 1.70f)
                    val signedDelta = (selectedIndex.toFloat() - pos).coerceIn(-1.75f, 1.75f)
                    val motionEnergy = maxOf(abs(signedDelta) * 0.88f, abs(vel) * 1.05f).coerceIn(0f, 1.65f)
                    (motionEnergy + dragVelocityBoostState.floatValue * 0.72f).coerceIn(0f, 1.70f)
                }
            }
            val computeLift = {
                if (isLowPowerMode) 0f else lensLift.value.coerceIn(0f, 1f)
            }

            val activeItem = items[selectedIndex]
            val activeCircleBg by animateColorAsState(
                targetValue = if (colors.isDark) lerp(Color(0xFF14141C), activeItem.pastelColor, 0.22f) else activeItem.pastelBg,
                animationSpec = tween(durationMillis = 260),
                label = "dockActiveCircleBg"
            )
            val activeCircleBorder by animateColorAsState(
                targetValue = if (colors.isDark) activeItem.pastelColor.copy(alpha = 0.42f) else activeItem.pastelBorder,
                animationSpec = tween(durationMillis = 260),
                label = "dockActiveCircleBorder"
            )
            val activeCircleSizeDp = minOf(slotWidthDp - 4.dp, maxHeight).coerceAtLeast(0.dp)

            // Active navigation tab: soft raised 3D circular neumorphic pad with smooth sliding physics
            Box(
                modifier = Modifier
                    .width(slotWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val pos = dropletIndex.value
                        val vel = (dropletIndex.velocity / 5.8f).coerceIn(-1.70f, 1.70f)
                        val signedDelta = (selectedIndex.toFloat() - pos).coerceIn(-1.75f, 1.75f)
                        val stretch = computeStretch()
                        val lift = computeLift()
                        val squish = if (isLowPowerMode) 0f else dropletSquish.value
                        val dirBias = if (abs(vel) > 0.05f) vel else signedDelta
                        val pivotX = (0.5f - dirBias.coerceIn(-1.2f, 1.2f) * 0.24f).coerceIn(0.20f, 0.80f)

                        transformOrigin = TransformOrigin(pivotX, 0.5f)
                        translationX = pos * slotWidthPx
                        translationY = -lift * 1.6f + squish * 0.8f
                        scaleX = 1f + lift * 0.12f + stretch * 0.30f - squish * 0.12f
                        scaleY = 1f + lift * 0.08f - stretch * 0.10f + squish * 0.10f
                        rotationZ = if (isLowPowerMode) 0f else signedDelta * 1.6f + vel * 1.2f
                        cameraDistance = 16f * density.density
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(activeCircleSizeDp)
                        .then(
                            if (!colors.isDark) {
                                Modifier.shadow(
                                    elevation = 7.dp,
                                    shape = CircleShape,
                                    ambientColor = NeuShadowCool.copy(alpha = 0.52f),
                                    spotColor = activeItem.pastelColor.copy(alpha = 0.24f)
                                )
                            } else Modifier
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = if (colors.isDark) {
                                    listOf(
                                        lerp(activeCircleBg, Color.White, 0.08f),
                                        activeCircleBg,
                                        lerp(activeCircleBg, Color.Black, 0.28f)
                                    )
                                } else {
                                    listOf(
                                        Color.White.copy(alpha = 0.96f),
                                        activeCircleBg.copy(alpha = 0.90f),
                                        lerp(activeCircleBg, activeItem.pastelColor, 0.18f).copy(alpha = 0.86f)
                                    )
                                }
                            )
                        )
                        .border(
                            width = 1.25.dp,
                            brush = Brush.linearGradient(
                                colors = if (colors.isDark) {
                                    listOf(activeCircleBorder, activeCircleBorder.copy(alpha = 0.35f))
                                } else {
                                    listOf(Color.White, activeCircleBorder)
                                }
                            ),
                            shape = CircleShape
                        )
                ) {
                    PureWaterLiquidDroplet(
                        modifier = Modifier.fillMaxSize(),
                        shape = CircleShape,
                        motionPhaseProvider = {
                            dropletIndex.value * 1.55f + dragVelocityBoostState.floatValue * 1.25f
                        },
                        stretchProvider = computeStretch,
                        lensLiftProvider = computeLift,
                        animateAmbientRipple = false,
                        iosDialerLens = true,
                        ecoMode = isLowPowerMode
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val isSelectedTab = selectedTab == item.tab
                    val interactionSource = remember { MutableInteractionSource() }
                    val targetLabelColor = when {
                        isSelectedTab -> item.pastelColor
                        colors.isDark -> colors.textSecondary
                        else -> MutedDarkGrey
                    }
                    val labelColor by animateColorAsState(
                        targetValue = targetLabelColor,
                        animationSpec = tween(durationMillis = 220),
                        label = "dockLabelColor_${item.tab.route}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(28.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(color = item.pastelColor.copy(alpha = 0.22f)),
                                onClick = { onSelectTab(item.tab) }
                            )
                            .testTag("nav_tab_${item.tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                val rawProx = (1f - abs(dropletIndex.value - idx.toFloat())).coerceIn(0f, 1f)
                                val prox = rawProx * rawProx * (3f - 2f * rawProx)
                                val lift = if (isLowPowerMode) 0f else lensLift.value
                                val lensMagnify = 0.96f + prox * (0.16f + 0.08f * lift)
                                scaleX = lensMagnify
                                scaleY = lensMagnify
                                translationY = -prox * (1.2f + 1.4f * lift)
                            },
                            contentAlignment = Alignment.TopEnd
                        ) {
                            Dock3DIcon(
                                icon = item.icon,
                                contentDescription = stringResource(item.labelRes),
                                isActive = isSelectedTab,
                                activeColor = item.pastelColor,
                                size = 22.dp
                            )
                            if (item.tab == MainTab.DOWNLOADS && (downloadCount > 0 || isDownloading)) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 8.dp, y = (-4).dp)
                                        .clip(CircleShape)
                                        .background(if (isDownloading) item.pastelColor else SoftGreen)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isDownloading) "↓" else downloadCount.coerceAtMost(99).toString(),
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(item.labelRes),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelectedTab) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.graphicsLayer {
                                val rawProx = (1f - abs(dropletIndex.value - idx.toFloat())).coerceIn(0f, 1f)
                                val prox = rawProx * rawProx * (3f - 2f * rawProx)
                                val lift = if (isLowPowerMode) 0f else lensLift.value
                                val textMagnify = 1f + prox * (0.04f + 0.05f * lift)
                                scaleX = textMagnify
                                scaleY = textMagnify
                            }
                        )
                    }
                }
            }
        }
    }
}

/**
 * Tactile multi-layered 3D embossed icon for the Dock:
 * cast drop shadow + solid 3D extruded bevel rim + glossy 3D glass sphere pedestal + crisp top-left specular highlight.
 */
@Composable
private fun Dock3DIcon(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    activeColor: Color = SoftLavender,
    size: Dp = 22.dp
) {
    val colors = AuraGlassTheme.colors
    val targetPrimaryColor = when {
        isActive -> activeColor
        colors.isDark -> lerp(activeColor, Color(0xFFD8E4F2), 0.50f)
        else -> lerp(activeColor, MutedDarkGrey, 0.34f)
    }
    val primaryColor by animateColorAsState(
        targetValue = targetPrimaryColor,
        animationSpec = tween(durationMillis = 220),
        label = "dock3dIconColor"
    )
    val extrudeColor = lerp(primaryColor, if (colors.isDark) Color.Black else DarkNavyTitle, if (colors.isDark) 0.52f else 0.36f)
    val shadowColor = (if (colors.isDark) Color.Black else DarkNavyTitle).copy(alpha = if (colors.isDark) 0.68f else 0.20f)

    Box(
        modifier = Modifier.size(size + 7.dp),
        contentAlignment = Alignment.Center
    ) {
        // Layer 1: Cast 3D floating shadow
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = shadowColor,
            modifier = Modifier
                .size(size)
                .offset(x = 0.65.dp, y = 2.1.dp)
        )
        // Layer 2: Solid 3D extruded bevel rim (physical depth)
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = extrudeColor,
            modifier = Modifier
                .size(size)
                .offset(x = 0.2.dp, y = 1.05.dp)
        )
        // Layer 3: Sculpted front 3D icon face
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = primaryColor,
            modifier = Modifier.size(size)
        )
        // Layer 4: Subtle top-left specular highlight
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = if (colors.isDark) 0.22f else 0.36f),
            modifier = Modifier
                .size(size)
                .offset(x = (-0.3).dp, y = (-0.35).dp)
        )
    }
}

@Composable
private fun GlassSideNavigationRail(
    selectedTab: MainTab,
    downloadCount: Int,
    isDownloading: Boolean,
    ecoMode: Boolean,
    onSelectTab: (MainTab) -> Unit
) {
    val colors = AuraGlassTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val items = remember {
        listOf(
            NavItemSpec(MainTab.HOME, R.string.nav_home, AuraIcons.Home, SoftLavender, SoftLavenderBg, SoftLavenderBorder),
            NavItemSpec(MainTab.SEARCH, R.string.nav_search, Icons.Filled.Search, SoftLightBlue, SoftLightBlueBg, SoftLightBlueBorder),
            NavItemSpec(MainTab.DOWNLOADS, R.string.nav_downloads, AuraIcons.Download, SoftGreen, SoftGreenBg, SoftGreenBorder),
            NavItemSpec(MainTab.PLAYLISTS, R.string.nav_playlists, AuraIcons.QueueMusic, SoftIndigo, SoftIndigoBg, SoftIndigoBorder),
            NavItemSpec(MainTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, SoftSlateBlue, SoftSlateBlueBg, Color(0xFFC4D1E2))
        )
    }
    val selectedIndex = items.indexOfFirst { it.tab == selectedTab }.coerceAtLeast(0)
    val dropletIndex = remember { Animatable(selectedIndex.toFloat()) }
    val dropletSquish = remember { Animatable(0f) }
    var isDragging by remember { mutableStateOf(false) }
    val dragVelocityBoostState = remember { mutableFloatStateOf(0f) }

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val isSystemPowerSaver = remember(lifecycleState) {
        runCatching {
            (context.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager).isPowerSaveMode
        }.getOrDefault(false)
    }
    val isLowPowerMode = ecoMode || isSystemPowerSaver
    val displayRefreshHz = LocalDisplayRefreshHz.current
    val hzScale = (displayRefreshHz / 120f).coerceIn(0.5f, 1.6f)

    LaunchedEffect(selectedIndex, isDragging, isResumed, isLowPowerMode) {
        if (!isResumed) {
            isDragging = false
            dragVelocityBoostState.floatValue = 0f
            dropletIndex.snapTo(selectedIndex.toFloat())
            dropletSquish.snapTo(0f)
        } else if (!isDragging) {
            if (isLowPowerMode) {
                dropletSquish.snapTo(0f)
                dropletIndex.animateTo(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = tween(durationMillis = 140)
                )
            } else {
                val jumping = abs(selectedIndex.toFloat() - dropletIndex.value) > 0.08f
                if (jumping) {
                    launch {
                        dropletSquish.animateTo(
                            targetValue = 0.86f,
                            animationSpec = tween(durationMillis = 75)
                        )
                        dropletSquish.animateTo(
                            targetValue = 0f,
                            animationSpec = spring(dampingRatio = 0.36f, stiffness = 185f)
                        )
                    }
                }
                dropletIndex.animateTo(
                    targetValue = selectedIndex.toFloat(),
                    animationSpec = spring(dampingRatio = 0.50f, stiffness = 170f)
                )
            }
        }
    }

    val railShape = RoundedCornerShape(28.dp)
    val railBackgroundBrush = remember(colors.isDark) {
        if (colors.isDark) {
            Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.92f), Color.Black.copy(alpha = 0.94f)))
        } else {
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.94f),
                    Color(0xFFF1F6FF).copy(alpha = 0.90f),
                    Color(0xFFE7EFFD).copy(alpha = 0.88f)
                )
            )
        }
    }
    val railBorderBrush = remember(colors.isDark) {
        Brush.linearGradient(
            colors = if (colors.isDark) {
                listOf(Color(0xFF27272A).copy(alpha = 0.55f), Color(0xFF18181B).copy(alpha = 0.45f))
            } else {
                listOf(Color.White.copy(alpha = 0.98f), Color(0xFFC5D5EE).copy(alpha = 0.82f))
            }
        )
    }
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(96.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 12.dp, horizontal = 10.dp)
            .shadow(
                elevation = if (colors.isDark) 12.dp else 10.dp,
                shape = railShape,
                ambientColor = if (colors.isDark) Color.Black.copy(alpha = 0.60f) else NeuShadowCool.copy(alpha = 0.50f),
                spotColor = if (colors.isDark) Color.Black.copy(alpha = 0.50f) else NeuShadowCool.copy(alpha = 0.38f)
            )
            .clip(railShape)
            .background(railBackgroundBrush)
            .border(1.2.dp, railBorderBrush, railShape)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 14.dp)
                .pointerInput(items.size, isLowPowerMode, hzScale) {
                    val slotPx = (size.height.toFloat() / items.size).coerceAtLeast(1f)
                    val velocityTracker = VelocityTracker()
                    val dragFilter = (0.48f / hzScale).coerceIn(0.24f, 0.72f)
                    detectVerticalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            velocityTracker.resetTracking()
                            val target = ((offset.y / slotPx) - 0.5f).coerceIn(0f, (items.size - 1).toFloat())
                            scope.launch {
                                dropletIndex.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(dampingRatio = 0.70f, stiffness = 380f)
                                )
                            }
                        },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            velocityTracker.addPosition(change.uptimeMillis, change.position)
                            val instantBoost = (abs(dragAmount) * hzScale / 12f).coerceIn(0f, 1.65f)
                            dragVelocityBoostState.floatValue =
                                dragVelocityBoostState.floatValue * (1f - dragFilter) + instantBoost * dragFilter
                            val nextPos = (dropletIndex.value + dragAmount / slotPx)
                                .coerceIn(-0.14f, (items.size - 0.86f))
                            scope.launch { dropletIndex.snapTo(nextPos) }
                        },
                        onDragEnd = {
                            isDragging = false
                            dragVelocityBoostState.floatValue = 0f
                            val velocityPxPerSec = velocityTracker.calculateVelocity().y
                            val velocitySlotsPerSec = (velocityPxPerSec / slotPx).coerceIn(-15f, 15f)
                            val projectedIndex = (dropletIndex.value + velocitySlotsPerSec * 0.095f)
                                .roundToInt()
                                .coerceIn(0, items.lastIndex)
                            onSelectTab(items[projectedIndex].tab)
                            scope.launch {
                                if (!isLowPowerMode) {
                                    launch {
                                        dropletSquish.animateTo(
                                            targetValue = 0.84f,
                                            animationSpec = tween(durationMillis = 75)
                                        )
                                        dropletSquish.animateTo(
                                            targetValue = 0f,
                                            animationSpec = spring(dampingRatio = 0.36f, stiffness = 185f)
                                        )
                                    }
                                }
                                dropletIndex.animateTo(
                                    targetValue = projectedIndex.toFloat(),
                                    initialVelocity = if (isLowPowerMode) 0f else velocitySlotsPerSec,
                                    animationSpec = if (isLowPowerMode) {
                                        tween(durationMillis = 140)
                                    } else {
                                        spring(dampingRatio = 0.50f, stiffness = 170f)
                                    }
                                )
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragVelocityBoostState.floatValue = 0f
                            scope.launch {
                                dropletIndex.animateTo(
                                    targetValue = selectedIndex.toFloat(),
                                    animationSpec = if (isLowPowerMode) {
                                        tween(durationMillis = 140)
                                    } else {
                                        spring(dampingRatio = 0.50f, stiffness = 170f)
                                    }
                                )
                            }
                        }
                    )
                }
        ) {
            val slotHeightDp = (maxHeight / items.size).coerceAtMost(84.dp)
            val slotHeightPx = with(density) { slotHeightDp.toPx() }
            val computeStretch = {
                if (isLowPowerMode) {
                    0f
                } else {
                    val pos = dropletIndex.value
                    val vel = (dropletIndex.velocity / 5.8f).coerceIn(-1.70f, 1.70f)
                    val signedDelta = (selectedIndex.toFloat() - pos).coerceIn(-1.75f, 1.75f)
                    val motionEnergy = maxOf(abs(signedDelta) * 0.88f, abs(vel) * 1.05f).coerceIn(0f, 1.65f)
                    (motionEnergy + dragVelocityBoostState.floatValue * 0.72f).coerceIn(0f, 1.70f)
                }
            }

            val activeRailItem = items[selectedIndex]
            val activeRailBg by animateColorAsState(
                targetValue = if (colors.isDark) lerp(Color(0xFF14141C), activeRailItem.pastelColor, 0.22f) else activeRailItem.pastelBg,
                animationSpec = tween(durationMillis = 260),
                label = "railActiveCircleBg"
            )
            val activeRailBorder by animateColorAsState(
                targetValue = if (colors.isDark) activeRailItem.pastelColor.copy(alpha = 0.42f) else activeRailItem.pastelBorder,
                animationSpec = tween(durationMillis = 260),
                label = "railActiveCircleBorder"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(slotHeightDp)
                    .graphicsLayer {
                        val pos = dropletIndex.value
                        val vel = (dropletIndex.velocity / 5.8f).coerceIn(-1.70f, 1.70f)
                        val signedDelta = (selectedIndex.toFloat() - pos).coerceIn(-1.75f, 1.75f)
                        val stretch = computeStretch()
                        val squish = if (isLowPowerMode) 0f else dropletSquish.value
                        val dirBias = if (abs(vel) > 0.05f) vel else signedDelta
                        val pivotY = (0.5f - dirBias.coerceIn(-1.2f, 1.2f) * 0.24f).coerceIn(0.20f, 0.80f)

                        transformOrigin = TransformOrigin(0.5f, pivotY)
                        translationY = pos * slotHeightPx
                        scaleY = 1f + stretch * 0.30f - squish * 0.12f
                        scaleX = 1f + (if (isDragging) 0.10f else 0f) - stretch * 0.10f + squish * 0.10f
                        cameraDistance = 16f * density.density
                    },
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(minOf(62.dp, slotHeightDp - 4.dp).coerceAtLeast(0.dp))
                        .then(
                            if (!colors.isDark) {
                                Modifier.shadow(
                                    elevation = 7.dp,
                                    shape = CircleShape,
                                    ambientColor = NeuShadowCool.copy(alpha = 0.50f),
                                    spotColor = activeRailItem.pastelColor.copy(alpha = 0.22f)
                                )
                            } else Modifier
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                colors = if (colors.isDark) {
                                    listOf(lerp(activeRailBg, Color.White, 0.08f), activeRailBg)
                                } else {
                                    listOf(
                                        Color.White.copy(alpha = 0.96f),
                                        activeRailBg.copy(alpha = 0.90f),
                                        lerp(activeRailBg, activeRailItem.pastelColor, 0.18f).copy(alpha = 0.86f)
                                    )
                                }
                            )
                        )
                        .border(
                            width = 1.2.dp,
                            brush = Brush.linearGradient(
                                colors = if (colors.isDark) listOf(activeRailBorder, activeRailBorder.copy(alpha = 0.35f)) else listOf(Color.White, activeRailBorder)
                            ),
                            shape = CircleShape
                        )
                ) {
                    PureWaterLiquidDroplet(
                        modifier = Modifier.fillMaxSize(),
                        shape = CircleShape,
                        motionPhaseProvider = {
                            dropletIndex.value * 1.55f + dragVelocityBoostState.floatValue * 1.25f
                        },
                        stretchProvider = computeStretch,
                        lensLiftProvider = { if (isDragging) 1f else computeStretch().coerceIn(0f, 0.85f) },
                        animateAmbientRipple = false,
                        iosDialerLens = true,
                        ecoMode = isLowPowerMode
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                items.forEachIndexed { idx, item ->
                    val isSelectedTab = selectedTab == item.tab
                    val targetLabelColor = when {
                        isSelectedTab -> item.pastelColor
                        colors.isDark -> colors.textSecondary
                        else -> MutedDarkGrey
                    }
                    val labelColor by animateColorAsState(
                        targetValue = targetLabelColor,
                        animationSpec = tween(durationMillis = 220),
                        label = "railLabelColor_${item.tab.route}"
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(slotHeightDp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(18.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(color = item.pastelColor.copy(alpha = 0.22f)),
                                onClick = { onSelectTab(item.tab) }
                            )
                            .testTag("rail_tab_${item.tab.route}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier.graphicsLayer {
                                    val rawProx = (1f - abs(dropletIndex.value - idx.toFloat())).coerceIn(0f, 1f)
                                    val prox = rawProx * rawProx * (3f - 2f * rawProx)
                                    val lensMagnify = 0.96f + prox * 0.16f
                                    scaleX = lensMagnify
                                    scaleY = lensMagnify
                                },
                                contentAlignment = Alignment.TopEnd
                            ) {
                                Dock3DIcon(
                                    icon = item.icon,
                                    contentDescription = stringResource(item.labelRes),
                                    isActive = isSelectedTab,
                                    activeColor = item.pastelColor,
                                    size = 22.dp
                                )
                                if (item.tab == MainTab.DOWNLOADS && (downloadCount > 0 || isDownloading)) {
                                    Box(
                                        modifier = Modifier
                                            .offset(x = 6.dp, y = (-4).dp)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (isDownloading) item.pastelColor else SoftGreen)
                                    )
                                }
                            }
                            Text(
                                text = stringResource(item.labelRes),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelectedTab) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = labelColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
