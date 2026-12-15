package fm.corus.android.ui.screens.search

import fm.corus.android.domain.SongSaveOrigin
import fm.corus.android.ui.screens.destination.CatalogTrackRow

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.ConfirmationNumber
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.outlined.FilterAlt
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import fm.corus.android.ui.components.shareCorusInvite
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import fm.corus.android.data.model.CymbalHashtag
import fm.corus.android.data.model.CymbalMovie
import fm.corus.android.ui.navigation.FilmDetailRoute
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.data.model.RecentSearchItem
import fm.corus.android.data.model.SuggestedUserMatch
import fm.corus.android.data.model.TrendingAlbum
import fm.corus.android.data.model.TrendingAlbumDestinationCache
import fm.corus.android.data.model.TrendingAlbumOpen
import fm.corus.android.data.model.TrendingArtist
import fm.corus.android.data.model.TrendingDirector
import fm.corus.android.data.model.TrendingHashtag
import fm.corus.android.ui.navigation.AlbumPageRoute
import fm.corus.android.data.model.TrendingMovie
import fm.corus.android.data.model.TrackSource
import fm.corus.android.data.model.TrendingSong
import fm.corus.android.data.model.TrendingWindow
import fm.corus.android.domain.DestinationResolvingOverlay
import fm.corus.android.domain.HapticManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import fm.corus.android.domain.QueuedTrack
import fm.corus.android.domain.toQueuedTrack
import fm.corus.android.service.AnalyticsService
import fm.corus.android.service.SearchSection
import fm.corus.android.ui.LocalHapticManager
import fm.corus.android.ui.components.ClubMembersCardRail
import fm.corus.android.ui.components.LocalContainingTabSelected
import fm.corus.android.ui.components.LocalSkipImageRevealWhenCached
import fm.corus.android.ui.components.FilmSearchResultRow
import fm.corus.android.ui.components.HorizontalPopularUsersRail
import fm.corus.android.ui.components.contentHazeSource
import fm.corus.android.ui.components.HorizontalTasteMatchesRail
import fm.corus.android.ui.components.MutualConnectionsCardRail
import fm.corus.android.ui.components.ShimmerAsyncImage
import fm.corus.android.ui.components.SkeletonFilmRow
import fm.corus.android.ui.components.SkeletonSearchSongRow
import fm.corus.android.ui.components.SkeletonSearchUserRow
import fm.corus.android.ui.components.SkeletonTrendingFilmRow
import fm.corus.android.ui.components.SkeletonTrendingSongRow
import fm.corus.android.ui.components.VennDiagramIcon
import fm.corus.android.ui.components.SkeletonTasteMatchCard
import fm.corus.android.ui.components.TasteMatchCard
import fm.corus.android.ui.components.SkeletonUserRow
// TasteMatchCard is now rendered inside HorizontalTasteMatchesRail, not here.
import fm.corus.android.ui.components.UserAvatarView
import fm.corus.android.ui.components.UsernameWithFlair
import fm.corus.android.ui.screens.feed.ModeTabBar
import fm.corus.android.ui.screens.feed.PagerMidpointHaptic
import fm.corus.android.ui.screens.live.LiveDiscovery
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusMotion
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.horizontalRailCardWidth
import fm.corus.android.ui.util.DateUtils
import fm.corus.android.ui.util.UnifiedSearchRanking
import fm.corus.android.ui.util.deferToInnerHorizontalScroll
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import kotlin.math.roundToInt
import androidx.compose.foundation.lazy.LazyRow

enum class SearchTab(val labelRes: Int, val searchIndex: Int) {
    LIVE(fm.corus.android.localization.CorusStrings.live_browse_tab, 4),
    SONGS(fm.corus.android.localization.CorusStrings.search_tab_songs, 1),
    USERS(fm.corus.android.localization.CorusStrings.search_tab_people, 0),
    FILMS(fm.corus.android.localization.CorusStrings.search_tab_films, 2),
    HASHTAGS(fm.corus.android.localization.CorusStrings.search_tab_hashtags, 3),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    viewModel: SearchViewModel = hiltViewModel(),
    scrollToTopTrigger: Int = 0,
    onPostMusic: () -> Unit = {},
    onNavigateToConcerts: () -> Unit = {},
    onNavigateToConcert: (String) -> Unit = {},
    onNavigateToUser: (CymbalUser) -> Unit = {},
    onNavigateToSong: (CymbalTrack) -> Unit = {},
    onNavigateToSearchSong: (CymbalTrack) -> Unit = onNavigateToSong,
    onNavigateToTrendingSong: (CymbalTrack) -> Unit = onNavigateToSong,
    onNavigateToFilm: (FilmDetailRoute) -> Unit = {},
    onNavigateToSuggestedUsers: (title: String, useRowLayout: Boolean, source: String) -> Unit = { _, _, _ -> },
    onNavigateToContactFriends: () -> Unit = {},
    onNavigateToHashtag: (String) -> Unit = {},
    onNavigateToArtist: (fm.corus.android.ui.navigation.ArtistPageRoute) -> Unit = {},
    onNavigateToAlbum: (fm.corus.android.ui.navigation.AlbumPageRoute) -> Unit = {},
    onNavigateToDirector: (fm.corus.android.ui.navigation.DirectorPageRoute) -> Unit = {},
    onNavigateToTrending: (String) -> Unit = {},
    onNavigateToLiveNow: () -> Unit = {},
    onNavigateToMap: () -> Unit = {},
) {
    val remoteConfigReady by viewModel.remoteConfigReady.collectAsState()
    // A fresh install has no activated Remote Config values. Waiting here keeps
    // flag-gated search sections (including Corus Map) from appearing a beat
    // after the rest of Search has already rendered.
    if (!remoteConfigReady) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }
    val searchInput = rememberSaveable(saver = SearchInputState.Saver) { SearchInputState() }
    val recentScrollState = rememberScrollState()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    // Release the search input before starting a destination transition.
    val dismissSearchInput: () -> Unit = {
        focusManager.clearFocus()
        keyboardController?.hide()
        searchInput.dismissInput()
    }
    val navigateToUser: (CymbalUser) -> Unit = { destination ->
        dismissSearchInput()
        onNavigateToUser(destination)
    }
    val navigateToSong: (CymbalTrack) -> Unit = { destination ->
        dismissSearchInput()
        onNavigateToSong(destination)
    }
    val navigateToTrendingSong: (CymbalTrack) -> Unit = { destination ->
        dismissSearchInput()
        onNavigateToTrendingSong(destination)
    }
    val navigateToFilm: (FilmDetailRoute) -> Unit = { destination ->
        dismissSearchInput()
        onNavigateToFilm(destination)
    }
    val navigateToHashtag: (String) -> Unit = { destination ->
        dismissSearchInput()
        onNavigateToHashtag(destination)
    }
    val navigateToArtist: (fm.corus.android.ui.navigation.ArtistPageRoute) -> Unit = { destination ->
        dismissSearchInput()
        onNavigateToArtist(destination)
    }
    val navigateToAlbum: (fm.corus.android.ui.navigation.AlbumPageRoute) -> Unit = { destination ->
        dismissSearchInput()
        onNavigateToAlbum(destination)
    }
    val navigateToDirector: (fm.corus.android.ui.navigation.DirectorPageRoute) -> Unit = { destination ->
        dismissSearchInput()
        onNavigateToDirector(destination)
    }
    val searchQuery by viewModel.searchQuery.collectAsState()
    val userResults by viewModel.userSearchResults.collectAsState()
    val songSearchResults by viewModel.songSearchResults.collectAsState()
    val filmSearchResults by viewModel.filmSearchResults.collectAsState()
    val artistSearchResults by viewModel.artistSearchResults.collectAsState()
    val albumSearchResults by viewModel.albumSearchResults.collectAsState()
    val songsFirst by viewModel.songsFirst.collectAsState()
    val directorSearchResults by viewModel.directorSearchResults.collectAsState()
    // Read once per composition — gates the tab labels, placeholders, and the
    // artist/album/director rows. Flag off = the screen renders as before.
    val artistPagesEnabled = viewModel.artistPagesEnabled
    // Unified search: blended zero-state feed + filter chips instead of tabs.
    // Read once per composition, same as artistPagesEnabled.
    val unifiedSearchEnabled = viewModel.unifiedSearchEnabled
    val segmentedSearchEnabled = viewModel.segmentedSearchEnabled
    val unifiedQueryMode = viewModel.unifiedQueryMode
    // Per-vertical "has committed results for this query" — the blended view
    // needs Music AND Film both settled before it can order them.
    val lastFetchedQuery by viewModel.lastFetchedQuery.collectAsState()
    val unifiedFilter by viewModel.unifiedFilter.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val trendingSongs by viewModel.trendingSongs.collectAsState()
    val trendingSongsWindow by viewModel.trendingSongsWindow.collectAsState()
    val trendingMovies by viewModel.trendingMovies.collectAsState()
    val isTrendingLoading by viewModel.isTrendingLoading.collectAsState()
    val isTrendingMoviesLoading by viewModel.isTrendingMoviesLoading.collectAsState()
    val trendingFilmsWindow by viewModel.trendingFilmsWindow.collectAsState()
    val suggestedMatches by viewModel.suggestedMatches.collectAsState()
    val isSuggestedLoading by viewModel.isSuggestedLoading.collectAsState()
    val isTasteMatchPolling by viewModel.isTasteMatchPolling.collectAsState()
    val tasteMatchLoadFailed by viewModel.tasteMatchLoadFailed.collectAsState()
    val belowTasteMatchThreshold by viewModel.belowTasteMatchThreshold.collectAsState()
    val recentSearches by viewModel.recentSearches.collectAsState()
    val contactMatches by viewModel.contactMatches.collectAsState()
    val isSyncingContacts by viewModel.isSyncingContacts.collectAsState()
    val contactsSyncStatus by viewModel.contactsSyncStatus.collectAsState()
    val showNoContactMatches by viewModel.showNoContactMatches.collectAsState()
    val newUsers by viewModel.newUsers.collectAsState()
    val clubMembers by viewModel.clubMembers.collectAsState()
    val artistsOnCorus by viewModel.artistsOnCorus.collectAsState()
    val featuredPeople by viewModel.featuredPeople.collectAsState()
    val artistsOnCorusSectionEnabled = viewModel.artistsOnCorusSectionEnabled
    val trendingArtistsSectionEnabled = viewModel.trendingArtistsSectionEnabled
    val hashtagSearchResults by viewModel.hashtagSearchResults.collectAsState()
    val trendingHashtags by viewModel.trendingHashtags.collectAsState()
    val isTrendingHashtagsLoading by viewModel.isTrendingHashtagsLoading.collectAsState()
    val trendingHashtagsWindow by viewModel.trendingHashtagsWindow.collectAsState()
    val trendingArtists by viewModel.trendingArtists.collectAsState()
    val isTrendingArtistsLoading by viewModel.isTrendingArtistsLoading.collectAsState()
    val trendingAlbums by viewModel.trendingAlbums.collectAsState()
    val isTrendingAlbumsLoading by viewModel.isTrendingAlbumsLoading.collectAsState()
    val newReleaseAlbums by viewModel.newReleaseAlbums.collectAsState()
    val isNewReleaseAlbumsLoading by viewModel.isNewReleaseAlbumsLoading.collectAsState()
    val newReleaseMovies by viewModel.newReleaseMovies.collectAsState()
    val isNewReleaseMoviesLoading by viewModel.isNewReleaseMoviesLoading.collectAsState()
    val trendingDirectors by viewModel.trendingDirectors.collectAsState()
    val isTrendingDirectorsLoading by viewModel.isTrendingDirectorsLoading.collectAsState()
    val followedHashtagNames by viewModel.followedHashtagNames.collectAsState()
    val searchScope = rememberCoroutineScope()
    val searchContext = LocalContext.current
    val openTrendingDirector: (TrendingDirector) -> Unit = { director ->
        viewModel.logSearchSectionItemTapped(
            SearchSection.TrendingDirectors,
            director.directorId.ifEmpty { director.id },
        )
        if (director.directorId.isEmpty()) DestinationResolvingOverlay.arm()
        searchScope.launch {
            val route = viewModel.resolveTrendingDirector(director)
            if (route != null) navigateToDirector(route)
            else android.widget.Toast.makeText(
                searchContext,
                searchContext.getString(fm.corus.android.localization.CorusStrings.film_detail_director_not_found),
                android.widget.Toast.LENGTH_SHORT,
            ).show()
        }
    }
    val openTrendingAlbum: (TrendingAlbum) -> Unit = { album ->
        val cached = TrendingAlbumDestinationCache.peek(album)
        if (cached != null) {
            when (cached) {
                is TrendingAlbumOpen.Album -> navigateToAlbum(
                    AlbumPageRoute(
                        albumId = cached.albumId,
                        title = cached.title,
                        artist = cached.artist,
                        coverUrl = cached.coverUrl,
                    ),
                )
                is TrendingAlbumOpen.Song -> navigateToSong(cached.track)
            }
        } else {
            DestinationResolvingOverlay.arm()
            searchScope.launch {
                when (val dest = viewModel.resolveTrendingAlbum(album)) {
                    is TrendingAlbumOpen.Album -> navigateToAlbum(
                        AlbumPageRoute(
                            albumId = dest.albumId,
                            title = dest.title,
                            artist = dest.artist,
                            coverUrl = dest.coverUrl,
                        ),
                    )
                    is TrendingAlbumOpen.Song -> navigateToSong(dest.track)
                    null -> android.widget.Toast.makeText(
                        searchContext,
                        searchContext.getString(fm.corus.android.localization.CorusStrings.search_no_matches),
                        android.widget.Toast.LENGTH_SHORT,
                    ).show()
                }
            }
        }
    }

    val activeTabIndex by viewModel.activeTab.collectAsState()
    val activeTab = SearchTab.entries.firstOrNull { it.searchIndex == activeTabIndex } ?: SearchTab.LIVE
    val hasSearchQuery = searchQuery.isNotBlank()
    val searchHasError by viewModel.searchHasError.collectAsState()
    val isConnected by viewModel.isConnected.collectAsState()
    val searchTabSelected = LocalContainingTabSelected.current
    val searchLifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val browseCanLoad = searchTabSelected && searchLifecycle.isAtLeast(Lifecycle.State.RESUMED)
    var liveRefreshID by remember { mutableIntStateOf(0) }
    val liveAllSearch = fm.corus.android.ui.screens.live.rememberLiveAllSearch(
        searchQuery, searchTabSelected && unifiedQueryMode && hasSearchQuery && unifiedFilter == UnifiedSearchFilter.ALL,
        liveRefreshID)
    val currentTabIsEmpty = if (unifiedQueryMode) {
        // Unified: "empty" = nothing rendered by the active filter.
        when (unifiedFilter) {
            UnifiedSearchFilter.LIVE -> false
            UnifiedSearchFilter.USERS -> userResults.isEmpty()
            UnifiedSearchFilter.MUSIC -> songSearchResults.isEmpty() && artistSearchResults.isEmpty()
            UnifiedSearchFilter.FILM -> filmSearchResults.isEmpty()
            UnifiedSearchFilter.HASHTAGS -> hashtagSearchResults.isEmpty()
            UnifiedSearchFilter.ALL ->
                userResults.isEmpty() && songSearchResults.isEmpty() &&
                    artistSearchResults.isEmpty() && filmSearchResults.isEmpty() &&
                    hashtagSearchResults.isEmpty() && liveAllSearch?.hasResults != true &&
                    (liveAllSearch == null || (liveAllSearch.settled && !liveAllSearch.failed))
        }
    } else when (activeTab) {
        SearchTab.LIVE -> false
        SearchTab.USERS -> userResults.isEmpty()
        SearchTab.SONGS -> songSearchResults.isEmpty()
        SearchTab.FILMS -> filmSearchResults.isEmpty()
        SearchTab.HASHTAGS -> hashtagSearchResults.isEmpty()
    }
    val showSearchOfflineRetry = hasSearchQuery && !isSearching && searchHasError && currentTabIsEmpty
    // Focus opens Recent, but navigation and keyboard dismissal retain it. Only show it when
    // there are items. Empty recents leave browse / discovery visible.
    // Unified search has no Users tab; Recent can open from every browse tab.
    val showRecentOverlay = searchInput.showingRecents && !hasSearchQuery &&
        recentSearches.isNotEmpty() &&
        (unifiedQueryMode || activeTab == SearchTab.USERS)
    val showBrowseTabs = !unifiedQueryMode || (!hasSearchQuery && !showRecentOverlay)

    // Dismiss the recent-searches overlay on back press
    BackHandler(enabled = showRecentOverlay) {
        focusManager.clearFocus()
        searchInput.dismissRecents()
    }

    // Record a tapped search result into Recent, then navigate. Wrapping the raw
    // nav callbacks is what makes every result type (not just users) show up in
    // the "Recent" list — the user path already records via onUserSelected.
    val recordAndNavArtist: (fm.corus.android.ui.navigation.ArtistPageRoute) -> Unit = { route ->
        viewModel.recordRecent(RecentSearchItem.fromArtist(route))
        navigateToArtist(route.copy(saveOrigin = SongSaveOrigin.SEARCH.wireValue))
    }
    val recordAndNavAlbum: (fm.corus.android.ui.navigation.AlbumPageRoute) -> Unit = { route ->
        viewModel.recordRecent(RecentSearchItem.fromAlbum(route)); navigateToAlbum(route)
    }
    val recordAndNavDirector: (fm.corus.android.ui.navigation.DirectorPageRoute) -> Unit = { route ->
        viewModel.recordRecent(RecentSearchItem.fromDirector(route)); navigateToDirector(route)
    }
    val recordAndNavFilm: (FilmDetailRoute) -> Unit = { route ->
        viewModel.recordRecent(RecentSearchItem.fromFilm(route)); navigateToFilm(route)
    }
    val recordAndNavSong: (CymbalTrack) -> Unit = { track ->
        viewModel.recordRecent(RecentSearchItem.fromTrack(track))
        dismissSearchInput()
        onNavigateToSearchSong(track)
    }
    val recordAndNavHashtag: (String) -> Unit = { name ->
        viewModel.recordRecent(RecentSearchItem.fromHashtag(name)); navigateToHashtag(name)
    }

    val scrollDismissConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y != 0f) {
                    keyboardController?.hide()
                }
                return Offset.Zero
            }
        }
    }

    // List states for scroll-to-top
    val usersListState = rememberLazyListState()
    val songsListState = rememberLazyListState()
    val filmsListState = rememberLazyListState()
    val hashtagsListState = rememberLazyListState()
    // Unified search lists (blended zero state + blended All results) are
    // separate lists, so scroll-to-top needs their own hoisted states.
    val unifiedZeroListState = rememberLazyListState()
    val unifiedAllListState = rememberLazyListState()
    val liveListState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val liveSearchListState = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
    val browsePagerState = rememberPagerState(initialPage = activeTab.ordinal) {
        SearchTab.entries.size
    }
    val searchHaptics = LocalHapticManager.current
    val pagerActiveTab = rememberUpdatedState(activeTab.ordinal)
    LaunchedEffect(activeTabIndex) {
        if (browsePagerState.settledPage != activeTab.ordinal && !browsePagerState.isScrollInProgress) {
            browsePagerState.animateScrollToPage(activeTab.ordinal, animationSpec = tween(180))
        }
    }
    LaunchedEffect(browsePagerState) {
        snapshotFlow { browsePagerState.settledPage }.collect { page ->
            if (page != pagerActiveTab.value) viewModel.setActiveTab(SearchTab.entries[page].searchIndex)
        }
    }
    val browsePagerOffset = browsePagerState.currentPage + browsePagerState.currentPageOffsetFraction
    PagerMidpointHaptic(
        pagerState = browsePagerState,
        enabled = showBrowseTabs,
    ) {
        searchHaptics.impact(HapticManager.ImpactStyle.LIGHT)
    }

    var lastScrollTrigger by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > lastScrollTrigger) {
            if (unifiedQueryMode) {
                when {
                    !hasSearchQuery && activeTab == SearchTab.LIVE -> liveListState.animateScrollToItem(0)
                    !hasSearchQuery -> usersListState.animateScrollToItem(0)
                    unifiedFilter == UnifiedSearchFilter.LIVE -> liveSearchListState.animateScrollToItem(0)
                    unifiedFilter == UnifiedSearchFilter.ALL -> unifiedAllListState.animateScrollToItem(0)
                    unifiedFilter == UnifiedSearchFilter.USERS -> usersListState.animateScrollToItem(0)
                    unifiedFilter == UnifiedSearchFilter.MUSIC -> songsListState.animateScrollToItem(0)
                    unifiedFilter == UnifiedSearchFilter.FILM -> filmsListState.animateScrollToItem(0)
                    else -> hashtagsListState.animateScrollToItem(0)
                }
            } else when (activeTab) {
                SearchTab.LIVE -> liveListState.animateScrollToItem(0)
                SearchTab.USERS -> usersListState.animateScrollToItem(0)
                SearchTab.SONGS -> songsListState.animateScrollToItem(0)
                SearchTab.FILMS -> filmsListState.animateScrollToItem(0)
                SearchTab.HASHTAGS -> hashtagsListState.animateScrollToItem(0)
            }
            lastScrollTrigger = scrollToTopTrigger
        }
    }

    // Search stays composed off-screen behind Feed. Don't start the browse
    // fan-out (taste scan, club/popular post previews) until this tab is
    // selected — same gate as iOS `searchLiveLoadsEnabled`.
    LaunchedEffect(browseCanLoad, hasSearchQuery) {
        if (!browseCanLoad || hasSearchQuery) return@LaunchedEffect
        viewModel.seedBrowseCache()
        delay(CorusMotion.SEARCH_LIVE_LOAD_DELAY_MS)
        viewModel.loadInitialData()
    }

    // Trigger search when query or tab changes
    LaunchedEffect(searchQuery, activeTab) {
        viewModel.search(searchQuery, activeTabIndex)
    }

    val followingIds by viewModel.followingIds.collectAsState()
    val localFollowedIds by viewModel.localFollowedIds.collectAsState()
    val localUnfollowedIds by viewModel.localUnfollowedIds.collectAsState()

    val seedTasteMatches by viewModel.seedTasteMatches.collectAsState()

    // Derived suggestion categories (matching iOS logic)
    val musicMatchUsers = remember(suggestedMatches) {
        suggestedMatches
            .filter { it.isTasteMatch }
            .sortedByDescending { it.matchData?.similarityScore ?: 0.0 }
    }

    // Default to "All" (followed + unfollowed): the paginated taste-matches rail
    // pages the full strength-ranked list, so the toggle is always available and
    // "Unfollowed" auto-pages until unfollowed matches surface. Matches iOS.
    var filterUnfollowedMatches by rememberSaveable { mutableStateOf(false) }
    val allFollowedIds = remember(followingIds, localFollowedIds, localUnfollowedIds) {
        (followingIds + localFollowedIds) - localUnfollowedIds
    }

    // Popular-on-Corus filter. When "Unfollowed" is on, the rail excludes
    // already-followed accounts at the *fetch* level (folded into excludeIds
    // below), the way iOS does — the backend over-fetches and skips them, so a
    // viewer who follows most popular accounts still gets a full page of
    // unfollowed ones instead of an empty/flashing rail.
    //
    // We subtract session-local follows so a card you just followed via the rail
    // isn't excluded and doesn't vanish under your finger. The set is *live* (not
    // a one-time snapshot): followingIds arrives in layers (DataStore → Firestore
    // → reconcile), and a frozen snapshot used to leak follows that landed after
    // the first emission back into the "Unfollowed" list. A change here refetches
    // the rail against the corrected exclusion.
    // Default to "All" (show everyone popular); the toggle narrows to unfollowed.
    // Matches iOS default flip.
    var filterUnfollowedPopular by rememberSaveable { mutableStateOf(false) }
    val onSetFilterUnfollowedPopular: (Boolean) -> Unit = { enabled ->
        filterUnfollowedPopular = enabled
    }
    val popularRailFilterFollowedIds =
        if (filterUnfollowedPopular) followingIds - localFollowedIds else emptySet()
    val showUnfollowedPopularToggle = allFollowedIds.isNotEmpty()

    // Mutual-connection users sorted by mutual-count DESC. The underlying
    // suggestion list mixes in music-similarity-ranked users, so the rail
    // needs this explicit re-sort even though the backend mutualConnections
    // doc itself is already sorted that way.
    val mutualConnectionUsers = remember(suggestedMatches, allFollowedIds) {
        suggestedMatches
            .filter { !allFollowedIds.contains(it.user.id) }
            .filter { !it.isTasteMatch }
            .filter { it.user.cymbalCount > 0 }
            .filter { it.suggestionReason?.mutualNames?.isNotEmpty() == true }
            .sortedByDescending { it.suggestionReason?.mutualCount ?: 0 }
    }

    CompositionLocalProvider(LocalSkipImageRevealWhenCached provides true) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CorusColors.Background)
            .statusBarsPadding()
            .nestedScroll(scrollDismissConnection),
    ) {
        SearchBarSection(
            query = searchQuery,
            showClearButton = searchQuery.isNotBlank() || searchInput.focused || showRecentOverlay,
            onQueryChange = { viewModel.onSearchQueryChange(it) },
            onClear = {
                viewModel.onSearchQueryChange("")
                viewModel.clearSearch()
                focusManager.clearFocus()
                searchInput.dismissRecents()
            },
            onFocusChanged = searchInput::focusChanged,
            placeholder = if (unifiedQueryMode) {
                // No pre-picked vertical: one placeholder names them all.
                stringResource(fm.corus.android.localization.CorusStrings.search_placeholder_unified)
            } else when (activeTab) {
                // Artist pages on: songs/films placeholders widen to cover the
                // new artist/album/director rows ("Music" / "Film" tabs).
                SearchTab.SONGS -> stringResource(
                    if (artistPagesEnabled) fm.corus.android.localization.CorusStrings.search_placeholder_music_3ae80b08
                    else fm.corus.android.localization.CorusStrings.compose_search_song
                )
                SearchTab.FILMS -> stringResource(
                    if (artistPagesEnabled) fm.corus.android.localization.CorusStrings.search_placeholder_film_952681e3
                    else fm.corus.android.localization.CorusStrings.compose_search_film
                )
                SearchTab.LIVE -> stringResource(fm.corus.android.localization.CorusStrings.live_browse_search)
                SearchTab.USERS -> stringResource(fm.corus.android.localization.CorusStrings.search_placeholder_users_d2b4126f)
                SearchTab.HASHTAGS -> stringResource(fm.corus.android.localization.CorusStrings.search_placeholder_hashtags_aec01a25)
            },
        )

        if (unifiedQueryMode && hasSearchQuery) {
            UnifiedFilterChipRow(
                selected = unifiedFilter,
                artistPagesEnabled = artistPagesEnabled || segmentedSearchEnabled,
                onSelect = { viewModel.setUnifiedFilter(it) },
            )
        } else if (showBrowseTabs) {
            SearchCategoryTabBar(
                tabs = SearchTab.entries,
                selected = activeTab,
                pagerOffset = browsePagerOffset,
                artistPagesEnabled = artistPagesEnabled || segmentedSearchEnabled,
                onSelect = { tab ->
                    if (tab == activeTab) {
                        searchScope.launch {
                            when (tab) {
                                SearchTab.LIVE -> liveListState.animateScrollToItem(0)
                                SearchTab.USERS -> usersListState.animateScrollToItem(0)
                                SearchTab.SONGS -> songsListState.animateScrollToItem(0)
                                SearchTab.FILMS -> filmsListState.animateScrollToItem(0)
                                SearchTab.HASHTAGS -> hashtagsListState.animateScrollToItem(0)
                            }
                        }
                    } else {
                        searchHaptics.impact(HapticManager.ImpactStyle.LIGHT)
                        viewModel.setActiveTab(tab.searchIndex)
                        searchScope.launch {
                            browsePagerState.animateScrollToPage(tab.ordinal, animationSpec = tween(180))
                        }
                    }
                },
            )
        }

        // Content area – a Box so the recent-searches overlay can sit on top.
        // Publish into the shared bottom-bar haze so search content frosts under the
        // bar (results scroll under the glass, matching the other tabs).
        Box(modifier = Modifier.fillMaxSize().contentHazeSource()) {
            val searchHaptics = LocalHapticManager.current
            PullToRefreshBox(
                isRefreshing = isRefreshing,
                onRefresh = {
                    // Mirrors iOS SearchView.refreshable haptic.
                    searchHaptics.impact(HapticManager.ImpactStyle.LIGHT)
                    liveRefreshID++
                    viewModel.refresh()
                },
                modifier = Modifier.fillMaxSize(),
            ) {
                if (showSearchOfflineRetry) {
                    // When the device is online but search errored, say so —
                    // pointing the user at their internet is misleading in that
                    // case. Default offline copy is kept for actual offline.
                    fm.corus.android.ui.components.OfflineRetryState(
                        modifier = Modifier.fillMaxSize(),
                        onRetry = { viewModel.retrySearch() },
                        icon = if (isConnected) Icons.Filled.WarningAmber else Icons.Filled.WifiOff,
                        title = if (isConnected) {
                            stringResource(fm.corus.android.localization.CorusStrings.search_service_unavailable_title)
                        } else {
                            stringResource(fm.corus.android.localization.CorusStrings.feed_offline_title)
                        },
                        subtitle = if (isConnected) {
                            stringResource(fm.corus.android.localization.CorusStrings.search_service_unavailable_body)
                        } else {
                            stringResource(fm.corus.android.localization.CorusStrings.feed_offline_subtitle)
                        },
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize()) {
                    // Results own this surface while searching. Rebuilding the invisible
                    // browse pager (including its map) can consume the whole Back animation.
                    if (!hasSearchQuery) {
                    HorizontalPager(
                        state = browsePagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(if (showBrowseTabs) 1f else 0f),
                        // Adjacent categories prefetch normally. Building three hidden
                        // pages synchronously makes the first Back frame miss its animation.
                        beyondViewportPageCount = 0,
                        userScrollEnabled = showBrowseTabs,
                    ) { page ->
                    when (SearchTab.entries.getOrElse(page) { SearchTab.USERS }) {
                    SearchTab.LIVE -> {
                        fm.corus.android.ui.screens.live.LiveBrowseScreen(searchQuery, liveListState, isActive = showBrowseTabs && page == browsePagerState.settledPage, refreshID = liveRefreshID, onProfile = navigateToUser, onViewAll = onNavigateToLiveNow)
                    }
                    SearchTab.USERS -> {
                        SuggestedUsersContent(
                            onNavigateToMap = onNavigateToMap,                            listState = usersListState,
                            musicMatchUsers = musicMatchUsers,
                            seedTasteMatches = seedTasteMatches,
                            filterUnfollowedMatches = filterUnfollowedMatches,
                            onSetFilterUnfollowed = { filterUnfollowedMatches = it },
                            popularRailFilterFollowedIds = popularRailFilterFollowedIds,
                            showUnfollowedPopularToggle = showUnfollowedPopularToggle,
                            filterUnfollowedPopular = filterUnfollowedPopular,
                            onSetFilterUnfollowedPopular = onSetFilterUnfollowedPopular,
                            mutualConnectionUsers = mutualConnectionUsers,
                            contactMatches = contactMatches,
                            contactsSyncStatus = contactsSyncStatus,
                            isSyncingContacts = isSyncingContacts,
                            showNoContactMatches = showNoContactMatches,
                            newUsers = newUsers,
                            clubMembers = clubMembers,
                            featuredPeople = featuredPeople,
                            allFollowedIds = allFollowedIds,
                            isSuggestedLoading = isSuggestedLoading,
                            isTasteMatchPolling = isTasteMatchPolling,
                            tasteMatchLoadFailed = tasteMatchLoadFailed,
                            belowTasteMatchThreshold = belowTasteMatchThreshold,
                            viewModel = viewModel,
                            onNavigateToUser = navigateToUser,
                            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
                            onNavigateToContactFriends = onNavigateToContactFriends,
                        )
                    }
                    SearchTab.SONGS -> {
                        if (segmentedSearchEnabled) {
                            LazyColumn(
                                state = songsListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = exploreTrendingPadding,
                            ) {
                                compactTrendingSongsSection(
                                    songs = trendingSongs,
                                    isLoading = isTrendingLoading,
                                    nowPlaying = viewModel.nowPlayingManager,
                                    viewModel = viewModel,
                                    onSongTap = navigateToTrendingSong,
                                    onSeeAll = { onNavigateToTrending("songs") },
                                )
                                compactTrendingAlbumsSection(
            nowPlaying = viewModel.nowPlayingManager,
                                    albums = trendingAlbums,
                                    isLoading = isTrendingAlbumsLoading,
                                    showRank = true,
                                    viewModel = viewModel,
                                    section = SearchSection.TrendingAlbums,
                                    titleRes = fm.corus.android.localization.CorusStrings.search_section_trending_albums,
                                    icon = "album",
                                    onAlbumTap = openTrendingAlbum,
                                    onSeeAll = { onNavigateToTrending("albums") },
                                )
                                if (viewModel.concertsEnabled) {
                                    item { ConcertPreview(onSeeAll = onNavigateToConcerts, onConcert = onNavigateToConcert, onPostMusic = onPostMusic) }
                                }
                                if (trendingArtistsSectionEnabled || segmentedSearchEnabled) {
                                    compactTrendingArtistsSection(
                                        artists = trendingArtists,
                                        isLoading = isTrendingArtistsLoading,
                                        viewModel = viewModel,
                                        onArtistTap = { artist ->
                                            searchScope.launch {
                                                val route = viewModel.resolveTrendingArtist(artist)
                                                if (route != null) navigateToArtist(route.copy(saveOrigin = SongSaveOrigin.TRENDING.wireValue))
                                                else android.widget.Toast.makeText(
                                                    searchContext,
                                                    searchContext.getString(fm.corus.android.localization.CorusStrings.post_toast_artist_not_found),
                                                    android.widget.Toast.LENGTH_SHORT,
                                                ).show()
                                            }
                                        },
                                        onSeeAll = { onNavigateToTrending("artists") },
                                    )
                                }
                                compactTrendingAlbumsSection(
            nowPlaying = viewModel.nowPlayingManager,
                                    albums = newReleaseAlbums,
                                    isLoading = isNewReleaseAlbumsLoading,
                                    showRank = false,
                                    viewModel = viewModel,
                                    section = SearchSection.NewReleaseAlbums,
                                    titleRes = fm.corus.android.localization.CorusStrings.new_release_music,
                                    icon = "sparkle",
                                    onAlbumTap = { album ->
                                        album.asSongTrack()?.let { navigateToSong(it) }
                                    },
                                    onSeeAll = { onNavigateToTrending("new_release_albums") },
                                )
                                if (artistsOnCorusSectionEnabled) {
                                    artistsOnCorusSection(
                                        artists = artistsOnCorus,
                                        allFollowedIds = allFollowedIds,
                                        viewModel = viewModel,
                                        onNavigateToUser = navigateToUser,
                                        onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
                                    )
                                }
                            }
                        } else {
                            TrendingSongsContent(
                                listState = songsListState,
                                songs = trendingSongs,
                                isLoading = isTrendingLoading,
                                window = trendingSongsWindow,
                                onWindowChange = { viewModel.setTrendingSongsWindow(it) },
                                onSongTap = navigateToTrendingSong,
                                nowPlaying = viewModel.nowPlayingManager,
                                beforeHeader = {
                                    if (artistsOnCorusSectionEnabled) {
                                        artistsOnCorusSection(
                                            artists = artistsOnCorus,
                                            allFollowedIds = allFollowedIds,
                                            viewModel = viewModel,
                                            onNavigateToUser = navigateToUser,
                                            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
                                        )
                                    }
                                },
                            )
                        }
                    }
                    SearchTab.FILMS -> {
                        if (segmentedSearchEnabled) {
                            LazyColumn(
                                state = filmsListState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = exploreTrendingPadding,
                            ) {
                                compactTrendingFilmsSection(
                                    movies = trendingMovies,
                                    isLoading = isTrendingMoviesLoading,
                                    viewModel = viewModel,
                                    onFilmTap = navigateToFilm,
                                    onSeeAll = { onNavigateToTrending("films") },
                                )
                                compactTrendingFilmsSection(
                                    movies = newReleaseMovies,
                                    isLoading = isNewReleaseMoviesLoading,
                                    viewModel = viewModel,
                                    onFilmTap = navigateToFilm,
                                    onSeeAll = { onNavigateToTrending("new_release_films") },
                                    showRank = false,
                                    showYear = true,
                                    section = SearchSection.NewReleaseFilms,
                                    titleRes = fm.corus.android.localization.CorusStrings.new_release_films,
                                    icon = "sparkle",
                                    itemKeyPrefix = "nrf",
                                )
                                compactTrendingDirectorsSection(
                                    directors = trendingDirectors,
                                    isLoading = isTrendingDirectorsLoading,
                                    viewModel = viewModel,
                                    onDirectorTap = openTrendingDirector,
                                    onSeeAll = { onNavigateToTrending("directors") },
                                )
                            }
                        } else {
                            TrendingFilmsContent(
                                listState = filmsListState,
                                movies = trendingMovies,
                                isLoading = isTrendingMoviesLoading,
                                window = trendingFilmsWindow,
                                onWindowChange = { viewModel.setTrendingFilmsWindow(it) },
                                onFilmTap = navigateToFilm,
                            )
                        }
                    }
                    SearchTab.HASHTAGS -> {
                        TrendingHashtagsContent(
                            listState = hashtagsListState,
                            hashtags = trendingHashtags,
                            isLoading = isTrendingHashtagsLoading,
                            followedHashtagNames = followedHashtagNames,
                            window = trendingHashtagsWindow,
                            onWindowChange = { viewModel.setTrendingHashtagsWindow(it) },
                            onHashtagTap = { tag -> navigateToHashtag(tag.name) },
                            onToggleFollow = { tag -> viewModel.toggleHashtagFollowByName(tag.name) },
                        )
                    }
                    }
                    }
                    }
                    if (!showBrowseTabs && unifiedQueryMode) {
                    if (hasSearchQuery) {
                        when (unifiedFilter) {
                            UnifiedSearchFilter.LIVE -> fm.corus.android.ui.screens.live.LiveBrowseScreen(
                                searchQuery, liveSearchListState, isActive = true, refreshID = liveRefreshID, searchResults = true)
                            UnifiedSearchFilter.ALL -> UnifiedAllResults(
                                listState = unifiedAllListState,
                                liveSearch = liveAllSearch,
                                query = searchQuery,
                                musicSettled = lastFetchedQuery[UnifiedSearchFilter.MUSIC] == searchQuery,
                                filmSettled = lastFetchedQuery[UnifiedSearchFilter.FILM] == searchQuery,
                                userResults = userResults,
                                songResults = songSearchResults,
                                artistResults = artistSearchResults,
                                filmResults = filmSearchResults,
                                hashtagResults = hashtagSearchResults,
                                isSearching = isSearching,
                                artistPagesEnabled = artistPagesEnabled,
                                followedHashtagNames = followedHashtagNames,
                                viewModel = viewModel,
                                nowPlaying = viewModel.nowPlayingManager,
                                onSelectFilter = { viewModel.setUnifiedFilter(it) },
                                onNavigateToUser = { user ->
                                    viewModel.onUserSelected(user)
                                    navigateToUser(user)
                                },
                                onNavigateToSong = recordAndNavSong,
                                onNavigateToFilm = recordAndNavFilm,
                                onNavigateToArtist = recordAndNavArtist,
                                onNavigateToHashtag = recordAndNavHashtag,
                            )
                            UnifiedSearchFilter.USERS -> UserSearchResults(
                                listState = usersListState,
                                results = userResults,
                                isSearching = isSearching,
                                viewModel = viewModel,
                                onNavigateToUser = { user ->
                                    viewModel.onUserSelected(user)
                                    navigateToUser(user)
                                },
                            )
                            UnifiedSearchFilter.MUSIC -> SongSearchResultsList(
                                listState = songsListState,
                                viewModel = viewModel,
                                tracks = songSearchResults,
                                isSearching = isSearching,
                                onSongTap = recordAndNavSong,
                                artists = artistSearchResults,
                                albums = albumSearchResults,
                                songsFirst = songsFirst,
                                onArtistTap = recordAndNavArtist,
                                onAlbumTap = recordAndNavAlbum,
                            )
                            UnifiedSearchFilter.FILM -> FilmSearchResultsList(
                                listState = filmsListState,
                                movies = filmSearchResults,
                                isSearching = isSearching,
                                onFilmTap = recordAndNavFilm,
                                directors = directorSearchResults,
                                onDirectorTap = recordAndNavDirector,
                            )
                            UnifiedSearchFilter.HASHTAGS -> HashtagSearchResultsList(
                                listState = hashtagsListState,
                                hashtags = hashtagSearchResults,
                                isSearching = isSearching,
                                followedHashtagNames = followedHashtagNames,
                                onHashtagTap = { tag -> recordAndNavHashtag(tag.name) },
                                onToggleFollow = { tag -> viewModel.toggleHashtagFollow(tag) },
                            )
                        }
                    } else if (unifiedSearchEnabled) {
                        UnifiedZeroStateContent(
                            onNavigateToMap = onNavigateToMap,                            listState = unifiedZeroListState,
                            musicMatchUsers = musicMatchUsers,
                            seedTasteMatches = seedTasteMatches,
                            filterUnfollowedMatches = filterUnfollowedMatches,
                            onSetFilterUnfollowed = { filterUnfollowedMatches = it },
                            popularRailFilterFollowedIds = popularRailFilterFollowedIds,
                            showUnfollowedPopularToggle = showUnfollowedPopularToggle,
                            filterUnfollowedPopular = filterUnfollowedPopular,
                            onSetFilterUnfollowedPopular = onSetFilterUnfollowedPopular,
                            mutualConnectionUsers = mutualConnectionUsers,
                            contactMatches = contactMatches,
                            contactsSyncStatus = contactsSyncStatus,
                            isSyncingContacts = isSyncingContacts,
                            showNoContactMatches = showNoContactMatches,
                            newUsers = newUsers,
                            clubMembers = clubMembers,
                            artistsOnCorus = artistsOnCorus,
                            artistsOnCorusSectionEnabled = artistsOnCorusSectionEnabled,
                            allFollowedIds = allFollowedIds,
                            isSuggestedLoading = isSuggestedLoading,
                            isTasteMatchPolling = isTasteMatchPolling,
                            tasteMatchLoadFailed = tasteMatchLoadFailed,
                            belowTasteMatchThreshold = belowTasteMatchThreshold,
                            trendingSongs = trendingSongs,
                            isTrendingLoading = isTrendingLoading,
                            trendingMovies = trendingMovies,
                            isTrendingMoviesLoading = isTrendingMoviesLoading,
                            trendingHashtags = trendingHashtags,
                            isTrendingHashtagsLoading = isTrendingHashtagsLoading,
                            trendingArtists = trendingArtists,
                            isTrendingArtistsLoading = isTrendingArtistsLoading,
                            trendingArtistsSectionEnabled = trendingArtistsSectionEnabled,
                            followedHashtagNames = followedHashtagNames,
                            viewModel = viewModel,
                            onNavigateToUser = navigateToUser,
                            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
                            onNavigateToContactFriends = onNavigateToContactFriends,
                            onNavigateToSong = navigateToSong,
                            onNavigateToTrendingSong = navigateToTrendingSong,
                            onNavigateToFilm = navigateToFilm,
                            onNavigateToHashtag = navigateToHashtag,
                            onNavigateToArtist = { artist ->
                                searchScope.launch {
                                    val route = viewModel.resolveTrendingArtist(artist)
                                    if (route != null) navigateToArtist(route.copy(saveOrigin = SongSaveOrigin.TRENDING.wireValue))
                                    else android.widget.Toast.makeText(
                                        searchContext,
                                        searchContext.getString(fm.corus.android.localization.CorusStrings.post_toast_artist_not_found),
                                        android.widget.Toast.LENGTH_SHORT,
                                    ).show()
                                }
                            },
                            onNavigateToTrending = onNavigateToTrending,
                            trendingAlbums = trendingAlbums,
                            isTrendingAlbumsLoading = isTrendingAlbumsLoading,
                            newReleaseAlbums = newReleaseAlbums,
                            isNewReleaseAlbumsLoading = isNewReleaseAlbumsLoading,
                            onNavigateToAlbumRow = openTrendingAlbum,
                        )
                    }
                    }
                    }
            }
            }

            // Full-screen recent-searches overlay (matches iOS behaviour)
            if (showRecentOverlay) {
                RecentSearchesOverlay(
                    recentItems = recentSearches,
                    scrollState = recentScrollState,
                    onItemTap = { item ->
                        // Open the destination FIRST, then persist the bump — so
                        // the reactive recents flow re-emits only after we've
                        // navigated away and never reshuffles the overlay under
                        // the user's finger. The new order shows next time recents
                        // open (the flow reflects storage).
                        when (item) {
                            is RecentSearchItem.UserEntry -> navigateToUser(item.toUser())
                            is RecentSearchItem.ArtistEntry -> navigateToArtist(
                                item.toRoute().copy(saveOrigin = SongSaveOrigin.SEARCH.wireValue),
                            )
                            is RecentSearchItem.AlbumEntry -> navigateToAlbum(item.toRoute())
                            is RecentSearchItem.SongEntry -> {
                                dismissSearchInput()
                                onNavigateToSearchSong(item.toTrack())
                            }
                            is RecentSearchItem.FilmEntry -> navigateToFilm(item.toRoute())
                            is RecentSearchItem.DirectorEntry -> navigateToDirector(item.toRoute())
                            is RecentSearchItem.HashtagEntry -> navigateToHashtag(item.tag)
                        }
                        viewModel.recordRecent(item)
                    },
                    onRemove = { dedupeKey -> viewModel.removeRecentSearch(dedupeKey) },
                    onClearAll = { viewModel.clearRecentSearches() },
                )
            }
        }
    }
    }
}

@Composable
private fun SearchBarSection(
    query: String,
    showClearButton: Boolean = query.isNotBlank(),
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onFocusChanged: (Boolean) -> Unit = {},
    placeholder: String,
) {
    val keyboardController = LocalSoftwareKeyboardController.current

    // Same compact bar as Messages: tertiary icon, 8dp pad, 10dp corners.
    // Outer row is 48dp so the pill sits at the same Y as the inbox field
    // (that row is stretched by the compose IconButton).
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm)
            .heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .background(CorusColors.CardBackground, RoundedCornerShape(10.dp))
                .padding(horizontal = CorusSpacing.md, vertical = CorusSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = stringResource(fm.corus.android.localization.CorusStrings.nav_search),
                tint = CorusColors.Secondary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(CorusSpacing.sm))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(placeholder, style = CorusFont.body, color = CorusColors.Tertiary)
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { onFocusChanged(it.isFocused) },
                    textStyle = CorusFont.body.copy(color = CorusColors.Text),
                    singleLine = true,
                    cursorBrush = SolidColor(CorusColors.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { keyboardController?.hide() }),
                )
            }
            if (showClearButton) {
                IconButton(
                    onClick = onClear,
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(fm.corus.android.localization.CorusStrings.search_clear_aria),
                        tint = CorusColors.Tertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchCategoryTabBar(
    tabs: List<SearchTab>,
    selected: SearchTab,
    pagerOffset: Float,
    artistPagesEnabled: Boolean,
    onSelect: (SearchTab) -> Unit,
) {
    val labels = ArrayList<String>(tabs.size)
    for (tab in tabs) {
        val labelRes = when {
            artistPagesEnabled && tab == SearchTab.SONGS -> fm.corus.android.localization.CorusStrings.search_tab_music
            artistPagesEnabled && tab == SearchTab.FILMS -> fm.corus.android.localization.CorusStrings.film_category
            else -> tab.labelRes
        }
        labels.add(stringResource(labelRes))
    }
    ModeTabBar(
        labels = labels,
        selectedIndex = tabs.indexOf(selected).coerceAtLeast(0),
        pagerOffset = pagerOffset,
        onSelect = { index -> tabs.getOrNull(index)?.let(onSelect) },
    )
}


@Composable
private fun RecentSearchesOverlay(
    recentItems: List<RecentSearchItem>,
    scrollState: androidx.compose.foundation.ScrollState,
    onItemTap: (RecentSearchItem) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(CorusColors.Background)
            .verticalScroll(scrollState),
    ) {
        if (recentItems.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CorusSpacing.lg)
                    .padding(top = CorusSpacing.sm, bottom = CorusSpacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stringResource(fm.corus.android.localization.CorusStrings.search_recent), style = CorusFont.bodyMedium, color = CorusColors.Secondary)
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(fm.corus.android.localization.CorusStrings.search_recent_clear_all),
                    style = CorusFont.captionMedium,
                    color = CorusColors.Accent,
                    modifier = Modifier.clickable { onClearAll() },
                )
            }
            recentItems.forEach { item ->
                RecentSearchItemRow(
                    item = item,
                    onTap = { onItemTap(item) },
                    onRemove = { onRemove(item.dedupeKey) },
                )
            }
        }
    }
}

/** One "Recent" row — leading media + title/subtitle keyed to the entry's kind,
 *  plus the remove (x) button. Mirrors the artist/album/song/film/director search
 *  rows so recents feel like the results they came from. */
@Composable
private fun RecentSearchItemRow(
    item: RecentSearchItem,
    onTap: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTap() }
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RecentItemMedia(item)
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            if (item is RecentSearchItem.UserEntry) {
                UsernameWithFlair(
                    username = item.username,
                    isVerified = item.isVerified,
                    isClubMember = item.isClubMember,
                    flairStyle = item.toUser().flairStyle,
                    style = CorusFont.bodyMedium,
                    color = CorusColors.Text,
                )
                if (item.displayName.isNotBlank()) {
                    Text(
                        text = item.displayName,
                        style = CorusFont.caption,
                        color = CorusColors.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            } else {
                Text(
                    text = recentItemTitle(item),
                    style = CorusFont.bodyMedium,
                    color = CorusColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = recentItemSubtitle(item)
                if (subtitle != null) {
                    Text(
                        text = subtitle,
                        style = CorusFont.caption,
                        color = CorusColors.Secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(fm.corus.android.localization.CorusStrings.concert_remove),
                tint = CorusColors.Tertiary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** Primary line for a non-user recent entry. */
private fun recentItemTitle(item: RecentSearchItem): String = when (item) {
    is RecentSearchItem.UserEntry -> item.username
    is RecentSearchItem.ArtistEntry -> item.name
    is RecentSearchItem.AlbumEntry -> item.title
    is RecentSearchItem.SongEntry -> item.name
    is RecentSearchItem.FilmEntry -> item.title
    is RecentSearchItem.DirectorEntry -> item.name
    is RecentSearchItem.HashtagEntry -> "#${item.tag}"
}

/** Type-labelled secondary line (e.g. "Album · Modest Mouse", "Film · 2010"). */
@Composable
private fun recentItemSubtitle(item: RecentSearchItem): String? = when (item) {
    is RecentSearchItem.UserEntry -> item.displayName.ifBlank { null }
    is RecentSearchItem.ArtistEntry -> stringResource(fm.corus.android.localization.CorusStrings.profile_artist_fallback)
    is RecentSearchItem.DirectorEntry -> stringResource(fm.corus.android.localization.CorusStrings.onboarding_taste_row_director)
    is RecentSearchItem.AlbumEntry ->
        if (item.artistName.isNotBlank()) stringResource(fm.corus.android.R.string.destination_album_artist_format, item.artistName)
        else stringResource(fm.corus.android.localization.CorusStrings.share_album_word)
    is RecentSearchItem.SongEntry ->
        if (item.artistName.isNotBlank()) stringResource(fm.corus.android.R.string.destination_song_artist_format, item.artistName)
        else stringResource(fm.corus.android.localization.CorusStrings.destination_song_label)
    is RecentSearchItem.FilmEntry ->
        item.releaseYear?.takeIf { it.isNotBlank() }
            ?.let { stringResource(fm.corus.android.R.string.destination_film_year_format, it) }
            ?: stringResource(fm.corus.android.localization.CorusStrings.search_tab_film)
    is RecentSearchItem.HashtagEntry -> stringResource(fm.corus.android.localization.CorusStrings.destination_hashtag_label)
}

/** Leading 40dp media: circle for people (user/artist/director), rounded square
 *  for art (album/song/film), a hashtag glyph tile for hashtags. */
@Composable
private fun RecentItemMedia(item: RecentSearchItem) {
    when (item) {
        is RecentSearchItem.UserEntry -> UserAvatarView(
            avatarURL = item.avatarURL,
            avatarThumbURL = item.avatarThumbURL,
            displayName = item.displayName,
            size = 40.dp,
        )
        is RecentSearchItem.ArtistEntry -> RecentCircleMedia(item.imageUrl, Icons.Filled.Mic)
        is RecentSearchItem.DirectorEntry -> RecentCircleMedia(item.imageUrl, Icons.Filled.Movie)
        is RecentSearchItem.AlbumEntry -> RecentSquareMedia(item.coverUrl, Icons.Filled.MusicNote)
        is RecentSearchItem.SongEntry -> RecentSquareMedia(item.albumArtURL, Icons.Filled.MusicNote)
        is RecentSearchItem.FilmEntry -> RecentSquareMedia(item.posterURL, Icons.Filled.Movie)
        is RecentSearchItem.HashtagEntry -> RecentHashtagMedia()
    }
}

@Composable
private fun RecentCircleMedia(url: String?, fallback: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(CorusColors.CardBackground),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(fallback, contentDescription = null, tint = CorusColors.Tertiary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun RecentSquareMedia(url: String?, fallback: ImageVector) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(CorusSpacing.cornerRadius))
            .background(CorusColors.CardBackground),
        contentAlignment = Alignment.Center,
    ) {
        if (url != null) {
            AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(fallback, contentDescription = null, tint = CorusColors.Tertiary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun RecentHashtagMedia() {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(CorusSpacing.cornerRadius))
            .background(CorusColors.CardBackground),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Tag, contentDescription = null, tint = CorusColors.Accent, modifier = Modifier.size(18.dp))
    }
}

private fun LazyListScope.searchBrowseHeader(onNavigateToMap: () -> Unit) {
    item(key = "search_browse_header") {
        // Keep a measured first item so late Live results appear at the top instead
        // of being inserted above whichever item the list anchored to while loading.
        Column(Modifier.fillMaxWidth().heightIn(min = 1.dp)) {
            fm.corus.android.ui.components.ReferralInviteBanner("search")
            fm.corus.android.ui.screens.map.MapPreviewEntry(onNavigateToMap)
        }
    }
}

@Composable
private fun SuggestedUsersContent(
    onNavigateToMap: () -> Unit,
    listState: LazyListState = rememberLazyListState(),
    musicMatchUsers: List<SuggestedUserMatch>,
    seedTasteMatches: List<SuggestedUserMatch>,
    filterUnfollowedMatches: Boolean,
    onSetFilterUnfollowed: (Boolean) -> Unit,
    popularRailFilterFollowedIds: Set<String>,
    showUnfollowedPopularToggle: Boolean,
    filterUnfollowedPopular: Boolean,
    onSetFilterUnfollowedPopular: (Boolean) -> Unit,
    mutualConnectionUsers: List<SuggestedUserMatch>,
    contactMatches: List<CymbalUser>,
    contactsSyncStatus: String,
    isSyncingContacts: Boolean,
    showNoContactMatches: Boolean,
    newUsers: List<CymbalUser>,
    clubMembers: List<CymbalUser>,
    featuredPeople: List<CymbalUser>,
    allFollowedIds: Set<String>,
    isSuggestedLoading: Boolean,
    isTasteMatchPolling: Boolean,
    tasteMatchLoadFailed: Boolean,
    belowTasteMatchThreshold: Boolean,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToSuggestedUsers: (title: String, useRowLayout: Boolean, source: String) -> Unit,
    onNavigateToContactFriends: () -> Unit,
) {
    val context = LocalContext.current
    val isNewUsersLoading by viewModel.isNewUsersLoading.collectAsState()
    val isClubMembersLoading by viewModel.isClubMembersLoading.collectAsState()
    val railExcludeIds = remember(viewModel.currentUserId) {
        viewModel.currentUserId?.let { setOf(it) } ?: emptySet()
    }

    val contactPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.syncContacts(context.contentResolver)
        }
    }

    // Assembled from the shared LazyListScope section extensions below so the
    // unified zero state (UnifiedZeroStateContent) can reuse the exact same
    // sections in web's order. THIS assembly preserves today's classic order.
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = exploreHeaderInset),
    ) {
        searchBrowseHeader(onNavigateToMap)
        contactsSections(
            contactsSyncStatus = contactsSyncStatus,
            isSyncingContacts = isSyncingContacts,
            contactMatches = contactMatches,
            showNoContactMatches = showNoContactMatches,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToContactFriends = onNavigateToContactFriends,
            onRequestContacts = {
                contactPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            },
        )

        tasteMatchesSections(
            musicMatchUsers = musicMatchUsers,
            seedTasteMatches = seedTasteMatches,
            isSuggestedLoading = isSuggestedLoading,
            isTasteMatchPolling = isTasteMatchPolling,
            tasteMatchLoadFailed = tasteMatchLoadFailed,
            belowTasteMatchThreshold = belowTasteMatchThreshold,
            allFollowedIds = allFollowedIds,
            filterUnfollowedMatches = filterUnfollowedMatches,
            onSetFilterUnfollowed = onSetFilterUnfollowed,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )

        popularSection(
            railExcludeIds = railExcludeIds,
            popularRailFilterFollowedIds = popularRailFilterFollowedIds,
            allFollowedIds = allFollowedIds,
            filterUnfollowedPopular = filterUnfollowedPopular,
            showUnfollowedPopularToggle = showUnfollowedPopularToggle,
            onSetFilterUnfollowedPopular = onSetFilterUnfollowedPopular,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )

        artistsOnCorusSection(
            artists = featuredPeople,
            allFollowedIds = allFollowedIds,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
            featured = true,
        )

        clubMembersSection(
            clubMembers = clubMembers,
            isLoading = isClubMembersLoading,
            allFollowedIds = allFollowedIds,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )

        mutualConnectionsSection(
            mutualConnectionUsers = mutualConnectionUsers,
            allFollowedIds = allFollowedIds,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )

        newOnCorusSection(
            newUsers = newUsers,
            isLoading = isNewUsersLoading,
            mutualConnectionUsers = mutualConnectionUsers,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )

        inviteFriendsSection()
    }
}

// ── Zero-state section extensions ──
// Each discovery section as a LazyListScope extension so BOTH assemblies can
// share them: SuggestedUsersContent (classic Users tab, today's order) and
// UnifiedZeroStateContent (unified_search_enabled, web's order with trending
// strips interleaved). Blocks moved verbatim from SuggestedUsersContent.

private fun LazyListScope.contactsSections(
    contactsSyncStatus: String,
    isSyncingContacts: Boolean,
    contactMatches: List<CymbalUser>,
    showNoContactMatches: Boolean,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToContactFriends: () -> Unit,
    onRequestContacts: () -> Unit,
) {
    // ── Find Friends from Contacts ──
    item {
        AnimatedVisibility(
            visible = contactsSyncStatus == "notAsked",
            exit = fadeOut(tween(300)) + shrinkVertically(tween(300)),
        ) {
            Column(modifier = Modifier.padding(top = CorusSpacing.md)) {
                FindFriendsFromContactsCard(
                    isSyncing = isSyncingContacts,
                    onTap = onRequestContacts,
                    onDismiss = {
                        viewModel.dismissContactsSync()
                    },
                )
                Spacer(modifier = Modifier.height(CorusSpacing.sm))
            }
        }
    }

    // ── Friends on Corus (contact matches) ──
    if (isSyncingContacts && contactsSyncStatus == "synced") {
        item {
            SectionHeader(icon = "contacts", title = stringResource(fm.corus.android.localization.CorusStrings.search_section_friends_on_corus))
        }
        items(3) {
            SkeletonUserRow()
        }
        item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
    } else if (contactMatches.isNotEmpty()) {
        item {
            SectionHeader(
                icon = "contacts",
                title = stringResource(fm.corus.android.localization.CorusStrings.search_section_friends_on_corus),
                showSeeAll = contactMatches.size > 3,
                onSeeAll = {
                    viewModel.logSearchSectionSeeAllTapped(SearchSection.FriendsOnCorus)
                    onNavigateToContactFriends()
                },
            )
        }
        items(contactMatches.take(3), key = { "contact-${it.id}" }) { user ->
            SuggestedUserRow(
                user = user,
                subtitle = stringResource(fm.corus.android.localization.CorusStrings.search_subtitle_from_contacts),
                isFollowed = viewModel.isFollowed(user.id),
                onTap = {
                    viewModel.logSearchSectionUserTapped(SearchSection.FriendsOnCorus, user.id)
                    onNavigateToUser(user)
                },
                onFollow = { viewModel.toggleFollow(user, SearchSection.FriendsOnCorus) },
            )
        }
        item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
    } else if (showNoContactMatches) {
        item {
            NoContactMatchesCard()
        }
        item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
    }
}

private fun LazyListScope.tasteMatchesSections(
    musicMatchUsers: List<SuggestedUserMatch>,
    seedTasteMatches: List<SuggestedUserMatch>,
    isSuggestedLoading: Boolean,
    isTasteMatchPolling: Boolean,
    tasteMatchLoadFailed: Boolean,
    belowTasteMatchThreshold: Boolean,
    allFollowedIds: Set<String>,
    filterUnfollowedMatches: Boolean,
    onSetFilterUnfollowed: (Boolean) -> Unit,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToSuggestedUsers: (title: String, useRowLayout: Boolean, source: String) -> Unit,
) {
    // ── Taste Matches section ──
    // Always present the section: real cards when we have matches, a skeleton
    // while we're still loading/polling, and a short explainer whenever a user
    // has no taste matches yet so the slot reads as "coming soon" rather than
    // missing. Even below the post threshold, wait for the saved quiz check
    // before declaring an empty result. Cached quiz cards remain visible.
    if (musicMatchUsers.isNotEmpty() || seedTasteMatches.isNotEmpty()) {
        item {
            // Paginated rail backed by getTasteMatchesPage — pages the FULL
            // strength-ranked list (not the capped top-15 preview), so the
            // filter toggle is always available and "Unfollowed" can reach
            // matches ranked below the top-15. The rail owns its own data,
            // pagination, and filter; the parent only gates section
            // visibility on musicMatchUsers (from getSuggestedUsers), the
            // same way iOS keeps its parent gate.
            val tasteFilterCd = stringResource(fm.corus.android.localization.CorusStrings.search_cd_filter_taste_matches)
            val tasteMatchesTitle = stringResource(fm.corus.android.localization.CorusStrings.feed_mode_taste_matches)
            HorizontalTasteMatchesRail(
                refreshKey = musicMatchUsers.hashCode(),
                initialMatches = seedTasteMatches.ifEmpty { musicMatchUsers },
                followedIds = allFollowedIds,
                filterUnfollowed = filterUnfollowedMatches,
                onClearFilter = { onSetFilterUnfollowed(false) },
                onUserTap = { match ->
                    // Keep music_match_tapped (carries similarity_score, unique to this section)
                    viewModel.logMusicMatchTapped(match.user.id, match.matchData?.similarityScore ?: 0.0)
                    // Also fire the unified event so cross-section comparisons work.
                    viewModel.logSearchSectionUserTapped(SearchSection.TasteMatches, match.user.id)
                    onNavigateToUser(match.user)
                },
                onFollowTap = { user -> viewModel.toggleFollow(user, SearchSection.TasteMatches) },
                onSeeAll = {
                    viewModel.logSearchSectionSeeAllTapped(SearchSection.TasteMatches)
                    onNavigateToSuggestedUsers(tasteMatchesTitle, false, "tasteMatches")
                },
                // Always available when the viewer follows anyone (mirrors
                // iOS showFilterToggle: !currentUserFollowingIds.isEmpty),
                // not gated on a fragile "mix in the top-15" condition.
                trailingAction = if (allFollowedIds.isNotEmpty()) {
                    {
                        UnfollowedUsersFilterMenu(
                            filterUnfollowed = filterUnfollowedMatches,
                            onSetFilterUnfollowed = onSetFilterUnfollowed,
                            contentDescription = tasteFilterCd,
                        )
                    }
                } else null,
            )
            Spacer(modifier = Modifier.height(CorusSpacing.sm))
        }
    } else if ((isSuggestedLoading || isTasteMatchPolling) && seedTasteMatches.isEmpty()) {
        item {
            SectionHeader(icon = "sparkles", title = stringResource(fm.corus.android.localization.CorusStrings.search_section_taste_matches))
        }
        item {
            val cardWidth = horizontalRailCardWidth()
            LazyRow(
                modifier = Modifier.fillMaxWidth().deferToInnerHorizontalScroll(),
                contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
            ) {
                items(4) { SkeletonTasteMatchCard(modifier = Modifier.width(cardWidth)) }
            }
            Spacer(modifier = Modifier.height(CorusSpacing.sm))
        }
    } else if (tasteMatchLoadFailed && seedTasteMatches.isEmpty()) {
        // Failed/timed-out load with nothing to show: hide the section entirely
        // rather than implying the user has no taste matches. It reappears on the
        // next successful load (or the cold-start poll recovering).
    } else if (seedTasteMatches.isNotEmpty()) {
        // Quiz-seed fallback: the real (post-based) list settled without a
        // qualifying match, so show the SAME people the onboarding matcher
        // found for this user's quiz picks — never an explainer minutes after
        // signup promised matches. Simple static rail (no pagination/filter:
        // the onboarding matcher already returned the full ranked page).
        item {
            SectionHeader(icon = "sparkles", title = stringResource(fm.corus.android.localization.CorusStrings.search_section_taste_matches))
        }
        item {
            val cardWidth = horizontalRailCardWidth()
            LazyRow(
                modifier = Modifier.fillMaxWidth().deferToInnerHorizontalScroll(),
                contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
                horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
            ) {
                items(seedTasteMatches.size, key = { seedTasteMatches[it].user.id }) { i ->
                    val match = seedTasteMatches[i]
                    TasteMatchCard(
                        match = match,
                        isFollowing = allFollowedIds.contains(match.user.id),
                        onUserTap = {
                            viewModel.logSearchSectionUserTapped(SearchSection.TasteMatches, match.user.id)
                            onNavigateToUser(match.user)
                        },
                        onFollowTap = { viewModel.toggleFollow(match.user, SearchSection.TasteMatches) },
                        modifier = Modifier.width(cardWidth),
                    )
                }
            }
            Spacer(modifier = Modifier.height(CorusSpacing.sm))
        }
    } else {
        item {
            SectionHeader(icon = "sparkles", title = stringResource(fm.corus.android.localization.CorusStrings.search_section_taste_matches))
        }
        item {
            TasteMatchesEmptyCard()
            Spacer(modifier = Modifier.height(CorusSpacing.sm))
        }
    }
}

private fun LazyListScope.popularSection(
    railExcludeIds: Set<String>,
    popularRailFilterFollowedIds: Set<String>,
    allFollowedIds: Set<String>,
    filterUnfollowedPopular: Boolean,
    showUnfollowedPopularToggle: Boolean,
    onSetFilterUnfollowedPopular: (Boolean) -> Unit,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToSuggestedUsers: (title: String, useRowLayout: Boolean, source: String) -> Unit,
) {
    // ── Popular on Corus — paginated horizontal rail of real users ──
    item {
        val popularFilterCd = stringResource(fm.corus.android.localization.CorusStrings.search_cd_filter_popular_users)
        val popularOnCorusTitle = stringResource(fm.corus.android.localization.CorusStrings.rail_popular_on_corus)
        HorizontalPopularUsersRail(
            // Fold the followed-id set into excludeIds so the query never
            // returns already-followed accounts under the "Unfollowed"
            // filter — same as iOS. Empty when the filter is off, so "All"
            // shows everyone.
            excludeIds = railExcludeIds + popularRailFilterFollowedIds,
            followedIds = allFollowedIds,
            onUserTap = { user ->
                viewModel.logSearchSectionUserTapped(SearchSection.Popular, user.id)
                onNavigateToUser(user)
            },
            onFollowTap = { user -> viewModel.toggleFollow(user, SearchSection.Popular) },
            onSeeAll = {
                viewModel.logSearchSectionSeeAllTapped(SearchSection.Popular)
                onNavigateToSuggestedUsers(popularOnCorusTitle, false, "popular")
            },
            filterUnfollowed = filterUnfollowedPopular,
            trailingAction = if (showUnfollowedPopularToggle) {
                {
                    UnfollowedUsersFilterMenu(
                        filterUnfollowed = filterUnfollowedPopular,
                        onSetFilterUnfollowed = onSetFilterUnfollowedPopular,
                        contentDescription = popularFilterCd,
                    )
                }
            } else null,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
    }
}

private fun LazyListScope.clubMembersSection(
    clubMembers: List<CymbalUser>,
    isLoading: Boolean = false,
    allFollowedIds: Set<String>,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToSuggestedUsers: (title: String, useRowLayout: Boolean, source: String) -> Unit,
) {
    // ── Corus Club Members ──
    // Horizontal rail of TasteMatchCards ordered by initial sign-up
    // (most recent first). Mirrors web; placement matches iOS.
    if (clubMembers.isEmpty() && !isLoading) return
    if (clubMembers.isNotEmpty() || isLoading) {
        item {
            val clubMembersTitle = stringResource(fm.corus.android.localization.CorusStrings.search_section_club_members)
            SectionHeader(
                icon = "club",
                title = stringResource(fm.corus.android.localization.CorusStrings.search_section_club_members_3667655c),
                showSeeAll = true,
                onSeeAll = {
                    viewModel.logSearchSectionSeeAllTapped(SearchSection.ClubMembers)
                    onNavigateToSuggestedUsers(clubMembersTitle, false, "clubMembers")
                },
            )
        }
        item {
            if (isLoading && clubMembers.isEmpty()) {
                repeat(3) { SkeletonUserRow() }
            } else {
                ClubMembersCardRail(
                    users = clubMembers,
                    followedIds = allFollowedIds,
                    onUserTap = { user ->
                        viewModel.logSearchSectionUserTapped(SearchSection.ClubMembers, user.id)
                        onNavigateToUser(user)
                    },
                    onFollowTap = { user -> viewModel.toggleFollow(user, SearchSection.ClubMembers) },
                    memberSinceLabel = { "" },
                    subtitleForUser = { user -> user.displayName.trim() },
                )
            }
            Spacer(modifier = Modifier.height(CorusSpacing.sm))
        }
    }
}

private fun LazyListScope.artistsOnCorusSection(
    artists: List<CymbalUser>,
    allFollowedIds: Set<String>,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToSuggestedUsers: (title: String, useRowLayout: Boolean, source: String) -> Unit,
    featured: Boolean = false,
) {
    if (artists.isEmpty()) return
    val section = if (featured) SearchSection.FeaturedPeople else SearchSection.ArtistsOnCorus
    val source = if (featured) "featuredPeople" else "artistsOnCorus"
    item {
        val title = stringResource(
            if (featured) fm.corus.android.localization.CorusStrings.search_section_featured_people
            else fm.corus.android.localization.CorusStrings.search_section_artists_on_corus,
        )
        SectionHeader(
            icon = if (featured) "people" else "mic",
            title = stringResource(
                if (featured) fm.corus.android.localization.CorusStrings.search_section_featured_people_heading
                else fm.corus.android.localization.CorusStrings.search_section_artists_on_corus_ee1b8916,
            ),
            showSeeAll = true,
            onSeeAll = {
                viewModel.logSearchSectionSeeAllTapped(section)
                onNavigateToSuggestedUsers(title, false, source)
            },
        )
    }
    item {
        val context = LocalContext.current
        ClubMembersCardRail(
            users = artists,
            followedIds = allFollowedIds,
            onUserTap = { user ->
                viewModel.logSearchSectionUserTapped(section, user.id)
                onNavigateToUser(user)
            },
            onFollowTap = { user -> viewModel.toggleFollow(user, section) },
            memberSinceLabel = { "" },
            preserveOrder = true,
            viewModelKey = source,
            preferDisplayName = true,
            subtitleForUser = { user ->
                context.resources.getQuantityString(
                    fm.corus.android.R.plurals.search_followers_count,
                    user.followerCount,
                    user.followerCount,
                )
            },
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
    }
}

private fun LazyListScope.mutualConnectionsSection(
    mutualConnectionUsers: List<SuggestedUserMatch>,
    allFollowedIds: Set<String>,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToSuggestedUsers: (title: String, useRowLayout: Boolean, source: String) -> Unit,
) {
    // ── Mutual Connections section ──
    // Horizontal rail of TasteMatchCards (2x2 album-art) — matches iOS
    // SearchView.mutualConnectionsSection / MutualConnectionsCardGrid.
    if (mutualConnectionUsers.isNotEmpty()) {
        item {
            val mutualConnectionsTitle = stringResource(fm.corus.android.localization.CorusStrings.search_mutual_connections_title)
            SectionHeader(
                icon = "people",
                title = stringResource(fm.corus.android.localization.CorusStrings.search_section_mutual_connections),
                showSeeAll = mutualConnectionUsers.size > 2,
                onSeeAll = {
                    viewModel.logSearchSectionSeeAllTapped(SearchSection.MutualConnections)
                    onNavigateToSuggestedUsers(mutualConnectionsTitle, true, "mutualConnections")
                },
            )
        }
        item {
            MutualConnectionsCardRail(
                matches = mutualConnectionUsers,
                followedIds = allFollowedIds,
                onUserTap = { user ->
                    viewModel.logSearchSectionUserTapped(SearchSection.MutualConnections, user.id)
                    onNavigateToUser(user)
                },
                onFollowTap = { user -> viewModel.toggleFollow(user, SearchSection.MutualConnections) },
            )
            Spacer(modifier = Modifier.height(CorusSpacing.sm))
        }
    }
}

private fun LazyListScope.newOnCorusSection(
    newUsers: List<CymbalUser>,
    isLoading: Boolean = false,
    mutualConnectionUsers: List<SuggestedUserMatch>,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToSuggestedUsers: (title: String, useRowLayout: Boolean, source: String) -> Unit,
) {
    // ── New on Corus ──
    val seenNewIds = buildSet { mutualConnectionUsers.forEach { add(it.user.id) } }
    val displayNewUsers = newUsers.filter {
        !seenNewIds.contains(it.id) && !viewModel.isFollowed(it.id)
    }
    if (displayNewUsers.isEmpty() && !isLoading) return
    if (displayNewUsers.isNotEmpty() || isLoading) {
        item {
            val newOnCorusTitle = stringResource(fm.corus.android.localization.CorusStrings.search_section_new_on_corus)
            SectionHeader(
                icon = "new",
                title = stringResource(fm.corus.android.localization.CorusStrings.search_section_new),
                showSeeAll = displayNewUsers.size > 3,
                onSeeAll = {
                    viewModel.logSearchSectionSeeAllTapped(SearchSection.NewOnCorus)
                    onNavigateToSuggestedUsers(newOnCorusTitle, true, "new")
                },
            )
        }
        if (isLoading && displayNewUsers.isEmpty()) {
            items(3) { SkeletonUserRow() }
        } else {
            items(displayNewUsers.take(3), key = { "new-${it.id}" }) { user ->
                val context = LocalContext.current
                SuggestedUserRow(
                    user = user,
                    subtitle = user.createdAt?.let { context.getString(fm.corus.android.R.string.suggested_users_joined_format, DateUtils.relativeTime(context, it)) },
                    isFollowed = viewModel.isFollowed(user.id),
                    onTap = {
                        viewModel.logSearchSectionUserTapped(SearchSection.NewOnCorus, user.id)
                        onNavigateToUser(user)
                    },
                    onFollow = { viewModel.toggleFollow(user, SearchSection.NewOnCorus) },
                )
            }
        }
        item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
    }
}

private fun LazyListScope.inviteFriendsSection() {
    // ── Invite friends ──
    item {
            val context = LocalContext.current
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = CorusSpacing.xxxl, horizontal = CorusSpacing.lg),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(stringResource(fm.corus.android.localization.CorusStrings.feed_empty_invite_subtitle), style = CorusFont.songTitleLarge, color = CorusColors.Text)
                Spacer(modifier = Modifier.height(CorusSpacing.sm))
                Button(
                    onClick = { context.shareCorusInvite() },
                    shape = RoundedCornerShape(24.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = CorusSpacing.xl, vertical = CorusSpacing.sm),
                ) {
                    Text(stringResource(fm.corus.android.localization.CorusStrings.feed_empty_invite_button), style = CorusFont.bodyMedium)
                }
            }
        }
}

// ── Unified search (unified_search_enabled) ──

// Match Live Now's 26dp centerline. SectionHeader adds 8dp above its 24dp icon.
private val exploreHeaderInset = 6.dp
internal val exploreTrendingPadding = PaddingValues(top = exploreHeaderInset, bottom = CorusSpacing.xxxl)

/** Compact trending-songs strip on the blended zero state: header + top 4
 *  rows; See all pushes the full trending list (TrendingListScreen). Hidden
 *  when loaded-empty. */
private fun LazyListScope.compactTrendingSongsSection(
    songs: List<TrendingSong>,
    isLoading: Boolean,
    nowPlaying: fm.corus.android.domain.NowPlayingManager,
    viewModel: SearchViewModel,
    onSongTap: (CymbalTrack) -> Unit,
    onSeeAll: () -> Unit,
) {
    item {
        val window by viewModel.trendingSongsWindow.collectAsState()
        SectionHeader(
            icon = "music",
            title = stringResource(fm.corus.android.localization.CorusStrings.search_section_trending_songs).uppercase(),
            showSeeAll = true,
            trailingAction = if (viewModel.trendingSongsPreviewContextEnabled) {
                { CompactTrendingWindowPicker(window, viewModel::setTrendingSongsWindow) }
            } else null,
            onSeeAll = {
                viewModel.logSearchSectionSeeAllTapped(SearchSection.TrendingSongs)
                onSeeAll()
            },
        )
    }
    item {
        if (!isLoading && songs.isEmpty()) {
            Text(stringResource(fm.corus.android.localization.CorusStrings.search_nothing_trending), style = CorusFont.caption, color = CorusColors.Secondary, modifier = Modifier.padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md))
        } else {
            CompactDiscoverySongs(songs.map { it.track }, isLoading, nowPlaying, ranked = true, saveOrigin = SongSaveOrigin.TRENDING, peopleCounts = if (viewModel.trendingSongsPreviewContextEnabled) songs.associate { it.track.id to it.distinctAuthors } else emptyMap(), onSong = onSongTap)
        }
    }

}

/** Compact trending-films strip: header + horizontal posters + See all.
 *  New Releases reuses this with [showRank] off and [showYear] on. */
private fun LazyListScope.compactTrendingFilmsSection(
    movies: List<TrendingMovie>,
    isLoading: Boolean,
    viewModel: SearchViewModel,
    onFilmTap: (FilmDetailRoute) -> Unit,
    onSeeAll: () -> Unit,
    showRank: Boolean = true,
    showYear: Boolean = false,
    section: SearchSection = SearchSection.TrendingFilms,
    titleRes: Int = fm.corus.android.localization.CorusStrings.search_section_trending_films,
    icon: String = "film",
    itemKeyPrefix: String = "tf",
) {
    if (!isLoading && movies.isEmpty() && !showRank) return
    item {
        SectionHeader(
            icon = icon,
            title = stringResource(titleRes).uppercase(),
            showSeeAll = true,
            onSeeAll = {
                viewModel.logSearchSectionSeeAllTapped(section)
                onSeeAll()
            },
        )
    }
    // Horizontal poster slider — same reasoning as the songs strip.
    item {
        LazyRow(
            modifier = Modifier.fillMaxWidth().deferToInnerHorizontalScroll(),
            contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
        ) {
            if (isLoading) {
                items(5) {
                    Box(
                        modifier = Modifier
                            .width(90.dp)
                            .height(135.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CorusColors.CardBackground),
                    )
                }
            } else {
                items(movies, key = { "$itemKeyPrefix-${it.movieId}" }) { movie ->
                    Column(
                        modifier = Modifier
                            .width(90.dp)
                            .clickable {
                                viewModel.logSearchSectionItemTapped(
                                    section,
                                    movie.movieId.ifEmpty { movie.id },
                                )
                                onFilmTap(movie.asCymbalMovie().toFilmDetailRoute())
                            },
                    ) {
                        // Large poster first — same upscaling reasoning as
                        // the song tiles.
                        Box {
                            ShimmerAsyncImage(
                                model = movie.posterLargeURL ?: movie.posterURL,
                                contentDescription = if (showRank) {
                                    "${movie.rank}. ${movie.movieTitle}"
                                } else {
                                    movie.movieTitle
                                },
                                modifier = Modifier
                                    .width(90.dp)
                                    .height(135.dp),
                                shape = RoundedCornerShape(8.dp),
                                contentScale = ContentScale.Crop,
                            )
                            if (showRank) {
                                TrendingTileRankBadge(
                                    rank = movie.rank,
                                    modifier = Modifier.align(Alignment.TopStart),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(CorusSpacing.xs))
                        Text(movie.movieTitle, style = CorusFont.captionMedium, color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (showYear && movie.releaseYear.isNotEmpty()) {
                            Text(movie.releaseYear, style = CorusFont.caption, color = CorusColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
    item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
}

private fun LazyListScope.compactTrendingDirectorsSection(
    directors: List<TrendingDirector>,
    isLoading: Boolean,
    viewModel: SearchViewModel,
    onDirectorTap: (TrendingDirector) -> Unit,
    onSeeAll: () -> Unit,
) {
    item {
        SectionHeader(
            icon = "clapper",
            title = stringResource(fm.corus.android.localization.CorusStrings.search_section_trending_directors).uppercase(),
            showSeeAll = true,
            onSeeAll = {
                viewModel.logSearchSectionSeeAllTapped(SearchSection.TrendingDirectors)
                onSeeAll()
            },
        )
    }
    item {
        LazyRow(
            modifier = Modifier.fillMaxWidth().deferToInnerHorizontalScroll(),
            contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
        ) {
            if (isLoading) {
                items(5) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CorusColors.CardBackground),
                    )
                }
            } else {
                items(directors, key = { "td-${it.id}" }) { director ->
                    Column(
                        modifier = Modifier
                            .width(120.dp)
                            .clickable { onDirectorTap(director) },
                    ) {
                        Box {
                            if (director.catalogImageURL.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CorusColors.CardBackground),
                                )
                            } else {
                                ShimmerAsyncImage(
                                    model = director.catalogImageURL,
                                    contentDescription = "${director.rank}. ${director.directorName}",
                                    modifier = Modifier.size(120.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            TrendingTileRankBadge(
                                rank = director.rank,
                                modifier = Modifier.align(Alignment.TopStart),
                            )
                        }
                        Spacer(modifier = Modifier.height(CorusSpacing.xs))
                        Text(director.directorName, style = CorusFont.captionMedium, color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
    item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
}

/** Rank number overlaid on compact Search trending tiles. Matches iOS
 *  `TrendingTileRankBadge` — glyph at 6×3 from the corner, 32dp bloom
 *  centered on the glyph (not the corner). */
@Composable
private fun TrendingTileRankBadge(rank: Int, modifier: Modifier = Modifier) {
    var textSize by remember { mutableStateOf(IntSize.Zero) }
    val bloomSize = 32.dp
    Box(modifier = modifier.padding(start = 6.dp, top = 3.dp)) {
        if (textSize != IntSize.Zero) {
            Box(
                modifier = Modifier
                    .size(bloomSize)
                    .offset {
                        val bloomPx = bloomSize.roundToPx()
                        IntOffset(
                            x = (textSize.width - bloomPx) / 2,
                            y = (textSize.height - bloomPx) / 2,
                        )
                    }
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.32f),
                                Color.Transparent,
                            ),
                        ),
                    ),
            )
        }
        Text(
            text = rank.toString(),
            style = CorusFont.stat.copy(
                shadow = Shadow(
                    color = Color.Black.copy(alpha = 0.35f),
                    offset = Offset(0f, 1f),
                    blurRadius = 3.25f,
                ),
            ),
            color = Color.White,
            modifier = Modifier.onSizeChanged { textSize = it },
        )
    }
}

/** Compact trending-hashtags strip: header + top 3 rows + See all. */
private fun LazyListScope.compactTrendingHashtagsSection(
    hashtags: List<TrendingHashtag>,
    isLoading: Boolean,
    followedHashtagNames: Set<String>,
    viewModel: SearchViewModel,
    onHashtagTap: (TrendingHashtag) -> Unit,
    onToggleFollow: (TrendingHashtag) -> Unit,
    onSeeAll: () -> Unit,
) {
    item {
        SectionHeader(
            icon = "hashtag",
            title = stringResource(fm.corus.android.localization.CorusStrings.search_section_trending_hashtags).uppercase(),
            showSeeAll = true,
            onSeeAll = {
                viewModel.logSearchSectionSeeAllTapped(SearchSection.TrendingHashtags)
                onSeeAll()
            },
        )
    }
    if (isLoading) {
        items(3) { SkeletonSearchSongRow() }
    } else {
        val visible = hashtags.take(3)
        itemsIndexed(visible, key = { _, tag -> "th-${tag.id}" }) { index, tag ->
            val people = tag.distinctAuthors ?: 0
            val person = stringResource(fm.corus.android.localization.CorusStrings.search_trending_person)
            val peoplePlural = stringResource(fm.corus.android.localization.CorusStrings.search_trending_people)
            val followerWord = stringResource(fm.corus.android.localization.CorusStrings.hashtag_followers)
            val noun = if (people == 1) person else peoplePlural
            val subtitle = if (tag.followerCount > 0) {
                val fNoun = if (tag.followerCount == 1) followerWord.removeSuffix("s") else followerWord
                "$people $noun · ${tag.followerCount} $fNoun"
            } else {
                "$people $noun"
            }
            HashtagRow(
                name = tag.name,
                fallbackCount = people,
                subtitleOverride = subtitle,
                isFollowing = followedHashtagNames.contains(tag.name.lowercase()),
                onClick = { onHashtagTap(tag) },
                onToggleFollow = { onToggleFollow(tag) },
            )
            if (index < visible.lastIndex) {
                HorizontalDivider(modifier = Modifier.padding(start = 88.dp), color = CorusColors.Divider, thickness = 0.5.dp)
            }
        }
    }
    item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
}

private fun LazyListScope.compactTrendingAlbumsSection(
    albums: List<TrendingAlbum>,
    isLoading: Boolean,
    showRank: Boolean,
    viewModel: SearchViewModel,
    section: SearchSection,
    titleRes: Int,
    icon: String,
    onAlbumTap: (TrendingAlbum) -> Unit,
    onSeeAll: () -> Unit,
    nowPlaying: fm.corus.android.domain.NowPlayingManager,
) {
    if (!isLoading && albums.isEmpty()) return
    if (!showRank) {
        item {
            SectionHeader(icon = icon, title = stringResource(titleRes).uppercase(), showSeeAll = true, onSeeAll = onSeeAll)
                CompactDiscoverySongs(albums.mapNotNull { it.asSongTrack() }, isLoading, nowPlaying) { track ->
                albums.firstOrNull { it.trackId == track.id }?.let(onAlbumTap)
            }
        }
        return
    }
    item {
        CompactTrendingAlbumsRail(
            albums = albums,
            isLoading = isLoading,
            showRank = showRank,
            viewModel = viewModel,
            section = section,
            titleRes = titleRes,
            icon = icon,
            onAlbumTap = onAlbumTap,
            onSeeAll = onSeeAll,
        )
    }
}

@Composable
private fun CompactTrendingAlbumsRail(
    albums: List<TrendingAlbum>,
    isLoading: Boolean,
    showRank: Boolean,
    viewModel: SearchViewModel,
    section: SearchSection,
    titleRes: Int,
    icon: String,
    onAlbumTap: (TrendingAlbum) -> Unit,
    onSeeAll: () -> Unit,
) {
    Column {
        SectionHeader(
            icon = icon,
            title = stringResource(titleRes).uppercase(),
            showSeeAll = true,
            onSeeAll = {
                viewModel.logSearchSectionSeeAllTapped(section)
                onSeeAll()
            },
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth().deferToInnerHorizontalScroll(),
            contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
        ) {
            if (isLoading) {
                items(4) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CorusColors.CardBackground),
                    )
                }
            } else {
                items(albums, key = { "tal-${it.id}-${it.rank}" }) { album ->
                    Column(
                        modifier = Modifier
                            .width(120.dp)
                            .clickable { onAlbumTap(album) },
                    ) {
                        Box {
                            ShimmerAsyncImage(
                                model = album.albumArtLargeURL ?: album.albumArtURL,
                                contentDescription = "${album.rank}. ${album.displayTitle}",
                                modifier = Modifier.size(120.dp),
                                shape = RoundedCornerShape(8.dp),
                                contentScale = ContentScale.Crop,
                            )
                            if (showRank) {
                                TrendingTileRankBadge(
                                    rank = album.rank,
                                    modifier = Modifier.align(Alignment.TopStart),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(CorusSpacing.xs))
                        Text(
                            album.displayTitle,
                            style = CorusFont.captionMedium,
                            color = CorusColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        if (album.artistName.isNotEmpty()) {
                            Text(
                                album.artistName,
                                style = CorusFont.caption,
                                color = CorusColors.Secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
    }
}

/** Compact trending-artists strip: header + square art tiles + See all. */
private fun LazyListScope.compactTrendingArtistsSection(
    artists: List<TrendingArtist>,
    isLoading: Boolean,
    viewModel: SearchViewModel,
    onArtistTap: (TrendingArtist) -> Unit,
    onSeeAll: () -> Unit,
) {
    item {
        SectionHeader(
            icon = "mic",
            title = stringResource(fm.corus.android.localization.CorusStrings.search_section_trending_artists).uppercase(),
            showSeeAll = true,
            onSeeAll = {
                viewModel.logSearchSectionSeeAllTapped(SearchSection.TrendingArtists)
                onSeeAll()
            },
        )
    }
    item {
        LazyRow(
            modifier = Modifier.fillMaxWidth().deferToInnerHorizontalScroll(),
            contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
        ) {
            if (isLoading) {
                items(4) {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(CorusColors.CardBackground),
                    )
                }
            } else {
                items(artists, key = { "ta-${it.id}" }) { artist ->
                    Column(
                        modifier = Modifier
                            .width(120.dp)
                            .clickable { onArtistTap(artist) },
                    ) {
                        Box {
                            if (artist.catalogImageURL.isNullOrBlank()) {
                                Box(
                                    modifier = Modifier
                                        .size(120.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(CorusColors.CardBackground),
                                )
                            } else {
                                ShimmerAsyncImage(
                                    model = artist.catalogImageURL,
                                    contentDescription = "${artist.rank}. ${artist.artistName}",
                                    modifier = Modifier.size(120.dp),
                                    shape = RoundedCornerShape(8.dp),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                            TrendingTileRankBadge(
                                rank = artist.rank,
                                modifier = Modifier.align(Alignment.TopStart),
                            )
                        }
                        Spacer(modifier = Modifier.height(CorusSpacing.xs))
                        Text(
                            artist.artistName,
                            style = CorusFont.captionMedium,
                            color = CorusColors.Text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
    item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
}

/**
 * The unified blended zero state: every discovery section on one scroll in
 * web's order — contacts, taste matches, trending songs, trending films,
 * popular, trending hashtags, trending artists, mutual connections, club
 * members, new on Corus, invite friends. People sections keep their existing
 * rails; trending verticals appear as compact strips whose See-all opens
 * the full list.
 */
@Composable
private fun UnifiedZeroStateContent(
    onNavigateToMap: () -> Unit,
    listState: LazyListState,
    musicMatchUsers: List<SuggestedUserMatch>,
    seedTasteMatches: List<SuggestedUserMatch>,
    filterUnfollowedMatches: Boolean,
    onSetFilterUnfollowed: (Boolean) -> Unit,
    popularRailFilterFollowedIds: Set<String>,
    showUnfollowedPopularToggle: Boolean,
    filterUnfollowedPopular: Boolean,
    onSetFilterUnfollowedPopular: (Boolean) -> Unit,
    mutualConnectionUsers: List<SuggestedUserMatch>,
    contactMatches: List<CymbalUser>,
    contactsSyncStatus: String,
    isSyncingContacts: Boolean,
    showNoContactMatches: Boolean,
    newUsers: List<CymbalUser>,
    clubMembers: List<CymbalUser>,
    artistsOnCorus: List<CymbalUser>,
    artistsOnCorusSectionEnabled: Boolean,
    allFollowedIds: Set<String>,
    isSuggestedLoading: Boolean,
    isTasteMatchPolling: Boolean,
    tasteMatchLoadFailed: Boolean,
    belowTasteMatchThreshold: Boolean,
    trendingSongs: List<TrendingSong>,
    isTrendingLoading: Boolean,
    trendingMovies: List<TrendingMovie>,
    isTrendingMoviesLoading: Boolean,
    trendingHashtags: List<TrendingHashtag>,
    isTrendingHashtagsLoading: Boolean,
    trendingArtists: List<TrendingArtist>,
    isTrendingArtistsLoading: Boolean,
    trendingArtistsSectionEnabled: Boolean,
    followedHashtagNames: Set<String>,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToSuggestedUsers: (title: String, useRowLayout: Boolean, source: String) -> Unit,
    onNavigateToContactFriends: () -> Unit,
    onNavigateToSong: (CymbalTrack) -> Unit,
    onNavigateToTrendingSong: (CymbalTrack) -> Unit,
    onNavigateToFilm: (FilmDetailRoute) -> Unit,
    onNavigateToHashtag: (String) -> Unit,
    onNavigateToArtist: (TrendingArtist) -> Unit,
    onNavigateToTrending: (String) -> Unit,
    trendingAlbums: List<TrendingAlbum>,
    isTrendingAlbumsLoading: Boolean,
    newReleaseAlbums: List<TrendingAlbum>,
    isNewReleaseAlbumsLoading: Boolean,
    onNavigateToAlbumRow: (TrendingAlbum) -> Unit,
) {
    val context = LocalContext.current
    val isNewUsersLoading by viewModel.isNewUsersLoading.collectAsState()
    val isClubMembersLoading by viewModel.isClubMembersLoading.collectAsState()
    val railExcludeIds = remember(viewModel.currentUserId) {
        viewModel.currentUserId?.let { setOf(it) } ?: emptySet()
    }
    val contactPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.syncContacts(context.contentResolver)
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(0.dp),
    ) {
        searchBrowseHeader(onNavigateToMap)
        contactsSections(
            contactsSyncStatus = contactsSyncStatus,
            isSyncingContacts = isSyncingContacts,
            contactMatches = contactMatches,
            showNoContactMatches = showNoContactMatches,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToContactFriends = onNavigateToContactFriends,
            onRequestContacts = {
                contactPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
            },
        )
        tasteMatchesSections(
            musicMatchUsers = musicMatchUsers,
            seedTasteMatches = seedTasteMatches,
            isSuggestedLoading = isSuggestedLoading,
            isTasteMatchPolling = isTasteMatchPolling,
            tasteMatchLoadFailed = tasteMatchLoadFailed,
            belowTasteMatchThreshold = belowTasteMatchThreshold,
            allFollowedIds = allFollowedIds,
            filterUnfollowedMatches = filterUnfollowedMatches,
            onSetFilterUnfollowed = onSetFilterUnfollowed,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )
        compactTrendingSongsSection(
            songs = trendingSongs,
            isLoading = isTrendingLoading,
            nowPlaying = viewModel.nowPlayingManager,
            viewModel = viewModel,
            onSongTap = onNavigateToTrendingSong,
            onSeeAll = { onNavigateToTrending("songs") },
        )
        compactTrendingAlbumsSection(
            nowPlaying = viewModel.nowPlayingManager,
            albums = trendingAlbums,
            isLoading = isTrendingAlbumsLoading,
            showRank = true,
            viewModel = viewModel,
            section = SearchSection.TrendingAlbums,
            titleRes = fm.corus.android.localization.CorusStrings.search_section_trending_albums,
            icon = "album",
            onAlbumTap = onNavigateToAlbumRow,
            onSeeAll = { onNavigateToTrending("albums") },
        )
        compactTrendingAlbumsSection(
            nowPlaying = viewModel.nowPlayingManager,
            albums = newReleaseAlbums,
            isLoading = isNewReleaseAlbumsLoading,
            showRank = false,
            viewModel = viewModel,
            section = SearchSection.NewReleaseAlbums,
            titleRes = fm.corus.android.localization.CorusStrings.new_release_music,
            icon = "sparkle",
            onAlbumTap = { album ->
                album.asSongTrack()?.let { onNavigateToSong(it) }
            },
            onSeeAll = { onNavigateToTrending("new_release_albums") },
        )
        compactTrendingFilmsSection(
            movies = trendingMovies,
            isLoading = isTrendingMoviesLoading,
            viewModel = viewModel,
            onFilmTap = onNavigateToFilm,
            onSeeAll = { onNavigateToTrending("films") },
        )
        popularSection(
            railExcludeIds = railExcludeIds,
            popularRailFilterFollowedIds = popularRailFilterFollowedIds,
            allFollowedIds = allFollowedIds,
            filterUnfollowedPopular = filterUnfollowedPopular,
            showUnfollowedPopularToggle = showUnfollowedPopularToggle,
            onSetFilterUnfollowedPopular = onSetFilterUnfollowedPopular,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )
        if (artistsOnCorusSectionEnabled) {
            artistsOnCorusSection(
                artists = artistsOnCorus,
                allFollowedIds = allFollowedIds,
                viewModel = viewModel,
                onNavigateToUser = onNavigateToUser,
                onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
            )
        }
        if (trendingArtistsSectionEnabled) {
            compactTrendingArtistsSection(
                artists = trendingArtists,
                isLoading = isTrendingArtistsLoading,
                viewModel = viewModel,
                onArtistTap = onNavigateToArtist,
                onSeeAll = { onNavigateToTrending("artists") },
            )
        }
        compactTrendingHashtagsSection(
            hashtags = trendingHashtags,
            isLoading = isTrendingHashtagsLoading,
            followedHashtagNames = followedHashtagNames,
            viewModel = viewModel,
            onHashtagTap = { tag -> onNavigateToHashtag(tag.name) },
            onToggleFollow = { tag -> viewModel.toggleHashtagFollowByName(tag.name) },
            onSeeAll = { onNavigateToTrending("hashtags") },
        )
        // Mutual connections stay above club members (classic Android has
        // them flipped; unified follows web).
        mutualConnectionsSection(
            mutualConnectionUsers = mutualConnectionUsers,
            allFollowedIds = allFollowedIds,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )
        clubMembersSection(
            clubMembers = clubMembers,
            isLoading = isClubMembersLoading,
            allFollowedIds = allFollowedIds,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )
        newOnCorusSection(
            newUsers = newUsers,
            isLoading = isNewUsersLoading,
            mutualConnectionUsers = mutualConnectionUsers,
            viewModel = viewModel,
            onNavigateToUser = onNavigateToUser,
            onNavigateToSuggestedUsers = onNavigateToSuggestedUsers,
        )
        inviteFriendsSection()
    }
}

/** Pill chip row shown once a query is typed. Active chip = accent blue,
 *  matching web. */
@Composable
private fun UnifiedFilterChipRow(
    selected: UnifiedSearchFilter,
    artistPagesEnabled: Boolean,
    onSelect: (UnifiedSearchFilter) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = CorusSpacing.sm),
        contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
    ) {
        items(UnifiedSearchFilter.entries.toList(), key = { it.value }) { filter ->
            val isActive = filter == selected
            val label = when (filter) {
                UnifiedSearchFilter.LIVE -> stringResource(fm.corus.android.localization.CorusStrings.live_browse_tab)
                UnifiedSearchFilter.ALL -> stringResource(fm.corus.android.localization.CorusStrings.concert_tab_all)
                UnifiedSearchFilter.USERS -> stringResource(fm.corus.android.localization.CorusStrings.search_tab_people)
                UnifiedSearchFilter.MUSIC -> stringResource(
                    if (artistPagesEnabled) fm.corus.android.localization.CorusStrings.search_tab_music
                    else fm.corus.android.localization.CorusStrings.search_tab_songs
                )
                UnifiedSearchFilter.FILM -> stringResource(
                    if (artistPagesEnabled) fm.corus.android.localization.CorusStrings.film_category
                    else fm.corus.android.localization.CorusStrings.search_tab_films
                )
                UnifiedSearchFilter.HASHTAGS -> stringResource(fm.corus.android.localization.CorusStrings.search_tab_hashtags)
            }
            Button(
                onClick = { if (!isActive) onSelect(filter) },
                shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isActive) CorusColors.Accent else CorusColors.Background,
                    contentColor = if (isActive) Color.White else CorusColors.Secondary,
                ),
                border = if (isActive) null else androidx.compose.foundation.BorderStroke(1.dp, CorusColors.Divider),
                contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.xs),
                modifier = Modifier.height(32.dp),
            ) {
                Text(label, style = CorusFont.buttonSmall)
            }
        }
    }
}

/**
 * The blended "All" results: Users(5) → Music(2 artists + 4 songs) →
 * Film(4) → Live(1 active + 2 past) → Hashtags(3), matching iOS, except that Film swaps above
 * Music for a query that's an exact film title with no exact song match (see
 * [UnifiedSearchRanking]). Sections with results render; music/film also
 * render (as skeletons) while the fan-out is in flight — they're the slow
 * verticals, so a skeleton beats a reflow when they land. Section See-alls
 * narrow the active chip to that vertical. When only one vertical has matches
 * its cap is dropped (`soleSectionExpanded`).
 */
@Composable
internal fun UnifiedAllResults(
    listState: LazyListState,
    query: String,
    musicSettled: Boolean,
    filmSettled: Boolean,
    userResults: List<CymbalUser>,
    songResults: List<CymbalTrack>,
    artistResults: List<fm.corus.android.data.model.ArtistSummary>,
    filmResults: List<CymbalMovie>,
    hashtagResults: List<CymbalHashtag>,
    isSearching: Boolean,
    artistPagesEnabled: Boolean,
    followedHashtagNames: Set<String>,
    viewModel: SearchViewModel,
    nowPlaying: fm.corus.android.domain.NowPlayingManager,
    onSelectFilter: (UnifiedSearchFilter) -> Unit,
    onNavigateToUser: (CymbalUser) -> Unit,
    onNavigateToSong: (CymbalTrack) -> Unit,
    onNavigateToFilm: (FilmDetailRoute) -> Unit,
    onNavigateToArtist: (fm.corus.android.ui.navigation.ArtistPageRoute) -> Unit,
    onNavigateToHashtag: (String) -> Unit,
    liveSearch: fm.corus.android.ui.screens.live.LiveAllSearchState? = null,
) {
    val noMatches = !isSearching &&
        userResults.isEmpty() && songResults.isEmpty() && artistResults.isEmpty() &&
        filmResults.isEmpty() && hashtagResults.isEmpty() && liveSearch?.hasResults != true &&
        (liveSearch == null || (liveSearch.settled && !liveSearch.failed))

    // The blended caps exist to share the screen between verticals. When the
    // fan-out has settled and only one section has matches, it shows all its
    // results instead of stopping at the preview cap. An in-flight search
    // counts as "may still have results" so the list never shrinks after a
    // slow vertical lands.
    val sectionsWithResults = listOf(
        userResults.isNotEmpty(),
        songResults.isNotEmpty() || (artistPagesEnabled && artistResults.isNotEmpty()),
        filmResults.isNotEmpty(),
        hashtagResults.isNotEmpty(),
        liveSearch?.hasResults == true,
    ).count { it }
    val soleSectionExpanded = !isSearching && (liveSearch == null || liveSearch.settled) && sectionsWithResults == 1

    // Film leads Music only for an exact film-title query that music has no
    // matching hit for (song title, artist row, or song lead artist). Held back
    // until BOTH verticals have settled so the order can't shuffle under the
    // user as the slower one lands. Users and Hashtags keep their positions
    // either way.
    val followingIds by viewModel.followingIds.collectAsState()
    val localFollowedIds by viewModel.localFollowedIds.collectAsState()
    val localUnfollowedIds by viewModel.localUnfollowedIds.collectAsState()
    val followedUserIds = (followingIds + localFollowedIds) - localUnfollowedIds

    val filmsLead = musicSettled && filmSettled && UnifiedSearchRanking.filmsLeadBlendedResults(
        query = query,
        songTitles = songResults.map { it.name },
        filmTitles = filmResults.map { it.title },
        // The music section leads with artist rows (when artist pages are on),
        // so an artist match must count as a music hit and keep film from
        // jumping it (e.g. the band "Vampire Weekend" vs the same-named film).
        artistNames = if (artistPagesEnabled) artistResults.map { it.name } else emptyList(),
        // Song lead-artist credits keep music first for artist+biopic queries
        // even when artist pages are off (e.g. "jimi hendrix").
        songArtistNames = songResults.map { it.artistName },
    )

    val musicLoading = isSearching && songResults.isEmpty() && artistResults.isEmpty()
    val filmLoading = isSearching && filmResults.isEmpty()

    val musicSection: LazyListScope.() -> Unit = {
        if (musicLoading || songResults.isNotEmpty() || (artistPagesEnabled && artistResults.isNotEmpty())) {
            item {
                SectionHeader(
                    icon = "music",
                    title = stringResource(
                        if (artistPagesEnabled) fm.corus.android.localization.CorusStrings.search_tab_music
                        else fm.corus.android.localization.CorusStrings.search_tab_songs
                    ).uppercase(),
                    showSeeAll = true,
                    onSeeAll = { onSelectFilter(UnifiedSearchFilter.MUSIC) },
                )
            }
            if (musicLoading) {
                items(4) { SkeletonSearchSongRow() }
            } else {
                // Artist rows lead; albums are omitted in the blended view
                // (web parity) — the Music chip has the full list.
                if (artistPagesEnabled) {
                    items(artistResults.take(2), key = { "a-${it.id}" }) { artist ->
                        ArtistSearchRow(artist = artist, onClick = {
                            onNavigateToArtist(
                                fm.corus.android.ui.navigation.ArtistPageRoute(
                                    artistId = artist.id,
                                    name = artist.name,
                                    imageUrl = artist.imageUrl,
                                )
                            )
                        })
                    }
                }
                val visibleSongs = if (soleSectionExpanded) songResults else songResults.take(4)
                itemsIndexed(visibleSongs, key = { _, track -> "s-${track.id}" }) { index, track ->
                    SongSearchRow(track = track, viewModel = viewModel, onClick = { onNavigateToSong(track) })
                    if (index < visibleSongs.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
        }
    }

    val filmSection: LazyListScope.() -> Unit = {
        if (filmLoading || filmResults.isNotEmpty()) {
            item {
                SectionHeader(
                    icon = "film",
                    title = stringResource(
                        if (artistPagesEnabled) fm.corus.android.localization.CorusStrings.film_category
                        else fm.corus.android.localization.CorusStrings.search_tab_films
                    ).uppercase(),
                    showSeeAll = true,
                    onSeeAll = { onSelectFilter(UnifiedSearchFilter.FILM) },
                )
            }
            if (filmLoading) {
                items(4) { SkeletonTrendingFilmRow() }
            } else {
                val visibleMovies = if (soleSectionExpanded) filmResults else filmResults.take(4)
                itemsIndexed(visibleMovies, key = { _, movie -> "f-${movie.id}" }) { index, movie ->
                    // Director rows are omitted in the blended view (web
                    // parity) — the Film chip has them.
                    FilmSearchResultRow(movie = movie, onClick = {
                        onNavigateToFilm(movie.toFilmDetailRoute())
                    })
                    if (index < visibleMovies.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = CorusSpacing.sm),
    ) {
        // ── Users ──
        if (userResults.isNotEmpty()) {
            item {
                SectionHeader(
                    icon = "people",
                    title = stringResource(fm.corus.android.localization.CorusStrings.search_tab_people).uppercase(),
                    showSeeAll = true,
                    onSeeAll = { onSelectFilter(UnifiedSearchFilter.USERS) },
                )
            }
            val visibleUsers = if (soleSectionExpanded) userResults else userResults.take(5)
            items(visibleUsers, key = { "u-${it.id}" }) { user ->
                SuggestedUserRow(
                    user = user,
                    isFollowed = followedUserIds.contains(user.id),
                    onTap = { onNavigateToUser(user) },
                    onFollow = { viewModel.toggleFollow(user) },
                )
            }
            item { Spacer(modifier = Modifier.height(CorusSpacing.sm)) }
        }

        // ── Music / Film (order set by `filmsLead`) ──
        if (filmsLead) {
            filmSection()
            musicSection()
        } else {
            musicSection()
            filmSection()
        }

        // Same position and preview limits as iOS All search.
        if (liveSearch != null && (liveSearch.hasResults || liveSearch.failed)) {
            item {
                SectionHeader(icon = "mic",
                    title = stringResource(fm.corus.android.localization.CorusStrings.live_browse_tab).uppercase(),
                    showSeeAll = true, onSeeAll = { onSelectFilter(UnifiedSearchFilter.LIVE) })
            }
            items(liveSearch.active.snapshot?.rooms.orEmpty().take(1), key = { "live-active-${it.room.id}" }) { entry ->
                Box(Modifier.padding(horizontal = CorusSpacing.lg)) {
                    fm.corus.android.ui.screens.live.LiveRoomSearchRow(entry.room, entry.previews, true) {
                        liveSearch.openActive(entry.room)
                    }
                }
            }
            items(liveSearch.past.rooms.take(2), key = { "live-past-${it.room.id}" }) { entry ->
                Box(Modifier.padding(horizontal = CorusSpacing.lg)) {
                    fm.corus.android.ui.screens.live.LiveRoomSearchRow(entry.room, entry.previews, false) {
                        liveSearch.openPast(entry.room)
                    }
                }
            }
            if (liveSearch.failed) item {
                TextButton(onClick = liveSearch.retry, modifier = Modifier.padding(horizontal = CorusSpacing.lg)) {
                    Text(stringResource(fm.corus.android.localization.CorusStrings.live_browse_error))
                }
            }
            item { Spacer(Modifier.height(CorusSpacing.sm)) }
        }

        // ── Hashtags ──
        if (hashtagResults.isNotEmpty()) {
            item {
                SectionHeader(
                    icon = "hashtag",
                    title = stringResource(fm.corus.android.localization.CorusStrings.search_tab_hashtags).uppercase(),
                    showSeeAll = true,
                    onSeeAll = { onSelectFilter(UnifiedSearchFilter.HASHTAGS) },
                )
            }
            val visibleTags = if (soleSectionExpanded) hashtagResults else hashtagResults.take(3)
            itemsIndexed(visibleTags, key = { _, tag -> "h-${tag.name}" }) { index, tag ->
                HashtagRow(
                    name = tag.name,
                    fallbackCount = tag.cymbalCount,
                    isFollowing = followedHashtagNames.contains(tag.name.lowercase()),
                    onClick = { onNavigateToHashtag(tag.name) },
                    onToggleFollow = { viewModel.toggleHashtagFollow(tag) },
                )
                if (index < visibleTags.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 88.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                }
            }
        }

        // ── No matches (every vertical settled empty) ──
        if (noMatches) {
            item {
                Text(
                    stringResource(fm.corus.android.localization.CorusStrings.search_no_matches),
                    style = CorusFont.body,
                    color = CorusColors.Secondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(CorusSpacing.xxl),
                )
            }
        }
    }
}

@Composable
private fun FindFriendsFromContactsCard(
    isSyncing: Boolean,
    onTap: () -> Unit,
    onDismiss: () -> Unit = {},
) {
    val cardShape = RoundedCornerShape(CorusSpacing.cornerRadiusMedium)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg)
            .clip(cardShape)
            .background(CorusColors.CardBackground)
            .border(0.5.dp, CorusColors.Divider, cardShape)
            .padding(horizontal = CorusSpacing.md, vertical = CorusSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Balances the dismiss icon on the right so the icon + title stay
            // optically centered in the card.
            Spacer(modifier = Modifier.size(18.dp))

            Text(
                stringResource(fm.corus.android.localization.CorusStrings.search_contacts_card_title),
                style = CorusFont.songTitle,
                color = CorusColors.Text,
                textAlign = TextAlign.Center,
                modifier = Modifier.weight(1f),
            )

            Icon(
                Icons.Filled.Close,
                contentDescription = stringResource(fm.corus.android.localization.CorusStrings.parity_e45714907316),
                tint = CorusColors.Tertiary,
                modifier = Modifier
                    .size(18.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onDismiss),
            )
        }

        Spacer(modifier = Modifier.height(CorusSpacing.xs))

        Text(
            stringResource(fm.corus.android.localization.CorusStrings.search_contacts_card_subtitle),
            style = CorusFont.caption,
            color = CorusColors.Secondary,
            textAlign = TextAlign.Center,
        )

        Spacer(modifier = Modifier.height(CorusSpacing.md))

        Button(
            onClick = onTap,
            enabled = !isSyncing,
            shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
            colors = ButtonDefaults.buttonColors(
                containerColor = CorusColors.Accent,
                contentColor = Color.White,
            ),
            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
            modifier = Modifier.heightIn(min = 0.dp),
        ) {
            if (isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    color = Color.White,
                    strokeWidth = 2.dp,
                )
            } else {
                Text(stringResource(fm.corus.android.localization.CorusStrings.search_contacts_card_sync), style = CorusFont.buttonSmall)
            }
        }
    }
}

@Composable
private fun NoContactMatchesCard() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = CorusSpacing.lg),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(fm.corus.android.localization.CorusStrings.search_no_contact_matches_title),
            style = CorusFont.body,
            color = CorusColors.Secondary,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.xxs))
        Text(
            stringResource(fm.corus.android.localization.CorusStrings.search_no_contact_matches_subtitle),
            style = CorusFont.caption,
            color = CorusColors.Tertiary,
        )
    }
}

/**
 * Empty state for the Taste Matches rail shown to brand-new users who haven't
 * posted yet (no taste data to match on). Explains what the section will become
 * so it reads as "coming soon" rather than a broken/empty rail.
 */
@Composable
internal fun TasteMatchesEmptyCard() {
    val shape = RoundedCornerShape(CorusSpacing.cornerRadiusLarge)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg)
            .clip(shape)
            .background(CorusColors.CardBackground)
            .border(0.5.dp, CorusColors.Divider, shape)
            .padding(CorusSpacing.md),
    ) {
        Text(
            stringResource(fm.corus.android.localization.CorusStrings.search_section_taste_matches_empty_signed_in),
            style = CorusFont.body,
            color = CorusColors.Secondary,
        )
    }
}

@Composable
internal fun SectionHeader(
    icon: String,
    title: String,
    showSeeAll: Boolean = false,
    onSeeAll: () -> Unit = {},
    trailingAction: (@Composable () -> Unit)? = null,
    seeAllLabel: String? = null,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val iconVector = when (icon) {
            "people" -> Icons.Filled.People
            "trending" -> Icons.Filled.AutoAwesome
            "new" -> Icons.Filled.PersonAdd
            "contacts" -> Icons.Filled.Contacts
            "bot" -> Icons.Filled.SmartToy
            "hashtag" -> Icons.Filled.Tag
            "fire" -> Icons.Filled.LocalFireDepartment
            "music" -> Icons.Filled.MusicNote
            "film" -> Icons.Filled.Movie
            "mic" -> Icons.Filled.Mic
            "album" -> Icons.Filled.Album
            "ticket" -> Icons.Filled.ConfirmationNumber
            "new_release" -> Icons.Filled.NewReleases
            "sparkle" -> Icons.Filled.AutoAwesome
            "clapper" -> Icons.Filled.MovieCreation
            else -> null
        }
        if (iconVector != null) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = CorusColors.Accent,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(CorusSpacing.sm))
        } else if (icon == "sparkles") {
            // Taste Matches: the custom two-circle Venn with the lens-shaped
            // overlap shaded in (matches the taste-match sheet hero on iOS).
            VennDiagramIcon(
                size = 24.dp,
                color = CorusColors.Accent,
                shadedIntersection = true,
            )
            Spacer(modifier = Modifier.width(CorusSpacing.sm))
        } else if (icon == "club") {
            // Match web/iOS: brand the section with the Corus logo mark — same
            // asset used for the club-member flair badge.
            Icon(
                painter = androidx.compose.ui.res.painterResource(
                    fm.corus.android.R.drawable.logo_no_background
                ),
                contentDescription = null,
                tint = CorusColors.Accent,
                modifier = Modifier.size(24.dp),
            )
            Spacer(modifier = Modifier.width(CorusSpacing.sm))
        }
        Text(
            title,
            style = CorusFont.sectionHeader,
            color = CorusColors.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier,
        )
        if (trailingAction != null) {
            Spacer(modifier = Modifier.width(CorusSpacing.sm))
            trailingAction()
        }
        Spacer(modifier = Modifier.weight(1f))
        if (showSeeAll) {
            Text(
                seeAllLabel ?: stringResource(fm.corus.android.localization.CorusStrings.concert_see_all),
                style = CorusFont.captionMedium,
                color = CorusColors.Accent,
                modifier = Modifier.clickable(onClick = onSeeAll),
            )
        }
    }
}

@Composable
internal fun UnfollowedUsersFilterMenu(
    filterUnfollowed: Boolean,
    onSetFilterUnfollowed: (Boolean) -> Unit,
    contentDescription: String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(
            onClick = { expanded = true },
            modifier = Modifier.size(24.dp),
        ) {
            Icon(
                imageVector = if (filterUnfollowed) {
                    Icons.Filled.FilterAlt
                } else {
                    Icons.Outlined.FilterAlt
                },
                contentDescription = contentDescription,
                tint = if (filterUnfollowed) CorusColors.Accent else CorusColors.Tertiary,
                modifier = Modifier.size(16.dp),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(stringResource(fm.corus.android.localization.CorusStrings.concert_tab_all)) },
                onClick = {
                    onSetFilterUnfollowed(false)
                    expanded = false
                },
                leadingIcon = if (!filterUnfollowed) {
                    { Icon(Icons.Filled.Check, contentDescription = null) }
                } else null,
            )
            DropdownMenuItem(
                text = { Text(stringResource(fm.corus.android.localization.CorusStrings.search_filter_unfollowed)) },
                onClick = {
                    onSetFilterUnfollowed(true)
                    expanded = false
                },
                leadingIcon = if (filterUnfollowed) {
                    { Icon(Icons.Filled.Check, contentDescription = null) }
                } else null,
            )
        }
    }
}

@Composable
private fun UserSearchResults(
    listState: LazyListState = rememberLazyListState(),
    results: List<CymbalUser>,
    isSearching: Boolean,
    viewModel: SearchViewModel,
    onNavigateToUser: (CymbalUser) -> Unit,
) {
    val followingIds by viewModel.followingIds.collectAsState()
    val localFollowedIds by viewModel.localFollowedIds.collectAsState()
    val localUnfollowedIds by viewModel.localUnfollowedIds.collectAsState()
    val followedUserIds = (followingIds + localFollowedIds) - localUnfollowedIds
    LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
        if (isSearching && results.isEmpty()) {
            items(6) { SkeletonSearchUserRow() }
        } else if (results.isEmpty()) {
            item {
                Text(
                    stringResource(fm.corus.android.localization.CorusStrings.parity_612eb3c64c41),
                    style = CorusFont.body,
                    color = CorusColors.Secondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(CorusSpacing.xxl),
                )
            }
        } else {
            items(results, key = { it.id }) { user ->
                SuggestedUserRow(
                    user = user,
                    isFollowed = followedUserIds.contains(user.id),
                    onTap = { onNavigateToUser(user) },
                    onFollow = { viewModel.toggleFollow(user) },
                )
            }
        }
    }
}

@Composable
fun SuggestedUserRow(
    user: CymbalUser,
    subtitle: String? = null,
    isFollowed: Boolean = false,
    onTap: () -> Unit = {},
    onFollow: () -> Unit = {},
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onTap),
            verticalAlignment = Alignment.CenterVertically,
        ) {
        UserAvatarView(avatarURL = user.avatarURL, displayName = user.displayName, size = 44.dp)
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            // Lead with the @username (with flair) to match search/follow lists;
            // display name sits muted below.
            UsernameWithFlair(
                username = user.username,
                isVerified = user.isVerified,
                isClubMember = user.isClubMember,
                flairStyle = user.flairStyle,
                isBot = user.isBot,
                showAtPrefix = true,
                style = CorusFont.username,
                color = CorusColors.Text,
            )
            if (user.displayName.isNotBlank()) {
                Text(
                    text = user.displayName,
                    style = CorusFont.caption,
                    color = CorusColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            // Flavor text (subtitle like "Followed by @user1, @user2")
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = CorusFont.caption,
                    color = CorusColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        }
        Button(
            onClick = onFollow,
            shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isFollowed) CorusColors.CardBackground else CorusColors.Accent,
                contentColor = if (isFollowed) CorusColors.Secondary else Color.White,
            ),
            border = if (isFollowed) androidx.compose.foundation.BorderStroke(1.dp, CorusColors.Divider) else null,
            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.xs),
            modifier = Modifier.height(30.dp),
        ) {
            Text(if (isFollowed) stringResource(fm.corus.android.localization.CorusStrings.following_status) else stringResource(fm.corus.android.localization.CorusStrings.follow_action), style = CorusFont.buttonSmall)
        }
    }
}

@Composable
internal fun TrendingSongsContent(
    listState: LazyListState = rememberLazyListState(),
    songs: List<TrendingSong>,
    isLoading: Boolean,
    window: TrendingWindow,
    onWindowChange: (TrendingWindow) -> Unit,
    onSongTap: (CymbalTrack) -> Unit,
    nowPlaying: fm.corus.android.domain.NowPlayingManager,
    modifier: Modifier = Modifier,
    beforeHeader: LazyListScope.() -> Unit = {},
) {
    // Chart as play queue so mini-player Next walks the list. TIDAL/Deezer
    // exclusives are excluded — link-out only, same as iOS trendingSongQueue().
    val queue = remember(songs) {
        songs
            .map { it.track }
            .filter { it.source != TrackSource.TIDAL && it.source != TrackSource.DEEZER }
            .map { it.toQueuedTrack().copy(saveOrigin = SongSaveOrigin.TRENDING) }
    }
    val header: @Composable () -> Unit = {
        TrendingHeader(iconName = "music", window = window, onWindowChange = onWindowChange)
    }
    if (isLoading) {
        LazyColumn(state = listState, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            beforeHeader()
            item { header() }
            items(5) { SkeletonTrendingSongRow() }
        }
        return
    }
    if (songs.isEmpty()) {
        // Keep the header with its picker visible so the user can pick a
        // different window when one is empty (e.g. nothing trending this week).
        LazyColumn(state = listState, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            beforeHeader()
            item { header() }
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("\uD83C\uDFB5", style = CorusFont.songTitleLarge, modifier = Modifier.padding(bottom = CorusSpacing.sm))
                        Text(stringResource(fm.corus.android.localization.CorusStrings.search_nothing_trending), style = CorusFont.bodyMedium, color = CorusColors.Secondary)
                        Text(stringResource(fm.corus.android.localization.CorusStrings.search_post_some_songs), style = CorusFont.body, color = CorusColors.Tertiary)
                    }
                }
            }
        }
    } else {
        LazyColumn(state = listState, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            beforeHeader()
            item { header() }
            itemsIndexed(songs) { index, song ->
                CatalogTrackRow(discovery = true, discoveryRank = index + 1, discoveryPeopleCount = song.distinctAuthors, track = song.track, nowPlaying = nowPlaying, queue = queue,
                    onRowTap = { nowPlaying.stageCatalogQueue(queue); onSongTap(song.track) }, onPreviewStarted = {})

            }
        }
    }
}

@Composable
private fun TrendingSongRow(
    song: TrendingSong,
    nowPlaying: fm.corus.android.domain.NowPlayingManager,
    queue: List<QueuedTrack> = emptyList(),
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${song.rank}",
            style = CorusFont.bodyMedium,
            color = CorusColors.Tertiary,
            modifier = Modifier.width(24.dp),
        )
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        fm.corus.android.ui.components.SongPreviewArtwork(
            track = song.track,
            nowPlaying = nowPlaying,
            size = 44.dp,
            cornerRadius = 4.dp,
            contentDescription = song.track.name,
            queue = queue,
        )
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(song.track.name, style = CorusFont.bodyMedium, color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(song.track.artistName, style = CorusFont.caption, color = CorusColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(CorusSpacing.xs)) {
            song.distinctAuthors?.takeIf { it > 0 }?.let { TrendingPeopleCount(it) }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CorusColors.Tertiary, modifier = Modifier.size(16.dp))
        }
    }
}

@Composable
internal fun TrendingArtistsContent(
    listState: LazyListState = rememberLazyListState(),
    artists: List<TrendingArtist>,
    isLoading: Boolean,
    window: TrendingWindow,
    onWindowChange: (TrendingWindow) -> Unit,
    onArtistTap: (TrendingArtist) -> Unit,
) {
    val header: @Composable () -> Unit = {
        TrendingHeader(
            iconName = "mic",
            window = window,
            onWindowChange = onWindowChange,
        )
    }
    if (isLoading) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            items(5) { SkeletonTrendingSongRow() }
        }
        return
    }
    if (artists.isEmpty()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = null,
                            tint = CorusColors.Tertiary,
                            modifier = Modifier.size(36.dp).padding(bottom = CorusSpacing.sm),
                        )
                        Text(stringResource(fm.corus.android.localization.CorusStrings.search_nothing_trending), style = CorusFont.bodyMedium, color = CorusColors.Secondary)
                    }
                }
            }
        }
    } else {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            itemsIndexed(artists) { index, artist ->
                TrendingArtistRow(artist = artist, onClick = { onArtistTap(artist) })
                if (index < artists.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun TrendingArtistRow(
    artist: TrendingArtist,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${artist.rank}",
            style = CorusFont.bodyMedium,
            color = CorusColors.Tertiary,
            modifier = Modifier.width(24.dp),
        )
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        if (artist.catalogImageURL.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(CorusColors.CardBackground),
            )
        } else {
            ShimmerAsyncImage(
                model = artist.catalogImageURL,
                contentDescription = artist.artistName,
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(4.dp),
                contentScale = ContentScale.Crop,
            )
        }
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        Text(
            artist.artistName,
            style = CorusFont.bodyMedium,
            color = CorusColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        artist.distinctAuthors?.takeIf { it > 0 }?.let { TrendingPeopleCount(it) }
    }
}

@Composable
private fun TrendingPeopleCount(count: Int) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Icon(Icons.Filled.People, contentDescription = null, tint = CorusColors.Tertiary, modifier = Modifier.size(14.dp))
        Text("$count", style = CorusFont.caption.copy(fontFeatureSettings = "tnum"), color = CorusColors.Tertiary)
    }
}

@Composable
internal fun TrendingAlbumsContent(
    listState: LazyListState = rememberLazyListState(),
    albums: List<TrendingAlbum>,
    isLoading: Boolean,
    window: TrendingWindow? = null,
    onWindowChange: ((TrendingWindow) -> Unit)? = null,
    showRank: Boolean = true,
    staticHeaderIcon: String? = null,
    staticHeaderTitle: String? = null,
    emptyMessage: String? = null,
    onAlbumTap: (TrendingAlbum) -> Unit,
) {
    val header: @Composable () -> Unit = {
        if (window != null && onWindowChange != null) {
            TrendingHeader(iconName = "album", window = window, onWindowChange = onWindowChange)
        } else if (staticHeaderIcon != null && staticHeaderTitle != null) {
            SectionHeader(icon = staticHeaderIcon, title = staticHeaderTitle.uppercase())
        }
    }
    if (isLoading) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            items(5) { SkeletonTrendingSongRow() }
        }
        return
    }
    if (albums.isEmpty()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    Text(
                        emptyMessage ?: stringResource(fm.corus.android.localization.CorusStrings.search_nothing_trending),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Secondary,
                    )
                }
            }
        }
    } else {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            itemsIndexed(albums) { index, album ->
                TrendingAlbumRow(album = album, showRank = showRank, onClick = { onAlbumTap(album) })
                if (index < albums.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
private fun TrendingAlbumRow(
    album: TrendingAlbum,
    showRank: Boolean = true,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showRank) {
            Text(
                text = "${album.rank}",
                style = CorusFont.bodyMedium,
                color = CorusColors.Tertiary,
                modifier = Modifier.width(24.dp),
            )
            Spacer(modifier = Modifier.width(CorusSpacing.md))
        }
        ShimmerAsyncImage(
            model = album.albumArtLargeURL ?: album.albumArtURL,
            contentDescription = album.displayTitle,
            modifier = Modifier.size(44.dp),
            shape = RoundedCornerShape(4.dp),
            contentScale = ContentScale.Crop,
        )
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                album.displayTitle,
                style = CorusFont.bodyMedium,
                color = CorusColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (album.artistName.isNotEmpty()) {
                Text(
                    album.artistName,
                    style = CorusFont.caption,
                    color = CorusColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        album.distinctAuthors?.takeIf { it > 0 }?.let { TrendingPeopleCount(it) }
    }
}

@Composable
internal fun TrendingFilmsContent(
    listState: LazyListState = rememberLazyListState(),
    movies: List<TrendingMovie>,
    isLoading: Boolean,
    window: TrendingWindow? = null,
    onWindowChange: ((TrendingWindow) -> Unit)? = null,
    showRank: Boolean = true,
    staticHeaderIcon: String? = null,
    staticHeaderTitle: String? = null,
    emptyMessage: String? = null,
    onFilmTap: (FilmDetailRoute) -> Unit,
) {
    val header: @Composable () -> Unit = {
        if (window != null && onWindowChange != null) {
            TrendingHeader(iconName = "film", window = window, onWindowChange = onWindowChange)
        } else if (staticHeaderIcon != null && staticHeaderTitle != null) {
            SectionHeader(icon = staticHeaderIcon, title = staticHeaderTitle.uppercase())
        }
    }
    if (isLoading) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            items(10) { SkeletonTrendingFilmRow() }
        }
        return
    }
    if (movies.isEmpty()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("\uD83C\uDFAC", style = CorusFont.songTitleLarge, modifier = Modifier.padding(bottom = CorusSpacing.sm))
                        Text(
                            emptyMessage ?: stringResource(fm.corus.android.localization.CorusStrings.search_no_trending_films),
                            style = CorusFont.bodyMedium,
                            color = CorusColors.Secondary,
                        )
                        if (emptyMessage == null) {
                            Text(stringResource(fm.corus.android.localization.CorusStrings.search_post_some_films), style = CorusFont.body, color = CorusColors.Tertiary)
                        }
                    }
                }
            }
        }
    } else {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            itemsIndexed(movies) { index, movie ->
                TrendingFilmRow(movie = movie, showRank = showRank, onClick = {
                    onFilmTap(FilmDetailRoute(
                        movieId = movie.movieId,
                        movieTitle = movie.movieTitle,
                        directorName = movie.directorName.ifBlank { null },
                        releaseYear = movie.releaseYear.ifBlank { null },
                        posterURL = movie.posterURL,
                        posterLargeURL = movie.posterLargeURL,
                        trailerURL = movie.trailerURL,
                        movieReleaseDate = movie.movieReleaseDate,
                    ))
                })
                if (index < movies.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                }
            }
        }
    }
}

@Composable
internal fun TrendingDirectorsContent(
    listState: LazyListState = rememberLazyListState(),
    directors: List<TrendingDirector>,
    isLoading: Boolean,
    window: TrendingWindow,
    onWindowChange: (TrendingWindow) -> Unit,
    onDirectorTap: (TrendingDirector) -> Unit,
) {
    val header: @Composable () -> Unit = {
        TrendingHeader(iconName = "clapper", window = window, onWindowChange = onWindowChange)
    }
    if (isLoading) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            items(10) { SkeletonTrendingFilmRow() }
        }
        return
    }
    if (directors.isEmpty()) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(top = 48.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Filled.MovieCreation,
                            contentDescription = null,
                            tint = CorusColors.Tertiary,
                            modifier = Modifier.size(36.dp).padding(bottom = CorusSpacing.sm),
                        )
                        Text(stringResource(fm.corus.android.localization.CorusStrings.search_nothing_trending), style = CorusFont.bodyMedium, color = CorusColors.Secondary)
                    }
                }
            }
        }
    } else {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl)) {
            item { header() }
            itemsIndexed(directors) { index, director ->
                TrendingDirectorRow(director = director, onClick = { onDirectorTap(director) })
                if (index < directors.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                }
            }
        }
    }
}

/** Section header for trending content. The whole phrase
 *  ("TRENDING THIS WEEK ▾") is one tappable Row anchoring a DropdownMenu, so
 *  the picker can never visually disjoin from the surrounding text — they
 *  re-render as one unit even during pull-to-refresh / state changes. Mirrors
 *  the iOS `trendingSectionHeader`. */
@Composable
private fun CompactTrendingWindowPicker(window: TrendingWindow, onWindowChange: (TrendingWindow) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val labelRes = when (window) {
        TrendingWindow.WEEK -> fm.corus.android.localization.CorusStrings.search_trending_window_week_180bcf68
        TrendingWindow.MONTH -> fm.corus.android.localization.CorusStrings.search_trending_window_month_ad6dd570
        TrendingWindow.YEAR -> fm.corus.android.localization.CorusStrings.search_trending_window_year_bcfd14f2
    }
    Box {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { expanded = true }) {
            Text("·", style = CorusFont.sectionHeader, color = CorusColors.Secondary)
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(labelRes), style = CorusFont.sectionHeader, color = CorusColors.Text)
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(fm.corus.android.localization.CorusStrings.search_trending_window_aria), tint = CorusColors.Text, modifier = Modifier.size(14.dp))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            TrendingWindow.values().forEach { option ->
                val optionLabel = when (option) {
                    TrendingWindow.WEEK -> fm.corus.android.localization.CorusStrings.search_trending_window_week_180bcf68
                    TrendingWindow.MONTH -> fm.corus.android.localization.CorusStrings.search_trending_window_month_ad6dd570
                    TrendingWindow.YEAR -> fm.corus.android.localization.CorusStrings.search_trending_window_year_bcfd14f2
                }
                DropdownMenuItem(text = { Text(stringResource(optionLabel)) }, onClick = {
                    expanded = false
                    if (option != window) onWindowChange(option)
                })
            }
        }
    }
}

@Composable
private fun TrendingHeader(
    iconName: String,
    window: TrendingWindow,
    onWindowChange: (TrendingWindow) -> Unit,
    /** Optional noun to render "TRENDING HASHTAGS · WEEK ▾". */
    noun: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val iconVector = when (iconName) {
        "music" -> Icons.Filled.MusicNote
        "film" -> Icons.Filled.Movie
        "hashtag" -> Icons.Filled.Tag
        "mic" -> Icons.Filled.Mic
        "album" -> Icons.Filled.Album
        "clapper" -> Icons.Filled.MovieCreation
        else -> null
    }
    val windowLabelRes = when (window) {
        TrendingWindow.WEEK -> fm.corus.android.localization.CorusStrings.search_trending_window_week_180bcf68
        TrendingWindow.MONTH -> fm.corus.android.localization.CorusStrings.search_trending_window_month_ad6dd570
        TrendingWindow.YEAR -> fm.corus.android.localization.CorusStrings.search_trending_window_year_bcfd14f2
    }
    val prefixText = if (!noun.isNullOrEmpty()) {
        stringResource(fm.corus.android.localization.CorusStrings.search_section_trending) +
            " " + noun.uppercase() + " · "
    } else {
        stringResource(fm.corus.android.localization.CorusStrings.search_section_trending) + " · "
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = CorusSpacing.lg, end = CorusSpacing.lg, top = CorusSpacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (iconVector != null) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = CorusColors.Accent,
                modifier = Modifier.size(16.dp),
            )
            Spacer(modifier = Modifier.width(CorusSpacing.sm))
        }
        Box {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clickable { expanded = true }
                    .padding(vertical = 2.dp),
            ) {
                Text(
                    text = prefixText,
                    style = CorusFont.sectionHeader,
                    color = CorusColors.Secondary,
                )
                Text(
                    text = stringResource(windowLabelRes),
                    style = CorusFont.sectionHeader,
                    color = CorusColors.Text,
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.search_trending_window_aria),
                    tint = CorusColors.Secondary,
                    modifier = Modifier.size(14.dp),
                )
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                TrendingWindow.values().forEach { option ->
                    val optionLabelRes = when (option) {
                        TrendingWindow.WEEK -> fm.corus.android.localization.CorusStrings.search_trending_window_week_180bcf68
                        TrendingWindow.MONTH -> fm.corus.android.localization.CorusStrings.search_trending_window_month_ad6dd570
                        TrendingWindow.YEAR -> fm.corus.android.localization.CorusStrings.search_trending_window_year_bcfd14f2
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(optionLabelRes)) },
                        onClick = {
                            expanded = false
                            if (option != window) onWindowChange(option)
                        },
                        trailingIcon = if (option == window) {
                            { Icon(Icons.Filled.Check, contentDescription = null, tint = CorusColors.Accent, modifier = Modifier.size(16.dp)) }
                        } else null,
                    )
                }
            }
        }
        Spacer(modifier = Modifier.weight(1f))
    }
}

@Composable
private fun TrendingFilmRow(
    movie: TrendingMovie,
    onClick: () -> Unit,
    showRank: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showRank) {
            Text(
                text = "${movie.rank}",
                style = CorusFont.bodyMedium,
                color = CorusColors.Tertiary,
                modifier = Modifier.width(24.dp),
            )
            Spacer(modifier = Modifier.width(CorusSpacing.md))
        }
        ShimmerAsyncImage(
            model = movie.posterURL,
            contentDescription = null,
            modifier = Modifier
                .width(33.dp)
                .height(44.dp),
            shape = RoundedCornerShape(4.dp),
            contentScale = ContentScale.Crop,
        )
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        Column(modifier = Modifier.weight(1f)) {
            Text(movie.movieTitle, style = CorusFont.bodyMedium, color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(movie.directorName, style = CorusFont.caption, color = CorusColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        movie.distinctAuthors?.takeIf { it > 0 }?.let { TrendingPeopleCount(it) }
    }
}

@Composable
private fun TrendingDirectorRow(
    director: TrendingDirector,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "${director.rank}",
            style = CorusFont.bodyMedium,
            color = CorusColors.Tertiary,
            modifier = Modifier.width(24.dp),
        )
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        if (director.catalogImageURL.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(CorusColors.CardBackground),
            )
        } else {
            ShimmerAsyncImage(
                model = director.catalogImageURL,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                shape = RoundedCornerShape(4.dp),
                contentScale = ContentScale.Crop,
            )
        }
        Spacer(modifier = Modifier.width(CorusSpacing.md))
        Text(
            director.directorName,
            style = CorusFont.body,
            color = CorusColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        director.distinctAuthors?.takeIf { it > 0 }?.let { TrendingPeopleCount(it) }
    }
}

// ── Song Search Results ──

@Composable
private fun SongSearchResultsList(
    listState: LazyListState = rememberLazyListState(),
    viewModel: SearchViewModel,
    tracks: List<CymbalTrack>,
    isSearching: Boolean,
    onSongTap: (CymbalTrack) -> Unit,
    /** Artist/album rows (artist_pages_enabled) rendered above the songs.
     *  Always empty while the flag is off. */
    artists: List<fm.corus.android.data.model.ArtistSummary> = emptyList(),
    albums: List<fm.corus.android.data.model.AlbumSearchSummary> = emptyList(),
    /** True when the query is a song-title search: album rows then render BELOW
     *  the songs so a direct song hit leads instead of being buried by same-
     *  titled albums (Spotify's song-first ordering). False keeps albums on top
     *  for album-intent queries. */
    songsFirst: Boolean = false,
    onArtistTap: (fm.corus.android.ui.navigation.ArtistPageRoute) -> Unit = {},
    onAlbumTap: (fm.corus.android.ui.navigation.AlbumPageRoute) -> Unit = {},
) {
    val hasCatalogRows = artists.isNotEmpty() || albums.isNotEmpty()
    // Albums lead only for album-intent queries; on a song-title query they drop
    // below the songs (see the trailing album block).
    val albumsAboveSongs = albums.isNotEmpty() && !songsFirst
    if (isSearching && tracks.isEmpty() && !hasCatalogRows) {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = CorusSpacing.sm)) {
            items(8) { index ->
                SkeletonSearchSongRow()
                if (index < 7) {
                    HorizontalDivider(modifier = Modifier.padding(start = 84.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                }
            }
        }
    } else if (tracks.isEmpty() && !hasCatalogRows) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(fm.corus.android.localization.CorusStrings.search_no_songs_found), style = CorusFont.body, color = CorusColors.Secondary)
        }
    } else {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = CorusSpacing.sm)) {
            // Cap artist rows at 2 on mobile — a narrow screen fills up fast, so
            // keep the top 2 (backend returns up to 3 in relevance order).
            items(artists.take(2), key = { "artist-${it.id}" }) { artist ->
                ArtistSearchRow(
                    artist = artist,
                    onClick = {
                        onArtistTap(
                            fm.corus.android.ui.navigation.ArtistPageRoute(
                                artistId = artist.id,
                                name = artist.name,
                                imageUrl = artist.imageUrl,
                            )
                        )
                    },
                )
            }
            if (albumsAboveSongs) {
                items(albums, key = { "album-${it.id}" }) { album ->
                    AlbumSearchRow(
                        album = album,
                        onClick = {
                            onAlbumTap(
                                fm.corus.android.ui.navigation.AlbumPageRoute(
                                    albumId = album.id,
                                    title = album.title,
                                    artist = album.artistName,
                                    coverUrl = album.coverUrl,
                                    year = album.year,
                                )
                            )
                        },
                    )
                }
            }
            // Divider between the leading catalog rows and the songs. When
            // songsFirst moved albums down, only artists lead — so gate on
            // whatever actually renders above the songs.
            if ((artists.isNotEmpty() || albumsAboveSongs) && tracks.isNotEmpty()) {
                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = CorusSpacing.xs),
                        color = CorusColors.Divider,
                        thickness = 0.5.dp,
                    )
                }
            }
            itemsIndexed(tracks) { index, track ->
                SongSearchRow(track = track, viewModel = viewModel, onClick = { onSongTap(track) })
                if (index < tracks.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 84.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                }
            }
            // Song-title query: same-titled album rows render after the songs so
            // the direct hit leads but the album stays reachable.
            if (songsFirst && albums.isNotEmpty()) {
                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = CorusSpacing.xs),
                        color = CorusColors.Divider,
                        thickness = 0.5.dp,
                    )
                }
                items(albums, key = { "album-below-${it.id}" }) { album ->
                    AlbumSearchRow(
                        album = album,
                        onClick = {
                            onAlbumTap(
                                fm.corus.android.ui.navigation.AlbumPageRoute(
                                    albumId = album.id,
                                    title = album.title,
                                    artist = album.artistName,
                                    coverUrl = album.coverUrl,
                                    year = album.year,
                                )
                            )
                        },
                    )
                }
            }
        }
    }
}

// ── Artist / Album / Director search rows (artist_pages_enabled) ──

@Composable
private fun ArtistSearchRow(
    artist: fm.corus.android.data.model.ArtistSummary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm)
            .heightIn(min = CorusSpacing.touchTarget),
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(CorusSpacing.albumArtSearch)
                .clip(CircleShape)
                .background(CorusColors.CardBackground),
        ) {
            if (artist.imageUrl != null) {
                AsyncImage(
                    model = artist.imageUrl,
                    contentDescription = artist.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = null,
                    tint = CorusColors.Tertiary,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(20.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(CorusSpacing.xxs),
        ) {
            Text(artist.name, style = CorusFont.bodyMedium, color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(fm.corus.android.localization.CorusStrings.profile_artist_fallback),
                style = CorusFont.caption,
                color = CorusColors.Secondary,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = CorusColors.Tertiary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun AlbumSearchRow(
    album: fm.corus.android.data.model.AlbumSearchSummary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm)
            .heightIn(min = CorusSpacing.touchTarget),
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(CorusSpacing.albumArtSearch)
                .clip(RoundedCornerShape(CorusSpacing.cornerRadius))
                .background(CorusColors.CardBackground),
        ) {
            if (album.coverUrl != null) {
                AsyncImage(
                    model = album.coverUrl,
                    contentDescription = album.title,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(CorusSpacing.xxs),
        ) {
            Text(album.title, style = CorusFont.bodyMedium, color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(fm.corus.android.R.string.destination_album_artist_format, album.artistName),
                style = CorusFont.caption,
                color = CorusColors.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = CorusColors.Tertiary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun DirectorSearchRow(
    director: fm.corus.android.data.model.ArtistSummary,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm)
            .heightIn(min = CorusSpacing.touchTarget),
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(CorusSpacing.albumArtSearch)
                .clip(CircleShape)
                .background(CorusColors.CardBackground),
        ) {
            if (director.imageUrl != null) {
                AsyncImage(
                    model = director.imageUrl,
                    contentDescription = director.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Icon(
                    imageVector = Icons.Filled.Movie,
                    contentDescription = null,
                    tint = CorusColors.Tertiary,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(20.dp),
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(CorusSpacing.xxs),
        ) {
            Text(director.name, style = CorusFont.bodyMedium, color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                stringResource(fm.corus.android.localization.CorusStrings.onboarding_taste_row_director),
                style = CorusFont.caption,
                color = CorusColors.Secondary,
                maxLines = 1,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = CorusColors.Tertiary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SongSearchRow(track: CymbalTrack, viewModel: SearchViewModel, onClick: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    val player by viewModel.nowPlayingManager.state.collectAsState()
    val loadingTrackId by viewModel.nowPlayingManager.loadingTrackId.collectAsState()
    val current = player.trackId == track.id
    val playing = current && player.isPlaying
    val loading = loadingTrackId == track.id
    val externalUrl = track.tidalLinkOutUrl ?: track.deezerLinkOutUrl
    val playLabel = stringResource(
        if (playing) fm.corus.android.localization.CorusStrings.compose_pause_preview
        else fm.corus.android.localization.CorusStrings.compose_play_preview,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm)
            .heightIn(min = CorusSpacing.touchTarget),
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(CorusSpacing.albumArtThumbnail)
                .clip(RoundedCornerShape(CorusSpacing.cornerRadius))
                .clickable(role = Role.Button, onClickLabel = playLabel) {
                    if (externalUrl != null) {
                        runCatching { uriHandler.openUri(externalUrl) }
                    } else {
                        viewModel.playSongFromSearch(track)
                    }
                },
        ) {
            AsyncImage(
                model = track.albumArtLargeURL ?: track.albumArtURL,
                contentDescription = null,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(CorusSpacing.cornerRadius)),
                contentScale = ContentScale.Crop,
            )
            when {
                track.isBandcampCatalog ->
                    fm.corus.android.ui.components.BandcampBadgeOverlay(
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD ->
                    fm.corus.android.ui.components.SoundCloudBadgeOverlay(
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
                track.source == fm.corus.android.data.model.TrackSource.AUDIOMACK ->
                    fm.corus.android.ui.components.AudiomackBadgeOverlay(
                        modifier = Modifier.align(Alignment.BottomEnd),
                    )
            }
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = if (current) 0.4f else 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                if (loading) {
                    CircularProgressIndicator(modifier = Modifier.size(12.dp), strokeWidth = 1.5.dp, color = Color.White)
                } else {
                    Icon(
                        if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = playLabel,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(CorusSpacing.xxs),
        ) {
            Text(track.name, style = CorusFont.bodyMedium, color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(track.artistName, style = CorusFont.caption, color = CorusColors.Secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (track.durationMs > 0) {
            Text(
                track.formattedDuration,
                style = CorusFont.caption.copy(fontFeatureSettings = "tnum"),
                color = CorusColors.Tertiary,
            )
        }
    }
}

// ── Film Search Results ──

@Composable
private fun FilmSearchResultsList(
    listState: LazyListState = rememberLazyListState(),
    movies: List<CymbalMovie>,
    isSearching: Boolean,
    onFilmTap: (FilmDetailRoute) -> Unit,
    /** Director rows (artist_pages_enabled) rendered above the films. Always
     *  empty while the flag is off. */
    directors: List<fm.corus.android.data.model.ArtistSummary> = emptyList(),
    onDirectorTap: (fm.corus.android.ui.navigation.DirectorPageRoute) -> Unit = {},
) {
    if (isSearching && movies.isEmpty() && directors.isEmpty()) {
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = CorusSpacing.sm)) {
            items(8) { index ->
                SkeletonFilmRow()
                if (index < 7) {
                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                }
            }
        }
    } else if (movies.isEmpty() && directors.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(stringResource(fm.corus.android.localization.CorusStrings.search_no_films_found), style = CorusFont.body, color = CorusColors.Secondary)
        }
    } else {
        LazyColumn(state = listState, modifier = Modifier.fillMaxSize(), contentPadding = PaddingValues(vertical = CorusSpacing.sm)) {
            items(directors, key = { "director-${it.id}" }) { director ->
                DirectorSearchRow(
                    director = director,
                    onClick = {
                        onDirectorTap(
                            fm.corus.android.ui.navigation.DirectorPageRoute(
                                directorId = director.id,
                                name = director.name,
                                imageUrl = director.imageUrl,
                            )
                        )
                    },
                )
            }
            if (directors.isNotEmpty() && movies.isNotEmpty()) {
                item {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = CorusSpacing.xs),
                        color = CorusColors.Divider,
                        thickness = 0.5.dp,
                    )
                }
            }
            itemsIndexed(movies) { index, movie ->
                FilmSearchResultRow(movie = movie, onClick = {
                    onFilmTap(movie.toFilmDetailRoute())
                })
                if (index < movies.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = CorusColors.Divider, thickness = 0.5.dp)
                }
            }
        }
    }
}

// ── Helpers ──

internal fun formatMutualFollowersText(context: android.content.Context, names: List<String>?): String? {
    if (names.isNullOrEmpty()) return null
    return when (names.size) {
        1 -> context.getString(fm.corus.android.R.string.search_followed_by_one_format, names[0])
        2 -> context.getString(fm.corus.android.R.string.search_followed_by_two_format, names[0], names[1])
        else -> {
            val others = names.size - 2
            val othersText = context.resources.getQuantityString(fm.corus.android.R.plurals.search_others_count, others, others)
            context.getString(fm.corus.android.R.string.search_followed_by_many_format, names[0], names[1], othersText)
        }
    }
}

// ── Hashtag Search ──

@Composable
internal fun TrendingHashtagsContent(
    listState: LazyListState = rememberLazyListState(),
    hashtags: List<TrendingHashtag>,
    isLoading: Boolean,
    followedHashtagNames: Set<String>,
    window: TrendingWindow,
    onWindowChange: (TrendingWindow) -> Unit,
    onHashtagTap: (TrendingHashtag) -> Unit,
    onToggleFollow: (TrendingHashtag) -> Unit,
) {
    val person = stringResource(fm.corus.android.localization.CorusStrings.search_trending_person)
    val peoplePlural = stringResource(fm.corus.android.localization.CorusStrings.search_trending_people)
    val followerWord = stringResource(fm.corus.android.localization.CorusStrings.hashtag_followers)
    val followerSingular = followerWord.removeSuffix("s")
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = CorusSpacing.md, bottom = CorusSpacing.xxxl),
    ) {
        item {
            TrendingHeader(
                iconName = "hashtag",
                window = window,
                onWindowChange = onWindowChange,
                noun = "hashtags",
            )
        }
        if (isLoading) {
            items(8) { SkeletonSearchSongRow() }
        } else if (hashtags.isEmpty()) {
            item {
                Box(
                    modifier = Modifier.fillMaxWidth().padding(top = 80.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "#",
                            style = CorusFont.songTitleLarge,
                            color = CorusColors.Tertiary,
                            modifier = Modifier.padding(bottom = CorusSpacing.sm),
                        )
                        Text(
                            stringResource(fm.corus.android.localization.CorusStrings.search_no_trending_hashtags),
                            style = CorusFont.bodyMedium,
                            color = CorusColors.Secondary,
                        )
                    }
                }
            }
        } else {
            itemsIndexed(hashtags) { index, tag ->
                val people = tag.distinctAuthors ?: 0
                val noun = if (people == 1) person else peoplePlural
                val subtitle = if (tag.followerCount > 0) {
                    val fNoun = if (tag.followerCount == 1) followerSingular else followerWord
                    "$people $noun · ${tag.followerCount} $fNoun"
                } else {
                    "$people $noun"
                }
                HashtagRow(
                    name = tag.name,
                    fallbackCount = people,
                    subtitleOverride = subtitle,
                    isFollowing = followedHashtagNames.contains(tag.name.lowercase()),
                    onClick = { onHashtagTap(tag) },
                    onToggleFollow = { onToggleFollow(tag) },
                )
                if (index < hashtags.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 88.dp),
                        color = CorusColors.Divider,
                        thickness = 0.5.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun HashtagSearchResultsList(
    listState: LazyListState = rememberLazyListState(),
    hashtags: List<CymbalHashtag>,
    isSearching: Boolean,
    followedHashtagNames: Set<String>,
    onHashtagTap: (CymbalHashtag) -> Unit,
    onToggleFollow: (CymbalHashtag) -> Unit,
) {
    if (isSearching && hashtags.isEmpty()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = CorusSpacing.sm),
        ) {
            items(8) { index ->
                SkeletonSearchSongRow()
                if (index < 7) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 88.dp),
                        color = CorusColors.Divider,
                        thickness = 0.5.dp,
                    )
                }
            }
        }
    } else if (hashtags.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text(
                stringResource(fm.corus.android.localization.CorusStrings.search_no_hashtags_found),
                style = CorusFont.body,
                color = CorusColors.Secondary,
            )
        }
    } else {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(vertical = CorusSpacing.sm),
        ) {
            itemsIndexed(hashtags) { index, tag ->
                HashtagRow(
                    name = tag.name,
                    fallbackCount = tag.cymbalCount,
                    isFollowing = followedHashtagNames.contains(tag.name.lowercase()),
                    onClick = { onHashtagTap(tag) },
                    onToggleFollow = { onToggleFollow(tag) },
                )
                if (index < hashtags.lastIndex) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 88.dp),
                        color = CorusColors.Divider,
                        thickness = 0.5.dp,
                    )
                }
            }
        }
    }
}

@Composable
private fun HashtagRow(
    name: String,
    fallbackCount: Int,
    isFollowing: Boolean,
    onClick: () -> Unit,
    onToggleFollow: () -> Unit,
    /** Trending rows pass a precomposed subtitle ("N coruses · M followers").
     *  Search-result rows omit it and the row falls back to the live count
     *  fetched via `fetchHashtagPreview`. */
    subtitleOverride: String? = null,
) {
    val viewModel: SearchViewModel = hiltViewModel()
    // Seed from the ViewModel's preview cache so a tab-switch round-trip
    // doesn't flash the shimmer skeleton on already-loaded hashtags.
    var preview by remember(name) {
        mutableStateOf(viewModel.cachedHashtagPreview(name))
    }
    LaunchedEffect(name) {
        if (preview == null) {
            preview = runCatching {
                viewModel.fetchHashtagPreview(name)
            }.getOrNull() ?: fm.corus.android.data.remote.FirestoreDataSource.HashtagPreview(
                coverArt = emptyList(),
                totalCount = fallbackCount,
            )
        }
    }
    // Hide phantom hashtags (orphan docs, drift, deleted-post cleanup). For
    // trending rows the parent already gates on cymbalCount > 0 so we only
    // hide search-result rows here.
    if (subtitleOverride == null && preview != null && (preview?.totalCount ?: 0) == 0) return

    val liveCount = preview?.totalCount
    val fallbackNoun = stringResource(
        if (liveCount == 1) fm.corus.android.localization.CorusStrings.post_noun
        else fm.corus.android.localization.CorusStrings.profile_stat_coruses
    )
    val subtitle: String? = subtitleOverride
        ?: liveCount?.let { "$it $fallbackNoun" }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md)
            .heightIn(min = 60.dp),
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HashtagAvatarMosaic(
            urls = preview?.coverArt ?: emptyList(),
            isLoaded = preview != null,
            size = 60.dp,
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(CorusSpacing.xxs),
        ) {
            Text(
                text = "#$name",
                style = CorusFont.bodyMedium,
                color = CorusColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = CorusFont.caption,
                    color = CorusColors.Secondary,
                )
            }
        }
        HashtagFollowPill(
            isFollowing = isFollowing,
            onClick = onToggleFollow,
        )
    }
}

/** 2x2 mosaic of recent post album art for a hashtag, with graceful fallbacks:
 *  loading → 2x2 shimmer skeleton, empty → `#` glyph, partial → fills missing
 *  cells with a soft placeholder. Mirrors iOS `HashtagAvatarMosaic`. */
@Composable
private fun HashtagAvatarMosaic(
    urls: List<String>,
    isLoaded: Boolean,
    size: androidx.compose.ui.unit.Dp,
) {
    val cornerRadius = 8.dp
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius)),
    ) {
        if (!isLoaded) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(CorusColors.CardBackground))
                    Spacer(modifier = Modifier.width(1.dp))
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(CorusColors.CardBackground))
                }
                Spacer(modifier = Modifier.height(1.dp))
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(CorusColors.CardBackground))
                    Spacer(modifier = Modifier.width(1.dp))
                    Box(modifier = Modifier.weight(1f).fillMaxHeight().background(CorusColors.CardBackground))
                }
            }
        } else if (urls.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CorusColors.CardBackground),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Tag,
                    contentDescription = null,
                    tint = CorusColors.Accent,
                    modifier = Modifier.size(size * 0.45f),
                )
            }
        } else {
            val cells: List<String?> = (0 until 4).map { i -> urls.getOrNull(i) }
            Column(modifier = Modifier.fillMaxSize()) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    HashtagMosaicCell(cells[0], modifier = Modifier.weight(1f).fillMaxHeight())
                    Spacer(modifier = Modifier.width(1.dp))
                    HashtagMosaicCell(cells[1], modifier = Modifier.weight(1f).fillMaxHeight())
                }
                Spacer(modifier = Modifier.height(1.dp))
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    HashtagMosaicCell(cells[2], modifier = Modifier.weight(1f).fillMaxHeight())
                    Spacer(modifier = Modifier.width(1.dp))
                    HashtagMosaicCell(cells[3], modifier = Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun HashtagMosaicCell(url: String?, modifier: Modifier = Modifier) {
    if (url != null) {
        AsyncImage(
            model = url,
            contentDescription = null,
            modifier = modifier,
            contentScale = ContentScale.Crop,
        )
    } else {
        Box(modifier = modifier.background(CorusColors.CardBackground))
    }
}

@Composable
private fun HashtagFollowPill(
    isFollowing: Boolean,
    onClick: () -> Unit,
) {
    val label = stringResource(
        if (isFollowing) fm.corus.android.localization.CorusStrings.following_status
        else fm.corus.android.localization.CorusStrings.follow_action
    )
    Button(
        onClick = onClick,
        shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isFollowing) CorusColors.CardBackground else CorusColors.Accent,
            contentColor = if (isFollowing) CorusColors.Secondary else Color.White,
        ),
        border = if (isFollowing) androidx.compose.foundation.BorderStroke(1.dp, CorusColors.Divider) else null,
        contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.xs),
        modifier = Modifier.height(30.dp),
    ) {
        Text(text = label, style = CorusFont.buttonSmall)
    }
}

@Composable
private fun CompactDiscoverySongs(
    tracks: List<CymbalTrack>, loading: Boolean,
    nowPlaying: fm.corus.android.domain.NowPlayingManager,
    ranked: Boolean = false,
    saveOrigin: SongSaveOrigin? = null,
    peopleCounts: Map<String, Int?> = emptyMap(),
    onSong: (CymbalTrack) -> Unit,
) {
    val queue = remember(tracks, saveOrigin) {
        tracks.filter { it.source != TrackSource.TIDAL && it.source != TrackSource.DEEZER }
            .map { it.toQueuedTrack().copy(saveOrigin = saveOrigin) }
    }
    Column {
        if (loading) repeat(3) { SkeletonTrendingSongRow() }
        else {
            tracks.take(3).forEach { track ->
                CatalogTrackRow(discovery = true, discoveryRank = if (ranked) tracks.indexOf(track) + 1 else null, discoveryPeopleCount = peopleCounts[track.id], track = track, nowPlaying = nowPlaying, queue = queue,
                    onRowTap = { nowPlaying.stageCatalogQueue(queue); onSong(track) }, onPreviewStarted = {})
            }

        }
    }
}
