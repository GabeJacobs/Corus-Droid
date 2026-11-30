package fm.corus.android.ui.screens.live

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException

// Confined to the main dispatcher, like LiveRepository's UI callers.
internal class LiveTalkStartup(private val now: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private class Pending(val room: String, val user: String, val started: Long,
                          val response: CompletableDeferred<LiveFields> = CompletableDeferred())
    private var pending: Pending? = null

    suspend fun start(room: String, user: String, operation: suspend () -> LiveFields): LiveFields {
        val request = Pending(room, user, now())
        pending = request
        try {
            return operation().also { request.response.complete(it) }
        } catch (error: Throwable) {
            request.response.completeExceptionally(error)
            if (pending === request) pending = null
            throw error
        }
    }

    suspend fun takeAccess(room: String, session: String, user: String): LiveFields? {
        val request = pending ?: return null
        if (request.room != room || request.user != user || now() - request.started >= 20_000) return null
        val response = try { request.response.await() }
        catch (error: CancellationException) { throw error }
        catch (_: Exception) { return null }
        if (pending !== request) return null
        pending = null
        val access = response["voiceAccess"].liveFields() ?: return null
        if (response["voiceSession"] != session || now() - request.started >= 20_000 ||
            access["url"] !is String || access["token"] !is String ||
            (access["readinessProtocol"] as? Number)?.toInt() != 1 ||
            (access["audienceIDs"] as? List<*>)?.all { it is String } != true) return null
        return access
    }
}
