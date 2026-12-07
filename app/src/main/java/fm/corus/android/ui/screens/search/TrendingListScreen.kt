package fm.corus.android.ui.screens.search

import android.util.Log
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import fm.corus.android.domain.SongSaveOrigin
import fm.corus.android.data.local.PreferencesDataStore
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.data.model.TrendingAlbum
import fm.corus.android.data.model.TrendingAlbumDestinationCache
import fm.corus.android.data.model.TrendingAlbumOpen
import fm.corus.android.data.model.TrendingArtist
import fm.corus.android.data.model.TrendingDirector
import fm.corus.android.data.model.TrendingHashtag
import fm.corus.android.data.model.TrendingMovie
import fm.corus.android.data.model.TrendingSong
import fm.corus.android.data.model.TrendingWindow
import fm.corus.android.data.model.albumTitlesMatch
import fm.corus.android.data.model.resolveTrendingAlbumOpen
import fm.corus.android.data.repository.MusicSearchRepository
import fm.corus.android.data.remote.CloudFunctionsDataSource
import fm.corus.android.data.remote.FirestoreDataSource
import fm.corus.android.data.remote.catalogArtistPortraitUrl
import fm.corus.android.data.remote.catalogDirectorPortraitUrl
import fm.corus.android.data.remote.paintArtistCatalogImages
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.data.repository.ExploreRepository
import fm.corus.android.data.repository.TMDBRepository
import fm.corus.android.domain.DestinationResolvingOverlay
import fm.corus.android.domain.NowPlayingManager
import fm.corus.android.ui.components.CorusHeaderIconButton
import fm.corus.android.ui.navigation.FilmDetailRoute
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Backing state for the full-screen trending lists ("See all" from the search
 * page's compact trending strips).
 *
 * This screen lives in its OWN backstack entry, so a
 * `hiltViewModel<SearchViewModel>()` here would be a FRESH, empty instance —
 * not the one the search page populated. It therefore loads its own data.
 *
 * Songs share a process-lifetime chart with Search, including the selected
 * window and loaded rows. A fresh app process starts at Week.
 */
@HiltViewModel
class TrendingListViewModel @Inject constructor(
    private val exploreRepository: ExploreRepository,
    private val tmdbRepository: TMDBRepository,
    private val firestoreDataSource: FirestoreDataSource,
    private val cloudFunctions: CloudFunctionsDataSource,
    private val musicSearchRepository: MusicSearchRepository,
    private val preferencesDataStore: PreferencesDataStore,
    private val authRepository: AuthRepository,
    val nowPlayingManager: NowPlayingManager,
) : ViewModel() {

    val trendingSongs: StateFlow<List<TrendingSong>> = TrendingSongsSession.songs

    private val _trendingMovies = TrendingChartSessions.films.rows
    val trendingMovies: StateFlow<List<TrendingMovie>> = _trendingMovies.asStateFlow()

    private val _trendingHashtags = TrendingChartSessions.hashtags.rows
    val trendingHashtags: StateFlow<List<TrendingHashtag>> = _trendingHashtags.asStateFlow()

    val isSongsLoading: StateFlow<Boolean> = TrendingSongsSession.loading

    private val _isMoviesLoading = TrendingChartSessions.films.loading
    val isMoviesLoading: StateFlow<Boolean> = _isMoviesLoading.asStateFlow()

    private val _isHashtagsLoading = TrendingChartSessions.hashtags.loading
    val isHashtagsLoading: StateFlow<Boolean> = _isHashtagsLoading.asStateFlow()

    private val _followedHashtagNames = MutableStateFlow<Set<String>>(emptySet())
    val followedHashtagNames: StateFlow<Set<String>> = _followedHashtagNames.asStateFlow()

    // Same window and rows as the compact songs preview.
    val trendingSongsWindow: StateFlow<TrendingWindow> = TrendingSongsSession.window

    val trendingFilmsWindow: StateFlow<TrendingWindow> = TrendingChartSessions.films.window

    val trendingHashtagsWindow: StateFlow<TrendingWindow> = TrendingChartSessions.hashtags.window

    val trendingArtistsWindow: StateFlow<TrendingWindow> = TrendingChartSessions.artists.window

    private val _trendingArtists = TrendingChartSessions.artists.rows
    val trendingArtists: StateFlow<List<TrendingArtist>> = _trendingArtists.asStateFlow()

    private val _isArtistsLoading = TrendingChartSessions.artists.loading
    val isArtistsLoading: StateFlow<Boolean> = _isArtistsLoading.asStateFlow()

    private val _isResolvingArtist = MutableStateFlow(false)
    val isResolvingArtist: StateFlow<Boolean> = _isResolvingArtist.asStateFlow()

    val trendingAlbumsWindow: StateFlow<TrendingWindow> = TrendingChartSessions.albums.window

    private val _trendingAlbums = TrendingChartSessions.albums.rows
    val trendingAlbums: StateFlow<List<TrendingAlbum>> = _trendingAlbums.asStateFlow()

    private val _newReleaseAlbums = MutableStateFlow<List<TrendingAlbum>>(emptyList())
    val newReleaseAlbums: StateFlow<List<TrendingAlbum>> = _newReleaseAlbums.asStateFlow()

    private val _isAlbumsLoading = TrendingChartSessions.albums.loading
    val isAlbumsLoading: StateFlow<Boolean> = _isAlbumsLoading.asStateFlow()

    private val _isNewReleaseAlbumsLoading = MutableStateFlow(true)
    val isNewReleaseAlbumsLoading: StateFlow<Boolean> = _isNewReleaseAlbumsLoading.asStateFlow()

    private val _isResolvingAlbum = MutableStateFlow(false)
    val isResolvingAlbum: StateFlow<Boolean> = _isResolvingAlbum.asStateFlow()

    fun setTrendingAlbumsWindow(window: TrendingWindow) {
        TrendingChartSessions.albums.choose(window)
        viewModelScope.launch { loadAlbums(window) }
    }

    // The setters only persist; the screen collects the window StateFlow and
    // refetches on every emission, so persistence IS the refetch trigger.

    fun setTrendingSongsWindow(window: TrendingWindow) {
        TrendingSongsSession.choose(window)
        viewModelScope.launch { loadSongs(window) }
    }

    fun setTrendingFilmsWindow(window: TrendingWindow) {
        TrendingChartSessions.films.choose(window)
        viewModelScope.launch { loadMovies(window) }
    }

    fun setTrendingHashtagsWindow(window: TrendingWindow) {
        TrendingChartSessions.hashtags.choose(window)
        viewModelScope.launch { loadHashtags(window) }
    }

    fun setTrendingArtistsWindow(window: TrendingWindow) {
        TrendingChartSessions.artists.choose(window)
        viewModelScope.launch { loadArtists(window) }
    }

    val trendingDirectorsWindow: StateFlow<TrendingWindow> = TrendingChartSessions.directors.window

    private val _trendingDirectors = TrendingChartSessions.directors.rows
    val trendingDirectors: StateFlow<List<TrendingDirector>> = _trendingDirectors.asStateFlow()

    private val _newReleaseMovies = MutableStateFlow<List<TrendingMovie>>(emptyList())
    val newReleaseMovies: StateFlow<List<TrendingMovie>> = _newReleaseMovies.asStateFlow()

    private val _isDirectorsLoading = TrendingChartSessions.directors.loading
    val isDirectorsLoading: StateFlow<Boolean> = _isDirectorsLoading.asStateFlow()

    private val _isNewReleaseMoviesLoading = MutableStateFlow(true)
    val isNewReleaseMoviesLoading: StateFlow<Boolean> = _isNewReleaseMoviesLoading.asStateFlow()

    private val _isResolvingDirector = MutableStateFlow(false)
    val isResolvingDirector: StateFlow<Boolean> = _isResolvingDirector.asStateFlow()

    fun setTrendingDirectorsWindow(window: TrendingWindow) {
        TrendingChartSessions.directors.choose(window)
        viewModelScope.launch { loadDirectors(window) }
    }

    private fun hydrateArtistPortraits() {
        viewModelScope.launch {
            _trendingArtists.value = cloudFunctions.paintArtistCatalogImages(_trendingArtists.value)
        }
    }

    private fun hydrateDirectorPortraits() {
        viewModelScope.launch {
            val current = _trendingDirectors.value
            _trendingDirectors.value = coroutineScope {
                current.map { director ->
                    async {
                        if (!director.catalogImageURL.isNullOrBlank()) director
                        else {
                            val id = director.directorId.ifBlank {
                                tmdbRepository.resolveDirectorByName(director.directorName)?.id.orEmpty()
                            }
                            director.copy(catalogImageURL = cloudFunctions.catalogDirectorPortraitUrl(id))
                        }
                    }
                }.awaitAll()
            }
        }
    }

    suspend fun loadSongs(window: TrendingWindow) {
        if (TrendingSongsSession.window.value != window) return
        TrendingSongsSession.load { exploreRepository.fetchTrendingSongs(it) }
    }

    suspend fun loadMovies(window: TrendingWindow) {
        if (TrendingChartSessions.films.window.value != window) return
        TrendingChartSessions.films.load { exploreRepository.fetchTrendingMovies(it) }
    }

    suspend fun loadHashtags(window: TrendingWindow) {
        if (TrendingChartSessions.hashtags.window.value != window) return
        TrendingChartSessions.hashtags.load { firestoreDataSource.fetchTrendingHashtagsWindowed(it, limit = 20) }
    }

    suspend fun loadArtists(window: TrendingWindow) {
        if (TrendingChartSessions.artists.window.value != window) return
        TrendingChartSessions.artists.load { exploreRepository.fetchTrendingArtists(it) }
        hydrateArtistPortraits()
    }

    suspend fun resolveTrendingArtist(artist: TrendingArtist): fm.corus.android.ui.navigation.ArtistPageRoute? {
        val portrait = artist.catalogImageURL
            ?: cloudFunctions.catalogArtistPortraitUrl(artist.artistName)
        cloudFunctions.cachedResolvedArtist(artist.artistName)?.let { cached ->
            return fm.corus.android.ui.navigation.ArtistPageRoute(
                artistId = cached.id,
                name = cached.name,
                imageUrl = portrait,
            )
        }
        if (_isResolvingArtist.value) return null
        _isResolvingArtist.value = true
        DestinationResolvingOverlay.setResolving(true)
        return try {
            val resolved = cloudFunctions.resolveArtistByName(artist.artistName) ?: return null
            val url = portrait ?: cloudFunctions.catalogArtistPortraitUrl(artist.artistName)
            fm.corus.android.ui.navigation.ArtistPageRoute(
                artistId = resolved.id,
                name = resolved.name,
                imageUrl = url,
            )
        } finally {
            _isResolvingArtist.value = false
            DestinationResolvingOverlay.setResolving(
                _isResolvingArtist.value || _isResolvingAlbum.value || _isResolvingDirector.value,
            )
        }
    }

    suspend fun loadAlbums(window: TrendingWindow) {
        if (TrendingChartSessions.albums.window.value != window) return
        TrendingChartSessions.albums.load { exploreRepository.fetchTrendingAlbums(it) }
    }

    suspend fun loadNewReleaseAlbums() {
        _isNewReleaseAlbumsLoading.value = true
        _newReleaseAlbums.value = try {
            exploreRepository.fetchNewReleaseAlbums()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load new-release albums", e)
            emptyList()
        }
        _isNewReleaseAlbumsLoading.value = false
    }

    suspend fun loadNewReleaseMovies() {
        _isNewReleaseMoviesLoading.value = true
        _newReleaseMovies.value = try {
            exploreRepository.fetchNewReleaseMovies()
        } catch (e: Exception) {
            Log.e(TAG, "Failed to load new-release films", e)
            emptyList()
        }
        _isNewReleaseMoviesLoading.value = false
    }

    suspend fun loadDirectors(window: TrendingWindow) {
        if (TrendingChartSessions.directors.window.value != window) return
        TrendingChartSessions.directors.load { exploreRepository.fetchTrendingDirectors(it) }
        hydrateDirectorPortraits()
    }

    suspend fun resolveTrendingDirector(director: TrendingDirector): fm.corus.android.ui.navigation.DirectorPageRoute? {
        var id = director.directorId
        var name = director.directorName.ifBlank { null }
        if (id.isBlank()) {
            if (_isResolvingDirector.value) return null
            _isResolvingDirector.value = true
            DestinationResolvingOverlay.setResolving(true)
            try {
                val resolved = tmdbRepository.cachedResolvedDirector(director.directorName)
                    ?: tmdbRepository.resolveDirectorByName(director.directorName)
                    ?: return null
                id = resolved.id
                name = resolved.name
            } finally {
                _isResolvingDirector.value = false
                DestinationResolvingOverlay.setResolving(
                    _isResolvingArtist.value || _isResolvingAlbum.value || _isResolvingDirector.value,
                )
            }
        }
        val url = director.catalogImageURL ?: cloudFunctions.catalogDirectorPortraitUrl(id)
        return fm.corus.android.ui.navigation.DirectorPageRoute(
            directorId = id,
            name = name,
            imageUrl = url,
        )
    }

    suspend fun resolveTrendingAlbum(album: TrendingAlbum): TrendingAlbumOpen? {
        TrendingAlbumDestinationCache.peek(album)?.let { return it }
        if (_isResolvingAlbum.value) return null
        _isResolvingAlbum.value = true
        DestinationResolvingOverlay.setResolving(true)
        return try {
            resolveTrendingAlbumOpen(
                album = album,
                fetchCatalog = { id, name, artist ->
                    runCatching { cloudFunctions.fetchAlbumCatalog(id, name, artist) }.getOrNull()
                },
                resolveByName = { name, artist ->
                    val query = listOf(name, artist).filter { it.isNotBlank() }.joinToString(" ")
                    if (query.isBlank()) {
                        null
                    } else {
                        val page = musicSearchRepository.search(
                            query = query,
                            limit = 5,
                            includeAlbums = true,
                            albumsMatchArtist = true,
                        )
                        page.albums.firstOrNull { albumTitlesMatch(it.title, name) }
                            ?: page.albums.firstOrNull()
                    }
                },
                today = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString(),
            )
        } finally {
            _isResolvingAlbum.value = false
            DestinationResolvingOverlay.setResolving(
                _isResolvingArtist.value || _isResolvingAlbum.value || _isResolvingDirector.value,
            )
        }
    }

    /** Mirrors SearchViewModel.refreshFollowedHashtags. */
    fun refreshFollowedHashtags() {
        val uid = authRepository.currentUserId ?: return
        viewModelScope.launch {
            try {
                _followedHashtagNames.value = firestoreDataSource.fetchFollowedHashtagNames(uid)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load followed hashtags", e)
            }
        }
    }

    /** Optimistic follow/unfollow with revert on failure — mirrors
     *  SearchViewModel.toggleHashtagFollowByName. */
    fun toggleHashtagFollowByName(name: String) {
        val uid = authRepository.currentUserId ?: return
        val key = name.lowercase()
        val current = _followedHashtagNames.value
        val wasFollowing = current.contains(key)
        // Optimistic update.
        _followedHashtagNames.value = if (wasFollowing) current - key else current + key
        viewModelScope.launch {
            try {
                if (wasFollowing) {
                    firestoreDataSource.unfollowHashtag(uid, name)
                } else {
                    firestoreDataSource.followHashtag(uid, name)
                }
            } catch (e: Exception) {
                Log.e(TAG, "toggleHashtagFollow failed for $key", e)
                // Revert.
                val rolled = _followedHashtagNames.value
                _followedHashtagNames.value =
                    if (wasFollowing) rolled + key else rolled - key
            }
        }
    }

    companion object {
        private const val TAG = "TrendingListVM"
    }
}

/**
 * Full-screen trending list — songs, films, hashtags, artists, albums, or
 * new-release albums depending on [kind]. Reuses SearchScreen's trending
 * content composables so rows/headers/skeletons match the search tab.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrendingListScreen(
    kind: String,
    viewModel: TrendingListViewModel = hiltViewModel(),
    onBack: () -> Unit = {},
    onNavigateToSong: (CymbalTrack) -> Unit = {},
    onNavigateToFilm: (FilmDetailRoute) -> Unit = {},
    onNavigateToHashtag: (String) -> Unit = {},
    onNavigateToArtist: (fm.corus.android.ui.navigation.ArtistPageRoute) -> Unit = {},
    onNavigateToAlbum: (fm.corus.android.ui.navigation.AlbumPageRoute) -> Unit = {},
    onNavigateToDirector: (fm.corus.android.ui.navigation.DirectorPageRoute) -> Unit = {},
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    val trendingSongs by viewModel.trendingSongs.collectAsState()
    val trendingMovies by viewModel.trendingMovies.collectAsState()
    val trendingHashtags by viewModel.trendingHashtags.collectAsState()
    val trendingArtists by viewModel.trendingArtists.collectAsState()
    val isSongsLoading by viewModel.isSongsLoading.collectAsState()
    val isMoviesLoading by viewModel.isMoviesLoading.collectAsState()
    val isHashtagsLoading by viewModel.isHashtagsLoading.collectAsState()
    val isArtistsLoading by viewModel.isArtistsLoading.collectAsState()
    val trendingAlbums by viewModel.trendingAlbums.collectAsState()
    val newReleaseAlbums by viewModel.newReleaseAlbums.collectAsState()
    val isAlbumsLoading by viewModel.isAlbumsLoading.collectAsState()
    val isNewReleaseAlbumsLoading by viewModel.isNewReleaseAlbumsLoading.collectAsState()
    val trendingDirectors by viewModel.trendingDirectors.collectAsState()
    val newReleaseMovies by viewModel.newReleaseMovies.collectAsState()
    val isDirectorsLoading by viewModel.isDirectorsLoading.collectAsState()
    val isNewReleaseMoviesLoading by viewModel.isNewReleaseMoviesLoading.collectAsState()
    val directorsWindow by viewModel.trendingDirectorsWindow.collectAsState()
    val albumsWindow by viewModel.trendingAlbumsWindow.collectAsState()
    val songsWindow by viewModel.trendingSongsWindow.collectAsState()
    val filmsWindow by viewModel.trendingFilmsWindow.collectAsState()
    val hashtagsWindow by viewModel.trendingHashtagsWindow.collectAsState()
    val artistsWindow by viewModel.trendingArtistsWindow.collectAsState()
    val followedHashtagNames by viewModel.followedHashtagNames.collectAsState()

    // Only fetch the kind being shown. The window StateFlows are DataStore
    // backed, so collecting them both performs the initial load AND refetches
    // whenever the user picks a different window (the setter just persists).
    LaunchedEffect(kind) {
        when (kind) {
            KIND_SONGS -> viewModel.loadSongs(viewModel.trendingSongsWindow.value)
            KIND_FILMS -> viewModel.trendingFilmsWindow.collect { viewModel.loadMovies(it) }
            KIND_HASHTAGS -> {
                viewModel.refreshFollowedHashtags()
                viewModel.trendingHashtagsWindow.collect { viewModel.loadHashtags(it) }
            }
            KIND_ARTISTS -> viewModel.trendingArtistsWindow.collect { viewModel.loadArtists(it) }
            KIND_ALBUMS -> viewModel.trendingAlbumsWindow.collect { viewModel.loadAlbums(it) }
            KIND_NEW_RELEASE_ALBUMS -> viewModel.loadNewReleaseAlbums()
            KIND_NEW_RELEASE_FILMS -> viewModel.loadNewReleaseMovies()
            KIND_DIRECTORS -> viewModel.trendingDirectorsWindow.collect { viewModel.loadDirectors(it) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        stringResource(
                            when (kind) {
                                KIND_FILMS -> fm.corus.android.localization.CorusStrings.search_section_trending_films
                                KIND_HASHTAGS -> fm.corus.android.localization.CorusStrings.search_section_trending_hashtags
                                KIND_ARTISTS -> fm.corus.android.localization.CorusStrings.search_section_trending_artists
                                KIND_ALBUMS -> fm.corus.android.localization.CorusStrings.search_section_trending_albums
                                KIND_NEW_RELEASE_ALBUMS -> fm.corus.android.localization.CorusStrings.new_release_music
                                KIND_NEW_RELEASE_FILMS -> fm.corus.android.localization.CorusStrings.new_release_films
                                KIND_DIRECTORS -> fm.corus.android.localization.CorusStrings.search_section_trending_directors
                                else -> fm.corus.android.localization.CorusStrings.search_section_trending_songs
                            },
                        ),
                        style = CorusFont.screenTitle,
                        color = CorusColors.Text,
                    )
                },
                navigationIcon = {
                    CorusHeaderIconButton(
                        onClick = onBack,
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(fm.corus.android.localization.CorusStrings.common_back),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CorusColors.Background),
                windowInsets = WindowInsets(0, 0, 0, 0),
            )
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (kind) {
                KIND_FILMS -> TrendingFilmsContent(
                    listState = listState,
                    movies = trendingMovies,
                    isLoading = isMoviesLoading,
                    window = filmsWindow,
                    onWindowChange = viewModel::setTrendingFilmsWindow,
                    onFilmTap = onNavigateToFilm,
                )
                KIND_HASHTAGS -> TrendingHashtagsContent(
                    listState = listState,
                    hashtags = trendingHashtags,
                    isLoading = isHashtagsLoading,
                    followedHashtagNames = followedHashtagNames,
                    window = hashtagsWindow,
                    onWindowChange = viewModel::setTrendingHashtagsWindow,
                    onHashtagTap = { tag -> onNavigateToHashtag(tag.name) },
                    onToggleFollow = { tag -> viewModel.toggleHashtagFollowByName(tag.name) },
                )
                KIND_ARTISTS -> TrendingArtistsContent(
                    listState = listState,
                    artists = trendingArtists,
                    isLoading = isArtistsLoading,
                    window = artistsWindow,
                    onWindowChange = viewModel::setTrendingArtistsWindow,
                    onArtistTap = { artist ->
                        scope.launch {
                            val route = viewModel.resolveTrendingArtist(artist)
                            if (route != null) onNavigateToArtist(route.copy(saveOrigin = SongSaveOrigin.TRENDING.wireValue))
                            else android.widget.Toast.makeText(
                                context,
                                context.getString(fm.corus.android.localization.CorusStrings.post_toast_artist_not_found),
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
                KIND_ALBUMS -> TrendingAlbumsContent(
                    listState = listState,
                    albums = trendingAlbums,
                    isLoading = isAlbumsLoading,
                    window = albumsWindow,
                    onWindowChange = viewModel::setTrendingAlbumsWindow,
                    onAlbumTap = { album ->
                        val cached = TrendingAlbumDestinationCache.peek(album)
                        if (cached != null) {
                            openCachedAlbum(cached, onNavigateToAlbum, onNavigateToSong)
                        } else {
                            DestinationResolvingOverlay.arm()
                            scope.launch { openResolvedAlbum(viewModel, album, context, onNavigateToAlbum, onNavigateToSong) }
                        }
                    },
                )
                KIND_NEW_RELEASE_ALBUMS -> TrendingAlbumsContent(
                    listState = listState,
                    albums = newReleaseAlbums,
                    isLoading = isNewReleaseAlbumsLoading,
                    showRank = false,
                    staticHeaderIcon = "sparkle",
                    staticHeaderTitle = stringResource(fm.corus.android.localization.CorusStrings.new_release_music),
                    emptyMessage = stringResource(fm.corus.android.localization.CorusStrings.search_nothing_new_releases_2a72d806),
                    onAlbumTap = { album ->
                        album.asSongTrack()?.let { onNavigateToSong(it) }
                    },
                )
                KIND_NEW_RELEASE_FILMS -> TrendingFilmsContent(
                    listState = listState,
                    movies = newReleaseMovies,
                    isLoading = isNewReleaseMoviesLoading,
                    staticHeaderIcon = "sparkle",
                    staticHeaderTitle = stringResource(fm.corus.android.localization.CorusStrings.new_release_films),
                    emptyMessage = stringResource(fm.corus.android.localization.CorusStrings.search_nothing_new_releases),
                    onFilmTap = onNavigateToFilm,
                )
                KIND_DIRECTORS -> TrendingDirectorsContent(
                    listState = listState,
                    directors = trendingDirectors,
                    isLoading = isDirectorsLoading,
                    window = directorsWindow,
                    onWindowChange = viewModel::setTrendingDirectorsWindow,
                    onDirectorTap = { director ->
                        if (director.directorId.isEmpty()) DestinationResolvingOverlay.arm()
                        scope.launch {
                            val route = viewModel.resolveTrendingDirector(director)
                            if (route != null) onNavigateToDirector(route)
                            else android.widget.Toast.makeText(
                                context,
                                context.getString(fm.corus.android.localization.CorusStrings.film_detail_director_not_found),
                                android.widget.Toast.LENGTH_SHORT,
                            ).show()
                        }
                    },
                )
                else -> TrendingSongsContent(
                    listState = listState,
                    songs = trendingSongs,
                    isLoading = isSongsLoading,
                    window = songsWindow,
                    onWindowChange = viewModel::setTrendingSongsWindow,
                    onSongTap = onNavigateToSong,
                    nowPlaying = viewModel.nowPlayingManager,
                )
            }
        }
    }
}

private const val KIND_SONGS = "songs"
private const val KIND_FILMS = "films"
private const val KIND_HASHTAGS = "hashtags"
private const val KIND_ARTISTS = "artists"
private const val KIND_ALBUMS = "albums"
private const val KIND_NEW_RELEASE_ALBUMS = "new_release_albums"
private const val KIND_NEW_RELEASE_FILMS = "new_release_films"
private const val KIND_DIRECTORS = "directors"

private fun openCachedAlbum(
    dest: TrendingAlbumOpen,
    onNavigateToAlbum: (fm.corus.android.ui.navigation.AlbumPageRoute) -> Unit,
    onNavigateToSong: (CymbalTrack) -> Unit,
) {
    when (dest) {
        is TrendingAlbumOpen.Album -> onNavigateToAlbum(
            fm.corus.android.ui.navigation.AlbumPageRoute(
                albumId = dest.albumId,
                title = dest.title,
                artist = dest.artist,
                coverUrl = dest.coverUrl,
            ),
        )
        is TrendingAlbumOpen.Song -> onNavigateToSong(dest.track)
    }
}

private suspend fun openResolvedAlbum(
    viewModel: TrendingListViewModel,
    album: TrendingAlbum,
    context: android.content.Context,
    onNavigateToAlbum: (fm.corus.android.ui.navigation.AlbumPageRoute) -> Unit,
    onNavigateToSong: (CymbalTrack) -> Unit,
) {
    when (val dest = viewModel.resolveTrendingAlbum(album)) {
        is TrendingAlbumOpen.Album -> onNavigateToAlbum(
            fm.corus.android.ui.navigation.AlbumPageRoute(
                albumId = dest.albumId,
                title = dest.title,
                artist = dest.artist,
                coverUrl = dest.coverUrl,
            ),
        )
        is TrendingAlbumOpen.Song -> onNavigateToSong(dest.track)
        null -> android.widget.Toast.makeText(
            context,
            context.getString(fm.corus.android.localization.CorusStrings.search_no_matches),
            android.widget.Toast.LENGTH_SHORT,
        ).show()
    }
}
