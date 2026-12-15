package fm.corus.android.ui.screens.live

import android.content.Intent
import android.provider.CalendarContract
import android.util.Base64
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.*
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import coil3.request.allowHardware
import coil3.toBitmap
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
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
import java.time.format.FormatStyle

internal class ShowSession {
    var source = "shared_link"
    var account by mutableStateOf<String?>(null)
    var token by mutableStateOf<String?>(null)
    var mine by mutableStateOf<LiveFields?>(null)
    var notifications by mutableStateOf(false)
    var revision by mutableIntStateOf(0)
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
internal fun LiveFields.date() = Instant.ofEpochMilli(number("startsAt")).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)) + " " +
    java.text.SimpleDateFormat("z", java.util.Locale.getDefault()).format(java.util.Date(number("startsAt")))

@Composable
internal fun ShowBadge(talk: Boolean) {
    Text((if (talk) "" else "★ ") + stringResource(if (talk) S.schedule_talk_show else S.schedule_featured),
        Modifier.background(if (talk) Color(0xff1677ec) else Color.Black.copy(alpha=.75f), RoundedCornerShape(50))
            .padding(horizontal=7.dp, vertical=3.dp), color=Color.White, fontWeight=FontWeight.Bold, fontSize=11.sp, lineHeight=14.sp)
}

@Composable
private fun Art(show: LiveFields) {
    Box(Modifier.fillMaxWidth().aspectRatio(260f/86).clip(RoundedCornerShape(16.dp)).background(C.Skeleton)) {
        val covers = (show["queueArtworkURLs"] as? List<*>)?.filterIsInstance<String>().orEmpty()
        if (show.text("imageURL").isNotBlank()) AsyncImage(show["imageURL"], null, Modifier.fillMaxSize(), contentScale=ContentScale.Crop)
        else if(covers.isEmpty()) Icon(Icons.Default.MusicNote,null,Modifier.align(Alignment.Center).size(34.dp),tint=C.Accent)
        else Row(Modifier.fillMaxSize()) {
            covers.distinct().take(4).forEach {AsyncImage(it,null,Modifier.weight(1f).fillMaxHeight(),contentScale=ContentScale.Crop)}
        }
        Column(Modifier.align(Alignment.TopEnd).padding(8.dp), horizontalAlignment=Alignment.End, verticalArrangement=Arrangement.spacedBy(4.dp)) {
            if (show.flag("talkShow")) ShowBadge(true)
            if (show.flag("featured")) ShowBadge(false)
        }
    }
}

@Composable
internal fun ShowRail(session: ShowSession, uid: String, active: Boolean, refresh: Int) {
    var all by remember { mutableStateOf(false) }
    Column {
        Row(verticalAlignment=Alignment.CenterVertically) {
            Text(stringResource(S.schedule_scheduled), Modifier.weight(1f), fontWeight=FontWeight.Bold)
            TextButton({ all=true }) { Text(stringResource(S.schedule_view_all)) }
        }
        key(uid) { ShowList(session,uid,"all",active,refresh,true) }
    }
    if (all) Dialog({ all=false }) {
        var scope by remember { mutableStateOf("all") }
        Surface(shape=RoundedCornerShape(22.dp), color=C.Background) {
            Column(Modifier.padding(14.dp)) {
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    mapOf("all" to S.concert_tab_all,"mine" to S.schedule_my_show,"rsvpd" to S.schedule_rsvpd,"dj" to S.schedule_djing).forEach { (k,v) ->
                        FilterChip(scope==k,{scope=k},{Text(stringResource(v))})
                    }
                }
                key(uid,scope) { ShowList(session,uid,scope,active,refresh,false) }
            }
        }
    }
}

@Composable
private fun ShowList(session:ShowSession,uid:String,scope:String,active:Boolean,refresh:Int,rail:Boolean) {
    var rows by remember { mutableStateOf(listOf<LiveFields>()) }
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
                    val result = if(scope=="mine") showCall(uid,"getMyScheduledShow") else
                        showCall(uid,"list",fields=mapOf("scope" to scope) + if(after.isEmpty()) emptyMap() else mapOf("cursor" to after))
                    val items = if(scope=="mine") listOfNotNull(result["show"].liveFields()) else result.rows("shows")
                    updated.addAll(items)
                    after=result.text("nextCursor")
                    if(after.isEmpty()) break
                    check(visited.add(after))
                }
                rows=updated.distinctBy { it["id"] }
                cursor=after
                failed=false
            } catch(e:Exception) { currentCoroutineContext().ensureActive(); failed=true }
            busy=false
            delay(20000)
        }
    }
    val body: @Composable () -> Unit = {
        rows.forEach { show ->
            Column((if(rail) Modifier.width(260.dp) else Modifier.fillMaxWidth()).clip(RoundedCornerShape(16.dp)).background(C.CardBackground).clickable { session.source=if(rail) "browse" else "list_$scope";session.token=show.text("id") }) {
                Art(show)
                Column(Modifier.fillMaxWidth().padding(12.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                    Text(show.text("title"),fontWeight=FontWeight.Bold,maxLines=2)
                    Text(show.date(),fontSize=13.sp)
                    val people=(listOfNotNull(show["host"].liveFields())+show.rows("djs")).map(LivePerson::parse)
                    Row(verticalAlignment=Alignment.CenterVertically) {
                        Row(horizontalArrangement=Arrangement.spacedBy((-7).dp)){people.take(3).forEach {LiveAvatar(it,22.dp)}}
                        Spacer(Modifier.width(8.dp))
                        Text(if(show.text("hostId")==uid)stringResource(S.schedule_hosted_by_you) else people.joinToString {it.username},color=C.Secondary,maxLines=1)
                    }
                }
            }
        }
        if(failed || (!rail && cursor.isNotEmpty())) TextButton({page++},enabled=!busy) { Text(stringResource(if(failed) S.gift_try_again else S.schedule_view_all)) }
        else if(rows.isEmpty() && !busy) Text(stringResource(S.schedule_empty))
    }
    if(rail) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement=Arrangement.spacedBy(12.dp)) { body() }
    else Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(16.dp)) { body() }
}

@Composable
internal fun ShowHost(vm:LiveViewModel,uid:String,client:Boolean,profile:(String)->Unit,setlist:(String)->Unit) {
    val session=vm.shows
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    var prompt by remember { mutableStateOf(false) }
    var dismissed by remember { mutableStateOf("") }
    DisposableEffect(uid) { onDispose { session.account=null; session.mine=null; session.token=null } }
    LaunchedEffect(uid,client,session.revision,lifecycle) {
        if(!client) { session.account=null; session.mine=null; return@LaunchedEffect }
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while(isActive) {
                try {
                    val policy=showCall(uid,"availability")
                    session.account=uid.takeIf { policy.flag("enabled") }
                    session.notifications=policy.flag("notificationsEnabled")
                    session.mine=if(session.enabled(uid)) showCall(uid,"getMyScheduledShow")["show"].liveFields()?.takeIf {it.text("hostId")==uid} else null
                    val mine=session.mine
                    prompt=mine?.flag("canStart")==true && mine.text("hostId")==uid && mine.text("id")!=dismissed && session.token==null
                } catch(e:Exception) { currentCoroutineContext().ensureActive(); session.account=null; session.mine=null }
                delay(30000)
            }
        }
    }
    val ui by vm.state.collectAsState()
    if (ui.setup!=null || (ui.room!=null && !ui.minimized)) return
    session.mine?.takeIf { prompt && ui.room==null && session.token==null && session.enabled(uid) }?.let { show ->
        fun close() { dismissed=show.text("id"); prompt=false }
        AlertDialog({close()}, title={Text(stringResource(S.schedule_start_prompt_title))},text={Text(show.text("title"))},
            confirmButton={TextButton({close();session.token=show.text("id")}){Text(stringResource(S.schedule_view_show))}},
            dismissButton={TextButton({close()}){Text(stringResource(S.schedule_not_now))}})
    }
    session.token?.let { key(uid,it) { ShowDetail(session,uid,it,lifecycle,setlist,vm::joinShow,vm::restoreShow,vm::showEvent,profile=profile) } }
}

@Composable
internal fun ShowDetail(session:ShowSession,uid:String,token:String,lifecycle:Lifecycle,setlist:(String)->Unit,
    join:(String,String)->Unit, restore:(LiveSetup)->Unit, track:(String,String)->Unit,profile:(String)->Unit={},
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
    fun act(block:suspend ()->Unit) {
        if(busy) return
        busy=true
        scope.launch {
            try { block(); session.revision++; retry++ }
            catch(e:Exception) { currentCoroutineContext().ensureActive(); error=true }
            finally { busy=false }
        }
    }
    LaunchedEffect(current?.get("id")) { current?.let {track("detail_viewed",it.text("id"))} }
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
    Dialog(::close) {
        Surface(shape=RoundedCornerShape(24.dp),color=C.Background) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(18.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if(missing || (current==null && error)) {
                    ShowUnavailable(missing,::close){error=false;retry++}
                } else if(error) Text(stringResource(S.schedule_error))
                val show=current
                if(show==null && !error && !missing) CircularProgressIndicator()
                if(show!=null) {
                    val id=show.text("id")
                    val owner=show.text("hostId")==uid
                    val status=show.text("status")
                    val room=show.text("roomId")
                    Text(show.text("title"),style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.Bold)
                    var more by remember { mutableStateOf(false) }
                    var clipped by remember { mutableStateOf(false) }
                    if(show.text("description").isNotEmpty()) {
                        Text(show.text("description"),Modifier.animateContentSize(),maxLines=if(more) Int.MAX_VALUE else 5,onTextLayout={clipped=it.hasVisualOverflow})
                        if(clipped) TextButton({more=true}) { Text(stringResource(S.parity_see_more)) }
                    }
                    Art(show)
                    Text(show.date(),fontWeight=FontWeight.Bold)
                    if(status in listOf("live","ended") && room.isNotEmpty()) Button({
                        act {
                            val fresh=request("get",id,emptyMap())["show"].liveFields()!!
                            check(fresh.validDetail(id) && fresh.text("status")==status && fresh.text("roomId")==room)
                            if(status=="live") join(id,room) else setlist(room)
                            close()
                        }
                    },Modifier.fillMaxWidth(),enabled=!busy) { Text(stringResource(if(status=="live") S.schedule_join_live else S.corus_live_view_setlist)) }
                    else if(!owner && show.waiting(now)) Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp)) {
                            Text(stringResource(S.schedule_waiting_room),fontWeight=FontWeight.Bold)
                            Text(stringResource(S.schedule_waiting_room_hint))
                        }
                    } else if(!owner && show.canRSVP(now)) {
                        fun rsvp(join:Boolean) { act {
                            check(show.canRSVP(System.currentTimeMillis()))
                            request("rsvp",id,mapOf("join" to join,"source" to session.source))
                        } }
                        if(show.flag("rsvpd")) Card(Modifier.fillMaxWidth()) {
                            Text("✓ "+stringResource(S.schedule_youre_going),Modifier.align(Alignment.CenterHorizontally).padding(14.dp),color=C.Accent,fontWeight=FontWeight.Bold)
                            HorizontalDivider()
                            Row {
                                TextButton({
                                    val start=show.number("startsAt")
                                    runCatching { context.startActivity(Intent(Intent.ACTION_INSERT,CalendarContract.Events.CONTENT_URI)
                                        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME,start).putExtra(CalendarContract.EXTRA_EVENT_END_TIME,start+3600000)
                                        .putExtra(CalendarContract.Events.TITLE,show.text("title")).putExtra(CalendarContract.Events.DESCRIPTION,show.text("shareURL"))) }.onFailure {error=true}
                                },Modifier.weight(1f)){Text(stringResource(S.schedule_calendar))}
                                TextButton({rsvp(false)},Modifier.weight(1f),enabled=!busy){Text(stringResource(S.schedule_cancel_rsvp))}
                            }
                        } else Button({rsvp(true)},Modifier.fillMaxWidth(),enabled=!busy){Text(stringResource(S.schedule_rsvp))}
                    }
                    when(status) {
                        "cancelled" -> Text(stringResource(S.schedule_cancelled))
                        "missed" -> Text(stringResource(S.schedule_missed))
                        "ended" -> Text(stringResource(S.schedule_ended))
                    }
                    if(owner && session.enabled(uid) && status in listOf("scheduled","missed")) {
                        fun restore(start:Boolean) { act {
                            val fresh=request("get",id,mapOf("includeWelcome" to true))["show"].liveFields()!!
                            check(fresh.text("hostId")==uid)
                            val target=if(start) request("prepare",id,emptyMap()).text("roomId") else java.util.UUID.randomUUID().toString()
                            val audio=fresh["welcomeDraft"].liveFields()
                            restore(LiveSetup(id=target,schedule=fresh+("editing" to !start),title=fresh.text("title"),
                                roomDescription=fresh.text("description"),roomImageURL=null,
                                queue=fresh.rows("queue").mapNotNull(LiveTrack::parse),publicHostingAllowed=true,
                                notifyFollowers=fresh.flag("notifyLiveFollowers"),invitees=fresh.rows(if(start) "djs" else "invitations").map(LivePerson::parse),
                                welcome=audio?.let { LiveRecording(Base64.decode(it.text("data"),0),(it["duration"] as Number).toDouble()) }))
                        } }
                        var early by remember {mutableStateOf(false)}
                        if(early) AlertDialog({early=false},title={Text(stringResource(S.schedule_early))},
                            confirmButton={TextButton({early=false;restore(true)}){Text(stringResource(S.schedule_start_show))}},
                            dismissButton={TextButton({early=false}){Text(stringResource(S.schedule_not_now))}})
                        if(show.flag("canStart") && show.waiting(now)) Button({if(show.number("startsAt")>System.currentTimeMillis())early=true else restore(true)},enabled=!busy){Text(stringResource(S.schedule_start_show))}
                        TextButton({restore(false)},enabled=!busy){Text(stringResource(S.schedule_edit_show))}
                        if(status=="scheduled") TextButton({cancel=true}){Text(stringResource(S.schedule_cancel_show))}
                        if(cancel) AlertDialog({cancel=false},title={Text(stringResource(S.schedule_cancel_confirm))},
                            confirmButton={TextButton({cancel=false;act{request("cancel",id,emptyMap())}}){Text(stringResource(S.schedule_cancel_show))}},
                            dismissButton={TextButton({cancel=false}){Text(stringResource(S.schedule_keep_show))}})
                    }
                    if(session.enabled(uid) && (expired || (show.text("invitation")=="pending" && !show.inviteOpen(now)))) Text(stringResource(S.schedule_invite_expired))
                    else if(session.enabled(uid) && show.text("invitation") in listOf("pending","accepted") && show.inviteOpen(now)) {
                        val pending=show.text("invitation")=="pending"
                        fun respond(yes:Boolean){act{
                            if(!show.inviteOpen(System.currentTimeMillis())) {expired=true;return@act}
                            try {request("respondInvite",id,mapOf("accept" to yes) +
                                if(pending && show["inviteAt"]!=null) mapOf("inviteAt" to show.number("inviteAt")) else emptyMap())}
                            catch(e:Exception){if(unavailable(e))expired=true else throw e}
                        }}
                        if(pending) Button({respond(true)},enabled=!busy){Text(stringResource(S.schedule_accept))}
                        TextButton({respond(false)},enabled=!busy){Text(stringResource(if(pending) S.schedule_decline else S.schedule_leave_lineup))}
                    }
                    val count=show.number("rsvpCount").toInt()
                    fun visit(person:String){ if(person.isNotBlank()){close();profile(person)} }
                    if(count>0) key(id,count) { Attendees(id,count,::visit,request) }
                    Text(stringResource(S.schedule_lineup),fontWeight=FontWeight.Bold)
                    (listOfNotNull(show["host"].liveFields())+show.rows("djs")).forEach { Person(it,::visit) }
                    show.rows(if(owner) "queue" else "queuePreview").take(3).forEach {Text(it.text("title")+" · "+it.text("artist"))}
                    var reporting by remember {mutableStateOf(false)}
                    var reason by remember {mutableStateOf("")}
                    if(!owner)TextButton({reporting=true}){Text(stringResource(S.corus_live_submit_report),color=C.Secondary)}
                    if(reporting)AlertDialog({reporting=false},text={OutlinedTextField(reason,{reason=limitLiveCharacters(it,500)})},
                        confirmButton={TextButton({act{request("report",id,mapOf("reason" to reason));reporting=false}},
                            enabled=!busy && reason.isNotBlank()){Text(stringResource(S.corus_live_submit_report))}})
                    var sharing by remember {mutableStateOf(false)}
                    OutlinedButton({sharing=true},Modifier.fillMaxWidth()){Text(stringResource(S.schedule_share))}
                    if(sharing)ShowPoster(show){sharing=false}

                }
            }
        }
    }
}

@Composable
private fun Person(fields:LiveFields,visit:(String)->Unit) {
    val person=LivePerson.parse(fields)
    Row(Modifier.fillMaxWidth().heightIn(min=48.dp).clickable {visit(person.uid)},verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
        LiveAvatar(person,36.dp)
        Text(person.username)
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
            cursor=response.text("nextCursor")
            failed=false
        } catch(e:Exception) { currentCoroutineContext().ensureActive(); failed=true }
        finally { loading=false }
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.CardBackground)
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
                    Box(Modifier.size(28.dp).clip(CircleShape).background(C.CardBackground)
                        .border(2.dp, C.CardBackground, CircleShape)) {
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
        Text(pluralStringResource(S.schedule_rsvp_count_plural, count, count), Modifier.weight(1f), color = C.Text)
        Icon(Icons.Filled.ChevronRight, contentDescription = null, modifier = Modifier.size(18.dp), tint = C.Secondary)
    }
    if(open) Dialog({open=false}) {
        Surface(shape=RoundedCornerShape(20.dp)) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(20.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                people.forEach {Person(it,visit)}
                if(loading) CircularProgressIndicator()
                else if(!failed && cursor.isBlank() && people.isEmpty()) Text(stringResource(S.schedule_attendees_empty))
                else if(failed || cursor.isNotBlank()) TextButton({page++}){Text(stringResource(if(failed) S.gift_try_again else S.schedule_view_all))}
            }
        }
    }
}

internal fun defaultShowDate(now:ZonedDateTime):ZonedDateTime {
    val earliest=now.plusHours(1)
    val rounded=earliest.withSecond(0).withNano(0).withMinute(earliest.minute/30*30)
    return if(rounded<earliest) rounded.plusMinutes(30) else rounded
}

@Composable
internal fun ScheduleDraft(vm:LiveViewModel,setup:LiveSetup) {
    val uid=vm.state.value.uid ?: return
    val session=vm.shows
    if(!session.enabled(uid)) return
    val edit=setup.schedule
    val existing=session.mine?.takeIf {edit==null}
    var open by remember { mutableStateOf(false) }
    TextButton({ if(existing==null) open=true else {vm.closeSetup();session.token=existing.text("id")} },Modifier.fillMaxWidth()) {
        Text(stringResource(if(existing!=null) S.schedule_view_scheduled_show else if(edit!=null) S.schedule_edit_show else S.schedule_schedule))
    }
    val zone=remember { edit?.text("timeZone")?.let(ZoneId::of) ?: ZoneId.systemDefault() }
    var date by remember { mutableStateOf(edit?.let { Instant.ofEpochMilli(it.number("startsAt")).atZone(zone) } ?: defaultShowDate(ZonedDateTime.now(zone))) }
    var talk by remember { mutableStateOf(edit?.flag("talkShow")==true) }
    var announce by remember { mutableStateOf(edit?.flag("notifyScheduledFollowers")==true) }
    var image by remember { mutableStateOf(edit?.get("imageURL") as? String) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    fun perform(block:suspend ()->Unit) {
        if(busy)return
        busy=true; error=false
        scope.launch {
            try { block() } catch(e:Exception) { error=true } finally { busy=false }
        }
    }
    var crop by remember {mutableStateOf<android.graphics.Bitmap?>(null)}
    val picker=androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.GetContent()) { uri ->
        if(uri!=null) perform {
            val request=coil3.request.ImageRequest.Builder(context).data(uri).size(2048).allowHardware(false).build()
            crop=(coil3.SingletonImageLoader.get(context).execute(request) as coil3.request.SuccessResult).image.toBitmap()
        }
    }
    if(!open)return
    AlertDialog({if(!busy)open=false},title={Text(stringResource(S.schedule_schedule))},text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(setup.title,{vm.editSetup{copy(title=limitLiveCharacters(it,32))}},label={Text(stringResource(S.schedule_name))})
            OutlinedTextField(setup.roomDescription,{vm.editSetup{copy(roomDescription=limitLiveCharacters(it,500))}},label={Text(stringResource(S.schedule_description))})
            TextButton({
                android.app.DatePickerDialog(context,{_,year,month,day->
                    android.app.TimePickerDialog(context,{_,hour,minute->
                        date=ZonedDateTime.of(year,month+1,day,hour,minute,0,0,zone)
                    },date.hour,date.minute,android.text.format.DateFormat.is24HourFormat(context)).show()
                },date.year,date.monthValue-1,date.dayOfMonth).show()
            }) { Text(date.format(DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM,FormatStyle.SHORT))+" "+zone.id) }
            if(crop!=null) ShowCrop(crop!!,busy,{crop=null}){ bitmap -> perform {
                val encoded=withContext(Dispatchers.Default){
                    val out=java.io.ByteArrayOutputStream()
                    check(bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG,93,out))
                    Base64.encodeToString(out.toByteArray(),Base64.NO_WRAP)
                }
                image=showCall(uid,"uploadImage",fields=mapOf("image" to encoded)).text("imageURL")
                crop=null
            } }
            else Art(mapOf("imageURL" to image,"queueArtworkURLs" to setup.queue.mapNotNull {it.song.liveDisplayArtwork}))
            TextButton({picker.launch("image/*")},enabled=!busy){Text(stringResource(S.schedule_add_image))}
            if(image!=null) TextButton({image=null}){Text(stringResource(S.schedule_remove_image))}
            Row(verticalAlignment=Alignment.CenterVertically){Switch(talk,{talk=it});Text(stringResource(S.schedule_talk_show))}
            if(session.notifications) Row(verticalAlignment=Alignment.CenterVertically){Switch(announce,{announce=it});Text(stringResource(S.schedule_notify_schedule_short))}
            if(error) Text(stringResource(S.schedule_error),color=MaterialTheme.colorScheme.error)
        }
    },confirmButton={
        Button({perform{
            val now=ZonedDateTime.now(zone)
            check(date<=now.plusMonths(2) && (date>now || edit?.number("startsAt")==date.toInstant().toEpochMilli()))
            val id=edit?.text("id") ?: setup.id
            showCall(uid,if(edit==null)"create" else "update",id,mapOf("title" to setup.title,"description" to setup.roomDescription,
                "startsAt" to date.toInstant().toEpochMilli(),"timeZone" to zone.id,"queue" to setup.queue.map(LiveTrack::fields),
                "imageURL" to image,"inviteeIds" to setup.invitees.map {it.uid},"talkShow" to talk,
                "notifyScheduledFollowers" to announce,"notifyLiveFollowers" to setup.notifyFollowers,
                "welcomeDraft" to setup.welcome?.let {mapOf("duration" to it.seconds,"data" to Base64.encodeToString(it.bytes,Base64.NO_WRAP))}) +
                (edit?.let {mapOf("revision" to it.number("revision"))} ?: emptyMap()))
            android.widget.Toast.makeText(context,S.schedule_published,android.widget.Toast.LENGTH_SHORT).show()
            open=false; vm.closeSetup(); session.source="published";session.token=id; session.revision++
        }},enabled=!busy && crop==null && setup.title.isNotBlank() && (image!=null || setup.queue.any {it.song.liveDisplayArtwork!=null})) {
            Text(stringResource(if(edit==null) S.schedule_schedule else S.schedule_edit_show))
        }
    })
}

@Composable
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
        "accepted" -> Text(stringResource(S.schedule_activity_accepted))
        "declined" -> Text(stringResource(S.schedule_activity_declined))
        "expired" -> Text(stringResource(S.schedule_invite_expired),color=C.Secondary)
        "retry" -> TextButton({outcome="";retry++}){Text(stringResource(S.schedule_invite_error)+" "+stringResource(S.gift_try_again))}
        "pending" -> if(account!=null) Row {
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
                }) {Text(stringResource(if(accept) S.schedule_activity_accept else S.schedule_activity_decline))}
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
            style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
        if(missing) Text(stringResource(S.schedule_show_unavailable_note),color=C.Secondary,textAlign=androidx.compose.ui.text.style.TextAlign.Center)
        else Button(retry){Text(stringResource(S.gift_try_again))}
        OutlinedButton(close){Text(stringResource(S.corus_live_close))}
    }
}
