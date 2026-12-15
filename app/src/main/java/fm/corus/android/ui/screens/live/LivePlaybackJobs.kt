package fm.corus.android.ui.screens.live

import fm.corus.android.domain.SpotifyPlaybackError
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal data class LiveSpotifyTurn(val roomId: String, val revision: Long, val trackId: String)

/** Main-thread owner of Live playback. Only Spotify listeners supply a turn. */
internal class LivePlaybackJobs {
    private var job: Job? = null
    private var current: LiveSpotifyTurn? = null
    private var failures = 0
    val active get() = job?.isActive == true

    fun start(scope: CoroutineScope, turn: LiveSpotifyTurn?, force: Boolean = false, block: suspend () -> Unit): Job? {
        if (turn != null && turn == current && !force) {
            // Spotify's authorization activity can foreground Corus before
            // App Remote finishes connecting. Keep its continuation alive.
            if (active) return job
            if (failures >= MAX_ATTEMPTS) return null
        } else {
            current = turn
            failures = 0
        }
        job?.cancel()
        // Publish ownership before Main.immediate can run the first callback.
        val next = scope.launch(start = CoroutineStart.LAZY) { block() }
        job = next
        next.start()
        return next
    }

    fun failed(error: Exception, foreground: Boolean) {
        if (current == null) return
        when {
            error is SpotifyPlaybackError.AuthorizationCancelled ||
                error is SpotifyPlaybackError.PlaybackUnconfirmed -> failures = MAX_ATTEMPTS
            // A locked device cannot show authorization. Silent recovery
            // should not consume the listener's foreground retry.
            foreground -> failures++
        }
    }

    fun confirmed() {
        failures = 0
    }

    fun cancel() {
        job?.cancel()
        job = null
        current = null
        failures = 0
    }

    private companion object {
        // Spotify's own silent and post-authorization retries run inside
        // each attempt. Allow one more sync after a connection failure.
        const val MAX_ATTEMPTS = 2
    }
}
