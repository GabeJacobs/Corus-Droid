package fm.corus.android.ui.screens.live

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

internal data class LiveSpotifyTurn(val roomId: String, val revision: Long, val trackId: String)

internal class LivePlaybackJobs {
    private var job: Job? = null
    val active get() = job?.isActive == true

    fun start(scope: CoroutineScope, turn: LiveSpotifyTurn?, force: Boolean = false, block: suspend () -> Unit): Job? {
        job?.cancel()
        job = scope.launch { block() }
        return job
    }

    fun failed(error: Exception, foreground: Boolean) {}
    fun confirmed() {}
    fun cancel() { job?.cancel() }
}
