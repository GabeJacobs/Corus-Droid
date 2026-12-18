package fm.corus.android.ui.screens.live

import android.app.Application
import com.google.firebase.firestore.*
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveChatSnapshotsTest {
    @Test fun hostControlsBelongToOneDeviceWhileLegacyRoomsStillUseTheAccount() {
        val fields = mapOf("hostId" to "host", "status" to "playing")
        val legacy = LiveUiState(uid = "host", roomSessionId = "phone", room = LiveRoom("room", fields))
        assertEquals(true, legacy.hosting)

        val modern = legacy.copy(room = LiveRoom("room", fields + ("hostControlSessionId" to "desktop")))
        assertEquals(false, modern.hosting)
        assertEquals(true, modern.canTakeOverHostSession)
        assertEquals(true, modern.copy(roomSessionId = "desktop").hosting)
        assertEquals(false, modern.copy(uid = "listener").canTakeOverHostSession)
    }

    @Test fun serverConfirmationOfEmptyCacheIsDeliveredAndCancellationRemovesListener() = runTest {
        val query = mock<Query>()
        val registration = mock<ListenerRegistration>()
        val callbacks = argumentCaptor<EventListener<QuerySnapshot>>()
        whenever(query.limit(50)).thenReturn(query)
        whenever(query.limit(100)).thenReturn(query)
        whenever(query.addSnapshotListener(eq(MetadataChanges.INCLUDE), callbacks.capture())).thenReturn(registration)
        val collection = mock<CollectionReference> {
            on { orderBy("createdAt", Query.Direction.DESCENDING) } doReturn query
        }
        val room = mock<DocumentReference> { on { collection("messages") } doReturn collection }
        val rooms = mock<CollectionReference> { on { document("room") } doReturn room }
        val database = mock<FirebaseFirestore> { on { collection("corusLiveRooms") } doReturn rooms }
        val repository = LiveRepository(
            database, mock(), mock(), mock(), mock(), mock(), mock(), mock(), mock(), mock(), mock(),
            auth = mock(), songSaveChanges = SongSaveChanges(), session = LiveRoomSession("test-session"),
        )
        val snapshots = mutableListOf<LiveChatSnapshot>()
        val watch = launch { repository.messages("room").collect { snapshots += it } }
        runCurrent()
        fun snapshot(fromCache: Boolean, docs: List<DocumentSnapshot> = emptyList()): QuerySnapshot {
            val metadata = mock<SnapshotMetadata> { on { isFromCache } doReturn fromCache }
            return mock {
                on { documents } doReturn docs
                on { size() } doReturn docs.size
                on { this.metadata } doReturn metadata
            }
        }
        callbacks.firstValue.onEvent(snapshot(true), null)
        runCurrent()
        callbacks.firstValue.onEvent(snapshot(false), null)
        runCurrent()
        assertEquals(listOf(true, false), snapshots.map { it.fromCache })
        assertTrue(snapshots.all { it.messages.isEmpty() })
        verify(query).limit(50)
        verify(query, never()).limit(100)
        val docs = (101 downTo 1).map { n -> mock<DocumentSnapshot> {
            on { id } doReturn "m$n"
            on { data } doReturn mapOf("uid" to "a", "text" to "message $n", "createdAt" to n.toLong())
        } }
        val oldest = docs.last()
        whenever(query.endAt(oldest)).thenReturn(query)
        callbacks.firstValue.onEvent(snapshot(false, docs.takeLast(50)), null)
        runCurrent()
        assertEquals(50, snapshots.last().messages.size)
        callbacks.firstValue.onEvent(snapshot(false, docs.dropLast(1).takeLast(50)), null)
        runCurrent()
        verify(query).endAt(oldest)
        verify(query).limit(100)
        callbacks.lastValue.onEvent(snapshot(false, docs.takeLast(51)), null)
        runCurrent()
        assertEquals(51, snapshots.last().messages.size)
        assertEquals(oldest, snapshots.last().olderCursor)
        callbacks.lastValue.onEvent(snapshot(false, docs.take(100)), null)
        runCurrent()
        assertEquals("m2", snapshots.last().messages.first().id)
        watch.cancel()
        runCurrent()
        verify(registration, times(2)).remove()
    }
}
