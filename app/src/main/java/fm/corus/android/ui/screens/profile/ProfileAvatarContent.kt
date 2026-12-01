package fm.corus.android.ui.screens.profile

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import coil3.compose.rememberAsyncImagePainter
import coil3.request.ImageRequest
import coil3.request.crossfade
import fm.corus.android.ui.components.UserAvatarView
import fm.corus.android.ui.screens.live.LiveProfileAvatar

@Composable
internal fun rememberProfileAvatarContent(
    userId: String,
    avatarURL: String?,
    avatarThumbURL: String? = null,
    displayName: String? = null,
    size: Dp,
    showPhoto: () -> Unit,
): @Composable () -> Unit {
    val context = LocalContext.current
    val pixelSize = with(LocalDensity.current) { size.roundToPx() }
    val request = remember(userId, avatarURL, pixelSize) {
        ImageRequest.Builder(context).data(avatarURL).size(pixelSize).crossfade(false).build()
    }
    // Own the painter above both layouts. Replacing the skeleton/grid must not
    // restart decoding or briefly hide the already visible image.
    val painter = rememberAsyncImagePainter(request, contentScale = ContentScale.Crop)
    return {
        LiveProfileAvatar(userId, showPhoto) {
            UserAvatarView(
                avatarURL = avatarURL,
                avatarThumbURL = avatarThumbURL,
                displayName = displayName,
                size = size,
                imagePainter = painter,
            )
        }
    }
}
