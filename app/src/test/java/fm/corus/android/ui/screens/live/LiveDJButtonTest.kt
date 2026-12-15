package fm.corus.android.ui.screens.live

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveDJButtonTest {
    @Test fun onlyTheControllingHostAndCurrentGuestDJsSeeTheButton() {
        val fields = mapOf("hostId" to "host", "hostControlSessionId" to "active")
        val room = LiveRoom("room", fields + ("djs" to listOf(mapOf("uid" to "guest"))))
        val host = LiveUiState(uid = "host", roomSessionId = "active", room = room)
        assertTrue(host.showDJButton)
        assertFalse(host.copy(roomSessionId = "other").showDJButton)
        assertFalse(host.copy(uid = "listener").showDJButton)
        val guest = host.copy(uid = "guest")
        assertTrue(guest.showDJButton)
        val empty = LiveRoom("room", fields + ("djs" to emptyList<LiveFields>()))
        assertFalse(guest.copy(room = empty).showDJButton)
        assertTrue(host.copy(room = empty).showDJButton)
        assertFalse(host.copy(room = LiveRoom("room", fields)).showDJButton)
    }
}
