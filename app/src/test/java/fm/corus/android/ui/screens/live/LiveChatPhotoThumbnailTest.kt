package fm.corus.android.ui.screens.live

import android.app.Application
import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTouchInput
import java.io.ByteArrayOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LiveChatPhotoThumbnailTest {
    @get:Rule val compose = createComposeRule()

    @Test fun pressOpensMessageOptionsAndTapOpensPreview() {
        val bytes = ByteArrayOutputStream()
        Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).compress(Bitmap.CompressFormat.PNG, 100, bytes)
        val photo = Base64.encodeToString(bytes.toByteArray(), Base64.NO_WRAP)
        var previews = 0
        var menus = 0
        compose.setContent {
            LiveChatPhotoThumbnail(
                key = "posted-photo",
                localData = photo,
                ratio = 1.0,
                load = { null },
                open = { previews++ },
                openOptions = { menus++ },
            )
        }
        val thumbnail = compose.onNodeWithContentDescription("Photo")
        compose.waitUntil(5_000) { runCatching { thumbnail.fetchSemanticsNode() }.isSuccess }
        thumbnail.performTouchInput { longClick() }
        compose.runOnIdle {
            assertEquals(1, menus)
            assertEquals(0, previews)
        }
        thumbnail.performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(1, menus)
            assertEquals(1, previews)
        }
    }
}
