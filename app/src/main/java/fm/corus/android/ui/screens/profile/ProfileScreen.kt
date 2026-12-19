package fm.corus.android.ui.screens.profile

import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.components.rememberGuardedSheetState

import fm.corus.android.ui.components.CorusModalBottomSheet
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.ui.res.painterResource
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size

import fm.corus.android.data.model.CymbalPost
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.data.model.MediaType
import fm.corus.android.data.model.ProfileTabPreferences
import fm.corus.android.data.remote.CloudFunctionsDataSource
import fm.corus.android.domain.HapticManager
import fm.corus.android.domain.ProfileHeaderStylePolicy
import fm.corus.android.ui.LocalHapticManager
import android.graphics.Bitmap
import fm.corus.android.ui.screens.live.LiveCreateButton
import fm.corus.android.ui.screens.live.LiveSaveItem
import fm.corus.android.ui.screens.live.liveDisplayArtwork
import fm.corus.android.ui.screens.live.LocalLiveNavigation
import fm.corus.android.ui.components.AvatarCropView
import fm.corus.android.ui.components.LocalContainingTabSelected
import fm.corus.android.ui.components.FrostedStatusStrip
import fm.corus.android.ui.components.contentHazeSource
import fm.corus.android.ui.components.rememberImmersiveHeaderState
import fm.corus.android.ui.components.ExpandableBioText
import fm.corus.android.ui.components.FullScreenAvatarOverlay
import fm.corus.android.ui.components.SelfieCaptureScreen
import fm.corus.android.ui.components.ShimmerAsyncImage
import fm.corus.android.ui.components.uriToBitmap
import fm.corus.android.ui.components.ProfileShareAnalytics
import fm.corus.android.ui.components.ShareMediaSheet
import fm.corus.android.ui.components.ShareMediaSubject
import fm.corus.android.ui.components.ShareProfileSubject
import fm.corus.android.ui.components.shareCardPreviewUrl
import fm.corus.android.ui.components.ToastManager
import fm.corus.android.ui.components.ProfileArtistLinkCard
import fm.corus.android.ui.components.UserAvatarView
import fm.corus.android.ui.components.UsernameWithFlair
import fm.corus.android.ui.navigation.ArtistPageRoute
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.CorusSystemBars
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import fm.corus.android.ui.util.formattedCount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Whether the profile PLAYLIST button should be enabled for the given tab.
 * A playlist is a music playlist, so:
 *  - Music (0): enabled when the user has posted at least one track.
 *  - Film (1): always disabled — films can't go in a music playlist.
 *  - Likes (2) / Saves (3): enabled only once that list has loaded and is
 *    non-empty, so the button doesn't sit enabled over an empty tab and
 *    doesn't flicker while the list is still loading.
 */
/**
 * Own-profile share placement trial (matches iOS `ProfileSharePlacementTrial`).
 * `true`  → Edit + Share pills; playlist icon left of settings in the title row.
 * `false` → restore Edit + Playlist labeled row; settings-only title trailing.
 */
private const val USE_ACTION_ROW_SHARE = true

internal fun profilePlaylistEnabled(
    selectedSegment: Int,
    hasTrackPosts: Boolean,
    likedCount: Int,
    savedCount: Int,
    isLoadingLiked: Boolean,
    isLoadingSaved: Boolean,
): Boolean = when (selectedSegment) {
    0 -> hasTrackPosts
    1 -> false
    2 -> !isLoadingLiked && likedCount > 0
    3 -> !isLoadingSaved && savedCount > 0
    else -> false
}

@Composable
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
fun ProfileScreen(
    viewModel: ProfileViewModel = hiltViewModel(),
    scrollToTopTrigger: Int = 0,
    tabActivationTrigger: Int = 0,
    onNavigateToSettings: () -> Unit = {},
    onNavigateToMap: (String) -> Unit = {},
    onNavigateToFollowList: (String, Boolean, String, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onNavigateToLiveSaves: (userId: String, username: String, itemId: String, filter: ProfileMediaFilter) -> Unit = { _, _, _, _ -> },
    onNavigateToProfileFeed: (userId: String, username: String, postId: String, segment: Int) -> Unit = { _, _, _, _ -> },
    onNavigateToPost: (String) -> Unit = {},
    onNavigateToClub: () -> Unit = {},
    onOpenCompose: (String) -> Unit = {},
    onNavigateToArtist: ((ArtistPageRoute) -> Unit)? = null,
) {
    val context = androidx.compose.ui.platform.LocalContext.current

    // Match the 16pt horizontal inset in iOS ProfileHeaderView.
    val headerHPad = CorusSpacing.lg
    val headerAvatarSize = 88.dp
    // Align the avatar and bio with the actions and other-profile header.
    val avatarHPad = headerHPad
    val usernameStartPad = avatarHPad
    val usernameEndPad = avatarHPad

    val profile by viewModel.profile.collectAsState()
    val collectionModel: ProfileCollectionViewModel = hiltViewModel()
    val collectionRevision by collectionModel.flags.revision.collectAsState()
    val showCollection = collectionRevision.let { collectionModel.visible(profile?.id.orEmpty()) }
    val showHeaderStyle = ProfileHeaderStylePolicy.visible(
        styleEnabled = collectionModel.flags.profileHeaderStyleEnabled,
        collectionVisible = showCollection,
        isOwnProfile = profile?.id == collectionModel.viewer && (profile?.cymbalCount ?: 0) > 0,
    )
    val linkedArtist by viewModel.linkedArtist.collectAsState()
    val mapCity by viewModel.mapCity.collectAsState()
    val mapCityResolved by viewModel.mapCityResolved.collectAsState()
    val pendingAvatarBytes by viewModel.pendingAvatarBytes.collectAsState()
    val pagePosts by viewModel.posts.collectAsState()
    val pinnedTrack by viewModel.pinnedTrack.collectAsState()
    val posts = remember(pagePosts, pinnedTrack) {
        pagePosts.featuring(pinnedTrack)
    }
    val musicService by viewModel.musicServicePreference.current.collectAsState()
    var showPlaylistAlert by remember { mutableStateOf(false) }
    var showPlaylistChooser by remember { mutableStateOf(false) }
    // Playlist export isn't available for YouTube Music yet, so a YT Music viewer
    // gets an explainer that offers a Spotify playlist instead (mirrors the feed).
    var showYouTubeMusicPlaylistExplainer by remember { mutableStateOf(false) }
    val likedPosts by viewModel.likedPosts.collectAsState()
    val savedPosts by viewModel.savedPosts.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val hasLoadError by viewModel.hasLoadError.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val isLoadingLiked by viewModel.isLoadingLiked.collectAsState()
    val isLoadingSaved by viewModel.isLoadingSaved.collectAsState()
    val isLoadingFilms by viewModel.isLoadingFilms.collectAsState()
    val hasFetchedFilmPage by viewModel.hasFetchedFilmPage.collectAsState()
    val isLoadingSongs by viewModel.isLoadingSongs.collectAsState()
    val hasFetchedSongPage by viewModel.hasFetchedSongPage.collectAsState()
    val isClubMember by viewModel.isClubMember.collectAsState()
    val hasFullAccess by viewModel.hasFullAccess.collectAsState()
    val isSavingStyle by viewModel.isSavingStyle.collectAsState()
    val engagementStates by viewModel.engagementStates.collectAsState()
    val likesSavesFilter by viewModel.likesSavesFilter.collectAsState()
    val live = LocalLiveNavigation.current
    val liveSaves = live?.state?.mixedSaves?.filter { it.matches(likesSavesFilter) }

    // Whether the Likes/Saves filter dropdown is open.
    var filterMenuExpanded by remember { mutableStateOf(false) }
    // The user's explicit choice once they've tapped a tab. While null, the
    // selected tab is derived synchronously from the profile data so the
    // first frame after load already lands on the right tab — no flicker
    // from MUSIC to FILM after a recomposition.
    var userSelectedSegment by rememberSaveable { mutableStateOf<Int?>(null) }
    val rawHasMore by viewModel.hasMore.collectAsState()
    val hasMoreMixedPosts = rawHasMore[0] ?: true
    val mediaTabs = profile?.visibleMediaTabIndices() ?: listOf(0, 1)
    val visibleLogicalTabs = mediaTabs + listOf(2, 3)
    val selectedSegment = (userSelectedSegment
        ?: profile?.preferredProfileSegmentFromPosts(posts, hasMoreMixedPosts)
        ?: 0).let { current ->
        if (current in visibleLogicalTabs) current else visibleLogicalTabs.first()
    }
    val usingMixedSaves = selectedSegment == 3 && liveSaves != null
    LaunchedEffect(selectedSegment, profile?.id, live?.state?.access?.saves) {
        if (selectedSegment == 3) live?.viewModel?.loadMixedSaves(reset = true)
    }
    // Render full 2:3 posters (not square crops) when the grid is films-only:
    // the Film tab, or a Likes/Saves grid filtered to Film.
    val showPosterGrid = selectedSegment == 1 ||
        ((selectedSegment == 2 || selectedSegment == 3) && likesSavesFilter == ProfileMediaFilter.FILM)
    var isFeaturedArtReady by rememberSaveable { mutableStateOf(false) }
    var didRevealFromSkeleton by remember { mutableStateOf(false) }
    var showStylePicker by remember { mutableStateOf(false) }
    var showEditProfile by rememberSaveable { mutableStateOf(false) }
    // Mirrors iOS ProfileView.lastStylePage — reopen on the page they left.
    var lastStylePage by rememberSaveable { mutableStateOf<Int?>(null) }
    var showClubOffer by remember { mutableStateOf(false) }
    var clubOfferSource by remember { mutableStateOf(fm.corus.android.ui.screens.subscription.PaywallSource.DEFAULT) }
    var clubPlaylistTrialContext by remember {
        mutableStateOf<fm.corus.android.domain.PlaylistTrialField?>(null)
    }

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

    // After the user creates a post, jump to the tab that surfaces it (Music or
    // Film) so they actually see what they just posted — e.g. posting a film
    // while on the Music tab now switches to Film instead of looking like nothing
    // happened.
    LaunchedEffect(Unit) {
        viewModel.switchToSegment.collect { segment ->
            userSelectedSegment = segment
            isFeaturedArtReady = false
            viewModel.loadSegment(segment)
        }
    }

    val sheetState = rememberGuardedSheetState(skipPartiallyExpanded = true)
    val clubSheetState = fm.corus.android.ui.components.rememberGuardedSheetState()

    // Avatar context menu state
    var showAvatarMenu by remember { mutableStateOf(false) }
    var showFullScreenAvatar by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    var profileShareEntryPoint by remember { mutableStateOf("unknown") }
    val recentShareContacts by viewModel.recentShareContacts.collectAsState()
    val shareSearchResults by viewModel.shareSearchResults.collectAsState()
    val isShareSearching by viewModel.isShareSearching.collectAsState()
    val isLoadingShareContacts by viewModel.isLoadingShareContacts.collectAsState()
    var cropBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showSelfieCapture by remember { mutableStateOf(false) }
    val decodeScope = rememberCoroutineScope()

    // Playlist affordance — shared by the title-row icon (trial) and the
    // action-row capsule (legacy). Hoisted so the header can call the same tap
    // path the old PLAYLIST button used.
    val playlistSource = when (selectedSegment) {
        2 -> CloudFunctionsDataSource.ProfilePlaylistSource.Likes
        3 -> CloudFunctionsDataSource.ProfilePlaylistSource.Saves
        else -> CloudFunctionsDataSource.ProfilePlaylistSource.Posts
    }
    val hasSongs = profilePlaylistEnabled(
        selectedSegment = selectedSegment,
        hasTrackPosts = posts.any { it.mediaType == MediaType.TRACK },
        likedCount = likedPosts.size,
        savedCount = savedPosts.size,
        isLoadingLiked = isLoadingLiked,
        isLoadingSaved = isLoadingSaved,
    )
    val isGeneratingPlaylist by viewModel.nowPlayingManager.isGeneratingPlaylist.collectAsState()
    val playlistError by viewModel.nowPlayingManager.playlistError.collectAsState()
    LaunchedEffect(playlistError) {
        if (playlistError != null) {
            ToastManager.show(playlistError!!)
            viewModel.nowPlayingManager.clearPlaylistError()
        }
    }

    fun presentProfileShare(entryPoint: String = "action_row") {
        profileShareEntryPoint = entryPoint
        if (viewModel.profileShareEnabled) {
            showShareSheet = true
        } else {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "https://corus.fm/u/${profile?.username.orEmpty()}")
            }
            try {
                context.startActivity(Intent.createChooser(shareIntent, null))
            } catch (_: Exception) { }
        }
    }

    fun handlePlaylistTap() {
        if (!hasSongs) {
            ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.profile_toast_no_songs_for_playlist))
        } else if (viewModel.shouldPaywallOwnProfilePlaylist()) {
            clubOfferSource = fm.corus.android.ui.screens.subscription.PaywallSource.PLAYLIST_LIMIT
            clubPlaylistTrialContext = fm.corus.android.domain.PlaylistTrialField.OwnProfile
            showClubOffer = true
        } else if (musicService == fm.corus.android.data.model.MusicService.YOUTUBE_MUSIC) {
            if (fm.corus.android.domain.youtubeMusicIntegrationEnabled()) { viewModel.generatePlaylist(playlistSource) } else { showYouTubeMusicPlaylistExplainer = true }
        } else if (fm.corus.android.domain.shouldOfferProfileFullExport(
                selectedSegment, profile?.trackCount, profile?.likesCount, profile?.savesCount ?: 0,
            )
        ) {
            showPlaylistChooser = true
        } else {
            val hasSoundCloud = playlistSource == CloudFunctionsDataSource.ProfilePlaylistSource.Posts
                && posts.any { it.isTrack && it.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD }
            if (fm.corus.android.domain.shouldShowSpotifyPlaylistAlert(musicService, hasSoundCloud, fm.corus.android.domain.youtubeMusicIntegrationEnabled())) {
                showPlaylistAlert = true
            } else {
                viewModel.generatePlaylist(playlistSource)
            }
        }
    }

    // In-app selfie camera — Samsung One UI ignores the front-camera intent extras,
    // so we capture in-app via CameraX with LENS_FACING_FRONT forced (matches onboarding).
    val cameraPhotoFile = remember { File(context.cacheDir, "profile_camera_avatar.jpg") }
    val cameraPhotoUri = remember {
        FileProvider.getUriForFile(context, "${context.packageName}.provider", cameraPhotoFile)
    }

    // Photo picker launcher — opens crop screen before uploading.
    // Bitmap decode + EXIF rotation runs on IO dispatcher to keep the UI responsive.
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            decodeScope.launch {
                val bmp = withContext(Dispatchers.IO) { uriToBitmap(context, uri) }
                if (bmp != null) cropBitmap = bmp
                else ToastManager.show(context.getString(CorusStrings.photo_viewer_error))
            }
        }
    }

    // Profile stays composed off-screen. Seed the header from auth/disk
    // immediately; only apply posts when this tab is selected so the hidden
    // tree doesn't rebuild during first feed scroll. Matches iOS.
    val profileTabSelected = LocalContainingTabSelected.current
    LaunchedEffect(profileTabSelected) {
        if (profileTabSelected) viewModel.loadProfile()
    }

    // Film-primary profiles land on FILM without a tab tap, so loadSegment(1)
    // never runs. Kick the movie-only fetch on first composition and whenever
    // the derived tab is FILM after load — same as OtherProfileScreen.
    LaunchedEffect(selectedSegment, isLoading) {
        if (selectedSegment == 1 && !isLoading) {
            viewModel.loadFilmPageIfNeeded()
        }
    }

    val gridState = rememberLazyGridState()

    if ((isLoading && profile == null) || (viewModel.mapEnabled && !mapCityResolved)) {
        Column(modifier = Modifier.fillMaxSize()) {
            fm.corus.android.ui.components.SkeletonProfileView(
                reserveCityLine = viewModel.expectCityLine,
            )
            fm.corus.android.ui.components.SkeletonProfileGrid()
        }
        return
    }

    if (profile == null && hasLoadError) {
        fm.corus.android.ui.components.OfflineRetryState(
            modifier = Modifier.fillMaxSize(),
            onRetry = { viewModel.retryLoad() },
        )
        return
    }

    val currentProfile = profile ?: return
    var pinTarget by remember(currentProfile.id) { mutableStateOf<CymbalPost?>(null) }
    var pinOffer by remember { mutableStateOf(false) }
    var savingPin by remember { mutableStateOf(false) }
    // Warm bounded share artwork from the existing 30-post profile page. No count
    // query or larger profile fetch, and absolutely no V2 work while the flag is off.
    LaunchedEffect(currentProfile.id, currentProfile.cymbalCount, currentProfile.featuredTab, posts, viewModel.profileSharingV2) {
        if (viewModel.profileSharingV2 && currentProfile.cymbalCount >= 9) {
            val sharePosts = posts.distinctBy { it.id }.sortedByDescending { it.timestamp }.take(28)
            val required = if (currentProfile.cymbalCount >= 28) 28 else 9
            if (sharePosts.size >= required) {
                val warmProfile = ShareProfileSubject(currentProfile.id, currentProfile.username, currentProfile.displayName, null,
                    artworkUrls = sharePosts.map { it.displayImageLargeURL ?: it.displayImageURL ?: "" },
                    postCount = currentProfile.cymbalCount,
                    featuredMoviePosterUrl = if (currentProfile.featuredTab == "film")
                        sharePosts.filter { it.isMovie }.maxByOrNull { it.timestamp }?.let { it.displayImageLargeURL ?: it.displayImageURL }.orEmpty() else null)
                fm.corus.android.ui.components.ProfileShareArtCache.prepare(context, warmProfile)
            }
        }
    }

    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val hasMore = rawHasMore

    var lastScrollTrigger by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > lastScrollTrigger) {
            gridState.animateScrollToItem(0)
            lastScrollTrigger = scrollToTopTrigger
        }
    }

    // Featured-post like-count refresh on tab activation. The trigger is bumped
    // by MainTabScreen each time the profile tab is selected; the viewModel
    // applies a 60s throttle so frequent tab-switching doesn't spam reads.
    LaunchedEffect(tabActivationTrigger) {
        if (tabActivationTrigger > 0) {
            viewModel.refreshFeaturedPostsIfStale()
        }
    }

    // Infinite scroll: load more when near the bottom
    val shouldLoadMore by remember {
        derivedStateOf {
            val layoutInfo = gridState.layoutInfo
            val totalItems = layoutInfo.totalItemsCount
            val lastVisibleItem = layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            totalItems > 0 && lastVisibleItem >= totalItems - 6
        }
    }
    LaunchedEffect(shouldLoadMore, live?.state?.mixedSavesFailed, selectedSegment, liveSaves?.size) {
        if (shouldLoadMore && usingMixedSaves && live?.state?.mixedSavesHasMore == true && !live.state.mixedSavesFailed) {
            live.viewModel.loadMixedSaves()
        } else if (shouldLoadMore && !usingMixedSaves && hasMore[selectedSegment] == true && !isLoadingMore && !isLoading) {
            viewModel.loadMoreForSegment(selectedSegment)
        }
    }

    // Helper: populate cache and navigate to profile feed
    val navigateToFeed: (String) -> Unit = navigate@ { postId ->
        if (usingMixedSaves) {
            onNavigateToLiveSaves(currentProfile.id, currentProfile.username, postId, likesSavesFilter)
            return@navigate
        }
        val filteredForNav = when (selectedSegment) {
            0 -> posts.filter { it.mediaType == fm.corus.android.data.model.MediaType.TRACK }
            1 -> posts.filter { it.mediaType == fm.corus.android.data.model.MediaType.MOVIE }
            2 -> likedPosts
            3 -> savedPosts
            else -> posts
        }
        ProfileFeedCache.posts = filteredForNav
        ProfileFeedCache.hasMore = hasMore[selectedSegment] == true
        ProfileFeedCache.profileUser = currentProfile
        onNavigateToProfileFeed(
            currentProfile.id,
            currentProfile.username,
            postId,
            selectedSegment,
        )
    }

    val immersive = viewModel.immersiveArtistHeaderEnabled
    val frost = rememberImmersiveHeaderState(immersive)
    val haptics = LocalHapticManager.current
    val pullState = rememberPullToRefreshState()
    Box(modifier = frost.scaffoldModifier) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            // Mirrors iOS ProfileView.refreshable haptic.
            haptics.impact(HapticManager.ImpactStyle.LIGHT)
            viewModel.refreshProfile()
        },
        state = pullState,
        modifier = Modifier.fillMaxSize().then(frost.hazeSourceModifier()).contentHazeSource(),
        indicator = {
            PullToRefreshDefaults.Indicator(
                state = pullState,
                isRefreshing = isRefreshing,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = if (immersive) frost.statusBarPadding else 0.dp),
            )
        },
    ) {
    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
    ) {
        // All header content spans full width
        item(span = { GridItemSpan(3) }, key = "header_row") {
            Column {
                // Clear the frosted status strip so the header row sits below it.
                if (immersive) Spacer(Modifier.height(frost.statusBarPadding))
                // Reserve equal sides so the collection-era style shortcut keeps the title centered.
                val titleSideWidth = maxOf(
                    CorusSpacing.composePlusLeading + CorusSpacing.composePlusSide +
                        if (showHeaderStyle) CorusSpacing.md + CorusSpacing.composePlusSide else 0.dp,
                    CorusSpacing.profileStyleIcon + CorusSpacing.md +
                        CorusSpacing.profileSettingsIcon + CorusSpacing.composePlusLeading,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = CorusSpacing.headerTitleRowTop)
                        .height(CorusSpacing.headerTitleRowHeight),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier.width(titleSideWidth),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                    ) {
                        LiveCreateButton(onDefault = { onOpenCompose("track") })
                        if (showHeaderStyle) {
                            Box(
                                modifier = Modifier
                                    .size(CorusSpacing.composePlusSide)
                                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { showStylePicker = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(fm.corus.android.R.drawable.ic_profile_style_disc),
                                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.profile_cd_customize),
                                    tint = CorusColors.Club,
                                    modifier = Modifier.size(CorusSpacing.profileSettingsIcon),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center,
                    ) {
                            UsernameWithFlair(
                                username = currentProfile.username,
                                isBot = currentProfile.isBot,
                                isVerified = currentProfile.isVerified,
                                isClubMember = currentProfile.isClubMember,
                                flairStyle = currentProfile.flairStyle,
                                showAtPrefix = true,
                                style = CorusFont.displayName,
                                color = CorusColors.Text,
                                // Matches iOS own-profile title flair (14pt, +1pt y).
                                flairIconSize = 14.dp,
                                flairAssetSize = 18.dp,
                                flairYOffset = 1.dp,
                            )
                    }

                    Row(
                        modifier = Modifier
                            .width(titleSideWidth)
                            .padding(end = CorusSpacing.composePlusLeading),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md, Alignment.End),
                    ) {
                        if (showCollection) {
                            ProfileCollectionButton(currentProfile.id, size = CorusSpacing.profileSettingsIcon, buttonSide = CorusSpacing.profileStyleIcon, model = collectionModel,
                                knownEmptyProfile = !isLoading && !isRefreshing && !hasLoadError && !hasMoreMixedPosts && currentProfile.cymbalCount == 0 && posts.isEmpty(),
                                onFeed = { postId, segment ->
                                    ProfileFeedCache.profileUser = currentProfile
                                    onNavigateToProfileFeed(currentProfile.id, currentProfile.username, postId, segment)
                                })
                        } else if (currentProfile.cymbalCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(CorusSpacing.profileStyleIcon)
                                    .offset(y = 1.dp)
                                    .clickable(role = androidx.compose.ui.semantics.Role.Button) { showStylePicker = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    painter = painterResource(fm.corus.android.R.drawable.ic_profile_style_disc),
                                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.profile_cd_customize),
                                    tint = CorusColors.Club,
                                    modifier = Modifier.size(CorusSpacing.profileSettingsIcon),
                                )
                            }
                        }
                        Icon(
                            Icons.Filled.Settings,
                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.nav_settings),
                            tint = CorusColors.Secondary,
                            modifier = Modifier
                                .size(CorusSpacing.profileSettingsIcon)
                                .clickable(onClick = onNavigateToSettings),
                        )
                    }
                }
                Spacer(Modifier.height(CorusSpacing.md))
            }
        }

        item(span = { GridItemSpan(3) }, key = "avatar_stats") {
            Column {
                // ── Avatar + Stats Row ──
                val city = mapCity?.takeIf {
                    viewModel.mapEnabled && currentProfile.showCityOnProfile
                }
                val hasCity = !city?.label.isNullOrEmpty()
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = avatarHPad),
                    verticalAlignment = if (hasCity) Alignment.Top else Alignment.CenterVertically,
                ) {
                    // Large circular avatar with long-press context menu
                    Box {
                        UserAvatarView(
                            avatarURL = currentProfile.avatarURL,
                            displayName = currentProfile.displayName,
                            size = headerAvatarSize,
                            modifier = Modifier.combinedClickable(
                                onClick = { showAvatarMenu = true },
                                onLongClick = { showAvatarMenu = true },
                            ),
                            localAvatarOverride = pendingAvatarBytes,
                        )

                        DropdownMenu(
                            expanded = showAvatarMenu,
                            onDismissRequest = { showAvatarMenu = false },
                            containerColor = CorusColors.Background,
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(fm.corus.android.localization.CorusStrings.profile_avatar_take_photo), style = CorusFont.body, color = CorusColors.Text) },
                                onClick = {
                                    showAvatarMenu = false
                                    showSelfieCapture = true
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(fm.corus.android.localization.CorusStrings.profile_choose_from_library), style = CorusFont.body, color = CorusColors.Text) },
                                onClick = {
                                    showAvatarMenu = false
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            )
                            // Letter placeholder is not a photo — match iOS (`avatarURL != nil`).
                            // Include pending bytes so View Photo stays available right after upload.
                            if (!currentProfile.avatarURL.isNullOrBlank() || pendingAvatarBytes != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(fm.corus.android.localization.CorusStrings.profile_view_photo), style = CorusFont.body, color = CorusColors.Text) },
                                    onClick = {
                                        showAvatarMenu = false
                                        showFullScreenAvatar = true
                                    },
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(fm.corus.android.localization.CorusStrings.profile_share_profile_link), style = CorusFont.body, color = CorusColors.Text) },
                                onClick = {
                                    showAvatarMenu = false
                                    // Launch-dark: with profile_share_enabled ON, open the
                                    // in-app Corus share sheet (DM your profile + external
                                    // actions); OFF falls back to the native Android sheet.
                                    presentProfileShare("avatar_menu")
                                },
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(CorusSpacing.profileAvatarTextGap))

                    // Right side: stats + edit button
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = if (hasCity) 4.dp else 0.dp),
                            horizontalAlignment = Alignment.Start,
                        ) {
                        ProfileCityNameRow(
                            displayName = currentProfile.displayName,
                            cityLabel = city?.label,
                            onCityClick = city?.let { { onNavigateToMap(it.cityId) } },
                        )
                        Spacer(modifier = Modifier.height(if (hasCity) 8.dp else 4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Start,
                        ) {
                            val statMod = Modifier.weight(1f)
                            StatItem(
                                count = currentProfile.cymbalCount,
                                label = stringResource(
                                    if (currentProfile.cymbalCount == 1) fm.corus.android.localization.CorusStrings.post_noun
                                    else fm.corus.android.localization.CorusStrings.profile_stat_coruses,
                                ),
                                instagram = true,
                                modifier = statMod,
                            )
                            StatItem(
                                count = currentProfile.followerCount,
                                label = stringResource(fm.corus.android.localization.CorusStrings.hashtag_followers),
                                onClick = { onNavigateToFollowList(currentProfile.id, true, currentProfile.username, currentProfile.followerCount, currentProfile.followingCount) },
                                instagram = true,
                                modifier = statMod,
                            )
                            StatItem(
                                count = currentProfile.followingCount,
                                label = stringResource(fm.corus.android.localization.CorusStrings.profile_stat_following),
                                onClick = { onNavigateToFollowList(currentProfile.id, false, currentProfile.username, currentProfile.followerCount, currentProfile.followingCount) },
                                instagram = true,
                                modifier = statMod,
                            )
                        }
                    }
                }
            }
        }

        item(span = { GridItemSpan(3) }, key = "trophies") {
            TrophyCase(currentProfile, onPost = onNavigateToPost,
                onFeed = { postId, segment ->
                    ProfileFeedCache.profileUser = currentProfile
                    onNavigateToProfileFeed(currentProfile.id, currentProfile.username, postId, segment)
                })
        }

        item(span = { GridItemSpan(3) }, key = "bio") {
            Column {
                val hasUserInfo = currentProfile.bio.isNotBlank() ||
                    !currentProfile.website.isNullOrBlank()
                // iOS ProfileHeaderView: 8pt above bio/link, nothing extra
                // when both are empty (actions then sit 12pt under the avatar).
                if (hasUserInfo) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = usernameStartPad, end = usernameEndPad)
                        .padding(top = CorusSpacing.sm),
                ) {
                    if (currentProfile.bio.isNotBlank()) {
                        ExpandableBioText(
                            bio = currentProfile.bio,
                            maxCollapsedLines = 3,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    if (!currentProfile.website.isNullOrBlank()) {
                        if (currentProfile.bio.isNotBlank()) {
                            Spacer(modifier = Modifier.height(CorusSpacing.xxs))
                        }
                        val context = androidx.compose.ui.platform.LocalContext.current
                        Text(
                            text = currentProfile.website!!.removePrefix("https://").removePrefix("http://"),
                            // Bio size, not caption — the whole block reads as one paragraph (matches iOS).
                            style = CorusFont.bio,
                            color = CorusColors.Accent,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable {
                                val url = if (currentProfile.website!!.startsWith("http")) {
                                    currentProfile.website!!
                                } else {
                                    "https://${currentProfile.website}"
                                }
                                try {
                                    context.startActivity(
                                        android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
                                    )
                                } catch (_: Exception) { }
                            },
                        )
                    }
                }
                }

                run {
                    val editFull = stringResource(fm.corus.android.localization.CorusStrings.profile_button_edit)
                    val editShort = stringResource(fm.corus.android.localization.CorusStrings.profile_button_edit_short)
                    val shareFull = stringResource(fm.corus.android.localization.CorusStrings.profile_button_share)
                    val shareShort = stringResource(fm.corus.android.localization.CorusStrings.profile_button_share_short)
                    val actionStyle = profileActionButtonBaseStyle(
                        LocalConfiguration.current.screenWidthDp,
                    )
                    val textMeasurer = rememberTextMeasurer()
                    val density = LocalDensity.current
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = headerHPad)
                            .padding(
                                top = CorusSpacing.sm +
                                    if (hasUserInfo) 0.dp else CorusSpacing.profileEmptyInfoActionsExtra,
                            ),
                    ) {
                    val playlistWidth = CorusSpacing.profileActionHeight + CorusSpacing.sm * 2
                    val pillTextWidth = (maxWidth - playlistWidth - CorusSpacing.sm * 2) / 2 - CorusSpacing.sm * 2
                    val pillTextPx = with(density) { pillTextWidth.toPx() }
                    fun labelThatFits(full: String, short: String): String {
                        val measured = textMeasurer.measure(
                            text = full,
                            style = actionStyle,
                            maxLines = 1,
                            softWrap = false,
                        )
                        return if (measured.size.width <= pillTextPx) full else short
                    }
                    val editLabel = labelThatFits(editFull, editShort)
                    val shareLabel = labelThatFits(shareFull, shareShort)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .border(1.dp, CorusColors.Divider, RoundedCornerShape(50))
                                .clickable { showEditProfile = true }
                                .height(CorusSpacing.profileActionHeight)
                                .padding(horizontal = CorusSpacing.sm),
                            contentAlignment = Alignment.Center,
                        ) {
                            ShrinkToFitText(text = editLabel, style = actionStyle, color = CorusColors.Secondary)
                        }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .border(1.dp, CorusColors.Divider, RoundedCornerShape(50))
                                .clickable { presentProfileShare("action_row") }
                                .height(CorusSpacing.profileActionHeight)
                                .padding(horizontal = CorusSpacing.sm),
                            contentAlignment = Alignment.Center,
                        ) {
                            ShrinkToFitText(text = shareLabel, style = actionStyle, color = CorusColors.Secondary)
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .border(1.dp, CorusColors.Divider, RoundedCornerShape(50))
                                .clickable(enabled = !isGeneratingPlaylist) { handlePlaylistTap() }
                                .height(CorusSpacing.profileActionHeight)
                                .padding(horizontal = CorusSpacing.sm),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isGeneratingPlaylist) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = CorusColors.Secondary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.QueueMusic,
                                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.profile_playlist_button),
                                    modifier = Modifier
                                        .size(CorusSpacing.profileActionPlaylistIcon)
                                        .alpha(if (!hasSongs) 0.35f else 1f),
                                    tint = CorusColors.Secondary,
                                )
                            }
                        }
                    }
                    }
                }

                Spacer(modifier = Modifier.height(CorusSpacing.lg))
            }
        }

        val artist = linkedArtist
        if (viewModel.isProfileArtistLinkEnabled && artist != null) {
            item(span = { GridItemSpan(3) }, key = "artist_link") {
                ProfileArtistLinkCard(
                    artist = artist,
                    onArtistTap = {
                        viewModel.logProfileArtistLinkTapped(artist.id, currentProfile.id)
                        onNavigateToArtist?.invoke(
                            ArtistPageRoute(
                                artistId = artist.id,
                                name = artist.name.ifBlank { null },
                                imageUrl = artist.imageUrl,
                            ),
                        )
                    },
                )
            }
        }

        item(span = { GridItemSpan(3) }, key = "tabs") {
            Column {
                // ── Segment Control ──
                // Tabs are stored in *displayed* order. When the profile owner
                // has chosen Film as their featured tab, Film leads and Music
                // is second. selectedSegment stays in *logical* coords
                // (0=Music, 1=Film, 2=Likes, 3=Saves) so the existing
                // when-on-segment dispatch downstream is unchanged. We map
                // through `tabsOrder` here to translate displayed-tap → logical.
                val musicLabel = stringResource(fm.corus.android.localization.CorusStrings.profile_tab_music)
                val filmLabel = stringResource(fm.corus.android.localization.CorusStrings.profile_tab_film)
                val likesLabel = stringResource(fm.corus.android.localization.CorusStrings.profile_tab_likes)
                val savesLabel = stringResource(fm.corus.android.localization.CorusStrings.profile_tab_saves)
                val mediaTabs = profile?.visibleMediaTabIndices() ?: listOf(0, 1)
                val tabsOrder = mediaTabs + listOf(2, 3)
                val tabs = tabsOrder.map { logical ->
                    when (logical) {
                        0 -> musicLabel
                        1 -> filmLabel
                        2 -> likesLabel
                        else -> savesLabel
                    }
                }
                val tabSelectedColor = CorusColors.Text
                val tabUnselectedColor = CorusColors.Divider
                // Always show the Likes/Saves filter. Keeping the chevron
                // permanently present avoids a flash on bare profiles, where a
                // "does a second type exist" signal only settles after the page
                // loads. It's fine to offer it even when a type has zero items.
                val lensUseful = selectedSegment == 2 || selectedSegment == 3
                Row(
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    tabs.forEachIndexed { index, title ->
                        val logicalSegment = tabsOrder[index]
                        val isSelected = selectedSegment == logicalSegment
                        val isFilterable = logicalSegment == 2 || logicalSegment == 3
                        val showFilter = isFilterable && isSelected && lensUseful
                        Box(modifier = Modifier.weight(1f)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (showFilter) {
                                        // The whole active Likes/Saves tab is the
                                        // filter trigger.
                                        filterMenuExpanded = true
                                    } else {
                                        filterMenuExpanded = false
                                        haptics.impact(HapticManager.ImpactStyle.LIGHT)
                                        viewModel.resetLikesSavesLens()
                                        userSelectedSegment = logicalSegment
                                        isFeaturedArtReady = false
                                        viewModel.loadSegment(logicalSegment)
                                    }
                                }
                                .drawBehind {
                                    val strokeWidth = if (isSelected) 3.dp.toPx() else 0.5.dp.toPx()
                                    val lineColor = if (isSelected) tabSelectedColor else tabUnselectedColor
                                    drawLine(
                                        color = lineColor,
                                        start = Offset(0f, size.height),
                                        end = Offset(size.width, size.height),
                                        strokeWidth = strokeWidth,
                                    )
                                }
                                .padding(vertical = CorusSpacing.sm),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            ProfileTabLabel(
                                title = title,
                                isSelected = isSelected,
                                reservesChevron = isFilterable,
                                showChevron = showFilter,
                                activeIcon = when {
                                    !showFilter -> null
                                    likesSavesFilter == ProfileMediaFilter.MUSIC -> Icons.Filled.MusicNote
                                    likesSavesFilter == ProfileMediaFilter.FILM -> Icons.Filled.Movie
                                    else -> null
                                },
                            )
                        }
                        if (showFilter) {
                            DropdownMenu(
                                expanded = filterMenuExpanded,
                                onDismissRequest = { filterMenuExpanded = false },
                                modifier = Modifier.background(CorusColors.Background),
                            ) {
                                ProfileFilterMenuItem("All", ProfileMediaFilter.ALL, null, likesSavesFilter) {
                                    filterMenuExpanded = false
                                    viewModel.setLikesSavesFilter(it, logicalSegment)
                                }
                                ProfileFilterMenuItem("Music", ProfileMediaFilter.MUSIC, Icons.Filled.MusicNote, likesSavesFilter) {
                                    filterMenuExpanded = false
                                    viewModel.setLikesSavesFilter(it, logicalSegment)
                                }
                                ProfileFilterMenuItem("Film", ProfileMediaFilter.FILM, Icons.Filled.Movie, likesSavesFilter) {
                                    filterMenuExpanded = false
                                    viewModel.setLikesSavesFilter(it, logicalSegment)
                                }
                            }
                        }
                        }
                    }
                }
            }
        }

        item(span = { GridItemSpan(3) }, key = "featured") {
            Column {
                // Filter posts by segment
                val filteredPosts = when (selectedSegment) {
                    0 -> posts.filter { it.mediaType == fm.corus.android.data.model.MediaType.TRACK }
                    1 -> posts.filter { it.mediaType == fm.corus.android.data.model.MediaType.MOVIE }
                    2 -> likedPosts
                    3 -> savedPosts
                    else -> posts
                }

                // While the dedicated movie-only fetch is in flight, always
                // render the FeaturedMoviePosterView shell on the Film tab —
                // even if one film is already cached from the recency-sorted
                // initial page — so the view identity stays stable through
                // the loading→loaded transition (no remount, no shimmer
                // restart, no frame Image re-decode).
                val filmFetchPending = selectedSegment == 1 && (isLoadingFilms || !hasFetchedFilmPage)
                val filmFeaturedPost = if (selectedSegment == 1) filteredPosts.firstOrNull() else null

                // Hold the MUSIC tab on the skeleton (never the "No songs yet"
                // empty prompt) until the initial load or song backfill has
                // confirmed there are no songs. Includes isLoading so the
                // off-screen tab — auth-seeded profile, empty posts, fetch
                // deferred until selected — cannot flash the empty prompt on
                // first paint. Mirrors iOS isGridLoading + shouldHoldEmptyState.
                val songFetchPending = selectedSegment == 0 &&
                    ProfileTabPreferences.shouldHoldEmptyState(
                        isLoading = isLoading || isLoadingSongs,
                        hasFetchedPage = hasFetchedSongPage,
                        itemCount = filteredPosts.size,
                        totalCount = currentProfile.trackCount,
                    ) && (isLoading || isLoadingSongs || hasMoreMixedPosts)

                // ── Featured Post — only for Music/Film tabs (matching iOS) ──
                if (selectedSegment == 0 && songFetchPending) {
                    // No songs in the recency window yet — backfill is pending.
                    // Show the skeleton (covers featured + grid) instead of the
                    // empty prompt; the grid block below emits nothing for it.
                    fm.corus.android.ui.components.SkeletonProfileGrid(isFilmStyle = false)
                } else if (selectedSegment == 1 && (filmFetchPending || filmFeaturedPost != null)) {
                    val featuredEngagement = filmFeaturedPost?.let { engagementStates[it.id] }
                    fm.corus.android.ui.components.FeaturedMoviePosterView(
                        post = filmFeaturedPost,
                        frameStyle = currentProfile.frameStyle,
                        rainIntensity = if (filmFeaturedPost == null) fm.corus.android.data.model.RainIntensity.OFF else currentProfile.rainIntensity,
                        snowIntensity = if (filmFeaturedPost == null) fm.corus.android.data.model.SnowIntensity.OFF else currentProfile.snowIntensity,
                        discoIntensity = if (filmFeaturedPost == null) fm.corus.android.data.model.DiscoIntensity.OFF else currentProfile.visibleDiscoIntensity(LocalCorusDarkTheme.current),
                        likeCount = featuredEngagement?.likeCount ?: (filmFeaturedPost?.likeCount ?: 0),
                        isLiked = featuredEngagement?.isLiked ?: (filmFeaturedPost?.isLiked ?: false),
                        onLikeTap = { filmFeaturedPost?.let { viewModel.toggleLike(it.id) } },
                        onPostTap = { filmFeaturedPost?.let { navigateToFeed(it.id) } },
                    )
                } else if (filteredPosts.isNotEmpty() && selectedSegment == 0) {
                    val featuredPost = filteredPosts.first()
                    if (!isFeaturedArtReady) {
                        // Music featured: render off-screen to trigger image
                        // load, show skeleton on top (matches iOS .hidden() + ZStack).
                        Box {
                            Box(modifier = Modifier
                                .fillMaxWidth()
                                .alpha(0f)
                            ) {
                                fm.corus.android.ui.components.FeaturedCymbalView(
                                    post = featuredPost,
                                    vinylStyle = currentProfile.vinylStyle,
                                    musicService = musicService,
                                    onArtReady = { isFeaturedArtReady = true },
                                )
                            }
                            fm.corus.android.ui.components.SkeletonProfileGrid(
                                isFilmStyle = false,
                            )
                        }
                    } else {
                        val featuredEngagement = engagementStates[featuredPost.id]
                        val shouldStagger = !didRevealFromSkeleton
                        LaunchedEffect(Unit) { didRevealFromSkeleton = true }
                        fm.corus.android.ui.components.FeaturedCymbalView(
                            post = featuredPost,
                            pinned = pinnedTrack?.id == featuredPost.id,
                            onPinMenu = { pinTarget = featuredPost },
                            vinylStyle = currentProfile.vinylStyle,
                            musicService = musicService,
                            rainIntensity = currentProfile.rainIntensity,
                            snowIntensity = currentProfile.snowIntensity,
                            discoIntensity = currentProfile.visibleDiscoIntensity(LocalCorusDarkTheme.current),
                            likeCount = featuredEngagement?.likeCount ?: featuredPost.likeCount,
                            isLiked = featuredEngagement?.isLiked ?: featuredPost.isLiked,
                            onLikeTap = { viewModel.toggleLike(featuredPost.id) },
                            onSpotifyTap = {
                                val track = featuredPost.track
                                if (track.source == fm.corus.android.data.model.TrackSource.BANDCAMP) {
                                    track.bandcampLinkOutUrl?.takeIf { it.isNotBlank() }?.let {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                                    }
                                } else if (track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD) {
                                    track.soundcloudPermalinkUrl?.takeIf { it.isNotBlank() }?.let {
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                                    }
                                } else if (track.source == fm.corus.android.data.model.TrackSource.APPLEMUSIC) {
                                    val displayed = fm.corus.android.domain.SongPlayRouting.displayedLinkOutService(
                                        track.source,
                                        musicService,
                                        knownNotOnSpotify = track.notOnSpotify,
                                    )
                                    if (displayed == fm.corus.android.data.model.MusicService.SPOTIFY) {
                                        decodeScope.launch {
                                            val url = viewModel.resolveSpotifyFromAppleTrack(track)
                                            if (!url.isNullOrBlank()) {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                            }
                                        }
                                    } else {
                                        track.appleMusicURL?.takeIf { it.isNotBlank() }?.let {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                                        }
                                    }
                                } else if (musicService == fm.corus.android.data.model.MusicService.SPOTIFY) {
                                    val uri = track.spotifyURI.ifBlank { track.spotifyWebURL }
                                    if (uri.isNotBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
                                } else {
                                    decodeScope.launch {
                                        val url = viewModel.resolveServiceLinkUrl(track)
                                        if (!url.isNullOrBlank()) runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                    }
                                }
                            },
                            onPostTap = { navigateToFeed(featuredPost.id) },
                            staggerVinyl = shouldStagger,
                        )
                    }
                } else if ((if (usingMixedSaves) liveSaves.isNullOrEmpty() else filteredPosts.isEmpty()) && !isLoading
                    && !(selectedSegment == 2 && isLoadingLiked && currentProfile.likesCount != 0)
                    && !(selectedSegment == 3 && isLoadingSaved && currentProfile.savesCount != 0)
                ) {
                    // Empty state per segment (matching iOS)
                    when (selectedSegment) {
                        0 -> ProfileEmptyPrompt(
                            icon = Icons.Filled.Headphones,
                            title = stringResource(fm.corus.android.localization.CorusStrings.parity_7cc4c50bed35),
                            subtitle = stringResource(fm.corus.android.localization.CorusStrings.profile_empty_music_subtitle),
                            buttonText = stringResource(fm.corus.android.localization.CorusStrings.parity_f58d094c6ad7),
                            onButtonClick = { onOpenCompose("track") },
                        )
                        1 -> ProfileEmptyPrompt(
                            icon = Icons.Filled.Movie,
                            title = stringResource(fm.corus.android.localization.CorusStrings.parity_00ec7c4bb4f0),
                            subtitle = stringResource(fm.corus.android.localization.CorusStrings.profile_empty_film_subtitle),
                            buttonText = stringResource(fm.corus.android.localization.CorusStrings.parity_4702964a2944),
                            onButtonClick = { onOpenCompose("movie") },
                        )
                        2 -> ProfileEmptyPlaceholder(
                            icon = Icons.Filled.Favorite,
                            message = stringResource(
                                when (likesSavesFilter) {
                                    ProfileMediaFilter.MUSIC -> fm.corus.android.localization.CorusStrings.profile_empty_likes_music
                                    ProfileMediaFilter.FILM -> fm.corus.android.localization.CorusStrings.profile_empty_likes_films
                                    ProfileMediaFilter.ALL -> fm.corus.android.localization.CorusStrings.profile_empty_likes
                                }
                            ),
                        )
                        else -> ProfileEmptyPlaceholder(
                            icon = Icons.Filled.Bookmark,
                            message = stringResource(
                                when (likesSavesFilter) {
                                    ProfileMediaFilter.MUSIC -> fm.corus.android.localization.CorusStrings.profile_empty_saves_music
                                    ProfileMediaFilter.FILM -> fm.corus.android.localization.CorusStrings.profile_empty_saves_films
                                    ProfileMediaFilter.ALL -> fm.corus.android.localization.CorusStrings.profile_empty_saves
                                }
                            ),
                        )
                    }
                }
            }
        }

        // ── Album Art Grid (filtered) ──
        // Hide grid while featured art is loading (skeleton in header covers
        // both areas). Music-only: the FeaturedCymbalView wires onArtReady to
        // flip isFeaturedArtReady. The film featured view (FeaturedMoviePosterView)
        // has no such callback, so gating Film on this flag would leave the grid
        // permanently blank below the featured poster.
        val isFeaturedArtLoading = selectedSegment == 0 && !isFeaturedArtReady && posts.any {
            it.mediaType == fm.corus.android.data.model.MediaType.TRACK
        }
        val filmFetchPending = selectedSegment == 1 && (isLoadingFilms || !hasFetchedFilmPage)
        // Recomputed here (different LazyGrid scope than the featured block).
        // When pending, the featured block renders SkeletonProfileGrid which
        // already covers the grid region, so this block emits nothing — exactly
        // like the music isFeaturedArtLoading path above it.
        val songFetchPending = selectedSegment == 0 &&
            ProfileTabPreferences.shouldHoldEmptyState(
                isLoading = isLoading || isLoadingSongs,
                hasFetchedPage = hasFetchedSongPage,
                itemCount = posts.count { it.mediaType == fm.corus.android.data.model.MediaType.TRACK },
                totalCount = currentProfile.trackCount,
            ) && (isLoading || isLoadingSongs || hasMoreMixedPosts)
        // likesCount / savesCount land with the profile. When they're already 0,
        // skip the grid skeleton and show the empty state immediately.
        val isSegmentLoading = (selectedSegment == 2 && isLoadingLiked && likedPosts.isEmpty() && currentProfile.likesCount != 0)
            || (selectedSegment == 3 && isLoadingSaved && savedPosts.isEmpty() && currentProfile.savesCount != 0)

        if (isFeaturedArtLoading || songFetchPending) {
            // Music featured uses SkeletonProfileGrid in the header which covers the grid; emit nothing.
        } else if (filmFetchPending) {
            // FILM tab now uses the in-place FeaturedMoviePosterView shell, so we
            // need to render grid skeleton cells here (header doesn't cover them).
            items(6) { index ->
                val transition = rememberInfiniteTransition(label = "filmSkeletonPulse")
                val alpha by transition.animateFloat(
                    initialValue = 0.85f,
                    targetValue = 0.3f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 750, easing = EaseInOut),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(offsetMillis = (index + 3) * 80),
                    ),
                    label = "filmSkeletonAlpha",
                )
                Box(
                    modifier = Modifier
                        .aspectRatio(2f / 3f)
                        .background(CorusColors.Skeleton.copy(alpha = alpha)),
                )
            }
        } else if (isSegmentLoading) {
            // Skeleton grid cells while likes/saves load (matching iOS)
            items(15) { index ->
                // Per-cell pulse staggered by index, matching iOS SkeletonAlbumGridCell.
                // Adjacent cells sit at different opacities so grid boundaries stay visible
                // without any inter-cell spacing.
                val transition = rememberInfiniteTransition(label = "skeletonPulse")
                val alpha by transition.animateFloat(
                    initialValue = 0.85f,
                    targetValue = 0.3f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 750, easing = EaseInOut),
                        repeatMode = RepeatMode.Reverse,
                        initialStartOffset = StartOffset(offsetMillis = index * 80),
                    ),
                    label = "skeletonAlpha",
                )
                Box(
                    modifier = Modifier
                        .aspectRatio(if (showPosterGrid) 2f / 3f else 1f)
                        .background(CorusColors.Skeleton.copy(alpha = alpha)),
                )
            }
        } else {
            @Suppress("NAME_SHADOWING")
            val filteredPosts = when (selectedSegment) {
                0 -> posts.filter { it.mediaType == fm.corus.android.data.model.MediaType.TRACK }
                1 -> posts.filter { it.mediaType == fm.corus.android.data.model.MediaType.MOVIE }
                2 -> likedPosts
                3 -> savedPosts
                else -> posts
            }
            // For Likes/Saves, show all posts in grid (no featured post);
            // for Music/Film, skip the first post (already shown as featured).
            // distinctBy guards the LazyGrid against duplicate ids (server pages
            // can occasionally overlap on Likes/Saves) — duplicates would crash
            // SubcomposeLayout with "Key … was already used".
            val gridPosts = (if (selectedSegment <= 1) filteredPosts.drop(1) else filteredPosts)
                .distinctBy { it.id }
            if (usingMixedSaves) {
                items(liveSaves.orEmpty(), key = { it.feedId }) { item ->
                    when (item) {
                        is LiveSaveItem.Post -> PostGridItem(item.post, isFilmPoster = showPosterGrid) {
                            navigateToFeed(item.post.id)
                        }
                        is LiveSaveItem.Track -> Box(
                            Modifier.aspectRatio(1f).background(CorusColors.CardBackground)
                                .clickable { navigateToFeed(item.feedId) },
                        ) {
                            ShimmerAsyncImage(
                                model = item.track.song.liveDisplayArtwork,
                                contentDescription = item.track.song.name,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    }
                }
            } else if (gridPosts.isNotEmpty()) {
                items(gridPosts, key = { it.id }, contentType = { "post_grid" }) { post ->
                    PostGridItem(
                        post = post,
                        isFilmPoster = showPosterGrid,
                        onLongClick = if (selectedSegment == 0) ({ pinTarget = post }) else null,
                        onClick = { navigateToFeed(post.id) },
                    )
                }
            } else if (selectedSegment <= 1 && filteredPosts.isNotEmpty()) {
                // Featured post is showing but the grid below would be empty —
                // mirror iOS and prompt the user to share another (matches addAnotherCymbalPrompt / addAnotherFilmPrompt).
                item(span = { GridItemSpan(3) }) {
                    ShareAnotherPrompt(
                        isFilm = selectedSegment == 1,
                        onClick = { onOpenCompose(if (selectedSegment == 1) "movie" else "track") },
                    )
                }
            }

            if (selectedSegment == 3 && live?.state?.mixedSavesFailed == true) {
                item(span = { GridItemSpan(3) }) {
                    TextButton(
                        onClick = { live.viewModel.loadMixedSaves(reset = live.state.mixedSaves == null) },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text(fm.corus.android.ui.components.parityCopy("Retry")) }
                }
            }

            // Loading more indicator
            if (isLoadingMore || (usingMixedSaves && live?.state?.mixedSavesLoading == true)) {
                item(span = { GridItemSpan(3) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(CorusSpacing.lg),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            strokeWidth = 2.dp,
                            color = CorusColors.Accent,
                        )
                    }
                }
            }
        }
    }
    }
    if (immersive) {
        FrostedStatusStrip(
            hazeState = frost.hazeState,
            topInset = frost.statusBarPadding,
        )
    }
    }

    if (showEditProfile) {
        EditProfileScreen(onBack = { showEditProfile = false })
    }

    // ── Style Picker Bottom Sheet ──
    if (showStylePicker) {
        val trackPosts = posts.filter { it.mediaType == fm.corus.android.data.model.MediaType.TRACK }
        val moviePosts = posts.filter { it.mediaType == fm.corus.android.data.model.MediaType.MOVIE }

        CorusModalBottomSheet(
            onDismissRequest = { showStylePicker = false },
            sheetState = sheetState,
            dragHandle = { StylePickerDragHandle(onDismiss = { showStylePicker = false }) },
        ) {
            CorusSystemBars()
            // Remember the last page (iOS lastStylePage). First open from the
            // Film tab still lands on Frame when we have nothing stored yet.
            val styleInitialPage = lastStylePage ?: when {
                selectedSegment == 1 && trackPosts.isNotEmpty() && moviePosts.isNotEmpty() -> 1
                else -> 0
            }

            StylePickerSheet(
                currentSelections = StyleSelections(
                    vinylColor = currentProfile.vinylStyle,
                    frameColor = currentProfile.frameStyle,
                    profileFlair = currentProfile.flairStyle,
                    rainEffect = currentProfile.rainIntensity,
                    snowEffect = currentProfile.snowIntensity,
                    discoEffect = currentProfile.discoIntensityLevel,
                    discoDarkModeOnly = currentProfile.discoDarkModeOnly,
                ),
                username = currentProfile.username,
                latestTrackPost = trackPosts.firstOrNull(),
                latestMoviePost = moviePosts.firstOrNull(),
                hasTrackPosts = trackPosts.isNotEmpty(),
                hasMoviePosts = moviePosts.isNotEmpty(),
                isClubMember = hasFullAccess || currentProfile.hasClubAccess,
                stylePack1Enabled = viewModel.stylePack1Enabled,
                isStaff = currentProfile.isStaff,
                corusFlairOpen = viewModel.corusFlairOpen,
                isSaving = isSavingStyle,
                initialPage = styleInitialPage,
                onPageChange = { lastStylePage = it },
                onSave = { selections ->
                    val current = StyleSelections(
                        vinylColor = currentProfile.vinylStyle,
                        frameColor = currentProfile.frameStyle,
                        profileFlair = currentProfile.flairStyle,
                        rainEffect = currentProfile.rainIntensity,
                        snowEffect = currentProfile.snowIntensity,
                        discoEffect = currentProfile.discoIntensityLevel,
                        discoDarkModeOnly = currentProfile.discoDarkModeOnly,
                    )
                    val fields = selections.changedFields(current)
                    if (fields.isEmpty()) {
                        showStylePicker = false
                        return@StylePickerSheet
                    }
                    viewModel.saveStyleSelections(fields) { ok ->
                        if (ok) {
                            showStylePicker = false
                        } else {
                            ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.edit_profile_save_style_error))
                        }
                    }
                },
                onNavigateToClub = {
                    showStylePicker = false
                    clubOfferSource = fm.corus.android.ui.screens.subscription.PaywallSource.STYLE_PICKER
                    showClubOffer = true
                },
                onDismiss = { showStylePicker = false },
            )
        }
    }

    // ── Club Offer Bottom Sheet ──
    pinTarget?.let { target ->
        val remove = target.id == pinnedTrack?.id
        val locked = !remove && !hasFullAccess && !currentProfile.hasClubAccess
        CorusModalBottomSheet(onDismissRequest = { pinTarget = null }) {
            Text(when {
                remove -> "Unpin from Profile"
                locked -> "Pin to Profile · Club"
                pinnedTrack != null -> "Replace Pinned Song"
                else -> "Pin to Profile"
            }, style = CorusFont.body, color = CorusColors.Text,
                modifier = Modifier.fillMaxWidth().clickable(enabled = !savingPin) {
                    pinTarget = null
                    if (locked) {
                        pinOffer = true
                    } else {
                        savingPin = true
                        viewModel.setPin(if (remove) null else target) { success ->
                            savingPin = false
                            if (success) haptics.impact(HapticManager.ImpactStyle.MEDIUM)
                            val message = when {
                                !success -> "Couldn’t update your pin. Try again."
                                remove -> "Unpinned from profile"
                                else -> "Pinned to profile"
                            }
                            android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_SHORT).show()
                        }
                    }
                }.padding(24.dp))
        }
    }
    if (showClubOffer || pinOffer) {
        CorusModalBottomSheet(
            onDismissRequest = { showClubOffer = false; pinOffer = false },
            sheetState = clubSheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            CorusSystemBars()
            fm.corus.android.ui.screens.subscription.CymbalClubOfferSheet(
                pinOffer = pinOffer,
                source = if (pinOffer) fm.corus.android.ui.screens.subscription.PaywallSource.DEFAULT else clubOfferSource,
                playlistTrialContext = clubPlaylistTrialContext,
                onDismiss = { showClubOffer = false; pinOffer = false },
            )
        }
    }

    // ── Profile Share Sheet (in-app Corus DM share), gated by profile_share_enabled ──
    if (showShareSheet) {
        val shareSheetState = rememberGuardedSheetState(skipPartiallyExpanded = true)
        val sentMsg = stringResource(fm.corus.android.localization.CorusStrings.share_toast_message_sent)
        val shareCardVersion = remember(currentProfile.id, currentProfile.cymbalCount, posts.firstOrNull()?.id) {
            "${currentProfile.cymbalCount}-${posts.firstOrNull()?.id ?: "none"}"
        }
        val shareProfileSubject = remember(currentProfile, posts, shareCardVersion, viewModel.profileSharingV2) {
            ShareProfileSubject(
                id = currentProfile.id,
                username = currentProfile.username,
                displayName = currentProfile.displayName,
                avatarUrl = currentProfile.avatarURL ?: currentProfile.avatarThumbURL,
                bio = currentProfile.bio.takeIf { it.isNotBlank() },
                artworkUrls = if (viewModel.profileSharingV2 && currentProfile.cymbalCount >= 9)
                    posts.distinctBy { it.id }.sortedByDescending { it.timestamp }.take(28)
                        .map { it.displayImageLargeURL ?: it.displayImageURL ?: "" }
                    else posts.take(9).mapNotNull { it.displayImageLargeURL ?: it.displayImageURL },
                previewVersion = shareCardVersion,
                postCount = currentProfile.cymbalCount,
                featuredMoviePosterUrl = if (viewModel.profileSharingV2 && currentProfile.cymbalCount >= 9 && currentProfile.featuredTab == "film")
                    posts.filter { it.isMovie }.maxByOrNull { it.timestamp }?.let { it.displayImageLargeURL ?: it.displayImageURL }.orEmpty()
                    else null,
            )
        }
        LaunchedEffect(shareCardVersion) {
            val previewUrl = shareCardPreviewUrl(
                shareableLink = "https://corus.fm/u/${currentProfile.username}",
                version = shareCardVersion,
            )
            if (previewUrl.isNotBlank()) {
                coil3.SingletonImageLoader.get(context).enqueue(
                    coil3.request.ImageRequest.Builder(context).data(previewUrl).build(),
                )
            }
        }
        LaunchedEffect(Unit) { viewModel.loadRecentShareContacts() }
        CorusModalBottomSheet(
            onDismissRequest = { showShareSheet = false },
            sheetState = shareSheetState,
            dragHandle = null,
        ) {
            CorusSystemBars()
            ShareMediaSheet(
                subject = ShareMediaSubject.Profile(shareProfileSubject),
                recentContacts = recentShareContacts,
                searchResults = shareSearchResults,
                isSearching = isShareSearching,
                isLoadingContacts = isLoadingShareContacts,
                onSearchQueryChange = { query -> viewModel.searchShareUsers(query) },
                onSendToUser = { recipient, message ->
                    viewModel.sendProfileToUser(
                        recipient.id, currentProfile.id, currentProfile.username,
                        currentProfile.displayName, currentProfile.avatarURL, message,
                    )
                    ToastManager.success(sentMsg)
                    showShareSheet = false
                },
                onDismiss = { showShareSheet = false },
                isOwnProfile = true,
                instagramShareEnabled = viewModel.instagramShareEnabled,
                profileSharingV2 = viewModel.profileSharingV2,
                profileShareAnalytics = ProfileShareAnalytics(
                    profileUserId = currentProfile.id,
                    isOwnProfile = true,
                    entryPoint = profileShareEntryPoint,
                    onShared = { method, theme ->
                        viewModel.logProfileShared(
                            profileUserId = currentProfile.id,
                            method = method,
                            isOwnProfile = true,
                            cardTheme = theme,
                        )
                    },
                    onSheetOpened = {
                        viewModel.logProfileShareSheetOpened(
                            profileUserId = currentProfile.id,
                            isOwnProfile = true,
                            entryPoint = profileShareEntryPoint,
                        )
                    },
                    onThemeChanged = { theme ->
                        viewModel.logProfileShareThemeChanged(currentProfile.id, theme)
                    },
                    onV2Event = viewModel::logProfileShareV2,
                    onDiscovery = viewModel::logProfileShareDiscovery,
                    onBackgroundChanged = { background -> viewModel.logProfileShareBackgroundChanged(currentProfile.id, background) },
                ),
            )
        }
    }

    // ── Full Screen Avatar Overlay ──
    FullScreenAvatarOverlay(
        avatarURL = currentProfile.avatarURL,
        visible = showFullScreenAvatar,
        onDismiss = { showFullScreenAvatar = false },
    )

    // ── In-app Selfie Capture (CameraX, front-camera forced) ──
    if (showSelfieCapture) {
        SelfieCaptureScreen(
            outputFile = cameraPhotoFile,
            onCaptured = {
                showSelfieCapture = false
                decodeScope.launch {
                    val bmp = withContext(Dispatchers.IO) { uriToBitmap(context, cameraPhotoUri) }
                    if (bmp != null) cropBitmap = bmp
                    else ToastManager.show(context.getString(CorusStrings.photo_viewer_error))
                }
            },
            onCancel = { showSelfieCapture = false },
        )
    }

    // ── Avatar Crop Overlay ──
    cropBitmap?.let { bitmap ->
        AvatarCropView(
            bitmap = bitmap,
            onConfirm = { croppedBytes ->
                cropBitmap = null
                viewModel.uploadAvatar(croppedBytes)
                ToastManager.show(context.getString(fm.corus.android.localization.CorusStrings.profile_toast_avatar_updated))
            },
            onCancel = { cropBitmap = null },
        )
    }

    if (showPlaylistAlert) {
        val alertSource = when (selectedSegment) {
            2 -> CloudFunctionsDataSource.ProfilePlaylistSource.Likes
            3 -> CloudFunctionsDataSource.ProfilePlaylistSource.Saves
            else -> CloudFunctionsDataSource.ProfilePlaylistSource.Posts
        }
        val hasSoundCloud = alertSource == CloudFunctionsDataSource.ProfilePlaylistSource.Posts
            && posts.any { it.isTrack && it.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD }
        fm.corus.android.ui.components.CorusPromptOverlay(
            visible = true,
            title = fm.corus.android.domain.SPOTIFY_PLAYLIST_ALERT_TITLE,
            message = fm.corus.android.domain.spotifyPlaylistAlertMessage(hasSoundCloud),
            iconRes = fm.corus.android.R.drawable.spotify_logo,
            onDismiss = { showPlaylistAlert = false },
            buttons = listOf(
                fm.corus.android.ui.components.CorusPromptButton(
                    label = "Generate Spotify Playlist",
                    emphasized = true,
                    onClick = { viewModel.generatePlaylist(alertSource) },
                ),
                fm.corus.android.ui.components.CorusPromptButton(
                    label = "Cancel",
                    onClick = {},
                ),
            ),
        )
    }

    if (showPlaylistChooser) {
        val chooserSource = when (selectedSegment) {
            2 -> CloudFunctionsDataSource.ProfilePlaylistSource.Likes
            3 -> CloudFunctionsDataSource.ProfilePlaylistSource.Saves
            else -> CloudFunctionsDataSource.ProfilePlaylistSource.Posts
        }
        val count = fm.corus.android.domain.profilePlaylistEligibleCount(
            selectedSegment, profile?.trackCount, profile?.likesCount, profile?.savesCount ?: 0,
        )
        val hasSoundCloud = chooserSource == CloudFunctionsDataSource.ProfilePlaylistSource.Posts
            && posts.any { it.isTrack && it.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD }
        PlaylistExportChooserDialog(
            count = count,
            message = fm.corus.android.domain.playlistExportChooserMessage(
                source = fm.corus.android.domain.PlaylistExportChooserSource.OwnProfile,
                service = musicService,
                hasSoundCloud = hasSoundCloud,
            ),
            onQuick = {
                viewModel.generatePlaylist(chooserSource, fullExport = false)
            },
            onAll = {
                viewModel.generatePlaylist(chooserSource, fullExport = true)
            },
            onDismiss = { showPlaylistChooser = false },
        )
    }

    if (showYouTubeMusicPlaylistExplainer) {
        val ytSource = when (selectedSegment) {
            2 -> CloudFunctionsDataSource.ProfilePlaylistSource.Likes
            3 -> CloudFunctionsDataSource.ProfilePlaylistSource.Saves
            else -> CloudFunctionsDataSource.ProfilePlaylistSource.Posts
        }
        val count = fm.corus.android.domain.profilePlaylistEligibleCount(
            selectedSegment, profile?.trackCount, profile?.likesCount, profile?.savesCount ?: 0,
        )
        val offersFull = fm.corus.android.domain.shouldOfferProfileFullExport(
            selectedSegment, profile?.trackCount, profile?.likesCount, profile?.savesCount ?: 0,
        )
        YouTubeMusicPlaylistDialog(
            count = count,
            offersFullExport = offersFull,
            onQuick = {
                viewModel.generatePlaylist(ytSource, fullExport = false)
            },
            onAll = {
                viewModel.generatePlaylist(ytSource, fullExport = true)
            },
            onDismiss = { showYouTubeMusicPlaylistExplainer = false },
        )
    }
}

/**
 * Base type for the own-profile EDIT / SHARE pills. One step under the usual
 * button tokens so labels keep a little air inside the capsules:
 * narrow (≤375dp) → 11sp; wider → 13sp.
 */
internal fun profileActionButtonBaseStyle(widthDp: Int): TextStyle {
    val size = if (CorusSpacing.isNarrowProfileActionRow(widthDp)) 11.sp else 13.sp
    return CorusFont.button.copy(fontSize = size)
}

/**
 * One shared style for equal-width EDIT + SHARE capsules: start from [baseStyle]
 * and step the font down until every [texts] label fits in [maxWidth]. Both
 * pills render at that size so Share never shrinks alone.
 */
@Composable
internal fun rememberSharedProfileActionButtonStyle(
    texts: List<String>,
    baseStyle: TextStyle,
    maxWidth: Dp,
    minFontSizeSp: Float = 9f,
): TextStyle {
    val measurer = rememberTextMeasurer()
    val maxWidthPx = with(LocalDensity.current) { maxWidth.toPx() }
    return remember(texts, baseStyle, maxWidthPx, minFontSizeSp) {
        var fontSize = baseStyle.fontSize
        while (fontSize.value > minFontSizeSp) {
            val overflows = texts.any { label ->
                measurer.measure(
                    text = label,
                    style = baseStyle.copy(fontSize = fontSize),
                    maxLines = 1,
                    softWrap = false,
                ).size.width > maxWidthPx
            }
            if (!overflows) break
            fontSize *= 0.92f
        }
        baseStyle.copy(fontSize = fontSize)
    }
}

/**
 * A single-line [Text] that shrinks its font size to fit the available width
 * rather than wrapping. It starts at [style]'s font size, so on devices where the
 * text already fits the rendering is identical to a plain [Text]; only when the
 * text would overflow (narrower screens) does it step the size down until it fits.
 *
 * Uses the pre-Compose-1.8 `onTextLayout` + `didOverflowWidth` pattern because the
 * stable `autoSize` parameter isn't available on our Compose BOM (1.7.x).
 *
 * Prefer [rememberSharedProfileActionButtonStyle] for the equal-width EDIT + SHARE
 * row so both labels stay the same size; this remains for single pills (e.g. FOLLOW).
 */
@Composable
// Shared with OtherProfileScreen (same package) so the FOLLOWING pill can shrink
// to fit on one line instead of clipping, exactly like the EDIT button here.
internal fun ShrinkToFitText(
    text: String,
    style: TextStyle,
    color: Color,
    modifier: Modifier = Modifier,
) {
    var resized by remember(text, style) { mutableStateOf(style) }
    var readyToDraw by remember(text, style) { mutableStateOf(false) }
    Text(
        text = text,
        style = resized,
        color = color,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Visible,
        // Hide until a size that fits is found, to avoid a one-frame flash of the
        // oversized text before it's stepped down.
        modifier = modifier.drawWithContent { if (readyToDraw) drawContent() },
        onTextLayout = { result ->
            if (result.didOverflowWidth && resized.fontSize.value > 9f) {
                resized = resized.copy(fontSize = resized.fontSize * 0.92f)
            } else {
                readyToDraw = true
            }
        },
    )
}

@Composable
private fun StatItem(
    count: Int,
    label: String,
    onClick: (() -> Unit)? = null,
    instagram: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = if (instagram) Alignment.Start else Alignment.CenterHorizontally,
        modifier = modifier.then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
    ) {
        Text(
            text = formattedCount(count),
            style = if (instagram) {
                CorusFont.stat.copy(fontSize = 17.sp, fontWeight = FontWeight.Bold)
            } else {
                CorusFont.stat
            },
            color = CorusColors.Text,
        )
        Text(
            text = label,
            style = if (instagram) {
                CorusFont.statLabel.copy(fontSize = 12.sp)
            } else {
                CorusFont.statLabel
            },
            color = CorusColors.Secondary,
        )
    }
}

@Composable
private fun StatDivider() {
    Spacer(modifier = Modifier.width(CorusSpacing.sm))
    Text(
        text = "|",
        style = CorusFont.statLabel,
        color = CorusColors.Tertiary,
    )
    Spacer(modifier = Modifier.width(CorusSpacing.sm))
}


@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
private fun PostGridItem(post: CymbalPost, isFilmPoster: Boolean = false, onLongClick: (() -> Unit)? = null, onClick: () -> Unit = {}) {
    val aspectRatio = if (isFilmPoster) 2f / 3f else 1f
    val imageSize = if (isFilmPoster) Size(360, 540) else Size(360, 360)
    ShimmerAsyncImage(
        model = ImageRequest.Builder(LocalContext.current)
            .data(post.displayImageLargeURL ?: post.displayImageURL)
            .size(imageSize)
            .build(),
        contentDescription = post.displayTitle,
        modifier = Modifier
            .aspectRatio(aspectRatio)
            .combinedClickable(onLongClick = onLongClick, onClick = onClick),
    )
}

@Composable
private fun ShareAnotherPrompt(
    isFilm: Boolean,
    onClick: () -> Unit,
) {
    val accent = CorusColors.Accent
    val cornerRadius = 16.dp
    val cornerRadiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    val strokeWidthPx = with(LocalDensity.current) { 1.5.dp.toPx() }
    val dashOnPx = with(LocalDensity.current) { 8.dp.toPx() }
    val dashOffPx = with(LocalDensity.current) { 6.dp.toPx() }
    val dashEffect = remember(dashOnPx, dashOffPx) {
        androidx.compose.ui.graphics.PathEffect.dashPathEffect(floatArrayOf(dashOnPx, dashOffPx), 0f)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.xl)
            .clip(RoundedCornerShape(cornerRadius))
            .background(accent.copy(alpha = 0.04f))
            .clickable(onClick = onClick)
            .drawBehind {
                drawRoundRect(
                    color = accent.copy(alpha = 0.3f),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(cornerRadiusPx, cornerRadiusPx),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = strokeWidthPx,
                        pathEffect = dashEffect,
                    ),
                )
            }
            .padding(horizontal = CorusSpacing.xl, vertical = CorusSpacing.xxxl + CorusSpacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp),
                )
            }
            Spacer(modifier = Modifier.height(CorusSpacing.md))
            Text(
                text = stringResource(
                    if (isFilm) fm.corus.android.localization.CorusStrings.parity_94023f5a4a52
                    else fm.corus.android.localization.CorusStrings.profile_share_another_track
                ),
                style = CorusFont.bodyMedium,
                color = CorusColors.Text,
            )
            Spacer(modifier = Modifier.height(CorusSpacing.xs))
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.profile_share_another_subtitle),
                style = CorusFont.caption,
                color = CorusColors.Secondary,
            )
        }
    }
}

@Composable
private fun ProfileEmptyPrompt(
    icon: ImageVector,
    title: String,
    subtitle: String,
    buttonText: String,
    onButtonClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(48.dp),
            tint = CorusColors.Accent,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.lg))
        Text(
            text = title,
            style = CorusFont.songTitle,
            color = CorusColors.Text,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        Text(
            text = subtitle,
            style = CorusFont.bodyMedium,
            color = CorusColors.Secondary,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.lg))
        Button(
            onClick = onButtonClick,
            shape = RoundedCornerShape(50),
            colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
            contentPadding = PaddingValues(horizontal = CorusSpacing.xl, vertical = CorusSpacing.sm + 2.dp),
        ) {
            Text(
                text = buttonText,
                style = CorusFont.buttonSmall,
                color = Color.White,
            )
        }
    }
}

/**
 * Tab label for the profile segment strip. Likes/Saves tabs ([reservesChevron])
 * always reserve the chevron's width — a hidden balancing chevron on the leading
 * side keeps the title centered, and the visible chevron is toggled by opacity —
 * so the label never reflows when the chevron appears after load or when
 * switching between the two tabs.
 */
@Composable
private fun ProfileTabLabel(
    title: String,
    isSelected: Boolean,
    reservesChevron: Boolean,
    showChevron: Boolean,
    activeIcon: ImageVector?,
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (reservesChevron) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(14.dp).alpha(0f),
            )
        }
        Text(
            text = title,
            style = CorusFont.tabLabel,
            color = if (isSelected) CorusColors.Text else CorusColors.Tertiary,
        )
        if (activeIcon != null) {
            Icon(
                activeIcon,
                contentDescription = null,
                tint = CorusColors.Accent,
                modifier = Modifier.size(14.dp),
            )
        }
        if (reservesChevron) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = null,
                tint = if (activeIcon != null) CorusColors.Accent else CorusColors.Tertiary,
                modifier = Modifier
                    .size(14.dp)
                    .alpha(if (showChevron) 1f else 0f),
            )
        }
    }
}

@Composable
private fun ProfileFilterMenuItem(
    label: String,
    value: ProfileMediaFilter,
    icon: ImageVector?,
    current: ProfileMediaFilter,
    onSelect: (ProfileMediaFilter) -> Unit,
) {
    DropdownMenuItem(
        text = { Text(label, color = CorusColors.Text) },
        leadingIcon = icon?.let {
            { Icon(it, contentDescription = null, tint = CorusColors.Text, modifier = Modifier.size(18.dp)) }
        },
        trailingIcon = if (value == current) {
            { Icon(Icons.Filled.Check, contentDescription = null, tint = CorusColors.Accent, modifier = Modifier.size(18.dp)) }
        } else {
            null
        },
        onClick = { onSelect(value) },
    )
}

@Composable
private fun ProfileEmptyPlaceholder(
    icon: ImageVector,
    message: String,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            tint = CorusColors.Tertiary,
        )
        Spacer(modifier = Modifier.height(CorusSpacing.md))
        Text(
            text = message,
            style = CorusFont.bodyMedium,
            color = CorusColors.Secondary,
        )
    }
}
