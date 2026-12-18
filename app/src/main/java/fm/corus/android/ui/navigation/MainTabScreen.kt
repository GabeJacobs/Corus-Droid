package fm.corus.android.ui.navigation

import fm.corus.android.ui.components.rememberGuardedSheetState

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Scaffold
import fm.corus.android.ui.components.PlaybackModePromptOverlay
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import androidx.compose.ui.platform.LocalDensity
import fm.corus.android.R
import fm.corus.android.domain.HapticManager
import fm.corus.android.ui.LocalHapticManager
import fm.corus.android.ui.components.ExpandedPhoto
import fm.corus.android.ui.components.FullScreenPhotoViewer
import fm.corus.android.ui.components.ChromeLoadingHud
import fm.corus.android.ui.components.CorusModalBottomSheet
import fm.corus.android.ui.components.MiniPlayerBar
import fm.corus.android.ui.components.LocalBottomBarHeight
import fm.corus.android.ui.components.LocalMapCitySheetPresented
import fm.corus.android.ui.components.LocalContentHaze
import fm.corus.android.ui.components.blockTouchPassthrough
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import fm.corus.android.ui.player.ExpandingPlayerHost
import fm.corus.android.ui.player.FullPlayerQueueSheet
import fm.corus.android.ui.player.FullPlayerScreen
import fm.corus.android.ui.player.liveExpansion
import fm.corus.android.ui.player.rememberPlayerExpansionState
import fm.corus.android.domain.PostSuccessOthersPayload
import fm.corus.android.ui.screens.compose.ComposeScreen
import fm.corus.android.ui.screens.compose.ComposeViewModel
import fm.corus.android.ui.screens.compose.PostSuccessOthersSheet
import fm.corus.android.ui.screens.feed.CommentsBottomSheet
import fm.corus.android.ui.screens.feed.LikesBottomSheet
import fm.corus.android.data.model.MusicService
import fm.corus.android.service.DeepLinkDestination
import fm.corus.android.ui.screens.live.LiveMiniPlayer
import fm.corus.android.ui.screens.live.LiveMiniPlayerHeight
import fm.corus.android.ui.screens.live.LiveNavigation
import fm.corus.android.ui.screens.live.LiveNavigationState
import fm.corus.android.ui.screens.live.LivePresentation
import fm.corus.android.ui.screens.live.rememberLiveRoomExpansion
import fm.corus.android.ui.screens.live.LiveViewModel
import fm.corus.android.ui.screens.live.LocalLiveNavigation
import fm.corus.android.ui.screens.subscription.CymbalClubOfferSheet
import fm.corus.android.ui.screens.subscription.PaywallSource
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.components.LocalContainingTabSelected
import fm.corus.android.ui.components.currentStatusBarTopPx
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.CorusSystemBars
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.zIndex
import androidx.core.view.WindowInsetsControllerCompat
import android.app.Activity
import fm.corus.android.ui.util.PushNotificationPermission
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.currentBackStackEntryAsState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private const val FrostedBottomBar = true

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun MainTabScreen(
    viewModel: MainTabViewModel = hiltViewModel(),
    pendingNotificationDestination: StateFlow<DeepLinkDestination?>? = null,
    onNotificationDestinationConsumed: () -> Unit = {},
) {
    var selectedTab by rememberSaveable { mutableStateOf(CorusTab.FEED) }
    var showCompose by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(showCompose) {
        if (showCompose) viewModel.beginPostMilestoneSession()
    }
    var composeMovieMode by rememberSaveable { mutableStateOf(false) }
    var singleMediaPicker by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(viewModel) { viewModel.musicComposeRequests.collect { composeMovieMode = false; showCompose = true } }
    var postSuccessOthers by remember { mutableStateOf<PostSuccessOthersPayload?>(null) }
    var showPostSuccessOthers by remember { mutableStateOf(false) }
    val composeViewModel: ComposeViewModel = hiltViewModel()
    val liveViewModel: LiveViewModel = hiltViewModel()
    val liveState by liveViewModel.state.collectAsState()
    val remoteConfig = viewModel.remoteConfigService
    val remoteConfigRevision by remoteConfig.revision.collectAsState()
    val liveShowGoLiveOnLaunch = remember(remoteConfig, remoteConfigRevision) { remoteConfig.liveShowGoLiveOnLaunch }
    val liveTrendingMaxRooms = remember(remoteConfig, remoteConfigRevision) { remoteConfig.liveTrendingMaxRooms }
    val liveTrendingMinPeople = remember(remoteConfig, remoteConfigRevision) { remoteConfig.liveTrendingMinPeople }
    val liveNavigationState = LiveNavigationState(
        access = liveState.access,
        roomCoversFeed = liveState.coversFeed,
        discoveryResolved = liveState.discoveryResolved,
        discovery = liveState.discovery,
        discoveryListenerCounts = liveState.discoveryListenerCounts,
        discoveryPeopleCounts = liveState.discovery.mapNotNull { room -> liveState.discoveryPeople(room)?.let { room.id to it } }.toMap(),
        trendingRooms = liveState.trendingRooms(liveTrendingMinPeople, liveTrendingMaxRooms),
        showGoLive = liveState.uid != null && (liveShowGoLiveOnLaunch || liveState.cachedMenuAccess),
        canOpenSetup = liveState.setup == null && liveState.progress == null && liveState.playbackExitEndsShow == null,
        mixedSaves = liveState.mixedSaves,
        mixedSavesLoading = liveState.mixedSavesLoading,
        mixedSavesHasMore = liveState.mixedSavesHasMore,
        mixedSavesFailed = liveState.mixedSavesFailed,
        ownPrivateRoomPreview = liveViewModel.ownPrivateRoomPreview(),
        currentRoom = liveState.room,
    )
    val showLiveMini = liveState.miniPlayerRoom != null
    val showMilestonePaywall by viewModel.showMilestonePaywall.collectAsState()
    val milestonePaywallSource by viewModel.milestonePaywallSource.collectAsState()
    val notificationCount by viewModel.notificationCount.collectAsState()
    val unreadMessageCount by viewModel.unreadMessageCount.collectAsState()
    val hasCompletedPushPermissionPrimer by viewModel.hasCompletedPushPermissionPrimer.collectAsState()

    // Fallback for users who signed up before the onboarding primer shipped.
    // Completing the primer (Allow or Not now) suppresses this fallback; the
    // separate OS-requested flag remains false after Not now so the Activity
    // banner can still show the native dialog. Matches iOS
    // MainTabView.requestNotificationPermissionIfNeeded.
    val context = LocalContext.current

    // Re-assert the app's theme-default system-bar appearance on every tab switch.
    // All tab NavHosts stay composed at once (see TabContent), so an immersive
    // destination page (artist/song/album/director/film) on the tab we're leaving
    // can't restore the status bar itself — it isn't disposed — and the arriving
    // root screen only sets bar appearance from a one-shot CorusSystemBars
    // SideEffect that already fired at launch. Without this, the immersive
    // white-over-hero icons leak onto a light Feed/Profile as invisible
    // white-on-white. The active immersive page (if any) re-applies its own
    // override right after, keyed on its tab becoming selected again.
    val darkTheme = LocalCorusDarkTheme.current
    val forceDarkRoom = !liveState.minimized && liveState.usesDarkRoomAppearance
    val rootView = LocalView.current
    LaunchedEffect(selectedTab, darkTheme, forceDarkRoom) {
        (rootView.context as? Activity)?.window?.let { window ->
            val controller = WindowInsetsControllerCompat(window, window.decorView)
            val lightBars = !darkTheme && !forceDarkRoom
            controller.isAppearanceLightStatusBars = lightBars
            controller.isAppearanceLightNavigationBars = lightBars
        }
    }
    val musicService by viewModel.musicServicePreference.current.collectAsState()
    val playFullSongs by viewModel.playFullSongs.collectAsState()
    val alwaysPlayFullSongs by viewModel.alwaysPlayFullSongs.collectAsState()
    val playbackModePending by viewModel.playbackModePromptManager.pending.collectAsState()
    val isResolvingLinkOut by fm.corus.android.domain.MusicServiceLinkOut.isResolving.collectAsState()
    val isResolvingQobuz by fm.corus.android.domain.QobuzLinks.isResolving.collectAsState()
    val qobuzMessage by fm.corus.android.domain.QobuzLinks.message.collectAsState()
    val isResolvingDestination by fm.corus.android.domain.DestinationResolvingOverlay.isResolving.collectAsState()
    val pushPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { _ ->
        viewModel.markPushPermissionRequested()
    }
    LaunchedEffect(hasCompletedPushPermissionPrimer) {
        if (!hasCompletedPushPermissionPrimer &&
            PushNotificationPermission.shouldRequestPushPermission(context)
        ) {
            pushPermissionLauncher.launch(PushNotificationPermission.permission)
        } else if (!hasCompletedPushPermissionPrimer) {
            // No system prompt needed (already granted or pre-Android-13);
            // still record so we don't re-check every launch.
            viewModel.markPushPermissionRequested()
        }
    }

    // Club offer sheet state
    var showClubOffer by remember { mutableStateOf(false) }
    var clubOfferSource by remember { mutableStateOf(PaywallSource.DEFAULT) }
    LaunchedEffect(liveState.setlistPaywall) {
        liveState.setlistPaywall?.let { source ->
            viewModel.logPaywallShown(source.analyticsName)
            clubOfferSource = source
            showClubOffer = true
            liveViewModel.clearSetlistPaywall()
        }
    }
    LaunchedEffect(liveState.needsClub) {
        if (liveState.needsClub) {
            viewModel.logPaywallShown("live_host")
            clubOfferSource = PaywallSource.LIVE_HOST
            showClubOffer = true
            liveViewModel.clearClub()
        }
    }
    val liveNavigation = remember(liveNavigationState, liveViewModel, viewModel, composeViewModel) {
        LiveNavigation(liveNavigationState, liveViewModel, post = { movie ->
            if (viewModel.subscriptionRepository.canPost) {
                composeMovieMode = movie
                singleMediaPicker = true
                composeViewModel.reset()
                showCompose = true
            } else {
                clubOfferSource = PaywallSource.POST_LIMIT
                showClubOffer = true
            }
        })
    }

    // Save cap snackbar
    val saveCapSnackbarHost = remember { androidx.compose.material3.SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.postEngagementManager.saveCapEvents.collect { event ->
            when (event) {
                is fm.corus.android.domain.SaveCapEvent.PaywallRequested -> {
                    viewModel.logPaywallShown("save_limit")
                    clubOfferSource = PaywallSource.SAVE_LIMIT
                    showClubOffer = true
                }
                is fm.corus.android.domain.SaveCapEvent.WarningToast -> {
                    val result = saveCapSnackbarHost.showSnackbar(
                        message = event.message,
                        actionLabel = if (event.tappable) "Upgrade" else null,
                        duration = androidx.compose.material3.SnackbarDuration.Short,
                    )
                    if (event.tappable && result == androidx.compose.material3.SnackbarResult.ActionPerformed) {
                        viewModel.logSaveWarningTapped(event.savesRemaining)
                        viewModel.logPaywallShown("save_limit")
                        clubOfferSource = PaywallSource.SAVE_LIMIT
                        showClubOffer = true
                    }
                }
            }
        }
    }

    // Surface a toast when a tapped song has no playable preview. The event is
    // emitted by the shared NowPlayingManager, so this single collector covers
    // every surface (feed, compose search, profile) without per-screen wiring.
    LaunchedEffect(Unit) {
        viewModel.nowPlayingManager.previewUnavailable.collect {
            fm.corus.android.ui.components.ToastManager.show(
                context.getString(fm.corus.android.localization.CorusStrings.now_playing_no_preview)
            )
        }
    }

    // Observe pre-selected media IDs for compose-with-preselection flow.
    val preSelectedTrackId by viewModel.preSelectedTrackId.collectAsState()
    val preSelectedTrack by viewModel.preSelectedTrack.collectAsState()
    val preSelectedMovieId by viewModel.preSelectedMovieId.collectAsState()
    val repostOriginalPost by viewModel.repostOriginalPost.collectAsState()

    // Each tab gets its own NavController to preserve back stack
    val feedNavController = rememberNavController()
    val searchNavController = rememberNavController()
    val notificationsNavController = rememberNavController()
    val profileNavController = rememberNavController()
    val messagesNavController = rememberNavController()

    // Map for tab-based navigation from overlay sheets
    val navControllers = remember(feedNavController, searchNavController, notificationsNavController, profileNavController, messagesNavController) {
        mapOf(
            CorusTab.FEED to feedNavController,
            CorusTab.EXPLORE to searchNavController,
            CorusTab.NOTIFICATIONS to notificationsNavController,
            CorusTab.PROFILE to profileNavController,
            CorusTab.MESSAGES to messagesNavController,
        )
    }

    // Gates the mini-player "return to origin" navigation on the same flag that
    // surfaces the artist/album pages themselves.
    val artistPagesEnabled = rememberArtistPagesEnabled()

    // Comments sheet is hosted here at the root (not inside a tab nav-graph) so it covers
    // the tab bar like iOS and gets real window insets (the nav-graph content consumes
    // them). Tabs open it via onShowComments; navigation routes through the active tab.
    var commentPostId by remember { mutableStateOf<String?>(null) }
    var playerLikesPostId by remember { mutableStateOf<String?>(null) }
    var commentSheetAutoFocus by remember { mutableStateOf(false) }
    var commentReplyToId by remember { mutableStateOf<String?>(null) }
    var commentsRefreshSignal by remember { mutableIntStateOf(0) }
    var showPlayerQueue by remember { mutableStateOf(false) }
    var playerSharePost by remember { mutableStateOf<fm.corus.android.data.model.CymbalPost?>(null) }

    var expandedPhoto by remember { mutableStateOf<ExpandedPhoto?>(null) }

    LaunchedEffect(showCompose, postSuccessOthers) {
        if (!showCompose && postSuccessOthers != null && !showPostSuccessOthers) {
            delay(300)
            showPostSuccessOthers = true
            postSuccessOthers?.let { viewModel.logPostSuccessOthersShown(it) }
            fm.corus.android.ui.components.ToastManager.show(
                context.getString(fm.corus.android.localization.CorusStrings.post_success_others_kicker)
            )
        }
    }

    // When a pre-selected media ID becomes non-null, open compose overlay.
    // Reset then immediately start the load so isLoadingPreSelection is true
    // before ComposeScreen enters composition (avoids a flash of the search view).
    LaunchedEffect(preSelectedTrackId) {
        val trackId = preSelectedTrackId ?: return@LaunchedEffect
        if (viewModel.subscriptionRepository.canPost) {
            composeViewModel.reset()
            composeViewModel.loadAndSelectTrack(trackId)
            showCompose = true
        } else { clubOfferSource = PaywallSource.POST_LIMIT; showClubOffer = true }
    }
    LaunchedEffect(preSelectedTrack) {
        val track = preSelectedTrack ?: return@LaunchedEffect
        if (viewModel.subscriptionRepository.canPost) {
            composeViewModel.reset()
            composeViewModel.selectPreloadedTrack(track)
            showCompose = true
        } else { clubOfferSource = PaywallSource.POST_LIMIT; showClubOffer = true }
    }
    LaunchedEffect(preSelectedMovieId) {
        val movieId = preSelectedMovieId ?: return@LaunchedEffect
        if (viewModel.subscriptionRepository.canPost) {
            composeViewModel.reset()
            composeViewModel.loadAndSelectMovie(movieId)
            showCompose = true
        } else { clubOfferSource = PaywallSource.POST_LIMIT; showClubOffer = true }
    }
    LaunchedEffect(repostOriginalPost) {
        val original = repostOriginalPost ?: return@LaunchedEffect
        if (viewModel.subscriptionRepository.canPost) {
            composeViewModel.reset()
            composeViewModel.setRepostContext(original)
            composeMovieMode = original.isMovie
            showCompose = true
        } else { clubOfferSource = PaywallSource.POST_LIMIT; showClubOffer = true }
    }

    // Scroll-to-top triggers: increment to signal a root screen should scroll up
    val feedScrollToTop = remember { mutableIntStateOf(0) }
    val searchScrollToTop = remember { mutableIntStateOf(0) }
    val notificationsScrollToTop = remember { mutableIntStateOf(0) }
    val messagesScrollToTop = remember { mutableIntStateOf(0) }
    val profileScrollToTop = remember { mutableIntStateOf(0) }

    // Tab-activation trigger: increments every time the profile tab is selected
    // (including re-taps) so the profile screen can fire a cheap, throttled
    // refresh of the featured post(s)' engagement counts.
    val profileTabActivation = remember { mutableIntStateOf(0) }

    // Tab-activation trigger for the Activity tab: increments every time it's
    // selected so the notifications screen can mark the feed as viewed
    // (stamp lastSeen + mark all read) on every visit. Required because all tab
    // screens stay composed, so the screen's own LaunchedEffect(Unit) only fires
    // once at launch and can't re-trigger the mark-read on later visits.
    val notificationsTabActivation = remember { mutableIntStateOf(0) }
    val selectTasteMatchesTrigger = remember { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current
    // Search Taste Matches list → Feed tab + Taste Matches mode. Pop feed to
    // root first (matching iOS requestTasteMatchesFeed), then switch tabs, then
    // bump the trigger so FeedScreen selects the mode after the tab is visible
    // and the pager can animate.
    LaunchedEffect(Unit) {
        viewModel.tasteMatchesFeedRequests.collect {
            focusManager.clearFocus()
            feedNavController.popToStart()
            selectedTab = CorusTab.FEED
            selectTasteMatchesTrigger.intValue++
        }
    }

    // Frosted tab bar (Haze). The expanding player owns its own art-wash
    // surface above the tab bar — matching iOS UnifiedPlayerChrome.
    // Declared before notification deep-link handling so a lock-screen tap can
    // collapse an open full player before Activity navigation lands underneath.
    val bottomHaze = remember { HazeState() }
    val bottomFrost = CorusColors.Background
    val playerScope = rememberCoroutineScope()
    val playerHaptics = LocalHapticManager.current
    val playerExpansion = rememberPlayerExpansionState()

    // Handle notification tap navigation
    liveState.uid?.let { account ->
        androidx.compose.runtime.key(account) {
            fm.corus.android.ui.screens.live.ShowHost(liveViewModel, account, remoteConfig.schedulingEnabledFor(account)?.takeIf { !it || liveState.access != null },
                profile = { navControllers.getValue(selectedTab).navigate(OtherProfileRoute(it)) }) {
                navControllers.getValue(selectedTab).navigate(LiveSetlistRoute(it, openedFromShare = true))
            }
        }
    }
    val notificationDestination = pendingNotificationDestination?.collectAsState()?.value
    fm.corus.android.service.GroupInvite.Handler { threadId ->
        selectedTab = CorusTab.MESSAGES
        messagesNavController.navigate(MessageThreadRoute(threadId, "")) { launchSingleTop = true }
    }
    val liveLinkReady = notificationDestination is DeepLinkDestination.LiveRoom && liveState.accessResolved
    LaunchedEffect(notificationDestination, liveLinkReady) {
        if (notificationDestination == null) return@LaunchedEffect
        if (notificationDestination is DeepLinkDestination.LiveRoom) {
            if (!liveLinkReady) return@LaunchedEffect
            if (notificationDestination.fromInvite) {
                liveViewModel.openInvite(
                    notificationDestination.roomId,
                    notificationDestination.inviteRecipientId,
                    notificationDestination.inviteExpiresAt,
                )
            } else {
                liveViewModel.promptToJoinRoom(notificationDestination)
            }
            onNotificationDestinationConsumed()
            return@LaunchedEffect
        }
        if (liveState.room != null && !liveState.minimized) {
            focusManager.clearFocus(force = true)
            liveViewModel.minimize()
        }
        // Collapse the full player if it was left open when the app went to
        // background (e.g. lock-screen notification tap). Navigation lands on
        // the Activity tab underneath the player overlay otherwise.
        if (playerExpansion.isExpandedOrExpanding) {
            playerExpansion.collapse()
        }
        val isThread = notificationDestination is DeepLinkDestination.Thread
        val isMap = notificationDestination is DeepLinkDestination.Map
        if (notificationDestination is DeepLinkDestination.FollowingFeed) {
            focusManager.clearFocus()
            viewModel.selectFollowingFeed()
            feedNavController.popToStart()
            selectedTab = CorusTab.FEED
            onNotificationDestinationConsumed()
            return@LaunchedEffect
        }
        val navController = if (isThread) {
            selectedTab = CorusTab.MESSAGES
            messagesNavController
        } else if (isMap || notificationDestination is DeepLinkDestination.Concert) {
            selectedTab = CorusTab.EXPLORE
            searchNavController
        } else {
            selectedTab = CorusTab.NOTIFICATIONS
            notificationsNavController
        }
        when (notificationDestination) {
            is DeepLinkDestination.Post -> navController.navigate(PostDetailRoute(notificationDestination.postId))
            is DeepLinkDestination.PostComment -> navController.navigate(
                SinglePostCommentsRoute(notificationDestination.postId, notificationDestination.commentId)
            )
            is DeepLinkDestination.Profile -> navController.navigate(OtherProfileRoute(notificationDestination.userId))
            is DeepLinkDestination.Thread -> {
                navController.navigate(MessageThreadRoute(
                    threadId = notificationDestination.threadId,
                    otherUserId = notificationDestination.otherUserId,
                ))
            }
            is DeepLinkDestination.Hashtag -> navController.navigate(HashtagFeedRoute(notificationDestination.tag))
            is DeepLinkDestination.ProfileByUsername -> navController.navigate(ProfileByUsernameRoute(notificationDestination.username))
            // Corus Club paywall (app.corus.fm/settings/club, corus://club). The
            // offer screen renders a member-specific CTA when the user is already a
            // Club member, so the offer route is the correct target either way.
            is DeepLinkDestination.Club -> navController.navigate(CymbalClubOfferRoute())
            // The key a public catalog URL carried, which may be an id or a
            // clean-URL slug. EntityLinkRoute reads it and replaces itself with
            // the entity's own page.
            is DeepLinkDestination.Entity -> navController.navigate(
                EntityLinkRoute(notificationDestination.segment.segment, notificationDestination.key)
            )
            is DeepLinkDestination.Map -> navController.navigate(
                MapExploreRoute(notificationDestination.cityId, notificationDestination.userIds)
            )
            is DeepLinkDestination.Concert -> navController.navigate(ConcertDetailRoute(notificationDestination.eventId))
            is DeepLinkDestination.Show -> liveViewModel.shows.openLink(notificationDestination)
            is DeepLinkDestination.LiveSetlist -> navController.navigate(LiveSetlistRoute(notificationDestination.roomId, openedFromShare = true))
            is DeepLinkDestination.FollowingFeed, is DeepLinkDestination.LiveRoom -> Unit
        }
        onNotificationDestinationConsumed()
    }

    val density = LocalDensity.current
    // Seed with a typical bar height so park math is sane before first measure.
    var tabBarHeightPx by remember { mutableStateOf(with(density) { 90.dp.toPx() }) }
    var miniHeightPx by remember { mutableStateOf(with(density) { CorusSpacing.miniPlayerMinHeight.toPx() }) }
    val mapCitySheetPresented = remember { mutableStateOf(false) }
    val citySheetOpen by mapCitySheetPresented

    val nowPlayingState by viewModel.nowPlayingManager.state.collectAsState()
    val isHydratingExternalSpotify by viewModel.nowPlayingManager.isHydratingExternalSpotify.collectAsState()
    val isExternalSpotifyListening by viewModel.nowPlayingManager.isExternalSpotifyListeningFlow.collectAsState()
    val showsMiniPlayer = !showLiveMini && liveState.room == null && nowPlayingState.hasActiveTrack && !isHydratingExternalSpotify &&
        (!isExternalSpotifyListening ||
            (nowPlayingState.trackName.isNotBlank() && nowPlayingState.trackName != "Unknown Track"))
    // Hold the white empty shell invisible until the art wash has painted —
    // otherwise first play flashes a solid-white mini + tab bar.
    var playerSurfaceReady by remember { mutableStateOf(false) }

    LaunchedEffect(showsMiniPlayer) {
        if (!showsMiniPlayer) {
            playerSurfaceReady = false
            playerExpansion.collapse()
        }
    }

    val liveRoomExpansion = rememberLiveRoomExpansion(liveState)
    val tabBarExpansion = when {
        liveState.room != null -> liveRoomExpansion.liveExpansion()
        showsMiniPlayer -> playerExpansion.liveExpansion()
        else -> 0f
    }
    val bottomChromeHeight = with(density) {
        if (citySheetOpen) 0.dp else tabBarHeightPx.toDp() +
            if (showLiveMini || liveState.room != null) LiveMiniPlayerHeight else if (showsMiniPlayer && playerSurfaceReady) miniHeightPx.toDp() else 0.dp
    }

    Box(modifier = Modifier.fillMaxSize()) {
    // Tab bar + mini player live as overlays (iOS MainTabView): player sheet
    // under the tab bar; tab bar slides away as the player expands.
    Scaffold(
        bottomBar = {},
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (FrostedBottomBar) {
                        Modifier.padding(
                            top = padding.calculateTopPadding(),
                            bottom = tabContentBottomPadding(
                                frosted = true,
                                chromeHeight = bottomChromeHeight,
                                scaffoldBottom = padding.calculateBottomPadding(),
                            ),
                        )
                    } else {
                        Modifier.padding(padding)
                    }
                )
                .consumeWindowInsets(padding)
        ) {
          CompositionLocalProvider(
              LocalBottomBarHeight provides
                  (if (FrostedBottomBar) bottomChromeHeight else 0.dp),
              LocalMapCitySheetPresented provides mapCitySheetPresented,
              LocalContentHaze provides (if (FrostedBottomBar) bottomHaze else null),
              LocalCollectionMainTabViewModel provides viewModel,
              LocalLiveNavigation provides liveNavigation,
          ) {
            // Keep all tab NavHosts alive but only show the selected one.
            // This preserves scroll position and back stack per tab.
            TabContent(visible = selectedTab == CorusTab.FEED) {
                FeedNavGraph(
                    navController = feedNavController,
                    mainTabViewModel = viewModel,
                    scrollToTopTrigger = feedScrollToTop.intValue,
                    selectTasteMatchesTrigger = selectTasteMatchesTrigger.intValue,
                    isFeedTabSelected = selectedTab == CorusTab.FEED,
                    onShowComments = { commentPostId = it },
                    onShowPhoto = { expandedPhoto = it },
                    onNavigateToCompose = {
                        if (viewModel.subscriptionRepository.canPost) {
                            composeViewModel.reset()
                            showCompose = true
                        } else {
                            clubOfferSource = PaywallSource.POST_LIMIT
                            showClubOffer = true
                        }
                    },
                )
            }
            TabContent(visible = selectedTab == CorusTab.EXPLORE) {
                SearchNavGraph(
                    navController = searchNavController,
                    mainTabViewModel = viewModel,
                    scrollToTopTrigger = searchScrollToTop.intValue,
                    isContainingTabSelected = selectedTab == CorusTab.EXPLORE,
                    onShowComments = { commentPostId = it },
                    onShowPhoto = { expandedPhoto = it },
                )
            }
            TabContent(visible = selectedTab == CorusTab.NOTIFICATIONS) {
                NotificationsNavGraph(
                    navController = notificationsNavController,
                    mainTabViewModel = viewModel,
                    scrollToTopTrigger = notificationsScrollToTop.intValue,
                    tabActivationTrigger = notificationsTabActivation.intValue,
                    isContainingTabSelected = selectedTab == CorusTab.NOTIFICATIONS,
                    onShowComments = { commentPostId = it },
                    onShowPhoto = { expandedPhoto = it },
                )
            }
            TabContent(visible = selectedTab == CorusTab.MESSAGES) {
                MessagesNavGraph(
                    navController = messagesNavController,
                    mainTabViewModel = viewModel,
                    scrollToTopTrigger = messagesScrollToTop.intValue,
                    isContainingTabSelected = selectedTab == CorusTab.MESSAGES,
                    onShowComments = { commentPostId = it },
                    onShowPhoto = { expandedPhoto = it },
                )
            }
            TabContent(visible = selectedTab == CorusTab.PROFILE) {
                ProfileNavGraph(
                    navController = profileNavController,
                    mainTabViewModel = viewModel,
                    scrollToTopTrigger = profileScrollToTop.intValue,
                    tabActivationTrigger = profileTabActivation.intValue,
                    isContainingTabSelected = selectedTab == CorusTab.PROFILE,
                    onShowComments = { commentPostId = it },
                    onShowPhoto = { expandedPhoto = it },
                    onOpenCompose = { mediaType ->
                        if (viewModel.subscriptionRepository.canPost) {
                            composeViewModel.reset()
                            composeMovieMode = mediaType == "movie"
                            showCompose = true
                        } else { clubOfferSource = PaywallSource.POST_LIMIT; showClubOffer = true }
                    },
                )
            }

          }
        }

        // Milestone paywall — show club offer sheet
        if (showMilestonePaywall) {
            LaunchedEffect(Unit) {
                clubOfferSource = when (milestonePaywallSource) {
                    MilestonePaywallSource.THIRD_POST -> PaywallSource.THIRD_POST
                    MilestonePaywallSource.FIRST_POST -> PaywallSource.FIRST_POST
                    MilestonePaywallSource.TENTH_POST -> PaywallSource.TENTH_POST
                    null -> PaywallSource.DEFAULT
                }
                viewModel.dismissMilestonePaywall()
                showClubOffer = true
            }
        }
    }

    // Expanding now-playing sheet (above tab content, below tab bar).
    if (showsMiniPlayer && !citySheetOpen) {
        ExpandingPlayerHost(
            expansionState = playerExpansion,
            parkInsetPx = tabBarHeightPx.coerceAtLeast(1f),
            artworkUrl = nowPlayingState.albumArtLargeURL ?: nowPlayingState.albumArtURL,
            nowPlayingManager = viewModel.nowPlayingManager,
            onMiniHeightPxChanged = { miniHeightPx = it },
            onSurfaceReady = { playerSurfaceReady = true },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1f)
                .alpha(if (playerSurfaceReady) 1f else 0f),
            miniContent = { miniInteractive ->
                MiniPlayerBar(
                    nowPlayingManager = viewModel.nowPlayingManager,
                    engagementManager = viewModel.postEngagementManager,
                    onLikeTap = { viewModel.toggleLikeForCurrentTrack() },
                    musicService = musicService,
                    playFullSongs = playFullSongs,
                    alwaysPlayFullSongs = alwaysPlayFullSongs,
                    onPlaybackModeChange = { viewModel.setPlayFullSongs(it) },
                    remoteConfig = viewModel.remoteConfigService,
                    resolveLinkOut = { viewModel.resolveCurrentServiceLinkUrl() },
                    embeddedInExpandingShell = true,
                    interactive = miniInteractive,
                    onTrackTap = {
                        // iOS openFullPlayer — light impact on expand.
                        playerHaptics.impact(HapticManager.ImpactStyle.LIGHT)
                        viewModel.logFullPlayerOpened()
                        playerScope.launch { playerExpansion.expand() }
                    },
                )
            },
            fullContent = { fullInteractive ->
                FullPlayerScreen(
                    nowPlayingManager = viewModel.nowPlayingManager,
                    engagementManager = viewModel.postEngagementManager,
                    musicService = musicService,
                    playFullSongs = playFullSongs,
                    alwaysPlayFullSongs = alwaysPlayFullSongs,
                    onPlaybackModeChange = { viewModel.setPlayFullSongs(it) },
                    remoteConfig = viewModel.remoteConfigService,
                    interactive = fullInteractive,
                    onContentAtTopChange = { playerExpansion.isContentAtTop = it },
                    onDismiss = {
                        viewModel.logFullPlayerDismissed("chevron")
                        playerScope.launch { playerExpansion.collapse() }
                    },
                    onLikeTap = { viewModel.toggleLikeForCurrentTrack() },
                    onOpenQueue = {
                        viewModel.logFullPlayerQueueOpened()
                        showPlayerQueue = true
                    },
                    onOpenComments = { postId, replyToCommentId ->
                        commentReplyToId = replyToCommentId
                        commentSheetAutoFocus = true
                        commentPostId = postId
                    },
                    onOpenUser = { userId ->
                        playerScope.launch {
                            playerExpansion.collapse()
                            navControllers[selectedTab]?.navigate(OtherProfileRoute(userId))
                        }
                    },
                    onOpenPost = { postId ->
                        playerScope.launch {
                            playerExpansion.collapse()
                            navControllers[selectedTab]?.navigate(PostDetailRoute(postId))
                        }
                    },
                    onRepost = { post ->
                        playerHaptics.impact(HapticManager.ImpactStyle.LIGHT)
                        if (viewModel.subscriptionRepository.canPost) {
                            viewModel.setRepostOriginalPost(post)
                            composeViewModel.reset()
                            showCompose = true
                            playerScope.launch { playerExpansion.collapse() }
                        } else {
                            clubOfferSource = PaywallSource.POST_LIMIT
                            showClubOffer = true
                        }
                    },
                    onSharePost = { post ->
                        playerHaptics.impact(HapticManager.ImpactStyle.LIGHT)
                        playerSharePost = post
                    },
                    onSavePost = { postId -> viewModel.toggleSaveForPost(postId) },
                    onOpenSongDetail = { track ->
                        playerScope.launch {
                            playerExpansion.collapse()
                            navControllers[selectedTab]?.navigate(track.toSongDetailRoute())
                        }
                    },
                    onOpenFilmDetail = { post ->
                        post.movieId?.let { movieId ->
                            playerScope.launch {
                                playerExpansion.collapse()
                                navControllers[selectedTab]?.navigate(
                                    FilmDetailRoute(
                                        movieId = movieId,
                                        movieTitle = post.movieTitle,
                                        directorName = post.directorName,
                                        releaseYear = post.releaseYear,
                                        posterURL = post.posterURL,
                                    ),
                                )
                            }
                        }
                    },
                    onOpenFilmMovie = { movie ->
                        playerScope.launch {
                            playerExpansion.collapse()
                            navControllers[selectedTab]?.navigate(movie.toFilmDetailRoute())
                        }
                    },
                    onOpenArtist = if (artistPagesEnabled) {
                        { route ->
                            playerScope.launch {
                                playerExpansion.collapse()
                                navControllers[selectedTab]?.navigate(route)
                            }
                        }
                    } else {
                        null
                    },
                    onOpenAlbum = if (artistPagesEnabled) {
                        { route ->
                            playerScope.launch {
                                playerExpansion.collapse()
                                navControllers[selectedTab]?.navigate(route)
                            }
                        }
                    } else {
                        null
                    },
                    onOpenDirector = if (artistPagesEnabled) {
                        { route ->
                            playerScope.launch {
                                playerExpansion.collapse()
                                navControllers[selectedTab]?.navigate(route)
                            }
                        }
                    } else {
                        null
                    },
                    onComposeTrack = {
                        val track = viewModel.nowPlayingManager.state.value.let { s ->
                            s.trackId?.let { id ->
                                fm.corus.android.data.model.CymbalTrack(
                                    id = id,
                                    name = s.trackName,
                                    artistName = s.artistName,
                                    albumName = "",
                                    albumArtURL = s.albumArtURL,
                                    albumArtLargeURL = s.albumArtLargeURL,
                                    spotifyURI = s.spotifyURI.orEmpty(),
                                    spotifyWebURL = s.spotifyWebURL.orEmpty(),
                                    isrc = s.isrc,
                                    source = s.source,
                                )
                            }
                        }
                        if (track != null) {
                            viewModel.logFullPlayerComposeTapped()
                            if (viewModel.subscriptionRepository.canPost) {
                                viewModel.setPreSelectedTrack(track)
                                playerScope.launch { playerExpansion.collapse() }
                            } else {
                                clubOfferSource = PaywallSource.POST_LIMIT
                                showClubOffer = true
                            }
                        }
                    },
                    onHashtagTap = { tag ->
                        playerScope.launch {
                            playerExpansion.collapse()
                            navControllers[selectedTab]?.navigate(HashtagFeedRoute(tag))
                        }
                    },
                    commentsRefreshSignal = commentsRefreshSignal,
                    onOpenLikes = { postId -> playerLikesPostId = postId },
                    onLikeLongPress = { postId -> playerLikesPostId = postId },
                    onOpenInService = {
                        // Same path as the mini-player logo — Spotify preference
                        // opens the track URI/web URL (resolveLinkOut returns null).
                        viewModel.logFullPlayerOpenInServiceTapped(musicService.value)
                        fm.corus.android.domain.MusicServiceLinkOut.openNowPlayingInPreferredService(
                            context = context,
                            scope = playerScope,
                            state = viewModel.nowPlayingManager.state.value,
                            musicService = musicService,
                            resolveLinkOut = { viewModel.resolveCurrentServiceLinkUrl() },
                        )
                    },
                )
            },
        )
    }

    // A recovered room can show the mini-player before its Live session is mounted.
    if (showLiveMini && liveState.room == null && !citySheetOpen) {
        LiveMiniPlayer(
            liveState, liveViewModel,
            Modifier.align(Alignment.BottomCenter)
                .padding(bottom = with(density) { tabBarHeightPx.toDp() })
                .zIndex(2f)
                .background(CorusColors.Background),
        )
    }

    // Tab bar — topmost chrome when collapsed; slides off as the player expands.
    if (!citySheetOpen) Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .zIndex(if (liveState.room != null && tabBarExpansion > 0f) 9.5f else 2f)
            .offset {
                IntOffset(
                    0,
                    (tabBarExpansion * tabBarHeightPx.coerceAtLeast(0f))
                        .roundToInt(),
                )
            }
            .onSizeChanged { tabBarHeightPx = it.height.toFloat() }
            .then(
                // With a ready mini-player wash, skip Haze so mini + tabs share
                // one frosted surface. Keep Haze until the wash is ready so the
                // tab bar doesn't flash solid white on first play.
                if (FrostedBottomBar && !(showsMiniPlayer && playerSurfaceReady)) {
                    Modifier.hazeEffect(state = bottomHaze) {
                        blurRadius = 30.dp
                        backgroundColor = bottomFrost
                        tints = listOf(HazeTint(bottomFrost.copy(alpha = 0.88f)))
                    }
                } else {
                    Modifier
                },
            )
            .blockTouchPassthrough(),
    ) {
        CorusBottomBar(
            // Stay "frosted" (no solid fill / hairline) whenever glass chrome is
            // on — including when the mini-player wash is the shared background.
            frosted = FrostedBottomBar,
            selectedTab = selectedTab,
            unreadMessageCount = unreadMessageCount,
            notificationTabBadgeCount = notificationTabBadge(notificationCount),
            onTabSelected = { tab ->
                if (tab == CorusTab.COMPOSE) {
                    if (viewModel.subscriptionRepository.canPost) {
                        composeViewModel.reset()
                        showCompose = true
                    } else {
                        clubOfferSource = PaywallSource.POST_LIMIT
                        showClubOffer = true
                    }
                } else {
                    val navController = navControllers[tab]!!
                    val startDestinationId = runCatching { navController.graph.startDestinationId }.getOrDefault(0)
                    val current = navController.currentDestination
                    when (tabReselectAction(
                        alreadySelected = tab == selectedTab,
                        hasCurrentDestination = current != null,
                        isAtStartDestination = isAtTabStartDestination(
                            currentRoute = current?.route,
                            startRouteName = tabStartRouteName(tab),
                            currentId = current?.id,
                            startId = startDestinationId,
                        ),
                    )) {
                        TabReselectAction.SELECT_ONLY -> Unit
                        TabReselectAction.RESTORE_START -> navController.restoreStartIfEmpty()
                        TabReselectAction.POP_TO_START -> navController.popToStart()
                        TabReselectAction.SCROLL_TO_TOP -> {
                            when (tab) {
                                CorusTab.FEED -> feedScrollToTop.intValue++
                                CorusTab.EXPLORE -> searchScrollToTop.intValue++
                                CorusTab.NOTIFICATIONS -> notificationsScrollToTop.intValue++
                                CorusTab.PROFILE -> profileScrollToTop.intValue++
                                CorusTab.MESSAGES -> messagesScrollToTop.intValue++
                                else -> {}
                            }
                        }
                    }
                    if (tab == CorusTab.NOTIFICATIONS) {
                        if (selectedTab != CorusTab.NOTIFICATIONS) {
                            viewModel.onActivityTabEntered()
                        }
                        notificationsTabActivation.intValue++
                    }
                    if (tab == CorusTab.PROFILE) {
                        profileTabActivation.intValue++
                    }
                    selectedTab = tab
                }
            },
        )
    }

    playbackModePending?.let { pendingChoice ->
        PlaybackModePromptOverlay(
            kind = pendingChoice.kind,
            musicService = pendingChoice.musicService,
            onSecondary = {
                if (pendingChoice.kind ==
                    fm.corus.android.domain.SpotifyFtuePromptKind.LINK_SPOTIFY
                ) {
                    viewModel.playbackModePromptManager.chooseNotNow()
                } else {
                    viewModel.playbackModePromptManager.choosePreviews()
                }
            },
            onConnect = { viewModel.playbackModePromptManager.chooseConnect() },
            modifier = Modifier
                .fillMaxSize()
                .zIndex(3f),
        )
    }

    // Status-bar strip cover. The immersive detail pages (song/artist/album/director/
    // film) paint their blurred backdrop UP into the shared, unclipped status-bar strip
    // (see extendIntoStatusBar). When a non-immersive page (post/profile) is pushed on
    // top, that strip paint can linger behind it (the strip isn't part of the pushed
    // page's layout). Paint the theme surface over the strip whenever the visible tab's
    // TOP screen isn't one of the immersive pages, so the strip reads as plain
    // white/black there. Drawn above the tab content but below the full-screen overlays
    // (compose/comments/photo below), which handle their own status bar.
    run {
        val activeNavController = when (selectedTab) {
            CorusTab.FEED -> feedNavController
            CorusTab.EXPLORE -> searchNavController
            CorusTab.NOTIFICATIONS -> notificationsNavController
            CorusTab.PROFILE -> profileNavController
            CorusTab.MESSAGES -> messagesNavController
            CorusTab.COMPOSE -> feedNavController
        }
        // Gate on any VISIBLE entry (the top one AND any mid-transition one), not just
        // the current top: when you tap back off an immersive page, the top flips to
        // the non-immersive page instantly while the immersive page is still sliding
        // out — reacting to the top alone snapped the white cover on over it (a flash).
        // `visibleEntries` keeps the immersive entry until its exit animation finishes,
        // so the cover only appears once no immersive page is on screen at all.
        val visibleEntries by activeNavController.visibleEntries.collectAsState()
        val immersiveRoutes = buildList {
            add("SongDetailRoute"); add("FilmDetailRoute"); add("ArtistPageRoute")
            add("AlbumPageRoute"); add("DirectorPageRoute")
            add("ConcertDetailRoute")
            // The profile feed + other-profile pages paint their own frosted status
            // strip (no-hero immersive bar) only while the flag is on; otherwise
            // they're plain pages that still want the cover.
            if (viewModel.immersiveArtistHeaderEnabled) {
                add("ProfileFeedRoute")
                add("OtherProfileRoute")
                add("ProfileByUsernameRoute")
                add("PostDetailRoute")
                add("SinglePostCommentsRoute")
                // Tab roots (frosted status strip): feed + own profile.
                add("FeedTabRoute")
                add("ProfileTabRoute")
                // Activity (frosted header overlay).
                add("NotificationsTabRoute")
                add("ThreadListRoute")
            }
        }
        val anyImmersiveVisible = visibleEntries.any { entry ->
            val route = entry.destination.route
            route != null && immersiveRoutes.any { route.contains(it) }
        }
        val stripTopPx = currentStatusBarTopPx()
        if (!anyImmersiveVisible && stripTopPx > 0) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(with(LocalDensity.current) { stripTopPx.toDp() })
                    .background(CorusColors.Background),
            )
        }
    }

    val reviewPrompt = viewModel.reviewPromptManager
    val reviewUserId = viewModel.reviewUserId
    val reviewReadyUserId by reviewPrompt.readyUserId.collectAsState()
    var reviewVisitStarted by remember { mutableStateOf(false) }
    LifecycleStartEffect(reviewUserId) {
        reviewUserId?.let { reviewPrompt.beginVisit(it) }
        reviewVisitStarted = true
        onStopOrDispose { reviewVisitStarted = false }
    }
    val feedEntry by feedNavController.currentBackStackEntryAsState()
    val canRequestReview = reviewVisitStarted && selectedTab == CorusTab.FEED &&
        feedEntry?.destination?.hasRoute<FeedTabRoute>() == true &&
        !showCompose && postSuccessOthers == null && !showPostSuccessOthers &&
        !showMilestonePaywall && !showClubOffer && !showPlayerQueue && !citySheetOpen &&
        commentPostId == null && playerLikesPostId == null && playerSharePost == null &&
        expandedPhoto == null && notificationDestination == null &&
        playbackModePending == null && tabBarExpansion < 0.01f && !liveState.coversFeed
    val reviewCanPresentNow by rememberUpdatedState(canRequestReview)
    LaunchedEffect(showMilestonePaywall, showClubOffer) {
        if ((showMilestonePaywall || showClubOffer) && reviewPrompt.readyUserId.value != null) {
            reviewPrompt.deferForThisVisit()
        }
    }
    LaunchedEffect(reviewReadyUserId?.takeIf { canRequestReview && it == reviewUserId }) {
        val userId = reviewReadyUserId ?: return@LaunchedEffect
        val activity = rootView.context as? Activity ?: return@LaunchedEffect
        if (!canRequestReview || userId != reviewUserId) return@LaunchedEffect
        try {
            delay(2_000)
            reviewPrompt.requestIfReady(activity, userId) {
                reviewCanPresentNow && viewModel.reviewUserId == userId
            }
        } catch (cancelled: CancellationException) {
            if (reviewPrompt.readyUserId.value == userId) reviewPrompt.deferForThisVisit()
            throw cancelled
        }
    }

    // Compose screen as full-screen overlay OVER everything (including bottom bar & mini player).
    // Same stacking as comments: player is z=1, tab bar is z=2 — compose must sit above both
    // so the Set Corus button and trophy celebration aren't clipped by the menu bar (iOS parity).
    AnimatedVisibility(
        visible = showCompose,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
        modifier = Modifier
            .fillMaxSize()
            .zIndex(3f),
    ) {
        ComposeScreen(
            onDismiss = {
                showCompose = false
                composeMovieMode = false
                singleMediaPicker = false
                viewModel.clearPreSelectedMedia()
                if (postSuccessOthers == null) {
                    viewModel.checkPostMilestonePaywall()
                }
            },
            onPostPublished = {
                reviewUserId?.let {
                    reviewPrompt.recordPublishedPost(
                        it, deferUntilNextVisit = selectedTab != CorusTab.FEED ||
                            feedEntry?.destination?.hasRoute<FeedTabRoute>() != true,
                    )
                }
            },
            onShowPostSuccessOthers = { payload ->
                reviewUserId?.let { reviewPrompt.recordPublishedPost(it, deferUntilNextVisit = true) }
                postSuccessOthers = payload
                showCompose = false
                composeMovieMode = false
                singleMediaPicker = false
                viewModel.clearPreSelectedMedia()
            },
            onOpenProfile = { userId ->
                navControllers[selectedTab]?.navigate(OtherProfileRoute(userId))
            },
            movieModeEnabled = preSelectedMovieId != null || composeMovieMode,
            singleMediaPicker = singleMediaPicker,
            preSelectedTrackId = preSelectedTrackId,
            preSelectedMovieId = preSelectedMovieId,
        )
    }
    if (showPostSuccessOthers) {
        val others = postSuccessOthers
        if (others != null) {
            val othersSheetState = fm.corus.android.ui.components.rememberGuardedSheetState(
                skipPartiallyExpanded = true,
            )
            fm.corus.android.ui.components.CorusModalBottomSheet(
                onDismissRequest = {
                    viewModel.logPostSuccessOthersDismissed("swipe")
                    showPostSuccessOthers = false
                    postSuccessOthers = null
                    viewModel.checkPostMilestonePaywall()
                },
                sheetState = othersSheetState,
                dragHandle = null,
                contentWindowInsets = { WindowInsets(0, 0, 0, 0) },
            ) {
                PostSuccessOthersSheet(
                    payload = others,
                    onDone = {
                        viewModel.logPostSuccessOthersDismissed("done")
                        showPostSuccessOthers = false
                        postSuccessOthers = null
                        viewModel.checkPostMilestonePaywall()
                    },
                    onOpenProfile = { user ->
                        viewModel.logPostSuccessOthersProfileTapped(
                            user.id,
                            others.analyticsMediaType,
                        )
                        showPostSuccessOthers = false
                        postSuccessOthers = null
                        navControllers[selectedTab]?.navigate(OtherProfileRoute(user.id))
                        viewModel.checkPostMilestonePaywall()
                    },
                    onFollow = { viewModel.followFromPostSuccessOthers(it) },
                    onLike = { postId, nowLiked ->
                        viewModel.likeFromPostSuccessOthers(
                            postId = postId,
                            nowLiked = nowLiked,
                            mediaType = others.analyticsMediaType,
                        )
                    },
                    onSeeAll = {
                        val track = others.media.track
                        val movie = others.media.movie
                        viewModel.logPostSuccessOthersSeeAllTapped(others.analyticsMediaType)
                        showPostSuccessOthers = false
                        postSuccessOthers = null
                        when {
                            track != null -> navControllers[selectedTab]?.navigate(track.toSongDetailRoute())
                            movie != null -> navControllers[selectedTab]?.navigate(movie.toFilmDetailRoute())
                        }
                        viewModel.checkPostMilestonePaywall()
                    },
                )
            }
        }
    }
    // ── Club Offer Sheet ──
    if (showClubOffer) {
        val clubSheetState = fm.corus.android.ui.components.rememberGuardedSheetState()
        fm.corus.android.ui.components.CorusModalBottomSheet(
            onDismissRequest = { showClubOffer = false },
            sheetState = clubSheetState,
            dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
        ) {
            CorusSystemBars()
            BackHandler { showClubOffer = false }
            CymbalClubOfferSheet(
                source = clubOfferSource,
                onPurchaseSuccess = {
                    if (clubOfferSource == PaywallSource.LIVE_HOST) liveViewModel.refreshSetupHostingAccess(resumeEntry = true)
                },
                onDismiss = { showClubOffer = false },
            )
        }
    }

    LivePresentation(
        liveState, liveViewModel,
        reviewPrompt = reviewPrompt,
        roomExpansion = liveRoomExpansion,
        parkInsetPx = if (citySheetOpen) 0f else tabBarHeightPx,
        showMini = !citySheetOpen,
        profileDetails = { uid, close ->
            // This overlay is outside the tab content's Live navigation provider.
            CompositionLocalProvider(LocalLiveNavigation provides liveNavigation) {
                LiveProfileSheet(
                    userId = uid,
                    initialProfile = liveViewModel.profilePreview(uid),
                    mainTabViewModel = viewModel,
                    onDismiss = close,
                )
            }
        },
        setlistNavController = navControllers[selectedTab],
        songDetails = { route, close ->
            val songNav = rememberNavController()
            fun leaveSheetFor(action: () -> Unit) {
                close()
                liveViewModel.minimize()
                action()
            }
            CorusModalBottomSheet(
                onDismissRequest = close,
                sheetState = rememberGuardedSheetState(skipPartiallyExpanded = true),
            ) {
                CorusSystemBars()
                NavHost(songNav, startDestination = route, modifier = Modifier.fillMaxHeight(.94f)) {
                    composable<SongDetailRoute> { entry ->
                        SongDetailDestination(
                            route = entry.toRoute<SongDetailRoute>(),
                            onBack = close,
                            onNavigateToUser = { uid ->
                                leaveSheetFor { navControllers[selectedTab]?.navigate(OtherProfileRoute(uid)) }
                            },
                            onNavigateToPost = { id ->
                                leaveSheetFor { navControllers[selectedTab]?.navigate(PostDetailRoute(id)) }
                            },
                            onNavigateToCompose = { song -> leaveSheetFor { viewModel.setPreSelectedTrack(song) } },
                            onNavigateToArtist = if (artistPagesEnabled) { route ->
                                leaveSheetFor { navControllers[selectedTab]?.navigate(route) }
                            } else null,
                            onNavigateToAlbum = if (artistPagesEnabled) { route ->
                                leaveSheetFor { navControllers[selectedTab]?.navigate(route) }
                            } else null,
                            inSheet = true,
                        )
                    }
                }
            }
        },
    )

    // Save cap toast/snackbar host (overlay above content, inside outer Box).
    androidx.compose.material3.SnackbarHost(
        hostState = saveCapSnackbarHost,
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 56.dp)
            .align(Alignment.TopCenter),
    )

    // Chrome-level loading HUD — sits above the tabs + mini-player so the
    // dim covers the whole window. Shared by music-service link-out and
    // Search destination resolve (album / artist). Deferred so a fast
    // resolve never flashes a spinner before the page push.
    ChromeLoadingHud(
        visible = isResolvingLinkOut || isResolvingDestination || isResolvingQobuz,
        message = if (isResolvingQobuz) "Loading Qobuz..." else null,
        modifier = Modifier.zIndex(5f),
    )
    if (qobuzMessage != null) androidx.compose.material3.AlertDialog(
        onDismissRequest = { fm.corus.android.domain.QobuzLinks.dismissMessage() },
        title = { Text("Qobuz") }, text = { Text(qobuzMessage.orEmpty()) },
        confirmButton = { androidx.compose.material3.TextButton(onClick = { fm.corus.android.domain.QobuzLinks.dismissMessage() }) { Text("OK") } },
    )

    if (showPlayerQueue) {
        FullPlayerQueueSheet(
            nowPlayingManager = viewModel.nowPlayingManager,
            onDismiss = { showPlayerQueue = false },
        )
    }

    LaunchedEffect(playerSharePost?.id) {
        val post = playerSharePost ?: return@LaunchedEffect
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_TEXT, "https://corus.fm/post/${post.id}")
        }
        runCatching {
            context.startActivity(android.content.Intent.createChooser(send, null))
        }
        playerSharePost = null
    }

    playerLikesPostId?.let { postId ->
        LikesBottomSheet(
            postId = postId,
            onDismiss = { playerLikesPostId = null },
            onNavigateToUser = { userId ->
                playerLikesPostId = null
                playerScope.launch {
                    if (playerExpansion.isExpandedOrExpanding) {
                        playerExpansion.collapse()
                    }
                    navControllers[selectedTab]?.navigate(OtherProfileRoute(userId))
                }
            },
        )
    }

    // Comments sheet hosted at the root so it covers the tab bar (full iOS parity) and
    // sees the real window insets. Navigation routes through the active tab's controller.
    commentPostId?.let { postId ->
        val navController = navControllers[selectedTab]
        // CorusDraggableSheet is an in-window overlay (not a Dialog). The expanding
        // player (z=1) and tab bar (z=2) must sit underneath it, or "Add a comment"
        // from the full player appears to do nothing.
        //
        // Destinations opened from a comment must also collapse the expanding
        // player — otherwise navigation lands under the full-player chrome and
        // song/film attachment taps look inert (iOS dismisses the player too).
        fun navigateFromComments(navigate: () -> Unit) {
            playerScope.launch {
                if (playerExpansion.isExpandedOrExpanding) {
                    playerExpansion.collapse()
                }
                navigate()
            }
        }
        Box(modifier = Modifier.fillMaxSize().zIndex(3f)) {
            CommentsBottomSheet(
                postId = postId,
                // onDismiss is what removes the sheet (commentPostId = null). The nav callbacks
                // below only navigate — CommentsBottomSheet animates the sheet closed first and
                // the close reaching Hidden fires onDismiss, so they must NOT clear it here (that
                // would yank the sheet instantly and skip the animation).
                onDismiss = {
                    commentPostId = null
                    commentSheetAutoFocus = false
                    commentReplyToId = null
                    commentsRefreshSignal += 1
                },
                onNavigateToUser = { userId ->
                    navigateFromComments { navController?.navigate(OtherProfileRoute(userId)) }
                },
                onNavigateToSong = { track ->
                    navigateFromComments { navController?.navigate(track.toSongDetailRoute()) }
                },
                onNavigateToFilm = { movie ->
                    navigateFromComments { navController?.navigate(movie.toFilmDetailRoute()) }
                },
                onNavigateToHashtag = { hashtag ->
                    navigateFromComments { navController?.navigate(HashtagFeedRoute(hashtag)) }
                },
                // Same gating as the DM entity bubbles: with artist pages off the
                // comment attachment card renders but its tap stays inert.
                onNavigateToArtist = if (artistPagesEnabled) {
                    { artist ->
                        navigateFromComments {
                            navController?.navigate(
                                ArtistPageRoute(artist.artistId, artist.artistName, artist.artistImageURL),
                            )
                        }
                    }
                } else null,
                onNavigateToAlbum = if (artistPagesEnabled) {
                    { album ->
                        navigateFromComments {
                            navController?.navigate(
                                AlbumPageRoute(
                                    album.albumId, album.albumTitle, album.albumArtistName,
                                    album.albumCoverURL, album.albumYear?.toIntOrNull(),
                                ),
                            )
                        }
                    }
                } else null,
                onNavigateToDirector = if (artistPagesEnabled) {
                    { director ->
                        navigateFromComments {
                            navController?.navigate(
                                DirectorPageRoute(director.directorId, director.directorName, director.directorImageURL),
                            )
                        }
                    }
                } else null,
                autoFocusInput = commentSheetAutoFocus,
                initialReplyToCommentId = commentReplyToId,
            )
        }
    }

    FullScreenPhotoViewer(
        photo = expandedPhoto,
        onDismiss = { expandedPhoto = null },
    )

    // Windowed toast host (Popup) — above player / tab bar / in-window sheets.
    fm.corus.android.ui.components.ToastHost(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(10f),
    )

    } // end outer Box
}

@Composable
private fun TabContent(visible: Boolean, content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .then(if (!visible) Modifier.offset(x = 9999.dp) else Modifier)
    ) {
        // Tell descendants (notably an immersive header's status-bar control) whether
        // this tab is the one on screen — every tab NavHost stays composed even while
        // parked off-screen, so composition alone can't tell them apart.
        CompositionLocalProvider(LocalContainingTabSelected provides visible) {
            content()
        }
    }
}

/**
 * Badge count on the Activity tab icon.
 *
 * Messages has its own unread-DM badge, so Activity shows notifications only.
 */
internal fun notificationTabBadge(notificationCount: Int): Int = notificationCount

/**
 * Floor for the gesture-navigation strip under the tab bar. 24dp is what AOSP
 * (and Pixel) report for `navigationBars` in gesture mode; several OEMs report a
 * thinner strip, which leaves the tab labels crowding the gesture handle.
 */
private val MinGestureNavPadding = 24.dp

/**
 * Bottom padding for the tab bar, given the system-reported `navigationBars` inset.
 *
 * `navigationBarsPadding()` alone hands the spacing to the OEM, and the reported
 * gesture inset varies per manufacturer, so the same build looks roomy on Pixel and
 * cramped elsewhere. Flooring it normalizes gesture mode without touching anything
 * else:
 *  - 3-button nav reports ~48dp, comfortably above the floor, so it is unchanged.
 *  - A 0 inset means no gesture handle is drawn at all (e.g. Samsung with the
 *    gesture hint hidden). There is nothing to clear, so we add nothing rather
 *    than opening a dead 24dp gap.
 */
internal fun gestureNavBottomPadding(navInset: Dp): Dp =
    if (navInset <= 0.dp) 0.dp else maxOf(navInset, MinGestureNavPadding)

internal fun tabContentBottomPadding(frosted: Boolean, chromeHeight: Dp, scaffoldBottom: Dp): Dp =
    if (frosted) chromeHeight else scaffoldBottom

@Composable
internal fun CorusBottomBar(
    selectedTab: CorusTab,
    notificationTabBadgeCount: Int,
    onTabSelected: (CorusTab) -> Unit,
    frosted: Boolean = false,
    unreadMessageCount: Int = 0,
    // Overridable so tests can drive the nav strip; Robolectric always reports 0.
    navInset: Dp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding(),
) {
    Column {
        // Top divider line. Hidden while frosted so the glass reads as one
        // continuous surface with content blurring under it (no hard hairline).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(if (frosted) Color.Transparent else CorusColors.Divider)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                // Transparent while frosted so the shared Haze layer shows through the
                // whole bar AND the Android nav-bar strip (navigationBarsPadding keeps
                // this background extended down into that strip).
                .background(if (frosted) Color.Transparent else CorusColors.Background)
                .padding(top = CorusSpacing.sm)
                // Same job navigationBarsPadding() did (extend the bar down through
                // the nav strip and consume that inset), but with a floor so the
                // gesture handle gets Pixel-like clearance on every OEM. See
                // [gestureNavBottomPadding].
                .consumeWindowInsets(WindowInsets.navigationBars)
                .padding(bottom = gestureNavBottomPadding(navInset)),
            // Center every slot against the full bar height so the "+" lines up with
            // the icon+label stack of the other tabs (the tab items are the tallest
            // children, so centering doesn't move them — it only drops the "+" to
            // their shared vertical center instead of floating above the labels).
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Each slot gets an equal weight(1f) so the bar is divided into five
            // identical columns. This keeps the center "+" mathematically centered
            // regardless of how wide each label renders (e.g. "Activity"/"Profile"
            // are wider than "Feed"/"Search"). Arrangement.SpaceEvenly was sizing
            // slots to their intrinsic label width, which pushed "+" off-center.
            TabItem(
                icon = if (selectedTab == CorusTab.FEED) CorusTab.FEED.selectedIcon else CorusTab.FEED.unselectedIcon,
                label = stringResource(CorusTab.FEED.labelRes),
                isSelected = selectedTab == CorusTab.FEED,
                onClick = { onTabSelected(CorusTab.FEED) },
                modifier = Modifier.weight(1f),
            )
            TabItem(
                icon = if (selectedTab == CorusTab.EXPLORE) CorusTab.EXPLORE.selectedIcon else CorusTab.EXPLORE.unselectedIcon,
                label = stringResource(CorusTab.EXPLORE.labelRes),
                isSelected = selectedTab == CorusTab.EXPLORE,
                onClick = { onTabSelected(CorusTab.EXPLORE) },
                modifier = Modifier.weight(1f),
            )
            TabItem(
                icon = if (selectedTab == CorusTab.MESSAGES) CorusTab.MESSAGES.selectedIcon else CorusTab.MESSAGES.unselectedIcon,
                label = stringResource(CorusTab.MESSAGES.labelRes),
                isSelected = selectedTab == CorusTab.MESSAGES,
                badgeCount = unreadMessageCount,
                onClick = { onTabSelected(CorusTab.MESSAGES) },
                modifier = Modifier.weight(1f),
                // Material Send points right; -45° matches iOS paperplane (nose up-right).
                iconRotation = -45f,
                iconYOffset = (-2).dp,
                badgeXOffset = 2.dp,
            )
            TabItem(
                icon = if (selectedTab == CorusTab.NOTIFICATIONS) CorusTab.NOTIFICATIONS.selectedIcon else CorusTab.NOTIFICATIONS.unselectedIcon,
                label = stringResource(CorusTab.NOTIFICATIONS.labelRes),
                isSelected = selectedTab == CorusTab.NOTIFICATIONS,
                badgeCount = notificationTabBadgeCount,
                onClick = { onTabSelected(CorusTab.NOTIFICATIONS) },
                modifier = Modifier.weight(1f),
                badgeXOffset = 4.dp,
            )
            TabItem(
                icon = if (selectedTab == CorusTab.PROFILE) CorusTab.PROFILE.selectedIcon else CorusTab.PROFILE.unselectedIcon,
                label = stringResource(CorusTab.PROFILE.labelRes),
                isSelected = selectedTab == CorusTab.PROFILE,
                onClick = { onTabSelected(CorusTab.PROFILE) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun TabItem(
    icon: ImageVector,
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    iconRotation: Float = 0f,
    iconYOffset: Dp = 0.dp,
    badgeXOffset: Dp = 2.dp,
) {
    val color = if (isSelected) CorusColors.Accent else CorusColors.Secondary

    Column(
        modifier = modifier
            .defaultMinSize(minHeight = CorusSpacing.touchTarget)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier.size(30.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier
                    .size(24.dp)
                    .offset(y = iconYOffset)
                    .rotate(iconRotation),
                tint = color,
            )
            if (badgeCount > 0) {
                val badgeText = if (badgeCount > 99) "99+" else "$badgeCount"
                val isWide = badgeText.length > 1
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = badgeXOffset, y = 2.dp)
                        .defaultMinSize(minWidth = 16.dp, minHeight = 16.dp)
                        .background(Color.Red, CircleShape)
                        .padding(horizontal = if (isWide) 4.dp else 0.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = badgeText,
                        color = Color.White,
                        fontSize = 10.sp,
                        lineHeight = 10.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                        style = LocalTextStyle.current.copy(
                            platformStyle = PlatformTextStyle(includeFontPadding = false),
                        ),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(CorusSpacing.xxs))

        Text(
            text = label,
            style = CorusFont.tabLabel,
            color = color,
        )
    }
}
