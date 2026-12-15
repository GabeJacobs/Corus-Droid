package fm.corus.android.ui.screens.live

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.content.IntentFilter
import kotlinx.coroutines.CompletableDeferred
import org.robolectric.Shadows
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import fm.corus.android.data.model.MusicService
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.domain.MusicServicePreference
import fm.corus.android.domain.NowPlayingManager
import fm.corus.android.domain.SaveChangedEvent
import fm.corus.android.domain.SpotifyPlaybackError
import fm.corus.android.domain.SpotifyPlaybackService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveSpotifyPreviewLifecycleTest {
    @Test fun backgroundRevisionsStaySuspendedAndReturnClearsOldConfirmation() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        var previewing = false
        val spotify = mock<SpotifyPlaybackService>()
        whenever(spotify.isLiveListenerPreviewSuspended).thenAnswer { previewing }
        val player = mock<NowPlayingManager>()
        whenever(player.endLiveSpotifyPlayback(any())).thenReturn(Job())
        val repository = mock<LiveRepository> {
            on { roomSessionId } doReturn "session"
            on { songSavesChanged } doReturn SongSaveChanges().events
            on { observeRecordingSaveChanges(org.mockito.kotlin.any()) } doReturn kotlinx.coroutines.flow.emptyFlow()
        }
        whenever(repository.discovery(any())).thenReturn(emptyFlow())
        whenever(repository.invites(any())).thenReturn(emptyFlow())
        val auth = mock<AuthRepository> {
            on { currentUser } doReturn MutableStateFlow(null)
            on { currentUserId } doReturn "listener"
        }
        val music = mock<MusicServicePreference> {
            on { current } doReturn MutableStateFlow(MusicService.SPOTIFY)
        }
        val vm = LiveViewModel(ApplicationProvider.getApplicationContext(), repository, auth, spotify,
            mock(), player, music, mock(), mock(), mock { on { hasFullAccessFlow } doReturn MutableStateFlow(false) }, SaveChangedEvent(),
            spotifySaveAutoAdd = mock(), appleMusicSaveAutoAdd = mock())
        fun field(name: String) = LiveViewModel::class.java.getDeclaredField(name).apply { isAccessible = true }
        try {
            runCurrent()
            val room = LiveRoom("room", mapOf("hostId" to "host", "status" to "playing",
                "current" to mapOf("id" to "room-song", "title" to "Song", "durationMs" to 180_000),
                "deadline" to Long.MAX_VALUE, "leaseUntil" to Long.MAX_VALUE, "revision" to 2L))
            @Suppress("UNCHECKED_CAST")
            val state = field("_state").get(vm) as MutableStateFlow<LiveUiState>
            state.value = state.value.copy(uid = "listener", room = room, audioReady = true)
            field("confirmedRevision").set(vm, 1L)
            field("expectedUri").set(vm, "spotify:track:old")
            previewing = true
            clearInvocations(spotify)
            val synchronize = LiveViewModel::class.java.getDeclaredMethod("synchronize", LiveRoom::class.java, Boolean::class.javaPrimitiveType)
                .apply { isAccessible = true }
            assertNull(synchronize.invoke(vm, room, false))
            verify(spotify, never()).pauseImmediately()
            verify(spotify, never()).followLiveListenerTrack(any(), any())
            // The return handler clears confirmation before scheduling the new
            // room revision, so it cannot resume the outgoing song at an old time.
            vm.onStart(mock<LifecycleOwner>())
            verify(spotify).liveListenerTrackUri = null
            assertNull(field("confirmedRevision").get(vm))
            assertNull(field("expectedUri").get(vm))
            assertEquals("room", vm.state.value.room?.id)
            // Explicit room exit must also leave Spotify's selected song alone.
            field("ownsLivePlayback").setBoolean(vm, true)
            field("expectedUri").set(vm, "spotify:track:old")
            LiveViewModel::class.java.getDeclaredMethod("releasePlayback").apply { isAccessible = true }.invoke(vm)
            verify(player).endLiveSpotifyPlayback(pauseSpotify = false)
        } finally {
            vm.viewModelScope.cancel()
            LiveViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
            Dispatchers.resetMain()
        }
    }

    @Test fun returningFromSpotifyDoesNotCancelPlaybackOrBlockTheNextRevision() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val context = ApplicationProvider.getApplicationContext<Application>()
        val launcher = ComponentName("com.spotify.music", "com.spotify.music.MainActivity")
        Shadows.shadowOf(context.packageManager).apply {
            addActivityIfNotPresent(launcher)
            addIntentFilterForActivity(launcher, IntentFilter(Intent.ACTION_MAIN).apply { addCategory(Intent.CATEGORY_LAUNCHER) })
        }
        val spotify = mock<SpotifyPlaybackService>()
        val authorized = CompletableDeferred<Unit>()
        val starts = mutableListOf<String>()
        var onPlay: () -> Unit = {}
        whenever(spotify.positionSeconds).thenReturn(MutableStateFlow(0.0))
        whenever(spotify.seek(any())).thenReturn(true)
        whenever(spotify.play(any(), any(), any(), anyOrNull(), any(), any())).doSuspendableAnswer {
            starts += it.getArgument<String>(0)
            onPlay()
            authorized.await()
        }
        val repository = mock<LiveRepository> {
            on { roomSessionId } doReturn "session"
            on { songSavesChanged } doReturn SongSaveChanges().events
            on { observeRecordingSaveChanges(any()) } doReturn emptyFlow()
            onBlocking { call(any(), any(), any()) } doReturn emptyMap()
        }
        whenever(repository.discovery(any())).thenReturn(emptyFlow())
        whenever(repository.spotifyUri(any())).thenReturn("spotify:track:same")
        val auth = mock<AuthRepository> { on { currentUser } doReturn MutableStateFlow(null) }
        val vm = LiveViewModel(context, repository, auth, spotify, mock(), mock(),
            mock { on { current } doReturn MutableStateFlow(MusicService.SPOTIFY) }, mock(),
            mock(), mock { on { hasFullAccessFlow } doReturn MutableStateFlow(false) }, SaveChangedEvent(), spotifySaveAutoAdd = mock(), appleMusicSaveAutoAdd = mock())
        fun field(name: String) = LiveViewModel::class.java.getDeclaredField(name).apply { isAccessible = true }
        val owner = mock<LifecycleOwner>()
        try {
            runCurrent()
            @Suppress("UNCHECKED_CAST")
            val state = field("_state").get(vm) as MutableStateFlow<LiveUiState>
            fun setSong(revision: Long) {
                val room = LiveRoom("room", mapOf("hostId" to "host", "status" to "playing",
                    "current" to mapOf("id" to "same", "source" to "spotify", "title" to "Song", "durationMs" to 180_000),
                    "startedAt" to System.currentTimeMillis(), "deadline" to Long.MAX_VALUE,
                    "leaseUntil" to Long.MAX_VALUE, "revision" to revision))
                state.value = state.value.copy(uid = "listener", room = room)
            }
            state.value = state.value.copy(playbackProvider = MusicService.SPOTIFY)
            setSong(1)
            vm.onStart(owner)
            runCurrent()
            assertEquals(listOf("same"), starts)
            vm.onStop(owner)
            vm.onStart(owner)
            runCurrent()
            authorized.complete(Unit)
            runCurrent()
            assertEquals(listOf("same"), starts)
            assertTrue(vm.state.value.audioReady)
            setSong(2)
            vm.onStart(owner)
            runCurrent()
            assertEquals(listOf("same", "same"), starts)
            assertEquals(2L, field("confirmedRevision").get(vm))

            // A failure can arrive before Corus receives the foreground callback.
            // Those are interactive attempts, not locked-screen recoveries.
            starts.clear()
            setSong(3)
            onPlay = {
                vm.onStop(owner)
                throw SpotifyPlaybackError.NotConnected()
            }
            repeat(4) {
                vm.onStart(owner)
                runCurrent()
            }
            assertEquals(2, starts.size)
            onPlay = {}
            setSong(4)
            vm.onStart(owner)
            runCurrent()
            assertEquals(4L, field("confirmedRevision").get(vm))
        } finally {
            vm.viewModelScope.cancel()
            LiveViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
            Dispatchers.resetMain()
        }
    }
}
