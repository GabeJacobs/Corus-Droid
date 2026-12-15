package fm.corus.android.ui.screens.live

import fm.corus.android.domain.SpotifyPlaybackError
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class LivePlaybackJobsTest {
    private val turn = LiveSpotifyTurn("room", 1, "song")
    private val jobs = LivePlaybackJobs()

    @Test fun spotifyReturnKeepsThePendingPlay() = runTest {
        val started = CompletableDeferred<Unit>()
        val authorized = CompletableDeferred<Unit>()
        var plays = 0
        val original = jobs.start(this, turn) {
            started.complete(Unit)
            authorized.await()
            plays++
        }
        started.await()
        val returned = jobs.start(this, turn) { plays++ }
        authorized.complete(Unit)
        returned?.join()
        assertSame(original, returned)
        assertFalse(original!!.isCancelled)
        assertEquals(1, plays)
    }

    @Test fun failedConnectionGetsOneRetryThenWaitsForExplicitRetryOrNextSong() = runTest {
        var attempts = 0
        repeat(5) {
            jobs.start(this, turn) {
                attempts++
                jobs.failed(SpotifyPlaybackError.NotConnected(), true)
            }?.join()
        }
        assertEquals(2, attempts)
        jobs.start(this, turn, force = true) { attempts++; jobs.confirmed() }?.join()
        assertEquals(3, attempts)
        jobs.start(this, turn) { attempts++; jobs.failed(SpotifyPlaybackError.AuthorizationCancelled(), true) }?.join()
        assertNull(jobs.start(this, turn) { fail() })
        jobs.start(this, turn.copy(revision = 2)) { attempts++ }?.join()
        assertEquals(5, attempts)
    }

    @Test fun changesCancelStaleWorkAndLeaveTheNextPlayEligible() = runTest {
        for (next in listOf(null, turn.copy(roomId = "another"), turn.copy(revision = 2), turn.copy(trackId = "other"))) {
            val first = jobs.start(this, turn) { awaitCancellation() }
            var ran = false
            jobs.start(this, next) { ran = true }?.join()
            assertTrue(first!!.isCancelled)
            assertTrue(ran)
            jobs.cancel()
        }
    }

    @Test fun aLockedPhoneCanStillConnectAfterUnlock() = runTest {
        repeat(4) {
            jobs.start(this, turn) { jobs.failed(SpotifyPlaybackError.NotConnected(), false) }?.join()
        }
        var recovered = false
        jobs.start(this, turn) { recovered = true }?.join()
        assertTrue(recovered)
    }
}
