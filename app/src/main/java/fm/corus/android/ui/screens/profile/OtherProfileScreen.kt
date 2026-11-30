package fm.corus.android.ui.screens.profile

import fm.corus.android.ui.components.rememberGuardedSheetState

import fm.corus.android.ui.components.CorusModalBottomSheet
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import com.valentinilk.shimmer.shimmer
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.pullToRefresh
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.request.ImageRequest
import coil3.size.Size
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import fm.corus.android.data.model.CymbalPost
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.data.model.MediaType
import fm.corus.android.data.model.ProfileTabPreferences
import fm.corus.android.data.remote.CloudFunctionsDataSource
import fm.corus.android.domain.HapticManager
import fm.corus.android.ui.LocalHapticManager
import fm.corus.android.ui.components.CorusHeaderIcon
import fm.corus.android.ui.components.CorusHeaderIconButton
import fm.corus.android.ui.components.ExpandableBioText
import fm.corus.android.ui.components.FullScreenAvatarOverlay
import fm.corus.android.ui.components.ImmersiveFrostedBar
import fm.corus.android.ui.components.LocalImmersiveHeaderInSheet
import fm.corus.android.ui.components.contentHazeSource
import fm.corus.android.ui.components.rememberImmersiveHeaderState
import fm.corus.android.ui.components.FeaturedCymbalView
import fm.corus.android.ui.components.FeaturedMoviePosterView
import fm.corus.android.ui.components.ProfileShareAnalytics
import fm.corus.android.ui.components.ShareMediaSheet
import fm.corus.android.ui.components.ShareMediaSubject
import fm.corus.android.ui.components.ShareProfileSubject
import fm.corus.android.ui.components.ShimmerAsyncImage
import fm.corus.android.ui.components.OfflineRetryState
import fm.corus.android.ui.components.ReportContentType
import fm.corus.android.ui.components.ReportSheet
import fm.corus.android.ui.components.SkeletonProfileGrid
import fm.corus.android.ui.components.SkeletonProfileView
import fm.corus.android.ui.components.SkeletonProfileWithAvatar
import fm.corus.android.ui.components.ProfileArtistLinkCard
import fm.corus.android.ui.components.TasteMatchSheet
import fm.corus.android.ui.components.TasteMatchTeaser
import fm.corus.android.ui.navigation.ArtistPageRoute
import fm.corus.android.ui.components.ToastManager
import fm.corus.android.ui.components.UserAvatarView
import fm.corus.android.ui.components.UsernameWithFlair
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.CorusSystemBars
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import fm.corus.android.ui.util.formattedCount

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OtherProfileScreen(
    userId: String,
    initialAvatarURL: String? = null,
    initialAvatarThumbURL: String? = null,
    initialDisplayName: String? = null,
    initialUsername: String? = null,
    initialBio: String? = null,
    initialCymbalCount: Int? = null,
    initialFollowerCount: Int? = null,
    initialFollowingCount: Int? = null,
    initialIsVerified: Boolean? = null,
    initialIsClubMember: Boolean? = null,
    initialIsFollowing: Boolean? = null,
    expectMapCity: Boolean = false,
    viewModel: OtherProfileViewModel = hiltViewModel(),
    onBack: () -> Unit = {},
    onNavigateToProfileFeed: (userId: String, username: String, postId: String, segment: Int) -> Unit = { _, _, _, _ -> },
    onNavigateToUser: (String) -> Unit = {},
    onNavigateToFollowList: (String, Boolean, String, Int, Int) -> Unit = { _, _, _, _, _ -> },
    onNavigateToMap: (String) -> Unit = {},
    onNavigateToMessages: (String, String) -> Unit = { _, _ -> },
    onNavigateToPost: (postId: String) -> Unit = {},
    onNavigateToArtist: ((ArtistPageRoute) -> Unit)? = null,
    suppressMapCityNavigation: Boolean = false,
    dismissesSheet: Boolean = false,
) {
    // Match the 16pt horizontal inset in iOS ProfileHeaderView.
    val headerHPad = CorusSpacing.lg
    // The FOLLOWING pill no longer carries its own horizontal padding: it's
    // weighted to fill the leftover row width with a shrink-to-fit label, so
    // only the unweighted PLAYLIST pill needs an explicit inset.
    val headerAvatarSize = 88.dp
    val pillHPad = headerHPad

    val profile by viewModel.profile.collectAsState()
    val mapCity by viewModel.mapCity.collectAsState()
    val mapCityResolved by viewModel.mapCityResolved.collectAsState()
    val posts by viewModel.posts.collectAsState()
    val musicService by viewModel.musicServicePreference.current.collectAsState()
    var showPlaylistAlert by remember { mutableStateOf(false) }
    var showPlaylistChooser by remember { mutableStateOf(false) }
    // Playlist export isn't available for YouTube Music yet, so a YT Music viewer
    // gets an explainer that offers a Spotify playlist instead (mirrors the feed).
    var showYouTubeMusicPlaylistExplainer by remember { mutableStateOf(false) }
    val isLoading by viewModel.isLoading.collectAsState()
    val profileUnavailable by viewModel.profileUnavailable.collectAsState()
    val hasLoadError by viewModel.hasLoadError.collectAsState()
    val isFollowing by viewModel.isFollowing.collectAsState()
    val followsMe by viewModel.followsMe.collectAsState()
    val isBlocked by viewModel.isBlocked.collectAsState()
    val isMuted by viewModel.isMuted.collectAsState()
    val isSubscribedToNotifications by viewModel.isSubscribedToNotifications.collectAsState()
    val isFavorite by viewModel.isFavorite.collectAsState()
    val collectionModel: ProfileCollectionViewModel = hiltViewModel()
    val collectionRevision by collectionModel.flags.revision.collectAsState()
    val showCollection = collectionRevision.let { collectionModel.visible(userId) }
    val showFavoritesFeedGuide by viewModel.showFavoritesFeedGuide.collectAsState()
    val matchData by viewModel.matchData.collectAsState()
    val linkedArtist by viewModel.linkedArtist.collectAsState()
    var showMatchSheet by remember { mutableStateOf(false) }
    val isOwnProfile = viewModel.currentUserId == userId
    val inProfileSheet = LocalImmersiveHeaderInSheet.current
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val hasMore by viewModel.hasMore.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val isLoadingFilms by viewModel.isLoadingFilms.collectAsState()
    val hasFetchedFilmPage by viewModel.hasFetchedFilmPage.collectAsState()
    val isLoadingSongs by viewModel.isLoadingSongs.collectAsState()
    val hasFetchedSongPage by viewModel.hasFetchedSongPage.collectAsState()
    val likedPosts by viewModel.likedPosts.collectAsState()
    val isLoadingLiked by viewModel.isLoadingLiked.collectAsState()
    val likedHasMore by viewModel.likedHasMore.collectAsState()
    val hasFetchedLikedPage by viewModel.hasFetchedLikedPage.collectAsState()
    val engagementStates by viewModel.engagementStates.collectAsState()
    // The user's explicit choice once they've tapped a tab. While null, the
    // selected tab is derived synchronously from the profile data so the
    // first frame already lands on the right tab — no flicker from MUSIC to
    // FILM after a recomposition. Prefers the per-medium counters on the
    // user doc; falls back to deriving from the loaded posts once the page
    // is exhausted (the user doc's counters are often unpopulated since
    // Android doesn't go through the count() cloud function like iOS does).
    var userSelectedSegment by rememberSaveable { mutableStateOf<Int?>(null) }
    val otherProfile = profile
    val otherVisibleTabs = when {
        otherProfile?.isMusicBot == true || otherProfile?.isFilmBot == true -> listOf(0)
        otherProfile != null -> otherProfile.visibleMediaTabIndices() + listOf(2)
        else -> listOf(0, 1, 2)
    }
    val selectedSegment = (userSelectedSegment
        ?: profile?.preferredProfileSegmentFromPosts(posts, hasMore)
        ?: 0).let { current ->
        if (current in otherVisibleTabs) current else otherVisibleTabs.first()
    }
    // Other-profile views show MUSIC/FILM/LIKES (no Saves). Bots only show
    // their single tab and always map to posts. Segment 2 == LIKES.
    val playlistSource: CloudFunctionsDataSource.ProfilePlaylistSource = when {
        profile?.isBot == true -> CloudFunctionsDataSource.ProfilePlaylistSource.Posts
        selectedSegment == 2 -> CloudFunctionsDataSource.ProfilePlaylistSource.Likes
        else -> CloudFunctionsDataSource.ProfilePlaylistSource.Posts
    }
    var isFeaturedArtReady by rememberSaveable { mutableStateOf(false) }
    var didRevealFromSkeleton by rememberSaveable { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showBlockedReportSheet by remember { mutableStateOf(false) }
    var showFollowingSheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }
    val recentShareContacts by viewModel.recentShareContacts.collectAsState()
    val shareSearchResults by viewModel.shareSearchResults.collectAsState()
    val isShareSearching by viewModel.isShareSearching.collectAsState()
    val isLoadingShareContacts by viewModel.isLoadingShareContacts.collectAsState()
    var showAvatarFullScreen by remember { mutableStateOf(false) }
    var showClubOffer by remember { mutableStateOf(false) }
    var clubOfferSource by remember {
        mutableStateOf(fm.corus.android.ui.screens.subscription.PaywallSource.PLAYLIST_LIMIT)
    }
    var clubPlaylistTrialContext by remember {
        mutableStateOf<fm.corus.android.domain.PlaylistTrialField?>(null)
    }
    val gridState = rememberLazyGridState()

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

    val favoriteCapPaywallRequested by viewModel.favoriteCapPaywallRequested.collectAsState()
    LaunchedEffect(favoriteCapPaywallRequested) {
        if (favoriteCapPaywallRequested) {
            clubOfferSource = fm.corus.android.ui.screens.subscription.PaywallSource.FAVORITE_LIMIT
            showClubOffer = true
            viewModel.clearFavoriteCapPaywallRequested()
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
    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore && !isLoadingMore && !isLoading) {
            // The LIKES tab paginates its own dedicated list; Music/Film share
            // the owner's mixed-media posts cursor.
            if (selectedSegment == 2 && profile?.isBot == false) {
                if (likedHasMore) viewModel.loadMoreLiked(userId)
            } else if (hasMore) {
                viewModel.loadMore(userId)
            }
        }
    }

    LaunchedEffect(userId) {
        viewModel.start(userId, initialIsFollowing)
    }

    // Lazy-load the owner's liked posts the first time the LIKES tab is shown.
    LaunchedEffect(selectedSegment, userId, profile?.isBot) {
        if (profile?.isBot == false && selectedSegment == 2) {
            viewModel.loadLikedPosts(userId)
        }
    }

    // When the FILM tab is showing — including first composition, when the
    // profile opens already on FILM — fetch movie-only posts so films older
    // than the recency-sorted first page appear without a manual refresh.
    // `isLoading` is a key so a first-frame call that no-ops while posts are
    // still landing retries after loadProfile applies the mixed page.
    LaunchedEffect(selectedSegment, userId, profile?.isBot, isLoading) {
        val isFilmsTab = profile?.isBot == false && selectedSegment == 1
        if (isFilmsTab && !isLoading) {
            viewModel.loadFilmPageIfNeeded(userId)
        }
    }

    // When the user switches to the MUSIC tab, backfill song-only posts so songs
    // older than the recency-sorted first page still appear (and the empty state
    // is held off behind the skeleton). Symmetric to the FILM tab fetch above.
    LaunchedEffect(selectedSegment, userId, profile?.isBot) {
        val isMusicTab = profile?.isBot == false && selectedSegment == 0
        if (isMusicTab) {
            viewModel.loadSongPageIfNeeded(userId)
        }
    }

    val immersive = viewModel.immersiveArtistHeaderEnabled
    val frost = rememberImmersiveHeaderState(immersive)

    // Same principal as iOS OtherProfileView: username + flair, no @.
    // Used by both the TopAppBar and the immersive frosted bar.
    val titleUsername = profile?.username ?: initialUsername.orEmpty()
    val otherProfileTitle: @Composable () -> Unit = {
        if (titleUsername.isNotBlank()) {
            UsernameWithFlair(
                username = titleUsername,
                isBot = profile?.isBot == true,
                isVerified = (profile?.isVerified ?: initialIsVerified) == true,
                isClubMember = (profile?.isClubMember ?: initialIsClubMember) == true,
                flairStyle = profile?.flairStyle
                    ?: fm.corus.android.data.model.FlairStyle.NONE,
                showAtPrefix = false,
                style = CorusFont.usernameLarge,
                color = CorusColors.Text,
            )
        }
    }

    // Profile action icons (message / notify / favorite / menu) — shared between
    // the plain TopAppBar (non-immersive) and the frosted bar (immersive) so there
    // is a single definition.
    val profileActions: @Composable RowScope.() -> Unit = {
                    // Post notifications bell button (matching iOS)
                    val notifContext = LocalContext.current
                    IconButton(onClick = {
                        val username = profile?.username ?: ""
                        if (!isSubscribedToNotifications) {
                            ToastManager.show(notifContext.getString(fm.corus.android.R.string.other_profile_toast_will_notify_format, username))
                        } else {
                            ToastManager.show(notifContext.getString(fm.corus.android.R.string.other_profile_toast_notifications_off_format, username))
                        }
                        viewModel.togglePostNotifications(userId)
                    }) {
                        Icon(
                            imageVector = if (isSubscribedToNotifications)
                                Icons.Filled.Notifications
                            else
                                Icons.Outlined.NotificationsNone,
                            contentDescription = if (isSubscribedToNotifications) stringResource(fm.corus.android.localization.CorusStrings.other_profile_cd_stop_notifying) else stringResource(fm.corus.android.localization.CorusStrings.other_profile_cd_post_notifications),
                            tint = if (isSubscribedToNotifications) CorusColors.Accent else CorusColors.Text,
                            modifier = Modifier.size(22.dp),
                        )
                    }

                    // Favorites star button (matching iOS), gated by remote config
                    if (showCollection) {
                        ProfileCollectionButton(userId, size = 22.dp, tint = CorusColors.Text, model = collectionModel,
                            onFeed = { postId, segment ->
                                ProfileFeedCache.profileUser = profile
                                onNavigateToProfileFeed(userId, profile?.username.orEmpty(), postId, segment)
                            })
                    } else if (viewModel.favoritesEnabled) {
                        IconButton(onClick = {
                            val username = profile?.username ?: ""
                            val nowFavorite = viewModel.toggleFavorite(userId)
                            ToastManager.show(
                                notifContext.getString(
                                    if (nowFavorite) fm.corus.android.R.string.other_profile_toast_favorite_added_format
                                    else fm.corus.android.R.string.other_profile_toast_favorite_removed_format,
                                    username
                                )
                            )
                        }) {
                            Icon(
                                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                contentDescription = stringResource(
                                    if (isFavorite) fm.corus.android.localization.CorusStrings.profile_remove_from_favorites
                                    else fm.corus.android.localization.CorusStrings.profile_add_to_favorites
                                ),
                                tint = if (isFavorite) CorusColors.Accent else CorusColors.Text,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    Box {
                        val menuContext = LocalContext.current
                        val hasSongs = posts.any { it.mediaType == MediaType.TRACK }
                        val isGeneratingPlaylist by viewModel.nowPlayingManager.isGeneratingPlaylist.collectAsState()
                        val isShufflingProfile by viewModel.isShufflingProfile.collectAsState()

                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(fm.corus.android.localization.CorusStrings.other_profile_cd_menu), tint = CorusColors.Text)
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false },
                        ) {
                            if (showCollection && viewModel.favoritesEnabled) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(if (isFavorite) fm.corus.android.localization.CorusStrings.profile_remove_from_favorites else fm.corus.android.localization.CorusStrings.profile_add_to_favorites), style = CorusFont.body) },
                                    leadingIcon = { Icon(if (isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder, null, modifier = Modifier.size(20.dp), tint = if (isFavorite) CorusColors.Accent else CorusColors.Text) },
                                    onClick = {
                                        showMenu = false
                                        val nowFavorite = viewModel.toggleFavorite(userId)
                                        ToastManager.show(menuContext.getString(if (nowFavorite) fm.corus.android.R.string.other_profile_toast_favorite_added_format else fm.corus.android.R.string.other_profile_toast_favorite_removed_format, profile?.username.orEmpty()))
                                    },
                                )
                            }
                            // View Spotify Playlist (only for non-film-bot profiles)
                            if (profile?.isFilmBot != true) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(fm.corus.android.localization.CorusStrings.other_profile_menu_view_playlist), style = CorusFont.body) },
                                    leadingIcon = {
                                        Icon(
                                            painter = painterResource(fm.corus.android.R.drawable.ic_music_note_list),
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    },
                                    enabled = hasSongs && !isGeneratingPlaylist,
                                    onClick = {
                                        showMenu = false
                                        if (viewModel.shouldPaywallOtherProfilePlaylist()) {
                                            clubOfferSource = fm.corus.android.ui.screens.subscription.PaywallSource.PLAYLIST_LIMIT
                                            clubPlaylistTrialContext = fm.corus.android.domain.PlaylistTrialField.OtherProfile
                                            showClubOffer = true
                                        } else if (musicService == fm.corus.android.data.model.MusicService.YOUTUBE_MUSIC) {
                                            // No YouTube Music playlist export yet — explain, then
                                            // offer a Spotify playlist (explainer keeps quick vs all).
                                            if (fm.corus.android.domain.youtubeMusicIntegrationEnabled()) { viewModel.generatePlaylist(userId, playlistSource) } else { showYouTubeMusicPlaylistExplainer = true }
                                        } else if (fm.corus.android.domain.shouldOfferProfileFullExport(
                                                selectedSegment, profile?.trackCount, profile?.likesCount, profile?.savesCount ?: 0,
                                            )
                                        ) {
                                            showPlaylistChooser = true
                                        } else {
                                            // TIDAL generates directly (own account); Apple Music /
                                            // Deezer and SoundCloud-on-Spotify get the alert.
                                            val hasSoundCloud = playlistSource == CloudFunctionsDataSource.ProfilePlaylistSource.Posts
                                                && posts.any { it.isTrack && it.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD }
                                            if (fm.corus.android.domain.shouldShowSpotifyPlaylistAlert(musicService, hasSoundCloud, fm.corus.android.domain.youtubeMusicIntegrationEnabled())) {
                                                showPlaylistAlert = true
                                            } else {
                                                viewModel.generatePlaylist(userId, playlistSource)
                                            }
                                        }
                                    },
                                )
                            }
                            if (profile?.isFilmBot != true) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(fm.corus.android.R.string.profile_shuffle), style = CorusFont.body) },
                                    leadingIcon = { Icon(Icons.Filled.Shuffle, contentDescription = null, modifier = Modifier.size(20.dp)) },
                                    enabled = !isShufflingProfile,
                                    onClick = { showMenu = false; viewModel.shuffleProfile(userId) },
                                )
                            }
                            // Share Profile
                            DropdownMenuItem(
                                text = { Text(stringResource(fm.corus.android.localization.CorusStrings.edit_profile_share_chooser), style = CorusFont.body) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Filled.Share,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    // Launch-dark: with profile_share_enabled ON, open the
                                    // in-app Corus share sheet (DM a profile + external
                                    // actions); OFF falls back to the native Android sheet.
                                    if (viewModel.profileShareEnabled) {
                                        showShareSheet = true
                                    } else {
                                        val username = profile?.username ?: ""
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "https://corus.fm/u/$username")
                                        }
                                        menuContext.startActivity(Intent.createChooser(shareIntent, null))
                                    }
                                },
                            )
                            // Mute/Unmute (hidden for the official @corusteam account,
                            // which can never be muted — also enforced server-side)
                            if (!fm.corus.android.data.OfficialAccounts.isOfficial(userId)) {
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isMuted) stringResource(fm.corus.android.localization.CorusStrings.common_unmute) else stringResource(fm.corus.android.localization.CorusStrings.other_profile_menu_mute),
                                            style = CorusFont.body,
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            if (isMuted) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                                            contentDescription = null,
                                        )
                                    },
                                    onClick = {
                                        viewModel.toggleMute(userId)
                                        showMenu = false
                                    },
                                )
                            }
                            if (profile?.isBot != true) {
                                HorizontalDivider()
                                // Report
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            stringResource(fm.corus.android.localization.CorusStrings.profile_report),
                                            style = CorusFont.body,
                                            color = CorusColors.Error,
                                        )
                                    },
                                    onClick = { showMenu = false },
                                )
                                // Block/Unblock (hidden for the official @corusteam account,
                                // which can never be blocked — also enforced server-side)
                                if (!fm.corus.android.data.OfficialAccounts.isOfficial(userId)) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isBlocked) stringResource(fm.corus.android.localization.CorusStrings.profile_unblock) else stringResource(fm.corus.android.localization.CorusStrings.comments_menu_block),
                                                style = CorusFont.body,
                                                color = CorusColors.Error,
                                            )
                                        },
                                        onClick = {
                                            showMenu = false
                                            if (isBlocked) viewModel.unblockUser(userId)
                                            else viewModel.blockUser(userId)
                                        },
                                    )
                                }
                            }
                        }
                    }
    }

    Scaffold(
        modifier = frost.scaffoldModifier,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            // Immersive draws the shared frosted bar over the content below instead.
            if (!immersive) {
                TopAppBar(
                    title = { otherProfileTitle() },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = if (dismissesSheet) Icons.Filled.KeyboardArrowDown else Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(if (dismissesSheet) fm.corus.android.localization.CorusStrings.corus_live_close else fm.corus.android.localization.CorusStrings.common_back),
                                tint = CorusColors.Text,
                            )
                        }
                    },
                    actions = { if (!isOwnProfile && !isBlocked && !profileUnavailable) profileActions() },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = CorusColors.Background),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                )
            }
        },
    ) { padding ->
        val haptics = LocalHapticManager.current
        val pullState = rememberPullToRefreshState()
        // One Box so the frosted bar (below) overlays whatever state renders; `run`
        // keeps the existing early-`return`s while still reaching the bar afterwards.
        Box(modifier = Modifier.fillMaxSize()) {
        run {
        // Banned (shadow or hard) or deleted account: getProfileData returned
        // NOT_FOUND, so the ViewModel bounced instead of loading. Show a neutral
        // "unavailable" state — never the stale header — and stop here.
        if (profileUnavailable) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = CorusSpacing.md),
                ) {
                    Text(
                        stringResource(fm.corus.android.localization.CorusStrings.other_profile_unavailable_title),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Text,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.sm))
                    Text(
                        stringResource(fm.corus.android.localization.CorusStrings.other_profile_unavailable_subtitle),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                    )
                }
            }
            return@run
        }
        if (isBlocked) {
            val blockedProfile = profile
            val blockedUsername = blockedProfile?.username ?: initialUsername.orEmpty()
            val blockedDisplayName = blockedProfile?.displayName
                ?: initialDisplayName
                ?: blockedUsername
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = CorusSpacing.xl),
                ) {
                    UserAvatarView(
                        avatarURL = blockedProfile?.avatarURL ?: initialAvatarURL,
                        avatarThumbURL = blockedProfile?.avatarThumbURL ?: initialAvatarThumbURL,
                        displayName = blockedDisplayName,
                        size = headerAvatarSize,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.md))
                    Text(
                        text = if (blockedUsername.isBlank()) "" else "@$blockedUsername",
                        style = CorusFont.usernameLarge,
                        color = CorusColors.Text,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.md))
                    Text(
                        stringResource(fm.corus.android.localization.CorusStrings.other_profile_blocked_message),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.xs))
                    Text(
                        stringResource(fm.corus.android.localization.CorusStrings.profile_blocked_limited_body),
                        style = CorusFont.body,
                        color = CorusColors.Tertiary,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(modifier = Modifier.height(CorusSpacing.md))
                    Row(horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm)) {
                        Button(onClick = { viewModel.unblockUser(userId) }) {
                            Text(stringResource(fm.corus.android.localization.CorusStrings.profile_unblock))
                        }
                        OutlinedButton(onClick = { showBlockedReportSheet = true }) {
                            Text(
                                stringResource(fm.corus.android.localization.CorusStrings.profile_report),
                                color = CorusColors.Error,
                            )
                        }
                    }
                }
            }
            return@run
        }
        val hasInitialData = initialDisplayName != null && initialUsername != null
        val waitForMapCity = viewModel.mapEnabled && !mapCityResolved
        val reserveCityLine = viewModel.expectCitySkeleton(userId, expectMapCity)
        if ((isLoading && profile == null) || waitForMapCity) {
            if (hasInitialData && !waitForMapCity) {
                // Show real header with initial data from the feed; only shimmer the posts grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = if (immersive) frost.contentTopPadding else padding.calculateTopPadding()),
                    // Match the loaded grid: clear the shared frosted bottom bar.
                    contentPadding = PaddingValues(bottom = padding.calculateBottomPadding()),
                ) {
                    item(span = { GridItemSpan(3) }) {
                        Column {
                            // Avatar + display name + stats (Instagram identity)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = headerHPad)
                                    .padding(top = CorusSpacing.sm),
                                verticalAlignment = if (reserveCityLine) Alignment.Top else Alignment.CenterVertically,
                            ) {
                                UserAvatarView(
                                    avatarURL = initialAvatarURL,
                                    avatarThumbURL = initialAvatarThumbURL,
                                    displayName = initialDisplayName,
                                    size = headerAvatarSize,
                                )

                                Spacer(modifier = Modifier.width(CorusSpacing.profileAvatarTextGap))

                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .padding(top = if (reserveCityLine) 4.dp else 0.dp),
                                    horizontalAlignment = Alignment.Start,
                                ) {
                                    Text(
                                        text = initialDisplayName,
                                        style = CorusFont.usernameLarge,
                                        color = CorusColors.Text,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (reserveCityLine) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 4.dp)
                                                .width(88.dp)
                                                .height(11.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .shimmer()
                                                .background(CorusColors.Skeleton),
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(if (reserveCityLine) 8.dp else 4.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Start,
                                    ) {
                                        val statMod = Modifier.weight(1f)
                                        StatItemOrSkeleton(
                                            count = initialCymbalCount,
                                            label = stringResource(
                                                if (initialCymbalCount == 1) fm.corus.android.localization.CorusStrings.post_noun
                                                else fm.corus.android.localization.CorusStrings.profile_stat_coruses,
                                            ),
                                            modifier = statMod,
                                            instagram = true,
                                        )
                                        StatItemOrSkeleton(
                                            count = initialFollowerCount,
                                            label = stringResource(fm.corus.android.localization.CorusStrings.hashtag_followers),
                                            modifier = statMod,
                                            instagram = true,
                                        )
                                        StatItemOrSkeleton(
                                            count = initialFollowingCount,
                                            label = stringResource(fm.corus.android.localization.CorusStrings.profile_stat_following),
                                            modifier = statMod,
                                            instagram = true,
                                        )
                                    }
                                }
                            }

                            if (!initialBio.isNullOrBlank()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = headerHPad)
                                        .padding(top = CorusSpacing.sm),
                                ) {
                                    // Transient skeleton header shown until the live profile
                                    // lands; cap at 3 lines (no expand) to match the real
                                    // ExpandableBioText below so the bio doesn't jump on swap.
                                    Text(
                                        text = initialBio,
                                        style = CorusFont.bio,
                                        color = CorusColors.Secondary,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }

                            if (!isOwnProfile) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = headerHPad)
                                        .padding(
                                            top = CorusSpacing.sm +
                                                if (initialBio.isNullOrBlank()) {
                                                    CorusSpacing.profileEmptyInfoActionsExtra
                                                } else {
                                                    0.dp
                                                },
                                        ),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
                                ) {
                                    val hintFollowing = initialIsFollowing == true
                                    ProfileFollowPill(isFollowing = hintFollowing)
                                    ProfileMessagePill(
                                        onClick = {
                                            onNavigateToMessages(
                                                viewModel.resolveDirectThreadId(userId),
                                                userId,
                                            )
                                        },
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(CorusSpacing.profileActionHeight)
                                            .clip(RoundedCornerShape(50))
                                            .border(1.dp, CorusColors.Divider, RoundedCornerShape(50))
                                            .padding(horizontal = CorusSpacing.sm),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.QueueMusic,
                                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.profile_playlist_button),
                                            modifier = Modifier.size(CorusSpacing.profileActionPlaylistIcon),
                                            tint = CorusColors.Secondary,
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(CorusSpacing.lg))

                            // Segment tabs
                            val selectedLineColor = CorusColors.Text
                            val unselectedLineColor = CorusColors.Divider
                            Row(modifier = Modifier.fillMaxWidth()) {
                                listOf(
                                    stringResource(fm.corus.android.localization.CorusStrings.profile_tab_music),
                                    stringResource(fm.corus.android.localization.CorusStrings.profile_tab_film),
                                    stringResource(fm.corus.android.localization.CorusStrings.profile_tab_likes),
                                ).forEachIndexed { index, title ->
                                    val isSelected = index == 0
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .drawBehind {
                                                val strokeWidth = if (isSelected) 3.dp.toPx() else 0.5.dp.toPx()
                                                val lineColor = if (isSelected) selectedLineColor else unselectedLineColor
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
                                        Text(
                                            text = title,
                                            style = CorusFont.tabLabel,
                                            color = if (isSelected) CorusColors.Text else CorusColors.Tertiary,
                                        )
                                    }
                                }
                            }

                            // Skeleton grid for posts
                            SkeletonProfileGrid()
                        }
                    }
                }
                return@run
            }

            // No initial data — show full skeleton
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(top = if (immersive) frost.contentTopPadding else 0.dp),
            ) {
                if (initialAvatarURL != null || initialAvatarThumbURL != null) {
                    SkeletonProfileWithAvatar(
                        avatarURL = initialAvatarURL,
                        avatarThumbURL = initialAvatarThumbURL,
                        reserveCityLine = reserveCityLine,
                    )
                } else {
                    SkeletonProfileView(
                        showIconHeaderRow = false,
                        reserveCityLine = reserveCityLine,
                    )
                }
                SkeletonProfileGrid()
            }
            return@run
        }

        if (profile == null && hasLoadError) {
            OfflineRetryState(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                onRetry = { viewModel.retryLoad(userId) },
            )
            return@run
        }

        val currentProfile = profile ?: return@run

        // Helper: populate cache and navigate to profile feed
        val navigateToFeed: (String) -> Unit = { postId ->
            val filteredForNav = when {
                currentProfile.isMusicBot -> posts.filter { it.mediaType == MediaType.TRACK }
                currentProfile.isFilmBot -> posts.filter { it.mediaType == MediaType.MOVIE }
                else -> when (selectedSegment) {
                    0 -> posts.filter { it.mediaType == MediaType.TRACK }
                    1 -> posts.filter { it.mediaType == MediaType.MOVIE }
                    2 -> likedPosts
                    else -> posts
                }
            }
            ProfileFeedCache.posts = filteredForNav
            ProfileFeedCache.hasMore = if (selectedSegment == 2) likedHasMore else hasMore
            ProfileFeedCache.profileUser = currentProfile
            onNavigateToProfileFeed(
                currentProfile.id,
                currentProfile.username,
                postId,
                selectedSegment,
            )
        }

        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Fixed(3),
            // Unclipped haze source (see ProfileFeedScreen) + pull-to-refresh as a
            // modifier so the grid renders behind the frosted status strip; also a
            // source for the shared frosted bottom bar so the grid blurs under it too.
            modifier = Modifier
                .fillMaxSize()
                .then(frost.hazeSourceModifier())
                .contentHazeSource()
                .pullToRefresh(
                    enabled = !inProfileSheet,
                    isRefreshing = isRefreshing,
                    state = pullState,
                    onRefresh = {
                        // Mirrors iOS OtherProfileView.refreshable haptic.
                        haptics.impact(HapticManager.ImpactStyle.LIGHT)
                        val onFilmsTab = !currentProfile.isBot && selectedSegment == 1
                        val onLikesTab = !currentProfile.isBot && selectedSegment == 2
                        viewModel.refresh(userId, includeFilms = onFilmsTab, includeLikes = onLikesTab)
                    },
                ),
            contentPadding = PaddingValues(
                top = if (immersive) frost.contentTopPadding else 0.dp,
                bottom = padding.calculateBottomPadding(),
            ),
        ) {
            item(span = { GridItemSpan(3) }) {
                Column {
                    // Avatar + display name + stats (Instagram identity)
                    val city = mapCity?.takeIf { viewModel.mapEnabled }
                    val hasCity = !city?.label.isNullOrEmpty()
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = headerHPad)
                            .padding(top = CorusSpacing.sm),
                        verticalAlignment = if (hasCity) Alignment.Top else Alignment.CenterVertically,
                    ) {
                        fm.corus.android.ui.screens.live.LiveProfileAvatar(currentProfile.id, showPhoto = { showAvatarFullScreen = true }) {
                            UserAvatarView(
                                avatarURL = currentProfile.avatarURL,
                                displayName = currentProfile.displayName,
                                size = headerAvatarSize,
                            )
                        }

                        Spacer(modifier = Modifier.width(CorusSpacing.profileAvatarTextGap))

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(top = if (hasCity) 4.dp else 0.dp),
                            horizontalAlignment = Alignment.Start,
                        ) {
                            ProfileCityNameRow(
                                displayName = currentProfile.displayName,
                                cityLabel = city?.label,
                                onCityClick = city?.takeIf { !suppressMapCityNavigation }?.let { { onNavigateToMap(it.cityId) } },
                            )
                            Spacer(modifier = Modifier.height(if (hasCity) 8.dp else 4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Start,
                            ) {
                                val statMod: Modifier = Modifier.weight(1f)
                                StatItem(
                                    count = currentProfile.cymbalCount,
                                    label = stringResource(
                                        if (currentProfile.cymbalCount == 1) fm.corus.android.localization.CorusStrings.post_noun
                                        else fm.corus.android.localization.CorusStrings.profile_stat_coruses,
                                    ),
                                    modifier = statMod,
                                    instagram = true,
                                )
                                StatItem(
                                    count = currentProfile.followerCount,
                                    label = stringResource(fm.corus.android.localization.CorusStrings.hashtag_followers),
                                    modifier = statMod.clickable { onNavigateToFollowList(userId, true, currentProfile.username, currentProfile.followerCount, currentProfile.followingCount) },
                                    instagram = true,
                                )
                                StatItem(
                                    count = currentProfile.followingCount,
                                    label = stringResource(fm.corus.android.localization.CorusStrings.profile_stat_following),
                                    modifier = statMod.clickable { onNavigateToFollowList(userId, false, currentProfile.username, currentProfile.followerCount, currentProfile.followingCount) },
                                    instagram = true,
                                )
                            }
                        }
                    }

                    TrophyCase(currentProfile, onPost = onNavigateToPost,
                        onFeed = { postId, segment ->
                            ProfileFeedCache.profileUser = currentProfile
                            onNavigateToProfileFeed(userId, currentProfile.username, postId, segment)
                        })
                    val hasUserInfo = currentProfile.bio.isNotBlank() ||
                        !currentProfile.website.isNullOrBlank()

                    // iOS ProfileHeaderView: bio/link sit 8pt under the avatar;
                    // no spacer when both are empty.
                    if (hasUserInfo) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = headerHPad)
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

                    if (!isOwnProfile) {
                        val playlistContext = LocalContext.current
                        val isFilmTab = profile?.isBot == false && selectedSegment == 1
                        val instagramHasSongs = when (playlistSource) {
                            CloudFunctionsDataSource.ProfilePlaylistSource.Posts ->
                                !isFilmTab && posts.any { it.mediaType == MediaType.TRACK }
                            else -> true
                        }
                        val instagramGenerating by viewModel.nowPlayingManager.isGeneratingPlaylist.collectAsState()
                        val playlistError by viewModel.nowPlayingManager.playlistError.collectAsState()
                        LaunchedEffect(playlistError) {
                            if (playlistError != null) {
                                ToastManager.show(playlistError!!)
                                viewModel.nowPlayingManager.clearPlaylistError()
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = headerHPad)
                                .padding(
                                    top = CorusSpacing.sm +
                                        if (hasUserInfo) 0.dp else CorusSpacing.profileEmptyInfoActionsExtra,
                                ),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
                        ) {
                            ProfileFollowPill(
                                isFollowing = isFollowing,
                                followsMe = followsMe,
                                onClick = {
                                    if (isFollowing) {
                                        showFollowingSheet = true
                                        viewModel.logFollowingOptionsOpened(userId)
                                    } else {
                                        viewModel.toggleFollow(userId)
                                    }
                                },
                            )
                            if (!currentProfile.isBot) {
                                ProfileMessagePill(
                                    onClick = {
                                        onNavigateToMessages(
                                            viewModel.resolveDirectThreadId(userId),
                                            userId,
                                        )
                                    },
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .border(1.dp, CorusColors.Divider, RoundedCornerShape(50))
                                    .clickable(enabled = instagramHasSongs && !instagramGenerating) {
                                        if (!instagramHasSongs) {
                                            ToastManager.show(playlistContext.getString(fm.corus.android.localization.CorusStrings.profile_toast_no_songs_for_playlist))
                                        } else if (viewModel.shouldPaywallOtherProfilePlaylist()) {
                                            clubOfferSource = fm.corus.android.ui.screens.subscription.PaywallSource.PLAYLIST_LIMIT
                                            clubPlaylistTrialContext = fm.corus.android.domain.PlaylistTrialField.OtherProfile
                                            showClubOffer = true
                                        } else if (musicService == fm.corus.android.data.model.MusicService.YOUTUBE_MUSIC) {
                                            if (fm.corus.android.domain.youtubeMusicIntegrationEnabled()) { viewModel.generatePlaylist(userId, playlistSource) } else { showYouTubeMusicPlaylistExplainer = true }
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
                                                viewModel.generatePlaylist(userId, playlistSource)
                                            }
                                        }
                                    }
                                    .height(CorusSpacing.profileActionHeight)
                                    .padding(horizontal = CorusSpacing.sm),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (instagramGenerating) {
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
                                            .alpha(if (!instagramHasSongs) 0.35f else 1f),
                                        tint = CorusColors.Secondary,
                                    )
                                }
                            }
                        }
                    }

                    val tasteMatch = matchData?.takeIf { !isOwnProfile && it.hasDisplayableTiles }
                    val artist = linkedArtist
                    if (viewModel.isProfileArtistLinkEnabled && artist != null) {
                        Spacer(modifier = Modifier.height(CorusSpacing.md))
                        ProfileArtistLinkCard(
                            artist = artist,
                            match = tasteMatch,
                            onArtistTap = {
                                viewModel.logProfileArtistLinkTapped(artist.id, userId)
                                onNavigateToArtist?.invoke(
                                    ArtistPageRoute(
                                        artistId = artist.id,
                                        name = artist.name.ifBlank { null },
                                        imageUrl = artist.imageUrl,
                                    ),
                                )
                            },
                            onMatchTap = tasteMatch?.let { { showMatchSheet = true } },
                        )
                    } else if (tasteMatch != null) {
                        Spacer(modifier = Modifier.height(CorusSpacing.md))
                        TasteMatchTeaser(
                            match = tasteMatch,
                            onClick = { showMatchSheet = true },
                            modifier = Modifier.padding(horizontal = pillHPad),
                        )
                    }

                    Spacer(modifier = Modifier.height(CorusSpacing.lg))

                    // Segment control — bots only show their content type (no tabs)
                    val tabMusic = stringResource(fm.corus.android.localization.CorusStrings.profile_tab_music)
                    val tabFilm = stringResource(fm.corus.android.localization.CorusStrings.profile_tab_film)
                    val tabLikes = stringResource(fm.corus.android.localization.CorusStrings.profile_tab_likes)
                    val otherTabsOrder = when {
                        currentProfile.isMusicBot -> listOf(0)
                        currentProfile.isFilmBot -> listOf(0)
                        else -> currentProfile.visibleMediaTabIndices() + listOf(2)
                    }
                    val tabs = otherTabsOrder.map { logical ->
                        when {
                            currentProfile.isFilmBot -> tabFilm
                            logical == 0 -> tabMusic
                            logical == 1 -> tabFilm
                            else -> tabLikes
                        }
                    }
                    if (!currentProfile.isBot) {
                        val tabSelectedColor = CorusColors.Text
                        val tabUnselectedColor = CorusColors.Divider
                        Row(modifier = Modifier.fillMaxWidth()) {
                            tabs.forEachIndexed { index, title ->
                                val logicalSegment = otherTabsOrder[index]
                                val isSelected = selectedSegment == logicalSegment
                                Column(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clickable {
                                            if (logicalSegment != selectedSegment) {
                                                haptics.impact(HapticManager.ImpactStyle.LIGHT)
                                            }
                                            userSelectedSegment = logicalSegment
                                            isFeaturedArtReady = false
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
                                    Text(
                                        text = title,
                                        style = CorusFont.tabLabel,
                                        color = if (isSelected) CorusColors.Text else CorusColors.Tertiary,
                                    )
                                }
                            }
                        }
                    }

                    // Filter posts by segment
                    val filteredPosts = when {
                        currentProfile.isMusicBot -> posts.filter { it.mediaType == MediaType.TRACK }
                        currentProfile.isFilmBot -> posts.filter { it.mediaType == MediaType.MOVIE }
                        else -> when (selectedSegment) {
                            0 -> posts.filter { it.mediaType == MediaType.TRACK }
                            1 -> posts.filter { it.mediaType == MediaType.MOVIE }
                            2 -> likedPosts // Likes — the owner's liked posts, not their own
                            else -> posts
                        }
                    }

                    // Whether we're on a "featured" tab (music/film, not likes)
                    val isFeaturedTab = when {
                        currentProfile.isBot -> true // Bots always show featured
                        else -> selectedSegment <= 1
                    }

                    // Featured post — only for Music/Film tabs (matching iOS)
                    // FILM tab uses a single render path so view identity stays
                    // stable through loading→loaded (no remount, no shimmer
                    // restart, no frame Image re-decode).
                    val filmFetchPending = !currentProfile.isBot && selectedSegment == 1 && (isLoadingFilms || !hasFetchedFilmPage)
                    val filmFeaturedPost = if (selectedSegment == 1) filteredPosts.firstOrNull() else null
                    // Hold the MUSIC tab on the skeleton (never the "No songs
                    // yet" empty state) while songs the recency window missed
                    // are still being backfilled. Resolves to the empty state
                    // only once we've confirmed there are no songs: trackCount
                    // == 0, or the backfill returned nothing. The trackCount
                    // null-or-positive check keeps the skeleton up while the
                    // counter is still unknown so it can't flash empty. Mirrors
                    // iOS OtherProfileView's songsPending in segmentAndGrid.
                    val songsPending = !currentProfile.isBot && selectedSegment == 0 &&
                        ProfileTabPreferences.shouldHoldEmptyState(
                            isLoading = isLoading || isLoadingSongs,
                            hasFetchedPage = hasFetchedSongPage,
                            itemCount = filteredPosts.size,
                            totalCount = currentProfile.trackCount,
                        ) && (isLoading || isLoadingSongs || hasMore)
                    if (selectedSegment == 0 && songsPending) {
                        // Backfill pending — show skeleton (covers featured +
                        // grid) instead of the empty state. The grid block below
                        // emits nothing for it.
                        SkeletonProfileGrid(isFilmStyle = false)
                    } else if (selectedSegment == 1 && (filmFetchPending || filmFeaturedPost != null)) {
                        val userProfile = profile
                        val featuredEngagement = filmFeaturedPost?.let { engagementStates[it.id] }
                        FeaturedMoviePosterView(
                            post = filmFeaturedPost,
                            frameStyle = userProfile?.frameStyle ?: fm.corus.android.data.model.FrameStyle.BLACK,
                            rainIntensity = if (filmFeaturedPost == null || userProfile == null) fm.corus.android.data.model.RainIntensity.OFF else userProfile.rainIntensity,
                            snowIntensity = if (filmFeaturedPost == null || userProfile == null) fm.corus.android.data.model.SnowIntensity.OFF else userProfile.snowIntensity,
                            discoIntensity = if (filmFeaturedPost == null || userProfile == null) fm.corus.android.data.model.DiscoIntensity.OFF else userProfile.visibleDiscoIntensity(LocalCorusDarkTheme.current),
                            likeCount = featuredEngagement?.likeCount ?: (filmFeaturedPost?.likeCount ?: 0),
                            isLiked = featuredEngagement?.isLiked ?: (filmFeaturedPost?.isLiked ?: false),
                            onLikeTap = { filmFeaturedPost?.let { viewModel.toggleLike(it.id) } },
                            onPostTap = { filmFeaturedPost?.let { navigateToFeed(it.id) } },
                        )
                    } else if (filteredPosts.isNotEmpty() && isFeaturedTab) {
                        // Music tab path (segment 0 or bot): unchanged.
                        val featured = filteredPosts.first()
                        val userProfile = profile
                        if (userProfile != null && !isFeaturedArtReady) {
                            Box {
                                Box(modifier = Modifier
                                    .fillMaxWidth()
                                    .alpha(0f)
                                ) {
                                    FeaturedCymbalView(
                                        post = featured,
                                        vinylStyle = userProfile.vinylStyle,
                                        musicService = musicService,
                                        onArtReady = { isFeaturedArtReady = true },
                                    )
                                }
                                SkeletonProfileGrid(isFilmStyle = false)
                            }
                        } else if (userProfile != null) {
                            val featuredEngagement = engagementStates[featured.id]
                            val shouldStagger = !didRevealFromSkeleton
                            LaunchedEffect(Unit) { didRevealFromSkeleton = true }
                            val featuredCtx = LocalContext.current
                            val featuredScope = rememberCoroutineScope()
                            FeaturedCymbalView(
                                post = featured,
                                vinylStyle = userProfile.vinylStyle,
                                musicService = musicService,
                                rainIntensity = userProfile.rainIntensity,
                                snowIntensity = userProfile.snowIntensity,
                                discoIntensity = userProfile.visibleDiscoIntensity(LocalCorusDarkTheme.current),
                                likeCount = featuredEngagement?.likeCount ?: featured.likeCount,
                                isLiked = featuredEngagement?.isLiked ?: featured.isLiked,
                                onLikeTap = { viewModel.toggleLike(featured.id) },
                                onSpotifyTap = {
                                    val track = featured.track
                                    if (track.source == fm.corus.android.data.model.TrackSource.BANDCAMP) {
                                        track.bandcampLinkOutUrl?.takeIf { it.isNotBlank() }?.let {
                                            runCatching { featuredCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                                        }
                                    } else if (track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD) {
                                        track.soundcloudPermalinkUrl?.takeIf { it.isNotBlank() }?.let {
                                            runCatching { featuredCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                                        }
                                    } else if (track.source == fm.corus.android.data.model.TrackSource.APPLEMUSIC) {
                                        val displayed = fm.corus.android.domain.SongPlayRouting.displayedLinkOutService(
                                            track.source,
                                            musicService,
                                            knownNotOnSpotify = track.notOnSpotify,
                                        )
                                        if (displayed == fm.corus.android.data.model.MusicService.SPOTIFY) {
                                            featuredScope.launch {
                                                val url = viewModel.resolveSpotifyFromAppleTrack(track)
                                                if (!url.isNullOrBlank()) {
                                                    runCatching { featuredCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                                }
                                            }
                                        } else {
                                            track.appleMusicURL?.takeIf { it.isNotBlank() }?.let {
                                                runCatching { featuredCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(it))) }
                                            }
                                        }
                                    } else if (musicService == fm.corus.android.data.model.MusicService.SPOTIFY) {
                                        val uri = track.spotifyURI.ifBlank { track.spotifyWebURL }
                                        if (uri.isNotBlank()) runCatching { featuredCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) }
                                    } else {
                                        featuredScope.launch {
                                            val url = viewModel.resolveServiceLinkUrl(track)
                                            if (!url.isNullOrBlank()) runCatching { featuredCtx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                                        }
                                    }
                                },
                                onPostTap = { navigateToFeed(featured.id) },
                                staggerVinyl = shouldStagger,
                            )
                        }
                    } else if (filteredPosts.isEmpty() && !isLoading
                        && !(selectedSegment == 2 && (isLoadingLiked || !hasFetchedLikedPage) && currentProfile.likesCount != 0)) {
                        // Empty state per segment (matching iOS: icon + text, no emoji)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val noSongsMsg = stringResource(fm.corus.android.localization.CorusStrings.other_profile_empty_no_songs)
                            val noFilmsMsg = stringResource(fm.corus.android.localization.CorusStrings.parity_6683bd1a6bb4)
                            val noLikedMsg = stringResource(fm.corus.android.localization.CorusStrings.profile_empty_likes)
                            val (icon, message) = when {
                                currentProfile.isMusicBot || (!currentProfile.isBot && selectedSegment == 0) ->
                                    Icons.Filled.MusicNote to noSongsMsg
                                currentProfile.isFilmBot || (!currentProfile.isBot && selectedSegment == 1) ->
                                    Icons.Filled.Movie to noFilmsMsg
                                else -> Icons.Outlined.FavoriteBorder to noLikedMsg
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(36.dp),
                                    tint = CorusColors.Tertiary,
                                )
                                Spacer(modifier = Modifier.height(CorusSpacing.sm))
                                Text(message, style = CorusFont.bodyMedium, color = CorusColors.Secondary)
                            }
                        }
                    }
                }
            }

            // Album art grid (filtered)
            @Suppress("NAME_SHADOWING")
            val filteredPosts = when {
                currentProfile.isMusicBot -> posts.filter { it.mediaType == MediaType.TRACK }
                currentProfile.isFilmBot -> posts.filter { it.mediaType == MediaType.MOVIE }
                else -> when (selectedSegment) {
                    0 -> posts.filter { it.mediaType == MediaType.TRACK }
                    1 -> posts.filter { it.mediaType == MediaType.MOVIE }
                    2 -> likedPosts
                    else -> posts
                }
            }
            // For Likes, show all posts in grid (no featured);
            // for Music/Film (and bots), skip the first post (already shown as featured)
            @Suppress("NAME_SHADOWING")
            val isFeaturedTab = currentProfile.isBot || selectedSegment <= 1
            // distinctBy guards the LazyGrid against duplicate ids (paginated
            // server data can occasionally overlap) — duplicates would crash
            // SubcomposeLayout with "Key … was already used".
            val gridPosts = (if (isFeaturedTab) filteredPosts.drop(1) else filteredPosts)
                .distinctBy { it.id }
            val filmGridLoading = !currentProfile.isBot && selectedSegment == 1 && (isLoadingFilms || !hasFetchedFilmPage)
            val likesGridLoading = !currentProfile.isBot && selectedSegment == 2 &&
                (isLoadingLiked || !hasFetchedLikedPage) && likedPosts.isEmpty() &&
                currentProfile.likesCount != 0
            // Recomputed here (different scope than the featured block). When
            // pending, the featured block renders SkeletonProfileGrid which
            // already covers the grid region, so this block emits nothing —
            // exactly like the music isFeaturedArtReady path below.
            val songGridPending = !currentProfile.isBot && selectedSegment == 0 &&
                ProfileTabPreferences.shouldHoldEmptyState(
                    isLoading = isLoading || isLoadingSongs,
                    hasFetchedPage = hasFetchedSongPage,
                    itemCount = filteredPosts.size,
                    totalCount = currentProfile.trackCount,
                ) && (isLoading || isLoadingSongs || hasMore)
            // Hide grid while featured art is loading (skeleton in header covers both areas)
            if (isFeaturedTab && selectedSegment == 0 && !isFeaturedArtReady && filteredPosts.isNotEmpty()) {
                // Music featured uses SkeletonProfileGrid in the header; emit nothing.
            } else if (songGridPending) {
                // Music backfill pending — featured block shows SkeletonProfileGrid; emit nothing.
            } else if (likesGridLoading) {
                // Skeleton grid cells while the owner's likes load (matching iOS + self profile).
                items(15) { index ->
                    val transition = rememberInfiniteTransition(label = "likesSkeletonPulse")
                    val alpha by transition.animateFloat(
                        initialValue = 0.85f,
                        targetValue = 0.3f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 750, easing = EaseInOut),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(offsetMillis = index * 80),
                        ),
                        label = "likesSkeletonAlpha",
                    )
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .background(CorusColors.Skeleton.copy(alpha = alpha)),
                    )
                }
            } else if (filmGridLoading) {
                // FILM tab now uses the in-place FeaturedMoviePosterView shell, so we
                // need to render grid skeleton cells here.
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
            } else if (gridPosts.isNotEmpty()) {
                val isFilmPoster = currentProfile.isFilmBot || (!currentProfile.isMusicBot && selectedSegment == 1)
                items(gridPosts, key = { it.id }) { post ->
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
                            .clickable { navigateToFeed(post.id) },
                    )
                }
            }

            // Loading more indicator
            if (isLoadingMore) {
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
        // Refresh spinner + frosted bar overlay the whole content area (all states).
        if (!inProfileSheet) PullToRefreshDefaults.Indicator(
            state = pullState,
            isRefreshing = isRefreshing,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = if (immersive) frost.contentTopPadding else padding.calculateTopPadding()),
        )
        if (immersive) {
            ImmersiveFrostedBar(
                hazeState = frost.hazeState,
                title = titleUsername,
                onBack = onBack,
                topInset = frost.statusBarPadding,
                titleContent = otherProfileTitle,
                dismissesSheet = dismissesSheet,
                actions = { if (!isOwnProfile && !isBlocked && !profileUnavailable) profileActions() },
            )
        }
        }

    }

    // Full-screen avatar overlay (outside Scaffold to cover entire screen)
    FullScreenAvatarOverlay(
        avatarURL = profile?.avatarURL,
        visible = showAvatarFullScreen,
        onDismiss = { showAvatarFullScreen = false },
    )

    if (showFavoritesFeedGuide && viewModel.newFeedTabEnabled && viewModel.favoritesEnabled) {
        fm.corus.android.ui.screens.feed.FavoritesFeedGuideSheet(onDismiss = viewModel::dismissFavoritesFeedGuide)
    }

    if (showFollowingSheet) {
        val followingSheetState = rememberGuardedSheetState(skipPartiallyExpanded = true)
        val followingSheetContext = LocalContext.current
        CorusModalBottomSheet(
            onDismissRequest = { showFollowingSheet = false },
            sheetState = followingSheetState,
            dragHandle = { BottomSheetDefaults.DragHandle() },
        ) {
            CorusSystemBars()
            FollowingOptionsSheet(
                username = profile?.username.orEmpty(),
                isFavorited = isFavorite,
                isMuted = isMuted,
                showFavorites = viewModel.favoritesEnabled,
                showMute = !fm.corus.android.data.OfficialAccounts.isOfficial(userId),
                onFavorite = {
                    showFollowingSheet = false
                    val username = profile?.username ?: ""
                    val nowFavorite = viewModel.toggleFavorite(userId)
                    ToastManager.show(
                        followingSheetContext.getString(
                            if (nowFavorite) fm.corus.android.R.string.other_profile_toast_favorite_added_format
                            else fm.corus.android.R.string.other_profile_toast_favorite_removed_format,
                            username,
                        ),
                    )
                },
                onMute = {
                    showFollowingSheet = false
                    viewModel.toggleMute(userId)
                },
                onUnfollow = {
                    showFollowingSheet = false
                    viewModel.toggleFollow(userId)
                },
            )
        }
    }

    if (showBlockedReportSheet) {
        CorusModalBottomSheet(onDismissRequest = { showBlockedReportSheet = false }) {
            ReportSheet(
                contentType = ReportContentType.USER,
                contentId = userId,
                authRepository = viewModel.authRepository,
                userRepository = viewModel.userRepository,
                analyticsService = viewModel.analyticsService,
                onDismiss = { showBlockedReportSheet = false },
            )
        }
    }

    // Club offer sheet
    if (showClubOffer) {
        val clubSheetState = fm.corus.android.ui.components.rememberGuardedSheetState()
        fm.corus.android.ui.components.CorusModalBottomSheet(
            onDismissRequest = { showClubOffer = false },
            sheetState = clubSheetState,
            dragHandle = { androidx.compose.material3.BottomSheetDefaults.DragHandle() },
        ) {
            CorusSystemBars()
            BackHandler { showClubOffer = false }
            fm.corus.android.ui.screens.subscription.CymbalClubOfferSheet(
                source = clubOfferSource,
                playlistTrialContext = clubPlaylistTrialContext,
                onDismiss = { showClubOffer = false },
            )
        }
    }

    // Profile share sheet (in-app Corus DM share), gated by profile_share_enabled.
    if (showShareSheet) {
        val p = profile
        if (p == null) {
            showShareSheet = false
        } else {
            val shareSheetState = fm.corus.android.ui.components.rememberGuardedSheetState(skipPartiallyExpanded = true)
            val sentMsg = stringResource(fm.corus.android.localization.CorusStrings.share_toast_message_sent)
            LaunchedEffect(Unit) { viewModel.loadRecentShareContacts() }
            fm.corus.android.ui.components.CorusModalBottomSheet(
                onDismissRequest = { showShareSheet = false },
                sheetState = shareSheetState,
                dragHandle = null,
            ) {
                CorusSystemBars()
                BackHandler { showShareSheet = false }
                ShareMediaSheet(
                    subject = ShareMediaSubject.Profile(
                        ShareProfileSubject(
                            id = p.id,
                            username = p.username,
                            displayName = p.displayName,
                            avatarUrl = p.avatarURL,
                        )
                    ),
                    recentContacts = recentShareContacts,
                    searchResults = shareSearchResults,
                    isSearching = isShareSearching,
                    isLoadingContacts = isLoadingShareContacts,
                    onSearchQueryChange = { query -> viewModel.searchShareUsers(query) },
                    onSendToUser = { recipient, message ->
                        viewModel.sendProfileToUser(recipient.id, p.id, p.username, p.displayName, p.avatarURL, message)
                        ToastManager.show(sentMsg)
                        showShareSheet = false
                    },
                    onDismiss = { showShareSheet = false },
                    profileShareAnalytics = ProfileShareAnalytics(
                        profileUserId = p.id,
                        isOwnProfile = false,
                        entryPoint = "overflow_menu",
                        onShared = { method, _ ->
                            viewModel.logProfileShared(
                                profileUserId = p.id,
                                method = method,
                                isOwnProfile = false,
                            )
                        },
                        onSheetOpened = {
                            viewModel.logProfileShareSheetOpened(
                                profileUserId = p.id,
                                isOwnProfile = false,
                                entryPoint = "overflow_menu",
                            )
                        },
                        onThemeChanged = { _ -> },
                    ),
                )
            }
        }
    }

    if (showPlaylistAlert) {
        val hasSoundCloud = playlistSource == CloudFunctionsDataSource.ProfilePlaylistSource.Posts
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
                    onClick = { viewModel.generatePlaylist(userId, playlistSource) },
                ),
                fm.corus.android.ui.components.CorusPromptButton(
                    label = "Cancel",
                    onClick = {},
                ),
            ),
        )
    }

    if (showPlaylistChooser) {
        val count = fm.corus.android.domain.profilePlaylistEligibleCount(
            selectedSegment, profile?.trackCount, profile?.likesCount, profile?.savesCount ?: 0,
        )
        val hasSoundCloud = playlistSource == CloudFunctionsDataSource.ProfilePlaylistSource.Posts
            && posts.any { it.isTrack && it.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD }
        PlaylistExportChooserDialog(
            count = count,
            message = fm.corus.android.domain.playlistExportChooserMessage(
                source = fm.corus.android.domain.PlaylistExportChooserSource.OtherProfile,
                service = musicService,
                hasSoundCloud = hasSoundCloud,
            ),
            onQuick = {
                viewModel.generatePlaylist(userId, playlistSource, fullExport = false)
            },
            onAll = {
                viewModel.generatePlaylist(userId, playlistSource, fullExport = true)
            },
            onDismiss = { showPlaylistChooser = false },
        )
    }

    if (showYouTubeMusicPlaylistExplainer) {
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
                viewModel.generatePlaylist(userId, playlistSource, fullExport = false)
            },
            onAll = {
                viewModel.generatePlaylist(userId, playlistSource, fullExport = true)
            },
            onDismiss = { showYouTubeMusicPlaylistExplainer = false },
        )
    }

    // Taste-match detail sheet. Tapping a tile dismisses the sheet and routes
    // to the target's post via the nav-graph-supplied onNavigateToPost handler.
    val match = matchData
    if (showMatchSheet && match != null) {
        TasteMatchSheet(
            username = profile?.username ?: initialUsername.orEmpty(),
            match = match,
            onDismiss = { showMatchSheet = false },
            onSelectPost = { postId -> onNavigateToPost(postId) },
        )
    }
}

@Composable
private fun StatItem(
    count: Int,
    label: String,
    modifier: Modifier = Modifier,
    instagram: Boolean = false,
) {
    Column(
        horizontalAlignment = if (instagram) Alignment.Start else Alignment.CenterHorizontally,
        modifier = modifier,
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

/**
 * Loading-header stat: shows the number when it's known, or a shimmer pill in the
 * number's place when it isn't. Counts are unknown when the profile is opened from
 * a feed post (the denormalized author preview carries no counts) — shimmering
 * avoids flashing a wrong "0" until the live profile lands. The label stays visible
 * so the row keeps its shape and doesn't jump on swap.
 */
@Composable
private fun StatItemOrSkeleton(
    count: Int?,
    label: String,
    modifier: Modifier = Modifier,
    instagram: Boolean = false,
) {
    if (count != null) {
        StatItem(count = count, label = label, modifier = modifier, instagram = instagram)
        return
    }
    Column(
        horizontalAlignment = if (instagram) Alignment.Start else Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .padding(vertical = 4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(CorusColors.Divider)
                .shimmer()
                .size(width = 24.dp, height = 14.dp),
        )
        Text(text = label, style = CorusFont.statLabel, color = CorusColors.Secondary)
    }
}

@Composable
private fun StatDivider() {
    Spacer(modifier = Modifier.width(CorusSpacing.sm))
    Text("|", style = CorusFont.statLabel, color = CorusColors.Tertiary)
    Spacer(modifier = Modifier.width(CorusSpacing.sm))
}

/**
 * The FOLLOW / FOLLOW BACK / FOLLOWING capsule on another user's profile, sitting
 * next to the PLAYLIST pill. It shows FOLLOW BACK when [followsMe] (the viewed user
 * follows the local user) and we don't follow them yet, matching iOS. It is weighted
 * to absorb the row width left over by the (unweighted, measured-first) PLAYLIST
 * pill and uses a shrink-to-fit label so the text centers and never clips or wraps.
 * Base type matches the own-profile action pills (13sp on wide / 11sp on narrow) —
 * "FOLLOW BACK" is the longest label and needs that step down for breathing room
 * on S25+-class widths. Shared by the live header and the loading placeholder
 * (which passes followsMe=false) so both stay in sync. Call inside a Row.
 */
@Composable
internal fun RowScope.ProfileMessagePill(
    onClick: (() -> Unit)? = null,
) {
    val messageShape = RoundedCornerShape(50)
    val messageStyle = profileActionButtonBaseStyle(
        LocalConfiguration.current.screenWidthDp,
    )
    Box(
        modifier = Modifier
            .weight(1f)
            .clip(messageShape)
            .border(1.dp, CorusColors.Divider, messageShape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier,
            )
            .height(CorusSpacing.profileActionHeight)
            .padding(horizontal = CorusSpacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        ShrinkToFitText(
            text = stringResource(fm.corus.android.localization.CorusStrings.other_profile_button_message),
            style = messageStyle,
            color = CorusColors.Secondary,
        )
    }
}

@Composable
internal fun RowScope.ProfileFollowPill(
    isFollowing: Boolean,
    followsMe: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val followShape = RoundedCornerShape(50)
    val labelStyle = profileActionButtonBaseStyle(
        LocalConfiguration.current.screenWidthDp,
    )
    val followingOptionsLabel = stringResource(fm.corus.android.localization.CorusStrings.profile_following_options_a11y)
    Box(
        modifier = Modifier
            .weight(1f)
            .testTag("profileFollowPill")
            .clip(followShape)
            .then(
                if (isFollowing) Modifier.border(1.dp, CorusColors.Divider, followShape)
                else Modifier.background(CorusColors.Accent)
            )
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        onClick = onClick,
                        onClickLabel = if (isFollowing) followingOptionsLabel else null,
                    )
                } else {
                    Modifier
                },
            )
            .height(CorusSpacing.profileActionHeight)
            .padding(horizontal = CorusSpacing.sm),
        contentAlignment = Alignment.Center,
    ) {
        if (isFollowing) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ShrinkToFitText(
                    text = stringResource(fm.corus.android.localization.CorusStrings.parity_f0de6c8aaa3f),
                    style = labelStyle,
                    color = CorusColors.Secondary,
                )
                Icon(
                    imageVector = Icons.Filled.KeyboardArrowDown,
                    contentDescription = null,
                    tint = CorusColors.Secondary,
                    modifier = Modifier.size(12.dp),
                )
            }
        } else {
            ShrinkToFitText(
                text = if (followsMe) {
                    stringResource(fm.corus.android.localization.CorusStrings.other_profile_button_follow_back)
                } else {
                    stringResource(fm.corus.android.localization.CorusStrings.parity_0137b9ad82f9)
                },
                style = labelStyle,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun FollowingOptionsSheet(
    username: String,
    isFavorited: Boolean,
    isMuted: Boolean,
    showFavorites: Boolean,
    showMute: Boolean,
    onFavorite: () -> Unit,
    onMute: () -> Unit,
    onUnfollow: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg)
            .padding(bottom = CorusSpacing.lg),
    ) {
        if (username.isNotBlank()) {
            Text(
                text = username,
                style = CorusFont.displayName,
                color = CorusColors.Text,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = CorusSpacing.lg, bottom = CorusSpacing.lg),
            )
        }

        if (showFavorites) {
            FollowingSheetRow(
                title = stringResource(
                    if (isFavorited) fm.corus.android.localization.CorusStrings.other_profile_action_remove_favorite
                    else fm.corus.android.localization.CorusStrings.other_profile_action_add_favorite,
                ),
                icon = if (isFavorited) Icons.Filled.Star else Icons.Filled.StarBorder,
                onClick = onFavorite,
            )
            HorizontalDivider(color = CorusColors.Divider)
        }

        if (showMute) {
            FollowingSheetRow(
                title = stringResource(
                    if (isMuted) fm.corus.android.localization.CorusStrings.common_unmute
                    else fm.corus.android.localization.CorusStrings.other_profile_menu_mute,
                ),
                icon = if (isMuted) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                onClick = onMute,
            )
            HorizontalDivider(color = CorusColors.Divider)
        }

        FollowingSheetRow(
            title = stringResource(fm.corus.android.localization.CorusStrings.profile_unfollow),
            icon = null,
            onClick = onUnfollow,
        )
    }
}

@Composable
private fun FollowingSheetRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = CorusSpacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = CorusFont.body.copy(fontSize = 17.sp),
            color = CorusColors.Text,
            modifier = Modifier.weight(1f),
        )
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = CorusColors.Secondary,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
