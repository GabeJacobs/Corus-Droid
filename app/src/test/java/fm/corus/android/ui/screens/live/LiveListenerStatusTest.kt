package fm.corus.android.ui.screens.live

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class LiveListenerStatusTest {
    private val room = LiveRoom("room", mapOf("hostId" to "host", "djs" to listOf(mapOf("uid" to "dj"))))
    private val person = mapOf("uid" to "listener", "listenerStatus" to "working")

    @Test fun gateHidesLocalAndRemoteStatusesAndRolesNeverDisplayOne() {
        assertNull(rosterStatus(false, room, person, "listener", "away"))
        assertNull(rosterStatus(false, room, person, "other", null))
        for (id in listOf("host", "dj")) {
            assertNull(rosterStatus(true, room, person + ("uid" to id), id, "away"))
        }
    }

    @Test fun membershipBeatsStaleRosterAndInvalidValuesStayHidden() {
        assertEquals("working", rosterStatus(true, room, person, "other", null))
        assertEquals("away", rosterStatus(true, room, person, "listener", "away"))
        assertNull(rosterStatus(true, room, person, "listener", null))
        assertNull(listenerStatus(person + ("left" to true)))
        assertNull(listenerStatus(person + ("removed" to true)))
        assertNull(listenerStatus(person + ("listenerStatus" to "unknown")))
    }
}
