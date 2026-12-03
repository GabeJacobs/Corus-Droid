package fm.corus.android.ui.screens.live

import android.os.SystemClock
import android.util.LruCache
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import com.google.firebase.functions.FirebaseFunctionsException
import fm.corus.android.R
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.screens.feed.CorusUserListRow
import fm.corus.android.ui.screens.feed.CorusUserListSkeletonRow
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import kotlin.math.ceil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val rosterReuseWindowMs = 10_000L

internal data class LiveRosterPage(
    val djs: List<CymbalUser>,
    val followed: List<CymbalUser>,
    val listeners: List<CymbalUser>,
)

internal class LiveRosterCache {
    private data class Cached(val page: LiveRosterPage, val savedAt: Long)
    private val pages = LruCache<Pair<String, String>, Cached>(16)

    fun page(key: Pair<String, String>, now: Long = SystemClock.elapsedRealtime()): LiveRosterPage? =
        pages.get(key)?.takeIf { now - it.savedAt < rosterReuseWindowMs }?.page

    fun store(key: Pair<String, String>, page: LiveRosterPage, now: Long = SystemClock.elapsedRealtime()) {
        pages.put(key, Cached(page, now))
    }

    fun remove(key: Pair<String, String>) { pages.remove(key) }
    fun clear() = pages.evictAll()
}

private fun FirebaseFunctionsException.Code.canRetryRoster() = this in setOf(
    FirebaseFunctionsException.Code.CANCELLED, FirebaseFunctionsException.Code.DEADLINE_EXCEEDED,
    FirebaseFunctionsException.Code.INTERNAL, FirebaseFunctionsException.Code.UNAUTHENTICATED,
    FirebaseFunctionsException.Code.UNAVAILABLE,
)

@Composable
internal fun LiveRosterPreview(
    entry: LiveDiscoverySnapshotEntry,
    vm: LiveViewModel,
    accountID: String?,
    close: () -> Unit,
    onJoin: () -> Unit,
    onProfile: (CymbalUser) -> Unit,
) {
    val roomId = entry.room.id
    val cacheKey = accountID?.let { it to roomId }
    val cache = vm.rosterCache
    val connectivity = vm.rosterConnected
    val connected by connectivity.collectAsState()
    var roster by remember(cacheKey) { mutableStateOf(cacheKey?.let { cache.page(it) }) }
    val seen = remember(entry.room.id) { hashSetOf<String>() }
    var cursor by remember(entry.room.id) { mutableStateOf<String?>(null) }
    var loaded by remember(entry.room.id) { mutableStateOf(false) }
    var loading by remember(entry.room.id) { mutableStateOf(false) }
    var failed by remember(entry.room.id) { mutableStateOf(false) }
    var unavailable by remember(entry.room.id) { mutableStateOf(false) }
    var showSkeleton by remember(entry.room.id) { mutableStateOf(false) }
    var needsManualPage by remember(entry.room.id) { mutableStateOf(false) }
    val coroutine = rememberCoroutineScope()

    suspend fun request(cursor: String?): LiveFields? {
        try {
            val first = withTimeoutOrNull(liveRosterRequestTimeoutMs) { vm.discoveryRoster(roomId, cursor) }
            if (first != null) return first
        } catch (error: FirebaseFunctionsException) {
            if (!error.code.canRetryRoster()) throw error
        }
        delay(250)
        if (!connectivity.value || vm.state.value.uid != accountID) return null
        return withTimeoutOrNull(liveRosterRequestTimeoutMs) { vm.discoveryRoster(roomId, cursor) }
    }

    suspend fun load() {
        if (loading || unavailable || (loaded && cursor == null) || vm.state.value.uid != accountID) return
        if (!connectivity.value) {
            failed = true
            return
        }
        failed = false
        loading = true
        try {
            val requestedCursor = cursor
            val page = request(requestedCursor)
            currentCoroutineContext().ensureActive()
            if (vm.state.value.uid != accountID) return
            if (page == null) {
                failed = true
                return
            }
            require(page["listeners"] is List<*>)
            if (requestedCursor == null) {
                seen.clear()
                val fresh = LiveRosterPage(
                    djs = page.rows("djs").mapNotNull(::previewUser).filter { seen.add(it.id) },
                    followed = page.rows("followed").mapNotNull(::previewUser).filter { seen.add(it.id) },
                    listeners = page.rows("listeners").mapNotNull(::previewUser).filter { seen.add(it.id) },
                )
                roster = fresh
                if (cacheKey != null) cache.store(cacheKey, fresh)
                needsManualPage = fresh.listeners.isEmpty()
            } else {
                val newListeners = page.rows("listeners").mapNotNull(::previewUser).filter { seen.add(it.id) }
                roster = roster?.let { it.copy(listeners = it.listeners + newListeners) }
                needsManualPage = newListeners.isEmpty()
            }
            cursor = page["nextCursor"] as? String
            loaded = true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if ((error as? FirebaseFunctionsException)?.code == FirebaseFunctionsException.Code.PERMISSION_DENIED) {
                if (cacheKey != null) cache.remove(cacheKey)
                unavailable = true
                roster = null
            } else {
                failed = true
            }
        } finally {
            loading = false
        }
    }

    LaunchedEffect(cacheKey, connectivity) {
        connectivity.collectLatest { online ->
            if (online && (!loaded || failed)) load()
        }
    }
    LaunchedEffect(entry.room.id) {
        delay(160)
        showSkeleton = true
    }

    val maxRosterHeight = (LocalConfiguration.current.screenHeightDp * .48f).dp
    val rowHeight = CorusSpacing.avatarMedium + 8.dp + CorusSpacing.sm * 2
    val peopleCount = entry.peopleCount.coerceAtLeast(1)
    // Keep the sheet's expanded anchor steady as the first page and later pages arrive.
    val rosterHeight = minOf((rowHeight * peopleCount).coerceAtLeast(92.dp), maxRosterHeight)
    val placeholderCount = minOf(peopleCount, ceil(rosterHeight / rowHeight).toInt())
    LiveSheet(
        title = stringResource(R.string.live_preview_title), close = close,
        horizontalContentPadding = 0.dp,
    ) {
        LazyColumn(Modifier.fillMaxWidth().height(rosterHeight)) {
            roster?.takeUnless { unavailable }?.let { page ->
                items(page.djs, key = { it.id }) {
                    PreviewRow(it, onProfile, role = stringResource(CorusStrings.live_dj_label))
                }
                items(page.followed, key = { it.id }) {
                    PreviewRow(it, onProfile)
                }
                items(page.listeners, key = { it.id }) {
                    PreviewRow(it, onProfile)
                }
            }
            when {
                unavailable -> item("unavailable") { PreviewMessage(stringResource(CorusStrings.live_browse_unavailable)) }
                !connected -> item("offline") {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        PreviewMessage(stringResource(CorusStrings.connection_offline))
                        TextButton(onClick = { coroutine.launch { load() } }) {
                            Text(stringResource(CorusStrings.common_retry))
                        }
                    }
                }
                failed -> if (roster == null) item("error") { PreviewMessage(stringResource(R.string.live_preview_error)) }
                roster == null && showSkeleton -> items(placeholderCount, key = { "skeleton-$it" }) {
                    Box(Modifier.clearAndSetSemantics {}) { CorusUserListSkeletonRow() }
                }
                cursor != null -> item("more") {
                    val next = cursor
                    Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                        if (needsManualPage) {
                            TextButton(enabled = !loading, onClick = { coroutine.launch { load() } }) {
                                Text(stringResource(R.string.live_preview_load_more))
                            }
                        } else {
                            CircularProgressIndicator(Modifier.size(18.dp), color = CorusColors.Accent, strokeWidth = 2.dp)
                            LaunchedEffect(next) { load() }
                        }
                    }
                }
            }
        }
        Box(Modifier.padding(horizontal = 20.dp)) {
            LivePrimary(stringResource(R.string.live_join_room), enabled = !unavailable, onClick = onJoin)
        }
    }
}

private fun previewUser(fields: LiveFields): CymbalUser? {
    val person = LivePerson.parse(fields)
    if (person.uid.isBlank() || person.username.isBlank()) return null
    return CymbalUser(
        id = person.uid, username = person.username, displayName = fields.text("displayName"), avatarURL = person.avatar,
    )
}

@Composable
private fun PreviewRow(person: CymbalUser, onProfile: (CymbalUser) -> Unit, role: String? = null) {
    CorusUserListRow(person, isFollowing = false, isFollower = false, onUserTap = { onProfile(person) }, onFollowTap = null) {
        if (role != null) LiveText(role, CorusFont.caption, CorusColors.Secondary)
    }
}

@Composable
private fun PreviewMessage(message: String) {
    Box(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        LiveText(message, color = CorusColors.Secondary)
    }
}
