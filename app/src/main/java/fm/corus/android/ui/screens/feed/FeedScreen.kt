package fm.corus.android.ui.screens.feed

import fm.corus.android.ui.components.TrendingHashtagBanner
import fm.corus.android.ui.components.rememberDailyHashtagBanner
import fm.corus.android.ui.components.rememberGuardedSheetState

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import coil3.compose.AsyncImage
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.hilt.navigation.compose.hiltViewModel
import fm.corus.android.domain.FeedNewTabPolicy
import fm.corus.android.R
import fm.corus.android.data.model.CymbalPost
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.data.model.FeedEnergy
import fm.corus.android.data.model.FeedDecade
import fm.corus.android.data.model.FeedFilter
import fm.corus.android.data.model.MediaType
import fm.corus.android.domain.FeedModeOrder
import fm.corus.android.domain.HapticManager
import fm.corus.android.domain.PostPlaybackHighlight
import fm.corus.android.domain.toQueuedTrack
import fm.corus.android.ui.LocalHapticManager
import fm.corus.android.ui.screens.live.LiveCreateButton
import fm.corus.android.ui.screens.live.LiveDiscovery
import fm.corus.android.ui.screens.live.roomsWithDiscoveryCounts
import fm.corus.android.ui.screens.live.LocalLiveNavigation
import fm.corus.android.ui.components.FrostedStatusStrip
import fm.corus.android.ui.components.LocalContainingTabSelected
import fm.corus.android.ui.components.contentHazeSource
import fm.corus.android.ui.components.PopularUsersInfiniteGrid
import fm.corus.android.ui.components.rememberImmersiveHeaderState
import fm.corus.android.ui.components.PostCard
import fm.corus.android.ui.components.PostMenuSheets
import fm.corus.android.ui.components.SkeletonPostCard
import fm.corus.android.ui.components.ScreenViewAnalytics
import fm.corus.android.ui.components.ToastManager
import fm.corus.android.ui.components.VennDiagramIcon
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.CorusSystemBars
import fm.corus.android.ui.util.FeedFollowScrollLift
import fm.corus.android.ui.util.FeedFollowScrollPeekAbovePost
import fm.corus.android.ui.util.animateScrollItemToTop
import fm.corus.android.ui.util.computeFollowScrollTopInset
import fm.corus.android.ui.util.FeedPrefixItem
import fm.corus.android.ui.util.feedPostLazyIndex
import fm.corus.android.ui.util.feedPrefixItems

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeedScreen(
    viewModel: FeedViewModel = hiltViewModel(),
    scrollToTopTrigger: Int = 0,
    /**
     * Incremented when Search's Taste Matches CTA asks to open this mode.
     * Applied after the Feed tab is selected so the pager animates on-screen
     * (and any Club paywall presents on the visible stack). Mirrors iOS
     * `requestTasteMatchesFeed` → `selectTasteMatches()`.
     */
    selectTasteMatchesTrigger: Int = 0,
    /**
     * True when the user is currently looking at the feed root (i.e. the
     * feed tab is selected and no detail screen is on top — Navigation
     * Compose only composes this screen when at the start destination, so
     * upstream just forwards the selected-tab check). Gates auto-scroll
     * to now-playing.
     */
    isAtRoot: Boolean = true,
    onNavigateToPost: (String) -> Unit = {},
    onNavigateToUser: (CymbalUser) -> Unit = {},
    onNavigateToUserById: (String) -> Unit = {},
    onNavigateToUserByUsername: (String) -> Unit = {},
    onNavigateToComments: (String) -> Unit = {},
    onNavigateToLikes: (String) -> Unit = {},
    onNavigateToHashtag: (String) -> Unit = {},
    onNavigateToSong: (CymbalTrack) -> Unit = {},
    onNavigateToSongFromPost: (CymbalTrack, String) -> Unit = { track, _ -> onNavigateToSong(track) },
    onNavigateToFilm: (String) -> Unit = {},
    onRepost: (CymbalPost) -> Unit = {},
    onShowReposters: (String) -> Unit = {},
    onNavigateToCompose: () -> Unit = {},
    /** Artist/director pages (artist_pages_enabled) — null while the flag is
     *  off, which keeps post-card artist/director names as plain text. */
    onNavigateToArtist: ((fm.corus.android.ui.navigation.ArtistPageRoute) -> Unit)? = null,
    onNavigateToDirector: ((fm.corus.android.ui.navigation.DirectorPageRoute) -> Unit)? = null,
    /** Album page (artist_pages_enabled) — null while the flag is off, which
     *  hides the "…" menu's "Go to Album" row. */
    onNavigateToAlbum: ((fm.corus.android.ui.navigation.AlbumPageRoute) -> Unit)? = null,
) {
    ScreenViewAnalytics("Feed", viewModel.analyticsService, isVisible = isAtRoot)
    val posts by viewModel.filteredPosts.collectAsState()
    val allPosts by viewModel.posts.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isGeneratingPlaylist by viewModel.nowPlayingManager.isGeneratingPlaylist.collectAsState()
    val playlistError by viewModel.nowPlayingManager.playlistError.collectAsState()
    val musicService by viewModel.musicServicePreference.current.collectAsState()
    var showPlaylistAlert by remember { mutableStateOf(false) }
    val hasConfirmedFeedPlaylist by viewModel.hasConfirmedFeedPlaylist.collectAsState()
    var showFirstTimePlaylistDialog by remember { mutableStateOf(false) }

    LaunchedEffect(playlistError) {
        if (playlistError != null) {
            ToastManager.show(playlistError!!)
            viewModel.nowPlayingManager.clearPlaylistError()
        }
    }
    val hasLoaded by viewModel.hasLoaded.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val hasMore by viewModel.hasMore.collectAsState()
    val isConnected by viewModel.isConnected.collectAsState()
    val lastLoadFailed by viewModel.lastLoadFailed.collectAsState()
    val engagementStates by viewModel.engagementStates.collectAsState()
    val currentUserProfile by viewModel.currentUserProfile.collectAsState()
    val feedMediaFilter by viewModel.feedMediaFilter.collectAsState()
    val storedFeedFilter by viewModel.feedFilter.collectAsState()
    val followedBotIds by viewModel.followedBotIds.collectAsState()
    val nowPlayingState by viewModel.nowPlayingManager.state.collectAsState()
    val hasTappedAlbumArt by viewModel.hasTappedAlbumArt.collectAsState()
    val isNewAccount by viewModel.isNewAccount.collectAsState()
    val loadingTrackId by viewModel.nowPlayingManager.loadingTrackId.collectAsState()
    val loadingSourcePostId by viewModel.nowPlayingManager.loadingSourcePostId.collectAsState()
    val stagedSkipPillTrackId by viewModel.nowPlayingManager.stagedFeedSkipPillTrackId.collectAsState()
    val stagedSkipPillSourcePostId by viewModel.nowPlayingManager.stagedFeedSkipPillSourcePostId.collectAsState()
    val isResolvingSpotify by viewModel.nowPlayingManager.isResolvingSpotifyFlow.collectAsState()
    val feedFollowsNowPlaying by viewModel.feedFollowsNowPlaying.collectAsState()
    val feedMode by viewModel.feedMode.collectAsState()
    val prototypeState by viewModel.forYouPrototype.state.collectAsState()
    val prototypeEnabled = viewModel.forYouPrototype.isAvailable
    val usesForYouPrototype = prototypeEnabled && feedMode == "tasteMatches"
    var showForYouTuning by remember(prototypeState.uid) { mutableStateOf(false) }
    var showForYouPreviewEnded by remember(prototypeState.uid) { mutableStateOf(false) }
    val feedDecade: Int? = viewModel.appliedFeedDecade.collectAsState().value
    val showDecadeFilter = viewModel.isDecadeFilterVisible(feedMode)
    val energyConfigRevision by viewModel.remoteConfig.revision.collectAsState()
    val shownHashtagBanners = remember { mutableSetOf<String>() }
    val trackHashtagBanner: (String, String, String) -> Unit = { action, hashtag, day ->
        if (action != "shown" || (isAtRoot && shownHashtagBanners.add("$day|$hashtag"))) {
            viewModel.analyticsService.logEvent("trending_hashtag_banner_$action",
                mapOf("hashtag" to hashtag, "day" to day, "source" to "trending_feed"))
        }
    }
    val dailyHashtagBanner = rememberDailyHashtagBanner(feedMode == "trending" && viewModel.remoteConfig.trendingHashtagBannerEnabled)
    val newTabEnabled = viewModel.remoteConfig.feedNewTabEnabled
    val isNewFeed = FeedNewTabPolicy.isNew(feedMode, newTabEnabled)
    val feedFilter = FeedNewTabPolicy.mediaFilter(storedFeedFilter, isNewFeed)
    val selectedTabMode = FeedNewTabPolicy.pageMode(feedMode, newTabEnabled)
    val giftQuotaPrefetcher: fm.corus.android.ui.components.GiftSelectionViewModel =
        androidx.hilt.navigation.compose.hiltViewModel(key = "gift-feed-prefetch")
    val giftsEnabled = viewModel.remoteConfig.giftsEnabledForCurrentUser
    LaunchedEffect(hasLoaded, giftsEnabled, currentUserProfile?.id) {
        val userId = currentUserProfile?.id
        if (hasLoaded && giftsEnabled && userId != null) {
            // Give the loaded feed a frame before starting optional network work.
            androidx.compose.runtime.withFrameNanos { }
            giftQuotaPrefetcher.prefetchQuota(userId)
        }
    }
    val feedEnergy by viewModel.feedEnergy.collectAsState()
    val showEnergyFilter = remember(energyConfigRevision, feedMode) {
        FeedEnergy.isOffered(feedMode, viewModel.remoteConfig.feedEnergyFilterEnabled)
    }
    val showEnergyIntroduction by viewModel.showEnergyIntroduction.collectAsState()
    val followingUserIds by viewModel.followingUserIds.collectAsState()
    val followingLoaded by viewModel.followingLoaded.collectAsState()
    val forYouLoadFailed by viewModel.forYouLoadFailed.collectAsState()
    val trendingFeedEnabled = newTabEnabled || viewModel.remoteConfig.trendingFeedEnabled
    val favoritesEnabled = viewModel.remoteConfig.favoritesEnabled
    val tasteMatchesAvailable =
        newTabEnabled || viewModel.remoteConfig.tasteMatchesEnabled || viewModel.remoteConfig.tasteMatchesTester || prototypeEnabled
    val feedModeOrder = viewModel.remoteConfig.feedModeOrder
    val feedSwitchHintVisible by viewModel.feedSwitchHintVisible.collectAsState()
    // Evaluate the one-time feed-switch hint once the feed has loaded and the
    // switcher is actually shown (nothing to discover otherwise).
    val modeSwitcherEnabled = trendingFeedEnabled || favoritesEnabled || tasteMatchesAvailable || newTabEnabled
    val favoritesCount by viewModel.favoritesCount.collectAsState()
    val favoritesTabUnlocked by viewModel.favoritesTabUnlocked.collectAsState()
    val savedFollowingMode by viewModel.followingMode.collectAsState()
    val followingChoicesAvailable = newTabEnabled && favoritesEnabled && favoritesCount > 0
    val firstTabMode = FeedNewTabPolicy.followingMode(
        if (feedMode == "following" || feedMode == "favorites") feedMode else savedFollowingMode,
        favoritesAvailable = followingChoicesAvailable)
    val pageCacheRevision by viewModel.pageCacheRevision.collectAsState()
    val tabBarModes = visibleFeedModeTabs(
        trendingEnabled = trendingFeedEnabled,
        tasteMatchesAvailable = tasteMatchesAvailable,
        favoritesEnabled = favoritesEnabled,
        favoritesCount = favoritesCount,
        favoritesUnlocked = favoritesTabUnlocked,
        prototypeEnabled = prototypeEnabled,
        newTabEnabled = newTabEnabled,
    )
    val feedModeTabsVisible = (viewModel.remoteConfig.feedModeTabsEnabled || prototypeEnabled || newTabEnabled) &&
        modeSwitcherEnabled &&
        tabBarModes.size > 1
    LaunchedEffect(hasLoaded, modeSwitcherEnabled, feedModeTabsVisible) {
        if (hasLoaded && modeSwitcherEnabled && !feedModeTabsVisible) {
            viewModel.evaluateFeedSwitchHint()
        }
    }
    val tasteMatchesGate by viewModel.tasteMatchesGate.collectAsState()
    val hasClubIntroTrial by viewModel.hasClubIntroTrial.collectAsState()
    val clubIntroTrialPeriod by viewModel.clubIntroTrialPeriod.collectAsState()
    val tasteMatchesTrial by viewModel.tasteMatchesTrial.collectAsState()
    val tasteMatchesSeeding by viewModel.tasteMatchesSeeding.collectAsState()
    val tasteMatchesSeedArt by viewModel.tasteMatchesSeedArt.collectAsState()
    val tasteMatchesSeedCount by viewModel.tasteMatchesSeedCount.collectAsState()
    val context = LocalContext.current
    var filterMenuExpanded by remember { mutableStateOf(false) }
    var sharePost by remember { mutableStateOf<CymbalPost?>(null) }
    var giftPost by remember { mutableStateOf<CymbalPost?>(null) }
    var menuPost by remember { mutableStateOf<CymbalPost?>(null) }
    var editCaptionPost by remember { mutableStateOf<CymbalPost?>(null) }
    var showDeleteConfirm by remember { mutableStateOf<CymbalPost?>(null) }
    val backCoverStates = remember { mutableMapOf<String, fm.corus.android.ui.components.BackCoverFlipState>() }
    val scope = rememberCoroutineScope()
    // Resolve-on-tap state for the tappable artist name (subtitle). Shared HUD +
    // miss toast so tapping the name behaves like the "…" menu's Go to Artist row.
    var isResolvingSubtitle by remember { mutableStateOf(false) }
    val subtitleArtistNotFound = stringResource(fm.corus.android.localization.CorusStrings.post_toast_artist_not_found)
    fun backCoverStateFor(postId: String) =
        backCoverStates.getOrPut(postId) { fm.corus.android.ui.components.BackCoverFlipState() }
    var filmInfoPost by remember { mutableStateOf<CymbalPost?>(null) }
    var showClubOffer by remember { mutableStateOf(false) }
    var clubOfferSource by remember { mutableStateOf(fm.corus.android.ui.screens.subscription.PaywallSource.PLAYLIST_LIMIT) }
    var clubPlaylistTrialContext by remember {
        mutableStateOf<fm.corus.android.domain.PlaylistTrialField?>(null)
    }
    val hasFullAccess by viewModel.hasFullAccess.collectAsState()

    val paywallRequested by viewModel.nowPlayingManager.paywallRequested.collectAsState()
    val playlistPaywallContext by viewModel.nowPlayingManager.playlistPaywallContext.collectAsState()
    LaunchedEffect(paywallRequested) {
        if (paywallRequested) {
            clubOfferSource = fm.corus.android.ui.screens.subscription.PaywallSource.PLAYLIST_LIMIT
            clubPlaylistTrialContext = playlistPaywallContext
            showClubOffer = true
            viewModel.nowPlayingManager.clearPaywallRequested()
        }
    }

    val newReleaseFilterPaywall by viewModel.newReleaseFilterPaywall.collectAsState()
    LaunchedEffect(newReleaseFilterPaywall) {
        if (newReleaseFilterPaywall != null) {
            clubOfferSource = newReleaseFilterPaywall!!
            showClubOffer = true
            viewModel.clearNewReleaseFilterPaywall()
        }
    }

    // Taste Matches paywall when a non-member taps the menu → open the Club
    // sheet. (The rarer server gated:"paywall" backstop renders an in-feed state
    // with a "Learn more" button instead — see the gate branches below, mirroring
    // iOS tasteMatchesPaywallState.) Also fires from the in-feed free-trial
    // banner tap (source TASTE_MATCHES_BANNER), which reuses this same flow.
    val tasteMatchesPaywall by viewModel.tasteMatchesPaywall.collectAsState()
    LaunchedEffect(tasteMatchesPaywall) {
        if (tasteMatchesPaywall != null) {
            clubOfferSource = tasteMatchesPaywall!!
            showClubOffer = true
            viewModel.clearTasteMatchesPaywall()
        }
    }

    // Free-trial in-feed banner (`taste_matches_free_trial` RC): a small blue
    // bar above the live feed inviting a free viewer to upgrade before their
    // trial (or preview) ends. Only on the served (un-gated) feed, never for
    // a full-access viewer — expiry itself falls back to the existing
    // gated:"paywall" empty state above. Mirrors iOS/web.
    val isStayCloseTrial = viewModel.forYouPrototype.isAvailable && prototypeState.mode != fm.corus.android.domain.ForYouTuningMode.ECLECTIC
    val showTasteMatchesTrialBanner = feedMode == "tasteMatches" &&
        (!viewModel.forYouPrototype.isAvailable || isStayCloseTrial) &&
        tasteMatchesGate == null &&
        posts.isNotEmpty() &&
        tasteMatchesTrial != null &&
        !hasFullAccess
    LaunchedEffect(showTasteMatchesTrialBanner, tasteMatchesTrial?.phase) {
        if (showTasteMatchesTrialBanner && !isStayCloseTrial) {
            val t = tasteMatchesTrial!!
            viewModel.analyticsService.logTasteMatchesBannerShown(
                t.phase, t.daysRemaining, t.postCount,
            )
        }
    }

    LaunchedEffect(Unit) {
        if (allPosts.isEmpty()) {
            viewModel.loadFeed()
        }
    }

    // Activity stays composed while the screen is off / the process is
    // backgrounded after a doze cold-start. Tell the ViewModel when the
    // feed is actually visible so a failed background load holds the
    // skeleton and resumes here, instead of flashing "Something's off."
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow.collectAsState()
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> viewModel.onFeedStarted()
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> viewModel.onFeedStopped()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onFeedStopped()
        }
    }

    // Pagination handled per-item via onAppear (see itemsIndexed below)

    // Hoist list state above the when block so scroll position survives
    // navigation (rememberSaveable key stays stable across recompositions).
    // Per-mode states keep each tab's scroll when the pager is on.
    val followingListState = rememberLazyListState()
    val trendingListState = rememberLazyListState()
    val tasteMatchesListState = rememberLazyListState()
    val favoritesListState = rememberLazyListState()
    fun listStateFor(mode: String) = when (mode) {
        "trending" -> trendingListState
        "tasteMatches" -> tasteMatchesListState
        "favorites" -> favoritesListState
        else -> followingListState
    }
    val listState = listStateFor(feedMode)
    val immersive = viewModel.remoteConfig.immersiveArtistHeaderEnabled
    val frost = rememberImmersiveHeaderState(immersive)
    val chromeCollapse = rememberSaveable(saver = FeedChromeCollapse.Saver) { FeedChromeCollapse() }
    val liveNavigation = LocalLiveNavigation.current
    val hasTrendingRoom = liveNavigation?.state?.let { live ->
        roomsWithDiscoveryCounts(live.trendingRooms, live.discoveryPeopleCounts).isNotEmpty()
    } == true
    val showDailyHashtag = dailyHashtagBanner.candidate != null &&
        liveNavigation?.state?.discoveryResolved != false && !hasTrendingRoom
    val liveRoomCoversFeed = liveNavigation?.state?.roomCoversFeed == true
    var wasCoveredByLiveRoom by remember { mutableStateOf(false) }
    LaunchedEffect(liveRoomCoversFeed) {
        if (wasCoveredByLiveRoom && !liveRoomCoversFeed) chromeCollapse.reveal()
        wasCoveredByLiveRoom = liveRoomCoversFeed
    }
    LaunchedEffect(scope) {
        chromeCollapse.attach(scope)
    }
    val followScrollTopInsetPx = with(LocalDensity.current) {
        computeFollowScrollTopInset(
            statusBarPx = frost.statusBarPadding.roundToPx(),
            peekPx = FeedFollowScrollPeekAbovePost.roundToPx(),
            liftPx = FeedFollowScrollLift.roundToPx(),
        )
    }
    val currentTopInsetPx by rememberUpdatedState(followScrollTopInsetPx)
    var lastScrollTrigger by rememberSaveable { mutableIntStateOf(0) }
    var modeRetapTick by remember { mutableIntStateOf(0) }
    var lastTasteMatchesTrigger by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(selectTasteMatchesTrigger) {
        if (selectTasteMatchesTrigger > lastTasteMatchesTrigger) {
            lastTasteMatchesTrigger = selectTasteMatchesTrigger
            viewModel.setFeedMode("tasteMatches")
        }
    }

    // Mini-player tap shortcut: register a scroll handler so a tap on the
    // mini-player while the user is at feed root scrolls to the post here
    // instead of pushing a single-post detail page. Mirrors iOS
    // .feedScrollToPost. The handler is a stable closure that reads the
    // latest posts/listState via rememberUpdatedState; we only register
    // while `isAtRoot` (the FEED tab is selected and we're at the start
    // destination) and use reference equality to avoid clobbering another
    // screen's handler on cleanup.
    val currentPostsForRouter by rememberUpdatedState(posts)
    val selectedFeedPrefix = feedPrefixItems(
        includeHeader = !feedModeTabsVisible,
        feedMode = feedMode,
        showDailyHashtag = showDailyHashtag,
        showTasteMatchesTrial = showTasteMatchesTrialBanner,
    )
    val currentPrefixForRouter by rememberUpdatedState(selectedFeedPrefix.size)
    val routerScope = scope
    val feedScrollHandler = remember<(String) -> Boolean>(listState) {
        handler@ { postId ->
            val idx = currentPostsForRouter.indexOfFirst { it.id == postId }
            if (idx < 0) return@handler false
            val lazyIndex = feedPostLazyIndex(idx, currentPrefixForRouter)
            routerScope.launch {
                listState.animateScrollItemToTop(lazyIndex, currentTopInsetPx)
            }
            true
        }
    }
    DisposableEffect(isAtRoot, feedScrollHandler) {
        if (isAtRoot) {
            viewModel.feedScrollRouter.handler = feedScrollHandler
        }
        onDispose {
            if (viewModel.feedScrollRouter.handler === feedScrollHandler) {
                viewModel.feedScrollRouter.handler = null
            }
        }
    }

    // Auto-scroll the feed to the now-playing post on song changes. Mirrors
    // iOS FeedView.onChange(of: nowPlaying.currentSourcePostId). Skip the
    // first composition (matches iOS .onChange semantics — only react to
    // changes, not the initial value).
    var hasInitializedFollowScroll by remember { mutableStateOf(false) }
    LaunchedEffect(nowPlayingState.sourcePostId) {
        val newPostId = nowPlayingState.sourcePostId
        if (!hasInitializedFollowScroll) {
            hasInitializedFollowScroll = true
            return@LaunchedEffect
        }
        if (newPostId == null) return@LaunchedEffect
        if (!feedFollowsNowPlaying) return@LaunchedEffect
        if (!isAtRoot) return@LaunchedEffect
        // Don't yank the feed out from under a finger that's actively
        // scrolling (or a fling that's still decelerating). Checked before
        // we kick off our own follow-scroll, so this only reflects
        // user-driven motion.
        if (listState.isScrollInProgress) return@LaunchedEffect
        // Skip when the user just tapped this card to play it — they're
        // already looking at it. The marker is a one-shot, so consume it.
        val tapMarker = viewModel.nowPlayingManager.lastUserInitiatedSourcePostId
        if (tapMarker == newPostId) {
            viewModel.nowPlayingManager.lastUserInitiatedSourcePostId = null
            return@LaunchedEffect
        }
        val index = posts.indexOfFirst { it.id == newPostId }
        if (index < 0) return@LaunchedEffect
        listState.animateScrollItemToTop(
            feedPostLazyIndex(index, currentPrefixForRouter),
            currentTopInsetPx,
        )
    }

    val header: @Composable () -> Unit = {
        // Tabbed chrome applies the status-bar inset itself (iOS windowTopInset)
        // so this spacer is only for the in-list header.
        if (immersive && !feedModeTabsVisible) Spacer(Modifier.height(frost.statusBarPadding))
        FeedHeader(
            showPlaylistButton = feedMediaFilter != MediaType.MOVIE,
            playlistReady = posts.isNotEmpty() &&
                tasteMatchesGate !is FeedViewModel.TasteMatchesGate.Paywall,
            isGeneratingPlaylist = isGeneratingPlaylist,
            feedFilter = feedFilter,
            showNewReleaseFilters = !isNewFeed,
            filterMenuExpanded = filterMenuExpanded,
            onFilterMenuExpandedChange = { filterMenuExpanded = it },
            onSetFilter = { viewModel.setFeedFilter(it) },
            showDecadeFilter = showDecadeFilter,
            feedDecade = feedDecade,
            onSetDecade = { viewModel.setFeedDecade(it) },
            showEnergyFilter = showEnergyFilter,
            feedEnergy = feedEnergy,
            onSetEnergy = { viewModel.setFeedEnergy(it) },
            onGeneratePlaylist = {
                if (viewModel.shouldPaywallFeedPlaylist()) {
                    clubOfferSource = fm.corus.android.ui.screens.subscription.PaywallSource.PLAYLIST_LIMIT
                    clubPlaylistTrialContext = fm.corus.android.domain.PlaylistTrialField.Feed
                    showClubOffer = true
                } else {
                val hasSoundCloud = posts.any { it.isTrack && it.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD }
                when {
                    // Apple Music / Deezer have no native playlist path on Android,
                    // so they always produce a Spotify playlist and show the Spotify
                    // warning every time (never the explainer).
                    fm.corus.android.domain.usesSpotifyFallback(musicService, fm.corus.android.domain.youtubeMusicIntegrationEnabled()) ->
                        showPlaylistAlert = true
                    // TIDAL / Spotify export natively and leave Corus — the first
                    // such tap gets a one-time explainer for free users. After that,
                    // Spotify still shows the SoundCloud-skip notice when applicable.
                    hasConfirmedFeedPlaylist || hasFullAccess -> {
                        if (fm.corus.android.domain.shouldShowSpotifyPlaylistAlert(musicService, hasSoundCloud, fm.corus.android.domain.youtubeMusicIntegrationEnabled())) {
                            showPlaylistAlert = true
                        } else {
                            viewModel.generateFeedPlaylist()
                        }
                    }
                    else -> showFirstTimePlaylistDialog = true
                }
                }
            },
            trendingFeedEnabled = trendingFeedEnabled,
            favoritesEnabled = favoritesEnabled,
            favoritesCount = favoritesCount,
            favoritesUnlocked = favoritesTabUnlocked,
            tasteMatchesAvailable = tasteMatchesAvailable,
            feedModeOrder = feedModeOrder,
            feedMode = feedMode,
            onSetFeedMode = { mode ->
                if (mode == feedMode) modeRetapTick++ else viewModel.setFeedMode(mode)
            },
            onSwitcherOpened = { viewModel.onFeedSwitcherOpened() },
            showFeedSwitchHint = feedSwitchHintVisible && !feedModeTabsVisible,
            tabsVisible = feedModeTabsVisible,
            onComposePlus = onNavigateToCompose,
        )
    }

    val haptics = LocalHapticManager.current
    val initialTabPage = tabBarModes.indexOf(selectedTabMode).coerceAtLeast(0)
    val pagerState = rememberPagerState(initialPage = initialTabPage) {
        tabBarModes.size.coerceAtLeast(1)
    }
    // Pager → mode must not restart when feedMode changes. Restarting
    // re-emits the *old* settled page and writes Following back, which
    // then animates the pager home — a Following ↔ Matches loop.
    val pagerFeedMode = rememberUpdatedState(feedMode)
    val pagerTabModes = rememberUpdatedState(tabBarModes)
    val pagerFirstTabMode = rememberUpdatedState(firstTabMode)
    val pagerNewTabEnabled = rememberUpdatedState(newTabEnabled)
    // Only the settled, visible page records impressions. Prefetched/offscreen
    // rows never enter local history; all modes share the same account key.
    LaunchedEffect(listState, feedMode, pagerState.settledPage) {
        if (feedMode != "tasteMatches" || (feedModeTabsVisible && tabBarModes.getOrNull(pagerState.settledPage) != feedMode)) return@LaunchedEffect
        snapshotFlow {
            val layout = listState.layoutInfo
            layout.visibleItemsInfo.filter { item ->
                val visible = (minOf(item.offset + item.size, layout.viewportEndOffset) -
                    maxOf(item.offset, layout.viewportStartOffset)).coerceAtLeast(0)
                item.contentType == "post_card" && item.size > 0 && visible.toFloat() / item.size >= .5f
            }.mapNotNull { it.key as? String }
        }.collect { viewModel.recordVisibleForYouPosts(it) }
    }

    LaunchedEffect(selectedTabMode, tabBarModes, feedModeTabsVisible) {
        if (!feedModeTabsVisible) return@LaunchedEffect
        val index = tabBarModes.indexOf(selectedTabMode)
        if (index >= 0 && pagerState.settledPage != index && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(index, animationSpec = tween(durationMillis = 180))
        }
    }
    LaunchedEffect(pagerState, feedModeTabsVisible) {
        if (!feedModeTabsVisible) return@LaunchedEffect
        snapshotFlow { pagerState.settledPage }.collect { page ->
            val tab = pagerTabModes.value.getOrNull(page) ?: return@collect
            val mode = if (pagerNewTabEnabled.value && tab == "following") pagerFirstTabMode.value else tab
            if (mode != pagerFeedMode.value) viewModel.setFeedMode(mode)
        }
    }
    val pagerOffset = feedTabBarPagerOffset(pagerState)
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > lastScrollTrigger) {
            chromeCollapse.reveal()
            listState.animateScrollToItem(0)
            lastScrollTrigger = scrollToTopTrigger
        }
    }
    LaunchedEffect(modeRetapTick) {
        if (modeRetapTick == 0) return@LaunchedEffect
        chromeCollapse.reveal()
        listState.animateScrollToItem(0)
    }
    PagerMidpointHaptic(
        pagerState = pagerState,
        enabled = feedModeTabsVisible,
    ) {
        haptics.impact(HapticManager.ImpactStyle.LIGHT)
    }
    val tabsVisibleNow = rememberUpdatedState(feedModeTabsVisible)
    val listStateNow = rememberUpdatedState(listState)
    val chromeScrollConnection = remember(chromeCollapse) {
        object : NestedScrollConnection {
            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource,
            ): Offset {
                if (!tabsVisibleNow.value || source != NestedScrollSource.UserInput) {
                    return Offset.Zero
                }
                chromeCollapse.beginDrag()
                // List actually moved: hide on scroll-down, reveal on scroll-up.
                // Do not steal deltas in onPreScroll — that caused the chrome
                // (and a black gap) to jump in mid-feed.
                if (consumed.y != 0f) {
                    chromeCollapse.applyFingerDelta(-consumed.y)
                    return Offset.Zero
                }
                // At the top, the list can't move. Pull-down reveals chrome
                // before PTR starts.
                if (available.y > 0f && chromeCollapse.hiddenPx > 0f) {
                    val before = chromeCollapse.hiddenPx
                    chromeCollapse.applyFingerDelta(-available.y)
                    return Offset(0f, before - chromeCollapse.hiddenPx)
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!tabsVisibleNow.value) return Velocity.Zero
                chromeCollapse.endDrag()
                val state = listStateNow.value
                chromeCollapse.trySettleIfIdle(
                    isScrollInProgress = state.isScrollInProgress,
                    scrollTop = FeedChromeCollapseMath.scrollTop(
                        firstIndex = state.firstVisibleItemIndex,
                        firstOffset = state.firstVisibleItemScrollOffset,
                        headerHeight = chromeCollapse.heightPx,
                    ),
                )
                return Velocity.Zero
            }
        }
    }
    LaunchedEffect(listState, feedModeTabsVisible) {
        if (!feedModeTabsVisible) return@LaunchedEffect
        snapshotFlow { listState.isScrollInProgress }.collect { inProgress ->
            chromeCollapse.trySettleIfIdle(
                isScrollInProgress = inProgress,
                scrollTop = FeedChromeCollapseMath.scrollTop(
                    firstIndex = listState.firstVisibleItemIndex,
                    firstOffset = listState.firstVisibleItemScrollOffset,
                    headerHeight = chromeCollapse.heightPx,
                ),
            )
        }
    }
    LaunchedEffect(pagerState, feedModeTabsVisible) {
        if (!feedModeTabsVisible) return@LaunchedEffect
        var previousFrac = pagerState.currentPageOffsetFraction
        snapshotFlow { pagerState.currentPageOffsetFraction }.collect { frac ->
            val travel = FeedChromeCollapse.swipeTravel(frac)
            val previousTravel = FeedChromeCollapse.swipeTravel(previousFrac)
            if (travel > 0.02f && previousTravel <= 0.02f) {
                chromeCollapse.reveal()
            }
            previousFrac = frac
        }
    }
    LaunchedEffect(feedMode, pagerState.settledPage, feedModeTabsVisible, posts.size) {
        if (!feedModeTabsVisible) return@LaunchedEffect
        val state = listState
        val scrollTop = FeedChromeCollapseMath.scrollTop(
            firstIndex = state.firstVisibleItemIndex,
            firstOffset = state.firstVisibleItemScrollOffset,
            headerHeight = chromeCollapse.heightPx,
        )
        chromeCollapse.syncSpacerForTopOfFeed(scrollTop)
    }

    @Composable
    fun FeedPageStates(
        includeHeader: Boolean,
        chromeTop: Dp,
        pageMode: String,
    ) {
        // Subscribe so a stash/restore recomposes off-screen pages.
        pageCacheRevision
        val isSelected = pageMode == feedMode
        val pagePosts = viewModel.postsForTabPage(pageMode)
        val liveFollowingIds by viewModel.followingUserIds.collectAsState()
        val pageListState = listStateFor(pageMode)
        // Pad *inside* the scroll, never the list viewport. Outer padding
        // resized the LazyColumn mid-drag and jumped the feed.
        @Composable
        fun ChromeInset() {
            if (chromeTop > 0.dp) Spacer(Modifier.fillMaxWidth().height(chromeTop))
        }
        @Composable
        fun EmptyPageHeader() {
            if (includeHeader) header()
            if (pageMode == "trending") LiveDiscovery("trending", isActive = isSelected)
        }
        Box(Modifier.fillMaxSize()) {
        when {
            // Peeked tab with no snapshot yet. Keep this off the selected-mode
            // empty/gate branches so a Following peek never paints Taste Matches
            // chrome while that feed is the selected one.
            !isSelected && pagePosts.isEmpty() -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = chromeTop),
                ) {
                    items(2) {
                        SkeletonPostCard()
                        if (it < 1) HorizontalDivider(color = CorusColors.Divider)
                    }
                }
            }

            // Loading skeleton state — show until first load completes, while a
            // refresh (e.g. filter change) is in flight with no posts yet, or
            // during the Taste Matches seed hand-off (post 3 → loading the feed).
            isSelected && posts.isEmpty() && (!hasLoaded || isLoading || isRefreshing || tasteMatchesSeeding) -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = chromeTop),
                ) {
                    if (includeHeader || pageMode == "trending") item { EmptyPageHeader() }
                    items(2) {
                        SkeletonPostCard()
                        if (it < 1) {
                            HorizontalDivider(color = CorusColors.Divider)
                        }
                    }
                }
            }

            // Premium Taste Matches cold-start: a Club member / tester who hasn't
            // posted enough yet. Album-art seed slots invite the next post.
            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing &&
                feedMode == "tasteMatches" &&
                tasteMatchesGate is FeedViewModel.TasteMatchesGate.NeedMorePosts -> {
                val gate = tasteMatchesGate as FeedViewModel.TasteMatchesGate.NeedMorePosts
                Column(modifier = Modifier.fillMaxSize()) {
                    ChromeInset()
                    if (includeHeader) header()
                    // Center the cold-start in the space below the header (mirrors
                    // iOS, which brackets the content with flexible Spacers). The
                    // inner verticalScroll keeps it reachable on short screens and
                    // preserves pull-to-refresh; the Box centers it when it fits.
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            modifier = Modifier.verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            TasteMatchesColdStart(
                                postCount = gate.postCount,
                                threshold = gate.threshold,
                                seedArt = tasteMatchesSeedArt,
                                seedCount = tasteMatchesSeedCount,
                                onShown = { viewModel.analyticsService.logTasteMatchesColdstartShown() },
                                onPost = {
                                    viewModel.analyticsService.logTasteMatchesColdstartPostTapped()
                                    onNavigateToCompose()
                                },
                            )
                        }
                    }
                }
            }

            // Premium Taste Matches paywall backstop: a server gated:"paywall"
            // (expired trial, or tester / entitlement desync). Renders in-feed
            // with Unlock → Club sheet (mirrors iOS tasteMatchesPaywallState).
            // Teaser posts (if the server sent them) sit behind frosted glass.
            isSelected && hasLoaded && !isLoading && !isRefreshing &&
                feedMode == "tasteMatches" &&
                tasteMatchesGate is FeedViewModel.TasteMatchesGate.Paywall -> {
                Box(modifier = Modifier.fillMaxSize()) {
                    if (posts.isNotEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .then(
                                    if (android.os.Build.VERSION.SDK_INT >= 31) {
                                        Modifier.blur(20.dp)
                                    } else {
                                        Modifier
                                    },
                                ),
                        ) {
                            Spacer(Modifier.height(160.dp))
                            posts.take(3).forEach { post ->
                                TasteMatchesLockedFeedPeek(post)
                            }
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Color.Black.copy(
                                        alpha = if (android.os.Build.VERSION.SDK_INT >= 31) 0.28f else 0.5f,
                                    ),
                                ),
                        )
                    }
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ChromeInset()
                        if (includeHeader) header()
                        TasteMatchesPaywallState(
                            trialDuration = fm.corus.android.ui.components.clubTrialDurationText(context, clubIntroTrialPeriod),
                            overFeedPreview = posts.isNotEmpty(),
                            onAwaitOfferings = { viewModel.awaitClubOfferings() },
                            onShown = {
                                viewModel.analyticsService.logTasteMatchesPaywallShown(
                                    viewModel.hasClubIntroTrial.value,
                                )
                            },
                            onSubscribe = {
                                viewModel.analyticsService.logTasteMatchesPaywallTapped(hasClubIntroTrial)
                                clubOfferSource = fm.corus.android.ui.screens.subscription.PaywallSource.TASTE_MATCHES
                                showClubOffer = true
                            },
                        )
                    }
                }
            }

            // Taste Matches served-empty / unavailable: a Club member / tester
            // whose cohort has nothing right now (gated:"unavailable"). A neutral
            // branded empty, NOT the generic invite grid (mirrors iOS
            // tasteMatchesNeutralEmptyState). Shown regardless of filter — an
            // unavailable cohort has no matches, so naming a filter would wrongly
            // imply you have taste matches.
            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing &&
                feedMode == "tasteMatches" &&
                tasteMatchesGate is FeedViewModel.TasteMatchesGate.Unavailable -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ChromeInset()
                    if (includeHeader) header()
                    TasteMatchesNeutralEmpty()
                }
            }

            // Taste Matches "no matches yet": posted enough but no shared
            // artist/director with anyone yet (gated:"noMatchesYet"). Actionable
            // empty — post more (mirrors iOS tasteMatchesNoMatchesYetState). Shown
            // regardless of filter: the server returns this gate on a filtered
            // request only when you have NO taste matches at all, so it's the base
            // "no matches" state, not a filter-specific empty. (When you DO have
            // matches but none in this media type, the server returns an ungated
            // empty page, which the filter-aware branch below handles.)
            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing &&
                feedMode == "tasteMatches" &&
                tasteMatchesGate is FeedViewModel.TasteMatchesGate.NoMatchesYet -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ChromeInset()
                    if (includeHeader) header()
                    TasteMatchesNoMatchesYet(onPost = onNavigateToCompose)
                }
            }

            // Connection empty state. It appears after the bounded retry path
            // is exhausted. Connectivity can still say "online" while DNS or
            // routing is broken, so use the generic error copy in that case
            // instead of leaving the feed on a skeleton forever.
            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing && lastLoadFailed -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ChromeInset()
                    EmptyPageHeader()
                    Spacer(modifier = Modifier.height(60.dp))
                    Icon(
                        imageVector = if (isConnected) Icons.Filled.CloudOff else Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = CorusColors.Tertiary,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.md))
                    Text(
                        text = stringResource(
                            if (isConnected) fm.corus.android.localization.CorusStrings.feed_error_title else fm.corus.android.localization.CorusStrings.feed_offline_title,
                        ),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.xs))
                    Text(
                        text = stringResource(
                            if (isConnected) fm.corus.android.localization.CorusStrings.feed_error_subtitle else fm.corus.android.localization.CorusStrings.feed_offline_subtitle,
                        ),
                        style = CorusFont.caption,
                        color = CorusColors.Tertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.lg))
                    Button(
                        onClick = {
                            haptics.impact(HapticManager.ImpactStyle.LIGHT)
                            viewModel.loadFeed(refresh = true)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
                        shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
                    ) {
                        Text(
                            text = stringResource(fm.corus.android.localization.CorusStrings.common_retry),
                            style = CorusFont.button,
                            color = CorusColors.Background,
                        )
                    }
                    Spacer(modifier = Modifier.height(CorusSpacing.xxl))
                }
            }

            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing && feedEnergy != null -> {
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
                    ChromeInset()
                    EmptyPageHeader()
                    FeedEnergyEmptyState(energy = feedEnergy!!, mode = feedMode, onClear = { viewModel.setFeedEnergy(null, trackTap = false) })
                }
            }

            // Taste Matches with a filter active but no matching posts. The user
            // HAS taste matches (or the served feed is simply empty for this
            // narrowing) — they just filtered to a content type nobody's shared,
            // so name the filter and offer to clear it instead of falling through
            // to the generic invite grid. Mirrors the favorites filter-aware
            // empty below (and iOS tasteMatchesFilteredEmptyState).
            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing &&
                feedMode == "tasteMatches" && feedFilter != FeedFilter.ALL -> {
                val icon = when (feedFilter) {
                    FeedFilter.MUSIC -> Icons.Filled.MusicNote
                    FeedFilter.FILM -> Icons.Filled.Movie
                    FeedFilter.MUSIC_NEW_RELEASES, FeedFilter.FILM_NEW_RELEASES -> Icons.Filled.LocalFireDepartment
                    FeedFilter.ALL -> Icons.Filled.Movie
                }
                val titleRes = when (feedFilter) {
                    FeedFilter.MUSIC -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_music_title
                    FeedFilter.FILM -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_film_title
                    FeedFilter.MUSIC_NEW_RELEASES -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_new_music_title
                    FeedFilter.FILM_NEW_RELEASES -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_new_film_title
                    FeedFilter.ALL -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_film_title
                }
                val subtitleRes = when (feedFilter) {
                    FeedFilter.MUSIC -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_music_subtitle
                    FeedFilter.FILM -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_film_subtitle
                    FeedFilter.MUSIC_NEW_RELEASES -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_new_music_subtitle
                    FeedFilter.FILM_NEW_RELEASES -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_new_film_subtitle
                    FeedFilter.                    ALL -> fm.corus.android.localization.CorusStrings.feed_empty_taste_matches_film_subtitle
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ChromeInset()
                    if (includeHeader) header()
                    Spacer(modifier = Modifier.height(60.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = CorusColors.Tertiary,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.md))
                    Text(
                        text = stringResource(titleRes),
                        style = CorusFont.songTitle,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.xs))
                    Text(
                        text = stringResource(subtitleRes),
                        style = CorusFont.body,
                        color = CorusColors.Tertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.lg))
                    Button(
                        onClick = {
                            haptics.impact(HapticManager.ImpactStyle.LIGHT)
                            viewModel.setFeedFilter(FeedFilter.ALL)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
                        shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
                    ) {
                        Text(
                            text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_clear_filter),
                            style = CorusFont.button,
                            color = CorusColors.Background,
                        )
                    }
                    Spacer(modifier = Modifier.height(CorusSpacing.xxl))
                }
            }

            // Empty state — only after a load settles with no posts.
            // Favorites mode is handled by its own branch below (which is
            // filter-aware), so exclude it here to avoid the generic
            // "from people you follow" copy leaking into a favorites view.
            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing && (feedFilter.newReleasesOnly || isNewFeed) && feedMode != "favorites" -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ChromeInset()
                    EmptyPageHeader()
                    Spacer(modifier = Modifier.height(60.dp))
                    Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = CorusColors.Tertiary,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.md))
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.search_nothing_new_releases),
                        style = CorusFont.body,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.xs))
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_new_releases_subtitle),
                        style = CorusFont.caption,
                        color = CorusColors.Tertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.lg))
                    Button(
                        onClick = { if (isNewFeed) viewModel.setFeedMode("trending") else viewModel.setFeedFilter(FeedFilter.ALL) },
                        colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
                        shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
                    ) {
                        Text(
                            text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_new_releases_show_all),
                            style = CorusFont.button,
                            color = CorusColors.Background,
                        )
                    }
                    Spacer(modifier = Modifier.height(CorusSpacing.xxl))
                }
            }

            // Favorites mode with no posts. When a filter is active the user
            // DOES have favorites — they just haven't posted anything matching
            // the current film/music/new-releases narrowing — so name the
            // filter instead of saying "No favorites yet", and offer to clear
            // the filter rather than leave the feed. Only the unfiltered case
            // is a true "no favorites" state. Mirrors iOS favoritesFilteredEmptyState.
            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing && feedMode == "favorites" -> {
                val filtered = feedFilter != FeedFilter.ALL
                val icon = when (feedFilter) {
                    FeedFilter.MUSIC -> Icons.Filled.MusicNote
                    FeedFilter.FILM -> Icons.Filled.Movie
                    FeedFilter.MUSIC_NEW_RELEASES, FeedFilter.FILM_NEW_RELEASES -> Icons.Filled.LocalFireDepartment
                    FeedFilter.ALL -> Icons.Filled.Star
                }
                val titleRes = when (feedFilter) {
                    FeedFilter.MUSIC -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_music_title
                    FeedFilter.FILM -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_film_title
                    FeedFilter.MUSIC_NEW_RELEASES -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_new_music_title
                    FeedFilter.FILM_NEW_RELEASES -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_new_film_title
                    FeedFilter.ALL -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_title
                }
                val subtitleRes = when (feedFilter) {
                    FeedFilter.MUSIC -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_music_subtitle
                    FeedFilter.FILM -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_film_subtitle
                    FeedFilter.MUSIC_NEW_RELEASES -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_new_music_subtitle
                    FeedFilter.FILM_NEW_RELEASES -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_new_film_subtitle
                    FeedFilter.ALL -> fm.corus.android.localization.CorusStrings.feed_empty_favorites_subtitle
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .then(if (filtered) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ChromeInset()
                    if (includeHeader) header()
                    if (!filtered) {
                        FavoritesEmptyState(
                            onBackToFollowing = {
                                haptics.impact(HapticManager.ImpactStyle.LIGHT)
                                viewModel.setFeedMode("following")
                            },
                        )
                    } else {
                    Spacer(modifier = Modifier.height(100.dp))
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = CorusColors.Tertiary,
                        modifier = Modifier.size(36.dp),
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.md))
                    Text(
                        text = stringResource(titleRes),
                        style = CorusFont.songTitle,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.xs))
                    Text(
                        text = stringResource(subtitleRes),
                        style = CorusFont.body,
                        color = CorusColors.Tertiary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.lg))
                    Button(
                        onClick = {
                            haptics.impact(HapticManager.ImpactStyle.LIGHT)
                            viewModel.setFeedFilter(FeedFilter.ALL)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
                        shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
                    ) {
                        Text(
                            text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_clear_filter),
                            style = CorusFont.button,
                            color = CorusColors.Background,
                        )
                    }
                    Spacer(modifier = Modifier.height(CorusSpacing.xxl))
                    }
                }
            }

            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing && feedDecade != null -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    ChromeInset()
                    EmptyPageHeader()
                    FeedDecadeEmptyState(
                        decade = feedDecade,
                        onShowAllDecades = {
                            haptics.impact(HapticManager.ImpactStyle.LIGHT)
                            viewModel.setFeedDecade(null)
                        },
                    )
                }
            }

            isSelected && posts.isEmpty() && hasLoaded && !isLoading && !isRefreshing -> {
                val inviteShareText = stringResource(fm.corus.android.localization.CorusStrings.settings_share_app_text)
                val inviteChooser = stringResource(fm.corus.android.localization.CorusStrings.settings_row_invite_friends)
                Column(modifier = Modifier.fillMaxSize()) {
                    PopularUsersInfiniteGrid(
                        excludeIds = emptySet(),
                        followedIds = followedBotIds,
                        onUserTap = { user -> onNavigateToUser(user) },
                        onFollowTap = { user -> viewModel.toggleBotFollow(user) },
                        modifier = Modifier.weight(1f),
                        scrollingHeader = {
                            ChromeInset()
                            EmptyPageHeader()
                            if (showDailyHashtag) {
                                TrendingHashtagBanner(dailyHashtagBanner, onNavigateToHashtag, trackHashtagBanner, isAtRoot)
                            }
                            if (feedMode == "following") {
                                LiveDiscovery("following", liveFollowingIds, isActive = isSelected)
                                fm.corus.android.ui.components.ReferralInviteBanner("feed")
                            }
                        },
                        topContent = {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Spacer(modifier = Modifier.height(40.dp))
                                Text(
                                    text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_invite_title),
                                    style = CorusFont.songTitleLarge,
                                    color = CorusColors.Text,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(CorusSpacing.sm))
                                Text(
                                    text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_invite_subtitle),
                                    style = CorusFont.body,
                                    color = CorusColors.Secondary,
                                    textAlign = TextAlign.Center,
                                )
                                Spacer(modifier = Modifier.height(CorusSpacing.lg))
                                Button(
                                    onClick = {
                                        val sendIntent = Intent().apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, inviteShareText)
                                            type = "text/plain"
                                        }
                                        if (fm.corus.android.service.ReferralService.enabled.value) fm.corus.android.service.ReferralService.openInvite("feed_empty") else context.startActivity(Intent.createChooser(sendIntent, inviteChooser))
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = CorusColors.Accent,
                                    ),
                                    shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
                                ) {
                                    Text(
                                        text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_invite_button),
                                        style = CorusFont.button,
                                        color = Color.White,
                                    )
                                }
                                Spacer(modifier = Modifier.height(CorusSpacing.xl))
                            }
                        },
                    )
                }
            }

            // Posts list — same LazyColumn for a peeked tab and the landed
            // tab so album art is not remounted (and faded in again) on settle.
            else -> {
                LazyColumn(
                    state = pageListState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = chromeTop),
                ) {
                    // Keep Live discovery in the offscreen list so the first
                    // post doesn't replace it as the scroll anchor on tab switch.
                    val prefix = feedPrefixItems(
                        includeHeader = includeHeader,
                        feedMode = pageMode,
                        showDailyHashtag = isSelected && showDailyHashtag,
                        showTasteMatchesTrial = isSelected && showTasteMatchesTrialBanner,
                    )
                    for (row in prefix) {
                        when (row) {
                            FeedPrefixItem.Header -> item { header() }
                            FeedPrefixItem.DailyHashtag -> item(key = "daily_hashtag_banner") {
                                TrendingHashtagBanner(dailyHashtagBanner, onNavigateToHashtag, trackHashtagBanner, isAtRoot)
                            }
                            FeedPrefixItem.LiveDiscovery -> item(key = "corus_live_discovery") {
                                LiveDiscovery(
                                    source = if (pageMode == "tasteMatches") "your_mix" else pageMode,
                                    following = liveFollowingIds.takeIf { pageMode == "following" },
                                    isActive = isSelected,
                                )
                            }
                            FeedPrefixItem.ReferralInvite -> item(key = "referral_feed_banner") {
                                fm.corus.android.ui.components.ReferralInviteBanner("feed")
                            }
                            FeedPrefixItem.TasteMatchesTrial ->
                                item(key = "taste_matches_trial_banner", contentType = "taste_matches_trial_banner") {
                                    TasteMatchesTrialBanner(
                                        onClick = { viewModel.onTasteMatchesBannerTapped() },
                                        previewMode = if (isStayCloseTrial) prototypeState.mode else null,
                                    )
                                }
                        }
                    }
                    itemsIndexed(
                        pagePosts,
                        key = { _, post -> post.id },
                        contentType = { _, _ -> "post_card" },
                    ) { index, post ->
                        // Pagination trigger (mirrors iOS FeedView `.onAppear`):
                        // request the next page when a row within the last 3 of
                        // the rendered list is composed. Replaces the previous
                        // viewport `derivedStateOf` heuristic, which failed to
                        // re-arm when a client-filtered page (e.g. New Releases,
                        // whose `isNewRelease` re-filter thins each page) didn't
                        // fill the screen, leaving the feed stuck mid-list while
                        // the server still had pages. `loadFeed()` self-guards
                        // against concurrent loads, so the near-end rows collapse
                        // into one fetch; each appended row composes and
                        // re-triggers until the screen fills or `hasMore` is false.
                        if (isSelected && hasMore && index >= pagePosts.size - 3) {
                            LaunchedEffect(post.id) { viewModel.loadFeed() }
                        }
                        val engagement = engagementStates[post.id]
                        PostCard(
                            post = post,
                            likeCount = engagement?.likeCount ?: post.likeCount,
                            commentCount = engagement?.commentCount ?: post.commentCount,
                            repostCount = engagement?.repostCount ?: post.repostCount,
                            isLiked = engagement?.isLiked ?: post.isLiked,
                            isSaved = engagement?.isSaved ?: false,
                            saveCount = engagement?.saveCount ?: post.saveCount,
                            saveCountEnabled = viewModel.remoteConfig.saveCountEnabled,
                            showGifts = viewModel.remoteConfig.giftsEnabledForCurrentUser,
                            currentUser = currentUserProfile,
                            isPreviewLoading = PostPlaybackHighlight.isAlbumArtLoading(
                                loadingTrackId = loadingTrackId,
                                loadingSourcePostId = loadingSourcePostId,
                                fullSongTrackId = nowPlayingState.trackId,
                                fullSongSourcePostId = nowPlayingState.sourcePostId,
                                isResolvingFullSong = isResolvingSpotify,
                                postTrackId = post.track.id,
                                postId = post.id,
                                stagedSkipPillTrackId = stagedSkipPillTrackId,
                                stagedSkipPillSourcePostId = stagedSkipPillSourcePostId,
                            ),
                            isPreviewPlaying = PostPlaybackHighlight.shouldShowPlayingOverlay(
                                activeTrackId = nowPlayingState.trackId,
                                activeSourcePostId = nowPlayingState.sourcePostId,
                                isPlaying = nowPlayingState.isPlaying,
                                isResolvingFullSong = isResolvingSpotify,
                                postTrackId = post.track.id,
                                postId = post.id,
                            ),
                            ownsActivePlayback = post.isTrack &&
                                nowPlayingState.trackId == post.track.id &&
                                nowPlayingState.sourcePostId == post.id,
                            onLikeTap = { viewModel.toggleLike(post.id) },
                            onLikeLongPress = if (viewModel.remoteConfig.canSendGiftTo(post.user.id)) {
                                { giftPost = post }
                            } else null,
                            onSaveTap = { viewModel.toggleSave(post.id) },
                            onUserTap = { onNavigateToUser(post.user) },
                            onPostTap = { onNavigateToPost(post.id) },
                            onPreviewTap = {
                                viewModel.playPreview(post)
                            },
                            isFullSongPlaying = PostPlaybackHighlight.shouldHighlight(
                                activeTrackId = nowPlayingState.trackId,
                                activeSourcePostId = nowPlayingState.sourcePostId,
                                playbackActive = viewModel.nowPlayingManager.showsFullSongPlayingOverlay(musicService),
                                postTrackId = post.track.id,
                                postId = post.id,
                            ),
                            isFullSongLoading = PostPlaybackHighlight.shouldHighlight(
                                activeTrackId = nowPlayingState.trackId,
                                activeSourcePostId = nowPlayingState.sourcePostId,
                                playbackActive = isResolvingSpotify,
                                postTrackId = post.track.id,
                                postId = post.id,
                            ),
                            onTrailerTap = {
                                post.trailerURL?.takeIf { it.isNotBlank() }?.let { url ->
                                    viewModel.nowPlayingManager.pause()
                                    try {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    } catch (_: Exception) { }
                                }
                            },
                            onCommentTap = { onNavigateToComments(post.id) },
                            onLikesTap = { onNavigateToLikes(post.id) },
                            onLikerTap = { liker -> onNavigateToUser(liker) },
                            onGiftSenderTap = onNavigateToUserById,
                            onRepostTap = { onRepost(post) },
                            onRepostLongPress = if (viewModel.remoteConfig.repostersListEnabled && post.repostCount > 0) {
                                { onShowReposters(post.id) }
                            } else null,
                            onShareTap = { sharePost = post },
                            onMenuTap = { menuPost = post },
                            onFilmPageTap = { onNavigateToFilm(post.movieId ?: "") },
                            onSpotifyTap = {
                                if (post.isMovie) {
                                    filmInfoPost = post
                                } else if (post.track.source == fm.corus.android.data.model.TrackSource.BANDCAMP) {
                                    post.track.bandcampLinkOutUrl?.let { url ->
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                    }
                                } else if (post.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD) {
                                    val permalink = post.track.soundcloudPermalinkUrl
                                    if (!permalink.isNullOrBlank()) {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(permalink))) }
                                    }
                                } else if (post.track.source == fm.corus.android.data.model.TrackSource.APPLEMUSIC) {
                                    val displayed = fm.corus.android.domain.SongPlayRouting.displayedLinkOutService(
                                        post.track.source,
                                        musicService,
                                        knownNotOnSpotify = post.track.notOnSpotify,
                                    )
                                    if (displayed == fm.corus.android.data.model.MusicService.SPOTIFY) {
                                        viewModel.analyticsService.logSpotifyLinkTapped(post.track.id)
                                        scope.launch {
                                            val url = viewModel.resolveSpotifyFromAppleTrack(post.track)
                                            if (!url.isNullOrBlank()) {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                            }
                                        }
                                    } else {
                                        viewModel.analyticsService.logMusicServiceLinkTapped(
                                            fm.corus.android.data.model.MusicService.APPLE_MUSIC.value, post.track.id
                                        )
                                        val url = post.track.appleMusicURL
                                        if (!url.isNullOrBlank()) {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                        }
                                    }
                                } else if (musicService == fm.corus.android.data.model.MusicService.SPOTIFY) {
                                    viewModel.analyticsService.logSpotifyLinkTapped(post.track.id)
                                    val uri = post.track.spotifyURI
                                    val webUrl = post.track.spotifyWebURL
                                    try {
                                        if (!uri.isNullOrBlank()) {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri)))
                                        } else if (!webUrl.isNullOrBlank()) {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)))
                                        }
                                    } catch (_: Exception) {
                                        if (!webUrl.isNullOrBlank()) {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)))
                                        }
                                    }
                                } else {
                                    // Apple Music / TIDAL / Deezer preference on a
                                    // Spotify-source post: resolve that service's
                                    // catalog URL via the backend (network, cached),
                                    // then open. Mirrors iOS openInMusicService.
                                    viewModel.analyticsService.logMusicServiceLinkTapped(musicService.value, post.track.id)
                                    scope.launch {
                                        val url = viewModel.resolveServiceLinkUrl(post.track)
                                        if (!url.isNullOrBlank()) {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                        }
                                    }
                                }
                            },
                            musicService = musicService,
                            onMentionTap = { username -> onNavigateToUserByUsername(username) },
                            onRepostedFromUserTap = { userId, username ->
                                if (userId != null) onNavigateToUserById(userId)
                                else onNavigateToUserByUsername(username)
                            },
                            onCommentUserTap = { user -> onNavigateToUserById(user.id) },
                            onHashtagTap = { hashtag ->
                                viewModel.analyticsService.logTrendingHashtagTapped(hashtag)
                                onNavigateToHashtag(hashtag)
                            },
                            onSongCountTap = {
                                if (post.isMovie) {
                                    onNavigateToFilm(post.movieId ?: "")
                                } else {
                                    onNavigateToSongFromPost(post.track, post.id)
                                }
                            },
                            onVoiceNotePlayed = { viewModel.analyticsService.logVoiceNotePlayed() },
                            backCoverFlipState = backCoverStateFor(post.id),
                            showsTapHint = isSelected &&
                                post.id == albumArtHintTargetPostId(pagePosts) &&
                                isNewAccount && !hasTappedAlbumArt,
                            onAlbumArtTap = { viewModel.markAlbumArtTapped() },
                            isTrendingFeed = pageMode == "trending" || pageMode == "newReleases",
                            isFollowingAuthor = followingUserIds.contains(post.user.id),
                            isFollowingKnown = followingLoaded,
                            onFollowAuthor = { viewModel.followAuthor(post.user.id) },
                            onSubtitleTap = fm.corus.android.ui.components.postSubtitleTap(
                                context = context,
                                post = post,
                                onNavigateToArtist = onNavigateToArtist,
                                onNavigateToDirector = onNavigateToDirector,
                                scope = scope,
                                resolveArtistId = viewModel::resolveArtistIdForTrack,
                                onArtistNotFound = { ToastManager.show(subtitleArtistNotFound) },
                                onResolvingChange = { isResolvingSubtitle = it },
                            ),
                        )
                        HorizontalDivider(color = CorusColors.Divider)
                    }

                    if (isSelected && isLoading && pagePosts.isNotEmpty()) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(CorusSpacing.lg),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    color = CorusColors.Accent,
                                    strokeWidth = 2.dp,
                                )
                            }
                        }
                    }

                    // Taste Matches reached the end: this feed is finite (only
                    // people you share an artist/director with), so nudge to post
                    // more instead of the generic invite footer.
                    if (isSelected && pageMode == "tasteMatches" && !hasMore && !isLoading && pagePosts.isNotEmpty()) {
                        item {
                            TasteMatchesEndOfFeed(onPost = onNavigateToCompose)
                        }
                    }
                }
            }
        }
        }
    }

    fun refreshFeed() {
        haptics.impact(HapticManager.ImpactStyle.LIGHT)
        viewModel.loadFeed(refresh = true, explicitRefresh = true)
    }

    @Composable
    fun FeedPullBox(
        includeHeader: Boolean,
        topPad: Boolean,
        chromeTop: Dp,
        pageMode: String,
    ) {
        val isSelected = pageMode == feedMode
        val pagePullState = rememberPullToRefreshState()
        PullToRefreshBox(
            isRefreshing = isSelected && isRefreshing,
            onRefresh = { if (isSelected) refreshFeed() },
            state = pagePullState,
            modifier = Modifier.fillMaxSize().then(
                if (!feedModeTabsVisible) frost.hazeSourceModifier() else Modifier
            ).then(
                if (!feedModeTabsVisible) Modifier.contentHazeSource() else Modifier
            ),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pagePullState,
                    isRefreshing = isSelected && isRefreshing,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(
                            top = when {
                                chromeTop > 0.dp -> chromeTop
                                topPad && immersive -> frost.statusBarPadding
                                else -> 0.dp
                            },
                        ),
                )
            },
        ) {
            FeedPageStates(
                includeHeader = includeHeader,
                chromeTop = chromeTop,
                pageMode = pageMode,
            )
        }
    }

    Box(modifier = frost.scaffoldModifier) {
    if (feedModeTabsVisible) {
        // Overlay chrome on the pager like iOS so hide/reveal does not
        // resize the list (that locked the header collapsed).
        val chromeTop = with(LocalDensity.current) {
            chromeCollapse.contentPadPx(
                unmeasuredEstimatePx = (frost.statusBarPadding + 74.dp).toPx(),
            ).toDp()
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(frost.hazeSourceModifier())
                .contentHazeSource()
                .nestedScroll(chromeScrollConnection),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
            ) { page ->
                val tab = tabBarModes.getOrNull(page) ?: return@HorizontalPager
                val pageMode = if (newTabEnabled && tab == "following") firstTabMode else tab
                // Same composition for peek and settle. Swapping a neighbor
                // preview for the live feed remounted PostCards and faded
                // album art in again after a swipe that already looked right.
                FeedPullBox(
                    includeHeader = false,
                    topPad = false,
                    chromeTop = chromeTop,
                    pageMode = pageMode,
                )
            }
            FeedCollapsingChrome(
                collapse = chromeCollapse,
                topInset = frost.statusBarPadding,
            ) {
                header()
                Spacer(Modifier.height(CorusSpacing.xxs))
                FeedModeTabBar(
                    modes = tabBarModes,
                    selected = selectedTabMode,
                    pagerOffset = pagerOffset,
                    prototypeEnabled = prototypeEnabled,
                    tuningMode = prototypeState.mode,
                    onTune = {
                        haptics.impact(HapticManager.ImpactStyle.LIGHT)
                        chromeCollapse.reveal()
                        viewModel.setFeedMode("tasteMatches")
                        showForYouTuning = true
                    },
                    followingMode = if (newTabEnabled) firstTabMode else "following",
                    showsFollowingChoices = followingChoicesAvailable,
                    onPickFollowingMode = { mode ->
                        haptics.impact(HapticManager.ImpactStyle.LIGHT)
                        chromeCollapse.reveal()
                        viewModel.setFeedMode(mode)
                    },
                    onSelect = { tab ->
                        val mode = if (newTabEnabled && tab == "following") firstTabMode else tab
                        haptics.impact(HapticManager.ImpactStyle.LIGHT)
                        chromeCollapse.reveal()
                        if (mode == feedMode) {
                            scope.launch { listState.animateScrollToItem(0) }
                        } else {
                            val index = tabBarModes.indexOf(FeedNewTabPolicy.pageMode(mode, newTabEnabled))
                            if (index >= 0) {
                                scope.launch {
                                    pagerState.animateScrollToPage(
                                        index,
                                        animationSpec = tween(durationMillis = 180),
                                    )
                                }
                            }
                            viewModel.setFeedMode(mode)
                        }
                    },
                )

            }
        }
    } else {
        FeedPullBox(includeHeader = true, topPad = true, chromeTop = 0.dp, pageMode = feedMode)
    }
    if (immersive) {
        FrostedStatusStrip(
            hazeState = frost.hazeState,
            topInset = frost.statusBarPadding,
        )
    }
    }

    fm.corus.android.ui.components.DestinationResolvingHud(isResolvingSubtitle)

    PostMenuSheets(
        menuPost = menuPost,
        sharePost = sharePost,
        giftPost = giftPost,
        editCaptionPost = editCaptionPost,
        deleteConfirmPost = showDeleteConfirm,
        onMenuPostChange = { menuPost = it },
        onSharePostChange = { sharePost = it },
        onGiftPostChange = { giftPost = it },
        onEditCaptionPostChange = { editCaptionPost = it },
        onDeleteConfirmPostChange = { showDeleteConfirm = it },
        actions = viewModel,
        musicService = musicService,
        backCoverStateFor = ::backCoverStateFor,
        onNavigateToSong = onNavigateToSong,
        onNavigateToSongFromPost = onNavigateToSongFromPost,
        onNavigateToFilm = onNavigateToFilm,
        onRepost = onRepost,
        artistPagesEnabled = onNavigateToArtist != null,
        onNavigateToArtist = onNavigateToArtist,
        onNavigateToAlbum = onNavigateToAlbum,
        onNavigateToDirector = onNavigateToDirector,
        onAddToQueue = { post ->
            viewModel.nowPlayingManager.addToUserQueue(post.toQueuedTrack())
        },
    )

    // ── Film Info Sheet ──
    filmInfoPost?.let { post ->
        FilmInfoSheet(
            post = post,
            onDismiss = { filmInfoPost = null },
            fetchMovieDetails = { movieId -> viewModel.fetchMovieDetails(movieId) },
        )
    }

    if (showEnergyFilter && showEnergyIntroduction) {
        fm.corus.android.ui.components.CorusPromptOverlay(
            visible = true,
            title = stringResource(fm.corus.android.localization.CorusStrings.feed_energy_intro_title),
            message = stringResource(fm.corus.android.localization.CorusStrings.feed_energy_intro_message),
            onDismiss = { viewModel.dismissEnergyIntroduction() },
            buttons = listOf(fm.corus.android.ui.components.CorusPromptButton(
                label = stringResource(fm.corus.android.localization.CorusStrings.feed_energy_got_it),
                onClick = { viewModel.dismissEnergyIntroduction() },
            )),
        )
    }

    val canPresentPreviewEnded = usesForYouPrototype && isAtRoot &&
        lifecycleState.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED) &&
        prototypeState.needsPreviewEndedNotice && !hasFullAccess && !showForYouPreviewEnded &&
        !showForYouTuning && !showClubOffer && !showEnergyIntroduction &&
        sharePost == null && giftPost == null && menuPost == null
    LaunchedEffect(prototypeState.uid, canPresentPreviewEnded) {
        val uid = prototypeState.uid
        if (canPresentPreviewEnded && uid != null) {
            viewModel.awaitClubOfferings()
            try {
                val claimed = viewModel.forYouPrototype.claimPreviewEndedNotice(uid)
                kotlinx.coroutines.currentCoroutineContext().ensureActive()
                if (viewModel.forYouPrototype.state.value.uid == uid) {
                    viewModel.forYouPrototype.markPreviewEndedNoticeHandled()
                    if (claimed && !viewModel.hasFullAccess.value) showForYouPreviewEnded = true
                }
            } catch (error: kotlinx.coroutines.CancellationException) { throw error }
            catch (_: Exception) { /* Retry on next foreground or Your Mix visit. */ }
        }
    }
    if (showForYouPreviewEnded && prototypeEnabled) {
        ForYouPreviewEndedSheet(hasClubIntroTrial = hasClubIntroTrial,
            onDismiss = { showForYouPreviewEnded = false },
            onClub = { viewModel.onStayClosePaywallRequested(viewModel.forYouPrototype.previewEndedReturnMode()) },
            onTrack = { viewModel.analyticsService.logEvent(it.name, it.params) })
    }

    LaunchedEffect(prototypeState.uid, usesForYouPrototype, isAtRoot, showClubOffer, showEnergyIntroduction, sharePost, giftPost, menuPost, showForYouPreviewEnded, prototypeState.needsPreviewEndedNotice) {
        if (usesForYouPrototype && isAtRoot && !showClubOffer && !showEnergyIntroduction &&
            !showForYouPreviewEnded && !prototypeState.needsPreviewEndedNotice &&
            sharePost == null && giftPost == null && menuPost == null &&
            viewModel.forYouPrototype.needsIntroduction) {
            showForYouTuning = true
        }
    }
    if (showForYouTuning && prototypeEnabled) {
        LaunchedEffect(prototypeState.uid) {
            viewModel.forYouPrototype.markIntroductionShown()
            viewModel.forYouPrototype.refreshStayCloseProgress()
            viewModel.awaitClubOfferings()
        }
        ForYouTuningSheet(
            current = prototypeState.mode, defaultMode = prototypeState.defaultMode,
            onApply = { viewModel.applyForYouTuning(it); chromeCollapse.reveal() },
            onDismiss = { showForYouTuning = false },
            progress = prototypeState.stayCloseProgress,
            hasClubIntroTrial = hasClubIntroTrial,
            onClub = { choice -> viewModel.onStayClosePaywallRequested(choice) },
        )
    }

    // ── Spotify Playlist Confirmation ──
    // Surfaces when (a) the user prefers Apple Music (this is a Spotify-only
    // feature) or (b) the feed contains SoundCloud tracks that will be
    // skipped from the Spotify playlist.
    if (showPlaylistAlert) {
        val hasSoundCloud = posts.any { it.isTrack && it.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD }
        fm.corus.android.ui.components.CorusPromptOverlay(
            visible = true,
            title = fm.corus.android.domain.SPOTIFY_PLAYLIST_ALERT_TITLE,
            message = fm.corus.android.domain.spotifyPlaylistAlertMessage(hasSoundCloud),
            iconRes = R.drawable.spotify_logo,
            onDismiss = { showPlaylistAlert = false },
            buttons = listOf(
                fm.corus.android.ui.components.CorusPromptButton(
                    label = "Generate Spotify Playlist",
                    emphasized = true,
                    onClick = { viewModel.generateFeedPlaylist() },
                ),
                fm.corus.android.ui.components.CorusPromptButton(
                    label = "Cancel",
                    onClick = {},
                ),
            ),
        )
    }

    if (showFirstTimePlaylistDialog) {
        val destination = if (musicService == fm.corus.android.data.model.MusicService.TIDAL) "TIDAL" else "Spotify"
        fm.corus.android.ui.components.CorusPromptOverlay(
            visible = true,
            title = stringResource(fm.corus.android.localization.CorusStrings.playlist_first_time_title),
            message = stringResource(R.string.feed_playlist_first_time_body, destination),
            iconRes = fm.corus.android.domain.MusicServiceLinkOut.logoRes(musicService),
            onDismiss = { showFirstTimePlaylistDialog = false },
            buttons = listOf(
                fm.corus.android.ui.components.CorusPromptButton(
                    label = "Export Playlist",
                    emphasized = true,
                    onClick = {
                        viewModel.markFeedPlaylistConfirmed()
                        val hasSoundCloud = posts.any { it.isTrack && it.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD }
                        if (fm.corus.android.domain.shouldShowSpotifyPlaylistAlert(musicService, hasSoundCloud, fm.corus.android.domain.youtubeMusicIntegrationEnabled())) {
                            showPlaylistAlert = true
                        } else {
                            viewModel.generateFeedPlaylist()
                        }
                    },
                ),
                fm.corus.android.ui.components.CorusPromptButton(
                    label = "Cancel",
                    onClick = {},
                ),
            ),
        )
    }

    // ── Club Offer Paywall ──
    if (showClubOffer) {
        val clubSheetState = fm.corus.android.ui.components.rememberGuardedSheetState()
        fm.corus.android.ui.components.CorusModalBottomSheet(
            onDismissRequest = { showClubOffer = false },
            sheetState = clubSheetState,
            dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
        ) {
            CorusSystemBars()
            fm.corus.android.ui.screens.subscription.CymbalClubOfferSheet(
                source = clubOfferSource,
                playlistTrialContext = clubPlaylistTrialContext,
                onDismiss = { showClubOffer = false },
                onPurchaseSuccess = {
                    // Complete the intent that opened this paywall: someone who
                    // tapped Taste Matches (or its in-feed free-trial banner) and
                    // then paid expects to land in that feed with the banner
                    // gone, not back where they were. Other sources keep the
                    // default behavior (stay put).
                    if (clubOfferSource == fm.corus.android.ui.screens.subscription.PaywallSource.STAY_CLOSE ||
                        clubOfferSource == fm.corus.android.ui.screens.subscription.PaywallSource.STAY_CLOSE_BANNER) {
                        viewModel.onStayClosePurchased()
                    }
                    if (clubOfferSource == fm.corus.android.ui.screens.subscription.PaywallSource.TASTE_MATCHES ||
                        clubOfferSource == fm.corus.android.ui.screens.subscription.PaywallSource.TASTE_MATCHES_BANNER
                    ) {
                        viewModel.onTasteMatchesUnlocked()
                    }
                },
            )
        }
    }
}

/**
 * Divider — text — divider header used in the empty feed bot sections.
 * Matches the iOS "or follow some curated music bots" style.
 */
@Composable
private fun DividerSectionHeader(text: String) {
    Row(
        modifier = Modifier.padding(horizontal = CorusSpacing.xxl),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = CorusColors.Divider)
        Text(
            text = text,
            style = CorusFont.caption,
            color = CorusColors.Tertiary,
            modifier = Modifier.padding(horizontal = CorusSpacing.sm),
        )
        HorizontalDivider(modifier = Modifier.weight(1f), color = CorusColors.Divider)
    }
}

/**
 * "corus ▾" — wordmark + chevron that opens a small menu to switch feed modes
 * (Taste Matches / Trending / Following / Favorites). Only the modes whose RC
 * gate is on are shown; when none are enabled the caller renders the plain
 * wordmark instead (so flag-off users see no chevron).
 */
@Composable
private fun FeedTitleWithModeMenu(
    feedMode: String,
    trendingFeedEnabled: Boolean,
    favoritesEnabled: Boolean,
    tasteMatchesAvailable: Boolean,
    feedModeOrder: List<String>,
    onSetFeedMode: (String) -> Unit,
    onSwitcherOpened: () -> Unit = {},
    showHint: Boolean = false,
    favoritesCount: Int = 0,
    favoritesUnlocked: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Feed-switch hint geometry: capture the following-icon's on-screen center so
    // the coachmark's arrow points at the circle while the bubble body stays
    // centered on screen.
    val density = LocalDensity.current
    val configuration = LocalConfiguration.current
    var hintCircleCenterXPx by remember { mutableFloatStateOf(0f) }
    val hintScreenWidthPx = with(density) { configuration.screenWidthDp.dp.toPx() }
    val hintArrowOffset = with(density) { (hintCircleCenterXPx - hintScreenWidthPx / 2f).toDp() }
    Box {
        Row(
            modifier = Modifier.clickable {
                // Opening the switcher is the discovery signal — retires the hint
                // and logs feed_switcher_opened (even when the flag is off).
                onSwitcherOpened()
                expanded = true
            },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.feed_app_title),
                style = CorusFont.appTitle,
                color = CorusColors.Text,
            )
            // Small accent circle with the active mode's icon, so the user
            // always knows which feed they're viewing. Filled icon (white on
            // accent); the dropdown uses the outlined variants.
            Spacer(modifier = Modifier.width(6.dp))
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(CorusColors.Accent)
                    .onGloballyPositioned {
                        hintCircleCenterXPx = it.positionInWindow().x + it.size.width / 2f
                    },
                contentAlignment = Alignment.Center,
            ) {
                // Taste Matches uses the custom two-circle Venn (matching the
                // post action row and the Search header); other modes use their
                // Material icon.
                if (feedMode == "tasteMatches") {
                    VennDiagramIcon(size = 15.dp, color = Color.White, shadedIntersection = true)
                } else {
                    Icon(
                        imageVector = feedModeIcon(feedMode),
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Spacer(modifier = Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Filled.ArrowDropDown,
                contentDescription = null,
                tint = CorusColors.Text.copy(alpha = 0.7f),
            )
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            val activeCheckmark: @Composable () -> Unit = {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = CorusColors.Accent,
                )
            }
            val leadingIcon: @Composable (String) -> Unit = { mode ->
                if (mode == "tasteMatches") {
                    VennDiagramIcon(size = 24.dp, color = CorusColors.Secondary, shadedIntersection = true)
                } else {
                    Icon(
                        imageVector = feedModeIcon(mode, filled = false),
                        contentDescription = null,
                        tint = CorusColors.Secondary,
                    )
                }
            }
            // Order comes from the `feed_mode_order` Remote Config string (see
            // FeedModeOrder); each row still renders only when its availability
            // gate is satisfied. Following has no gate, so it always shows.
            feedModeOrder.forEach { mode ->
                val available = when (mode) {
                    FeedModeOrder.TASTE_MATCHES -> tasteMatchesAvailable
                    FeedModeOrder.TRENDING -> trendingFeedEnabled
                    FeedModeOrder.FOLLOWING -> true
                    FeedModeOrder.FAVORITES ->
                        fm.corus.android.domain.FavoritesTabGate.showsTab(
                            featureEnabled = favoritesEnabled,
                            count = favoritesCount,
                            unlocked = favoritesUnlocked,
                        )
                    else -> false
                }
                if (!available) return@forEach
                val label = feedModeLabel(mode)
                DropdownMenuItem(
                    text = { Text(label) },
                    leadingIcon = { leadingIcon(mode) },
                    trailingIcon = if (feedMode == mode) activeCheckmark else null,
                    onClick = {
                        onSetFeedMode(mode)
                        expanded = false
                    },
                )
            }
        }

        // One-time discovery coachmark, anchored just below the logo (this Box)
        // and centered on it. A Popup so it isn't clipped by the LazyColumn and
        // tracks the logo as the feed scrolls. Only composed while the feed tab
        // is on screen — the windowed Popup would otherwise float over Search /
        // Profile. Visibility itself stays true until the user taps the bubble
        // or the switcher, matching iOS.
        val feedTabSelected = LocalContainingTabSelected.current
        if (showHint && feedTabSelected) {
            FeedSwitchHintPopup(
                onDismiss = {
                    // Same path as a logo tap, matching iOS: retire the hint
                    // then present the picker after the hint Popup tears down
                    // so the menu isn't immediately dismissed.
                    onSwitcherOpened()
                    scope.launch {
                        yield()
                        expanded = true
                    }
                },
                arrowOffset = hintArrowOffset,
            )
        }
    }
}

@Composable
private fun FeedSwitchHintPopup(onDismiss: () -> Unit, arrowOffset: Dp) {
    val positionProvider = remember {
        object : PopupPositionProvider {
            override fun calculatePosition(
                anchorBounds: IntRect,
                windowSize: IntSize,
                layoutDirection: LayoutDirection,
                popupContentSize: IntSize,
            ): IntOffset {
                // Center the bubble body horizontally on screen (not on the
                // anchor); the arrow inside the bubble is shifted to point at the
                // following-icon. Y sits just below the switcher row.
                val x = (windowSize.width - popupContentSize.width) / 2
                val y = anchorBounds.bottom
                return IntOffset(x, y)
            }
        }
    }
    Popup(
        popupPositionProvider = positionProvider,
        // Scroll, tab switches, and taps elsewhere must not retire the hint.
        // Only a bubble tap (onDismiss) or a switcher tap retires it.
        onDismissRequest = {},
        properties = PopupProperties(
            focusable = false,
            dismissOnBackPress = false,
            dismissOnClickOutside = false,
        ),
    ) {
        FeedSwitchHintBubble(onDismiss = onDismiss, arrowOffset = arrowOffset)
    }
}

/**
 * The one-time discovery coachmark bubble that sits under the Corus logo (the
 * feed-mode switcher), teaching users the logo is tappable to switch feeds. The
 * whole bubble is the dismiss target — there's no separate close control.
 * Mirrors the web coachmark: accent fill, centered title + subtitle, an up-arrow
 * pointing at the logo, soft fade-in.
 */
@Composable
private fun FeedSwitchHintBubble(onDismiss: () -> Unit, arrowOffset: Dp = 0.dp) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "feedSwitchHintAlpha",
    )
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .graphicsLayer { this.alpha = alpha }
            .padding(top = 2.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) { onDismiss() },
    ) {
        Box(
            modifier = Modifier
                .offset(x = arrowOffset)
                .size(width = 16.dp, height = 8.dp)
                .background(CorusColors.Accent, FeedSwitchHintArrowShape),
        )
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(16.dp))
                .background(CorusColors.Accent)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.feed_switch_hint_title),
                style = CorusFont.body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.feed_switch_hint_body),
                style = CorusFont.body.copy(fontSize = 13.sp),
                color = Color.White.copy(alpha = 0.85f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** Small upward-pointing triangle for the hint bubble's tip. */
private val FeedSwitchHintArrowShape = GenericShape { size, _ ->
    moveTo(size.width / 2f, 0f)
    lineTo(0f, size.height)
    lineTo(size.width, size.height)
    close()
}

/**
 * Icon representing a feed mode (mirrors iOS / Web): Trending → trend line,
 * Following → people, Favorites → filled star. Taste Matches is special-cased
 * to the custom two-circle [VennDiagramIcon] at the call sites. Used for the
 * header accent pill and the mode-switcher menu rows.
 */
private fun feedModeIcon(mode: String, filled: Boolean = true): ImageVector = when (mode) {
    "trending" -> if (filled) Icons.Filled.TrendingUp else Icons.Outlined.TrendingUp
    "tasteMatches" -> if (filled) Icons.Filled.AutoAwesome else Icons.Outlined.AutoAwesome
    "favorites" -> if (filled) Icons.Filled.Star else Icons.Outlined.Star
    else -> if (filled) Icons.Filled.People else Icons.Outlined.People
}

/**
 * Cold-start screen for the premium Taste Matches feed: album-art seed slots
 * show progress (each filled slot is the cover of a post you've made — songs
 * AND films), the slot you're on pulses to invite the next post, and the
 * subtitle explains the payoff. Mirrors iOS / web. Posting fills the next slot
 * optimistically; the third hands off to the loading feed (handled in the VM).
 */
@Composable
private fun TasteMatchesColdStart(
    postCount: Int,
    threshold: Int,
    seedArt: List<String>,
    seedCount: Int,
    onShown: () -> Unit,
    onPost: () -> Unit,
) {
    // Fire once when the cold-start first appears (funnel: selection → shown).
    LaunchedEffect(Unit) { onShown() }
    val base = postCount.coerceIn(0, threshold)
    val filled = (base + seedCount).coerceIn(base, threshold)

    // Medium haptic each time a slot fills (skip first composition) — mirrors
    // iOS HapticManager.impact(.medium) on the seed-post handoff.
    val haptics = LocalHapticManager.current
    var prevFilled by remember { mutableIntStateOf(filled) }
    LaunchedEffect(filled) {
        if (filled > prevFilled) haptics.impact(HapticManager.ImpactStyle.MEDIUM)
        prevFilled = filled
    }

    // Active slot pulses BOTH opacity (0.5↔1.0) and scale (0.9↔1.08), 1.1s
    // ease-in-out, autoreversing — iOS parity (the old build only pulsed alpha).
    val infinite = rememberInfiniteTransition(label = "seedPulse")
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.5f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "seedPulseAlpha",
    )
    val pulseScale by infinite.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "seedPulseScale",
    )
    val slotShape = RoundedCornerShape(16.dp)

    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        for (i in 0 until threshold) {
            val art = seedArt.getOrNull(i)
            val isFilled = i < filled
            val isActive = i == filled
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(slotShape)
                    .then(
                        when {
                            isFilled && art != null -> Modifier
                            isFilled -> Modifier.background(CorusColors.Accent)
                            isActive -> Modifier
                                .background(CorusColors.Accent.copy(alpha = 0.10f))
                                .dashedBorder(CorusColors.Accent, 16.dp)
                            else -> Modifier.dashedBorder(CorusColors.Tertiary.copy(alpha = 0.45f), 16.dp)
                        }
                    )
                    // Open slots (active / empty) shortcut to the composer.
                    .then(if (!isFilled) Modifier.clickable { onPost() } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isFilled && art != null -> {
                        // Spring entrance: scale 0.7→1.0 + fade in. Mirrors iOS
                        // .spring(response: 0.45, dampingFraction: 0.7).
                        var shown by remember(art) { mutableStateOf(false) }
                        val enter by animateFloatAsState(
                            targetValue = if (shown) 1f else 0f,
                            animationSpec = spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessLow),
                            label = "seedArtEnter",
                        )
                        LaunchedEffect(art) { shown = true }
                        AsyncImage(
                            model = art,
                            contentDescription = null,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer {
                                    val s = 0.7f + 0.3f * enter
                                    scaleX = s
                                    scaleY = s
                                    alpha = enter
                                },
                            contentScale = ContentScale.Crop,
                        )
                    }
                    isActive -> VennDiagramIcon(
                        size = 28.dp,
                        color = CorusColors.Accent.copy(alpha = pulseAlpha),
                        shadedIntersection = true,
                        modifier = Modifier
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                            },
                    )
                    !isFilled -> Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        tint = CorusColors.Tertiary,
                        modifier = Modifier.size(24.dp),
                    )
                }
            }
        }
    }
    Spacer(modifier = Modifier.height(CorusSpacing.md))
    // Animated count roll mirrors iOS .contentTransition(.numericText()).
    AnimatedContent(
        targetState = filled,
        transitionSpec = {
            (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 2 }) togetherWith
                (fadeOut(tween(300)) + slideOutVertically(tween(300)) { -it / 2 })
        },
        label = "seedProgress",
    ) { value ->
        Text(
            text = stringResource(R.string.feed_taste_matches_coldstart_progress, threshold - value),
            style = CorusFont.caption,
            color = CorusColors.Tertiary,
        )
    }
    Spacer(modifier = Modifier.height(CorusSpacing.xxl))
    // Eyebrow naming the feature (reuses the already-translated label).
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        VennDiagramIcon(
            size = 15.dp,
            color = CorusColors.Accent,
            shadedIntersection = true,
        )
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.search_section_taste_matches),
            style = CorusFont.sectionHeader,
            color = CorusColors.Accent,
        )
    }
    Spacer(modifier = Modifier.height(CorusSpacing.xs))
    Text(
        text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_coldstart_title),
        style = CorusFont.songTitleLarge,
        color = CorusColors.Text,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = CorusSpacing.xxxl),
    )
    Spacer(modifier = Modifier.height(CorusSpacing.sm))
    Text(
        text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_coldstart_body),
        style = CorusFont.body,
        color = CorusColors.Secondary,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = CorusSpacing.xxxl),
    )
    Spacer(modifier = Modifier.height(CorusSpacing.xl))
    Button(
        onClick = onPost,
        colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
        shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
    ) {
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_coldstart_cta),
            style = CorusFont.button,
            color = Color.White,
        )
    }
}

/**
 * End-of-feed footer for Taste Matches: this feed is finite (only people you
 * share an artist/director with), so reaching the bottom is a natural nudge to
 * post more, which grows your matches. Replaces the generic invite footer here.
 */
@Composable
private fun TasteMatchesEndOfFeed(onPost: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.xl, vertical = CorusSpacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_end_more),
            style = CorusFont.bodyMedium,
            color = CorusColors.Secondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.lg))
        Button(
            onClick = onPost,
            colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
            shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
        ) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_coldstart_cta),
                style = CorusFont.button,
                color = Color.White,
            )
        }
    }
}

/**
 * Neutral Taste Matches empty: a Club member / tester whose cohort has nothing
 * to show right now (server gated:"unavailable"). Branded, NOT the generic
 * invite grid. Mirrors iOS tasteMatchesNeutralEmptyState.
 */
@Composable
private fun TasteMatchesNeutralEmpty() {
    Spacer(modifier = Modifier.height(60.dp))
    VennDiagramIcon(
        size = 40.dp,
        color = CorusColors.Tertiary,
        shadedIntersection = true,
    )
    Spacer(modifier = Modifier.height(CorusSpacing.md))
    Text(
        text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_unavailable_title),
        style = CorusFont.bodyMedium,
        color = CorusColors.Secondary,
        textAlign = TextAlign.Center,
    )
    Spacer(modifier = Modifier.height(CorusSpacing.xs))
    Text(
        text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_unavailable_body_6146aa2a),
        style = CorusFont.caption,
        color = CorusColors.Tertiary,
        textAlign = TextAlign.Center,
        modifier = Modifier.padding(horizontal = CorusSpacing.xl),
    )
    Spacer(modifier = Modifier.height(CorusSpacing.xxl))
}

/**
 * "No matches yet": posted enough to clear the cold-start gate, but no shared
 * artist/director with anyone yet (gated:"noMatchesYet"). Unlike the neutral
 * empty, this is actionable — keep posting and your matches fill in. Same
 * branded lock layout as [FavoritesEmptyState] / [TasteMatchesPaywallState]
 * so the empties sit at the same height. Mirrors iOS TasteMatchesNoMatchesYetState.
 */
@Composable
private fun TasteMatchesNoMatchesYet(onPost: () -> Unit) {
    val appeared = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appeared.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }

    Spacer(modifier = Modifier.height(160.dp))
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.xxxl)
            .graphicsLayer { alpha = appeared.value; translationY = (1f - appeared.value) * 8f },
    ) {
        VennDiagramIcon(
            size = 40.dp,
            color = CorusColors.Accent,
            shadedIntersection = true,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.search_section_taste_matches).uppercase(),
            style = CorusFont.sectionHeader.copy(letterSpacing = 0.8.sp),
            color = CorusColors.Accent,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.xs))
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_no_matches_title),
            style = CorusFont.songTitleLarge.copy(fontSize = 21.sp),
            color = CorusColors.Text,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_no_matches_body),
            style = CorusFont.body.copy(fontSize = 16.sp),
            color = CorusColors.Secondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.xl))
        Button(
            onClick = onPost,
            colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
            shape = CircleShape,
            contentPadding = PaddingValues(
                horizontal = CorusSpacing.xxl,
                vertical = CorusSpacing.md,
            ),
        ) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_coldstart_cta),
                style = CorusFont.button.copy(fontSize = 17.sp),
                color = Color.White,
            )
        }
    }
}

/**
 * Shows the same preview copy before and during the timed trial.
 * Tapping opens the Club paywall; the server handles trial expiry.
 */
@Composable
private fun TasteMatchesTrialBanner(onClick: () -> Unit, previewMode: fm.corus.android.domain.ForYouTuningMode? = null) {
    val modeTitle = previewMode?.let { stringResource(it.titleResource) }
    val text = if (modeTitle != null) stringResource(fm.corus.android.localization.CorusStrings.for_you_trial_preview, modeTitle) else stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_trial_banner_preview)
    // Full-bleed square strip (no rounded corners) — matches iOS/web.
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(CorusColors.Accent)
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalArrangement = Arrangement.spacedBy(CorusSpacing.xs),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.xs),
        ) {
            VennDiagramIcon(size = 14.dp, color = Color.White, shadedIntersection = true)
            Text(text = text, style = CorusFont.captionMedium, color = Color.White)
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.xs),
        ) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.settings_row_join_club),
                style = CorusFont.captionMedium.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}

/**
 * Unfiltered Favorites empty. Same layout as [TasteMatchesPaywallState]
 * (eyebrow + headline + body + pill) so the two feed locks feel like a pair.
 */
@Composable
private fun FavoritesEmptyState(onBackToFollowing: () -> Unit) {
    val appeared = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        appeared.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }

    Spacer(modifier = Modifier.height(160.dp))
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.xxxl)
            .graphicsLayer { alpha = appeared.value; translationY = (1f - appeared.value) * 8f },
    ) {
        Box(
            modifier = Modifier.size(40.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Outlined.Star,
                contentDescription = null,
                tint = CorusColors.Accent,
                modifier = Modifier.size(34.dp),
            )
        }
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_favorites_eyebrow).uppercase(),
            style = CorusFont.sectionHeader.copy(letterSpacing = 0.8.sp),
            color = CorusColors.Accent,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.xs))
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_favorites_title),
            style = CorusFont.songTitleLarge.copy(fontSize = 21.sp),
            color = CorusColors.Text,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_favorites_subtitle),
            style = CorusFont.body.copy(fontSize = 16.sp),
            color = CorusColors.Secondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.xl))
        Button(
            onClick = onBackToFollowing,
            colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
            shape = CircleShape,
            contentPadding = PaddingValues(
                horizontal = CorusSpacing.xxl,
                vertical = CorusSpacing.md,
            ),
        ) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_favorites_button),
                style = CorusFont.button.copy(fontSize = 17.sp),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun TasteMatchesLockedFeedPeek(post: fm.corus.android.data.model.CymbalPost) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md),
    ) {
        Text(
            text = post.user.username,
            style = CorusFont.username,
            color = CorusColors.Text,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        AsyncImage(
            model = post.displayImageLargeURL ?: post.displayImageURL,
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(CorusSpacing.cornerRadiusLarge)),
            contentScale = ContentScale.Crop,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        Text(
            text = post.displayTitle,
            style = CorusFont.songTitle,
            color = CorusColors.Text,
        )
        Text(
            text = post.displaySubtitle,
            style = CorusFont.artistName,
            color = CorusColors.Secondary,
        )
    }
}

/**
 * Expired-trial / gated:"paywall" lock. Mirrors iOS TasteMatchesExpiredTrialView.
 */
@Composable
private fun TasteMatchesPaywallState(
    trialDuration: String?,
    overFeedPreview: Boolean = false,
    onAwaitOfferings: suspend () -> Unit,
    onShown: () -> Unit,
    onSubscribe: () -> Unit,
) {
    val hasClubIntroTrial = trialDuration != null
    val appeared = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        onAwaitOfferings()
        onShown()
        appeared.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
    }

    Spacer(modifier = Modifier.height(if (overFeedPreview) 120.dp else 160.dp))
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.xxxl)
            .graphicsLayer { alpha = appeared.value; translationY = (1f - appeared.value) * 8f },
    ) {
        VennDiagramIcon(
            size = 40.dp,
            color = CorusColors.Accent,
            shadedIntersection = true,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.search_section_taste_matches).uppercase(),
            style = CorusFont.sectionHeader.copy(letterSpacing = 0.8.sp),
            color = CorusColors.Accent,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.xs))
        Text(
            text = stringResource(
                if (hasClubIntroTrial) fm.corus.android.localization.CorusStrings.feed_taste_matches_paywall_trial_title
                else fm.corus.android.localization.CorusStrings.feed_taste_matches_paywall_title,
            ),
            style = CorusFont.songTitleLarge.copy(fontSize = 21.sp),
            color = CorusColors.Text,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        Text(
            text = if (trialDuration != null) {
                stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_paywall_trial_body_format, trialDuration)
            } else {
                stringResource(fm.corus.android.localization.CorusStrings.feed_taste_matches_paywall_body)
            },
            style = CorusFont.body.copy(fontSize = 16.sp),
            color = CorusColors.Secondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.xl))
        Button(
            onClick = onSubscribe,
            colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
            shape = CircleShape,
            contentPadding = PaddingValues(
                horizontal = CorusSpacing.xxl,
                vertical = CorusSpacing.md,
            ),
        ) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.taste_discovery_cta),
                style = CorusFont.button.copy(fontSize = 17.sp),
                color = Color.White,
            )
        }
    }
}

/**
 * A dashed rounded-rect border (2dp stroke, 6/5 dash). Compose has no
 * first-class dashed border, so we stroke it in drawBehind, inset by half the
 * stroke so the rounded clip doesn't shave it. Mirrors the iOS seed-slot
 * StrokeStyle(lineWidth: 2, dash: [6, 5]).
 */
private fun Modifier.dashedBorder(color: Color, cornerRadius: Dp, strokeWidth: Dp = 2.dp): Modifier =
    this.drawBehind {
        val stroke = strokeWidth.toPx()
        val r = cornerRadius.toPx()
        drawRoundRect(
            color = color,
            topLeft = Offset(stroke / 2f, stroke / 2f),
            size = Size(size.width - stroke, size.height - stroke),
            cornerRadius = CornerRadius(r, r),
            style = Stroke(
                width = stroke,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 5.dp.toPx()), 0f),
            ),
        )
    }

@Composable
internal fun FeedDecadeEmptyState(decade: Int, onShowAllDecades: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(60.dp))
        Icon(
            imageVector = Icons.Filled.History,
            contentDescription = null,
            tint = CorusColors.Tertiary,
            modifier = Modifier.size(36.dp),
        )
        Spacer(modifier = Modifier.height(CorusSpacing.md))
        Text(
            text = stringResource(R.string.feed_empty_decade_title, FeedDecade.label(decade)),
            style = CorusFont.songTitle,
            color = CorusColors.Secondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.xs))
        Text(
            text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_decade_subtitle),
            style = CorusFont.body,
            color = CorusColors.Tertiary,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = CorusSpacing.xl),
        )
        Spacer(modifier = Modifier.height(CorusSpacing.lg))
        Button(
            onClick = onShowAllDecades,
            colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
            shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
        ) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.feed_empty_decade_show_all),
                style = CorusFont.button,
                color = CorusColors.Background,
            )
        }
        Spacer(modifier = Modifier.height(CorusSpacing.xxl))
    }
}

/**
 * Feed top bar — centered "corus" logo, filter menu on the left,
 * playlist button on the right. Rendered as the first item of the
 * scrolling list so it scrolls away with content (matching iOS).
 */
@Composable
internal fun FeedHeader(
    showPlaylistButton: Boolean,
    playlistReady: Boolean = true,
    isGeneratingPlaylist: Boolean,
    feedFilter: FeedFilter,
    showNewReleaseFilters: Boolean = true,
    filterMenuExpanded: Boolean,
    onFilterMenuExpandedChange: (Boolean) -> Unit,
    onSetFilter: (FeedFilter) -> Unit,
    onGeneratePlaylist: () -> Unit,
    showDecadeFilter: Boolean = false,
    feedDecade: Int? = null,
    onSetDecade: (Int?) -> Unit = {},
    showEnergyFilter: Boolean = false,
    feedEnergy: FeedEnergy? = null,
    onSetEnergy: (FeedEnergy?) -> Unit = {},
    trendingFeedEnabled: Boolean = false,
    favoritesEnabled: Boolean = false,
    favoritesCount: Int = 0,
    favoritesUnlocked: Boolean = false,
    tasteMatchesAvailable: Boolean = false,
    feedModeOrder: List<String> = FeedModeOrder.DEFAULT,
    feedMode: String = "following",
    onSetFeedMode: (String) -> Unit = {},
    onSwitcherOpened: () -> Unit = {},
    showFeedSwitchHint: Boolean = false,
    tabsVisible: Boolean = false,
    onComposePlus: () -> Unit = {},
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = CorusSpacing.headerTitleRowTop)
            .height(CorusSpacing.headerTitleRowHeight),
        contentAlignment = Alignment.Center,
    ) {
        if (tabsVisible) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.feed_app_title),
                style = CorusFont.appTitle,
                color = CorusColors.Text,
            )
        } else if (trendingFeedEnabled || tasteMatchesAvailable ||
            fm.corus.android.domain.FavoritesTabGate.showsTab(
                featureEnabled = favoritesEnabled,
                count = favoritesCount,
                unlocked = favoritesUnlocked,
            )
        ) {
            FeedTitleWithModeMenu(
                feedMode = feedMode,
                trendingFeedEnabled = trendingFeedEnabled,
                favoritesEnabled = favoritesEnabled,
                tasteMatchesAvailable = tasteMatchesAvailable,
                favoritesCount = favoritesCount,
                favoritesUnlocked = favoritesUnlocked,
                feedModeOrder = feedModeOrder,
                onSetFeedMode = onSetFeedMode,
                onSwitcherOpened = onSwitcherOpened,
                showHint = showFeedSwitchHint,
            )
        } else {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.feed_app_title),
                style = CorusFont.appTitle,
                color = CorusColors.Text,
            )
        }

        Box(
            modifier = if (tabsVisible) Modifier.matchParentSize() else Modifier.fillMaxWidth(),
        ) {
        LiveCreateButton(
            onDefault = onComposePlus,
            modifier = Modifier.align(Alignment.CenterStart),
        )

        Row(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = CorusSpacing.lg),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.xs),
        ) {
            if (showPlaylistButton) {
                val playlistAlpha by animateFloatAsState(
                    targetValue = if (playlistReady) 1f else 0.4f,
                    animationSpec = tween(durationMillis = 200),
                    label = "playlistDim",
                )
                Box(
                    modifier = Modifier
                        .size(CorusSpacing.composePlusSide)
                        .graphicsLayer { alpha = playlistAlpha }
                        .clickable(
                            enabled = !isGeneratingPlaylist && playlistReady,
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onGeneratePlaylist,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isGeneratingPlaylist) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(CorusSpacing.feedPlaylistIcon),
                            color = CorusColors.Secondary,
                            strokeWidth = 2.dp,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.QueueMusic,
                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.feed_cd_generate_playlist),
                            tint = CorusColors.Secondary,
                            modifier = Modifier.size(CorusSpacing.feedPlaylistIcon),
                        )
                    }
                }
            }
            Box {
                var decadeDrillIn by remember { mutableStateOf(false) }
                var energyDrillIn by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .size(CorusSpacing.composePlusSide)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {
                                decadeDrillIn = false
                                energyDrillIn = false
                                onFilterMenuExpandedChange(true)
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    if (feedDecade != null) {
                        Text(
                            text = FeedDecade.label(feedDecade),
                            style = CorusFont.button,
                            color = CorusColors.Accent,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.FilterList,
                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.feed_cd_filter),
                            tint = if (!feedFilter.isAll) CorusColors.Accent else CorusColors.Secondary,
                            modifier = Modifier.size(
                                if (feedFilter.isAll) CorusSpacing.feedFilterIcon
                                else CorusSpacing.feedFilterIcon + 3.dp,
                            ),
                        )
                    }
                }
                DropdownMenu(
                    expanded = filterMenuExpanded,
                    onDismissRequest = { onFilterMenuExpandedChange(false) },
                ) {
                    val activeCheckmark: @Composable () -> Unit = {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.gift_selected),
                            tint = CorusColors.Accent,
                        )
                    }
                    val decadeName = stringResource(fm.corus.android.localization.CorusStrings.feed_filter_decade)
                    val decadeGroupLabel =
                        if (feedDecade == null) decadeName
                        else "$decadeName · ${FeedDecade.label(feedDecade)}"
                    if (energyDrillIn && showEnergyFilter) {
                        DropdownMenuItem(text = { Text(stringResource(fm.corus.android.localization.CorusStrings.feed_filter_energy)) },
                            leadingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null) },
                            onClick = { energyDrillIn = false })
                        HorizontalDivider()
                        DropdownMenuItem(text = { Text(stringResource(fm.corus.android.localization.CorusStrings.feed_energy_any)) },
                            trailingIcon = if (feedEnergy == null) activeCheckmark else null,
                            onClick = { onSetEnergy(null); onFilterMenuExpandedChange(false) })
                        HorizontalDivider()
                        FeedEnergy.entries.forEach { energy ->
                            DropdownMenuItem(text = { Text(stringResource(energy.labelRes)) },
                                trailingIcon = if (feedEnergy == energy) activeCheckmark else null,
                                onClick = { onSetEnergy(energy); onFilterMenuExpandedChange(false) })
                        }
                    } else if (decadeDrillIn && showDecadeFilter) {
                        DropdownMenuItem(
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                        contentDescription = null,
                                        tint = CorusColors.Secondary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Text(text = decadeGroupLabel, color = CorusColors.Secondary)
                                }
                            },
                            onClick = { decadeDrillIn = false },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.feed_filter_decade_any)) },
                            trailingIcon = if (feedDecade == null) activeCheckmark else null,
                            onClick = {
                                onSetDecade(null)
                                onFilterMenuExpandedChange(false)
                            },
                        )
                        HorizontalDivider()
                        FeedDecade.OFFERED.forEach { decade ->
                            DropdownMenuItem(
                                text = { Text(FeedDecade.label(decade)) },
                                trailingIcon = if (feedDecade == decade) activeCheckmark else null,
                                onClick = {
                                    onSetDecade(decade)
                                    onFilterMenuExpandedChange(false)
                                },
                            )
                        }
                    } else {
                        DropdownMenuItem(
                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.concert_tab_all)) },
                            trailingIcon = if (feedFilter == FeedFilter.ALL) activeCheckmark else null,
                            onClick = {
                                onSetFilter(FeedFilter.ALL)
                                onFilterMenuExpandedChange(false)
                            },
                        )
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.feed_filter_music)) },
                            trailingIcon = if (feedFilter == FeedFilter.MUSIC) activeCheckmark else null,
                            onClick = {
                                onSetFilter(FeedFilter.MUSIC)
                                onFilterMenuExpandedChange(false)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.feed_filter_film)) },
                            trailingIcon = if (feedFilter == FeedFilter.FILM) activeCheckmark else null,
                            onClick = {
                                onSetFilter(FeedFilter.FILM)
                                onFilterMenuExpandedChange(false)
                            },
                        )
                        if (showNewReleaseFilters) {
                        HorizontalDivider()
                        DropdownMenuItem(
                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.feed_filter_music_new_releases)) },
                            trailingIcon = if (feedFilter == FeedFilter.MUSIC_NEW_RELEASES) activeCheckmark else null,
                            onClick = {
                                onSetFilter(FeedFilter.MUSIC_NEW_RELEASES)
                                onFilterMenuExpandedChange(false)
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.feed_filter_film_new_releases)) },
                            trailingIcon = if (feedFilter == FeedFilter.FILM_NEW_RELEASES) activeCheckmark else null,
                            onClick = {
                                onSetFilter(FeedFilter.FILM_NEW_RELEASES)
                                onFilterMenuExpandedChange(false)
                            },
                        )
                        }
                        if (showDecadeFilter) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(text = decadeGroupLabel) },
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (feedDecade != null) activeCheckmark()
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                            contentDescription = null,
                                            tint = CorusColors.Secondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                },
                                onClick = { decadeDrillIn = true },
                            )
                        }
                        if (showEnergyFilter) {
                            HorizontalDivider()
                            DropdownMenuItem(
                                text = { Text(if (feedEnergy == null) stringResource(fm.corus.android.localization.CorusStrings.feed_filter_energy) else "${stringResource(fm.corus.android.localization.CorusStrings.feed_filter_energy)} · ${stringResource(feedEnergy.labelRes)}") },
                                trailingIcon = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        if (feedEnergy != null) activeCheckmark()
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = CorusColors.Secondary, modifier = Modifier.size(18.dp))
                                    }
                                },
                                onClick = { energyDrillIn = true },
                            )
                        }
                    }
                }
            }
            if (feedDecade == null) {
                when (feedFilter) {
                    FeedFilter.MUSIC -> Icon(
                        imageVector = Icons.Filled.MusicNote,
                        contentDescription = null,
                        tint = CorusColors.Accent,
                        modifier = Modifier.size(20.dp),
                    )
                    FeedFilter.FILM -> Icon(
                        imageVector = Icons.Filled.Movie,
                        contentDescription = null,
                        tint = CorusColors.Accent,
                        modifier = Modifier.size(20.dp),
                    )
                    FeedFilter.MUSIC_NEW_RELEASES, FeedFilter.FILM_NEW_RELEASES -> Icon(
                        imageVector = Icons.Filled.LocalFireDepartment,
                        contentDescription = null,
                        tint = androidx.compose.ui.graphics.Color(0.62f, 0.35f, 0.95f),
                        modifier = Modifier.size(20.dp),
                    )
                    FeedFilter.ALL -> {}
                }
            }
        }
        }
    }
}

@Composable
internal fun FeedEnergyEmptyState(energy: FeedEnergy, mode: String, onClear: () -> Unit) {
    val message = when (mode) {
        "following" -> fm.corus.android.localization.CorusStrings.feed_energy_empty_following
        "favorites" -> fm.corus.android.localization.CorusStrings.feed_energy_empty_favorites
        "tasteMatches" -> fm.corus.android.localization.CorusStrings.feed_energy_empty_matches
        else -> fm.corus.android.localization.CorusStrings.feed_energy_empty_trending
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = CorusSpacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(60.dp))
        Icon(Icons.Filled.MusicNote, contentDescription = null, tint = CorusColors.Tertiary, modifier = Modifier.size(36.dp))
        Spacer(Modifier.height(CorusSpacing.md))
        Text(stringResource(energy.emptyTitleRes), style = CorusFont.songTitle, color = CorusColors.Secondary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(CorusSpacing.xs))
        Text(stringResource(message), style = CorusFont.body, color = CorusColors.Tertiary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(CorusSpacing.md))
        Text(stringResource(fm.corus.android.localization.CorusStrings.feed_energy_classified_only), style = CorusFont.body, color = CorusColors.Tertiary, textAlign = TextAlign.Center)
        Spacer(Modifier.height(CorusSpacing.lg))
        Button(onClick = onClear, colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent), shape = RoundedCornerShape(CorusSpacing.pillCornerRadius)) {
            Text(stringResource(fm.corus.android.localization.CorusStrings.feed_energy_show_all), style = CorusFont.button, color = CorusColors.Background)
        }
    }
}
