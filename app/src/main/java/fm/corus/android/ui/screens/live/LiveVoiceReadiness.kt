package fm.corus.android.ui.screens.live

import java.util.UUID

internal data class LiveVoiceReadinessMessage(val session: String, val track: String, val nonce: String)

internal class LiveVoiceReadinessGate(session: String, track: String, audience: Set<String>, nonce: String = UUID.randomUUID().toString()) {
    val message = LiveVoiceReadinessMessage(session, track, nonce)
    var audience: Set<String> = audience
        private set
    @Volatile var ready = audience.isEmpty()
        private set
    var legacySubscribed = false
    fun updateAudience(ids: Set<String>) { audience = ids; if (ids.isEmpty()) ready = true }
    fun acknowledge(from: String, value: LiveVoiceReadinessMessage) {
        if (from in audience && value == message) ready = true
    }
    fun allowWithoutConnectedAudience(connected: Set<String>): Boolean {
        if (ready || audience.any { it in connected }) return false
        ready = true
        return true
    }
    fun allowAfterReadinessTimeout() { ready = true }
    fun allowLegacy(connected: Set<String>, capable: Set<String>) {
        if (legacySubscribed && audience.intersect(capable).isEmpty() && audience.intersect(connected - capable).isNotEmpty()) ready = true
    }
}

// Invoke once outside the lock when rendered audio reaches the unchanged threshold.
internal class LiveVoiceReadinessSignal {
    private var rendered = 0.0
    private var target: Double? = null
    private var notify: (() -> Unit)? = null
    val seconds: Double get() = synchronized(this) { rendered }
    fun whenRendered(after: Double, callback: () -> Unit) {
        val ready = synchronized(this) {
            target = after + 0.15; notify = callback
            if (rendered >= after + 0.15) { target = null; notify = null; callback } else null
        }
        ready?.invoke()
    }
    fun advance(seconds: Double) {
        val ready = synchronized(this) {
            rendered += seconds
            if (target?.let { rendered >= it } == true) {
                val callback = notify; target = null; notify = null; callback
            } else null
        }
        ready?.invoke()
    }
}
