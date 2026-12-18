package fm.corus.android.ui.screens.live

import com.spotify.protocol.types.PlayerState
import com.spotify.protocol.types.Track
import fm.corus.android.domain.SpotifyPlaybackService
import fm.corus.android.data.model.MusicService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class LiveSpotifySyncTest {
    private val uri = "spotify:track:4cOdK2wGLETKBW3PvgPWqT"
    private val spotify = mock<SpotifyPlaybackService>()

    private suspend fun prepareSnapshot(positionMs: Long, paused: Boolean = false, trackUri: String = uri) {
        val track = Track(null, emptyList(), null, 180_000L, "Song", trackUri, null, false, false)
        whenever(spotify.refreshState(any())).thenReturn(PlayerState(track, paused, 1f, positionMs, null, null))
        whenever(spotify.currentTrackUri).thenReturn(MutableStateFlow(uri))
        whenever(spotify.isPlaying).thenReturn(MutableStateFlow(true))
        whenever(spotify.positionSeconds).thenReturn(MutableStateFlow(15.0))
        whenever(spotify.seek(any())).thenReturn(true)
        whenever(spotify.resume()).thenReturn(true)
    }

    @Test fun hostWaitsOutTransientEmptyStateOnStaleConnection() = runTest {
        prepareSnapshot(0L, trackUri = "")
        val empty = spotify.refreshState()
        prepareSnapshot(30_000L)
        val healthy = spotify.refreshState()
        whenever(spotify.isConnected).thenReturn(true)
        whenever(spotify.resetUnresponsiveLiveHostConnection()).thenReturn(true)
        whenever(spotify.refreshState(any())).thenReturn(null, null, empty, healthy)
        whenever(spotify.attemptSilentReconnect()).thenReturn(true)
        assertEquals(true, spotify.syncLiveTrack(uri, false, { 30_000L }, hosting = true) {})
        verify(spotify).resetUnresponsiveLiveHostConnection()
        verify(spotify, never()).cueEmptyLiveHostPlayer(any())
        verify(spotify, never()).seek(any())
    }

    @Test fun hostOnlyCuesWhenReconnectedPlayerIsExplicitlyEmpty() = runTest {
        prepareSnapshot(0L, trackUri = "")
        val empty = spotify.refreshState()
        prepareSnapshot(500L)
        val fresh = spotify.refreshState()
        whenever(spotify.refreshState(any())).thenReturn(null, null, empty, empty, fresh)
        whenever(spotify.attemptSilentReconnect()).thenReturn(true)
        whenever(spotify.cueEmptyLiveHostPlayer(uri)).thenReturn(true)
        assertEquals(true, spotify.syncLiveTrack(uri, false, { 33_000L }, hosting = true) {})
        verify(spotify).cueEmptyLiveHostPlayer(uri)
        verify(spotify).seek(33.0)
    }

    @Test fun hostDoesNotRestartOnTimeoutOrOneMiss() = runTest {
        prepareSnapshot(30_000L)
        val healthy = spotify.refreshState()
        whenever(spotify.refreshState(any())).thenReturn(null, healthy)
        assertEquals(true, spotify.syncLiveTrack(uri, false, { 30_000L }, hosting = true) {})
        verify(spotify, never()).attemptSilentReconnect()
        whenever(spotify.refreshState(any())).thenReturn(null)
        whenever(spotify.attemptSilentReconnect()).thenReturn(true)
        assertNull(spotify.syncLiveTrack(uri, false, { 30_000L }, hosting = true) {})
        verify(spotify, never()).cueEmptyLiveHostPlayer(any())
        verify(spotify, never()).resume()
        verify(spotify, never()).seek(any())
    }

    @Test fun explicitHostUnmuteResumesAndSeeks() = runTest {
        prepareSnapshot(15_000L, paused = true)
        assertEquals(true, spotify.syncLiveTrack(uri, true, { 30_000L }, hosting = true) {})
        verify(spotify).resume()
        verify(spotify).seek(30.0)
    }

    @Test fun hostBackoffIsBoundedAndDoesNotCarryIntoNextSong() {
        val retry = LiveHostSpotifyRecovery()
        val turn = LiveSpotifyTurn("room", 1, "song")
        assertEquals(true, retry.ready(turn, 0, false))
        assertEquals(false, retry.failed(0))
        assertEquals(false, retry.ready(turn, 14_999, false))
        assertEquals(true, retry.ready(turn, 15_000, false))
        assertEquals(true, retry.failed(15_000))
        assertEquals(false, retry.ready(turn, 44_999, false))
        repeat(5) { retry.failed(45_000) }
        assertEquals(true, retry.ready(turn, 105_000, false))
        assertEquals(true, retry.ready(turn.copy(revision = 2), 46_000, false))
    }

    @Test fun hostReconnectsSilentlyAfterRepeatedMissingStateAndUsesFreshPosition() = runTest {
        prepareSnapshot(10_000L)
        val fresh = spotify.refreshState()
        whenever(spotify.refreshState(any())).thenReturn(null, null, fresh)
        whenever(spotify.attemptSilentReconnect()).thenReturn(true)
        assertEquals(true, spotify.syncLiveTrack(uri, false, { 32_000L }, hosting = true) {})
        verify(spotify).attemptSilentReconnect()
        verify(spotify).seek(32.0)
        verify(spotify, never()).resume()
    }

    @Test fun hostRespectsLocalPause() = runTest {
        prepareSnapshot(10_000L, paused = true)
        spotify.syncLiveTrack(uri, false, { 32_000L }, hosting = true) {}
        verify(spotify, never()).resume()
        verify(spotify, never()).seek(any())
        verify(spotify, never()).attemptSilentReconnect()
    }

    @Test fun hostAbandonsRecoveryWhenTurnChanges() = runTest {
        whenever(spotify.refreshState(any())).thenReturn(null)
        var current = true
        whenever(spotify.attemptSilentReconnect()).thenAnswer { current = false; true }
        assertNull(spotify.syncLiveTrack(uri, false, { if (current) 30_000L else null }, hosting = true) {})
        verify(spotify).attemptSilentReconnect()
        verify(spotify, never()).seek(any())
        verify(spotify, never()).resume()
    }

    @Test fun stalePositionDoesNotInterruptInSyncPlayback() = runTest {
        prepareSnapshot(positionMs = 30_000L)

        assertEquals(true, spotify.syncLiveTrack(uri, false, { 30_000L }) {})

        verify(spotify, never()).seek(any())
        verify(spotify, never()).resume()
    }

    @Test fun confirmedDriftStillSeeksToRoomPosition() = runTest {
        prepareSnapshot(positionMs = 27_000L)
        val first = spotify.refreshState()
        prepareSnapshot(positionMs = 27_400L)
        val second = spotify.refreshState()
        whenever(spotify.refreshState(any())).thenReturn(first, second)

        assertEquals(true, spotify.syncLiveTrack(uri, false, { 30_000L }) {})

        verify(spotify).seek(30.0)
    }

    @Test fun sustainedGapJustOverOneSecondSeeks() = runTest {
        prepareSnapshot(positionMs = 28_850L)
        val first = spotify.refreshState()
        prepareSnapshot(positionMs = 29_250L)
        val second = spotify.refreshState()
        whenever(spotify.refreshState(any())).thenReturn(first, second)
        var now = 30_000L

        assertEquals(true, spotify.syncLiveTrack(uri, false, { now.also { now = 30_400L } }) {})

        verify(spotify).seek(30.4)
    }

    @Test fun spotifyCatalogTransitionsDoNotAllowListenerLag() = runTest {
        assertEquals(false, supportsLiveListenerGrace(MusicService.SPOTIFY, false, false))
        assertEquals(false, supportsLiveListenerGrace(MusicService.SPOTIFY, false, null))
        assertEquals(false, supportsLiveListenerGrace(MusicService.SPOTIFY, true, false))
        assertEquals(false, supportsLiveListenerGrace(MusicService.SPOTIFY, false, true))
        assertEquals(true, supportsLiveListenerGrace(MusicService.SPOTIFY, true, true))
        assertEquals(true, supportsLiveListenerGrace(MusicService.APPLE_MUSIC, false, false))
    }

    @Test fun frozenProviderPositionDoesNotSeek() = runTest {
        prepareSnapshot(positionMs = 0)

        assertEquals(true, spotify.syncLiveTrack(uri, false, { 30_000L }) {})

        verify(spotify, never()).seek(any())
    }

    @Test fun exactlyOneSecondDoesNotSeek() = runTest {
        prepareSnapshot(positionMs = 29_000L)

        assertEquals(true, spotify.syncLiveTrack(uri, false, { 30_000L }) {})

        verify(spotify, never()).seek(any())
    }

    @Test fun missingSnapshotDefersCorrection() = runTest {
        prepareSnapshot(positionMs = 0)
        whenever(spotify.refreshState(any())).thenReturn(null)

        assertNull(spotify.syncLiveTrack(uri, false, { 30_000L }) {})

        verify(spotify, never()).seek(any())
        verify(spotify, never()).resume()
    }

    @Test fun pausedSpotifyResumesWithoutSeekingWhenAlreadyInSync() = runTest {
        prepareSnapshot(positionMs = 30_000L, paused = true)

        assertEquals(true, spotify.syncLiveTrack(uri, false, { 30_000L }) {})

        verify(spotify).resume()
        verify(spotify, never()).seek(any())
    }

    @Test fun intentionalTrackEndPauseIsNotResumedBySynchronization() = runTest {
        prepareSnapshot(positionMs = 179_700, paused = true)
        whenever(spotify.liveListenerEndHeld).thenReturn(true)
        whenever(spotify.liveListenerTrackUri).thenReturn(uri)

        assertNull(spotify.syncLiveTrack(uri, false, { 179_700 }) {})

        verify(spotify, never()).resume()
        verify(spotify, never()).seek(any())
    }

    @Test fun differentTrackRequestsRecoveryWithoutSeekingIt() = runTest {
        prepareSnapshot(positionMs = 0, trackUri = "spotify:track:another")

        assertEquals(false, spotify.syncLiveTrack(uri, false, { 30_000L }) {})

        verify(spotify, never()).seek(any())
    }
}
