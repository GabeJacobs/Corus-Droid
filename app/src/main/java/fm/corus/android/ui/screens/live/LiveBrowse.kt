package fm.corus.android.ui.screens.live

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import fm.corus.android.ui.components.CorusHeaderIconButton
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import androidx.compose.ui.platform.LocalContext
import fm.corus.android.ui.components.LocalSkipImageRevealWhenCached
import fm.corus.android.ui.components.ShimmerAsyncImage
import com.valentinilk.shimmer.shimmer
import fm.corus.android.R
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.components.rememberReducedMotion
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class LivePastRoom(val room: LiveRoom, val previews: List<LiveTrack>, val visitors: Int) {
    companion object {
        fun parse(fields: LiveFields): LivePastRoom? {
            val room = fields["room"].liveFields() ?: return null
            val id = fields.text("id").takeIf(String::isNotBlank) ?: return null
            return LivePastRoom(LiveRoom(id, room), fields.rows("previewTracks").mapNotNull(LiveTrack::parse), fields.number("visitorCount").toInt())
        }
    }
}

internal fun liveBrowseDJ(room: LiveRoom): LivePerson = room.currentDJ ?: room.current?.playedBy ?: room.host
internal fun liveBrowseLineup(room: LiveRoom): List<LivePerson> =
    (listOf(liveBrowseDJ(room), room.host) + room.djs.map(LivePerson::parse)).distinctBy { it.uid }

internal class LiveBrowsePageState {
    var rooms by mutableStateOf<List<LivePastRoom>>(emptyList())
    var cursor by mutableStateOf<LiveFields?>(null)
    var loaded by mutableStateOf(false)
    var loading by mutableStateOf(false)
    var failed by mutableStateOf(false)
    suspend fun load(vm: LiveViewModel, scope: String, query: String, reset: Boolean = false) {
        if (loading) return
        loading = true
        failed = false
        try {
            var next = if (reset) null else cursor
            val result = mutableListOf<LivePastRoom>()
            do {
                val page = vm.browseRooms(scope, query, next)
                result += page.rows("rooms").mapNotNull(LivePastRoom::parse)
                next = page["nextCursor"].liveFields()
            } while (result.isEmpty() && next != null)
            rooms = ((if (reset) emptyList() else rooms) + result).distinctBy { it.room.id }
            cursor = next
            loaded = true
            vm.event("browse_loaded", "success", scope)
        } catch (cancelled: CancellationException) { throw cancelled }
        catch (_: Exception) { failed = true; vm.event("browse_loaded", "failed", scope) }
        finally { loading = false }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveNowScreen(onBack: () -> Unit, onProfile: (CymbalUser) -> Unit) {
    Column(Modifier.fillMaxSize().background(CorusColors.Background)) {
        TopAppBar(
            title = { LiveText(stringResource(CorusStrings.live_browse_now), CorusFont.screenTitle) },
            navigationIcon = {
                CorusHeaderIconButton(onBack, Icons.AutoMirrored.Filled.ArrowBack, stringResource(CorusStrings.common_back))
            },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = CorusColors.Background),
            windowInsets = WindowInsets(0, 0, 0, 0),
        )
        LiveBrowseScreen("", rememberLazyGridState(), isActive = true, liveOnly = true, onProfile = onProfile)
    }
}

@Composable
internal fun LiveBrowseScreen(
    query: String, listState: LazyGridState, isActive: Boolean, refreshID: Int = 0, searchResults: Boolean = false,
    liveOnly: Boolean = false, onViewAll: () -> Unit = {},
    onProfile: (CymbalUser) -> Unit = {},
) {
    val live = LocalLiveNavigation.current ?: return
    val vm = live.viewModel
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val ui by vm.state.collectAsState()
    val signedIn = ui.uid != null
    val normalized = query.trim()
    // Restore the scope alongside the grid when Back recreates the browse page.
    var mine by rememberSaveable(ui.uid) { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var rosterRoom by remember(ui.uid) { mutableStateOf<LiveDiscoverySnapshotEntry?>(null) }
    val scope = if (mine && !searchResults) "mine" else "past"
    val model = remember(ui.uid, scope, normalized) { vm.browseModel(ui.uid, scope, normalized) }
    val activeSnapshot = remember(ui.uid, normalized) { vm.discoverySnapshotModel(ui.uid, normalized) }
    val touchingGrid = remember(listState) { mutableStateOf(false) }
    val canPresentSnapshot by rememberUpdatedState {
        isActive && resumed && !listState.isScrollInProgress && !touchingGrid.value && rosterRoom == null
    }
    val coroutine = rememberCoroutineScope()
    val columns = if (LocalConfiguration.current.fontScale > 1.3f || normalized.isNotBlank()) 1 else 2
    LaunchedEffect(model, isActive, signedIn) {
        if (!liveOnly && isActive && signedIn && !model.loaded) {
            if (normalized.isNotBlank()) { delay(350); vm.event("browse_searched", source = "live_browse") }
            model.load(vm, scope, normalized)
        }
    }
    LaunchedEffect(refreshID) {
        if (refreshID > 0 && isActive && signedIn) {
            vm.event("browse_refreshed", source = scope)
            launch { model.load(vm, scope, normalized, reset = true) }
            launch { activeSnapshot.load(vm, normalized, canPresentSnapshot) }
        }
    }
    LaunchedEffect(activeSnapshot, isActive, resumed, signedIn, vm.shows.enabled(ui.uid)) {
        if (isActive && resumed && signedIn) {
            if (normalized.isNotBlank()) delay(350)
            while (true) { activeSnapshot.load(vm, normalized, canPresentSnapshot); delay(20_000) }
        }
    }
    val revisionKey = ui.discovery.joinToString("|") { "${it.id}:${it.revision}:${it.status}:${it.currentDJ?.uid}" }
    var priorRevision by remember(ui.uid, normalized) { mutableStateOf(revisionKey) }
    LaunchedEffect(revisionKey, isActive, resumed) {
        if (isActive && resumed && signedIn && priorRevision != revisionKey) {
            activeSnapshot.load(vm, normalized, canPresentSnapshot)
        }
        priorRevision = revisionKey
    }
    LaunchedEffect(activeSnapshot, listState) {
        snapshotFlow { canPresentSnapshot() }.collect {
            if (canPresentSnapshot()) activeSnapshot.presentPending()
        }
    }
    LaunchedEffect(isActive) { if (isActive) vm.event("browse_viewed", source = "search_live") }
    val seenRooms = remember(ui.uid, normalized, scope) { mutableSetOf<String>() }
    LaunchedEffect(listState, isActive, ui.uid, normalized, scope) {
        if (!isActive) return@LaunchedEffect
        snapshotFlow { listState.layoutInfo.visibleItemsInfo.map { it.key.toString() } }.collect { keys ->
            keys.filter { it.startsWith("active-") || it.startsWith("past-") }.forEach { key ->
                if (seenRooms.add(key)) vm.event(
                    if (key.startsWith("active-")) "browse_room_impression" else "browse_past_room_impression",
                    source = "live_browse", roomId = key.substringAfter('-'))
            }
        }
    }
    if (!signedIn) {
        if (ui.accessResolved) LiveText(stringResource(CorusStrings.live_browse_unavailable), modifier = Modifier.padding(20.dp))
        else Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { repeat(3) { LiveBrowseSkeleton() } }
        return
    }
    val completeSnapshot = activeSnapshot.snapshot
    val active = completeSnapshot?.rooms.orEmpty()
    val showGoLive = !liveOnly && vm.shows.showsBrowseGoLive(ui.uid)
    val scheduling = vm.shows.enabled(ui.uid)
    val showViewAll = scheduling && !liveOnly && normalized.isEmpty() && active.size > 3
    val pastTitle = if (scheduling) CorusStrings.schedule_past else CorusStrings.live_browse_past
    val ownedTitle = if (scheduling) CorusStrings.schedule_your_shows else CorusStrings.live_browse_yours
    if (searchResults) {
        LiveRoomSearchResults(model, activeSnapshot, listState,
            onOpenActive = { room ->
                vm.event("browse_room_opened", source = "live_search", roomId = room.id)
                vm.join(room.id)
            },
            onOpenPast = { vm.openPastRoom(it) },
            onRetryActive = { coroutine.launch { activeSnapshot.load(vm, normalized, canPresentSnapshot) } },
            onRetryPast = { coroutine.launch { model.load(vm, "past", normalized) } },
            onLoadMore = { model.load(vm, "past", normalized) })
        return
    }
    fun openRoom(room: LiveRoom) {
        vm.event("browse_room_opened", source = "live_browse", roomId = room.id)
        vm.join(room.id)
    }
    rosterRoom?.let { entry ->
        key(entry.room.id) {
            LiveRosterPreview(
                entry = entry, vm = vm, accountID = ui.uid, close = { rosterRoom = null },
                onJoin = { rosterRoom = null; openRoom(entry.room) },
                onProfile = { person -> rosterRoom = null; onProfile(person) },
            )
        }
    }
    val hasConfirmedNoLiveRooms = completeSnapshot != null && active.isEmpty()
    val reduceMotion = rememberReducedMotion()
    // Share the initial reveal across the grid so scrolling and paging never restart it.
    val pastRoomAlpha = key(model) {
        animateFloatAsState(
            targetValue = if (model.loaded || reduceMotion) 1f else 0f,
            animationSpec = if (reduceMotion) snap() else tween(250, easing = EaseInOut),
            label = "Past Rooms reveal",
        )
    }
    val goLiveButton: @Composable () -> Unit = {
        Button(onClick = { vm.event("browse_go_live", source = "live_browse"); vm.openSetup() }, enabled = live.state.canOpenSetup,
            modifier = Modifier.minimumInteractiveComponentSize().height(32.dp),
            colors = ButtonDefaults.buttonColors(containerColor = CorusColors.Accent, contentColor = Color.White),
            shape = RoundedCornerShape(50), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp)) {
            Icon(Icons.Default.Add, null, Modifier.size(18.dp)); Spacer(Modifier.width(4.dp))
            Text(stringResource(CorusStrings.corus_live_go_live), style = CorusFont.captionMedium, fontWeight = FontWeight.SemiBold)
        }
    }
    LazyVerticalGrid(columns = GridCells.Fixed(columns), state = listState,
        modifier = Modifier.pointerInput(touchingGrid) {
            // A press can be in progress before the grid starts scrolling.
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                touchingGrid.value = true
                try {
                    do {
                        val event = awaitPointerEvent(PointerEventPass.Final)
                    } while (event.changes.any { it.pressed })
                } finally {
                    touchingGrid.value = false
                }
            }
        },
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp,
            top = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!liveOnly && !hasConfirmedNoLiveRooms) item(key = "live-actions", span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth().padding(start = 6.dp, bottom = 12.dp).heightIn(min = 20.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (active.isNotEmpty() || completeSnapshot == null) {
                    LiveBrowseDot(isActive)
                    LiveText(stringResource(CorusStrings.live_browse_now).uppercase(), CorusFont.sectionHeader, CorusColors.Secondary)
                }
                Spacer(Modifier.weight(1f))
                if (showViewAll) {
                    TextButton(onViewAll, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        LiveText(stringResource(CorusStrings.schedule_view_all), CorusFont.caption, CorusColors.Accent)
                        Icon(Icons.Default.ChevronRight, null, Modifier.size(15.dp), tint = CorusColors.Accent)
                    }
                } else if (showGoLive) goLiveButton()
            }
        }
        if (active.isNotEmpty()) {
            val shown = if (showViewAll) active.take(3) else active
            items(shown, key = { "active-${it.room.id}" }, span = { GridItemSpan(maxLineSpan) }) { entry ->
                val room = entry.room
                // Header controls are 48dp tall. Six extra dp puts their center 30dp below the card.
                Box(Modifier.padding(bottom = if (entry == shown.last()) 6.dp else 10.dp)) {
                    LiveBrowseActiveCard(
                        room, entry.peopleCount, scheduling = scheduling, previews = entry.previews, listeningFriend = entry.listeningFriend,
                        previewPeople = if (entry.rosterPreviewAvailable) ({ if (rosterRoom == null) rosterRoom = entry }) else null,
                    ) { openRoom(room) }
                }
            }
        } else if (completeSnapshot == null && !activeSnapshot.failed) {
            item(key = "active-loading", span = { GridItemSpan(maxLineSpan) }) { LiveBrowseActiveSkeleton() }
        } else if (completeSnapshot == null && activeSnapshot.failed) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                TextButton(onClick = { coroutine.launch { activeSnapshot.load(vm, normalized, canPresentSnapshot) } }) {
                    Text(stringResource(CorusStrings.live_browse_error))
                }
            }
        }
        if (liveOnly) return@LazyVerticalGrid
        if (!mine && normalized.isEmpty() && scheduling) item(key = "scheduled-rail", span = { GridItemSpan(maxLineSpan) }) {
            ShowRail(vm.shows, ui.uid!!, isActive && resumed, refreshID)
        }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    TextButton(onClick = { menu = true }, contentPadding = PaddingValues(vertical = 8.dp)) {
                        Icon(Icons.Default.History, null, Modifier.size(20.dp), tint = CorusColors.Accent)
                        Spacer(Modifier.width(4.dp))
                        LiveText(stringResource(if (mine) ownedTitle else pastTitle).uppercase(), CorusFont.sectionHeader, CorusColors.Secondary)
                        Icon(Icons.Default.ExpandMore, null, tint = CorusColors.Secondary)
                    }
                    DropdownMenu(menu, onDismissRequest = { menu = false }) {
                        listOf(false, true).forEach { own ->
                            DropdownMenuItem(text = { LiveText(stringResource(if (own) ownedTitle else pastTitle)) }, onClick = {
                                mine = own; menu = false; vm.event("browse_scope_changed", source = if (own) "mine" else "past")
                            })
                        }
                    }
                }
                if (hasConfirmedNoLiveRooms && showGoLive) goLiveButton()
            }
        }
        items(model.rooms, key = { "past-${it.room.id}" }) { entry ->
            LiveBrowsePastCard(entry, Modifier.padding(bottom = 12.dp).graphicsLayer { alpha = pastRoomAlpha.value }) {
                vm.openPastRoom(entry.room)
            }
        }
        if ((!model.loaded && !model.failed) || model.cursor != null && !model.failed) {
            items(if (columns == 2) 4 else 3, key = { "loading-$it" }) { index ->
                Box(Modifier.padding(bottom = 12.dp)) { LiveBrowseSkeleton() }
                if (index == 0) LaunchedEffect(model, isActive, model.cursor, model.loaded) {
                    if (isActive && model.loaded && model.cursor != null) {
                        snapshotFlow { listState.layoutInfo.visibleItemsInfo.any { it.key == "loading-0" } }
                            .collect { visible -> if (visible && !model.loading) { vm.event("browse_pagination_requested", source = scope); model.load(vm, scope, normalized) } }
                    }
                }
            }
        }
        if (model.failed) item(span = { GridItemSpan(maxLineSpan) }) {
            TextButton(onClick = { coroutine.launch { model.load(vm, scope, normalized) } }) {
                Text(stringResource(CorusStrings.live_browse_error))
            }
        }
        if (model.loaded && model.rooms.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
            LiveText(stringResource(if (normalized.isNotBlank()) CorusStrings.live_browse_no_matches else if (mine) CorusStrings.live_browse_no_yours else CorusStrings.live_browse_no_past), color = CorusColors.Secondary)
        }
    }
}

@Composable
private fun LiveBrowseDot(active: Boolean) {
    val reduced = rememberReducedMotion()
    val pulse = if (active && !reduced) {
        val transition = rememberInfiniteTransition(label = "live status")
        val opacity by transition.animateFloat(1f, .75f, infiniteRepeatable(tween(1000), RepeatMode.Reverse), label = "live dot")
        opacity
    } else 1f
    Box(Modifier.size(8.dp).alpha(pulse).background(Color.Red, RoundedCornerShape(50)))
}

@Composable
private fun PrivateRoomLock() {
    Icon(
        Icons.Default.Lock, stringResource(R.string.live_private_room),
        modifier = Modifier.padding(end = 4.dp).size(12.dp), tint = CorusColors.Secondary,
    )
}

@Composable
internal fun LiveBrowseActiveCard(
    room: LiveRoom, people: Int?, previews: List<LiveTrack>? = null, listeningFriend: LivePerson? = null,
    previewPeople: (() -> Unit)? = null, scheduling: Boolean = false, open: () -> Unit,
) {
    val large = LocalConfiguration.current.fontScale > 1.3f
    val artworkTracks = previews ?: (listOfNotNull(room.current) + room.recent)
    val peopleLabel = stringResource(R.string.search_trending_people)
    val loadingLabel = stringResource(CorusStrings.common_loading)
    val rosterLabel = stringResource(R.string.live_preview_title)
    val dark = LocalCorusDarkTheme.current
    val countForeground = if (dark) Color(0xFFB0B0B6) else Color(0xFF74747C)
    val details: @Composable ColumnScope.() -> Unit = {
        if (scheduling && room.talkShow) {
            ShowBadge(true)
            Spacer(Modifier.height(4.dp))
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            if (room.isPrivate) {
                Box(Modifier.height(20.dp), contentAlignment = Alignment.Center) { PrivateRoomLock() }
            }
            Text(room.title, Modifier.weight(1f), color = CorusColors.Text,
                style = CorusFont.songTitle.copy(fontSize = 15.sp, lineHeight = 20.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Spacer(Modifier.width(8.dp))
            val localizedCount = people?.let { java.text.NumberFormat.getIntegerInstance().format(it) }
            val countContent: @Composable () -> Unit = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    modifier = Modifier.background(
                        CorusColors.Accent.copy(alpha = if (dark) .16f else .09f), RoundedCornerShape(50),
                    ).padding(horizontal = 6.dp, vertical = 2.dp).widthIn(min = 26.dp),
                ) {
                    Icon(Icons.Default.Person, null, tint = countForeground, modifier = Modifier.size(12.dp))
                    if (localizedCount != null) Text(localizedCount, style = CorusFont.captionMedium, color = countForeground)
                    else Box(Modifier.size(12.dp, 10.dp).background(CorusColors.Skeleton, RoundedCornerShape(3.dp)))
                    if (previewPeople != null) Icon(Icons.Default.ExpandMore, null, tint = countForeground, modifier = Modifier.size(12.dp))
                }
            }
            if (previewPeople != null) {
                Box(
                    Modifier.clickable(role = Role.Button, onClick = previewPeople)
                        .semantics { contentDescription = listOfNotNull(rosterLabel, localizedCount).joinToString(", ") }
                        .widthIn(min = 48.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(Modifier.clearAndSetSemantics {}) { countContent() }
                }
            } else {
                Box(Modifier.clearAndSetSemantics { contentDescription = localizedCount?.let { "$it $peopleLabel" } ?: loadingLabel }) {
                    countContent()
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        val talking = room.voiceMode == "talk"
        val lineup = if (talking) (listOf(room.host) + room.djs.map(LivePerson::parse)).distinctBy { it.uid }
            else liveBrowseLineup(room)
        val featured = if (talking) lineup.singleOrNull() else liveBrowseDJ(room)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.height(38.dp), horizontalArrangement = Arrangement.spacedBy((-11).dp)) {
                lineup.take(3).forEachIndexed { index, person ->
                    Box(Modifier.zIndex((10 - index).toFloat()).padding(bottom = 4.dp)) {
                        val isFeatured = person.uid == featured?.uid
                        LiveAvatar(person, 30.dp, ring = true, ringPadding = 2.dp,
                            ringColor = if (isFeatured) CorusColors.Accent else CorusColors.CardBackground)
                        if (isFeatured) Text(stringResource(CorusStrings.corus_live_live),
                            Modifier.align(Alignment.BottomCenter).offset(y = 5.dp).background(CorusColors.Accent, RoundedCornerShape(4.dp)).padding(horizontal = 3.dp),
                            style = CorusFont.caption.copy(fontSize = 8.sp, fontWeight = FontWeight.ExtraBold), color = Color.White)
                    }
                }
                if (lineup.size > 3) Box(Modifier.padding(2.dp).size(30.dp)
                    .background(CorusColors.CardBackground, CircleShape), contentAlignment = Alignment.Center) {
                    LiveText("+${lineup.size - 3}", CorusFont.captionMedium, CorusColors.Secondary)
                }
            }
            Column {
                if (featured != null) {
                    Text("@${featured.username.trimStart('@')}", style = CorusFont.body.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold), color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (talking) Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(12.dp), tint = CorusColors.Accent)
                    LiveText(stringResource(when {
                        talking -> CorusStrings.live_browse_talking
                        room.current != null -> R.string.corus_live_djing_now
                        else -> CorusStrings.live_dj_label
                    }), CorusFont.caption, if (talking) CorusColors.Accent else CorusColors.Secondary)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        if (listeningFriend != null) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                LiveAvatar(listeningFriend, 15.dp)
                LiveText(stringResource(R.string.live_preview_person_listening, "@${listeningFriend.username.trimStart('@')}"),
                    CorusFont.caption, CorusColors.Secondary, lines = 1)
            }
        } else {
            LiveText(stringResource(CorusStrings.live_room_created_by, "@${(room.creator ?: room.host).username.trimStart('@')}"),
                CorusFont.caption, CorusColors.Secondary, lines = 1)
        }
    }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CorusColors.CardBackground).clickable(onClick = open).padding(12.dp)) {
        if (large) { LiveBrowseArtwork(room, artworkTracks, Modifier.size(96.dp)); Spacer(Modifier.height(10.dp)); details() }
        else Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            LiveBrowseArtwork(room, artworkTracks, Modifier.size(96.dp))
            Column(Modifier.weight(1f), content = details)
        }
    }
}

/** Fade individual downloaded covers without animating the room or its layout. */
@Composable
private fun LiveBrowseRemoteArtwork(
    model: String?, contentDescription: String?, modifier: Modifier,
    contentScale: ContentScale = ContentScale.Crop,
) {
    if (rememberReducedMotion()) {
        val context = LocalContext.current
        val request = remember(context, model) {
            ImageRequest.Builder(context).data(model).crossfade(false).build()
        }
        AsyncImage(request, contentDescription, modifier.background(CorusColors.Skeleton), contentScale = contentScale)
    } else {
        CompositionLocalProvider(LocalSkipImageRevealWhenCached provides true) {
            ShimmerAsyncImage(model, contentDescription, modifier, contentScale = contentScale,
                skipFadeOnMemoryCache = true)
        }
    }
}

@Composable
internal fun LiveBrowseArtwork(room: LiveRoom, tracks: List<LiveTrack>, modifier: Modifier) {
    val urls = tracks.mapNotNull { it.song.liveDisplayArtwork }.distinct().take(4)
    Box(modifier.clip(RoundedCornerShape(10.dp)).background(CorusColors.Accent.copy(alpha = .07f))) {
        when {
            room.roomImageURL != null -> LiveBrowseRemoteArtwork(room.roomImageURL, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            urls.size == 4 -> Column(Modifier.fillMaxSize()) {
                urls.chunked(2).forEach { row -> Row(Modifier.weight(1f)) {
                    row.forEach { LiveBrowseRemoteArtwork(it, null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Fit) }
                } }
            }
            urls.isNotEmpty() -> {
                LiveBrowseRemoteArtwork(urls.first(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                Row(Modifier.align(Alignment.BottomEnd).padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    urls.drop(1).forEach { LiveBrowseRemoteArtwork(it, null,
                        Modifier.size(30.dp).clip(RoundedCornerShape(4.dp))
                            .border(2.dp, CorusColors.CardBackground, RoundedCornerShape(4.dp)),
                        contentScale = ContentScale.Fit) }
                }
            }
            else -> Icon(Icons.Default.MusicNote, null, Modifier.size(28.dp).align(Alignment.Center), tint = CorusColors.Accent)
        }
        if (room.featured && !room.isPrivate) Box(Modifier.align(Alignment.TopCenter).padding(top = 5.dp)) { ShowBadge(false) }
    }
}

@Composable
internal fun LiveBrowsePastCard(entry: LivePastRoom, modifier: Modifier = Modifier, open: () -> Unit) {
    Column(modifier.fillMaxWidth().clickable(onClick = open), verticalArrangement = Arrangement.spacedBy(3.dp)) {
        // Same 104dp artwork band as the iOS archive grid.
        val covers = entry.previews.mapNotNull { it.song.liveDisplayArtwork }.distinct().take(2)
        Box(Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(12.dp)).background(CorusColors.Accent.copy(alpha = .07f))) {
            if (entry.room.roomImageURL != null) {
                LiveBrowseRemoteArtwork(entry.room.roomImageURL, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                covers.firstOrNull()?.let { url ->
                    LiveBrowseRemoteArtwork(url, null, Modifier.align(Alignment.BottomEnd).padding(8.dp).size(32.dp)
                        .clip(RoundedCornerShape(5.dp)), contentScale = ContentScale.Fit)
                }
            } else if (covers.isNotEmpty()) Row(Modifier.fillMaxSize()) {
                covers.forEach { LiveBrowseRemoteArtwork(it, null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Crop) }
            } else Icon(Icons.Default.MusicNote, null, Modifier.size(28.dp).align(Alignment.Center), tint = CorusColors.Accent)
        }
        Spacer(Modifier.height(5.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (entry.room.isPrivate) PrivateRoomLock()
            Text(entry.room.title, style = CorusFont.songTitle.copy(fontSize = 15.sp), color = CorusColors.Text, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        LiveText(stringResource(CorusStrings.live_room_created_by, "@${(entry.room.creator ?: entry.room.host).username.trimStart('@')}"), CorusFont.caption, CorusColors.Secondary, lines = 1)
        Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Person, null, Modifier.size(12.dp), tint = CorusColors.Secondary)
            Spacer(Modifier.width(3.dp)); LiveText(java.text.NumberFormat.getIntegerInstance().format(entry.visitors), CorusFont.caption, CorusColors.Secondary)
            Spacer(Modifier.weight(1f))
            val locale = LocalConfiguration.current.locales[0]
            val datePattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "MMMd")
            LiveText(java.text.SimpleDateFormat(datePattern, locale).format(java.util.Date(entry.room.endedAt)), CorusFont.caption, CorusColors.Secondary)
        }
    }
}

@Composable
private fun LiveBrowseActiveSkeleton() {
    val reduced = rememberReducedMotion()
    Row((if (reduced) Modifier else Modifier.shimmer()).fillMaxWidth().clearAndSetSemantics {}
        .clip(RoundedCornerShape(16.dp)).background(CorusColors.CardBackground).padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(96.dp).clip(RoundedCornerShape(10.dp)).background(CorusColors.Skeleton))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.fillMaxWidth().height(16.dp).background(CorusColors.Skeleton, RoundedCornerShape(3.dp)))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(30.dp).background(CorusColors.Skeleton, RoundedCornerShape(50)))
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Box(Modifier.fillMaxWidth().height(14.dp).background(CorusColors.Skeleton, RoundedCornerShape(3.dp)))
                    Box(Modifier.fillMaxWidth(.7f).height(11.dp).background(CorusColors.Skeleton, RoundedCornerShape(3.dp)))
                }
            }
            Box(Modifier.fillMaxWidth(.85f).height(12.dp).background(CorusColors.Skeleton, RoundedCornerShape(3.dp)))
        }
    }
}

@Composable
private fun LiveBrowseSkeleton() {
    val reduced = rememberReducedMotion()
    Column((if (reduced) Modifier else Modifier.shimmer()).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Box(Modifier.fillMaxWidth().height(104.dp).clip(RoundedCornerShape(12.dp)).background(CorusColors.Skeleton))
        Box(Modifier.fillMaxWidth(.85f).height(16.dp).background(CorusColors.Skeleton, RoundedCornerShape(3.dp)))
        Box(Modifier.fillMaxWidth(.65f).height(12.dp).background(CorusColors.Skeleton, RoundedCornerShape(3.dp)))
        Row(Modifier.fillMaxWidth()) {
            Box(Modifier.size(28.dp, 12.dp).background(CorusColors.Skeleton)); Spacer(Modifier.weight(1f))
            Box(Modifier.size(42.dp, 12.dp).background(CorusColors.Skeleton))
        }
    }
}
