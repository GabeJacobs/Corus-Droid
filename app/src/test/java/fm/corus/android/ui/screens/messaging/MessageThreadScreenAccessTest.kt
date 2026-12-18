package fm.corus.android.ui.screens.messaging

import android.app.Application
import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import fm.corus.android.R
import fm.corus.android.data.model.CymbalMessage
import fm.corus.android.data.model.CymbalThread
import fm.corus.android.data.model.MessageLinkPreview
import fm.corus.android.data.model.MessageType
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.data.repository.ConversationMuteQueue
import fm.corus.android.data.repository.MessageRepository
import fm.corus.android.data.repository.UserRepository
import fm.corus.android.domain.HapticManager
import fm.corus.android.service.RemoteConfigService
import fm.corus.android.ui.LocalHapticManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flowOf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The screen a tapped push and a deep link both land on. Whatever the rule says
 * about a conversation has to be answered here, because nothing upstream of this
 * screen asks the question on those paths.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class MessageThreadScreenAccessTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    private val incoming = CymbalMessage(
        id = "m1",
        threadId = "thread1",
        fromUserId = "other",
        text = "meet me at the show",
        type = MessageType.TEXT,
    )

    private fun render(
        row: CymbalThread?,
        voice: Boolean = false,
        message: CymbalMessage = incoming,
        history: List<CymbalMessage> = emptyList(),
        older: List<CymbalMessage> = emptyList(),
        onNavigateToEntity: (String, String) -> Unit = { _, _ -> },
    ) {
        val messageRepository = mock<MessageRepository> {
            on { muteQueue } doReturn ConversationMuteQueue(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main))
            on { outgoingShares } doReturn kotlinx.coroutines.flow.MutableStateFlow(emptyList())
            on { listenToMessages(any()) } doReturn flowOf(listOf(message) + older)
            onBlocking { quoteContext("thread1", "old") } doReturn history
            on { listenToGroupThreadInfo(any()) } doReturn emptyFlow()
            on { listenToRecipientUnreadCount(any(), any()) } doReturn emptyFlow()
            on { listenToReadReceiptsEnabled(any()) } doReturn emptyFlow()
            on { listenToThreadRow(any(), any()) } doReturn
                flowOf(MessageRepository.ThreadRowSnapshot(thread = row, fromCache = false))
        }
        val viewModel = MessageThreadViewModel(
            messageRepository = messageRepository,
            authRepository = mock<AuthRepository> { on { currentUserId } doReturn "me" },
            userRepository = mock<UserRepository> {
                on { blockedIds } doReturn MutableStateFlow(emptySet())
                on { blockedIdsLoaded } doReturn MutableStateFlow(true)
                on { blockedIdsLoadFailed } doReturn MutableStateFlow(false)
            },
            exploreRepository = mock(),
            postRepository = mock(),
            remoteConfigService = mock<RemoteConfigService> { on { dmVoiceNotesEnabled } doReturn voice },
            gifRepository = mock(),
            nowPlayingManager = mock(),
            analyticsService = mock(),
            context = context,
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalHapticManager provides mock<HapticManager>()) {
                MessageThreadScreen(
                    threadId = "thread1",
                    otherUserId = "other",
                    onNavigateToEntity = onNavigateToEntity,
                    viewModel = viewModel,
                )
            }
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `tapping a distant quote shows the full original and returns to the reply`() {
        render(
            CymbalThread(id = "thread1", otherUserId = "other"),
            message = incoming.copy(replyToText = "Truncated preview", replyToMessageId = "old", replyToUserId = "other"),
            history = listOf(incoming.copy(id = "old", text = "Full original from last year")),
        )
        composeRule.onNodeWithText("Truncated preview").performClick()
        composeRule.onNodeWithText("Full original from last year").assertIsDisplayed()
        composeRule.onNodeWithText("Back to reply").performClick()
        composeRule.onNodeWithText("meet me at the show").assertIsDisplayed()
        composeRule.onNodeWithText("Back to reply").assertDoesNotExist()
    }

    @Test
    fun `scrolling to the newest message dismisses back to reply`() {
        render(
            CymbalThread(id = "thread1", otherUserId = "other"),
            message = incoming.copy(replyToText = "Preview", replyToMessageId = "old", replyToUserId = "other"),
            older = List(18) { incoming.copy(id = "m${it + 2}", text = "Message $it") } +
                incoming.copy(id = "old", text = "Original"),
        )
        composeRule.onNodeWithText("Preview").performClick()
        composeRule.onNodeWithText("Original").assertIsDisplayed()
        composeRule.onNodeWithText("Back to reply").assertIsDisplayed()
        repeat(4) {
            composeRule.onNode(hasScrollAction()).performTouchInput { swipeUp() }
            composeRule.waitForIdle()
        }
        composeRule.onNodeWithText("Preview").assertIsDisplayed()
        composeRule.onNodeWithText("Back to reply").assertDoesNotExist()
    }

    @Test
    fun `song preview opens the native song destination in the thread`() {
        val url = "https://corus.fm/song/am%3A123"
        val preview = MessageLinkPreview(url, canonicalUrl = "https://corus.fm/song/autosmile?source=share", title = "Autosmile")
        val destinations = mutableListOf<Pair<String, String>>()
        render(
            CymbalThread(id = "thread1", otherUserId = "other"),
            message = incoming.copy(text = url, linkPreview = preview),
        ) { segment, key -> destinations.add(segment to key) }

        composeRule.onNodeWithText("Autosmile").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf("song" to "autosmile"), destinations)
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun `inline song link decodes the catalog id and opens it in the thread`() {
        val text = "Try https://corus.fm/song/am%3A123"
        val destinations = mutableListOf<Pair<String, String>>()
        render(
            CymbalThread(id = "thread1", otherUserId = "other"),
            message = incoming.copy(text = text),
        ) { segment, key -> destinations.add(segment to key) }

        composeRule.onNodeWithText(text).performTouchInput { click() }
        // The bubble waits for the double-tap reaction window before dispatching a link.
        composeRule.mainClock.advanceTimeBy(500)
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(500))
        composeRule.waitForIdle()
        assertEquals(listOf("song" to "am:123"), destinations)
    }

    @Test
    fun `external song preview still opens through Android`() {
        val url = "https://corus.fm.example.org/song/autosmile"
        val preview = MessageLinkPreview(url, title = "External")
        val destinations = mutableListOf<Pair<String, String>>()
        render(
            CymbalThread(id = "thread1", otherUserId = "other"),
            message = incoming.copy(text = url, linkPreview = preview),
        ) { segment, key -> destinations.add(segment to key) }

        composeRule.onNodeWithText("External").performClick()
        composeRule.waitForIdle()
        assertEquals(emptyList<Pair<String, String>>(), destinations)
        assertEquals(url, shadowOf(context as Application).nextStartedActivity?.dataString)
    }

    @Test
    fun `a blocked conversation opened from a notification shows nothing of itself`() {
        render(CymbalThread(id = "thread1", otherUserId = "other", blocked = true))

        composeRule.onNodeWithText(incoming.text!!).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.messaging_thread_placeholder)).assertDoesNotExist()
        composeRule.onNodeWithText(context.getString(R.string.messaging_thread_unavailable)).assertIsDisplayed()
    }

    @Test
    fun `an ordinary conversation still opens`() {
        render(CymbalThread(id = "thread1", otherUserId = "other"))

        composeRule.onNodeWithText(context.getString(R.string.messaging_thread_unavailable)).assertDoesNotExist()
        composeRule.onNodeWithText(incoming.text!!).assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Record voice message").assertDoesNotExist()
    }

    @Test
    fun `selecting Voice Message starts recording and discard restores the draft`() {
        org.robolectric.Shadows.shadowOf(context as Application).grantPermissions(android.Manifest.permission.RECORD_AUDIO)
        render(CymbalThread(id = "thread1", otherUserId = "other"), voice = true)
        composeRule.onNode(hasSetTextAction()).performTextInput("unsent draft")
        composeRule.onNodeWithContentDescription(context.getString(R.string.messaging_thread_cd_add_attachment)).performClick()
        composeRule.onNodeWithText("Voice Message").performClick()
        composeRule.onNodeWithContentDescription("Pause recording").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Discard recording").performClick()
        composeRule.onNodeWithText("unsent draft").assertIsDisplayed()
    }

    @Test
    fun `voice switch adds Voice Message only to the attachment menu`() {
        render(CymbalThread(id = "thread1", otherUserId = "other"), voice = true)
        composeRule.onNodeWithContentDescription("Record voice message").assertDoesNotExist()
        composeRule.onNodeWithContentDescription(context.getString(R.string.messaging_thread_cd_add_attachment)).performClick()
        composeRule.onNodeWithText("Voice Message").assertIsDisplayed()
    }

    @Test
    fun `an empty 1-1 thread shows the profile opener above the composer`() {
        val messageRepository = mock<MessageRepository> {
            on { muteQueue } doReturn ConversationMuteQueue(kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main))
            on { outgoingShares } doReturn kotlinx.coroutines.flow.MutableStateFlow(emptyList())
            on { listenToMessages(any()) } doReturn flowOf(emptyList())
            on { listenToGroupThreadInfo(any()) } doReturn emptyFlow()
            on { listenToRecipientUnreadCount(any(), any()) } doReturn emptyFlow()
            on { listenToReadReceiptsEnabled(any()) } doReturn emptyFlow()
            on { listenToThreadRow(any(), any()) } doReturn
                flowOf(
                    MessageRepository.ThreadRowSnapshot(
                        thread = CymbalThread(id = "thread1", otherUserId = "other"),
                        fromCache = false,
                    ),
                )
        }
        val userRepository = mock<UserRepository> {
            on { blockedIds } doReturn MutableStateFlow(emptySet())
            on { blockedIdsLoaded } doReturn MutableStateFlow(true)
            on { blockedIdsLoadFailed } doReturn MutableStateFlow(false)
            onBlocking { fetchUserProfile(any()) } doReturn fm.corus.android.data.model.CymbalUser(
                id = "other",
                username = "devynbrowne",
                displayName = "Devyn",
                artistsInCommonCount = 3,
            )
        }
        val viewModel = MessageThreadViewModel(
            messageRepository = messageRepository,
            authRepository = mock<AuthRepository> { on { currentUserId } doReturn "me" },
            userRepository = userRepository,
            exploreRepository = mock(),
            postRepository = mock(),
            remoteConfigService = mock<RemoteConfigService>(),
            gifRepository = mock(),
            nowPlayingManager = mock(),
            analyticsService = mock(),
            context = context,
        )

        composeRule.setContent {
            CompositionLocalProvider(LocalHapticManager provides mock<HapticManager>()) {
                MessageThreadScreen(
                    threadId = "thread1",
                    otherUserId = "other",
                    viewModel = viewModel,
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Devyn").assertIsDisplayed()
        composeRule.onNodeWithText("@devynbrowne").assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.notif_taste_match_body_artists, 3),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.messaging_thread_view_profile),
        ).assertIsDisplayed()
        composeRule.onNodeWithText(
            context.getString(R.string.messaging_thread_placeholder),
        ).assertIsDisplayed()
    }
}
