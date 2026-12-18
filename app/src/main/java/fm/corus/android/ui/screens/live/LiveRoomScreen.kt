package fm.corus.android.ui.screens.live

import fm.corus.android.data.model.KlipyGif
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.key
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.components.safeImeNestedScroll
import fm.corus.android.ui.components.LiveStory
import fm.corus.android.ui.components.LiveStoryDJ
import fm.corus.android.ui.components.LiveStoryTrack
import android.Manifest
import android.content.Context
import android.graphics.Bitmap
import androidx.activity.result.PickVisualMediaRequest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.MediaRouter2
import fm.corus.android.ui.components.MarqueeText
import android.os.Build
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.View
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import fm.corus.android.ui.components.rememberReducedMotion
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberScrollableState
import androidx.compose.foundation.gestures.scrollable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Reply
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.AddReaction
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.PopupProperties
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import coil3.compose.AsyncImage
import com.valentinilk.shimmer.shimmer
import fm.corus.android.R
import fm.corus.android.data.model.MusicService
import fm.corus.android.data.model.DiscoIntensity
import fm.corus.android.data.model.RainIntensity
import fm.corus.android.data.model.SnowIntensity
import fm.corus.android.ui.components.DiscoEffectView
import fm.corus.android.ui.components.DiscoScrim
import fm.corus.android.ui.components.CorusModalBottomSheet
import fm.corus.android.ui.components.RainEffectView
import fm.corus.android.ui.components.SnowEffectView
import fm.corus.android.ui.components.ShimmerAsyncImage
import fm.corus.android.ui.components.rememberGuardedSheetState
import fm.corus.android.ui.navigation.SongDetailRoute
import fm.corus.android.ui.screens.messaging.REACTION_EMOJIS
import fm.corus.android.ui.screens.subscription.CymbalClubOfferSheet
import fm.corus.android.ui.screens.subscription.PaywallSource
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.CorusSystemBars
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.ui.components.MentionSuggestionsList
import fm.corus.android.ui.components.applyMention
import fm.corus.android.ui.components.buildMentionAnnotatedString
import fm.corus.android.ui.components.parseMentionQuery
import java.util.Locale
import kotlin.math.PI
import kotlin.math.sin

private enum class RoomPanel { PINS, HISTORY, LISTENERS, OPTIONS, LINEUP, PICK_DJS, INFO, QUEUE, REQUEST_SONG, GIF, STATUS, REPORT, END }

private data class QueuePlaySelection(val track: LiveTrack, val index: Int, val version: Long, val revision: Long)
private data class ChatPhotoPreview(val image: Bitmap, val inChat: Boolean)

// Owned by the room sheet so removing the expanded screen does not discard
// unsent text, attachments, or the original draft while editing a message.
internal class LiveChatComposerState {
    private data class Reminder(val status: String, val shownAtMs: Long)
    private val mentionReminders = mutableMapOf<String, Reminder>()

    fun shouldShowMentionReminder(id: String, status: String, nowMs: Long = android.os.SystemClock.elapsedRealtime()): Boolean {
        if (status == "listening") {
            mentionReminders.remove(id)
            return false
        }
        val last = mentionReminders[id]
        if (last?.status == status && nowMs - last.shownAtMs < 600_000L) return false
        mentionReminders[id] = Reminder(status, nowMs)
        return true
    }

    val draft = mutableStateOf(TextFieldValue())
    val gif = mutableStateOf<KlipyGif?>(null)
    val photo = mutableStateOf<LiveChatPhoto?>(null)
    val editingMessage = mutableStateOf<LiveMessage?>(null)
    val draftBeforeEdit = mutableStateOf(TextFieldValue())
    val savingMessageEdit = mutableStateOf(false)
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun LiveRoomScreen(
    room: LiveRoom,
    state: LiveUiState,
    vm: LiveViewModel,
    openProfile: (String) -> Unit,
    openSongDetails: (SongDetailRoute) -> Unit,
    showingSongDetails: Boolean,
    headerAlpha: Float,
    minimizeDrag: Modifier,
    composerState: LiveChatComposerState = remember(room.id, state.uid) { LiveChatComposerState() },
) {
    val ownBlockedAuthors by vm.blockedAuthors.collectAsState()
    var panel by remember(room.id) { mutableStateOf<RoomPanel?>(null) }
    var roomShare by remember(room.id) { mutableStateOf<Pair<LiveStory, String>?>(null) }
    var preparingShare by remember(room.id) { mutableStateOf(false) }
    // Resolve the host as the room appears, so opening Info reuses the ready profile.
    val infoHostProfile by produceState(room.host.profile, room.host.uid, state.hosting) {
        if (!state.hosting) {
            value = try {
                vm.miniPlayerHostProfile(room.host.uid)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                room.host.profile
            }
        }
    }
    val originalHost = room.creator?.takeIf { it.uid != room.host.uid }
    val infoCreatorProfile by produceState(originalHost?.profile, originalHost?.uid, state.hosting) {
        value = originalHost?.takeUnless { state.hosting }?.let { creator ->
            try { vm.miniPlayerHostProfile(creator.uid) }
            catch (error: CancellationException) { throw error }
            catch (_: Exception) { creator.profile }
        }
    }
    LaunchedEffect(room.roomDescription, room.roomImageURL, state.hosting) {
        if (!state.hosting && room.roomDescription.isBlank() && room.roomImageURL == null && panel == RoomPanel.INFO) panel = null
    }
    var chatFocused by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val hapticView = LocalView.current
    val keyboard = LocalSoftwareKeyboardController.current
    val composerFocus = remember { FocusRequester() }
    val keyboardVisible = WindowInsets.isImeVisible
    var keyboardWasVisible by remember { mutableStateOf(false) }
    LaunchedEffect(keyboardVisible) {
        if (keyboardWasVisible && !keyboardVisible && chatFocused) focus.clearFocus()
        keyboardWasVisible = keyboardVisible
    }
    val close = { panel = null }
    val canRequestSong = room.chatEnabled && room.allowSongRequests
    LaunchedEffect(canRequestSong) {
        if (!canRequestSong && panel == RoomPanel.REQUEST_SONG) close()
    }
    val canControl = state.hosting || state.dj != null
    val configRevision by vm.configRevision.collectAsState()
    val statusEnabled = remember(vm, configRevision) { vm.listenerStatusEnabled }
    val canSetStatus = statusEnabled && !canControl
    val status = if (canSetStatus) listenerStatus(state.membership) else null
    val statusTitle = stringResource(if (status == null) R.string.live_status_set else R.string.live_status_change)
    LaunchedEffect(canSetStatus) {
        if (!canSetStatus && panel == RoomPanel.STATUS) close()
    }
    LaunchedEffect(vm, state.uid, canControl) {
        if (canControl) vm.preloadSongSuggestions()
    }
    val openDJSpots = (LIVE_MAX_GUEST_DJS - room.djs.size -
        state.pendingDJs.count { it.number("expiresAt") > vm.serverTime() }).coerceAtLeast(0)
    val pager = rememberPagerState { 2 }
    var selectedMessageId by remember(room.id) { mutableStateOf<String?>(null) }
    var reactionDetails by remember(room.id) { mutableStateOf<Pair<String, String>?>(null) }
    var showingChatEmojiPicker by remember(room.id) { mutableStateOf(false) }
    fun hasMessageOptions(message: LiveMessage): Boolean =
        message.supportsReactions || state.hosting || message.author.uid != state.uid
    val selectedMessage = if (selectedMessageId == null) null else state.chatRows.find {
        it.id == selectedMessageId && hasMessageOptions(it)
    }
    LaunchedEffect(selectedMessage?.id) {
        if (selectedMessage == null) selectedMessageId = null
    }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    var draft by composerState.draft
    var photo by composerState.photo
    val photoAccess = state.access?.chatPhotos == true
    val clubAccess by vm.fullClubAccess.collectAsState()
    val canPickPhoto by rememberUpdatedState(photoAccess && room.chatEnabled && room.status != "ended")
    var loadingPhoto by remember(room.id, state.uid) { mutableStateOf(false) }
    var photoPreparation by remember(room.id, state.uid) { mutableStateOf<Job?>(null) }
    var photoPickFailed by remember(room.id, state.uid) { mutableStateOf(false) }
    var photoPreview by remember(room.id, state.uid) { mutableStateOf<ChatPhotoPreview?>(null) }
    var showPhotoPaywall by remember(room.id, state.uid) { mutableStateOf(false) }
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && canPickPhoto && !loadingPhoto) photoPreparation = scope.launch {
            loadingPhoto = true
            photoPickFailed = false
            try {
                val prepared = prepareLiveChatPhoto(context, uri)
                if (canPickPhoto) {
                    composerState.gif.value = null
                    photo = prepared
                }
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                photoPickFailed = true
            } finally {
                photoPreparation = null
                loadingPhoto = false
            }
        }
    }
    LaunchedEffect(canPickPhoto) {
        if (!canPickPhoto) {
            photoPreparation?.cancel()
            photo = null
            photoPickFailed = false
            showPhotoPaywall = false
        }
    }
    if (room.chatEnabled && room.status != "ended") {
        photoPreview?.let { (image, inChat) ->
            LiveChatPhotoPreview(image, zoomEnabled = inChat) { photoPreview = null }
        }
    }
    if (showPhotoPaywall && canPickPhoto) {
        val dismissPhotoPaywall = { showPhotoPaywall = false }
        CorusModalBottomSheet(
            onDismissRequest = dismissPhotoPaywall,
            sheetState = rememberGuardedSheetState(),
        ) {
            CorusSystemBars()
            BackHandler(onBack = dismissPhotoPaywall)
            CymbalClubOfferSheet(source = PaywallSource.LIVE_CHAT_PHOTO, onDismiss = dismissPhotoPaywall)
        }
    }
    var editingMessage by composerState.editingMessage
    var draftBeforeEdit by composerState.draftBeforeEdit
    var savingMessageEdit by composerState.savingMessageEdit
    var messageToDelete by remember(room.id) { mutableStateOf<String?>(null) }
    val clipboard = LocalClipboardManager.current
    fun finishEditingMessage() {
        editingMessage = null
        draft = draftBeforeEdit
        draftBeforeEdit = TextFieldValue()
    }
    fun cancelEditingMessage() {
        focus.clearFocus()
        keyboard?.hide()
        finishEditingMessage()
    }
    LaunchedEffect(room.chatEnabled, savingMessageEdit) {
        if (!room.chatEnabled && editingMessage != null && !savingMessageEdit) cancelEditingMessage()
    }
    val mentionPrefix = if (chatFocused && room.chatEnabled && !state.minimized && draft.selection.collapsed) {
        parseMentionQuery(draft.text, draft.selection.start)?.takeIf { liveMentionHandle.matches(it) }
    } else null
    var mentionRows by remember(room.id, state.uid, mentionPrefix) { mutableStateOf(emptyList<LiveFields>()) }
    val mentionSuggestions = mentionRows.map { person ->
        CymbalUser(person.text("id"), person.text("username"), person.text("displayName"),
            avatarURL = person["avatarURL"] as? String)
    }
    val mentionStatuses = if (!statusEnabled) emptyMap() else mentionRows.mapNotNull { person ->
        listenerStatus(person)?.let { person.text("id") to it }
    }.toMap()
    val mentionLabels = mentionStatuses.mapValues { context.getString(listenerStatusLabels.getValue(it.value)) }
    LaunchedEffect(room.id, state.uid, mentionPrefix) {
        if (mentionPrefix == null) return@LaunchedEffect
        delay(200)
        while (isActive) {
            mentionRows = try {
                vm.chatMentions(room.id, mentionPrefix)
            } catch (error: CancellationException) {
                throw error
            } catch (_: Exception) {
                emptyList()
            }
            delay(8_000)
        }
    }
    var gif by composerState.gif
    var focusAfterMessageOptions by remember(room.id) { mutableStateOf(false) }
    LaunchedEffect(selectedMessageId, focusAfterMessageOptions) {
        if (selectedMessageId == null && focusAfterMessageOptions) {
            focusAfterMessageOptions = false
            if (room.chatEnabled && (!canControl || pager.currentPage == 1)) {
                composerFocus.requestFocus()
                keyboard?.show()
            }
        }
    }
    LaunchedEffect(room.chatEnabled) {
        if (!room.chatEnabled) {
            if (chatFocused) focus.clearFocus()
            if (panel == RoomPanel.GIF) close()
        }
    }
    var onMicrophoneGranted by remember(room.id) { mutableStateOf<(() -> Unit)?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val action = onMicrophoneGranted
        onMicrophoneGranted = null
        if (granted) action?.invoke()
    }
    val withMicrophonePermission: (() -> Unit) -> Unit = { action ->
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            action()
        } else if (onMicrophoneGranted == null) {
            onMicrophoneGranted = action
            permission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    val micClick: () -> Unit = {
        if (state.micEnabled) vm.toggleMicrophone() else withMicrophonePermission(vm::toggleMicrophone)
    }
    val quickUnmute: () -> Unit = {
        withMicrophonePermission {
            val current = vm.state.value
            if (current.room?.id == room.id && current.room?.voiceMode == "talk" &&
                current.room?.voiceSession == room.voiceSession && liveCanQuickUnmute(current)) {
                vm.toggleMicrophone()
            }
        }
    }
    fun show(target: RoomPanel) {
        focus.clearFocus()
        panel = target
    }
    fun share() {
        if (preparingShare || roomShare != null) return
        focus.clearFocus()
        preparingShare = true
        scope.launch {
            try {
                val url = vm.share(room.id, setup = false).ifBlank { "https://corus.fm/live/${room.id}" }
                val host = LiveStoryDJ(room.host.uid, room.hostHandle ?: room.host.username,
                    infoHostProfile?.avatarURL ?: room.host.avatar)
                val guests = room.djs.sortedBy { it.number("order") }.map(LivePerson::parse)
                    .filter { it.uid.isNotBlank() && it.uid != host.id }
                    .distinctBy { it.uid }
                    .take(3)
                    .map { LiveStoryDJ(it.uid, "@${it.username.removePrefix("@")}", it.avatar) }
                val presenter = if (state.uid == host.id) host else guests.firstOrNull { it.id == state.uid }
                val track = room.current?.takeIf { room.playingDJUid != null }?.song
                val story = LiveStory(
                    title = room.customTitle.trim().takeIf(String::isNotEmpty),
                    host = host,
                    presenter = presenter,
                    presenterIsPlaying = presenter != null && room.playingDJUid == state.uid,
                    track = track?.let { LiveStoryTrack(it.name, it.artistName, it.liveDisplayArtwork) },
                    djs = listOf(host) + guests,
                )
                vm.event("room_share_opened", source = "share_sheet", roomId = room.id,
                    role = if (presenter != null) "host_or_dj" else "listener", layout = story.defaultLayout.key)
                roomShare = story to url
            } finally {
                preparingShare = false
            }
        }
    }
    roomShare?.let { (story, url) ->
        LiveRoomShareSheet(story, url, onEvent = { action, source, outcome, layout, theme ->
            vm.event(action, outcome, source, room.id,
                role = if (story.presenter != null) "host_or_dj" else "listener", theme = theme?.key, layout = layout.key)
        }, close = { roomShare = null })
    }
    val visitProfile: (String) -> Unit = { uid ->
        if (uid.isNotBlank()) {
            focus.clearFocus()
            panel = null
            openProfile(uid)
        }
    }

    val visibleEffect = state.effectSelection.visible(room.effect)
    Box(Modifier.fillMaxSize().background(CorusColors.Background)) {
        LiveRoomEffects(visibleEffect)
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                .widthIn(max = 650.dp).align(Alignment.TopCenter).padding(start = 16.dp, end = 16.dp, top = 4.dp),
        ) {
            Column(Modifier.fillMaxWidth().then(minimizeDrag)) {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 44.dp).alpha(headerAlpha),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LiveIconButton(Icons.Default.KeyboardArrowDown, stringResource(CorusStrings.corus_live_minimize_room), vm::minimize, modifier = Modifier.offset(x = (-4).dp), tint = CorusColors.Text, touchSize = 48.dp, glyphSize = 24.dp)
                    Column(
                        Modifier.weight(1f).offset(x = (-4).dp).then(if (state.hosting) Modifier else Modifier.clickable { visitProfile(room.host.uid) }),
                    ) {
                        if (state.hosting) {
                            LiveText(room.title, CorusFont.songTitle.copy(fontSize = 17.sp), modifier = Modifier.padding(start = 4.dp), lines = 2)
                        } else {
                            val username = room.host.username.removePrefix("@")
                            LiveText(room.title, CorusFont.usernameLarge.copy(fontSize = 13.sp), lines = 1)
                            if (room.title != username) LiveText(username, CorusFont.caption, CorusColors.Secondary, lines = 1)
                        }
                    }
                    RoomIconButton(Icons.Default.Share, stringResource(CorusStrings.corus_live_share_room), ::share)
                    if (state.hosting) {
                        RoomIconButton(Icons.Outlined.Settings, stringResource(CorusStrings.corus_live_room_options), { show(RoomPanel.OPTIONS) })
                        RoomExitButton(stringResource(if (room.djs.isNotEmpty()) CorusStrings.corus_live_step_down else CorusStrings.corus_live_end_live)) { show(RoomPanel.END) }
                    } else {
                        if (!canSetStatus) {
                            RoomIconButton(Icons.Outlined.Flag, stringResource(CorusStrings.corus_live_report_room), { show(RoomPanel.REPORT) })
                        }
                        if (canSetStatus || room.welcomeUrl != null) {
                            var moreExpanded by remember(room.id, canSetStatus) { mutableStateOf(false) }
                            Box {
                                RoomIconButton(Icons.Default.MoreHoriz, stringResource(R.string.full_player_cd_more), { moreExpanded = true })
                                if (status != null) {
                                    Box(Modifier.align(Alignment.TopEnd).padding(8.dp).size(7.dp).background(CorusColors.Accent, CircleShape))
                                }
                                DropdownMenu(moreExpanded, { moreExpanded = false }, containerColor = CorusColors.CardBackground) {
                                    if (canSetStatus) {
                                        DropdownMenuItem(
                                            text = { LiveText(statusTitle) },
                                            leadingIcon = { Icon(Icons.Outlined.Person, null, tint = CorusColors.Accent) },
                                            onClick = { moreExpanded = false; show(RoomPanel.STATUS) },
                                        )
                                    }
                                    if (room.welcomeUrl != null) {
                                        DropdownMenuItem(
                                            text = { LiveText(stringResource(CorusStrings.corus_live_replay_welcome_message)) },
                                            leadingIcon = { Icon(Icons.Default.Replay, contentDescription = null) },
                                            enabled = !state.muted && !state.welcomePlaying,
                                            onClick = { moreExpanded = false; vm.replayWelcome() },
                                        )
                                    }
                                    if (canSetStatus) {
                                        DropdownMenuItem(
                                            text = { LiveText(stringResource(CorusStrings.corus_live_report_room), color = LiveRed) },
                                            leadingIcon = { Icon(Icons.Outlined.Flag, null, tint = LiveRed) },
                                            onClick = { moreExpanded = false; show(RoomPanel.REPORT) },
                                        )
                                    }
                                }
                            }
                        }
                        if (state.dj != null) {
                            RoomExitButton(stringResource(CorusStrings.corus_live_step_down)) { vm.action("stopDJing") }
                        } else RoomIconButton(Icons.Default.Close, stringResource(CorusStrings.corus_live_leave_room), vm::leave)
                    }
                }
                if (state.canTakeOverHostSession) {
                    androidx.compose.material3.OutlinedButton(
                        onClick = { vm.takeOverHostSession() },
                        modifier = Modifier.align(Alignment.CenterHorizontally),
                    ) {
                        LiveText(stringResource(CorusStrings.corus_live_take_over_on_this_device))
                    }
                }
                Spacer(Modifier.height(8.dp))
                val audibleDJs = liveAudibleDJs(room, state)
                AnimatedVisibility(!chatFocused) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        RoomLineup(room, state.voiceLevels, state.unmutedMicrophoneIDs, visitProfile)
                        if (state.welcomePlaying) {
                            RoomWelcomeMessageCard(room, state.welcomeProgress)
                        } else {
                            RoomPlayerCard(
                                room, state, vm, audibleDJs,
                                { track ->
                                    openSongDetails(track.song.withLiveDisplayArtwork().toSongDetailRoute())
                                },
                                { show(RoomPanel.HISTORY) },
                            )
                        }
                    }
                }
                if (chatFocused && room.voiceMode == "talk") {
                    val micOn = liveMicrophoneIsOn(state)
                    val speaker = audibleDJs.firstOrNull()
                    val meter = if (state.micEnabled) state.voiceLevels[state.uid] ?: 0f
                        else speaker?.let { state.voiceLevels[it.uid] }
                    if (liveCanQuickUnmute(state)) {
                        QuickUnmute(room, state, audibleDJs, quickUnmute)
                    } else if (meter != null) {
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LiveText(
                                stringResource(when {
                                    state.muted -> R.string.live_audio_muted
                                    state.voiceFailed -> R.string.live_couldnt_connect_to_live_voice
                                    micOn -> CorusStrings.corus_live_mic_is_on
                                    state.micEnabled || state.hostTalkStarting -> CorusStrings.live_connecting_audio
                                    else -> R.string.live_listening_live
                                }),
                                CorusFont.captionMedium,
                            )
                            LiveVoiceMeter(meter)
                        }
                    }
                }
                RoomStatus(state.peopleCount ?: (state.listenerCount + room.djs.size + 1),
                    state.showDJButton, room.pinnedMessageIds.size, {
                        show(RoomPanel.PINS)
                        vm.event("pins_opened", source = "room_header", roomId = room.id,
                            role = if (state.hosting) "host" else if (state.dj != null) "dj" else "listener")
                    },
                    { show(RoomPanel.LISTENERS) }, { show(RoomPanel.LINEUP) },
                    if (state.hosting || room.roomImageURL != null || room.roomDescription.isNotBlank()) ({ show(RoomPanel.INFO) }) else null,
                    format = room.takeIf { vm.shows.enabled(state.uid) && (it.talkShow || (it.featured && !it.isPrivate)) })
            }
            val chatRows = remember(state.messages, state.chatOutbox, state.djRequests, state.hosting, state.pendingLikeNotice, room.revision, room.chatEnabled) {
                state.chatRows
            }
            val chat: @Composable ColumnScope.() -> Unit = {
                val retryAt = state.myDJRequest.number("declinedAt").takeIf {
                    it > 0 && state.myDJRequest.text("status") == "declined"
                }?.plus(60_000)
                var coolingDown by remember(room.id, retryAt) {
                    mutableStateOf(retryAt != null && vm.serverTime() < retryAt)
                }
                LaunchedEffect(room.id, retryAt) {
                    if (retryAt != null) delay((retryAt - vm.serverTime()).coerceAtLeast(0))
                    coolingDown = false
                }
                val now = vm.serverTime()
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    Column(Modifier.fillMaxSize()) {
                        RoomChat(chatRows, state, vm, openDJSpots, visitProfile, { message, showEmojiPicker ->
                            if (hasMessageOptions(message)) {
                                focus.clearFocus()
                                keyboard?.hide()
                                showingChatEmojiPicker = showEmojiPicker
                                selectedMessageId = message.id
                            }
                        }, Modifier.weight(1f), inspectReaction = { message, emoji ->
                            hapticView.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                            focus.clearFocus()
                            keyboard?.hide()
                            reactionDetails = message.id to emoji
                        }, dismissKeyboardOnScroll = chatFocused && keyboardVisible,
                            openPhoto = { photoPreview = ChatPhotoPreview(it, inChat = true) })
                        if (!state.hosting && state.dj == null &&
                            state.invites.none { it.text("roomId") == room.id && it.number("expiresAt") > vm.serverTime() }
                        ) {
                            DJRequestStatus(state, room.chatEnabled && coolingDown) {
                                vm.requestAction("cancelDJRequest", mapOf("requestCreatedAt" to state.myDJRequest.number("createdAt")))
                            }
                        }
                        if (editingMessage != null && room.chatEnabled) {
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp))
                                    .background(CorusColors.CardBackground).padding(start = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                LiveText(stringResource(CorusStrings.messaging_thread_editing), CorusFont.caption,
                                    CorusColors.Secondary, Modifier.weight(1f))
                                IconButton(onClick = ::cancelEditingMessage, enabled = !savingMessageEdit, modifier = Modifier.size(44.dp)) {
                                    Icon(Icons.Default.Close, stringResource(CorusStrings.comments_cd_cancel_edit),
                                        tint = CorusColors.Secondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }
                    MentionSuggestionsList(
                        users = mentionSuggestions,
                        statusLabels = mentionLabels,
                        modifier = Modifier.align(Alignment.BottomCenter)
                            .fillMaxWidth().background(CorusColors.Background),
                        onSelect = { user ->
                            if (savingMessageEdit) return@MentionSuggestionsList
                            val caret = draft.selection.start
                            if (parseMentionQuery(draft.text, caret) != mentionPrefix) return@MentionSuggestionsList
                            val suffix = draft.text.drop(caret).takeWhile { liveMentionHandle.matches(it.toString()) }
                            val completed = applyMention(draft.copy(selection = TextRange(caret + suffix.length)), user.username)
                            if (completed.text.length > 500) return@MentionSuggestionsList
                            draft = completed
                            val code = mentionStatuses[user.id] ?: return@MentionSuggestionsList
                            if (composerState.shouldShowMentionReminder(user.id, code)) {
                                val label = mentionLabels.getValue(user.id)
                                val message = if (context.resources.configuration.locales[0].language == "en") {
                                    "@${user.username} is $code"
                                } else "@${user.username} · $label"
                                fm.corus.android.ui.components.ToastManager.show(message, durationMs = 3000)
                            }
                        },
                    )
                }
                if (canPickPhoto && editingMessage == null) {
                    photo?.let { attached ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            key(attached) {
                                LiveChatPhotoThumbnail("attachment", attached.data, attached.width.toDouble() / attached.height,
                                    load = { null }, open = { photoPreview = ChatPhotoPreview(it, inChat = false) }, attachment = true)
                            }
                            IconButton(onClick = {
                                photoPreparation?.cancel()
                                photo = null
                            }, modifier = Modifier.size(44.dp)) {
                                Box(Modifier.fillMaxSize().padding(start = 4.dp), contentAlignment = Alignment.CenterStart) {
                                    Icon(Icons.Default.Close, stringResource(CorusStrings.live_chat_photo_remove),
                                        tint = CorusColors.Text.copy(alpha = .64f), modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        if (state.uid?.let(vm::needsChatPhotoNotice) == true) {
                            LiveText(stringResource(CorusStrings.live_chat_photo_consent_message), CorusFont.caption,
                                CorusColors.Text.copy(alpha = .64f))
                        }
                    }
                    if (photoPickFailed) {
                        LiveText(stringResource(CorusStrings.live_chat_photo_failed), CorusFont.caption, CorusColors.Secondary)
                    }
                }
                ChatComposer(
                    draft, { draft = it.copy(text = it.text.take(500)) }, gif, { gif = null },
                    {
                        val editing = editingMessage
                        if (editing == null) {
                            val sentText = draft.text
                            val sentGif = gif
                            val sentPhoto = photo
                            vm.send(sentText, sentGif?.fullURL, sentGif?.liveAspectRatio, sentPhoto) {
                                if (editingMessage == null) {
                                    if (draft.text == sentText) draft = TextFieldValue()
                                } else if (draftBeforeEdit.text == sentText) {
                                    draftBeforeEdit = TextFieldValue()
                                }
                                if (gif == sentGif) gif = null
                                if (photo == sentPhoto) photo = null
                            }
                        } else if (!savingMessageEdit) {
                            val text = draft.text.trim()
                            savingMessageEdit = true
                            scope.launch {
                                try {
                                    if (vm.editMessage(room.id, editing.id, text)) finishEditingMessage()
                                } finally {
                                    savingMessageEdit = false
                                }
                            }
                        }
                    },
                    heart = { editing -> LiveComposerHeart(room, state, now, editing, vm::heart) },
                    focus = { chatFocused = it },
                    chatEnabled = room.chatEnabled,
                    composerFocus = composerFocus,
                    originalText = editingMessage?.text,
                    savingEdit = savingMessageEdit,
                    sending = loadingPhoto,
                    hasPhoto = canPickPhoto && photo != null,
                ) {
                    ChatActions(
                        room, state, vm, coolingDown,
                        keyboardVisible = keyboardVisible,
                        requestSong = { show(RoomPanel.REQUEST_SONG) },
                        pickGif = { show(RoomPanel.GIF) },
                        pickPhoto = if (canPickPhoto) {
                            {
                                focus.clearFocus()
                                keyboard?.hide()
                                if (!clubAccess) showPhotoPaywall = true
                                else if (!loadingPhoto) pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            }
                        } else null,
                    )
                }
            }
            if (canControl) {
                val latestChat = chatRows.lastOrNull {
                    it.author.uid !in ownBlockedAuthors && it.author.uid != state.uid && it.kind != "listenerLeft" && !it.isSongLikeNotice
                }
                var lastReadMessage by remember(room.id) { mutableStateOf<String?>(null) }
                LaunchedEffect(pager.currentPage, latestChat?.id) {
                    if (pager.currentPage == 1) lastReadMessage = latestChat?.id
                    else focus.clearFocus()
                }
                val unreadChat = latestChat?.takeIf { it.id != lastReadMessage }
                HorizontalPager(pager, Modifier.weight(1f), verticalAlignment = Alignment.Top) { page ->
                    Column(Modifier.fillMaxSize()) {
                        if (page == 1) chat()
                        else {
                            HostControls(
                                room, state, vm, micClick, withMicrophonePermission, { show(RoomPanel.QUEUE) },
                                { scope.launch { pager.animateScrollToPage(1) } },
                                unreadChat, Modifier.weight(1f),
                            )
                        }
                    }
                }
                if (!chatFocused) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 8.dp).height(6.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally),
                    ) {
                        repeat(2) { page ->
                            Box(Modifier.size(6.dp).clip(CircleShape)
                                .background(if (page == pager.currentPage) CorusColors.Text else CorusColors.Tertiary))
                        }
                    }
                }
            } else chat()
        }
        val hostControlsVisible = canControl && pager.currentPage == 0
        LiveHeartBurst(
            state.incomingHearts,
            Modifier.align(Alignment.BottomStart).navigationBarsPadding()
                .padding(start = if (hostControlsVisible) 16.dp else 36.dp, bottom = if (hostControlsVisible) 24.dp else 72.dp),
        )
    }

    when (panel) {
        RoomPanel.HISTORY -> {
            val historyListState = rememberLazyListState()
            if (!showingSongDetails && !state.minimized) LiveSheet(
                stringResource(CorusStrings.corus_live_recently_played), close,
                large = true, sheetToolbar = true, startsHalfExpanded = true,
                compactTitleSpacing = true,
            ) {
                val showDJCredit = room.setlist.playedTrackDJs().size > 1
                if (room.recent.isEmpty()) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Default.History, null, tint = CorusColors.Secondary, modifier = Modifier.size(36.dp))
                        LiveText(stringResource(CorusStrings.corus_live_no_songs_played_yet), CorusFont.songTitle)
                    }
                }
                LazyColumn(Modifier.weight(1f, fill = false), state = historyListState) {
                    items(room.recent, key = { it.playRevision to it.id }) { track ->
                        LiveHistoryTrackRow(
                            track = track,
                            onTrack = {
                                val route = track.song.withLiveDisplayArtwork().toSongDetailRoute()
                                val playRevision = track.playRevision.takeIf { it > 0 }
                                openSongDetails(route.copy(
                                    setlistRoomId = room.id.takeIf { playRevision != null },
                                    setlistPlayRevision = playRevision,
                                    initiallySaved = LiveViewModel.saveId(track) in state.savedIds,
                                ))
                            },
                            saveCount = room.savesFor(track.playRevision),
                            showDJCredit = showDJCredit,
                        )
                    }
                }
            }
        }
        RoomPanel.PINS -> PinnedCommentsSheet(room, state, vm, close, visitProfile) {
            close()
            photoPreview = ChatPhotoPreview(it, inChat = true)
        }
        RoomPanel.LISTENERS -> LiveListenersSheet(vm, room, state.listenerCount, state.uid, close, visitProfile, statusEnabled, status)
        RoomPanel.OPTIONS -> LiveSheet(stringResource(CorusStrings.corus_live_room_options), close) {
            Column(
                Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(
                    Modifier.fillMaxWidth()
                        .clickable(role = Role.Button) { panel = RoomPanel.INFO }
                        .heightIn(min = 56.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        LiveText(stringResource(R.string.live_room_info), CorusFont.username)
                        LiveText(stringResource(R.string.live_room_info_settings_detail), CorusFont.caption, CorusColors.Secondary, lines = 1)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
                        tint = CorusColors.Secondary, modifier = Modifier.size(20.dp))
                }
                HorizontalDivider(color = CorusColors.Divider)
                LiveText(stringResource(R.string.live_room_effects), CorusFont.username,
                    modifier = Modifier.semantics { heading() })
                RoomEffectSection(
                    title = stringResource(CorusStrings.style_picker_disco_effect),
                    effects = listOf(
                        "slow" to stringResource(CorusStrings.style_disco_slow_dance),
                        "disco" to stringResource(CorusStrings.style_disco_disco_ball),
                        "party" to stringResource(CorusStrings.style_disco_dance_party),
                    ),
                    selected = visibleEffect,
                    toggle = vm::toggleRoomEffect,
                )
                RoomEffectSection(
                    title = stringResource(R.string.live_room_weather),
                    effects = listOf(
                        "rain" to stringResource(CorusStrings.corus_live_rain),
                        "snow" to stringResource(CorusStrings.corus_live_snow),
                    ),
                    selected = visibleEffect,
                    toggle = vm::toggleRoomEffect,
                )
                val canSetRequestPermissions = state.hosting && room.collaborative &&
                    (state.pendingChatEnabled ?: room.chatEnabled)
                if (state.hosting) {
                    HorizontalDivider(Modifier.padding(top = 12.dp), color = CorusColors.Divider)
                }
                if (state.hosting) {
                    if (state.access?.privateRooms == true || room.isPrivate) {
                        val label = stringResource(R.string.live_private_room)
                        var savingPrivacy by remember(room.id) { mutableStateOf(false) }
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                LiveText(label, CorusFont.username)
                                LiveText(stringResource(R.string.live_private_room_description), CorusFont.caption, CorusColors.Secondary)
                            }
                            Switch(
                                checked = room.isPrivate,
                                enabled = !savingPrivacy,
                                modifier = Modifier.semantics { contentDescription = label },
                                onCheckedChange = { value ->
                                    savingPrivacy = true
                                    vm.setRoomPrivacy(room.id, value) { savingPrivacy = false }
                                },
                                colors = SwitchDefaults.colors(checkedTrackColor = CorusColors.Accent),
                            )
                        }
                    }
                    RoomSwitch(
                        stringResource(R.string.live_enable_chat),
                        state.pendingChatEnabled ?: room.chatEnabled,
                        interactive = state.pendingChatEnabled == null,
                        onChange = vm::setChatEnabled,
                    )
                }
                if (canSetRequestPermissions) {
                    RoomSwitch(stringResource(R.string.live_allow_dj_requests), room.allowDJRequests) {
                        vm.action("setRequestPermission", mapOf("type" to "dj", "allowed" to it))
                    }
                    RoomSwitch(stringResource(R.string.live_allow_song_requests), room.allowSongRequests) {
                        vm.action("setRequestPermission", mapOf("type" to "song", "allowed" to it))
                    }
                }
            }
        }
        RoomPanel.INFO -> LiveRoomInfoSheet(
            room.customTitle, room.roomDescription, room.title, state.hosting,
            onDismiss = close,
            imageURL = room.roomImageURL,
            onSave = { title, description -> vm.updateRoomInfo(room.id, title, description) },
            hostContent = if (state.hosting) null else ({
                if (originalHost != null) LiveRoomInfoHost(
                    originalHost, infoCreatorProfile,
                    label = stringResource(CorusStrings.live_original_host), showDivider = false,
                ) {
                    close()
                    visitProfile(originalHost.uid)
                }
                LiveRoomInfoHost(room.host, infoHostProfile,
                    label = stringResource(if (originalHost != null) CorusStrings.live_current_host else R.string.live_host),
                ) {
                    close()
                    visitProfile(room.host.uid)
                }
            }),
        )
        RoomPanel.PICK_DJS -> LivePersonPicker(
            emptyList(), vm, close, limit = openDJSpots,
            excluded = (room.djs + state.pendingDJs.filter { it.number("expiresAt") > vm.serverTime() })
                .map { it.text("uid") }.toSet() + room.host.uid,
        ) { people ->
            if (people.isNotEmpty() && people.size <= openDJSpots) vm.action("inviteDJs", mapOf("uids" to people.map { it.uid }))
            close()
        }
        RoomPanel.LINEUP -> LiveLineupSheet(
            room, state, vm, close, visitProfile,
            invite = ({ panel = RoomPanel.PICK_DJS }).takeIf { openDJSpots > 0 },
        )
        RoomPanel.QUEUE -> RoomQueueEditor(room, state, vm, close)
        RoomPanel.REQUEST_SONG -> if (canRequestSong) {
            val request = state.mySongRequest
            val track = request["track"].liveFields()?.let(LiveTrack::parse)
            if (track != null && request.text("status") == "pending") {
                LiveSheet(stringResource(R.string.live_song_request_sent), close) {
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LiveText(track.song.name, CorusFont.bodyMedium)
                        LiveText(track.song.artistName, CorusFont.caption, CorusColors.Secondary)
                        TextButton(
                            enabled = !state.requestBusy,
                            onClick = {
                                vm.requestAction("cancelSongRequest", mapOf("requestMessageId" to request.text("chatMessageId")))
                            },
                        ) {
                            LiveText(stringResource(R.string.live_cancel_song_request), color = CorusColors.Error)
                        }
                    }
                }
            } else {
                LiveSongPicker(stringResource(R.string.live_request_song), vm, close, canAdd = !state.requestBusy,
                    checkSpotifyLocally = false, prepareBeforeChoosing = false) {
                    vm.requestSong(it)
                    close()
                }
            }
        }
        RoomPanel.GIF -> if (room.chatEnabled) LiveGifPicker(vm, close) { url ->
            photoPreparation?.cancel()
            photo = null
            gif = url
            close()
        }
        RoomPanel.STATUS -> if (canSetStatus) {
            LiveSheet(statusTitle, close, showCloseButton = true) {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    listenerStatusLabels.forEach { (value, label) ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                close()
                                if (value != status && vm.listenerStatusEnabled) {
                                    vm.action("setListenerStatus", mapOf("listenerStatus" to value)) {
                                        if (vm.listenerStatusEnabled) android.widget.Toast.makeText(
                                            context, context.getString(R.string.live_status_confirmation, context.getString(label)),
                                            android.widget.Toast.LENGTH_SHORT,
                                        ).show()
                                    }
                                }
                            }.heightIn(min = 48.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            LiveText(stringResource(label), modifier = Modifier.weight(1f))
                            if (value == status) Icon(Icons.Default.Check, null, tint = CorusColors.Accent)
                        }
                    }
                    if (status != null) {
                        LiveText(stringResource(R.string.live_status_clear), color = CorusColors.Accent,
                            modifier = Modifier.fillMaxWidth().clickable {
                                close()
                                if (vm.listenerStatusEnabled) vm.action("setListenerStatus", mapOf("listenerStatus" to null))
                            }.padding(vertical = 16.dp))
                    }
                }
            }
        }
        RoomPanel.REPORT -> LiveReportSheet(close) { reason, details ->
            vm.action("reportRoom", mapOf("reason" to reason, "details" to details)) { close() }
        }
        RoomPanel.END -> LiveHostExitSheet(room, vm, LiveHostExitIntent.STAY, close,
            onStepDown = { uid -> vm.transferHostForExit(room.id, uid); close() },
            onEnd = { vm.endHostRoomForExit(room.id); close() },
        )
        null -> Unit
    }
    val hostOffer = state.membership["hostHandoff"].liveFields()
    if (!state.hosting && hostOffer != null && hostOffer.text("hostId") == room.host.uid) {
        val offerId = hostOffer.text("id")
        val expiresAt = hostOffer.number("expiresAt")
        key(room.id, offerId, expiresAt) {
            var dismissed by remember { mutableStateOf(false) }
            if (offerId.isNotBlank() && !dismissed && expiresAt > vm.serverTime()) {
                LaunchedEffect(Unit) {
                    while (true) {
                        val remaining = expiresAt - vm.serverTime()
                        if (remaining <= 0) break
                        delay(remaining)
                    }
                    dismissed = true
                }

                val respond: (Boolean) -> Unit = { accepting ->
                    val active = expiresAt > vm.serverTime()
                    if (!accepting || !active) dismissed = true
                    if (active) {
                        vm.action(if (accepting) "acceptHost" else "declineHost", mapOf("offerId" to offerId))
                    }
                }
                val decline = { respond(false) }
                LiveSheet(stringResource(R.string.live_take_over_as_host), decline) {
                    LiveText(stringResource(R.string.live_handoff_invite, "@${room.host.username}"))
                    LivePrimary(stringResource(R.string.live_request_accept)) { respond(true) }
                    TextButton(onClick = decline, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                        LiveText(stringResource(R.string.live_decline_talk_request), color = CorusColors.Secondary)
                    }
                }
            }
        }
    }
    selectedMessage?.let { message ->
        val dismissOptions = { selectedMessageId = null }
        val isMine = message.author.uid == state.uid
        val pickingEmoji = showingChatEmojiPicker && message.supportsReactions && room.chatEnabled
        LiveSheet(
            title = if (message.supportsReactions) null else stringResource(R.string.live_message_options),
            close = dismissOptions,
            large = pickingEmoji,
            startsHalfExpanded = pickingEmoji,
            horizontalContentPadding = if (message.supportsReactions && !pickingEmoji) 4.dp else 20.dp,
        ) {
            if (pickingEmoji) {
                val selected = state.reactionEmojis(message).filterTo(mutableSetOf()) { emoji ->
                    val uid = state.uid
                    uid != null && uid in state.reactionUsers(message, emoji)
                }
                val pending = state.pendingChatReactions.keys.filter { it.first == message.id }.mapTo(mutableSetOf()) { it.second }
                LiveEmojiPicker(selected, pending) { emoji ->
                    reactToChatMessage(vm, hapticView, message.id, emoji)
                    dismissOptions()
                }
            } else Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (message.supportsReactions && room.chatEnabled) {
                    BoxWithConstraints(
                        Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        val spacing = ((maxWidth - 44.dp * (REACTION_EMOJIS.size + 1)) / REACTION_EMOJIS.size)
                            .coerceIn(0.dp, 4.dp)
                        Row(
                            Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(spacing),
                        ) {
                            REACTION_EMOJIS.forEach { emoji ->
                                ChatReactionButton(message, emoji, state, showsCount = false) {
                                    reactToChatMessage(vm, hapticView, message.id, emoji)
                                    dismissOptions()
                                }
                            }
                            IconButton(
                                onClick = { showingChatEmojiPicker = true },
                                modifier = Modifier.size(44.dp),
                            ) {
                                Box(
                                    Modifier.size(38.dp).background(CorusColors.Secondary.copy(alpha = .08f), CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Outlined.AddReaction, stringResource(R.string.notifications_row_reactions),
                                        tint = CorusColors.Secondary, modifier = Modifier.size(21.dp))
                                }
                            }
                        }
                    }
                }
                Column(
                    Modifier.padding(horizontal = if (message.supportsReactions) 16.dp else 0.dp),
                ) {
                    if (state.hosting && message.kind.isEmpty() && !message.isPrivateDJRequest &&
                        !state.chatOutbox.isUnconfirmed(message.id)) {
                        val pinned = message.id in room.pinnedMessageIds
                        LiveChatAction(stringResource(if (pinned) CorusStrings.live_unpin_comment else CorusStrings.live_pin_comment),
                            Icons.Default.PushPin) {
                            dismissOptions()
                            vm.changePin(message.id, !pinned, "chat_menu")
                        }
                    }
                    if (isMine && message.kind.isEmpty() && message.text.isNotBlank() &&
                        room.chatEnabled && !savingMessageEdit) {
                        LiveChatAction(stringResource(CorusStrings.live_edit_message), Icons.Outlined.Edit) {
                            if (editingMessage == null) draftBeforeEdit = draft
                            editingMessage = message
                            draft = TextFieldValue(message.text, TextRange(message.text.length))
                            focusAfterMessageOptions = true
                            dismissOptions()
                        }
                    }
                    val canReply = room.chatEnabled && !isMine && editingMessage == null
                    if (canReply) {
                        LiveChatAction(stringResource(R.string.comments_reply), Icons.AutoMirrored.Outlined.Reply) {
                            draft = liveChatReplyDraft(draft, message.author.username)
                            focusAfterMessageOptions = true
                            dismissOptions()
                        }
                    }
                    if (message.text.isNotBlank()) {
                        LiveChatAction(stringResource(R.string.live_copy_text), Icons.Outlined.ContentCopy) {
                            clipboard.setText(AnnotatedString(message.text))
                            dismissOptions()
                        }
                    }
                    if ((message.text.isNotBlank() || canReply) && (!isMine || message.kind.isEmpty())) {
                        HorizontalDivider(Modifier.padding(vertical = 3.dp), thickness = Dp.Hairline,
                            color = CorusColors.Text.copy(alpha = .12f))
                    }
                    if (isMine && message.kind.isEmpty()) {
                        LiveChatAction(stringResource(R.string.live_delete_message), Icons.Outlined.Delete, destructive = true) {
                            messageToDelete = message.id
                            dismissOptions()
                        }
                    }
                    if (state.hosting && !isMine) {
                        LiveChatAction(stringResource(R.string.live_delete_message), Icons.Outlined.Delete, destructive = true) {
                            vm.action("removeMessage", mapOf("messageId" to message.id))
                            dismissOptions()
                        }
                        LiveChatAction(stringResource(R.string.live_kick_user_from_room), Icons.Outlined.PersonRemove, destructive = true) {
                            vm.action("removeListener", mapOf("messageId" to message.id))
                            dismissOptions()
                        }
                    }
                    if (!isMine && (!state.hosting || message.photo)) {
                        LiveChatAction(stringResource(CorusStrings.corus_live_report_message), Icons.Outlined.Flag, destructive = true) {
                            vm.action("report", mapOf("messageId" to message.id))
                            dismissOptions()
                        }
                    }
                }
            }
        }
    }
    messageToDelete?.let { messageId ->
        AlertDialog(
            onDismissRequest = { messageToDelete = null },
            title = { Text(stringResource(CorusStrings.live_confirm_delete_message)) },
            text = { Text(stringResource(CorusStrings.live_delete_message_confirmation_body)) },
            confirmButton = {
                TextButton(onClick = {
                    messageToDelete = null
                    vm.action("deleteOwnMessage", mapOf("messageId" to messageId))
                }) { Text(stringResource(R.string.comments_menu_delete), color = CorusColors.Error) }
            },
            dismissButton = {
                TextButton(onClick = { messageToDelete = null }) { Text(stringResource(R.string.common_cancel)) }
            },
        )
    }
    reactionDetails?.let { (messageId, emoji) ->
        val message = state.chatRows.firstOrNull { it.id == messageId }
        val groups = message?.let { row ->
            orderedChatReactionEmojis(state, row).associateWith { state.reactionUsers(row, it).distinct() }
        }.orEmpty()
        if (groups.isEmpty()) {
            LaunchedEffect(messageId) { reactionDetails = null }
        } else {
            LiveChatReactionDetails(
                groups, emoji, vm::chatReactionPeople,
                knownPeople = vm.cachedChatReactionPeople(groups.values.flatten()),
                onProfile = openProfile,
            ) { reactionDetails = null }
        }
    }
    if (panel == null && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && state.spotifySongRequestWarningRoomID == room.id) {
        state.spotifySongRequestWarning?.takeIf {
            state.mySongRequest.text("status") == "pending" &&
                state.mySongRequest["track"].liveFields()?.let(LiveTrack::parse)?.id == it.id
        }?.let { warning ->
            LiveSpotifyWarningSheet(
                track = warning,
                close = vm::dismissSongRequestSpotifyWarning,
                keepTitle = stringResource(CorusStrings.live_keep_request),
                removeTitle = stringResource(R.string.live_cancel_song_request),
                removalEnabled = !state.requestBusy,
                onRemove = {
                    vm.requestAction("cancelSongRequest", mapOf(
                        "requestMessageId" to state.mySongRequest.text("chatMessageId"),
                        "requestCreatedAt" to state.mySongRequest.number("createdAt"),
                    ))
                },
            )
        }
    }
    if (panel == null && lifecycle.isAtLeast(Lifecycle.State.RESUMED) && state.spotifyQueueWarningRoomID == room.id) {
        state.spotifyQueueWarnings.firstOrNull()?.let { warning ->
            LiveSpotifyWarningSheet(
                track = warning,
                close = { vm.answerSpotifyQueueWarning(remove = false) },
                onRemove = { vm.answerSpotifyQueueWarning(remove = true) },
            )
        }
    }
    HostUnavailableSongChoice(
        state = state,
        showRequest = lifecycle.isAtLeast(Lifecycle.State.RESUMED) && panel == null &&
            selectedMessage == null && reactionDetails == null && !showingSongDetails,
        onSkip = vm::skip,
    )
    HostTalkRequest(
        room = room,
        vm = vm,
        showRequest = state.unavailableHostSongRevision == null && state.hosting && !state.minimized && lifecycle.isAtLeast(Lifecycle.State.RESUMED) &&
            panel == null && selectedMessage == null && reactionDetails == null && !showingSongDetails,
        onApproved = { if (!state.micEnabled) micClick() },
    )
}

@Composable
internal fun HostUnavailableSongChoice(state: LiveUiState, showRequest: Boolean, onSkip: (String, Long) -> Unit) {
    val room = state.room ?: return
    var dismissed by remember(room.id) { mutableStateOf(emptySet<Long>()) }
    val revision = state.unavailableHostSongRevision
    if (!showRequest || revision == null || revision in dismissed) return
    fun dismiss() { dismissed = dismissed + revision }
    LiveSpotifyWarningSheet(
        track = room.current ?: return,
        close = ::dismiss,
        keepTitle = stringResource(CorusStrings.live_continue_anyway),
        removeTitle = stringResource(CorusStrings.corus_live_skip_song),
        removalIsDestructive = false,
        removalEnabled = state.canSkipTrack(room),
        emphasizeRemoval = true,
        message = stringResource(CorusStrings.live_apple_music_listeners_may_hear),
        onKeep = ::dismiss,
        onRemove = { dismiss(); onSkip(room.id, revision) },
    )
}

@Composable
private fun HostTalkRequest(
    room: LiveRoom,
    vm: LiveViewModel,
    showRequest: Boolean,
    onApproved: () -> Unit,
) {
    var handledRequests by remember(room.id) { mutableStateOf(emptySet<String>()) }
    var resolving by remember(room.id) { mutableStateOf(false) }
    val latestRequests by rememberUpdatedState(room.talkRequests)
    if (!showRequest || room.voiceMode == "talk" || room.status == "ended") return
    val request = room.talkRequests
        .filter { request ->
            val id = request.text("id")
            id.isNotBlank() && id !in handledRequests && room.djs.any { it.text("uid") == request.text("uid") }
        }
        .minByOrNull { it.number("createdAt") } ?: return
    val dj = LivePerson.parse(room.djs.first { it.text("uid") == request.text("uid") })
    val handle = "@${dj.username.trimStart('@')}"

    fun resolve(approve: Boolean) {
        if (resolving) return
        resolving = true
        val requestId = request.text("id")
        vm.resolveTalkRequest(
            requestId,
            approve,
            onResolved = { approved ->
                if (approved) {
                    handledRequests = handledRequests + latestRequests.map { it.text("id") }
                    onApproved()
                } else {
                    handledRequests = handledRequests + requestId
                }
            },
            onFinished = { resolving = false },
        )
    }

    LiveSheet(
        title = stringResource(R.string.live_talk_request),
        close = { resolve(false) },
        dismissEnabled = false,
    ) {
        LiveAvatar(dj, 48.dp, modifier = Modifier.align(Alignment.CenterHorizontally))
        val message = stringResource(R.string.live_talk_request_message, handle)
        Text(
            buildAnnotatedString {
                append(message)
                val handleStart = message.indexOf(handle)
                if (handleStart >= 0) {
                    addStyle(SpanStyle(fontWeight = FontWeight.ExtraBold), handleStart, handleStart + handle.length)
                }
            },
            modifier = Modifier.fillMaxWidth(),
            style = CorusFont.body,
            color = CorusColors.Text,
            textAlign = TextAlign.Center,
        )
        LivePrimary(stringResource(R.string.live_switch_to_talk), enabled = !resolving && room.pendingSkip == null) {
            resolve(true)
        }
        TextButton(
            onClick = { resolve(false) },
            enabled = !resolving,
            modifier = Modifier.align(Alignment.CenterHorizontally),
        ) {
            LiveText(stringResource(R.string.live_decline_talk_request), color = CorusColors.Secondary)
        }
    }
}

@Composable
private fun RoomEffectSection(
    title: String,
    effects: List<Pair<String, String>>,
    selected: String,
    toggle: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        LiveText(title, CorusFont.captionMedium, CorusColors.Secondary,
            modifier = Modifier.semantics { heading() })
        effects.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { (id, label) ->
                    val active = selected == id
                    Row(
                        Modifier.weight(1f).clip(CircleShape)
                            .background(if (active) CorusColors.Accent else CorusColors.SheetControlBackground)
                            .selectable(active, role = Role.Button, onClick = { toggle(id) })
                            .heightIn(min = 44.dp).padding(horizontal = 8.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(label, style = CorusFont.captionMedium, textAlign = TextAlign.Center,
                            color = if (active) Color.White else CorusColors.Text)
                        if (active) Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(13.dp))
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
internal fun LiveHistoryTrackRow(
    track: LiveTrack,
    onTrack: () -> Unit,
    saveCount: Int,
    showDJCredit: Boolean,
) {
    LiveTrackRow(
        track = track,
        onTrack = onTrack,
        showLikes = true,
        saveCount = saveCount,
        showDJCredit = showDJCredit,
    )
}

@Composable
private fun RoomIconButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    LiveIconButton(icon, label, onClick, tint = CorusColors.Text, touchSize = 48.dp, glyphSize = 20.dp)
}

@Composable
private fun RoomExitButton(label: String, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 44.dp).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Box(
            Modifier.heightIn(min = 34.dp).background(LiveRed.copy(alpha = .1f), RoundedCornerShape(8.dp))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            LiveText(label, CorusFont.captionMedium, LiveRed, lines = 1)
        }
    }
}

@Composable
internal fun RoomLineup(
    room: LiveRoom,
    voiceLevels: Map<String, Float>,
    unmutedMicrophoneIDs: Set<String>,
    openProfile: (String) -> Unit,
) {
    val hasFourDJs = room.djs.size >= LIVE_MAX_GUEST_DJS
    val playingDJUid = room.playingDJUid
    val nextDJUid = room.nextDJUid
    Row(
        Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(if (hasFourDJs) 8.dp else 16.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.Top,
    ) {
        val slot = if (hasFourDJs) Modifier.weight(1f) else Modifier.widthIn(max = 100.dp)
        (listOf(room.host) + room.djs.map(LivePerson::parse)).forEach { person ->
            val isHost = person.uid == room.host.uid
            val talking = room.voiceMode == "talk"
            val playing = playingDJUid == person.uid
            val showLiveBadge = playing || (isHost && !talking && room.djs.isEmpty())
            val showNextBadge = !showLiveBadge && nextDJUid == person.uid
            val micUnmuted = talking && person.uid in unmutedMicrophoneIDs
            Column(
                slot.clickable { openProfile(person.uid) },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
                    DJPlaybackWaves(playing, Modifier.matchParentSize())
                    LiveAvatar(
                        person, 48.dp,
                        ring = talking || showLiveBadge || showNextBadge,
                        ringWidth = LiveAvatarRingStyle.RegularWidth,
                        ringColor = if (showLiveBadge || micUnmuted) CorusColors.Accent else CorusColors.Secondary.copy(alpha = .55f),
                    )
                    if (showLiveBadge || showNextBadge) {
                        LiveText(
                            if (showLiveBadge) stringResource(CorusStrings.corus_live_live).uppercase() else stringResource(R.string.live_next_up).uppercase(),
                            CorusFont.captionMedium.copy(fontWeight = FontWeight.Black, fontSize = 10.sp, letterSpacing = .3.sp),
                            Color.White,
                            Modifier.align(Alignment.BottomCenter).offset(y = 4.dp)
                                .wrapContentWidth(unbounded = true).widthIn(max = 58.dp)
                                .background(if (showLiveBadge) Color(0xFF4774CA) else Color(0xFF60626A), CircleShape)
                                .border(1.dp, CorusColors.Background, CircleShape)
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                            lines = 1,
                        )
                    }
                }
                LiveText(person.username.trim('@'), CorusFont.username, lines = 1)
                if (talking) LiveVoiceMeter(voiceLevels[person.uid] ?: 0f)
            }
        }
    }
}

@Composable
private fun DJPlaybackWaves(playing: Boolean, modifier: Modifier) {
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val reduceMotion = rememberCoroutineScope().coroutineContext[MotionDurationScale]?.scaleFactor == 0f
    val accent = CorusColors.Accent
    val fadeDuration = if (reduceMotion) 0 else 250
    AnimatedVisibility(
        visible = playing,
        modifier = modifier,
        enter = fadeIn(tween(fadeDuration)),
        exit = fadeOut(tween(fadeDuration)),
    ) {
        if (reduceMotion || !lifecycle.isAtLeast(Lifecycle.State.RESUMED)) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(accent.copy(alpha = .65f), radius = size.minDimension / 2 + 2.25.dp.toPx(),
                    style = Stroke(1.5.dp.toPx()))
            }
        } else {
            val phase by rememberInfiniteTransition(label = "DJ playback waves").animateFloat(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(1_800, easing = LinearEasing)),
                label = "Wave phase",
            )
            Canvas(Modifier.fillMaxSize()) {
                val stroke = 1.5.dp.toPx()
                repeat(2) { index ->
                    val wavePhase = (phase + index * .5f) % 1f
                    val fade = sin(PI * wavePhase).toFloat()
                    val scale = 1.03f + wavePhase * .32f
                    drawCircle(
                        color = accent.copy(alpha = .58f * fade * fade),
                        radius = (size.minDimension - stroke) / 2 * scale,
                        style = Stroke(stroke * scale),
                    )
                }
            }
        }
    }
}

@Composable
private fun RoomWelcomeMessageCard(room: LiveRoom, progress: Float?) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .background(CorusColors.CardBackground).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            LiveAvatar(room.host, 38.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LiveText(stringResource(CorusStrings.corus_live_welcome_message), CorusFont.caption, CorusColors.Secondary)
                val handle = room.hostHandle
                val message = if (handle == null) stringResource(R.string.live_welcome_message_from_host)
                    else stringResource(R.string.live_welcome_message_from_user, handle)
                LiveText(message, CorusFont.username)
            }
        }
        if (progress == null) {
            CircularProgressIndicator(Modifier.size(18.dp), color = CorusColors.Accent, strokeWidth = 2.dp)
        } else {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(4.dp),
                color = CorusColors.Accent,
                trackColor = CorusColors.Secondary.copy(alpha = .25f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
        }
    }
}

@Composable
internal fun LiveMicrophoneScreenAwake(room: LiveRoom, state: LiveUiState) {
    val view = LocalView.current
    if (liveKeepScreenAwake(room.voiceMode, state)) {
        LifecycleResumeEffect(view, room.id) {
            val previous = view.keepScreenOn
            view.keepScreenOn = true
            onPauseOrDispose { view.keepScreenOn = previous }
        }
    }
}

private fun liveMicrophoneIsOn(state: LiveUiState): Boolean =
    (state.hosting || state.dj != null) && state.micEnabled && state.voiceConnected &&
        !state.muted && !state.voiceFailed && state.uid in state.unmutedMicrophoneIDs

private fun liveKeepScreenAwake(mode: String?, state: LiveUiState): Boolean =
    mode == "talk" && !state.voiceReconnecting && liveMicrophoneIsOn(state)

private fun liveCanQuickUnmute(state: LiveUiState): Boolean =
    (state.hosting || state.dj != null) && !state.micEnabled && state.voiceConnected &&
        !state.muted && !state.voiceFailed && !state.voiceReconnecting && !state.hostTalkStarting && !state.resumingHostMusic

private fun liveAudibleDJs(room: LiveRoom, state: LiveUiState): List<LivePerson> {
    if (state.muted || room.voiceMode != "talk") return emptyList()
    return (listOf(room.host) + room.djs.map(LivePerson::parse)).filter {
        it.uid != state.uid && it.uid !in state.mutedRemoteMicrophoneIDs && (state.voiceLevels[it.uid] ?: 0f) > 0f
    }
}

internal fun liveMutedHostHandle(room: LiveRoom, state: LiveUiState): String? =
    room.djHandle(room.host.uid).takeIf {
        room.voiceMode == "talk" && !state.hosting && state.dj == null && state.voiceConnected &&
            room.host.uid in state.mutedRemoteMicrophoneIDs
    }

private fun liveTalkIsConnecting(state: LiveUiState): Boolean {
    if (state.muted || state.voiceFailed || liveMicrophoneIsOn(state)) return false
    val canUseMic = state.hosting || state.dj != null
    return (canUseMic && (state.micEnabled || state.hostTalkStarting)) ||
        state.voiceReconnecting || (!state.voiceConnected && !state.hasReceivedRemoteMicrophone) ||
        (!canUseMic && state.waitingForRemoteMicrophone)
}

internal data class LiveTalkStatus(val label: String, val mutedIcon: Boolean = false)

@Composable
internal fun liveTalkStatus(room: LiveRoom, state: LiveUiState, audibleDJs: List<LivePerson> = liveAudibleDJs(room, state)): LiveTalkStatus {
    val canUseMic = state.hosting || state.dj != null
    // micEnabled is the requested state; LiveKit confirms publication separately.
    val micOn = liveMicrophoneIsOn(state)
    val micMuted = canUseMic && !state.micEnabled
    // Open mics keep the label steady through pauses and changes in who's speaking.
    val openMicDJs = (listOf(room.host) + room.djs.map(LivePerson::parse)).distinctBy { it.uid }.filter {
        state.voiceConnected && !state.muted && it.uid != state.uid &&
            it.uid in state.unmutedMicrophoneIDs && it.uid !in state.mutedRemoteMicrophoneIDs
    }
    val speakers = openMicDJs.ifEmpty { audibleDJs }
    val mutedHostHandle = liveMutedHostHandle(room, state)
    val speakerHandle = (speakers.singleOrNull()?.uid
        ?: state.lastTalkSpeakerUid?.takeIf { state.holdingTalkPresentation })
        ?.takeUnless { it == state.uid || it in state.mutedRemoteMicrophoneIDs }?.let(room::djHandle)
    return when {
        state.muted -> LiveTalkStatus(stringResource(R.string.live_audio_muted), mutedIcon = true)
        state.voiceFailed -> LiveTalkStatus(stringResource(R.string.live_couldnt_connect_to_live_voice))
        micOn -> LiveTalkStatus(stringResource(CorusStrings.corus_live_mic_is_on))
        liveTalkIsConnecting(state) -> LiveTalkStatus(stringResource(CorusStrings.live_connecting_audio))
        speakers.size > 1 -> LiveTalkStatus(stringResource(R.string.live_djs_talking))
        speakerHandle != null -> LiveTalkStatus(stringResource(R.string.live_dj_is_talking, speakerHandle))
        mutedHostHandle != null -> LiveTalkStatus(stringResource(CorusStrings.live_host_is_muted, mutedHostHandle), mutedIcon = true)
        micMuted -> LiveTalkStatus(stringResource(R.string.live_mic_is_muted), mutedIcon = true)
        else -> LiveTalkStatus("")
    }
}

@Composable
private fun QuickUnmute(
    room: LiveRoom, state: LiveUiState, audibleDJs: List<LivePerson>, unmute: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        val status = liveTalkStatus(room, state, audibleDJs)
        Icon(if (status.mutedIcon) Icons.Default.MicOff else Icons.Default.Mic, null, tint = CorusColors.Accent)
        LiveText(status.label,
            CorusFont.captionMedium, modifier = Modifier.weight(1f))
        Box(
            Modifier.heightIn(min = 48.dp).clickable(role = Role.Button, onClick = unmute),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier.heightIn(min = 34.dp)
                    .background(CorusColors.Accent.copy(alpha = .12f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiveText(stringResource(CorusStrings.common_unmute), CorusFont.button, CorusColors.Accent, lines = 1)
            }
        }
    }
}

@Composable
private fun RoomPlayerCard(
    room: LiveRoom, state: LiveUiState, vm: LiveViewModel, audibleDJs: List<LivePerson>,
    song: (LiveTrack) -> Unit, history: () -> Unit,
) {
    val context = LocalContext.current
    val hostWaitStartsAt = room.hostWaitStartsAt
    var reachedHostWait by remember(room.id, hostWaitStartsAt) {
        mutableStateOf(hostWaitStartsAt != null && vm.serverTime() >= hostWaitStartsAt)
    }
    LaunchedEffect(room.id, hostWaitStartsAt) {
        if (hostWaitStartsAt != null) {
            delay((hostWaitStartsAt - vm.serverTime()).coerceAtLeast(0))
            reachedHostWait = true
        }
    }
    val resumingMusic = state.resumingHostMusic
    val track = if (resumingMusic) room.musicReturnTrack else room.current
    val showingTalk = room.voiceMode == "talk" && room.pendingSkip == null && !resumingMusic
    val songUnavailable = state.isSpotifySongUnavailable
    val hasMutedHost = liveMutedHostHandle(room, state) != null
    val waitingForHost = reachedHostWait && !(showingTalk && hasMutedHost)
    val configRevision by vm.configRevision.collectAsState()
    val trackProgressEnabled = remember(vm, configRevision) { vm.trackProgressEnabled }
    val showsTrackProgress = trackProgressEnabled && !waitingForHost && !showingTalk &&
        (room.status == "playing" || resumingMusic || room.pendingSkip != null)
    if (!state.hosting && !waitingForHost && !showingTalk && track != null && room.status != "waiting" &&
        !songUnavailable && (state.connectingProvider != null || (!state.audioReady && state.audioError != null))
    ) {
        RoomConnectMusicCard(state, vm)
        return
    }
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(CorusColors.CardBackground).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when {
                waitingForHost -> RoomWaitingTrack(room, vm, waitingForHost = true, countdown = false)
                showingTalk -> {
                    Row(Modifier.heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        val status = liveTalkStatus(room, state, audibleDJs)
                        Icon(if (status.mutedIcon) Icons.Default.MicOff else Icons.Default.Mic, null, tint = CorusColors.Accent)
                        LiveText(
                            status.label,
                            CorusFont.songTitle, modifier = Modifier.weight(1f),
                        )
                        if (liveTalkIsConnecting(state)) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp).clearAndSetSemantics {},
                                color = CorusColors.Accent,
                                strokeWidth = 2.dp,
                            )
                        }
                    }
                }
                track == null || (room.status == "waiting" && !resumingMusic) -> {
                    Column(
                        Modifier.heightIn(min = if (showsTrackProgress) 66.dp else 0.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                    ) {
                        if (resumingMusic) LiveText(stringResource(CorusStrings.live_resuming_music), CorusFont.caption, CorusColors.Secondary)
                        RoomWaitingTrack(room, vm, waitingForHost = false, countdown = state.hosting && !resumingMusic)
                    }
                }
                else -> {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            Modifier.weight(1f).clickable { song(track) },
                            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            LiveArtwork(track.song.albumArtURL, 66.dp, neutralPlaceholder = true)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                when {
                                    resumingMusic -> LiveText(stringResource(CorusStrings.live_resuming_music), CorusFont.caption, CorusColors.Secondary, lines = 1)
                                    room.pendingSkip != null -> LiveText(stringResource(R.string.live_switching_songs), CorusFont.caption, CorusColors.Secondary, lines = 1)
                                    songUnavailable -> LiveText(stringResource(CorusStrings.live_not_available_on_spotify), CorusFont.caption, CorusColors.Secondary, lines = 1)
                                    !state.hosting && !state.audioReady -> LiveText(stringResource(CorusStrings.corus_live_tuning_in), CorusFont.caption, CorusColors.Secondary, lines = 1)
                                    else -> LiveNowPlayingCredit(track, room.revision,
                                        showSpotify = room.status == "playing" && !track.playsFromSource &&
                                            state.playbackProvider == MusicService.SPOTIFY && (state.hosting || state.audioReady))
                                }
                                MarqueeText(track.song.name, CorusFont.songTitle, CorusColors.Text, pointsPerSecond = 21f)
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    LiveTrackArtist(track.song.artistName, Modifier.weight(1f, fill = false))
                                    if (!resumingMusic && room.likes > 0) {
                                        LiveText("·", CorusFont.caption, CorusColors.Secondary)
                                        Icon(Icons.Default.Favorite, null, tint = CorusColors.Secondary, modifier = Modifier.size(12.dp))
                                        LiveText(room.likes.toString(), CorusFont.caption, CorusColors.Secondary)
                                    }
                                    if (!resumingMusic && room.saves > 0) {
                                        if (room.likes == 0L) LiveText("·", CorusFont.caption, CorusColors.Secondary)
                                        Icon(Icons.Default.Bookmark, stringResource(CorusStrings.live_song_save_count, room.saves.toString()), tint = CorusColors.Secondary, modifier = Modifier.size(12.dp))
                                        LiveText(room.saves.toString(), CorusFont.caption, CorusColors.Secondary)
                                    }
                                }
                            }
                        }
                        if (!resumingMusic && state.access?.saves == true) {
                            val saveId = LiveViewModel.saveId(track)
                            val saved = saveId in state.savedIds
                            LiveIconButton(
                                if (saved) Icons.Default.Bookmark else Icons.Outlined.BookmarkBorder,
                                stringResource(if (saved) R.string.live_save_unsave else R.string.live_save_song),
                                { vm.save(track) },
                                tint = CorusColors.Text,
                                enabled = saveId !in state.pendingSaveIds,
                                glyphSize = 20.dp,
                            )
                        }
                    }
                }
            }
            if (showsTrackProgress) {
                RoomTrackProgress(room, transitioning = resumingMusic || room.pendingSkip != null, vm = vm)
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).heightIn(min = 44.dp).clickable(onClick = history),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp),
            ) {
                Icon(Icons.Default.History, null, tint = CorusColors.Secondary, modifier = Modifier.size(14.dp))
                LiveText(stringResource(CorusStrings.corus_live_recently_played), CorusFont.captionMedium, CorusColors.Secondary)
            }
            LiveIconButton(
                Icons.Default.SpeakerGroup, stringResource(CorusStrings.corus_live_audio_output),
                { showLiveAudioOutput(context) }, tint = CorusColors.Secondary, touchSize = 44.dp, glyphSize = 18.dp,
            )
            if (track != null && !waitingForHost) LiveIconButton(
                if (state.muted) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                if (state.muted) stringResource(CorusStrings.corus_live_unmute_audio) else stringResource(CorusStrings.corus_live_mute_audio), vm::toggleMute,
                tint = CorusColors.Secondary, touchSize = 44.dp, glyphSize = 18.dp,
            )
        }
        state.audioError?.let { LiveText(it, CorusFont.caption, CorusColors.Secondary) }
    }
}

@Composable
private fun RoomTrackProgress(room: LiveRoom, transitioning: Boolean, vm: LiveViewModel) {
    val now by produceState(vm.serverTime(), room.id, room.revision) {
        while (isActive) {
            value = vm.serverTime()
            delay(1_000)
        }
    }
    val track = if (transitioning) null else room.miniPlayerTrack(now)
    val durationMs = (track?.duration ?: 0).coerceAtLeast(0)
    val start = room.startedAt.takeIf { it > 0 } ?: now
    val position = (room.pausedAt ?: now) - start
    val elapsedMs = position.coerceIn(0L, durationMs.toLong())
    val elapsedSeconds = elapsedMs / 1_000L
    val totalSeconds = durationMs / 1_000
    val fraction = if (durationMs > 0) elapsedMs.toFloat() / durationMs else 0f
    val locale = LocalConfiguration.current.locales[0]
    val elapsed = String.format(locale, "%d:%02d", elapsedSeconds / 60, elapsedSeconds % 60)
    val total = String.format(locale, "%d:%02d", totalSeconds / 60, totalSeconds % 60)
    val timeStyle = TextStyle(fontSize = 11.sp, fontFeatureSettings = "tnum")
    Row(
        // Give the artwork more breathing room without growing the card.
        Modifier.fillMaxWidth().offset(y = 4.dp)
            .semantics(mergeDescendants = true) { progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f) },
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiveText(elapsed, timeStyle, CorusColors.Secondary, lines = 1)
        Box(Modifier.weight(1f).height(2.5.dp).clip(CircleShape).background(CorusColors.Divider)) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(CorusColors.Secondary))
        }
        LiveText(total, timeStyle, CorusColors.Secondary, lines = 1)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoomConnectMusicCard(state: LiveUiState, vm: LiveViewModel) {
    val appleAvailable = fm.corus.android.domain.AppleMusicPlayback.isAvailable()
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp)).background(CorusColors.CardBackground).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            LiveText(stringResource(R.string.live_connect_a_streaming_provider),
                CorusFont.songTitle.copy(textAlign = TextAlign.Center), modifier = Modifier.semantics { heading() })
            LiveText(stringResource(R.string.live_requires_apple_music_or_spotify_premium),
                CorusFont.caption.copy(textAlign = TextAlign.Center), CorusColors.Secondary)
        }
        FlowRow(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (appleAvailable) {
                LiveProviderButton("Apple Music", R.drawable.apple_music_logo, Modifier.weight(1f),
                    enabled = state.connectingProvider == null && !state.muted,
                    busy = state.connectingProvider == MusicService.APPLE_MUSIC,
                ) { vm.connectListenerProvider(MusicService.APPLE_MUSIC) }
            }
            LiveProviderButton("Spotify", R.drawable.spotify_logo, Modifier.weight(1f),
                enabled = state.connectingProvider == null && !state.muted,
                busy = state.connectingProvider == MusicService.SPOTIFY,
            ) { vm.connectListenerProvider(MusicService.SPOTIFY) }
        }
        if (state.muted) RoomIconButton(Icons.Default.VolumeOff,
            stringResource(CorusStrings.corus_live_unmute_audio), vm::toggleMute)
        val message = if (state.connectingProvider != null) stringResource(R.string.live_connecting_your_player)
            else state.audioError
        message?.let { LiveText(it, CorusFont.caption.copy(textAlign = TextAlign.Center), CorusColors.Secondary) }
    }
}

@Composable
private fun RoomWaitingTrack(
    room: LiveRoom, vm: LiveViewModel, waitingForHost: Boolean, countdown: Boolean,
) {
    val accent = if (LocalCorusDarkTheme.current) Color(0xFF98BAFF) else Color(0xFF3A6BB9)
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier.size(44.dp).background(CorusColors.Accent.copy(alpha = .16f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Default.MusicNote, null, tint = accent, modifier = Modifier.size(22.dp))
            }
            LiveText(
                stringResource(if (waitingForHost) R.string.live_waiting_for_host
                    else CorusStrings.corus_live_waiting_for_the_next_song),
                CorusFont.bodyMedium,
            )
        }
        if (countdown) {
            val seconds by produceState(
                ((room.deadline - vm.serverTime()).coerceAtLeast(0L) + 999L) / 1_000L,
                room.id, room.deadline,
            ) {
                do {
                    val remaining = (room.deadline - vm.serverTime()).coerceAtLeast(0L)
                    value = (remaining + 999L) / 1_000L
                    if (remaining == 0L) break
                    delay((remaining - 1) % 1_000L + 1)
                } while (true)
            }
            LiveText(
                stringResource(R.string.live_seconds_to_add_song, seconds),
                CorusFont.bodyMedium.copy(fontFeatureSettings = "tnum"), accent,
            )
            LiveText(stringResource(R.string.live_room_timer_ends_room), CorusFont.caption, CorusColors.Secondary)
        }
    }
}

@Composable
internal fun LiveVoiceMeter(level: Float) {
    val activeBars = liveVoiceMeterBars(level)
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        repeat(LiveVoiceMeterSegmentCount) { index ->
            Box(Modifier.width(5.dp).height(6.dp).clip(CircleShape).background(
                if (index < activeBars) CorusColors.Accent else CorusColors.Secondary.copy(alpha = .20f),
            ))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoomStatus(count: Int, showDJButton: Boolean, pinCount: Int, pins: () -> Unit,
                        listeners: () -> Unit, lineup: () -> Unit, info: (() -> Unit)?, format: LiveRoom?) {
    val controls: @Composable () -> Unit = {
        LivePill(count.toString(), listeners, showPeople = true)
        if (showDJButton) LivePill(stringResource(R.string.live_djs), lineup)
        if (info != null) LivePill(stringResource(R.string.live_room_info_button), info)
        if (pinCount > 0) {
            val blue = livePinColor()
            Box(Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp).clickable(role = Role.Button, onClick = pins),
                contentAlignment = Alignment.Center) {
                Row(Modifier.background(blue.copy(alpha = .10f), CircleShape)
                    .border(1.dp, blue.copy(alpha = .30f), CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.PushPin, stringResource(CorusStrings.live_pinned_comments),
                        Modifier.size(14.dp).graphicsLayer { rotationZ = 30f }, tint = blue)
                    LiveText(pinCount.toString(), CorusFont.captionMedium, blue)
                }
            }
        }
    }
    if (format != null) {
        // Keep all buttons reachable when translated badges and controls need two lines.
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
            Row(Modifier.align(Alignment.CenterVertically), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (format.talkShow) ShowBadge(true)
                if (format.featured && !format.isPrivate) ShowBadge(false)
            }
            FlowRow(Modifier.width(IntrinsicSize.Max),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
                controls()
            }
        }
    } else {
        Row(Modifier.fillMaxWidth().heightIn(min = 44.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HorizontalDivider(Modifier.weight(1f), color = CorusColors.Secondary.copy(alpha = .25f))
            controls()
            HorizontalDivider(Modifier.weight(1f), color = CorusColors.Secondary.copy(alpha = .25f))
        }
    }
}

@Composable
private fun LivePill(text: String, action: () -> Unit, showPeople: Boolean = false) {
    Box(Modifier.heightIn(min = 44.dp).clickable(onClick = action), contentAlignment = Alignment.Center) {
        Row(
            Modifier.border(1.dp, CorusColors.Divider, CircleShape).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            if (showPeople) Icon(Icons.Default.People, stringResource(CorusStrings.search_trending_people), tint = CorusColors.Secondary, modifier = Modifier.size(14.dp))
            LiveText(text, CorusFont.captionMedium, CorusColors.Secondary)
        }
    }
}

@Composable
private fun HostTalkModeControl(
    room: LiveRoom, state: LiveUiState, vm: LiveViewModel, withMicrophonePermission: (() -> Unit) -> Unit,
) {
    val context = LocalContext.current
    val talking = room.voiceMode == "talk"
    val queued = state.showsTalkQueued(room)
    val offersTiming = !talking && room.voiceEnabled && room.status == "playing" && room.pausedAt == null
    val busy = room.pendingSkip != null || state.talkScheduleChange != null || state.hostTalkStarting
    var menuOpen by remember(room.id, room.revision, offersTiming) { mutableStateOf(false) }
    val talkNow = { withMicrophonePermission { vm.startHostTalk(room.id, room.revision) } }
    Row(Modifier.fillMaxWidth().clip(CircleShape).background(CorusColors.Secondary.copy(alpha = .10f)).padding(2.dp)) {
        Box(Modifier.weight(1f)) {
            val label = if (queued) stringResource(CorusStrings.live_talk_queued) else stringResource(CorusStrings.corus_live_talk)
            LiveAudioModeButton(
                label, if (queued) Icons.Default.Schedule else Icons.Default.Mic,
                talking, !busy && !talking && room.voiceEnabled,
                showMenu = offersTiming,
            ) {
                if (offersTiming) menuOpen = true else talkNow()
            }
            DropdownMenu(
                expanded = menuOpen && offersTiming && !busy,
                onDismissRequest = { menuOpen = false },
                containerColor = CorusColors.CardBackground,
            ) {
                DropdownMenuItem(
                    text = { LiveText(stringResource(CorusStrings.live_talk_now)) },
                    leadingIcon = { Icon(Icons.Default.Mic, null) },
                    onClick = { menuOpen = false; talkNow() },
                )
                DropdownMenuItem(
                    text = {
                        LiveText(stringResource(if (queued) CorusStrings.live_cancel_scheduled_talk else CorusStrings.live_talk_after_this_song))
                    },
                    leadingIcon = { Icon(Icons.Default.Schedule, null) },
                    onClick = {
                        menuOpen = false
                        val schedule = {
                            vm.setTalkAfterSong(room.id, room.revision, enabled = !queued) {
                                Toast.makeText(context, CorusStrings.live_talk_starts_after_song, Toast.LENGTH_SHORT).show()
                            }
                        }
                        if (queued) schedule() else withMicrophonePermission(schedule)
                    },
                )
            }
        }
        Box(Modifier.weight(1f)) {
            LiveAudioModeButton(
                stringResource(CorusStrings.search_tab_music), Icons.Default.MusicNote,
                !talking, !busy && talking, onClick = vm::resumeHostMusic,
            )
        }
    }
}

@Composable
private fun LiveAudioModeButton(
    label: String, icon: ImageVector, selected: Boolean, enabled: Boolean,
    showMenu: Boolean = false, onClick: () -> Unit,
) {
    Box(
        Modifier.fillMaxWidth().height(44.dp).clip(CircleShape)
            .background(if (selected) CorusColors.Accent else Color.Transparent)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected },
        contentAlignment = Alignment.Center,
    ) {
        val tint = if (selected) Color.White else CorusColors.Text.copy(alpha = .76f)
        Row(Modifier.padding(horizontal = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(icon, null, tint = tint, modifier = Modifier.size(16.dp))
            LiveText(label, CorusFont.bodyMedium, tint, lines = 1)
            if (showMenu) Icon(Icons.Default.KeyboardArrowDown, null, tint = tint, modifier = Modifier.size(16.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HostControls(
    room: LiveRoom, state: LiveUiState, vm: LiveViewModel, micClick: () -> Unit,
    withMicrophonePermission: (() -> Unit) -> Unit, queueEditor: () -> Unit,
    chat: () -> Unit, unreadChat: LiveMessage?, modifier: Modifier = Modifier,
) {
    var playNext by remember(room.id) { mutableStateOf<QueuePlaySelection?>(null) }
    val guest = state.dj
    val serverQueue = guest?.rows("queue")?.mapNotNull(LiveTrack::parse) ?: room.queue
    val version = guest?.number("version") ?: room.queueVersion
    // The drag's offsets and list order must change in the same Compose snapshot.
    // StateFlow collection can arrive a frame later than the drop/scroll callback.
    val pendingOrder = remember(room.id, guest?.text("uid")) { mutableStateOf<Pair<Any, List<LiveTrack>>?>(null) }
    val pendingSource = remember(room.id, guest?.text("uid")) { mutableStateOf<List<LiveTrack>?>(null) }
    val queue = pendingOrder.value?.second ?: state.queuePreview ?: serverQueue
    LaunchedEffect(queue.size, state.queuePreview?.size, pendingOrder.value?.second?.size, room.queueVersion, serverQueue.size) {
        if (fm.corus.android.BuildConfig.DEBUG) android.util.Log.d("LiveQueueTrace",
            "screen visibleN=${queue.size} localN=${pendingOrder.value?.second?.size} previewN=${state.queuePreview?.size} roomV=${room.queueVersion} roomN=${serverQueue.size}")
    }
    LaunchedEffect(state.queuePreview, pendingOrder.value) {
        // This local order bridges only the frame before StateFlow collection.
        // Keeping it until the network finishes can hide newer picker additions.
        val pending = pendingOrder.value
        if (pending != null && (state.queuePreview == pending.second || state.queuePreview != pendingSource.value)) {
            pendingOrder.value = null
        }
    }
    fun editQueue(desired: List<LiveTrack>): Boolean {
        val token = Any()
        pendingSource.value = state.queuePreview
        pendingOrder.value = token to desired
        val accepted = vm.updateQueue(desired, version, state.hosting) {
            if (pendingOrder.value?.first === token) pendingOrder.value = null
        }
        if (!accepted && pendingOrder.value?.first === token) pendingOrder.value = null
        return accepted
    }
    val dragPreview = remember(room.id, guest?.text("uid")) { mutableStateOf<LiveQueueDrag?>(null) }
    val animateRemoval = rememberLiveQueueRemoval(queue)
    val queueScroll = rememberLiveQueueScroll(liveQueueRowKeys(queue))
    val editingEnabled = room.pendingSkip == null
    val canPlay = state.hosting && room.djs.isEmpty() && room.pausedAt == null &&
        !room.talkAfterSongArmed && state.talkScheduleChange == null
    val canSkip = state.canSkipTrack(room, queue)
    val talkQueued = state.showsTalkQueued(room)
    val nextUp = if (talkQueued) stringResource(CorusStrings.corus_live_talk) else room.nextDJUid?.let { uid ->
        if (uid == room.host.uid) room.hostHandle
        else room.djs.firstOrNull { it.text("uid") == uid }?.let(LivePerson::parse)?.username
            ?.trim()?.trimStart('@')?.takeIf { it.isNotEmpty() }?.let { "@$it" }
    }
    val accentText = if (LocalCorusDarkTheme.current) Color(0xFF98BAFF) else Color(0xFF3A6BB9)
    Column(modifier.fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (state.hosting) {
            HostTalkModeControl(room, state, vm, withMicrophonePermission)
        } else if (room.voiceEnabled && room.voiceMode != "talk") {
            val requested = room.talkRequests.any { it.text("uid") == state.uid }
            RoomVoiceButton(
                stringResource(if (requested) R.string.live_cancel_talk_request else R.string.live_request_to_talk),
                Icons.Default.Mic,
                enabled = room.pendingSkip == null,
            ) {
                vm.action(if (requested) "cancelTalkRequest" else "requestTalk")
            }
        }
        if (room.voiceMode == "talk") {
            RoomVoiceButton(
                stringResource(if (state.micEnabled) CorusStrings.other_profile_menu_mute else CorusStrings.common_unmute),
                if (state.micEnabled) Icons.Default.Mic else Icons.Default.MicOff,
                onClick = micClick,
            )
        }
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(start = 4.dp, top = 8.dp, end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LiveText(
                    if (guest != null || room.djs.isNotEmpty()) stringResource(R.string.live_my_queue) else stringResource(CorusStrings.full_player_queue_title),
                    CorusFont.username,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
                if (nextUp != null) {
                    val label = stringResource(R.string.live_next_up)
                    val handleColor = CorusColors.Text
                    Text(
                        buildAnnotatedString {
                            append(label)
                            append(" · ")
                            val handleStart = length
                            append(nextUp)
                            addStyle(SpanStyle(color = handleColor, fontWeight = FontWeight.SemiBold), handleStart, length)
                        },
                        modifier = Modifier.align(Alignment.CenterVertically).padding(start = 8.dp),
                        color = CorusColors.Secondary,
                        style = CorusFont.caption,
                    )
                }
            }
            if (queue.isEmpty()) {
                Column(
                    Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
                ) {
                    Icon(Icons.Default.QueueMusic, null, tint = CorusColors.Secondary, modifier = Modifier.size(25.dp))
                    if (state.hosting && room.current != null && room.djs.none { it.rows("queue").isNotEmpty() }) {
                        LiveText(stringResource(R.string.live_your_queue_is_empty), CorusFont.bodyMedium, modifier = Modifier.align(Alignment.CenterHorizontally))
                        Text(stringResource(R.string.live_add_music_to_keep_the_room_going), style = CorusFont.caption, color = CorusColors.Secondary, textAlign = TextAlign.Center)
                    } else {
                        Text(stringResource(R.string.live_add_songs_to_your_queue), style = CorusFont.body, color = CorusColors.Secondary, textAlign = TextAlign.Center)
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), state = queueScroll) {
                    val keys = liveQueueRowKeys(queue)
                    items(queue.size, key = { keys[it] }) { index ->
                        val track = queue[index]
                        HostQueueRow(
                            track, index, queue.size, editingEnabled, dragPreview,
                            scrollState = queueScroll,
                            modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = if (animateRemoval) tween(180) else null, fadeOutSpec = tween(180)),
                            onPlay = if (canPlay && !state.queueUpdating) { { playNext = QueuePlaySelection(track, index, version, room.revision) } } else null,
                            remove = {
                                editQueue(queue.toMutableList().apply { removeAt(index) })
                            },
                            move = { destination ->
                                val reordered = queue.toMutableList().apply { add(destination, removeAt(index)) }
                                if (editQueue(reordered) && destination == 0) {
                                    queueScroll.requestScrollToItem(0)
                                } else {
                                    // Keep the same viewport when the row carrying the scroll anchor moves.
                                    queueScroll.requestScrollToItem(
                                        queueScroll.firstVisibleItemIndex, queueScroll.firstVisibleItemScrollOffset,
                                    )
                                }
                            },
                        )
                    }
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HostQueueButton(
                    stringResource(CorusStrings.corus_live_add_music), Icons.Default.Add, Modifier.weight(1f),
                    accentText, CorusColors.Accent.copy(alpha = .13f), editingEnabled, queueEditor,
                )
                if (guest != null || (state.hosting && room.current != null)) {
                    HostQueueButton(
                        if (state.hosting && talkQueued) stringResource(CorusStrings.live_skip_to_talk)
                        else stringResource(CorusStrings.corus_live_skip_song),
                        Icons.Default.SkipNext, Modifier.weight(1f),
                        CorusColors.Text, CorusColors.Secondary.copy(alpha = .13f), canSkip,
                    ) {
                        val skip = { vm.skip(room.id, room.revision) }
                        if (state.hosting && room.talkAfterSongArmed) withMicrophonePermission(skip) else skip()
                    }
                }
            }
        }
        val join = unreadChat?.takeIf { it.kind == "listenerJoined" }
        val chatTint = if (unreadChat == null) CorusColors.Secondary else accentText
        Row(
            Modifier.align(Alignment.CenterHorizontally).heightIn(min = 44.dp).clickable(onClick = chat).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(if (join == null) Icons.Default.ChatBubbleOutline else Icons.Default.PersonAdd, null, tint = chatTint, modifier = Modifier.size(14.dp))
            LiveText(
                when {
                    join != null -> stringResource(join.joinNoticeStringRes, "@${join.author.username.removePrefix("@")}")
                    unreadChat != null -> stringResource(CorusStrings.new_message_action)
                    else -> stringResource(R.string.live_swipe_left_for_chat)
                },
                CorusFont.caption, chatTint, lines = 1,
            )
            if (unreadChat != null) Box(Modifier.size(6.dp).background(CorusColors.Accent, CircleShape))
        }
    }
    playNext?.let { selection ->
        LiveSheet(selection.track.song.name, { playNext = null }) {
            val stillQueued = editingEnabled && canPlay && room.revision == selection.revision && version == selection.version
            LivePrimary(stringResource(CorusStrings.corus_live_play_now), enabled = stillQueued) {
                vm.action("playQueuedTrack", mapOf(
                    "index" to selection.index, "revision" to selection.revision, "queueVersion" to selection.version,
                ))
                playNext = null
            }
        }
    }
}

@Composable
private fun RoomVoiceButton(title: String, icon: ImageVector, enabled: Boolean = true, onClick: () -> Unit) {
    val accent = CorusColors.Accent
    val tint = accent.copy(alpha = if (enabled) 1f else .4f)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 44.dp).clip(CircleShape)
            .background(accent.copy(alpha = .12f))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(18.dp))
        LiveText(title, CorusFont.bodyMedium, tint)
    }
}

@Composable
private fun RoomQueueEditor(room: LiveRoom, state: LiveUiState, vm: LiveViewModel, close: () -> Unit) {
    val initial = remember(room.id) { state.queuePreview ?: state.dj?.rows("queue")?.mapNotNull(LiveTrack::parse) ?: room.queue }
    val version = remember(room.id) { state.dj?.number("version") ?: room.queueVersion }
    val hosting = remember(room.id) { state.hosting }
    val queue = remember(room.id) { initial.toMutableStateList() }
    val animateRemoval = rememberLiveQueueRemoval(queue.toList())
    val dragPreview = remember(room.id) { mutableStateOf<LiveQueueDrag?>(null) }
    val limit = if (hosting) 50 else 20
    var importing by remember { mutableStateOf(false) }
    val queueConfirmation = rememberLiveSpotifyQueueConfirmation(vm,
        checkAvailability = false, // The room VM checks after the optimistic queue write succeeds.
        onRemove = { tracks -> queue.removeAll { entry -> tracks.any { it.id == entry.id } } },
        isQueued = { track -> queue.any { it.id == track.id } },
    ) { tracks ->
        for (track in tracks) {
            if (queue.size < limit && queue.none { it.id == track.id || (track.song.isrc != null && it.song.isrc == track.song.isrc) }) queue.add(track)
        }
    }
    val done = {
        val updated = queue.toList()
        if (updated != initial) vm.updateQueue(updated, version, hosting, previousQueue = initial)
        close()
    }
    LiveSheet(
        if (hosting) stringResource(CorusStrings.full_player_queue_title) else stringResource(R.string.live_my_queue),
        done, large = true, done = done, sheetToolbar = true, dismissKeyboardFromHeader = true,
    ) {
        LiveSongPickerContent(
            vm,
            choose = { track ->
                if (queue.size < limit && queue.none {
                        it.id == track.id || (track.song.isrc != null && track.song.isrc == it.song.isrc)
                    }
                ) queue.add(track)
            },
            queued = queue.toList(),
            canAdd = queue.size < limit,
            prepareBeforeChoosing = false,
            queueConfirmation = queueConfirmation,
            afterSearch = { query ->
                if (query.isBlank() && queue.size < limit) {
                    LiveRow(stringResource(R.string.live_import_playlist), Icons.Default.Link) { importing = true }
                }
            },
        ) {
            if (hosting && room.current != null) item {
                RoomQueueSectionTitle(stringResource(CorusStrings.full_player_queue_now_playing))
                LiveTrackRow(
                    room.current,
                    queueStyle = true,
                    artworkSize = LiveSongPickerArtworkSize,
                    itemSpacing = 12.dp,
                )
                HorizontalDivider(
                    Modifier.padding(start = LiveSongPickerArtworkSize + 12.dp),
                    color = CorusColors.Divider,
                )
            }
            item {
                RoomQueueSectionTitle(
                    "${stringResource(CorusStrings.full_player_queue_title)} · ${queue.size}"
                )
                if (queue.isEmpty()) {
                    LiveText(stringResource(R.string.live_add_songs_to_your_queue), color = CorusColors.Secondary, modifier = Modifier.padding(vertical = 16.dp))
                    HorizontalDivider(color = CorusColors.Divider)
                }
            }
            val keys = liveQueueRowKeys(queue)
            items(queue.size, key = { keys[it] }) { index ->
                HostQueueRow(
                    queue[index], index, queue.size, enabled = true, dragPreview = dragPreview, onPlay = null,
                    modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = if (animateRemoval) tween(180) else null, fadeOutSpec = tween(180)),
                    remove = { queue.removeAt(index) },
                    move = { destination -> queue.add(destination, queue.removeAt(index)) },
                )
            }
        }
    }
    if (importing) LivePlaylistPicker(vm, queue.toList(), limit - queue.size, { importing = false }, queueConfirmation = queueConfirmation) { tracks ->
        queue.addAll(tracks)
        importing = false
    }
}

@Composable
private fun RoomQueueSectionTitle(title: String) {
    LiveText(
        title.uppercase(Locale.getDefault()), CorusFont.caption, CorusColors.Secondary,
        modifier = Modifier.padding(top = 16.dp, bottom = 12.dp).semantics { heading() },
    )
}

@Composable
private fun HostQueueButton(
    title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, modifier: Modifier, tint: Color, background: Color,
    enabled: Boolean, click: () -> Unit,
) {
    val contentColor = tint.copy(alpha = if (enabled) 1f else .35f)
    Row(
        modifier.heightIn(min = 44.dp).clip(CircleShape).background(background)
            .clickable(enabled = enabled, onClick = click).padding(horizontal = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = contentColor, modifier = Modifier.size(16.dp))
        LiveText(title, CorusFont.captionMedium.copy(fontSize = 13.sp), contentColor)
    }
}

@Composable
private fun HostQueueRow(
    track: LiveTrack, index: Int, count: Int, enabled: Boolean,
    dragPreview: MutableState<LiveQueueDrag?>, onPlay: (() -> Unit)?, remove: () -> Unit, move: (Int) -> Unit,
    scrollState: LazyListState? = null,
    modifier: Modifier = Modifier,
) {
    LiveQueueReorderRow(index, count, 60.dp, move, modifier = modifier, enabled = enabled, dragPreview = dragPreview, scrollState = scrollState) { handle ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                Modifier.weight(1f).heightIn(min = 48.dp)
                    .then(if (onPlay == null) Modifier else Modifier.clickable(enabled = enabled, onClick = onPlay)),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(Modifier.widthIn(min = 14.dp), contentAlignment = Alignment.Center) {
                    LiveText((index + 1).toString(), CorusFont.caption, CorusColors.Secondary)
                }
                LiveArtwork(track.song.albumArtURL, 40.dp, neutralPlaceholder = true)
                Column(Modifier.weight(1f)) {
                    LiveText(track.song.name, CorusFont.username, lines = 1)
                    LiveText(track.song.artistName, CorusFont.caption, CorusColors.Secondary, lines = 1)
                }
            }
            LiveQueueActionsMenu(index, enabled, moveToTop = { move(0) }, remove = remove)
            handle()
        }
    }
}

private val LiveMessage.joinNoticeStringRes: Int
    get() = if (fields["rejoined"] == true) CorusStrings.corus_live_listener_rejoined else R.string.live_listener_joined

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun RoomChat(
    rows: List<LiveMessage>, state: LiveUiState, vm: LiveViewModel, openDJSpots: Int,
    openProfile: (String) -> Unit, options: (LiveMessage, Boolean) -> Unit, modifier: Modifier,
    inspectReaction: ((LiveMessage, String) -> Unit)? = null,
    dismissKeyboardOnScroll: Boolean = false,
    openPhoto: (Bitmap) -> Unit = {},
) {
    val blockedAuthors by vm.blockedAuthors.collectAsState()
    val blockedReady by vm.blockedAuthorsReady.collectAsState()
    var revealedBlockedMessages by remember(state.room?.id) { mutableStateOf(setOf<String>()) }
    LaunchedEffect(blockedAuthors) { revealedBlockedMessages = emptySet() }
    val mentionScope = rememberCoroutineScope()
    val currentOpenProfile by rememberUpdatedState(openProfile)
    val openMention: (String) -> Unit = { username ->
        mentionScope.launch {
            vm.chatMentionUserId(username)?.let { currentOpenProfile(it) }
        }
    }
    val list = key(state.room?.id) { rememberLazyListState() }
    var followLatest by remember(state.room?.id) { mutableStateOf(true) }
    var hasNewMessages by remember(state.room?.id) { mutableStateOf(false) }
    var knownIDs by remember(state.room?.id) { mutableStateOf<Set<String>?>(null) }
    var knownSends by remember(state.room?.id) { mutableStateOf(state.chatOutbox.entries.keys) }
    fun nearBottom() = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset <= 1
    val scrollScope = rememberCoroutineScope()
    val needsPage by rememberUpdatedState(state.needsNewerChatPage)
    LaunchedEffect(followLatest) { vm.followChat(followLatest) }
    LaunchedEffect(state.hasNewerChat) {
        if (state.hasNewerChat && !followLatest) hasNewMessages = true
    }
    val readerScroll = remember(list) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                // Record upward reading intent before an incoming row can follow.
                if (source == NestedScrollSource.UserInput && available.y > 1f) followLatest = false
                return Offset.Zero
            }
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput) {
                    followLatest = nearBottom() && !needsPage
                    if (followLatest) hasNewMessages = false
                }
                return Offset.Zero
            }
        }
    }
    LaunchedEffect(list) {
        snapshotFlow { Triple(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset, list.isScrollInProgress) }
            .collect { (_, _, scrolling) ->
                if (scrolling && needsPage && list.firstVisibleItemIndex < 3) vm.loadNewerChat()
                if (nearBottom() && !needsPage) {
                    followLatest = true
                    hasNewMessages = false
                } else if (scrolling) followLatest = false
            }
    }
    // In reverse layout history is appended at the high-index end.
    // Stable item keys keep the visible row and its pixel offset intact.
    LaunchedEffect(list, vm) {
        snapshotFlow {
            val layout = list.layoutInfo
            list.isScrollInProgress && list.firstVisibleItemIndex > 0 &&
                (layout.visibleItemsInfo.lastOrNull()?.index ?: -1) >= layout.totalItemsCount - 4
        }.collect { if (it) vm.loadOlderChat() }
    }
    val haptics = LocalHapticFeedback.current
    val hapticView = LocalView.current
    val openOptions by rememberUpdatedState(options)
    val canReact = state.room?.chatEnabled == true
    val mentionColor = CorusColors.Accent
    val reactionsLabel = stringResource(R.string.notifications_row_reactions)
    val likeLabel = stringResource(R.string.comments_cd_like)
    LaunchedEffect(rows.map { it.id }, state.chatOutbox.entries.keys) {
        val ids = rows.mapTo(mutableSetOf()) { it.id }
        val sent = (state.chatOutbox.entries.keys - knownSends).isNotEmpty()
        val arrived = knownIDs?.let { previous -> rows.lastOrNull()?.id?.let { it !in previous } == true } == true
        val initial = knownIDs == null
        knownIDs = ids
        knownSends = state.chatOutbox.entries.keys.toSet()
        if (sent || initial) followLatest = true
        if (rows.isNotEmpty() && followLatest) {
            hasNewMessages = false
            list.scrollToItem(0)
        } else if (arrived) hasNewMessages = true
    }
    val chatModifier = modifier.fillMaxWidth().then(
        if (dismissKeyboardOnScroll) Modifier.safeImeNestedScroll() else Modifier,
    )
    if (rows.isEmpty()) {
        val emptyChatModifier = if (dismissKeyboardOnScroll) {
            chatModifier.scrollable(rememberScrollableState { 0f }, Orientation.Vertical)
        } else chatModifier
        Column(emptyChatModifier, verticalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterVertically),
            horizontalAlignment = Alignment.CenterHorizontally) {
            if (state.hasLoadedMessages) {
                Icon(Icons.Default.ChatBubbleOutline, null, tint = CorusColors.Secondary, modifier = Modifier.size(22.dp))
                LiveText(stringResource(CorusStrings.corus_live_be_the_first_to_comment), CorusFont.body, CorusColors.Secondary)
            } else {
                CircularProgressIndicator(Modifier.size(22.dp), color = CorusColors.Secondary, strokeWidth = 2.dp)
            }
        }
    } else Box(chatModifier) {
        LazyColumn(
            Modifier.fillMaxSize().nestedScroll(readerScroll), state = list, reverseLayout = true,
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom),
        ) {
            items(if (blockedReady) rows.asReversed() else emptyList(), key = { it.id }) { message ->
                if (message.author.uid in blockedAuthors && message.id !in revealedBlockedMessages) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        LiveText(stringResource(CorusStrings.messaging_blocked_message), CorusFont.caption, CorusColors.Secondary)
                        TextButton(onClick = { revealedBlockedMessages = revealedBlockedMessages + message.id }) {
                            Text(stringResource(CorusStrings.messaging_show_blocked_message))
                        }
                    }
                } else if (message.kind == "listenerJoined" || message.kind == "roomTitleChanged" || message.isSongLikeNotice || message.kind == "songSaved") {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(
                            if (message.isSongLikeNotice) 5.dp else 8.dp, Alignment.CenterHorizontally,
                        ),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            when {
                                message.kind == "songSaved" -> Icons.Default.Bookmark
                                message.isSongLikeNotice -> Icons.Default.Favorite
                                message.kind == "roomTitleChanged" -> Icons.Default.Edit
                                else -> Icons.Default.PersonAdd
                            },
                            null, tint = CorusColors.Secondary, modifier = Modifier.size(14.dp),
                        )
                        if (message.isSongLikeNotice || message.kind == "listenerJoined" || message.kind == "songSaved") {
                            val handle = if (message.isSongLikeNotice) {
                                message.likeNoticeHandle
                            } else {
                                "@${message.author.username.removePrefix("@")}"
                            }
                            val notice = if (message.kind == "songSaved") {
                                val count = message.fields.number("saveCount")
                                when {
                                    count > 2 -> stringResource(CorusStrings.live_song_saved_by_many, handle.orEmpty(), (count - 1).toString())
                                    count == 2L -> stringResource(CorusStrings.live_song_saved_by_two, handle.orEmpty())
                                    else -> stringResource(CorusStrings.live_song_saved_by, handle.orEmpty())
                                }
                            } else if (message.isSongLikeNotice) {
                                val names = message.likeNoticeNames
                                val others = message.likeNoticeOthers
                                when {
                                    names.size >= 2 && others > 1 -> stringResource(CorusStrings.live_song_liked_by_pair_many, names[0], names[1], others.toString())
                                    names.size >= 2 && others == 1 -> stringResource(CorusStrings.live_song_liked_by_pair_one_other, names[0], names[1])
                                    names.size >= 2 -> stringResource(CorusStrings.live_song_liked_by_pair, names[0], names[1])
                                    else -> message.likeNoticeText { liker ->
                                        if (liker == null) stringResource(R.string.live_song_liked)
                                        else stringResource(R.string.live_user_liked_song, liker)
                                    }
                                }
                            } else {
                                stringResource(message.joinNoticeStringRes, handle.orEmpty())
                            }
                            Text(
                                liveNoticeText(notice, handle, message.isSongLikeNotice),
                                maxLines = if (message.isSongLikeNotice) 1 else Int.MAX_VALUE,
                                overflow = TextOverflow.Ellipsis,
                                style = CorusFont.caption,
                                textAlign = TextAlign.Center,
                                color = CorusColors.Secondary,
                            )
                        } else {
                            val title = message.fields.text("roomTitle")
                            val notice = if (title.isBlank()) stringResource(R.string.live_room_title_cleared)
                                else stringResource(R.string.live_room_title_changed, title)
                            LiveText(notice, CorusFont.caption.copy(textAlign = TextAlign.Center), CorusColors.Secondary)
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth().then(
                            if (message.isPrivateDJRequest || message.supportsReactions) Modifier
                            else Modifier.combinedClickable(onClick = {}, onLongClick = { options(message, false) }),
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.clickable { openProfile(message.author.uid) }) { LiveAvatar(message.author, 28.dp) }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (state.room?.pinnedMessageIds?.contains(message.id) == true) {
                                    Icon(Icons.Default.PushPin, stringResource(CorusStrings.live_pin_label),
                                        Modifier.size(12.dp), tint = livePinColor())
                                }
                                LiveText(message.author.username, CorusFont.username, modifier = Modifier.clickable { openProfile(message.author.uid) })
                            }
                            run {
                                val text = remember(message.text, mentionColor) {
                                    buildMentionAnnotatedString(
                                        message.text,
                                        linkColor = Color.Unspecified,
                                        mentionColor = mentionColor,
                                    )
                                }
                                val textLayout = remember(message.id) { mutableStateOf<TextLayoutResult?>(null) }
                                val opensOptions = message.supportsReactions && !state.chatOutbox.isUnconfirmed(message.id)
                                Column(
                                    Modifier.fillMaxWidth().then(if (!opensOptions) Modifier else Modifier
                                        .pointerInput(message.id, text, canReact, haptics, hapticView) {
                                            detectTapGestures(
                                                onTap = { position ->
                                                    val layout = textLayout.value
                                                    if (layout != null && position.x >= 0 && position.y >= 0 &&
                                                        position.x < layout.size.width && position.y < layout.size.height) {
                                                        val caret = layout.getOffsetForPosition(position)
                                                        // Layout returns the nearest caret, which can sit after
                                                        // the touched character (including a handle's last letter).
                                                        val offset = listOf(caret, caret - 1).firstOrNull {
                                                            it in text.indices && layout.getBoundingBox(it).contains(position)
                                                        }
                                                        if (offset != null) {
                                                            text.getStringAnnotations("mention", offset, offset + 1)
                                                                .firstOrNull()?.let { openMention(it.item) }
                                                        }
                                                    }
                                                },
                                                onDoubleTap = if (canReact) {
                                                    { reactToChatMessage(vm, hapticView, message.id, "❤️", addOnly = true) }
                                                } else null,
                                                onLongPress = {
                                                    haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    openOptions(message, false)
                                                },
                                            )
                                        }
                                        .semantics(mergeDescendants = true) {
                                            onClick(label = reactionsLabel) { openOptions(message, false); true }
                                            customActions = buildList {
                                                if (canReact) {
                                                    add(CustomAccessibilityAction(likeLabel) {
                                                        reactToChatMessage(vm, hapticView, message.id, "❤️", addOnly = true)
                                                        true
                                                    })
                                                }
                                                text.getStringAnnotations("mention", 0, text.length)
                                                    .map { it.item }.distinct().forEach { username ->
                                                        add(CustomAccessibilityAction("@$username") {
                                                            openMention(username)
                                                            true
                                                        })
                                                    }
                                            }
                                        }),
                                ) {
                                    if (message.kind == "songRequest" || message.kind == "djRequest") {
                                        ChatRequestCard(message, state, vm, openDJSpots)
                                    } else {
                                        LiveCommentBody(message, text) { textLayout.value = it }
                                    }
                                }
                                val outgoing = state.chatOutbox.entries[message.id]
                                if (message.photo && state.room != null) {
                                    val photoRoom = state.room.id
                                    val unconfirmed = state.chatOutbox.isUnconfirmed(message.id)
                                    LiveChatPhotoThumbnail(
                                        "$photoRoom:${message.id}",
                                        outgoing?.message?.photoData,
                                        message.photoAspectRatio,
                                        load = { vm.readChatPhoto(photoRoom, message.id) },
                                        open = openPhoto,
                                        openOptions = if (unconfirmed) null else { { openOptions(message, false) } },
                                    )
                                    if (unconfirmed) {
                                        val status = when {
                                            outgoing?.status != LiveChatOutbox.Status.FAILED -> CorusStrings.live_chat_photo_sending
                                            outgoing.message.photoBlocked -> CorusStrings.live_chat_photo_blocked
                                            else -> CorusStrings.live_chat_photo_failed
                                        }
                                        LiveText(stringResource(status), CorusFont.caption, CorusColors.Secondary,
                                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                                    }
                                    if (outgoing?.status == LiveChatOutbox.Status.FAILED) {
                                        TextButton(onClick = { vm.removeFailedChatPhoto(message.id) }) {
                                            LiveText(stringResource(CorusStrings.live_chat_photo_remove))
                                        }
                                    }
                                }
                                if (outgoing?.status == LiveChatOutbox.Status.FAILED && !outgoing.message.photoBlocked) {
                                    TextButton(
                                        onClick = { vm.retryChat(message.id) },
                                        enabled = state.room?.chatEnabled == true && state.room.status != "ended" &&
                                            (!message.photo || state.access?.chatPhotos == true),
                                        modifier = Modifier.heightIn(min = 44.dp),
                                    ) {
                                        LiveText(stringResource(CorusStrings.live_chat_retry), CorusFont.caption, CorusColors.Secondary)
                                    }
                                }
                                val emojis = if (message.supportsReactions && !state.chatOutbox.isUnconfirmed(message.id)) orderedChatReactionEmojis(state, message) else emptyList()
                                if (emojis.isNotEmpty()) {
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        emojis.forEach { emoji ->
                                            ChatReactionButton(
                                                message, emoji, state, showsCount = true,
                                                inspect = inspectReaction?.let { action -> { action(message, emoji) } },
                                            ) {
                                                reactToChatMessage(vm, hapticView, message.id, emoji)
                                            }
                                        }
                                        if (canReact) {
                                            LiveIconButton(
                                                Icons.Default.AddReaction, reactionsLabel, { openOptions(message, true) },
                                                touchSize = 44.dp, glyphSize = 18.dp,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            // Reverse layout puts the final item above the oldest comment.
            // Reserve its height while another page exists so starting a read
            // never shifts the visible messages.
            if (state.hasOlderChat) {
                item(key = "live-chat-history-loader") {
                    Box(Modifier.fillMaxWidth().height(28.dp), contentAlignment = Alignment.Center) {
                        if (state.loadingChatHistory) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = CorusColors.Secondary,
                                strokeWidth = 2.dp,
                            )
                        }
                    }
                }
            }
        }
        LiveChatScrollIndicator(list, Modifier.matchParentSize())
        if (hasNewMessages) {
            TextButton(
                onClick = {
                    followLatest = true
                    hasNewMessages = false
                    scrollScope.launch { list.scrollToItem(0) }
                },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp).heightIn(min = 44.dp),
                shape = CircleShape,
                colors = ButtonDefaults.textButtonColors(containerColor = CorusColors.CardBackground, contentColor = CorusColors.Secondary),
                border = BorderStroke(0.5.dp, CorusColors.Divider.copy(alpha = 0.5f)),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
            ) {
                Text(stringResource(CorusStrings.live_chat_new_messages), style = CorusFont.caption)
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Default.ArrowDownward, null, modifier = Modifier.size(12.dp))
            }
        }
    }
}

@Composable
private fun livePinColor() = if (LocalCorusDarkTheme.current) Color(0xFF98BAFF) else Color(0xFF315EA8)

@Composable
private fun LiveCommentBody(message: LiveMessage, text: AnnotatedString, onLayout: (TextLayoutResult) -> Unit = {}) {
    if (message.text.isNotBlank()) {
        val emojiOnly = remember(message.text, message.gifUrl) {
            !message.photo && message.gifUrl == null && liveEmojiPattern.replace(message.text, "").isBlank()
        }
        if (emojiOnly) {
            Text(message.text.trim(), fontSize = 32.sp, lineHeight = 38.sp)
        } else {
            Text(
                text, style = CorusFont.body, color = CorusColors.Text,
                onTextLayout = onLayout,
            )
        }
    }
    if (message.isEdited) {
        LiveText(stringResource(CorusStrings.comment_edited_badge), CorusFont.caption, CorusColors.Secondary)
    }
    message.gifUrl?.let {
        LiveChatGif(it, message.gifAspectRatio, stringResource(CorusStrings.comments_cd_gif))
    }
}

@Composable
private fun PinnedCommentsSheet(
    room: LiveRoom, state: LiveUiState, vm: LiveViewModel, close: () -> Unit,
    openProfile: (String) -> Unit, openPhoto: (Bitmap) -> Unit,
) {
    val ids = room.pinnedMessageIds
    val blocked by vm.blockedAuthors.collectAsState()
    val ready by vm.blockedAuthorsReady.collectAsState()
    var rows by remember(room.id, ids) { mutableStateOf<List<LiveMessage>?>(null) }
    var failed by remember(room.id, ids) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }
    LaunchedEffect(room.id, ids, retry) {
        if (ids.isEmpty()) { close(); return@LaunchedEffect }
        failed = false
        try {
            vm.pinnedMessages(room.id, ids).collect { rows = it }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) { failed = true }
    }
    val authors = rows.orEmpty().map { it.author.uid }.distinct()
    var profiles by remember(room.id) { mutableStateOf(emptyMap<String, LivePerson>()) }
    LaunchedEffect(authors) {
        if (authors.isNotEmpty()) try { profiles = vm.listenerProfiles(authors) }
        catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* Use the original chat identity. */ }
    }
    LiveSheet(stringResource(CorusStrings.live_pinned_comments), close, large = true,
        startsHalfExpanded = true, showCloseButton = true, horizontalContentPadding = 16.dp) {
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (failed || rows?.isEmpty() == true) {
                LiveText(stringResource(CorusStrings.live_pins_load_failed))
                TextButton(onClick = { retry++ }) { Text(stringResource(CorusStrings.common_retry)) }
            } else if (rows == null || !ready) {
                CircularProgressIndicator(Modifier.size(22.dp).align(Alignment.CenterHorizontally), color = CorusColors.Accent)
            } else rows.orEmpty().forEach { message ->
                key(message.id) {
                    val author = profiles[message.author.uid] ?: message.author
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (author.uid in blocked) {
                            LiveText(stringResource(CorusStrings.messaging_blocked_message), CorusFont.caption,
                                CorusColors.Secondary, Modifier.weight(1f))
                        } else {
                            Box(Modifier.clickable { openProfile(author.uid) }) { LiveAvatar(author, 28.dp) }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                LiveText(author.username, CorusFont.username, modifier = Modifier.clickable { openProfile(author.uid) })
                                val text = buildMentionAnnotatedString(message.text, linkColor = Color.Unspecified,
                                    mentionColor = CorusColors.Accent)
                                LiveCommentBody(message, text)
                                if (message.photo) LiveChatPhotoThumbnail(
                                    "${room.id}:${message.id}", null, message.photoAspectRatio,
                                    load = { vm.readChatPhoto(room.id, message.id) }, open = openPhoto,
                                )
                            }
                        }
                        if (state.hosting) TextButton(onClick = { vm.changePin(message.id, false, "pins_sheet") },
                            modifier = Modifier.widthIn(max = 126.dp)) {
                            LiveText(stringResource(CorusStrings.live_unpin), CorusFont.captionMedium, livePinColor())
                        }
                    }
                }
            }
        }
    }
}

// Android's ICU regex engine supplies the Unicode emoji properties.
private val liveEmojiPattern by lazy {
    val glyph = """(?:[#*0-9]\x{FE0F}?\x{20E3}|(?:\p{Emoji_Presentation}|(?![#*0-9])\p{Emoji}(?=\x{FE0F}|\p{Emoji_Modifier}))\x{FE0F}?\p{Emoji_Modifier}?(?:[\x{E0020}-\x{E007E}]+\x{E007F})?)"""
    Regex("""$glyph(?:\x{200D}$glyph)*""")
}

private fun orderedChatReactionEmojis(state: LiveUiState, message: LiveMessage): List<String> {
    val used = state.reactionEmojis(message).filter { state.reactionUsers(message, it).isNotEmpty() }
    return REACTION_EMOJIS.filter { it in used } + used.filterNot { it in REACTION_EMOJIS }.sorted()
}

private fun reactToChatMessage(vm: LiveViewModel, view: View, messageId: String, emoji: String, addOnly: Boolean = false) {
    if (vm.setChatReaction(messageId, emoji, addOnly)) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }
}

@Composable
private fun LiveChatAction(label: String, icon: ImageVector, destructive: Boolean = false, onClick: () -> Unit) {
    val color = if (destructive) CorusColors.Error else CorusColors.Text
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(label, color = color, style = CorusFont.body.copy(fontSize = 14.sp))
    }
}

@Composable
private fun ChatReactionButton(
    message: LiveMessage, emoji: String, state: LiveUiState, showsCount: Boolean,
    inspect: (() -> Unit)? = null, onClick: () -> Unit,
) {
    val users = state.reactionUsers(message, emoji)
    val reacted = state.uid != null && state.uid in users
    val accentText = if (LocalCorusDarkTheme.current) Color(0xFF98BAFF) else Color(0xFF3A6BB9)
    val tint = if (reacted) accentText else CorusColors.Secondary
    val enabled = state.room?.chatEnabled == true && state.uid != null
    val reactionsLabel = stringResource(R.string.notifications_row_reactions)
    val currentInspect by rememberUpdatedState(inspect)
    val currentClick by rememberUpdatedState(onClick)
    val interaction = if (inspect == null) {
        Modifier.clickable(enabled = enabled, role = Role.Button, onClick = onClick)
    } else {
        Modifier.pointerInput(message.id, emoji, enabled) {
            detectTapGestures(
                onTap = if (enabled) ({ currentClick() }) else null,
                onLongPress = { currentInspect?.invoke() },
            )
        }.semantics(mergeDescendants = true) {
            role = Role.Button
            onClick(action = {
                if (enabled) currentClick() else currentInspect?.invoke()
                true
            })
            onLongClick(label = reactionsLabel) {
                currentInspect?.invoke()
                true
            }
        }
    }
    Box(
        Modifier.sizeIn(minWidth = 44.dp, minHeight = 44.dp)
            .clip(CircleShape)
            .then(interaction)
            .semantics { selected = reacted },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.background(tint.copy(alpha = if (reacted) .15f else .08f), CircleShape)
                .then(if (reacted) Modifier.border(1.dp, tint, CircleShape) else Modifier)
                .padding(horizontal = 8.dp, vertical = if (showsCount) 4.dp else 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(emoji, fontSize = if (showsCount) 16.sp else 22.sp)
            if (showsCount) {
                LiveText(
                    java.text.NumberFormat.getIntegerInstance().format(users.size),
                    CorusFont.caption.copy(fontWeight = FontWeight.SemiBold), tint,
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChatRequestCard(message: LiveMessage, state: LiveUiState, vm: LiveViewModel, openDJSpots: Int) {
    val pending = message.requestStatus == "pending"
    val djRequest = message.kind == "djRequest"
    val track = message.requestedTrack
    val status = when (message.requestStatus) {
        "accepted" -> R.string.live_request_accepted
        "declined" -> R.string.live_request_declined
        "queued" -> R.string.live_request_queued
        "cancelled" -> R.string.live_request_cancelled
        "dismissed" -> R.string.live_request_dismissed
        else -> null
    }
    Column(
        Modifier.background(CorusColors.CardBackground, RoundedCornerShape(14.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (!djRequest && track != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                LiveArtwork(track.song.albumArtURL, 36.dp, neutralPlaceholder = true)
                Column(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    LiveText(track.song.name, CorusFont.bodyMedium, lines = 1)
                    LiveText(track.song.artistName, CorusFont.caption, CorusColors.Secondary, lines = 1)
                    status?.let { LiveText(stringResource(it), CorusFont.caption, CorusColors.Secondary) }
                }
                if (pending && (state.hosting || state.dj != null)) {
                    ChatRequestButton(stringResource(R.string.post_menu_add_to_queue), primary = true, enabled = !state.requestBusy) {
                        vm.requestAction("queueSongRequest", message.requestTarget())
                    }
                }
            }
        } else {
            val accent = if (LocalCorusDarkTheme.current) Color(0xFF98BAFF) else Color(0xFF3A6BB9)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(Modifier.align(Alignment.CenterVertically), horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (djRequest) Icons.Default.PersonAdd else Icons.Default.MusicNote, null,
                        tint = accent, modifier = Modifier.size(14.dp))
                    LiveText(
                        stringResource(if (djRequest) R.string.live_requested_to_dj else R.string.live_song_request),
                        CorusFont.captionMedium, accent,
                    )
                }
                if (pending && djRequest && state.hosting) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        ChatRequestButton(
                            stringResource(R.string.live_request_accept), primary = true,
                            enabled = !state.requestBusy && openDJSpots > 0,
                        ) { vm.requestAction("approveDJRequest", message.requestTarget()) }
                        ChatRequestButton(
                            stringResource(R.string.live_request_decline), enabled = !state.requestBusy,
                        ) { vm.requestAction("declineDJRequest", message.requestTarget()) }
                    }
                } else if (pending && !djRequest && (state.hosting || state.dj != null)) {
                    ChatRequestButton(stringResource(R.string.post_menu_add_to_queue), primary = true, enabled = !state.requestBusy) {
                        vm.requestAction("queueSongRequest", message.requestTarget())
                    }
                }
            }
            if (!djRequest && message.text.isNotBlank()) LiveText(message.text, CorusFont.caption)
            status?.let { LiveText(stringResource(it), CorusFont.caption, CorusColors.Secondary) }
        }
    }
}

@Composable
private fun ChatRequestButton(
    title: String, enabled: Boolean, primary: Boolean = false,
    onClick: () -> Unit,
) {
    Box(
        Modifier.heightIn(min = 44.dp).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .alpha(if (enabled) 1f else .5f),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.heightIn(min = 32.dp)
                .background(if (primary) CorusColors.Accent else CorusColors.SheetControlBackground, CircleShape)
                .then(if (primary) Modifier else Modifier.border(1.dp, CorusColors.Secondary, CircleShape))
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            LiveText(title, CorusFont.captionMedium, if (primary) Color.White else CorusColors.Text)
        }
    }
}

private val liveMentionHandle = Regex("[a-zA-Z0-9_.]{1,32}")

internal fun liveChatReplyDraft(draft: TextFieldValue, username: String): TextFieldValue {
    val mention = "@${username.trim().trim('@')} "
    val reply = if (draft.text.startsWith(mention)) draft.text else (mention + draft.text).take(500)
    return TextFieldValue(reply, selection = TextRange(mention.length.coerceAtMost(reply.length)))
}

@Composable
private fun ChatComposer(
    draft: TextFieldValue, onText: (TextFieldValue) -> Unit, gif: KlipyGif?, clearGif: () -> Unit, send: () -> Unit,
    heart: @Composable (Boolean) -> Unit, focus: (Boolean) -> Unit,
    chatEnabled: Boolean, composerFocus: FocusRequester,
    originalText: String?, savingEdit: Boolean, sending: Boolean, hasPhoto: Boolean = false,
    actions: @Composable () -> Unit,
) {
    val text = draft.text
    val editing = originalText != null
    if (chatEnabled && !editing && gif != null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LiveChatGif(gif.thumbnailURL, gif.liveAspectRatio, null, maxWidth = 48.dp, maxHeight = 48.dp)
            LiveIconButton(Icons.Default.Close, stringResource(CorusStrings.corus_live_remove_gif), clearGif)
        }
    }
    val canSend = !savingEdit && if (editing) text.isNotBlank() && text.trim() != originalText
        else !sending && (text.isNotBlank() || gif != null || hasPhoto)
    val cursorTint = if (LocalCorusDarkTheme.current) Color(0xFF98BAFF) else Color(0xFF315EA8)
    var wrappedLines by remember { mutableIntStateOf(1) }
    val multiline = '\n' in text || wrappedLines > 1
    val composerShape = RoundedCornerShape(if (multiline) 18.dp else 22.dp)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        heart(editing)
        Row(
            Modifier.weight(1f).heightIn(min = 44.dp).clip(composerShape)
                .background(CorusColors.CardBackground.copy(alpha = if (chatEnabled) .6f else 1f))
                .border(1.dp, CorusColors.Secondary.copy(alpha = .22f), composerShape)
                .padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (chatEnabled) {
                BasicTextField(
                    draft,
                    // Switching to read-only during Save stops the current IME session.
                    { if (!savingEdit) onText(it) },
                    Modifier.weight(1f).padding(vertical = 8.dp).padding(end = if (editing) 12.dp else 0.dp)
                        .focusRequester(composerFocus).onFocusChanged { focus(it.isFocused) },
                    textStyle = CorusFont.body.copy(color = if (LocalCorusDarkTheme.current) Color.White else CorusColors.Text),
                    cursorBrush = SolidColor(cursorTint),
                    singleLine = false,
                    minLines = 1,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Sentences,
                        autoCorrectEnabled = true,
                        imeAction = ImeAction.Default,
                    ),
                    onTextLayout = { wrappedLines = it.lineCount },
                    decorationBox = { input ->
                        Box {
                            if (text.isEmpty()) {
                                LiveText(
                                    stringResource(when {
                                        editing -> CorusStrings.live_edit_message_placeholder
                                        hasPhoto -> CorusStrings.live_chat_photo_caption_placeholder
                                        else -> CorusStrings.corus_live_say_something
                                    }),
                                    color = CorusColors.Secondary,
                                )
                            }
                            input()
                        }
                    },
                )
            } else {
                LiveText(
                    stringResource(R.string.live_chat_disabled),
                    color = CorusColors.Secondary,
                    modifier = Modifier.weight(1f).padding(vertical = 12.dp, horizontal = 4.dp),
                )
            }
            if (!editing) actions()
        }
        if (chatEnabled) {
            IconButton(onClick = send, enabled = canSend, modifier = Modifier.size(44.dp)) {
                Box(
                    Modifier.size(26.dp).background(
                        if (canSend) CorusColors.Accent else CorusColors.Tertiary.copy(alpha = .2f), CircleShape,
                    ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Default.ArrowUpward, stringResource(if (editing) R.string.common_save else CorusStrings.thread_send_aria),
                        tint = if (canSend) Color.White else CorusColors.Secondary, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
private fun ChatActions(
    room: LiveRoom,
    state: LiveUiState,
    vm: LiveViewModel,
    djRequestCoolingDown: Boolean,
    keyboardVisible: Boolean,
    requestSong: () -> Unit,
    pickGif: () -> Unit,
    pickPhoto: (() -> Unit)? = null,
) {
    val focus = LocalFocusManager.current
    val now = vm.serverTime()
    val invited = state.invites.any { it.text("roomId") == room.id && it.number("expiresAt") > now }
    val requested = state.myDJRequest.text("status") == "pending"
    val lineupFull = room.djs.size + state.pendingDJs.count { it.number("expiresAt") > now } >= LIVE_MAX_GUEST_DJS
    val pendingSong = state.mySongRequest.text("status") == "pending"
    val canManageRequests = room.collaborative && !state.hosting && state.dj == null
    val hasRequestToCancel = canManageRequests && (pendingSong || (!invited && requested))
    if (!room.chatEnabled && !hasRequestToCancel) return
    var expanded by remember(room.id) { mutableStateOf(false) }
    Box {
        LiveIconButton(
            Icons.Default.Add, stringResource(R.string.live_more_chat_actions), {
                expanded = true
                if (room.chatEnabled) vm.refreshChatPhotoAccess(room.id)
            },
            tint = if (room.chatEnabled) CorusColors.Text.copy(alpha = .75f) else CorusColors.Secondary,
            touchSize = 44.dp, glyphSize = 18.dp,
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            containerColor = CorusColors.CardBackground,
            // Keep the composer as the IME target while its actions are open.
            properties = PopupProperties(focusable = !keyboardVisible),
        ) {
            if (canManageRequests) {
                if (room.chatEnabled && room.allowSongRequests) DropdownMenuItem(
                    text = { LiveText(stringResource(R.string.live_request_song)) },
                    leadingIcon = { Icon(Icons.Default.MusicNote, null) },
                    onClick = { expanded = false; requestSong() },
                )
                if (!room.chatEnabled && pendingSong) DropdownMenuItem(
                    text = { LiveText(stringResource(R.string.live_cancel_song_request)) },
                    leadingIcon = { Icon(Icons.Default.Close, null) },
                    enabled = !state.requestBusy,
                    onClick = {
                        expanded = false
                        vm.requestAction("cancelSongRequest", mapOf("requestMessageId" to state.mySongRequest.text("chatMessageId")))
                    },
                )
                if (!invited && requested) DropdownMenuItem(
                    text = { LiveText(stringResource(R.string.live_cancel_dj_request)) },
                    leadingIcon = { Icon(Icons.Default.Close, null) },
                    enabled = !state.requestBusy,
                    onClick = { expanded = false; vm.requestAction("cancelDJRequest") },
                )
                if (room.chatEnabled && !invited && !requested && room.allowDJRequests) DropdownMenuItem(
                    text = { LiveText(if (lineupFull) stringResource(R.string.live_dj_spots_full) else stringResource(R.string.live_request_to_dj)) },
                    leadingIcon = { Icon(Icons.Default.PersonAdd, null) },
                    enabled = !lineupFull && !state.requestBusy && !djRequestCoolingDown &&
                        state.djRequestFeedback != LiveDJRequestFeedback.SENT,
                    onClick = { expanded = false; focus.clearFocus(); vm.requestAction("requestDJ") },
                )
            }
            if (room.chatEnabled && pickPhoto != null) DropdownMenuItem(
                text = { LiveText(stringResource(CorusStrings.live_chat_photo_action)) },
                leadingIcon = { Icon(Icons.Default.Photo, null) },
                onClick = { expanded = false; pickPhoto() },
            )
            if (room.chatEnabled) DropdownMenuItem(
                text = { LiveText("GIF") },
                leadingIcon = { Icon(if (pickPhoto != null) Icons.Default.Gif else Icons.Default.Photo, null) },
                onClick = { expanded = false; pickGif() },
            )
        }
    }
}

@Composable
private fun DJRequestStatus(state: LiveUiState, coolingDown: Boolean, cancel: () -> Unit) {
    val pending = state.myDJRequest.text("status") == "pending"
    val label = when {
        pending || state.djRequestFeedback == LiveDJRequestFeedback.SENT -> CorusStrings.corus_live_dj_request_sent
        state.djRequestFeedback == LiveDJRequestFeedback.SENDING -> CorusStrings.corus_live_dj_request_sending
        state.djRequestFeedback == LiveDJRequestFeedback.FAILED -> CorusStrings.corus_live_dj_request_failed
        coolingDown -> R.string.live_dj_request_cooldown
        else -> return
    }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            Modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Default.PersonAdd, null, tint = CorusColors.Secondary, modifier = Modifier.size(14.dp))
            LiveText(stringResource(label), CorusFont.caption.copy(textAlign = TextAlign.Center), CorusColors.Secondary)
        }
        if (pending) {
            TextButton(onClick = cancel, enabled = !state.requestBusy) {
                Text(stringResource(R.string.live_cancel_dj_request), style = CorusFont.caption)
            }
        }
    }
}

@Composable
private fun LiveLineupSheet(
    room: LiveRoom, state: LiveUiState, vm: LiveViewModel, close: () -> Unit,
    openProfile: (String) -> Unit, invite: (() -> Unit)?,
) {
    val context = LocalContext.current
    var handoff by remember { mutableStateOf<List<String>>(emptyList()) }
    LaunchedEffect(room.id, room.djs) {
        if (state.hosting && room.djs.isNotEmpty()) vm.action("hostHandoffOptions") {
            handoff = (it["eligibleDJIds"] as? List<*>)?.filterIsInstance<String>().orEmpty()
        }
    }
    LiveSheet(stringResource(R.string.live_djs), close, large = room.djs.size + state.djRequests.size > 3) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            PersonRow(room.host, { openProfile(room.host.uid) }) { LiveText(stringResource(R.string.live_host), CorusFont.caption, CorusColors.Secondary) }
            room.djs.forEach { raw ->
                val dj = LivePerson.parse(raw)
                var menu by remember(dj.uid) { mutableStateOf(false) }
                PersonRow(dj, { openProfile(dj.uid) }) {
                    if (state.hosting) {
                        Box {
                            LiveIconButton(Icons.Default.MoreHoriz, stringResource(R.string.live_dj_options), { menu = true })
                            DropdownMenu(menu, { menu = false }) {
                                if (dj.uid in handoff) DropdownMenuItem(
                                    text = { LiveText(stringResource(R.string.live_make_host)) },
                                    leadingIcon = { Icon(Icons.Default.VpnKey, null, tint = CorusColors.Accent) },
                                    onClick = {
                                        menu = false
                                        vm.action("offerHost", mapOf("targetUid" to dj.uid)) {
                                            close()
                                            fm.corus.android.ui.components.ToastManager.success(context.getString(CorusStrings.corus_live_host_invitation_sent), durationMs = 3000)
                                        }
                                    },
                                )
                                DropdownMenuItem(
                                    text = { LiveText(stringResource(R.string.live_remove_dj)) },
                                    leadingIcon = { Icon(Icons.Default.PersonRemove, null) },
                                    onClick = { vm.action("moveDJToListeners", mapOf("targetUid" to dj.uid)); menu = false },
                                )
                            }
                        }
                    }
                }
            }
            if (state.hosting) {
                if (state.djRequests.isNotEmpty()) {
                    LiveText(stringResource(R.string.live_dj_requests), CorusFont.captionMedium, CorusColors.Secondary)
                }
                state.djRequests.forEach { raw ->
                    val person = LivePerson.parse(raw)
                    val request = mapOf("targetUid" to person.uid, "requestCreatedAt" to raw.number("createdAt"))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        PersonRow(person, { openProfile(person.uid) },
                            subtitle = stringResource(R.string.live_wants_to_dj)) {}
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ChatRequestButton(stringResource(R.string.live_request_decline), enabled = !state.requestBusy) {
                                vm.requestAction("declineDJRequest", request)
                            }
                            ChatRequestButton(stringResource(R.string.live_request_approve), primary = true,
                                enabled = !state.requestBusy && invite != null) {
                                vm.requestAction("approveDJRequest", request)
                            }
                        }
                    }
                }
                if (state.pendingDJs.isNotEmpty()) {
                    LiveText(stringResource(R.string.live_dj_invitations), CorusFont.captionMedium, CorusColors.Secondary)
                }
                state.pendingDJs.forEach { raw ->
                    val person = LivePerson.parse(raw)
                    PersonRow(person, { openProfile(person.uid) }, subtitle = stringResource(R.string.live_invited)) {
                        TextButton(
                            enabled = !state.requestBusy,
                            onClick = { vm.requestAction("cancelDJInvite", mapOf("targetUid" to person.uid)) },
                        ) {
                            LiveText(stringResource(android.R.string.cancel), CorusFont.captionMedium, CorusColors.Error)
                        }
                    }
                }
            }
        }
        if (invite != null && (state.hosting || state.dj != null)) {
            LiveRow(stringResource(R.string.live_invite_dj), Icons.Default.PersonAdd, onClick = invite)
        }
        if (!state.hosting && state.dj == null && state.myDJRequest.text("status") == "declined") {
            LiveText(stringResource(R.string.live_dj_request_declined), CorusFont.caption, CorusColors.Secondary)
        }
    }
}

@Composable
private fun PersonRow(
    person: LivePerson, onProfile: () -> Unit, subtitle: String? = null,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.weight(1f).clickable(onClick = onProfile), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            LiveAvatar(person, 34.dp)
            Column {
                LiveText("@${person.username.removePrefix("@")}", CorusFont.username, lines = 1)
                subtitle?.let { LiveText(it, CorusFont.caption, CorusColors.Secondary) }
            }
        }
        trailing()
    }
}

@Composable
private fun RoomSwitch(text: String, checked: Boolean, interactive: Boolean = true, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        LiveText(text, modifier = Modifier.weight(1f))
        Switch(checked, onChange, enabled = interactive)
    }
}

@Composable
private fun LiveGifPicker(vm: LiveViewModel, close: () -> Unit, choose: (KlipyGif) -> Unit) {
    var query by remember { mutableStateOf("") }
    val search = query.trim()
    var attempt by remember { mutableIntStateOf(0) }
    var result by remember(search, attempt) { mutableStateOf<Result<List<KlipyGif>>?>(null) }
    LaunchedEffect(search, attempt) {
        if (search.isNotEmpty()) delay(300)
        result = try {
            val urls = vm.gifs(search)
            coroutineContext.ensureActive()
            Result.success(urls.distinctBy { it.fullURL })
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            coroutineContext.ensureActive()
            Result.failure(error)
        }
    }
    LiveSheet(stringResource(CorusStrings.native_c275c265cabd), close, large = true) {
        LiveSearchField(query, stringResource(CorusStrings.parity_9e867d1a518b)) { query = it }
        val urls = result?.getOrNull()
        when {
            result?.isFailure == true -> Column(
                Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                LiveText(stringResource(CorusStrings.share_generic_error), color = CorusColors.Secondary)
                TextButton(onClick = { attempt++ }) {
                    Text(stringResource(R.string.feed_offline_retry))
                }
            }
            urls?.isEmpty() == true -> LiveText(
                stringResource(CorusStrings.share_post_no_results),
                color = CorusColors.Secondary,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(top = 20.dp),
            )
            else -> key(search, attempt) {
                LazyColumn(Modifier.weight(1f, fill = false), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (urls == null) {
                        items(6) {
                            Row(
                                Modifier.fillMaxWidth().shimmer(),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                            ) {
                                repeat(3) {
                                    Box(
                                        Modifier.weight(1f).height(100.dp)
                                            .clip(RoundedCornerShape(6.dp)).background(CorusColors.Skeleton),
                                    )
                                }
                            }
                        }
                    } else {
                        items(urls.chunked(3), key = { it.first().fullURL }) { row ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                                row.forEach { gif ->
                                    ShimmerAsyncImage(
                                        model = gif.thumbnailURL,
                                        contentDescription = stringResource(CorusStrings.comments_cd_gif),
                                        modifier = Modifier.weight(1f).height(100.dp).clickable { choose(gif) },
                                        contentScale = ContentScale.Fit,
                                        shape = RoundedCornerShape(6.dp),
                                    )
                                }
                                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveReportSheet(close: () -> Unit, report: (String, String) -> Unit) {
    val reasons = listOf(
        "Spam or scam" to CorusStrings.report_reason_spam,
        "Harassment or bullying" to CorusStrings.report_reason_harassment,
        "Hate speech" to CorusStrings.report_reason_hate,
        "Nudity or sexual content" to CorusStrings.report_reason_nudity,
        "Violence or threats" to CorusStrings.report_reason_violence,
        "False information" to CorusStrings.report_reason_false_info,
        "Intellectual property violation" to CorusStrings.report_reason_ip_violation,
        "Other" to CorusStrings.report_reason_other,
    )
    var reason by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }
    LiveSheet(stringResource(CorusStrings.corus_live_report_room), close, large = true) {
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            reasons.forEach { (option, label) ->
                Row(Modifier.fillMaxWidth().clickable { reason = option }, verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(reason == option, { reason = option })
                    LiveText(stringResource(label))
                }
            }
            LiveSearchField(details, stringResource(R.string.live_additional_details)) { details = limitLiveCharacters(it, 500) }
        }
        LivePrimary(stringResource(R.string.live_submit_report), reason.isNotEmpty()) { report(reason, details) }
    }
}

@Composable
private fun LiveRoomEffects(effect: String) {
    Box(Modifier.fillMaxSize()) {
        when (effect) {
            "rain" -> RainEffectView(
                RainIntensity.MEDIUM, Modifier.alpha(0.5f), windAngleDegrees = 5f, particleDensity = 0.6875f,
                fallSpeedScale = 0.91f, startsFilled = true,
            )
            "snow" -> SnowEffectView(
                SnowIntensity.MEDIUM, Modifier.alpha(0.8f), particleDensity = 0.8f, startsFilled = true,
            )
            "slow", "disco", "party" -> {
                val intensity = when (effect) {
                    "slow" -> DiscoIntensity.LIGHT
                    "disco" -> DiscoIntensity.DISCO_BALL
                    else -> DiscoIntensity.DANCE_PARTY
                }
                DiscoScrim(intensity, Modifier.fillMaxSize())
                DiscoEffectView(intensity, Modifier.fillMaxSize())
            }
        }
    }
}

internal val LiveRed: Color
    @Composable get() = if (fm.corus.android.ui.theme.LocalCorusDarkTheme.current) Color(0xFFFF6169) else Color(0xFFC72535)

internal fun showLiveAudioOutput(context: Context) {
    val switched = Build.VERSION.SDK_INT >= 34 && MediaRouter2.getInstance(context).showSystemOutputSwitcher()
    if (!switched) {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS)
        if (intent.resolveActivity(context.packageManager) != null) context.startActivity(intent)
    }
}

internal fun shareLiveLink(context: Context, url: String) {
    if (url.isBlank()) return
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_TEXT, url)
    }, null))
}


@Composable
private fun LiveNowPlayingCredit(track: LiveTrack, revision: Long, showSpotify: Boolean) {
    val nowPlaying = stringResource(CorusStrings.full_player_queue_now_playing)
    val name = track.requestedBy?.username?.trim()?.trimStart('@')?.takeIf { it.isNotBlank() }
    val credit = name?.let { stringResource(CorusStrings.live_requested_by, "@$it") }
    val lifecycle by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val active = lifecycle.isAtLeast(Lifecycle.State.RESUMED)
    val reducedMotion = rememberReducedMotion()
    var showCredit by remember(revision, track.id, track.song.source, credit) { mutableStateOf(false) }
    LaunchedEffect(revision, track.id, track.song.source, credit, active) {
        showCredit = false
        if (credit != null && active) {
            while (true) {
                delay(4500)
                showCredit = !showCredit
            }
        }
    }
    val alpha by animateFloatAsState(
        if (credit != null && showCredit) 1f else 0f,
        tween(if (reducedMotion) 0 else 300), label = "Live request credit",
    )
    Box(Modifier.fillMaxWidth().clearAndSetSemantics {
        contentDescription = listOfNotNull(nowPlaying, "Spotify".takeIf { showSpotify }, credit).joinToString(" · ")
    }) {
        // The mark is source attribution within the caption, sharing its entire crossfade.
        Row(Modifier.graphicsLayer { this.alpha = 1f - alpha },
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            LiveText(nowPlaying, CorusFont.captionMedium, CorusColors.Secondary, Modifier.weight(1f, fill = false), lines = 1)
            if (showSpotify) {
                // Preserve at least 21 visible display pixels, including the vector's inset.
                val size = maxOf(14.dp, with(LocalDensity.current) { 23.toDp() })
                Icon(painterResource(R.drawable.live_spotify_attribution), contentDescription = null,
                    tint = CorusColors.Secondary,
                    modifier = Modifier.width(size).aspectRatio(236.05f / 225.25f))
            }
        }
        if (credit != null) LiveText(credit, CorusFont.caption, CorusColors.Secondary, Modifier.graphicsLayer { this.alpha = alpha }, lines = 1)
    }
}
