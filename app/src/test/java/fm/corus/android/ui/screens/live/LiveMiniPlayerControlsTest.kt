package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import fm.corus.android.data.model.MusicService
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "en-rUS-w393dp-h800dp")
class LiveMiniPlayerControlsTest {
    @get:Rule val compose = createComposeRule()

    @Test fun songCreditFollowsTheCurrentDJ() {
        val vm = mock<LiveViewModel>()
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.serverTime()).thenReturn(1_000L)
        val guest = mapOf("uid" to "guest", "displayName" to "isa")
        val song = mapOf("id" to "song", "title" to "First song", "durationMs" to 180_000)
        val fields = mapOf(
            "hostId" to "host", "hostUsername" to "gabe", "status" to "playing",
            "current" to song, "djs" to listOf(guest), "startedAt" to 1, "deadline" to 180_001,
        )
        val state = mutableStateOf(LiveUiState(uid = "listener", room = LiveRoom("room", fields), minimized = true))
        compose.setContent { LiveMiniPlayer(state.value, vm) }
        compose.onNodeWithContentDescription("@gabe").assertIsDisplayed()

        compose.runOnIdle {
            val next = song + mapOf("id" to "next", "title" to "Second song", "playedBy" to guest)
            state.value = state.value.copy(room = LiveRoom("room", fields + ("current" to next)))
        }
        compose.onNodeWithContentDescription("@isa").assertIsDisplayed()
        compose.onNodeWithContentDescription("@gabe").assertDoesNotExist()

        compose.runOnIdle {
            state.value = state.value.copy(room = LiveRoom("room", fields + ("status" to "waiting")))
        }
        compose.onNodeWithContentDescription("@gabe").assertIsDisplayed()
    }

    @Test fun unavailableSpotifySongDoesNotAskListenerToConnectAProvider() {
        val vm = mock<LiveViewModel>()
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.serverTime()).thenReturn(1_000L)
        val fields = mapOf(
            "hostId" to "host", "hostUsername" to "host", "status" to "playing", "revision" to 3L,
            "current" to mapOf("id" to "song", "title" to "Song", "artistName" to "Artist", "durationMs" to 180_000),
            "startedAt" to 1, "deadline" to 180_001,
        )
        val room = LiveRoom("room", fields)
        val state = mutableStateOf(LiveUiState(
            uid = "listener", room = room, minimized = true, playbackProvider = MusicService.SPOTIFY,
            audioReady = false, spotifyUnavailableRevision = 3L,
        ))
        compose.setContent { LiveMiniPlayer(state.value, vm) }
        compose.onNodeWithText("Not available on Spotify").assertIsDisplayed()
        compose.onNodeWithText("Connect a streaming provider").assertDoesNotExist()

        compose.runOnIdle {
            state.value = state.value.copy(room = LiveRoom("room", fields + ("revision" to 4L)), audioReady = true)
        }
        compose.onNodeWithText("Not available on Spotify").assertDoesNotExist()
        compose.onNodeWithText("Connect a streaming provider").assertDoesNotExist()

        compose.runOnIdle {
            state.value = state.value.copy(audioReady = false, playbackProvider = null, spotifyUnavailableRevision = null)
        }
        compose.onNodeWithText("Connect a streaming provider").assertIsDisplayed()
    }

    @Test fun controlsStayMountedThroughSkipAndQueueExhaustion() {
        val vm = mock<LiveViewModel>()
        whenever(vm.profile).thenReturn(MutableStateFlow(null))
        whenever(vm.serverTime()).thenReturn(1_000L)
        val song = mapOf("id" to "song", "title" to "Song", "durationMs" to 180_000)
        fun room(waiting: Boolean = false, pending: Boolean = false, queued: Boolean = true) = LiveRoom("room", mapOf(
            "hostId" to "host", "hostUsername" to "host", "status" to if (waiting) "waiting" else "playing",
            "current" to if (waiting) null else song, "queue" to if (queued) listOf(song) else emptyList<Any>(),
            "startedAt" to 1, "deadline" to 180_001,
            "pendingSkip" to if (pending) mapOf("id" to "skip") else null,
        ))
        val state = mutableStateOf(LiveUiState(uid = "host", room = room(), minimized = true))
        compose.setContent { LiveMiniPlayer(state.value, vm) }
        val next = compose.onNodeWithContentDescription("Skip song")
        val mute = compose.onNodeWithContentDescription("Mute audio")
        next.assertIsDisplayed().assertIsEnabled()
        mute.assertIsDisplayed().assertIsEnabled()
        compose.runOnIdle { state.value = state.value.copy(room = room(pending = true, queued = false)) }
        next.assertIsDisplayed().assertIsEnabled()
        mute.assertIsDisplayed().assertIsEnabled()
        compose.runOnIdle { state.value = state.value.copy(room = room(queued = false)) }
        next.assertIsDisplayed().assertIsNotEnabled()
        mute.assertIsDisplayed().assertIsEnabled()
        compose.runOnIdle { state.value = state.value.copy(room = room(waiting = true, queued = false)) }
        next.assertIsDisplayed().assertIsNotEnabled()
        mute.assertIsDisplayed().assertIsNotEnabled()
    }
}
