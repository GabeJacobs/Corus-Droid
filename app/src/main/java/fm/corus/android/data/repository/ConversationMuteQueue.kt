package fm.corus.android.data.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Main-thread queue shared by inbox, search and conversation, including during navigation. */
internal class ConversationMuteQueue(private val scope: CoroutineScope) {
    private val jobs = mutableMapOf<Pair<String, String>, Job>()
    private val changes = MutableStateFlow<Map<Pair<String, String>, Boolean>>(emptyMap())
    val pending = changes.asStateFlow()

    fun submit(uid: String, id: String, muted: Boolean, failed: (Exception) -> Unit, save: suspend () -> Unit) {
        val key = uid to id
        val previous = jobs[key]
        val job = scope.launch(start = CoroutineStart.LAZY) {
            try {
                previous?.join()
                save()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (jobs[key] === coroutineContext[Job]) failed(error)
            } finally {
                if (jobs.remove(key, coroutineContext[Job])) changes.value = changes.value - key
            }
        }
        jobs[key] = job
        changes.value = changes.value + (key to muted)
        job.start()
    }
}
