package com.example

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
import com.example.ui.components.GlassPanel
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
import com.example.ui.theme.resolveDarkTheme
import com.example.ui.viewmodel.MainTab
import com.example.ui.viewmodel.MusicViewModel
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class MainActivity : ComponentActivity() {
    private val sharedViewModel: MusicViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        handleIncomingSpotifyCallback(intent)
        setContent {
            AuraPlayRootHost(viewModel = sharedViewModel)
        }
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

@Composable
private fun AuraPlayRootHost(
    viewModel: MusicViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val themeMode = uiState.settings.themeMode
    val isDark = resolveDarkTheme(themeMode)
    val view = LocalView.current

    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        window.setBackgroundDrawable(ColorDrawable(if (isDark) AndroidColor.BLACK else AndroidColor.WHITE))
        val insetsController = WindowCompat.getInsetsController(window, view)
        insetsController.isAppearanceLightStatusBars = !isDark
        insetsController.isAppearanceLightNavigationBars = !isDark
    }

    AuraPlayTheme(
        themeMode = themeMode,
        liquidGlassEnabled = uiState.settings.dynamicBlurEnabled
    ) {
        AuraPlayRootApp(viewModel = viewModel)
    }
}

@Composable
private fun AuraPlayRootApp(
    viewModel: MusicViewModel
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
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

    Box(modifier = Modifier.fillMaxSize()) {
        DynamicAuraBackground(
            artworkKey = activeArtworkKey,
            artworkUrl = activeArtworkUrl,
            dynamicBlurEnabled = uiState.settings.dynamicBlurEnabled,
            ecoMode = uiState.settings.ecoBatteryMode,
            isPlaying = uiState.playback.isPlaying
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
                                onLoadMoreSongs = { viewModel.loadMoreCategoryTracks(silent = true) }
                            )

                            MainTab.SEARCH -> SearchScreen(
                                uiState = uiState,
                                bottomInsetPadding = bottomContentPadding,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSubmitSearch = viewModel::submitSearchQuery,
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
                        enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(tween(220)),
                        exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut(tween(180))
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
                        enter = slideInVertically(initialOffsetY = { it / 3 }) + fadeIn(tween(220)),
                        exit = slideOutVertically(targetOffsetY = { it / 3 }) + fadeOut(tween(180))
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
                            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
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
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(tween(220)),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(tween(180))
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
                onJumpToQueueIndex = viewModel::seekToQueueIndex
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
            playlists = uiState.playlists,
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
    val icon: ImageVector
)

/**
 * Ultra-smooth, GPU-composited Water Liquid Glass Floating Dock.
 * Supports both tap transitions and live thumb-drag scrubbing across Home, Search,
 * Downloads, and Playlists with velocity-coupled liquid droplet stretch physics.
 */
@Composable
private fun LiquidGlassFloatingDock(
    selectedTab: MainTab,
    downloadCount: Int,
    isDownloading: Boolean,
    onSelectTab: (MainTab) -> Unit
) {
    val colors = AuraGlassTheme.colors
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val items = remember {
        listOf(
            NavItemSpec(MainTab.HOME, R.string.nav_home, AuraIcons.Home),
            NavItemSpec(MainTab.SEARCH, R.string.nav_search, Icons.Filled.Search),
            NavItemSpec(MainTab.DOWNLOADS, R.string.nav_downloads, AuraIcons.Download),
            NavItemSpec(MainTab.PLAYLISTS, R.string.nav_playlists, AuraIcons.QueueMusic),
            NavItemSpec(MainTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings)
        )
    }
    val selectedIndex = items.indexOfFirst { it.tab == selectedTab }.coerceAtLeast(0)
    val dropletIndex = remember { Animatable(selectedIndex.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    var dragVelocityBoost by remember { mutableFloatStateOf(0f) }

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val isResumed = lifecycleState.isAtLeast(Lifecycle.State.RESUMED)
    val bubbleTransition = rememberInfiniteTransition(label = "dockBubbleOrganicMotion")
    val bubbleWobblePhaseState = if (isResumed) {
        bubbleTransition.animateFloat(
            initialValue = 0f,
            targetValue = (2f * Math.PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dockBubbleWobblePhase"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    LaunchedEffect(selectedIndex, isDragging) {
        if (!isDragging) {
            dropletIndex.animateTo(
                targetValue = selectedIndex.toFloat(),
                animationSpec = spring(
                    dampingRatio = 0.68f,
                    stiffness = 230f
                )
            )
        }
    }

    val liquidGlass = AuraGlassTheme.liquidGlassEnabled
    GlassPanel(
        modifier = Modifier
            .fillMaxWidth()
            .height(68.dp)
            .then(
                if (!colors.isDark && liquidGlass) {
                    Modifier.shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(36.dp),
                        ambientColor = colors.accentPrimary.copy(alpha = 0.18f),
                        spotColor = colors.accentPrimary.copy(alpha = 0.14f)
                    )
                } else Modifier
            )
            .testTag("liquid_glass_dock"),
        shape = RoundedCornerShape(36.dp),
        tintColor = if (colors.isDark) Color(0xFF03070B) else Color(0xCCFFFFFF),
        borderWidth = 1.35.dp,
        accentBorder = if (colors.isDark) Color(0xFF2889AD).copy(alpha = 0.44f) else Color.White,
        waterTextureIntensity = if (colors.isDark) 0.32f else 0.38f
    ) {
        // Ultra HD Photorealistic Clean Water Liquid Glass Texture inside the Dock
        if (liquidGlass) {
            Image(
                painter = painterResource(id = R.drawable.img_dock_water_glass_1797272288577),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                colorFilter = if (colors.isDark) {
                    ColorFilter.tint(Color(0xFF155775), BlendMode.Multiply)
                } else null,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(36.dp))
                    .alpha(if (colors.isDark) 0.48f else 0.56f)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(36.dp))
                    .background(
                        Brush.verticalGradient(
                            colors = if (colors.isDark) {
                                listOf(
                                    Color(0xFF03080D).copy(alpha = 0.56f),
                                    Color(0xFF040D14).copy(alpha = 0.34f),
                                    Color(0xFF020508).copy(alpha = 0.64f)
                                )
                            } else {
                                listOf(
                                    Color.White.copy(alpha = 0.26f),
                                    Color.White.copy(alpha = 0.08f),
                                    Color.White.copy(alpha = 0.28f)
                                )
                            }
                        )
                    )
            )
        }

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 6.dp, vertical = 6.dp)
                .pointerInput(items.size) {
                    val slotPx = (size.width.toFloat() / items.size).coerceAtLeast(1f)
                    detectHorizontalDragGestures(
                        onDragStart = { offset ->
                            isDragging = true
                            val target = ((offset.x / slotPx) - 0.5f).coerceIn(0f, (items.size - 1).toFloat())
                            scope.launch {
                                dropletIndex.animateTo(
                                    targetValue = target,
                                    animationSpec = spring(dampingRatio = 0.82f, stiffness = 560f)
                                )
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            dragVelocityBoost = (abs(dragAmount) / 24f).coerceIn(0f, 1f)
                            val nextPos = (dropletIndex.value + dragAmount / slotPx)
                                .coerceIn(0f, (items.size - 1).toFloat())
                            scope.launch { dropletIndex.snapTo(nextPos) }
                        },
                        onDragEnd = {
                            isDragging = false
                            dragVelocityBoost = 0f
                            val snappedIndex = dropletIndex.value.roundToInt().coerceIn(0, items.lastIndex)
                            onSelectTab(items[snappedIndex].tab)
                            scope.launch {
                                dropletIndex.animateTo(
                                    targetValue = snappedIndex.toFloat(),
                                    animationSpec = spring(
                                        dampingRatio = 0.68f,
                                        stiffness = 235f
                                    )
                                )
                            }
                        },
                        onDragCancel = {
                            isDragging = false
                            dragVelocityBoost = 0f
                            scope.launch {
                                dropletIndex.animateTo(
                                    targetValue = selectedIndex.toFloat(),
                                    animationSpec = spring(dampingRatio = 0.68f, stiffness = 235f)
                                )
                            }
                        }
                    )
                }
        ) {
            val slotWidthDp = maxWidth / items.size
            val slotWidthPx = with(density) { slotWidthDp.toPx() }
            val signedDelta = (selectedIndex.toFloat() - dropletIndex.value).coerceIn(-1.4f, 1.4f)
            val motionDelta = abs(signedDelta).coerceIn(0f, 1f)
            val liquidStretch = (motionDelta * 0.88f + dragVelocityBoost * 0.68f).coerceIn(0f, 1f)

            // GPU-composited 3D Iridescent Water Bubble gliding with fluid surface-tension squish & tilt
            PureWaterLiquidDroplet(
                modifier = Modifier
                    .width(slotWidthDp)
                    .fillMaxHeight()
                    .graphicsLayer {
                        val wobblePhase = bubbleWobblePhaseState.value
                        val organicWobbleX = sin(wobblePhase) * 0.015f
                        val organicWobbleY = cos(wobblePhase) * 0.015f
                        translationX = dropletIndex.value * slotWidthPx
                        translationY = -liquidStretch * 2.4f + sin(wobblePhase * 1.2f) * 0.8f
                        scaleX = 1f + liquidStretch * 0.18f + organicWobbleX
                        scaleY = 1f - liquidStretch * 0.08f + organicWobbleY
                        rotationZ = signedDelta * 2.2f
                        cameraDistance = 12f * density.density
                    },
                shape = RoundedCornerShape(30.dp),
                motionPhase = dropletIndex.value + liquidStretch * 1.35f,
                animateAmbientRipple = true,
                textureIntensity = 4.0f,
                bubble3D = true
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { idx, item ->
                    val proximity = (1f - abs(dropletIndex.value - idx.toFloat())).coerceIn(0f, 1f)
                    val selected = selectedTab == item.tab
                    val isHighlighted = proximity > 0.45f
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected || proximity > 0.6f) 1.14f else 0.98f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "dockIconScale_$idx"
                    )
                    val interactionSource = remember { MutableInteractionSource() }
                    val labelColor = when {
                        isHighlighted -> colors.accentPrimary
                        colors.isDark -> colors.textSecondary
                        else -> Color(0xFF1B2B3A)
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(28.dp))
                            .clickable(
                                interactionSource = interactionSource,
                                indication = ripple(color = colors.accentPrimary.copy(alpha = 0.22f)),
                                onClick = { onSelectTab(item.tab) }
                            )
                            .testTag("nav_tab_${item.tab.route}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier.graphicsLayer {
                                scaleX = iconScale
                                scaleY = iconScale
                                translationY = -proximity * 1.8f
                                rotationX = -14f * proximity
                                cameraDistance = 12f * density.density
                            },
                            contentAlignment = Alignment.TopEnd
                        ) {
                            Dock3DIcon(
                                icon = item.icon,
                                contentDescription = stringResource(item.labelRes),
                                isActive = isHighlighted,
                                size = 22.dp
                            )
                            if (item.tab == MainTab.DOWNLOADS && (downloadCount > 0 || isDownloading)) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 8.dp, y = (-4).dp)
                                        .clip(CircleShape)
                                        .background(if (isDownloading) colors.accentPrimary else colors.accentEmerald)
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (isDownloading) "•" else downloadCount.coerceAtMost(99).toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.onAccent
                                    )
                                }
                            }
                        }
                        Text(
                            text = stringResource(item.labelRes),
                            style = MaterialTheme.typography.labelSmall,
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

/**
 * Tactile multi-layered 3D embossed icon for the Dock:
 * cast drop shadow + solid 3D extruded bevel rim + glossy 3D glass sphere pedestal + crisp top-left specular highlight.
 */
@Composable
private fun Dock3DIcon(
    icon: ImageVector,
    contentDescription: String,
    isActive: Boolean,
    size: Dp = 22.dp
) {
    val colors = AuraGlassTheme.colors
    val primaryColor = when {
        isActive -> colors.accentPrimary
        colors.isDark -> Color(0xFFE4ECF5)
        else -> Color(0xFF1E3245)
    }
    val extrudeColor = lerp(primaryColor, Color.Black, if (colors.isDark) 0.52f else 0.44f)
    val shadowColor = Color.Black.copy(alpha = if (colors.isDark) 0.78f else 0.30f)

    Box(
        modifier = Modifier
            .size(size + 9.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    colors = if (isActive) {
                        listOf(
                            if (colors.isDark) colors.accentPrimary.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.72f),
                            colors.accentPrimary.copy(alpha = if (colors.isDark) 0.14f else 0.16f),
                            Color.Transparent
                        )
                    } else {
                        listOf(
                            if (colors.isDark) Color(0xFF194B63).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.42f),
                            Color.Transparent
                        )
                    },
                    center = Offset(10f, 8f)
                )
            )
            .border(
                width = if (isActive) 0.9.dp else 0.6.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        if (colors.isDark) {
                            colors.accentPrimary.copy(alpha = if (isActive) 0.52f else 0.22f)
                        } else {
                            Color.White.copy(alpha = if (isActive) 0.78f else 0.36f)
                        },
                        Color.Transparent,
                        Color.Black.copy(alpha = if (colors.isDark) 0.45f else 0.16f)
                    )
                ),
                shape = CircleShape
            ),
        contentAlignment = Alignment.Center
    ) {
        // Layer 1: Cast 3D floating shadow
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = shadowColor,
            modifier = Modifier
                .size(size)
                .offset(x = 0.7.dp, y = 2.4.dp)
        )
        // Layer 2: Solid 3D extruded bevel rim (gives physical thickness)
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = extrudeColor,
            modifier = Modifier
                .size(size)
                .offset(x = 0.2.dp, y = 1.25.dp)
        )
        // Layer 3: Sculpted front 3D icon face
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = primaryColor,
            modifier = Modifier.size(size)
        )
        // Layer 4: Top-left 3D specular gloss edge highlight (aqua crystal in Dark Mode)
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (colors.isDark) {
                colors.accentPrimary.copy(alpha = if (isActive) 0.32f else 0.14f)
            } else {
                Color.White.copy(alpha = if (isActive) 0.44f else 0.24f)
            },
            modifier = Modifier
                .size(size)
                .offset(x = (-0.5).dp, y = (-0.65).dp)
        )
    }
}

@Composable
private fun GlassSideNavigationRail(
    selectedTab: MainTab,
    downloadCount: Int,
    isDownloading: Boolean,
    onSelectTab: (MainTab) -> Unit
) {
    val colors = AuraGlassTheme.colors
    val liquidGlass = AuraGlassTheme.liquidGlassEnabled
    val items = remember {
        listOf(
            NavItemSpec(MainTab.HOME, R.string.nav_home, AuraIcons.Home),
            NavItemSpec(MainTab.SEARCH, R.string.nav_search, Icons.Filled.Search),
            NavItemSpec(MainTab.DOWNLOADS, R.string.nav_downloads, AuraIcons.Download),
            NavItemSpec(MainTab.PLAYLISTS, R.string.nav_playlists, AuraIcons.QueueMusic),
            NavItemSpec(MainTab.SETTINGS, R.string.nav_settings, Icons.Filled.Settings)
        )
    }

    GlassPanel(
        modifier = Modifier
            .fillMaxHeight()
            .width(96.dp)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 12.dp, horizontal = 10.dp),
        shape = RoundedCornerShape(28.dp),
        tintColor = if (colors.isDark) Color(0xFF040608) else colors.glassStrong,
        waterTextureIntensity = if (colors.isDark) 0.40f else 0.38f
    ) {
        if (liquidGlass) {
            Image(
                painter = painterResource(id = R.drawable.img_dock_water_glass_1797272288577),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(28.dp))
                    .alpha(if (colors.isDark) 0.30f else 0.50f)
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items.forEach { item ->
                val selected = selectedTab == item.tab
                val labelColor = when {
                    selected -> colors.accentPrimary
                    colors.isDark -> colors.textSecondary
                    else -> Color(0xFF1B2B3A)
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectTab(item.tab) }
                        .testTag("rail_tab_${item.tab.route}"),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        PureWaterLiquidDroplet(
                            modifier = Modifier.matchParentSize(),
                            shape = RoundedCornerShape(18.dp),
                            animateAmbientRipple = true,
                            textureIntensity = 4.0f,
                            bubble3D = true
                        )
                    }
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(contentAlignment = Alignment.TopEnd) {
                            Dock3DIcon(
                                icon = item.icon,
                                contentDescription = stringResource(item.labelRes),
                                isActive = selected,
                                size = 22.dp
                            )
                            if (item.tab == MainTab.DOWNLOADS && (downloadCount > 0 || isDownloading)) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = 6.dp, y = (-4).dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (isDownloading) colors.accentPrimary else colors.accentEmerald)
                                )
                            }
                        }
                        Text(
                            text = stringResource(item.labelRes),
                            style = MaterialTheme.typography.labelSmall,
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
