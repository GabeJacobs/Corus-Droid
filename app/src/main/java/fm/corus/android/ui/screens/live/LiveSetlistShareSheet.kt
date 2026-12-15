package fm.corus.android.ui.screens.live

import android.content.Context
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import fm.corus.android.localization.CorusStrings
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import fm.corus.android.data.model.ShareRecipient
import fm.corus.android.data.model.liveSetlistShareUrl
import fm.corus.android.data.repository.AuthRepository
import fm.corus.android.data.repository.MessageRepository
import fm.corus.android.data.repository.UserRepository
import fm.corus.android.ui.components.CorusModalBottomSheet
import fm.corus.android.ui.components.InstagramV2Subject
import fm.corus.android.ui.components.LiveStory
import fm.corus.android.ui.components.LiveStoryLayout
import fm.corus.android.ui.components.LiveStoryTheme
import fm.corus.android.ui.components.PostToInstagramV2Sheet
import fm.corus.android.ui.components.ShareMediaSheet
import fm.corus.android.ui.components.ShareMediaSubject
import fm.corus.android.ui.components.rememberGuardedSheetState
import fm.corus.android.ui.screens.feed.loadRecentShareRecipients
import fm.corus.android.ui.screens.messaging.queueLinkShare
import fm.corus.android.ui.theme.CorusSystemBars
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveSetlistShareSheet(room: LiveRoom, close: () -> Unit) {
    val vm: LiveLinkShareViewModel = hiltViewModel()
    val recent by vm.recent.collectAsState()
    val results by vm.results.collectAsState()
    val loading by vm.loading.collectAsState()
    val searching by vm.searching.collectAsState()
    val url = liveSetlistShareUrl(room.id)
    LaunchedEffect(vm) {
        vm.search("")
        vm.loadContacts()
    }
    CorusModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberGuardedSheetState(skipPartiallyExpanded = true),
        dragHandle = null,
        contentWindowInsets = { WindowInsets.systemBars.only(WindowInsetsSides.Bottom) },
    ) {
        CorusSystemBars()
        ShareMediaSheet(
            subject = ShareMediaSubject.LiveSetlist(room.title, url),
            recentContacts = recent,
            searchResults = results,
            isSearching = searching,
            isLoadingContacts = loading,
            onSearchQueryChange = vm::search,
            onSendToUser = { recipient, caption -> vm.send(recipient, url, caption) },
            onDismiss = close,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveRoomShareSheet(
    story: LiveStory,
    url: String,
    onEvent: (String, String, String?, LiveStoryLayout, LiveStoryTheme?) -> Unit,
    close: () -> Unit,
) {
    val vm: LiveLinkShareViewModel = hiltViewModel()
    val recent by vm.recent.collectAsState()
    val results by vm.results.collectAsState()
    val loading by vm.loading.collectAsState()
    val searching by vm.searching.collectAsState()
    LaunchedEffect(vm, url) {
        vm.search("")
        vm.loadContacts()
    }
    CorusModalBottomSheet(
        onDismissRequest = close,
        sheetState = rememberGuardedSheetState(skipPartiallyExpanded = true),
        dragHandle = null,
        contentWindowInsets = { WindowInsets.systemBars.only(WindowInsetsSides.Bottom) },
    ) {
        CorusSystemBars()
        PostToInstagramV2Sheet(
            subject = InstagramV2Subject(
                title = story.title ?: stringResource(CorusStrings.live_story_with, story.host.handle),
                artist = "",
                artworkUrl = story.track?.artworkUrl,
                songLink = url,
                outboundLink = url,
                liveStory = story,
            ),
            recentContacts = recent,
            searchResults = results,
            isSearching = searching,
            isLoadingContacts = loading,
            instagramShareEnabled = true,
            onSearchQueryChange = vm::search,
            onSendToUser = { recipient, caption ->
                vm.send(recipient, url, caption) { sent ->
                    onEvent("room_share_result", "direct_message", if (sent) "sent" else "failed", story.defaultLayout, null)
                }
            },
            onDismiss = close,
            onLiveShareEvent = onEvent,
        )
    }
}

@HiltViewModel
internal class LiveLinkShareViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val auth: AuthRepository,
    private val messages: MessageRepository,
    private val users: UserRepository,
) : ViewModel() {
    val recent = MutableStateFlow<List<ShareRecipient>>(emptyList())
    val results = MutableStateFlow<List<ShareRecipient>>(emptyList())
    val loading = MutableStateFlow(true)
    val searching = MutableStateFlow(false)
    private var searchJob: Job? = null

    fun loadContacts() {
        val uid = auth.currentUserId ?: return
        loadRecentShareRecipients(
            uid, messages, userRepository = users, includeCachedFallbacks = true,
            setContacts = { recent.value = it },
            setLoading = { loading.value = it },
            scope = viewModelScope,
        )
    }

    fun search(query: String) {
        searchJob?.cancel()
        results.value = emptyList()
        val uid = auth.currentUserId
        val trimmed = query.trim()
        searching.value = uid != null && trimmed.isNotEmpty()
        if (uid == null || trimmed.isEmpty()) return
        searchJob = viewModelScope.launch {
            delay(250)
            try {
                results.value = messages.searchShareRecipients(uid, trimmed, users) { results.value = it }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                results.value = emptyList()
            }
            searching.value = false
        }
    }

    fun send(recipient: ShareRecipient, url: String, caption: String, onResult: ((Boolean) -> Unit)? = null) {
        val uid = auth.currentUserId
        if (uid == null) {
            onResult?.invoke(false)
            return
        }
        messages.queueLinkShare(context, uid, recipient, url, caption, onResult)
    }
}
