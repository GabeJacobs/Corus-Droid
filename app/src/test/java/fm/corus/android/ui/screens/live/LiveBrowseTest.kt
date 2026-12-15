package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.google.firebase.functions.FirebaseFunctionsException
import fm.corus.android.data.model.CymbalUser
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en-rUS-w393dp-h800dp")
class LiveBrowseTest {
    @get:Rule val compose = createComposeRule()
    private fun room(id: String, dj: String = "guest") = LiveRoom(id, mapOf("title" to "Room $id", "hostId" to "host", "hostUsername" to "host",
        "currentDJ" to mapOf("uid" to dj, "displayName" to dj), "djs" to listOf(mapOf("uid" to "guest", "displayName" to "guest"))))

    @Test fun currentPerformerComesFirstWithoutDuplicatingHostOrGuest() {
        assertEquals(listOf("guest", "host"), liveBrowseLineup(room("1")).map { it.uid })
        assertEquals(listOf("host", "guest"), liveBrowseLineup(room("1", "host")).map { it.uid })
    }

    @Test fun talkCardsOnlyHighlightTheSoloHost() {
        fun talkingRoom(id: String, guestPresent: Boolean) = LiveRoom(id, mapOf(
            "title" to "Room $id", "hostId" to "$id-host", "hostUsername" to "$id-host",
            "voiceMode" to "talk", "currentDJ" to mapOf("uid" to "$id-guest", "displayName" to "$id-guest"),
            "djs" to if (guestPresent) listOf(mapOf("uid" to "$id-guest", "displayName" to "$id-guest")) else emptyList(),
        ))
        compose.setContent {
            androidx.compose.foundation.layout.Column {
                LiveBrowseActiveCard(talkingRoom("solo", false), 1, open = {})
                LiveBrowseActiveCard(talkingRoom("group", true), 2, open = {})
            }
        }
        compose.onNodeWithText("@solo-host").assertIsDisplayed()
        compose.onNodeWithText("@solo-guest").assertDoesNotExist()
        compose.onNodeWithText("@group-host").assertDoesNotExist()
        compose.onNodeWithText("@group-guest").assertDoesNotExist()
        compose.onAllNodesWithText("Talking").assertCountEquals(2)
        compose.onAllNodesWithText("LIVE", ignoreCase = true).assertCountEquals(1)
    }

    @Test fun paginationSkipsEmptyCandidatePagesAndKeepsExistingRoomsOnFailure() = runBlocking {
        val first = mapOf("createdAt" to 1L, "id" to "cursor", "visitorCount" to 1L)
        val entry = mapOf("id" to "archive", "room" to mapOf("title" to "Archive"), "visitorCount" to 3L)
        val vm = mock<LiveViewModel> {
            onBlocking { browseRooms("past", "", null) } doReturn mapOf("rooms" to emptyList<Any>(), "nextCursor" to first)
            onBlocking { browseRooms("past", "", first) } doReturn mapOf("rooms" to listOf(entry), "nextCursor" to null)
        }
        val state = LiveBrowsePageState()
        state.load(vm, "past", "")
        assertEquals(listOf("archive"), state.rooms.map { it.room.id })
        assertTrue(state.loaded); assertNull(state.cursor)
        whenever(vm.browseRooms("past", "", null)).thenThrow(IllegalStateException("offline"))
        state.load(vm, "past", "", reset = true)
        assertTrue(state.failed); assertFalse(state.loading)
        assertEquals("archive", state.rooms.single().room.id)
    }

    @Test fun liveHeaderWaitsForAccessAndOnlyOffersViewAllBeyondThreeRooms() {
        val session = ShowSession()
        val snapshot = LiveDiscoverySnapshotState()
        fun rooms(count: Int) {
            snapshot.snapshot = LiveDiscoverySnapshot((1..count).map {
                LiveDiscoverySnapshotEntry(room(it.toString()), emptyList(), 1, 2)
            }, 1L)
        }
        rooms(1)
        val vm = mock<LiveViewModel> {
            onBlocking { loadDiscoverySnapshot("") } doSuspendableAnswer { awaitCancellation() }
        }
        whenever(vm.shows).thenReturn(session)
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState(uid = "viewer")))
        whenever(vm.browseModel("viewer", "past", "")).thenReturn(LiveBrowsePageState().apply { loaded = true })
        whenever(vm.discoverySnapshotModel("viewer", "")).thenReturn(snapshot)
        val nav = LiveNavigation(LiveNavigationState(null, false, emptyList(), emptyMap(),
            trendingRooms = emptyList(), showGoLive = true, canOpenSetup = true, mixedSaves = null,
            mixedSavesLoading = false, mixedSavesHasMore = false, mixedSavesFailed = false), vm, {})
        val all = androidx.compose.runtime.mutableStateOf(false)
        compose.setContent { CompositionLocalProvider(LocalLiveNavigation provides nav) {
            if (all.value) LiveNowScreen(onBack = { all.value = false }, onProfile = {})
            else LiveBrowseScreen("", rememberLazyGridState(), false, onViewAll = { all.value = true })
        } }
        val goLive = compose.onNodeWithText("Go Live")
        val viewAll = compose.onNodeWithText("View all")
        goLive.assertDoesNotExist()
        compose.runOnIdle { session.clearAccess(disabledFor = "other") }
        goLive.assertDoesNotExist()
        compose.runOnIdle { session.clearAccess(disabledFor = "viewer") }
        goLive.assertIsDisplayed()
        compose.runOnIdle { session.account = "viewer" }
        goLive.assertDoesNotExist()
        viewAll.assertDoesNotExist()
        compose.runOnIdle { rooms(3) }
        viewAll.assertDoesNotExist()
        compose.runOnIdle { rooms(4) }
        compose.onNodeWithText("Room 4").assertDoesNotExist()
        viewAll.assertIsDisplayed().performClick()
        compose.onNodeWithText("Room 4").assertIsDisplayed()
        compose.onNodeWithText("PAST SHOWS").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").performClick()
        viewAll.assertIsDisplayed()
        compose.runOnIdle { rooms(0) }
        viewAll.assertDoesNotExist()
        goLive.assertDoesNotExist()
        compose.onNodeWithText("PAST SHOWS").assertIsDisplayed()
    }

    @Test fun tenLiveRoomsAreReachableAndOpenTheTappedRoom() {
        val access = LiveAccess(true, true, false, true, true, true, true)
        val state = MutableStateFlow(LiveUiState(uid = "viewer", access = access))
        val model = LiveBrowsePageState().apply { loaded = true }
        val vm = mock<LiveViewModel>()
        whenever(vm.shows).thenReturn(ShowSession())
        whenever(vm.state).thenReturn(state)
        whenever(vm.browseModel("viewer", "past", "")).thenReturn(model)
        whenever(vm.browseModel("viewer", "active", "")).thenReturn(LiveBrowsePageState())
        val nav = LiveNavigation(LiveNavigationState(access, false, (1..10).map { room(it.toString()) },
            emptyMap(), trendingRooms = emptyList(), showGoLive = true, canOpenSetup = true,
            mixedSaves = null, mixedSavesLoading = false, mixedSavesHasMore = false, mixedSavesFailed = false), vm, {})
        whenever(vm.discoverySnapshotModel("viewer", "")).thenReturn(LiveDiscoverySnapshotState().apply {
            snapshot = LiveDiscoverySnapshot(nav.state.discovery.map { LiveDiscoverySnapshotEntry(it, emptyList(), 3, 3 + 1 + it.djs.size) }, 0)
        })
        compose.setContent { CompositionLocalProvider(LocalLiveNavigation provides nav) {
            LiveBrowseScreen("", rememberLazyGridState(), true)
        } }
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(10)
        compose.onNodeWithText("Room 10").assertIsDisplayed().performClick()
        verify(vm).join("10")
        verify(vm).event("browse_room_impression", source = "live_browse", roomId = "10")
        verify(vm).event("browse_room_opened", source = "live_browse", roomId = "10")
    }
    @Test fun busiestRoomsAppearFirstIncludingHostAndDJs() {
        val access = LiveAccess(true, true, false, true, true, true, true)
        val state = MutableStateFlow(LiveUiState(uid = "viewer", access = access, discoveryListenerCounts = mapOf("1" to 0, "2" to 4)))
        val model = LiveBrowsePageState().apply { loaded = true }
        val vm = mock<LiveViewModel>()
        whenever(vm.shows).thenReturn(ShowSession())
        whenever(vm.state).thenReturn(state)
        whenever(vm.browseModel("viewer", "past", "")).thenReturn(model)
        whenever(vm.browseModel("viewer", "active", "")).thenReturn(LiveBrowsePageState())
        val nav = LiveNavigation(LiveNavigationState(access, false, (1..2).map { room(it.toString()) },
            emptyMap(), trendingRooms = emptyList(), showGoLive = true, canOpenSetup = true,
            mixedSaves = null, mixedSavesLoading = false, mixedSavesHasMore = false, mixedSavesFailed = false), vm, {})
        whenever(vm.discoverySnapshotModel("viewer", "")).thenReturn(LiveDiscoverySnapshotState().apply {
            snapshot = LiveDiscoverySnapshot(nav.state.discovery.reversed().map { LiveDiscoverySnapshotEntry(it, emptyList(), if (it.id == "2") 4 else 0, if (it.id == "2") 6 else 2) }, 0)
        })
        compose.setContent { CompositionLocalProvider(LocalLiveNavigation provides nav) {
            LiveBrowseScreen("", rememberLazyGridState(), true)
        } }
        val first = compose.onNodeWithText("Room 1").fetchSemanticsNode().boundsInRoot.top
        val busy = compose.onNodeWithText("Room 2").fetchSemanticsNode().boundsInRoot.top
        assertTrue("The room with seven people must precede the room with three", busy < first)
    }

    @Test fun aBackgroundUpdateAppliesAfterTheFingerLifts() {
        val access = LiveAccess(true, true, false, true, true, true, true)
        val reply = CompletableDeferred<LiveFields>()
        val first = room("1")
        val second = room("2")
        val vm = mock<LiveViewModel> {
            onBlocking { loadDiscoverySnapshot("") } doSuspendableAnswer { reply.await() }
        }
        whenever(vm.shows).thenReturn(ShowSession())
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState(uid = "viewer", access = access)))
        whenever(vm.browseModel("viewer", "past", "")).thenReturn(LiveBrowsePageState().apply { loaded = true })
        whenever(vm.discoverySnapshotModel("viewer", "")).thenReturn(LiveDiscoverySnapshotState().apply {
            snapshot = LiveDiscoverySnapshot(listOf(
                LiveDiscoverySnapshotEntry(first, emptyList(), 3, 5),
                LiveDiscoverySnapshotEntry(second, emptyList(), 0, 2),
            ), 0)
        })
        val nav = LiveNavigation(LiveNavigationState(access, false, emptyList(), emptyMap(),
            trendingRooms = emptyList(), showGoLive = true, canOpenSetup = true,
            mixedSaves = null, mixedSavesLoading = false, mixedSavesHasMore = false, mixedSavesFailed = false), vm, {})
        compose.setContent { CompositionLocalProvider(LocalLiveNavigation provides nav) {
            LiveBrowseScreen("", rememberLazyGridState(), true)
        } }
        val firstCard = compose.onNodeWithText("Room 1")
        val secondCard = compose.onNodeWithText("Room 2")
        fun firstIsAboveSecond(): Boolean =
            firstCard.fetchSemanticsNode().boundsInRoot.top < secondCard.fetchSemanticsNode().boundsInRoot.top

        firstCard.performTouchInput { down(center) }
        compose.runOnIdle {
            reply.complete(mapOf("protocol" to 1, "generatedAt" to 1000,
                "rankedRoomIds" to listOf("2", "1"), "rooms" to listOf(
                    mapOf("id" to "2", "room" to mapOf("title" to "Room 2"), "listenerCount" to 6, "peopleCount" to 8),
                    mapOf("id" to "1", "room" to mapOf("title" to "Room 1"), "listenerCount" to 3, "peopleCount" to 5),
                )))
        }
        assertTrue(firstIsAboveSecond())
        firstCard.performTouchInput { up() }
        assertFalse(firstIsAboveSecond())
        verify(vm).join("1")
    }

    @Test fun audienceChevronRequestsOnlyTheTappedRoomsRoster() {
        val access = LiveAccess(true, true, false, true, true, true, true)
        val vm = mock<LiveViewModel> {
            onBlocking { discoveryRoster("1", null) } doReturn mapOf(
                "djs" to listOf(mapOf("uid" to "first", "username" to "first_dj")),
                "followed" to emptyList<Any>(), "listeners" to emptyList<Any>(),
            )
        }
        whenever(vm.rosterCache).thenReturn(LiveRosterCache())
        whenever(vm.rosterConnected).thenReturn(MutableStateFlow(true))
        whenever(vm.shows).thenReturn(ShowSession())
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState(uid = "viewer", access = access)))
        whenever(vm.browseModel("viewer", "past", "")).thenReturn(LiveBrowsePageState().apply { loaded = true })
        whenever(vm.discoverySnapshotModel("viewer", "")).thenReturn(LiveDiscoverySnapshotState().apply {
            snapshot = LiveDiscoverySnapshot(listOf(
                LiveDiscoverySnapshotEntry(room("1"), emptyList(), 6, 7, rosterPreviewAvailable = true),
                LiveDiscoverySnapshotEntry(room("2"), emptyList(), 1, 2, rosterPreviewAvailable = true),
            ), 0)
        })
        val nav = LiveNavigation(LiveNavigationState(access, false, emptyList(), emptyMap(),
            trendingRooms = emptyList(), showGoLive = true, canOpenSetup = true,
            mixedSaves = null, mixedSavesLoading = false, mixedSavesHasMore = false, mixedSavesFailed = false), vm, {})
        compose.setContent { CompositionLocalProvider(LocalLiveNavigation provides nav) {
            LiveBrowseScreen("", rememberLazyGridState(), true)
        } }

        compose.onNodeWithContentDescription("In the room, 7").performTouchInput { click() }
        compose.onNodeWithText("first_dj").assertExists()
        runBlocking {
            verify(vm).discoveryRoster("1", null)
            verify(vm, never()).discoveryRoster(eq("2"), anyOrNull())
            verify(vm, never()).join("1")
            verify(vm, never()).join("2")
        }
    }

    @Test fun stalledOnlineRosterAutomaticallyShowsTheRetriedPage() {
        var attempts = 0
        val vm = mock<LiveViewModel> {
            onBlocking { discoveryRoster("2", null) } doSuspendableAnswer {
                if (++attempts == 1) awaitCancellation()
                mapOf("djs" to listOf(mapOf("uid" to "second", "username" to "second_dj")),
                    "followed" to emptyList<Any>(), "listeners" to emptyList<Any>())
            }
        }
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState(uid = "viewer")))
        whenever(vm.rosterCache).thenReturn(LiveRosterCache())
        whenever(vm.rosterConnected).thenReturn(MutableStateFlow(true))
        val entry = LiveDiscoverySnapshotEntry(room("2"), emptyList(), 1, 2, rosterPreviewAvailable = true)
        compose.setContent { LiveRosterPreview(entry, vm, "viewer", close = {}, onJoin = {}, onProfile = {}) }

        compose.waitUntil(timeoutMillis = 11_000) {
            compose.onAllNodesWithText("second_dj").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("Retry").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test fun cachedRowsRemainVisibleOfflineAndReconnectReplacesThem() {
        val viewer = "viewer"
        val online = MutableStateFlow(false)
        val cache = LiveRosterCache()
        val key = viewer to "2"
        val cached = LiveRosterPage(emptyList(), emptyList(),
            listOf(CymbalUser(id = "old", username = "cached_listener", displayName = "")))
        cache.store(key, cached)
        assertNull(cache.page(viewer to "1"))
        assertNull(cache.page("another-viewer" to "2"))
        val vm = mock<LiveViewModel> {
            onBlocking { discoveryRoster("2", null) } doReturn mapOf(
                "listeners" to listOf(mapOf("uid" to "fresh", "username" to "current_listener")),
            )
        }
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState(uid = viewer)))
        whenever(vm.rosterCache).thenReturn(cache)
        whenever(vm.rosterConnected).thenReturn(online)
        val entry = LiveDiscoverySnapshotEntry(room("2"), emptyList(), 1, 2, rosterPreviewAvailable = true)
        compose.setContent { LiveRosterPreview(entry, vm, viewer, close = {}, onJoin = {}, onProfile = {}) }
        compose.onNodeWithText("cached_listener").assertExists()
        compose.onNodeWithText("Retry").assertExists()
        runBlocking { verify(vm, never()).discoveryRoster("2", null) }
        online.value = true
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithText("current_listener").fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("cached_listener").assertDoesNotExist()
        compose.onNodeWithText("Retry").assertDoesNotExist()
        assertEquals("fresh", cache.page(key)?.listeners?.single()?.id)
    }

    @Test fun aFailedOnlineRefreshKeepsCachedRowsAndDenialClearsThem() {
        val cache = LiveRosterCache()
        val key = "viewer" to "2"
        cache.store(key, LiveRosterPage(emptyList(), emptyList(),
            listOf(CymbalUser(id = "old", username = "cached_listener", displayName = ""))))
        val online = MutableStateFlow(true)
        var requestError: Exception = IllegalStateException("failed")
        val vm = mock<LiveViewModel> {
            onBlocking { discoveryRoster("2", null) } doSuspendableAnswer { throw requestError }
        }
        whenever(vm.state).thenReturn(MutableStateFlow(LiveUiState(uid = "viewer")))
        whenever(vm.rosterCache).thenReturn(cache)
        whenever(vm.rosterConnected).thenReturn(online)
        val entry = LiveDiscoverySnapshotEntry(room("2"), emptyList(), 1, 2, rosterPreviewAvailable = true)
        compose.setContent { LiveRosterPreview(entry, vm, "viewer", close = {}, onJoin = {}, onProfile = {}) }
        compose.onNodeWithText("cached_listener").assertExists()
        compose.onNodeWithText("Retry").assertDoesNotExist()
        requestError = mock<FirebaseFunctionsException> {
            on { code } doReturn FirebaseFunctionsException.Code.PERMISSION_DENIED
        }
        online.value = false
        compose.onNodeWithText("Retry").assertExists()
        online.value = true
        compose.waitUntil(timeoutMillis = 5_000) { cache.page(key) == null }
        compose.onNodeWithText("cached_listener").assertDoesNotExist()
        compose.onNodeWithText("Join Room").assertIsNotEnabled()
    }

}
