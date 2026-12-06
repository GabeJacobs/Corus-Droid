package fm.corus.android.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ViewConfiguration
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.scale
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.SubcomposeLayout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import coil3.request.ImageRequest
import coil3.size.Size
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import fm.corus.android.R
import fm.corus.android.ui.rememberHiddenUserIds
import fm.corus.android.data.model.CymbalPost
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.domain.HapticManager
import fm.corus.android.domain.TrailerPlaybackCoordinator
import fm.corus.android.ui.LocalHapticManager
import fm.corus.android.ui.screens.live.LivePostAuthorAvatar
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.LocalCorusPalette
import fm.corus.android.ui.theme.NunitoFamily
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.outlined.Movie

/** Quiet window for FeedPlayingPill snap-in before mini chrome / Spotify (iOS 280ms). */
private const val PLAYING_PILL_LEAD_IN_MS = 280L
private val ALBUM_ART_OVERLAY_GLYPH_BOX = 48.dp
private val ALBUM_ART_PAUSE_ICON_SIZE = 48.dp
/** Sized smaller than the pause icon; stays centered in the shared glyph box. */
private val ALBUM_ART_SPINNER_SIZE = 26.dp
private val ALBUM_ART_SPINNER_STROKE = 3.dp

/** Optical nudge for post-row media controls — mirrors iOS `offset(y: -4)`. */
internal val PostRowServiceControlYOffset = (-4).dp
internal val PostRowFullSongControlXOffset = 1.dp

/** Fixed-size box so loading spinner and pause icon stay centered in the same spot. */
@Composable
internal fun AlbumArtPlaybackOverlayGlyph(
    loading: Boolean,
    pauseContentDescription: String,
) {
    Box(
        modifier = Modifier.size(ALBUM_ART_OVERLAY_GLYPH_BOX),
        contentAlignment = Alignment.Center,
    ) {
        if (loading) {
            CircularProgressIndicator(
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.22f),
                modifier = Modifier.size(ALBUM_ART_SPINNER_SIZE),
                strokeWidth = ALBUM_ART_SPINNER_STROKE,
            )
        } else {
            Icon(
                imageVector = Icons.Filled.Pause,
                contentDescription = pauseContentDescription,
                tint = Color.White,
                modifier = Modifier.size(ALBUM_ART_PAUSE_ICON_SIZE),
            )
        }
    }
}

@Composable
private fun NewOnCorusTag() {
    Text(
        text = "New on Corus",
        style = CorusFont.caption.copy(fontWeight = FontWeight.SemiBold),
        color = CorusColors.Accent,
        modifier = Modifier
            .background(CorusColors.Accent.copy(alpha = 0.18f), RoundedCornerShape(50))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PostCard(
    post: CymbalPost,
    likeCount: Int = post.likeCount,
    commentCount: Int = post.commentCount,
    repostCount: Int = post.repostCount,
    isLiked: Boolean = post.isLiked,
    isSaved: Boolean = false,
    saveCount: Int = post.saveCount,
    /** Gates the per-post save count next to the bookmark (`save_count_enabled`
     *  Remote Config flag). When false the bookmark renders with no number. */
    saveCountEnabled: Boolean = false,
    /** Gift receipts stay invisible until the closed pilot is explicitly
     *  enabled for this viewer. Defaults false so every existing call site has
     *  the pre-Gifts experience. */
    showGifts: Boolean = false,
    currentUser: CymbalUser? = null,
    onLikeTap: () -> Unit = {},
    /** When non-null, press-and-hold on the heart opens the Gift picker. Call
     *  sites only provide this for an eligible sender/recipient pair, leaving
     *  the flag-off and ineligible experience tap-only. */
    onLikeLongPress: (() -> Unit)? = null,
    onSaveTap: () -> Unit = {},
    onUserTap: () -> Unit = {},
    onPostTap: () -> Unit = {},
    isPreviewLoading: Boolean = false,
    isPreviewPlaying: Boolean = false,
    /** True when this post owns the active player identity (paused or playing). */
    ownsActivePlayback: Boolean = false,
    onPreviewTap: () -> Unit = {},
    isFullSongPlaying: Boolean = false,
    isFullSongLoading: Boolean = false,
    onTrailerTap: () -> Unit = {},
    onCommentTap: () -> Unit = {},
    onRepostTap: () -> Unit = {},
    /** Press-and-hold on the repost count. Non-null only when the reposters list
     *  is enabled AND this post has reposts (call sites gate on
     *  `reposters_list_enabled` + repostCount > 0), which turns the repost
     *  control into a combinedClickable. Null = plain tap-only, byte-identical. */
    onRepostLongPress: (() -> Unit)? = null,
    onShareTap: () -> Unit = {},
    onMenuTap: () -> Unit = {},
    onSpotifyTap: () -> Unit = {},
    musicService: fm.corus.android.data.model.MusicService = fm.corus.android.data.model.MusicService.SPOTIFY,
    onLikesTap: () -> Unit = {},
    onLikerTap: (CymbalUser) -> Unit = {},
    onGiftSenderTap: (String) -> Unit = {},
    onMentionTap: (String) -> Unit = {},
    onHashtagTap: (String) -> Unit = {},
    trackPostCount: Int = post.trackPostCount ?: 0,
    onSongCountTap: () -> Unit = {},
    backCoverFlipState: BackCoverFlipState = rememberBackCoverFlipState(),
    onFilmPageTap: () -> Unit = {},
    onVoiceNotePlayed: () -> Unit = {},
    onRepostedFromUserTap: (userId: String?, username: String) -> Unit = { _, _ -> },
    onCommentUserTap: (CymbalUser) -> Unit = {},
    hideComments: Boolean = false,
    showsTapHint: Boolean = false,
    onAlbumArtTap: () -> Unit = {},
    /** True only on the Trending feed. Surfaces an inline "Follow" pill to the
     *  left of the "..." button for authors the viewer doesn't already follow. */
    isTrendingFeed: Boolean = false,
    /** Whether the viewer currently follows this post's author. Resolved
     *  synchronously from the cached following set so the pill is correct on
     *  first composition (no per-post read, no pop-in). */
    isFollowingAuthor: Boolean = false,
    /** Whether the viewer's following set has been seeded yet. While false (a
     *  true cold start with no persisted cache), the inline pill stays hidden
     *  instead of flashing "Follow" for an author who may already be followed.
     *  Defaults true so non-Trending callers are unaffected. */
    isFollowingKnown: Boolean = true,
    /** Invoked when the inline Trending pill is tapped — should optimistically
     *  follow the author (and log analytics). */
    onFollowAuthor: () -> Unit = {},
    /** Artist/director destination pages (artist_pages_enabled): when non-null
     *  the artist/director subtitle becomes tappable — SAME text style (no
     *  accent, no underline), and the tap never falls through to the card.
     *  Build via [postSubtitleTap] so the flag + non-empty-ids gating lives in
     *  one place. */
    onSubtitleTap: (() -> Unit)? = null,
) {
    // For the viewer's own posts, overlay the live profile from
    // AuthRepository.userProfile (passed in as `currentUser`) on top of the
    // denormalized author stamped on the post doc. Keeps a fresh
    // name/avatar/flair/badge change reflected on the user's own feed and
    // detail screens immediately — the backend `backfillPostAuthorOnUserUpdate`
    // trigger propagates the same change to other viewers within a few seconds.
    val hiddenUserIds = rememberHiddenUserIds()
    val giftCountOverrides by GiftPresentationStore.giftCounts.collectAsState()
    val displayedGiftCount = maxOf(post.giftCount, giftCountOverrides[post.id] ?: 0)
    val giftPreviewOverrides by GiftPresentationStore.recentGifts.collectAsState()
    val displayedRecentGifts = GiftPresentationStore.previewsFor(post, giftPreviewOverrides)
    val visiblePreviewComments = remember(post.comments, hiddenUserIds) {
        post.comments.filter { it.user.id !in hiddenUserIds }
    }
    val visibleLikers = remember(post.likers, hiddenUserIds) {
        post.likers.filter { it.id !in hiddenUserIds }
    }
    val displayUser: CymbalUser = remember(currentUser, post.user) {
        if (currentUser != null && currentUser.id == post.user.id) currentUser
        else post.user
    }
    val scope = rememberCoroutineScope()
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }
    var showDoubleTapHeart by remember { mutableStateOf(false) }
    var showFilmOverlay by remember { mutableStateOf(false) }
    // Prototype: when set, the poster swaps to an inline YouTube trailer player.
    var inlineTrailerVideoID by remember(post.id) { mutableStateOf<String?>(null) }
    // When another post (or music) takes over the single trailer slot, tear this
    // one down so at most one trailer plays at a time.
    val activeTrailerPostId by TrailerPlaybackCoordinator.activePostId.collectAsState()
    LaunchedEffect(activeTrailerPostId) {
        if (activeTrailerPostId != post.id && inlineTrailerVideoID != null) {
            inlineTrailerVideoID = null
        }
    }
    DisposableEffect(post.id) {
        onDispose { TrailerPlaybackCoordinator.stop(post.id) }
    }
    var showUnavailableToast by remember(post.id) { mutableStateOf(false) }
    val flipState = backCoverFlipState
    val haptics = LocalHapticManager.current
    val qobuzSelected = rememberQobuzEnabled(!post.track.source.keepsOriginalService && musicService == fm.corus.android.data.model.MusicService.QOBUZ && post.isTrack)
    val qobuzURL = rememberQobuzURL(post.track, musicService == fm.corus.android.data.model.MusicService.QOBUZ && post.isTrack)
    val postCardContext = LocalContext.current
    // Audiomack full-song playback is link-out only — the service badge glyph
    // opens the track's Audiomack page externally. (The album-art play tap now
    // streams a ~30s in-app preview instead; see the onPreviewTap branch below.)
    // Gated on the source discriminator; null/blank url is a graceful no-op.
    val openAudiomack: () -> Unit = {
        post.track.audiomackLinkOutUrl?.let { url ->
            runCatching { postCardContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }
    val openBandcamp: () -> Unit = {
        post.track.bandcampLinkOutUrl?.let { url ->
            runCatching { postCardContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }
    // TIDAL/Deezer exclusives get the Audiomack treatment: link-out only — the
    // service badge glyph opens the track's TIDAL/Deezer page externally.
    // Gated on the source discriminator; null/blank url is a graceful no-op.
    val openTidal: () -> Unit = {
        post.track.tidalLinkOutUrl?.let { url ->
            runCatching { postCardContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }
    val openDeezer: () -> Unit = {
        post.track.deezerLinkOutUrl?.let { url ->
            runCatching { postCardContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }
    // Audiomack has no Corus artist page (source-locked, no Spotify artistIds), so
    // the artist name links out to Audiomack's own artist page instead. Mirrors
    // [openAudiomack]; blank/absent url is a graceful no-op.
    val openAudiomackArtist: () -> Unit = {
        post.track.audiomackArtistLinkOutUrl?.let { url ->
            runCatching { postCardContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        }
    }
    // Effective subtitle tap: internal artist/director nav (artist_pages_enabled)
    // for non-Audiomack posts, else the Audiomack artist link-out when present.
    // Independent of the flag — Audiomack link-out always works when the url is set.
    val effectiveSubtitleTap: (() -> Unit)? = onSubtitleTap
        ?: if (post.track.audiomackArtistLinkOutUrl != null) openAudiomackArtist else null

    // Inline Trending "Follow" pill state. `followTapped` latches so the pill
    // keeps rendering through its confirm→fade animation even after the
    // optimistic follow flips `isFollowingAuthor` true; `inlineFollowDismissed`
    // hides it once the fade completes. Keyed by post.id so recycled rows reset.
    val isOwnPost = currentUser?.id == post.user.id
    var followTapped by remember(post.id) { mutableStateOf(false) }
    var inlineFollowDismissed by remember(post.id) { mutableStateOf(false) }
    val showInlineFollow = isTrendingFeed && !isOwnPost && !inlineFollowDismissed &&
        (followTapped || (isFollowingKnown && !isFollowingAuthor))

    // Lights the playing pill on the tap frame, before playback services publish.
    var optimisticLoadingIndicator by remember(post.id) { mutableStateOf(false) }
    // pointerInput's detectTapGestures block is long-lived; read playback through
    // UpdatedState so pause/resume isn't misclassified as a fresh play (stale
    // false → optimistic spinner latches while ownsActivePlayback stays true).
    val isPreviewPlayingUpdated by rememberUpdatedState(isPreviewPlaying)
    val isPreviewLoadingUpdated by rememberUpdatedState(isPreviewLoading)
    val ownsActivePlaybackUpdated by rememberUpdatedState(ownsActivePlayback)
    LaunchedEffect(isPreviewPlaying) {
        // Clear on play (handoff to EQ) and on pause (don't leave a latched spinner).
        // Fresh-play lead-in does not toggle this flag, so the spinner stays for
        // the 280ms window until real playback signals arrive.
        optimisticLoadingIndicator = false
    }
    LaunchedEffect(isPreviewLoading, ownsActivePlayback) {
        if (!isPreviewLoading && !isPreviewPlaying && !ownsActivePlayback) {
            optimisticLoadingIndicator = false
        }
    }

    // Tap-hint pulse: only runs when showsTapHint and there is no playback yet.
    val hintActive = showsTapHint && post.isTrack && !post.track.unavailable
            && !isPreviewPlaying && !isPreviewLoading && !optimisticLoadingIndicator
    val hintIconAlpha = remember { Animatable(0f) }
    val hintIconScale = remember { Animatable(0.85f) }
    LaunchedEffect(hintActive) {
        if (!hintActive) {
            hintIconAlpha.snapTo(0f)
            hintIconScale.snapTo(0.85f)
            return@LaunchedEffect
        }
        val fadeIn = 600
        val fadeOut = 600
        val rest = 150L
        kotlinx.coroutines.delay(450) // wait for image fade-in
        while (true) {
            kotlinx.coroutines.coroutineScope {
                launch { hintIconAlpha.animateTo(1f, tween(fadeIn, easing = EaseInOut)) }
                launch { hintIconScale.animateTo(1f, tween(fadeIn, easing = EaseInOut)) }
            }
            kotlinx.coroutines.coroutineScope {
                launch { hintIconAlpha.animateTo(0f, tween(fadeOut, easing = EaseInOut)) }
                launch { hintIconScale.animateTo(0.85f, tween(fadeOut, easing = EaseInOut)) }
            }
            kotlinx.coroutines.delay(rest)
        }
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
    ) {
        // 1. POST HEADER: avatar + username + badges + repost indicator + pill + menu.
        // Wrapped in RowThatFits — the inline Follow pill is the lowest-priority
        // element and drops when the full username + badges leave no room. The
        // name is never truncated to fit the pill, and nothing overlaps the "...".
        val headerContent: @Composable (Boolean) -> Unit = { includePill ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.postHeaderVertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LivePostAuthorAvatar(displayUser.id, onProfileTap = onUserTap) {
                UserAvatarView(
                    avatarURL = displayUser.avatarURL,
                    avatarThumbURL = displayUser.avatarThumbURL,
                    displayName = displayUser.displayName,
                    size = 28.dp,
                )
            }

            Spacer(modifier = Modifier.width(CorusSpacing.sm))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onUserTap),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                UsernameWithFlair(
                    username = displayUser.username,
                    isBot = displayUser.isBot,
                    isVerified = displayUser.isVerified,
                    isClubMember = displayUser.isClubMember,
                    flairStyle = displayUser.flairStyle,
                    isFirstPoster = post.isFirstPoster,
                    isNewRelease = post.isNewRelease(),
                    style = CorusFont.username,
                    color = CorusColors.Text,
                )
                if (post.isNewOnCorus) {
                    NewOnCorusTag()
                }

                // Repost indicator — only the @username is tappable so a near-miss on
                // the poster's username above doesn't accidentally land on the original poster's handle
                val repostedFromUsername = post.repostedFromUsername
                if (!repostedFromUsername.isNullOrEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Repeat,
                            contentDescription = null,
                            modifier = Modifier.size(10.dp),
                            tint = CorusColors.Secondary,
                        )
                        Text(
                            text = stringResource(fm.corus.android.localization.CorusStrings.post_card_reposted_from),
                            style = CorusFont.caption,
                            color = CorusColors.Secondary,
                        )
                        Text(
                            text = "@$repostedFromUsername",
                            style = CorusFont.caption.copy(fontWeight = FontWeight.SemiBold),
                            color = CorusColors.Secondary,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    onRepostedFromUserTap(
                                        post.repostedFromUserId?.takeIf { it.isNotEmpty() },
                                        repostedFromUsername,
                                    )
                                },
                            ),
                        )
                    }
                }
                // Injected by a followed hashtag — surface the tag so the user
                // knows why this post is in their feed and can jump to the
                // hashtag's full feed. Mirrors web + iOS.
                val injectedTag = post.injectedByHashtag
                if (!injectedTag.isNullOrEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = "from",
                            style = CorusFont.caption,
                            color = CorusColors.Secondary,
                        )
                        Text(
                            text = "#$injectedTag",
                            style = CorusFont.caption.copy(fontWeight = FontWeight.SemiBold),
                            color = CorusColors.Accent,
                            modifier = Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onHashtagTap(injectedTag) },
                            ),
                        )
                    }
                }
            }

            if (includePill && showInlineFollow) {
                InlineFollowPill(
                    onTap = {
                        followTapped = true
                        onFollowAuthor()
                    },
                    onAnimationEnd = { inlineFollowDismissed = true },
                )
                Spacer(modifier = Modifier.width(CorusSpacing.sm))
            }

            Box(
                modifier = Modifier
                    .size(CorusSpacing.avatarSmall)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onMenuTap,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.MoreHoriz,
                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.feed_cd_more_options),
                    modifier = Modifier.size(14.dp),
                    tint = CorusColors.Secondary,
                )
            }
        }
        }
        RowThatFits(
            modifier = Modifier.fillMaxWidth(),
            primary = { headerContent(true) },
            fallback = { headerContent(false) },
        )

        // 2. ALBUM ART / MOVIE POSTER: full-bleed, no corner radius, double-tap to like
        val aspectRatio = if (post.isMovie) 2f / 3f else 1f
        val flipRotation by androidx.compose.animation.core.animateFloatAsState(
            targetValue = if (flipState.isFlipped) 180f else 0f,
            animationSpec = tween(durationMillis = 700),
            label = "albumFlip",
        )
        val density = androidx.compose.ui.platform.LocalDensity.current
        val cameraDistancePx = with(density) { 12.dp.toPx() } * 100f
        val showFront = flipRotation <= 90f

        // Only attach `graphicsLayer` when there's an actual rotation to
        // render. The modifier promotes this Box to its own RenderNode every
        // time it's present — paying that cost on every visible card while
        // scrolling, even though virtually no card is ever flipped, is the
        // same anti-pattern we removed on iOS (`rotation3DEffect` always-on).
        // When `flipRotation == 0f`, the transform would be identity anyway.
        val needsFlipLayer = flipRotation != 0f
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(aspectRatio)
                .clipToBounds()
                .then(
                    if (needsFlipLayer) {
                        Modifier.graphicsLayer {
                            rotationY = flipRotation
                            cameraDistance = cameraDistancePx
                        }
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (showFront) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(post.id, post.isTrack, post.isMovie, flipState.isLoading) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (flipState.isLoading) return@detectTapGestures
                                    if (inlineTrailerVideoID != null) return@detectTapGestures
                                    // Mirrors iOS PostCard.doubleTapLike haptic.
                                    haptics.impact(HapticManager.ImpactStyle.MEDIUM)
                                    if (!isLiked) onLikeTap()
                                    showDoubleTapHeart = true
                                    scope.launch {
                                        playDoubleTapLikeHeartAnimation(heartScale, heartAlpha)
                                        showDoubleTapHeart = false
                                    }
                                },
                                onTap = {
                                    if (flipState.isLoading) return@detectTapGestures
                                    if (inlineTrailerVideoID != null) return@detectTapGestures
                                    if (post.isTrack) onAlbumArtTap()
                                    when {
                                        post.isTrack && post.track.unavailable -> {
                                            optimisticLoadingIndicator = false
                                            showUnavailableToast = true
                                            scope.launch {
                                                kotlinx.coroutines.delay(2000)
                                                showUnavailableToast = false
                                            }
                                        }
                                        // Lead-in only on a *fresh* play (pill snap vs
                                        // queue/AV). Pause / resume on the post that
                                        // already owns the player stays immediate.
                                        post.isTrack -> {
                                            val alreadyActiveHere = isPreviewPlayingUpdated ||
                                                isPreviewLoadingUpdated ||
                                                ownsActivePlaybackUpdated
                                            if (alreadyActiveHere) {
                                                optimisticLoadingIndicator = false
                                                onPreviewTap()
                                            } else {
                                                optimisticLoadingIndicator = true
                                                scope.launch {
                                                    delay(PLAYING_PILL_LEAD_IN_MS)
                                                    if (optimisticLoadingIndicator ||
                                                        isPreviewPlayingUpdated ||
                                                        isPreviewLoadingUpdated
                                                    ) {
                                                        onPreviewTap()
                                                    }
                                                }
                                            }
                                        }
                                        // Prototype: a single tap plays the trailer inline when one
                                        // exists; posters without a trailer fall back to the overlay
                                        // so the film page is still reachable.
                                        post.isMovie -> {
                                            val videoID = youTubeVideoID(post.trailerURL)
                                            if (videoID != null) {
                                                inlineTrailerVideoID = videoID
                                                // Claim the single slot: stops any other
                                                // trailer and pauses music.
                                                TrailerPlaybackCoordinator.play(post.id)
                                            } else {
                                                showFilmOverlay = !showFilmOverlay
                                            }
                                        }
                                        else -> onPostTap()
                                    }
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    val isUnavailable = post.isTrack && post.track.unavailable
                    ShimmerAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(post.displayImageLargeURL ?: post.displayImageURL)
                            .size(if (post.isMovie) Size(780, 1170) else Size(640, 640))
                            .build(),
                        contentDescription = post.displayTitle,
                        modifier = Modifier
                            .fillMaxSize()
                            .then(if (post.isTrack) Modifier.albumArtPinchZoom() else Modifier),
                        contentScale = ContentScale.Crop,
                        colorFilter = if (isUnavailable) {
                            androidx.compose.ui.graphics.ColorFilter.colorMatrix(
                                androidx.compose.ui.graphics.ColorMatrix().apply { setToSaturation(0.3f) }
                            )
                        } else null,
                    )

                    if (isUnavailable) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .background(Color.Black.copy(alpha = 0.55f), shape = CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }

                    if (showUnavailableToast) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(Color.Black.copy(alpha = 0.7f))
                                .padding(vertical = CorusSpacing.sm, horizontal = CorusSpacing.lg),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(fm.corus.android.localization.CorusStrings.post_card_cd_track_unavailable),
                                color = Color.White,
                                style = CorusFont.caption.copy(fontWeight = FontWeight.Medium),
                            )
                        }
                    }

                    // Back-cover loading overlay
                    if (flipState.isLoading) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.35f))
                                .padding(CorusSpacing.lg),
                            verticalArrangement = Arrangement.Bottom,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                text = stringResource(fm.corus.android.localization.CorusStrings.post_back_cover_loading),
                                color = Color.White,
                                style = CorusFont.caption.copy(fontWeight = FontWeight.Medium),
                                modifier = Modifier.padding(bottom = CorusSpacing.xs),
                            )
                            androidx.compose.material3.LinearProgressIndicator(
                                progress = { flipState.progress.value.coerceIn(0f, 1f) },
                                color = Color.White,
                                trackColor = Color.White.copy(alpha = 0.25f),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    // "No back cover available" banner
                    if (flipState.showNotFound) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.5f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = stringResource(fm.corus.android.localization.CorusStrings.post_toast_no_back_cover),
                                color = Color.White,
                                style = CorusFont.body.copy(fontWeight = FontWeight.Medium),
                            )
                        }
                    }

                    // Playing pill — bottom-trailing spinner → EQ bars (iOS FeedPlayingPill).
                    if (post.isTrack && !flipState.isLoading) {
                        FeedPlayingPill(
                            isPlaying = isPreviewPlaying,
                            isLoading = isPreviewLoading || optimisticLoadingIndicator,
                        )
                    }

            // Film overlay with action buttons
            androidx.compose.animation.AnimatedVisibility(
                visible = post.isMovie && showFilmOverlay,
                enter = fadeIn(animationSpec = tween(200)),
                exit = fadeOut(animationSpec = tween(200)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.5f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = { showFilmOverlay = false },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                        modifier = Modifier.width(IntrinsicSize.Max),
                    ) {
                        // View Film Page button
                        Button(
                            onClick = { onFilmPageTap() },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.White,
                                contentColor = Color.Black,
                            ),
                            contentPadding = PaddingValues(
                                horizontal = CorusSpacing.xl,
                                vertical = CorusSpacing.md,
                            ),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Movie,
                                    contentDescription = null,
                                    modifier = Modifier.size(24.dp),
                                )
                                Text(
                                    text = stringResource(fm.corus.android.localization.CorusStrings.post_kebab_view_film),
                                    style = CorusFont.button,
                                )
                            }
                        }

                        // Watch Trailer button (only if trailer exists)
                        if (!post.trailerURL.isNullOrBlank()) {
                            Button(
                                onClick = { onTrailerTap() },
                                shape = CircleShape,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.Transparent,
                                    contentColor = Color.White,
                                ),
                                border = BorderStroke(1.75.dp, Color.White),
                                contentPadding = PaddingValues(
                                    horizontal = CorusSpacing.xl,
                                    vertical = CorusSpacing.md,
                                ),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                    )
                                    Text(
                                        text = stringResource(fm.corus.android.localization.CorusStrings.post_kebab_watch_trailer),
                                        style = CorusFont.button,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Prototype: inline trailer player. Letterboxed 16:9 against black
            // inside the portrait poster box so the card never reflows.
            inlineTrailerVideoID?.let { videoID ->
                // Letterboxed 16:9 player; dismiss sits in the black bar above
                // the iframe (not over the embed — YouTube RMF / III.C.1).
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center,
                ) {
                    InlineYouTubePlayer(
                        videoID = videoID,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                        // Controls shown so the scrub bar is available; they
                        // auto-hide during playback, so it stays clean.
                        showControls = true,
                        onEnded = {
                            inlineTrailerVideoID = null
                            TrailerPlaybackCoordinator.stop(post.id)
                        },
                    )
                    YouTubePlayerDismiss(
                        onClose = {
                            inlineTrailerVideoID = null
                            TrailerPlaybackCoordinator.stop(post.id)
                        },
                        modifier = Modifier.align(Alignment.TopEnd),
                        onDark = true,
                    )
                }
            }

            // Tap-to-play hint (first feed post for new accounts only).
            if (hintActive) {
                Box(contentAlignment = Alignment.Center) {
                    // Soft blurred shadow so the white triangle reads on light covers.
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black.copy(alpha = 0.45f),
                        modifier = Modifier
                            .size(56.dp)
                            .offset(y = 6.dp)
                            .blur(14.dp)
                            .graphicsLayer {
                                alpha = hintIconAlpha.value
                                scaleX = hintIconScale.value
                                scaleY = hintIconScale.value
                            },
                    )
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier
                            .size(56.dp)
                            .graphicsLayer {
                                alpha = hintIconAlpha.value
                                scaleX = hintIconScale.value
                                scaleY = hintIconScale.value
                            },
                    )
                }
            }

            // Heart animation overlay
            if (showDoubleTapHeart) {
                DoubleTapLikeHeartIcon(
                    scale = heartScale.value,
                    alpha = heartAlpha.value,
                )
            }
                }
            } else {
                // BACK FACE: counter-rotate so the image isn't mirrored; tap to flip back
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { rotationY = 180f }
                        .pointerInput(post.id) {
                            detectTapGestures(onTap = { flipState.flipBack() })
                        },
                ) {
                    ShimmerAsyncImage(
                        model = ImageRequest.Builder(LocalContext.current)
                            .data(flipState.backCoverURL)
                            .size(Size(640, 640))
                            .build(),
                        contentDescription = stringResource(fm.corus.android.localization.CorusStrings.post_card_cd_album_back_cover),
                        modifier = Modifier
                            .fillMaxSize()
                            .albumArtPinchZoom(),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
        }

        // 3. SONG INFO ROW
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CorusSpacing.lg)
                .padding(top = CorusSpacing.md, bottom = CorusSpacing.xs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = post.displayTitle,
                    style = CorusFont.songTitle, // ExtraBold 16sp
                    color = CorusColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = post.displaySubtitle,
                    style = CorusFont.artistName, // Medium 14sp
                    color = CorusColors.Secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // Tappable artist/director name: internal artist/director page
                    // (artist_pages_enabled) or an Audiomack artist-page link-out.
                    // Deliberately identical styling either way; the clickable
                    // consumes the tap so it can't trigger the card's own tap.
                    modifier = if (effectiveSubtitleTap != null) {
                        Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = effectiveSubtitleTap,
                        )
                    } else Modifier,
                )
            }

            Spacer(modifier = Modifier.width(CorusSpacing.sm))

            if (post.isMovie) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // Film info icon — circle with "i", matching iOS FilmInfoIcon
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .offset(y = PostRowServiceControlYOffset)
                            .background(
                                CorusColors.Secondary.copy(alpha = 0.15f),
                                CircleShape,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onSpotifyTap, // navigates to film detail page
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "i",
                            style = CorusFont.bodyMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 13.sp,
                            ),
                            color = CorusColors.Secondary,
                        )
                    }

                    // Official YouTube Icon (brand.youtube) — opens the trailer on YouTube.
                    // Same Y nudge as the film info icon / music service logos so the
                    // pair reads as one horizontally aligned control group.
                    if (!post.trailerURL.isNullOrBlank()) {
                        YouTubeIcon(
                            height = 22.dp,
                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.post_kebab_watch_trailer),
                            modifier = Modifier
                                .offset(y = PostRowServiceControlYOffset)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = onTrailerTap,
                                ),
                        )
                    }
                }
            } else {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(CorusSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                val isSoundCloud = post.track.source == fm.corus.android.data.model.TrackSource.SOUNDCLOUD
                val isAudiomack = post.track.source == fm.corus.android.data.model.TrackSource.AUDIOMACK
                val isBandcamp = post.track.source == fm.corus.android.data.model.TrackSource.BANDCAMP
                val isTidal = post.track.source == fm.corus.android.data.model.TrackSource.TIDAL
                val isDeezer = post.track.source == fm.corus.android.data.model.TrackSource.DEEZER
                val isAppleMusic = post.track.source == fm.corus.android.data.model.TrackSource.APPLEMUSIC
                val cd = stringResource(
                    when {
                        isSoundCloud -> fm.corus.android.localization.CorusStrings.post_card_cd_play_soundcloud
                        isAppleMusic -> fm.corus.android.localization.CorusStrings.featured_cd_play_spotify // reuse generic "play" copy; brand handled via icon
                        else -> fm.corus.android.localization.CorusStrings.featured_cd_play_spotify
                    }
                )
                val tapModifier = Modifier
                    .offset(y = PostRowServiceControlYOffset)
                    .size(28.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSpotifyTap,
                    )
                if (qobuzSelected) {
                    Image(
                        painter = painterResource(R.drawable.qobuz_logo),
                        colorFilter = qobuzWordmarkColorFilter(),
                        contentDescription = "Open in Qobuz",
                        modifier = Modifier.offset(y = PostRowServiceControlYOffset).size(28.dp).clickable {
                            fm.corus.android.domain.MusicServiceLinkOut.openQobuz(postCardContext, scope, post.track)
                        },
                        contentScale = ContentScale.Fit,
                    )
                } else if (isAudiomack) {
                    // Audiomack mark: full-color, no theme switch, natural aspect.
                    // Its tap links out (never streams) — bypasses onSpotifyTap.
                    AudiomackLogo(
                        height = 24.dp,
                        modifier = Modifier
                            .offset(y = PostRowServiceControlYOffset)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = openAudiomack,
                            )
                            .semantics { contentDescription = cd },
                    )
                } else if (isBandcamp) {
                    BandcampLogo(
                        size = 24.dp,
                        modifier = Modifier
                            .offset(y = PostRowServiceControlYOffset)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = openBandcamp,
                            )
                            .semantics { contentDescription = cd },
                    )
                } else if (isTidal || isDeezer) {
                    // TIDAL/Deezer exclusives lock to their own brand glyph (same
                    // drawables the preferred-service badge uses). Their tap links
                    // out (never streams) — bypasses onSpotifyTap, like Audiomack.
                    Image(
                        painter = painterResource(
                            fm.corus.android.domain.MusicServiceLinkOut.logoRes(
                                if (isTidal) fm.corus.android.data.model.MusicService.TIDAL
                                else fm.corus.android.data.model.MusicService.DEEZER
                            )
                        ),
                        contentDescription = cd,
                        modifier = Modifier
                            .offset(y = PostRowServiceControlYOffset)
                            .size(28.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = if (isTidal) openTidal else openDeezer,
                            ),
                        contentScale = ContentScale.Fit,
                    )
                } else if (musicService == fm.corus.android.data.model.MusicService.QOBUZ && !isSoundCloud) {
                    Image(
                        painter = painterResource(fm.corus.android.domain.MusicServiceLinkOut.logoRes(
                            if (isAppleMusic) fm.corus.android.data.model.MusicService.APPLE_MUSIC else fm.corus.android.data.model.MusicService.SPOTIFY)),
                        contentDescription = if (isAppleMusic) "Open in Apple Music" else "Open in Spotify",
                        modifier = Modifier.offset(y = PostRowServiceControlYOffset).size(28.dp).clickable {
                            val original = if (isAppleMusic) post.track.appleMusicURL else post.track.spotifyWebURL
                            original?.let { url -> runCatching { postCardContext.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } }
                        },
                        contentScale = ContentScale.Fit,
                    )
                } else if (isSoundCloud) {
                    SoundCloudAdaptiveLogo(
                        modifier = tapModifier.semantics { contentDescription = cd },
                        size = 28.dp,
                    )
                } else {
                    // Glyph reflects the service the tap opens. Default is the
                    // viewer's preference; fall back to the source only when the
                    // backend CONFIRMED the track isn't on Apple Music ("") OR
                    // when its Apple id lives in a storefront the viewer can't
                    // open (foreign-catalog-only, e.g. a Brazil-only release for
                    // a US listener). null = unknown -> keep the preference.
                    // Apple-source posts keep Spotify until notOnSpotify.
                    // Mirrors iOS / web.
                    val hasAppleMusicEquivalent = when {
                        isAppleMusic -> true
                        post.track.appleMusicId == "" -> false
                        post.track.appleMusicId == null -> true
                        else -> post.track.appleMusicReachable(
                            from = fm.corus.android.domain.MusicServiceLinkOut.deviceStorefront(),
                        )
                    }
                    val displayedService = when {
                        musicService == fm.corus.android.data.model.MusicService.QOBUZ ->
                            if (isAppleMusic) fm.corus.android.data.model.MusicService.APPLE_MUSIC else fm.corus.android.data.model.MusicService.SPOTIFY
                        isAppleMusic && musicService == fm.corus.android.data.model.MusicService.SPOTIFY ->
                            fm.corus.android.domain.SongPlayRouting.displayedLinkOutService(
                                post.track.source,
                                musicService,
                                knownNotOnSpotify = post.track.notOnSpotify,
                            )
                        musicService == fm.corus.android.data.model.MusicService.APPLE_MUSIC && !hasAppleMusicEquivalent ->
                            fm.corus.android.data.model.MusicService.SPOTIFY
                        else -> musicService
                    }
                    Image(
                        painter = painterResource(fm.corus.android.domain.MusicServiceLinkOut.logoRes(displayedService)),
                        contentDescription = cd,
                        modifier = tapModifier,
                        contentScale = ContentScale.Fit,
                    )
                }
                }
            }
        }

        // 4. ENGAGEMENT ROW — naturally sized buttons matching iOS HStack(spacing: .lg)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CorusSpacing.lg)
                .padding(vertical = CorusSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.lg),
        ) {
            // Like button
            val likeInteraction = remember { MutableInteractionSource() }
            // A gift-capable post: parse the shared Gift animation file now (background
            // thread) so the picker opens without building it on the main thread.
            val giftWarmContext = androidx.compose.ui.platform.LocalContext.current
            LaunchedEffect(onLikeLongPress != null) {
                if (onLikeLongPress != null) fm.corus.android.ui.screens.notifications.GiftRiveFile.get(giftWarmContext)
            }
            // Match iOS's 0.38s hold (PostCard.swift LongPressGesture) instead of the
            // device's touch-and-hold setting, which is 500ms+ on some phones.
            CompositionLocalProvider(LocalViewConfiguration provides giftHoldViewConfiguration(LocalViewConfiguration.current)) {
            Row(
                modifier = if (onLikeLongPress != null) {
                    Modifier.combinedClickable(
                        interactionSource = likeInteraction,
                        indication = null,
                        onClick = onLikeTap,
                        onLongClickLabel = stringResource(fm.corus.android.localization.CorusStrings.gift_send_action),
                        onLongClick = onLikeLongPress,
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = likeInteraction,
                        indication = null,
                        onClick = onLikeTap,
                    )
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CorusSpacing.xs),
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.comment_like_action),
                    modifier = Modifier.size(22.dp),
                    tint = if (isLiked) CorusColors.Like else CorusColors.Text,
                )
                if (likeCount > 0) {
                    Text(
                        text = likeCount.toString(),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Text,
                    )
                }
            }
            }

            // Comment button
            Row(
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onCommentTap,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CorusSpacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Outlined.ChatBubbleOutline,
                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.post_card_cd_comment),
                    modifier = Modifier.size(20.dp),
                    tint = CorusColors.Text,
                )
                if (commentCount > 0) {
                    Text(
                        text = commentCount.toString(),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Text,
                    )
                }
            }

            // Repost button — tap composes a repost; when wired, press-and-hold
            // opens the "who reposted" list (see onRepostLongPress).
            val repostInteraction = remember { MutableInteractionSource() }
            Row(
                modifier = if (onRepostLongPress != null) {
                    Modifier.combinedClickable(
                        interactionSource = repostInteraction,
                        indication = null,
                        onClick = onRepostTap,
                        onLongClick = onRepostLongPress,
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = repostInteraction,
                        indication = null,
                        onClick = onRepostTap,
                    )
                },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CorusSpacing.xs),
            ) {
                Icon(
                    imageVector = Icons.Filled.Repeat,
                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.compose_repost),
                    modifier = Modifier.size(20.dp),
                    tint = CorusColors.Text,
                )
                if (repostCount > 0) {
                    Text(
                        text = repostCount.toString(),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Text,
                    )
                }
            }

            // Share button
            Icon(
                imageVector = Icons.Filled.Send,
                contentDescription = stringResource(fm.corus.android.localization.CorusStrings.concert_share),
                modifier = Modifier
                    .size(20.dp)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onShareTap,
                    ),
                tint = CorusColors.Text,
            )

            // Track post count — only show when 2+ people posted the same song/film
            if (trackPostCount > 1) {
                Row(
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSongCountTap,
                    ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(CorusSpacing.xs),
                ) {
                    VennDiagramIcon(
                        size = 23.dp,
                        color = CorusColors.Text,
                    )
                    Text(
                        text = trackPostCount.toString(),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Text,
                    )
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            // Save button. Floor the count to 1 while optimistically saved so a
            // just-saved post never shows 0 before the server trigger commits.
            // Gated by the save_count_enabled flag — 0 (hidden) when off.
            val displaySaveCount = when {
                !saveCountEnabled -> 0
                isSaved -> maxOf(saveCount, 1)
                else -> saveCount
            }
            Row(
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onSaveTap,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CorusSpacing.xs),
            ) {
                // Count sits to the LEFT of the right-anchored bookmark so it
                // reads inward instead of off the row's trailing edge.
                if (displaySaveCount > 0) {
                    Text(
                        text = displaySaveCount.toString(),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Text,
                    )
                }
                Icon(
                    imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.save_post),
                    modifier = Modifier.size(20.dp),
                    tint = CorusColors.Text,
                )
            }
        }

        if (showGifts && displayedGiftCount > 0) {
            PostGiftRow(post.id, displayedGiftCount, displayedRecentGifts, recipientId = post.user.id, onSenderTap = onGiftSenderTap)
        }

        // 5. LIKED BY
        LikedBySection(
            likers = visibleLikers,
            likeCount = likeCount,
            onLikesTap = onLikesTap,
            onLikerTap = onLikerTap,
            currentUser = currentUser,
            isLiked = isLiked,
        )

        // 6. CAPTION or VOICE NOTE
        if (!post.voiceNoteURL.isNullOrBlank()) {
            VoiceNotePlayerView(
                voiceNoteURL = post.voiceNoteURL!!,
                username = displayUser.username,
                onUsernameTap = onUserTap,
                onPlaybackStarted = onVoiceNotePlayed,
                modifier = Modifier
                    .padding(horizontal = CorusSpacing.lg)
                    .padding(bottom = CorusSpacing.xs),
            )
        } else if (!post.caption.isNullOrBlank()) {
            // Drop the caption cap from 3 → 2 lines when a comment preview will
            // render, so the preview is never squeezed out by a long caption.
            val willShowCommentPreview = !hideComments && visiblePreviewComments.isNotEmpty()
            val captionMaxLines = if (willShowCommentPreview) 2 else 3
            ExpandableCaptionText(
                username = displayUser.username,
                caption = post.caption,
                maxCollapsedLines = captionMaxLines,
                onMentionTap = { onMentionTap(it) },
                onHashtagTap = { onHashtagTap(it) },
                onUsernameTap = onUserTap,
                onCommentTap = onCommentTap,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CorusSpacing.lg)
                    .padding(bottom = CorusSpacing.xs),
            )
        }

        // 7. COMMENT PREVIEW — tap username → profile, tap elsewhere → open comments sheet
        // Match iOS: show up to 3 when no caption, fewer when caption is present
        val hasCaption = !post.caption.isNullOrBlank()
        val maxVisibleComments = if (hasCaption) 2 else minOf(3, visiblePreviewComments.size)
        if (!hideComments && visiblePreviewComments.isNotEmpty() && maxVisibleComments > 0) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onCommentTap,
                    )
                    .padding(horizontal = CorusSpacing.lg)
                    .padding(bottom = CorusSpacing.xs),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                visiblePreviewComments.take(maxVisibleComments).forEach { comment ->
                    val commentText = remember(comment.user.id, comment.user.username, comment.text) {
                        buildAnnotatedString {
                            pushStringAnnotation(tag = "commentUser", annotation = comment.user.id)
                            withStyle(
                                SpanStyle(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                )
                            ) {
                                append(comment.user.username)
                            }
                            pop()
                            append(" ")
                            val bodyStyle = SpanStyle(
                                fontWeight = FontWeight.Normal,
                                fontSize = 15.sp,
                            )
                            append(
                                buildMentionAnnotatedString(
                                    text = comment.text,
                                    baseStyle = bodyStyle,
                                )
                            )
                        }
                    }
                    androidx.compose.foundation.text.ClickableText(
                        text = commentText,
                        style = CorusFont.body.copy(color = CorusColors.Text),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        onClick = { offset ->
                            commentText.getStringAnnotations(
                                tag = "commentUser",
                                start = offset,
                                end = offset,
                            ).firstOrNull()?.let {
                                onCommentUserTap(comment.user)
                                return@ClickableText
                            }
                            commentText.getStringAnnotations(
                                tag = "mention",
                                start = offset,
                                end = offset,
                            ).firstOrNull()?.let {
                                onMentionTap(it.item)
                                return@ClickableText
                            }
                            commentText.getStringAnnotations(
                                tag = "hashtag",
                                start = offset,
                                end = offset,
                            ).firstOrNull()?.let {
                                onHashtagTap(it.item)
                                return@ClickableText
                            }
                            onCommentTap()
                        },
                    )
                }
            }
        }

        // 8. TIMESTAMP
        val timestampContext = LocalContext.current
        Text(
            text = fm.corus.android.ui.util.DateUtils.relativeTimeLong(timestampContext, post.timestamp),
            style = CorusFont.caption, // Normal 12sp
            color = CorusColors.Secondary,
            modifier = Modifier
                .padding(horizontal = CorusSpacing.lg)
                .padding(bottom = CorusSpacing.sm),
        )
    }
}

/**
 * Renders [primary] if its natural (intrinsic) width fits the available width,
 * otherwise [fallback]. A lightweight Compose analog of SwiftUI's `ViewThatFits`,
 * used so the post header can drop the inline Follow pill when the full username
 * + badges leave no room — without truncating the username for the pill's sake.
 *
 * `maxIntrinsicWidth` measures the natural content width ignoring greedy
 * `Spacer(weight)`s, so the decision is driven by the real username + badge +
 * pill widths. The chosen variant is then measured with the real constraints.
 */
@Composable
private fun RowThatFits(
    modifier: Modifier = Modifier,
    primary: @Composable () -> Unit,
    fallback: @Composable () -> Unit,
) {
    SubcomposeLayout(modifier) { constraints ->
        val naturalWidth = subcompose("measure", primary)
            .firstOrNull()
            ?.maxIntrinsicWidth(constraints.maxHeight)
            ?: 0
        val fits = naturalWidth <= constraints.maxWidth
        val placeable = subcompose(if (fits) "primary" else "fallback") {
            if (fits) primary() else fallback()
        }.first().measure(constraints)
        layout(placeable.width, placeable.height) {
            placeable.place(0, 0)
        }
    }
}

/**
 * Inline blue "Follow" pill shown on Trending-feed posts, left of the "..."
 * button. On tap it haptic-confirms, pops to a "✓ Following" state, holds
 * briefly, then fades itself out (calling [onAnimationEnd] so the parent can
 * drop it). Mirrors the iOS PostCard inline-follow pill exactly.
 */
@Composable
private fun InlineFollowPill(
    onTap: () -> Unit,
    onAnimationEnd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticManager.current
    val scope = rememberCoroutineScope()
    var confirmed by remember { mutableStateOf(false) }
    var enabled by remember { mutableStateOf(true) }
    val alpha = remember { Animatable(1f) }
    val scale = remember { Animatable(1f) }

    Row(
        modifier = modifier
            .graphicsLayer {
                this.alpha = alpha.value
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(CircleShape)
            .background(CorusColors.Accent)
            .clickable(
                enabled = enabled,
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
            ) {
                enabled = false
                haptics.impact(HapticManager.ImpactStyle.LIGHT)
                onTap()
                scope.launch {
                    confirmed = true
                    // Little spring-like pop into the confirmed state.
                    scale.animateTo(1.10f, tween(130, easing = EaseInOut))
                    scale.animateTo(1f, tween(130, easing = EaseInOut))
                    // Hold so "Following" reads, then fade away.
                    kotlinx.coroutines.delay(720)
                    alpha.animateTo(0f, tween(450))
                    onAnimationEnd()
                }
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        Icon(
            imageVector = if (confirmed) Icons.Filled.Check else Icons.Filled.Add,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(12.dp),
        )
        Text(
            text = stringResource(
                if (confirmed) fm.corus.android.localization.CorusStrings.following_status else fm.corus.android.localization.CorusStrings.follow_action
            ),
            style = CorusFont.caption.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
        )
    }
}

/** Per-post full-song play/pause beside the service badge. Dark: 26dp icon;
 *  light: soft 28dp disc + inner glyph. */
@Composable
internal fun InAppFullSongButton(
    isPlaying: Boolean,
    isLoading: Boolean,
    modifier: Modifier = Modifier,
) {
    val isDark = LocalCorusPalette.current.text == Color(0xFFF5F5F7)
    val controlSize = if (isDark) 26.dp else 28.dp
    Box(
        modifier = modifier.size(controlSize),
        contentAlignment = Alignment.Center,
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(if (isDark) 18.dp else 20.dp),
                strokeWidth = 2.dp,
                color = if (isDark) CorusColors.Secondary else CorusColors.MediaControlForeground,
            )
        } else if (isDark) {
            Icon(
                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = null,
                tint = CorusColors.Secondary,
                modifier = Modifier.size(controlSize),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(controlSize)
                    .clip(CircleShape)
                    .background(CorusColors.MediaControlBackground),
                contentAlignment = Alignment.Center,
            ) {
                if (isPlaying) {
                    Icon(
                        imageVector = Icons.Filled.Pause,
                        contentDescription = null,
                        tint = CorusColors.MediaControlForeground,
                        modifier = Modifier.size(12.dp),
                    )
                } else {
                    Icon(
                        painter = painterResource(R.drawable.ic_in_app_play_fill),
                        contentDescription = null,
                        tint = CorusColors.MediaControlForeground,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

/**
 * Builds the [PostCard] `onSubtitleTap` for a post. Movie posts route to the
 * director page via `directorIds[0]` (plain text when there's no id yet).
 *
 * Track posts route to the artist page and reuse [onGoToArtistTap] verbatim, so
 * the tappable artist name behaves exactly like the "…" menu's Go to Artist row:
 * the name is tappable for any Spotify/Apple track (SoundCloud/TIDAL/Deezer stay
 * plain), fast-pathing an existing `artistIds[0]` and otherwise resolving the id
 * on tap behind [onResolvingChange]'s HUD, with [onArtistNotFound] on a miss.
 * That closes the window right after an Apple-Music-search post is created, where
 * `artistIds` is still empty pending the backend backfill. Returns null (plain
 * text) when the corresponding nav callback is null (flag off).
 */
fun postSubtitleTap(
    context: Context,
    post: CymbalPost,
    onNavigateToArtist: ((fm.corus.android.ui.navigation.ArtistPageRoute) -> Unit)?,
    onNavigateToDirector: ((fm.corus.android.ui.navigation.DirectorPageRoute) -> Unit)?,
    scope: CoroutineScope,
    resolveArtistId: suspend (CymbalTrack) -> String?,
    onArtistNotFound: () -> Unit,
    onResolvingChange: (Boolean) -> Unit = {},
): (() -> Unit)? {
    if (post.isMovie) {
        val navigate = onNavigateToDirector ?: return null
        val directorId = post.directorIds.firstOrNull() ?: return null
        val name = fm.corus.android.data.model.primaryNameHint(
            post.directorName ?: "",
            post.directorIds.size,
        )
        return {
            navigate(
                fm.corus.android.ui.navigation.DirectorPageRoute(
                    directorId = directorId,
                    name = name.ifEmpty { null },
                )
            )
        }
    }
    return onGoToArtistTap(
        context = context,
        post = post,
        onNavigateToArtist = onNavigateToArtist,
        scope = scope,
        resolveArtistId = resolveArtistId,
        onArtistNotFound = onArtistNotFound,
        onResolvingChange = onResolvingChange,
    )
}


internal fun giftHoldViewConfiguration(base: ViewConfiguration): ViewConfiguration =
    object : ViewConfiguration by base {
        override val longPressTimeoutMillis: Long get() = 380L
    }
