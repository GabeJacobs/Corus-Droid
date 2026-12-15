package fm.corus.android.ui.screens.messaging

import org.junit.Assert.*
import org.junit.Test

class MessageAuthorTest {
    @Test fun leavingRequiresAnIndependentLookupAndRejoiningUsesTheRoster() {
        val roster = mapOf("a" to "cached")
        val former = setOf("a")
        assertFalse(resolveMessageAuthor("a", roster, former, emptyMap()).missing)
        val found = mapOf("a" to "fresh")
        assertEquals("fresh", resolveMessageAuthor("a", roster, former, found).user)
        val deleted = resolveMessageAuthor("a", roster, former, mapOf("a" to null))
        assertNull(deleted.user)
        assertTrue(deleted.missing)
        assertEquals("cached", resolveMessageAuthor("a", roster, emptySet(), found).user)
    }
}
