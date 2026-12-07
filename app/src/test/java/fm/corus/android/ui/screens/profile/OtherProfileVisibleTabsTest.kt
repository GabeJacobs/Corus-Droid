package fm.corus.android.ui.screens.profile

import fm.corus.android.data.model.CymbalUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OtherProfileVisibleTabsTest {
    @Test fun unknownPreferencesDoNotInventTabs() {
        val preview = CymbalUser(id = "listener", username = "listener", displayName = "Listener")
        assertTrue(preview.toOtherProfileRoute().initialMediaTabs.isEmpty())
        assertTrue(otherProfileVisibleTabs(null, emptyList(), hideLikes = false).isEmpty())
    }

    @Test fun musicOnlyProfileHasNoTabBarBeforeOrAfterLoading() {
        val profile = CymbalUser(
            id = "listener",
            username = "listener",
            displayName = "Listener",
            hiddenProfileTabs = listOf("film"),
        )
        val previewTabs = profile.toOtherProfileRoute().initialMediaTabs
        assertEquals(listOf(0), otherProfileVisibleTabs(null, previewTabs, hideLikes = true))
        assertEquals(listOf(0), otherProfileVisibleTabs(profile, previewTabs, hideLikes = true))
        assertEquals(listOf(0, 2), otherProfileVisibleTabs(profile, previewTabs, hideLikes = false))
    }

    @Test fun loadedMultiTabProfileKeepsItsOrder() {
        val profile = CymbalUser(
            id = "listener",
            username = "listener",
            displayName = "Listener",
            profileTabOrder = listOf("film", "music"),
        )
        assertEquals(listOf(1, 0), otherProfileVisibleTabs(profile, emptyList(), hideLikes = true))
    }
}
