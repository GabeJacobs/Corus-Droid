package fm.corus.android.ui.screens.search

import org.junit.Assert.assertEquals
import org.junit.Test

class LiveSearchFilterOrderTest {
    @Test fun liveFollowsPeopleInQueryFilters() {
        assertEquals(listOf("all", "songs", "users", "live", "films", "hashtags"),
            UnifiedSearchFilter.entries.map { it.value })
    }
}
