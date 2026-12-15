package fm.corus.android.ui.screens.messaging

import androidx.compose.ui.graphics.Color
import fm.corus.android.ui.theme.CorusColorPalette
import fm.corus.android.ui.theme.CorusColors

internal data class MessageBubbleColors(val background: Color, val text: Color)

internal fun messageBubbleColors(
    mine: Boolean,
    live: Boolean,
    transparent: Boolean,
    palette: CorusColorPalette,
    dark: Boolean,
): MessageBubbleColors = MessageBubbleColors(
    background = when {
        // Live cards and their captions share the outer bubble, even for URL-only invites.
        live && mine -> CorusColors.Accent.copy(alpha = if (dark) 0.25f else 0.15f)
        live -> palette.cardBackground
        transparent -> Color.Transparent
        mine -> CorusColors.Accent
        else -> palette.cardBackground
    },
    text = if (mine && !live) Color.White else palette.text,
)
