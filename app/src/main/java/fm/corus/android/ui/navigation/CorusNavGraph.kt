package fm.corus.android.ui.navigation

import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import fm.corus.android.domain.SongSaveOrigin
import fm.corus.android.ui.components.LocalSkipImageRevealWhenCached
import fm.corus.android.R
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.toRoute
import fm.corus.android.ui.screens.explore.HashtagFeedScreen
import fm.corus.android.ui.screens.explore.HashtagPeopleListScreen
import fm.corus.android.ui.screens.feed.CommentLikesScreen
import fm.corus.android.ui.screens.feed.CommentsSheet
import fm.corus.android.ui.screens.feed.EditCaptionSheet
import fm.corus.android.ui.screens.feed.FeedScreen
import fm.corus.android.ui.screens.feed.FilmDetailScreen
import fm.corus.android.ui.screens.feed.LikesBottomSheet
import fm.corus.android.ui.screens.feed.RepostersBottomSheet
import fm.corus.android.ui.screens.feed.PostDetailScreen
import fm.corus.android.ui.screens.feed.SinglePostCommentsScreen
import fm.corus.android.ui.screens.feed.SongDetailScreen
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.ui.screens.subscription.CymbalClubOfferScreen
import fm.corus.android.ui.screens.notifications.NotificationsScreen
import fm.corus.android.ui.screens.profile.FollowListScreen
import fm.corus.android.ui.screens.profile.OtherProfileScreen
import fm.corus.android.ui.screens.profile.ProfileMediaFilter
import fm.corus.android.ui.screens.profile.ProfileFeedScreen
import fm.corus.android.ui.screens.profile.ProfileScreen
import fm.corus.android.ui.screens.settings.BlockedUsersScreen
import fm.corus.android.ui.screens.settings.MutedUsersScreen
import fm.corus.android.ui.screens.settings.ChangePhoneNumberScreen
import fm.corus.android.ui.screens.settings.ChangeUsernameScreen
import fm.corus.android.ui.screens.settings.FeedbackFormScreen
import fm.corus.android.ui.screens.search.SearchScreen
import fm.corus.android.ui.screens.search.ConcertsScreen
import fm.corus.android.ui.screens.search.ConcertDetailScreen
import fm.corus.android.ui.screens.search.TrendingListScreen
import fm.corus.android.ui.screens.messaging.MessageThreadScreen
import fm.corus.android.ui.screens.messaging.ThreadListScreen
import fm.corus.android.ui.screens.settings.NotificationSettingsScreen
import fm.corus.android.ui.screens.settings.SettingsScreen
import fm.corus.android.ui.screens.settings.SyncContactsSettingsScreen
import fm.corus.android.ui.screens.search.SuggestedUsersListScreen
import fm.corus.android.ui.screens.search.SuggestedUsersListViewModel
import fm.corus.android.ui.screens.search.shouldShowTasteMatchesFeedCta
import fm.corus.android.ui.screens.search.ContactFriendsListScreen
import fm.corus.android.ui.components.ExpandedPhoto
import fm.corus.android.ui.components.ToastManager
import fm.corus.android.ui.screens.search.ContactFriendsListViewModel
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.navigation.compose.hiltViewModel
import fm.corus.android.data.repository.UserRepository
import fm.corus.android.data.repository.optionalProfileRead
import fm.corus.android.ui.screens.profile.OtherProfileViewModel
import fm.corus.android.ui.screens.destination.EntityLinkScreen
import fm.corus.android.ui.screens.destination.EntityLinkViewModel
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.launch

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RemoteConfigServiceEntryPoint {
    fun remoteConfigService(): fm.corus.android.service.RemoteConfigService
}

/**
 * Synchronous read of the `artist_pages_enabled` Remote Config flag for the
 * nav graphs. When off, the artist/director navigation callbacks passed to
 * screens stay null, so every entry point (tappable names, search rows)
 * renders exactly as before and the destination routes are unreachable.
 */
@Composable
internal fun rememberArtistPagesEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            RemoteConfigServiceEntryPoint::class.java,
        ).remoteConfigService().artistPagesEnabled
    }
}

@Composable
private fun rememberRemoteConfig(): fm.corus.android.service.RemoteConfigService {
    val context = LocalContext.current
    return remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            RemoteConfigServiceEntryPoint::class.java,
        ).remoteConfigService()
    }
}

@Composable
private fun rememberUserRepository(): UserRepository {
    val context = LocalContext.current
    return remember(context) {
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            UserRepositoryEntryPoint::class.java,
        ).userRepository()
    }
}

/**
 * Returns a callback that resolves a username to a user via [UserRepository] and
 * then navigates to the resolved profile. Resolving before navigation (matching
 * iOS) avoids transitioning into a blank screen while the lookup is in flight.
 */
@Composable
internal fun rememberNavigateToUserByUsername(navController: NavHostController): (String) -> Unit {
    val scope = rememberCoroutineScope()
    val userRepository = rememberUserRepository()
    val unavailable = stringResource(fm.corus.android.localization.CorusStrings.other_profile_unavailable_title)
    return { username ->
        scope.launch {
            val user = optionalProfileRead { userRepository.fetchUserByUsername(username) }
            if (user == null) {
                ToastManager.show(unavailable)
                return@launch
            }
            navController.navigate(
                user.toOtherProfileRoute(isFollowing = userRepository.isFollowing(user.id)),
            )
        }
    }
}

@Composable
fun FeedNavGraph(
    navController: NavHostController,
    mainTabViewModel: MainTabViewModel,
    scrollToTopTrigger: Int = 0,
    selectTasteMatchesTrigger: Int = 0,
    isFeedTabSelected: Boolean = true,
    onShowComments: (String) -> Unit = {},
    onShowPhoto: (ExpandedPhoto) -> Unit = {},
    onNavigateToCompose: () -> Unit = {},
) {
    var likesPostId by remember { mutableStateOf<String?>(null) }
    var repostersPostId by remember { mutableStateOf<String?>(null) }
    val navigateToUserByUsername = rememberNavigateToUserByUsername(navController)
    val artistPagesEnabled = rememberArtistPagesEnabled()
    // Synchronous access to the cached following set so feed → profile
    // navigation can seed the correct follow state on the first frame (no
    // Follow→Following flash for authors the viewer already follows).
    val userRepository = rememberUserRepository()

    NavHost(
        navController = navController,
        startDestination = FeedTabRoute,
        enterTransition = { slideInHorizontally(tween(400), initialOffsetX = { it }) },
        exitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { -it / 3 }) },
        popEnterTransition = { slideInHorizontally(tween(400), initialOffsetX = { -it / 3 }) },
        popExitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { it }) },
    ) {
        composable<FeedTabRoute> {
            FeedScreen(
                scrollToTopTrigger = scrollToTopTrigger,
                selectTasteMatchesTrigger = selectTasteMatchesTrigger,
                isAtRoot = isFeedTabSelected,
                onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
                onNavigateToUser = { user ->
                    navController.navigate(
                        user.toOtherProfileRoute(isFollowing = userRepository.isFollowing(user.id)),
                    )
                },
                onNavigateToUserById = { userId -> navController.navigate(OtherProfileRoute(userId)) },
                onNavigateToUserByUsername = navigateToUserByUsername,
                onNavigateToComments = onShowComments,
                onNavigateToLikes = { postId -> likesPostId = postId },
                onNavigateToHashtag = { hashtag -> navController.navigate(HashtagFeedRoute(hashtag)) },
                onNavigateToSong = { track -> navController.navigate(track.toSongDetailRoute()) },
                onNavigateToSongFromPost = { track, postId ->
                    navController.navigate(track.toSongDetailRoute().copy(discoveryPostId = postId))
                },
                onNavigateToFilm = { movieId -> navController.navigate(FilmDetailRoute(movieId)) },
                onRepost = { post -> mainTabViewModel.setRepostOriginalPost(post) },
                onShowReposters = { repostersPostId = it },
                onNavigateToCompose = onNavigateToCompose,
                onNavigateToArtist = if (artistPagesEnabled) { { route -> navController.navigate(route) } } else null,
                onNavigateToDirector = if (artistPagesEnabled) { { route -> navController.navigate(route) } } else null,
                onNavigateToAlbum = if (artistPagesEnabled) { { route -> navController.navigate(route) } } else null,
            )

        }
        sharedDestinations(navController, mainTabViewModel, navigateToUserByUsername = navigateToUserByUsername, onShowComments = onShowComments, onShowPhoto = onShowPhoto, onShowLikes = { likesPostId = it }, onShowReposters = { repostersPostId = it }, isContainingTabSelected = isFeedTabSelected, artistPagesEnabled = artistPagesEnabled)
    }
    RestoreTabNavIfEmpty(navController)

    likesPostId?.let { postId ->
        LikesBottomSheet(
            postId = postId,
            onDismiss = { likesPostId = null },
            onNavigateToUser = { userId ->
                likesPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
        )
    }

    repostersPostId?.let { postId ->
        RepostersBottomSheet(
            postId = postId,
            onDismiss = { repostersPostId = null },
            onNavigateToUser = { userId ->
                repostersPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
            onNavigateToPost = { pid ->
                repostersPostId = null
                navController.navigate(PostDetailRoute(pid))
            },
        )
    }
}

@Composable
fun SearchNavGraph(
    navController: NavHostController,
    mainTabViewModel: MainTabViewModel,
    scrollToTopTrigger: Int = 0,
    isContainingTabSelected: Boolean = true,
    onShowComments: (String) -> Unit = {},
    onShowPhoto: (ExpandedPhoto) -> Unit = {},
) {
    var likesPostId by remember { mutableStateOf<String?>(null) }
    var repostersPostId by remember { mutableStateOf<String?>(null) }
    val navigateToUserByUsername = rememberNavigateToUserByUsername(navController)
    val artistPagesEnabled = rememberArtistPagesEnabled()
    val userRepository = rememberUserRepository()

    CompositionLocalProvider(LocalSkipImageRevealWhenCached provides true) {
    NavHost(
        navController = navController,
        startDestination = SearchTabRoute,
        enterTransition = { slideInHorizontally(tween(400), initialOffsetX = { it }) },
        exitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { -it / 3 }) },
        popEnterTransition = { slideInHorizontally(tween(400), initialOffsetX = { -it / 3 }) },
        popExitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { it }) },
    ) {
        composable<SearchTabRoute> {
            SearchScreen(
                onPostMusic = { mainTabViewModel.requestMusicCompose() },
                onNavigateToConcerts = { navController.navigate(ConcertsRoute) },
                onNavigateToConcert = { eventId -> navController.navigate(ConcertDetailRoute(eventId)) },
                onNavigateToMap = { navController.navigate(MapExploreRoute()) },
                scrollToTopTrigger = scrollToTopTrigger,
                onNavigateToUser = { user ->
                    navController.navigate(
                        user.toOtherProfileRoute(isFollowing = userRepository.isFollowing(user.id)),
                    )
                },
                onNavigateToSong = { track -> navController.navigate(track.toSongDetailRoute()) },
                onNavigateToSearchSong = { track -> navController.navigate(track.toSongDetailRoute().copy(saveOrigin = SongSaveOrigin.SEARCH.wireValue)) },
                onNavigateToTrendingSong = { track -> navController.navigate(track.toSongDetailRoute().copy(saveOrigin = SongSaveOrigin.TRENDING.wireValue)) },
                onNavigateToFilm = { route -> navController.navigate(route) },
                onNavigateToSuggestedUsers = { title, useRowLayout, source -> navController.navigate(SuggestedUsersListRoute(title, useRowLayout, source)) },
                onNavigateToContactFriends = { navController.navigate(ContactFriendsListRoute) },
                onNavigateToHashtag = { hashtag -> navController.navigate(HashtagFeedRoute(hashtag)) },
                onNavigateToArtist = { route -> navController.navigate(route) },
                onNavigateToAlbum = { route -> navController.navigate(route) },
                onNavigateToDirector = { route -> navController.navigate(route) },
                onNavigateToTrending = { kind -> navController.navigate(TrendingListRoute(kind)) },
                onNavigateToLiveNow = { navController.navigate(LiveNowRoute) },
            )

        }
        sharedDestinations(navController, mainTabViewModel, navigateToUserByUsername = navigateToUserByUsername, onShowComments = onShowComments, onShowPhoto = onShowPhoto, onShowLikes = { likesPostId = it }, onShowReposters = { repostersPostId = it }, isContainingTabSelected = isContainingTabSelected, artistPagesEnabled = artistPagesEnabled)
    }
    RestoreTabNavIfEmpty(navController)

    likesPostId?.let { postId ->
        LikesBottomSheet(
            postId = postId,
            onDismiss = { likesPostId = null },
            onNavigateToUser = { userId ->
                likesPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
        )
    }

    repostersPostId?.let { postId ->
        RepostersBottomSheet(
            postId = postId,
            onDismiss = { repostersPostId = null },
            onNavigateToUser = { userId ->
                repostersPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
            onNavigateToPost = { pid ->
                repostersPostId = null
                navController.navigate(PostDetailRoute(pid))
            },
        )
    }
    }
}

@Composable
fun NotificationsNavGraph(
    navController: NavHostController,
    mainTabViewModel: MainTabViewModel,
    scrollToTopTrigger: Int = 0,
    tabActivationTrigger: Int = 0,
    isContainingTabSelected: Boolean = true,
    onShowComments: (String) -> Unit = {},
    onShowPhoto: (ExpandedPhoto) -> Unit = {},
) {
    var likesPostId by remember { mutableStateOf<String?>(null) }
    var repostersPostId by remember { mutableStateOf<String?>(null) }
    val navigateToUserByUsername = rememberNavigateToUserByUsername(navController)
    val artistPagesEnabled = rememberArtistPagesEnabled()

    NavHost(
        navController = navController,
        startDestination = NotificationsTabRoute,
        enterTransition = { slideInHorizontally(tween(400), initialOffsetX = { it }) },
        exitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { -it / 3 }) },
        popEnterTransition = { slideInHorizontally(tween(400), initialOffsetX = { -it / 3 }) },
        popExitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { it }) },
    ) {
        composable<NotificationsTabRoute> {
            val bannerDismissed by mainTabViewModel.notificationReaskController.dismissedBanner.collectAsState()
            val hasRequestedPush by mainTabViewModel.notificationReaskController.hasRequestedPushPermission.collectAsState()
            NotificationsScreen(
                scrollToTopTrigger = scrollToTopTrigger,
                tabActivationTrigger = tabActivationTrigger,
                onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
                onNavigateToConcert = { eventId -> navController.navigate(ConcertDetailRoute(eventId)) },
                onNavigateToDiscovery = { type, id -> navController.navigate(EntityLinkRoute(type, id)) },
                onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
                hasRequestedPushPermission = hasRequestedPush,
                onMarkPushPermissionRequested = {
                    mainTabViewModel.notificationReaskController.markPushPermissionRequested()
                },
                onLogBannerEnable = { openedSettings ->
                    mainTabViewModel.notificationReaskController.logBannerEnable(openedSettings)
                },
                disabledBannerDismissed = bannerDismissed,
                onDismissDisabledBanner = {
                    mainTabViewModel.notificationReaskController.dismissBanner()
                },
                onNavigateToPostComments = { postId, commentId ->
                    navController.navigate(SinglePostCommentsRoute(postId, commentId))
                },
            )

        }
        sharedDestinations(navController, mainTabViewModel, navigateToUserByUsername = navigateToUserByUsername, onShowComments = onShowComments, onShowPhoto = onShowPhoto, onShowLikes = { likesPostId = it }, onShowReposters = { repostersPostId = it }, isContainingTabSelected = isContainingTabSelected, artistPagesEnabled = artistPagesEnabled)
    }
    RestoreTabNavIfEmpty(navController)

    likesPostId?.let { postId ->
        LikesBottomSheet(
            postId = postId,
            onDismiss = { likesPostId = null },
            onNavigateToUser = { userId ->
                likesPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
        )
    }

    repostersPostId?.let { postId ->
        RepostersBottomSheet(
            postId = postId,
            onDismiss = { repostersPostId = null },
            onNavigateToUser = { userId ->
                repostersPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
            onNavigateToPost = { pid ->
                repostersPostId = null
                navController.navigate(PostDetailRoute(pid))
            },
        )
    }
}

@Composable
fun ProfileNavGraph(
    navController: NavHostController,
    mainTabViewModel: MainTabViewModel,
    scrollToTopTrigger: Int = 0,
    tabActivationTrigger: Int = 0,
    onOpenCompose: (String) -> Unit = {},
    isContainingTabSelected: Boolean = true,
    onShowComments: (String) -> Unit = {},
    onShowPhoto: (ExpandedPhoto) -> Unit = {},
) {
    var likesPostId by remember { mutableStateOf<String?>(null) }
    var repostersPostId by remember { mutableStateOf<String?>(null) }
    val navigateToUserByUsername = rememberNavigateToUserByUsername(navController)
    val artistPagesEnabled = rememberArtistPagesEnabled()

    NavHost(
        navController = navController,
        startDestination = ProfileTabRoute,
        enterTransition = { slideInHorizontally(tween(400), initialOffsetX = { it }) },
        exitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { -it / 3 }) },
        popEnterTransition = { slideInHorizontally(tween(400), initialOffsetX = { -it / 3 }) },
        popExitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { it }) },
    ) {
        composable<ProfileTabRoute> {
            ProfileScreen(
                scrollToTopTrigger = scrollToTopTrigger,
                tabActivationTrigger = tabActivationTrigger,
                onNavigateToSettings = { navController.navigate(SettingsRoute) },
                onNavigateToMap = { cityId -> navController.navigate(MapExploreRoute(cityId = cityId, fromProfile = true)) },
                onNavigateToFollowList = { userId, isFollowers, username, followerCount, followingCount ->
                    navController.navigate(FollowListRoute(userId, isFollowers, username, followerCount, followingCount))
                },
                onNavigateToLiveSaves = { uid, username, itemId, filter ->
                    navController.navigate(ProfileFeedRoute(uid, username, 3, itemId, mixedSavesFilter = filter.name))
                },
                onNavigateToProfileFeed = { userId, username, postId, segment ->
                    navController.navigate(ProfileFeedRoute(userId, username, segment, postId))
                },
                onNavigateToPost = { navController.navigate(PostDetailRoute(it)) },
                onNavigateToClub = { navController.navigate(CymbalClubOfferRoute()) },
                onOpenCompose = onOpenCompose,
                onNavigateToArtist = if (artistPagesEnabled) { { route -> navController.navigate(route) } } else null,
            )
        }
        sharedDestinations(navController, mainTabViewModel, navigateToUserByUsername = navigateToUserByUsername, onShowComments = onShowComments, onShowPhoto = onShowPhoto, onShowLikes = { likesPostId = it }, onShowReposters = { repostersPostId = it }, isContainingTabSelected = isContainingTabSelected, artistPagesEnabled = artistPagesEnabled)
    }
    RestoreTabNavIfEmpty(navController)

    likesPostId?.let { postId ->
        LikesBottomSheet(
            postId = postId,
            onDismiss = { likesPostId = null },
            onNavigateToUser = { userId ->
                likesPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
        )
    }

    repostersPostId?.let { postId ->
        RepostersBottomSheet(
            postId = postId,
            onDismiss = { repostersPostId = null },
            onNavigateToUser = { userId ->
                repostersPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
            onNavigateToPost = { pid ->
                repostersPostId = null
                navController.navigate(PostDetailRoute(pid))
            },
        )
    }
}

/**
 * Shared destinations available from any tab's NavHost.
 */
@Composable
fun MessagesNavGraph(
    navController: NavHostController,
    mainTabViewModel: MainTabViewModel,
    scrollToTopTrigger: Int = 0,
    isContainingTabSelected: Boolean = true,
    onShowComments: (String) -> Unit = {},
    onShowPhoto: (ExpandedPhoto) -> Unit = {},
) {
    var likesPostId by remember { mutableStateOf<String?>(null) }
    var repostersPostId by remember { mutableStateOf<String?>(null) }
    val navigateToUserByUsername = rememberNavigateToUserByUsername(navController)
    val artistPagesEnabled = rememberArtistPagesEnabled()

    NavHost(
        navController = navController,
        startDestination = ThreadListRoute,
        enterTransition = { slideInHorizontally(tween(400), initialOffsetX = { it }) },
        exitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { -it / 3 }) },
        popEnterTransition = { slideInHorizontally(tween(400), initialOffsetX = { -it / 3 }) },
        popExitTransition = { slideOutHorizontally(tween(400), targetOffsetX = { it }) },
    ) {
        composable<ThreadListRoute> {
            ThreadListScreen(
                isTabRoot = true,
                scrollToTopTrigger = scrollToTopTrigger,
                onBack = {},
                onThreadTap = { threadId, otherUserId ->
                    navController.navigate(MessageThreadRoute(threadId, otherUserId))
                },
            )
        }
        sharedDestinations(
            navController,
            mainTabViewModel,
            navigateToUserByUsername = navigateToUserByUsername,
            onShowComments = onShowComments,
            onShowPhoto = onShowPhoto,
            onShowLikes = { likesPostId = it },
            onShowReposters = { repostersPostId = it },
            isContainingTabSelected = isContainingTabSelected,
            artistPagesEnabled = artistPagesEnabled,
            includeThreadList = false,
        )
    }
    RestoreTabNavIfEmpty(navController)

    likesPostId?.let { postId ->
        LikesBottomSheet(
            postId = postId,
            onDismiss = { likesPostId = null },
            onNavigateToUser = { userId ->
                likesPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
        )
    }

    repostersPostId?.let { postId ->
        RepostersBottomSheet(
            postId = postId,
            onDismiss = { repostersPostId = null },
            onNavigateToUser = { userId ->
                repostersPostId = null
                navController.navigate(OtherProfileRoute(userId))
            },
            onNavigateToPost = { pid ->
                repostersPostId = null
                navController.navigate(PostDetailRoute(pid))
            },
        )
    }
}

internal fun androidx.navigation.NavGraphBuilder.sharedDestinations(
    navController: NavHostController,
    mainTabViewModel: MainTabViewModel,
    navigateToUserByUsername: (String) -> Unit,
    onShowComments: (String) -> Unit = {},
    onShowPhoto: (ExpandedPhoto) -> Unit = {},
    onShowLikes: (String) -> Unit = {},
    onShowReposters: (String) -> Unit = {},
    /**
     * True when the tab that owns this NavGraph is currently selected. Used
     * by feed-style destinations (ProfileFeedScreen) to gate registration
     * of the mini-player tap-to-scroll handler so a background tab's
     * ProfileFeedScreen doesn't claim a tap meant for the visible feed.
     */
    isContainingTabSelected: Boolean = true,
    /** Gates every artist/album/director page entry point (tappable names).
     *  The destinations themselves are always registered, but with the flag
     *  off no callback navigates to them, so they're unreachable. */
    artistPagesEnabled: Boolean = false,
    includeThreadList: Boolean = true,
    postLoadingContent: (@Composable () -> Unit)? = null,
    postNavigationTitle: String? = null,
    onPostLoadState: ((Boolean) -> Unit)? = null,
    collectionPlaybackQueue: fm.corus.android.domain.CollectionPlaybackQueue? = null,
    // A profile can also be the root of the Live profile sheet's own graph.
    onProfileSheetDismiss: (() -> Unit)? = null,
) {
    // Nullable-when-flag-off navigation callbacks. Screens receive these and
    // keep their names as plain text whenever they're null.
    val navigateToArtist: ((ArtistPageRoute) -> Unit)? =
        if (artistPagesEnabled) { { route -> navController.navigate(route) } } else null
    val navigateToAlbum: ((AlbumPageRoute) -> Unit)? =
        if (artistPagesEnabled) { { route -> navController.navigate(route) } } else null
    val navigateToDirector: ((DirectorPageRoute) -> Unit)? =
        if (artistPagesEnabled) { { route -> navController.navigate(route) } } else null
    composable<PostDetailRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<PostDetailRoute>()
        PostDetailScreen(
            postId = route.postId,
            loadingContent = postLoadingContent,
            navigationTitle = postNavigationTitle,
            onLoadStateChange = onPostLoadState,
            collectionPlaybackQueue = collectionPlaybackQueue?.takeIf { it.contains(route.postId) },
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToUserByUsername = navigateToUserByUsername,
            onNavigateToComments = onShowComments,
            onNavigateToLikes = onShowLikes,
            onNavigateToSong = { track -> navController.navigate(track.toSongDetailRoute()) },
            onNavigateToSongFromPost = { track, postId ->
                navController.navigate(track.toSongDetailRoute().copy(discoveryPostId = postId))
            },
            onNavigateToFilm = { movieId -> navController.navigate(FilmDetailRoute(movieId)) },
            onNavigateToHashtag = { hashtag -> navController.navigate(HashtagFeedRoute(hashtag)) },
            onRepost = { post -> mainTabViewModel.setRepostOriginalPost(post) },
            onShowReposters = onShowReposters,
            onNavigateToArtist = navigateToArtist,
            onNavigateToDirector = navigateToDirector,
            onNavigateToAlbum = navigateToAlbum,
        )
    }

    composable<ProfileFeedRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<ProfileFeedRoute>()
        ProfileFeedScreen(
            userId = route.userId,
            username = route.username,
            segment = route.segment,
            initialPostId = route.initialPostId,
            hashtag = route.hashtag,
            mixedSavesFilter = route.mixedSavesFilter?.let(ProfileMediaFilter::valueOf),
            isContainingTabSelected = isContainingTabSelected,
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToUserByUsername = navigateToUserByUsername,
            onNavigateToComments = onShowComments,
            onNavigateToLikes = onShowLikes,
            onNavigateToSong = { track -> navController.navigate(track.toSongDetailRoute()) },
            onNavigateToSongFromPost = { track, postId ->
                navController.navigate(track.toSongDetailRoute().copy(discoveryPostId = postId))
            },
            onNavigateToDiscoveryPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToSavedSong = { track, setlist ->
                navController.navigate(track.toSongDetailRoute().copy(
                    setlistRoomId = setlist.roomId,
                    setlistPlayRevision = setlist.playRevision,
                    setlistDJId = setlist.djId,
                ))
            },
            onNavigateToFilm = { movieId -> navController.navigate(FilmDetailRoute(movieId)) },
            onNavigateToHashtag = { hashtag -> navController.navigate(HashtagFeedRoute(hashtag)) },
            onRepost = { post -> mainTabViewModel.setRepostOriginalPost(post) },
            onShowReposters = onShowReposters,
            onNavigateToArtist = navigateToArtist,
            onNavigateToDirector = navigateToDirector,
            onNavigateToAlbum = navigateToAlbum,
        )
    }

    composable<OtherProfileRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<OtherProfileRoute>()
        OtherProfileScreen(
            userId = route.userId,
            initialAvatarURL = route.avatarURL,
            initialAvatarThumbURL = route.avatarThumbURL,
            initialDisplayName = route.initialDisplayName,
            initialUsername = route.initialUsername,
            initialBio = route.initialBio,
            initialHasWebsite = route.initialHasWebsite,
            initialMediaTabs = route.initialMediaTabs,
            initialCymbalCount = route.initialCymbalCount,
            initialFollowerCount = route.initialFollowerCount,
            initialFollowingCount = route.initialFollowingCount,
            initialIsVerified = route.initialIsVerified,
            initialIsClubMember = route.initialIsClubMember,
            initialIsFollowing = route.initialIsFollowing,
            expectMapCity = route.expectMapCity,
            dismissesSheet = navController.previousBackStackEntry == null && onProfileSheetDismiss != null,
            onBack = {
                if (navController.previousBackStackEntry == null && onProfileSheetDismiss != null) {
                    onProfileSheetDismiss()
                } else {
                    navController.safePopBackStack()
                }
            },
            onNavigateToProfileFeed = { userId, username, postId, segment ->
                navController.navigate(ProfileFeedRoute(userId, username, segment, postId))
            },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToFollowList = { userId, isFollowers, username, followerCount, followingCount ->
                navController.navigate(FollowListRoute(userId, isFollowers, username, followerCount, followingCount))
            },
            onNavigateToMap = { cityId -> navController.navigate(MapExploreRoute(cityId = cityId, fromProfile = true)) },
            onNavigateToMessages = { threadId, otherUserId ->
                navController.navigate(MessageThreadRoute(threadId, otherUserId))
            },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToArtist = { route -> navController.navigate(route) },
            suppressMapCityNavigation = navController.hasMapExploreInBackStack(),
        )
    }

    composable<ProfileByUsernameRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<ProfileByUsernameRoute>()
        val viewModel: OtherProfileViewModel = hiltViewModel()
        var resolvedUserId by remember { mutableStateOf<String?>(null) }
        LaunchedEffect(route.username) {
            val userId = viewModel.fetchUserIdByUsername(route.username)
            if (userId != null) {
                resolvedUserId = userId
            } else {
                navController.safePopBackStack()
            }
        }
        resolvedUserId?.let { userId ->
            OtherProfileScreen(
                userId = userId,
                viewModel = viewModel,
                onBack = { navController.safePopBackStack() },
                onNavigateToProfileFeed = { uid, uname, postId, segment ->
                    navController.navigate(ProfileFeedRoute(uid, uname, segment, postId))
                },
                onNavigateToUser = { uid -> navController.navigate(OtherProfileRoute(uid)) },
                onNavigateToFollowList = { uid, isFollowers, username, followerCount, followingCount ->
                    navController.navigate(FollowListRoute(uid, isFollowers, username, followerCount, followingCount))
                },
                onNavigateToMap = { cityId -> navController.navigate(MapExploreRoute(cityId = cityId, fromProfile = true)) },
                onNavigateToMessages = { threadId, otherUserId ->
                    navController.navigate(MessageThreadRoute(threadId, otherUserId))
                },
                onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
                onNavigateToArtist = { route -> navController.navigate(route) },
                suppressMapCityNavigation = navController.hasMapExploreInBackStack(),
            )
        }
    }

    composable<LiveSetlistRoute> { entry ->
        val live = fm.corus.android.ui.screens.live.LocalLiveNavigation.current
        val route = entry.toRoute<LiveSetlistRoute>()
        if (live != null) fm.corus.android.ui.screens.live.LiveSavedSetlistScreen(
            roomId = route.roomId,
            openedFromShare = route.openedFromShare,
            vm = live.viewModel,
            navController = navController,
            close = { navController.safePopBackStack() },
        )
    }

    composable<SongDetailRoute> { backStackEntry ->
        SongDetailDestination(
            route = backStackEntry.toRoute<SongDetailRoute>(),
            onBack = {
                // A setlist can open over another song page with the same destination ID.
                if (navController.currentBackStackEntry == backStackEntry && navController.previousBackStackEntry != null) {
                    navController.popBackStack()
                }
            },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToCompose = { track -> mainTabViewModel.setPreSelectedTrack(track) },
            onNavigateToArtist = navigateToArtist,
            onNavigateToAlbum = navigateToAlbum,
        )
    }

    composable<FilmDetailRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<FilmDetailRoute>()
        FilmDetailScreen(
            movieId = route.movieId,
            initialMovieTitle = route.movieTitle,
            initialDirectorName = route.directorName,
            initialReleaseYear = route.releaseYear,
            initialPosterURL = route.posterURL,
            initialPosterLargeURL = route.posterLargeURL,
            initialTrailerURL = route.trailerURL,
            initialMovieReleaseDate = route.movieReleaseDate,
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToCompose = { movieId ->
                mainTabViewModel.setPreSelectedMovieId(movieId)
            },
            onNavigateToDirector = navigateToDirector,
        )
    }

    // ── Artist / Album / Director destination pages (artist_pages_enabled) ──

    composable<EntityLinkRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<EntityLinkRoute>()
        val viewModel: EntityLinkViewModel = hiltViewModel()
        val state by viewModel.state.collectAsState()
        LaunchedEffect(route.segment, route.key) { viewModel.resolve(route.segment, route.key) }
        LaunchedEffect(state) {
            val ready = state as? EntityLinkViewModel.State.Ready ?: return@LaunchedEffect
            navController.navigate(entityPageRoute(ready.segment, ready.entityId)) {
                popUpTo<EntityLinkRoute> { inclusive = true }
            }
        }
        EntityLinkScreen(
            state = state,
            onBack = { navController.safePopBackStack() },
            onRetry = { viewModel.resolve(route.segment, route.key) },
        )
    }

    composable<ArtistPageRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<ArtistPageRoute>()
        // In-place scroll requests from the mini-player (when this page is already
        // visible) land in this entry's saved state — scoped to exactly this
        // screen instance, so a duplicate page is never pushed.
        val inPlaceScroll by backStackEntry.savedStateHandle
            .getStateFlow<String?>(CATALOG_SCROLL_TO_TRACK_KEY, null)
            .collectAsState()
        fm.corus.android.ui.screens.destination.ArtistPageScreen(
            artistId = route.artistId,
            nameHint = route.name,
            imageUrlHint = route.imageUrl,
            saveOrigin = SongSaveOrigin.fromWire(route.saveOrigin.orEmpty()),
            scrollToTrackId = route.scrollToTrackId,
            inPlaceScrollTrackId = inPlaceScroll,
            onInPlaceScrollConsumed = {
                backStackEntry.savedStateHandle[CATALOG_SCROLL_TO_TRACK_KEY] = null
            },
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToSong = { songRoute -> navController.navigate(songRoute) },
            onNavigateToAlbum = { albumRoute -> navController.navigate(albumRoute) },
            onNavigateToConcert = { eventId -> navController.navigate(ConcertDetailRoute(eventId)) },
            onSeeAllPosts = {
                navController.navigate(ArtistPostsRoute(route.artistId, route.name))
            },
            onSeeAllDiscography = {
                navController.navigate(ArtistDiscographyRoute(route.artistId, route.name))
            },
            onSeeAllVideos = {
                navController.navigate(ArtistMusicVideosRoute(route.artistId, route.name))
            },
            onShowPhoto = onShowPhoto,
        )
    }

    composable<AlbumPageRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<AlbumPageRoute>()
        val inPlaceScroll by backStackEntry.savedStateHandle
            .getStateFlow<String?>(CATALOG_SCROLL_TO_TRACK_KEY, null)
            .collectAsState()
        fm.corus.android.ui.screens.destination.AlbumPageScreen(
            albumId = route.albumId,
            titleHint = route.title,
            artistHint = route.artist,
            coverUrlHint = route.coverUrl,
            yearHint = route.year,
            scrollToTrackId = route.scrollToTrackId,
            inPlaceScrollTrackId = inPlaceScroll,
            onInPlaceScrollConsumed = {
                backStackEntry.savedStateHandle[CATALOG_SCROLL_TO_TRACK_KEY] = null
            },
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToSong = { songRoute -> navController.navigate(songRoute) },
            onNavigateToArtist = { artistRoute -> navController.navigate(artistRoute) },
        )
    }

    composable<DirectorPageRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<DirectorPageRoute>()
        fm.corus.android.ui.screens.destination.DirectorPageScreen(
            directorId = route.directorId,
            nameHint = route.name,
            imageUrlHint = route.imageUrl,
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToFilm = { filmRoute -> navController.navigate(filmRoute) },
            onSeeAllPosts = {
                navController.navigate(DirectorPostsRoute(route.directorId, route.name))
            },
            onSeeAllFilmography = {
                navController.navigate(DirectorFilmographyRoute(route.directorId, route.name))
            },
            onSeeAllTrailers = {
                navController.navigate(DirectorTrailersRoute(route.directorId, route.name))
            },
            onShowPhoto = onShowPhoto,
        )
    }

    composable<ArtistDiscographyRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<ArtistDiscographyRoute>()
        fm.corus.android.ui.screens.destination.ArtistDiscographyScreen(
            artistId = route.artistId,
            nameHint = route.name,
            onBack = { navController.safePopBackStack() },
            onNavigateToAlbum = { albumRoute -> navController.navigate(albumRoute) },
        )
    }

    composable<ArtistMusicVideosRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<ArtistMusicVideosRoute>()
        fm.corus.android.ui.screens.destination.ArtistMusicVideosScreen(
            artistId = route.artistId,
            nameHint = route.name,
            onBack = { navController.safePopBackStack() },
        )
    }

    composable<DirectorTrailersRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<DirectorTrailersRoute>()
        fm.corus.android.ui.screens.destination.DirectorTrailersScreen(
            directorId = route.directorId,
            nameHint = route.name,
            onBack = { navController.safePopBackStack() },
        )
    }

    composable<ArtistPostsRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<ArtistPostsRoute>()
        fm.corus.android.ui.screens.destination.DestinationPostsScreen(
            kind = fm.corus.android.ui.screens.destination.DestinationPostsViewModel.Kind.ARTIST,
            subjectId = route.artistId,
            subjectName = route.name,
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToFilm = { filmRoute -> navController.navigate(filmRoute) },
        )
    }

    composable<DirectorFilmographyRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<DirectorFilmographyRoute>()
        fm.corus.android.ui.screens.destination.DirectorFilmographyScreen(
            directorId = route.directorId,
            nameHint = route.name,
            onBack = { navController.safePopBackStack() },
            onNavigateToFilm = { filmRoute -> navController.navigate(filmRoute) },
        )
    }

    composable<DirectorPostsRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<DirectorPostsRoute>()
        fm.corus.android.ui.screens.destination.DestinationPostsScreen(
            kind = fm.corus.android.ui.screens.destination.DestinationPostsViewModel.Kind.DIRECTOR,
            subjectId = route.directorId,
            subjectName = route.name,
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToFilm = { filmRoute -> navController.navigate(filmRoute) },
        )
    }

    composable<HashtagFeedRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<HashtagFeedRoute>()
        HashtagFeedScreen(
            hashtag = route.hashtag,
            onBack = { navController.safePopBackStack() },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToHashtagFeed = { postId ->
                navController.navigate(
                    ProfileFeedRoute(
                        userId = "",
                        username = route.hashtag,
                        segment = 4,
                        initialPostId = postId,
                        hashtag = route.hashtag.lowercase(),
                    )
                )
            },
            onNavigateToHashtagFollowers = { tag ->
                navController.navigate(HashtagPeopleRoute(tag, isFollowers = true))
            },
            onNavigateToHashtagContributors = { tag ->
                navController.navigate(HashtagPeopleRoute(tag, isFollowers = false))
            },
        )
    }

    composable<HashtagPeopleRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<HashtagPeopleRoute>()
        HashtagPeopleListScreen(
            hashtag = route.hashtag,
            isFollowers = route.isFollowers,
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { uid -> navController.navigate(OtherProfileRoute(uid)) },
        )
    }

    composable<FollowListRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<FollowListRoute>()
        FollowListScreen(
            userId = route.userId,
            title = route.username,
            followerCount = route.followerCount,
            followingCount = route.followingCount,
            initialShowFollowers = route.isFollowers,
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
        )
    }

    composable<EditCaptionRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<EditCaptionRoute>()
        val captionUpdatedMsg = stringResource(fm.corus.android.localization.CorusStrings.nav_toast_caption_updated)
        EditCaptionSheet(
            postId = route.postId,
            initialCaption = route.initialCaption,
            albumArtURL = route.albumArtURL,
            onDismiss = { navController.safePopBackStack() },
            onSaved = { ToastManager.success(captionUpdatedMsg) },
        )
    }

    // Present above MainTabScreen's player and navigation overlays, outside the
    // tab content's bounds. Keep the originating screen on the back stack.
    dialog<CymbalClubOfferRoute>(
        dialogProperties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CymbalClubOfferScreen(
            onBack = { navController.safePopBackStack() },
        )
    }

    composable<SettingsRoute> {
        SettingsScreen(
            onBack = { navController.safePopBackStack() },
            onChangeUsername = { navController.navigate(ChangeUsernameRoute) },
            onChangePhoneNumber = { navController.navigate(ChangePhoneNumberRoute) },
            onBlockedUsers = { navController.navigate(BlockedUsersRoute) },
            onMutedUsers = { navController.navigate(MutedUsersRoute) },
            onSendFeedback = { navController.navigate(FeedbackFormRoute) },
            onNotificationSettings = { navController.navigate(NotificationSettingsRoute) },
            onSyncContacts = { navController.navigate(SyncContactsSettingsRoute) },
            onAppIcon = { navController.navigate(AppIconSettingsRoute) },
        )
    }

    composable<AppIconSettingsRoute> {
        fm.corus.android.ui.screens.settings.AppIconSettingsScreen(
            onBack = { navController.safePopBackStack() },
            onUnlock = { navController.navigate(CymbalClubOfferRoute("SETTINGS")) },
        )
    }

    composable<SyncContactsSettingsRoute> {
        SyncContactsSettingsScreen(
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { user -> navController.navigate(user.toOtherProfileRoute()) },
        )
    }

    composable<NotificationSettingsRoute> {
        NotificationSettingsScreen(
            onBack = { navController.safePopBackStack() },
        )
    }

    composable<ChangeUsernameRoute> {
        ChangeUsernameScreen(
            onBack = { navController.safePopBackStack() },
        )
    }

    composable<BlockedUsersRoute> {
        BlockedUsersScreen(
            onBack = { navController.safePopBackStack() },
        )
    }

    composable<MutedUsersRoute> {
        MutedUsersScreen(
            onNavigateBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
        )
    }

    composable<FeedbackFormRoute> {
        FeedbackFormScreen(
            onBack = { navController.safePopBackStack() },
        )
    }

    composable<ChangePhoneNumberRoute> {
        ChangePhoneNumberScreen(
            onBack = { navController.safePopBackStack() },
        )
    }

    composable<MapExploreRoute>(
        // The Map contains an Android map surface, which can make the default
        // route swap read as abrupt while it is being detached. Keep its
        // outgoing frame visible through a short slide and fade back to Search.
        popExitTransition = {
            slideOutHorizontally(tween(320), targetOffsetX = { it }) + fadeOut(tween(220))
        },
    ) { backStackEntry ->
        val mapRoute = backStackEntry.toRoute<MapExploreRoute>()
        fm.corus.android.ui.screens.map.MapExploreScreen(
            initialCityId = mapRoute.cityId,
            initialUserIds = mapRoute.userIds,
            fromProfile = mapRoute.fromProfile,
            // The listening card stays on the Map while the shared root sheet
            // presents comments over it, matching the iOS interaction.
            onComments = onShowComments,
            onRepost = { mainTabViewModel.setRepostOriginalPost(it) },
            onBack = { navController.safePopBackStack() },
            onUser = { navController.navigate(it.toOtherProfileRoute(expectMapCity = true)) },
            onPost = { navController.navigate(PostDetailRoute(it.id)) },
            onChat = { navController.navigate(MessageThreadRoute(it, "")) },
            onPaywall = { navController.navigate(CymbalClubOfferRoute(it)) },
        )
    }
    composable<SearchRoute> {
        CompositionLocalProvider(LocalSkipImageRevealWhenCached provides true) {
        SearchScreen(
            onPostMusic = { mainTabViewModel.requestMusicCompose() },
            onNavigateToConcerts = { navController.navigate(ConcertsRoute) },
            onNavigateToConcert = { eventId -> navController.navigate(ConcertDetailRoute(eventId)) },
            onNavigateToMap = { navController.navigate(MapExploreRoute()) },
            onNavigateToUser = { user -> navController.navigate(user.toOtherProfileRoute()) },
            onNavigateToSong = { track -> navController.navigate(track.toSongDetailRoute()) },
            onNavigateToSearchSong = { track -> navController.navigate(track.toSongDetailRoute().copy(saveOrigin = SongSaveOrigin.SEARCH.wireValue)) },
            onNavigateToTrendingSong = { track -> navController.navigate(track.toSongDetailRoute().copy(saveOrigin = SongSaveOrigin.TRENDING.wireValue)) },
            onNavigateToFilm = { route -> navController.navigate(route) },
            onNavigateToSuggestedUsers = { title, useRowLayout, source -> navController.navigate(SuggestedUsersListRoute(title, useRowLayout, source)) },
            onNavigateToContactFriends = { navController.navigate(ContactFriendsListRoute) },
            onNavigateToHashtag = { hashtag -> navController.navigate(HashtagFeedRoute(hashtag)) },
            onNavigateToArtist = { route -> navController.navigate(route) },
            onNavigateToAlbum = { route -> navController.navigate(route) },
            onNavigateToDirector = { route -> navController.navigate(route) },
            onNavigateToTrending = { kind -> navController.navigate(TrendingListRoute(kind)) },
            onNavigateToLiveNow = { navController.navigate(LiveNowRoute) },
        )
        }
    }

    composable<ConcertsRoute> {
        ConcertsScreen(
            onPostMusic = { mainTabViewModel.requestMusicCompose() },
            onBack = { navController.safePopBackStack() },
            onConcert = { navController.navigate(ConcertDetailRoute(it)) },
        )
    }
    composable<ConcertDetailRoute> { entry ->
        val route = entry.toRoute<ConcertDetailRoute>()
        ConcertDetailScreen(
            eventId = route.eventId,
            onBack = { navController.safePopBackStack() },
            onArtist = { navController.navigate(it) },
            onProfile = { navController.navigate(OtherProfileRoute(it)) },
        )
    }

    composable<LiveNowRoute> {
        fm.corus.android.ui.screens.live.LiveNowScreen(
            onBack = { navController.safePopBackStack() },
            onProfile = { user -> navController.navigate(user.toOtherProfileRoute()) },
        )
    }

    composable<TrendingListRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<TrendingListRoute>()
        TrendingListScreen(
            kind = route.kind,
            onBack = { navController.safePopBackStack() },
            onNavigateToSong = { track ->
                val saveOrigin = SongSaveOrigin.TRENDING.wireValue.takeIf { route.kind == "songs" }
                navController.navigate(track.toSongDetailRoute().copy(saveOrigin = saveOrigin))
            },
            onNavigateToFilm = { filmRoute -> navController.navigate(filmRoute) },
            onNavigateToHashtag = { hashtag -> navController.navigate(HashtagFeedRoute(hashtag)) },
            onNavigateToArtist = { route -> navController.navigate(route) },
            onNavigateToAlbum = { albumRoute -> navController.navigate(albumRoute) },
            onNavigateToDirector = { route -> navController.navigate(route) },
        )
    }

    composable<SinglePostCommentsRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<SinglePostCommentsRoute>()
        SinglePostCommentsScreen(
            postId = route.postId,
            highlightCommentId = route.commentId,
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToSong = { track -> navController.navigate(track.toSongDetailRoute()) },
            onNavigateToSongFromPost = { track, postId ->
                navController.navigate(track.toSongDetailRoute().copy(discoveryPostId = postId))
            },
            onNavigateToFilm = { route -> navController.navigate(route) },
            onNavigateToHashtag = { hashtag -> navController.navigate(HashtagFeedRoute(hashtag)) },
            onNavigateToLikes = onShowLikes,
            onNavigateToCommentLikes = { commentId ->
                navController.navigate(CommentLikesRoute(route.postId, commentId))
            },
            onRepost = { post -> mainTabViewModel.setRepostOriginalPost(post) },
            onShowReposters = onShowReposters,
            onNavigateToArtist = navigateToArtist,
            onNavigateToDirector = navigateToDirector,
            onNavigateToAlbum = navigateToAlbum,
        )
    }

    composable<CommentLikesRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<CommentLikesRoute>()
        CommentLikesScreen(
            postId = route.postId,
            commentId = route.commentId,
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { userId -> navController.navigate(OtherProfileRoute(userId)) },
        )
    }

    if (includeThreadList) {
    composable<ThreadListRoute> {
        ThreadListScreen(
            onBack = { navController.safePopBackStack() },
            onThreadTap = { threadId, otherUserId ->
                navController.navigate(MessageThreadRoute(threadId, otherUserId))
            },
        )
    }
    }

    composable<MessageThreadRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<MessageThreadRoute>()
        val currentBackStackEntry by navController.currentBackStackEntryAsState()
        val liveNavigation = fm.corus.android.ui.screens.live.LocalLiveNavigation.current
        MessageThreadScreen(
            threadId = route.threadId,
            otherUserId = route.otherUserId,
            parentHandlesIme = onProfileSheetDismiss != null,
            // A thread kept alive underneath a pushed hashtag/profile/post is
            // not being viewed and must not consume incoming unread messages.
            isVisible = isContainingTabSelected && currentBackStackEntry == backStackEntry,
            onBack = { navController.safePopBackStack() },
            onNavigateToProfile = { userId -> navController.navigate(OtherProfileRoute(userId)) },
            onNavigateToSong = { track ->
                navController.navigate(track.toSongDetailRoute())
            },
            onNavigateToFilm = { movie ->
                navController.navigate(movie.toFilmDetailRoute())
            },
            onNavigateToPost = { postId -> navController.navigate(PostDetailRoute(postId)) },
            onNavigateToConcert = { eventId -> navController.navigate(ConcertDetailRoute(eventId)) },
            onNavigateToSetlist = { roomId -> navController.navigate(LiveSetlistRoute(roomId, openedFromShare = true)) },
            onNavigateToLiveRoom = { token -> liveNavigation?.viewModel?.joinSharedRoomFromMessage(token) },
            onNavigateToEntity = { segment, key -> navController.navigate(EntityLinkRoute(segment, key)) },
            onNavigateToArtist = { id, name, image ->
                navigateToArtist?.invoke(ArtistPageRoute(id, name, image))
            },
            onNavigateToAlbum = { id, title, artist, cover, year ->
                navigateToAlbum?.invoke(AlbumPageRoute(id, title, artist, cover, year))
            },
            onNavigateToDirector = { id, name, image ->
                navigateToDirector?.invoke(DirectorPageRoute(id, name, image))
            },
            onNavigateToHashtag = { hashtag -> navController.navigate(HashtagFeedRoute(hashtag)) },
        )
    }

    composable<SuggestedUsersListRoute> { backStackEntry ->
        val route = backStackEntry.toRoute<SuggestedUsersListRoute>()
        val viewModel: SuggestedUsersListViewModel = hiltViewModel()
        // Render the filtered view so the tasteMatches "Unfollowed" filter drops
        // already-followed matches; all other sources pass through unchanged.
        val suggestions by viewModel.visibleSuggestions.collectAsState()
        val allSuggestions by viewModel.suggestions.collectAsState()
        val isLoading by viewModel.isLoading.collectAsState()
        val isLoadingMore by viewModel.isLoadingMore.collectAsState()
        val isRefreshing by viewModel.isRefreshing.collectAsState()
        val hasMore by viewModel.hasMore.collectAsState()
        val followedIds by viewModel.followedIds.collectAsState()
        val filterUnfollowed by viewModel.filterUnfollowed.collectAsState()
        val isFilling by viewModel.isFilling.collectAsState()
        val discovery by viewModel.discovery.collectAsState()
        val remoteConfig = rememberRemoteConfig()

        SuggestedUsersListScreen(
            matches = if (discovery.locked) allSuggestions else suggestions,
            featuredMatch = allSuggestions.firstOrNull().takeIf {
                remoteConfig.revisedOnboardingTasteMatches && route.source == "tasteMatches" && !discovery.locked
            },
            discoveryLocked = discovery.locked,
            discoveryAccess = discovery,
            title = route.title,
            useRowLayout = route.useRowLayout,
            source = route.source,
            isLoading = isLoading,
            isLoadingMore = isLoadingMore,
            hasMore = hasMore,
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.refresh() },
            onLoadMore = { viewModel.loadMore() },
            // Toggle available for the taste-matches list once the viewer follows
            // anyone. Mirrors iOS TasteMatchesListView (toolbar filter shown when
            // currentUserFollowingIds is non-empty).
            showFilterToggle = !discovery.locked && route.source == "tasteMatches" && followedIds.isNotEmpty(),
            filterUnfollowed = filterUnfollowed,
            onSetFilterUnfollowed = { viewModel.setTasteMatchFilter(it) },
            isFilling = isFilling,
            followedIds = followedIds,
            onFollow = { viewModel.toggleFollow(it) },
            onUserTapped = { userId -> viewModel.logUserTapped(userId) },
            onVisibleRangeChange = { start, end -> viewModel.ensureClubMembersEnriched(start, end) },
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { user -> navController.navigate(user.toOtherProfileRoute()) },
            showTasteMatchesFeedCta = shouldShowTasteMatchesFeedCta(
                source = route.source,
                segmentedSearchEnabled = remoteConfig.segmentedSearchEnabled,
                tasteMatchesAvailable = remoteConfig.tasteMatchesEnabled || remoteConfig.tasteMatchesTester,
                didLoadFirstPage = !isLoading,
                matchCount = allSuggestions.size,
            ),
            onTasteMatchesFeedCta = { mainTabViewModel.requestTasteMatchesFeed() },
        )
    }

    composable<ContactFriendsListRoute> {
        val viewModel: ContactFriendsListViewModel = hiltViewModel()
        val contacts by viewModel.contacts.collectAsState()
        val isLoading by viewModel.isLoading.collectAsState()

        ContactFriendsListScreen(
            users = contacts,
            isLoading = isLoading,
            isFollowed = { viewModel.isFollowed(it) },
            onFollow = { viewModel.toggleFollow(it) },
            onUserTapped = { userId -> viewModel.logUserTapped(userId) },
            onBack = { navController.safePopBackStack() },
            onNavigateToUser = { user -> navController.navigate(user.toOtherProfileRoute()) },
        )
    }

}


@Composable
internal fun SongDetailDestination(
    route: SongDetailRoute,
    onBack: () -> Unit,
    onNavigateToUser: (String) -> Unit,
    onNavigateToPost: (String) -> Unit,
    onNavigateToCompose: (CymbalTrack) -> Unit,
    onNavigateToArtist: ((ArtistPageRoute) -> Unit)? = null,
    onNavigateToAlbum: ((AlbumPageRoute) -> Unit)? = null,
    inSheet: Boolean = false,
) {
    SongDetailScreen(
        trackId = route.trackId,
        albumArtURL = route.albumArtURL,
        albumArtLargeURL = route.albumArtLargeURL,
        songName = route.songName,
        artistName = route.artistName,
        spotifyURI = route.spotifyURI,
        spotifyWebURL = route.spotifyWebURL,
        previewUrl = route.previewUrl,
        source = route.source,
        soundcloudId = route.soundcloudId,
        soundcloudPermalinkUrl = route.soundcloudPermalinkUrl,
        audiomackUrl = route.audiomackUrl,
        bandcampUrl = route.bandcampUrl,
        tidalURL = route.tidalURL,
        deezerURL = route.deezerURL,
        isrc = route.isrc,
        artistId = route.artistId,
        artistIdCount = route.artistIdCount,
        albumId = route.albumId,
        releaseDate = route.releaseDate,
        releaseDatePrecision = route.releaseDatePrecision,
        albumName = route.albumName,
        durationMs = route.durationMs,
        setlistRoomId = route.setlistRoomId,
        setlistPlayRevision = route.setlistPlayRevision,
        setlistDJId = route.setlistDJId,
        saveOrigin = SongSaveOrigin.fromWire(route.saveOrigin.orEmpty()),
        discoveryPostId = route.discoveryPostId,
        initiallySaved = route.initiallySaved,
        onBack = onBack,
        onNavigateToUser = onNavigateToUser,
        onNavigateToPost = onNavigateToPost,
        onNavigateToCompose = onNavigateToCompose,
        onNavigateToArtist = onNavigateToArtist,
        onNavigateToAlbum = onNavigateToAlbum,
        inSheet = inSheet,
    )
}
