"""Execute the production readiness loops with a suspended membership request."""
from pathlib import Path
import os, subprocess, sys, tempfile
root = Path(__file__).resolve().parents[1]
relative = 'app/src/main/java/fm/corus/android/ui/screens/live/LiveVoice.kt'
source = subprocess.check_output(['git', '-C', str(root), 'show', 'HEAD:' + relative], text=True) if '--baseline' in sys.argv else (root / relative).read_text()
loops = source[source.index('        // Independent deadline:'):source.index('    fun isConnected(')]
gate = (root / 'app/src/main/java/fm/corus/android/ui/screens/live/LiveVoiceReadiness.kt').read_text().split('internal data class', 1)[1]
harness = '''import kotlinx.coroutines.*
import java.util.UUID
internal data class''' + gate + '''
object SystemClock { fun elapsedRealtime() = System.nanoTime() / 1000000 }
object Track { enum class Source { MICROPHONE } }
class Publication(val source: Track.Source, val sid: String)
class Local { val trackPublications = emptyMap<String, Publication>(); suspend fun setMicrophoneEnabled(value: Boolean) {} }
class Identity(val value: String)
class Remote(val identity: Identity?, val isMicrophoneEnabled: Boolean)
class Room {
 enum class State { CONNECTED, RECONNECTING }
 var state = State.CONNECTED
 val localParticipant = Local()
 val remoteParticipants = emptyMap<String, Remote>()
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
 var readinessStartedAt = 0L
 var prepareNow: (() -> Unit)? = null
 var readinessFailed = false
 var speechAllowed = false
 var requested = false
 var audience = setOf("listener")
 val challenges = mutableMapOf<String, Triple<LiveVoiceReadinessMessage, Double, Long>>()
 val probes = mutableMapOf<String, Probe>()
 val legacySubscriptions = mutableSetOf<String>()
 var sent = 0
 fun releaseIfReady() { speechAllowed = readinessGate?.ready == true }
 fun start(scope: CoroutineScope, connection: Room, roomId: String = "room", session: String = "s") {
  suspend fun send(message: LiveVoiceReadinessMessage, topic: String, uid: String? = null) { sent++ }
  suspend fun acknowledge(uid: String, message: LiveVoiceReadinessMessage) {}
''' + loops + '''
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
 voice.readinessGate = replacement
 voice.repository.result.complete(mapOf("readinessProtocol" to 1, "audienceIDs" to emptyList<String>()))
 delay(100)
 check(!replacement.ready) { "stale refresh released new microphone attempt" }
 scope.cancel()
 println("PASS: Android probes continue during slow refresh; stale results ignored")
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
