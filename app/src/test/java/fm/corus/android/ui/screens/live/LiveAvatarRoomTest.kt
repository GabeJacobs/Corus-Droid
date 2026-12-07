package fm.corus.android.ui.screens.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveAvatarRoomTest {
    private val now = 1_000L

    @Test fun showsHostsAndCoDjsInDiscoverableRooms() {
        val liveRoom = room("discovery")
        val state = navigation(discovery = listOf(liveRoom))

        assertEquals(liveRoom, state.roomForLiveAvatar("host", now))
        assertEquals(liveRoom, state.roomForLiveAvatar("co-dj", now))
        assertNull(state.roomForLiveAvatar("listener", now))
        assertNull(state.roomForLiveAvatar("", now))
    }

    @Test fun prefersTheJoinedRoomAndIgnoresInactiveRooms() {
        val joined = room("joined")
        val discovery = room("discovery")

        assertEquals(joined, navigation(joined, listOf(discovery)).roomForLiveAvatar("co-dj", now))
        assertEquals(discovery, navigation(room("ended", status = "ended"), listOf(discovery))
            .roomForLiveAvatar("co-dj", now))
        assertNull(navigation(discovery = listOf(room("expired", leaseUntil = now)))
            .roomForLiveAvatar("co-dj", now))
    }

    private fun room(id: String, status: String = "playing", leaseUntil: Long = now + 1) =
        LiveRoom(id, mapOf(
            "hostId" to "host",
            "status" to status,
            "leaseUntil" to leaseUntil,
            "djs" to listOf(mapOf("uid" to "co-dj")),
        ))

    private fun navigation(currentRoom: LiveRoom? = null, discovery: List<LiveRoom> = emptyList()) =
        LiveNavigationState(
            access = null,
            roomCoversFeed = false,
            discovery = discovery,
            discoveryListenerCounts = emptyMap(),
            trendingRooms = emptyList(),
            showGoLive = false,
            canOpenSetup = false,
            mixedSaves = null,
            mixedSavesLoading = false,
            mixedSavesHasMore = false,
            mixedSavesFailed = false,
            currentRoom = currentRoom,
        )
}
