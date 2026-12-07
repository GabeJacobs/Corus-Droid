package fm.corus.android.ui.screens.live

import android.app.Application
import androidx.lifecycle.viewModelScope
import androidx.test.core.app.ApplicationProvider
import fm.corus.android.data.model.MusicService
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.data.repository.SubscriptionRepository
import fm.corus.android.domain.MusicServicePreference
import fm.corus.android.domain.SaveChangedEvent
import fm.corus.android.service.AnalyticsService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveChatPhotoPilotTest {
    @Test
    fun onlyEnabledAccountCanSendAndConfirmationKeepsLocalPhoto() = runTest {
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        val requests = mutableListOf<LiveFields>()
        val screen = CompletableDeferred<LiveFields>()
        val access = LiveAccess(false, false, false, false, false, false, false)
        val repository = mock<LiveRepository> {
            on { songSavesChanged } doReturn SongSaveChanges().events
            on { observeRecordingSaveChanges(org.mockito.kotlin.any()) } doReturn kotlinx.coroutines.flow.emptyFlow()
            on { discovery(any()) } doReturn emptyFlow()
            onBlocking { access() } doReturn access.copy(chatPhotos = true)
            onBlocking { call(eq("sendChatPhoto"), eq("room"), any()) } doSuspendableAnswer {
                requests += it.getArgument<LiveFields>(2)
                screen.await()
            }
        }
        val auth = mock<AuthRepository> {
            on { currentUser } doReturn MutableStateFlow(null)
            on { currentUserId } doReturn "photo-tester"
            on { userProfile } doReturn MutableStateFlow(null)
        }
        val club = MutableStateFlow(false)
        val subscriptions = mock<SubscriptionRepository> { on { hasFullAccessFlow } doReturn club }
        val music = mock<MusicServicePreference> { on { current } doReturn MutableStateFlow(MusicService.SPOTIFY) }
        val analytics = mock<AnalyticsService>()
        val vm = LiveViewModel(ApplicationProvider.getApplicationContext(), repository, auth, mock(),
            mock(), mock(), music, mock(), analytics, subscriptions, SaveChangedEvent(),
            spotifySaveAutoAdd = mock(), appleMusicSaveAutoAdd = mock())
        try {
            runCurrent()
            @Suppress("UNCHECKED_CAST")
            val state = LiveViewModel::class.java.getDeclaredField("_state").apply { isAccessible = true }
                .get(vm) as MutableStateFlow<LiveUiState>
            state.value = state.value.copy(uid = "photo-tester", access = access,
                room = LiveRoom("room", mapOf("hostId" to "host", "status" to "playing", "chatEnabled" to true)))
            val photo = LiveChatPhoto("cGhvdG8=", 160, 80)
            fun send() = vm.send("Sunset", null, photo = photo) {}
            send()
            vm.refreshChatPhotoAccess("room")
            runCurrent()
            assertTrue(state.value.access?.chatPhotos == true)
            send()
            runCurrent()
            assertTrue(requests.isEmpty())
            assertTrue(vm.needsChatPhotoNotice("photo-tester"))
            club.value = true
            send()
            runCurrent()
            val request = requests.single()
            val id = request["requestId"] as String
            assertEquals(photo.data, request["image"])
            assertEquals("Sunset", request["text"])
            assertFalse(vm.needsChatPhotoNotice("photo-tester"))
            val analyticsParams = mapOf("source" to "listener")
            verify(analytics, never()).logEvent("live_photo_sent", analyticsParams)
            screen.complete(emptyMap())
            runCurrent()
            verify(analytics).logEvent("live_photo_sent", analyticsParams)

            val posted = LiveMessage(id, mapOf("photo" to true, "text" to "📷", "photoCaption" to "Sunset", "photoAspectRatio" to 2))
            val confirmed = state.value.chatOutbox.reconcile(listOf(posted))
            assertFalse(confirmed.isUnconfirmed(id))
            assertEquals("Sunset", confirmed.merge(listOf(posted)).single().text)
            assertEquals(photo.data, confirmed.entries[id]?.message?.photoData)
            assertTrue(confirmed.reconcile(emptyList()).entries.isEmpty())
        } finally {
            vm.viewModelScope.cancel()
            LiveViewModel::class.java.getDeclaredMethod("onCleared").apply { isAccessible = true }.invoke(vm)
            Dispatchers.resetMain()
        }
    }
}
