package fm.corus.android.ui.screens.live

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fm.corus.android.R
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.screens.feed.CorusUserListRow
import fm.corus.android.ui.screens.feed.CorusUserListSearchField
import fm.corus.android.ui.theme.CorusColors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

@Composable
internal fun LiveListenersSheet(
    vm: LiveViewModel,
    room: LiveRoom,
    listenerCount: Int,
    viewerId: String?,
    close: () -> Unit,
    onProfile: (String) -> Unit,
    statusEnabled: Boolean,
    ownStatus: String?,
) {
    var roster by remember(room.id) { mutableStateOf<List<LiveFields>?>(null) }
    var failed by remember(room.id) { mutableStateOf(false) }
    var profiles by remember(room.id) { mutableStateOf<Map<String, LivePerson>>(emptyMap()) }
    var search by remember(room.id) { mutableStateOf("") }
    var followerIds by remember(room.id, viewerId) { mutableStateOf(emptySet<String>()) }
    var followStatusReady by remember(room.id, viewerId) { mutableStateOf(emptySet<String>()) }
    val followingIds by vm.followingIds.collectAsState()
    val followPending by vm.listenerFollowPending.collectAsState()

    suspend fun refreshRoster() {
        try {
            val nextRoster = vm.listenerRoster(room.id)
            val nextIds = liveParticipantRoster(room, nextRoster).filter { vm.rosterPersonVisible(it.text("uid")) }.map { it.text("uid") }
            val targets = nextIds.filter { it != viewerId && it !in followStatusReady }
            // Publish the roster only after its initial row details have loaded.
            // Refreshes keep the existing rows visible while requests are in flight.
            coroutineScope {
                val profileRequest = async {
                    try {
                        vm.listenerProfiles(nextIds)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        null // Fall back to roster details if profiles are unavailable.
                    }
                }
                val followRequest = async {
                    if (viewerId == null || targets.isEmpty()) return@async null
                    try {
                        vm.listenerFollowerIds(viewerId, targets)
                    } catch (error: CancellationException) {
                        throw error
                    } catch (_: Exception) {
                        null // Never enable follow actions with an unknown status.
                    }
                }
                val nextProfiles = profileRequest.await()
                val nextFollowers = followRequest.await()
                if (nextProfiles != null) profiles = nextProfiles
                if (nextFollowers != null) {
                    followerIds += nextFollowers
                    followStatusReady += targets
                }
                roster = nextRoster
                failed = false
            }
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failed = roster == null
        }
    }

    LaunchedEffect(room.id, room.host.uid, room.djs.map { it.text("uid") }, room.revision, room.likes, listenerCount, viewerId, statusEnabled) {
        refreshRoster()
        while (statusEnabled) {
            kotlinx.coroutines.delay(20_000)
            refreshRoster()
        }
    }

    val participants = if (roster == null) emptyList() else
        liveParticipantRoster(room, roster.orEmpty()).filter { vm.rosterPersonVisible(it.text("uid")) }
    val ids = participants.map { it.text("uid") }
    val query = search.trim()
    val visibleListeners = participants.map { fields ->
        val person = LivePerson.parse(fields)
        val user = profiles[person.uid]?.profile ?: CymbalUser(
            id = person.uid,
            username = person.username,
            displayName = "",
            avatarURL = person.avatar,
        )
        val status = rosterStatus(statusEnabled, room, fields, viewerId, ownStatus)
        Triple(user, status?.let(listenerStatusLabels::get), room.current != null && fields["likedRevision"] != null &&
            fields.number("likedRevision") == room.revision)
    }.filter { (user, _) ->
        query.isEmpty() || user.username.contains(query, ignoreCase = true) ||
            user.displayName.contains(query, ignoreCase = true)
    }

    LiveSheet(
        title = stringResource(CorusStrings.live_people_in_room),
        close = close,
        large = true,
        sheetToolbar = true,
        dismissKeyboardFromHeader = true,
        horizontalContentPadding = 0.dp,
    ) {
        Column(Modifier.weight(1f)) {
            if (ids.size >= 10 || search.isNotEmpty()) {
                CorusUserListSearchField(search) { search = it }
                HorizontalDivider(color = CorusColors.Divider, thickness = 0.5.dp)
            }
            LazyColumn(Modifier.weight(1f).padding(top = 4.dp)) {
                if (visibleListeners.isEmpty() && (failed || roster == null || query.isNotEmpty())) {
                    item {
                        Box(
                            Modifier.fillMaxWidth().heightIn(min = 160.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            when {
                                failed -> LiveText(stringResource(CorusStrings.common_error_7104f711), color = CorusColors.Secondary)
                                roster == null -> CircularProgressIndicator(color = CorusColors.Accent)
                                else -> LiveText(stringResource(CorusStrings.follow_list_no_results), color = CorusColors.Secondary)
                            }
                        }
                    }
                }
                items(visibleListeners, key = { (user, _) -> user.id }) { (user, statusLabel, likedSong) ->
                    val id = user.id
                    CorusUserListRow(
                        user = user,
                        isFollowing = id in followingIds,
                        isFollower = id in followerIds,
                        onUserTap = { onProfile(id) },
                        onFollowTap = if (viewerId != null && id != viewerId && id in followStatusReady) {
                            { vm.toggleListenerFollow(id) }
                        } else {
                            null
                        },
                        followPending = id in followPending,
                        avatarBadge = {
                            if (statusLabel != null) {
                                LiveText(stringResource(statusLabel),
                                    style = androidx.compose.ui.text.TextStyle(fontSize = 10.sp),
                                    color = Color.White,
                                    modifier = Modifier.align(Alignment.BottomCenter).offset(y = 4.dp)
                                        .wrapContentWidth(unbounded = true).widthIn(max = 62.dp)
                                        .background(Color(0xFF585863), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 4.dp, vertical = 1.dp),
                                    lines = 1)
                            }
                        },
                    ) {
                        if (id == room.host.uid || room.djs.any { it.text("uid") == id }) {
                            LiveText(stringResource(if (id == room.host.uid) CorusStrings.corus_live_host else CorusStrings.live_dj_label),
                                color = CorusColors.Secondary)
                        }
                        if (likedSong) {
                            Icon(
                                Icons.Default.Favorite,
                                stringResource(R.string.live_liked_this_song),
                                tint = LiveRed,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

internal val listenerStatusLabels = linkedMapOf(
    "away" to R.string.live_status_away,
    "working" to R.string.live_status_working,
    "studying" to R.string.live_status_studying,
    "busy" to R.string.live_status_busy,
    "listening" to R.string.live_status_listening,
)

internal fun listenerStatus(fields: LiveFields): String? =
    fields.text("listenerStatus").takeIf { !fields.flag("left") && !fields.flag("removed") && it in listenerStatusLabels }

internal fun rosterStatus(
    enabled: Boolean, room: LiveRoom, person: LiveFields, viewerId: String?, ownStatus: String?,
): String? {
    val uid = person.text("uid")
    if (!enabled || uid == room.host.uid || room.djs.any { it.text("uid") == uid }) return null
    return if (uid == viewerId) ownStatus else listenerStatus(person)
}
