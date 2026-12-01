package fm.corus.android.ui.screens.live

import org.junit.Assert.*
import org.junit.Test

class LiveSetlistAccessTest {
    @Test fun accessMatrix() {
        for (club in listOf(false, true)) for (flag in listOf(false, true))
        for (own in listOf(false, true)) for (ended in listOf(false, true)) {
            assertEquals(club || flag || own || ended,
                LiveSetlistAccess.canView(club, flag, "viewer", if (own) "viewer" else "host", null, ended))
            assertEquals(club, LiveSetlistAccess.canExport(club))
        }
        assertTrue(LiveSetlistAccess.canView(false, false, "viewer", "host", null, roomEnded = false))
        assertTrue(LiveSetlistAccess.canView(false, false, "creator", "new-host", "creator"))
        assertFalse(LiveSetlistAccess.canView(true, true, null, "host", null, true))
    }
}
