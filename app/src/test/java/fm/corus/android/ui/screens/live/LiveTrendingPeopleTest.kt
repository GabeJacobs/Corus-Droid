package fm.corus.android.ui.screens.live

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveTrendingPeopleTest {
    @Test fun rosterIncludesRolesFirstAndDeduplicatesDuringHandoffs() {
        val room = LiveRoom("room", mapOf("hostId" to "host", "hostUsername" to "host",
            "djs" to listOf(mapOf("uid" to "dj", "displayName" to "DJ"))))
        val listeners = listOf("a", "host", "dj", "a").map { mapOf("uid" to it) }
        assertEquals(listOf("host", "dj", "a"), liveParticipantRoster(room, listeners).map { it.text("uid") })
    }

    private val room = LiveRoom("room", mapOf("djs" to listOf(mapOf("uid" to "dj1"), mapOf("uid" to "dj2"))))
    @Test fun trendingRequiresSixPeopleIncludingHostAndDJs() {
        val state = LiveUiState(discovery = listOf(room), discoveryListenerCounts = mapOf("room" to 3))
        assertEquals(listOf(room), state.trendingRooms(6))
        assertEquals(emptyList<LiveRoom>(), state.copy(discoveryListenerCounts = mapOf("room" to 2)).trendingRooms(6))
        assertEquals(emptyList<LiveRoom>(), state.copy(discoveryListenerCounts = emptyMap()).trendingRooms(6))
    }
    @Test fun authoritativeTotalDoesNotAddDJsAgain() {
        val state = LiveUiState(discovery = listOf(room), discoveryListenerCounts = mapOf("room" to 3),
            discoveryPeopleCounts = mapOf("room" to 6))
        assertEquals(6, state.discoveryPeople(room))
        assertEquals(emptyList<LiveRoom>(), state.copy(discoveryPeopleCounts = mapOf("room" to 5)).trendingRooms(6))
        assertEquals(6, livePeopleCount(3, 3, 6))
        assertEquals(1, livePeopleCount(0, 0))
    }
    @Test fun trendingRanksByEveryoneInTheRoom() {
        val solo = LiveRoom("solo", emptyMap())
        val state = LiveUiState(discovery = listOf(solo, room), discoveryListenerCounts = mapOf("solo" to 5, "room" to 4))
        assertEquals(listOf(room, solo), state.trendingRooms(6))
    }
    @Test fun trendingUsesConfiguredCapAfterRankingAndThreshold() {
        val rooms = listOf("b", "a", "c", "d", "small").map { LiveRoom(it, emptyMap()) }
        val state = LiveUiState(discovery = rooms,
            discoveryPeopleCounts = mapOf("a" to 8, "b" to 8, "c" to 7, "d" to 6, "small" to 4))
        assertEquals(listOf("a", "b", "c"), state.trendingRooms(6).map { it.id })
        assertEquals(listOf("a"), state.trendingRooms(6, 1).map { it.id })
        assertEquals(listOf("a", "b", "c", "d"), state.trendingRooms(6, 10).map { it.id })
        for (invalid in listOf(0, -1, 11)) {
            assertEquals(3, state.trendingRooms(6, invalid).size)
        }
    }

}
