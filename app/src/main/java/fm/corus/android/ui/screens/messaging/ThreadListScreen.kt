package fm.corus.android.ui.screens.messaging

import fm.corus.android.ui.components.CorusModalBottomSheet
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Send
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import fm.corus.android.ui.components.rememberGuardedSheetState
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import fm.corus.android.R
import fm.corus.android.data.model.CymbalThread
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.data.model.InboxMessageHit
import fm.corus.android.data.model.MessageType
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import fm.corus.android.ui.components.CorusHeaderIconButton
import fm.corus.android.ui.components.SkeletonMessageThreadRow
import fm.corus.android.ui.components.UserAvatarView
import fm.corus.android.ui.components.UsernameWithFlair
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSpacing
import fm.corus.android.ui.theme.CorusSystemBars
import fm.corus.android.ui.util.DateUtils
import kotlinx.coroutines.launch

internal fun inboxThreadMatchesName(thread: CymbalThread, query: String): Boolean {
    val ql = query.trim().lowercase()
    if (ql.isEmpty()) return false
    if (thread.isGroup) {
        if (thread.groupName?.lowercase()?.contains(ql) == true) return true
        return thread.members.any {
            it.username.lowercase().contains(ql) || it.displayName.lowercase().contains(ql)
        }
    }
    return thread.otherUser?.username?.lowercase()?.contains(ql) == true ||
        thread.otherUser?.displayName?.lowercase()?.contains(ql) == true
}

internal fun filterInboxChats(threads: List<CymbalThread>, query: String): List<CymbalThread> {
    val q = query.trim()
    if (q.isEmpty()) return threads
    return threads.filter { inboxThreadMatchesName(it, q) }
}

internal fun filterInboxMessagePreviews(threads: List<CymbalThread>, query: String): List<CymbalThread> {
    val q = query.trim()
    if (q.isEmpty()) return emptyList()
    val ql = q.lowercase()
    return threads.filter { !inboxThreadMatchesName(it, q) && it.lastMessageText.lowercase().contains(ql) }
}

internal fun filterInboxThreads(threads: List<CymbalThread>, query: String): List<CymbalThread> {
    val q = query.trim()
    if (q.isEmpty()) return threads
    val ql = q.lowercase()
    return threads.filter { inboxThreadMatchesName(it, q) || it.lastMessageText.lowercase().contains(ql) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadListScreen(
    onBack: () -> Unit = {},
    onThreadTap: (String, String) -> Unit = { _, _ -> },
    isTabRoot: Boolean = false,
    scrollToTopTrigger: Int = 0,
    viewModel: ThreadListViewModel = hiltViewModel(),
) {
    val pendingMutes by viewModel.pendingMutes.collectAsState()
    val pinError by viewModel.pinError.collectAsState()
    if (pinError != null) {
        AlertDialog(
            onDismissRequest = viewModel::dismissPinError,
            text = { Text(pinError.orEmpty()) },
            confirmButton = { TextButton(onClick = viewModel::dismissPinError) { Text(stringResource(android.R.string.ok)) } },
        )
    }
    val threads by viewModel.threads.collectAsState()
    val outgoingShares by viewModel.outgoingShares.collectAsState()
    val scrollToNewestRequest by viewModel.scrollToNewestRequest.collectAsState()
    val isLoading by viewModel.isLoading.collectAsState()
    val isRefreshing by viewModel.isRefreshing.collectAsState()
    val hasMoreThreads by viewModel.hasMoreThreads.collectAsState()
    val inboxSearchResults by viewModel.inboxSearchResults.collectAsState()
    val isSearchingInbox by viewModel.isSearchingInbox.collectAsState()
    val groupMembersById by viewModel.groupMembersById.collectAsState()
    val blockedGroupAuthors by viewModel.blockedGroupAuthorIds.collectAsState()
    val groupBlocksReady by viewModel.groupBlocksReady.collectAsState()
    var showNewMessagePicker by remember { mutableStateOf(false) }
    var isCreatingThread by remember { mutableStateOf(false) }
    var inboxSearchText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var lastScrollTrigger by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(scrollToTopTrigger) {
        if (scrollToTopTrigger > lastScrollTrigger) {
            listState.animateScrollToItem(0)
            lastScrollTrigger = scrollToTopTrigger
        }
    }

    val isSearching = inboxSearchText.isNotBlank()
    val latestShareId = outgoingShares.lastOrNull { it.message.fromUserId == viewModel.currentUserId }?.message?.id
    var revealedShareId by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(latestShareId, isSearching) {
        if (!isSearching && latestShareId != null && latestShareId != revealedShareId) {
            listState.scrollToItem(0)
            revealedShareId = latestShareId
        }
    }
    KeepInboxTopVisible(listState, threads.map { it.id }, enabled = !isSearching)
    LaunchedEffect(scrollToNewestRequest, isSearching) {
        if (scrollToNewestRequest > 0 && !isSearching) listState.scrollToItem(0)
    }
    val searchChats = remember(threads, inboxSearchText, inboxSearchResults) {
        when {
            inboxSearchText.isBlank() -> threads
            inboxSearchResults != null -> inboxSearchResults!!.threads.map { result ->
                val current = threads.firstOrNull { it.id == result.id }
                result.copy(isPinned = current?.isPinned ?: result.isPinned, muteUntilMs = current?.muteUntilMs ?: result.muteUntilMs)
            }.filter { inboxThreadMatchesName(it, inboxSearchText) }
            else -> filterInboxChats(threads, inboxSearchText)
        }
    }
    val searchMessages = remember(threads, inboxSearchText, inboxSearchResults, viewModel.currentUserId, blockedGroupAuthors, groupBlocksReady) {
        when {
            inboxSearchText.isBlank() -> emptyList()
            inboxSearchResults != null -> inboxSearchResults!!.messages.filter { (!it.thread.isGroup || groupBlocksReady) && !isBlockedGroupAuthor(it.thread.isGroup, it.fromUserId, blockedGroupAuthors) }
            else -> filterInboxMessagePreviews(threads, inboxSearchText).filter { (!it.isGroup || groupBlocksReady) && !isBlockedGroupAuthor(it.isGroup, it.lastMessageFromUserId, blockedGroupAuthors) }.map { InboxMessageHit.preview(it) }
        }
    }
    val searchHasHits = searchChats.isNotEmpty() || searchMessages.isNotEmpty()

    LaunchedEffect(Unit) {
        viewModel.loadThreads()
    }

    LaunchedEffect(inboxSearchText) {
        viewModel.searchInbox(inboxSearchText)
    }

    Box(modifier = Modifier.fillMaxSize().background(CorusColors.Background)) {
    Column(modifier = Modifier.fillMaxSize()) {
        if (!isTabRoot) {
        // Header with back and compose button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = CorusSpacing.sm, vertical = CorusSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CorusHeaderIconButton(
                onClick = onBack,
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(id = fm.corus.android.localization.CorusStrings.common_back),
            )
            Text(
                stringResource(id = fm.corus.android.localization.CorusStrings.nav_messages),
                style = CorusFont.screenTitle,
                color = CorusColors.Text,
                modifier = Modifier.weight(1f),
            )
            CorusHeaderIconButton(
                onClick = { showNewMessagePicker = true },
                painter = painterResource(id = R.drawable.ic_edit_square),
                contentDescription = stringResource(id = fm.corus.android.localization.CorusStrings.new_message_action),
                tint = CorusColors.Secondary,
                size = CorusSpacing.iconLg,
            )
        }

        HorizontalDivider(color = CorusColors.Divider)
        }

        if (isTabRoot) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                InboxSearchBar(
                    value = inboxSearchText,
                    onValueChange = { inboxSearchText = it },
                    onClear = { inboxSearchText = "" },
                    compact = true,
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(CorusSpacing.sm))
                CorusHeaderIconButton(
                    onClick = { showNewMessagePicker = true },
                    painter = painterResource(id = R.drawable.ic_edit_square),
                    contentDescription = stringResource(id = fm.corus.android.localization.CorusStrings.new_message_action),
                    tint = CorusColors.Secondary,
                    size = CorusSpacing.iconLg,
                )
            }
            HorizontalDivider(color = CorusColors.Divider)
        }

        if (!isTabRoot) {
            InboxSearchBar(
                value = inboxSearchText,
                onValueChange = { inboxSearchText = it },
                onClear = { inboxSearchText = "" },
            )
            HorizontalDivider(color = CorusColors.Divider)
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = { viewModel.pullRefresh() },
            modifier = Modifier.fillMaxSize(),
        ) {
            if (isLoading && threads.isEmpty()) {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(12) {
                        SkeletonMessageThreadRow()
                    }
                }
            } else if (threads.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(CorusSpacing.md),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.Send,
                            contentDescription = null,
                            // Match the Messages tab's iOS-style up-right plane.
                            modifier = Modifier.size(40.dp).rotate(-45f),
                            tint = CorusColors.Tertiary,
                        )
                        Text(
                            stringResource(id = fm.corus.android.localization.CorusStrings.messages_empty_title),
                            style = CorusFont.body,
                            color = CorusColors.Secondary,
                        )
                    }
                }
            } else if (isSearching && !searchHasHits) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    if (isSearchingInbox) {
                        CircularProgressIndicator(color = CorusColors.Accent)
                    } else {
                        Text(
                            stringResource(id = fm.corus.android.localization.CorusStrings.messages_search_no_matches),
                            style = CorusFont.body,
                            color = CorusColors.Secondary,
                        )
                    }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                ) {
                    if (isSearching) {
                        if (searchChats.isNotEmpty()) {
                            item(key = "header-chats") {
                                InboxSearchSectionHeader(stringResource(id = fm.corus.android.localization.CorusStrings.messages_search_section_chats))
                            }
                            items(searchChats, key = { "chat-${it.id}" }) { thread ->
                                ThreadRow(
                                    blockedAuthors = blockedGroupAuthors,
                                    blocksReady = groupBlocksReady,
                                    thread = thread,
                                    onClick = { onThreadTap(thread.id, thread.otherUserId) },
                                    onPin = { viewModel.togglePin(thread) },
                                    onMuteSheetOpened = viewModel::muteSheetOpened,
                                    pendingMute = pendingMutes[viewModel.currentUserId.orEmpty() to thread.id],
                                    onMute = {
                                        fm.corus.android.ui.components.ToastManager.success(context.getString(muteFeedback(it)))
                                        viewModel.setMute(thread, it) {
                                            fm.corus.android.ui.components.ToastManager.show(context.getString(R.string.share_generic_error))
                                        }
                                    },
                                    membersById = groupMembersById,
                                    currentUserId = viewModel.currentUserId,
                                )
                            }
                        }
                        if (searchMessages.isNotEmpty()) {
                            item(key = "header-messages") {
                                InboxSearchSectionHeader(stringResource(id = fm.corus.android.localization.CorusStrings.nav_messages))
                            }
                            items(searchMessages, key = { "msg-${it.id}" }) { hit ->
                                MessageSearchHitRow(
                                    hit = hit,
                                    query = inboxSearchText,
                                    onClick = { onThreadTap(hit.thread.id, hit.thread.otherUserId) },
                                    membersById = groupMembersById,
                                    currentUserId = viewModel.currentUserId,
                                )
                            }
                        }
                    } else {
                        items(threads, key = { it.id }) { thread ->
                            val share = outgoingShares.lastOrNull {
                                it.message.fromUserId == viewModel.currentUserId &&
                                    it.matches(thread) && it.message.createdAt == thread.lastMessageAt
                            }
                            val provisional = thread.id.startsWith("outgoing:")
                            ThreadRow(
                                blockedAuthors = blockedGroupAuthors,
                                    blocksReady = groupBlocksReady,
                                thread = thread,
                                onClick = { onThreadTap(if (provisional) "" else thread.id, thread.otherUserId) },
                                    onPin = { viewModel.togglePin(thread) },
                                    onMuteSheetOpened = viewModel::muteSheetOpened,
                                    pendingMute = pendingMutes[viewModel.currentUserId.orEmpty() to thread.id],
                                    onMute = {
                                        fm.corus.android.ui.components.ToastManager.success(context.getString(muteFeedback(it)))
                                        viewModel.setMute(thread, it) {
                                            fm.corus.android.ui.components.ToastManager.show(context.getString(R.string.share_generic_error))
                                        }
                                    },
                                shareStatus = share?.message?.sendStatus,
                                onRetry = if (share != null) ({ viewModel.retryShare(share.message.id) }) else null,
                                membersById = groupMembersById,
                                currentUserId = viewModel.currentUserId,
                            )
                        }

                        if (hasMoreThreads) {
                            item {
                                CircularProgressIndicator(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = CorusSpacing.xl)
                                        .wrapContentWidth(Alignment.CenterHorizontally),
                                    color = CorusColors.Secondary,
                                    strokeWidth = 2.dp,
                                )
                                LaunchedEffect(threads.size) {
                                    viewModel.loadMoreThreads()
                                }
                            }
                        }
                    }
                }
            }
        }
    }

        // Blocking loading overlay shown while the thread is being created/fetched
        // after a recipient is tapped in the New Message picker.
        if (isCreatingThread) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(CorusColors.Background.copy(alpha = 0.6f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) {},
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = CorusColors.Accent)
            }
        }
    }

    // New Message picker sheet
    if (showNewMessagePicker) {
        val sheetState = rememberGuardedSheetState()
        // Within the sheet, the default DM list can hand off to the group-create
        // flow (Instagram-style) without closing.
        var showGroupCreate by remember { mutableStateOf(false) }

        CorusModalBottomSheet(
            onDismissRequest = {
                viewModel.clearSearch()
                showGroupCreate = false
                showNewMessagePicker = false
            },
            sheetState = sheetState,
            dragHandle = null,
            shape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp),
        ) {
            CorusSystemBars()
            // Back pops the group-create panel before dismissing the whole sheet.
            BackHandler(enabled = showGroupCreate) { showGroupCreate = false }
            // A single FIXED header sits above the sliding panels (iOS-style): the
            // leading button morphs Cancel <-> back and the title cross-fades, while
            // only the bodies slide. Sliding the whole panel made the near-identical
            // headers look like they were shuffling. One fixed height = no resize.
            Column(modifier = Modifier.fillMaxWidth().fillMaxHeight(CorusSpacing.bottomSheetMaxHeightFraction)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Fixed height so the header doesn't jump as the leading swaps
                        // between the (taller) icon button and the Cancel text button.
                        .height(56.dp)
                        .padding(horizontal = CorusSpacing.lg),
                ) {
                    // Header updates instantly (no cross-fade) so the two titles never
                    // overlap; only the body slides, which carries the navigation feel.
                    Box(modifier = Modifier.align(Alignment.CenterStart)) {
                        if (showGroupCreate) {
                            IconButton(onClick = { showGroupCreate = false }) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(id = fm.corus.android.localization.CorusStrings.common_back),
                                    tint = CorusColors.Accent,
                                )
                            }
                        } else {
                            TextButton(onClick = {
                                viewModel.clearSearch()
                                showNewMessagePicker = false
                            }) {
                                Text(stringResource(id = fm.corus.android.localization.CorusStrings.common_cancel), style = CorusFont.body, color = CorusColors.Accent)
                            }
                        }
                    }
                    Text(
                        stringResource(id = if (showGroupCreate) fm.corus.android.localization.CorusStrings.group_new_group_title else fm.corus.android.localization.CorusStrings.messaging_list_new_message_title),
                        style = CorusFont.screenTitle,
                        color = CorusColors.Text,
                        modifier = Modifier.align(Alignment.Center),
                    )
                }
                AnimatedContent(
                    modifier = Modifier.fillMaxWidth().weight(1f),
                    targetState = showGroupCreate,
                    transitionSpec = {
                        if (targetState) {
                            slideInHorizontally(tween(280), initialOffsetX = { it }) togetherWith
                                slideOutHorizontally(tween(280), targetOffsetX = { -it / 3 })
                        } else {
                            slideInHorizontally(tween(280), initialOffsetX = { -it / 3 }) togetherWith
                                slideOutHorizontally(tween(280), targetOffsetX = { it })
                        }
                    },
                    label = "pickerModeSlide",
                ) { isGroupCreate ->
                if (isGroupCreate) {
                    // Multi-select: one selection starts a 1:1 DM, two+ creates a group.
                    MultiUserPickerContent(
                        title = stringResource(id = fm.corus.android.localization.CorusStrings.group_new_group_title),
                        showNameField = true,
                        excludeIds = setOf(viewModel.currentUserId ?: ""),
                        loadSuggestions = { viewModel.fetchSuggestionsList() },
                        search = { viewModel.searchUsersList(it) },
                        onCancel = { showGroupCreate = false }, // back to the DM list
                        onConfirm = { selectedUsers, name ->
                            showGroupCreate = false
                            showNewMessagePicker = false
                            scope.launch {
                                try {
                                    if (selectedUsers.size == 1) {
                                        val u = selectedUsers.first()
                                        onThreadTap(viewModel.resolveDirectThreadId(u.id), u.id)
                                    } else if (selectedUsers.size >= 2) {
                                        isCreatingThread = true
                                        try {
                                            val threadId = viewModel.createGroup(selectedUsers.map { it.id }, name)
                                            onThreadTap(threadId, "")
                                        } finally {
                                            isCreatingThread = false
                                        }
                                    }
                                } catch (error: Exception) {
                                    isCreatingThread = false
                                    fm.corus.android.ui.components.ToastManager.show(
                                        DMOutreachFailure.from(error)?.message(context) ?: error.message.orEmpty(),
                                        durationMs = 8000
                                    )
                                }
                            }
                        },
                        showHeader = false,
                    )
                } else {
                    NewMessagePickerContent(
                        viewModel = viewModel,
                        groupMessagingEnabled = viewModel.groupMessagingEnabled,
                        onGroupChat = { showGroupCreate = true },
                        onCancel = {
                            viewModel.clearSearch()
                            showNewMessagePicker = false
                        },
                        onUserSelected = { user ->
                            viewModel.cacheUserForCompose(user)
                            viewModel.clearSearch()
                            showNewMessagePicker = false
                            // Inbox hit → real thread; miss → blank id for instant opener.
                            onThreadTap(viewModel.resolveDirectThreadId(user.id), user.id)
                        },
                        showHeader = false,
                    )
                }
            }
            }
        }
    }
}

@Composable
private fun NewMessagePickerContent(
    viewModel: ThreadListViewModel,
    onCancel: () -> Unit,
    onUserSelected: (CymbalUser) -> Unit,
    groupMessagingEnabled: Boolean = false,
    onGroupChat: () -> Unit = {},
    // When false, the host renders a shared header above this content (so the
    // header stays fixed while the bodies slide). See the new-message sheet.
    showHeader: Boolean = true,
) {
    val suggestedContacts by viewModel.suggestedContacts.collectAsState()
    val isLoadingSuggestions by viewModel.isLoadingSuggestions.collectAsState()
    val searchResults by viewModel.searchResults.collectAsState()
    val isSearching by viewModel.isSearching.collectAsState()
    var searchText by remember { mutableStateOf("") }

    val displayedUsers = if (searchText.isBlank()) suggestedContacts else searchResults

    LaunchedEffect(Unit) {
        viewModel.loadSuggestedContacts()
    }

    LaunchedEffect(searchText) {
        viewModel.searchUsers(searchText.trim())
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(),
    ) {
        // Title bar (omitted when the host renders a shared header).
        if (showHeader) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onCancel) {
                    Text(stringResource(id = fm.corus.android.localization.CorusStrings.common_cancel), style = CorusFont.body, color = CorusColors.Accent)
                }
                Spacer(modifier = Modifier.weight(1f))
                Text(stringResource(id = fm.corus.android.localization.CorusStrings.messaging_list_new_message_title), style = CorusFont.screenTitle, color = CorusColors.Text)
                Spacer(modifier = Modifier.weight(1f))
                // Invisible spacer to balance the Cancel button
                Spacer(modifier = Modifier.width(64.dp))
            }
        }

        // Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(CorusColors.CardBackground)
                .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                Icons.Filled.Search,
                contentDescription = stringResource(id = fm.corus.android.localization.CorusStrings.nav_search),
                tint = CorusColors.Tertiary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(CorusSpacing.sm))
            Box(modifier = Modifier.weight(1f)) {
                if (searchText.isEmpty()) {
                    Text(
                        stringResource(id = fm.corus.android.localization.CorusStrings.parity_8d232b28b92f),
                        style = CorusFont.body,
                        color = CorusColors.Tertiary,
                    )
                }
                androidx.compose.foundation.text.BasicTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    textStyle = CorusFont.body.copy(color = CorusColors.Text),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (searchText.isNotEmpty()) {
                IconButton(
                    onClick = {
                        searchText = ""
                        viewModel.clearSearch()
                    },
                    modifier = Modifier.size(24.dp),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(id = fm.corus.android.localization.CorusStrings.search_clear_aria),
                        tint = CorusColors.Tertiary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        HorizontalDivider(color = CorusColors.Divider)

        // Entry to the separate group-creation flow (the default list DMs people
        // one-tap; group capability only restricts who you can put IN a group).
        if (groupMessagingEnabled && searchText.isBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onGroupChat)
                    .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(CorusSpacing.md),
            ) {
                Box(
                    modifier = Modifier.size(CorusSpacing.avatarMedium).clip(CircleShape).background(CorusColors.CardBackground),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Group, contentDescription = null, tint = CorusColors.Accent, modifier = Modifier.size(20.dp))
                }
                Text(stringResource(id = fm.corus.android.localization.CorusStrings.parity_323d2167a2f2), style = CorusFont.username, color = CorusColors.Text, modifier = Modifier.weight(1f))
                Icon(Icons.Filled.ChevronRight, contentDescription = null, tint = CorusColors.Tertiary)
            }
            HorizontalDivider(color = CorusColors.Divider)
        }

        // Content
        if (isSearching || isLoadingSuggestions) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = CorusColors.Secondary)
            }
        } else if (displayedUsers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (searchText.isNotBlank()) stringResource(id = fm.corus.android.localization.CorusStrings.parity_612eb3c64c41) else stringResource(id = fm.corus.android.localization.CorusStrings.messaging_list_no_suggestions),
                    style = CorusFont.body,
                    color = CorusColors.Secondary,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
            ) {
                items(displayedUsers, key = { it.id }) { user ->
                    UserPickerRow(
                        user = user,
                        onClick = { onUserSelected(user) },
                    )
                    HorizontalDivider(
                        color = CorusColors.Divider,
                        modifier = Modifier.padding(
                            start = CorusSpacing.lg + CorusSpacing.avatarMedium + CorusSpacing.md,
                        ),
                    )
                }
            }
        }
    }
}

@Composable
private fun UserPickerRow(user: CymbalUser, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        UserAvatarView(
            avatarURL = user.avatarURL,
            displayName = user.displayName,
            size = CorusSpacing.avatarMedium,
        )

        Spacer(modifier = Modifier.width(CorusSpacing.md))

        Column {
            UsernameWithFlair(
                username = user.username,
                isBot = user.isBot,
                isVerified = user.isVerified,
                isClubMember = user.isClubMember,
                flairStyle = user.flairStyle,
                style = CorusFont.username,
                color = CorusColors.Text,
            )
            Spacer(modifier = Modifier.height(CorusSpacing.xxs))
            Text(
                text = user.displayName,
                style = CorusFont.caption,
                color = CorusColors.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun InboxSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    onClear: () -> Unit,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .then(if (compact) Modifier else Modifier.fillMaxWidth())
            .background(CorusColors.CardBackground, RoundedCornerShape(if (compact) 10.dp else 0.dp))
            .padding(
                horizontal = if (compact) CorusSpacing.md else CorusSpacing.lg,
                vertical = if (compact) CorusSpacing.sm else CorusSpacing.md,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.Filled.Search,
            contentDescription = stringResource(id = fm.corus.android.localization.CorusStrings.nav_search),
            tint = CorusColors.Secondary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(modifier = Modifier.width(CorusSpacing.sm))
        Box(modifier = Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(
                    stringResource(id = fm.corus.android.localization.CorusStrings.messages_search_placeholder),
                    style = CorusFont.body,
                    color = CorusColors.Tertiary,
                )
            }
            androidx.compose.foundation.text.BasicTextField(
                value = value,
                onValueChange = onValueChange,
                textStyle = CorusFont.body.copy(color = CorusColors.Text),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (value.isNotEmpty()) {
            IconButton(
                onClick = onClear,
                modifier = Modifier.size(24.dp),
            ) {
                Icon(
                    Icons.Filled.Close,
                    contentDescription = stringResource(id = fm.corus.android.localization.CorusStrings.search_clear_aria),
                    tint = CorusColors.Tertiary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun InboxSearchSectionHeader(title: String) {
    Text(
        text = title,
        style = CorusFont.sectionHeader,
        color = CorusColors.Secondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = CorusSpacing.lg)
            .padding(top = CorusSpacing.sm),
    )
}

@Composable
private fun MessageSearchHitRow(
    hit: InboxMessageHit,
    query: String,
    onClick: () -> Unit,
    membersById: Map<String, CymbalUser> = emptyMap(),
    currentUserId: String? = null,
) {
    val context = LocalContext.current
    val thread = hit.thread
    val isGroup = thread.isGroup
    val otherMembers = if (isGroup) {
        thread.memberIds.filter { it != currentUserId }.mapNotNull { membersById[it] }
    } else emptyList()
    val avatarMembers = if (isGroup) {
        stackedAvatarMembers(
            membersById = membersById,
            currentUserId = currentUserId,
            lastWriterIds = thread.lastWriterIds,
            memberIds = thread.memberIds,
            lastMessageFromUserId = thread.lastMessageFromUserId,
            lastMessageIsSystem = thread.lastMessageType == MessageType.SYSTEM,
        )
    } else emptyList()
    val title = if (isGroup) {
        groupDisplayTitle(thread.groupName, otherMembers, context)
    } else {
        thread.otherUser?.username ?: ""
    }
    val body = hit.snippet

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isGroup && thread.groupPhotoURL != null) {
            UserAvatarView(
                avatarURL = thread.groupPhotoURL,
                displayName = title,
                size = CorusSpacing.avatarMedium,
            )
        } else if (isGroup) {
            StackedGroupAvatar(members = avatarMembers, size = CorusSpacing.avatarMedium)
        } else {
            UserAvatarView(
                avatarURL = thread.otherUser?.avatarURL,
                displayName = thread.otherUser?.displayName,
                size = CorusSpacing.avatarMedium,
            )
        }

        Spacer(modifier = Modifier.width(CorusSpacing.md))

        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = title,
                    style = CorusFont.username,
                    color = CorusColors.Text,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = DateUtils.relativeTime(context, hit.createdAt),
                    style = CorusFont.timestamp,
                    color = CorusColors.Secondary,
                )
            }
            Text(
                text = highlightedQuery(body, query),
                style = CorusFont.body,
                color = CorusColors.Secondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Start,
            )
        }
    }
}

private fun highlightedQuery(text: String, query: String): androidx.compose.ui.text.AnnotatedString {
    val needle = query.trim()
    if (needle.isEmpty()) return buildAnnotatedString { append(text) }
    val start = text.indexOf(needle, ignoreCase = true)
    if (start < 0) return buildAnnotatedString { append(text) }
    val end = start + needle.length
    return buildAnnotatedString {
        append(text.substring(0, start))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(text.substring(start, end))
        }
        append(text.substring(end))
    }
}

@Composable
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
private fun ThreadRow(
    thread: CymbalThread,
    blockedAuthors: Set<String> = emptySet(),
    blocksReady: Boolean = true,
    onClick: () -> Unit,
    onPin: () -> Unit,
    onMuteSheetOpened: (Boolean) -> Unit,
    pendingMute: Boolean?,
    onMute: (String) -> Unit,
    membersById: Map<String, CymbalUser> = emptyMap(),
    currentUserId: String? = null,
    shareStatus: fm.corus.android.data.model.MessageSendStatus? = null,
    onRetry: (() -> Unit)? = null,
) {
    var showActions by remember(thread.id) { mutableStateOf(false) }
    var showDurations by remember(thread.id) { mutableStateOf(false) }
    val confirmedMuted by produceState(isChatMuted(thread.muteUntilMs), thread.muteUntilMs) {
        val remaining = thread.muteUntilMs - System.currentTimeMillis()
        value = isChatMuted(thread.muteUntilMs)
        if (remaining > 0) {
            kotlinx.coroutines.delay(remaining)
            value = false
        }
    }
    val muted = pendingMute ?: confirmedMuted
    if (showDurations) {
        ConversationMuteSheet(thread.isGroup, { showDurations = false }, onMute, onMuteSheetOpened)
    }
    val context = LocalContext.current
    val isGroup = thread.isGroup
    val otherMembers = if (isGroup) {
        thread.memberIds.filter { it != currentUserId }.mapNotNull { membersById[it] }
    } else emptyList()
    val avatarMembers = if (isGroup) {
        stackedAvatarMembers(
            membersById = membersById,
            currentUserId = currentUserId,
            lastWriterIds = thread.lastWriterIds,
            memberIds = thread.memberIds,
            lastMessageFromUserId = thread.lastMessageFromUserId,
            lastMessageIsSystem = thread.lastMessageType == MessageType.SYSTEM,
        )
    } else emptyList()
    val title = if (isGroup) {
        groupDisplayTitle(thread.groupName, otherMembers, context)
    } else {
        thread.otherUser?.username ?: ""
    }
    val previewText = if (thread.lastMessageType == MessageType.VOICE) {
        stringResource(fm.corus.android.localization.CorusStrings.dm_voice_sent)
    } else if (thread.lastMessageIsSetlistShare) {
        stringResource(fm.corus.android.localization.CorusStrings.messages_preview_shared_setlist)
    } else thread.lastMessageText
    // In groups, prefix the sender's first name for other people's messages;
    // system events already carry full text.
    val preview = if (isGroup && !blocksReady) "…" else if (isGroup && thread.lastMessageType == MessageType.SYSTEM) {
        GroupSystemMessages.localize(thread.lastMessageText, context)
    } else if (isBlockedGroupAuthor(isGroup, thread.lastMessageFromUserId, blockedAuthors)) {
        stringResource(fm.corus.android.localization.CorusStrings.messaging_blocked_message)
    } else if (isGroup) {
        val fromId = thread.lastMessageFromUserId
        val sender = if (fromId != null && fromId != currentUserId) membersById[fromId] else null
        val first = sender?.let { (it.displayName.ifBlank { it.username }).split(" ").firstOrNull() }
        if (!first.isNullOrBlank()) {
            context.getString(R.string.messaging_group_sender_preview, first, previewText)
        } else previewText
    } else previewText

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (showActions) CorusColors.Accent.copy(alpha = 0.10f) else Color.Transparent)
            .combinedClickable(onClick = onClick, onLongClick = { if (!thread.id.startsWith("outgoing:")) showActions = true }, onLongClickLabel = stringResource(fm.corus.android.localization.CorusStrings.messaging_conversation_actions))
            .padding(horizontal = CorusSpacing.lg, vertical = CorusSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DropdownMenu(
            expanded = showActions,
            onDismissRequest = { showActions = false },
            offset = DpOffset(CorusSpacing.lg, 4.dp),
            shape = RoundedCornerShape(16.dp),
            containerColor = if (CorusColors.Background == Color.Black) CorusColors.CardBackground else CorusColors.Background,
            tonalElevation = 0.dp,
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(if (thread.isPinned) R.string.messaging_unpin_conversation else R.string.messaging_pin_conversation),
                        style = CorusFont.bodyMedium,
                        color = CorusColors.Text,
                    )
                },
                leadingIcon = {
                    Icon(if (thread.isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin, null, tint = CorusColors.Accent)
                },
                onClick = {
                    showActions = false
                    onPin()
                },
            )
            if (thread.cityChatId.isNullOrBlank()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            stringResource(if (muted) R.string.chat_mute_undo else R.string.chat_mute_action),
                            style = CorusFont.bodyMedium,
                            color = CorusColors.Text,
                        )
                    },
                    leadingIcon = {
                        Icon(if (muted) Icons.Outlined.Notifications else Icons.Outlined.NotificationsOff, null, tint = CorusColors.Accent)
                    },
                    onClick = {
                        showActions = false
                        if (muted) onMute("off") else showDurations = true
                    },
                )
            }
        }

        if (isGroup && thread.groupPhotoURL != null) {
            UserAvatarView(
                avatarURL = thread.groupPhotoURL,
                displayName = title,
                size = 56.dp,
            )
        } else if (isGroup) {
            StackedGroupAvatar(members = avatarMembers, size = 56.dp)
        } else {
            UserAvatarView(
                avatarURL = thread.otherUser?.avatarURL,
                displayName = thread.otherUser?.displayName,
                size = 56.dp,
            )
        }

        Spacer(modifier = Modifier.width(CorusSpacing.md))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = CorusFont.username.copy(fontSize = 16.sp),
                color = CorusColors.Text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = when (shareStatus) {
                    fm.corus.android.data.model.MessageSendStatus.SENDING ->
                        "${stringResource(fm.corus.android.localization.CorusStrings.auth_button_sending)} · $preview"
                    fm.corus.android.data.model.MessageSendStatus.FAILED ->
                        "${stringResource(fm.corus.android.localization.CorusStrings.messaging_thread_failed_to_deliver)} · $preview"
                    else -> preview
                },
                style = CorusFont.body.copy(fontSize = 14.sp),
                color = CorusColors.Secondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        if (shareStatus == fm.corus.android.data.model.MessageSendStatus.FAILED && onRetry != null) {
            TextButton(onClick = onRetry) {
                Text(stringResource(fm.corus.android.localization.CorusStrings.common_retry))
            }
        }

        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = DateUtils.relativeTime(LocalContext.current, thread.lastMessageAt),
                style = CorusFont.timestamp.copy(fontSize = 11.sp),
                color = CorusColors.Secondary,
                modifier = Modifier.padding(start = CorusSpacing.md),
            )
            if (muted || thread.isPinned || thread.unreadCount > 0) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (muted) {
                        Icon(Icons.Filled.NotificationsOff, contentDescription = stringResource(fm.corus.android.localization.CorusStrings.profile_muted),
                            tint = if (CorusColors.Background == Color.Black) Color(0xFF78787D) else Color(0xFFABABB0), modifier = Modifier.padding(start = 8.dp).size(16.dp))
                    }
                    if (thread.isPinned) {
                        Icon(Icons.Filled.PushPin, contentDescription = stringResource(fm.corus.android.localization.CorusStrings.messaging_conversation_pinned),
                            tint = CorusColors.Secondary, modifier = Modifier.padding(start = 8.dp).size(16.dp))
                    }
                    if (thread.unreadCount > 0) {
                        Spacer(modifier = Modifier.width(CorusSpacing.sm))
                        Badge(containerColor = CorusColors.Accent) {
                            Text(thread.unreadCount.toString())
                        }
                    }
                }
            }
        }
    }
}

internal fun muteFeedback(duration: String) = when (duration) {
    "8h" -> R.string.chat_muted_hours
    "1w" -> R.string.chat_muted_week
    "always" -> R.string.chat_muted_always
    else -> R.string.chat_unmuted
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ConversationMuteSheet(
    group: Boolean,
    close: () -> Unit,
    onMute: (String) -> Unit,
    onOpened: (Boolean) -> Unit,
) {
    LaunchedEffect(Unit) { onOpened(group) }
    CorusModalBottomSheet(
        onDismissRequest = { close() },
        sheetState = rememberGuardedSheetState(),
        dragHandle = null,
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.chat_mute_title), Modifier.padding(horizontal = 48.dp),
                    textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium, color = CorusColors.Text)
                IconButton(onClick = { close() }, modifier = Modifier.align(Alignment.CenterEnd)
                    .background(CorusColors.CardBackground, CircleShape)) {
                    Icon(Icons.Filled.Close, stringResource(android.R.string.cancel), tint = CorusColors.Text)
                }
            }
            Text(stringResource(if (group) R.string.chat_mute_group else R.string.chat_mute_direct),
                modifier = Modifier.fillMaxWidth().background(CorusColors.CardBackground, RoundedCornerShape(22.dp)).padding(16.dp),
                textAlign = TextAlign.Center, color = CorusColors.Text, style = MaterialTheme.typography.bodyMedium)
            Column(Modifier.clip(RoundedCornerShape(22.dp)).background(CorusColors.CardBackground)) {
                listOf("8h" to R.string.chat_mute_hours, "1w" to R.string.chat_mute_week, "always" to R.string.chat_mute_always)
                    .forEachIndexed { index, (duration, label) ->
                        if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = CorusColors.Divider)
                        Text(stringResource(label), color = CorusColors.Text, style = CorusFont.body,
                            modifier = Modifier.fillMaxWidth().clickable { close(); onMute(duration) }.padding(16.dp))
                    }
            }
        }
    }
}
