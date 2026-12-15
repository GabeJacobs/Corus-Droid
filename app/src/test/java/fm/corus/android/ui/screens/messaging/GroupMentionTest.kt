package fm.corus.android.ui.screens.messaging

import fm.corus.android.ui.components.parseMentionQuery
import fm.corus.android.data.model.CymbalUser
import org.junit.Assert.*
import org.junit.Test

class GroupMentionTest {
    @Test fun bareTrigger() {
        assertNull(parseMentionQuery("hey @"))
        assertEquals("", parseMentionQuery("hey @", allowEmpty = true))
        assertNull(parseMentionQuery("email@", allowEmpty = true))
    }

    @Test fun membersBeforeExactGlobalMatch() {
        val a = CymbalUser("a", "ammy", "Kay")
        val b = CymbalUser("b", "bee", "Bee Ámmon")
        val me = CymbalUser("me", "ammme", "")
        val blocked = CymbalUser("x", "ammx", "")
        val other = CymbalUser("c", "amm", "")
        fun ids(query: String) = groupMentions(
            query, listOf(a, b, me, blocked), listOf("gone", "b", "b", "a"),
            "me", setOf("x"), listOf(other, a, blocked, me),
        ).map { it.id }
        assertEquals(listOf("b", "a"), ids(""))
        assertEquals(listOf("a", "b", "c"), ids("AMM"))
        assertEquals("b", ids("ammon").first())
        assertEquals("a", ids("mmy").first())
    }
}
