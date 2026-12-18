package fm.corus.android.ui.screens.notifications

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Headphones
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.outlined.ConfirmationNumber
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.text.ClickableText
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import androidx.core.app.NotificationManagerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import java.util.Locale
import fm.corus.android.ui.components.HashtagSuggestionsList
import fm.corus.android.ui.components.MentionSuggestionsList
import fm.corus.android.ui.components.applyHashtag
import fm.corus.android.ui.components.applyMention
import fm.corus.android.ui.components.parseHashtagQuery
import fm.corus.android.ui.components.parseMentionQuery
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import fm.corus.android.R
import fm.corus.android.data.model.CommentAttachedFilm
import fm.corus.android.data.model.CommentAttachedSong
import fm.corus.android.data.model.CymbalNotification
import fm.corus.android.data.model.TasteMatchDiscoveryItem
import fm.corus.android.data.model.NotificationType
import fm.corus.android.data.model.GiftDefinition
import fm.corus.android.domain.NotificationFilter
import fm.corus.android.ui.screens.live.LocalLiveNavigation
import fm.corus.android.localization.CorusStrings as ScheduleStrings
import fm.corus.android.domain.NotificationFilterListPhase
import fm.corus.android.domain.NotificationFilterVisibility
import fm.corus.android.domain.HapticManager
import fm.corus.android.ui.LocalHapticManager
import fm.corus.android.ui.components.LocalContainingTabSelected
import fm.corus.android.ui.components.LocalBottomBarHeight
import fm.corus.android.ui.components.CommentAttachmentPendingChip
import fm.corus.android.ui.components.FrostedHeaderOverlay
import fm.corus.android.ui.components.rememberImmersiveHeaderState
import fm.corus.android.ui.components.contentHazeSource
import fm.corus.android.ui.components.OfflineRetryState
import fm.corus.android.ui.components.PickerMode
import fm.corus.android.ui.components.SkeletonNotificationRow
import fm.corus.android.ui.components.SongFilmPickerSheet
import fm.corus.android.ui.components.GifPickerSheet
import fm.corus.android.ui.components.UserAvatarView
import fm.corus.android.ui.components.blockTouchPassthrough
import fm.corus.android.ui.components.liftAboveReservedChrome
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusMotion
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.util.DateUtils
import fm.corus.android.ui.util.PushNotificationPermission

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NotificationsScreen(
    viewModel: NotificationsViewModel = hiltViewModel(),
    scrollToTopTrigger: Int = 0,
    tabActivationTrigger: Int = 0,
    onNavigateToUser: (String) -> Unit = {},
    onNavigateToPost: (String) -> Unit = {},
    onNavigateToConcert: (String) -> Unit = {},
    onNavigateToDiscovery: (String, String) -> Unit = { _, _ -> },
    onNavigateToPostComments: (postId: String, commentId: String) -> Unit = { _, _ -> },
    hasRequestedPushPermission: Boolean = false,
    onMarkPushPermissionRequested: () -> Unit = {},
    onLogBannerEnable: (openedSettings: Boolean) -> Unit = {},
    disabledBannerDismissed: Boolean = true,
    onDismissDisabledBanner: () -> Unit = {},
) {
    val allDisplayedNotifications by viewModel.displayedNotifications.collectAsState()
    val discoveryRevision by viewModel.discoveryConfigRevision.collectAsState()
    val discoveryEnabled = remember(discoveryRevision) { viewModel.creatorTrackingEnabled }
    val displayedNotifications = allDisplayedNotifications.filter { discoveryEnabled || !it.type.isDiscovery }
    val selectedFilter by viewModel.selectedFilter.collectAsState()
    LaunchedEffect(discoveryEnabled, selectedFilter) {
        if (!discoveryEnabled && selectedFilter == NotificationFilter.RELEASES_AND_CONCERTS) {
            viewModel.selectFilter(NotificationFilter.ALL, trackSelection = false)
        }
    }
    val showFilterChips by viewModel.showFilterChips.collectAsState()
    val isFilterLoading by viewModel.isFilterLoading.collectAsState()
    val loadedChips by viewModel.loadedChips.collectAsState()
    val hasMoreToLoad by viewModel.hasMoreToLoad.collectAsState()
    var showFavoriteInfo by remember { mutableStateOf(false) }
    var selectedGift by remember { mutableStateOf<CymbalNotification?>(null) }
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val hasLoadError by viewModel.hasLoadError.collectAsState()
    val followingIds by viewModel.followingIds.collectAsState()
    val followsMeIds by viewModel.followsMeIds.collectAsState()
    val likedCommentIds by viewModel.likedCommentIds.collectAsState()
    val newNotificationIds by viewModel.newNotificationIds.collectAsState()
    val replyingTo by viewModel.replyingToNotification.collectAsState()
    val isSendingReply by viewModel.isSendingReply.collectAsState()
    val listState = rememberLazyListState()

    var lastScrollTrigger by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > lastScrollTrigger) {
            listState.animateScrollToItem(0)
            lastScrollTrigger = scrollToTopTrigger
        }
    }

    // Keyed LazyColumn keeps the previously-first row on screen when a
    // newer notification is prepended, which strands it above the fold —
    // the "I opened Activity and had to scroll up to see the new one" bug.
    var previousHeadId by remember { mutableStateOf<String?>(null) }
    val headId = displayedNotifications.firstOrNull()?.id
    LaunchedEffect(headId) {
        val prev = previousHeadId
        previousHeadId = headId
        val firstVisibleKey = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.key as? String
        if (shouldPinActivityToNewHead(prev, headId, firstVisibleKey)) {
            listState.scrollToItem(0)
        }
    }

    val context = LocalContext.current
    var pushOn by remember {
        mutableStateOf(PushNotificationPermission.areNotificationsEnabled(context))
    }
    val pushPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        pushOn = PushNotificationPermission.areNotificationsEnabled(context)
    }
    val enablePushFromBanner: () -> Unit = {
        val openSettings = PushNotificationPermission.shouldOpenSystemSettings(
            context,
            hasRequestedPushPermission,
        )
        onLogBannerEnable(openSettings)
        if (openSettings) {
            PushNotificationPermission.openSystemNotificationSettings(context)
        } else {
            onMarkPushPermissionRequested()
            pushPermissionLauncher.launch(PushNotificationPermission.permission)
        }
    }
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                pushOn = PushNotificationPermission.areNotificationsEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (showFavoriteInfo) {
        FavoriteInfoDialog(onDismiss = { showFavoriteInfo = false })
    }
    val giftThanks by viewModel.giftThanks.collectAsState()
    selectedGift?.let { selected ->
        val gift = displayedNotifications.firstOrNull { it.id == selected.id } ?: selected
        GiftNotificationSheet(gift, onDismiss = { selectedGift = null }, onViewCorus = {
            selectedGift = null
            gift.postId?.let(onNavigateToPost)
        }, onSenderTap = {
            selectedGift = null
            onNavigateToUser(gift.fromUser.id)
        }, thanksState = giftThanks[gift.id] ?: GiftThanksState(), onThank = { viewModel.thankGift(gift) })
    }

    // Activity stays composed off-screen. The tab-bar badge is owned by
    // UnreadCountsRepository (starts at sign-in). The list itself waits
    // until this tab is selected — same as iOS.
    val activityTabSelected = LocalContainingTabSelected.current
    LaunchedEffect(activityTabSelected) {
        if (activityTabSelected) viewModel.loadNotifications()
    }

    // Mark the feed as viewed every time the user actually navigates to the
    // Activity tab. The trigger is bumped by MainTabScreen on each tab
    // selection; the initial value is 0 so this does NOT fire at app launch
    // (when all tab screens first compose) — only on real visits. This is what
    // makes the badge clear for real on each visit, instead of only at cold
    // start. Mirrors iOS reacting to `.notificationsTabBecameActive`.
    LaunchedEffect(tabActivationTrigger) {
        if (tabActivationTrigger > 0) {
            viewModel.markActivityViewed()
            // Clear any outstanding system-tray notifications so the launcher
            // icon dot clears too — matches iOS MainTabView clearing the OS badge.
            try { NotificationManagerCompat.from(context).cancelAll() } catch (_: Exception) { }
        }
    }
    val showDisabledBanner = fm.corus.android.ui.util.NotificationPermissionReask.shouldShowBanner(
        isEnabled = pushOn,
        dismissed = disabledBannerDismissed,
    )

    // One-shot toasts from sendReply() — success/failure feedback.
    LaunchedEffect(Unit) {
        viewModel.replyToastEvents.collect { notice ->
            if (notice.success) fm.corus.android.ui.components.ToastManager.success(notice.message)
            else Toast.makeText(context, notice.message, Toast.LENGTH_SHORT).show()
        }
    }

    // Dismiss the keyboard when the user swipes the list downward — matches
    // the common Android pattern of "swipe-to-dismiss" keyboard.
    val keyboardController = LocalSoftwareKeyboardController.current
    val dismissKeyboardOnScroll = remember(keyboardController) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Downward drag (positive y) while the user is dragging — hide IME.
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    keyboardController?.hide()
                }
                return Offset.Zero
            }
        }
    }

    val immersive = viewModel.immersiveArtistHeaderEnabled
    val frost = rememberImmersiveHeaderState(immersive)
    // The header is now a frosted overlay (below) that the list scrolls under, so the
    // whole thing is a Box, not a Column. Its measured height sizes the list's top clearance.
    Box(modifier = Modifier.fillMaxSize().then(frost.scaffoldModifier)) {
        var headerOverlayPx by remember { mutableIntStateOf(0) }
        val contentTop = if (immersive) with(LocalDensity.current) { headerOverlayPx.toDp() } else 0.dp

        val haptics = LocalHapticManager.current
        @OptIn(ExperimentalMaterial3Api::class)
        val pullState = rememberPullToRefreshState()
        @OptIn(ExperimentalMaterial3Api::class)
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                // Mirrors iOS NotificationsView.refreshable haptic.
                haptics.impact(HapticManager.ImpactStyle.LIGHT)
                viewModel.refreshNotifications()
            },
            state = pullState,
            modifier = Modifier.fillMaxSize().then(frost.hazeSourceModifier()).contentHazeSource(),
            indicator = {
                PullToRefreshDefaults.Indicator(
                    state = pullState,
                    isRefreshing = isRefreshing,
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = contentTop),
                )
            },
        ) {
            Column(modifier = Modifier.fillMaxSize().padding(top = contentTop)) {
            if (showFilterChips) {
                NotificationFilterChipRow(
                    selected = selectedFilter,
                    showGifts = viewModel.giftsEnabled,
                    showDiscovery = discoveryEnabled,
                    onSelect = {
                        // Mirrors iOS NotificationsView.selectFilter haptic.
                        haptics.impact(HapticManager.ImpactStyle.LIGHT)
                        viewModel.selectFilter(it)
                    },
                )
            } else {
                // Same as iOS `activityStandaloneTitle`: name the screen
                // until filter chips unlock, then chips replace this.
                ActivityStandaloneTitle()
            }
            val listPhase = NotificationFilterVisibility.listPhase(
                filter = selectedFilter,
                displayedIsEmpty = displayedNotifications.isEmpty(),
                isLoadingAll = isLoading,
                chipLoaded = selectedFilter in loadedChips,
                isFilterLoading = isFilterLoading,
            )
            val isSkeleton = listPhase == NotificationFilterListPhase.SKELETON
            val contentAnim = remember { Animatable(if (isSkeleton) 0f else 1f) }
            LaunchedEffect(isSkeleton) {
                if (isSkeleton) {
                    // Snap, don't ease out — leftover All-list opacity would
                    // otherwise paint a frame of rows under the bones.
                    contentAnim.snapTo(0f)
                } else {
                    contentAnim.animateTo(
                        1f,
                        tween(
                            durationMillis = CorusMotion.DURATION_NORMAL,
                            easing = LinearOutSlowInEasing,
                        ),
                    )
                }
            }
            LaunchedEffect(selectedFilter) {
                // Cached chips stay on `.content`, so the skeleton effect
                // never fires. If a prior tap zeroed the fade, put the list back.
                if (!isSkeleton && contentAnim.value < 1f) {
                    contentAnim.snapTo(1f)
                }
            }
            val contentAlpha = contentAnim.value
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (isSkeleton || contentAlpha < 1f) {
                // Bones stay up until the list covers them — same as iOS.
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (isSkeleton) 1f else 1f - contentAlpha),
                    userScrollEnabled = false,
                ) {
                    items(12) { index ->
                        SkeletonNotificationRow(showAlbumArt = index != 3 && index != 5 && index != 9)
                    }
                }
            }
            if (!isSkeleton) when {
                displayedNotifications.isEmpty() && !isLoading && hasLoadError && selectedFilter == NotificationFilter.ALL -> {
                    OfflineRetryState(
                        onRetry = { viewModel.retryLoad() },
                        modifier = Modifier.alpha(contentAlpha),
                    )
                }
                listPhase == NotificationFilterListPhase.EMPTY -> {
                    Column(modifier = Modifier.fillMaxSize().alpha(contentAlpha)) {
                        if (showDisabledBanner) {
                            NotificationDisabledBanner(
                                onEnable = enablePushFromBanner,
                                onDismiss = onDismissDisabledBanner,
                            )
                        }
                        NotificationsEmptyState(
                            isFilterEmpty = selectedFilter != NotificationFilter.ALL,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(
                            bottom = if (replyingTo != null) 64.dp else 0.dp,
                        ),
                        modifier = Modifier
                            .fillMaxSize()
                            .alpha(contentAlpha)
                            .nestedScroll(dismissKeyboardOnScroll),
                    ) {
                        if (showDisabledBanner) {
                            item(key = "notif-disabled-banner") {
                                NotificationDisabledBanner(
                                    onEnable = enablePushFromBanner,
                                    onDismiss = onDismissDisabledBanner,
                                )
                            }
                        }
                        items(displayedNotifications, key = { it.id }) { notification ->
                            val shows = LocalLiveNavigation.current?.viewModel?.shows
                            NotificationRow(
                                notification = notification,
                                isFollowing = followingIds.contains(notification.fromUser.id),
                                followsMe = notification.type == NotificationType.FOLLOW ||
                                        followsMeIds.contains(notification.fromUser.id),
                                isCommentLiked = notification.commentId != null &&
                                        likedCommentIds.contains(notification.commentId),
                                isNew = newNotificationIds.contains(notification.id),
                                onReschedule = {
                                    viewModel.markNotificationTapped(notification.id)
                                    notification.scheduledActivity?.let { shows?.openActivity(it,true) }
                                },
                                onGiftPostTap = {
                                    viewModel.markNotificationTapped(notification.id)
                                    notification.postId?.let(onNavigateToPost)
                                },
                                onClick = {
                                    viewModel.markNotificationTapped(notification.id)
                                    if (notification.type == NotificationType.SCHEDULED) {
                                        notification.scheduledActivity?.let { shows?.openActivity(it,false) }
                                    } else if (notification.type.isGift) {
                                        selectedGift = notification
                                    } else if (notification.type == NotificationType.FAVORITE) {
                                        showFavoriteInfo = true
                                    } else if (notification.type.isDiscovery) {
                                        if (notification.type == NotificationType.CONCERT_ANNOUNCEMENT) {
                                            notification.announcedConcertId?.let(onNavigateToConcert)
                                        } else if (notification.destinationType != null && notification.destinationId != null) {
                                            onNavigateToDiscovery(notification.destinationType, notification.destinationId)
                                        }
                                    } else if (notification.type == NotificationType.CONCERT_GOING) {
                                        notification.eventId?.let(onNavigateToConcert)
                                    } else if (notification.type == NotificationType.TASTE_MATCH) {
                                        val isActivity = notification.subtype == "activity_song" ||
                                                notification.subtype == "activity_film"
                                        val postId = notification.postId
                                        if (isActivity && postId != null) {
                                            onNavigateToPost(postId)
                                        } else {
                                            onNavigateToUser(notification.fromUser.id)
                                        }
                                    } else {
                                        val postId = notification.postId
                                        if (postId != null && notification.commentId != null) {
                                            onNavigateToPostComments(postId, notification.commentId)
                                        } else if (postId != null) {
                                            onNavigateToPost(postId)
                                        } else {
                                            onNavigateToUser(notification.fromUser.id)
                                        }
                                    }
                                },
                                onUserTap = {
                                    viewModel.markNotificationTapped(notification.id)
                                    onNavigateToUser(notification.fromUser.id)
                                },
                                onFollowToggle = {
                                    viewModel.toggleFollow(notification.fromUser.id)
                                },
                                onCommentLike = {
                                    viewModel.toggleCommentLike(notification)
                                },
                                onReplyTap = {
                                    viewModel.setReplyingToNotification(notification)
                                },
                            )
                            HorizontalDivider(
                                color = CorusColors.Divider,
                                modifier = Modifier.padding(
                                    start = CorusSpacing.lg + CorusSpacing.avatarMedium + CorusSpacing.md,
                                ),
                            )
                        }

                        if (hasMoreToLoad) {
                            item {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = CorusSpacing.xl)
                                        .wrapContentWidth(Alignment.CenterHorizontally),
                                    color = CorusColors.Secondary,
                                    strokeWidth = 2.dp,
                                )
                                LaunchedEffect(displayedNotifications.size) {
                                    viewModel.loadMoreNotifications()
                                }
                            }
                        }
                    }
                }
            }
            }
            }
        }

        if (replyingTo != null) {
            val replyPendingSong by viewModel.replyPendingSong.collectAsState()
            val replyPendingFilm by viewModel.replyPendingFilm.collectAsState()
            val replyPendingGif by viewModel.replyPendingGif.collectAsState()
            val isImeVisible = WindowInsets.isImeVisible
            var replyImeWasVisible by remember(replyingTo!!.id) { mutableStateOf(false) }
            var preserveReplyForAttachmentFlow by remember(replyingTo!!.id) { mutableStateOf(false) }
            var showReplySongFilmPicker by remember { mutableStateOf(false) }
            var replyPickerInitialMode by remember { mutableStateOf(PickerMode.SONG) }
            var showReplyAttachmentMenu by remember { mutableStateOf(false) }
            var showReplyGifPicker by remember { mutableStateOf(false) }

            // Match iOS: once this reply has presented the keyboard, dismissing
            // the keyboard is the cancel action and removes the composer too.
            LaunchedEffect(isImeVisible) {
                if (isImeVisible) {
                    replyImeWasVisible = true
                    preserveReplyForAttachmentFlow = false
                } else if (replyImeWasVisible && !preserveReplyForAttachmentFlow) {
                    viewModel.setReplyingToNotification(null)
                    viewModel.clearReplyAttachment()
                }
            }

            if (showReplySongFilmPicker) {
                SongFilmPickerSheet(
                    initialMode = replyPickerInitialMode,
                    onSongSelected = { track ->
                        viewModel.attachReplySong(track)
                        showReplySongFilmPicker = false
                    },
                    onFilmSelected = { movie ->
                        viewModel.attachReplyFilm(movie)
                        showReplySongFilmPicker = false
                    },
                    onDismiss = { showReplySongFilmPicker = false },
                )
            }

            if (viewModel.gifSupport && showReplyGifPicker) {
                GifPickerSheet(
                    onGifSelected = { gif ->
                        showReplyGifPicker = false
                        viewModel.attachReplyGif(gif)
                    },
                    onDismiss = { showReplyGifPicker = false },
                )
            }

            InlineReplyBar(
                modifier = Modifier.align(Alignment.BottomCenter),
                viewModel = viewModel,
                replyingTo = replyingTo!!,
                isSending = isSendingReply,
                pendingSong = replyPendingSong,
                pendingFilm = replyPendingFilm,
                pendingGif = replyPendingGif,
                nowPlaying = viewModel.nowPlayingManager,
                gifSupport = viewModel.gifSupport,
                showAttachmentMenu = showReplyAttachmentMenu,
                onAttachmentClick = {
                    // Arm this before opening either the type menu or a picker:
                    // presenting either can hide the IME in the same frame.
                    preserveReplyForAttachmentFlow = true
                    if (viewModel.gifSupport) {
                        showReplyAttachmentMenu = true
                    } else {
                        replyPickerInitialMode = PickerMode.SONG
                        showReplySongFilmPicker = true
                    }
                },
                onAttachmentMenuDismiss = { showReplyAttachmentMenu = false },
                onAttachSong = {
                    preserveReplyForAttachmentFlow = true
                    showReplyAttachmentMenu = false
                    replyPickerInitialMode = PickerMode.SONG
                    showReplySongFilmPicker = true
                },
                onAttachFilm = {
                    preserveReplyForAttachmentFlow = true
                    showReplyAttachmentMenu = false
                    replyPickerInitialMode = PickerMode.FILM
                    showReplySongFilmPicker = true
                },
                onAttachGif = {
                    preserveReplyForAttachmentFlow = true
                    showReplyAttachmentMenu = false
                    showReplyGifPicker = true
                },
                onClearAttachment = { viewModel.clearReplyAttachment() },
                onSend = { text -> viewModel.sendReply(text) },
            )
        }

        // Status-strip frost only. Title / chips sit in the column
        // below (same as iOS); the first frame already knows which.
        FrostedHeaderOverlay(
            immersive = immersive,
            hazeState = frost.hazeState,
            topInset = frost.statusBarPadding,
            modifier = Modifier.onGloballyPositioned { headerOverlayPx = it.size.height },
        ) {}
    }
}

@Composable
private fun ActivityStandaloneTitle() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = CorusSpacing.headerTitleRowTop)
            .height(CorusSpacing.headerTitleRowHeight)
            .padding(horizontal = CorusSpacing.lg),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(id = fm.corus.android.localization.CorusStrings.nav_activity),
            style = CorusFont.displayName,
            color = CorusColors.Text,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun NotificationFilterChipRow(
    selected: NotificationFilter,
    showGifts: Boolean,
    showDiscovery: Boolean,
    onSelect: (NotificationFilter) -> Unit,
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            // sm + xs — a little more air under the status strip than iOS.
            .padding(top = CorusSpacing.sm + CorusSpacing.xs, bottom = CorusSpacing.md),
        contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
    ) {
        items(NotificationFilter.entries.filter {
            (showGifts || it != NotificationFilter.GIFTS) &&
                (showDiscovery || it != NotificationFilter.RELEASES_AND_CONCERTS)
        }, key = { it.value }) { filter ->
            val isActive = filter == selected
            val label = stringResource(
                when (filter) {
                    NotificationFilter.LIVE -> ScheduleStrings.schedule_activity_filter
                    NotificationFilter.ALL -> fm.corus.android.localization.CorusStrings.concert_tab_all
                    NotificationFilter.PEOPLE_YOU_FOLLOW -> fm.corus.android.localization.CorusStrings.activity_filter_people_you_follow
                    NotificationFilter.COMMENTS -> fm.corus.android.localization.CorusStrings.activity_filter_comments
                    NotificationFilter.FOLLOWS -> fm.corus.android.localization.CorusStrings.activity_filter_follows
                    NotificationFilter.TAGS_AND_MENTIONS -> fm.corus.android.localization.CorusStrings.activity_filter_tags_mentions
                    NotificationFilter.GIFTS -> fm.corus.android.localization.CorusStrings.activity_filter_gifts
                    NotificationFilter.RELEASES_AND_CONCERTS -> fm.corus.android.localization.CorusStrings.activity_filter_releases_concerts
                },
            )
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
                Text(label, style = CorusFont.captionMedium)
            }
        }
    }
}

@Composable
internal fun NotificationRow(
    notification: CymbalNotification,
    isFollowing: Boolean,
    followsMe: Boolean,
    isCommentLiked: Boolean,
    isNew: Boolean,
    onClick: () -> Unit,
    onReschedule: () -> Unit,
    onGiftPostTap: () -> Unit,
    onUserTap: () -> Unit,
    onFollowToggle: () -> Unit,
    onCommentLike: () -> Unit,
    onReplyTap: () -> Unit,
) {
    val showFollowButton = notification.type == NotificationType.FOLLOW ||
            notification.type == NotificationType.CONTACT_JOINED
    val showCommentActions = notification.supportsCommentActions

    // Subtle accent tint for notifications arrived since last visit, matches
    // iOS `Color.unreadRowHighlight` (heavier in dark mode, where a 4% tint
    // composites to nothing against black).
    val rowBackground = if (isNew) {
        CorusColors.UnreadRowHighlight
    } else {
        Color.Transparent
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(rowBackground)
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md),
        verticalAlignment = if (showCommentActions) Alignment.Top else Alignment.CenterVertically,
    ) {
        // Left: avatar (taps to profile) — or, for anonymous favorites, a star,
        // or, for play milestones, a headphones glyph.
        val show = notification.scheduledActivity
        val previous = show?.get("previousAvatar") as? String
        if (show?.get("kind") == "missed") {
            Box(Modifier.size(CorusSpacing.avatarMedium).background(CorusColors.Accent.copy(alpha=.12f),CircleShape),contentAlignment=Alignment.Center){
                Icon(Icons.Default.DateRange,null,tint=CorusColors.Accent,modifier=Modifier.size(20.dp))
            }
        } else if (!previous.isNullOrBlank()) {
            Box(Modifier.size(CorusSpacing.avatarMedium).clickable(onClick=onUserTap),contentAlignment=Alignment.Center) {
                AsyncImage(previous,null,Modifier.offset(6.dp,5.dp).size(28.dp).clip(CircleShape),contentScale=ContentScale.Crop)
                Box(Modifier.offset((-6).dp,(-5).dp)) {
                    UserAvatarView(avatarURL=notification.fromUser.avatarURL,avatarThumbURL=notification.fromUser.avatarThumbURL,
                        displayName=notification.fromUser.displayName,size=28.dp)
                }
            }
        } else if (notification.type.isGift) {
            GiftNotificationArtwork(notification.giftType, CorusSpacing.avatarMedium)
        } else if (notification.type == NotificationType.FAVORITE) {
            Box(
                modifier = Modifier
                    .size(CorusSpacing.avatarMedium)
                    .clip(CircleShape)
                    .background(CorusColors.Accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = CorusColors.Accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else if (notification.type == NotificationType.PLAY_MILESTONE ||
            notification.type == NotificationType.TRENDING ||
            notification.type == NotificationType.NEW_RELEASE ||
            notification.type == NotificationType.CONCERT_ANNOUNCEMENT
        ) {
            Box(
                modifier = Modifier
                    .size(CorusSpacing.avatarMedium)
                    .clip(CircleShape)
                    .background(CorusColors.Accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = when (notification.type) {
                        NotificationType.PLAY_MILESTONE -> Icons.Filled.Headphones
                        NotificationType.NEW_RELEASE -> Icons.Filled.LocalFireDepartment
                        NotificationType.CONCERT_ANNOUNCEMENT -> Icons.Outlined.ConfirmationNumber
                        else -> Icons.Filled.TrendingUp
                    },
                    contentDescription = null,
                    tint = CorusColors.Accent,
                    modifier = Modifier.size(20.dp),
                )
            }
        } else {
            Box(modifier = Modifier.clickable(onClick = onUserTap)) {
                UserAvatarView(
                    avatarURL = notification.fromUser.avatarURL,
                    avatarThumbURL = notification.fromUser.avatarThumbURL,
                    displayName = notification.fromUser.displayName,
                    size = CorusSpacing.avatarMedium,
                )
            }
        }

        Spacer(modifier = Modifier.width(CorusSpacing.md))

        // Middle: username + message + timestamp — matches iOS inline Text concat
        // Username portion is tappable to user profile via ClickableText
        // For notifications with comment text (COMMENT, MENTION, REPLY), we allow
        // 3 lines for the message and ensure the timestamp is always visible even
        // when truncated, matching the iOS .truncationMode(.middle) behavior.
        val hasCommentText = notification.commentText != null
        val maxLines = when {
            show != null -> Int.MAX_VALUE
            hasCommentText -> 4
            notification.type.isDiscovery -> 3
            else -> 2
        }
        val context = LocalContext.current
        val timeString = DateUtils.relativeTime(context, notification.timestamp)
        val timeSuffix = " $timeString"

        val fullAnnotatedText = if (show != null) buildAnnotatedString {
            val actor = notification.fromUser.username
            val count = (show["count"] as? Number)?.toInt() ?: 1
            val group = when {
                count > 2 -> context.getString(ScheduleStrings.schedule_activity_group, ACTOR_SLOT, java.text.NumberFormat.getIntegerInstance(context.resources.configuration.locales[0]).format(count-1))
                count == 2 -> context.getString(ScheduleStrings.schedule_activity_pair,ACTOR_SLOT)
                else -> ACTOR_SLOT
            }
            val label = when(show["kind"]) {
                "dj_invite" -> ScheduleStrings.schedule_activity_dj_invite
                "dj_accepted" -> ScheduleStrings.schedule_activity_dj_accepted
                "dj_declined" -> ScheduleStrings.schedule_activity_dj_declined
                "rsvp" -> ScheduleStrings.schedule_activity_rsvp
                "rescheduled" -> ScheduleStrings.schedule_activity_rescheduled
                "cancelled" -> ScheduleStrings.schedule_activity_cancelled
                "missed" -> ScheduleStrings.schedule_activity_missed
                else -> ScheduleStrings.schedule_activity_announcement
            }
            val template = context.getString(label, if (show["kind"] == "missed") TITLE_SLOT else group, TITLE_SLOT)
            appendScheduledActivity(template, actor, show["title"].toString())
            withStyle(SpanStyle(fontSize=12.sp,color=CorusColors.Secondary)){append(timeSuffix)}
        } else if (notification.type.isDiscovery) {
            val isConcert = notification.type == NotificationType.CONCERT_ANNOUNCEMENT
            val titleResource = if (isConcert) R.string.corus_discovery_concert_with_artist else R.string.corus_discovery_release_from
            val details = when {
                !isConcert -> notification.releaseTitle?.takeIf { it.isNotEmpty() }?.let {
                    context.getString(R.string.corus_activity_release_quoted_title, it)
                }.orEmpty()
                notification.eventIds.size > 1 -> context.getString(
                    R.string.corus_discovery_concert_dates,
                    notification.eventIds.size.toString(),
                    notification.cityName.orEmpty(),
                )
                else -> localizedConcertBody(notification.bodyText.orEmpty(), context.resources.configuration.locales[0])
            }
            buildAnnotatedString {
                val placeholder = "\uFFFC"
                val title = context.getString(titleResource, placeholder)
                append(title.substringBefore(placeholder))
                withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)) {
                    append(notification.creatorName.orEmpty())
                }
                append(title.substringAfter(placeholder, ""))
                if (details.isNotEmpty()) {
                    append("\n")
                    append(details)
                }
                append("\n")
                withStyle(SpanStyle(fontSize = 12.sp, color = CorusColors.Secondary)) {
                    append(DateUtils.relativeTimeLong(context, notification.timestamp))
                }
            }
        } else if (notification.type == NotificationType.GIFT) {
            giftReceiptSenderLine(context, notification, sentToYou = true)
        } else if (notification.type == NotificationType.FAVORITE) {
            // Anonymous — "Someone" is NOT bolded here (special case): there's no
            // real actor to name, so it reads as normal prose, not a username.
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp)) {
                    append(stringResource(id = fm.corus.android.localization.CorusStrings.activity_someone))
                }
                append(" ")
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp)) {
                    append(localizedNotificationMessage(notification, context))
                }
                append(" ")
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, color = CorusColors.Secondary)) {
                    append(timeString)
                }
            }
        } else if (notification.type == NotificationType.PLAY_MILESTONE) {
            // Anonymous aggregate — the whole "{n} people played your corus."
            // sentence is one localized, count-formatted string (no actor name).
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp)) {
                    append(localizedNotificationMessage(notification, context))
                }
                append(" ")
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, color = CorusColors.Secondary)) {
                    append(timeString)
                }
            }
        } else if (notification.type == NotificationType.TRENDING) {
            // Same anonymous prose as play milestones — no actor to name.
            buildAnnotatedString {
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp)) {
                    append(localizedNotificationMessage(notification, context))
                }
                append(" ")
                withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, color = CorusColors.Secondary)) {
                    append(timeString)
                }
            }
        } else if (notification.type == NotificationType.TASTE_MATCH) {
            buildTasteMatchAnnotated(notification, timeString)
        } else buildAnnotatedString {
            pushStringAnnotation(tag = "USER", annotation = notification.fromUser.id)
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 14.sp,
                )
            ) {
                append(notification.fromUser.username)
            }
            pop()
            append(" ")
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.Normal,
                    fontSize = 15.sp,
                )
            ) {
                append(localizedNotificationMessage(notification, context))
            }
            append(" ")
            withStyle(
                SpanStyle(
                    fontWeight = FontWeight.Normal,
                    fontSize = 12.sp,
                    color = CorusColors.Secondary,
                )
            ) {
                append(timeString)
            }
        }

        // When comment text overflows, we rebuild the string with the message
        // trimmed so that "... {timestamp}" always appears at the end.
        var displayText by remember(notification.id, show) { mutableStateOf(fullAnnotatedText) }
        var didOverflow by remember(notification.id) { mutableStateOf(false) }
        val secondaryColor = CorusColors.Secondary

        Column(modifier = Modifier.weight(1f)) {
            ClickableText(
                text = if(show!=null)fullAnnotatedText else displayText,
                style = CorusFont.body.copy(color = CorusColors.Text),
                maxLines = maxLines,
                overflow = if (didOverflow) TextOverflow.Clip else TextOverflow.Ellipsis,
                onTextLayout = { layoutResult ->
                    if (hasCommentText && layoutResult.hasVisualOverflow && !didOverflow) {
                        // Text overflowed — find how many chars fit within the visible
                        // lines, then trim the message so "... {timestamp}" is appended.
                        val lastVisibleLine = (maxLines - 1).coerceAtMost(layoutResult.lineCount - 1)
                        val lastCharIndex = layoutResult.getLineEnd(lastVisibleLine, visibleEnd = true)
                        // Reserve space for the ellipsis + timestamp suffix
                        val suffixLen = timeSuffix.length + 1 // "…" + " 1d"
                        val trimEnd = (lastCharIndex - suffixLen).coerceAtLeast(0)

                        val trimmedText = buildAnnotatedString {
                            // Reuse the original up to the trim point
                            append(fullAnnotatedText, 0, trimEnd.coerceAtMost(fullAnnotatedText.length))
                            append("…")
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.Normal,
                                    fontSize = 12.sp,
                                    color = secondaryColor,
                                )
                            ) {
                                append(timeSuffix)
                            }
                        }
                        displayText = trimmedText
                        didOverflow = true
                    }
                },
                onClick = { offset ->
                    val userAnnotation = displayText
                        .getStringAnnotations(tag = "USER", start = offset, end = offset)
                        .firstOrNull()
                    if (userAnnotation != null) onUserTap() else onClick()
                },
            )

            if (notification.type == NotificationType.GIFT) {
                Text(GiftDefinition.context(context, notification.postTitle) + " · " + timeString,
                    style = CorusFont.caption, color = CorusColors.Secondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                notification.giftNote?.takeIf { it.isNotBlank() }?.let { note ->
                    Text(note, style = CorusFont.caption, color = CorusColors.Text, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            val session = LocalLiveNavigation.current?.viewModel?.shows
            val account = session?.account
            if(show != null && show["kind"] in listOf("announcement","rescheduled")) {
                (show["startsAt"] as? Number)?.toLong()?.takeIf { it > 0 }?.let { start ->
                    val format=android.icu.text.DateFormat.getInstanceForSkeleton("yMMMdjmm", context.resources.configuration.locales[0])
                    Text(format.format(java.util.Date(start)), style=CorusFont.caption,color=CorusColors.Secondary,modifier=Modifier.padding(top=5.dp))
                }
            }
            if(show?.get("kind")=="dj_invite") key(show,account) {
                fm.corus.android.ui.screens.live.InviteControls(show,account)
            }
            if(show?.get("kind")=="missed" && account!=null) androidx.compose.material3.TextButton(onClick=onReschedule) {
                Text(stringResource(ScheduleStrings.schedule_activity_reschedule), style = CorusFont.custom(800, 15))
            }
            if (showCommentActions) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable(onClick = onCommentLike)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    ) {
                        Icon(
                            imageVector = if (isCommentLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                            contentDescription = if (isCommentLiked) stringResource(id = fm.corus.android.localization.CorusStrings.parity_e4fc40926893) else stringResource(id = fm.corus.android.localization.CorusStrings.comment_like_action),
                            modifier = Modifier.size(14.dp),
                            tint = if (isCommentLiked) CorusColors.Like else CorusColors.Tertiary,
                        )
                    }
                    Spacer(modifier = Modifier.width(CorusSpacing.lg))
                    Text(
                        text = stringResource(id = fm.corus.android.localization.CorusStrings.thread_reply),
                        style = CorusFont.body.copy(
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Medium,
                            color = CorusColors.Tertiary,
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .clickable(onClick = onReplyTap)
                            .padding(vertical = 4.dp, horizontal = 2.dp),
                    )
                }
            }
        }

        // Right: Follow button for follow/contact_joined, album art for others
        if (showFollowButton) {
            Spacer(modifier = Modifier.width(CorusSpacing.sm))
            val buttonText = when {
                isFollowing -> stringResource(id = fm.corus.android.localization.CorusStrings.following_status)
                followsMe -> stringResource(id = fm.corus.android.localization.CorusStrings.activity_follow_back)
                else -> stringResource(id = fm.corus.android.localization.CorusStrings.follow_action)
            }
            Button(
                onClick = onFollowToggle,
                shape = RoundedCornerShape(CorusSpacing.pillCornerRadius),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (isFollowing) CorusColors.Divider else CorusColors.Accent,
                    contentColor = if (isFollowing) CorusColors.Secondary else Color.White,
                ),
                contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                modifier = Modifier.height(32.dp),
            ) {
                Text(buttonText, style = CorusFont.buttonSmall)
            }
        } else if (notification.postAlbumArtURL != null) {
            Spacer(modifier = Modifier.width(CorusSpacing.sm))
            AsyncImage(
                model = notification.postAlbumArtURL,
                contentDescription = null,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(CorusSpacing.cornerRadius))
                    .then(
                        if (notification.type.isGift && notification.postId != null) {
                            Modifier.clickable(onClick = onGiftPostTap)
                        } else {
                            Modifier
                        },
                    ),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

/**
 * Build the row text for a TASTE_MATCH notification — different layout from
 * other types: "<prefix>" (regular) + "username" (bold) + "<suffix>" (regular)
 * + " — " + bodyText + " " + relativeTime.
 */
@androidx.compose.runtime.Composable
@androidx.compose.runtime.ReadOnlyComposable
private fun buildDiscoveryBodyLocalized(
    items: List<TasteMatchDiscoveryItem>,
    sharedSongs: Int,
    sharedFilms: Int,
    sharedArtists: Int,
): String {
    fun fmt(item: TasteMatchDiscoveryItem): String =
        if (item.kind == "song" || item.kind == "film") "\"${item.name}\"" else item.name

    val totalNamed = sharedSongs + sharedFilms + sharedArtists
    if (items.isEmpty()) {
        if (sharedArtists >= 2) return stringResource(R.string.notif_taste_match_body_artists, sharedArtists)
        if (sharedSongs >= 2) return stringResource(R.string.notif_taste_match_body_songs, sharedSongs)
        if (sharedFilms >= 2) return stringResource(R.string.notif_taste_match_body_films, sharedFilms)
        return stringResource(fm.corus.android.localization.CorusStrings.taste_match_discovery_taste_in_common)
    }
    if (items.size == 1) {
        val item = items[0]
        val name = fmt(item)
        return if (item.kind == "song") {
            stringResource(R.string.notif_taste_match_discovery_both_posted, name)
        } else {
            stringResource(R.string.notif_taste_match_discovery_both_love, name)
        }
    }
    val a = items[0]
    val b = items[1]
    val fa = fmt(a)
    val fb = fmt(b)
    val overflow = maxOf(0, totalNamed - 2)
    return when {
        a.kind == "artist" && b.kind == "artist" && overflow >= 2 ->
            stringResource(R.string.notif_taste_match_discovery_list_overflow, fa, fb, overflow)
        a.kind == "artist" && b.kind == "artist" ->
            stringResource(R.string.notif_taste_match_discovery_shared_two_artists, fa, fb)
        a.kind == "song" && b.kind == "song" ->
            stringResource(R.string.notif_taste_match_discovery_posted_two_songs, fa, fb)
        a.kind == "artist" && b.kind == "song" ->
            stringResource(R.string.notif_taste_match_discovery_love_and_posted, fa, fb)
        a.kind == "song" && b.kind == "artist" ->
            stringResource(R.string.notif_taste_match_discovery_love_and_posted, fb, fa)
        overflow > 0 ->
            stringResource(R.string.notif_taste_match_discovery_share_and_more, fa, fb)
        else ->
            stringResource(R.string.notif_taste_match_discovery_share_two, fa, fb)
    }
}

@androidx.compose.runtime.Composable
@androidx.compose.runtime.ReadOnlyComposable
private fun localizedTasteMatchBody(notification: CymbalNotification): String {
    return when (notification.subtype) {
        "discovery" -> notification.discoveryItems?.takeIf { it.isNotEmpty() }?.let { items ->
            buildDiscoveryBodyLocalized(
                items = items,
                sharedSongs = notification.sharedSongs ?: 0,
                sharedFilms = notification.sharedFilms ?: 0,
                sharedArtists = notification.sharedArtists ?: 0,
            )
        }
        "milestone_artist" -> notification.sharedArtists?.takeIf { it > 0 }?.let {
            stringResource(R.string.notif_taste_match_body_artists, it)
        }
        "milestone_song" -> notification.sharedSongs?.takeIf { it > 0 }?.let {
            stringResource(R.string.notif_taste_match_body_songs, it)
        }
        "milestone_film" -> notification.sharedFilms?.takeIf { it > 0 }?.let {
            stringResource(R.string.notif_taste_match_body_films, it)
        }
        "activity_song" -> notification.bodyText?.takeIf { it.isNotEmpty() }
            ?: stringResource(fm.corus.android.localization.CorusStrings.taste_match_activity_fallback_song)
        "activity_film" -> notification.bodyText?.takeIf { it.isNotEmpty() }
            ?: stringResource(fm.corus.android.localization.CorusStrings.taste_match_activity_fallback_film)
        else -> null
    } ?: notification.bodyText.orEmpty()
}

@androidx.compose.runtime.Composable
@androidx.compose.runtime.ReadOnlyComposable
private fun buildTasteMatchAnnotated(
    notification: CymbalNotification,
    timeString: String,
): androidx.compose.ui.text.AnnotatedString {
    // Activity types render as one flowing sentence; discovery + milestones
    // use an em-dash because their body is its own complete clause.
    val (prefixRes, suffixRes, bodySeparator) = when (notification.subtype) {
        "discovery" -> Triple(fm.corus.android.localization.CorusStrings.taste_match_prefix_discovery, null, " — ")
        "activity_song" -> Triple(fm.corus.android.localization.CorusStrings.taste_match_prefix_activity, fm.corus.android.localization.CorusStrings.notif_taste_match_suffix_activity_song, "")
        "activity_film" -> Triple(fm.corus.android.localization.CorusStrings.taste_match_prefix_activity, fm.corus.android.localization.CorusStrings.notif_taste_match_suffix_activity_film, "")
        "milestone_song", "milestone_film", "milestone_artist" ->
            Triple(fm.corus.android.localization.CorusStrings.taste_match_prefix_milestone, null, " — ")
        else -> Triple(fm.corus.android.localization.CorusStrings.taste_match_prefix_default, null, " — ")
    }
    val prefix = stringResource(prefixRes)
    val suffix = suffixRes?.let { stringResource(it) }.orEmpty()
    val username = notification.fromUser.username
    val body = localizedTasteMatchBody(notification)
    return buildAnnotatedString {
        withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp)) {
            append(prefix)
        }
        pushStringAnnotation(tag = "USER", annotation = notification.fromUser.id)
        withStyle(SpanStyle(fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)) {
            append(username)
        }
        pop()
        if (suffix.isNotEmpty()) {
            withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp)) {
                append(suffix)
            }
        }
        if (body.isNotEmpty()) {
            withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp)) {
                append(bodySeparator)
                append(body)
            }
        }
        append(" ")
        withStyle(SpanStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, color = CorusColors.Secondary)) {
            append(timeString)
        }
    }
}

@Composable
private fun NotificationDisabledBanner(
    onEnable: () -> Unit,
    onDismiss: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxWidth().background(CorusColors.CardBackground)) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onEnable)
                .padding(start = CorusSpacing.lg, end = 8.dp, top = 14.dp, bottom = 14.dp),
        ) {
            Text(
                text = stringResource(fm.corus.android.localization.CorusStrings.notif_disabled_banner_title),
                style = CorusFont.bodyMedium,
                color = CorusColors.Text,
                modifier = Modifier.padding(end = 40.dp),
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(fm.corus.android.localization.CorusStrings.onboarding_notif_subtitle),
                    style = CorusFont.caption,
                    color = CorusColors.Secondary,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Switch(
                    checked = false,
                    onCheckedChange = { onEnable() },
                    colors = SwitchDefaults.colors(checkedTrackColor = CorusColors.Accent),
                )
            }
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.align(Alignment.TopEnd).padding(top = 2.dp, end = 2.dp),
        ) {
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = stringResource(fm.corus.android.localization.CorusStrings.common_cancel),
                tint = CorusColors.Secondary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@Composable
private fun NotificationsEmptyState(
    isFilterEmpty: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = Icons.Outlined.Notifications,
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = CorusColors.Tertiary,
            )

            Spacer(modifier = Modifier.height(CorusSpacing.md))

            Text(
                text = stringResource(
                    id = if (isFilterEmpty) fm.corus.android.localization.CorusStrings.activity_filter_empty_title
                    else fm.corus.android.localization.CorusStrings.activity_empty_title,
                ),
                style = CorusFont.bodyMedium,
                color = CorusColors.Secondary,
            )

            Spacer(modifier = Modifier.height(CorusSpacing.xs))

            Text(
                text = stringResource(
                    id = if (isFilterEmpty) fm.corus.android.localization.CorusStrings.activity_filter_empty_subtitle
                    else fm.corus.android.localization.CorusStrings.notifications_empty_subtitle,
                ),
                style = CorusFont.body,
                color = CorusColors.Tertiary,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 260.dp),
            )
        }
    }
}

@Composable
private fun InlineReplyBar(
    modifier: Modifier = Modifier,
    viewModel: NotificationsViewModel,
    replyingTo: CymbalNotification,
    isSending: Boolean,
    pendingSong: CommentAttachedSong? = null,
    pendingFilm: CommentAttachedFilm? = null,
    pendingGif: fm.corus.android.data.model.KlipyGif? = null,
    nowPlaying: fm.corus.android.domain.NowPlayingManager? = null,
    gifSupport: Boolean = false,
    showAttachmentMenu: Boolean = false,
    onAttachmentClick: () -> Unit = {},
    onAttachmentMenuDismiss: () -> Unit = {},
    onAttachSong: () -> Unit = {},
    onAttachFilm: () -> Unit = {},
    onAttachGif: () -> Unit = {},
    onClearAttachment: () -> Unit = {},
    onSend: (String) -> Unit,
) {
    var text by remember(replyingTo.id) { mutableStateOf(TextFieldValue("")) }
    val focusRequester = remember { FocusRequester() }
    val coroutineScope = rememberCoroutineScope()
    var mentionSearchJob by remember { mutableStateOf<Job?>(null) }
    val mentionSuggestions by viewModel.mentionSuggestions.collectAsState()
    val isSearchingMentions by viewModel.isSearchingMentions.collectAsState()
    val hashtagSuggestions by viewModel.hashtagSuggestions.collectAsState()

    LaunchedEffect(replyingTo.id) {
        focusRequester.requestFocus()
        viewModel.clearReplyComposerSuggestions()
    }

    val hasAttachment = pendingSong != null || pendingFilm != null || pendingGif != null
    val canSend = (text.text.trim().isNotEmpty() || hasAttachment) && !isSending
    val composerBottomInset = with(LocalDensity.current) {
        liftAboveReservedChrome(
            ime = WindowInsets.ime.getBottom(this).toDp(),
            reservedChrome = LocalBottomBarHeight.current,
        )
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            // MainTabScreen already keeps this screen above its persistent bottom
            // chrome. Apply only the part of the IME that extends beyond that
            // reservation so the composer meets the keyboard with no dead strip.
            .padding(bottom = composerBottomInset)
            .background(CorusColors.Background)
            // The composer overlays the notification list, so its full surface
            // must own pointer input rather than letting taps hit a row beneath it.
            .blockTouchPassthrough(),
    ) {
        MentionSuggestionsList(
            users = mentionSuggestions.take(4),
            onSelect = { user ->
                text = applyMention(text, user.username)
                viewModel.clearMentions()
            },
            isSearching = isSearchingMentions,
        )
        HashtagSuggestionsList(
            hashtags = hashtagSuggestions.take(3),
            onSelect = { tag ->
                text = applyHashtag(text, tag.name)
                viewModel.clearHashtags()
            },
        )
        HorizontalDivider(color = CorusColors.Divider)

        if (hasAttachment) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.xs),
            ) {
                CommentAttachmentPendingChip(
                    attachedSong = pendingSong,
                    attachedFilm = pendingFilm,
                    pendingGif = pendingGif,
                    onClear = onClearAttachment,
                    nowPlaying = nowPlaying,
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md),
            verticalAlignment = Alignment.Bottom,
        ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(CorusColors.Accent)
                        .clickable(enabled = !hasAttachment) { onAttachmentClick() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = stringResource(fm.corus.android.localization.CorusStrings.comment_attach_aria),
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
                if (gifSupport) {
                    DropdownMenu(
                        expanded = showAttachmentMenu,
                        onDismissRequest = onAttachmentMenuDismiss,
                        // Match iOS Menu: opening attachment choices must not
                        // steal focus from the reply field or dismiss the IME.
                        properties = PopupProperties(focusable = false),
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.comments_cd_gif)) },
                            onClick = onAttachGif,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.destination_song_label)) },
                            onClick = onAttachSong,
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.search_tab_film)) },
                            onClick = onAttachFilm,
                        )
                    }
                }
            }
            Spacer(Modifier.width(CorusSpacing.sm))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(id = R.string.notifications_replying_to_format, replyingTo.fromUser.username),
                    style = CorusFont.body.copy(
                        fontSize = 12.sp,
                        color = CorusColors.Secondary,
                    ),
                )
                Spacer(modifier = Modifier.height(2.dp))
                BasicTextField(
                    value = text,
                    onValueChange = { newValue ->
                        val textChanged = newValue.text != text.text
                        text = newValue
                        if (textChanged) {
                            mentionSearchJob?.cancel()
                            mentionSearchJob = coroutineScope.launch {
                                delay(200)
                                val caret = newValue.selection.start
                                val mention = parseMentionQuery(newValue.text, caret)
                                if (mention != null) {
                                    viewModel.clearHashtags()
                                    viewModel.searchMentions(mention)
                                } else {
                                    viewModel.clearMentions()
                                    val hashtag = parseHashtagQuery(newValue.text, caret)
                                    if (hashtag != null) viewModel.searchHashtags(hashtag)
                                    else viewModel.clearHashtags()
                                }
                            }
                        }
                    },
                    textStyle = CorusFont.body.copy(color = CorusColors.Text),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                    cursorBrush = androidx.compose.ui.graphics.SolidColor(CorusColors.Accent),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    maxLines = 4,
                    decorationBox = { inner ->
                        if (text.text.isEmpty()) {
                            Text(
                                text = stringResource(id = fm.corus.android.localization.CorusStrings.notifications_reply_placeholder),
                                style = CorusFont.body.copy(color = CorusColors.Tertiary),
                            )
                        }
                        inner()
                    },
                )
            }
            Spacer(modifier = Modifier.width(CorusSpacing.md))
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(if (canSend) CorusColors.Accent else CorusColors.Divider)
                    .clickable(enabled = canSend) { onSend(text.text) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.ArrowUpward,
                    contentDescription = stringResource(id = fm.corus.android.localization.CorusStrings.comment_send_reply_aria),
                    modifier = Modifier.size(18.dp),
                    tint = if (canSend) Color.White else CorusColors.Tertiary,
                )
            }
        }
    }
}

/**
 * Build the user-facing notification message client-side from the notification type,
 * mirroring iOS CymbalNotification.localizedMessage. The server-side `notification.message`
 * field is English-only fallback content; we ignore it so the message respects the
 * user's selected app language.
 *
 * Comment-text excerpts are server-supplied user content, so we render them verbatim.
 */
private fun localizedConcertBody(body: String, locale: Locale): String {
    val separator = body.lastIndexOf(" · ")
    if (separator < 0) return body
    val rawDate = body.substring(separator + " · ".length)
    return body.substring(0, separator) + " · " + DateUtils.localizedConcertDate(rawDate, locale)
}

private fun localizedNotificationMessage(
    notification: CymbalNotification,
    context: android.content.Context,
): String {
    val postNoun = context.getString(fm.corus.android.localization.CorusStrings.post_noun)
    val appName = context.getString(fm.corus.android.localization.CorusStrings.app_name)
    // Mirror iOS: when commentText is exactly 100 chars and not already truncated, append ellipsis.
    val commentExcerpt = notification.commentText?.let {
        if (it.length == 100 && !it.endsWith("…")) "$it…" else it
    }
    return when (notification.type) {
        NotificationType.GIFT -> context.getString(
            R.string.gift_sender_sent_you,
            "",
            GiftDefinition.from(notification.giftType).sentPhrase(context),
        ).trim()
        NotificationType.GIFT_THANKS -> context.getString(fm.corus.android.localization.CorusStrings.notif_gift_thanks)
        NotificationType.LIKE -> context.getString(R.string.notif_msg_like, postNoun)
        NotificationType.COMMENT -> commentExcerpt
            ?.let { context.getString(R.string.notif_msg_comment_with_text, it) }
            ?: context.getString(R.string.notif_msg_comment_no_text, postNoun)
        NotificationType.COMMENT_LIKE -> context.getString(fm.corus.android.localization.CorusStrings.notif_comment_like)
        NotificationType.MENTION -> commentExcerpt
            ?.let { context.getString(R.string.notif_msg_mention_with_text, it) }
            ?: context.getString(fm.corus.android.localization.CorusStrings.notif_mention)
        NotificationType.TAG -> context.getString(R.string.notif_msg_tag, postNoun)
        NotificationType.SAVE -> context.getString(R.string.notif_msg_save, postNoun)
        NotificationType.FOLLOW -> context.getString(fm.corus.android.localization.CorusStrings.notif_follow)
        NotificationType.NEW_POST -> context.getString(R.string.notif_msg_new_post, postNoun)
        NotificationType.REPOST -> context.getString(R.string.notif_msg_repost, postNoun)
        NotificationType.REPLY -> commentExcerpt
            ?.let { context.getString(R.string.notif_msg_reply_with_text, it) }
            ?: context.getString(fm.corus.android.localization.CorusStrings.notif_reply)
        NotificationType.CONTACT_JOINED -> if (notification.subtype == "referral") context.getString(R.string.notif_msg_referral_joined) else context.getString(R.string.notif_msg_contact_joined, appName)
        NotificationType.TASTE_MATCH -> notification.bodyText
            ?: context.getString(fm.corus.android.localization.CorusStrings.notif_taste_match_default)
        NotificationType.FAVORITE -> context.getString(fm.corus.android.localization.CorusStrings.notif_favorite)
        NotificationType.PLAY_MILESTONE -> context.getString(R.string.notif_msg_play_milestone, notification.playCount ?: 0)
        NotificationType.TRENDING -> context.getString(fm.corus.android.localization.CorusStrings.notif_trending)
        NotificationType.NEW_RELEASE, NotificationType.CONCERT_ANNOUNCEMENT -> notification.bodyText.orEmpty()
        NotificationType.SCHEDULED -> notification.scheduledActivity?.get("title") as? String ?: ""
        NotificationType.CONCERT_GOING -> notification.concertTitle?.let {
            context.getString(R.string.concert_notif_going, it)
        } ?: context.getString(fm.corus.android.localization.CorusStrings.concert_notification_going_fallback)
    }
}

/**
 * Explainer shown when an anonymous "Someone added you to their favorites" row
 * is tapped. Reinforces that favorites are private and teaches the reciprocal
 * action. Mirrors the iOS FavoriteInfoSheet.
 */
@Composable
private fun FavoriteInfoDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(CorusColors.Accent.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Star,
                    contentDescription = null,
                    tint = CorusColors.Accent,
                    modifier = Modifier.size(30.dp),
                )
            }
        },
        title = {
            Text(
                text = stringResource(id = fm.corus.android.localization.CorusStrings.activity_favorite_sheet_title),
                style = CorusFont.displayName,
                color = CorusColors.Text,
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(id = fm.corus.android.localization.CorusStrings.activity_favorite_sheet_body),
                    style = CorusFont.body,
                    color = CorusColors.Secondary,
                    textAlign = TextAlign.Center,
                )
                Spacer(modifier = Modifier.height(CorusSpacing.md))
                Text(
                    text = stringResource(id = fm.corus.android.localization.CorusStrings.activity_favorite_sheet_nudge),
                    style = CorusFont.body.copy(fontSize = 12.sp),
                    color = CorusColors.Secondary,
                    textAlign = TextAlign.Center,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = stringResource(id = fm.corus.android.localization.CorusStrings.feed_energy_got_it),
                    color = CorusColors.Accent,
                )
            }
        },
        containerColor = CorusColors.CardBackground,
    )
}

private const val ACTOR_SLOT = "{actor}"
private const val TITLE_SLOT = "{title}"
private val scheduledSlots = listOf(ACTOR_SLOT, TITLE_SLOT)

internal fun AnnotatedString.Builder.appendScheduledActivity(template: String, actor: String, title: String) {
    // Scan only the localized template so user text is always inserted literally.
    var cursor = 0
    while (true) {
        val (start, slot) = template.findAnyOf(scheduledSlots, cursor) ?: break
        append(template.substring(cursor, start))
        if (slot == ACTOR_SLOT) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(actor) }
        } else {
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(title) }
        }
        cursor = start + slot.length
    }
    append(template.substring(cursor))
}
