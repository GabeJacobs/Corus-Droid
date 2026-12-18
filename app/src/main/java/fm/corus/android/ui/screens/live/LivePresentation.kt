package fm.corus.android.ui.screens.live

import fm.corus.android.ui.components.MarqueeText
import com.google.firebase.functions.FirebaseFunctionsException
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import fm.corus.android.localization.CorusStrings
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.ui.draw.alpha
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.anchoredDraggable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.navigation.NavDestination.Companion.hasRoute
import fm.corus.android.ui.navigation.LiveSetlistRoute
import fm.corus.android.ui.navigation.SongDetailRoute
import androidx.navigation.NavHostController
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import fm.corus.android.R
import fm.corus.android.data.model.MusicService
import fm.corus.android.domain.AppleMusicPlayback
import fm.corus.android.domain.SpotifyPlaybackService
import fm.corus.android.service.DeepLinkDestination
import fm.corus.android.service.ReviewPromptManager
import fm.corus.android.ui.components.ComposePlusButton
import fm.corus.android.ui.components.MiniPlayerProgressHeight
import fm.corus.android.ui.components.rememberReducedMotion
import fm.corus.android.ui.components.parityCopy
import fm.corus.android.ui.components.blockTouchPassthrough
import fm.corus.android.ui.player.PlayerExpansionState
import fm.corus.android.ui.player.rememberPlayerExpansionState
import fm.corus.android.ui.player.PlayerSheetValue
import fm.corus.android.ui.player.miniOpacity
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusContentTheme
import fm.corus.android.ui.theme.CorusFont
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

internal data class LiveNavigation(
    val state: LiveNavigationState,
    val viewModel: LiveViewModel,
    val post: (Boolean) -> Unit,
    val postBook: (() -> Unit)? = null,
)

internal data class LiveNavigationState(
    val access: LiveAccess?,
    val roomCoversFeed: Boolean,
    val discovery: List<LiveRoom>,
    val discoveryListenerCounts: Map<String, Int>,
    val discoveryPeopleCounts: Map<String, Int> = emptyMap(),
    val trendingRooms: List<LiveRoom>,
    val showGoLive: Boolean,
    val canOpenSetup: Boolean,
    val mixedSaves: List<LiveSaveItem>?,
    val mixedSavesLoading: Boolean,
    val mixedSavesHasMore: Boolean,
    val mixedSavesFailed: Boolean,
    val ownPrivateRoomPreview: LiveRoom? = null,
    val currentRoom: LiveRoom? = null,
    val discoveryResolved: Boolean = true,
)

internal val LocalLiveNavigation = compositionLocalOf<LiveNavigation?> { null }

@Composable
internal fun rememberLiveRoomExpansion(state: LiveUiState): PlayerExpansionState = key(state.room?.id) {
    // The entrance already covers the feed. Replace it with a full room on the
    // first frame, rather than exposing the feed while a collapsed panel opens.
    // Only a different room resets this state; reopening a minimized room still animates.
    rememberPlayerExpansionState(initiallyExpanded = state.room != null && !state.minimized)
}

@Composable
internal fun LiveCreateButton(onDefault: () -> Unit, modifier: Modifier = Modifier) {
    val live = LocalLiveNavigation.current
    if (live == null) {
        ComposePlusButton(onClick = onDefault, modifier = modifier)
        return
    }
    var menu by remember { mutableStateOf(false) }
    var handingOffToLive by remember { mutableStateOf(false) }
    Box(modifier) {
        ComposePlusButton(onClick = {
            if (live.state.showGoLive && live.state.canOpenSetup) live.viewModel.preloadFirstSong()
            handingOffToLive = false
            menu = true
        })
        if (!handingOffToLive) DropdownMenu(menu, { menu = false }) {
            DropdownMenuItem(
                { LiveText(stringResource(CorusStrings.destination_song_label)) }, { menu = false; live.post(false) },
                leadingIcon = { Icon(Icons.Default.MusicNote, null) },
            )
            DropdownMenuItem(
                { LiveText(stringResource(CorusStrings.corus_live_film)) }, { menu = false; live.post(true) },
                leadingIcon = { Icon(Icons.Default.Movie, null) },
            )
            live.postBook?.let { postBook ->
                DropdownMenuItem(
                    { LiveText(stringResource(CorusStrings.native_909cb81127c5)) }, { menu = false; postBook() },
                    leadingIcon = { Icon(Icons.Default.Book, null) },
                )
            }
            if (live.state.showGoLive) DropdownMenuItem(
                { LiveText(stringResource(CorusStrings.corus_live_go_live)) },
                { handingOffToLive = true; menu = false; live.viewModel.openSetup() },
                enabled = live.state.canOpenSetup,
                leadingIcon = { Icon(Icons.Default.Sensors, null) },
            )
        }
    }
}

/** Match the retained Feed frame when navigation recreates the room pills. */
@Composable
internal fun rememberLiveDiscoveryIdentity(source: String, rotating: Boolean): Boolean {
    var showDJNames by rememberSaveable(source) { mutableStateOf(false) }
    LaunchedEffect(rotating) {
        if (rotating) {
            while (true) {
                kotlinx.coroutines.delay(4500)
                showDJNames = !showDJNames
            }
        }
    }
    return showDJNames
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LiveDiscovery(
    source: String,
    following: Set<String>? = null,
    inSearch: Boolean = false,
    isActive: Boolean = true,
) {
    val live = LocalLiveNavigation.current ?: return
    val candidates = if (source == "trending") live.state.trendingRooms
    else live.state.discovery.filter { it.matchesFollowing(following) }
    val rooms = roomsWithDiscoveryCounts(candidates, live.state.discoveryPeopleCounts) +
        listOfNotNull(live.state.ownPrivateRoomPreview.takeIf { inSearch })
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val artworkUrls = if (lifecycle.isAtLeast(Lifecycle.State.RESUMED) && !live.state.roomCoversFeed) {
        rooms.take(3).mapNotNull { it.current?.loadingArtworkUrl }.distinct()
    } else emptyList()
    val context = LocalContext.current
    val artworkSize = with(LocalDensity.current) { LiveLoadingArtworkSize.roundToPx() }
    LaunchedEffect(artworkUrls, artworkSize) {
        val loader = SingletonImageLoader.get(context)
        artworkUrls.forEach { url ->
            loader.enqueue(ImageRequest.Builder(context).data(url).size(artworkSize).build())
        }
    }
    val reduceMotion = rememberReducedMotion()
    val rotateIdentity = isActive && lifecycle.isAtLeast(Lifecycle.State.RESUMED) &&
        rooms.any { it.customTitle.isNotBlank() }
    val showDJNames = rememberLiveDiscoveryIdentity(source, rotateIdentity)
    val duration = if (inSearch || reduceMotion || !isActive) 0 else 250
    // Seed each feed activation with its current visibility. Only changes
    // after activation should expand/collapse; switching tabs is immediate.
    val visibility = remember(source, isActive, following) {
        MutableTransitionState(rooms.isNotEmpty())
    }
    visibility.targetState = rooms.isNotEmpty()
    // Keep the last contents mounted during exit; an empty LazyRow would
    // lose its natural height before AnimatedVisibility can collapse it.
    var lastRooms by remember(source) { mutableStateOf(rooms) }
    SideEffect { if (rooms.isNotEmpty()) lastRooms = rooms }
    val displayedRooms = rooms.ifEmpty { lastRooms }
    var hide by remember { mutableStateOf<LiveRoom?>(null) }
    AnimatedVisibility(
        visibleState = visibility,
        enter = expandVertically(tween(duration), expandFrom = Alignment.Top) + fadeIn(tween(duration)),
        exit = shrinkVertically(tween(duration), shrinkTowards = Alignment.Top) + fadeOut(tween(duration)),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(top = 6.dp, bottom = if (inSearch) 6.dp else 0.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (inSearch) {
                Row(
                    Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Default.Sensors, null, tint = CorusColors.Accent, modifier = Modifier.size(24.dp))
                    LiveText(stringResource(CorusStrings.corus_live_live_now).uppercase(), CorusFont.sectionHeader, CorusColors.Secondary)
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = if (inSearch) 16.dp else 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(displayedRooms, key = { it.id }) { room ->
                    LiveDiscoveryPill(
                        room,
                        peopleCount = live.state.discoveryPeopleCounts[room.id],
                        showDJNames = showDJNames,
                        open = { live.viewModel.event("discovery_opened", source = source); live.viewModel.join(room.id) },
                        hide = { hide = room },
                    )
                }
            }
        }
    }
    hide?.let { room ->
        LiveSheet(stringResource(R.string.live_live_room), { hide = null }) {
            LiveRow(stringResource(R.string.live_hide_room), Icons.Default.VisibilityOff) {
                live.viewModel.event("discovery_hidden", source = "room_pill")
                live.viewModel.dismissDiscoveryRoom(room.id)
                hide = null
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun LiveDiscoveryPill(room: LiveRoom, peopleCount: Int?, showDJNames: Boolean, open: () -> Unit, hide: () -> Unit) {
    val djs = remember(room.djs) { room.djs.map(LivePerson::parse).filter { it.uid.isNotBlank() } }
    val customTitle = room.customTitle.trim()
    val handles = (listOf(room.host) + djs).map { "@${it.username.removePrefix("@")}" }
    val reduceMotion = rememberReducedMotion()
    val djAlpha by animateFloatAsState(
        targetValue = if (customTitle.isEmpty() || showDJNames) 1f else 0f,
        animationSpec = tween(if (reduceMotion) 0 else 300),
        label = "live discovery identity",
    )
    val liveLabel = stringResource(CorusStrings.corus_live_live)
    val fill = CorusColors.Accent.copy(alpha = if (LocalCorusDarkTheme.current) .16f else .07f)
    Row(
        Modifier.widthIn(max = 264.dp).heightIn(min = 48.dp).clip(CircleShape).background(fill)
            .combinedClickable(onClick = open, onLongClick = hide)
            .semantics { stateDescription = liveLabel }
            .padding(start = 8.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        LiveBadgedArtwork(showBadge = room.roomImageURL != null) {
            if (room.roomImageURL != null) LiveAvatar(room.host.copy(avatar = room.roomImageURL), 28.dp, ring = true, ringPadding = 2.dp, ringWidth = LiveAvatarRingStyle.MiniWidth)
            else LiveMiniAvatarStack(room)
        }
        Row(
            Modifier.weight(1f, fill = false),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                // Both identities reserve space so fading cannot resize the pill.
                Box(Modifier.clearAndSetSemantics {
                    contentDescription = (listOf(customTitle).filter { it.isNotEmpty() } + handles).joinToString(" · ")
                }) {
                    if (customTitle.isNotEmpty()) {
                        Box(Modifier.alpha(1f - djAlpha)) {
                            LiveText(customTitle, CorusFont.username, lines = 1)
                        }
                    }
                    Box(Modifier.alpha(djAlpha)) {
                        LiveDiscoveryDJNames(handles, CorusFont.username, CorusColors.Text)
                    }
                }
                room.current?.let { track ->
                    val subtitle = listOf(track.song.name, track.song.artistName).filter { it.isNotBlank() }.joinToString(" · ")
                    LiveText(subtitle, CorusFont.caption, CorusColors.Secondary, lines = 1)
                }
            }
            LiveDiscoveryPeopleCount(peopleCount)
        }
    }
}

@Composable
private fun LiveDiscoveryPeopleCount(people: Int?) {
    people?.let {
        val count = java.text.NumberFormat.getIntegerInstance().format(it)
        val peopleLabel = stringResource(R.string.search_trending_people)
        val dark = LocalCorusDarkTheme.current
        val foreground = if (dark) Color(0xFFB0B0B6) else Color(0xFF74747C)
        Row(
            Modifier.background(CorusColors.Accent.copy(alpha = if (dark) .16f else .09f), CircleShape)
                .padding(horizontal = 5.dp, vertical = 2.dp)
                .clearAndSetSemantics { contentDescription = "$count $peopleLabel" },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(Icons.Default.Person, null, Modifier.size(14.dp), tint = foreground)
            LiveText(count, CorusFont.caption.copy(fontWeight = FontWeight.Medium), foreground, lines = 1)
        }
    }
}

@Composable
private fun LiveDiscoveryDJNames(
    handles: List<String>,
    style: androidx.compose.ui.text.TextStyle,
    color: Color,
) {
    val full = handles.joinToString(" · ")
    val measurer = androidx.compose.ui.text.rememberTextMeasurer()
    androidx.compose.ui.layout.SubcomposeLayout(
        Modifier.clearAndSetSemantics { contentDescription = full },
    ) { constraints ->
        val short = if (handles.size > 2) "${handles.take(2).joinToString(" · ")} +${handles.size - 2}" else full
        fun fits(text: String) = measurer.measure(text, style = style, maxLines = 1).size.width <= constraints.maxWidth
        val label = when {
            fits(full) -> full
            fits(short) -> short
            else -> null
        }
        val child = subcompose(Unit) {
            if (label != null) LiveText(label, style, color, lines = 1)
            else Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                LiveText(handles.first(), style, color, Modifier.weight(1f, fill = false), lines = 1)
                LiveText("+${handles.size - 1}", style, color, lines = 1)
            }
        }.single().measure(constraints)
        layout(child.width, child.height) { child.placeRelative(0, 0) }
    }
}

@Composable
private fun LiveBadgedArtwork(showBadge: Boolean = true, content: @Composable () -> Unit) {
    Box(Modifier.clearAndSetSemantics {}, contentAlignment = Alignment.BottomCenter) {
        content()
        if (showBadge) LiveAvatarBadge(Modifier.offset(y = 4.dp))
    }
}

@Composable
private fun LiveAvatarBadge(modifier: Modifier, compact: Boolean = true) {
    LiveText(
        stringResource(CorusStrings.corus_live_live).uppercase(),
        CorusFont.custom(weight = 900, size = if (compact) 8 else 10).copy(letterSpacing = 0.3.sp),
        Color.White,
        modifier.clearAndSetSemantics {}.clip(CircleShape).background(Color(0xFF4774CA))
            .border(1.dp, CorusColors.Background, CircleShape)
            .padding(horizontal = if (compact) 4.dp else 6.dp, vertical = if (compact) 1.dp else 2.dp),
        lines = 1,
    )
}

@Composable
private fun LiveMiniAvatarStack(room: LiveRoom) {
    val current = liveBrowseDJ(room)
    val people = (listOf(room.host) + room.djs.map(LivePerson::parse) + current).distinctBy { it.uid }
    Row(horizontalArrangement = Arrangement.spacedBy((-9).dp)) {
        people.forEachIndexed { index, person ->
            Box(Modifier.zIndex((people.size - index).toFloat())) {
                LiveBadgedArtwork(showBadge = person.uid == current.uid) {
                    LiveAvatar(person, 28.dp, ring = true, ringPadding = 2.dp, ringWidth = LiveAvatarRingStyle.MiniWidth)
                }
            }
        }
    }
}

internal fun LiveNavigationState.roomForLiveAvatar(uid: String, now: Long): LiveRoom? {
    if (uid.isBlank()) return null
    fun matches(room: LiveRoom) = room.active(now) &&
        (room.host.uid == uid || room.djs.any { it.text("uid") == uid })
    return currentRoom?.takeIf(::matches) ?: discovery.firstOrNull(::matches)
}

@Composable
internal fun LivePostAuthorAvatar(uid: String, onProfileTap: () -> Unit, avatar: @Composable () -> Unit) {
    val live = LocalLiveNavigation.current
    val room = live?.state?.roomForLiveAvatar(uid, System.currentTimeMillis())
    if (room == null) {
        Box(Modifier.clickable(onClick = onProfileTap)) { avatar() }
        return
    }
    Box(
        Modifier.size(28.dp).drawBehind {
            val stroke = LiveAvatarRingStyle.CompactWidth.toPx()
            drawCircle(CorusColors.Accent, radius = size.minDimension / 2 + 3.dp.toPx() - stroke / 2,
                style = Stroke(stroke))
        }.clickable(role = Role.Button, onClickLabel = stringResource(R.string.live_join_room)) {
            live.viewModel.event("discovery_opened", source = "post_avatar")
            live.viewModel.join(room.id)
        },
    ) {
        avatar()
        LiveAvatarBadge(Modifier.align(Alignment.BottomCenter).offset(y = 4.dp)
            .wrapContentWidth(unbounded = true).widthIn(max = 44.dp))
    }
}

@Composable
internal fun LiveProfileAvatar(uid: String, showPhoto: () -> Unit, avatar: @Composable () -> Unit) {
    val live = LocalLiveNavigation.current
    val room = live?.state?.roomForLiveAvatar(uid, System.currentTimeMillis())
    if (room == null) {
        Box(Modifier.clickable(onClick = showPhoto)) { avatar() }
        return
    }
    val currentRoom = live.state.currentRoom
    Box(
        Modifier.drawBehind {
            // iOS strokes an 8-point larger circle inside its bounds, without
            // changing the profile photo's size or the header's layout.
            val stroke = LiveAvatarRingStyle.RegularWidth.toPx()
            drawCircle(CorusColors.Accent, radius = size.minDimension / 2 + 4.dp.toPx() - stroke / 2,
                style = Stroke(stroke))
        }.clickable(role = Role.Button,
            onClickLabel = if (room.id == currentRoom?.id) null else stringResource(R.string.live_join_room)) {
            if (room.id == currentRoom?.id) {
                showPhoto()
            } else {
                live.viewModel.event("discovery_opened", source = "profile_avatar")
                live.viewModel.join(room.id)
            }
        },
    ) {
        avatar()
        Box(Modifier.align(Alignment.BottomCenter).offset(y = 4.dp).width(58.dp), contentAlignment = Alignment.Center) {
            LiveAvatarBadge(Modifier, compact = false)
        }
    }
}

internal val LiveMiniPlayerHeight = 56.dp

@Composable
internal fun LiveMiniPlayer(
    state: LiveUiState,
    vm: LiveViewModel,
    modifier: Modifier = Modifier,
    room: LiveRoom? = state.miniPlayerRoom,
) {
    if (room == null) return
    val mounted = state.room?.id == room.id
    val isHost = room.host.uid == state.uid
    val localProfile by vm.profile.collectAsState()
    val hostProfile by produceState(localProfile?.takeIf { it.id == room.host.uid }, room.host.uid, state.uid) {
        if (!isHost) {
            value = try {
                vm.miniPlayerHostProfile(room.host.uid)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
        }
    }
    val profile = localProfile?.takeIf { it.id == room.host.uid } ?: hostProfile?.takeIf { it.id == room.host.uid }
    val now by produceState(vm.serverTime(), room.id) {
        while (true) {
            value = vm.serverTime()
            delay(500)
        }
    }
    val track = room.miniPlayerTrack(now)
    val playingDJ = if (track != null && room.voiceMode != "talk") liveBrowseDJ(room) else room.host
    val username = if (playingDJ.uid == room.host.uid) {
        profile?.username?.takeIf { it.isNotBlank() } ?: room.host.username
    } else playingDJ.username
    val djHandle = "@${username.removePrefix("@")}"
    val djs = remember(room.djs) { room.djs.map(LivePerson::parse).filter { it.uid.isNotBlank() } }
    val ready = !mounted || state.audioReady || isHost
    val canLike = mounted && state.audioReady && room.canLikeFromMiniPlayer(state.uid, now)
    val transitioning = room.pendingSkip != null
    val hasNextSong = room.nextTrack != null
    val canMute = track != null || transitioning || hasNextSong
    val canAdvance = transitioning || hasNextSong
    val showsNext = mounted && (isHost || room.currentDJ?.uid == state.uid)
    val reducedMotion = rememberReducedMotion()
    val artwork = track?.song?.takeIf { room.pausedAt == null }?.liveDisplayArtwork
    val roomTitle = room.customTitle.trim()
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var showDJName by remember(room.id, roomTitle) { mutableStateOf(false) }
    val rotateIdentity = roomTitle.isNotEmpty() && lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    LaunchedEffect(room.id, roomTitle, rotateIdentity) {
        showDJName = false
        if (rotateIdentity) {
            while (true) {
                delay(4500)
                showDJName = !showDJName
            }
        }
    }
    val identityAlpha by animateFloatAsState(
        if (roomTitle.isEmpty() || showDJName) 1f else 0f,
        tween(if (reducedMotion) 0 else 300),
        label = "Live mini player identity",
    )


    Box(modifier.fillMaxWidth().height(LiveMiniPlayerHeight).blockTouchPassthrough()) {
        Row(
            Modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.weight(1f).fillMaxHeight().clickable(
                    interactionSource = null,
                    indication = null,
                    onClick = vm::openMiniPlayer,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiveBadgedArtwork(showBadge = room.roomImageURL != null || (djs.isEmpty() && liveBrowseDJ(room).uid == room.host.uid)) {
                    if (room.roomImageURL != null) {
                        LiveAvatar(room.host.copy(avatar = room.roomImageURL), 30.dp, ring = true, ringPadding = 3.dp)
                    } else if (djs.isEmpty() && liveBrowseDJ(room).uid == room.host.uid) {
                        var showArtwork by remember(room.id, artwork, reducedMotion) { mutableStateOf(false) }
                        LaunchedEffect(room.id, artwork, reducedMotion) {
                            if (artwork == null || reducedMotion) return@LaunchedEffect
                            while (true) {
                                delay(4_000)
                                showArtwork = !showArtwork
                            }
                        }
                        val artworkAlpha by animateFloatAsState(
                            if (showArtwork && artwork != null) 1f else 0f,
                            tween(if (reducedMotion) 0 else 250),
                            label = "Live artwork",
                        )
                        Box(Modifier.size(36.dp), contentAlignment = Alignment.Center) {
                            LiveAvatar(room.host, 30.dp, ring = true, ringPadding = 3.dp,
                                modifier = Modifier.alpha(1f - artworkAlpha))
                            if (artwork != null) LiveArtwork(artwork, 34.dp, Modifier.alpha(artworkAlpha))
                        }
                    } else LiveMiniAvatarStack(room)
                }
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Box(Modifier.clearAndSetSemantics {
                        contentDescription = listOf(roomTitle, djHandle).filter { it.isNotEmpty() }.joinToString(" · ")
                    }) {
                        if (roomTitle.isNotEmpty()) {
                            LiveText(roomTitle, CorusFont.custom(weight = 800, size = 12),
                                modifier = Modifier.alpha(1f - identityAlpha), lines = 1)
                        }
                        LiveText(djHandle, CorusFont.custom(weight = 800, size = 12),
                            modifier = Modifier.alpha(identityAlpha), lines = 1)
                    }
                    MarqueeText(
                        when {
                            room.hostWaitStartsAt?.let { now >= it } == true && liveMutedHostHandle(room, state) == null -> parityCopy(stringResource(R.string.live_waiting_for_host))
                            room.voiceMode == "talk" -> liveTalkStatus(room, state).label
                            track == null -> stringResource(CorusStrings.corus_live_waiting_for_the_next_song)
                            mounted && state.isSpotifySongUnavailable -> stringResource(CorusStrings.live_not_available_on_spotify)
                            !ready -> parityCopy(stringResource(R.string.live_connect_a_streaming_provider))
                            else -> "${track.song.name} · ${track.song.artistName}"
                        },
                        CorusFont.caption, CorusColors.Secondary,
                    )
                }
            }
            if (canLike) {
                val liked = room.voiceMode != "talk" && state.hasLikedCurrentSong
                LiveLikeButton(liked, glyphSize = 20.dp, reactionOnly = room.voiceMode == "talk") { vm.heartFromMiniPlayer(room.id, room.revision) }
            }
            if (mounted && !isHost) {
                LiveIconButton(Icons.Default.Close, stringResource(CorusStrings.corus_live_leave_room), vm::leave,
                    tint = CorusColors.Text, touchSize = 44.dp, glyphSize = 20.dp)
            }
            if (mounted && isHost) {
                LiveIconButton(
                    if (state.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                    if (state.muted) stringResource(CorusStrings.corus_live_unmute_audio)
                        else stringResource(CorusStrings.corus_live_mute_audio),
                    { if (!transitioning) vm.toggleMute() },
                    enabled = canMute,
                    tint = CorusColors.Text, touchSize = 44.dp, glyphSize = 20.dp,
                )
            }
            if (showsNext) {
                LiveIconButton(Icons.Default.SkipNext, stringResource(CorusStrings.corus_live_skip_song),
                    { vm.skipFromMiniPlayer(room.id, room.revision) },
                    enabled = canAdvance,
                    tint = CorusColors.Text, touchSize = 44.dp, glyphSize = 24.dp)
            }
        }
        if (track != null && ready && room.startedAt > 0L) {
            key(room.id, room.revision) {
                val fraction = (((room.pausedAt ?: now) - room.startedAt).toFloat() / track.duration).coerceIn(0f, 1f)
                val displayed by animateFloatAsState(
                    fraction, tween(if (reducedMotion) 0 else 500, easing = LinearEasing),
                    label = "Live playback progress",
                )
                Box(
                    // Straddle the surface edge like the regular player's scrubber,
                    // covering the pixel seam where the sheet's position is rounded.
                    Modifier.align(Alignment.TopCenter).offset(y = -MiniPlayerProgressHeight / 2)
                        .fillMaxWidth().height(MiniPlayerProgressHeight).background(CorusColors.Divider)
                        .semantics { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) },
                ) {
                    Box(Modifier.fillMaxWidth(displayed.coerceIn(0f, 1f)).fillMaxHeight().background(CorusColors.Secondary))
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun LiveRoomSheet(
    room: LiveRoom,
    state: LiveUiState,
    vm: LiveViewModel,
    expansion: PlayerExpansionState,
    parkInsetPx: Float,
    showMini: Boolean,
    openProfile: (String) -> Unit,
    openSongDetails: (SongDetailRoute) -> Unit,
    showingSongDetails: Boolean,
) {
    val dragState = expansion.draggableState
    val scope = rememberCoroutineScope()
    // Minimized rooms can still publish audio.
    LiveMicrophoneScreenAwake(room, state)
    val composerState = remember(room.id, state.uid) { LiveChatComposerState() }
    BackHandler(enabled = !showingSongDetails && dragState.targetValue == PlayerSheetValue.Expanded) {
        scope.launch { expansion.collapse() }
    }

    // Park under the tab bar and app sheets, like the regular miniplayer.
    // The room moves above app content as soon as it starts expanding.
    val roomLayer = if (expansion.expansionFraction() > 0f) 9f else 1f
    BoxWithConstraints(Modifier.fillMaxSize().zIndex(roomLayer)) {
        val miniHeightPx = with(LocalDensity.current) { LiveMiniPlayerHeight.toPx() }
        val travel = (constraints.maxHeight.toFloat() - parkInsetPx - miniHeightPx).coerceAtLeast(1f)
        LaunchedEffect(travel, state.minimized) {
            expansion.updateTravel(travel)
            if (state.minimized) expansion.collapse() else expansion.expand()
        }
        LaunchedEffect(dragState, vm) {
            // Keep the room mounted through a drag and publish its mode once it reaches an anchor.
            snapshotFlow { dragState.settledValue }.drop(1).collect { value ->
                if (value == PlayerSheetValue.Collapsed) vm.minimize() else vm.expand()
            }
        }

        val fraction = expansion.expansionFraction(travel)
        val settled = dragState.settledValue
        val miniAlpha = miniOpacity(fraction, travel)
        val showFullRoom = fraction > 0f || settled == PlayerSheetValue.Expanded
        Box(
            Modifier.fillMaxSize().offset {
                val offset = dragState.offset
                val initialOffset = if (dragState.currentValue == PlayerSheetValue.Expanded) 0f else travel
                IntOffset(0, (if (offset.isNaN()) initialOffset else offset.coerceIn(0f, travel)).roundToInt())
            },
        ) {
            if (showMini && !showFullRoom) {
                Box(Modifier.fillMaxWidth().height(LiveMiniPlayerHeight).background(CorusColors.Background))
            }
            // The surface where the drag started must stay mounted until release at either anchor.
            if (showMini && (fraction < 1f || settled == PlayerSheetValue.Collapsed)) {
                LiveMiniPlayer(
                    state, vm,
                    Modifier.alpha(miniAlpha)
                        .zIndex(if (miniAlpha > 0f) 1f else 0f)
                        .anchoredDraggable(dragState, Orientation.Vertical, startDragImmediately = false),
                    room = room,
                )
            }
            if (showFullRoom) {
                CorusContentTheme(LocalCorusDarkTheme.current || state.usesDarkRoomAppearance) {
                    Box(Modifier.fillMaxSize().blockTouchPassthrough()) {
                        LiveRoomScreen(
                            room, state, vm, openProfile, openSongDetails, showingSongDetails,
                            headerAlpha = 1f - miniAlpha,
                            composerState = composerState,
                            // Chat and its horizontal pager sit outside this drag target.
                            minimizeDrag = Modifier.anchoredDraggable(
                                state = dragState,
                                orientation = Orientation.Vertical,
                                enabled = !showingSongDetails,
                                startDragImmediately = false,
                            ),
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BoxScope.LivePresentation(
    state: LiveUiState,
    vm: LiveViewModel,
    reviewPrompt: ReviewPromptManager,
    profileDetails: @Composable (String, () -> Unit) -> Unit,
    setlistNavController: NavHostController? = null,
    songDetails: @Composable (SongDetailRoute, () -> Unit) -> Unit,
    roomExpansion: PlayerExpansionState,
    parkInsetPx: Float,
    showMini: Boolean = true,
) {
    val profile by vm.profile.collectAsState()
    val setlistOpen = setlistNavController?.currentBackStack?.collectAsState()?.value.orEmpty()
        .any { it.destination.hasRoute<LiveSetlistRoute>() }
    val context = LocalContext.current
    val reviewScope = rememberCoroutineScope()
    val windowInfo = LocalWindowInfo.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val visibleRoom = state.presentedRoom
    val expandedRoom = visibleRoom?.takeUnless { state.minimized }
    val darkRoomTheme = LocalCorusDarkTheme.current || state.usesDarkRoomAppearance
    var selectedSong by remember(state.uid) { mutableStateOf<SongDetailRoute?>(null) }
    var profileUserId by remember(state.uid, visibleRoom?.id) { mutableStateOf<String?>(null) }
    LaunchedEffect(state.minimized) {
        if (state.minimized) profileUserId = null
    }
    visibleRoom?.let { room ->
        key(room.id) {
            LiveRoomSheet(
                room, state, vm, roomExpansion, parkInsetPx, showMini,
                { profileUserId = it },
                { selectedSong = it }, selectedSong != null,
            )
        }
    }
    val setupTransition = remember { MutableTransitionState(false) }
    val setupReady = state.setup != null && !state.checkingSetupAccess && !state.hostProviderRequiredForSetup
    setupTransition.targetState = setupReady
    AnimatedVisibility(
        visibleState = setupTransition,
        modifier = Modifier.fillMaxSize().zIndex(10f),
        enter = slideInVertically { it },
        exit = if (state.hosting) ExitTransition.None else slideOutVertically { it },
    ) {
        val latest = state.setup.takeIf { setupReady }
        var exitingSetup by remember { mutableStateOf(latest) }
        SideEffect { if (latest != null) exitingSetup = latest }
        (latest ?: exitingSetup)?.let {
            LiveHostSetup(
                it, profile, vm, state.progress, state.checkingSetupAccess, roomOpened = state.hosting,
                visible = latest != null, privateRoomsAvailable = state.access?.privateRooms == true, modifier = Modifier.blockTouchPassthrough(),
            )
        }
    }
    if (expandedRoom == null && (state.setup == null || state.hostProviderRequiredForSetup) && state.progress != null) {
        Box(Modifier.fillMaxSize().zIndex(10f).background(CorusColors.Background).blockTouchPassthrough()) {
            LiveLoading(state.progress, state.joiningRoom?.current, state.joiningRoom?.title, state.joinReady)
        }
    }
    if (selectedSong != null || (profileUserId != null && expandedRoom != null)) {
        CorusContentTheme(darkRoomTheme) {
            profileUserId?.takeIf { expandedRoom != null }?.let { userId ->
                profileDetails(userId) { profileUserId = null }
            }
            selectedSong?.let { route ->
                songDetails(route) { selectedSong = null }
            }
        }
    }
    state.ended?.takeIf { selectedSong == null }?.let { ended ->
        key(ended.id) {
            LiveEndedSheets(ended, vm, setlistNavController, close = {
                val current = vm.state.value
                val userId = current.endedReviewUserId
                val confirmation = vm.pendingRoomEnd(ended.id)
                vm.clearEnded()
                val activity = context as? Activity
                if (userId != null && activity != null && current.openSavedSetlist == null) {
                    reviewScope.launch {
                        if (confirmation?.await() == false) return@launch
                        withFrameNanos { }
                        withTimeoutOrNull(1_500) {
                            snapshotFlow { windowInfo.isWindowFocused }.first { it }
                        } ?: return@launch
                        reviewPrompt.requestAfterLiveRoom(activity, userId) {
                            val latest = vm.state.value
                            lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) &&
                                latest.uid == userId && latest.ended == null && latest.room == null &&
                                latest.setup == null && latest.progress == null && latest.error == null
                        }
                    }
                }
            })
        }
    }
    state.openSavedSetlist?.let { savedRoom ->
        LaunchedEffect(savedRoom, setlistNavController) {
            if (setlistNavController != null) {
                vm.cacheSetlistRoom(savedRoom)
                setlistNavController.navigate(fm.corus.android.ui.navigation.LiveSetlistRoute(savedRoom.id))
                vm.closeSavedSetlist()
            }
        }
    }
    state.playbackExitEndsShow?.let { endsRoom ->
        val hostRoom = state.room ?: state.recoverableHostRoom
        if (endsRoom && hostRoom != null) {
            LiveHostExitSheet(hostRoom, vm,
                if (state.roomSwitchConfirmation) LiveHostExitIntent.JOIN else LiveHostExitIntent.PLAY,
                close = { vm.confirmPlaybackExit(false) },
                onStepDown = { uid ->
                    vm.transferHostForExit(hostRoom.id, uid, continuingPlayback = true)
                    vm.confirmPlaybackExit(true)
                },
                onEnd = { vm.confirmPlaybackExit(true) },
            )
        } else {
        LiveConfirmation(
            if (endsRoom) stringResource(CorusStrings.corus_live_end_live) else stringResource(CorusStrings.corus_live_leave_live_room),
            if (state.goLiveExitConfirmation) stringResource(R.string.live_leave_to_host_message)
            else if (state.roomSwitchConfirmation) stringResource(CorusStrings.corus_live_switch_room_ends_show)
            else if (endsRoom) stringResource(CorusStrings.corus_live_this_will_end_the_room_for_everyone) else stringResource(CorusStrings.corus_live_leave_the_room_to_play_this_song),
            if (state.goLiveExitConfirmation) stringResource(R.string.live_leave_and_continue)
            else if (state.roomSwitchConfirmation) stringResource(CorusStrings.corus_live_end_and_join)
            else if (endsRoom) stringResource(R.string.live_end_and_play) else stringResource(CorusStrings.corus_live_leave_and_play),
            { vm.confirmPlaybackExit(false) }, { vm.confirmPlaybackExit(true) },
        )
        }
    }
    LiveDJInvitation(state, vm)
    if (state.blockedJoinPeople.isNotEmpty()) {
        LiveBlockedJoinSheet(state.blockedJoinPeople, vm::answerBlockedJoin)
    }
    state.roomJoinPrompt?.takeIf {
        state.shownInvite == null && state.progress == null && state.setup == null &&
            state.ended == null && state.openSavedSetlist == null && !setlistOpen
    }?.let { prompt ->
        val discoveredRoom = state.discovery.firstOrNull { it.id == prompt.roomId }
        val room by produceState(discoveredRoom, prompt.roomId, discoveredRoom) {
            value = discoveredRoom ?: try {
                vm.roomJoinPreview(prompt.roomId)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
        }
        LiveRoomJoinSheet(
            prompt, room?.takeIf { it.id == prompt.roomId },
            close = { vm.dismissRoomJoinPrompt(prompt) },
            join = { vm.confirmRoomJoin(prompt) },
        )
    }
    if (state.linkUpcoming) {
        AlertDialog(
            onDismissRequest = vm::clearError,
            title = { LiveText(stringResource(R.string.live_this_room_hasnt_started_yet), CorusFont.songTitle) },
            confirmButton = { TextButton(onClick = vm::clearError) { LiveText(stringResource(CorusStrings.common_ok)) } },
        )
    }
    if (state.hostProviderPrompt) {
        LiveHostProviderSheet(
            connecting = state.connectingProvider,
            hint = state.hostProviderHint,
            close = vm::dismissHostProviderPrompt,
            connect = vm::connectHostProvider,
        )
    }
    state.error?.let { error ->
        AlertDialog(
            onDismissRequest = vm::clearError,
            title = { LiveText(if (state.spotifyInstallNeeded) stringResource(CorusStrings.corus_live_spotify_is_required) else stringResource(CorusStrings.corus_live_live), CorusFont.songTitle) },
            text = { LiveText(error) },
            confirmButton = {
                TextButton(onClick = {
                    if (state.spotifyInstallNeeded) {
                        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.spotify.music"))) }
                        catch (_: ActivityNotFoundException) {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.spotify.music")))
                        }
                    }
                    vm.clearError()
                }) { LiveText(if (state.spotifyInstallNeeded) stringResource(CorusStrings.corus_live_install_spotify) else stringResource(CorusStrings.common_ok)) }
            },
            dismissButton = if (state.spotifyInstallNeeded) {
                { TextButton(onClick = vm::clearError) { LiveText(stringResource(CorusStrings.common_cancel)) } }
            } else null,
        )
    }
}

@Composable
private fun LiveConfirmation(title: String, message: String, confirm: String, cancel: () -> Unit, accept: () -> Unit) {
    LiveSheet(title, cancel) {
        LiveText(message, color = CorusColors.Secondary, modifier = Modifier.align(Alignment.CenterHorizontally))
        LivePrimary(confirm, onClick = accept)
        TextButton(onClick = cancel, modifier = Modifier.align(Alignment.CenterHorizontally)) { LiveText(stringResource(CorusStrings.common_cancel)) }
    }
}

@Composable
internal fun LiveSavedSetlistPage(
    room: LiveRoom,
    vm: LiveViewModel,
    navController: NavHostController? = null,
    close: () -> Unit,
) {
    LiveEndedSheets(room, vm, navController, close, startInSetlist = true)
}

@Composable
private fun LiveEndedSheets(
    room: LiveRoom,
    vm: LiveViewModel,
    navController: NavHostController?,
    close: () -> Unit,
    startInSetlist: Boolean = false,
) {
    val hasClubAccess by vm.fullClubAccess.collectAsState()
    val exportState by vm.state.collectAsState()
    val exportProvider = exportState.setlistExportProvider
    val supportsExport = exportProvider == fm.corus.android.data.model.MusicService.SPOTIFY ||
        exportProvider == fm.corus.android.data.model.MusicService.APPLE_MUSIC
    val showSetlist = startInSetlist
    var exporting by remember(room.id) { mutableStateOf(false) }
    var error by remember(room.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val pageState = if (startInSetlist) {
        androidx.lifecycle.viewmodel.compose.viewModel<LiveSetlistPageState>(key = "live-setlist-${room.id}")
    } else remember(room.id) { LiveSetlistPageState() }
    val fullTracks = pageState.tracks
    val fullHistoryComplete = pageState.historyComplete
    var historyFailed by remember(room.id) { mutableStateOf(false) }
    var retryHistory by remember(room.id) { mutableIntStateOf(0) }
    LaunchedEffect(room.id, retryHistory) {
        if (pageState.tracks != null && retryHistory == 0) return@LaunchedEffect
        historyFailed = false
        try {
            val result = vm.fullSetlist(room.id)
            pageState.tracks = result.first
            pageState.historyComplete = result.second
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            historyFailed = true
        }
    }
    val tracks = if (showSetlist) fullTracks.orEmpty() else fullTracks ?: room.setlist
    val listState = rememberLazyListState()
    if (showSetlist) {
        LaunchedEffect(room.id) { vm.event("setlist_viewed", source = "setlist", roomId = room.id) }
    }

    if (!showSetlist) {
        LiveSheet(stringResource(CorusStrings.corus_live_live_room_ended), close) {
            if (tracks.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().height(94.dp), contentAlignment = Alignment.Center) {
                    tracks.take(3).forEachIndexed { index, track ->
                        val position = index - (minOf(3, tracks.size) - 1) / 2f
                        LiveArtwork(track.song.albumArtURL, 76.dp, Modifier.offset(x = (45 * position).dp).rotate(position * 9))
                    }
                }
            }
            LiveText(room.title, CorusFont.username, modifier = Modifier.align(Alignment.CenterHorizontally))
            LiveText(
                if (tracks.isEmpty()) stringResource(CorusStrings.corus_live_no_songs_played_yet) else pluralStringResource(R.plurals.live_songs_played, tracks.size, tracks.size),
                CorusFont.caption, CorusColors.Secondary, Modifier.align(Alignment.CenterHorizontally),
            )
            if (tracks.isNotEmpty()) LivePrimary(stringResource(CorusStrings.corus_live_view_setlist)) { vm.openEndedSetlist(room); close() }
        }
    } else LiveSetlistPage(
        close = close,
        headerActions = { LiveSetlistHeaderActions(room, vm, close) },
    ) {
        val showDJCredit = tracks.playedTrackDJs().size > 1
        LazyColumn(Modifier.weight(1f), state = listState, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item(key = "room-${room.id}") {
                LiveBrowseSetlistHeader(room, tracks, vm, close, onProfile = { uid ->
                    navController?.navigate(fm.corus.android.ui.navigation.OtherProfileRoute(uid))
                }, loading = fullTracks == null && !historyFailed)
            }
            item(key = "export") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                    Button(
                        onClick = { vm.playSetlist(room.id, tracks) },
                        enabled = fullTracks != null && tracks.isNotEmpty(),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        modifier = Modifier.heightIn(min = 36.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent),
                    ) {
                        Icon(Icons.Default.PlayArrow, null, Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(CorusStrings.voice_note_cd_play), style = CorusFont.caption.copy(fontWeight = FontWeight.Bold))
                    }
                    if (supportsExport) Button(
                        enabled = !exporting && fullTracks != null && tracks.isNotEmpty(),
                        shape = CircleShape,
                        modifier = Modifier.heightIn(min = 36.dp),
                        border = androidx.compose.foundation.BorderStroke(0.5.dp, CorusColors.Accent.copy(alpha = .18f)),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = CorusColors.Accent.copy(alpha = .10f),
                            contentColor = CorusColors.Accent,
                            disabledContainerColor = CorusColors.Accent.copy(alpha = .05f),
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        onClick = {
                            if (!hasClubAccess) {
                                vm.requestSetlistPaywall(export = true)
                            } else if (tracks.none { !it.playsFromSource }) {
                                error = context.getString(CorusStrings.live_setlist_no_exportable_songs)
                            } else scope.launch {
                                exporting = true
                                try {
                                    val url = vm.exportSetlist(room.id)
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                } catch (cancelled: CancellationException) {
                                    throw cancelled
                                } catch (failure: Exception) {
                                    val reason = (failure as? FirebaseFunctionsException)?.details.liveFields()?.text("reason")
                                    error = context.getString(if (reason == "no_spotify_tracks") R.string.live_no_spotify_tracks
                                        else R.string.live_couldnt_export_playlist)
                                } finally {
                                    exporting = false
                                }
                            }
                        },
                    ) {
                        if (exporting) {
                            val spinnerColor = if (LocalCorusDarkTheme.current) Color(0xFF83AAF1) else CorusColors.Accent
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = spinnerColor)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.QueueMusic, null, Modifier.size(16.dp), tint = CorusColors.Accent)
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = stringResource(if (exporting) R.string.live_exporting else CorusStrings.corus_live_export_playlist),
                            style = CorusFont.caption.copy(fontWeight = FontWeight.Bold),
                            color = CorusColors.Accent,
                        )
                    }
                }
            }
            if (historyFailed) item {
                TextButton(onClick = { retryHistory++ }) { Text(stringResource(CorusStrings.live_browse_error)) }
            } else if (fullTracks == null) items(5) {
                fm.corus.android.ui.components.SkeletonSongRow()
            }
            if (fullHistoryComplete == false) item {
                LiveText(stringResource(CorusStrings.corus_live_showing_the_most_recent_songs), CorusFont.caption, CorusColors.Secondary)
            }
            items(tracks) { track ->
                LiveTrackRow(track, showLikes = true, saveCount = maxOf(room.savesFor(track.playRevision), track.saveCount ?: 0),
                    showDJCredit = showDJCredit,
                    onTrack = {
                    vm.event("setlist_song_opened", source = "setlist", roomId = room.id)
                    navController?.navigate(track.song.withLiveDisplayArtwork().toSongDetailRoute().copy(
                        setlistRoomId = room.id.takeIf { track.playRevision > 0 },
                        setlistPlayRevision = track.playRevision.takeIf { it > 0 },
                    ))
                })
            }
        }
    }
    error?.let { message ->
        AlertDialog(
            onDismissRequest = { error = null },
            title = { LiveText(stringResource(R.string.live_couldnt_export_playlist), CorusFont.songTitle) },
            text = { LiveText(message) },
            confirmButton = { TextButton(onClick = { error = null }) { LiveText(stringResource(CorusStrings.common_ok)) } },
        )
    }
}


@Composable
private fun LiveHostProviderSheet(
    connecting: MusicService?,
    hint: String?,
    close: () -> Unit,
    connect: (MusicService) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val spotifyInstalled = remember(context, lifecycleState) { SpotifyPlaybackService.isSpotifyAppInstalled(context) }
    val appleAvailable = AppleMusicPlayback.isAvailable()
    LiveSheet(
        title = stringResource(R.string.live_host_provider_title),
        close = close,
        showCloseButton = true,
        dismissEnabled = connecting == null,
    ) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            LiveText(
                hint ?: stringResource(if (appleAvailable) R.string.live_host_provider_body else R.string.live_host_provider_spotify_body),
                color = CorusColors.Secondary,
            )
            HostProviderRow(
                label = stringResource(if (spotifyInstalled) CorusStrings.music_service_spotify_sign_in else CorusStrings.corus_live_install_spotify),
                logo = R.drawable.spotify_logo,
                enabled = connecting == null,
                busy = connecting == MusicService.SPOTIFY,
            ) {
                if (spotifyInstalled) {
                    connect(MusicService.SPOTIFY)
                } else {
                    try {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.spotify.music")))
                    } catch (_: ActivityNotFoundException) {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=com.spotify.music")))
                    }
                }
            }
            if (appleAvailable) {
                HostProviderRow(
                    label = stringResource(R.string.settings_connect_apple_music),
                    logo = R.drawable.apple_music_logo,
                    enabled = connecting == null,
                    busy = connecting == MusicService.APPLE_MUSIC,
                ) { connect(MusicService.APPLE_MUSIC) }
            }
        }
    }
}

@Composable
private fun HostProviderRow(label: String, logo: Int, enabled: Boolean, busy: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .alpha(if (enabled || busy) 1f else .55f)
            .clip(RoundedCornerShape(14.dp))
            .background(CorusColors.SheetControlBackground)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(logo), contentDescription = null, modifier = Modifier.size(26.dp))
        LiveText(
            if (busy) stringResource(R.string.live_connecting_spotify) else label,
            CorusFont.body.copy(fontWeight = FontWeight.Bold),
            modifier = Modifier.weight(1f),
        )
        if (busy) {
            CircularProgressIndicator(Modifier.size(18.dp), color = CorusColors.Accent, strokeWidth = 2.dp)
        } else {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = CorusColors.Secondary, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
internal fun LiveProviderButton(
    label: String,
    logo: Int,
    modifier: Modifier,
    enabled: Boolean,
    busy: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier.alpha(if (enabled || busy) 1f else .55f)
            .clip(CircleShape)
            .background(CorusColors.Background)
            .border(.5.dp, CorusColors.Divider, CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .heightIn(min = 50.dp)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(23.dp), contentAlignment = Alignment.Center) {
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), color = CorusColors.Accent, strokeWidth = 2.dp)
            else Image(painterResource(logo), contentDescription = null, modifier = Modifier.fillMaxSize())
        }
        LiveText(label, CorusFont.bodyMedium)
    }
}

@Composable
internal fun GroupInviteJoinSheet(name: String, avatarURLs: List<String>, close: () -> Unit, join: () -> Unit) {
    LiveSheet(
        title = "Join this group chat?",
        close = close,
        showCloseButton = true,
        horizontalContentPadding = 16.dp,
    ) {
        Box(Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp)) {
            if (avatarURLs.isEmpty()) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).background(CorusColors.Text.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    LiveText(name.take(name.offsetByCodePoints(0, 1)).uppercase(),
                        CorusFont.body.copy(fontWeight = FontWeight.Bold), CorusColors.Text)
                }
            } else {
                fm.corus.android.ui.screens.messaging.GroupAvatarLayout(avatarURLs.size, 56.dp) { index, size ->
                    fm.corus.android.ui.components.UserAvatarView(avatarURL = avatarURLs[index], size = size)
                }
            }
        }
        LiveInviteMessage(name, name)
        LivePrimary("Join", onClick = join)
        TextButton(onClick = close, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            LiveText(stringResource(R.string.live_dj_invitation_decline), CorusFont.body.copy(fontWeight = FontWeight.Bold),
                CorusColors.Secondary)
        }
    }
}

@Composable
internal fun LiveRoomJoinSheet(
    prompt: DeepLinkDestination.LiveRoom,
    room: LiveRoom?,
    close: () -> Unit,
    join: () -> Unit,
) {
    val host = room?.host ?: LivePerson("", prompt.hostName.orEmpty(), null)
    val hostName = room?.hostHandle ?: host.username
    LiveSheet(
        title = stringResource(R.string.live_join_room_prompt),
        close = close,
        showCloseButton = true,
        horizontalContentPadding = 16.dp,
    ) {
        val avatarModifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp)
        if (room != null) {
            LiveAvatar(
                host.copy(username = host.username.removePrefix("@")),
                56.dp,
                modifier = avatarModifier,
            )
        } else {
            // A share link can arrive before discovery has the host metadata.
            // Match LiveAvatar's image-loading circle until the room is known.
            Box(avatarModifier.size(56.dp).clip(CircleShape)
                .background(CorusColors.Text.copy(alpha = 0.16f)))
        }
        if (hostName.isNotBlank() && room?.status != "ended") {
            LiveInviteMessage(stringResource(R.string.live_notification_preview_title, hostName), hostName)
        }
        LivePrimary(stringResource(R.string.live_join_room), onClick = join)
        TextButton(onClick = close, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            LiveText(stringResource(CorusStrings.common_cancel), CorusFont.body.copy(fontWeight = FontWeight.Bold),
                CorusColors.Secondary)
        }
    }
}

@Composable
private fun LiveInviteMessage(message: String, name: String) {
    val nameColor = CorusColors.Text
    Text(
        buildAnnotatedString {
            append(message)
            val start = message.indexOf(name)
            if (name.isNotBlank() && start >= 0) {
                addStyle(SpanStyle(color = nameColor, fontWeight = FontWeight.Bold), start, start + name.length)
            }
        },
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        style = CorusFont.body,
        color = CorusColors.Secondary,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun LiveBlockedJoinSheet(people: List<LivePerson>, answer: (Boolean) -> Unit) {
    var revealed by remember(people.map { it.uid }) { mutableStateOf(false) }
    LiveSheet(
        title = stringResource(if (people.size == 1) CorusStrings.live_blocked_join_title else CorusStrings.live_blocked_join_title_plural),
        close = { answer(false) },
    ) {
        LiveText(stringResource(CorusStrings.live_blocked_join_body), color = CorusColors.Secondary)
        if (revealed) {
            Column(Modifier.fillMaxWidth().heightIn(max = 220.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                people.forEach { person ->
                    LiveText(person.username.takeIf { it.isNotBlank() }?.let { "@${it.removePrefix("@")}" }
                        ?: stringResource(CorusStrings.live_blocked_join_unknown_user), CorusFont.body.copy(fontWeight = FontWeight.Bold))
                }
            }
        } else {
            TextButton(onClick = { revealed = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
                LiveText(stringResource(CorusStrings.live_blocked_join_show_who), color = CorusColors.Accent)
            }
        }
        LivePrimary(stringResource(CorusStrings.live_blocked_join_anyway)) { answer(true) }
        TextButton(onClick = { answer(false) }, modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp)) {
            LiveText(stringResource(CorusStrings.common_cancel))
        }
    }
}

@Composable
private fun LiveDJInvitation(state: LiveUiState, vm: LiveViewModel) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val push = state.pendingInvitePush
    val candidate = if (push == null && state.shownInvite == null) {
        state.invites.firstOrNull {
            (state.room == null || state.room.id == it.text("roomId")) &&
                it.number("expiresAt") > vm.serverTime() && it.inviteKey() !in state.seenInviteKeys
        }
    } else null
    val canPresent = lifecycle.isAtLeast(Lifecycle.State.RESUMED) && state.access?.collaboration == true &&
        state.progress == null && !state.joiningInvite && state.roomJoinPrompt == null
    LaunchedEffect(vm, state.uid, canPresent, push, candidate) {
        if (canPresent && (push != null || candidate != null)) vm.presentPendingInvite(push, candidate)
    }

    val invite = state.shownInvite ?: return
    val joining = state.joiningInvite
    LaunchedEffect(invite.inviteKey(), joining) {
        if (!joining) {
            delay((invite.number("expiresAt") - vm.serverTime()).coerceAtLeast(0))
            vm.closeInvite()
        }
    }

    val fromCoDJ = invite.text("inviterId").isNotBlank()
    val senderId = invite.text("inviterId").ifBlank { invite.text("hostId") }
    val senderName = invite.text("inviterName").ifBlank { invite.text("hostName") }.removePrefix("@")
    val senderAvatar = invite.text(if (fromCoDJ) "inviterAvatar" else "hostAvatar")
    val avatar by produceState(senderAvatar, senderId, senderAvatar) {
        value = senderAvatar
        if (senderAvatar.isBlank() && senderId.isNotBlank()) {
            val profile = try {
                vm.miniPlayerHostProfile(senderId)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                null
            }
            value = profile?.avatarThumbURL ?: profile?.avatarURL.orEmpty()
        }
    }
    val inAnotherRoom = state.room?.id?.let { it != invite.text("roomId") } == true
    LiveSheet(
        title = stringResource(R.string.live_dj_invitation_title),
        close = vm::closeInvite,
        dismissEnabled = !joining,
        horizontalContentPadding = 16.dp,
    ) {
        LiveAvatar(
            LivePerson(senderId, senderName, avatar.ifBlank { null }),
            56.dp,
            modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 12.dp),
        )
        val message = stringResource(
            if (fromCoDJ) R.string.live_dj_invitation_from_codj else R.string.live_dj_invitation_from_host,
            senderName.ifBlank { stringResource(R.string.live_dj_invitation_host_fallback) },
        )
        LiveInviteMessage(message, senderName)
        val help = state.inviteError ?: R.string.live_dj_invitation_other_room.takeIf { inAnotherRoom }
        help?.let {
            Text(
                stringResource(it),
                modifier = Modifier.fillMaxWidth(),
                style = CorusFont.caption,
                color = CorusColors.Secondary,
                textAlign = TextAlign.Center,
            )
        }
        LivePrimary(
            stringResource(if (joining) R.string.live_dj_invitation_joining else R.string.live_dj_invitation_join),
            enabled = !joining && !inAnotherRoom,
        ) { vm.inviteDecision(invite, true) }
        TextButton(
            onClick = { vm.inviteDecision(invite, false) },
            enabled = !joining,
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
        ) {
            LiveText(
                stringResource(R.string.live_dj_invitation_decline),
                CorusFont.body.copy(fontWeight = FontWeight.Bold),
                LiveRed.copy(alpha = if (joining) .4f else 1f),
            )
        }
    }
}
