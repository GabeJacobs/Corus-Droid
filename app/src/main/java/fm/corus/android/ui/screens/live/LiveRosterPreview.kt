package fm.corus.android.ui.screens.live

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
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val rosterRequestTimeoutMs = 8_000L

@Composable
internal fun LiveRosterPreview(
    entry: LiveDiscoverySnapshotEntry,
    vm: LiveViewModel,
    close: () -> Unit,
    onJoin: () -> Unit,
    onProfile: (CymbalUser) -> Unit,
) {
    var djs by remember(entry.room.id) { mutableStateOf(emptyList<CymbalUser>()) }
    var followed by remember(entry.room.id) { mutableStateOf(emptyList<CymbalUser>()) }
    var listeners by remember(entry.room.id) { mutableStateOf(emptyList<CymbalUser>()) }
    val seen = remember(entry.room.id) { hashSetOf<String>() }
    var cursor by remember(entry.room.id) { mutableStateOf<String?>(null) }
    var loaded by remember(entry.room.id) { mutableStateOf(false) }
    var loading by remember(entry.room.id) { mutableStateOf(false) }
    var failed by remember(entry.room.id) { mutableStateOf(false) }
    var unavailable by remember(entry.room.id) { mutableStateOf(false) }
    var showSkeleton by remember(entry.room.id) { mutableStateOf(false) }
    var needsManualPage by remember(entry.room.id) { mutableStateOf(false) }
    val coroutine = rememberCoroutineScope()

    suspend fun load() {
        if (loading || unavailable || (loaded && cursor == null)) return
        failed = false
        loading = true
        try {
            val page = withTimeoutOrNull(rosterRequestTimeoutMs) { vm.discoveryRoster(entry.room.id, cursor) }
            if (page == null) {
                failed = true
                return
            }
            if (page["djs"] is List<*>) {
                djs = page.rows("djs").mapNotNull(::previewUser).filter { seen.add(it.id) }
                followed = page.rows("followed").mapNotNull(::previewUser).filter { seen.add(it.id) }
            }
            val newListeners = page.rows("listeners").mapNotNull(::previewUser).filter { seen.add(it.id) }
            listeners += newListeners
            cursor = page["nextCursor"] as? String
            needsManualPage = newListeners.isEmpty() && cursor != null
            loaded = true
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            if ((error as? FirebaseFunctionsException)?.code == FirebaseFunctionsException.Code.PERMISSION_DENIED) {
                unavailable = true
                followed = emptyList()
                listeners = emptyList()
            } else {
                failed = true
            }
        } finally {
            loading = false
        }
    }

    LaunchedEffect(entry.room.id) { load() }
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
            if (loaded && !unavailable) {
                items(djs, key = { it.id }) {
                    PreviewRow(it, onProfile, role = stringResource(CorusStrings.live_dj_label))
                }
                items(followed, key = { it.id }) {
                    PreviewRow(it, onProfile)
                }
                items(listeners, key = { it.id }) {
                    PreviewRow(it, onProfile)
                }
            }
            when {
                unavailable -> item("unavailable") { PreviewMessage(stringResource(CorusStrings.live_browse_unavailable)) }
                failed -> item("error") {
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        PreviewMessage(stringResource(R.string.live_preview_error))
                        TextButton(onClick = { coroutine.launch { load() } }) {
                            Text(stringResource(CorusStrings.common_retry))
                        }
                    }
                }
                !loaded && showSkeleton -> items(placeholderCount, key = { "skeleton-$it" }) {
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
