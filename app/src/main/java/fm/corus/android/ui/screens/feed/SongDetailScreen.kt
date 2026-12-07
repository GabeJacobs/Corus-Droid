package fm.corus.android.ui.screens.feed

import fm.corus.android.domain.SongSaveOrigin
import fm.corus.android.domain.collectionArtworkUrl
import fm.corus.android.ui.components.rememberGuardedSheetState

import fm.corus.android.ui.components.CorusModalBottomSheet
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.valentinilk.shimmer.shimmer
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import fm.corus.android.R
import fm.corus.android.data.model.CymbalPost
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.data.model.MusicService
import fm.corus.android.data.model.TrackSource
import fm.corus.android.ui.components.CorusHeaderIconButton
import fm.corus.android.ui.components.contentHazeSource
import fm.corus.android.ui.components.ImmersiveBarHeight
import fm.corus.android.ui.components.ImmersiveCollapsingBar
import fm.corus.android.ui.components.ImmersiveCoverBackdrop
import fm.corus.android.ui.components.ImmersiveExtendUnderStatusBar
import fm.corus.android.ui.components.ImmersiveStatusBarIcons
import fm.corus.android.ui.components.currentStatusBarTopPx
import fm.corus.android.ui.components.extendIntoStatusBar
import fm.corus.android.ui.components.immersiveCollapseProgress
import fm.corus.android.ui.components.ShareMediaSheet
import fm.corus.android.ui.components.ShareMediaSubject
import fm.corus.android.ui.components.SkeletonUserRow
import fm.corus.android.ui.components.ToastManager
import fm.corus.android.ui.components.UserAvatarView
import fm.corus.android.ui.components.FirstPosterBadge
import fm.corus.android.ui.components.NewReleaseBadge
import fm.corus.android.ui.components.UsernameWithFlair
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.CorusSystemBars
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import fm.corus.android.ui.util.DateUtils
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailScreen(
    trackId: String,
    albumArtURL: String? = null,
    albumArtLargeURL: String? = null,
    songName: String? = null,
    artistName: String? = null,
    spotifyURI: String? = null,
    spotifyWebURL: String? = null,
    previewUrl: String? = null,
    source: String? = null,
    soundcloudId: String? = null,
    soundcloudPermalinkUrl: String? = null,
    audiomackUrl: String? = null,
    bandcampUrl: String? = null,
    tidalURL: String? = null,
    deezerURL: String? = null,
    isrc: String? = null,
    artistId: String? = null,
    artistIdCount: Int = 0,
    albumId: String? = null,
    /** Release date + precision carried from the caller (search/catalog/trending
     *  tracks have them) so the NEW RELEASE tag paints on the first frame instead
     *  of waiting for posts. Null = fall back to the loaded posts. */
    releaseDate: String? = null,
    releaseDatePrecision: String? = null,
    /** Album name of the tapped pressing (search/catalog rows carry it). Names the
     *  album line + "Post Song" draft after the pressing the user tapped rather
     *  than the first loaded post's. Null = fall back to the loaded posts. */
    albumName: String? = null,
    durationMs: Int = 0,
    setlistRoomId: String? = null,
    setlistPlayRevision: Long? = null,
    setlistDJId: String? = null,
    saveOrigin: SongSaveOrigin? = null,
    discoveryPostId: String? = null,
    initiallySaved: Boolean = false,
    viewModel: SongDetailViewModel = hiltViewModel(),
    onBack: () -> Unit = {},
    onNavigateToUser: (String) -> Unit = {},
    onNavigateToPost: (String) -> Unit = {},
    onNavigateToCompose: (CymbalTrack) -> Unit = {},
    /** Artist page (artist_pages_enabled) — null while the flag is off, which
     *  keeps the artist line as plain text. */
    onNavigateToArtist: ((fm.corus.android.ui.navigation.ArtistPageRoute) -> Unit)? = null,
    /** Album page (artist_pages_enabled) — null while the flag is off, which
     *  keeps the album line as plain text. */
    onNavigateToAlbum: ((fm.corus.android.ui.navigation.AlbumPageRoute) -> Unit)? = null,
    inSheet: Boolean = false,
) {
    val posts by viewModel.posts.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isLoadingMore by viewModel.isLoadingMore.collectAsState()
    val hasMore by viewModel.hasMore.collectAsState()
    val loadError by viewModel.loadError.collectAsState()
    val uniquePosterCount by viewModel.uniquePosterCount.collectAsState()
    val likeAllEligibleCount by viewModel.likeAllEligibleCount.collectAsState()
    val likeAllTargetCount by viewModel.likeAllTargetCount.collectAsState()
    val isLikingAll by viewModel.isLikingAll.collectAsState()
    val resolvedArtistId by viewModel.resolvedArtistId.collectAsState()
    val vmResolvedAlbumId by viewModel.resolvedAlbumId.collectAsState()
    val isResolvingDestination by viewModel.isResolvingDestination.collectAsState()
    val nowPlayingState by viewModel.nowPlayingState.collectAsState()
    val previewLoadingTrackId by viewModel.previewLoadingTrackId.collectAsState()
    // Full-song Spotify Connect resolve — miniplayer already spins on this;
    // album-art play must too (mirrors iOS SongDetailView.isPreviewLoading).
    val isResolvingSpotify by viewModel.nowPlayingManager.isResolvingSpotifyFlow.collectAsState()
    val selectedMusicService by viewModel.musicServicePreference.current.collectAsState()
    val qobuzAvailable = fm.corus.android.ui.components.rememberQobuzEnabled()
    val musicService = if (selectedMusicService == MusicService.QOBUZ && !qobuzAvailable) MusicService.SPOTIFY else selectedMusicService
    val absentFromSpotify by fm.corus.android.domain.MusicServiceLinkOut.absentFromSpotify.collectAsState()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var showShareSheet by remember { mutableStateOf(false) }
    var showLikeAllConfirmation by remember { mutableStateOf(false) }
    val shareSearchResults by viewModel.shareSearchResults.collectAsState()
    val recentShareContacts by viewModel.recentShareContacts.collectAsState()
    val isShareSearching by viewModel.isShareSearching.collectAsState()
    val isLoadingShareContacts by viewModel.isLoadingShareContacts.collectAsState()

    // Header identity: the tapped row's metadata (route) paints first AND wins;
    // loaded posts only fill fields the route lacked (see resolveSongHeaderArtUrl).
    val songInfo = posts.firstOrNull()
    val displayName = resolveSongHeaderText(route = songName, post = songInfo?.displayTitle)
    val displayArtist = resolveSongHeaderText(route = artistName, post = songInfo?.displaySubtitle)
    val artUrl = resolveSongHeaderArtUrl(
        routeLarge = albumArtLargeURL,
        routeSmall = albumArtURL,
        postLarge = songInfo?.track?.albumArtLargeURL,
        postSmall = songInfo?.track?.albumArtURL,
    )
    val effectiveSpotifyURI = songInfo?.track?.spotifyURI ?: spotifyURI ?: ""
    val effectiveSpotifyWebURL = songInfo?.track?.spotifyWebURL ?: spotifyWebURL ?: ""
    val effectivePreviewUrl = songInfo?.track?.previewUrl ?: previewUrl
    val effectiveIsrc = songInfo?.track?.isrc
    val effectiveBandcampUrl = songInfo?.track?.bandcampUrl ?: bandcampUrl
    val effectiveSource = songInfo?.track?.source
        ?: TrackSource.resolve(trackId, source, effectiveBandcampUrl)
    val effectiveSoundcloudId = songInfo?.track?.soundcloudId ?: soundcloudId
    val effectiveSoundcloudPermalinkUrl = songInfo?.track?.soundcloudPermalinkUrl ?: soundcloudPermalinkUrl
    // Audiomack page url: prefer the loaded post's track, fall back to the hint
    // carried through navigation from search (so a not-yet-posted Audiomack track
    // still gets its "Listen on Audiomack" link-out). Link-out only — used to
    // open the Audiomack page; there is no in-app playback.
    val effectiveAudiomackUrl = songInfo?.track?.audiomackUrl ?: audiomackUrl
    // TIDAL/Deezer page urls (Audiomack treatment): prefer the loaded post's
    // track, fall back to the navigation hint. Link-out only — there is no
    // in-app playback for these exclusive sources.
    val effectiveTidalURL = songInfo?.track?.tidalURL ?: tidalURL
    val effectiveDeezerURL = songInfo?.track?.deezerURL ?: deezerURL
    val isSoundCloud = effectiveSource == TrackSource.SOUNDCLOUD
    val isAudiomack = effectiveSource == TrackSource.AUDIOMACK
    val isBandcamp = effectiveSource == TrackSource.BANDCAMP
    val isTidal = effectiveSource == TrackSource.TIDAL
    val isDeezer = effectiveSource == TrackSource.DEEZER
    val isAppleMusic = effectiveSource == TrackSource.APPLEMUSIC
    // Apple-Music identity for the folded RECORDING: prefer a resolved id from
    // ANY loaded pressing over a stale empty-string miss on the pinned first post
    // (posted on release day before Apple indexed the track). null = no pressing
    // resolved one, so the base track's tri-state stands. See [resolveRecordingAppleId].
    val recordingApple = resolveRecordingAppleId(
        posts, fm.corus.android.domain.MusicServiceLinkOut.deviceStorefront(),
    )

    // Stable track model for LINK-OUT resolution. Prefer the loaded post's track
    // (carries isrc / resolved ids); fall back to route metadata. Overlay the
    // folded-recording Apple id so a stale first-post miss can't hide the button
    // or dead-end the tap (mirrors iOS, which reads the freshly-resolved seed).
    val baseResolvedTrack = songInfo?.track ?: CymbalTrack(
        id = trackId,
        name = displayName ?: "",
        artistName = displayArtist ?: "",
        albumName = albumName.orEmpty(),
        durationMs = durationMs,
        albumArtURL = artUrl,
        albumArtLargeURL = albumArtLargeURL ?: artUrl,
        spotifyURI = effectiveSpotifyURI,
        spotifyWebURL = effectiveSpotifyWebURL,
        previewUrl = effectivePreviewUrl,
        isrc = effectiveIsrc,
        source = effectiveSource,
        soundcloudId = effectiveSoundcloudId,
        soundcloudPermalinkUrl = effectiveSoundcloudPermalinkUrl,
        bandcampUrl = effectiveBandcampUrl,
    )
    val resolvedTrack = recordingApple?.let { (amid, storefront) ->
        baseResolvedTrack.copy(appleMusicId = amid, appleMusicStorefront = storefront)
    } ?: baseResolvedTrack

    // Apple Music URL is derived from the resolved track's (folded) appleMusicId,
    // or the `am:` prefix on the trackId (fallback for a not-yet-posted tap).
    val effectiveAppleMusicURL = resolvedTrack.appleMusicURL
        ?: trackId.takeIf { it.startsWith("am:") }?.removePrefix("am:")?.takeIf { it.isNotEmpty() }
            ?.let { "https://music.apple.com/us/song/$it" }

    // "Post Song" composes the pressing the user TAPPED (the seed) — matching the
    // header art/album above and iOS — not whatever pressing the first post
    // snapshotted. Built from raw route fields so an `am:` tap stays Apple-sourced
    // instead of inheriting the first post's Spotify single. Same shape as the
    // postless fallback above (a proven compose seed), plus the album/date/id the
    // route carries.
    val composeTrack = CymbalTrack(
        id = trackId,
        name = displayName ?: "",
        artistName = displayArtist ?: "",
        albumName = resolveSongHeaderText(route = albumName, post = songInfo?.track?.albumName) ?: "",
        durationMs = durationMs.takeIf { it > 0 } ?: songInfo?.track?.durationMs ?: 0,
        albumArtURL = artUrl,
        albumArtLargeURL = albumArtLargeURL ?: artUrl,
        spotifyURI = spotifyURI ?: "",
        spotifyWebURL = spotifyWebURL ?: "",
        previewUrl = previewUrl,
        isrc = isrc,
        source = TrackSource.resolve(trackId, source, bandcampUrl),
        soundcloudId = soundcloudId,
        soundcloudPermalinkUrl = soundcloudPermalinkUrl,
        bandcampUrl = bandcampUrl,
        albumId = albumId,
        releaseDate = releaseDate,
        releaseDatePrecision = releaseDatePrecision,
        audiomackUrl = audiomackUrl,
        tidalURL = tidalURL,
        deezerURL = deezerURL,
        appleMusicId = resolvedTrack.appleMusicId,
    )

    val setlist = setlistRoomId?.let { fm.corus.android.domain.SongSetlistContext(it, setlistPlayRevision, setlistDJId) }
    val bookmark: @Composable (Color) -> Unit = { tint ->
        SongBookmarkControl(
            composeTrack, setlist, tint = tint, viewModel = viewModel,
            saveOrigin = saveOrigin, discoveryPostId = discoveryPostId, initiallySaved = initiallySaved,
        )
    }

    if (showLikeAllConfirmation) {
        val count = likeAllEligibleCount ?: 0
        AlertDialog(
            onDismissRequest = { showLikeAllConfirmation = false },
            title = { Text(pluralStringResource(R.plurals.song_detail_like_all_title, count, count)) },
            text = { Text(stringResource(fm.corus.android.localization.CorusStrings.song_detail_like_all_message)) },
            dismissButton = {
                TextButton(onClick = { showLikeAllConfirmation = false }) {
                    Text(stringResource(fm.corus.android.localization.CorusStrings.common_cancel))
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    showLikeAllConfirmation = false
                    viewModel.likeAllSongPosts(composeTrack)
                }) {
                    Text(stringResource(fm.corus.android.localization.CorusStrings.song_detail_like_all))
                }
            },
        )
    }

    // Fast-path ids for the "Go to Artist" / "Go to Album" rows + tappable
    // artist/album lines: the seed track, a loaded post, the route hint, or an
    // id resolved on a prior tap this session (vm caches). When none is known
    // the rows still show and resolve on tap (goToArtist / goToAlbum).
    val menuLoadedArtistIds = songInfo?.track?.artistIds ?: emptyList()
    val menuArtistId = menuLoadedArtistIds.firstOrNull() ?: artistId ?: resolvedArtistId
    val menuArtistIdCount = maxOf(menuLoadedArtistIds.size, artistIdCount)
    val menuAlbumTrack = songInfo?.track
    val effectiveAlbumId = resolveSongAlbumId(albumId, posts) ?: vmResolvedAlbumId

    // "Go to Album" is offered for everything except SoundCloud, Audiomack,
    // Bandcamp, and the TIDAL/Deezer exclusives, which have no Corus album
    // page / no Spotify catalog presence to resolve against — a dead end.
    val canShowAlbum = !isSoundCloud && !isAudiomack && !isBandcamp && !isTidal && !isDeezer

    val artistMissMsg = stringResource(fm.corus.android.localization.CorusStrings.post_toast_artist_not_found)
    val albumMissMsg = stringResource(fm.corus.android.localization.CorusStrings.post_toast_album_not_found)

    fun openArtist(id: String, idCount: Int) {
        onNavigateToArtist?.invoke(
            fm.corus.android.ui.navigation.ArtistPageRoute(
                artistId = id,
                name = fm.corus.android.data.model.primaryNameHint(
                    displayArtist.orEmpty(), idCount,
                ).ifEmpty { null },
            )
        )
    }

    fun openAlbum(id: String) {
        onNavigateToAlbum?.invoke(
            fm.corus.android.ui.navigation.AlbumPageRoute(
                albumId = id,
                title = menuAlbumTrack?.albumName?.takeIf { it.isNotBlank() },
                artist = displayArtist,
                coverUrl = artUrl,
                year = (menuAlbumTrack?.releaseDate ?: "").take(4).toIntOrNull(),
            )
        )
    }

    // Open the artist page: use a known id instantly, else resolve on tap.
    fun goToArtist() {
        val known = menuArtistId
        if (known != null) {
            openArtist(known, menuArtistIdCount)
            return
        }
        scope.launch {
            val dest = viewModel.resolveDestinations(
                trackId, effectiveIsrc, displayName.orEmpty(), displayArtist.orEmpty(),
                resolvedTrack.appleMusicId, effectiveBandcampUrl, songInfo?.track?.bandcampArtistUrl,
            )
            val aid = dest.artistIds.firstOrNull()
            if (aid != null) openArtist(aid, dest.artistIds.size) else ToastManager.show(artistMissMsg)
        }
    }

    // Open the album page: use a known id instantly, else resolve on tap.
    fun goToAlbum() {
        val parentUnreleased = menuAlbumTrack?.parentAlbumUnreleased == true
            || posts.any { it.track.parentAlbumUnreleased }
        if (fm.corus.android.domain.shouldRouteGoToAlbumToSong(
                resolvedTrack.copy(parentAlbumUnreleased = parentUnreleased),
                viewModel.prereleaseAlbumPagesEnabled,
            )
        ) {
            return
        }
        val known = effectiveAlbumId
        if (known != null) {
            openAlbum(known)
            return
        }
        scope.launch {
            val dest = viewModel.resolveDestinations(
                trackId, effectiveIsrc, displayName.orEmpty(), displayArtist.orEmpty(),
                resolvedTrack.appleMusicId, effectiveBandcampUrl, songInfo?.track?.bandcampArtistUrl,
            )
            if (fm.corus.android.domain.shouldRouteGoToAlbumToSong(
                    resolvedTrack.copy(parentAlbumUnreleased = parentUnreleased),
                    viewModel.prereleaseAlbumPagesEnabled,
                    dest.goToAlbumAsSong,
                )
            ) {
                return@launch
            }
            val alid = dest.albumId
            if (alid != null) openAlbum(alid) else ToastManager.show(albumMissMsg)
        }
    }

    // Default: keep the viewer's preference. Flip to the source on a confirmed
    // empty appleMusicId ("") OR when the Apple id is in a storefront the viewer
    // can't open (foreign-catalog-only). null = unknown -> no flip. Mirrors iOS.
    val hasAppleMusicEquivalent = when {
        isAppleMusic -> true
        resolvedTrack.appleMusicId == "" -> false
        resolvedTrack.appleMusicId == null -> true
        else -> resolvedTrack.appleMusicReachable(
            from = fm.corus.android.domain.MusicServiceLinkOut.deviceStorefront(),
        )
    }
    // Service the Spotify-source link-out routes to and badges as. A genuinely
    // Spotify-only track can't open on Apple Music, so an Apple Music viewer is
    // sent to Spotify rather than a dead Apple Music search. Mirrors iOS.
    val linkOutService = if (musicService == MusicService.APPLE_MUSIC && !hasAppleMusicEquivalent) {
        MusicService.SPOTIFY
    } else {
        musicService
    }
    // Open a track in the given service, mirroring iOS SongDetailView. Spotify
    // opens the post's own URI synchronously; Apple Music / TIDAL / Deezer
    // resolve the catalog URL via backend (cached; the global MainTabScreen
    // overlay shows the spinner) then open it.
    val openInService: (MusicService) -> Unit = { service ->
        if (service == MusicService.QOBUZ) {
            fm.corus.android.domain.MusicServiceLinkOut.openQobuz(context, scope, resolvedTrack)
        } else {
            viewModel.analyticsService.logMusicServiceLinkTapped(service, trackId)
            if (service == MusicService.SPOTIFY) {
                val uri = effectiveSpotifyURI.ifBlank { effectiveSpotifyWebURL }
                if (uri.isNotBlank()) {
                    try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uri))) } catch (_: Exception) { }
                }
            } else {
                scope.launch {
                    val url = viewModel.resolveLinkUrl(resolvedTrack, service)
                    if (!url.isNullOrBlank()) {
                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
                    }
                }
            }
        }
    }

    // Track-id match only (no sourcePostId) — song pages are catalog, not a
    // feed card. Mirrors iOS SongDetailView play/loading overlays.
    val isPlayingThisTrack = nowPlayingState.trackId == trackId && (
        (nowPlayingState.isPlaying && !isResolvingSpotify) ||
            viewModel.nowPlayingManager.showsFullSongPlayingOverlay(musicService)
    )
    val isLoadingThisTrack =
        previewLoadingTrackId == trackId ||
            (nowPlayingState.trackId == trackId && isResolvingSpotify)

    LaunchedEffect(trackId) {
        viewModel.loadSongPosts(
            trackId = trackId,
            spotifyURI = spotifyURI,
            isrc = isrc,
            trackName = songName,
            artistName = artistName,
            routeArtistId = artistId,
        )
    }

    // Immersive header (prototype): a blurred-cover hero with the shared frosted
    // collapsing bar + status-bar blend (ui/components/ImmersiveHeader.kt). Use it
    // whenever we have — or are still loading — cover art. Falls back to the plain
    // centered header + solid TopAppBar otherwise.
    val listState = rememberLazyListState()
    val immersive = !inSheet && viewModel.immersiveHeaderEnabled && (artUrl != null || isLoading)
    val hazeState = remember { HazeState() }
    val statusBarTopPx = currentStatusBarTopPx()
    val extendUnderStatusBar = immersive && ImmersiveExtendUnderStatusBar && statusBarTopPx > 0
    val statusBarPadding = if (extendUnderStatusBar) {
        with(LocalDensity.current) { statusBarTopPx.toDp() }
    } else {
        0.dp
    }
    val heroCollapseDistancePx = with(LocalDensity.current) {
        (SongImmersiveHeroHeight - ImmersiveBarHeight).toPx()
    }
    val collapseProgress by remember {
        derivedStateOf {
            immersiveCollapseProgress(
                listState.firstVisibleItemIndex,
                listState.firstVisibleItemScrollOffset,
                heroCollapseDistancePx,
            )
        }
    }
    // White status-bar icons over the blurred cover, theme default once collapsed.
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
            // Immersive mode draws the shared floating bar over the blurred cover
            // (below), so the Scaffold contributes no top bar here.
            if (!immersive) {
            TopAppBar(
                title = {},
                navigationIcon = {
                    if (!inSheet) {
                        CorusHeaderIconButton(
                            onClick = onBack,
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.common_back),
                        )
                    }
                },
                actions = {
                    bookmark(CorusColors.Text)
                    Box {
                        var menuExpanded by remember { mutableStateOf(false) }
                        CorusHeaderIconButton(
                            onClick = { menuExpanded = true },
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.feed_cd_more_options),
                        )
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(fm.corus.android.localization.CorusStrings.concert_share), style = CorusFont.body) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    showShareSheet = true
                                },
                            )
                            // Always offered when the feature is on — resolves
                            // the id on tap if the seed track lacks one.
                            if (onNavigateToArtist != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(fm.corus.android.localization.CorusStrings.concert_go_to_artist), style = CorusFont.body) },
                                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        goToArtist()
                                    },
                                )
                            }
                            // Album everywhere except SoundCloud (no album).
                            if (onNavigateToAlbum != null && canShowAlbum) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(fm.corus.android.localization.CorusStrings.post_kebab_go_to_album), style = CorusFont.body) },
                                    leadingIcon = { Icon(Icons.Filled.Album, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        goToAlbum()
                                    },
                                )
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
        if (immersive) {
            // Blurred-cover hero behind the header; scrolls up with the content.
            ImmersiveCoverBackdrop(
                artUrl = artUrl,
                height = SongImmersiveHeroHeight + statusBarPadding,
                listState = listState,
            )
        }
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .then(if (immersive) Modifier.hazeSource(hazeState) else Modifier)
                .contentHazeSource(),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(bottom = CorusSpacing.xxl),
        ) {
            // Song header — always shown using route metadata
            item {
                // Immersive: clear the floating bar + status strip; plain: original top gap.
                Spacer(
                    modifier = Modifier.height(
                        if (immersive) statusBarPadding + ImmersiveBarHeight + CorusSpacing.md
                        else CorusSpacing.xl
                    )
                )

                if (artUrl != null) {
                    Box(
                        modifier = Modifier
                            .size(200.dp)
                            .shadow(4.dp, RoundedCornerShape(8.dp))
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                viewModel.togglePreview(
                                    trackId = trackId,
                                    trackName = displayName ?: "",
                                    artistName = displayArtist ?: "",
                                    albumArtURL = artUrl,
                                    albumArtLargeURL = albumArtLargeURL ?: songInfo?.track?.albumArtLargeURL,
                                    previewUrl = effectivePreviewUrl,
                                    spotifyURI = effectiveSpotifyURI.ifBlank { null },
                                    spotifyWebURL = effectiveSpotifyWebURL.ifBlank { null },
                                    isrc = effectiveIsrc,
                                    source = effectiveSource,
                                    soundcloudId = effectiveSoundcloudId,
                                    soundcloudPermalinkUrl = effectiveSoundcloudPermalinkUrl,
                                    setlist = setlist,
                                    saveOrigin = saveOrigin,
                                    discoveryPostId = discoveryPostId,
                                )
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(artUrl)
                                .crossfade(true)
                                .build(),
                            contentDescription = displayName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )

                        // A single circular badge in every state (play / pause /
                        // loading) so the affordance reads consistently and never
                        // covers the whole cover. Mirrors the search-row preview
                        // badge (SongPreviewArtwork), scaled up for the large art.
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                isLoadingThisTrack -> CircularProgressIndicator(
                                    color = Color.White,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(24.dp),
                                )
                                isPlayingThisTrack -> Icon(
                                    imageVector = Icons.Filled.Pause,
                                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.compose_pause_preview),
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp),
                                )
                                else -> Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = stringResource(fm.corus.android.localization.CorusStrings.compose_play_preview),
                                    tint = Color.White,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(CorusSpacing.md))
                }

                // Song title + artist — show immediately from route data
                if (displayName != null) {
                    Text(
                        text = displayName,
                        style = CorusFont.songTitleLarge,
                        color = CorusColors.Text,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = CorusSpacing.lg),
                    )
                }
                if (displayArtist != null) {
                    Spacer(modifier = Modifier.height(CorusSpacing.xxs))
                    // Artist page (artist_pages_enabled): the artist line is
                    // tappable whenever the flag is on — goToArtist uses a known
                    // id (track / post / route / prior resolve) instantly, else
                    // resolves it on tap. Style unchanged (no accent, no underline).
                    val artistTapModifier = if (onNavigateToArtist != null) {
                        Modifier.clickable { goToArtist() }
                    } else Modifier
                    Text(
                        text = displayArtist,
                        style = CorusFont.artistNameLarge,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(horizontal = CorusSpacing.lg)
                            .then(artistTapModifier),
                    )
                }

                // Album line ("{album} · {year}", muted): the tapped pressing
                // (route) wins over the first post's snapshot, matching the header
                // art + iOS. Tappable whenever the flag is on (except SoundCloud);
                // goToAlbum uses a known id instantly or resolves it on tap. Same
                // plain style either way — no accent, no underline.
                val resolvedAlbumName = resolveSongHeaderText(route = albumName, post = songInfo?.track?.albumName)
                if (resolvedAlbumName != null) {
                    val year = (resolveSongHeaderText(route = releaseDate, post = songInfo?.track?.releaseDate) ?: "").take(4)
                    val albumLine = if (year.isEmpty()) resolvedAlbumName else "$resolvedAlbumName · $year"
                    val albumTapModifier = if (onNavigateToAlbum != null && canShowAlbum) {
                        Modifier.clickable { goToAlbum() }
                    } else Modifier
                    Spacer(modifier = Modifier.height(CorusSpacing.xxs))
                    Text(
                        text = albumLine,
                        style = CorusFont.caption,
                        color = CorusColors.Secondary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .padding(horizontal = CorusSpacing.lg)
                            .then(albumTapModifier),
                    )
                }

                // NEW RELEASE tag (web/iOS parity) — recently released songs badge
                // here, below the album/year line and above the buttons. Prefer the
                // seed release date carried on the route (search/catalog/trending
                // taps all have it) so the tag paints on the first frame; fall back
                // to the loaded posts for callers that didn't carry it.
                if (CymbalPost.isTrackNewRelease(releaseDate, releaseDatePrecision) ||
                    posts.any { it.isNewRelease() }
                ) {
                    Spacer(modifier = Modifier.height(CorusSpacing.xxs))
                    NewReleaseBadge(fontSize = 11.sp)
                }

                Spacer(modifier = Modifier.height(CorusSpacing.md))

                // Capsule buttons row — Post Song + preferred-service CTA (matching iOS order)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                ) {
                    // Post Song capsule
                    Button(
                        onClick = {
                            viewModel.analyticsService.logPostThisSongTapped(trackId)
                            onNavigateToCompose(composeTrack)
                        },
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CorusColors.Accent,
                            contentColor = Color.White,
                        ),
                        contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                    ) {
                        Text(stringResource(fm.corus.android.localization.CorusStrings.song_detail_post_song), style = CorusFont.buttonSmall)
                    }

                    if (!isSoundCloud && !isBandcamp && musicService == MusicService.QOBUZ && qobuzAvailable) {
                        Button(onClick = { openInService(MusicService.QOBUZ) }, shape = RoundedCornerShape(50)) {
                            Text("Open in Qobuz", style = CorusFont.buttonSmall)
                        }
                    } else if (isSoundCloud) {
                        // Listen on SoundCloud capsule (matches iOS: white logo on black)
                        Button(
                            onClick = {
                                val permalink = effectiveSoundcloudPermalinkUrl
                                if (!permalink.isNullOrBlank()) {
                                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(permalink))) }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Black,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                        ) {
                            Image(
                                painter = painterResource(R.drawable.soundcloud_white),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(CorusSpacing.sm))
                            Text(stringResource(fm.corus.android.localization.CorusStrings.post_kebab_listen_soundcloud), style = CorusFont.buttonSmall)
                        }
                    } else if (isBandcamp) {
                        val isDark = LocalCorusDarkTheme.current
                        val listenUrl = effectiveBandcampUrl?.takeIf { it.isNotBlank() }
                            ?: resolvedTrack.bandcampLinkOutUrl
                        Button(
                            onClick = {
                                listenUrl?.let { url ->
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isDark) Color.White else Color.Black,
                                contentColor = if (isDark) Color.Black else Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                        ) {
                            fm.corus.android.ui.components.BandcampLogo(size = 16.dp)
                            Spacer(modifier = Modifier.width(CorusSpacing.sm))
                            Text(stringResource(fm.corus.android.localization.CorusStrings.song_detail_listen_bandcamp), style = CorusFont.buttonSmall)
                        }
                    } else if (isAudiomack && !effectiveAudiomackUrl.isNullOrBlank()) {
                        // Listen on Audiomack capsule — link-out only (no in-app
                        // playback). Black capsule so the full-color orange mark
                        // reads. Only shown when we have the page url (loaded post).
                        Button(
                            onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effectiveAudiomackUrl))) }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color.Black,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                        ) {
                            fm.corus.android.ui.components.AudiomackLogo(height = 16.dp)
                            Spacer(modifier = Modifier.width(CorusSpacing.sm))
                            Text(stringResource(fm.corus.android.localization.CorusStrings.song_detail_listen_audiomack), style = CorusFont.buttonSmall)
                        }
                    } else if (isTidal && !effectiveTidalURL.isNullOrBlank()) {
                        // Open in TIDAL capsule — exclusive source, link-out only
                        // (no in-app playback). Brand-colored like the preferred-
                        // service CTA; only shown when we have the page url.
                        Button(
                            onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effectiveTidalURL))) }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = serviceColor(MusicService.TIDAL),
                                contentColor = serviceTextColor(MusicService.TIDAL),
                            ),
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                        ) {
                            Text(
                                stringResource(R.string.song_detail_open_in_service, MusicService.TIDAL.displayLabel),
                                style = CorusFont.buttonSmall,
                            )
                        }
                    } else if (isDeezer && !effectiveDeezerURL.isNullOrBlank()) {
                        // Open in Deezer capsule — exclusive source, link-out only
                        // (no in-app playback). Mirrors the TIDAL capsule above.
                        Button(
                            onClick = {
                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effectiveDeezerURL))) }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = serviceColor(MusicService.DEEZER),
                                contentColor = serviceTextColor(MusicService.DEEZER),
                            ),
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                        ) {
                            Text(
                                stringResource(R.string.song_detail_open_in_service, MusicService.DEEZER.displayLabel),
                                style = CorusFont.buttonSmall,
                            )
                        }
                    } else if (isAppleMusic) {
                        // Apple-SOURCED tracks under Apple-primary search are usually
                        // ALSO on Spotify — Apple was just the search provider. So a
                        // Spotify viewer sees "Play in Spotify" and the tap resolves
                        // the exact Spotify track on demand (server ISRC-cache-first →
                        // usually zero Spotify calls), exactly like the mini-player.
                        // Only a prior confirmed miss routes to Apple, which is
                        // guaranteed to have it. TIDAL/Deezer viewers keep theirs.
                        val knownNotOnSpotify = trackId in absentFromSpotify
                        val displayed = if (musicService == MusicService.SPOTIFY) {
                            if (knownNotOnSpotify) MusicService.APPLE_MUSIC else MusicService.SPOTIFY
                        } else {
                            musicService
                        }
                        Button(
                            onClick = {
                                viewModel.analyticsService.logMusicServiceLinkTapped(displayed, trackId)
                                when (displayed) {
                                    MusicService.SPOTIFY -> scope.launch {
                                        val url = viewModel.resolveSpotifyFromApple(
                                            trackId, displayName.orEmpty(), displayArtist.orEmpty(), effectiveIsrc,
                                        )
                                        val target = when {
                                            !url.isNullOrBlank() -> url // Spotify exact track
                                            // CONFIRMED not on Spotify → Apple, which has it.
                                            fm.corus.android.domain.MusicServiceLinkOut.knownNotOnSpotify(trackId) ->
                                                effectiveAppleMusicURL
                                            // Transient / not-yet-deployed error: the tap said Spotify,
                                            // so stay in Spotify (search), don't open Apple.
                                            else -> fm.corus.android.domain.MusicServiceLinkOut
                                                .spotifySearchUrl(displayName.orEmpty(), displayArtist.orEmpty())
                                        }
                                        if (!target.isNullOrBlank()) {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target))) }
                                        }
                                    }
                                    MusicService.APPLE_MUSIC -> {
                                        if (!effectiveAppleMusicURL.isNullOrBlank()) {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(effectiveAppleMusicURL))) }
                                        } else {
                                            openInService(MusicService.APPLE_MUSIC)
                                        }
                                    }
                                    else -> openInService(displayed) // tidal / deezer
                                }
                            },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = serviceColor(displayed),
                                contentColor = serviceTextColor(displayed),
                            ),
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                        ) {
                            Text(
                                if (displayed == MusicService.SPOTIFY) {
                                    stringResource(R.string.song_detail_play_in_service, displayed.displayLabel)
                                } else {
                                    stringResource(R.string.song_detail_open_in_service, displayed.displayLabel)
                                },
                                style = CorusFont.buttonSmall,
                            )
                        }
                    } else {
                        // Preferred-service CTA: Spotify → "Play in Spotify" (green),
                        // every other service → "Open in <service>" in its brand
                        // color. Uses linkOutService so a Spotify-only track shows
                        // "Play in Spotify" to an Apple Music viewer instead of a
                        // dead "Open in Apple Music".
                        Button(
                            onClick = { openInService(linkOutService) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = serviceColor(linkOutService),
                                contentColor = serviceTextColor(linkOutService),
                            ),
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                        ) {
                            Text(
                                if (linkOutService == MusicService.SPOTIFY) {
                                    stringResource(R.string.song_detail_play_in_service, linkOutService.displayLabel)
                                } else {
                                    stringResource(R.string.song_detail_open_in_service, linkOutService.displayLabel)
                                },
                                style = CorusFont.buttonSmall,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(CorusSpacing.md))

                HorizontalDivider(color = CorusColors.Divider, thickness = 0.5.dp)
            }

            // Posted by section
            if (isLoading) {
                item {
                    Text(
                        text = stringResource(fm.corus.android.localization.CorusStrings.film_detail_posted_by),
                        style = CorusFont.sectionHeader,
                        color = CorusColors.Secondary,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CorusSpacing.lg)
                            .padding(top = CorusSpacing.lg, bottom = CorusSpacing.md),
                    )
                }
                items(6) { index ->
                    SkeletonUserRow()
                    if (index < 5) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp),
                            color = CorusColors.Divider,
                            thickness = 0.5.dp,
                        )
                    }
                }
            } else if (loadError != null) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(fm.corus.android.localization.CorusStrings.film_detail_load_error), style = CorusFont.bodyMedium, color = CorusColors.Secondary)
                        Spacer(modifier = Modifier.height(CorusSpacing.md))
                        TextButton(onClick = { viewModel.loadSongPosts(trackId) }) {
                            Text(stringResource(fm.corus.android.localization.CorusStrings.gift_try_again), style = CorusFont.buttonSmall, color = CorusColors.Accent)
                        }
                    }
                }
            } else if (posts.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(stringResource(fm.corus.android.localization.CorusStrings.song_detail_empty), style = CorusFont.body, color = CorusColors.Secondary)
                        Spacer(modifier = Modifier.height(CorusSpacing.md))
                        Button(
                            onClick = { onNavigateToCompose(composeTrack) },
                            shape = RoundedCornerShape(50),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CorusColors.Accent,
                                contentColor = Color.White,
                            ),
                            contentPadding = PaddingValues(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                        ) {
                            Text(stringResource(fm.corus.android.localization.CorusStrings.film_detail_be_the_first), style = CorusFont.buttonSmall)
                        }
                    }
                }
            } else {
                // Header with count
                item {
                    val count = uniquePosterCount ?: posts.map { it.user.id }.toSet().size
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = CorusSpacing.lg)
                            .padding(top = CorusSpacing.lg, bottom = CorusSpacing.md),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = pluralStringResource(R.plurals.song_detail_posted_by_count, count, formatUserCount(count)),
                            style = CorusFont.sectionHeader,
                            color = CorusColors.Secondary,
                        )
                        Spacer(Modifier.weight(1f))
                        if (count > 1 && (likeAllTargetCount ?: 0) > 0 && likeAllEligibleCount != null) {
                            if (likeAllEligibleCount == 0) {
                                Icon(
                                    Icons.Filled.Favorite,
                                    contentDescription = null,
                                    tint = CorusColors.Like,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(Modifier.width(CorusSpacing.xxs))
                                Text(
                                    stringResource(fm.corus.android.localization.CorusStrings.song_detail_all_liked),
                                    style = CorusFont.sectionHeader,
                                    color = CorusColors.Like,
                                )
                            } else {
                                TextButton(
                                    onClick = { showLikeAllConfirmation = true },
                                    enabled = !isLikingAll,
                                    colors = ButtonDefaults.textButtonColors(contentColor = CorusColors.Secondary),
                                    contentPadding = PaddingValues(horizontal = 0.dp),
                                ) {
                                    Icon(
                                        Icons.Outlined.FavoriteBorder,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(CorusSpacing.xxs))
                                    Text(stringResource(fm.corus.android.localization.CorusStrings.song_detail_like_all), style = CorusFont.sectionHeader)
                                }
                            }
                        }
                    }
                }

                items(posts, key = { it.id }) { post ->
                    PostedByRow(
                        post = post,
                        onUserTap = {
                            viewModel.analyticsService.logPostedByProfileTapped("song", trackId, post.user.id)
                            onNavigateToUser(post.user.id)
                        },
                        onPostTap = {
                            viewModel.analyticsService.logPostedByPostTapped("song", trackId, post.id)
                            onNavigateToPost(post.id)
                        },
                    )
                    if (post.id != posts.lastOrNull()?.id) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 72.dp),
                            color = CorusColors.Divider,
                            thickness = 0.5.dp,
                        )
                    }

                    // Pagination trigger
                    if (post.id == posts.lastOrNull()?.id && hasMore && !isLoadingMore) {
                        LaunchedEffect(post.id) { viewModel.loadMore() }
                    }
                }

                if (isLoadingMore) {
                    item {
                        CircularProgressIndicator(
                            color = CorusColors.Accent,
                            modifier = Modifier.padding(CorusSpacing.lg),
                        )
                    }
                }
            }
        }
        // On-tap destination resolve HUD — a brief top spinner while we look up
        // the artist/album id. Misses surface as a toast (ToastManager).
        if (isResolvingDestination) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 72.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.Black.copy(alpha = 0.8f))
                    .padding(horizontal = CorusSpacing.md, vertical = CorusSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(CorusSpacing.sm))
                Text(
                    text = stringResource(fm.corus.android.localization.CorusStrings.common_loading),
                    style = CorusFont.caption,
                    color = Color.White,
                )
            }
        }
        if (immersive) {
            ImmersiveCollapsingBar(
                hazeState = hazeState,
                progress = collapseProgress,
                title = displayName,
                onBack = onBack,
                topInset = statusBarPadding,
                actions = { tint ->
                    bookmark(tint)
                    Box {
                        var menuOpen by remember { mutableStateOf(false) }
                        CorusHeaderIconButton(
                            onClick = { menuOpen = true },
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.feed_cd_more_options),
                            tint = tint,
                        )
                        DropdownMenu(
                            expanded = menuOpen,
                            onDismissRequest = { menuOpen = false },
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(fm.corus.android.localization.CorusStrings.concert_share), style = CorusFont.body) },
                                leadingIcon = { Icon(Icons.Filled.Share, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    showShareSheet = true
                                },
                            )
                            if (onNavigateToArtist != null) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(fm.corus.android.localization.CorusStrings.concert_go_to_artist), style = CorusFont.body) },
                                    leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        goToArtist()
                                    },
                                )
                            }
                            if (onNavigateToAlbum != null && canShowAlbum) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(fm.corus.android.localization.CorusStrings.post_kebab_go_to_album), style = CorusFont.body) },
                                    leadingIcon = { Icon(Icons.Filled.Album, contentDescription = null) },
                                    onClick = {
                                        menuOpen = false
                                        goToAlbum()
                                    },
                                )
                            }
                        }
                    }
                },
            )
        }
        }
    }

    // ── Share Song bottom sheet ──
    if (showShareSheet) {
        val shareSheetState = rememberGuardedSheetState(skipPartiallyExpanded = true)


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
                subject = ShareMediaSubject.Track(resolvedTrack),
                postToInstagramV2 = viewModel.postToInstagramV2,
                instagramShareEnabled = viewModel.instagramShareEnabled,
                recentContacts = recentShareContacts,
                searchResults = shareSearchResults,
                isSearching = isShareSearching,
                isLoadingContacts = isLoadingShareContacts,
                onSearchQueryChange = { query -> viewModel.searchShareUsers(query) },
                onSendToUser = { recipient, message ->
                    viewModel.sendTrackToUser(recipient, resolvedTrack, message)
                    showShareSheet = false
                },
                onDismiss = { showShareSheet = false },
                onAnalyticsLog = { method ->
                    viewModel.analyticsService.logSongShared(trackId = resolvedTrack.id, method = method)
                },
            )
        }
    }
}

// ── Immersive song header ──────────────────────────────────────────────────────
// The song page leads with a centered square cover, not a landscape hero, so its
// immersive variant is the Spotify/Apple move: a full-bleed BLURRED copy of the
// cover as the backdrop, with the sharp cover + title floating on top and the
// shared frosted collapsing bar. See ui/components/ImmersiveHeader.kt for the bar.

/** Visible height of the blurred-cover backdrop (before adding any status inset).
 *  Also the collapse distance basis via [ImmersiveBarHeight]. */
private val SongImmersiveHeroHeight = 340.dp

@Composable
internal fun PostedByRow(
    post: CymbalPost,
    onUserTap: () -> Unit = {},
    onPostTap: () -> Unit = {},
    /**
     * Full-player frosted wash washes out [CorusColors.Secondary] /
     * [CorusColors.Tertiary] in light mode. When true, use primary-based
     * opacities (iOS `catalogSecondaryColor` / `catalogTertiaryColor`).
     */
    frostReadable: Boolean = false,
) {
    // Whole row opens the post; the avatar and name column carry their own
    // clickable for the profile. A child clickable consumes the tap, so taps on
    // the avatar/name go to onUserTap and everything else falls through to the
    // row's onPostTap.
    val secondary = if (frostReadable) {
        CorusColors.Text.copy(alpha = 0.58f)
    } else {
        CorusColors.Secondary
    }
    val tertiary = if (frostReadable) {
        CorusColors.Text.copy(alpha = 0.42f)
    } else {
        CorusColors.Tertiary
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onPostTap)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatarView(
            avatarURL = post.user.avatarURL,
            displayName = post.user.displayName,
            size = CorusSpacing.avatarMedium,
            modifier = Modifier.clickable(onClick = onUserTap),
        )

        Spacer(modifier = Modifier.width(CorusSpacing.md))

        Column(modifier = Modifier.weight(1f)) {
            // Username + display name open the profile. Leads with the @username
            // (with the 1ST trophy inline) to match search/follow lists; display
            // name sits muted below.
            Column(modifier = Modifier.clickable(onClick = onUserTap)) {
                UsernameWithFlair(
                    username = post.user.username,
                    isVerified = post.user.isVerified,
                    isClubMember = post.user.isClubMember,
                    flairStyle = post.user.flairStyle,
                    isBot = post.user.isBot,
                    isFirstPoster = post.isFirstPoster,
                    showAtPrefix = true,
                    style = CorusFont.username,
                    color = CorusColors.Text,
                )
                if (post.user.displayName.isNotBlank()) {
                    Text(
                        text = post.user.displayName,
                        style = CorusFont.caption,
                        color = secondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Caption snippet — part of the row's post tap (no clickable here).
            val caption = post.caption?.trim()
            if (!caption.isNullOrEmpty()) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "“$caption”",
                    style = CorusFont.caption,
                    color = secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        Spacer(modifier = Modifier.width(CorusSpacing.sm))

        // Centered against the full row: timestamp + chevron read as a
        // row-level "open post" affordance.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = DateUtils.relativeTime(LocalContext.current, post.timestamp),
                style = if (frostReadable) CorusFont.timestamp else CorusFont.caption,
                color = tertiary,
            )
            Spacer(modifier = Modifier.width(CorusSpacing.xs))
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tertiary,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

/** Brand fill color for a service capsule, mirroring iOS `serviceColor`. */
@Composable
@ReadOnlyComposable
private fun serviceColor(service: MusicService): Color = when (service) {
    MusicService.SPOTIFY -> CorusColors.SpotifyGreen
    MusicService.APPLE_MUSIC -> CorusColors.AppleMusicPink
    MusicService.TIDAL -> CorusColors.Tidal
    MusicService.YOUTUBE_MUSIC -> CorusColors.YouTubeMusicRed
    MusicService.QOBUZ -> CorusColors.Text
    MusicService.DEEZER -> CorusColors.DeezerPurple
    MusicService.AUDIOMACK -> Color(0xFFFFA000)
}

/**
 * Foreground for a filled service capsule. TIDAL's fill is monochrome and
 * inverts per theme, so its text must invert too; the colored fills keep white
 * text. Mirrors iOS `serviceTextColor`.
 */
@Composable
@ReadOnlyComposable
private fun serviceTextColor(service: MusicService): Color =
    if (service == MusicService.TIDAL) CorusColors.TidalText else Color.White

/**
 * Resolve the album id backing the song page's "Go to Album" menu row + the
 * tappable album line. Prefers the route hint (search/catalog rows carry a
 * Spotify album id); otherwise falls back to the first loaded post that
 * denormalizes one — scanning ALL posts (not just the first) so a post missing
 * the id (older / `am:` / `sc:`) doesn't hide the link. Mirrors the artist-id
 * fallback: an artist-page "Popular" tap arrives Apple-sourced with no album
 * id, but its posts carry one. Returns null when no source has one (link/row
 * stays hidden). Blank strings are treated as absent.
 */
internal fun resolveSongAlbumId(routeAlbumId: String?, posts: List<CymbalPost>): String? =
    routeAlbumId?.takeIf { it.isNotBlank() }
        ?: posts.firstNotNullOfOrNull { it.track.albumId?.takeIf { id -> id.isNotBlank() } }

/**
 * Apple-Music identity for the folded RECORDING, chosen across every loaded
 * pressing rather than whichever one sorts first. `getSongPosts` folds all
 * pressings of one recording (by ISRC) onto this page and pins the earliest
 * poster at posts[0]; that first poster may have posted on release day, before
 * Apple indexed the track, leaving a stale `appleMusicId == ""` ("backend
 * confirmed no Apple match") on the pinned post even though later pressings
 * carry the resolved id. Apple availability is a property of the recording, so
 * prefer a resolved, viewer-reachable id from ANY pressing over that stale
 * empty-string miss — otherwise an Apple Music viewer is wrongly bounced to
 * Spotify. Same "scan all posts, don't trust just the first" shape as
 * [resolveSongAlbumId]; mirrors iOS, whose button reads the freshly-resolved
 * seed rather than a week-old post snapshot.
 *
 * Returns (appleMusicId, appleMusicStorefront) when some pressing resolved a
 * non-empty id, else null — meaning no pressing resolved one, so the caller
 * keeps the base track's tri-state ("" = confirmed no Apple, null = unknown).
 */
internal fun resolveRecordingAppleId(
    posts: List<CymbalPost>,
    viewerStorefront: String,
): Pair<String, String?>? {
    val tracks = posts.map { it.track }
    // A resolved id the viewer can actually open wins (Apple ids are storefront-
    // specific — a US listener can't open a Brazil-only pressing).
    tracks.firstOrNull { t ->
        !t.appleMusicId.isNullOrEmpty() && t.appleMusicReachable(from = viewerStorefront)
    }?.let { return it.appleMusicId!! to it.appleMusicStorefront }
    // Else any resolved id, even a foreign-storefront one — the storefront gate
    // in hasAppleMusicEquivalent / resolveLinkOutUrl still applies downstream, and
    // surfacing it beats dropping to a stale "" miss.
    tracks.firstOrNull { t -> !t.appleMusicId.isNullOrEmpty() }
        ?.let { return it.appleMusicId!! to it.appleMusicStorefront }
    // No pressing resolved an id -> leave the base track's tri-state untouched.
    return null
}

/**
 * Header title/artist: the tapped row's value (route) wins; the first loaded
 * post only fills a field the route didn't carry. See [resolveSongHeaderArtUrl].
 */
internal fun resolveSongHeaderText(route: String?, post: String?): String? =
    route?.takeIf { it.isNotBlank() } ?: post?.takeIf { it.isNotBlank() }

/**
 * Header cover art: the tapped row's art (route) wins; loaded posts only fill
 * in when the route carried none (deep links, notifications). Posts snapshot
 * whatever pressing each poster shared — e.g. a single whose recording was
 * later re-homed onto an album with new art — so letting the first post
 * *replace* route art made the header visibly swap covers once posts loaded.
 * Mirrors iOS, whose header renders the immutable seed track.
 */
internal fun resolveSongHeaderArtUrl(
    routeLarge: String?,
    routeSmall: String?,
    postLarge: String?,
    postSmall: String?,
): String? =
    (routeLarge?.takeIf { it.isNotBlank() }
        ?: routeSmall?.takeIf { it.isNotBlank() }
        ?: postLarge?.takeIf { it.isNotBlank() }
        ?: postSmall?.takeIf { it.isNotBlank() })
        ?.let(::collectionArtworkUrl)

private fun formatUserCount(count: Int): String {
    return when {
        count < 1000 -> "$count"
        count < 1_000_000 -> String.format("%.2fK", count / 1000.0)
        else -> String.format("%.2fM", count / 1_000_000.0)
    }
}
