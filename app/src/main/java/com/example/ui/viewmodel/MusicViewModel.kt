package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.MusicRepository
import com.example.data.local.AppThemeMode
import com.example.data.local.PlaybackNetworkMode
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistWithTracks
import com.example.data.local.SearchHistoryEntity
import com.example.data.local.StarterCatalog
import com.example.data.local.TrackEntity
import com.example.data.local.UserSettings
import android.content.Intent
import com.example.data.remote.CurrentMonthCatalogInfo
import com.example.data.remote.LatestMusicApi
import com.example.data.remote.LyricLanguage
import com.example.data.remote.LyricsService
import com.example.data.remote.MusicAlbum
import com.example.data.remote.MusicArtist
import com.example.data.remote.MusicCategory
import com.example.data.remote.SaavnCatalogApi
import com.example.data.remote.SearchQueryCorrector
import com.example.data.remote.SingerGroup
import com.example.data.remote.SingersCatalog
import com.example.data.remote.SongEra
import com.example.data.remote.SongLyrics
import com.example.data.remote.SpotifySessionState
import com.example.data.remote.TrackCategoryMatcher
import com.example.data.remote.TrackDeduplicator
import com.example.player.AuraMediaCache
import com.example.player.AuraPlayerController
import com.example.player.PlaybackState
import com.example.player.RepeatModeState
import com.example.player.SoundQualityProfile
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class MainTab(val route: String) {
    HOME("home"),
    SEARCH("search"),
    DOWNLOADS("downloads"),
    PLAYLISTS("playlists"),
    SETTINGS("settings")
}

data class MusicUiState(
    val selectedTab: MainTab = MainTab.HOME,
    val selectedCategory: MusicCategory = MusicCategory.ALL_SONGS,
    val selectedEra: SongEra = SongEra.ALL,
    val selectedSingerGroup: SingerGroup = SingerGroup.ALL,
    val searchQuery: String = "",
    val isLoadingCatalog: Boolean = false,
    val isRefreshingHome: Boolean = false,
    val isShowingTrendingRefresh: Boolean = false,
    val isLoadingMoreCatalog: Boolean = false,
    val hasMoreCatalogSongs: Boolean = true,
    val isSearchingOnline: Boolean = false,
    val isLoadingAlbumTracks: Boolean = false,
    val isLoadingArtist: Boolean = false,
    val isLoadingSuggestions: Boolean = false,
    val isSyncingSpotify: Boolean = false,
    val selectedSuggestionVibe: String = "All Mix",
    val isOnline: Boolean = true,
    val isWeakConnection: Boolean = false,
    val catalogTracks: List<TrackEntity> = emptyList(),
    val catalogAlbums: List<MusicAlbum> = emptyList(),
    val suggestedTracks: List<TrackEntity> = emptyList(),
    val searchResults: List<TrackEntity> = emptyList(),
    val searchAlbums: List<MusicAlbum> = emptyList(),
    val searchArtists: List<MusicArtist> = emptyList(),
    val selectedAlbum: MusicAlbum? = null,
    val selectedArtist: MusicArtist? = null,
    val artistLofiFilterEnabled: Boolean = false,
    val spotifySession: SpotifySessionState = SpotifySessionState(),
    val spotifySavedTracks: List<TrackEntity> = emptyList(),
    val spotifyPlaylists: List<MusicAlbum> = emptyList(),
    val allLibraryTracks: List<TrackEntity> = emptyList(),
    val offlineTracks: List<TrackEntity> = emptyList(),
    val recentlyPlayedTracks: List<TrackEntity> = emptyList(),
    val searchHistory: List<SearchHistoryEntity> = emptyList(),
    val playlists: List<PlaylistWithTracks> = emptyList(),
    val likedSongsPlaylist: PlaylistWithTracks = PlaylistWithTracks(
        playlist = PlaylistEntity(
            id = PlaylistEntity.LIKED_SONGS_ID,
            name = "Liked Songs",
            description = "Tap the heart icon on any song to collect it here",
            accentKey = "velvet"
        ),
        tracks = emptyList()
    ),
    val selectedPlaylistId: Long? = null,
    val settings: UserSettings = UserSettings(),
    val downloadProgress: Map<String, Float> = emptyMap(),
    val offlineStorageBytes: Long = 0L,
    val playback: PlaybackState = PlaybackState(),
    val isFullPlayerOpen: Boolean = false,
    val featuredSingersForGroup: List<MusicArtist> = SingersCatalog.filterFeatured(SingerGroup.ALL),
    val displayedSelectedArtist: MusicArtist? = null,
    val displayedHomeTracks: List<TrackEntity> = emptyList(),
    val displayedSearchTracks: List<TrackEntity> = emptyList(),
    val displayedSuggestedTracks: List<TrackEntity> = emptyList(),
    val displayedCatalogAlbums: List<MusicAlbum> = emptyList(),
    val displayedSelectedAlbum: MusicAlbum? = null,
    val activeDownloadingTracks: List<Pair<TrackEntity, Float>> = emptyList(),
    val selectedPlaylist: PlaylistWithTracks? = null,
    val currentTrackLyrics: SongLyrics? = null,
    val selectedLyricsLanguage: LyricLanguage = LyricLanguage.ORIGINAL,
    val isHomeLyricsExpanded: Boolean = false,
    val isTranslatingLyrics: Boolean = false
)

class MusicViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = MusicRepository(application)
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val playerController = AuraPlayerController(
        context = application,
        onActualDurationResolved = { trackId, actualMs ->
            viewModelScope.launch {
                repository.updateTrackDuration(trackId, actualMs)
            }
        },
        onTrackStarted = { track ->
            viewModelScope.launch {
                repository.recordTrackPlayed(track)
            }
        },
        onPlaybackSnapshotChanged = { track, queue, posMs, albumTitle ->
            persistenceScope.launch {
                repository.saveLastPlaybackSnapshot(track, queue, posMs, albumTitle)
            }
        }
    )

    private val _selectedTab = MutableStateFlow(MainTab.HOME)
    private val _selectedCategory = MutableStateFlow(MusicCategory.ALL_SONGS)
    private val _selectedEra = MutableStateFlow(SongEra.ALL)
    private val _selectedSingerGroup = MutableStateFlow(SingerGroup.ALL)
    private val _searchQuery = MutableStateFlow("")
    private val _isLoadingCatalog = MutableStateFlow(false)
    private val _isRefreshingHome = MutableStateFlow(false)
    private val _isShowingTrendingRefresh = MutableStateFlow(false)
    private val _isLoadingMoreCatalog = MutableStateFlow(false)
    private val _hasMoreCatalogSongs = MutableStateFlow(true)
    private val _isSearchingOnline = MutableStateFlow(false)
    private val _isLoadingAlbumTracks = MutableStateFlow(false)
    private val _isLoadingArtist = MutableStateFlow(false)
    private val _isLoadingSuggestions = MutableStateFlow(false)
    private val _isSyncingSpotify = MutableStateFlow(false)
    private val _selectedSuggestionVibe = MutableStateFlow("All Mix")
    private val _networkState = MutableStateFlow(readNetworkState(application))
    private val _isOnline = _networkState.let { flow ->
        MutableStateFlow(flow.value.first)
    }
    private val _isWeakConnection = MutableStateFlow(_networkState.value.second)
    private val _catalogTracks = MutableStateFlow<List<TrackEntity>>(emptyList())
    private val _catalogAlbums = MutableStateFlow<List<MusicAlbum>>(emptyList())
    private val _suggestedTracks = MutableStateFlow<List<TrackEntity>>(emptyList())
    private val _searchResults = MutableStateFlow<List<TrackEntity>>(emptyList())
    private val _searchAlbums = MutableStateFlow<List<MusicAlbum>>(emptyList())
    private val _searchArtists = MutableStateFlow<List<MusicArtist>>(emptyList())
    private val _selectedAlbum = MutableStateFlow<MusicAlbum?>(null)
    private val _selectedArtist = MutableStateFlow<MusicArtist?>(null)
    private val _artistLofiFilterEnabled = MutableStateFlow(false)
    private val _spotifySavedTracks = MutableStateFlow<List<TrackEntity>>(emptyList())
    private val _spotifyPlaylists = MutableStateFlow<List<MusicAlbum>>(emptyList())
    private val _selectedPlaylistId = MutableStateFlow<Long?>(null)
    private val _offlineStorageBytes = MutableStateFlow(0L)
    private val _isFullPlayerOpen = MutableStateFlow(false)
    private val _currentTrackLyrics = MutableStateFlow<SongLyrics?>(null)
    private val _selectedLyricsLanguage = MutableStateFlow(LyricLanguage.ORIGINAL)
    private val _isHomeLyricsExpanded = MutableStateFlow(false)
    private val _isTranslatingLyrics = MutableStateFlow(false)
    private var lyricsTranslationJob: Job? = null
    private var autoCacheJob: Job? = null

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    val playbackPositionMs: StateFlow<Long> = playerController.livePositionMs

    private val _searchFocusNonce = MutableStateFlow(0)
    val searchFocusNonce: StateFlow<Int> = _searchFocusNonce.asStateFlow()

    private val _isRefreshingArtist = MutableStateFlow(false)
    val isRefreshingArtist: StateFlow<Boolean> = _isRefreshingArtist.asStateFlow()

    private val _isLoadingMoreArtist = MutableStateFlow(false)
    val isLoadingMoreArtist: StateFlow<Boolean> = _isLoadingMoreArtist.asStateFlow()

    private val _hasMoreArtistAllSongs = MutableStateFlow(true)
    private val _hasMoreArtistLofiSongs = MutableStateFlow(true)
    val hasMoreArtistSongs: StateFlow<Boolean> = combine(
        _artistLofiFilterEnabled,
        _hasMoreArtistAllSongs,
        _hasMoreArtistLofiSongs
    ) { lofiMode, allMore, lofiMore ->
        if (lofiMode) lofiMore else allMore
    }.distinctUntilChanged().stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = true
    )

    private var suggestionSeed = 0
    private var currentCatalogPage = 1
    private var currentArtistPage = 3
    private var currentArtistLofiPage = 2
    private val seenSuggestedIds = mutableSetOf<String>()
    private val seenSuggestedTitles = mutableSetOf<String>()
    private val categoryRefreshSeeds = mutableMapOf<MusicCategory, Int>()
    private val trendingRecRefreshSeeds = mutableMapOf<MusicCategory, Int>()
    private val seenTrendingRecIdsByCategory = mutableMapOf<MusicCategory, ArrayDeque<String>>()
    private val seenTrendingRecTitlesByCategory = mutableMapOf<MusicCategory, ArrayDeque<String>>()
    private var searchJob: Job? = null
    private var artistJob: Job? = null
    private var artistLoadMoreJob: Job? = null
    private var catalogLoadJob: Job? = null
    private var categoryRecommendationJob: Job? = null
    private var sameCategoryQueueJob: Job? = null
    private var connectivityCallback: ConnectivityManager.NetworkCallback? = null

    private data class NavigationFilterBundle(
        val tab: MainTab,
        val category: MusicCategory,
        val query: String,
        val selectedPlaylistId: Long?,
        val isFullPlayerOpen: Boolean
    )

    private data class NetworkStatusBundle(
        val isOnline: Boolean,
        val isWeakConnection: Boolean
    )

    private data class RemoteStateBundle(
        val isLoadingCatalog: Boolean,
        val isSearchingOnline: Boolean,
        val networkStatus: NetworkStatusBundle,
        val catalogTracks: List<TrackEntity>,
        val searchResults: List<TrackEntity>
    )

    private data class AlbumStateBundle(
        val catalogAlbums: List<MusicAlbum>,
        val searchAlbums: List<MusicAlbum>,
        val selectedAlbum: MusicAlbum?,
        val isLoadingAlbumTracks: Boolean,
        val offlineStorageBytes: Long
    )

    private data class ArtistStateBundle(
        val singerGroup: SingerGroup,
        val searchArtists: List<MusicArtist>,
        val selectedArtist: MusicArtist?,
        val isLoadingArtist: Boolean,
        val artistLofiFilterEnabled: Boolean
    )

    private data class SpotifyStateBundle(
        val session: SpotifySessionState,
        val savedTracks: List<TrackEntity>,
        val playlists: List<MusicAlbum>,
        val isSyncing: Boolean
    )

    private data class DiscoveryExtrasBundle(
        val suggestedTracks: List<TrackEntity>,
        val isLoadingSuggestions: Boolean,
        val selectedSuggestionVibe: String,
        val selectedEra: SongEra,
        val isLoadingMoreCatalog: Boolean
    )

    private data class HistoryBundle(
        val recentlyPlayedTracks: List<TrackEntity>,
        val searchHistory: List<SearchHistoryEntity>,
        val isRefreshingHome: Boolean,
        val hasMoreCatalogSongs: Boolean,
        val isShowingTrendingRefresh: Boolean
    )

    private data class LibraryBundle(
        val allTracks: List<TrackEntity>,
        val offlineTracks: List<TrackEntity>,
        val playlists: List<PlaylistWithTracks>,
        val settings: UserSettings,
        val downloads: Map<String, Float>
    )

    private val navFlow = combine(
        _selectedTab,
        _selectedCategory,
        _searchQuery,
        _selectedPlaylistId,
        _isFullPlayerOpen
    ) { tab, category, query, playlistId, fullOpen ->
        NavigationFilterBundle(tab, category, query, playlistId, fullOpen)
    }

    private val networkStatusFlow = combine(
        _isOnline,
        _isWeakConnection
    ) { online, weak ->
        NetworkStatusBundle(online, weak)
    }

    private val remoteFlow = combine(
        _isLoadingCatalog,
        _isSearchingOnline,
        networkStatusFlow,
        _catalogTracks,
        _searchResults
    ) { loading, searching, netStatus, catalog, search ->
        RemoteStateBundle(loading, searching, netStatus, catalog, search)
    }

    private val albumFlow = combine(
        _catalogAlbums,
        _searchAlbums,
        _selectedAlbum,
        _isLoadingAlbumTracks,
        _offlineStorageBytes
    ) { catAlbums, srchAlbums, selected, loadingTracks, storageBytes ->
        AlbumStateBundle(catAlbums, srchAlbums, selected, loadingTracks, storageBytes)
    }

    private val extrasFlow = combine(
        _suggestedTracks,
        _isLoadingSuggestions,
        _selectedSuggestionVibe,
        _selectedEra,
        _isLoadingMoreCatalog
    ) { suggested, loadingSugg, vibe, era, loadingMore ->
        DiscoveryExtrasBundle(suggested, loadingSugg, vibe, era, loadingMore)
    }

    private val libraryFlow = combine(
        repository.allTracks,
        repository.offlineTracks,
        repository.playlistsWithTracks,
        repository.userSettings,
        repository.downloadProgress
    ) { all, offline, playlists, settings, downloads ->
        LibraryBundle(all, offline, playlists, settings, downloads)
    }

    private val historyFlow = combine(
        repository.recentlyPlayedTracks,
        repository.searchHistory,
        _isRefreshingHome,
        _hasMoreCatalogSongs,
        _isShowingTrendingRefresh
    ) { recent, history, refreshingHome, hasMore, trendingRefresh ->
        HistoryBundle(recent, history, refreshingHome, hasMore, trendingRefresh)
    }

    private val artistFlow = combine(
        _selectedSingerGroup,
        _searchArtists,
        _selectedArtist,
        _isLoadingArtist,
        _artistLofiFilterEnabled
    ) { group, sArtists, selArtist, loadingArt, lofiOnly ->
        ArtistStateBundle(group, sArtists, selArtist, loadingArt, lofiOnly)
    }

    private val spotifyFlow = combine(
        repository.spotifySessionState,
        _spotifySavedTracks,
        _spotifyPlaylists,
        _isSyncingSpotify
    ) { session, saved, playlists, syncing ->
        SpotifyStateBundle(session, saved, playlists, syncing)
    }

    private val combinedMain = combine(
        navFlow,
        remoteFlow,
        albumFlow,
        extrasFlow
    ) { nav, remote, albums, extras ->
        Pair(Pair(nav, remote), Pair(albums, extras))
    }

    private data class LyricsBundle(
        val lyrics: SongLyrics?,
        val selectedLanguage: LyricLanguage,
        val isExpanded: Boolean,
        val isTranslating: Boolean
    )

    private data class SecondaryBundle(
        val artist: ArtistStateBundle,
        val spotify: SpotifyStateBundle,
        val history: HistoryBundle,
        val lyrics: LyricsBundle
    )

    private val lyricsFlow = combine(
        _currentTrackLyrics,
        _selectedLyricsLanguage,
        _isHomeLyricsExpanded,
        _isTranslatingLyrics
    ) { lyrics, lang, expanded, translating ->
        LyricsBundle(lyrics, lang, expanded, translating)
    }

    private val combinedSecondary = combine(
        artistFlow,
        spotifyFlow,
        historyFlow,
        lyricsFlow
    ) { artist, spotify, history, lyrics ->
        SecondaryBundle(artist, spotify, history, lyrics)
    }

    val uiState: StateFlow<MusicUiState> = combine(
        combinedMain,
        libraryFlow,
        combinedSecondary,
        playerController.playbackState
    ) { main, lib, secondary, playback ->
        val (nav, remote) = main.first
        val (albums, extras) = main.second
        val artist = secondary.artist
        val spotify = secondary.spotify
        val history = secondary.history
        val lyrics = secondary.lyrics

        val libraryById = lib.allTracks.associateBy { it.id }

        val featuredSingers = SingersCatalog.filterFeatured(artist.singerGroup)

        val computedArtist = artist.selectedArtist?.let { selArt ->
            selArt.copy(
                tracks = selArt.tracks.map { libraryById[it.id] ?: it },
                lofiTracks = selArt.lofiTracks.map { libraryById[it.id] ?: it }
            )
        }

        val likedSongs = lib.allTracks.filter { it.isFavorite }
        val playlistTracksFlat = lib.playlists.flatMap { it.tracks } + likedSongs
        val playlistTrackIds = playlistTracksFlat.mapTo(HashSet()) { it.id }
        val offlineAllSongsPool = TrackDeduplicator.deduplicate(
            (lib.offlineTracks +
                playlistTracksFlat +
                history.recentlyPlayedTracks +
                lib.allTracks +
                remote.catalogTracks +
                extras.suggestedTracks +
                remote.searchResults +
                StarterCatalog.fullLengthMixes())
                .map { libraryById[it.id] ?: it }
                .filter {
                    it.isOfflineAvailable ||
                        it.localFilePath != null ||
                        LatestMusicApi.isFullLengthPlayableTrack(it)
                }
        ).sortedWith(
            compareByDescending<TrackEntity> { it.isOfflineAvailable || it.localFilePath != null }
                .thenByDescending { it.id in playlistTrackIds }
                .thenByDescending { it.lastPlayedAt }
        )

        val homeSource = when (lib.settings.networkMode) {
            PlaybackNetworkMode.OFFLINE_ONLY -> {
                if (nav.category == MusicCategory.ALL_SONGS || nav.category == MusicCategory.LATEST_HITS) {
                    offlineAllSongsPool
                } else {
                    val catFiltered = offlineAllSongsPool.filter {
                        TrackCategoryMatcher.detectCategory(it, nav.category) == nav.category
                    }
                    catFiltered.ifEmpty { offlineAllSongsPool }
                }
            }
            PlaybackNetworkMode.ONLINE_ONLY -> when {
                nav.category == MusicCategory.FULL_MIXES ->
                    lib.allTracks.filter {
                        (it.genre == "Full Mixes" || it.sourceType == "CATALOG") &&
                            it.streamUrl.startsWith("https://")
                    }.ifEmpty { remote.catalogTracks }
                remote.catalogTracks.isNotEmpty() -> remote.catalogTracks
                else -> lib.allTracks.filter { it.streamUrl.startsWith("https://") }
            }
            PlaybackNetworkMode.HYBRID -> when {
                nav.category == MusicCategory.FULL_MIXES ->
                    lib.allTracks.filter { it.genre == "Full Mixes" || it.sourceType == "CATALOG" }
                        .ifEmpty { remote.catalogTracks }
                remote.catalogTracks.isNotEmpty() -> remote.catalogTracks
                else -> lib.allTracks
            }
        }
        val computedHomeTracks = TrackDeduplicator.deduplicate(
            homeSource.map { libraryById[it.id] ?: it }
                .filter {
                    com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(it) &&
                        !CurrentMonthCatalogInfo.isDecemberSong(it)
                }
        )

        val trimmedQueryLower = nav.query.trim().lowercase()
        val queryTokens = trimmedQueryLower.split(Regex("\\s+")).filter { it.isNotEmpty() }
        val compactQuery = trimmedQueryLower.replace(" ", "")
        val isBrowseAllOffline = trimmedQueryLower == "all" || trimmedQueryLower == "offline" || trimmedQueryLower == "all offline"
        val effectiveOfflineSearch = lib.settings.networkMode == PlaybackNetworkMode.OFFLINE_ONLY ||
            !remote.networkStatus.isOnline
        val computedSearchTracks = when {
            effectiveOfflineSearch -> {
                if (queryTokens.isEmpty() || isBrowseAllOffline) {
                    offlineAllSongsPool
                } else {
                    offlineAllSongsPool.filter { matchesOfflineSearchQuery(it, queryTokens, compactQuery) }
                }
            }
            lib.settings.networkMode == PlaybackNetworkMode.ONLINE_ONLY -> {
                if (queryTokens.isEmpty()) {
                    emptyList()
                } else {
                    val onlineCached = lib.allTracks.filter {
                        it.streamUrl.startsWith("https://") && matchesTokens(it, queryTokens)
                    }
                    val merged = remote.searchResults + onlineCached
                    TrackDeduplicator.deduplicate(
                        merged.map { libraryById[it.id] ?: it }
                            .filter { LatestMusicApi.isFullLengthPlayableTrack(it) && it.streamUrl.startsWith("https://") }
                    )
                }
            }
            else -> {
                if (queryTokens.isEmpty()) {
                    emptyList()
                } else {
                    val offlineMatches = offlineAllSongsPool.filter { matchesOfflineSearchQuery(it, queryTokens, compactQuery) }
                    val localMatches = lib.allTracks.filter { matchesTokens(it, queryTokens) }
                    val merged = offlineMatches + remote.searchResults + localMatches
                    TrackDeduplicator.deduplicate(
                        merged.map { libraryById[it.id] ?: it }
                            .filter { LatestMusicApi.isFullLengthPlayableTrack(it) }
                    )
                }
            }
        }

        val computedSuggestedTracks = extras.suggestedTracks
            .map { libraryById[it.id] ?: it }
            .filter {
                com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(it) &&
                    !CurrentMonthCatalogInfo.isDecemberSong(it)
            }
            .distinctBy { it.id }

        val computedCatalogAlbums = if (albums.catalogAlbums.isEmpty()) {
            emptyList()
        } else {
            albums.catalogAlbums.map { album ->
                if (album.tracks.isEmpty()) {
                    album
                } else {
                    val synced = album.tracks.map { libraryById[it.id] ?: it }
                    album.copy(
                        tracks = synced,
                        expectedTrackCount = synced.size,
                        totalDurationMs = synced.sumOf { it.durationMs }
                    )
                }
            }
        }

        val computedSelectedAlbum = albums.selectedAlbum?.let { album ->
            if (album.tracks.isEmpty()) album else {
                val syncedTracks = album.tracks.map { libraryById[it.id] ?: it }
                album.copy(tracks = syncedTracks, totalDurationMs = syncedTracks.sumOf { it.durationMs })
            }
        }

        val computedActiveDownloads = if (lib.downloads.isEmpty()) {
            emptyList()
        } else {
            val dlById = HashMap<String, TrackEntity>(
                lib.allTracks.size + remote.catalogTracks.size + extras.suggestedTracks.size + remote.searchResults.size + 8
            ).apply {
                for (t in remote.searchResults) put(t.id, t)
                for (t in extras.suggestedTracks) put(t.id, t)
                for (t in remote.catalogTracks) put(t.id, t)
                albums.selectedAlbum?.tracks?.forEach { put(it.id, it) }
                for (t in lib.allTracks) put(t.id, t)
            }
            lib.downloads.entries.mapNotNull { (id, prog) ->
                dlById[id]?.let { it to prog }
            }
        }

        val likedSongsPlaylist = PlaylistWithTracks(
            playlist = PlaylistEntity(
                id = PlaylistEntity.LIKED_SONGS_ID,
                name = "Liked Songs",
                description = if (likedSongs.isEmpty()) {
                    "Tap the heart icon on any song to collect it here"
                } else {
                    "All songs you liked • Auto-synced"
                },
                accentKey = "velvet",
                createdAt = Long.MAX_VALUE
            ),
            tracks = likedSongs
        )

        val computedSelectedPlaylist = nav.selectedPlaylistId?.let { id ->
            if (id == PlaylistEntity.LIKED_SONGS_ID) {
                likedSongsPlaylist
            } else {
                lib.playlists.firstOrNull { it.playlist.id == id }
            }
        }

        MusicUiState(
            selectedTab = nav.tab,
            selectedCategory = nav.category,
            selectedEra = extras.selectedEra,
            selectedSingerGroup = artist.singerGroup,
            searchQuery = nav.query,
            isLoadingCatalog = remote.isLoadingCatalog,
            isRefreshingHome = history.isRefreshingHome,
            isShowingTrendingRefresh = history.isShowingTrendingRefresh,
            isLoadingMoreCatalog = extras.isLoadingMoreCatalog,
            hasMoreCatalogSongs = history.hasMoreCatalogSongs,
            isSearchingOnline = remote.isSearchingOnline,
            isLoadingAlbumTracks = albums.isLoadingAlbumTracks,
            isLoadingArtist = artist.isLoadingArtist,
            isLoadingSuggestions = extras.isLoadingSuggestions,
            isSyncingSpotify = spotify.isSyncing,
            selectedSuggestionVibe = extras.selectedSuggestionVibe,
            isOnline = remote.networkStatus.isOnline,
            isWeakConnection = remote.networkStatus.isWeakConnection,
            catalogTracks = remote.catalogTracks,
            catalogAlbums = albums.catalogAlbums,
            suggestedTracks = extras.suggestedTracks,
            searchResults = remote.searchResults,
            searchAlbums = albums.searchAlbums,
            searchArtists = artist.searchArtists,
            selectedAlbum = albums.selectedAlbum,
            selectedArtist = artist.selectedArtist,
            artistLofiFilterEnabled = artist.artistLofiFilterEnabled,
            spotifySession = spotify.session,
            spotifySavedTracks = spotify.savedTracks,
            spotifyPlaylists = spotify.playlists,
            allLibraryTracks = lib.allTracks,
            offlineTracks = lib.offlineTracks,
            recentlyPlayedTracks = history.recentlyPlayedTracks,
            searchHistory = history.searchHistory,
            playlists = lib.playlists,
            likedSongsPlaylist = likedSongsPlaylist,
            selectedPlaylistId = nav.selectedPlaylistId,
            settings = lib.settings,
            downloadProgress = lib.downloads,
            offlineStorageBytes = albums.offlineStorageBytes,
            playback = playback,
            isFullPlayerOpen = nav.isFullPlayerOpen,
            featuredSingersForGroup = featuredSingers,
            displayedSelectedArtist = computedArtist,
            displayedHomeTracks = computedHomeTracks,
            displayedSearchTracks = computedSearchTracks,
            displayedSuggestedTracks = computedSuggestedTracks,
            displayedCatalogAlbums = computedCatalogAlbums,
            displayedSelectedAlbum = computedSelectedAlbum,
            activeDownloadingTracks = computedActiveDownloads,
            selectedPlaylist = computedSelectedPlaylist,
            currentTrackLyrics = lyrics.lyrics,
            selectedLyricsLanguage = lyrics.selectedLanguage,
            isHomeLyricsExpanded = lyrics.isExpanded,
            isTranslatingLyrics = lyrics.isTranslating
        )
    }
        .flowOn(Dispatchers.Default)
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000L),
            initialValue = MusicUiState()
        )

    init {
        LyricsService.init(application)
        syncWeakSignalFlags(_isWeakConnection.value)
        playerController.setIsOnlineProvider { _isOnline.value }
        playerController.connect()
        registerNetworkCallback(application)

        viewModelScope.launch {
            repository.ensureStarterData()
            repository.loadLastPlaybackSnapshot()?.let { restored ->
                playerController.restoreLastPlayedQueue(
                    tracks = restored.queue,
                    startIndex = restored.startIndex,
                    positionMs = restored.positionMs,
                    albumTitle = restored.albumTitle
                )
            }
            refreshStorageUsage()
            scheduleBackgroundOfflineCache(StarterCatalog.fullLengthMixes())
            if (hasAutoRefreshedHomeInProcess.compareAndSet(false, true)) {
                val launchSeed = ((System.currentTimeMillis() / 1000L) % 97L).toInt() + 1
                categoryRefreshSeeds[MusicCategory.LATEST_HITS] = launchSeed
                _selectedCategory.value = MusicCategory.ALL_SONGS
                _isShowingTrendingRefresh.value = true
                loadCategory(
                    category = MusicCategory.LATEST_HITS,
                    isManualRefresh = true,
                    refreshSeed = launchSeed,
                    era = SongEra.NEW,
                    excludePreviousTracks = false,
                    refreshToastLabel = "New & Trending"
                )
            } else {
                loadCategory(_selectedCategory.value)
            }
        }

        viewModelScope.launch {
            repository.userSettings.distinctUntilChanged().collect { settings ->
                val powerSaverOn = isSystemPowerSaveMode(application)
                playerController.applyEcoBatteryMode(settings.ecoBatteryMode || powerSaverOn)
                playerController.applyAutoNextEnabled(settings.autoNextEnabled)
                playerController.applySoundQualityProfile(settings.soundQualityProfile)
                playerController.applyDolbyAtmosEnabled(settings.dolbyAtmosEnabled)
                playerController.applySmoothFadeEnabled(settings.smoothFadeEnabled)
            }
        }

        viewModelScope.launch {
            repository.spotifySessionState.distinctUntilChanged().collect { session ->
                if (session.isConnected && _spotifySavedTracks.value.isEmpty() && !_isSyncingSpotify.value) {
                    syncSpotifyLibrary(showToast = false)
                }
            }
        }

        viewModelScope.launch {
            playerController.playbackState
                .distinctUntilChanged { old, new -> old.errorMessage == new.errorMessage }
                .collect { playback ->
                    playback.errorMessage?.let { msg ->
                        _snackbarMessages.tryEmit(msg)
                        playerController.clearError()
                    }
                }
        }

        viewModelScope.launch {
            playerController.playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { track ->
                    lyricsTranslationJob?.cancel()
                    _isTranslatingLyrics.value = false
                    _selectedLyricsLanguage.value = LyricLanguage.ORIGINAL
                    if (track == null) {
                        _currentTrackLyrics.value = null
                    } else {
                        _currentTrackLyrics.value = null
                        val lyrics = LyricsService.getLyricsForTrack(track)
                        // Guard against stale emission if track changed while fetching
                        if (playerController.playbackState.value.currentTrack?.id == track.id) {
                            val activeLang = _selectedLyricsLanguage.value
                            if (activeLang != LyricLanguage.ORIGINAL) {
                                _isTranslatingLyrics.value = true
                                val translated = LyricsService.translateLyricsIfNeeded(lyrics, activeLang)
                                if (playerController.playbackState.value.currentTrack?.id == track.id) {
                                    _currentTrackLyrics.value = translated
                                }
                                _isTranslatingLyrics.value = false
                            } else {
                                _currentTrackLyrics.value = lyrics
                            }
                        }
                    }
                }
        }
    }

    fun onForegroundChanged(isForeground: Boolean) {
        playerController.setForegroundUiActive(isForeground)
        if (isForeground) {
            val powerSaverOn = isSystemPowerSaveMode(getApplication())
            playerController.applyEcoBatteryMode(uiState.value.settings.ecoBatteryMode || powerSaverOn)
        } else {
            playerController.persistCurrentSnapshotNow()
        }
    }

    private fun isSystemPowerSaveMode(context: Context): Boolean {
        return try {
            val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
            pm.isPowerSaveMode
        } catch (_: Exception) {
            false
        }
    }

    fun selectTab(tab: MainTab) {
        _selectedTab.value = tab
        if (tab != MainTab.PLAYLISTS) {
            _selectedPlaylistId.value = null
        }
    }

    fun openSearchFromHome() {
        _selectedAlbum.value = null
        _selectedArtist.value = null
        _selectedPlaylistId.value = null
        _selectedTab.value = MainTab.SEARCH
        _searchFocusNonce.value = _searchFocusNonce.value + 1
    }

    fun consumeSearchFocusRequest() {
        _searchFocusNonce.value = 0
    }

    fun openFullPlayer() {
        if (uiState.value.playback.currentTrack != null) {
            _isFullPlayerOpen.value = true
        }
    }

    fun closeFullPlayer() {
        _isFullPlayerOpen.value = false
    }

    fun openPlaylist(playlistId: Long) {
        _selectedPlaylistId.value = playlistId
    }

    fun closePlaylistDetail() {
        _selectedPlaylistId.value = null
    }

    fun openAlbum(album: MusicAlbum) {
        _selectedAlbum.value = album
        if (album.tracks.isEmpty()) {
            viewModelScope.launch {
                _isLoadingAlbumTracks.value = true
                repository.fetchAlbumTracks(album)
                    .onSuccess { fetchedTracks ->
                        val enriched = album.copy(
                            tracks = fetchedTracks,
                            expectedTrackCount = fetchedTracks.size,
                            totalDurationMs = fetchedTracks.sumOf { it.durationMs }
                        )
                        _selectedAlbum.value = enriched
                        _catalogAlbums.value = _catalogAlbums.value.map { if (it.id == enriched.id) enriched else it }
                        _searchAlbums.value = _searchAlbums.value.map { if (it.id == enriched.id) enriched else it }
                    }
                    .onFailure { err ->
                        _snackbarMessages.tryEmit(err.message ?: "Could not load album tracks")
                    }
                _isLoadingAlbumTracks.value = false
            }
        }
    }

    fun closeAlbum() {
        _selectedAlbum.value = null
        _isLoadingAlbumTracks.value = false
    }

    fun selectSingerGroup(group: SingerGroup) {
        _selectedSingerGroup.value = group
    }

    fun openArtist(artist: MusicArtist, initialLofi: Boolean = false) {
        artistJob?.cancel()
        artistLoadMoreJob?.cancel()
        _selectedAlbum.value = null
        _selectedArtist.value = artist
        _artistLofiFilterEnabled.value = initialLofi
        currentArtistPage = 3
        currentArtistLofiPage = 2
        _hasMoreArtistAllSongs.value = true
        _hasMoreArtistLofiSongs.value = true
        _isLoadingMoreArtist.value = false
        _isRefreshingArtist.value = false
        artistJob = viewModelScope.launch {
            _isLoadingArtist.value = true
            repository.fetchArtistProfile(artist)
                .onSuccess { enriched ->
                    if (_selectedArtist.value?.id == artist.id || _selectedArtist.value?.name == artist.name) {
                        _selectedArtist.value = enriched
                        _hasMoreArtistAllSongs.value = enriched.tracks.isNotEmpty()
                        _hasMoreArtistLofiSongs.value = enriched.lofiTracks.isNotEmpty()
                    }
                }
                .onFailure {
                    _snackbarMessages.tryEmit("Could not load songs for ${artist.name} right now")
                }
            _isLoadingArtist.value = false
        }
    }

    fun refreshSelectedArtist() {
        val current = _selectedArtist.value ?: return
        if (_isRefreshingArtist.value) return
        artistJob?.cancel()
        artistLoadMoreJob?.cancel()
        currentArtistPage = 3
        currentArtistLofiPage = 2
        _hasMoreArtistAllSongs.value = true
        _hasMoreArtistLofiSongs.value = true
        _isLoadingMoreArtist.value = false
        artistJob = viewModelScope.launch {
            _isRefreshingArtist.value = true
            repository.fetchArtistProfile(current)
                .onSuccess { enriched ->
                    if (_selectedArtist.value?.id == current.id || _selectedArtist.value?.name == current.name) {
                        _selectedArtist.value = enriched
                        _hasMoreArtistAllSongs.value = enriched.tracks.isNotEmpty()
                        _hasMoreArtistLofiSongs.value = enriched.lofiTracks.isNotEmpty()
                        _snackbarMessages.tryEmit(
                            "Refreshed ${enriched.name} • ${enriched.tracks.size} songs & ${enriched.lofiTracks.size} Lo-Fi"
                        )
                    }
                }
                .onFailure {
                    _snackbarMessages.tryEmit("Could not refresh ${current.name} right now")
                }
            _isRefreshingArtist.value = false
        }
    }

    fun loadMoreArtistTracks() {
        val current = _selectedArtist.value ?: return
        val lofiMode = _artistLofiFilterEnabled.value
        val hasMoreForTab = if (lofiMode) _hasMoreArtistLofiSongs.value else _hasMoreArtistAllSongs.value
        if (_isLoadingArtist.value || _isLoadingMoreArtist.value || !hasMoreForTab) return
        if (uiState.value.settings.offlineOnlyMode || !_isOnline.value) return

        artistLoadMoreJob = viewModelScope.launch {
            _isLoadingMoreArtist.value = true
            if (lofiMode) {
                val nextLofiPage = currentArtistLofiPage + 1
                val existingIds = current.lofiTracks.map { it.id }.toSet()
                val existingTitles = TrackDeduplicator.titleKeysOf(current.lofiTracks)
                repository.fetchMoreArtistLofiTracks(
                    artist = current,
                    page = nextLofiPage,
                    excludeIds = existingIds,
                    excludeTitleKeys = existingTitles
                ).onSuccess { extra ->
                    val active = _selectedArtist.value
                    if (active != null && (active.id == current.id || active.name == current.name)) {
                        currentArtistLofiPage = nextLofiPage
                        val brandNew = TrackDeduplicator.deduplicate(
                            tracks = extra,
                            excludeIds = active.lofiTracks.map { it.id }.toSet(),
                            excludeTitleKeys = TrackDeduplicator.titleKeysOf(active.lofiTracks)
                        )
                        if (brandNew.isNotEmpty()) {
                            repository.cacheTracks(brandNew)
                            _selectedArtist.value = active.copy(lofiTracks = active.lofiTracks + brandNew)
                        } else {
                            _hasMoreArtistLofiSongs.value = false
                        }
                    }
                }
            } else {
                val nextPage = currentArtistPage + 1
                val existingIds = current.tracks.map { it.id }.toSet()
                val existingTitles = TrackDeduplicator.titleKeysOf(current.tracks)
                repository.fetchMoreArtistTracks(
                    artist = current,
                    page = nextPage,
                    excludeIds = existingIds,
                    excludeTitleKeys = existingTitles
                ).onSuccess { extra ->
                    val active = _selectedArtist.value
                    if (active != null && (active.id == current.id || active.name == current.name)) {
                        currentArtistPage = nextPage
                        val brandNew = TrackDeduplicator.deduplicate(
                            tracks = extra,
                            excludeIds = active.tracks.map { it.id }.toSet(),
                            excludeTitleKeys = TrackDeduplicator.titleKeysOf(active.tracks)
                        )
                        if (brandNew.isNotEmpty()) {
                            val existingLofiIds = active.lofiTracks.map { it.id }.toSet()
                            val existingLofiBaseKeys = active.lofiTracks
                                .map { com.example.data.remote.LatestMusicApi.lofiBaseTitleKey(it.title) }
                                .filter { it.isNotEmpty() }
                                .toSet()
                            val lofiVersions = brandNew
                                .filter {
                                    com.example.data.remote.LatestMusicApi.lofiBaseTitleKey(it.title) !in existingLofiBaseKeys
                                }
                                .map { com.example.data.remote.LatestMusicApi.toLofiVersionTrack(it) }
                                .filter { it.id !in existingLofiIds }
                            if (lofiVersions.isNotEmpty()) {
                                repository.cacheTracks(lofiVersions)
                            }
                            _selectedArtist.value = active.copy(
                                tracks = active.tracks + brandNew,
                                lofiTracks = active.lofiTracks + lofiVersions
                            )
                        } else {
                            _hasMoreArtistAllSongs.value = false
                        }
                    }
                }
            }
            _isLoadingMoreArtist.value = false
        }
    }

    fun closeArtist() {
        artistJob?.cancel()
        artistLoadMoreJob?.cancel()
        _selectedArtist.value = null
        _isLoadingArtist.value = false
        _isRefreshingArtist.value = false
        _isLoadingMoreArtist.value = false
    }

    fun setArtistLofiFilter(enabled: Boolean) {
        if (_artistLofiFilterEnabled.value != enabled) {
            artistLoadMoreJob?.cancel()
            _isLoadingMoreArtist.value = false
            _artistLofiFilterEnabled.value = enabled
        }
    }

    suspend fun buildSpotifyAuthorizeIntent(): Result<Intent> {
        return repository.spotifyAuth.buildAuthorizeIntent()
    }

    fun handleSpotifyCallbackUri(uri: Uri) {
        viewModelScope.launch {
            repository.spotifyAuth.handleAuthCallback(uri)
                .onSuccess { displayName ->
                    _snackbarMessages.tryEmit("Connected Spotify ($displayName) — loading your catalog!")
                    syncSpotifyLibrary(showToast = false)
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.message ?: "Spotify connection failed")
                }
        }
    }

    fun syncSpotifyLibrary(showToast: Boolean = true) {
        viewModelScope.launch {
            _isSyncingSpotify.value = true
            val savedDef = async { repository.fetchSpotifySavedTracks() }
            val playlistsDef = async { repository.fetchSpotifyPlaylists() }
            val savedTracks = savedDef.await().getOrDefault(emptyList())
            val playlists = playlistsDef.await().getOrDefault(emptyList())
            _spotifySavedTracks.value = savedTracks
            _spotifyPlaylists.value = playlists
            _isSyncingSpotify.value = false
            if (showToast) {
                _snackbarMessages.tryEmit("Synced Spotify: ${savedTracks.size} liked songs & ${playlists.size} playlists")
            }
        }
    }

    fun disconnectSpotify() {
        viewModelScope.launch {
            repository.spotifyAuth.disconnect()
            _spotifySavedTracks.value = emptyList()
            _spotifyPlaylists.value = emptyList()
            _snackbarMessages.tryEmit("Disconnected Spotify account")
        }
    }

    fun playAlbum(album: MusicAlbum, startIndex: Int = 0, shuffle: Boolean? = null) {
        if (album.tracks.isNotEmpty()) {
            playTracks(album.tracks, startIndex, shuffle, albumTitle = album.title)
            return
        }
        viewModelScope.launch {
            _isLoadingAlbumTracks.value = true
            repository.fetchAlbumTracks(album)
                .onSuccess { fetchedTracks ->
                    val enriched = album.copy(
                        tracks = fetchedTracks,
                        expectedTrackCount = fetchedTracks.size,
                        totalDurationMs = fetchedTracks.sumOf { it.durationMs }
                    )
                    if (_selectedAlbum.value?.id == enriched.id) {
                        _selectedAlbum.value = enriched
                    }
                    _catalogAlbums.value = _catalogAlbums.value.map { if (it.id == enriched.id) enriched else it }
                    _searchAlbums.value = _searchAlbums.value.map { if (it.id == enriched.id) enriched else it }
                    playTracks(fetchedTracks, startIndex, shuffle, albumTitle = enriched.title)
                }
                .onFailure {
                    _snackbarMessages.tryEmit("Unable to load tracks for \"${album.title}\"")
                }
            _isLoadingAlbumTracks.value = false
        }
    }

    fun downloadAlbumForOffline(album: MusicAlbum) {
        viewModelScope.launch {
            val tracks = if (album.tracks.isNotEmpty()) {
                album.tracks
            } else {
                repository.fetchAlbumTracks(album).getOrDefault(emptyList())
            }
            val toDownload = tracks.filter { !it.isOfflineAvailable && it.streamUrl.startsWith("https://") }
            if (toDownload.isEmpty()) {
                _snackbarMessages.tryEmit("All tracks in \"${album.title}\" are already saved offline")
                return@launch
            }
            _snackbarMessages.tryEmit("Downloading ${toDownload.size} album tracks to Download List…")
            var success = 0
            for (track in toDownload) {
                repository.downloadTrackForOffline(track).onSuccess { updated ->
                    playerController.updateTrackMetadataInQueue(updated)
                    success++
                }
            }
            refreshStorageUsage()
            _snackbarMessages.tryEmit("Saved $success of ${toDownload.size} album tracks offline")
        }
    }

    fun suggestNewMusic(
        vibe: String = _selectedSuggestionVibe.value,
        showToast: Boolean = true
    ) {
        val vibeChanged = _selectedSuggestionVibe.value != vibe
        _selectedSuggestionVibe.value = vibe
        if (vibeChanged) {
            seenSuggestedIds.clear()
            seenSuggestedTitles.clear()
        }
        if (uiState.value.settings.offlineOnlyMode || !_isOnline.value) {
            val shuffledOffline = uiState.value.offlineTracks.shuffled()
            _suggestedTracks.value = shuffledOffline
            if (showToast) {
                _snackbarMessages.tryEmit("Shuffled fresh picks from your Download List")
            }
            return
        }
        viewModelScope.launch {
            _isLoadingSuggestions.value = true
            val homeIds = _catalogTracks.value.map { it.id }.toSet()
            val homeTitles = TrackDeduplicator.titleKeysOf(_catalogTracks.value)
            val excludeIds = seenSuggestedIds + homeIds
            val excludeTitles = seenSuggestedTitles + homeTitles
            suggestionSeed++
            repository.fetchSuggestedNewMusic(
                seed = suggestionSeed,
                vibeFilter = vibe,
                excludeIds = excludeIds,
                excludeTitleKeys = excludeTitles
            ).onSuccess { tracks ->
                val freshUnique = TrackDeduplicator.deduplicate(tracks, excludeIds, excludeTitles)
                if (freshUnique.isNotEmpty()) {
                    seenSuggestedIds.addAll(freshUnique.map { it.id })
                    seenSuggestedTitles.addAll(TrackDeduplicator.titleKeysOf(freshUnique))
                    _suggestedTracks.value = freshUnique
                    if (showToast) {
                        _snackbarMessages.tryEmit("Fresh $vibe picks ready (${freshUnique.size} unique songs)")
                    }
                } else if (tracks.isNotEmpty()) {
                    _suggestedTracks.value = TrackDeduplicator.deduplicate(tracks)
                    if (showToast) {
                        _snackbarMessages.tryEmit("Fresh $vibe picks ready (${_suggestedTracks.value.size} songs)")
                    }
                }
            }.onFailure {
                if (showToast) {
                    _snackbarMessages.tryEmit("Could not load new suggestions right now")
                }
            }
            _isLoadingSuggestions.value = false
        }
    }

    fun selectCategory(category: MusicCategory) {
        _selectedCategory.value = category
        _isShowingTrendingRefresh.value = false
        val eraForCategory = if (category == MusicCategory.OLD_HINDI) SongEra.OLD else _selectedEra.value
        loadCategory(category, isManualRefresh = false, era = eraForCategory)
    }

    /**
     * Double-tapping any category/section chip refreshes ONLY that exact section with its
     * New & Trending songs (Hindi -> New & Trending Hindi, Bhojpuri -> New & Trending Bhojpuri, etc.).
     */
    fun refreshCategorySection(category: MusicCategory) {
        val wasSameCategory = _selectedCategory.value == category
        _selectedCategory.value = category
        val fetchCategory = if (category == MusicCategory.ALL_SONGS || category == MusicCategory.LATEST_HITS) {
            MusicCategory.LATEST_HITS
        } else {
            category
        }
        val nextSeed = (categoryRefreshSeeds[fetchCategory] ?: 0) + 1
        categoryRefreshSeeds[fetchCategory] = nextSeed
        _hasMoreCatalogSongs.value = fetchCategory != MusicCategory.FULL_MIXES
        _isShowingTrendingRefresh.value = true
        val effectiveEra = if (fetchCategory == MusicCategory.OLD_HINDI) SongEra.OLD else SongEra.NEW
        val toastLabel = if (category == MusicCategory.ALL_SONGS || category == MusicCategory.LATEST_HITS) {
            "New & Trending"
        } else {
            "New & Trending ${category.label}"
        }
        loadCategory(
            category = fetchCategory,
            isManualRefresh = true,
            refreshSeed = nextSeed,
            era = effectiveEra,
            excludePreviousTracks = wasSameCategory,
            refreshToastLabel = toastLabel
        )
    }

    fun selectEra(era: SongEra) {
        if (_selectedEra.value == era && !_isShowingTrendingRefresh.value) return
        _selectedEra.value = era
        _isShowingTrendingRefresh.value = false
        val category = _selectedCategory.value
        loadCategory(category, isManualRefresh = false, era = era)
    }

    /**
     * Pull-down refresh keeps the active section selected and loads fresh
     * New & Trending songs specifically for THAT active section (All Songs -> All New & Trending,
     * Hindi -> New & Trending Hindi, Bhojpuri -> New & Trending Bhojpuri, etc.).
     */
    fun refreshCurrentCategory() {
        if (_isRefreshingHome.value) return
        refreshCategorySection(_selectedCategory.value)
    }

    fun refreshCategoryRecommendations() {
        val activeCategory = _selectedCategory.value
        val nextSeed = (trendingRecRefreshSeeds[activeCategory] ?: 0) + 1
        trendingRecRefreshSeeds[activeCategory] = nextSeed

        if (uiState.value.settings.offlineOnlyMode || !_isOnline.value) {
            val currentIds = _suggestedTracks.value.map { it.id }.toSet()
            val offlinePool = uiState.value.offlineTracks
            val unseenOffline = offlinePool.filter { it.id !in currentIds }
            val rotatedOffline = if (unseenOffline.size >= 4) {
                (unseenOffline.shuffled() + offlinePool.filter { it.id in currentIds }.shuffled()).take(12)
            } else {
                offlinePool.shuffled().take(12)
            }
            if (rotatedOffline.isNotEmpty()) {
                _suggestedTracks.value = rotatedOffline
            }
            _snackbarMessages.tryEmit("Shuffled offline recommendations (#$nextSeed)")
            return
        }

        categoryRecommendationJob?.cancel()
        lateinit var jobRef: Job
        jobRef = viewModelScope.launch {
            _isLoadingSuggestions.value = true
            try {
                val seenIdsQueue = seenTrendingRecIdsByCategory.getOrPut(activeCategory) { ArrayDeque() }
                val seenTitlesQueue = seenTrendingRecTitlesByCategory.getOrPut(activeCategory) { ArrayDeque() }
                val excludeIds = _catalogTracks.value.map { it.id }.toSet() +
                    _suggestedTracks.value.map { it.id }.toSet() +
                    seenIdsQueue.toSet()
                val excludeTitles = TrackDeduplicator.titleKeysOf(_catalogTracks.value + _suggestedTracks.value) +
                    seenTitlesQueue.toSet()

                repository.fetchCategoryTrendingRecommended(
                    category = activeCategory,
                    refreshSeed = nextSeed,
                    excludeIds = excludeIds,
                    excludeTitleKeys = excludeTitles
                ).onSuccess { rawRecs ->
                    val recs = rawRecs.filterNot { CurrentMonthCatalogInfo.isDecemberSong(it) }
                    if (_selectedCategory.value == activeCategory && recs.isNotEmpty()) {
                        recs.forEach { track ->
                            seenIdsQueue.addLast(track.id)
                            while (seenIdsQueue.size > 96) seenIdsQueue.removeFirst()
                            val tKey = TrackDeduplicator.titleKeysOf(listOf(track)).firstOrNull()
                            if (tKey != null) {
                                seenTitlesQueue.addLast(tKey)
                                while (seenTitlesQueue.size > 96) seenTitlesQueue.removeFirst()
                            }
                        }
                        _suggestedTracks.value = recs
                        val label = if (activeCategory == MusicCategory.ALL_SONGS) "Trending" else "${activeCategory.label} Trending"
                        _snackbarMessages.tryEmit("Refreshed $label (#$nextSeed • ${recs.size} songs)")
                    }
                }.onFailure {
                    // Graceful fallback from local/cached tracks not currently shown if network briefly fails
                    val currentIds = _suggestedTracks.value.map { it.id }.toSet()
                    val fallback = (uiState.value.allLibraryTracks + _catalogTracks.value)
                        .distinctBy { it.id }
                        .filterNot { CurrentMonthCatalogInfo.isDecemberSong(it) }
                        .filter { it.id !in currentIds }
                        .shuffled()
                        .take(12)
                    if (fallback.isNotEmpty()) {
                        _suggestedTracks.value = fallback
                        _snackbarMessages.tryEmit("Refreshed recommendations (#$nextSeed)")
                    } else {
                        _snackbarMessages.tryEmit("Could not refresh recommendations right now")
                    }
                }
            } finally {
                if (categoryRecommendationJob === jobRef) {
                    _isLoadingSuggestions.value = false
                }
            }
        }
        categoryRecommendationJob = jobRef
    }

    /**
     * Silently refreshes the active Home category feed and Trending Recommended strip
     * with a rotated seed so fresh non-December songs keep rotating without toast spam.
     */
    fun autoRefreshHomeFeedIfIdle() {
        if (_isLoadingCatalog.value || _isRefreshingHome.value || _isLoadingSuggestions.value) return
        if (!_isOnline.value || uiState.value.settings.networkMode == PlaybackNetworkMode.OFFLINE_ONLY) return
        val activeCategory = _selectedCategory.value
        val fetchCategory = if (activeCategory == MusicCategory.ALL_SONGS || activeCategory == MusicCategory.LATEST_HITS) {
            MusicCategory.LATEST_HITS
        } else {
            activeCategory
        }
        val nextSeed = (categoryRefreshSeeds[fetchCategory] ?: 0) + 1
        categoryRefreshSeeds[fetchCategory] = nextSeed
        trendingRecRefreshSeeds[activeCategory] = (trendingRecRefreshSeeds[activeCategory] ?: 0) + 1
        val effectiveEra = if (fetchCategory == MusicCategory.OLD_HINDI) SongEra.OLD else _selectedEra.value
        loadCategory(
            category = fetchCategory,
            isManualRefresh = false,
            refreshSeed = nextSeed,
            era = effectiveEra,
            excludePreviousTracks = true,
            refreshToastLabel = activeCategory.label
        )
    }

    /**
     * Automatically fetches the next page & query batch when scrolling up toward the end
     * of the Home song list and appends ONLY brand-new, non-repeating songs.
     */
    fun loadMoreCategoryTracks(silent: Boolean = true) {
        if (_isLoadingMoreCatalog.value || _isLoadingCatalog.value || !_hasMoreCatalogSongs.value) return
        if (uiState.value.settings.offlineOnlyMode || !_isOnline.value) {
            if (!silent) {
                _snackbarMessages.tryEmit("Connect to the internet to load more songs")
            }
            return
        }
        val selectedCategorySnapshot = _selectedCategory.value
        val trendingModeSnapshot = _isShowingTrendingRefresh.value
        val fetchCategory = if (trendingModeSnapshot &&
            (selectedCategorySnapshot == MusicCategory.ALL_SONGS || selectedCategorySnapshot == MusicCategory.LATEST_HITS)
        ) {
            MusicCategory.LATEST_HITS
        } else {
            selectedCategorySnapshot
        }
        if (fetchCategory == MusicCategory.FULL_MIXES) return
        val eraSnapshot = _selectedEra.value

        viewModelScope.launch {
            _isLoadingMoreCatalog.value = true
            val currentList = _catalogTracks.value
            val existingIds = currentList.map { it.id }.toSet()
            val existingTitles = TrackDeduplicator.titleKeysOf(currentList)
            val nextPage = currentCatalogPage + 1
            val effectiveEra = when {
                fetchCategory == MusicCategory.OLD_HINDI -> SongEra.OLD
                trendingModeSnapshot -> SongEra.NEW
                else -> eraSnapshot
            }
            val seed = categoryRefreshSeeds[fetchCategory] ?: 0

            repository.fetchLatestCategory(
                category = fetchCategory,
                refreshSeed = seed,
                excludeIds = existingIds,
                excludeTitleKeys = existingTitles,
                era = effectiveEra,
                page = nextPage,
                strictExclude = true
            ).onSuccess { fetched ->
                // Guard against stale response if user switched category or era mid-fetch
                if (_selectedCategory.value == selectedCategorySnapshot &&
                    _selectedEra.value == eraSnapshot &&
                    _isShowingTrendingRefresh.value == trendingModeSnapshot
                ) {
                    val brandNew = TrackDeduplicator.deduplicate(fetched, existingIds, existingTitles)
                        .filterNot { CurrentMonthCatalogInfo.isDecemberSong(it) }
                    currentCatalogPage = nextPage
                    if (brandNew.isNotEmpty()) {
                        val combined = currentList + brandNew
                        _catalogTracks.value = combined
                        if (!silent) {
                            _snackbarMessages.tryEmit("Added ${brandNew.size} more songs (${combined.size} total)")
                        }
                    } else {
                        _hasMoreCatalogSongs.value = false
                    }
                }
            }.onFailure {
                if (!silent) {
                    _snackbarMessages.tryEmit("Could not load more songs right now")
                }
            }
            _isLoadingMoreCatalog.value = false
        }
    }

    private fun loadCategory(
        category: MusicCategory,
        isManualRefresh: Boolean = false,
        refreshSeed: Int = categoryRefreshSeeds[category] ?: 0,
        era: SongEra = _selectedEra.value,
        excludePreviousTracks: Boolean = isManualRefresh,
        refreshToastLabel: String = category.label
    ) {
        catalogLoadJob?.cancel()
        catalogLoadJob = viewModelScope.launch {
            currentCatalogPage = 1
            _hasMoreCatalogSongs.value = category != MusicCategory.FULL_MIXES

            // Offline-Only Mode skips network calls and shows Download List instantly
            if (uiState.value.settings.networkMode == PlaybackNetworkMode.OFFLINE_ONLY) {
                _isLoadingCatalog.value = false
                _isRefreshingHome.value = false
                _suggestedTracks.value = uiState.value.offlineTracks.shuffled().take(12)
                if (isManualRefresh) {
                    _snackbarMessages.tryEmit("Offline Mode: ${uiState.value.offlineTracks.size} saved songs ready")
                }
                return@launch
            }

            // Instant cached warm-up so Home never looks blank on 1-bar / weak cellular signal
            if (!isManualRefresh) {
                val cachedPool = uiState.value.allLibraryTracks.ifEmpty { StarterCatalog.fullLengthMixes() }
                val warmTracks = if (category == MusicCategory.ALL_SONGS || category == MusicCategory.LATEST_HITS) {
                    cachedPool
                } else {
                    cachedPool.filter { TrackCategoryMatcher.detectCategory(it, category) == category }
                        .ifEmpty { cachedPool }
                }
                if (warmTracks.isNotEmpty() && _catalogTracks.value.isEmpty()) {
                    _catalogTracks.value = TrackDeduplicator.deduplicate(warmTracks)
                        .filterNot { CurrentMonthCatalogInfo.isDecemberSong(it) }
                        .take(24)
                }
            }

            _isLoadingCatalog.value = true
            _isRefreshingHome.value = isManualRefresh

            val excludeIds = if (excludePreviousTracks) {
                _catalogTracks.value.map { it.id }.toSet()
            } else {
                emptySet()
            }
            val excludeTitles = if (excludePreviousTracks) {
                TrackDeduplicator.titleKeysOf(_catalogTracks.value)
            } else {
                emptySet()
            }
            val effectiveEra = if (category == MusicCategory.OLD_HINDI) SongEra.OLD else era
            val weakSignal = _isWeakConnection.value

            var loadedTracks = emptyList<TrackEntity>()
            if (weakSignal) {
                // On 1-bar weak cellular, prioritize Home songs first without concurrent albums/recs congestion
                repository.fetchLatestCategory(
                    category = category,
                    refreshSeed = refreshSeed,
                    excludeIds = excludeIds,
                    excludeTitleKeys = excludeTitles,
                    era = effectiveEra,
                    page = 1,
                    strictExclude = false
                ).onSuccess { tracks ->
                    val uniqueTracks = TrackDeduplicator.deduplicate(tracks)
                        .filterNot { CurrentMonthCatalogInfo.isDecemberSong(it) }
                    loadedTracks = uniqueTracks
                    if (uniqueTracks.isNotEmpty()) {
                        _catalogTracks.value = uniqueTracks
                    }
                    if (isManualRefresh) {
                        _snackbarMessages.tryEmit("Refreshed $refreshToastLabel (1-Bar Fast Mode • ${uniqueTracks.size} songs)")
                    }
                }.onFailure {
                    applyCategoryCacheFallback(category, isManualRefresh, refreshToastLabel)
                }
                _isLoadingCatalog.value = false
                if (isManualRefresh) {
                    _isRefreshingHome.value = false
                }

                // Now gently fetch recommendations & albums sequentially after Home tracks render
                _isLoadingSuggestions.value = true
                repository.fetchCategoryTrendingRecommended(
                    category = category,
                    refreshSeed = refreshSeed
                ).onSuccess { rawRecs ->
                    val recs = rawRecs.filterNot { CurrentMonthCatalogInfo.isDecemberSong(it) }
                    val loadedIds = loadedTracks.map { it.id }.toSet()
                    val loadedTitles = TrackDeduplicator.titleKeysOf(loadedTracks)
                    val distinctRecs = TrackDeduplicator.deduplicate(
                        tracks = recs,
                        excludeIds = loadedIds,
                        excludeTitleKeys = loadedTitles
                    )
                    _suggestedTracks.value = if (distinctRecs.size >= 5) distinctRecs else recs
                }
                _isLoadingSuggestions.value = false

                repository.fetchLatestAlbums(category, loadedTracks, refreshSeed = refreshSeed, era = effectiveEra)
                    .onSuccess { albums ->
                        if (albums.isNotEmpty()) _catalogAlbums.value = albums
                    }
            } else {
                val tracksDeferred = async {
                    repository.fetchLatestCategory(
                        category = category,
                        refreshSeed = refreshSeed,
                        excludeIds = excludeIds,
                        excludeTitleKeys = excludeTitles,
                        era = effectiveEra,
                        page = 1,
                        strictExclude = false
                    )
                }
                val trendingRecsDeferred = async {
                    _isLoadingSuggestions.value = true
                    repository.fetchCategoryTrendingRecommended(
                        category = category,
                        refreshSeed = refreshSeed
                    )
                }
                val earlyAlbumsDeferred = async {
                    repository.fetchLatestAlbums(category, emptyList(), refreshSeed = refreshSeed, era = effectiveEra)
                }

                tracksDeferred.await().onSuccess { tracks ->
                    val uniqueTracks = TrackDeduplicator.deduplicate(tracks)
                        .filterNot { CurrentMonthCatalogInfo.isDecemberSong(it) }
                    loadedTracks = uniqueTracks
                    if (uniqueTracks.isNotEmpty()) {
                        _catalogTracks.value = uniqueTracks
                    }
                    if (isManualRefresh) {
                        _snackbarMessages.tryEmit("Refreshed $refreshToastLabel • ${uniqueTracks.size} songs")
                    }
                }.onFailure {
                    applyCategoryCacheFallback(category, isManualRefresh, refreshToastLabel)
                }
                _isLoadingCatalog.value = false
                if (isManualRefresh) {
                    _isRefreshingHome.value = false
                }

                trendingRecsDeferred.await().onSuccess { rawRecs ->
                    val recs = rawRecs.filterNot { CurrentMonthCatalogInfo.isDecemberSong(it) }
                    val loadedIds = loadedTracks.map { it.id }.toSet()
                    val loadedTitles = TrackDeduplicator.titleKeysOf(loadedTracks)
                    val distinctRecs = TrackDeduplicator.deduplicate(
                        tracks = recs,
                        excludeIds = loadedIds,
                        excludeTitleKeys = loadedTitles
                    )
                    _suggestedTracks.value = if (distinctRecs.size >= 5) distinctRecs else recs
                }
                _isLoadingSuggestions.value = false

                val earlyAlbums = earlyAlbumsDeferred.await().getOrDefault(emptyList())
                if (earlyAlbums.isNotEmpty()) {
                    _catalogAlbums.value = earlyAlbums
                } else if (loadedTracks.isNotEmpty()) {
                    repository.fetchLatestAlbums(category, loadedTracks, refreshSeed = refreshSeed, era = effectiveEra)
                        .onSuccess { albums ->
                            _catalogAlbums.value = albums
                        }
                }
            }
        }
    }

    private fun applyCategoryCacheFallback(
        category: MusicCategory,
        isManualRefresh: Boolean,
        refreshToastLabel: String
    ) {
        val cachedPool = uiState.value.allLibraryTracks.ifEmpty { StarterCatalog.fullLengthMixes() }
        val matched = if (category == MusicCategory.ALL_SONGS || category == MusicCategory.LATEST_HITS) {
            cachedPool
        } else {
            cachedPool.filter { TrackCategoryMatcher.detectCategory(it, category) == category }
                .ifEmpty { cachedPool }
        }
        if (matched.isNotEmpty()) {
            _catalogTracks.value = TrackDeduplicator.deduplicate(matched)
                .filterNot { CurrentMonthCatalogInfo.isDecemberSong(it) }
        }
        if (!_isOnline.value) {
            _snackbarMessages.tryEmit("Offline mode: showing cached & downloaded tracks.")
        } else if (isManualRefresh) {
            _snackbarMessages.tryEmit("Weak signal — showing cached $refreshToastLabel songs.")
        }
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        searchJob?.cancel()
        val trimmed = query.trim()
        val networkMode = uiState.value.settings.networkMode
        val isOfflineSearchMode = networkMode == PlaybackNetworkMode.OFFLINE_ONLY || !_isOnline.value

        if (isOfflineSearchMode) {
            _isSearchingOnline.value = false
            _searchResults.value = emptyList()
            val tokens = trimmed.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (tokens.isEmpty()) {
                _searchAlbums.value = emptyList()
                _searchArtists.value = emptyList()
            } else {
                val pool = (uiState.value.offlineTracks +
                    uiState.value.playlists.flatMap { it.tracks } +
                    uiState.value.likedSongsPlaylist.tracks +
                    uiState.value.recentlyPlayedTracks +
                    uiState.value.allLibraryTracks +
                    uiState.value.catalogTracks +
                    uiState.value.suggestedTracks +
                    StarterCatalog.fullLengthMixes()).distinctBy { it.id }
                val isBrowseAll = trimmed.equals("all", ignoreCase = true) ||
                    trimmed.equals("offline", ignoreCase = true)
                val compact = trimmed.lowercase().replace(" ", "")
                val matchedTracks = if (isBrowseAll) pool else pool.filter { matchesOfflineSearchQuery(it, tokens, compact) }
                _searchAlbums.value = buildLocalSearchAlbums(matchedTracks)
                _searchArtists.value = SingersCatalog.filterFeatured(SingerGroup.ALL).filter { artist ->
                    val artistLower = "${artist.name} ${artist.category}".lowercase()
                    tokens.all { tok -> artistLower.contains(tok) } ||
                        (compact.length >= 2 && artistLower.replace(" ", "").contains(compact))
                }.take(12)
            }
            return
        }

        if (trimmed.length < 2) {
            _searchResults.value = emptyList()
            _searchAlbums.value = emptyList()
            _searchArtists.value = emptyList()
            _isSearchingOnline.value = false
            return
        }
        searchJob = viewModelScope.launch {
            delay(340L)
            val correction = SearchQueryCorrector.analyze(trimmed)
            _isSearchingOnline.value = true
            val tracksDeferred = async { repository.searchLiveMusic(trimmed) }
            val albumsDeferred = async { repository.searchLiveAlbums(trimmed) }
            val artistsDeferred = async { repository.searchLiveArtists(trimmed) }
            var foundTracks = tracksDeferred.await().getOrNull().orEmpty()
            val foundAlbums = albumsDeferred.await().getOrNull().orEmpty()
            var foundArtists = artistsDeferred.await().getOrNull().orEmpty()

            // If user typed a typo/grammar variant and raw results are sparse, enrich with corrected query
            if (correction.hasCorrection && foundTracks.size < 4) {
                val fixed = correction.corrected
                val fixedTracksDef = async { repository.searchLiveMusic(fixed) }
                val fixedArtistsDef = async {
                    if (foundArtists.isEmpty()) repository.searchLiveArtists(fixed) else Result.success(emptyList())
                }
                val fixedTracks = fixedTracksDef.await().getOrNull().orEmpty()
                val fixedArtists = fixedArtistsDef.await().getOrNull().orEmpty()
                if (fixedTracks.isNotEmpty()) {
                    foundTracks = TrackDeduplicator.deduplicate(foundTracks + fixedTracks)
                }
                if (foundArtists.isEmpty() && fixedArtists.isNotEmpty()) {
                    foundArtists = fixedArtists
                }
            }

            _searchResults.value = foundTracks
            _searchAlbums.value = foundAlbums
            _searchArtists.value = foundArtists
            repository.recordSearchQuery(trimmed)
            _isSearchingOnline.value = false
        }
    }

    private fun matchesTokens(track: TrackEntity, tokens: List<String>): Boolean {
        if (tokens.isEmpty()) return true
        val haystack = "${track.title} ${track.artist} ${track.album} ${track.genre}".lowercase()
        return tokens.all { token -> haystack.contains(token) }
    }

    private fun matchesOfflineSearchQuery(
        track: TrackEntity,
        tokens: List<String>,
        compactQuery: String
    ): Boolean {
        if (tokens.isEmpty()) return true
        val titleLower = track.title.lowercase()
        val artistLower = track.artist.lowercase()
        val albumLower = track.album.lowercase()
        val genreLower = track.genre.lowercase()
        val haystack = "$titleLower $artistLower $albumLower $genreLower"
        val haystackCompact = haystack.replace(" ", "")

        if (tokens.all { haystack.contains(it) }) return true
        if (compactQuery.length >= 2 && haystackCompact.contains(compactQuery)) return true
        val corrected = SearchQueryCorrector.analyze(compactQuery)
        if (corrected.hasCorrection) {
            val correctedTokens = corrected.corrected.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
            if (correctedTokens.isNotEmpty() && correctedTokens.all { haystack.contains(it) }) return true
        }
        return false
    }

    private fun buildLocalSearchAlbums(tracks: List<TrackEntity>): List<MusicAlbum> {
        if (tracks.isEmpty()) return emptyList()
        return tracks
            .groupBy { it.album.ifBlank { "Offline Collection" } }
            .entries
            .take(10)
            .map { (albumName, albumTracks) ->
                val lead = albumTracks.first()
                MusicAlbum(
                    id = "offline_album_${albumName.lowercase().hashCode()}",
                    title = albumName,
                    artist = lead.artist,
                    genre = lead.genre.ifBlank { "Offline" },
                    artworkUrl = lead.artworkUrl,
                    localArtworkKey = lead.localArtworkKey,
                    tracks = albumTracks,
                    expectedTrackCount = albumTracks.size,
                    totalDurationMs = albumTracks.sumOf { it.durationMs }
                )
            }
    }

    fun submitSearchQuery(query: String = _searchQuery.value) {
        val trimmed = query.trim()
        if (trimmed.length >= 2) {
            viewModelScope.launch {
                repository.recordSearchQuery(trimmed)
            }
        }
        if (trimmed != _searchQuery.value) {
            updateSearchQuery(trimmed)
        }
    }

    fun deleteSearchHistoryItem(query: String) {
        viewModelScope.launch {
            repository.deleteSearchHistoryItem(query)
        }
    }

    fun clearSearchHistory() {
        viewModelScope.launch {
            repository.clearSearchHistory()
            _snackbarMessages.tryEmit("Search history cleared")
        }
    }

    fun clearPlayHistory() {
        viewModelScope.launch {
            repository.clearPlayHistory()
            _snackbarMessages.tryEmit("Recent play history cleared")
        }
    }

    fun playTracks(
        tracks: List<TrackEntity>,
        startIndex: Int = 0,
        shuffle: Boolean? = null,
        albumTitle: String? = null,
        matchTrackCategory: Boolean = true
    ) {
        if (tracks.isEmpty()) return
        val networkMode = uiState.value.settings.networkMode
        val offlineOnly = networkMode == PlaybackNetworkMode.OFFLINE_ONLY
        val onlineOnly = networkMode == PlaybackNetworkMode.ONLINE_ONLY
        val target = tracks.getOrNull(startIndex) ?: tracks.first()
        val rawTargetId = target.id.removePrefix(com.example.data.remote.LatestMusicApi.LOFI_VERSION_ID_PREFIX)
        val hasLocalSource = target.isOfflineAvailable ||
            !target.localFilePath.isNullOrBlank() ||
            target.streamUrl.startsWith("content://") ||
            target.streamUrl.startsWith("file://")
        val needsFullStreamResolve = (onlineOnly || !hasLocalSource) && (
            !target.streamUrl.startsWith("https://") ||
                rawTargetId.startsWith("dz_") ||
                rawTargetId.startsWith("itunes_") ||
                rawTargetId.startsWith("spotify_") ||
                !com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(target)
            )
        if (!offlineOnly && needsFullStreamResolve) {
            viewModelScope.launch {
                val resolved = repository.resolvePlayableTrack(target)
                if (!resolved.streamUrl.startsWith("https://") ||
                    !com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(resolved)
                ) {
                    _snackbarMessages.tryEmit("Full-duration stream unavailable for \"${target.title}\" right now")
                    return@launch
                }
                val updatedList = tracks.mapIndexed { idx, item -> if (idx == startIndex) resolved else item }
                    .filter { it.id == resolved.id || com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(it) }
                val resolvedIdx = updatedList.indexOfFirst { it.id == resolved.id }.coerceAtLeast(0)
                startPlaybackWithCategoryMatch(
                    selectedTrack = resolved,
                    sourceTracks = updatedList,
                    startIndex = resolvedIdx,
                    shuffle = shuffle,
                    offlineOnly = false,
                    onlineOnly = onlineOnly,
                    albumTitle = albumTitle,
                    matchTrackCategory = matchTrackCategory
                )
            }
            return
        }

        val fullLengthQueue = tracks.filter {
            it.id == target.id || com.example.data.remote.LatestMusicApi.isFullLengthPlayableTrack(it)
        }.ifEmpty { listOf(target) }
        val safeIdx = fullLengthQueue.indexOfFirst { it.id == target.id }.coerceAtLeast(0)
        startPlaybackWithCategoryMatch(
            selectedTrack = target,
            sourceTracks = fullLengthQueue,
            startIndex = safeIdx,
            shuffle = shuffle,
            offlineOnly = offlineOnly,
            onlineOnly = onlineOnly,
            albumTitle = albumTitle,
            matchTrackCategory = matchTrackCategory
        )
    }

    private fun startPlaybackWithCategoryMatch(
        selectedTrack: TrackEntity,
        sourceTracks: List<TrackEntity>,
        startIndex: Int,
        shuffle: Boolean?,
        offlineOnly: Boolean,
        onlineOnly: Boolean,
        albumTitle: String?,
        matchTrackCategory: Boolean
    ) {
        sameCategoryQueueJob?.cancel()

        val currentContextCategory = _selectedCategory.value
        val targetCategory = if (matchTrackCategory) {
            TrackCategoryMatcher.detectCategory(selectedTrack, currentContextCategory)
        } else null

        val queueToPlay: List<TrackEntity>
        val effectiveStartIndex: Int
        val resolvedTitle: String?

        if (targetCategory != null) {
            queueToPlay = TrackCategoryMatcher.buildSameCategoryQueue(
                selectedTrack = selectedTrack,
                sourceList = sourceTracks,
                targetCategory = targetCategory,
                fallbackContext = currentContextCategory
            )
            effectiveStartIndex = 0
            resolvedTitle = "${targetCategory.label} • Auto Play"
        } else {
            queueToPlay = sourceTracks
            effectiveStartIndex = startIndex
            resolvedTitle = albumTitle
        }

        val started = playerController.playQueue(
            tracks = queueToPlay,
            startIndex = effectiveStartIndex,
            shuffle = shuffle,
            offlineOnly = offlineOnly,
            onlineOnly = onlineOnly,
            albumTitle = resolvedTitle
        )
        if (started) {
            viewModelScope.launch {
                repository.saveTracksToLibrary(queueToPlay.take(40))
                repository.saveLastPlaybackSnapshot(selectedTrack, queueToPlay, 0L, resolvedTitle)
            }
            // If same-category queue has fewer than 20 tracks (e.g. played from All Songs/Search/Recent),
            // automatically fetch and append more songs from that exact same category!
            if (targetCategory != null && !offlineOnly && _isOnline.value && queueToPlay.size < 20) {
                sameCategoryQueueJob = viewModelScope.launch {
                    val existingIds = queueToPlay.map { it.id }.toSet()
                    val existingTitles = TrackDeduplicator.titleKeysOf(queueToPlay)
                    val eraForQueue = if (targetCategory == MusicCategory.OLD_HINDI) SongEra.OLD else SongEra.ALL
                    repository.fetchLatestCategory(
                        category = targetCategory,
                        refreshSeed = (categoryRefreshSeeds[targetCategory] ?: 0),
                        excludeIds = existingIds,
                        excludeTitleKeys = existingTitles,
                        era = eraForQueue,
                        page = 1,
                        strictExclude = true
                    ).onSuccess { fetched ->
                        val strictlySameCategory = TrackDeduplicator.deduplicate(
                            tracks = fetched.filter { candidate ->
                                !TrackCategoryMatcher.isBhaktiTrack(candidate) &&
                                    TrackCategoryMatcher.detectCategory(candidate, targetCategory) == targetCategory
                            },
                            excludeIds = existingIds,
                            excludeTitleKeys = existingTitles
                        )
                        if (strictlySameCategory.isNotEmpty()) {
                            playerController.appendTracksToQueue(
                                extraTracks = strictlySameCategory,
                                expectedCurrentTrackId = selectedTrack.id
                            )
                        }
                    }
                }
            }
        }
    }

    fun togglePlayPause() = playerController.togglePlayPause()
    fun skipNext() = playerController.skipToNext()
    fun skipPrevious() = playerController.skipToPrevious()
    fun seekToFraction(fraction: Float) {
        val duration = uiState.value.playback.durationMs
        if (duration > 0L) {
            playerController.seekTo((duration * fraction.coerceIn(0f, 1f)).toLong())
        }
    }

    fun seekToQueueIndex(index: Int) = playerController.seekToQueueIndex(index)
    fun seekToPosition(positionMs: Long) = playerController.seekTo(positionMs)

    fun toggleShuffle() {
        val enabled = playerController.toggleShuffle()
        viewModelScope.launch { repository.preferences.setShuffleEnabled(enabled) }
    }

    fun setShuffleEnabled(enabled: Boolean) {
        playerController.setShuffleEnabled(enabled)
        viewModelScope.launch { repository.preferences.setShuffleEnabled(enabled) }
    }

    fun cycleRepeatMode() {
        val mode = playerController.cycleRepeatMode()
        viewModelScope.launch { repository.preferences.setRepeatMode(mode.ordinal) }
    }

    fun setRepeatMode(mode: RepeatModeState) {
        playerController.setRepeatMode(mode)
        viewModelScope.launch { repository.preferences.setRepeatMode(mode.ordinal) }
    }

    fun setPlaybackSpeed(speed: Float) {
        playerController.setPlaybackSpeed(speed)
        viewModelScope.launch { repository.preferences.setPlaybackSpeed(speed) }
    }

    fun setSleepTimer(minutes: Int) {
        playerController.setSleepTimer(minutes)
        if (minutes > 0) {
            _snackbarMessages.tryEmit("Sleep timer set for $minutes min (gentle fade-out)")
        } else {
            _snackbarMessages.tryEmit("Sleep timer turned off")
        }
    }

    fun toggleFavorite(track: TrackEntity) {
        viewModelScope.launch {
            val isNowFavorite = repository.toggleFavorite(track)
            playerController.updateTrackMetadataInQueue(track.copy(isFavorite = isNowFavorite))
            if (isNowFavorite) {
                scheduleBackgroundOfflineCache(listOf(track))
            }
            _snackbarMessages.tryEmit(
                if (isNowFavorite) {
                    "Added \"${track.title}\" to Liked Songs playlist"
                } else {
                    "Removed \"${track.title}\" from Liked Songs"
                }
            )
        }
    }

    fun downloadTrackForOffline(track: TrackEntity) {
        if (track.isOfflineAvailable) {
            _snackbarMessages.tryEmit("\"${track.title}\" is already in your Download List.")
            return
        }
        viewModelScope.launch {
            repository.downloadTrackForOffline(track)
                .onSuccess { updated ->
                    playerController.updateTrackMetadataInQueue(updated)
                    refreshStorageUsage()
                    _snackbarMessages.tryEmit("Saved \"${track.title}\" to Download List")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.message ?: "Offline download failed")
                }
        }
    }

    fun downloadPlaylistForOffline(playlist: PlaylistWithTracks) {
        val toDownload = playlist.tracks.filter { !it.isOfflineAvailable && it.streamUrl.startsWith("https://") }
        if (toDownload.isEmpty()) {
            _snackbarMessages.tryEmit("All tracks in \"${playlist.playlist.name}\" are already downloaded!")
            return
        }
        _snackbarMessages.tryEmit("Downloading ${toDownload.size} track(s) to Download List…")
        viewModelScope.launch {
            var successCount = 0
            for (track in toDownload) {
                repository.downloadTrackForOffline(track).onSuccess { updated ->
                    playerController.updateTrackMetadataInQueue(updated)
                    successCount++
                }
            }
            refreshStorageUsage()
            _snackbarMessages.tryEmit("Saved $successCount of ${toDownload.size} tracks offline")
        }
    }

    fun removeOfflineTrack(track: TrackEntity) {
        viewModelScope.launch {
            repository.removeOfflineCopy(track)
            playerController.updateTrackMetadataInQueue(track.copy(localFilePath = null, fileSizeBytes = 0L))
            refreshStorageUsage()
            _snackbarMessages.tryEmit("Removed \"${track.title}\" from Download List")
        }
    }

    fun importLocalAudio(uri: Uri) {
        viewModelScope.launch {
            repository.importLocalAudio(uri)
                .onSuccess { imported ->
                    refreshStorageUsage()
                    _snackbarMessages.tryEmit("Imported \"${imported.title}\" to Download List")
                    val queue = (listOf(imported) + uiState.value.offlineTracks).distinctBy { it.id }
                    playTracks(queue, 0, albumTitle = "Download List")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.message ?: "Could not import audio file")
                }
        }
    }

    fun addCustomStream(title: String, artist: String, streamUrl: String) {
        viewModelScope.launch {
            repository.addCustomStream(title, artist, streamUrl)
                .onSuccess { track ->
                    _snackbarMessages.tryEmit("Added stream \"${track.title}\"")
                    val queue = (listOf(track) + uiState.value.displayedHomeTracks).distinctBy { it.id }
                    playTracks(queue, 0, albumTitle = "Custom Streams")
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.message ?: "Invalid HTTPS stream URL")
                }
        }
    }

    fun createPlaylist(name: String, description: String, accentKey: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.createPlaylist(name, description, accentKey)
            _snackbarMessages.tryEmit("Created playlist \"$name\"")
        }
    }

    fun deletePlaylist(playlistId: Long) {
        viewModelScope.launch {
            if (_selectedPlaylistId.value == playlistId) {
                _selectedPlaylistId.value = null
            }
            repository.deletePlaylist(playlistId)
            _snackbarMessages.tryEmit("Playlist deleted")
        }
    }

    fun deletePlaylists(playlistIds: Collection<Long>) {
        if (playlistIds.isEmpty()) return
        viewModelScope.launch {
            if (_selectedPlaylistId.value in playlistIds) {
                _selectedPlaylistId.value = null
            }
            repository.deletePlaylists(playlistIds)
            _snackbarMessages.tryEmit("Deleted ${playlistIds.size} playlist(s)")
        }
    }

    fun addTrackToPlaylist(playlistId: Long, playlistName: String, track: TrackEntity) {
        viewModelScope.launch {
            if (playlistId == PlaylistEntity.LIKED_SONGS_ID) {
                repository.setTracksFavorite(listOf(track), true)
                playerController.updateTrackMetadataInQueue(track.copy(isFavorite = true))
                _snackbarMessages.tryEmit("Added \"${track.title}\" to Liked Songs")
            } else {
                repository.addTrackToPlaylist(playlistId, track)
                _snackbarMessages.tryEmit("Added to \"$playlistName\"")
            }
            scheduleBackgroundOfflineCache(listOf(track))
        }
    }

    fun addTracksToPlaylist(playlistId: Long, playlistName: String, tracks: List<TrackEntity>) {
        if (tracks.isEmpty()) return
        viewModelScope.launch {
            if (playlistId == PlaylistEntity.LIKED_SONGS_ID) {
                repository.setTracksFavorite(tracks, true)
                tracks.forEach { playerController.updateTrackMetadataInQueue(it.copy(isFavorite = true)) }
                _snackbarMessages.tryEmit("Added ${tracks.size} song(s) to Liked Songs")
            } else {
                repository.addTracksToPlaylist(playlistId, tracks)
                _snackbarMessages.tryEmit("Added ${tracks.size} song(s) to \"$playlistName\"")
            }
            scheduleBackgroundOfflineCache(tracks)
        }
    }

    fun removeTrackFromPlaylist(playlistId: Long, trackId: String) {
        viewModelScope.launch {
            if (playlistId == PlaylistEntity.LIKED_SONGS_ID) {
                repository.setTrackIdsFavorite(listOf(trackId), false)
                uiState.value.allLibraryTracks.firstOrNull { it.id == trackId }?.let { t ->
                    playerController.updateTrackMetadataInQueue(t.copy(isFavorite = false))
                }
                _snackbarMessages.tryEmit("Removed from Liked Songs")
            } else {
                repository.removeTrackFromPlaylist(playlistId, trackId)
                _snackbarMessages.tryEmit("Removed from playlist")
            }
        }
    }

    fun removeTracksFromPlaylist(playlistId: Long, trackIds: Collection<String>) {
        if (trackIds.isEmpty()) return
        viewModelScope.launch {
            if (playlistId == PlaylistEntity.LIKED_SONGS_ID) {
                repository.setTrackIdsFavorite(trackIds, false)
                val idSet = trackIds.toSet()
                uiState.value.allLibraryTracks.filter { it.id in idSet }.forEach { t ->
                    playerController.updateTrackMetadataInQueue(t.copy(isFavorite = false))
                }
                _snackbarMessages.tryEmit("Removed ${trackIds.size} song(s) from Liked Songs")
            } else {
                repository.removeTracksFromPlaylist(playlistId, trackIds)
                _snackbarMessages.tryEmit("Removed ${trackIds.size} song(s) from playlist")
            }
        }
    }

    suspend fun searchSongsForPlaylistPicker(query: String): List<TrackEntity> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return emptyList()
        if (uiState.value.settings.offlineOnlyMode || !_isOnline.value) {
            val pool = (uiState.value.offlineTracks +
                uiState.value.allLibraryTracks +
                uiState.value.catalogTracks +
                uiState.value.suggestedTracks +
                uiState.value.playlists.flatMap { it.tracks } +
                StarterCatalog.fullLengthMixes()).distinctBy { it.id }
            val tokens = trimmed.lowercase().split("\\s+".toRegex()).filter { it.isNotBlank() }
            val compact = trimmed.lowercase().replace(" ", "")
            return pool.filter { matchesOfflineSearchQuery(it, tokens, compact) }
        }
        return repository.searchLiveMusic(trimmed).getOrDefault(emptyList())
    }

    fun selectLyricsLanguage(language: LyricLanguage) {
        _selectedLyricsLanguage.value = language
        val activeTrack = playerController.playbackState.value.currentTrack ?: return
        val currentLyrics = _currentTrackLyrics.value
        if (currentLyrics != null && currentLyrics.hasRealLyrics &&
            (language == LyricLanguage.ORIGINAL || !currentLyrics.linesByLanguage[language].isNullOrEmpty())
        ) {
            _isTranslatingLyrics.value = false
            return
        }
        lyricsTranslationJob?.cancel()
        lyricsTranslationJob = viewModelScope.launch {
            _isTranslatingLyrics.value = true
            val baseLyrics = if (currentLyrics == null || !currentLyrics.hasRealLyrics || currentLyrics.trackId != activeTrack.id) {
                LyricsService.getLyricsForTrack(activeTrack)
            } else {
                currentLyrics
            }
            val result = if (language != LyricLanguage.ORIGINAL && baseLyrics.hasRealLyrics) {
                LyricsService.translateLyricsIfNeeded(baseLyrics, language)
            } else {
                baseLyrics
            }
            if (playerController.playbackState.value.currentTrack?.id == activeTrack.id) {
                _currentTrackLyrics.value = result
            }
            _isTranslatingLyrics.value = false
        }
    }

    fun toggleHomeLyricsExpanded() {
        _isHomeLyricsExpanded.value = !_isHomeLyricsExpanded.value
    }

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    private fun scheduleBackgroundOfflineCache(tracks: List<TrackEntity>, maxToCache: Int = 4) {
        if (uiState.value.settings.ecoBatteryMode) return
        val appContext = getApplication<Application>()
        autoCacheJob?.cancel()
        autoCacheJob = viewModelScope.launch(Dispatchers.IO) {
            val toCache = tracks.filter { track ->
                !track.isOfflineAvailable &&
                    track.streamUrl.startsWith("https://") &&
                    !AuraMediaCache.isTrackCachedOnDisk(appContext, track)
            }.take(maxToCache)

            if (toCache.isEmpty()) return@launch

            val upstreamFactory = androidx.media3.datasource.DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(5_000)
                .setReadTimeoutMs(6_000)
                .setAllowCrossProtocolRedirects(true)
            val cacheDataSource = AuraMediaCache.buildCacheDataSourceFactory(appContext, upstreamFactory)
                .createDataSource()

            for (track in toCache) {
                if (!isActive) break
                val targetUrl = SaavnCatalogApi.toLowBandwidthStreamUrl(track.streamUrl)
                runCatching {
                    val dataSpec = androidx.media3.datasource.DataSpec.Builder()
                        .setUri(targetUrl)
                        .setPosition(0L)
                        .setLength(196_608L)
                        .build()
                    val writer = androidx.media3.datasource.cache.CacheWriter(
                        cacheDataSource,
                        dataSpec,
                        ByteArray(16_384),
                        null
                    )
                    writer.cache()
                }
                delay(200L)
            }
        }
    }

    fun setEcoBatteryMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setEcoBatteryMode(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Eco Battery Mode active (DSP audio offload enabled)"
                else "Standard High-Motion Mode active"
            )
        }
    }

    fun setDynamicBlurEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setDynamicBlurEnabled(enabled)
        }
    }

    fun setNetworkMode(mode: PlaybackNetworkMode) {
        viewModelScope.launch {
            repository.preferences.setNetworkMode(mode)
            val label = when (mode) {
                PlaybackNetworkMode.HYBRID -> "Search & Play Mode: Online + Offline (Hybrid)"
                PlaybackNetworkMode.ONLINE_ONLY -> "Search & Play Mode: Online Only (Live streaming)"
                PlaybackNetworkMode.OFFLINE_ONLY -> "Search & Play Mode: Offline Only (Download List)"
            }
            _snackbarMessages.tryEmit(label)
            if (mode != PlaybackNetworkMode.OFFLINE_ONLY && _catalogTracks.value.isEmpty()) {
                loadCategory(_selectedCategory.value)
            }
            val currentQuery = _searchQuery.value
            if (currentQuery.isNotBlank() || mode == PlaybackNetworkMode.OFFLINE_ONLY) {
                updateSearchQuery(currentQuery)
            }
        }
    }

    fun setOfflineOnlyMode(enabled: Boolean) {
        setNetworkMode(if (enabled) PlaybackNetworkMode.OFFLINE_ONLY else PlaybackNetworkMode.HYBRID)
    }

    fun setAutoNextEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setAutoNextEnabled(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Auto-Next Play enabled"
                else "Auto-Next Play turned off"
            )
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            repository.preferences.setThemeMode(mode)
        }
    }

    fun setSoundQualityProfile(profile: SoundQualityProfile) {
        playerController.applySoundQualityProfile(profile)
        viewModelScope.launch {
            repository.preferences.setSoundQualityProfile(profile)
            _snackbarMessages.tryEmit("Sound Quality: ${profile.label} (${profile.description})")
        }
    }

    fun cycleSoundQualityProfile() {
        val entries = SoundQualityProfile.entries
        val current = uiState.value.settings.soundQualityProfile
        val next = entries[(entries.indexOf(current) + 1) % entries.size]
        setSoundQualityProfile(next)
    }

    fun setDolbyAtmosEnabled(enabled: Boolean) {
        playerController.applyDolbyAtmosEnabled(enabled)
        viewModelScope.launch {
            repository.preferences.setDolbyAtmosEnabled(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Dolby Atmos 3D Spatial Audio active" else "Dolby Atmos 3D Spatial Audio off"
            )
        }
    }

    fun setSmoothFadeEnabled(enabled: Boolean) {
        playerController.applySmoothFadeEnabled(enabled)
        viewModelScope.launch {
            repository.preferences.setSmoothFadeEnabled(enabled)
            _snackbarMessages.tryEmit(
                if (enabled) "Ultra-Smooth Audio Fade enabled" else "Instant Play/Pause enabled"
            )
        }
    }

    private fun refreshStorageUsage() {
        _offlineStorageBytes.value = repository.getOfflineStorageBytes()
    }

    private fun syncWeakSignalFlags(isWeak: Boolean) {
        _isWeakConnection.value = isWeak
        SaavnCatalogApi.preferLowBandwidth = isWeak
        LatestMusicApi.preferLowBandwidth = isWeak
        playerController.isWeakNetwork = isWeak
    }

    private fun readNetworkState(context: Context): Pair<Boolean, Boolean> {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val active = cm.activeNetwork ?: return false to false
            val caps = cm.getNetworkCapabilities(active) ?: return false to false
            evaluateCapabilities(caps)
        } catch (_: Exception) {
            true to false
        }
    }

    private fun evaluateCapabilities(caps: NetworkCapabilities): Pair<Boolean, Boolean> {
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        if (!hasInternet) return false to false
        val downKbps = caps.linkDownstreamBandwidthKbps
        val lowBandwidth = downKbps in 1..1_500
        val lowSignalStrength = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val strength = caps.signalStrength
            if (strength != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED) {
                if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                    strength <= -102
                } else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                    strength <= -78
                } else {
                    false
                }
            } else {
                false
            }
        } else {
            false
        }
        return true to (lowBandwidth || lowSignalStrength)
    }

    private fun registerNetworkCallback(context: Context) {
        runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    val (online, weak) = readNetworkState(context)
                    _isOnline.value = online || true
                    syncWeakSignalFlags(weak)
                }

                override fun onCapabilitiesChanged(
                    network: Network,
                    networkCapabilities: NetworkCapabilities
                ) {
                    val (online, weak) = evaluateCapabilities(networkCapabilities)
                    _isOnline.value = online
                    syncWeakSignalFlags(weak)
                }

                override fun onLost(network: Network) {
                    val (online, weak) = readNetworkState(context)
                    _isOnline.value = online
                    syncWeakSignalFlags(weak)
                }
            }
            connectivityCallback = callback
            cm.registerNetworkCallback(request, callback)
        }
    }

    override fun onCleared() {
        playerController.persistCurrentSnapshotNow()
        connectivityCallback?.let { cb ->
            runCatching {
                val cm = getApplication<Application>()
                    .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
                cm.unregisterNetworkCallback(cb)
            }
        }
        playerController.release()
        super.onCleared()
    }

    companion object {
        private val hasAutoRefreshedHomeInProcess = java.util.concurrent.atomic.AtomicBoolean(false)
    }
}
