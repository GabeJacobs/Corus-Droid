package fm.corus.android.ui.screens.destination

import android.app.Activity
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import com.valentinilk.shimmer.shimmer
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.flow.first
import fm.corus.android.R
import fm.corus.android.data.model.AlbumSummary
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.data.model.MusicVideo
import fm.corus.android.data.model.ArtistTourDate
import fm.corus.android.domain.CatalogPlaybackOrigin
import fm.corus.android.domain.SongSaveOrigin
import fm.corus.android.domain.toQueuedTrack
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.icons.filled.MoreVert
import fm.corus.android.ui.components.rememberCreatorTracking
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import fm.corus.android.ui.components.CorusModalBottomSheet
import fm.corus.android.ui.components.rememberGuardedSheetState
import fm.corus.android.ui.components.CorusHeaderIconButton
import fm.corus.android.ui.components.contentHazeSource
import fm.corus.android.ui.components.ExpandedPhoto
import fm.corus.android.ui.components.ImmersiveBarHeight
import fm.corus.android.ui.components.ImmersiveCollapsingBar
import fm.corus.android.ui.components.ImmersiveCoverBackdrop
import fm.corus.android.ui.components.ImmersiveExtendUnderStatusBar
import fm.corus.android.ui.components.ImmersiveStatusBarIcons
import fm.corus.android.ui.components.currentStatusBarTopPx
import fm.corus.android.ui.components.easedScrimStops
import fm.corus.android.ui.components.extendIntoStatusBar
import fm.corus.android.ui.components.immersiveCollapseProgress
import fm.corus.android.ui.components.ShareArtistSubject
import fm.corus.android.ui.components.ShareMediaSheet
import fm.corus.android.ui.components.ShareMediaSubject
import fm.corus.android.ui.components.ToastManager
import fm.corus.android.ui.theme.CorusSystemBars
import fm.corus.android.ui.components.SkeletonAlbumGridCell
import fm.corus.android.ui.components.SkeletonSongRow
import fm.corus.android.ui.components.SkeletonUserRow
import fm.corus.android.ui.navigation.AlbumPageRoute
import fm.corus.android.ui.navigation.SongDetailRoute
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import fm.corus.android.ui.theme.CorusSpacing
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Localized "{Album|Single|Compilation} · {year}" caption for a rail cover. */
@Composable
internal fun albumKindCaption(album: AlbumSummary): String {
    val kind = stringResource(
        when (album.albumType) {
            "single" -> fm.corus.android.localization.CorusStrings.parity_dd1186892a2f
            "compilation" -> fm.corus.android.localization.CorusStrings.parity_aad755de4295
            else -> fm.corus.android.localization.CorusStrings.share_album_word
        }
    )
    return listOfNotNull(kind, album.year?.toString()).joinToString(" · ")
}

/** Flattened LazyColumn index of the `pos`-th Popular row, mirroring the leading
 *  item() blocks the screen emits before the tracklist: hero, optional "on
 *  Corus" badge, optional "Shared by" row, then the "Popular" section header.
 *  ("Your posts" now renders BELOW Popular, so it isn't counted.) Both the
 *  origin scroll and the in-place scroll use this — keep it in sync with the
 *  LazyColumn layout below. */
private fun artistPopularItemIndex(
    hasCorusUser: Boolean,
    uniquePosterCount: Int,
    pos: Int,
): Int {
    var offset = 1 // hero item
    if (hasCorusUser) offset += 1
    if (uniquePosterCount > 0) offset += 1 // "Shared by" row
    offset += 1 // "Popular" section header
    return offset + pos
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArtistPageScreen(
    artistId: String,
    nameHint: String? = null,
    imageUrlHint: String? = null,
    saveOrigin: SongSaveOrigin? = null,
    /** Mini-player "return to origin": scroll the Popular list to this catalog
     *  track id once loaded, expanding the list if it sits below the fold. */
    scrollToTrackId: String? = null,
    /** Mini-player tap while THIS page is already visible: scroll to this track
     *  in place (no re-push). Delivered via the entry's saved state; fires each
     *  tap. Cleared through [onInPlaceScrollConsumed] once handled. */
    inPlaceScrollTrackId: String? = null,
    onInPlaceScrollConsumed: () -> Unit = {},
    viewModel: ArtistPageViewModel = hiltViewModel(),
    onBack: () -> Unit = {},
    onNavigateToUser: (String) -> Unit = {},
    onNavigateToPost: (String) -> Unit = {},
    onNavigateToSong: (SongDetailRoute) -> Unit = {},
    onNavigateToAlbum: (AlbumPageRoute) -> Unit = {},
    onNavigateToConcert: (String) -> Unit = {},
    onSeeAllPosts: () -> Unit = {},
    onSeeAllDiscography: () -> Unit = {},
    onSeeAllVideos: () -> Unit = {},
    onShowPhoto: (ExpandedPhoto) -> Unit = {},
) {
    val discoveryRevision by viewModel.discoveryConfigRevision.collectAsState()
    val trackingEnabled = remember(discoveryRevision) { viewModel.creatorTrackingEnabled }
    val detail by viewModel.detail.collectAsState()
    val isCatalogLoading by viewModel.isCatalogLoading.collectAsState()
    val catalogError by viewModel.catalogError.collectAsState()
    val posts by viewModel.posts.collectAsState()
    val viewerPosts by viewModel.viewerPosts.collectAsState()
    val posters by viewModel.posters.collectAsState()
    val uniquePosterCount by viewModel.uniquePosterCount.collectAsState()
    val isPostsLoading by viewModel.isPostsLoading.collectAsState()
    val postsError by viewModel.postsError.collectAsState()
    val tourDates by viewModel.tourDates.collectAsState()
    val isTourDatesLoading by viewModel.isTourDatesLoading.collectAsState()
    val recentShareContacts by viewModel.recentShareContacts.collectAsState()
    val shareSearchResults by viewModel.shareSearchResults.collectAsState()
    val isShareSearching by viewModel.isShareSearching.collectAsState()
    val isLoadingShareContacts by viewModel.isLoadingShareContacts.collectAsState()
    val context = LocalContext.current
    var showShareSheet by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    val tracking = rememberCreatorTracking("artist", detail?.id ?: artistId, detail?.name ?: nameHint.orEmpty(), trackingEnabled)
    val showTrackingAction = trackingEnabled && tracking.available

    // Popular shows 6 by default (keeps the social sections high); Show more
    // reveals the full top-10 the payload already carries.
    var showAllPopular by remember { mutableStateOf(false) }
    // The music-video card the user tapped — its full video plays inline.
    var activeVideo by remember { mutableStateOf<MusicVideo?>(null) }
    var showAllTourDates by remember { mutableStateOf(false) }

    val artistName = detail?.name?.takeIf { it.isNotBlank() } ?: nameHint
    // Keep the portrait tapped in search when a different catalog image arrives.
    val heroImage = imageUrlHint?.takeIf { it.isNotBlank() } ?: detail?.imageUrl
    val matchedVideos = detail?.musicVideos?.filter { it.youtubeId != null } ?: emptyList()

    val listState = rememberLazyListState()
    // Estimated catalog-row height (px), for centering the return-to-origin
    // scroll in the viewport instead of pinning the row to the top.
    val catalogRowHeightPx = with(LocalDensity.current) { 64.dp.toPx() }.toInt()
    // Marks tracks played from this page so the mini-player returns here.
    val artistOrigin = CatalogPlaybackOrigin.Artist(
        id = artistId,
        name = artistName,
        imageUrl = heroImage,
    )

    LaunchedEffect(artistId) {
        viewModel.analyticsService.logArtistPageViewed(artistId)
        viewModel.loadCatalog(artistId, nameHint)
        viewModel.loadPosts(artistId, nameHint)
    }

    // Mini-player "return to origin": once the catalog AND social sections have
    // settled (so the header item count is stable), scroll the Popular list to
    // the song the mini-player handed us — expanding it first if the track sits
    // below the collapsed 6-row fold. Runs once. The target index mirrors the
    // LazyColumn's leading item() blocks below; keep the two in sync.
    var didScrollToOrigin by remember { mutableStateOf(false) }
    LaunchedEffect(scrollToTrackId, detail, isPostsLoading) {
        if (didScrollToOrigin) return@LaunchedEffect
        val target = scrollToTrackId ?: return@LaunchedEffect
        val loaded = detail ?: return@LaunchedEffect
        // Wait for the social fetch so the "Shared by" row has taken its final
        // count — otherwise the offset shifts under us. ("Your posts" now sits
        // BELOW Popular, so it no longer affects this offset.)
        if (isPostsLoading) return@LaunchedEffect
        val pos = loaded.topTracks.indexOfFirst { it.id == target }
        if (pos < 0) return@LaunchedEffect
        didScrollToOrigin = true
        if (pos >= 6) showAllPopular = true
        val targetIndex = artistPopularItemIndex(loaded.corusUser != null, uniquePosterCount, pos)
        // Wait until the (possibly just-expanded) list actually contains the row.
        snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > targetIndex }
        listState.animateScrollToItemCentered(targetIndex, catalogRowHeightPx)
    }

    // Mini-player tap while this artist page is already visible: scroll to the
    // requested track in place (no re-push). The page is already settled, so no
    // isPostsLoading gate — just expand if the track is below the fold, then
    // center it. Fires per tap; clears the saved-state signal when handled.
    LaunchedEffect(inPlaceScrollTrackId) {
        val target = inPlaceScrollTrackId ?: return@LaunchedEffect
        val loaded = detail
        val pos = loaded?.topTracks?.indexOfFirst { it.id == target } ?: -1
        if (loaded == null || pos < 0) { onInPlaceScrollConsumed(); return@LaunchedEffect }
        if (pos >= 6) showAllPopular = true
        val targetIndex = artistPopularItemIndex(loaded.corusUser != null, uniquePosterCount, pos)
        snapshotFlow { listState.layoutInfo.totalItemsCount }.first { it > targetIndex }
        listState.animateScrollToItemCentered(targetIndex, catalogRowHeightPx)
        onInPlaceScrollConsumed()
    }

    // Immersive header (prototype, flag-gated): a full-bleed hero with a frosted
    // floating bar that collapses on scroll. Use it whenever we have — or might
    // still be about to get — a hero image: an image is present, OR the catalog is
    // still loading (one may arrive). Gating the loading case in too keeps the
    // skeleton the same full-bleed shape as the loaded hero, so nothing changes
    // shape when the image lands. A resolved imageless artist (detail loaded, no
    // image) drops back to the standard solid TopAppBar + compact header below.
    val immersive = viewModel.immersiveArtistHeaderEnabled &&
        (heroImage != null || (detail == null && isCatalogLoading))
    val hazeState = remember { HazeState() }
    // Collapse progress: 0 while the hero fills the top (bar transparent over the
    // art), 1 once the hero has scrolled up under the bar (bar frosted, name shown).
    // Driven straight off the list scroll so it tracks the finger.
    val heroCollapseDistancePx = with(LocalDensity.current) {
        (ArtistImmersiveHeroHeight - ImmersiveBarHeight).toPx()
    }
    val collapseProgress by remember {
        derivedStateOf {
            immersiveCollapseProgress(
                firstVisibleItemIndex = listState.firstVisibleItemIndex,
                firstVisibleItemScrollOffset = listState.firstVisibleItemScrollOffset,
                collapseDistancePx = heroCollapseDistancePx,
            )
        }
    }

    // Blend the status bar too: let the hero + frosted bar draw up under the status
    // strip (X / Spotify style). Contained to this screen — the shared tab scaffold
    // has already consumed the Compose status-bar inset, so we read the real height
    // straight from the window and grow the screen up by it via [extendIntoStatusBar]
    // rather than changing that shared container. Flip [ImmersiveExtendUnderStatusBar]
    // off to keep the immersive header but stop at the status strip.
    val statusBarTopPx = currentStatusBarTopPx()
    val extendUnderStatusBar = immersive && ImmersiveExtendUnderStatusBar && statusBarTopPx > 0
    val statusBarPadding = if (extendUnderStatusBar) {
        with(LocalDensity.current) { statusBarTopPx.toDp() }
    } else {
        0.dp
    }
    // White status-bar icons over the hero, theme default once collapsed (restored
    // on leave). Only when actually blending the status bar.
    if (extendUnderStatusBar) {
        ImmersiveStatusBarIcons(collapseProgress)
    }

    Scaffold(
        modifier = if (extendUnderStatusBar) {
            Modifier.extendIntoStatusBar(statusBarTopPx)
        } else {
            Modifier
        },
        topBar = {
            // In immersive mode the floating bar (below) draws over the hero, so the
            // Scaffold contributes no top bar and the list runs to the content top.
            if (!immersive) {
                TopAppBar(
                    title = {},
                    navigationIcon = {
                        CorusHeaderIconButton(
                            onClick = onBack,
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.common_back),
                        )
                    },
                    actions = {
                        if (viewModel.entityShareEnabled || showTrackingAction) {
                            Box {
                                CorusHeaderIconButton(
                                    onClick = { showMenu = true },
                                    imageVector = Icons.Filled.MoreVert,
                                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.feed_cd_more_options),
                                )
                                DropdownMenu(
                                    expanded = showMenu,
                                    onDismissRequest = { showMenu = false },
                                    containerColor = CorusColors.CardBackground,
                                ) {
                                if (showTrackingAction) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(if (tracking.tracked) R.string.corus_discovery_untrack_artist else R.string.corus_discovery_track_artist), style = CorusFont.body) },
                                        enabled = !tracking.busy,
                                        onClick = { showMenu = false; tracking.toggle() },
                                    )
                                }
                                    if (viewModel.entityShareEnabled) {
                                        DropdownMenuItem(
                                            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.concert_share), style = CorusFont.body) },
                                            onClick = {
                                                showMenu = false
                                                showShareSheet = true
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = CorusColors.Background),
                    windowInsets = WindowInsets(0, 0, 0, 0),
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
        if (immersive && heroImage != null) {
            ImmersiveCoverBackdrop(
                artUrl = heroImage,
                height = ArtistImmersiveHeroHeight + statusBarPadding,
                listState = listState,
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(if (immersive) Modifier.hazeSource(hazeState) else Modifier)
                .contentHazeSource(),
            contentPadding = PaddingValues(bottom = CorusSpacing.xxxl + CorusSpacing.xxxl),
        ) {
            // ── Hero: framed 5:3 photo card with the name on a bottom scrim, sitting
            // on the blurred cover backdrop — matches the iOS artist page + the
            // song/album/director pages (every destination page reads as framed art
            // over a blurred surround). Imageless artists (mostly featured-credit
            // entities) get a compact name header instead. May upgrade to the full
            // hero if the catalog fetch surfaces an image the nav hint lacked. ──
            item {
                if (heroImage != null && immersive) {
                    Column {
                        Spacer(
                            modifier = Modifier.height(
                                statusBarPadding + ImmersiveBarHeight + CorusSpacing.md
                            )
                        )
                        ArtistHeroCard(
                            heroImage = heroImage,
                            artistName = artistName,
                            artistLabel = stringResource(fm.corus.android.localization.CorusStrings.profile_artist_fallback),
                            onTap = { onShowPhoto(ExpandedPhoto(heroImage, artistName)) },
                        )
                    }
                } else if (immersive) {
                    // Flag on, image not here yet — a framed 5:3 skeleton matching the
                    // hero card (below the bar), so the shape holds when the image lands.
                    Column {
                        Spacer(
                            modifier = Modifier.height(
                                statusBarPadding + ImmersiveBarHeight + CorusSpacing.md
                            )
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = CorusSpacing.lg)
                                .aspectRatio(5f / 3f)
                                .clip(RoundedCornerShape(CorusSpacing.cornerRadiusLarge))
                                .shimmer()
                                .background(CorusColors.Skeleton),
                        )
                    }
                } else if (heroImage != null) {
                    ArtistHeroCard(
                        heroImage = heroImage,
                        artistName = artistName,
                        artistLabel = stringResource(fm.corus.android.localization.CorusStrings.profile_artist_fallback),
                        onTap = { onShowPhoto(ExpandedPhoto(heroImage, artistName)) },
                    )
                } else if (detail == null && isCatalogLoading) {
                    // Still loading and the nav hint carried no image (e.g.
                    // tapped from a post, which passes only a name — search
                    // passes the artist image, so it hits the branch above).
                    // Reserve the full 5:3 hero footprint so a loaded image
                    // fills it WITHOUT a layout shift; most artists have one.
                    // Only a genuinely imageless artist (detail resolved, no
                    // image) falls through to the compact header.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CorusSpacing.lg)
                            .aspectRatio(5f / 3f)
                            .clip(RoundedCornerShape(CorusSpacing.cornerRadiusLarge))
                            .background(CorusColors.CardBackground),
                    ) {
                        if (artistName != null) {
                            Column(
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .fillMaxWidth()
                                    .background(
                                        Brush.verticalGradient(
                                            *easedScrimStops(
                                                Color.Black, 0f, 1f, 0f, 0.75f,
                                            ).toTypedArray(),
                                        ),
                                    )
                                    .padding(CorusSpacing.lg)
                                    .padding(top = CorusSpacing.xxl),
                            ) {
                                Text(
                                    text = artistName,
                                    style = CorusFont.songTitleLarge,
                                    color = Color.White,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(modifier = Modifier.height(CorusSpacing.xxs))
                                Text(
                                    text = stringResource(fm.corus.android.localization.CorusStrings.profile_artist_fallback),
                                    style = CorusFont.captionMedium,
                                    color = Color.White.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }
                } else if (artistName != null || catalogError) {
                    // Mirrors the search artist row's mic-in-circle placeholder.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CorusSpacing.lg),
                        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(CorusColors.CardBackground),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = null,
                                tint = CorusColors.Tertiary,
                                modifier = Modifier.size(28.dp),
                            )
                        }
                        Column(
                            verticalArrangement = Arrangement.spacedBy(CorusSpacing.xxs),
                        ) {
                            Text(
                                text = artistName
                                    ?: stringResource(fm.corus.android.localization.CorusStrings.profile_artist_fallback),
                                style = CorusFont.songTitleLarge,
                                color = CorusColors.Text,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = stringResource(fm.corus.android.localization.CorusStrings.profile_artist_fallback),
                                style = CorusFont.captionMedium,
                                color = CorusColors.Secondary,
                            )
                        }
                    }
                } else {
                    // Still loading with no name hint: hold the hero's space.
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CorusSpacing.lg)
                            .aspectRatio(5f / 3f)
                            .clip(RoundedCornerShape(CorusSpacing.cornerRadiusLarge))
                            .background(CorusColors.CardBackground),
                    )
                }
            }

            // ── "{name} is on Corus" badge (only when a Corus user is linked) ──
            detail?.corusUser?.let { corusUser ->
                item {
                    Spacer(modifier = Modifier.height(CorusSpacing.sm))
                    ArtistOnCorusBadge(
                        user = corusUser,
                        onClick = { onNavigateToUser(corusUser.id) },
                    )
                }
            }

            // ── Shared by N people (hidden when 0) ──
            if (uniquePosterCount > 0) {
                item {
                    Spacer(modifier = Modifier.height(CorusSpacing.sm))
                    SharedByPeopleRow(
                        posters = posters,
                        count = uniquePosterCount,
                        onClick = onSeeAllPosts,
                    )
                }
            } else if (isPostsLoading && !postsError) {
                // Reserve the row's space while the social fetch is in flight
                // so content below doesn't shift when the facepile lands.
                item {
                    Spacer(modifier = Modifier.height(CorusSpacing.sm))
                    SkeletonSharedByPeopleRow()
                }
            }

            // ── Catalog (Popular + Discography) ──
            if (isCatalogLoading && detail == null) {
                item {
                    Column {
                        DestinationSectionHeader(stringResource(fm.corus.android.localization.CorusStrings.destination_popular))
                        repeat(4) { SkeletonSongRow() }
                        DestinationSectionHeader(stringResource(fm.corus.android.localization.CorusStrings.parity_19a4b0a062c8))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
                            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                        ) {
                            items(4) {
                                SkeletonAlbumGridCell(
                                    modifier = Modifier
                                        .width(132.dp)
                                        .clip(RoundedCornerShape(CorusSpacing.cornerRadiusMedium)),
                                )
                            }
                        }
                    }
                }
            } else if (catalogError && detail == null) {
                item {
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.destination_catalog_load_error),
                        style = CorusFont.body,
                        color = CorusColors.Secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.lg),
                    )
                }
            } else {
                val allTopTracks = detail?.topTracks ?: emptyList()
                val topTracks = allTopTracks.take(if (showAllPopular) 10 else 6)
                // The visible Popular rows as a queue, so tapping one rolls on
                // through the rest of the list. Built inline (the LazyListScope
                // block is not a @Composable context, so no remember here); it
                // only rebuilds when the screen recomposes, not per playback tick.
                val popularQueue = topTracks.map { it.toQueuedTrack(artistOrigin).copy(saveOrigin = saveOrigin) }
                if (topTracks.isNotEmpty()) {
                    item {
                        DestinationSectionHeader(stringResource(fm.corus.android.localization.CorusStrings.destination_popular))
                    }
                    items(topTracks.size) { index ->
                        val track = topTracks[index]
                        CatalogTrackRow(
                            track = track,
                            nowPlaying = viewModel.nowPlayingManager,
                            queue = popularQueue,
                            origin = artistOrigin,
                            preferFullSongOnPlay = viewModel.preferFullPlaybackOnCatalog(),
                            corusStats = detail?.corusStats?.get(track.id),
                            onRowTap = {
                                viewModel.analyticsService.logPostFromArtistPage(artistId, track.id)
                                // Seed this page's artist id onto Apple-sourced
                                // Popular tracks (empty artistIds) so the song
                                // page's "Go to Artist" always resolves rather
                                // than relying on a by-name lookup that can miss.
                                // Mirrors iOS/web seeding.
                                val seeded = if (track.artistIds.isEmpty()) {
                                    track.copy(artistIds = listOf(artistId))
                                } else {
                                    track
                                }
                                if (saveOrigin != null) viewModel.nowPlayingManager.stageCatalogQueue(popularQueue)
                                onNavigateToSong(seeded.toSongDetailRoute().copy(saveOrigin = saveOrigin?.wireValue))
                            },
                            onPreviewStarted = {
                                viewModel.analyticsService.logArtistSongPreviewed(artistId, track.id)
                            },
                        )
                    }
                    if (allTopTracks.size > 6) {
                        item {
                            Text(
                                text = stringResource(
                                    if (showAllPopular) fm.corus.android.localization.CorusStrings.concert_show_less
                                    else fm.corus.android.localization.CorusStrings.parity_25911d48e023
                                ),
                                style = CorusFont.captionMedium,
                                color = CorusColors.Secondary,
                                modifier = Modifier
                                    .clickable { showAllPopular = !showAllPopular }
                                    .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.xs),
                            )
                        }
                    }
                }

                val albums = detail?.albums ?: emptyList()
                if (albums.isNotEmpty()) {
                    item {
                        DestinationSectionHeader(
                            title = stringResource(fm.corus.android.localization.CorusStrings.parity_19a4b0a062c8),
                            onSeeAll = onSeeAllDiscography,
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg),
                            horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                        ) {
                            items(albums.take(12).size) { index ->
                                val album = albums[index]
                                DiscographyRailCell(
                                    album = album,
                                    onClick = {
                                        onNavigateToAlbum(
                                            AlbumPageRoute(
                                                albumId = album.id,
                                                title = album.title,
                                                artist = artistName,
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

            // ── Your posts (only when the viewer has posted this artist) —
            //    below Popular + Discography to match web (Popular → Discography
            //    → Your posts → Recent). ──
            if (viewerPosts.isNotEmpty()) {
                item {
                    DestinationSectionHeader(stringResource(fm.corus.android.localization.CorusStrings.parity_a1a5b173e056))
                }
                items(viewerPosts.size) { index ->
                    val post = viewerPosts[index]
                    DestinationPostRow(
                        post = post,
                        onUserTap = { onNavigateToUser(post.user.id) },
                        onPostTap = { onNavigateToPost(post.id) },
                    )
                }
            }

            // ── Recent posts ──
            item {
                DestinationSectionHeader(
                    title = stringResource(fm.corus.android.localization.CorusStrings.parity_5690d9243775),
                    // 6 inline + See all when there are more (matches web + iOS).
                    onSeeAll = if (posts.size > ArtistPageViewModel.INLINE_POSTS_CAP) onSeeAllPosts else null,
                )
            }
            if (isPostsLoading) {
                items(4) { index ->
                    SkeletonUserRow()
                    if (index < 3) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp),
                            color = CorusColors.Divider,
                            thickness = 0.5.dp,
                        )
                    }
                }
            } else if (postsError) {
                item {
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.destination_posts_load_error),
                        style = CorusFont.body,
                        color = CorusColors.Secondary,
                        modifier = Modifier.padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                    )
                }
            } else if (posts.isEmpty()) {
                item {
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.destination_no_posts_artist),
                        style = CorusFont.body,
                        color = CorusColors.Secondary,
                        modifier = Modifier.padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                    )
                }
            } else {
                val shownPosts = posts.take(ArtistPageViewModel.INLINE_POSTS_CAP)
                items(shownPosts.size) { index ->
                    val post = shownPosts[index]
                    DestinationPostRow(
                        post = post,
                        onUserTap = { onNavigateToUser(post.user.id) },
                        onPostTap = { onNavigateToPost(post.id) },
                    )
                }
            }

            // ── Concerts — immediately above music videos. ──
            if (!artistId.startsWith("bc:") && isTourDatesLoading) {
                item {
                    DestinationSectionHeader(title = stringResource(fm.corus.android.localization.CorusStrings.concerts_title))
                }
                items(3) {
                    SkeletonTourDateRow()
                }
            } else if (tourDates.isNotEmpty()) {
                item {
                    DestinationSectionHeader(
                        title = stringResource(fm.corus.android.localization.CorusStrings.concerts_title),
                        onSeeAll = if (tourDates.size > 4 && !showAllTourDates) {
                            { viewModel.logConcertsSeeAll(tourDates.size); showAllTourDates = true }
                        } else null,
                    )
                }
                item { LaunchedEffect(tourDates.size) { viewModel.logConcertsSectionImpression(tourDates.size) } }
                val visibleTourDates = if (showAllTourDates) tourDates else tourDates.take(4)
                items(visibleTourDates.size) { index ->
                    ArtistTourDateRow(
                        show = visibleTourDates[index],
                        opensConcertPage = viewModel.concertsEnabled,
                        onClick = {
                            val show = visibleTourDates[index]
                            if (viewModel.concertsEnabled) {
                                viewModel.rememberConcert(show, artistName.orEmpty())
                                onNavigateToConcert(show.id)
                            } else {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(show.url))) }
                            }
                        },
                    )
                    if (index < visibleTourDates.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 76.dp),
                            color = CorusColors.Divider,
                            thickness = 0.5.dp,
                        )
                    }
                }
            }

            item { ArtistMerchSection(artistId, artistName.orEmpty()) }

            // ── Music videos rail — below the social content by design (posts
            //    are the differentiator; videos are the end-of-page delighter). ──
            if (matchedVideos.isNotEmpty()) {
                item {
                    MusicVideoRail(
                        videos = matchedVideos,
                        activeVideo = activeVideo,
                        onPlay = { video ->
                            viewModel.analyticsService.logMusicVideoPlayed(artistId, video.id)
                            activeVideo = video
                        },
                        onClosePlayer = { activeVideo = null },
                        onSeeAll = if (matchedVideos.size > 12) onSeeAllVideos else null,
                    )
                }
            }

            if (artistId.startsWith("bc:")) {
                val extras = detail
                if (extras != null && (extras.shows.isNotEmpty() || extras.merch.isNotEmpty() || extras.sites.isNotEmpty())) {
                    item {
                        BandcampArtistExtras(
                            shows = extras.shows,
                            merch = extras.merch,
                            merchUrl = extras.merchUrl,
                            sites = extras.sites,
                            onOpenUrl = { url ->
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                        )
                    }
                }
            }

            // ── Attribution footer ──
            item {
                val isBandcampArtist = artistId.startsWith("bc:")
                DestinationAttributionFooter(
                    attribution = stringResource(
                        if (isBandcampArtist) fm.corus.android.localization.CorusStrings.destination_bandcamp_attribution
                        else fm.corus.android.localization.CorusStrings.destination_music_attribution,
                    ),
                    onOpenSpotify = if (isBandcampArtist) null else {
                        {
                            val url = "https://open.spotify.com/artist/${Uri.encode(artistId)}"
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    },
                    onOpenBandcamp = detail?.bandcampUrl?.takeIf { it.isNotBlank() }?.let { url ->
                        {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        }
                    },
                )
            }
        }
        if (immersive) {
            ImmersiveCollapsingBar(
                hazeState = hazeState,
                progress = collapseProgress,
                title = artistName,
                onBack = onBack,
                topInset = statusBarPadding,
                actions = { tint ->
                    if (viewModel.entityShareEnabled || showTrackingAction) {
                        Box {
                            CorusHeaderIconButton(
                                onClick = { showMenu = true },
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = stringResource(fm.corus.android.localization.CorusStrings.feed_cd_more_options),
                                tint = tint,
                            )
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false },
                                containerColor = CorusColors.CardBackground,
                            ) {
                                if (showTrackingAction) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(if (tracking.tracked) R.string.corus_discovery_untrack_artist else R.string.corus_discovery_track_artist), style = CorusFont.body) },
                                        enabled = !tracking.busy,
                                        onClick = { showMenu = false; tracking.toggle() },
                                    )
                                }
                                if (viewModel.entityShareEnabled) {
                                    DropdownMenuItem(
                                        text = { Text(stringResource(fm.corus.android.localization.CorusStrings.concert_share), style = CorusFont.body) },
                                        onClick = {
                                            showMenu = false
                                            showShareSheet = true
                                        },
                                    )
                                }
                            }
                        }
                    }
                },
            )
        }
        }
    }

    if (showShareSheet) {
        val shareSheetState = rememberGuardedSheetState(skipPartiallyExpanded = true)
        val sentMsg = stringResource(fm.corus.android.localization.CorusStrings.share_toast_message_sent)
        LaunchedEffect(Unit) { viewModel.loadRecentShareContacts() }
        CorusModalBottomSheet(
            onDismissRequest = { showShareSheet = false },
            sheetState = shareSheetState,
            dragHandle = null,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
            contentWindowInsets = { WindowInsets.systemBars.only(WindowInsetsSides.Bottom) },
        ) {
            CorusSystemBars()
            BackHandler { showShareSheet = false }
            ShareMediaSheet(
                subject = ShareMediaSubject.Artist(
                    ShareArtistSubject(
                        id = artistId,
                        name = artistName ?: "Artist",
                        imageUrl = heroImage,
                    )
                ),
                recentContacts = recentShareContacts,
                searchResults = shareSearchResults,
                isSearching = isShareSearching,
                isLoadingContacts = isLoadingShareContacts,
                onSearchQueryChange = { query -> viewModel.searchShareUsers(query) },
                onSendToUser = { recipient, message ->
                    viewModel.sendArtistToUser(recipient.id, artistId, artistName ?: "Artist", heroImage, message)
                    ToastManager.success(sentMsg)
                    showShareSheet = false
                },
                onDismiss = { showShareSheet = false },
                onAnalyticsLog = { method -> viewModel.analyticsService.logArtistShared(artistId, method) },
            )
        }
    }
}

@Composable
private fun ArtistTourDateRow(show: ArtistTourDate, opensConcertPage: Boolean, onClick: () -> Unit) {
    val parsed = remember(show.date) { runCatching { LocalDate.parse(show.date) }.getOrNull() }
    val month = parsed?.format(DateTimeFormatter.ofPattern("MMM", Locale.getDefault()))?.uppercase() ?: ""
    val day = parsed?.dayOfMonth?.toString() ?: ""
    val location = listOf(show.city, show.region).filter { it.isNotBlank() }.joinToString(", ")
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
    ) {
        Column(modifier = Modifier.width(44.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(month, style = CorusFont.captionMedium, color = CorusColors.Accent)
            Text(day, style = CorusFont.stat, color = CorusColors.Text)
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = show.venue.ifBlank { show.name },
                style = CorusFont.bodyMedium,
                color = CorusColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = location.ifBlank { show.name },
                style = CorusFont.caption,
                color = CorusColors.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(
            if (opensConcertPage) Icons.AutoMirrored.Filled.KeyboardArrowRight else Icons.AutoMirrored.Filled.OpenInNew,
            contentDescription = null,
            tint = CorusColors.Secondary,
            modifier = Modifier.size(16.dp),
        )
    }
}

@Composable
private fun SkeletonTourDateRow() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
    ) {
        Box(
            modifier = Modifier
                .width(44.dp)
                .height(38.dp)
                .clip(RoundedCornerShape(CorusSpacing.xs))
                .shimmer()
                .background(CorusColors.Skeleton),
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .width(170.dp)
                    .height(13.dp)
                    .clip(RoundedCornerShape(CorusSpacing.xs))
                    .shimmer()
                    .background(CorusColors.Skeleton),
            )
            Box(
                modifier = Modifier
                    .width(110.dp)
                    .height(11.dp)
                    .clip(RoundedCornerShape(CorusSpacing.xs))
                    .shimmer()
                    .background(CorusColors.Skeleton),
            )
        }
        Box(
            modifier = Modifier
                .size(16.dp)
                .clip(RoundedCornerShape(CorusSpacing.xs))
                .shimmer()
                .background(CorusColors.Skeleton),
        )
    }
}

@Composable
internal fun DiscographyRailCell(
    album: AlbumSummary,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .width(132.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(CorusSpacing.cornerRadiusMedium))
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
        Spacer(modifier = Modifier.height(CorusSpacing.sm))
        Text(
            text = album.title,
            style = CorusFont.captionMedium,
            color = CorusColors.Text,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = albumKindCaption(album),
            style = CorusFont.caption,
            color = CorusColors.Secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

// ── Immersive artist header (immersive_artist_header_enabled) ──────────────────
// A full-bleed hero + the shared frosted collapsing bar and status-bar plumbing
// (see ui/components/ImmersiveHeader.kt). This file keeps only the artist-specific
// hero; the bar, collapse math, and status-bar blend are shared with the other
// immersive destination headers.

@Composable
internal fun ArtistHeroCard(
    heroImage: String,
    artistName: String?,
    artistLabel: String,
    onTap: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg)
            .aspectRatio(5f / 3f)
            .clip(RoundedCornerShape(CorusSpacing.cornerRadiusLarge))
            .clickable(onClickLabel = stringResource(fm.corus.android.localization.CorusStrings.photo_viewer_open_cd)) { onTap() }
            .background(CorusColors.CardBackground),
    ) {
        AsyncImage(
            model = heroImage,
            contentDescription = artistName,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        *easedScrimStops(Color.Black, 0f, 1f, 0f, 0.75f).toTypedArray(),
                    ),
                )
                .padding(CorusSpacing.lg)
                .padding(top = CorusSpacing.xxl),
        ) {
            Text(
                text = artistName ?: artistLabel,
                style = CorusFont.songTitleLarge,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(modifier = Modifier.height(CorusSpacing.xxs))
            Text(
                text = artistLabel,
                style = CorusFont.captionMedium,
                color = Color.White.copy(alpha = 0.8f),
            )
        }
    }
}

/**
 * Height of the immersive artist hero region — drives the blurred [ImmersiveCoverBackdrop]
 * height and the collapse distance. Matches the song/album pages (framed art card sitting
 * on a blurred surround), so all destination pages collapse consistently + match iOS.
 */
private val ArtistImmersiveHeroHeight = 340.dp
