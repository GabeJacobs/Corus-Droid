package fm.corus.android.ui.screens.auth

import android.app.Application
import com.google.firebase.firestore.FirebaseFirestoreException
import fm.corus.android.data.local.PreferencesDataStore
import fm.corus.android.data.remote.FirestoreDataSource
import fm.corus.android.data.repository.UserRepository
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class RelationshipWarmupTest {
    private val source = mock<FirestoreDataSource>()
    private val prefs = mock<PreferencesDataStore>()
    private val users = UserRepository(source, mock(), mock(), prefs, mock(), mock())
    private val denied = FirebaseFirestoreException("Denied", FirebaseFirestoreException.Code.PERMISSION_DENIED)

    @Test fun deniedFollowingRetainsCacheWhileMutedRefreshes() = runTest {
        whenever(prefs.loadFollowingIdsAsync("me")).thenReturn(setOf("cached"))
        whenever(source.fetchFollowingIds("me")).thenAnswer { throw denied }
        whenever(source.fetchMutedUserIds("me")).thenReturn(listOf("muted"))
        warmRelationshipCaches(users, "me")
        yield()
        assertEquals(setOf("cached"), users.followingIds.value)
        assertEquals(setOf("muted"), users.mutedIds.value)
        verify(prefs, never()).persistFollowingIds(any(), any())
    }

    @Test fun deniedMutedRetainsCacheWhileFollowingRefreshes() = runTest {
        whenever(prefs.loadMutedIdsAsync("me")).thenReturn(setOf("cached"))
        whenever(source.fetchMutedUserIds("me")).thenAnswer { throw denied }
        whenever(source.fetchFollowingIds("me")).thenReturn(setOf("following"))
        warmRelationshipCaches(users, "me")
        yield()
        assertEquals(setOf("cached"), users.mutedIds.value)
        assertEquals(setOf("following"), users.followingIds.value)
        verify(prefs, never()).persistMutedIds(any(), any())
    }

    @Test fun bothDeniedOnColdStartLeaveFollowingUnknown() = runTest {
        whenever(prefs.loadFollowingIdsAsync("me")).thenReturn(null)
        whenever(source.fetchMutedUserIds("me")).thenAnswer { throw denied }
        whenever(source.fetchFollowingIds("me")).thenAnswer { throw denied }
        warmRelationshipCaches(users, "me")
        yield()
        assertFalse(users.followingLoaded.value)
        verify(source).fetchFollowingIds("me")
        verify(source).fetchMutedUserIds("me")
    }
}
