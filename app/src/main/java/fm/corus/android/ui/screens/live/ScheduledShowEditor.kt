package fm.corus.android.ui.screens.live

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import android.graphics.Bitmap
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.GetContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.*
import androidx.compose.foundation.text.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import fm.corus.android.ui.components.CorusHeaderIconButton
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.*
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import coil3.compose.AsyncImage
import coil3.request.*
import coil3.toBitmap
import com.google.firebase.functions.FirebaseFunctionsException
import fm.corus.android.R
import fm.corus.android.data.model.CymbalUser
import fm.corus.android.localization.CorusStrings as S
import fm.corus.android.ui.components.dismissKeyboardOnDownwardDrag
import fm.corus.android.ui.theme.CorusColors as C
import fm.corus.android.ui.theme.CorusFont as F
import fm.corus.android.ui.theme.LocalCorusDarkTheme
import kotlinx.coroutines.*
import java.time.*
import java.time.format.*

private val bold = F.body.copy(fontWeight = FontWeight.ExtraBold)
private val cardColor: Color @Composable get() = C.SheetControlBackground
private val card = Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
private enum class Panel { MUSIC, PEOPLE, AUDIO, COVERS, CROP, CANCEL }

private val LiveTrack.cover get() = song.liveDisplayArtwork?.takeIf { it.startsWith("https://") }

internal fun showTimeError(date: ZonedDateTime, now: ZonedDateTime, edit: LiveFields?): Int? {
    val unchanged = edit?.number("startsAt") == date.toInstant().toEpochMilli()
    return when {
        unchanged && edit?.flag("canStart") == true && !now.isAfter(date.plusMinutes(30)) -> null
        !date.isAfter(now) -> R.string.show_future_time
        date.isAfter(now.plusMonths(2)) -> R.string.show_within_two_months
        else -> null
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ScheduledShowEditor(
    initial: LiveSetup, profile: CymbalUser?, vm: LiveViewModel, visible: Boolean,
    request: (suspend (String, String?, LiveFields) -> LiveFields)? = null,
    back: () -> Unit,
) {
    val edit = initial.schedule
    val uid = remember { vm.state.value.uid }
    suspend fun submit(action: String, id: String?, fields: LiveFields): LiveFields {
        check(uid != null && uid == vm.state.value.uid && vm.shows.enabled(uid))
        return request?.invoke(action, id, fields) ?: showCall(uid, action, id, fields)
    }
    val id = remember { edit?.text("id") ?: java.util.UUID.randomUUID().toString() }
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    val zone = now.zone
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scroll = rememberScrollState()
    // All edits, including nested pickers, stay separate from the Go Live draft.
    var draft by remember { mutableStateOf(initial) }
    var start by remember { mutableStateOf(edit?.let { Instant.ofEpochMilli(it.number("startsAt")) } ?: defaultShowDate(now).toInstant()) }
    val date = start.atZone(zone)
    // Keep the chosen instant when travelling, and refresh an open draft as time passes.
    LifecycleResumeEffect(context) {
        now = ZonedDateTime.now()
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) { now = ZonedDateTime.now() }
        }
        val filter = IntentFilter(Intent.ACTION_TIME_TICK).apply {
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        onPauseOrDispose { context.unregisterReceiver(receiver) }
    }
    var talk by remember { mutableStateOf(edit?.flag("talkShow") == true) }
    var announce by remember { mutableStateOf(edit?.get("notifyScheduledFollowers") as? Boolean ?: true) }
    var notify by remember { mutableStateOf(edit?.get("notifyLiveFollowers") as? Boolean ?: true) }
    var image by remember { mutableStateOf(edit?.text("imageURL")?.ifBlank { null }) }
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var pending by remember { mutableStateOf<Bitmap?>(null) }
    var cropped by remember { mutableStateOf<Bitmap?>(null) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var error by remember { mutableStateOf<Int?>(null) }
    var busy by remember { mutableStateOf(false) }
    var published by remember { mutableStateOf<LiveFields?>(null) }
    val covers = remember(draft.queue) { draft.queue.filter { it.cover != null }.distinctBy { it.cover } }
    val hasImage = image != null || cropped != null
    val timeError = showTimeError(date, now, edit)
    val missing = when {
        timeError != null -> timeError
        draft.title.isBlank() -> S.schedule_missing_name
        !hasImage && draft.queue.isEmpty() -> S.schedule_missing_visual
        else -> null
    }
    val source = if (edit == null) "create" else "edit"
    LaunchedEffect(id) { vm.editorEvent("editor_opened", id, source) }
    fun allowed() = uid != null && uid == vm.state.value.uid && vm.shows.enabled(uid) &&
        (edit == null || edit.text("hostId") == uid)
    fun perform(save: Boolean = false, block: suspend () -> Unit) {
        if (busy) return
        focus.clearFocus()
        busy = true
        scope.launch {
            try {
                check(allowed())
                block()
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (save) {
                    if(!allowed())vm.shows.event("access_denied",null,if(edit==null)"create" else "update",emptyMap())
                    vm.shows.event("save_failed",id,source,mapOf("error_code" to ((e as? FirebaseFunctionsException)?.code?.name ?: "unknown")))
                }
                error = when ((e as? FirebaseFunctionsException)?.details.liveFields()?.text("reason")) {
                    "photo-blocked" -> S.schedule_image_blocked
                    "photo-check-unavailable" -> S.schedule_image_check_unavailable
                    else -> S.schedule_error
                }
            } finally { busy = false }
        }
    }
    fun load(data: Any) = perform {
        pending = if (data is Bitmap) data else {
            val load = ImageRequest.Builder(context).data(data).size(2048).allowHardware(false).build()
            (coil3.SingletonImageLoader.get(context).execute(load) as SuccessResult).image.toBitmap()
        }
        panel = Panel.CROP
    }
    val picker = rememberLauncherForActivityResult(GetContent()) { uri -> uri?.let { load(it) } }
    fun collage() { original = null; cropped = null; image = null }
    fun save() = perform(true) {
        fun validStart(): Boolean {
            now = ZonedDateTime.now()
            return showTimeError(date, now, edit) == null
        }
        if (!validStart()) return@perform
        if (edit == null) check(vm.shows.hostResolved && vm.shows.mine == null)
        cropped?.let { bitmap ->
            val encoded = withContext(Dispatchers.Default) {
                val out = java.io.ByteArrayOutputStream()
                check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, out))
                Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
            }
            check(allowed())
            image = submit("uploadImage", null, mapOf("image" to encoded)).text("imageURL").also { check(it.isNotBlank()) }
            cropped = null
        }
        val fields = buildMap<String, Any?> {
            put("title", draft.title.trim()); put("description", draft.roomDescription)
            put("startsAt", date.toInstant().toEpochMilli()); put("timeZone", zone.id)
            put("queue", draft.queue.map(LiveTrack::fields)); put("imageURL", image)
            put("inviteeIds", draft.invitees.map { it.uid }); put("talkShow", talk)
            put("notifyScheduledFollowers", announce); put("notifyLiveFollowers", notify)
            edit?.let { put("revision", it.number("revision")) }
            if (edit == null || draft.welcome != initial.welcome) {
                put("welcomeDraft", draft.welcome?.let { mapOf("duration" to it.seconds,
                    "data" to Base64.encodeToString(it.bytes, Base64.NO_WRAP)) })
            }
        }
        check(allowed())
        if (!validStart()) return@perform
        val result = submit(if (edit == null) "create" else "update", id, fields)
        val show = checkNotNull(result["show"].liveFields())
        check(show.text("id") == id && (show["welcomeRevision"] != null) == (draft.welcome != null))
        if (!allowed()) return@perform
        vm.shows.updateHost(checkNotNull(uid), result)
        vm.shows.revision++
        if (edit != null) back() else published = show
    }
    fun dismiss() {
        focus.clearFocus()
        if (!busy) back()
    }
    BackHandler(visible && panel == null && published == null) { dismiss() }
    val background = C.SheetBackground
    Column(Modifier.fillMaxSize().background(background).statusBarsPadding().navigationBarsPadding()
        .dismissKeyboardOnDownwardDrag(), horizontalAlignment = Alignment.CenterHorizontally) {
        CenterAlignedTopAppBar(
            title = {
                LiveText(stringResource(if (edit == null) S.schedule_schedule else S.schedule_details),
                    F.screenTitle, lines = 1)
            },
            navigationIcon = {
                CorusHeaderIconButton(
                    onClick = ::dismiss,
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(S.common_back),
                )
            },
            windowInsets = WindowInsets(0),
            colors = TopAppBarDefaults.topAppBarColors(containerColor = background),
        )
        HorizontalDivider(color = if (scroll.value > 0) C.Secondary.copy(.2f) else Color.Transparent, thickness = .5.dp)
        Column(Modifier.weight(1f).widthIn(max = 480.dp).fillMaxWidth().verticalScroll(scroll)
            .padding(20.dp).imePadding(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            ShowFields(draft) { draft = it }
            WhenSection(date) { start = it.toInstant() }
            Section {
                QueueCard(draft.queue) { focus.clearFocus(); panel = Panel.MUSIC }
                Hint(if (draft.queue.isEmpty()) S.schedule_empty_queue_hint else S.schedule_queue_saved)
            }
            val remove = { collage() }
            Section {
                Heading(S.schedule_show_image, optional = true)
                var menu by remember { mutableStateOf(false) }
                Box {
                    Column(card.background(cardColor)) {
                        Option(if (hasImage) S.schedule_change_image else S.schedule_add_image, Icons.Default.Photo) {
                            focus.clearFocus()
                            if (hasImage) menu = true else picker.launch("image/*")
                        }
                    }
                    DropdownMenu(menu, { menu = false }, containerColor = cardColor) {
                        DropdownMenuItem({ LiveText(stringResource(S.schedule_change_image)) }, { menu = false; picker.launch("image/*") })
                        DropdownMenuItem({ LiveText(stringResource(S.schedule_crop_image)) }, { menu = false; load(original ?: checkNotNull(image)) })
                        DropdownMenuItem({ LiveText(stringResource(S.schedule_remove_image), color = MaterialTheme.colorScheme.error) },
                            { menu = false; remove() })
                    }
                }
            }
            Section {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading(S.schedule_show_preview)
                    Spacer(Modifier.weight(1f))
                    var menu by remember { mutableStateOf(false) }
                    Box {
                        IconButton({ menu = true }, enabled = !busy) {
                            Icon(Icons.Default.Settings, stringResource(S.schedule_image_options), tint = C.Secondary)
                        }
                        DropdownMenu(menu, { menu = false }, containerColor = cardColor) {
                            DropdownMenuItem({ LiveText(stringResource(S.schedule_queue_collage)) },
                                { menu = false; remove() }, enabled = covers.isNotEmpty(),
                                trailingIcon = { if (!hasImage) Icon(Icons.Default.Check, null) })
                            DropdownMenuItem({ LiveText(stringResource(S.schedule_choose_album_cover)) },
                                { menu = false; panel = Panel.COVERS }, enabled = covers.isNotEmpty())
                            if (hasImage) DropdownMenuItem({ LiveText(stringResource(S.schedule_remove_image), color = MaterialTheme.colorScheme.error) },
                                { menu = false; remove() })
                        }
                    }
                }
                ShowPreview(draft, profile, date, talk, image, cropped, covers)
            }
            Section {
                Heading(S.schedule_djing)
                Column(card.background(cardColor)) {
                    Option(S.corus_live_invite_djs, Icons.Default.PersonAdd) { focus.clearFocus(); panel = Panel.PEOPLE }
                    if (draft.invitees.isNotEmpty()) {
                        Line()
                        EditorDJs(draft.invitees, edit?.rows("invitations").orEmpty(), uid, vm, !busy) { id ->
                            draft = draft.copy(invitees = draft.invitees.filterNot { it.uid == id })
                        }
                    }
                }
            }
            Section {
                Heading(S.schedule_show_options)
                Column(card.background(cardColor)) {
                    Option(S.corus_live_welcome_message, Icons.Default.GraphicEq, checked = draft.welcome != null) {
                        focus.clearFocus(); panel = Panel.AUDIO
                    }
                    Line()
                    Preference(S.schedule_talk_show, talk, hint = S.schedule_talk_show_hint) { talk = it }
                }
            }
            Section {
                Heading(S.corus_live_notify_followers)
                Column(card.background(cardColor)) {
                    Preference(S.schedule_notify_schedule_short, announce, enabled = edit == null) { announce = it }
                    Line()
                    Preference(S.schedule_notify_live_short, notify) { notify = it }
                }
                Hint(S.schedule_rsvp_automatic)
            }
            if (edit != null) {
                if (date.toInstant().toEpochMilli() != edit.number("startsAt")) Hint(S.schedule_update_notice)
                TextButton({ panel = Panel.CANCEL }, Modifier.fillMaxWidth()) {
                    LiveText(stringResource(S.schedule_cancel_show), color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Column(Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp, bottom = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            val ready = !busy && missing == null && allowed() && visible && (edit != null || vm.shows.hostResolved && vm.shows.mine == null)
            Button(::save, Modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = ready,
                colors = ButtonDefaults.buttonColors(containerColor = C.Accent, disabledContainerColor = C.Accent.copy(.5f))) {
                if (busy) CircularProgressIndicator(Modifier.size(18.dp).padding(end = 4.dp), color = Color.White)
                LiveText(stringResource(if (edit == null) S.schedule_schedule else R.string.live_room_info_save),
                    bold, Color.White.copy(if (ready) 1f else .5f))
            }
            Text(stringResource(missing ?: S.schedule_one_at_a_time), style = F.caption, color = if (timeError != null) MaterialTheme.colorScheme.error else C.Secondary,
                textAlign = TextAlign.Center)
        }
    }
    if (busy) Box(Modifier.fillMaxSize().clickable(interactionSource = null, indication = null) {})
    when (panel) {
        Panel.MUSIC -> LiveSetupQueueEditor(draft.queue, vm, { draft = draft.copy(queue = it); panel = null })
        Panel.PEOPLE -> LivePersonPicker(draft.invitees, vm, { panel = null }, setup = true,
            selectionHint = stringResource(if (edit == null) S.schedule_invite_on_schedule else S.schedule_invite_on_save)) {
                draft = draft.copy(invitees = it)
            }
        Panel.AUDIO -> LiveMicrophone(true, draft.welcome, { panel = null }, scheduled = true) {
            draft = draft.copy(welcome = it); panel = null
        }
        Panel.COVERS -> LiveSheet(stringResource(S.schedule_choose_album_cover), { panel = null }, large = true,
            showCloseButton = true, startsHalfExpanded = true) {
            LazyVerticalGrid(GridCells.Adaptive(100.dp), horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)) {
                items(covers) { track ->
                    Column(Modifier.clickable { panel = null; load(checkNotNull(track.cover)) }) {
                        AsyncImage(track.cover, null, Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(10.dp)), contentScale = ContentScale.Crop)
                        LiveText(track.song.albumName.ifBlank { track.song.name }, F.captionMedium, lines = 2)
                        LiveText(track.song.artistName, F.caption, C.Secondary, lines = 1)
                    }
                }
            }
        }
        Panel.CROP -> LiveSheet(stringResource(S.schedule_crop_image), { pending = null; panel = null },
            large = true, fixedTopGap = 16.dp, showCloseButton = true, allowSwipeDismiss = false) {
            val bitmap = checkNotNull(pending)
            ShowCrop(bitmap, preview = { draw ->
                ShowPreview(draft, profile, date, talk, null, null, emptyList(), draw)
            }) {
                original = bitmap; cropped = it; image = null; pending = null; panel = null
            }
        }
        Panel.CANCEL -> AlertDialog({ panel = null }, title = { Text(stringResource(S.schedule_cancel_confirm), style = F.custom(800,16)) },
            confirmButton = { TextButton({ panel = null; perform {
                submit("cancel", id, emptyMap())
                vm.shows.cancellationSucceeded(id)
                vm.shows.revision++
                back()
            } }) { Text(stringResource(S.schedule_cancel_show), style = F.custom(800,15)) } },
            dismissButton = { TextButton({ panel = null }) { Text(stringResource(S.schedule_keep_show), style = F.custom(800,15)) } })
        null -> Unit
    }
    error?.let { reason ->
        AlertDialog({ error = null }, title = { LiveText(stringResource(reason), bold) },
            confirmButton = { TextButton({ error = null }) { Text(stringResource(android.R.string.ok), style = F.custom(800,15)) } })
    }
    published?.let { show ->
        LaunchedEffect(id) { vm.editorEvent("share_opened", id, "published") }
        ShowPoster(show, vm.instagramShareEnabled, vm::storyEvent, viewPublished = {
            vm.shows.source = "published"
            vm.shows.token = id
            vm.closeSetup()
        }, close = vm::closeSetup)
    }
}

@Composable
private fun Section(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
}

@Composable
private fun EditorDJs(
    people: List<LivePerson>, invitations: List<LiveFields>, uid: String?, vm: LiveViewModel,
    enabled: Boolean, remove: (String) -> Unit,
) {
    var profiles by remember(uid) { mutableStateOf(emptyMap<String, LivePerson>()) }
    LaunchedEffect(uid, people) {
        val missing = people.filter { it.profile == null && it.uid !in profiles }.map { it.uid }
        if (missing.isNotEmpty()) {
            try {
                val loaded = vm.listenerProfiles(missing)
                ensureActive()
                profiles = profiles + loaded.filter { (id, person) -> id == person.uid && person.profile?.id == id }
            } catch (e: Exception) { ensureActive() } // Keep the saved identity if offline.
        }
    }
    people.forEach { chosen ->
        val person = if (chosen.profile != null) chosen else profiles[chosen.uid] ?: chosen
        val status = when (invitations.firstOrNull { it.text("uid") == chosen.uid }?.text("status")) {
            "accepted" -> S.schedule_activity_accepted
            "declined" -> S.schedule_activity_declined
            "pending" -> S.schedule_pending
            else -> null
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 68.dp).padding(start = 16.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            LiveAvatar(person, 36.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                LiveProfileName(person)
                person.profile?.displayName?.takeIf(String::isNotBlank)?.let {
                    LiveText(it, F.caption, C.Secondary, lines = 1)
                }
            }
            if (status != null) {
                Spacer(Modifier.width(6.dp))
                LiveText(stringResource(status), F.caption, C.Secondary, Modifier.widthIn(max = 100.dp))
            }
            IconButton(onClick = { remove(chosen.uid) }, enabled = enabled) {
                Icon(Icons.Default.RemoveCircleOutline, stringResource(S.corus_live_remove_dj) + " @" +
                    person.username.trimStart('@'), Modifier.size(21.dp), tint = C.Secondary)
            }
        }
    }
}

@Composable
private fun Heading(label: Int, optional: Boolean = false) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        LiveText(stringResource(label), bold, modifier = Modifier.semantics { heading() })
        if (optional) LiveText("· " + stringResource(R.string.live_room_info_optional), F.caption, C.Secondary)
    }
}

@Composable
private fun Hint(label: Int) = LiveText(stringResource(label), F.caption, C.Secondary, Modifier.padding(horizontal = 4.dp))

@Composable
private fun Line(start: Int = 16) = HorizontalDivider(Modifier.padding(start = start.dp), thickness = .5.dp, color = C.Secondary.copy(.22f))

@Composable
private fun ShowFields(draft: LiveSetup, change: (LiveSetup) -> Unit) {
    val next = remember { FocusRequester() }
    val shape = RoundedCornerShape(12.dp)
    val name = stringResource(S.schedule_name)
    val description = stringResource(S.schedule_description)
    val placeholder = C.Text.copy(.28f)
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Section {
            LiveText(name, F.captionMedium, C.Secondary)
            BasicTextField(draft.title, { change(draft.copy(title = limitLiveCharacters(it, 32))) },
                Modifier.fillMaxWidth().background(cardColor, shape).heightIn(min = 56.dp).padding(14.dp)
                    .semantics { contentDescription = name },
                singleLine = true, textStyle = F.songTitleLarge.copy(color = C.Text), cursorBrush = SolidColor(C.Accent),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                keyboardActions = KeyboardActions(onNext = { next.requestFocus() })) { input ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (draft.title.isEmpty()) LiveText(name, F.songTitleLarge, placeholder)
                    input()
                }
            }
        }
        Section {
            LiveText(description + "  · " + stringResource(R.string.live_room_info_optional), F.captionMedium, C.Secondary)
            BasicTextField(draft.roomDescription, { change(draft.copy(roomDescription = limitLiveCharacters(it, 500))) },
                Modifier.focusRequester(next).fillMaxWidth().heightIn(min = 80.dp).background(cardColor, shape)
                    .border(.5.dp, C.Secondary.copy(.12f), shape).padding(14.dp).semantics { contentDescription = description },
                minLines = 2, maxLines = 6, textStyle = F.body.copy(color = C.Text), cursorBrush = SolidColor(C.Accent)) { input ->
                Box {
                    if (draft.roomDescription.isEmpty()) LiveText(stringResource(S.schedule_description_hint), F.body, placeholder)
                    input()
                }
            }
        }
    }
}

@Composable
private fun WhenSection(date: ZonedDateTime, change: (ZonedDateTime) -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val context = LocalContext.current
    val focus = LocalFocusManager.current
    val theme = if (LocalCorusDarkTheme.current) R.style.ShowPickerDark else R.style.ShowPickerLight
    val use24 = android.text.format.DateFormat.is24HourFormat(context)
    val zone = date.zone
    Section {
        Heading(S.schedule_when)
        Column(card.background(cardColor)) {
            DateRow(Icons.Default.DateRange, R.string.concert_date_filter, date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))) {
                focus.clearFocus()
                val now = ZonedDateTime.now(zone)
                android.app.DatePickerDialog(context, theme, { _, y, m, d ->
                    change(date.with(LocalDate.of(y, m + 1, d)))
                }, date.year, date.monthValue - 1, date.dayOfMonth).apply {
                    datePicker.minDate = now.toInstant().toEpochMilli()
                    datePicker.maxDate = now.plusMonths(2).toInstant().toEpochMilli()
                }.show()
            }
            Line(46)
            DateRow(Icons.Default.Schedule, S.schedule_time, date.format(DateTimeFormatter.ofPattern(
                android.text.format.DateFormat.getBestDateTimePattern(locale, if (use24) "Hm" else "hm"), locale))) {
                focus.clearFocus()
                android.app.TimePickerDialog(context, theme, { _, h, m ->
                    change(date.with(LocalTime.of(h, m)))
                }, date.hour, date.minute, use24).show()
            }
        }
        LiveText(zone.getDisplayName(TextStyle.FULL, locale).replace('_', ' '), F.caption, C.Secondary, Modifier.padding(horizontal = 4.dp))
    }
}

@Composable
private fun DateRow(icon: ImageVector, label: Int, value: String, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click).heightIn(min = 50.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Icon(icon, null, Modifier.size(19.dp), tint = C.Secondary)
        LiveText(stringResource(label), modifier = Modifier.weight(1f))
        LiveText(value, F.bodyMedium.copy(fontSize = 17.sp), modifier = Modifier.background(C.Secondary.copy(.2f), CircleShape)
            .padding(horizontal = 13.dp, vertical = 5.dp))
    }
}

@Composable
private fun QueueCard(queue: List<LiveTrack>, click: () -> Unit) {
    Column(card.background(cardColor).clickable(onClick = click).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading(S.schedule_queue)
            Spacer(Modifier.weight(1f))
            if (queue.isNotEmpty()) LiveText(stringResource(if (queue.size == 1) R.string.share_song_count_one
                else R.string.share_song_count_many, queue.size), F.caption, C.Secondary)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val song = queue.firstOrNull()?.song
            val artwork = Modifier.size(56.dp).clip(RoundedCornerShape(6.dp))
            if (song?.liveDisplayArtwork == null) Icon(Icons.Default.MusicNote, null, artwork.background(C.Accent.copy(.12f)).padding(15.dp), tint = C.Accent)
            else AsyncImage(song.liveDisplayArtwork, null, artwork, contentScale = ContentScale.Crop)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LiveText(song?.name ?: stringResource(S.corus_live_pick_your_first_song), F.bodyMedium, lines = 1)
                song?.let { LiveText(it.artistName, F.caption, C.Secondary, lines = 1) }
            }
            Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp), tint = C.Secondary)
        }
    }
}

@Composable
private fun Option(label: Int, icon: ImageVector, detail: String = "", checked: Boolean = false, click: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = click).heightIn(min = 50.dp).padding(horizontal = 16.dp)
        .semantics { if (checked) selected = true }, verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(icon, null, Modifier.size(19.dp), tint = C.Secondary)
        LiveText(stringResource(label))
        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) { LiveText(detail, F.caption, C.Secondary, lines = 1) }
        Icon(if (checked) Icons.Default.Check else Icons.Default.ChevronRight, null, Modifier.size(18.dp), tint = if (checked) C.Accent else C.Secondary)
    }
}

@Composable
private fun Preference(label: Int, value: Boolean, enabled: Boolean = true, hint: Int? = null, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().toggleable(value, enabled, Role.Switch, set).heightIn(min = 50.dp)
        .padding(horizontal = 16.dp, vertical = if (hint == null) 0.dp else 12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            LiveText(stringResource(label), color = if (enabled) C.Text else C.Secondary)
            hint?.let { LiveText(stringResource(it), F.caption, C.Secondary) }
        }
        Switch(value, null, enabled = enabled, colors = SwitchDefaults.colors(checkedTrackColor = C.Accent,
            checkedThumbColor = Color.White, uncheckedThumbColor = Color.White, uncheckedTrackColor = C.Secondary.copy(.5f),
            uncheckedBorderColor = Color.Transparent))
    }
}

@Composable
private fun ColumnScope.ShowPreview(draft: LiveSetup, profile: CymbalUser?, date: ZonedDateTime, talk: Boolean,
    image: String?, crop: Bitmap?, covers: List<LiveTrack>, draw: (@Composable () -> Unit)? = null) {
    val host = LivePerson(profile?.id.orEmpty(), profile?.username ?: stringResource(S.schedule_you), profile?.avatarURL)
    val lineup = listOf(host) + draft.schedule?.rows("djs").orEmpty().map(LivePerson::parse).filter { dj -> draft.invitees.any { it.uid == dj.uid } }
    val art = draw != null || crop != null || image != null || covers.isNotEmpty()
    val width = showCardWidth()
    Column(Modifier.align(Alignment.CenterHorizontally).width(width).heightIn(min = width * .8f)
        .clip(RoundedCornerShape(18.dp)).background(cardColor)) {
        if (art) Box(Modifier.fillMaxWidth().height(width * (86f / 260f)).background(C.Skeleton)) {
            when {
                draw != null -> draw()
                crop != null -> Image(crop.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                image != null -> AsyncImage(image, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                else -> Row(Modifier.fillMaxSize()) {
                    covers.take(4).forEach { AsyncImage(it.cover, null, Modifier.weight(1f).fillMaxHeight(), contentScale = ContentScale.Crop) }
                }
            }
            Row(Modifier.align(Alignment.TopEnd).padding(10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (talk) ShowBadge(true)
                if (draft.schedule?.flag("featured") == true) ShowBadge(false)
            }
        }
        ShowCardCaption(draft.title.ifBlank { stringResource(S.schedule_name) },date,lineup,art,false,cardColor,width) {
            if (talk) ShowBadge(true)
            if (draft.schedule?.flag("featured") == true) ShowBadge(false)
        }
    }
}
