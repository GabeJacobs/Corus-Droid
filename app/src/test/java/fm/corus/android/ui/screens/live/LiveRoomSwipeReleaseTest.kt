package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import fm.corus.android.service.ReviewPromptManager
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en-rUS-w393dp-h800dp")
class LiveRoomSwipeReleaseTest {
    @get:Rule
    val compose = createComposeRule()

    private val reviewPrompt = mock<ReviewPromptManager>()
    private val vm = mock<LiveViewModel> {
        on { blockedAuthors }.thenReturn(MutableStateFlow(emptySet()))
        on { blockedAuthorsReady }.thenReturn(MutableStateFlow(true))
    }
    private val room = LiveRoom("room", mapOf("hostId" to "host", "hostUsername" to "host", "status" to "waiting", "title" to "Test Live Set"))
    private val state = mutableStateOf(LiveUiState(uid = "host", room = room))

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun liveSongTapsOpenDetailsAndDismissBackToTheirOrigin() {
        val playing = mapOf("id" to "playing", "title" to "Current track", "durationMs" to 180_000)
        val previous = mapOf(
            "id" to "previous", "title" to "Previous track", "durationMs" to 180_000, "playRevision" to 12,
        )
        val access = LiveAccess(false, false, false, false, false, saves = true, sourceTracks = false)
        state.value = LiveUiState(uid = "listener", audioReady = true, room = LiveRoom("room", mapOf(
            "hostId" to "host", "hostUsername" to "host", "title" to "Test Live Set",
            "status" to "playing", "current" to playing, "recent" to listOf(previous),
        )), access = access, savedIds = setOf(LiveViewModel.saveId(requireNotNull(LiveTrack.parse(playing)))))
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LivePresentation(
                    state.value, vm, reviewPrompt, profileDetails = { _, _ -> },
                    songDetails = { route, close ->
                        LiveSheet("Details for ${route.trackId}", close, showCloseButton = true) {
                            route.setlistRoomId?.let { Text("Live play $it/${route.setlistPlayRevision}") }
                        }
                    },
                    roomExpansion = rememberLiveRoomExpansion(state.value), parkInsetPx = 80f,
                )
            }
        }

        compose.onNodeWithText("Current track").assertIsDisplayed().performClick()
        compose.onNodeWithText("Details for playing").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Details for playing").assertDoesNotExist()

        compose.onNodeWithText("Recently Played").performClick()
        compose.onNodeWithText("Previous track").assertIsDisplayed().performClick()
        compose.onNodeWithText("Details for previous").assertIsDisplayed()
        compose.onNodeWithText("Live play room/12").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onNodeWithText("Details for previous").assertDoesNotExist()
        compose.onNodeWithText("Previous track").assertIsDisplayed()
        compose.onNodeWithContentDescription("Save song").assertDoesNotExist()
        verify(vm, never()).minimize()
    }

    private fun showRoom(minimized: Boolean = false) {
        state.value = state.value.copy(minimized = minimized)
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        doAnswer { state.value = state.value.copy(minimized = true) }.whenever(vm).minimize()
        doAnswer { state.value = state.value.copy(minimized = false) }.whenever(vm).expand()
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LivePresentation(
                    state.value, vm, reviewPrompt, profileDetails = { _, _ -> }, songDetails = { _, _ -> },
                    roomExpansion = rememberLiveRoomExpansion(state.value),
                    parkInsetPx = 80f,
                )
            }
        }
    }

    @Test
    fun expiredHostOfferClosesAndStaysGoneWhenRejoining() {
        whenever(vm.serverTime()).thenAnswer { compose.mainClock.currentTime }
        val expiresAt = compose.mainClock.currentTime + 4_000
        val offer = mapOf("id" to "old-offer", "hostId" to "host", "expiresAt" to expiresAt)
        val joined = LiveUiState(uid = "dj", room = roomWithGuestDJ(), membership = mapOf("hostHandoff" to offer))
        state.value = joined
        showRoom()

        val prompt = compose.onNodeWithText("Take over as host?")
        prompt.assertIsDisplayed()
        compose.mainClock.advanceTimeBy(4_000)
        prompt.assertDoesNotExist()
        verify(vm, never()).action("declineHost", mapOf("offerId" to "old-offer"))

        compose.onNodeWithText("Swipe left for chat").performTouchInput { click() }
        compose.onNodeWithText("Say something…").assertIsDisplayed()

        compose.runOnIdle { state.value = LiveUiState(uid = "dj") }
        compose.waitForIdle()
        compose.runOnIdle { state.value = joined }
        prompt.assertDoesNotExist()

        val freshOffer = offer + mapOf("id" to "new-offer", "expiresAt" to compose.mainClock.currentTime + 4_000)
        compose.runOnIdle { state.value = joined.copy(membership = mapOf("hostHandoff" to freshOffer)) }
        prompt.assertIsDisplayed()
        compose.onNodeWithText("Accept").performClick()
        verify(vm).action("acceptHost", mapOf("offerId" to "new-offer"))
    }

    @Test
    fun dismissingHostOfferUnblocksRoomBeforeMembershipUpdates() {
        val offer = mapOf("id" to "offer", "hostId" to "host", "expiresAt" to 45_000L)
        state.value = LiveUiState(uid = "dj", room = roomWithGuestDJ(), membership = mapOf("hostHandoff" to offer))
        showRoom()

        compose.onNodeWithText("Take over as host?").assertIsDisplayed()
        compose.onNodeWithContentDescription("Close sheet").performTouchInput {
            click(Offset(center.x, 80f))
        }
        compose.onNodeWithText("Take over as host?").assertDoesNotExist()
        verify(vm).action("declineHost", mapOf("offerId" to "offer"))
        compose.onNodeWithText("Swipe left for chat").performTouchInput { click() }
        compose.onNodeWithText("Say something…").assertIsDisplayed()
    }

    private fun roomWithGuestDJ() = LiveRoom("room", mapOf(
        "hostId" to "host", "hostUsername" to "host", "status" to "waiting", "title" to "Test Live Set",
        "djs" to listOf(mapOf("uid" to "dj", "displayName" to "Guest DJ")),
    ))

    @Test
    fun joiningReplacesLoadingWithTheFullyExpandedRoomOnTheFirstFrame() {
        state.value = LiveUiState(uid = "host", progress = LiveProgress.TUNING)
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LivePresentation(
                    state.value, vm, reviewPrompt, profileDetails = { _, _ -> }, songDetails = { _, _ -> },
                    roomExpansion = rememberLiveRoomExpansion(state.value),
                    parkInsetPx = 80f,
                )
            }
        }
        // Spotify can mount the room behind the entrance before loading finishes.
        compose.runOnIdle { state.value = state.value.copy(room = room) }
        compose.onNodeWithText("Tuning in…").assertIsDisplayed()
        compose.mainClock.autoAdvance = false
        compose.runOnIdle { state.value = state.value.copy(progress = null) }
        // Advance through recomposition of the loading state, stopping on the
        // first frame where the entrance has actually been replaced.
        val loading = compose.onNodeWithText("Tuning in…")
        repeat(5) {
            if (compose.onAllNodesWithText("Tuning in…").fetchSemanticsNodes().isNotEmpty()) {
                compose.mainClock.advanceTimeByFrame()
                compose.waitForIdle()
            }
        }
        loading.assertDoesNotExist()
        val title = compose.onNodeWithText("Test Live Set", useUnmergedTree = true)
        title.assertIsDisplayed()
        val entryTop = title.getUnclippedBoundsInRoot().top
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals("The first room frame must already cover the feed", title.getUnclippedBoundsInRoot().top, entryTop)
    }

    @Test
    fun unsentChatSurvivesMinimizingAndReopening() {
        showRoom()
        compose.onNodeWithText("Swipe left for chat").performClick()
        compose.onNodeWithText("Say something…").performTextInput("Keep this unsent comment")
        val player = compose.onNodeWithText("Test Live Set", useUnmergedTree = true)
        val start = player.fetchSemanticsNode().boundsInRoot.center
        compose.onRoot().performTouchInput {
            swipe(start, start + Offset(0f, height * .6f), durationMillis = 300)
        }
        compose.runOnIdle { assertTrue(state.value.minimized) }
        compose.onNodeWithText("Keep this unsent comment").assertDoesNotExist()
        verify(vm).minimize()

        compose.runOnIdle { state.value = state.value.copy(minimized = false) }
        compose.onNodeWithText("Swipe left for chat").performClick()
        compose.onNodeWithText("Keep this unsent comment").assertIsDisplayed()

        // Drafts belong to one room session, not the next room the user joins.
        compose.runOnIdle {
            state.value = state.value.copy(room = LiveRoom("other-room", mapOf(
                "hostId" to "host", "hostUsername" to "host", "status" to "waiting", "title" to "Other Live Set",
            )))
        }
        compose.onNodeWithText("Swipe left for chat").performClick()
        compose.onNodeWithText("Say something…").assertIsDisplayed()
        compose.onNodeWithText("Keep this unsent comment").assertDoesNotExist()
    }

    @Test
    fun shortPullSnapsBackAndFlickOrLongPullMinimizes() {
        showRoom()
        val player = compose.onNodeWithText("Test Live Set", useUnmergedTree = true)
        val expandedRoom = compose.onNodeWithText("Recently Played")
        val start = player.fetchSemanticsNode().boundsInRoot.center
        val expandedTop = expandedRoom.getUnclippedBoundsInRoot().top
        compose.onRoot().performTouchInput {
            swipe(start, start + Offset(0f, height * .12f), durationMillis = 600)
        }
        assertEquals(start, player.fetchSemanticsNode().boundsInRoot.center)
        verify(vm, never()).minimize()

        compose.onRoot().performTouchInput {
            swipe(start, start + Offset(0f, height * .25f), durationMillis = 100)
        }
        expandedRoom.assertDoesNotExist()
        verify(vm).minimize()

        compose.mainClock.autoAdvance = false
        compose.runOnIdle { state.value = state.value.copy(minimized = false) }
        repeat(10) {
            compose.mainClock.advanceTimeByFrame()
            compose.waitForIdle()
        }
        assertTrue(expandedRoom.getUnclippedBoundsInRoot().top > expandedTop)
        compose.mainClock.autoAdvance = true
        assertEquals(start, player.fetchSemanticsNode().boundsInRoot.center)
        compose.onRoot().performTouchInput {
            down(start)
            moveTo(start + Offset(0f, height * .1f), delayMillis = 120)
        }
        assertTrue(expandedRoom.getUnclippedBoundsInRoot().top > expandedTop)
        compose.onRoot().performTouchInput {
            moveTo(start + Offset(0f, height * .6f), delayMillis = 800)
        }
        compose.onRoot().performTouchInput {
            advanceEventTime(150) // Release after a pause to exercise distance without fling velocity.
            up()
        }
        expandedRoom.assertDoesNotExist()
        verify(vm, times(2)).minimize()
    }

    @Test
    fun swipeUpMovesTheMiniPlayerAndOpensTheRoomOnRelease() {
        showRoom(minimized = true)
        val miniPlayer = compose.onNodeWithText("@host", useUnmergedTree = true)
        val start = miniPlayer.fetchSemanticsNode().boundsInRoot.center
        compose.onRoot().performTouchInput {
            down(start)
            moveTo(start - Offset(0f, height * .12f), delayMillis = 120)
        }
        assertTrue(miniPlayer.fetchSemanticsNode().boundsInRoot.center.y < start.y)
        verify(vm, never()).expand()

        compose.onRoot().performTouchInput {
            moveTo(start - Offset(0f, height * .65f), delayMillis = 600)
            advanceEventTime(150)
            up()
        }
        compose.onNodeWithText("Recently Played").assertIsDisplayed()
        verify(vm).expand()
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun chatProfileOpensAboveTheRoomAndDismissesBackToChat() {
        state.value = state.value.copy(messages = listOf(LiveMessage("message", mapOf(
            "uid" to "isa", "displayName" to "Isa", "text" to "Hello from chat",
            "gifURL" to "https://example.com/chat.gif",
        ))))
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        doAnswer { state.value = state.value.copy(minimized = true) }.whenever(vm).minimize()
        doAnswer { state.value = state.value.copy(minimized = false) }.whenever(vm).expand()
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LivePresentation(
                    state.value, vm, reviewPrompt,
                    profileDetails = { userID, close ->
                        fm.corus.android.ui.components.CorusModalBottomSheet(onDismissRequest = close) {
                            androidx.compose.material3.Text("Profile for $userID")
                            androidx.compose.material3.Button(onClick = close) {
                                androidx.compose.material3.Text("Close profile")
                            }
                        }
                    },
                    songDetails = { _, _ -> },
                    roomExpansion = rememberLiveRoomExpansion(state.value), parkInsetPx = 80f,
                )
            }
        }
        compose.onNodeWithText("New message").performClick()
        compose.onNodeWithText("Isa").assertIsDisplayed().performClick()
        compose.onNodeWithText("Profile for isa").assertIsDisplayed()
        verify(vm, never()).minimize()
        assertEquals(room, state.value.room)
        compose.onNodeWithText("Close profile").performClick()
        compose.onNodeWithText("Profile for isa").assertDoesNotExist()
        compose.onNodeWithText("Hello from chat").assertIsDisplayed()
        compose.onNodeWithText("Say something…").assertIsDisplayed()
        verify(vm, never()).minimize()
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    @Test
    fun dismissingReactionProfileReturnsToTheSameEmoji() {
        state.value = state.value.copy(messages = listOf(LiveMessage("message", mapOf(
            "uid" to "isa", "displayName" to "Isa", "text" to "Hello from chat",
            "gifURL" to "https://example.com/chat.gif",
            "chatReactions" to mapOf("❤️" to listOf("a"), "🔥" to listOf("b")),
        ))))
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.cachedChatReactionPeople(any())).thenReturn(mapOf(
            "a" to LivePerson("a", "alice", null),
            "b" to LivePerson("b", "bob", null),
        ))
        compose.setContent {
            Box(Modifier.fillMaxSize()) {
                LivePresentation(
                    state.value, vm, reviewPrompt,
                    profileDetails = { userId, close ->
                        fm.corus.android.ui.components.CorusModalBottomSheet(onDismissRequest = close) {
                            androidx.compose.material3.Text("Profile for $userId")
                            androidx.compose.material3.Button(onClick = close) {
                                androidx.compose.material3.Text("Close profile")
                            }
                        }
                    },
                    songDetails = { _, _ -> },
                    roomExpansion = rememberLiveRoomExpansion(state.value), parkInsetPx = 80f,
                )
            }
        }
        compose.onNodeWithText("New message").performClick()
        compose.onNodeWithText("🔥").performSemanticsAction(SemanticsActions.OnLongClick)
        compose.onNodeWithText("@bob").assertIsDisplayed().performClick()
        compose.onNodeWithText("Profile for b").assertIsDisplayed()
        compose.onNodeWithText("Close profile").performClick()
        compose.onNodeWithText("Profile for b").assertDoesNotExist()
        compose.onNodeWithText("@bob").assertIsDisplayed()
        compose.onNodeWithText("@alice").assertDoesNotExist()
        verify(vm, never()).minimize()
    }

    @Test
    fun swipeLeftOpensChatAndPullInChatKeepsRoomOpen() {
        showRoom()
        val chatButton = compose.onNodeWithText("Swipe left for chat")
        val y = chatButton.fetchSemanticsNode().boundsInRoot.center.y
        compose.onRoot().performTouchInput {
            swipe(Offset(width * .8f, y), Offset(width * .2f, y), durationMillis = 250)
        }
        val composer = compose.onNodeWithText("Say something…")
        composer.assertIsDisplayed()

        val chatStart = compose.onNodeWithText("Waiting for the next song", useUnmergedTree = true).fetchSemanticsNode().boundsInRoot.bottom
        val chatEnd = composer.fetchSemanticsNode().boundsInRoot.top
        compose.onRoot().performTouchInput {
            val range = chatEnd - chatStart
            swipe(Offset(centerX, chatStart + range * .55f), Offset(centerX, chatStart + range * .9f), durationMillis = 100)
        }
        composer.assertIsDisplayed()
        verify(vm, never()).minimize()
    }
}
