package fm.corus.android.ui.screens.live

import android.content.Intent
import android.provider.CalendarContract
import android.util.Base64
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import fm.corus.android.ui.components.CorusHeaderIconButton
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Share
import androidx.compose.ui.semantics.semantics
import fm.corus.android.ui.theme.CorusFont
import androidx.compose.material.icons.filled.ChevronRight
import com.valentinilk.shimmer.shimmer
import fm.corus.android.ui.components.UserAvatarView
import androidx.compose.animation.animateContentSize
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import fm.corus.android.localization.CorusStrings as S
import fm.corus.android.ui.theme.CorusColors as C
import kotlinx.coroutines.*
import kotlinx.coroutines.tasks.await
import java.time.*
import java.time.format.DateTimeFormatter


internal class ShowSession(val event:(String,String?,String?,Map<String,Any>)->Unit={_,_,_,_->}) {
    fun openActivity(data:LiveFields,reschedule:Boolean) {
        val id=data.text("id")
        if(id.isBlank())return
        source=if(reschedule)"activity_reschedule" else "activity"
        event("activity_opened",id,if(reschedule)"reschedule" else data.text("kind"),emptyMap())
        token=id
    }
    fun openLink(link:fm.corus.android.service.DeepLinkDestination.Show) {
        source=link.pushType?.let {"push_$it"} ?: "shared_link"
        if(link.pushType!=null)event("push_opened",link.token,"push",buildMap {
            put("push_type",link.pushType)
            link.notificationId?.let {put("notification_id",it)}
        })
        token=link.token
    }
    var source = "shared_link"
    var account by mutableStateOf<String?>(null)
    var token by mutableStateOf<String?>(null)
    // A free slot is known only after a successful, account-specific host lookup.
    var hostResolved by mutableStateOf(false)
    var mine by mutableStateOf<LiveFields?>(null)
    var revision by mutableIntStateOf(0)
    // The pager and lazy grid may dispose the Live tab between swipes.
    private var railOwner: String? = null
    private var railRevision = -1
    private var railSnapshot: List<LiveFields>? = null
    fun lastRail(uid: String): List<LiveFields>? =
        if (enabled(uid) && railOwner == uid && railRevision == revision) railSnapshot else null

    fun rememberRail(uid: String, rows: List<LiveFields>?) {
        if (!enabled(uid)) return
        railOwner = uid
        railRevision = revision
        railSnapshot = rows
    }

    var cancelledId by mutableStateOf<String?>(null)
        private set

    fun cancellationSucceeded(id: String) {
        cancelledId = id
        if (mine?.text("id") == id) mine = null
        token = null
    }

    private var schedulingDisabledFor by mutableStateOf<String?>(null)
    fun showsBrowseGoLive(uid: String?) = uid != null && schedulingDisabledFor == uid && !enabled(uid)

    fun clearAccess(disabledFor: String? = null) {
        schedulingDisabledFor = disabledFor
        cancelledId = null
        railSnapshot = null
        railOwner = null
        account = null
        mine = null
        hostResolved = false
    }
    fun updateHost(uid: String, result: LiveFields) {
        if (!enabled(uid) || !result.containsKey("show")) return
        val own = result["show"].liveFields()
        if (result["show"] != null && (own == null || own.text("hostId") != uid || own.text("id").isBlank())) return
        mine = own
        hostResolved = true
    }
    fun enabled(uid: String?) = uid != null && account == uid
}

internal suspend fun showCall(uid: String, action: String, id: String? = null, fields: LiveFields = emptyMap()): LiveFields {
    val auth = FirebaseAuth.getInstance()
    check(auth.currentUser?.uid == uid)
    val payload = fields + mapOf("action" to action, "clientPlatform" to "android") +
        (id?.let { mapOf("showId" to it) } ?: emptyMap())
    val result = FirebaseFunctions.getInstance("us-central1").getHttpsCallable("scheduledShows").call(payload).await()
    currentCoroutineContext().ensureActive()
    check(auth.currentUser?.uid == uid)
    return checkNotNull(result.getData().liveFields())
}

internal fun LiveFields.validDetail(token:String):Boolean =
    text("id").matches(Regex("[a-zA-Z0-9_-]{16,80}")) &&
    (text("id")==token || text("shareCode")==token) && text("title").isNotBlank() &&
    text("hostId").isNotBlank() && number("startsAt")>0 &&
    text("status") in setOf("scheduled","starting","live","ended","cancelled","missed")

internal fun LiveFields.waiting(now: Long) = text("status") in listOf("scheduled","starting") &&
    now - number("startsAt") in -1800000L..1800000L
internal fun LiveFields.canRSVP(now: Long) = text("status") == "scheduled" && now < number("startsAt") - 1800000
// Preserve the 260 x 208 reference card and artwork crop on compact phones.
@Composable
internal fun showCardWidth() =
    (androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp.dp * (260f / 402f))
        .coerceIn(240.dp, 260.dp)

// Shared by Compose badges and the 1x design coordinates of the story canvas.
internal object ShowPillStyle {
    const val weight = 700
    const val size = 11
    const val lineHeight = 15
    const val horizontal = 10
    const val vertical = 5
    val talkColor = C.Accent
}

@Composable
private fun ShowPill(label: String, color: Color) {
    with(ShowPillStyle) {
        LiveText(label, CorusFont.custom(weight, size).copy(lineHeight = lineHeight.sp), Color.White,
            Modifier.background(color, CircleShape).padding(horizontal = horizontal.dp, vertical = vertical.dp), lines = 1)
    }
}

@Composable
internal fun ShowBadge(talk: Boolean) {
    if (talk) {
        ShowPill(stringResource(S.schedule_talk_show), ShowPillStyle.talkColor)
        return
    }
    val label = stringResource(S.schedule_featured)
    val style = CorusFont.custom(700, 11).copy(lineHeight = 15.sp)
    val measure = rememberTextMeasurer()
    BoxWithConstraints(Modifier.background(Color.Black.copy(alpha = .75f), CircleShape)) {
        val compact = measure.measure(AnnotatedString(label), style, maxLines = 1).size.width +
            with(androidx.compose.ui.platform.LocalDensity.current) { 30.dp.roundToPx() } > constraints.maxWidth
        Row(if (compact) Modifier.size(22.dp) else Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
            Icon(Icons.Default.Star, if (compact) label else null, Modifier.size(10.dp), tint = Color.White)
            if (!compact) LiveText(label, style, Color.White, lines = 1)
        }
    }
}

@Composable
private fun Art(show: LiveFields, detail: Boolean = false, width: Dp = 260.dp, prompt: Boolean = false) {
    val height = when {
        prompt -> 120.dp
        detail -> 100.dp
        else -> width * (86f / 260f)
    }
    val radius = if (prompt) 16.dp else if (detail) 14.dp else 0.dp
    Box(Modifier.fillMaxWidth().height(height).clip(RoundedCornerShape(radius)).background(C.Skeleton)) {
        val covers = (show["queueArtworkURLs"] as? List<*>)?.filterIsInstance<String>().orEmpty()
        if (show.text("imageURL").isNotBlank()) AsyncImage(show["imageURL"], null, Modifier.fillMaxSize(), contentScale=ContentScale.Crop)
        else if(covers.isEmpty()) Icon(Icons.Default.MusicNote,null,Modifier.align(Alignment.Center).size(34.dp),tint=C.Accent)
        else Row(Modifier.fillMaxSize()) {
            covers.distinct().take(4).forEach {AsyncImage(it,null,Modifier.weight(1f).fillMaxHeight(),contentScale=ContentScale.Crop)}
        }
        if (!prompt) Row(Modifier.align(Alignment.TopEnd).padding(10.dp), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            if (show.flag("talkShow")) ShowBadge(true)
            if (show.flag("featured")) ShowBadge(false)
            else if(!detail && show.flag("rsvpd")) GoingBadge()
        }
    }
}

@Composable
private fun GoingBadge() {
    ShowPill(stringResource(S.schedule_rsvpd), C.Secondary)
}

@Composable
internal fun ScheduledSectionTitle(open:()->Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min=44.dp),verticalAlignment=Alignment.CenterVertically) {
        Icon(Icons.Default.DateRange,null,Modifier.size(20.dp),tint=C.Accent)
        Spacer(Modifier.width(4.dp))
        LiveText(stringResource(S.schedule_scheduled).uppercase(androidx.compose.ui.platform.LocalConfiguration.current.locales[0]),
            CorusFont.sectionHeader,C.Secondary,Modifier.weight(1f))
        TextButton(open,contentPadding=PaddingValues(horizontal=4.dp)) {
            LiveText(stringResource(S.schedule_view_all),CorusFont.caption,C.Accent)
            Icon(Icons.Default.ChevronRight,null,Modifier.size(15.dp),tint=C.Accent)
        }
    }
}

@Composable
internal fun BrowseShowCard(show:LiveFields,uid:String,rail:Boolean,open:()->Unit) {
    val hasArt=show.text("imageURL").isNotBlank() || !(show["queueArtworkURLs"] as? List<*>).isNullOrEmpty()
    val people=(listOfNotNull(show["host"].liveFields())+show.rows("djs")).map(LivePerson::parse)
    val date=Instant.ofEpochMilli(show.number("startsAt")).atZone(ZoneId.systemDefault())
    val width = if (rail) showCardWidth() else 260.dp
    Column((if(rail) Modifier.width(width) else Modifier.fillMaxWidth()).clip(RoundedCornerShape(18.dp)).background(C.CardBackground).clickable(onClick=open)) {
        if(hasArt)Art(show, width = width)
        ShowCardCaption(show.text("title"),date,people,hasArt,show.text("hostId")==uid,C.CardBackground,width) {
            if(show.flag("talkShow"))ShowBadge(true)
            if(show.flag("featured"))ShowBadge(false) else if(show.flag("rsvpd"))GoingBadge()
        }
    }
}

@Composable
internal fun ShowCardCaption(title:String,date:ZonedDateTime,lineup:List<LivePerson>,art:Boolean,owner:Boolean,
                             background:Color,width:Dp,badges:@Composable RowScope.()->Unit) {
    Column(Modifier.fillMaxWidth().heightIn(min=width * (if (art) 122f else 208f) / 260f).padding(horizontal=14.dp,vertical=if(art)7.dp else 16.dp),
        verticalArrangement=Arrangement.Center) {
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            LiveText(title,CorusFont.custom(700,22).copy(lineHeight=26.sp),C.Text,Modifier.weight(1f),lines=2)
            if(!art)badges()
        }
        Spacer(Modifier.height(2.dp))
        LiveText(showDateLabel(date),CorusFont.custom(600,13),lines=1)
        Spacer(Modifier.height(if(art)4.dp else 12.dp))
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Row(horizontalArrangement=Arrangement.spacedBy((-8).dp)){
                lineup.take(3).forEach {LiveAvatar(it,22.dp,modifier=Modifier.border(2.dp,background,CircleShape))}
            }
            if(owner)LiveText(stringResource(S.schedule_hosted_by_you),CorusFont.caption,C.Secondary,lines=1)
            else if(lineup.isNotEmpty())BoxWithConstraints(Modifier.weight(1f)){
                val measure=rememberTextMeasurer()
                val label=(lineup.size downTo 1).map { count->
                    lineup.take(count).joinToString { "@"+it.username.trimStart('@') }+
                        if(count<lineup.size)" +${lineup.size-count}" else ""
                }.firstOrNull {measure.measure(AnnotatedString(it),CorusFont.caption,maxLines=1).size.width<=constraints.maxWidth}
                if(label!=null) LiveText(label,CorusFont.caption,C.Secondary,lines=1)
                else Row {
                    LiveText("@"+lineup.first().username.trimStart('@'),CorusFont.caption,C.Secondary,Modifier.weight(1f),lines=1)
                    if(lineup.size>1)LiveText(" +${lineup.size-1}",CorusFont.caption,C.Secondary)
                }
            }
        }
    }
}

@Composable
internal fun ShowRail(session: ShowSession, uid: String, active: Boolean, refresh: Int) {
    var all by remember(uid) { mutableStateOf(false) }
    key(uid) {
        ShowList(session, uid, "all", active, refresh, true, onViewAll = {
            session.event("view_all", null, "browse", emptyMap())
            all = true
        })
    }
    if (all) LiveSheet(stringResource(S.schedule_scheduled), { all = false }, large = true,
        showCloseButton = true, horizontalContentPadding = 16.dp) {
        ShowFilters(session, uid, active, refresh)
    }
}

internal fun personalShows(uid: String, host: LiveFields?, invited: List<LiveFields>, now: Long): List<LiveFields> =
    (listOfNotNull(host?.takeIf { it.text("hostId") == uid }) +
        invited.filter { it.text("invitation") in setOf("pending", "accepted") })
        .filter { it.text("status") == "scheduled" && it.number("startsAt") + 1_800_000 >= now }
        .distinctBy { it.text("id") }
        .sortedWith(compareBy({ it.number("startsAt") }, { it.text("id") }))

@Composable
internal fun ShowFilters(session: ShowSession, uid: String, active: Boolean, refresh: Int,
                         fetch: suspend (LiveFields) -> LiveFields = { fields ->
                             showCall(uid, "list", fields = fields)
                         }) {
    var scope by remember(uid) { mutableStateOf("all") }
    var invitations by remember(uid) { mutableStateOf(emptyList<LiveFields>()) }
    var now by remember(uid) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(uid, active, refresh, session.revision) {
        while (active && session.enabled(uid)) {
            try {
                val results = mutableListOf<LiveFields>()
                val visited = mutableSetOf<String>()
                var cursor = ""
                do {
                    check(visited.add(cursor))
                    val page = fetch(buildMap {
                        put("scope", "dj")
                        if (cursor.isNotEmpty()) put("cursor", cursor)
                    })
                    results.addAll(page.rows("shows"))
                    cursor = page.text("nextCursor")
                } while (cursor.isNotEmpty())
                invitations = results
            } catch (e: Exception) {
                currentCoroutineContext().ensureActive()
                if (unavailable(e)) invitations = emptyList()
            }
            now = System.currentTimeMillis()
            delay(20_000)
        }
    }
    val personal = personalShows(uid, session.mine, invitations, now)
    Row(Modifier.selectableGroup().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val filters = buildMap {
            put("all", S.concert_tab_all)
            put("rsvpd", S.schedule_rsvpd)
            put("mine", S.schedule_my_show)
        }
        filters.forEach { (key, label) ->
            val chosen = scope == key
            Box(
                Modifier.heightIn(min = 48.dp).selectable(chosen, role = Role.Tab) {
                    if (!chosen) {
                        session.event("filter_selected", null, key, emptyMap())
                        scope = key
                    }
                },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.background(if (chosen) C.Accent else C.CardBackground, CircleShape)
                        .heightIn(min = 34.dp).padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    LiveText(stringResource(label), CorusFont.captionMedium, if (chosen) Color.White else C.Text, lines = 1)
                }
            }
        }
    }
    key(uid,scope) {
        if (scope == "mine") {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (personal.isEmpty()) {
                    EmptyShowList(scope)
                }
                personal.forEach { show ->
                    BrowseShowCard(show, uid, false) {
                        session.source = "list_mine"
                        session.token = show.text("id")
                    }
                }
            }
        } else ShowList(session, uid, scope, active, refresh, false, load = fetch)
    }
}

@Composable
private fun EmptyShowList(scope: String) {
    val message = when (scope) {
        "rsvpd" -> S.schedule_empty_rsvpd
        "mine" -> S.schedule_empty_mine
        else -> S.schedule_empty
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 36.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(Icons.Default.DateRange, null, Modifier.size(32.dp), tint = C.Accent)
        Text(
            stringResource(message),
            style = CorusFont.body.copy(lineBreak = androidx.compose.ui.text.style.LineBreak.Heading),
            color = C.Secondary,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        )
    }
}

@Composable
internal fun ShowList(
    session: ShowSession, uid: String, scope: String, active: Boolean, refresh: Int, rail: Boolean,
    onViewAll: () -> Unit = {},
    load: suspend (LiveFields) -> LiveFields = { showCall(uid, "list", fields = it) },
) {
    var rows by remember(session, uid, scope, rail) {
        mutableStateOf(if (rail) session.lastRail(uid) else null)
    }
    var cursor by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    // Refresh every page the viewer has opened, discarding stale membership.
    LaunchedEffect(uid,active,refresh,session.revision,page) {
        if (!active) return@LaunchedEffect
        while (isActive) {
            busy=true
            try {
                var after=""
                val updated=mutableListOf<LiveFields>()
                val visited=mutableSetOf<String>()
                for (index in 0..page) {
                    val result = load(mapOf("scope" to scope) + if (after.isEmpty()) emptyMap() else mapOf("cursor" to after))
                    ensureActive()
                    check(result["shows"] is List<*>)
                    val items = result.rows("shows")
                    updated.addAll(items)
                    after=result.text("nextCursor")
                    if(after.isEmpty()) break
                    check(visited.add(after))
                }
                val next = updated.distinctBy { it["id"] }
                if (rail) session.rememberRail(uid, next)
                rows = next
                cursor=after
                failed=false
            } catch (e: Exception) {
                ensureActive()
                if (unavailable(e)) {
                    if (rail) session.rememberRail(uid, null)
                    rows = null
                }
                failed = true
            } finally {
                busy = false
            }
            delay(20000)
        }
    }
    val visibleRows = rows?.filterNot { it.text("id") == session.cancelledId }
    // Keep polling while hidden so a newly scheduled show can bring the section back.
    if (rail && visibleRows.isNullOrEmpty() && cursor.isEmpty() && !failed) return
    val body: @Composable () -> Unit = {
        visibleRows.orEmpty().forEach { show ->
            BrowseShowCard(show,uid,rail) {
                session.source=if(rail)"browse" else "list_$scope"
                session.token=show.text("id")
            }
        }
        if(failed || (!rail && cursor.isNotEmpty())) TextButton({page++},enabled=!busy) { Text(stringResource(if(failed) S.gift_try_again else S.schedule_view_all), style = CorusFont.custom(800,15)) }
        else if (!rail && visibleRows?.isEmpty() == true) EmptyShowList(scope)
        else if (rows == null) {
            Box(Modifier.width(showCardWidth()).height(208.dp)
                .background(C.CardBackground, RoundedCornerShape(18.dp)))
        }
    }
    if (rail) {
        LaunchedEffect(uid, active) {
            if (active) session.event("section_viewed", null, "browse", emptyMap())
        }
        Column(Modifier.padding(bottom = 6.dp)) {
            ScheduledSectionTitle(onViewAll)
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) { body() }
        }
    }
    else Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) { body() }
}

@Composable
internal fun ShowHost(vm:LiveViewModel,uid:String,client:Boolean?,profile:(String)->Unit,setlist:(String)->Unit) {
    val session=vm.shows
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    val prefs = LocalContext.current.getSharedPreferences("scheduled_host_prompts", android.content.Context.MODE_PRIVATE)
    var promptId by remember(uid) { mutableStateOf<String?>(null) }
    DisposableEffect(uid) { onDispose { session.clearAccess(); session.token=null } }
    LaunchedEffect(uid,client,session.revision,lifecycle) {
        if (client != true) {
            session.clearAccess(disabledFor = uid.takeIf { client == false })
            return@LaunchedEffect
        }
        if (session.showsBrowseGoLive(uid)) session.clearAccess()
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while(isActive) {
                try {
                    val policy=showCall(uid,"availability")
                    if (policy.flag("enabled")) {
                        session.account = uid
                        try {
                            val result = showCall(uid, "getMyScheduledShow")
                            session.updateHost(uid, result)
                            val show = session.mine
                            if (show == null || !show.canPromptHost(uid, System.currentTimeMillis())) {
                                promptId = null
                            } else if (session.token == null && vm.state.value.canPresentHostReminder(uid) &&
                                claimHostReminder(prefs, uid, show.text("id"))) {
                                promptId = show.text("id")
                            }
                        } catch (failure: Exception) {
                            currentCoroutineContext().ensureActive()
                            if (unavailable(failure)) session.clearAccess()
                            // A transient lookup failure keeps this account's last verified slot.
                        }
                    } else session.clearAccess(disabledFor = uid.takeIf { policy["enabled"] == false })
                } catch(e:Exception) {
                    currentCoroutineContext().ensureActive()
                    // Keep the last verified availability through a transient refresh failure.
                    if (unavailable(e)) session.clearAccess()
                }
                delay(30000)
            }
        }
    }
    val ui by vm.state.collectAsState()
    if (ui.setup!=null || (ui.room!=null && !ui.minimized)) return
    session.mine?.takeIf {
        it.text("id") == promptId && session.enabled(uid) && session.token == null &&
            ui.canPresentHostReminder(uid) && it.canPromptHost(uid, System.currentTimeMillis())
    }?.let { show ->
        key(uid, promptId) {
            HostStartSheet(show, uid, close = { promptId = null }, restore = { setup ->
                if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED) && session.enabled(uid) &&
                    session.token == null && vm.state.value.canPresentHostReminder(uid)) {
                    vm.restoreShow(setup)
                }
            })
        }
    }
    session.token?.let { key(uid,it) { ShowDetail(session,uid,it,lifecycle,setlist,vm::joinShow,vm::restoreShow,vm::showEvent,profile=profile, loadProfiles=vm::listenerProfiles, instagram=vm.instagramShareEnabled, storyEvent=vm::storyEvent) } }
}

internal fun LiveUiState.canPresentHostReminder(owner: String) =
    uid == owner && access != null && room == null && setup == null && !checkingSetupAccess &&
        shownInvite == null && pendingInvitePush == null && !joiningInvite && joiningRoom == null &&
        roomJoinPrompt == null && ended == null && !needsClub && !hostProviderPrompt

internal fun LiveFields.canPromptHost(uid: String, now: Long) =
    text("hostId") == uid && text("status") == "scheduled" && flag("canStart") && waiting(now)

internal fun claimHostReminder(prefs: android.content.SharedPreferences, uid: String, id: String): Boolean {
    val key = "$uid.$id"
    if (prefs.getBoolean(key, false)) return false
    prefs.edit().putBoolean(key, true).apply()
    return true
}

private suspend fun loadShowSetup(
    uid: String, id: String, start: Boolean,
    request: suspend (String, String, LiveFields) -> LiveFields,
): LiveSetup {
    val fresh=request("get",id,mapOf("includeWelcome" to true))["show"].liveFields()!!
    check(fresh.validDetail(id) && fresh.text("hostId") == uid)
    check(fresh.text("status") in listOf("scheduled", "missed"))
    val target = if (start) {
        check(fresh.flag("canStart") && fresh.waiting(System.currentTimeMillis()))
        val prepared = request("prepare", id, emptyMap())
        check(prepared["show"].liveFields()?.number("revision") == fresh.number("revision"))
        prepared.text("roomId").also { check(it.isNotBlank()) }
    } else java.util.UUID.randomUUID().toString()
    val audio=fresh["welcomeDraft"].liveFields()
    return LiveSetup(id=target,schedule=fresh+("editing" to !start),title=fresh.text("title"),
        roomDescription=fresh.text("description"),roomImageURL=null,
        queue=fresh.rows("queue").mapNotNull(LiveTrack::parse),publicHostingAllowed=true,
        notifyFollowers=fresh.flag("notifyLiveFollowers"),invitees=fresh.rows(if(start) "djs" else "invitations").map { LivePerson.parse(it["person"].liveFields() ?: it).copy(uid = it.text("uid")) },
        welcome=audio?.let { LiveRecording(Base64.decode(it.text("data"),0),(it["duration"] as Number).toDouble()) })
}

@Composable
internal fun HostStartSheet(
    show: LiveFields, uid: String, close: () -> Unit, restore: (LiveSetup) -> Unit,
    request: suspend (String, String, LiveFields) -> LiveFields = { action, id, fields -> showCall(uid, action, id, fields) },
) {
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    val start = Instant.ofEpochMilli(show.number("startsAt")).atZone(ZoneId.systemDefault())
    LaunchedEffect(start) {
        delay(show.number("startsAt") + 1_800_001L - System.currentTimeMillis())
        close()
    }
    LiveSheet(null, close, dismissEnabled = !busy, guardDismissGestures = true,
        compactTitleSpacing = true, horizontalContentPadding = 0.dp) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(48.dp))
            Text(stringResource(S.schedule_start_prompt_title), modifier = Modifier.weight(1f),
                style = CorusFont.screenTitle, color = C.Text, textAlign = TextAlign.Center)
            CorusHeaderIconButton({ if (!busy) close() }, Icons.Default.Close,
                stringResource(S.corus_live_close), tint = C.Secondary)
        }
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (show.text("imageURL").isNotBlank() || !(show["queueArtworkURLs"] as? List<*>).isNullOrEmpty()) {
                Art(show, prompt = true)
            } else {
                show["host"].liveFields()?.let { LiveAvatar(LivePerson.parse(it), 64.dp) }
            }
            Text(show.text("title"), style = CorusFont.custom(800, 24), color = C.Text, textAlign = TextAlign.Center)
            Text(showDateLabel(start), style = CorusFont.body, color = C.Secondary, textAlign = TextAlign.Center)
            Text(stringResource(S.schedule_start_prompt_hint), style = CorusFont.caption, color = C.Secondary, textAlign = TextAlign.Center)
            if (failed) Text(stringResource(S.schedule_error), style = CorusFont.caption, color = C.Secondary, textAlign = TextAlign.Center)
            LivePrimary(stringResource(S.schedule_start_show), enabled = !busy, loading = busy) {
                if (!busy) {
                    busy = true
                    failed = false
                    scope.launch {
                        try {
                            val setup = loadShowSetup(uid, show.text("id"), true, request)
                            currentCoroutineContext().ensureActive()
                            close()
                            restore(setup)
                        } catch (error: Exception) {
                            currentCoroutineContext().ensureActive()
                            failed = true
                        } finally { busy = false }
                    }
                }
            }
            TextButton(close, Modifier.fillMaxWidth().heightIn(min = 44.dp), enabled = !busy) {
                Text(stringResource(S.schedule_not_now), style = CorusFont.body, color = C.Secondary)
            }
        }
    }
}

@Composable
private fun showDateLabel(start: ZonedDateTime): String {
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val clock = if (android.text.format.DateFormat.is24HourFormat(LocalContext.current)) "Hm" else "hm"
    val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "EMMMd" + clock)
    return start.format(DateTimeFormatter.ofPattern(pattern, locale))
}

@Composable
private fun ShowDatePanel(show: LiveFields, now: Long, owner: Boolean) {
    val start = Instant.ofEpochMilli(show.number("startsAt")).atZone(ZoneId.systemDefault())
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val remaining = show.number("startsAt") - now
    val status = when (show.text("status")) {
        "live" -> stringResource(S.live_browse_now)
        "ended" -> stringResource(S.schedule_ended)
        "cancelled" -> stringResource(S.schedule_cancelled)
        "missed" -> stringResource(S.schedule_missed)
        else -> when {
            remaining < -1800000L -> stringResource(S.schedule_missed)
            remaining <= 0 && !owner -> null
            remaining <= 0 -> stringResource(S.schedule_waiting)
            else -> {
                val minutes = (remaining / 60000).coerceAtLeast(1)
                val duration = remember(minutes, locale) {
                    val day = minutes >= 1440
                    val formatter = android.icu.text.MeasureFormat.getInstance(locale,
                        if (day) android.icu.text.MeasureFormat.FormatWidth.WIDE else android.icu.text.MeasureFormat.FormatWidth.SHORT)
                    val parts = buildList {
                        if (day) add(android.icu.util.Measure(minutes / 1440, android.icu.util.MeasureUnit.DAY))
                        else {
                            if (minutes >= 60) add(android.icu.util.Measure(minutes / 60, android.icu.util.MeasureUnit.HOUR))
                            if (minutes % 60 > 0) add(android.icu.util.Measure(minutes % 60, android.icu.util.MeasureUnit.MINUTE))
                        }
                    }
                    formatter.formatMeasures(*parts.toTypedArray())
                }
                stringResource(S.schedule_starts_in, duration)
            }
        }
    }
    Row(Modifier.fillMaxWidth().background(C.SheetControlBackground, RoundedCornerShape(16.dp)).padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icon(Icons.Default.DateRange, null, Modifier.width(30.dp).height(22.dp), tint = C.Accent)
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LiveText(showDateLabel(start), CorusFont.custom(800,15))
            LiveText(start.zone.getDisplayName(java.time.format.TextStyle.FULL, locale), CorusFont.caption, C.Secondary)
            if (status != null) LiveText(status, CorusFont.captionMedium)
        }
    }
}

@Composable
private fun DjInvitationCard(host: String, busy: Boolean, respond: (Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.SheetControlBackground, RoundedCornerShape(16.dp)).padding(16.dp)) {
        LiveText(stringResource(S.schedule_dj_invite_title), CorusFont.custom(800, 15))
        if (host.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            LiveText(stringResource(S.schedule_dj_invite_body, "@$host"), CorusFont.caption, C.Secondary)
        }
        Spacer(Modifier.height(14.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            for (accept in listOf(true, false)) {
                Button(
                    onClick = { respond(accept) },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    enabled = !busy,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (accept) C.Accent else C.Secondary.copy(alpha = .14f),
                        contentColor = if (accept) Color.White else C.Text,
                    ),
                    contentPadding = PaddingValues(8.dp),
                ) {
                    LiveText(stringResource(if (accept) S.schedule_activity_accept else S.schedule_activity_decline),
                        CorusFont.custom(800, 15), LocalContentColor.current)
                }
            }
        }
    }
}

@Composable
private fun DetailShare(primary: Boolean, click: () -> Unit) {
    Button(click, Modifier.fillMaxWidth().heightIn(min = 48.dp), shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = if (primary) C.Accent else C.SheetControlBackground,
            contentColor = if (primary) Color.White else C.Accent)) {
        Icon(Icons.Default.Share, null, Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        LiveText(stringResource(S.schedule_share), CorusFont.custom(800, 15), LocalContentColor.current)
    }
}

@Composable
private fun DetailQueue(tracks: List<LiveFields>) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LiveText(stringResource(S.schedule_queue_preview).uppercase(), CorusFont.sectionHeader, C.Secondary)
        Column(Modifier.fillMaxWidth().background(C.SheetControlBackground, RoundedCornerShape(16.dp))) {
            tracks.take(3).forEachIndexed { index, song ->
                if (index > 0) HorizontalDivider(Modifier.padding(start = 62.dp), color = C.Secondary.copy(.2f))
                Row(Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    val cover = Modifier.size(36.dp).clip(RoundedCornerShape(6.dp)).background(C.Skeleton)
                    if (song.text("artwork").isBlank()) Icon(Icons.Default.MusicNote, null, cover.padding(8.dp), tint = C.Secondary)
                    else AsyncImage(song["artwork"], null, cover, contentScale = ContentScale.Crop)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        LiveText(song.text("title"), CorusFont.bodyMedium, lines = 1)
                        LiveText(song.text("artist"), CorusFont.caption, C.Secondary, lines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailIntro(show: LiveFields, now: Long, owner: Boolean) {
    val art = show.text("imageURL").isNotBlank() || (show["queueArtworkURLs"] as? List<*>)?.isNotEmpty() == true
    val description = show.text("description")
    var expanded by remember(description) { mutableStateOf(false) }
    val measure = rememberTextMeasurer()
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val long = description.isNotEmpty() && measure.measure(AnnotatedString(description), style = CorusFont.body,
            maxLines = 5, constraints = Constraints(maxWidth = constraints.maxWidth)).hasVisualOverflow
        Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (!art && (show.flag("talkShow") || show.flag("featured"))) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (show.flag("talkShow")) ShowBadge(true)
                        if (show.flag("featured")) ShowBadge(false)
                    }
                }
                LiveText(show.text("title"), CorusFont.body.copy(fontSize = 30.sp, lineHeight = 35.sp, fontWeight = FontWeight.Bold))
                if (!long && description.isNotEmpty()) LiveText(description)
            }
            if (art) Art(show, detail = true)
            ShowDatePanel(show, now, owner)
            if (long) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LiveText(stringResource(S.schedule_about).uppercase(), CorusFont.sectionHeader, C.Secondary)
                LiveText(description, modifier = Modifier.animateContentSize(), lines = if (expanded) Int.MAX_VALUE else 5)
                if (!expanded) TextButton({ expanded = true }, contentPadding = PaddingValues(0.dp)) {
                    LiveText(stringResource(S.parity_25911d48e023), color = C.Accent)
                }
            }
        }
    }
}

@Composable
private fun RoomAction(show: LiveFields, owner: Boolean, busy: Boolean, enter: () -> Unit) {
    if (show.text("status") in listOf("live", "ended") && show.text("roomId").isNotEmpty()) {
        LivePrimary(stringResource(when {
            show.text("status") == "ended" -> S.corus_live_live_setlist
            owner -> fm.corus.android.R.string.live_join_room
            else -> S.schedule_join_live
        }), enabled = !busy, onClick = enter)
    }
}

@Composable
internal fun ShowDetail(session:ShowSession,uid:String,token:String,lifecycle:Lifecycle,setlist:(String)->Unit,
    join:(String,String)->Unit, restore:(LiveSetup)->Unit, track:(String,String)->Unit,profile:(String)->Unit={},
    instagram:Boolean=false, storyEvent:(String,String,String,String)->Unit={_,_,_,_->},
    loadProfiles: suspend (List<String>) -> Map<String, LivePerson> = { emptyMap() },
    request:suspend (String,String,LiveFields)->LiveFields={action,id,fields->showCall(uid,action,id,fields)}) {
    var current by remember { mutableStateOf<LiveFields?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var retry by remember { mutableIntStateOf(0) }
    var error by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var missing by remember { mutableStateOf(false) }
    var expired by remember(current?.get("inviteAt")) { mutableStateOf(false) }
    var cancel by remember { mutableStateOf(false) }
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    fun close() { session.token=null }
    val calendar=androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if(result.resultCode==android.app.Activity.RESULT_OK) current?.let {track("calendar_saved",it.text("id"))}
    }
    fun act(block:suspend ()->Unit) {
        if(busy) return
        busy=true
        scope.launch {
            try { block(); session.revision++; retry++ }
            catch(e:Exception) { currentCoroutineContext().ensureActive(); error=true }
            finally { busy=false }
        }
    }
    var viewed by remember(token) {mutableStateOf(false)}
    val entrySource=remember(token){session.source}
    var waited by remember(token) {mutableStateOf(false)}
    LaunchedEffect(current,now) {
        val detail=current ?: return@LaunchedEffect
        if(!viewed) {
            viewed=true
            val room=detail.text("roomId")
            if(entrySource=="push_live" && detail.text("status")=="live" && room.matches(Regex("[a-zA-Z0-9_-]{16,80}"))) {
                join(detail.text("id"),room)
                close()
                return@LaunchedEffect
            }
            session.event("detail_viewed",detail.text("id"),entrySource,mapOf(
                "featured" to if(detail.flag("featured"))1 else 0, "rsvp_count" to detail.number("rsvpCount"),
                "dj_count" to detail.rows("djs").size, "status" to detail.text("status")))
        }
        if(detail.text("hostId")!=uid && detail.waiting(now))waited=true
    }
    LaunchedEffect(lifecycle,current?.get("startsAt")) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            val start=current?.number("startsAt") ?: return@repeatOnLifecycle
            for(edge in listOf(start-1800000,start+1800001)){
                delay((edge-System.currentTimeMillis()).coerceAtLeast(0))
                now=System.currentTimeMillis()
            }
        }
    }
    LaunchedEffect(lifecycle,retry) {
        if(!token.matches(Regex("[a-zA-Z0-9]{8}|[a-zA-Z0-9_-]{16,80}"))) {
            missing=true
            return@LaunchedEffect
        }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while(isActive) {
                try {
                    current=request("get",token,emptyMap())["show"].liveFields()?.takeIf { it.validDetail(token) }
                    if(current==null){missing=true;break}
                    missing=false
                    error=false
                } catch(e:Exception) { currentCoroutineContext().ensureActive(); missing=unavailable(e); error=!missing; current=null; break }
                now=System.currentTimeMillis()
                val show=current
                val edge=(show?.number("startsAt") ?: 0L)-now-1800000
                delay(if(show?.waiting(now)==true) minOf(3000L,edge+3600001) else if(edge>0) minOf(edge,20000L) else 20000L)
            }
        }
    }
    var sharing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var reporting by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    fun enter(show: LiveFields) = act {
        val id = show.text("id")
        val status = show.text("status")
        val room = show.text("roomId")
        val fresh = checkNotNull(request("get", id, emptyMap())["show"].liveFields())
        check(fresh.validDetail(id) && fresh.text("status") == status && fresh.text("roomId") == room)
        if (status == "live") {
            session.source=if(waited)"waiting" else entrySource
            join(id,room)
        } else setlist(room)
        close()
    }
    LiveSheet(null, ::close, large = true, fixedTopGap = 12.dp, horizontalContentPadding = 0.dp,
        guardDismissGestures = true,
        compactTitleSpacing = true) {
          Column(Modifier.fillMaxSize().navigationBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            val detail = current
            if (detail != null) {
                val host = detail.text("hostId") == uid
                Row(Modifier.fillMaxWidth().heightIn(min = 60.dp).padding(horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp)) {
                        if (!host) {
                            CorusHeaderIconButton({ menu = true }, Icons.Default.MoreHoriz, stringResource(S.schedule_more_options))
                            DropdownMenu(menu, { menu = false }, containerColor = C.SheetControlBackground) {
                                DropdownMenuItem({ Text(stringResource(S.schedule_share), style = CorusFont.body) }, { menu = false; sharing = true })
                                if (session.enabled(uid) && detail.text("invitation") == "accepted" && detail.inviteOpen(now))
                                    DropdownMenuItem({ Text(stringResource(S.schedule_leave_lineup), style = CorusFont.body) }, { menu = false; leaving = true })
                                DropdownMenuItem({ Text(stringResource(fm.corus.android.R.string.report_title), style = CorusFont.body) }, { menu = false; reporting = true })
                            }
                        } else if (detail.text("status") == "scheduled" && detail.waiting(now)) {
                            IconButton({ sharing = true }) { Icon(Icons.Default.Share, stringResource(S.schedule_share), tint = C.Secondary) }
                        }
                    }
                    LiveText(stringResource(S.schedule_details), CorusFont.screenTitle.copy(textAlign = androidx.compose.ui.text.style.TextAlign.Center),
                        modifier = Modifier.weight(1f))
                    CorusHeaderIconButton(::close, Icons.Default.Close, stringResource(S.corus_live_close), tint = C.Secondary)
                }
            }
            Column(Modifier.weight(1f).widthIn(max = 560.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(20.dp),
                verticalArrangement = if (detail == null) Arrangement.Center else Arrangement.spacedBy(18.dp),
                horizontalAlignment = if (detail == null) Alignment.CenterHorizontally else Alignment.Start) {
                if(missing || (current==null && error)) {
                    ShowUnavailable(missing,::close){error=false;retry++}
                } else if(error) Text(stringResource(S.schedule_error), style = CorusFont.body)
                val show=current
                if(show==null && !error && !missing) CircularProgressIndicator()
                if(show!=null) {
                    val id=show.text("id")
                    val owner=show.text("hostId")==uid
                    DetailIntro(show, now, owner)
                    if (!owner) RoomAction(show, false, busy) { enter(show) }
                    if(!owner && session.enabled(uid) && (expired || (show.text("invitation")=="pending" && !show.inviteOpen(now)))) Text(stringResource(S.schedule_invite_expired), style = CorusFont.caption)
                    else if(!owner && session.enabled(uid) && show.text("invitation") in listOf("pending","accepted") && show.inviteOpen(now)) {
                        val pending=show.text("invitation")=="pending"
                        fun respond(yes:Boolean){act{
                            if(!show.inviteOpen(System.currentTimeMillis())) {expired=true;return@act}
                            try {request("respondInvite",id,mapOf("accept" to yes) +
                                if(pending && show["inviteAt"]!=null) mapOf("inviteAt" to show.number("inviteAt")) else emptyMap())}
                            catch(e:Exception){if(unavailable(e))expired=true else throw e}
                        }}
                        if (pending) {
                            val host = show["host"].liveFields()?.let(LivePerson::parse)?.username.orEmpty().trimStart('@')
                            DjInvitationCard(host, busy, ::respond)
                        } else if (leaving) AlertDialog({leaving=false},
                            title = {Text(stringResource(S.schedule_leave_lineup_title), style = CorusFont.custom(800,16))},
                            text = {Text(stringResource(S.schedule_leave_lineup_message), style = CorusFont.body)},
                            confirmButton = {TextButton({leaving=false;respond(false)},enabled=!busy){Text(stringResource(S.schedule_leave_lineup_confirm), style = CorusFont.custom(800,15))}},
                            dismissButton = {TextButton({leaving=false}){Text(stringResource(S.schedule_keep_spot), style = CorusFont.custom(800,15))}})
                    }
                    if(!owner && show.waiting(now)) Row(
                        Modifier.fillMaxWidth().semantics(mergeDescendants = true) {}
                            .background(C.SheetControlBackground, RoundedCornerShape(16.dp)).padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Default.Schedule, null, Modifier.width(30.dp).height(22.dp), tint = C.Accent)
                        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            LiveText(stringResource(S.schedule_waiting_room), CorusFont.body.copy(fontWeight = FontWeight.Bold))
                            LiveText(stringResource(S.schedule_waiting_room_hint), CorusFont.caption, C.Secondary)
                        }
                    } else if(!owner && show.canRSVP(now)) {
                        fun rsvp(join:Boolean) { act {
                            check(show.canRSVP(System.currentTimeMillis()))
                            request("rsvp",id,mapOf("join" to join,"source" to session.source))
                        } }
                        if(show.flag("rsvpd")) Column(Modifier.fillMaxWidth().background(C.SheetControlBackground, RoundedCornerShape(20.dp))) {
                            Row(Modifier.fillMaxWidth().heightIn(min = 62.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.CheckCircle, null, tint = C.Accent)
                                LiveText(stringResource(S.schedule_youre_going), CorusFont.body.copy(fontWeight = FontWeight.Bold), C.Accent)
                            }
                            HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = C.Secondary.copy(alpha = .2f))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                TextButton({
                                    val start=show.number("startsAt")
                                    runCatching { calendar.launch(Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI)
                                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,start).putExtra(CalendarContract.EXTRA_EVENT_END_TIME,start+3600000)
                                        .putExtra(CalendarContract.Events.TITLE,show.text("title")).putExtra(CalendarContract.Events.DESCRIPTION,show.text("shareURL")));track("calendar_opened",id) }.onFailure {error=true}
                                },Modifier.weight(1f).heightIn(min = 50.dp),enabled=!busy){LiveText(stringResource(S.schedule_calendar), CorusFont.captionMedium, C.Accent)}
                                VerticalDivider(Modifier.height(20.dp), color = C.Secondary.copy(alpha = .2f))
                                TextButton({rsvp(false)},Modifier.weight(1f).heightIn(min = 50.dp),enabled=!busy){LiveText(stringResource(S.schedule_cancel_rsvp), CorusFont.captionMedium, C.Secondary)}
                            }
                        } else LivePrimary(stringResource(S.schedule_rsvp), enabled = !busy) { rsvp(true) }
                    }
                    val count=show.number("rsvpCount").toInt()
                    fun visit(person:String){ if(person.isNotBlank()){close();profile(person)} }
                    if(!owner && count>0) key(id,count) { Attendees(id,count,::visit,request) }
                    ShowLineup(show, uid, loadProfiles, ::visit) {
                        if (owner && count > 0) key(id,count) {
                            HorizontalDivider(Modifier.padding(start = 62.dp), color = C.Secondary.copy(.2f))
                            Attendees(id,count,::visit,request)
                        }
                    }
                    val preview = show.rows(if(owner) "queue" else "queuePreview").take(3)
                    if (preview.isNotEmpty()) DetailQueue(preview)
                    var reason by remember {mutableStateOf("")}
                    if(reporting)AlertDialog({reporting=false},text={OutlinedTextField(reason,{reason=limitLiveCharacters(it,500)},textStyle=CorusFont.body)},
                        confirmButton={TextButton({act{request("report",id,mapOf("reason" to reason));reporting=false}},
                            enabled=!busy && reason.isNotBlank()){Text(stringResource(S.corus_live_submit_report), style = CorusFont.custom(800,15))}})
                    if (!owner) DetailShare(false) { sharing = true }
                    if(sharing) {
                        LaunchedEffect(id) { session.event("share_opened",id,"details",emptyMap()) }
                        ShowPoster(show,instagram,storyEvent){sharing=false}
                    }
                }
            }
            if (detail != null && detail.text("hostId") == uid && session.enabled(uid)) {
                val show = detail
                val id = show.text("id")
                val status = show.text("status")
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    RoomAction(show, true, busy) { enter(show) }
                    if (status != "scheduled" || !show.waiting(now)) DetailShare(status == "scheduled") { sharing = true }
                    if(status in listOf("scheduled","missed")) {
                        fun restore(start:Boolean) { act {
                            restore(loadShowSetup(uid, id, start, request))
                        } }
                        if (status == "scheduled" && show.flag("canStart") && show.waiting(now)) {
                            LivePrimary(stringResource(S.corus_live_go_live), enabled = !busy) {
                                restore(true)
                            }
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                            TextButton({restore(false)},Modifier.weight(1f),enabled=!busy){Text(stringResource(S.schedule_edit_show), color = C.Accent, style = CorusFont.custom(800,15))}
                            TextButton({cancel=true},Modifier.weight(1f),enabled=!busy){Text(stringResource(S.schedule_cancel_show), color = MaterialTheme.colorScheme.error, style = CorusFont.custom(800,15))}
                        }
                        if (cancel) CancelShowDialog(
                            title = stringResource(S.schedule_cancel_show),
                            message = show.text("title"),
                            onDismiss = { cancel = false },
                            onConfirm = {
                                cancel = false
                                act {
                                    request("cancel", id, emptyMap())
                                    session.cancellationSucceeded(id)
                                }
                            },
                        )
                    }
                }
            }
          }
    }
}

@Composable
internal fun CancelShowDialog(
    title: String,
    message: String? = null,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = C.SheetBackground,
        tonalElevation = 0.dp,
        titleContentColor = C.Text,
        textContentColor = C.Secondary,
        title = { Text(title, style = CorusFont.custom(800, 16)) },
        text = message?.let { { Text(it, style = CorusFont.body) } },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(S.schedule_cancel_show), color = C.Error, style = CorusFont.custom(800, 15))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(S.schedule_keep_show), color = C.Accent, style = CorusFont.custom(800, 15))
            }
        },
    )
}

@Composable
internal fun ShowLineup(
    show: LiveFields, uid: String,
    loadProfiles: suspend (List<String>) -> Map<String, LivePerson>,
    visit: (String) -> Unit, footer: @Composable () -> Unit = {},
) {
    val people = (listOfNotNull(show["host"].liveFields()) + show.rows("djs")).map(LivePerson::parse)
    val ids = people.map { it.uid }.filter { it.isNotBlank() }.distinct()
    var profiles by remember(uid, show["id"]) { mutableStateOf(emptyMap<String, LivePerson>()) }
    // Profile reads must never block the waiting room or determine show availability.
    LaunchedEffect(uid, show["id"], ids) {
        profiles = profiles.filterKeys { it in ids }
        while (isActive) {
            val missing = ids.filter { profiles[it]?.profile == null }
            if (missing.isEmpty()) break
            try {
                val fetched = loadProfiles(missing)
                ensureActive()
                profiles = profiles + fetched.filter { (id, person) ->
                    id in missing && person.uid == id && person.profile?.id == id
                }
            } catch (e: Exception) { ensureActive() }
            if (ids.all { profiles[it]?.profile != null }) break
            delay(30_000)
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        LiveText(stringResource(S.schedule_lineup).uppercase(), CorusFont.sectionHeader, C.Secondary)
        Column(Modifier.fillMaxWidth().background(C.SheetControlBackground, RoundedCornerShape(16.dp))) {
            people.forEach { fallback ->
                val person = profiles[fallback.uid] ?: fallback
                val user = person.profile
                Row(Modifier.fillMaxWidth().heightIn(min = 68.dp)
                    .clickable(enabled = person.uid.isNotBlank()) { visit(person.uid) }
                    .padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    UserAvatarView(user?.avatarURL ?: person.avatar ?: fallback.avatar, user?.avatarThumbURL,
                        displayName = user?.displayName?.takeIf { it.isNotBlank() } ?: person.username,
                        size = 36.dp, usesSolidLoadingPlaceholder = true)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        LiveProfileName(person)
                        user?.displayName?.takeIf { it.isNotBlank() }?.let {
                            LiveText(it, CorusFont.caption, C.Secondary, lines = 1)
                        }
                    }
                    Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp), tint = C.Secondary)
                }
            }
            footer()
        }
    }
}

@Composable
private fun Person(fields:LiveFields,visit:(String)->Unit) {
    val person=LivePerson.parse(fields)
    Row(Modifier.fillMaxWidth().heightIn(min=68.dp).clickable {visit(person.uid)}.padding(horizontal=16.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        LiveAvatar(person,40.dp)
        LiveText("@"+person.username.trimStart('@'), modifier = Modifier.weight(1f), lines = 1)
        Icon(Icons.Default.ChevronRight, null, Modifier.size(18.dp), tint = C.Secondary)
    }
}

@Composable
private fun Attendees(id:String,count:Int,visit:(String)->Unit,request:suspend (String,String,LiveFields)->LiveFields) {
    var open by remember { mutableStateOf(false) }
    var people by remember { mutableStateOf(listOf<LiveFields>()) }
    var cursor by remember { mutableStateOf("") }
    var page by remember { mutableIntStateOf(0) }
    var failed by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(page) {
        try {
            loading=true
            val response=request("attendees",id,if(cursor.isEmpty()) emptyMap() else mapOf("after" to cursor))
            people=(people+response.rows("people")).distinctBy { it["uid"] }
            val next = response.text("nextCursor")
            check(next.isEmpty() || next != cursor)
            cursor = next
            failed=false
        } catch(e:Exception) { currentCoroutineContext().ensureActive(); failed=true }
        finally { loading=false }
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.SheetControlBackground)
            .clickable { open = true }.heightIn(min = 52.dp).padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val preview = people.take(3)
        val pending = loading && preview.isEmpty()
        val slots = if (pending) count.coerceAtMost(3) else preview.size
        if (slots > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                repeat(slots) { index ->
                    Box(Modifier.size(28.dp).clip(CircleShape).background(C.SheetControlBackground)
                        .border(2.dp, C.SheetControlBackground, CircleShape)) {
                        if (pending) {
                            Box(Modifier.fillMaxSize().shimmer().background(C.Skeleton))
                        } else {
                            val person = LivePerson.parse(preview[index])
                            UserAvatarView(
                                avatarURL = person.avatar,
                                displayName = person.username,
                                size = 28.dp,
                                usesSolidLoadingPlaceholder = person.avatar.isNullOrBlank(),
                            )
                        }
                    }
                }
            }
        }
        Text(pluralStringResource(S.schedule_rsvp_count_plural, count, count), Modifier.weight(1f), color = C.Text, style = CorusFont.body)
        Icon(Icons.Filled.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = C.Secondary)
    }
    if (open) LiveSheet(stringResource(S.schedule_rsvps), { open = false }, large = true, showCloseButton = true) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            people.forEach { Person(it, visit) }
            if (loading) CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally), color = C.Accent)
            else if (!failed && cursor.isBlank() && people.isEmpty()) {
                LiveText(stringResource(S.schedule_attendees_empty), CorusFont.username)
                LiveText(stringResource(S.schedule_attendees_empty_note), CorusFont.caption, C.Secondary)
            } else if (failed || cursor.isNotBlank()) {
                if (failed) LiveText(stringResource(S.schedule_attendees_error), color = C.Secondary)
                TextButton({ page++ }) { Text(stringResource(if (failed) S.gift_try_again else S.schedule_view_all), style = CorusFont.custom(800,15)) }
            }
        }
    }
}

internal fun defaultShowDate(now: ZonedDateTime): ZonedDateTime {
    val earliest = now.plusHours(1)
    // Round forward on the timeline so a clock change cannot select an earlier offset.
    var candidate = earliest.truncatedTo(java.time.temporal.ChronoUnit.MINUTES)
    if (candidate.isBefore(earliest)) candidate = candidate.plusMinutes(1)
    while (candidate.minute % 30 != 0) candidate = candidate.plusMinutes(1)
    return candidate
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
internal fun InviteControls(row:LiveFields,account:String?,
    request:suspend (String,String,LiveFields)->LiveFields={action,id,fields->showCall(checkNotNull(account),action,id,fields)}) {
    val id=row.text("id")
    val at=row.number("inviteAt")
    val start=row.number("startsAt")
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var outcome by remember(row,account) {mutableStateOf(row.text("response"))}
    var retry by remember(row,account) {mutableIntStateOf(0)}
    var deadline by remember(row,account) {mutableLongStateOf(start+1800000)}
    val scope=rememberCoroutineScope()
    LaunchedEffect(row,account,deadline,lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            delay((deadline-System.currentTimeMillis()+1).coerceAtLeast(0))
            if(outcome !in listOf("accepted","declined")) outcome="expired"
        }
    }
    LaunchedEffect(row,account,retry,lifecycle) {
        if(outcome in listOf("accepted","declined"))return@LaunchedEffect
        if(at<=0 || System.currentTimeMillis()>deadline){outcome="expired";return@LaunchedEffect}
        if(account==null)return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while(isActive && outcome !in listOf("accepted","declined","expired")) {
                if(System.currentTimeMillis()>deadline){outcome="expired";break}
                if(outcome!="busy") {
                    try {
                        val show=request("get",id,emptyMap())["show"].liveFields().orEmpty()
                        if(outcome!="busy" && outcome !in listOf("accepted","declined","expired","retry")) {
                            deadline=minOf(start,show.number("startsAt"))+1800000
                            outcome=show.inviteState(at,System.currentTimeMillis())
                        }
                    } catch(e:Exception) {
                        currentCoroutineContext().ensureActive()
                        if(outcome !in listOf("busy","expired","accepted","declined"))outcome=if(unavailable(e)) "expired" else "retry"
                    }
                }
                if(outcome=="retry")break
                delay((deadline-System.currentTimeMillis()+1).coerceIn(1L,20000L))
            }
        }
    }
    when(outcome) {
        "accepted","declined","expired" -> Row(Modifier.padding(top=5.dp),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(7.dp)){
            Icon(when(outcome){"accepted"->Icons.Default.Check;"declined"->Icons.Default.Close;else->Icons.Default.Schedule},null,Modifier.size(14.dp),tint=C.Secondary)
            LiveText(stringResource(when(outcome){"accepted"->S.schedule_activity_accepted;"declined"->S.schedule_activity_declined;else->S.schedule_invite_expired}),CorusFont.caption,C.Secondary)
        }
        "retry" -> TextButton({outcome="";retry++}){Text(stringResource(S.schedule_invite_error)+" "+stringResource(S.gift_try_again), style = CorusFont.custom(800,15))}
        "pending" -> if(account!=null) FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            listOf(true,false).forEach { accept ->
                TextButton({
                    if(System.currentTimeMillis()>deadline) outcome="expired"
                    else if(outcome=="pending") {
                        outcome="busy"
                        scope.launch {
                            outcome=try {
                                request("respondInvite",id,mapOf("inviteAt" to at,"accept" to accept,"source" to "activity"))
                                if(accept)"accepted" else "declined"
                            } catch(e:Exception) { if(unavailable(e) || System.currentTimeMillis()>deadline) "expired" else "retry" }
                        }
                    }
                },contentPadding=PaddingValues(0.dp)) {
                    Text(stringResource(if(accept) S.schedule_activity_accept else S.schedule_activity_decline),
                        Modifier.background(if(accept) C.Accent else C.Divider,CircleShape).padding(horizontal=14.dp,vertical=7.dp),
                        color=if(accept) Color.White else C.Text,style=CorusFont.buttonSmall)
                }
            }
        }
        else -> if(account!=null) CircularProgressIndicator(Modifier.size(18.dp))
    }
}

@Composable
internal fun ShowUnavailable(missing:Boolean,close:()->Unit,retry:()->Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical=24.dp),horizontalAlignment=Alignment.CenterHorizontally,
        verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(stringResource(if(missing) S.schedule_show_unavailable else S.schedule_load_failed),
            style=CorusFont.custom(800,16),textAlign=androidx.compose.ui.text.style.TextAlign.Center)
        if(missing) Text(stringResource(S.schedule_show_unavailable_note),color=C.Secondary,textAlign=androidx.compose.ui.text.style.TextAlign.Center, style = CorusFont.body)
        else Button(retry){Text(stringResource(S.gift_try_again), style = CorusFont.custom(800,15))}
        OutlinedButton(close){Text(stringResource(S.corus_live_close), style = CorusFont.custom(800,15))}
    }
}
