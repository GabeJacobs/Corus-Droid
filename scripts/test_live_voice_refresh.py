"""Execute the production readiness loops with a suspended membership request."""
from pathlib import Path
import os, subprocess, sys, tempfile
root = Path(__file__).resolve().parents[1]
relative = 'app/src/main/java/fm/corus/android/ui/screens/live/LiveVoice.kt'
source = subprocess.check_output(['git', '-C', str(root), 'show', 'HEAD:' + relative], text=True) if '--baseline' in sys.argv else (root / relative).read_text()
view_model = (root / 'app/src/main/java/fm/corus/android/ui/screens/live/LiveViewModel.kt').read_text()
assert 'catch (_: LiveVoiceReadinessTimeout)' in view_model, "A readiness timeout must retry the host connection before clearing microphone intent"
retry_start = view_model.index('                try {\n                    monitorVoice()', view_model.index('    private fun synchronizeVoice('))
retry_end = view_model.index('            } catch (error: CancellationException)', retry_start)
retry = view_model[retry_start:retry_end]
loops = source[source.index('        // Independent deadline:'):source.index('    fun isConnected(')]
release = source[source.index('    private fun releaseIfReady('):source.index('    private fun timing(')]
gate = (root / 'app/src/main/java/fm/corus/android/ui/screens/live/LiveVoiceReadiness.kt').read_text().split('internal data class', 1)[1]
harness = '''import kotlinx.coroutines.*
import java.util.UUID
internal data class''' + gate + '''
object SystemClock {
 var offset = 0L
 fun elapsedRealtime() = System.nanoTime() / 1000000 + offset
}
object Track { enum class Source { MICROPHONE } }
class Publication(val source: Track.Source, val sid: String)
class Local { val trackPublications = emptyMap<String, Publication>(); suspend fun setMicrophoneEnabled(value: Boolean) {} }
class Identity(val value: String)
class Remote(val identity: Identity?, val isMicrophoneEnabled: Boolean, val attributes: Map<String, String> = emptyMap())
class Room {
 enum class State { CONNECTED, RECONNECTING }
 var state = State.CONNECTED
 val localParticipant = Local()
 val remoteParticipants = mutableMapOf<String, Remote>()
}
class Probe(val sid: String, val seconds: Double)
class Repository {
 val result = CompletableDeferred<Map<String, Any>>()
 var calls = 0
 suspend fun voiceToken(room: String, session: String): Map<String, Any> { calls++; return result.await() }
}
internal class Harness {
 var room: Room? = Room()
 val repository = Repository()
 var readinessGate: LiveVoiceReadinessGate? = LiveVoiceReadinessGate("s", "t", setOf("listener"))
 var readinessStartedAt = SystemClock.elapsedRealtime()
 var prepareNow: (() -> Unit)? = null
 var microphoneDesired = true
 var readinessFailed = false
 var speechAllowed = false
 var requested = false
 var audience = setOf("listener")
 val challenges = mutableMapOf<String, Triple<LiveVoiceReadinessMessage, Double, Long>>()
 val probes = mutableMapOf<String, Probe>()
 val legacySubscriptions = mutableSetOf<String>()
 var sent = 0
 var measuredNonce: String? = null
 val timings = mutableListOf<String>()
 fun timing(stage: String, started: Long) { timings.add(stage) }
''' + release + '''
 fun start(scope: CoroutineScope, connection: Room, roomId: String = "room", session: String = "s") {
  suspend fun send(message: LiveVoiceReadinessMessage, topic: String, uid: String? = null) { sent++ }
  suspend fun acknowledge(uid: String, message: LiveVoiceReadinessMessage) {}
''' + loops + '''
}
class LiveVoiceReadinessTimeout : IllegalStateException()
object Log { fun d(tag: String, message: String) {} }
data class RetryState(
 val voiceConnected: Boolean = true,
 val voiceReconnecting: Boolean = false,
 val voiceLevels: Map<String, Float> = emptyMap(),
 val unmutedMicrophoneIDs: Set<String> = emptySet(),
 val mutedRemoteMicrophoneIDs: Set<String> = emptySet(),
)
class RetryHarness {
 var disconnects = 0
 var state = RetryState()
 val voice = this
 fun disconnect() { disconnects++ }
 fun update(transform: RetryState.() -> RetryState) { state = state.transform() }
 suspend fun run(monitorVoice: suspend () -> Unit) {
''' + retry + '''
 }
}
fun main() = runBlocking {
 val voice = Harness()
 val scope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job]))
 voice.start(scope, voice.room!!)
 withTimeout(4000) { while (voice.repository.calls == 0) delay(20) }
 val before = voice.sent
 delay(600)
 check(voice.sent > before) { "slow audience refresh blocked readiness probes" }
 check(voice.repository.calls == 1) { "refresh requests must not overlap" }
 val replacement = LiveVoiceReadinessGate("s", "t", setOf("listener"))
 voice.readinessStartedAt = SystemClock.elapsedRealtime()
 voice.readinessGate = replacement
 voice.repository.result.complete(mapOf("readinessProtocol" to 1, "audienceIDs" to emptyList<String>()))
 delay(100)
 check(!replacement.ready) { "stale refresh released new microphone attempt" }
 delay(250)
 voice.room!!.remoteParticipants["listener"] = Remote(Identity("listener"), false)
 SystemClock.offset = 5_000
 delay(250)
 check(!voice.speechAllowed) { "A connected listener still gets the six-second readiness window" }
 SystemClock.offset = 6_000
 withTimeout(1_000) { while (!voice.speechAllowed) delay(20) }
 check(voice.timings == listOf("listener_readiness_timeout"))
 SystemClock.offset = 10_001
 delay(250)
 check(!voice.readinessFailed) { "A connected listener's missing acknowledgment must not cause an error" }
 scope.cancel()

 SystemClock.offset = 0
 val noListener = Harness()
 val fallbackScope = CoroutineScope(coroutineContext + SupervisorJob(coroutineContext[Job]))
 noListener.start(fallbackScope, noListener.room!!)
 delay(250)
 check(!noListener.speechAllowed) { "Microphone opened during the connection grace period" }
 SystemClock.offset = 5_000
 withTimeout(1_000) { while (!noListener.speechAllowed) delay(20) }
 check(noListener.timings == listOf("listener_connect_timeout"))
 SystemClock.offset = 10_001
 delay(250)
 check(!noListener.readinessFailed) { "An unconnected listener must not cause a microphone error" }
 fallbackScope.cancel()

 val recovered = RetryHarness()
 var attempts = 0
 recovered.run { if (++attempts == 1) throw LiveVoiceReadinessTimeout() }
 check(attempts == 2 && recovered.disconnects == 1 && !recovered.state.voiceConnected)
 val stillUnavailable = RetryHarness()
 val failure = runCatching { stillUnavailable.run { throw LiveVoiceReadinessTimeout() } }.exceptionOrNull()
 check(failure is LiveVoiceReadinessTimeout && stillUnavailable.disconnects == 1)
 val broken = RetryHarness()
 runCatching { broken.run { error("unrelated connection failure") } }
 check(broken.disconnects == 0)
 println("PASS: Talk opens after five seconds for an unconnected audience; readiness retries still work")
}
'''
with tempfile.TemporaryDirectory() as folder:
    path = Path(folder) / 'VoiceRefresh.kt'; path.write_text(harness)
    binary = Path(folder) / 'voice-refresh.jar'
    home = '/Applications/Android Studio.app/Contents'
    lib = home + '/plugins/Kotlin/kotlinc/lib/kotlinx-coroutines-core-jvm.jar'
    env = dict(os.environ, JAVA_HOME=home + '/jbr/Contents/Home')
    subprocess.run(['bash', home + '/plugins/Kotlin/kotlinc/bin/kotlinc', str(path), '-cp', lib, '-include-runtime', '-d', str(binary)], env=env, check=True)
    subprocess.run([env['JAVA_HOME'] + '/bin/java', '-cp', str(binary) + ':' + lib, 'VoiceRefreshKt'], check=True)
