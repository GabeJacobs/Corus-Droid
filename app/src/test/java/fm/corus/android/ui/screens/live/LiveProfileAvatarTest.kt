package fm.corus.android.ui.screens.live

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.compose.ui.platform.LocalView
import org.robolectric.annotation.GraphicsMode
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.*
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class LiveProfileAvatarTest {
    @get:Rule val compose = createComposeRule()
    private var view: android.view.View? = null
    private val room = LiveRoom("show", mapOf(
        "hostId" to "host", "status" to "live",
        "leaseUntil" to System.currentTimeMillis() + 60_000,
        "djs" to listOf(mapOf("uid" to "guest")),
    ))

    private fun render(
        uid: String,
        currentRoom: LiveRoom?,
        discovery: List<LiveRoom>,
        loading: Boolean = false,
        feed: Boolean = false,
    ): Pair<LiveViewModel, () -> Int> {
        val vm = mock<LiveViewModel>()
        var photoTaps = 0
        val navigation = LiveNavigation(LiveNavigationState(
            access = null, roomCoversFeed = false, discovery = discovery,
            discoveryListenerCounts = emptyMap(), trendingRooms = emptyList(),
            showGoLive = true, canOpenSetup = true, mixedSaves = null,
            mixedSavesLoading = false, mixedSavesHasMore = false, mixedSavesFailed = false,
            currentRoom = currentRoom,
        ), vm, {})
        compose.setContent {
            view = LocalView.current
            CompositionLocalProvider(LocalLiveNavigation provides navigation) {
                val avatar: @androidx.compose.runtime.Composable () -> Unit = {
                    LiveProfileAvatar(uid, showPhoto = { photoTaps++ }) {
                        Box(Modifier.size(88.dp).testTag("photo"))
                    }
                }
                if (feed) {
                    Box(Modifier.size(80.dp).testTag("post header"), contentAlignment = Alignment.Center) {
                        LivePostAuthorAvatar(uid, onProfileTap = { photoTaps++ }) {
                            Box(Modifier.size(28.dp).testTag("photo"))
                        }
                    }
                } else if (loading) {
                    fm.corus.android.ui.components.SkeletonProfileWithAvatar(avatarURL = null, avatar = avatar)
                } else {
                    avatar()
                }
            }
        }
        return vm to { photoTaps }
    }

    @Test fun loadingProfileKeepsLiveDecorationAndPhotoTap() {
        val (vm, photoTaps) = render("guest", room, emptyList(), loading = true)
        assertLiveDecoration(true)
        compose.onNodeWithTag("photo", useUnmergedTree = true).performClick()
        assertEquals(1, photoTaps())
        verifyNoInteractions(vm)
    }

    @Test fun currentRoomGuestKeepsLiveBadgeWithoutDiscoveryAndOpensPhoto() {
        val (vm, photoTaps) = render("guest", room, emptyList())
        assertLiveDecoration(true)
        compose.onNodeWithTag("photo", useUnmergedTree = true).performClick()
        assertEquals(1, photoTaps())
        verifyNoInteractions(vm)
    }

    @Test fun currentRoomHostOpensPhotoEvenWhenRoomIsAlsoInDiscovery() {
        val (vm, photoTaps) = render("host", room, listOf(room))
        compose.onNodeWithTag("photo", useUnmergedTree = true).performClick()
        assertEquals(1, photoTaps())
        verifyNoInteractions(vm)
    }

    @Test fun liveProfileOutsideRoomJoinsTheShow() {
        val (vm, photoTaps) = render("guest", null, listOf(room))
        compose.onNodeWithTag("photo", useUnmergedTree = true).performClick()
        assertEquals(0, photoTaps())
        verify(vm).join("show")
    }

    @Test fun differentLiveRoomStillJoinsFromProfile() {
        val unrelated = LiveRoom("another", mapOf("hostId" to "someone-else"))
        val (vm, photoTaps) = render("guest", unrelated, listOf(room))
        compose.onNodeWithTag("photo", useUnmergedTree = true).performClick()
        assertEquals(0, photoTaps())
        verify(vm).join("show")
    }

    private fun assertLiveDecoration(expected: Boolean) {
        val pixels = compose.runOnIdle {
            Bitmap.createBitmap(view!!.width, view!!.height, Bitmap.Config.ARGB_8888).also { view!!.draw(Canvas(it)) }
        }
        var bluePixels = 0
        for (y in 0 until pixels.height) for (x in 0 until pixels.width) {
            val c = pixels.getPixel(x, y)
            if (Color.red(c) in 50..95 && Color.green(c) in 85..145 && Color.blue(c) in 170..230) bluePixels++
        }
        assertEquals("The blue LIVE decoration must match the profile's room status", expected, bluePixels > 5)
    }

    @Test fun listenerProfileOpensPhotoWithoutLiveBadge() {
        val (vm, photoTaps) = render("listener", room, listOf(room))
        assertLiveDecoration(false)
        compose.onNodeWithTag("photo", useUnmergedTree = true).performClick()
        assertEquals(1, photoTaps())
        verifyNoInteractions(vm)
    }

    @Test fun feedHostShowsLiveDecorationAndTappingThePillOpensTheRoom() {
        val (vm, profileTaps) = render("host", null, listOf(room), feed = true)
        assertLiveDecoration(true)
        compose.onNodeWithTag("post header").performTouchInput {
            click(center + Offset(0f, 16.dp.toPx()))
        }
        assertEquals(0, profileTaps())
        verify(vm).join("show")
    }

    @Test fun offlineFeedAuthorOpensProfileWithoutLiveDecoration() {
        val (vm, profileTaps) = render("offline", null, listOf(room), feed = true)
        assertLiveDecoration(false)
        compose.onNodeWithTag("photo", useUnmergedTree = true).performClick()
        assertEquals(1, profileTaps())
        verifyNoInteractions(vm)
    }
}
