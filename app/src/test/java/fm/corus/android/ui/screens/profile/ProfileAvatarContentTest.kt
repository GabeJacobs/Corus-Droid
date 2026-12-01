package fm.corus.android.ui.screens.profile

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.runtime.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.annotation.DelicateCoilApi
import coil3.asImage
import coil3.decode.DataSource
import coil3.intercept.Interceptor
import coil3.request.SuccessResult
import fm.corus.android.ui.components.SkeletonProfileWithAvatar
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicInteger

@OptIn(DelicateCoilApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class ProfileAvatarContentTest {
    @get:Rule val compose = createComposeRule()
    @After fun resetLoader() = SingletonImageLoader.reset()

    @Test fun skeletonToLoadedProfileKeepsTheDecodedAvatar() = checkTransition(false)
    @Test fun previewToLoadedProfileKeepsTheDecodedAvatar() = checkTransition(true)

    private fun checkTransition(hasPreview: Boolean) {
        val requests = AtomicInteger()
        val context = ApplicationProvider.getApplicationContext<Application>()
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).components {
            add(Interceptor { chain ->
                requests.incrementAndGet()
                SuccessResult(Bitmap.createBitmap(88, 88, Bitmap.Config.ARGB_8888).asImage(),
                    chain.request, DataSource.NETWORK)
            })
        }.build())
        var loaded by mutableStateOf(false)
        var url by mutableStateOf("https://example.test/avatar.jpg")
        compose.setContent {
            val avatar = rememberProfileAvatarContent("dj", avatarURL = url, size = 88.dp, showPhoto = {})
            if (loaded) {
                LazyVerticalGrid(columns = GridCells.Fixed(3)) { item { avatar() } }
            } else if (hasPreview) {
                LazyVerticalGrid(columns = GridCells.Fixed(3)) { item { Column { avatar() } } }
            } else {
                SkeletonProfileWithAvatar(avatarURL = url, avatar = avatar)
            }
        }
        compose.waitUntil(5_000) { requests.get() == 1 }
        compose.waitForIdle()
        compose.runOnIdle { loaded = true }
        compose.waitForIdle()
        compose.onNodeWithContentDescription(context.getString(fm.corus.android.localization.CorusStrings.user_avatar_cd)).assertExists()
        assertEquals("Loading the full profile must preserve the existing image request and reveal state", 1, requests.get())
        compose.runOnIdle { url = "https://example.test/new-avatar.jpg" }
        compose.waitForIdle()
        compose.waitUntil(5_000) { requests.get() >= 2 }
        assertEquals("A genuinely changed photo must still load", 2, requests.get())
    }
}
