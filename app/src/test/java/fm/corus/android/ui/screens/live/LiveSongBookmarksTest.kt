package fm.corus.android.ui.screens.live

import android.app.Application
import com.google.android.gms.tasks.Tasks
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.EventListener
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SnapshotMetadata
import com.google.firebase.functions.FirebaseFunctions
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.HttpsCallableReference
import com.google.firebase.functions.HttpsCallableResult
import fm.corus.android.data.model.CymbalTrack
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveSongBookmarksTest {
    private val track = LiveTrack(CymbalTrack(
        id = "catalog-alias", name = "Song", artistName = "Artist", albumName = "Album", isrc = "USABC2600001",
    ))
    private val changes = SongSaveChanges()
    private val user = mock<FirebaseUser> { on { uid }.thenReturn("viewer") }
    private val auth = mock<FirebaseAuth> {
        on { currentUser }.thenReturn(user)
    }

    private fun repository(database: FirebaseFirestore = mock(), functions: FirebaseFunctions = mock()) =
        LiveRepository(
            database, functions, mock(), mock(), mock(), mock(), mock(), mock(), mock(), mock(), mock(), auth, changes,
            session = LiveRoomSession("test-session"),
        )

    @Test fun songBookmarkSurvivesAnInitialReadFailureAndRetriesTransientAuthAfterCommittedUnsave() = runTest {
        val revision = mock<DocumentReference>()
        val database = mock<FirebaseFirestore> {
            on { document("users_v2/viewer/liveTrackSaves/recordingState") }.thenReturn(revision)
        }
        val registration = mock<ListenerRegistration>()
        val listener = argumentCaptor<EventListener<DocumentSnapshot>>()
        whenever(revision.addSnapshotListener(eq(MetadataChanges.INCLUDE), listener.capture())).thenReturn(registration)
        val callable = mock<HttpsCallableReference>()
        val functions = mock<FirebaseFunctions> {
            on { getHttpsCallable("getRecordingSaveState") }.thenReturn(callable)
        }
        val saved = mock<HttpsCallableResult> { on { getData() }.thenReturn(mapOf("savedTracks" to listOf(true))) }
        val removed = mock<HttpsCallableResult> { on { getData() }.thenReturn(mapOf("savedTracks" to listOf(false))) }
        val temporaryError = mock<FirebaseFunctionsException> {
            on { code }.thenReturn(FirebaseFunctionsException.Code.UNAUTHENTICATED)
        }
        whenever(callable.call(any())).thenReturn(
            Tasks.forException(IllegalStateException("Initial Saves lookup failed")),
            Tasks.forResult(saved),
            Tasks.forException(temporaryError),
            Tasks.forResult(removed),
        )

        val values = mutableListOf<Boolean>()
        val watch = launch { repository(database, functions).observeSongSave("viewer", track).collect { values += it } }
        runCurrent()
        val cache = mock<SnapshotMetadata> { on { isFromCache }.thenReturn(true) }
        val server = mock<SnapshotMetadata> { on { isFromCache }.thenReturn(false) }
        listener.firstValue.onEvent(mock { on { metadata }.thenReturn(cache) }, null)
        runCurrent()
        assertTrue(values.isEmpty())

        val committed = mock<DocumentSnapshot> { on { metadata }.thenReturn(server) }
        listener.firstValue.onEvent(committed, null)
        runCurrent()
        assertTrue(values.isEmpty())
        assertTrue(watch.isActive)

        listener.firstValue.onEvent(committed, null)
        runCurrent()
        assertEquals(listOf(true), values)
        listener.firstValue.onEvent(committed, null)
        runCurrent()
        assertEquals(listOf(true), values)
        advanceTimeBy(1_000)
        runCurrent()
        assertEquals(listOf(true, false), values)
        watch.cancel()
        runCurrent()
        verify(registration).remove()
    }

    @Test fun songDetailsUnsavePublishesRemovedIdsToTheSeparateSavesRepository() = runTest {
        val callable = mock<HttpsCallableReference>()
        val functions = mock<FirebaseFunctions> { on { getHttpsCallable("corusLive") }.thenReturn(callable) }
        val response = mock<HttpsCallableResult> {
            on { getData() }.thenReturn(mapOf("removedSaveIds" to listOf("older-save", "other-edition")))
        }
        whenever(callable.call(any())).thenReturn(Tasks.forResult(response))
        val received = mutableListOf<SongSaveChanges.Change>()
        val subscription = launch { repository().songSavesChanged.collect { received += it } }
        runCurrent()
        repository(functions = functions).updateSongSave("viewer", track, setlist = null, saved = false)
        runCurrent()
        assertEquals(
            listOf(SongSaveChanges.Change("viewer", setOf(LiveViewModel.saveId(track), "older-save", "other-edition"))),
            received,
        )
        subscription.cancel()
    }
}
