package fm.corus.android.ui.screens.live

import android.os.SystemClock
import androidx.compose.ui.res.stringResource
import fm.corus.android.R
import fm.corus.android.localization.CorusStrings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import fm.corus.android.data.model.TrackSource
import fm.corus.android.domain.collectionArtworkUrl
import fm.corus.android.ui.components.BandcampBadgeOverlay
import fm.corus.android.ui.components.SoundCloudBadgeOverlay
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import java.util.Locale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.data.model.FlairStyle
import fm.corus.android.ui.components.dismissKeyboardOnDownwardDrag
import fm.corus.android.ui.components.UsernameWithFlair
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.exp

private enum class SetupPanel { INFO, QUEUE, INVITE, WELCOME, MIC, NOTIFY }

@Composable
internal fun LiveHostSetup(
    setup: LiveSetup,
    profile: CymbalUser?,
    vm: LiveViewModel,
    busy: LiveProgress?,
    checkingAccess: Boolean,
    roomOpened: Boolean,
    visible: Boolean,
    privateRoomsAvailable: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val editing = setup.schedule?.flag("editing") == true
    val uid = vm.state.value.uid
    var draft by remember(setup.id, uid, editing) { mutableStateOf(setup.takeIf { editing }) }
    LaunchedEffect(vm, setup.id) { vm.preloadSongSuggestions() }
    val holder = androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    androidx.compose.animation.AnimatedContent(
        targetState = draft, modifier = modifier.fillMaxSize(),
        transitionSpec = {
            val direction = if (targetState != null) 1 else -1
            androidx.compose.animation.slideInHorizontally { direction * it } togetherWith
                androidx.compose.animation.slideOutHorizontally { -direction * it }
        }, label = "Schedule navigation",
    ) { snapshot ->
        if (snapshot != null) {
            ScheduledShowEditor(snapshot, profile, vm, visible) {
                if (editing) vm.closeSetup() else draft = null
            }
        } else holder.SaveableStateProvider(setup.id) {
            LiveHostForm(setup, profile, vm, busy, checkingAccess, roomOpened, visible && draft == null,
                privateRoomsAvailable) { draft = setup }
        }
    }
}

@Composable
private fun LiveHostForm(
    setup: LiveSetup, profile: CymbalUser?, vm: LiveViewModel, busy: LiveProgress?,
    checkingAccess: Boolean, roomOpened: Boolean, visible: Boolean, privateRoomsAvailable: Boolean,
    openEditor: () -> Unit,
) {
    var panel by remember(setup.id) { mutableStateOf<SetupPanel?>(null) }

    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val close = {
        focus.clearFocus()
        keyboard?.hide()
        vm.closeSetup()
    }
    BackHandler(enabled = visible && panel == null) {
        if (busy == null && !roomOpened) close()
    }
    LaunchedEffect(roomOpened, busy) {
        if (roomOpened && busy == null) vm.closeSetup()
    }

    Column(
        Modifier.fillMaxSize().background(CorusColors.Background)
            .statusBarsPadding().navigationBarsPadding().imePadding()
            .dismissKeyboardOnDownwardDrag(),
        // Pull the preview caption toward the title without clipping it inside the scroll view.
        verticalArrangement = Arrangement.spacedBy(if (setup.freeShow) (-6).dp else 0.dp),
    ) {
        if (busy != null || roomOpened) {
            LiveLoading(busy ?: LiveProgress.STARTING, setup.queue.firstOrNull())
        } else {
            Box(
                Modifier.fillMaxWidth().padding(top = 4.dp).height(56.dp).padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                LiveText(stringResource(CorusStrings.corus_live_go_live), CorusFont.screenTitle)
                TextButton(onClick = close, enabled = visible, modifier = Modifier.align(Alignment.CenterEnd)) {
                    LiveText(stringResource(CorusStrings.common_cancel), CorusFont.body, CorusColors.Secondary)
                }
            }
            Column(
                Modifier.weight(1f).widthIn(max = 480.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
                    .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            ) {
                if (setup.freeShow) {
                    LiveText(
                        stringResource(CorusStrings.corus_live_free_show),
                        CorusFont.body.copy(fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.Center),
                        CorusColors.Secondary, Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    )
                }
                val avatarSize by animateDpAsState(
                    if (setup.invitees.size > 1) 48.dp else 56.dp,
                    animationSpec = tween(250),
                    label = "DJ avatar size",
                )
                val showsInvite = setup.invitees.size < LIVE_MAX_GUEST_DJS
                val usesFourSlots = setup.invitees.size + (if (showsInvite) 1 else 0) == LIVE_MAX_GUEST_DJS
                Spacer(Modifier.height(32.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (usesFourSlots) 8.dp else 20.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.Top,
                ) {
                    val slot = if (usesFourSlots) Modifier.weight(1f) else Modifier
                    Column(slot.animateLineupPlacement(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(contentAlignment = Alignment.BottomCenter) {
                            LiveAvatar(LivePerson(profile?.id.orEmpty(), profile?.username.orEmpty(), profile?.avatarURL),
                                avatarSize, ring = true)
                            if (setup.queue.isNotEmpty()) {
                                LiveText(
                                    stringResource(CorusStrings.corus_live_ready).uppercase(Locale.getDefault()),
                                    CorusFont.caption.copy(
                                        fontSize = 10.sp, lineHeight = 12.sp,
                                        fontWeight = FontWeight.Black, letterSpacing = 0.3.sp,
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.offset(y = 4.dp)
                                        .background(Color(0xFF4774CA), CircleShape)
                                        .border(1.dp, CorusColors.Background, CircleShape)
                                        .padding(horizontal = 6.dp, vertical = 2.dp),
                                    lines = 1,
                                )
                            }
                        }
                        LiveText(profile?.username?.let { "@${it.removePrefix("@")}" }.orEmpty(), CorusFont.usernameLarge, lines = 1)
                    }
                    setup.invitees.forEach { person ->
                        key(person.uid) {
                            val opacity = remember { Animatable(0f) }
                            LaunchedEffect(Unit) { opacity.animateTo(1f, tween(250)) }
                            Column(
                                slot.widthIn(max = 83.dp).animateLineupPlacement()
                                    .graphicsLayer { alpha = opacity.value }
                                    .clickable { panel = SetupPanel.INVITE },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(Modifier.size(avatarSize + 8.dp), contentAlignment = Alignment.Center) {
                                    LiveAvatar(person, avatarSize)
                                    val removeLabel = stringResource(R.string.live_remove_dj_invite, person.username)
                                    Box(
                                        Modifier.align(Alignment.TopEnd)
                                            .size(48.dp)
                                            .clickable(role = Role.Button) {
                                                vm.editSetup { copy(invitees = invitees.filterNot { it.uid == person.uid }) }
                                            }
                                            .semantics { contentDescription = removeLabel },
                                        contentAlignment = Alignment.TopEnd,
                                    ) {
                                        Box(
                                            Modifier.size(24.dp).background(CorusColors.SheetControlBackground, CircleShape)
                                                .border(1.dp, CorusColors.Background, CircleShape),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Default.Close, null, tint = CorusColors.Secondary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                LiveText("@${person.username}", CorusFont.usernameLarge, lines = 1)
                            }
                        }
                    }
                    if (showsInvite) {
                        Column(
                            slot.animateLineupPlacement().clickable { panel = SetupPanel.INVITE },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(Modifier.padding(4.dp).size(avatarSize).clip(CircleShape).background(CorusColors.SheetControlBackground),
                                contentAlignment = Alignment.Center) {
                                Icon(Icons.Default.Add, null, tint = CorusColors.Secondary, modifier = Modifier.size(21.dp))
                            }
                            LiveText(stringResource(R.string.live_invite_dj), CorusFont.usernameLarge, CorusColors.Secondary, lines = 1)
                        }
                    }
                }
                AnimatedVisibility(
                    visible = setup.invitees.isNotEmpty(),
                    modifier = Modifier.align(Alignment.CenterHorizontally),
                    enter = fadeIn(tween(250)) + expandVertically(tween(250)),
                    exit = fadeOut(tween(250)) + shrinkVertically(tween(250)),
                ) {
                    LiveText(stringResource(R.string.live_dj_invites_will_send_when_you_go_live), CorusFont.caption, CorusColors.Secondary,
                        Modifier.padding(top = 7.dp))
                }
                Spacer(Modifier.height(24.dp))
                BasicTextField(
                    setup.title, { value -> vm.editSetup { copy(title = limitLiveCharacters(value, LIVE_ROOM_TITLE_LIMIT)) } },
                    Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(bottom = 8.dp),
                    singleLine = true, textStyle = CorusFont.songTitleLarge.copy(color = CorusColors.Text),
                    cursorBrush = SolidColor(CorusColors.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focus.clearFocus() }),
                    decorationBox = { input ->
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                            if (setup.title.isEmpty()) LiveText(stringResource(R.string.live_room_title_field), CorusFont.songTitleLarge, CorusColors.Secondary.copy(alpha = .52f))
                            input()
                        }
                    },
                )
                HorizontalDivider(color = CorusColors.Secondary.copy(alpha = .18f))
                Spacer(Modifier.height(24.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(CorusColors.SheetControlBackground)
                        .clickable {
                            focus.clearFocus()
                            vm.editSetup { copy(loadingFirstSong = false) }
                            panel = SetupPanel.QUEUE
                        }.padding(16.dp),
                ) {
                    Column(Modifier.fillMaxWidth().padding(end = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                        LiveText(stringResource(CorusStrings.corus_live_set_queue), CorusFont.username)
                        val first = setup.queue.firstOrNull()
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (setup.loadingFirstSong) {
                                Box(
                                    Modifier.size(64.dp).background(
                                        CorusColors.Accent.copy(alpha = .12f), RoundedCornerShape(8.dp),
                                    ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    CircularProgressIndicator(Modifier.size(24.dp), color = CorusColors.Accent, strokeWidth = 2.dp)
                                }
                            } else {
                                LiveArtwork(setup.firstSongArtwork, 64.dp)
                            }
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (first != null) LiveText(stringResource(CorusStrings.corus_live_first_song), CorusFont.caption, CorusColors.Secondary)
                                val firstSongLabel = if (setup.loadingFirstSong) R.string.live_loading_first_song
                                    else CorusStrings.corus_live_pick_your_first_song
                                LiveText(first?.song?.name ?: stringResource(firstSongLabel), CorusFont.bodyMedium, lines = 1)
                                LiveText(first?.song?.artistName ?: stringResource(CorusStrings.corus_live_you_can_change_your_queue_while_live),
                                    CorusFont.caption, CorusColors.Secondary, lines = 2)
                            }
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = CorusColors.Secondary,
                        modifier = Modifier.align(Alignment.CenterEnd).size(16.dp))
                }
                Spacer(Modifier.height(24.dp))
                LiveSetupOption(stringResource(R.string.live_room_info), Icons.Outlined.Info, setup.roomDescription.isNotBlank()) {
                    focus.clearFocus(); panel = SetupPanel.INFO
                }
                HorizontalDivider(Modifier.padding(start = 40.dp), color = CorusColors.Secondary.copy(alpha = .25f))
                LiveSetupOption(stringResource(CorusStrings.corus_live_welcome_message), Icons.Default.GraphicEq, setup.welcome != null) {
                    focus.clearFocus(); panel = SetupPanel.WELCOME
                }
                HorizontalDivider(Modifier.padding(start = 40.dp), color = CorusColors.Secondary.copy(alpha = .25f))
                LiveSetupOption(stringResource(CorusStrings.corus_live_notify_followers), Icons.Outlined.NotificationsNone, setup.notifyFollowers) {
                    focus.clearFocus(); panel = SetupPanel.NOTIFY
                }
                if (privateRoomsAvailable && setup.schedule == null) {
                    val privateRoomLabel = stringResource(R.string.live_private_room)
                    val requiresClub = !checkingAccess && !setup.publicHostingAllowed
                    HorizontalDivider(Modifier.padding(start = 40.dp), color = CorusColors.Secondary.copy(alpha = .25f))
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(vertical = if (requiresClub) 16.dp else 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
                            Icon(Icons.Outlined.Lock, null, tint = CorusColors.Secondary, modifier = Modifier.size(19.dp))
                        }
                        Column(
                            Modifier.weight(1f).then(
                                if (requiresClub) Modifier.heightIn(min = 48.dp)
                                    .clickable(role = androidx.compose.ui.semantics.Role.Button, onClick = vm::requestHostingUpgrade)
                                else Modifier
                            ),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            LiveText(privateRoomLabel, CorusFont.bodyMedium)
                            LiveText(stringResource(R.string.live_private_room_description), CorusFont.caption, CorusColors.Secondary)
                            if (requiresClub) {
                                LiveText(stringResource(fm.corus.android.localization.CorusStrings.live_public_rooms_require_club), CorusFont.caption, CorusColors.Accent)
                            }
                        }
                        Switch(
                            modifier = Modifier.semantics { contentDescription = privateRoomLabel },
                            checked = setup.isPrivate,
                            onCheckedChange = vm::setSetupPrivacy,
                            enabled = !checkingAccess,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = CorusColors.Background,
                                checkedTrackColor = CorusColors.Accent,
                                uncheckedThumbColor = CorusColors.Background,
                                uncheckedTrackColor = CorusColors.Tertiary,
                                uncheckedBorderColor = CorusColors.Tertiary,
                            ),
                        )
                    }
                }
                HorizontalDivider(Modifier.padding(start = 40.dp), color = CorusColors.Secondary.copy(alpha = .25f))
                LiveSetupOption(stringResource(CorusStrings.corus_live_test_microphone), Icons.Outlined.Mic, setup.micTested) {
                    focus.clearFocus(); panel = SetupPanel.MIC
                }
            }
            val editing = setup.schedule?.flag("editing") == true
            val uid = vm.state.value.uid
            val showSchedule = vm.shows.enabled(uid) && (editing ||
                (setup.schedule == null && setup.publicHostingAllowed && !setup.isPrivate && vm.shows.hostResolved))
            Column(
                Modifier.widthIn(max = 480.dp).fillMaxWidth().align(Alignment.CenterHorizontally)
                    .padding(horizontal = 20.dp)
                    .padding(top = 20.dp, bottom = if (showSchedule) 4.dp else 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!editing) {
                    LivePrimary(stringResource(CorusStrings.corus_live_go_live), setup.queue.isNotEmpty() && !checkingAccess && visible) {
                        focus.clearFocus()
                        vm.start()
                    }
                }
                if (showSchedule) {
                    val existing = vm.shows.mine
                    TextButton(
                        onClick = {
                            focus.clearFocus()
                            keyboard?.hide()
                            if (existing == null && setup.freeShow) vm.requestHostingUpgrade()
                            else if (existing == null) openEditor() else {
                                vm.closeSetup()
                                vm.shows.source = "own_show"
                                vm.shows.token = existing.text("id")
                            }
                        },
                        enabled = visible,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        LiveText(stringResource(if (existing == null) CorusStrings.schedule_schedule
                            else CorusStrings.schedule_view_scheduled_show), CorusFont.body, CorusColors.Accent)
                    }
                }
            }
        }
    }

    val queueState by vm.state.collectAsState()
    if (visible && busy == null && !roomOpened && panel == null && queueState.draftSpotifyWarningSetupID == setup.id) {
        queueState.draftSpotifyWarnings.firstOrNull()?.let { warning ->
            LiveSpotifyWarningSheet(
                track = warning,
                close = { vm.answerDraftSpotifyWarning(remove = false) },
                onRemove = { vm.answerDraftSpotifyWarning(remove = true) },
            )
        }
    }
    val closePanel = { panel = null }
    when (panel.takeIf { visible }) {
        SetupPanel.INFO -> LiveRoomInfoSheet(
            setup.title, setup.roomDescription, "", true, closePanel,
        ) { title, description ->
            vm.editSetup { copy(title = title, roomDescription = description) }
        }
        SetupPanel.QUEUE -> LiveSetupQueueEditor(
            initial = setup.queue,
            onDone = { tracks -> vm.editSetup { copy(queue = tracks) }; closePanel() },
            vm = vm,
        )
        SetupPanel.INVITE -> LivePersonPicker(setup.invitees, vm, closePanel, setup = true) { selected ->
            vm.editSetup { copy(invitees = selected) }
        }
        SetupPanel.MIC, SetupPanel.WELCOME -> LiveMicrophone(
            welcome = panel == SetupPanel.WELCOME, initial = setup.welcome, close = closePanel,
        ) { recording ->
            if (panel == SetupPanel.WELCOME) vm.editSetup { copy(welcome = recording, micTested = recording != null || micTested) }
            else vm.editSetup { copy(micTested = true) }
            closePanel()
        }
        SetupPanel.NOTIFY -> LiveSheet(stringResource(CorusStrings.corus_live_notify_followers), closePanel) {
            val messagePlaceholder = stringResource(R.string.live_notification_message_placeholder)
            val sheetFocus = LocalFocusManager.current
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiveText(stringResource(CorusStrings.corus_live_notify_followers), modifier = Modifier.weight(1f))
                Switch(
                    checked = setup.notifyFollowers,
                    onCheckedChange = { enabled -> vm.editSetup { copy(notifyFollowers = enabled) } },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = CorusColors.Background,
                        checkedTrackColor = CorusColors.Accent,
                        uncheckedThumbColor = CorusColors.Background,
                        uncheckedTrackColor = CorusColors.Tertiary,
                        uncheckedBorderColor = CorusColors.Tertiary,
                    ),
                )
            }
            LiveText(
                stringResource(if (setup.isPrivate && setup.notifyFollowers) R.string.live_private_notify_followers_description else R.string.live_notify_followers_description),
                CorusFont.caption, CorusColors.Secondary,
            )
            Column(
                Modifier.fillMaxWidth().background(CorusColors.CardBackground, RoundedCornerShape(12.dp)).padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                LiveText("CORUS", CorusFont.caption, CorusColors.Secondary)
                LiveText(
                    stringResource(R.string.live_notification_preview_title, "@${profile?.username.orEmpty()}"),
                    CorusFont.username,
                )
                BasicTextField(
                    value = setup.notificationMessage,
                    onValueChange = { message -> vm.editSetup { copy(notificationMessage = limitLiveCharacters(message, 140)) } },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp).semantics {
                        contentDescription = messagePlaceholder
                    },
                    textStyle = CorusFont.body.copy(color = CorusColors.Text),
                    cursorBrush = SolidColor(CorusColors.Accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { sheetFocus.clearFocus() }),
                    decorationBox = { input ->
                        Box(Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                            if (setup.notificationMessage.isEmpty()) LiveText(messagePlaceholder, color = CorusColors.Secondary)
                            input()
                        }
                    },
                )
                LiveText("${setup.notificationMessage.codePointCount(0, setup.notificationMessage.length)}/140",
                    CorusFont.caption, CorusColors.Secondary, modifier = Modifier.align(Alignment.End))
            }
        }
        null -> Unit
    }
}

internal const val LIVE_ROOM_TITLE_LIMIT = 32
internal const val LIVE_MAX_GUEST_DJS = 3

@Composable
private fun Modifier.animateLineupPlacement(): Modifier {
    var initialX by remember { mutableStateOf<Int?>(null) }
    var placedOffset by remember { mutableIntStateOf(0) }
    val animatedOffset by animateIntAsState(placedOffset, tween(250), label = "DJ lineup position")
    return onPlaced { coordinates ->
        val x = coordinates.positionInParent().x.roundToInt()
        if (initialX == null) initialX = x
        placedOffset = x - (initialX ?: x)
    }.graphicsLayer {
        translationX = (animatedOffset - placedOffset).toFloat()
    }
}

internal fun limitLiveCharacters(value: String, max: Int): String {
    val boundary = android.icu.text.BreakIterator.getCharacterInstance()
    boundary.setText(value)
    repeat(max) { if (boundary.next() == android.icu.text.BreakIterator.DONE) return value }
    return value.substring(0, boundary.current())
}

internal val LiveLoadingArtworkSize = 132.dp

internal val LiveTrack.loadingArtworkUrl: String?
    get() = (song.albumArtLargeURL?.takeIf(String::isNotBlank) ?: song.albumArtURL?.takeIf(String::isNotBlank))
        ?.let(::collectionArtworkUrl)

@Composable
internal fun LiveLoading(
    progress: LiveProgress,
    track: LiveTrack? = null,
    roomTitle: String? = null,
    joinReady: Boolean = false,
) {
    val tuning = progress == LiveProgress.TUNING
    val titleTravel = with(LocalDensity.current) { 6.dp.roundToPx() }
    var startupTarget by remember { mutableFloatStateOf(if (progress == LiveProgress.PREPARING) .2f else .7f) }
    LaunchedEffect(progress) {
        startupTarget = if (progress == LiveProgress.PREPARING) .2f else maxOf(startupTarget, .7f)
        if (progress == LiveProgress.STARTING_SPOTIFY || progress == LiveProgress.STARTING_APPLE_MUSIC) {
            // Keep the playback wait moving without implying startup has finished.
            val began = SystemClock.elapsedRealtime()
            while (true) {
                delay(100)
                val elapsedSeconds = (SystemClock.elapsedRealtime() - began) / 1000.0
                startupTarget = maxOf(startupTarget, (.7 + .24 * (1 - exp(-elapsedSeconds / 3))).toFloat())
            }
        }
    }
    val progressFraction by animateFloatAsState(
        targetValue = startupTarget,
        animationSpec = tween(220),
        label = "Live startup progress",
    )
    Column(
        Modifier.fillMaxSize().background(
            Brush.radialGradient(listOf(CorusColors.Accent.copy(alpha = .24f), Color.Transparent)),
        ).padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp, Alignment.CenterVertically),
    ) {
        if (tuning) {
            LiveJoiningRecordArtwork(track?.loadingArtworkUrl)
        } else {
            LiveArtwork(track?.loadingArtworkUrl, LiveLoadingArtworkSize, showPlaceholderWhileLoading = true)
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (tuning) 5.dp else 7.dp),
        ) {
            AnimatedContent(
                targetState = progress,
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    (slideInVertically(tween(240)) { titleTravel } + fadeIn(tween(240))) togetherWith
                        (slideOutVertically(tween(180)) { -titleTravel } + fadeOut(tween(180)))
                },
                label = "Live startup message",
            ) { stage ->
                val message = when (stage) {
                    LiveProgress.TUNING -> stringResource(CorusStrings.corus_live_tuning_in)
                    LiveProgress.PREPARING -> stringResource(CorusStrings.corus_live_getting_ready)
                    LiveProgress.CUEING -> stringResource(CorusStrings.corus_live_cueing_first_song)
                    LiveProgress.STARTING_SPOTIFY -> stringResource(R.string.live_starting_spotify)
                    LiveProgress.STARTING_APPLE_MUSIC -> stringResource(R.string.live_starting_apple_music)
                    LiveProgress.STARTING -> stringResource(CorusStrings.corus_live_going_live)
                }
                Text(
                    message,
                    color = CorusColors.Text,
                    style = CorusFont.songTitleLarge.copy(textAlign = TextAlign.Center),
                    maxLines = 2,
                )
            }
            if (tuning) {
                roomTitle?.let { LiveText(it, CorusFont.username, lines = 1) }
            }
            track?.let { LiveText("${it.song.name} · ${it.song.artistName}", color = CorusColors.Secondary, lines = 2) }
        }
        val tuningFraction = if (tuning) {
            val fraction = remember { Animatable(0f) }
            LaunchedEffect(joinReady) {
                if (joinReady) {
                    fraction.animateTo(1f, tween(LiveJoinFinishMs - 40, easing = LinearEasing))
                } else {
                    fraction.animateTo(.9f, tween(LiveJoinMinimumMs - LiveJoinFinishMs, easing = LinearEasing))
                }
            }
            fraction
        } else null
        LinearProgressIndicator(
            progress = { tuningFraction?.value ?: progressFraction },
            modifier = Modifier.width(224.dp), color = CorusColors.Accent,
            gapSize = 0.dp,
            drawStopIndicator = {},
        )
    }
}

@Composable
internal fun LiveSetupQueueEditor(
    initial: List<LiveTrack>,
    vm: LiveViewModel,
    onDone: (List<LiveTrack>) -> Unit,
    limit: Int = 50,
) {
    val queue = remember { mutableStateListOf<LiveTrack>().apply { addAll(initial.drop(1)) } }
    var first by remember { mutableStateOf(initial.firstOrNull()) }
    var pickSong by remember { mutableStateOf<Boolean?>(null) }
    var importing by remember { mutableStateOf(false) }
    val selection = listOfNotNull(first) + queue
    val queueConfirmation = rememberLiveSpotifyQueueConfirmation(vm,
        checkAvailability = false,
        onRemove = { tracks ->
            val ids = tracks.map { it.id }.toSet()
            queue.removeAll { it.id in ids }
            if (first?.id in ids) first = null
        },
        isQueued = { track -> first?.id == track.id || queue.any { it.id == track.id } },
    ) { tracks ->
        if (first == null && tracks.isNotEmpty()) {
            first = tracks.first()
            queue.addAll(tracks.drop(1))
        } else queue.addAll(tracks)
    }
    val commit = { onDone(listOfNotNull(first) + queue) }
    val rowPadding = Modifier.padding(horizontal = 20.dp)
    LiveSheet(
        stringResource(CorusStrings.corus_live_set_queue),
        commit,
        large = true,
        done = commit,
        sheetToolbar = true,
        horizontalContentPadding = 0.dp,
    ) {
        val dragPreview = remember { mutableStateOf<LiveQueueDrag?>(null) }
        val animateRemoval = rememberLiveQueueRemoval(queue.toList())
        LazyColumn(
            Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(top = 36.dp),
        ) {
            item {
                Column(rowPadding) {
                    LiveText(stringResource(CorusStrings.corus_live_first_song), CorusFont.username)
                    Spacer(Modifier.height(16.dp))
                }
                if (first == null) QueueAddMusic(Icons.Default.MusicNote) { pickSong = true }
                Column(rowPadding) {
                    first?.let { track ->
                        var menu by remember { mutableStateOf(false) }
                        LiveTrackRow(track, onTrack = { pickSong = true }, handle = {
                            Box {
                                LiveIconButton(Icons.Default.MoreHoriz, stringResource(CorusStrings.corus_live_first_song), { menu = true })
                                DropdownMenu(menu, { menu = false }, containerColor = CorusColors.SheetControlBackground) {
                                    DropdownMenuItem(text = { LiveText(stringResource(CorusStrings.corus_live_choose_song)) }, onClick = { menu = false; pickSong = true })
                                    DropdownMenuItem(text = { LiveText(stringResource(CorusStrings.concert_remove)) }, onClick = { menu = false; first = null })
                                }
                            }
                        })
                    }
                    HorizontalDivider(Modifier.padding(start = 56.dp), color = CorusColors.Divider)
                    Spacer(Modifier.height(32.dp))
                }
            }
            item {
                LiveText(stringResource(CorusStrings.full_player_queue_title), CorusFont.username, modifier = rowPadding)
                Spacer(Modifier.height(16.dp))
            }
            setupQueueRows(queue, dragPreview, animateRemoval)
            if (selection.size < limit) {
                item {
                    QueueAddMusic(Icons.Default.QueueMusic) { pickSong = false }
                    HorizontalDivider(rowPadding.padding(start = 56.dp), color = CorusColors.Divider)
                }
                item {
                    val tint = if (LocalCorusDarkTheme.current) Color(0xFF98BAFF) else Color(0xFF3A6BB9)
                    Row(
                        rowPadding.fillMaxWidth().padding(top = 18.dp).clip(CircleShape)
                            .background(CorusColors.Accent.copy(alpha = .13f)).clickable { importing = true }
                            .heightIn(min = 44.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.Link, null, tint = tint, modifier = Modifier.size(18.dp))
                        LiveText(stringResource(R.string.live_import_playlist), CorusFont.body.copy(fontWeight = FontWeight.Bold), tint)
                    }
                }
            }
            item {
                LiveText(
                    stringResource(CorusStrings.corus_live_you_can_change_your_queue_while_live),
                    CorusFont.caption, CorusColors.Secondary, rowPadding.padding(vertical = 18.dp),
                )
                HorizontalDivider(rowPadding, color = CorusColors.Divider)
            }
        }
    }
    pickSong?.let { firstSlot ->
        LiveSongPicker(
            if (firstSlot) stringResource(CorusStrings.corus_live_choose_song) else stringResource(CorusStrings.full_player_queue_title),
            vm,
            close = { pickSong = null },
            queued = if (firstSlot) emptyList() else selection,
            canAdd = firstSlot || selection.size < limit,
            editableQueue = if (firstSlot) null else queue,
            checkSpotifyLocally = false,
        ) { track ->
            if (firstSlot) {
                queue.removeAll { it.id == track.id || (track.song.isrc != null && track.song.isrc == it.song.isrc) }
                first = track
                pickSong = null
            } else if (selection.size < limit &&
                selection.none { it.id == track.id || (track.song.isrc != null && track.song.isrc == it.song.isrc) }
            ) queue.add(track)
        }
    }
    if (importing) LivePlaylistPicker(vm, selection, limit - selection.size, { importing = false }, queueConfirmation = queueConfirmation) { tracks ->
        if (first == null && tracks.isNotEmpty()) {
            first = tracks.first()
            queue.addAll(tracks.drop(1))
        } else queue.addAll(tracks)
        importing = false
    }
}

private fun LazyListScope.setupQueueRows(queue: SnapshotStateList<LiveTrack>, dragPreview: MutableState<LiveQueueDrag?>, animateRemoval: Boolean) {
    items(queue.size, key = { "setup-queue:${queue[it].id}" }) { index ->
        LiveQueueReorderRow(
            index, queue.size, 70.dp,
            move = { destination -> queue.add(destination, queue.removeAt(index)) },
            modifier = Modifier.animateItem(fadeInSpec = null, placementSpec = if (animateRemoval) tween(180) else null, fadeOutSpec = tween(180)),
            dragPreview = dragPreview,
        ) { handle ->
            LiveTrackRow(
                queue[index], Icons.Default.Close, stringResource(R.string.live_remove_queue_song),
                action = { queue.removeAt(index) }, handle = handle, queueStyle = true,
                queueActions = { LiveQueueActionsMenu(index, moveToTop = { queue.add(0, queue.removeAt(index)) }, remove = { queue.removeAt(index) }) },
                modifier = Modifier.padding(start = 20.dp, end = 12.dp),
            )
        }
    }
}

@Composable
private fun QueueAddMusic(icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).heightIn(min = 72.dp)
            .padding(horizontal = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(44.dp).clip(RoundedCornerShape(7.dp)).background(CorusColors.SheetControlBackground),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = CorusColors.Secondary, modifier = Modifier.size(22.dp))
        }
        LiveText(stringResource(CorusStrings.corus_live_add_music), CorusFont.bodyMedium, modifier = Modifier.weight(1f))
        Icon(Icons.Default.AddCircle, null, tint = CorusColors.Accent, modifier = Modifier.size(24.dp))
    }
}

@Composable
internal fun LiveTrackRow(
    track: LiveTrack,
    icon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    label: String = "",
    action: () -> Unit = {},
    onTrack: (() -> Unit)? = null,
    handle: @Composable (() -> Unit)? = null,
    queueStyle: Boolean = false,
    modifier: Modifier = Modifier,
    artworkSize: Dp = 44.dp,
    itemSpacing: Dp = 10.dp,
    showLikes: Boolean = false,
    saveCount: Int = 0,
    showDJCredit: Boolean = false,
    actionEnabled: Boolean = true,
    queueActions: @Composable (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth().heightIn(min = if (queueStyle) 70.dp else 57.dp)
            .then(if (onTrack == null) Modifier else Modifier.clickable(onClick = onTrack)),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(itemSpacing),
    ) {
        LiveArtwork(track.song.albumArtURL ?: track.song.albumArtLargeURL, artworkSize)
        Column(Modifier.weight(1f)) {
            LiveText(track.song.name, if (queueStyle) CorusFont.body else CorusFont.songTitle, lines = 1)
            LiveText(track.song.artistName, CorusFont.caption, CorusColors.Secondary, lines = 1)
        }
        if (showLikes) {
            track.likes?.takeIf { it > 0 }?.let { likes ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.semantics(mergeDescendants = true) {},
                ) {
                    Icon(Icons.Default.Favorite, stringResource(R.string.likes_title),
                        tint = CorusColors.Secondary, modifier = Modifier.size(11.dp))
                    LiveText(likes.toString(), CorusFont.caption, CorusColors.Secondary)
                }
            }
        }
        if (saveCount > 0) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.semantics(mergeDescendants = true) {},
            ) {
                Icon(Icons.Default.Bookmark, stringResource(CorusStrings.live_song_save_count, saveCount.toString()),
                    tint = CorusColors.Secondary, modifier = Modifier.size(11.dp))
                LiveText(saveCount.toString(), CorusFont.caption, CorusColors.Secondary)
            }
        }
        if (showDJCredit && track.playedBy != null) {
            val dj = track.playedBy
            val credit = stringResource(CorusStrings.corus_live_picked_by, "@${dj.username.removePrefix("@")}")
            LiveAvatar(dj, 24.dp, modifier = Modifier.clearAndSetSemantics { contentDescription = credit })
        }
        if (icon != null || handle != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (queueActions != null) queueActions()
                else if (icon != null) LiveIconButton(
                    icon, label, action, enabled = actionEnabled, glyphSize = if (queueStyle) 18.dp else 24.dp,
                )
                handle?.invoke()
            }
        }
    }
}

@Composable
internal fun LiveSongPicker(
    title: String,
    vm: LiveViewModel,
    close: () -> Unit,
    queued: List<LiveTrack> = emptyList(),
    canAdd: Boolean = true,
    editableQueue: SnapshotStateList<LiveTrack>? = null,
    checkSpotifyLocally: Boolean = true,
    prepareBeforeChoosing: Boolean = true,
    choose: (LiveTrack) -> Unit,
) {
    LiveSheet(title, close, large = true, done = close, dismissKeyboardFromHeader = true, horizontalContentPadding = 0.dp) {
        val dragPreview = remember { mutableStateOf<LiveQueueDrag?>(null) }
        val animateRemoval = rememberLiveQueueRemoval(editableQueue?.toList() ?: emptyList())
        LiveSongPickerContent(vm, choose, queued = queued, canAdd = canAdd, horizontalPadding = 20.dp,
            checkSpotifyLocally = checkSpotifyLocally,
            prepareBeforeChoosing = prepareBeforeChoosing,
            remove = editableQueue?.let { queue -> { tracks -> queue.removeAll { entry -> tracks.any { it.id == entry.id } } } },
        ) {
            if (editableQueue != null) {
                item(key = "setup-queue:heading") {
                    val queueTitle = stringResource(CorusStrings.full_player_queue_title).uppercase(Locale.getDefault())
                    Column(Modifier.padding(horizontal = 20.dp)) {
                        LiveText(
                            "$queueTitle · ${editableQueue.size}", CorusFont.caption, CorusColors.Secondary,
                            modifier = Modifier.padding(top = 16.dp, bottom = 12.dp),
                        )
                        if (editableQueue.isEmpty()) {
                            LiveText(stringResource(R.string.live_add_songs_to_your_queue), color = CorusColors.Secondary)
                        }
                    }
                }
                setupQueueRows(editableQueue, dragPreview, animateRemoval)
            }
        }
    }
}

internal val LiveSongPickerArtworkSize = 48.dp
internal const val LIVE_SONG_SUGGESTION_BATCH_SIZE = 4

@Composable
internal fun ColumnScope.LiveSongPickerContent(
    vm: LiveViewModel,
    choose: (LiveTrack) -> Unit,
    queued: List<LiveTrack> = emptyList(),
    canAdd: Boolean = true,
    horizontalPadding: Dp = 0.dp,
    prepareBeforeChoosing: Boolean = true,
    checkSpotifyLocally: Boolean = true,
    remove: ((List<LiveTrack>) -> Unit)? = null,
    queueConfirmation: LiveSpotifyQueueConfirmation? = null,
    afterSearch: @Composable (String) -> Unit = {},
    queueContent: LazyListScope.() -> Unit = {},
) {
    val songsLoadFailedText = stringResource(R.string.live_couldnt_load_songs_try_again)
    val unavailableTrackText = stringResource(R.string.live_this_track_is_unavailable_for_live)
    val previewFailedText = stringResource(R.string.live_couldnt_preview_this_song)
    var query by remember { mutableStateOf("") }
    var tracks by remember { mutableStateOf<List<LiveTrack>>(emptyList()) }
    val state by vm.state.collectAsState()
    val suggestions = state.songSuggestions
    var recentLimit by remember(state.uid) { mutableIntStateOf(LIVE_SONG_SUGGESTION_BATCH_SIZE) }
    var savedLimit by remember(state.uid) { mutableIntStateOf(LIVE_SONG_SUGGESTION_BATCH_SIZE) }
    var loading by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var nextOffset by remember { mutableStateOf<Int?>(null) }
    var adding by remember { mutableStateOf<String?>(null) }
    var trackError by remember { mutableStateOf<String?>(null) }
    var playing by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    var preview by remember { mutableStateOf<ExoPlayer?>(null) }
    val scope = rememberCoroutineScope()
    var previewJob by remember { mutableStateOf<Job?>(null) }
    fun stopPreview() {
        preview?.release()
        preview = null
        playing = null
        vm.setAuditionPlaying(false)
    }
    DisposableEffect(Unit) { onDispose { previewJob?.cancel(); stopPreview() } }
    fun audition(track: LiveTrack) {
        val wasPlaying = playing == track.id
        previewJob?.cancel()
        stopPreview()
        if (wasPlaying) return
        playing = track.id
        previewJob = scope.launch {
            try {
                val url = vm.previewUrl(track) ?: error("Preview unavailable")
                val audio = newLiveStreamPlayer(context)
                preview = audio
                audio.addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (playbackState == Player.STATE_ENDED && preview === audio) stopPreview()
                    }
                    override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                        if (preview === audio) {
                            stopPreview()
                            trackError = previewFailedText
                        }
                    }
                })
                audio.prepareLiveStream(url)
                if (preview === audio) {
                    vm.setAuditionPlaying(true)
                    audio.play()
                    vm.event("preview_started", source = if (vm.state.value.room == null) "host_setup" else "host_room_queue")
                    delay(30_000)
                    if (preview === audio) stopPreview()
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                stopPreview()
                trackError = previewFailedText
            }
        }
    }
    val latestChoose by rememberUpdatedState(choose)
    val latestCanAdd by rememberUpdatedState(canAdd)
    val latestQueue by rememberUpdatedState(queued)
    val spotifyConfirmation = queueConfirmation ?: rememberLiveSpotifyQueueConfirmation(vm,
        checkAvailability = checkSpotifyLocally,
        onRemove = remove,
        isQueued = { track -> latestQueue.any { it.id == track.id } },
    ) { tracks ->
        if (latestCanAdd) tracks.firstOrNull()?.let(latestChoose)
    }
    fun addTrack(track: LiveTrack) {
        if (spotifyConfirmation.busy) return
        if (!prepareBeforeChoosing || !track.playsFromSource) {
            if (latestCanAdd) spotifyConfirmation.add(listOf(track))
            return
        }
        if (adding != null) return
        adding = track.id
        scope.launch {
            try {
                val resolved = vm.prepareQueueTrack(track)
                currentCoroutineContext().ensureActive()
                if (latestCanAdd) spotifyConfirmation.add(listOf(resolved))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                trackError = unavailableTrackText
            } finally {
                adding = null
            }
        }
    }
    trackError?.let { message ->
        AlertDialog(
            onDismissRequest = { trackError = null },
            text = { LiveText(message) },
            confirmButton = {
                TextButton(onClick = { trackError = null }) {
                    LiveText(stringResource(android.R.string.ok))
                }
            },
        )
    }
    LaunchedEffect(vm, state.uid) { vm.preloadSongSuggestions() }
    LaunchedEffect(query, state.access?.sourceTracks) {
        tracks = emptyList()
        nextOffset = null
        failed = false
        if (query.isBlank()) {
            loading = false
            return@LaunchedEffect
        }
        loading = true
        try {
            delay(300)
            var page = vm.search(query.trim())
            while (page.tracks.isEmpty() && page.nextOffset != null) {
                page = vm.search(query.trim(), requireNotNull(page.nextOffset))
            }
            tracks = page.tracks
            nextOffset = page.nextOffset
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            failed = true
        } finally {
            loading = false
        }
    }
    val contentPadding = Modifier.padding(horizontal = horizontalPadding)
    LiveSongPickerSearch(query, contentPadding) { query = it }
    afterSearch(query)
    val browsing = query.isBlank()
    val sections = if (browsing) listOf(
        SongPickerSection("recent", stringResource(R.string.live_recent_coruses), suggestions?.recent.orEmpty(), recentLimit) {
            recentLimit += LIVE_SONG_SUGGESTION_BATCH_SIZE
        },
        SongPickerSection("saved", stringResource(R.string.live_recent_saves), suggestions?.saved.orEmpty(), savedLimit) {
            savedLimit += LIVE_SONG_SUGGESTION_BATCH_SIZE
        },
        SongPickerSection("trending", stringResource(CorusStrings.compose_trending_songs), suggestions?.trending.orEmpty()),
    ) else listOf(SongPickerSection("results", "", tracks))
    // Reset the list for a new search without recreating the focused search field.
    val songListState = key(query.trim()) { rememberLazyListState() }
    LazyColumn(
        Modifier.fillMaxWidth().weight(1f, fill = false).dismissKeyboardOnDownwardDrag(),
        state = songListState,
    ) {
        if (browsing) queueContent()
        if (browsing && sections.all { it.tracks.isEmpty() }) {
            item {
                when {
                    state.songSuggestionsFailed -> TextButton(onClick = { vm.preloadSongSuggestions(force = true) }) {
                        LiveText(stringResource(R.string.live_retry_loading_songs))
                    }
                    suggestions == null -> SongPickerLoadingIndicator()
                    else -> LiveText(stringResource(R.string.live_search_to_find_song), color = CorusColors.Secondary, modifier = contentPadding)
                }
            }
        } else if (!browsing && (loading || failed || tracks.isEmpty())) {
            item {
                if (loading) SongPickerLoadingIndicator()
                else LiveText(
                    if (failed) songsLoadFailedText else stringResource(CorusStrings.search_no_songs_found),
                    color = CorusColors.Secondary,
                    modifier = contentPadding,
                )
            }
        }
        sections.filter { it.tracks.isNotEmpty() }.forEach { section ->
            if (section.title.isNotEmpty()) item(key = "${section.id}:heading") {
                LiveText(
                    section.title.uppercase(Locale.getDefault()), CorusFont.caption, CorusColors.Secondary,
                    modifier = contentPadding.padding(top = 16.dp, bottom = 12.dp),
                )
            }
            val visible = section.tracks.take(section.limit)
            items(visible, key = { "${section.id}:${it.id}" }) { track ->
                val inQueue = queued.any { it.id == track.id || (track.song.isrc != null && track.song.isrc == it.song.isrc) }
                val add = if (canAdd && !spotifyConfirmation.busy && !inQueue && (!track.playsFromSource || adding == null)) {
                    { addTrack(track) }
                } else null
                Column(contentPadding) {
                    SongPickerTrackRow(track, playing == track.id, inQueue, adding == track.id, { audition(track) }, add)
                    if (track.id != visible.last().id) {
                        HorizontalDivider(Modifier.padding(start = 60.dp), color = CorusColors.Divider)
                    }
                }
            }
            val showMore = section.showMore
            if (showMore != null && visible.size < section.tracks.size) item(key = "${section.id}:more") {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    TextButton(onClick = showMore) {
                        LiveText(stringResource(CorusStrings.parity_see_more), CorusFont.captionMedium, CorusColors.Secondary)
                        Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(18.dp), tint = CorusColors.Secondary)
                    }
                }
            }
        }
        if (!browsing) nextOffset?.let { offset ->
            item(key = "more:${query}:$offset") {
                LaunchedEffect(query, offset, state.access?.sourceTracks) {
                    try {
                        val page = vm.search(query.trim(), offset)
                        tracks = (tracks + page.tracks).distinctBy { it.id }
                        nextOffset = page.nextOffset
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        nextOffset = null
                    }
                }
            }
        }
        if (!browsing) queueContent()
    }
}

@Composable
private fun SongPickerLoadingIndicator() {
    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = CorusColors.Accent)
    }
}

private data class SongPickerSection(
    val id: String,
    val title: String,
    val tracks: List<LiveTrack>,
    val limit: Int = tracks.size,
    val showMore: (() -> Unit)? = null,
)

@Composable
private fun LiveSongPickerSearch(query: String, modifier: Modifier = Modifier, onChange: (String) -> Unit) {
    val focus = LocalFocusManager.current
    val placeholder = stringResource(CorusStrings.parity_9de9debbfd35)
    BasicTextField(
        value = query,
        onValueChange = onChange,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = placeholder },
        singleLine = true,
        textStyle = CorusFont.body.copy(color = CorusColors.Text),
        cursorBrush = SolidColor(CorusColors.Accent),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search, autoCorrectEnabled = false),
        keyboardActions = KeyboardActions(onSearch = { focus.clearFocus() }),
        decorationBox = { input ->
            Row(
                Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    .background(CorusColors.SheetControlBackground, RoundedCornerShape(12.dp)).padding(start = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Default.Search, null, Modifier.size(20.dp), tint = CorusColors.Secondary)
                Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    if (query.isEmpty()) LiveText(placeholder, color = CorusColors.Secondary, lines = 1)
                    input()
                }
                if (query.isNotEmpty()) {
                    LiveIconButton(
                        Icons.Default.Cancel, stringResource(CorusStrings.search_clear_aria), { onChange("") },
                        tint = CorusColors.Tertiary, glyphSize = 20.dp,
                    )
                }
            }
        },
    )
}

@Composable
private fun SongPickerTrackRow(
    track: LiveTrack,
    playing: Boolean,
    inQueue: Boolean,
    adding: Boolean,
    preview: () -> Unit,
    add: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val previewLabel = if (playing) stringResource(R.string.live_stop_song_preview)
            else stringResource(CorusStrings.corus_live_preview_song)
        Box(
            Modifier.size(LiveSongPickerArtworkSize).clip(RoundedCornerShape(7.dp))
                .clickable(onClickLabel = previewLabel, onClick = preview)
                .semantics { contentDescription = previewLabel },
            contentAlignment = Alignment.Center,
        ) {
            LiveArtwork(track.song.albumArtURL ?: track.song.albumArtLargeURL, LiveSongPickerArtworkSize, neutralPlaceholder = true)
            Box(Modifier.size(24.dp).background(Color.Black.copy(alpha = .48f), CircleShape), contentAlignment = Alignment.Center) {
                Icon(if (playing) Icons.Default.Stop else Icons.Default.PlayArrow, null, Modifier.size(16.dp), tint = Color.White)
            }
            when (track.song.source) {
                TrackSource.BANDCAMP -> BandcampBadgeOverlay(Modifier.align(Alignment.BottomEnd))
                TrackSource.SOUNDCLOUD -> SoundCloudBadgeOverlay(Modifier.align(Alignment.BottomEnd))
                else -> Unit
            }
        }
        Row(
            Modifier.weight(1f).heightIn(min = 48.dp).then(if (add != null) Modifier.clickable(onClick = add) else Modifier),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                LiveText(track.song.name, CorusFont.body, lines = 1)
                LiveText(track.song.artistName, CorusFont.caption, CorusColors.Secondary, lines = 1)
            }
            if (adding) CircularProgressIndicator(
                Modifier.padding(horizontal = 14.dp).size(20.dp), color = CorusColors.Accent, strokeWidth = 2.dp,
            ) else Icon(
                if (inQueue) Icons.Default.Check else Icons.Default.Add,
                if (inQueue) stringResource(R.string.live_song_in_queue) else stringResource(R.string.live_add_song),
                Modifier.padding(horizontal = 14.dp).size(20.dp),
                tint = if (add != null || inQueue) CorusColors.Accent else CorusColors.Tertiary,
            )
        }
    }
}

@Composable
internal fun LivePersonPicker(
    initial: List<LivePerson>,
    vm: LiveViewModel,
    close: () -> Unit,
    setup: Boolean = false,
    limit: Int = LIVE_MAX_GUEST_DJS,
    excluded: Set<String> = emptySet(),
    selectionHint: String? = null,
    onSelection: (List<LivePerson>) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    var recent by remember { mutableStateOf<List<LivePerson>?>(null) }
    var results by remember { mutableStateOf<List<LivePerson>>(emptyList()) }
    var loadedQuery by remember { mutableStateOf<String?>(null) }
    var failed by remember { mutableStateOf(false) }
    var pendingInvites by remember { mutableStateOf(initial) }
    val selection = if (setup) initial else pendingInvites
    val searchQuery = query.trim().trim('@').trim()
    val searching = focused || query.isNotEmpty()
    fun toggle(person: LivePerson) {
        val updated = if (selection.any { it.uid == person.uid }) {
            selection.filterNot { it.uid == person.uid }
        } else if (selection.size < limit) {
            selection + person
        } else {
            return
        }
        if (setup) onSelection(updated) else pendingInvites = updated
    }

    LaunchedEffect(vm) {
        recent = try {
            vm.recentPeople()
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            emptyList()
        }
    }
    LaunchedEffect(searchQuery) {
        loadedQuery = null
        failed = false
        if (searchQuery.isEmpty()) return@LaunchedEffect
        try {
            delay(250)
            results = vm.people(searchQuery)
        } catch (error: CancellationException) {
            throw error
        } catch (_: Exception) {
            results = emptyList()
            failed = true
        }
        loadedQuery = searchQuery
    }

    LiveSheet(
        stringResource(R.string.live_invite_djs), close,
        large = true, done = close.takeIf { setup }, sheetToolbar = true,
        dismissKeyboardFromHeader = setup,
        fixedTopGap = 28.dp,
    ) {
        selectionHint?.let { LiveText(it, CorusFont.caption, CorusColors.Secondary, Modifier.padding(bottom = 10.dp)) }
        val sheetFocus = LocalFocusManager.current
        val sheetKeyboard = LocalSoftwareKeyboardController.current
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
            singleLine = true,
            textStyle = CorusFont.body,
            placeholder = { LiveText(stringResource(CorusStrings.nav_search), color = CorusColors.Secondary) },
            leadingIcon = { Icon(Icons.Default.Search, null, tint = CorusColors.Secondary) },
            trailingIcon = if (query.isEmpty()) null else {
                {
                    LiveIconButton(
                        icon = Icons.Default.Cancel,
                        label = stringResource(CorusStrings.search_clear_aria),
                        onClick = { query = "" },
                        tint = CorusColors.Tertiary,
                        glyphSize = 20.dp,
                    )
                }
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { sheetFocus.clearFocus() }),
            shape = RoundedCornerShape(12.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = CorusColors.SheetControlBackground,
                unfocusedContainerColor = CorusColors.SheetControlBackground,
                focusedBorderColor = Color.Transparent,
                unfocusedBorderColor = Color.Transparent,
            ),
        )

        if (selection.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                item { LiveText(stringResource(CorusStrings.share_recipient_to), CorusFont.caption, CorusColors.Secondary) }
                items(selection, key = { it.uid }) { person ->
                    Row(
                        Modifier.clip(CircleShape).background(CorusColors.CardBackground)
                            .clickable(onClickLabel = stringResource(R.string.live_remove_dj_invite, person.username)) { toggle(person) }
                            .heightIn(min = 44.dp).padding(horizontal = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiveAvatar(person, 28.dp)
                        LiveProfileName(person, compact = true, modifier = Modifier.widthIn(max = 130.dp))
                        Icon(Icons.Default.Close, null, Modifier.size(14.dp), tint = CorusColors.Secondary)
                    }
                }
            }
        }

        val people = (if (searchQuery.isEmpty()) recent.orEmpty() else results).filterNot { it.uid in excluded }
        val loading = if (searchQuery.isEmpty()) recent == null else loadedQuery != searchQuery
        if (loading || people.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth().padding(top = 20.dp), contentAlignment = Alignment.TopCenter) {
                if (loading) CircularProgressIndicator(color = CorusColors.Accent)
                else LiveText(
                    when {
                        searchQuery.isEmpty() -> stringResource(R.string.live_search_for_someone_to_invite)
                        failed -> stringResource(R.string.live_couldnt_search_for_people_try_another_search)
                        else -> stringResource(R.string.live_no_people_found)
                    },
                    color = CorusColors.Secondary,
                )
            }
        } else if (searching) {
            val listState = rememberLazyListState()
            LaunchedEffect(listState, focused) {
                if (focused) {
                    snapshotFlow { listState.isScrollInProgress }.collect { scrolling ->
                        if (scrolling) sheetKeyboard?.hide()
                    }
                }
            }
            LazyColumn(Modifier.weight(1f), state = listState) {
                items(people, key = { it.uid }) { person ->
                    val selected = selection.any { it.uid == person.uid }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 64.dp)
                            .selectable(selected, enabled = selected || selection.size < limit) { toggle(person) },
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LiveAvatar(person, 36.dp)
                        Column(Modifier.weight(1f)) {
                            LiveProfileName(person)
                            person.profile?.displayName?.takeIf(String::isNotBlank)?.let {
                                LiveText(it, CorusFont.caption, CorusColors.Secondary, lines = 1)
                            }
                        }
                        if (selected) Icon(Icons.Default.CheckCircle, null, tint = CorusColors.Accent)
                    }
                    HorizontalDivider(Modifier.padding(start = 48.dp), color = CorusColors.Divider)
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                items(people, key = { it.uid }) { person ->
                    val selected = selection.any { it.uid == person.uid }
                    Column(
                        Modifier.fillMaxWidth()
                            .selectable(selected, enabled = selected || selection.size < limit) { toggle(person) },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box {
                            LiveAvatar(person, 60.dp)
                            if (selected) Icon(
                                Icons.Default.CheckCircle, null,
                                Modifier.align(Alignment.BottomEnd).size(22.dp)
                                    .background(CorusColors.SheetBackground, CircleShape),
                                tint = CorusColors.Accent,
                            )
                        }
                        LiveProfileName(person, compact = true)
                    }
                }
            }
        }
        if (!setup && selection.isNotEmpty()) {
            LivePrimary(stringResource(R.string.live_send_invite)) {
                sheetFocus.clearFocus()
                onSelection(selection)
            }
        }
    }
}

@Composable
internal fun LiveProfileName(person: LivePerson, compact: Boolean = false, modifier: Modifier = Modifier) {
    val profile = person.profile
    UsernameWithFlair(
        username = person.username.removePrefix("@"),
        isVerified = profile?.isVerified == true,
        isClubMember = profile?.isClubMember == true,
        isBot = profile?.isBot == true,
        flairStyle = profile?.flairStyle ?: FlairStyle.NONE,
        style = if (compact) CorusFont.captionMedium.copy(fontWeight = FontWeight.Bold) else CorusFont.username,
        modifier = modifier,
        flairIconSize = if (compact) 10.dp else 14.dp,
    )
}

@Composable
internal fun LivePlaylistPicker(
    vm: LiveViewModel, existing: List<LiveTrack>, slots: Int, close: () -> Unit,
    queueConfirmation: LiveSpotifyQueueConfirmation? = null,
    add: (List<LiveTrack>) -> Unit,
) {
    var link by remember { mutableStateOf("") }
    val playlistLink = remember(link) { LivePlaylistLink.parse(link) }
    var playlist by remember(playlistLink) { mutableStateOf<Pair<String, List<LiveTrack>>?>(null) }
    var retry by remember(playlistLink) { mutableIntStateOf(0) }
    var failed by remember(playlistLink) { mutableStateOf(false) }
    var selected by remember(playlistLink) { mutableStateOf<Set<String>>(emptySet()) }
    val tracks = remember(playlist, existing) {
        val ids = existing.mapTo(mutableSetOf()) { it.id }
        val isrcs = existing.mapNotNullTo(mutableSetOf()) { it.song.isrc }
        playlist?.second.orEmpty().filter { ids.add(it.id) && (it.song.isrc?.let(isrcs::add) != false) }
    }
    val limit = minOf(slots.coerceAtLeast(0), tracks.size)
    val selection = tracks.filter { it.id in selected }.take(limit)
    val spotifyConfirmation = queueConfirmation ?: rememberLiveSpotifyQueueConfirmation(vm, onConfirmed = add)
    LiveSheet(
        stringResource(R.string.live_import_playlist), close,
        large = true, sheetToolbar = true, dismissKeyboardFromHeader = true,
        fixedTopGap = 36.dp,
    ) {
        val focus = LocalFocusManager.current
        val keyboard = LocalSoftwareKeyboardController.current
        LaunchedEffect(playlistLink, retry, slots > 0) {
            if (playlistLink == null || slots <= 0) return@LaunchedEffect
            failed = false
            delay(400)
            try {
                val result = vm.playlist(playlistLink)
                currentCoroutineContext().ensureActive()
                focus.clearFocus()
                keyboard?.hide()
                playlist = result
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                failed = true
            }
        }
        LazyColumn(
            Modifier.fillMaxWidth().weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                Column(Modifier.padding(top = 12.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    LiveText(stringResource(CorusStrings.corus_live_playlist_import_instructions), color = CorusColors.Secondary)
                    LiveText(stringResource(CorusStrings.corus_live_playlist_public_link_hint), CorusFont.captionMedium, CorusColors.Secondary)
                    if (slots <= 0) {
                        LiveText(stringResource(R.string.live_playlist_queue_full), CorusFont.username)
                    } else {
                        val hint = stringResource(R.string.live_playlist_link)
                        BasicTextField(
                            value = link,
                            onValueChange = { link = it },
                            modifier = Modifier.fillMaxWidth().semantics { contentDescription = hint },
                            textStyle = CorusFont.body.copy(color = CorusColors.Text),
                            cursorBrush = SolidColor(CorusColors.Accent),
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri, imeAction = ImeAction.Done, autoCorrectEnabled = false,
                            ),
                            keyboardActions = KeyboardActions(onDone = { focus.clearFocus(); keyboard?.hide() }),
                            maxLines = 4,
                            decorationBox = { input ->
                                Box(
                                    Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                        .background(CorusColors.SheetControlBackground, RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    if (link.isEmpty()) LiveText(hint, color = CorusColors.Secondary)
                                    input()
                                }
                            },
                        )
                    }
                }
            }
            if (slots > 0 && playlist == null) item {
                when {
                    failed -> Column {
                        LiveText(stringResource(R.string.live_playlist_load_failed), CorusFont.caption, CorusColors.Secondary)
                        TextButton(onClick = { failed = false; retry++ }) {
                            LiveText(stringResource(CorusStrings.gift_try_again), color = CorusColors.PlayerLink)
                        }
                    }
                    playlistLink != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(Modifier.size(18.dp), color = CorusColors.Accent, strokeWidth = 2.dp)
                        LiveText(stringResource(R.string.live_playlist_loading), CorusFont.caption, CorusColors.Secondary)
                    }
                    link.isNotBlank() -> LiveText(stringResource(CorusStrings.corus_live_playlist_invalid_link), CorusFont.caption, CorusColors.Secondary)
                }
            }
            playlist?.let { (name, _) ->
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiveText(name, CorusFont.username, modifier = Modifier.weight(1f), lines = 2)
                        if (limit > 0) {
                            val full = selection.size == limit
                            TextButton(
                                onClick = { selected = if (full) emptySet() else tracks.take(limit).mapTo(mutableSetOf()) { it.id } },
                                contentPadding = PaddingValues(start = 12.dp, top = 8.dp, bottom = 8.dp),
                            ) {
                                LiveText(
                                    stringResource(if (full) R.string.live_playlist_clear_selection else R.string.live_playlist_select_all),
                                    CorusFont.captionMedium, CorusColors.PlayerLink,
                                )
                            }
                        }
                    }
                    if (tracks.isEmpty()) {
                        LiveText(stringResource(R.string.live_playlist_no_new_songs), color = CorusColors.Secondary)
                    }
                }
                items(tracks, key = { it.id }) { track ->
                    val checked = selection.any { it.id == track.id }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            .selectable(checked, enabled = checked || selection.size < limit) {
                                selected = if (checked) selected - track.id else selected + track.id
                            },
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        LiveArtwork(track.song.albumArtURL ?: track.song.albumArtLargeURL, 44.dp, neutralPlaceholder = true)
                        Column(Modifier.weight(1f)) {
                            LiveText(track.song.name, CorusFont.body, lines = 1)
                            LiveText(track.song.artistName, CorusFont.caption, CorusColors.Secondary, lines = 1)
                        }
                        Icon(
                            if (checked) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                            null,
                            tint = if (checked) CorusColors.Accent else CorusColors.Secondary,
                        )
                    }
                }
            }
        }
        if (playlist != null && slots > 0) {
            val label = if (selection.isEmpty()) stringResource(R.string.live_playlist_add)
                else stringResource(R.string.live_playlist_add_count, selection.size)
            LivePrimary(label, enabled = selection.isNotEmpty() && !spotifyConfirmation.busy) {
                spotifyConfirmation.add(selection)
                if (queueConfirmation != null) close()
            }
        }
    }
}

@Composable
private fun LiveSetupOption(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    complete: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clickable(onClick = onClick),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(28.dp), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = CorusColors.Secondary, modifier = Modifier.size(19.dp))
        }
        LiveText(title, CorusFont.bodyMedium, modifier = Modifier.weight(1f))
        Icon(
            if (complete) Icons.Default.Check else Icons.AutoMirrored.Filled.KeyboardArrowRight,
            if (complete) stringResource(CorusStrings.corus_live_ready) else null,
            tint = if (complete) CorusColors.Accent else CorusColors.Secondary,
            modifier = Modifier.size(16.dp),
        )
    }
}
