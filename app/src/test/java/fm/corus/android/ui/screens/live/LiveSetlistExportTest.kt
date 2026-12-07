package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import fm.corus.android.data.model.MusicService
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.data.repository.SubscriptionRepository
import fm.corus.android.domain.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveSetlistExportTest {
    @Test fun appleMusicGetsAll145SongsInsteadOfCallingSpotify() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val repository = mock<LiveRepository> {
            on { songSavesChanged } doReturn SongSaveChanges().events
            on { observeRecordingSaveChanges(org.mockito.kotlin.any()) } doReturn kotlinx.coroutines.flow.emptyFlow()
        }
        val apple = mock<AppleMusicPlayback>()
        val preferences = mock<MusicServicePreference> { on { current } doReturn MutableStateFlow(MusicService.APPLE_MUSIC) }
        val auth = mock<AuthRepository> { on { currentUser } doReturn MutableStateFlow(null) }
        val subscriptions = mock<SubscriptionRepository> { on { hasFullAccessFlow } doReturn MutableStateFlow(false) }
        val room = LiveRoom("long-show", mapOf("hostUsername" to "dj", "title" to "Long show", "status" to "ended"))
        whenever(repository.room("long-show")).thenReturn(room)
        val tracksWithNoCredits = (1..145).map {
            mapOf("id" to "song-$it", "title" to "Song $it", "artist" to "Artist", "source" to "spotify", "durationMs" to 180000)
        }
        val tracksWithCredits = tracksWithNoCredits.map {
            it + ("playedBy" to mapOf("uid" to "first", "displayName" to "first-dj"))
        } + (tracksWithNoCredits.last() + mapOf(
            "source" to "soundcloud", "playedBy" to mapOf("uid" to "second", "displayName" to "@second-dj"),
        ))
        whenever(repository.call("setlist", "long-show")).thenReturn(mapOf(
            "tracks" to tracksWithCredits,
            "complete" to true,
        ))
        whenever(apple.exportPlaylist(any(), any(), any(), any())).thenReturn("https://music.apple.com/playlist/full")
        val vm = LiveViewModel(ApplicationProvider.getApplicationContext(), repository, auth, mock(), apple,
            mock(), preferences, mock(), mock(), subscriptions, SaveChangedEvent(), mock(), mock())
        try {
            var blocked = false
            try { vm.exportSetlist("long-show") } catch (_: IllegalStateException) { blocked = true }
            org.junit.Assert.assertTrue("Free exports must be blocked before provider calls", blocked)
            verify(apple, never()).exportPlaylist(any(), any(), any(), any())
            verify(repository, never()).call(eq("setlist"), any(), any())
            whenever(subscriptions.hasFullAccess).thenReturn(true)
            assertEquals("https://music.apple.com/playlist/full", vm.exportSetlist("long-show"))
            val tracks = argumentCaptor<List<QueuedTrack>>()
            verify(apple).exportPlaylist(eq("live_long-show"), eq("Corus Live · Long show"),
                eq("A live set on Corus featuring @first-dj and @second-dj."), tracks.capture())
            assertEquals((1..145).map { "Song $it" }, tracks.firstValue.map { it.trackName })
            whenever(repository.room("long-show")).thenReturn(
                LiveRoom("long-show", mapOf("hostUsername" to "guest-dj", "status" to "ended")),
            )
            whenever(repository.call("setlist", "long-show")).thenReturn(mapOf(
                "tracks" to tracksWithNoCredits, "complete" to true,
            ))
            vm.exportSetlist("long-show")
            verify(apple).exportPlaylist(eq("live_long-show"), eq("Corus Live · Setlist"), eq("A live set on Corus"), any())
            verify(repository, never()).exportSetlist(any())
        } finally { vm.viewModelScope.cancel(); Dispatchers.resetMain() }
    }
}
