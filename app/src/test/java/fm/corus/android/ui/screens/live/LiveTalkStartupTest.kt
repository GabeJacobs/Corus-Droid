package fm.corus.android.ui.screens.live

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.runCurrent
import org.junit.Assert.*
import org.junit.Test

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class LiveTalkStartupTest {
    private val access: LiveFields = mapOf("url" to "wss://test", "token" to "test", "readinessProtocol" to 1, "audienceIDs" to listOf("listener"))
    @Test fun inFlightSnapshotReusesCredentialsOnce() = runTest {
        val startup = LiveTalkStartup()
        val response = CompletableDeferred<LiveFields>()
        val start = async { startup.start("room", "host") { response.await() } }
        runCurrent()
        val waiting = async { startup.takeAccess("room", "s", "host") }
        runCurrent()
        response.complete(mapOf("voiceSession" to "s", "voiceAccess" to access))
        start.await()
        assertEquals(access, waiting.await())
        assertNull(startup.takeAccess("room", "s", "host"))
    }
    @Test fun scopeExpiryAndLegacyFallback() = runTest {
        var now = 0L
        val startup = LiveTalkStartup { now }
        startup.start("room", "host") { mapOf("voiceSession" to "s", "voiceAccess" to access) }
        assertNull(startup.takeAccess("other", "s", "host"))
        assertNull(startup.takeAccess("room", "s", "other"))
        assertNull(startup.takeAccess("room", "old", "host"))
        startup.start("room", "host") { mapOf("voiceSession" to "s", "voiceAccess" to access) }
        now = 21000
        assertNull(startup.takeAccess("room", "s", "host"))
        startup.start("room", "host") { mapOf("voiceSession" to "s") }
        assertNull(startup.takeAccess("room", "s", "host"))
    }
    @Test fun oldWaiterCannotConsumeNewAttempt() = runTest {
        val startup = LiveTalkStartup()
        val response = CompletableDeferred<LiveFields>()
        val old = async { startup.start("room", "host") { response.await() } }
        runCurrent()
        val waiting = async { startup.takeAccess("room", "old", "host") }
        runCurrent()
        startup.start("room", "host") { mapOf("voiceSession" to "new", "voiceAccess" to access) }
        response.complete(mapOf("voiceSession" to "old", "voiceAccess" to access))
        old.await()
        assertNull(waiting.await())
        assertEquals(access, startup.takeAccess("room", "new", "host"))
    }
}
