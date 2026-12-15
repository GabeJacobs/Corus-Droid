package fm.corus.android.ui.screens.live

import android.app.Application
import fm.corus.android.ui.screens.search.SectionHeader
import fm.corus.android.ui.screens.search.exploreTrendingPadding
import fm.corus.android.ui.components.InstagramCopiedBanner
import android.graphics.Bitmap
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.toArgb
import fm.corus.android.ui.theme.CorusColors
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.firebase.functions.FirebaseFunctionsException
import com.google.firebase.functions.FirebaseFunctionsException.Code
import fm.corus.android.ui.theme.CorusContentTheme
import org.junit.*
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.*
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk=[34],application=Application::class,qualifiers="w412dp-h920dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class ShowRenderTest {
    @get:Rule val rule=createComposeRule()
    private val token="ExampleFixture001"
    private val show:LiveFields=mapOf("id" to token,"title" to "Night Bus Radio","hostId" to "host",
        "host" to mapOf("uid" to "host","displayName" to "Mika"),"talkShow" to true,"featured" to true,
        "description" to "A late ride through London’s underground.","status" to "scheduled","startsAt" to System.currentTimeMillis()+60000,
        "invitation" to "pending","inviteAt" to 1L,"roomId" to "FixtureRoom00001")
    private fun failure(code:Code)=mock<FirebaseFunctionsException>{on {this.code} doReturn code}
    private fun capture(name:String,dialog:Boolean=true) {
        rule.waitForIdle()
        // Inspect the actual Compose layout, including labels supplied by Material slots.
        val layoutKey = androidx.compose.ui.semantics.SemanticsActions.GetTextLayoutResult
        val nodes = rule.onAllNodes(SemanticsMatcher.keyIsDefined(layoutKey), useUnmergedTree = true)
            .fetchSemanticsNodes()
        rule.runOnIdle {
            nodes.forEach { node ->
                val layouts = mutableListOf<androidx.compose.ui.text.TextLayoutResult>()
                node.config[layoutKey].action?.invoke(layouts)
                layouts.forEach { result ->
                    val input = result.layoutInput
                    if (input.text.isNotBlank()) {
                        Assert.assertEquals("$name — ${input.text}", fm.corus.android.ui.theme.NunitoFamily, input.style.fontFamily)
                    }
                }
            }
        }
        val image=rule.runOnIdle {
            val view=if(dialog) org.robolectric.shadows.ShadowDialog.getLatestDialog().window!!.decorView
                else run {
                    androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                        .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).single().window.decorView
                }
            Bitmap.createBitmap(view.width,view.height,Bitmap.Config.ARGB_8888).apply {
                view.draw(android.graphics.Canvas(this))
            }
        }
        val file=File("build/show-renders/$name.png")
        file.parentFile!!.mkdirs()
        file.outputStream().use {image.compress(Bitmap.CompressFormat.PNG,100,it)}
    }
    @Test fun hostSetupActions() = checkHostSetup("setup")

    @Test @Config(qualifiers="w360dp-h780dp-mdpi")
    fun compactSetupActions() = checkHostSetup("setup-360")

    private fun checkHostSetup(prefix: String) {
        val session = ShowSession().apply { account = "host" }
        val state = kotlinx.coroutines.flow.MutableStateFlow(LiveUiState(uid = "host"))
        val vm = mock<LiveViewModel>()
        whenever(vm.state).thenReturn(state)
        whenever(vm.shows).thenReturn(session)
        val track = LiveTrack.parse(mapOf("id" to "am:123", "source" to "applemusic", "title" to "Golden", "artist" to "Hippo Campus", "durationMs" to 180000))!!
        val base = LiveSetup(id = "fixture", publicHostingAllowed = true, queue = listOf(track))
        val profile = fm.corus.android.data.model.CymbalUser("host", "mika", "Mika")
        var setup by mutableStateOf(base)
        var dark by mutableStateOf(false)
        rule.setContent {
            CorusContentTheme(dark) {
                LiveHostSetup(setup, profile, vm, null, false, false, true, privateRoomsAvailable = true)
            }
        }
        val go = rule.onNode(hasText("Go Live") and hasClickAction())
        val schedule = rule.onNodeWithText("Schedule a show")
        fun verifyOrder(label: String) {
            val secondary = rule.onNodeWithText(label)
            val primaryBounds = go.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            val secondaryBounds = secondary.assertIsDisplayed().fetchSemanticsNode().boundsInRoot
            Assert.assertTrue("Go Live must be above $label", primaryBounds.bottom <= secondaryBounds.top)
            Assert.assertEquals(primaryBounds.center.x, secondaryBounds.center.x, 1f)
        }
        schedule.assertDoesNotExist()
        rule.runOnIdle { session.updateHost("host", mapOf("show" to null)) }
        for (night in listOf(false, true)) {
            rule.runOnIdle { dark = night }
            capture("$prefix-$night", false)
            go.assertIsEnabled()
            verifyOrder("Schedule a show")
            schedule.performClick()
            val save = rule.onNode(hasText("Schedule a show") and hasClickAction())
            save.assertIsDisplayed().assertIsNotEnabled()
            go.assertDoesNotExist()
            rule.onNodeWithText("Add a show name").assertIsDisplayed()
            rule.onNodeWithText("Date").assertIsDisplayed()
            rule.onNodeWithText("Time").assertIsDisplayed()
            capture("$prefix-editor-$night", false)
            val footer = save.fetchSemanticsNode().boundsInRoot
            val title = rule.onNodeWithContentDescription("Show name")
            title.performTextInput("Night Bus Radio")
            save.assertIsEnabled()
            rule.onNodeWithText("Show preview").performScrollTo()
            capture("$prefix-preview-$night", false)
            rule.onNodeWithText("When I go live").performScrollTo()
            rule.onNodeWithText("When I schedule").assertIsOn().performClick().assertIsOff()
            rule.onNodeWithText("When I go live").assertIsOn()
            rule.onNodeWithText("Talk show").performClick()
            rule.onNode(hasScrollAction() and hasAnyDescendant(hasText("Show options")))
                .performTouchInput { swipeUp() }
            capture("$prefix-options-$night", false)
            Assert.assertEquals(footer, save.fetchSemanticsNode().boundsInRoot)
            rule.onNodeWithContentDescription("Back").performClick()
            verifyOrder("Schedule a show")
            rule.onNodeWithText("Night Bus Radio").assertDoesNotExist()
        }
        rule.runOnIdle { setup = base.copy(queue = emptyList()) }
        go.assertIsNotEnabled()
        schedule.assertIsEnabled()
        rule.runOnIdle { session.updateHost("host", mapOf("show" to show)) }
        verifyOrder("View your scheduled show")
        schedule.assertDoesNotExist()
        rule.runOnIdle { session.updateHost("host", mapOf("show" to null)); setup = base.withPrivacy(true) }
        schedule.assertDoesNotExist()
        go.assertIsEnabled()
        rule.runOnIdle { setup = base.copy(schedule = show) }
        schedule.assertDoesNotExist()
        go.assertIsEnabled()
        rule.runOnIdle { setup = base.copy(schedule = show + ("editing" to true)) }
        go.assertDoesNotExist()
        rule.onNodeWithText("Show details").assertIsDisplayed()
        rule.onNodeWithText("When I schedule").performScrollTo().assertIsNotEnabled()
        rule.onNodeWithText("Cancel show").performScrollTo().performClick()
        rule.onNodeWithText("Keep show").performClick()
        rule.runOnIdle { setup = base; session.account = "another" }
        schedule.assertDoesNotExist()
        go.assertIsEnabled()
        verify(vm, never()).start()
    }

    @Test fun editorUsesDeviceClockAndDisablesPastTimes() {
        val session = ShowSession().apply { account = "host" }
        val vm = mock<LiveViewModel>()
        val state = kotlinx.coroutines.flow.MutableStateFlow(LiveUiState(uid = "host"))
        whenever(vm.state).thenReturn(state)
        whenever(vm.shows).thenReturn(session)
        val track = LiveTrack.parse(mapOf("id" to "am:123", "source" to "applemusic", "title" to "Golden", "durationMs" to 180000))!!
        val tomorrow = java.time.LocalDate.now().plusDays(1).atTime(16,0).atZone(java.time.ZoneId.systemDefault())
        var clock by mutableStateOf("24")
        var time by mutableStateOf(tomorrow)
        val resolver = org.robolectric.RuntimeEnvironment.getApplication().contentResolver
        val setting = android.provider.Settings.System.TIME_12_24
        val original = android.provider.Settings.System.getString(resolver, setting)
        try {
            android.provider.Settings.System.putString(resolver, setting, clock)
            rule.setContent {
                CorusContentTheme(false) {
                    key(clock, time) {
                        val edit = show + ("startsAt" to time.toInstant().toEpochMilli())
                        ScheduledShowEditor(LiveSetup("fixture", title = "Jazz", queue = listOf(track), schedule = edit), null, vm, true) {}
                    }
                }
            }
            val save = rule.onNodeWithText("Save changes")
            rule.onNodeWithText("16:00", useUnmergedTree = true).assertExists()
            save.assertIsEnabled()
            rule.runOnIdle {
                clock = "12"
                android.provider.Settings.System.putString(resolver, setting, clock)
            }
            rule.onNode(hasText("4:00", substring = true) and hasText("PM", substring = true) and !hasText(",", substring = true), useUnmergedTree = true).assertExists()
            rule.runOnIdle { time = tomorrow.minusDays(2).withHour(3) }
            rule.onNodeWithText("Choose a future start time.").assertIsDisplayed()
            save.assertIsNotEnabled()
            rule.runOnIdle { time = tomorrow }
            save.assertIsEnabled()
        } finally {
            android.provider.Settings.System.putString(resolver, setting, original)
        }
    }

    @Test fun schedulePublishesOnlyOnExplicitSaveThenOffersView() {
        val session = ShowSession().apply { account = "host"; updateHost("host", mapOf("show" to null)) }
        val vm = mock<LiveViewModel>()
        val state = kotlinx.coroutines.flow.MutableStateFlow(LiveUiState(uid = "host"))
        whenever(vm.state).thenReturn(state)
        whenever(vm.shows).thenReturn(session)
        val track = LiveTrack.parse(mapOf("id" to "am:123", "source" to "applemusic", "title" to "Golden", "durationMs" to 180000))!!
        val initial = LiveSetup("fixture", title = "Jazz", queue = listOf(track))
        val calls = mutableListOf<Triple<String, String?, LiveFields>>()
        rule.setContent {
            CorusContentTheme(true) {
                ScheduledShowEditor(initial, null, vm, true, request = { action, id, fields ->
                    calls.add(Triple(action, id, fields))
                    mapOf("show" to show + mapOf("id" to id, "title" to fields["title"]))
                }) {}
            }
        }
        rule.onNodeWithText("Talk show").performScrollTo().performClick()
        rule.onNodeWithText("When I schedule").performScrollTo().performClick()
        Assert.assertTrue(calls.isEmpty())
        rule.onNode(hasText("Schedule a show") and hasClickAction()).performClick()
        rule.onNodeWithText("View your show").assertIsDisplayed().performClick()
        rule.runOnIdle {
            val (action, id, fields) = calls.single()
            Assert.assertEquals("create", action)
            Assert.assertEquals(session.token, id)
            Assert.assertEquals("Jazz", fields["title"])
            Assert.assertEquals(true, fields["talkShow"])
            Assert.assertEquals(false, fields["notifyScheduledFollowers"])
            Assert.assertEquals(true, fields["notifyLiveFollowers"])
            verify(vm).closeSetup()
            verify(vm, never()).start()
        }
    }

    @Test fun lateEditorKeepsRevisionAndUnchangedWelcomeOnRetry() {
        val session = ShowSession().apply { account = "host" }
        val state = kotlinx.coroutines.flow.MutableStateFlow(LiveUiState(uid = "host"))
        val vm = mock<LiveViewModel>()
        whenever(vm.state).thenReturn(state)
        whenever(vm.shows).thenReturn(session)
        val start = System.currentTimeMillis() - 60000
        val edit = show + mapOf("invitations" to listOf(
            mapOf("uid" to "guest", "status" to "pending"), mapOf("uid" to "dj", "status" to "accepted")),
            "startsAt" to start, "canStart" to true, "editing" to true,
            "revision" to 7L, "welcomeRevision" to 4L, "notifyScheduledFollowers" to false)
        val track = LiveTrack.parse(mapOf("id" to "am:123", "source" to "applemusic", "title" to "Golden", "durationMs" to 180000))!!
        fun guest(id: String, name: String) = LivePerson(id, id, null,
            fm.corus.android.data.model.CymbalUser(id, id, name, isClubMember = true, profileFlair = "heart"))
        val initial = LiveSetup("fixture", schedule = edit, title = "Late set", queue = listOf(track),
            invitees = listOf(guest("guest", "Joe Park"), guest("dj", "Mika Moon"), guest("new", "Alex Reed")), welcome = LiveRecording(byteArrayOf(1), 1.0))
        val calls = mutableListOf<Triple<String, String?, LiveFields>>()
        var closed = false
        var dark by mutableStateOf(false)
        rule.setContent {
            CorusContentTheme(dark) {
                ScheduledShowEditor(initial, null, vm, true, request = { action, id, fields ->
                    calls.add(Triple(action, id, fields))
                    if (calls.size == 1) throw java.io.IOException()
                    mapOf("show" to edit)
                }) { closed = true }
            }
        }
        rule.onNodeWithText("Accepted").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Invited").assertIsDisplayed()
        rule.onNodeWithText("When I go live").performScrollTo()
        rule.onNodeWithText("Mika Moon").assertIsDisplayed()
        rule.onNodeWithText("Alex Reed").assertIsDisplayed()
        rule.onNodeWithText("Selected").assertDoesNotExist()
        rule.onAllNodesWithText("Invited").assertCountEquals(1)
        capture("editor-invited-djs", false)
        rule.runOnIdle { dark = true }
        capture("editor-invited-djs-dark", false)
        rule.onNodeWithContentDescription("Remove DJ @dj").performClick()
        rule.onNodeWithText("Accepted").assertDoesNotExist()
        rule.onNodeWithText("Invited").assertExists()
        rule.runOnIdle { Assert.assertTrue(calls.isEmpty()) }
        rule.onNodeWithText("When I go live").performScrollTo().performClick()
        val save = rule.onNodeWithText("Save changes")
        save.assertIsEnabled().performClick()
        rule.onNodeWithText("OK").performClick()
        Assert.assertFalse(closed)
        save.performClick()
        rule.runOnIdle {
            Assert.assertTrue(closed)
            Assert.assertEquals(2, calls.size)
            Assert.assertEquals(calls.first(), calls.last())
            val (action, id, fields) = calls.last()
            Assert.assertEquals("update", action)
            Assert.assertEquals(token, id)
            Assert.assertEquals(start, fields["startsAt"])
            Assert.assertEquals(7L, fields["revision"])
            Assert.assertEquals(listOf("guest", "new"), fields["inviteeIds"])
            Assert.assertEquals(false, fields["notifyScheduledFollowers"])
            Assert.assertEquals(false, fields["notifyLiveFollowers"])
            Assert.assertFalse(fields.containsKey("welcomeDraft"))
        }
    }

    @Test fun emptyDraftExplainsMissingVisualAndLocksOnAccountChange() {
        val session = ShowSession().apply { account = "host"; updateHost("host", mapOf("show" to null)) }
        val vm = mock<LiveViewModel>()
        val state = kotlinx.coroutines.flow.MutableStateFlow(LiveUiState(uid = "host"))
        whenever(vm.state).thenReturn(state)
        whenever(vm.shows).thenReturn(session)
        rule.setContent {
            CorusContentTheme(true) {
                ScheduledShowEditor(LiveSetup("empty", title = "Jazz"), null, vm, true) {}
            }
        }
        rule.onNodeWithText("Add a show image or at least one song to the queue.").assertIsDisplayed()
        rule.onNode(hasText("Schedule a show") and hasClickAction()).assertIsNotEnabled()
        rule.onNodeWithText("Pick your first song").assertIsDisplayed()
        rule.runOnIdle { session.clearAccess() }
        rule.onNode(hasText("Schedule a show") and hasClickAction()).assertIsNotEnabled()
    }

    @Test fun unavailableAndTransient() {
        var dark by mutableStateOf(false)
        var code by mutableStateOf(Code.NOT_FOUND)
        rule.setContent {
            CorusContentTheme(dark) { key(code) {
                ShowDetail(remember{ShowSession()},"listener",token,LocalLifecycleOwner.current.lifecycle,{},{_,_->},{},{_,_->}) {_,_,_->throw failure(code)}
            } }
        }
        for(night in listOf(false,true)){
            rule.runOnIdle {dark=night}
            rule.onNodeWithText("Show unavailable").assertExists()
            rule.onNodeWithText("Try again",ignoreCase=true).assertDoesNotExist()
            capture("missing-$night")
        }
        rule.runOnIdle {code=Code.UNAVAILABLE}
        rule.onNodeWithText("Couldn’t load the show").assertExists()
    }
    @Test @Config(qualifiers="w360dp-h800dp-mdpi") fun compact()=sizes("360")
    @Test @Config(qualifiers="w820dp-h1180dp-mdpi") fun expanded()=sizes("820")
    private fun sizes(width:String) {
        var dark by mutableStateOf(false)
        rule.setContent {
            CorusContentTheme(dark) {
                ShowDetail(remember{ShowSession()},"listener",token,LocalLifecycleOwner.current.lifecycle,{},{_,_->},{},{_,_->}) {_,_,_->mapOf("show" to show)}
            }
        }
        for(night in listOf(false,true)){
            rule.runOnIdle {dark=night}
            capture("waiting-$width-$night")
        }
    }
    @Test @Config(qualifiers="w360dp-h780dp-mdpi")
    fun posterWithoutArtworkDefaultsToBlue() {
        var dark by mutableStateOf(false)
        rule.setContent {
            CorusContentTheme(dark) {
                ShowPoster(show,false,{_,_,_,_->}) {}
            }
        }
        rule.waitUntil(8000) {rule.onAllNodesWithContentDescription("Night Bus Radio").fetchSemanticsNodes().isNotEmpty()}
        rule.onNodeWithContentDescription("Frosted").assertDoesNotExist()
        rule.onNodeWithContentDescription("Blue").assertIsSelected()
        rule.onNodeWithText("Copy link").assertIsDisplayed()
        capture("share-light")
        rule.onNodeWithText("Blue").assertIsDisplayed()
        rule.onNodeWithText("Navy").assertIsDisplayed()
        rule.onNodeWithText("After Hours").assertIsDisplayed()
        for (title in listOf("Navy","Blue","After Hours")) {
            rule.onNodeWithContentDescription(title).performClick()
            rule.onNodeWithContentDescription("Night Bus Radio").assertIsDisplayed()
        }
        rule.waitUntil(8000) {rule.onAllNodesWithContentDescription("Night Bus Radio").fetchSemanticsNodes().isNotEmpty()}
        rule.waitUntil(8000) {
            rule.onAllNodes(SemanticsMatcher.expectValue(
                androidx.compose.ui.semantics.SemanticsProperties.StateDescription, "After Hours"
            )).fetchSemanticsNodes().isNotEmpty()
        }
        rule.runOnIdle {dark=true}
        rule.onNodeWithContentDescription("After Hours").assertIsSelected()
        rule.onNodeWithText("Save image").performScrollTo().assertIsDisplayed()
        capture("share-dark")
    }

    @Test fun activityRoutesAndMetrics() {
        val events=mutableListOf<List<String?>>()
        val session=ShowSession {action,id,source,fields->events+=listOf(action,id,source,fields["push_type"] as? String)}
        session.openActivity(mapOf("id" to token,"kind" to "rsvp"),false)
        Assert.assertEquals("activity",session.source)
        session.openActivity(mapOf("id" to token,"kind" to "missed"),true)
        Assert.assertEquals("activity_reschedule",session.source)
        val push=fm.corus.android.service.DeepLinkHandler.parseNotificationData(mapOf("type" to "corus_scheduled_show","showId" to token,"pushType" to "host_due","notificationId" to "untrusted")) as fm.corus.android.service.DeepLinkDestination.Show
        Assert.assertNull(push.notificationId)
        session.openLink(push)
        Assert.assertEquals("push_host_due",session.source)
        session.openLink(fm.corus.android.service.DeepLinkDestination.Show(token))
        Assert.assertEquals("shared_link",session.source)
        Assert.assertEquals(listOf(listOf("activity_opened",token,"rsvp",null),listOf("activity_opened",token,"reschedule",null),listOf("push_opened",token,"push","host_due")),events)
    }
    @Test fun scheduledActivityRows() {
        val actor=fm.corus.android.data.model.CymbalUser("actor","mika","Mika")
        var night by mutableStateOf(false)
        var opened=0
        rule.setContent {
            CorusContentTheme(night) {
                Surface { Column {
                    listOf("announcement","rescheduled","rsvp","accepted","declined","expired","missed").forEach {kind->
                        val fields=mapOf("id" to token,"kind" to if(kind in listOf("accepted","declined","expired"))"dj_invite" else kind,
                            "title" to "Night Bus Radio","startsAt" to 1797381000000L,
                            "response" to kind.takeIf {it=="accepted" || it=="declined"},
                            "count" to if(kind=="rsvp")3 else 1,"previousAvatar" to if(kind=="rsvp")"fixture" else null)
                        val row=fm.corus.android.data.model.CymbalNotification(kind,fm.corus.android.data.model.NotificationType.SCHEDULED,actor,scheduledActivity=fields)
                        fm.corus.android.ui.screens.notifications.NotificationRow(row,false,false,false,kind=="announcement",{opened++},{},{},{},{},{},{})
                    }
                } }
            }
        }
        for(dark in listOf(false,true)){
            rule.runOnIdle {night=dark}
            rule.onNodeWithText("Invite expired").assertExists()
            rule.onNodeWithText("Accepted").assertExists()
            rule.onNodeWithText("Declined").assertExists()
            rule.onNodeWithText("and 2 others",substring=true).assertExists()
            capture("activity-$dark",false)
        }
        rule.onNodeWithText("and 2 others",substring=true).performClick()
        rule.runOnIdle {Assert.assertEquals(1,opened)}
    }
    @Test @Config(qualifiers="w384dp-h832dp-mdpi")
    fun samsungCard() {
        rule.setContent {
            CorusContentTheme(false) {
                BrowseShowCard(show + mapOf("imageURL" to "fixture", "featured" to false), "host", true) {}
            }
        }
        rule.onNode(hasClickAction() and hasText("Night Bus Radio")).assertWidthIsEqualTo(248.dp)
        capture("samsung-card", false)
    }

    @Test fun talkPillMatchesReference() {
        rule.setContent { CorusContentTheme(false) { Box(Modifier.wrapContentSize()) { ShowBadge(true) } } }
        capture("talk-pill", false)
        val pill = android.graphics.BitmapFactory.decodeFile("build/show-renders/talk-pill.png")
        Assert.assertEquals(25, (0 until 50).count { y -> (10..45).any { x -> pill.getPixel(x, y) == 0xff6495ed.toInt() } })
        Assert.assertEquals(0xff6495ed.toInt(), pill.getPixel(6, 12))
    }

    @Test @Config(qualifiers="w360dp-h800dp-mdpi")
    fun activeShowPills() {
        val room = LiveRoom("fixture", show)
        var enabled by mutableStateOf(false)
        rule.setContent {
            CorusContentTheme(false) {
                Surface { Column(Modifier.padding(16.dp)) {
                    LiveBrowseActiveCard(room, 3, scheduling = enabled) {}
                    RoomStatus(3, true, 2, {}, {}, {}, {}, room.takeIf { enabled })
                } }
            }
        }
        rule.onNodeWithText("Talk show").assertDoesNotExist()
        rule.runOnIdle { enabled = true }
        rule.onAllNodesWithText("Talk show").assertCountEquals(2)
        rule.onNodeWithText("2").assertIsDisplayed()
        capture("active-pills", false)
    }

    @Test fun emptyRsvpsDescribeTheViewerAndAllDescribesTheSchedule() {
        val session = ShowSession().apply { account = "viewer" }
        val response = kotlinx.coroutines.CompletableDeferred<LiveFields>()
        rule.setContent {
            CorusContentTheme(false) {
                LiveSheet("Scheduled shows", {}, large = true, showCloseButton = true, horizontalContentPadding = 16.dp) {
                    ShowFilters(session, "viewer", true, 0) { fields ->
                        if (fields["scope"] == "rsvpd") response.await()
                        else mapOf("shows" to emptyList<LiveFields>())
                    }
                }
            }
        }
        rule.onNodeWithText("RSVP’d").performClick().assertIsSelected()
        val message = rule.onNodeWithText("You haven’t RSVP’d to any upcoming shows.")
        message.assertDoesNotExist()
        rule.runOnIdle { response.complete(mapOf("shows" to emptyList<LiveFields>())) }
        message.assertIsDisplayed()
        rule.onNodeWithText("No scheduled shows yet").assertDoesNotExist()
        capture("rsvp-empty")
        rule.onNodeWithText("All").performClick().assertIsSelected()
        message.assertDoesNotExist()
        rule.onNodeWithText("No scheduled shows yet").assertIsDisplayed()
    }

    @Test @Config(sdk = [35], qualifiers = "en-rUS-w393dp-h800dp")
    fun scheduledShowsKeepsFilterAfterShortFlickAndClosesOnLongDrag() {
        val session = ShowSession().apply { account = "host"; mine = show }
        var visible by mutableStateOf(true)
        rule.setContent {
            CorusContentTheme(false) {
                if (visible) LiveSheet("Scheduled shows", { visible = false }, large = true,
                    showCloseButton = true, horizontalContentPadding = 16.dp) {
                    ShowFilters(session, "host", false, 0)
                }
            }
        }
        rule.onNodeWithText("My shows").performClick()
        rule.mainClock.advanceTimeBy(1200)
        val sheet = rule.onNodeWithText("Scheduled shows")
        sheet.performTouchInput {
            swipe(center, center.copy(y = center.y + 140f), durationMillis = 80)
        }
        rule.waitForIdle()
        rule.onNodeWithText("My shows").assertIsSelected()
        rule.onNodeWithText("Night Bus Radio").assertIsDisplayed()
        sheet.performTouchInput {
            swipe(center, center.copy(y = center.y + 640f), durationMillis = 300)
        }
        rule.waitForIdle()
        rule.onNodeWithText("Scheduled shows").assertDoesNotExist()
    }

    @Test fun scheduledFilterPills() {
        val session = ShowSession().apply { account = "host" }
        var dark by mutableStateOf(false)
        rule.setContent {
            CorusContentTheme(dark) {
                LiveSheet("Scheduled shows", {}, large = true, showCloseButton = true, horizontalContentPadding = 16.dp) {
                    ShowFilters(session, "host", false, 0)
                }
            }
        }
        rule.onNodeWithText("My shows").performClick().assertIsSelected()
        rule.onNodeWithText("Shows you host or are invited to DJ will appear here.").assertIsDisplayed()
        capture("personal-empty")
        rule.onNodeWithText("DJ invitations").assertDoesNotExist()
        rule.runOnIdle { session.updateHost("host", mapOf("show" to show)) }
        for (night in listOf(false, true)) {
            rule.runOnIdle { dark = night }
            rule.onNodeWithText("My shows").performClick().assertIsSelected()
            rule.onNodeWithText("Night Bus Radio").assertIsDisplayed()
            capture("personal-$night")
            val image = android.graphics.BitmapFactory.decodeFile("build/show-renders/personal-$night.png")
            Assert.assertTrue((0 until image.height).count { y -> (156..216).count { x ->
                image.getPixel(x, y) == 0xff6495ed.toInt()
            } > 25 } >= 25)
        }
        rule.runOnIdle { session.updateHost("host", mapOf("show" to null)) }
        rule.onNodeWithText("My shows").assertIsSelected()
        rule.onNodeWithText("Shows you host or are invited to DJ will appear here.").assertIsDisplayed()
        rule.onNodeWithText("All").performClick().assertIsSelected()
    }

    @Test fun combinedPersonalShows() {
        val now = System.currentTimeMillis()
        fun dj(id: String, state: String, delta: Long) = show + mapOf("id" to id, "hostId" to "other",
            "invitation" to state, "startsAt" to now + delta)
        val pending = dj("first", "pending", 0)
        val accepted = dj("last", "accepted", 600_000)
        val rows = listOf(accepted, pending, pending, dj("old", "pending", -1_800_001), dj("no", "declined", 0))
        Assert.assertEquals(listOf("first", token, "last"), personalShows("host", show, rows, now).map { it["id"] })
        Assert.assertEquals(2, personalShows("viewer", show, rows, now).size)
        Assert.assertTrue(personalShows("viewer", show, emptyList(), now).isEmpty())
    }

    @Test fun lineupProfilesAndNavigation() {
        val calls = mutableListOf<List<String>>()
        val visits = mutableListOf<String>()
        var dark by mutableStateOf(false)
        val lineup = show + ("djs" to listOf(mapOf("uid" to "other", "displayName" to "@guest")))
        rule.setContent {
            CorusContentTheme(dark) {
                Surface(color = fm.corus.android.ui.theme.CorusColors.SheetBackground) {
                    Column(Modifier.fillMaxSize().padding(20.dp)) {
                        ShowLineup(lineup, "viewer", { ids ->
                            calls.add(ids)
                            listOf("host", "other").associateWith { id ->
                                val host = id == "host"
                                val user = fm.corus.android.data.model.CymbalUser(id, if (host) "mika" else "guest",
                                    if (host) "Mika Moon" else "Joe Park", isClubMember = true,
                                    profileFlair = if (host) "vinyl" else "corusLogo")
                                LivePerson(id, user.username, null, user)
                            }
                        }, { visits.add(it) })
                    }
                }
            }
        }
        for (night in listOf(false, true)) {
            rule.runOnIdle { dark = night }
            rule.onNodeWithText("Mika Moon").assertIsDisplayed()
            rule.onNodeWithText("Joe Park").assertIsDisplayed()
            rule.onNodeWithText("@guest").assertDoesNotExist()
            capture("lineup-$night", false)
        }
        rule.onNodeWithText("mika").performClick()
        rule.onNodeWithText("Joe Park").performClick()
        Assert.assertEquals(listOf("host", "other"), visits)
        Assert.assertEquals(listOf(visits), calls)
    }

    @Test fun exploreHeaderSpacingWithAndWithoutShows() {
        val session = ShowSession().apply { account = "viewer"; rememberRail("viewer", listOf(show)) }
        val room = LiveRoom("room", mapOf("title" to "Live fixture", "hostId" to "host", "hostUsername" to "host"))
        val snapshot = LiveDiscoverySnapshotState().apply {
            snapshot = LiveDiscoverySnapshot(listOf(LiveDiscoverySnapshotEntry(room, emptyList(), 1, 2)), 1L)
        }
        val model = LiveBrowsePageState().apply {
            loaded = true
            rooms = listOf(LivePastRoom(room, emptyList(), 5))
        }
        val vm = mock<LiveViewModel>()
        whenever(vm.state).thenReturn(kotlinx.coroutines.flow.MutableStateFlow(LiveUiState(uid = "viewer")))
        whenever(vm.shows).thenReturn(session)
        whenever(vm.discoverySnapshotModel("viewer", "")).thenReturn(snapshot)
        whenever(vm.browseModel("viewer", "past", "")).thenReturn(model)
        val nav = LiveNavigation(LiveNavigationState(null, false, emptyList(), emptyMap(),
            trendingRooms = emptyList(), showGoLive = false, canOpenSetup = true, mixedSaves = null,
            mixedSavesLoading = false, mixedSavesHasMore = false, mixedSavesFailed = false), vm, {})
        var dark by mutableStateOf(false)
        var music by mutableStateOf(false)
        rule.setContent {
            CorusContentTheme(dark) {
                CompositionLocalProvider(LocalLiveNavigation provides nav) {
                    if (music) Surface {
                        androidx.compose.foundation.lazy.LazyColumn(contentPadding = exploreTrendingPadding) {
                            item { SectionHeader("music", "TRENDING SONGS", showSeeAll = true) }
                        }
                    } else Surface { LiveBrowseScreen("", androidx.compose.foundation.lazy.grid.rememberLazyGridState(), false) }
                }
            }
        }
        rule.onNodeWithText("SCHEDULED SHOWS").assertIsDisplayed()
        capture("explore-with-shows", false)
        rule.runOnIdle { session.cancellationSucceeded(token) }
        rule.onNodeWithText("SCHEDULED SHOWS").assertDoesNotExist()
        rule.onNodeWithText("PAST SHOWS").assertIsDisplayed()
        capture("explore-no-shows", false)
        rule.runOnIdle { dark = true }
        capture("explore-no-shows-dark", false)
        val liveTop = rule.onNodeWithText("LIVE NOW").getUnclippedBoundsInRoot().top
        rule.runOnIdle { music = true; dark = false }
        val musicTop = rule.onNodeWithText("TRENDING SONGS").getUnclippedBoundsInRoot().top
        Assert.assertEquals(liveTop.value, musicTop.value, 0.5f)
        capture("explore-music-header", false)
    }

    @Test fun scheduledRailSurvivesTabRecreationUntilFreshResult() {
        val session = ShowSession().apply { account = "viewer" }
        var visible by mutableStateOf(true)
        var refresh by mutableIntStateOf(0)
        var result = kotlinx.coroutines.CompletableDeferred<LiveFields>()
        rule.setContent {
            CorusContentTheme(false) {
                if (visible) ShowList(session, "viewer", "all", true, refresh, true) { result.await() }
            }
        }
        rule.onNodeWithText("No scheduled shows yet").assertDoesNotExist()
        rule.runOnIdle { result.complete(mapOf("shows" to listOf(show))) }
        rule.onNodeWithText("Night Bus Radio").assertIsDisplayed()
        rule.runOnIdle { visible = false }
        rule.onNodeWithText("Night Bus Radio").assertDoesNotExist()
        rule.runOnIdle {
            result = kotlinx.coroutines.CompletableDeferred()
            visible = true
        }
        rule.onNodeWithText("Night Bus Radio").assertIsDisplayed()
        rule.runOnIdle { result.completeExceptionally(java.io.IOException()) }
        rule.onNodeWithText("Night Bus Radio").assertIsDisplayed()
        rule.runOnIdle {
            result = kotlinx.coroutines.CompletableDeferred()
            refresh++
        }
        rule.runOnIdle { result.complete(mapOf("shows" to emptyList<LiveFields>())) }
        rule.onNodeWithText("No scheduled shows yet").assertDoesNotExist()
        rule.onNodeWithText("SCHEDULED SHOWS").assertDoesNotExist()
        rule.onNodeWithText("View all").assertDoesNotExist()
        rule.onNodeWithText("Night Bus Radio").assertDoesNotExist()
        rule.runOnIdle {
            result = kotlinx.coroutines.CompletableDeferred()
            refresh++
        }
        rule.runOnIdle { result.complete(mapOf("shows" to listOf(show))) }
        rule.onNodeWithText("View all").assertIsDisplayed()
        rule.onNodeWithText("Night Bus Radio").assertIsDisplayed()
        rule.runOnIdle { session.cancellationSucceeded(token) }
        rule.onNodeWithText("View all").assertDoesNotExist()
        rule.onNodeWithText("Night Bus Radio").assertDoesNotExist()
        rule.runOnIdle {
            session.rememberRail("viewer", listOf(show))
            session.account = "other"
            Assert.assertNull(session.lastRail("other"))
            session.clearAccess()
            session.account = "viewer"
            Assert.assertNull(session.lastRail("viewer"))
        }
    }

    @Test fun browseCards() {
        var dark by mutableStateOf(false)
        rule.setContent {
            CorusContentTheme(dark) { Surface {Column(Modifier.padding(16.dp)){
                ScheduledSectionTitle {}
                BrowseShowCard(show+("imageURL" to "fixture"),"host",true){}
                Spacer(Modifier.height(12.dp))
                BrowseShowCard(show+mapOf("title" to "A long title across two lines","featured" to false,"rsvpd" to true),"listener",true){}
            }} }
        }
        for(night in listOf(false,true)) {
            rule.runOnIdle {dark=night}
            rule.onNodeWithText("Hosted by you").assertIsDisplayed()
            rule.onNodeWithText("@Mika").assertIsDisplayed()
            capture("browse-card-$night",false)
        }
    }
    @Test fun copiedBanner() {
        rule.setContent { CorusContentTheme(true) { Box(Modifier.fillMaxSize()) { InstagramCopiedBanner(true,true) } } }
        rule.onNodeWithText("Copied link to clipboard",useUnmergedTree=true).assertIsDisplayed()
        rule.onNodeWithText("Paste it into a Link sticker in Instagram.",useUnmergedTree=true).assertIsDisplayed()
        capture("instagram-hint",false)
    }
    @Test fun exportPixels(){
        val context=org.robolectric.RuntimeEnvironment.getApplication()
        val art=Bitmap.createBitmap(1200,600,Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.CYAN) }
        val cropped=showCrop(art,1f,.5f,.5f)
        Assert.assertEquals(1040,cropped.width)
        Assert.assertEquals(344,cropped.height)
        val canvas=android.graphics.Canvas(cropped)
        val pen=android.graphics.Paint().apply {
            shader=android.graphics.LinearGradient(350f,0f,690f,344f,intArrayOf(0xff191c45.toInt(),0xffdb6351.toInt(),0xfffbd8a7.toInt()),null,android.graphics.Shader.TileMode.CLAMP)
        }
        canvas.drawPaint(pen)
        File("build/show-renders").mkdirs()
        File("build/show-renders/cover.png").outputStream().use {cropped.compress(Bitmap.CompressFormat.PNG,100,it)}
        val fixture:LiveFields=show+mapOf<String,Any?>("djs" to listOf("Kai","Zoe","Ari").map {mapOf("uid" to it,"displayName" to it)})
        val samples=mutableSetOf<Int>()
        for(i in 0..3){
            val story=renderShowPoster(context,fixture,fm.corus.android.ui.components.LiveStoryTheme.entries[i],cropped,emptyList())
            val poster=story.preview
            samples.add(poster.getPixel(40,100))
            Assert.assertEquals(0,story.sticker.getPixel(0,0))
            // The packing step repositions the sticker to fit Instagram's safe area.
            val accentSamples = (200 until 900 step 5).sumOf { y ->
                (540 until 960 step 5).count { x -> poster.getPixel(x,y) == 0xff6495ed.toInt() }
            }
            Assert.assertTrue("Missing Corus accent pill", accentSamples > 100)
            Assert.assertEquals(1080,poster.width)
            Assert.assertEquals(1920,poster.height)
            Assert.assertNotEquals(story.backdrop.getPixel(540,600),poster.getPixel(540,600))
            val file=File("build/show-renders/poster-$i.png")
            file.parentFile!!.mkdirs()
            file.outputStream().use {poster.compress(Bitmap.CompressFormat.PNG,100,it)}
        }
        Assert.assertEquals(4,samples.size)
    }
    @Test fun attendeeCountStaysPutWhileAvatarsLoad() {
        val response = kotlinx.coroutines.CompletableDeferred<LiveFields>()
        rule.setContent {
            CorusContentTheme(false) {
                ShowDetail(remember { ShowSession() }, "listener", token, LocalLifecycleOwner.current.lifecycle,
                    {}, { _, _ -> }, {}, { _, _ -> }) { action, _, _ ->
                    if (action == "attendees") response.await()
                    else mapOf("show" to show + ("rsvpCount" to 4))
                }
            }
        }
        val count = rule.onNodeWithText("4 RSVPs", useUnmergedTree = true)
        val before = count.getUnclippedBoundsInRoot().left
        capture("attendees-loading")
        rule.runOnIdle {
            response.complete(mapOf("people" to listOf("Ari", "Ben", "Cleo", "Dave").map {
                mapOf("uid" to it, "displayName" to it)
            }))
        }
        rule.onNodeWithText("C", useUnmergedTree = true).assertExists()
        rule.onNodeWithText("D", useUnmergedTree = true).assertDoesNotExist()
        Assert.assertEquals(before, count.getUnclippedBoundsInRoot().left)
        capture("attendees-loaded")
    }
    @Config(sdk = [35], qualifiers = "en-rUS-w393dp-h800dp")
    @Test fun showDetailsResistsShortFlickButAllowsDeliberateDismissal() {
        val session = ShowSession().also { it.token = token }
        rule.setContent {
            CorusContentTheme(false) {
                if (session.token != null) ShowDetail(session, "listener", token, LocalLifecycleOwner.current.lifecycle,
                    {}, { _, _ -> }, {}, { _, _ -> }) { _, _, _ -> mapOf("show" to show) }
            }
        }
        rule.onNodeWithText("Show details").assertIsDisplayed()
        val sheet = rule.onNode(isDialog())
        rule.mainClock.advanceTimeBy(1200)
        sheet.performTouchInput {
            swipe(percentOffset(.5f, .06f), percentOffset(.5f, .2f), durationMillis = 80)
        }
        rule.mainClock.advanceTimeBy(1000)
        rule.runOnIdle { Assert.assertEquals(token, session.token) }
        sheet.performTouchInput {
            swipe(percentOffset(.5f, .06f), percentOffset(.5f, .95f), durationMillis = 300)
        }
        rule.mainClock.advanceTimeBy(1000)
        rule.onNodeWithText("Show details").assertDoesNotExist()
        rule.runOnIdle { Assert.assertNull(session.token) }
    }

    @Test fun cancelShowDialogUsesCorusColors() {
        var dark by mutableStateOf(false)
        rule.setContent {
            CorusContentTheme(dark) {
                CancelShowDialog("Cancel show", "Night Bus Radio", {}, {})
            }
        }
        for (night in listOf(false, true)) {
            rule.runOnIdle { dark = night }
            val name = if (night) "cancel-show-dark" else "cancel-show"
            capture(name)
            val image = android.graphics.BitmapFactory.decodeFile("build/show-renders/$name.png")
            val pixels = IntArray(image.width * image.height)
            image.getPixels(pixels, 0, image.width, 0, 0, image.width, image.height)
            Assert.assertEquals(if (night) 0xFF1C1C1E.toInt() else android.graphics.Color.WHITE,
                image.getPixel(image.width / 2, 12))
            Assert.assertTrue(CorusColors.Accent.toArgb() in pixels)
            Assert.assertTrue(CorusColors.Error.toArgb() in pixels)
        }
    }

    @Test fun cancelFromDetailsDismissesOnlyAfterSuccess() {
        val session = ShowSession().apply { account = "host"; mine = show }
        session.token = token
        var attempts = 0
        val success = kotlinx.coroutines.CompletableDeferred<LiveFields>()
        rule.setContent {
            CorusContentTheme(false) {
                if (session.token != null) ShowDetail(session, "host", token, LocalLifecycleOwner.current.lifecycle,
                    {}, { _, _ -> }, {}, { _, _ -> }) { action, id, _ ->
                    if (action == "cancel") {
                        Assert.assertEquals(token, id)
                        if (++attempts == 1) throw java.io.IOException()
                        success.await()
                    } else mapOf("show" to show)
                }
            }
        }
        val cancel = rule.onNodeWithText("Cancel show")
        cancel.performClick()
        rule.onNodeWithText("Keep show").performClick()
        rule.runOnIdle { Assert.assertEquals(0, attempts) }
        val confirm = rule.onNode(hasText("Cancel show") and hasClickAction() and hasAnyAncestor(hasAnyDescendant(hasText("Keep show"))))
        cancel.performClick()
        confirm.performClick()
        rule.runOnIdle {
            Assert.assertEquals(1, attempts)
            Assert.assertEquals(token, session.token)
            Assert.assertEquals(show, session.mine)
        }
        cancel.performClick()
        confirm.performClick()
        rule.runOnIdle {
            Assert.assertEquals(token, session.token)
            success.complete(emptyMap())
        }
        cancel.assertDoesNotExist()
        rule.runOnIdle {
            Assert.assertNull(session.token)
            Assert.assertNull(session.mine)
            Assert.assertEquals(1, session.revision)
        }
    }

    @Test fun reminderIsAccountScopedAndOnlyAppearsWhenIdleAndStartable() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val prefs = context.getSharedPreferences("test-host-reminders", 0)
        Assert.assertTrue(claimHostReminder(prefs, "host", token))
        Assert.assertFalse(claimHostReminder(context.getSharedPreferences("test-host-reminders", 0), "host", token))
        Assert.assertTrue(claimHostReminder(prefs, "other", token))
        Assert.assertTrue(claimHostReminder(prefs, "host", "another"))
        Assert.assertFalse(claimHostReminder(prefs, "host", token))
        val upcoming = show + ("canStart" to true)
        val start = upcoming.number("startsAt")
        Assert.assertTrue(upcoming.canPromptHost("host", start - 1800000))
        Assert.assertFalse(upcoming.canPromptHost("host", start + 1800001))
        Assert.assertFalse(upcoming.canPromptHost("listener", start))
        Assert.assertFalse((upcoming + ("status" to "starting")).canPromptHost("host", start))
        val state = LiveUiState(uid = "host", access = LiveAccess(true, true, false, true, true, true, true))
        Assert.assertTrue(state.canPresentHostReminder("host"))
        Assert.assertFalse(state.copy(setup = LiveSetup("draft")).canPresentHostReminder("host"))
        Assert.assertFalse(state.copy(shownInvite = show).canPresentHostReminder("host"))
        Assert.assertFalse(state.copy(hostProviderPrompt = true).canPresentHostReminder("host"))
        Assert.assertFalse(state.copy(needsClub = true).canPresentHostReminder("host"))
    }

    @Test fun hostSheetShowsArtworkAndAllowsRetry() {
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        val art = "android.resource://${app.packageName}/${fm.corus.android.R.drawable.vinyl_blue_tie_dye}"
        val upcoming = show + mapOf("canStart" to true, "revision" to 2, "imageURL" to art)
        var attempts = 0
        var setup: LiveSetup? = null
        rule.setContent {
            CorusContentTheme(false) {
                HostStartSheet(upcoming, "host", {}, { setup = it }) { action, _, _ ->
                    if (action == "get" && ++attempts == 1) throw java.io.IOException()
                    mapOf("show" to upcoming, "roomId" to "FixtureRoom00001")
                }
            }
        }
        rule.onNodeWithText("M").assertDoesNotExist()
        rule.onNodeWithText("Talk show").assertDoesNotExist()
        rule.onNodeWithText("Start show").performClick()
        rule.onNodeWithText("Couldn't load the show. Please try again.").assertIsDisplayed()
        Assert.assertNull(setup)
        capture("host-start-retry")
        rule.onNodeWithText("Start show").performClick()
        rule.runOnIdle { Assert.assertEquals("Night Bus Radio", setup?.title) }
        capture("host-start-art")
    }

    @Test fun hostSheetDismissAndStartOnlyPreparesSetup() {
        val upcoming = show + mapOf("canStart" to true, "revision" to 2, "invitation" to null)
        var visible by mutableStateOf(true)
        var dark by mutableStateOf(false)
        var setup: LiveSetup? = null
        val calls = mutableListOf<String>()
        val response = kotlinx.coroutines.CompletableDeferred<LiveFields>()
        rule.setContent {
            CorusContentTheme(dark) {
                if (visible) HostStartSheet(upcoming, "host", { visible = false }, { setup = it }) { action, _, fields ->
                    calls.add(action)
                    if (action == "get") {
                        Assert.assertEquals(true, fields["includeWelcome"])
                        mapOf("show" to upcoming)
                    } else response.await()
                }
            }
        }
        rule.onNodeWithText("Your scheduled show").assertIsDisplayed()
        rule.onNodeWithText("Night Bus Radio").assertIsDisplayed()
        rule.onNodeWithText("Review your setup, then go live when you’re ready.").assertIsDisplayed()
        capture("host-start")
        rule.onNodeWithText("Not now").performClick()
        rule.onNodeWithText("Start show").assertDoesNotExist()
        Assert.assertTrue(calls.isEmpty())
        rule.runOnIdle { visible = true; dark = true }
        capture("host-start-dark")
        rule.onNodeWithText("Start show").performClick()
        rule.onNodeWithText("Start show").assertIsNotEnabled()
        rule.onNodeWithText("Not now").assertIsNotEnabled()
        rule.runOnIdle { response.complete(mapOf("show" to upcoming, "roomId" to "FixtureRoom00001")) }
        rule.onNodeWithText("Start show").assertDoesNotExist()
        rule.runOnIdle {
            Assert.assertEquals(listOf("get", "prepare"), calls)
            Assert.assertEquals("FixtureRoom00001", setup?.id)
            Assert.assertEquals("Night Bus Radio", setup?.title)
            Assert.assertEquals(false, setup?.schedule?.get("editing"))
        }
    }

    @Test fun earlyGoLiveFromDetailsOnlyPreparesSetup() {
        val session = ShowSession().apply { account = "host" }
        val upcoming = show + mapOf("canStart" to true, "invitation" to null, "revision" to 2)
        val actions = mutableListOf<String>()
        var setup: LiveSetup? = null
        rule.setContent {
            CorusContentTheme(false) {
                ShowDetail(session, "host", token, LocalLifecycleOwner.current.lifecycle,
                    {}, { _, _ -> Assert.fail("Unexpected join") }, { setup = it }, { _, _ -> }) { action, _, _ ->
                    actions.add(action)
                    mapOf("show" to upcoming, "roomId" to "FixtureRoom00001")
                }
            }
        }
        rule.onNodeWithText("Go Live").performClick()
        rule.runOnIdle {
            Assert.assertEquals("FixtureRoom00001", setup?.id)
            Assert.assertEquals(false, setup?.schedule?.get("editing"))
            Assert.assertEquals(listOf("prepare"), actions.filterNot { it == "get" })
        }
    }

    @Test fun ownerFooterAndRejoin() {
        val session = ShowSession().apply { account = "host" }
        var status by mutableStateOf("scheduled")
        rule.setContent {
            CorusContentTheme(false) { key(status) {
                ShowDetail(session,"host",token,LocalLifecycleOwner.current.lifecycle,{},{_,_->},{},{_,_->}) {_,_,_->
                    mapOf("show" to show + mapOf("status" to status, "invitation" to null, "canStart" to (status == "scheduled")))
                }
            } }
        }
        val primary = rule.onNodeWithText("Go Live").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        val edit = rule.onNodeWithText("Edit show").assertIsDisplayed().fetchSemanticsNode().boundsInRoot
        Assert.assertTrue(primary.bottom <= edit.top && primary.width > edit.width)
        capture("owner-start")
        rule.runOnIdle {status="missed"}
        rule.onNodeWithText("Cancel show").assertIsDisplayed()
        rule.onNodeWithText("Go Live").assertDoesNotExist()
        rule.runOnIdle {status="live"}
        rule.onNodeWithText("Join Room").assertIsDisplayed()
        rule.onNodeWithText("Join Live").assertDoesNotExist()
    }

    @Test fun djActionsAndLongDescription() {
        val session=ShowSession().apply { account="listener" }
        var accepted by mutableStateOf(false)
        var dark by mutableStateOf(false)
        val tracks=(1..4).map {mapOf("title" to "Song $it","artist" to "Ari")}
        rule.setContent {
            CorusContentTheme(dark) { key(accepted) {
                ShowDetail(session,"listener",token,LocalLifecycleOwner.current.lifecycle,{},{_,_->},{},{_,_->}) {action,_,_->
                    check(action=="get")
                    val detail=show.toMutableMap()
                    detail["description"]=if(accepted)"A late ride through London’s underground." else "Late nights in the city. ".repeat(16)
                    detail["startsAt"]=System.currentTimeMillis()+3600000
                    detail["invitation"]=if(accepted)"accepted" else "pending"
                    detail["djs"]=if(accepted)listOf(mapOf("uid" to "listener","displayName" to "Jo")) else emptyList<LiveFields>()
                    detail["queuePreview"]=tracks
                    mapOf("show" to detail)
                }
            } }
        }
        rule.onNodeWithText("You’ve been invited to DJ").assertExists()
        rule.onNodeWithText("@Mika invited you to DJ this show.").assertExists()
        rule.onNodeWithText("Accept").assertExists()
        val rsvp = rule.onNodeWithText("RSVP").performScrollTo()
        Assert.assertTrue(rule.onNodeWithText("Decline").getUnclippedBoundsInRoot().bottom < rsvp.getUnclippedBoundsInRoot().top)
        capture("dj-invitation-card")
        rule.onNodeWithText("Decline").assertExists()
        rule.onNodeWithText("Show more").performScrollTo().performClick()
        rule.onNodeWithText("Show more").assertDoesNotExist()
        capture("dj-pending")
        rule.runOnIdle {accepted=true}
        rule.onNodeWithText("You’ve been invited to DJ").assertDoesNotExist()
        rule.onNodeWithText("Leave DJ lineup").assertDoesNotExist()
        rule.onNodeWithText("Song 3").assertExists()
        rule.onNodeWithText("Song 4").assertDoesNotExist()
        for(night in listOf(false,true)){
            rule.runOnIdle {dark=night}
            capture("dj-accepted-$night")
        }
        for(night in listOf(false,true)){
            rule.runOnIdle {dark=night}
            rule.onNodeWithContentDescription("More options").performClick()
            rule.onNodeWithText("Leave DJ lineup").performClick()
            rule.onNodeWithText("Keep my spot").performClick()
            rule.onNodeWithText("Accept").assertDoesNotExist()
        }
    }

    @Test fun listenerActions() {
        var mode by mutableStateOf("waiting")
        var dark by mutableStateOf(false)
        var joins=0
        rule.setContent {
            CorusContentTheme(dark) { key(mode) {
                ShowDetail(remember{ShowSession()},"listener",token,LocalLifecycleOwner.current.lifecycle,{},{_,_->joins++},{},{_,_->}) {action,_,_->
                    if(action=="attendees") mapOf("people" to listOf(mapOf("uid" to "one","displayName" to "Ari"),mapOf("uid" to "two","displayName" to "Sam")))
                    else {
                    check(action=="get")
                    mapOf("show" to when(mode){
                        "waiting"->show
                        "rsvp"->show+mapOf("startsAt" to System.currentTimeMillis()+3600000,"rsvpd" to true)
                        else->show+("status" to mode)
                    }+("rsvpCount" to 2))
                    }
                }
            } }
        }
        for(state in listOf("waiting","rsvp","ended","live")) {
            for(night in listOf(false,true)){
                rule.runOnIdle {mode=state;dark=night}
                rule.onNodeWithText("2 RSVPs").assertExists()
                if(state=="waiting")rule.onNodeWithText("Waiting for the host to start the show").assertExists()
                if(state=="rsvp")rule.onNodeWithText("Cancel RSVP").assertExists()
                if(state=="ended")rule.onNodeWithText("Setlist",ignoreCase=true).assertExists()
                capture("$state-$night")
            }
        }
        Assert.assertEquals(0,joins)
        rule.onNodeWithText("Join Live").performClick()
        rule.runOnIdle {Assert.assertEquals(1,joins)}
    }
    @Test fun staleResponseAndRetry() {
        var transient=true
        rule.setContent {
            CorusContentTheme(false) {Surface{Column(Modifier.padding(16.dp)) {
                InviteControls(show,"listener"){action,_,fields->
                    if(action=="get")mapOf("show" to show) else {
                        check(fields["inviteAt"]==1L)
                        throw failure(if(transient) Code.UNAVAILABLE else Code.FAILED_PRECONDITION)
                    }
                }
            }}}
        }
        rule.onNodeWithText("Accept").performClick()
        rule.onNodeWithText("Couldn’t update this invite.",substring=true).performClick()
        transient=false
        rule.onNodeWithText("Decline").performClick()
        rule.onNodeWithText("Invite expired").assertExists()
        rule.onNodeWithText("Accept").assertDoesNotExist()
    }
}
