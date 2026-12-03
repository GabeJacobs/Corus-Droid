package fm.corus.android.ui.screens.messaging

import android.app.Application

import fm.corus.android.data.model.CymbalUser
import fm.corus.android.data.model.ShareRecipient
import fm.corus.android.data.model.liveSetlistShareUrl
import fm.corus.android.data.repository.MessageRepository
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.components.ToastManager
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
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
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
@OptIn(ExperimentalCoroutinesApi::class)
class OutgoingSharesTest {
    @Test
    fun setlistShareShowsConfirmationAfterAcknowledgementWithoutLoadingToast() = runTest {
        val context = RuntimeEnvironment.getApplication()
        val repository = mock<MessageRepository>()
        val recipient = ShareRecipient(user = CymbalUser(id = "recipient", username = "listener", displayName = "Listener"))
        val url = liveSetlistShareUrl("setlistRoom123456789")
        val events = mutableListOf<ToastManager.Event.Show>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            ToastManager.events.collect { if (it is ToastManager.Event.Show) events.add(it) }
        }

        repository.queueSetlistShare(context, "sender", recipient, url, "")
        val start = argumentCaptor<() -> Unit>()
        val sent = argumentCaptor<() -> Unit>()
        verify(repository).queueShare(
            eq(recipient.id), eq(recipient), any(), eq(url), any(), start.capture(), sent.capture(), any(),
        )

        start.firstValue()
        assertTrue("A pending setlist share should not show a global toast", events.isEmpty())
        sent.firstValue()
        assertEquals(listOf(context.getString(CorusStrings.share_toast_message_sent)), events.map { it.text })
    }
}
