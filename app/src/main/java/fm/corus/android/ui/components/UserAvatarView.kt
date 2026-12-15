package fm.corus.android.ui.components

import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import fm.corus.android.R
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.NunitoFamily
import fm.corus.android.ui.theme.CorusSpacing

@Composable
fun UserAvatarView(
    avatarURL: String?,
    avatarThumbURL: String? = null,
    displayName: String? = null,
    username: String? = null,
    size: Dp = CorusSpacing.avatarMedium,
    modifier: Modifier = Modifier,
    localAvatarOverride: Any? = null,
    /** Solid grey circle instead of shimmer — needed on frosted full-player surfaces. */
    usesSolidLoadingPlaceholder: Boolean = false,
    /** Painter owned by a parent that keeps the avatar visible across header layouts. */
    imagePainter: Painter? = null,
) {
    // Use thumbnail for small avatars (feed circles, likes, comments), full res for larger displays
    val resolvedURL = if (size <= 36.dp && !avatarThumbURL.isNullOrBlank()) avatarThumbURL else avatarURL
    val resolvedModel: Any? = localAvatarOverride ?: resolvedURL

    if (localAvatarOverride == null && resolvedURL.isNullOrBlank()) {
        val initial = (displayName?.firstOrNull() ?: username?.firstOrNull())
            ?.uppercaseChar()?.toString() ?: ""
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(
                    if (usesSolidLoadingPlaceholder) {
                        CorusColors.Text.copy(alpha = 0.16f)
                    } else {
                        CorusColors.CardBackground
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            val fontSize = with(LocalDensity.current) { (size * 0.4f).toSp() }
            Text(
                text = initial,
                fontFamily = NunitoFamily,
                color = if (usesSolidLoadingPlaceholder) {
                    CorusColors.Text.copy(alpha = 0.42f)
                } else {
                    CorusColors.Secondary
                },
                fontSize = fontSize,
                fontWeight = FontWeight.Bold,
            )
        }
    } else if (imagePainter != null) {
        Image(
            painter = imagePainter,
            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.user_avatar_cd),
            contentScale = ContentScale.Crop,
            modifier = modifier.size(size).clip(CircleShape).background(CorusColors.Skeleton),
        )
    } else {
        ShimmerAsyncImage(
            model = resolvedModel,
            contentDescription = stringResource(fm.corus.android.localization.CorusStrings.user_avatar_cd),
            modifier = modifier.size(size),
            shape = CircleShape,
            usesSolidLoadingPlaceholder = usesSolidLoadingPlaceholder,
            skipFadeOnMemoryCache = true,
        )
    }
}
