package fm.corus.android.ui.screens.messaging

import androidx.compose.ui.graphics.Color
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.DarkCorusPalette
import fm.corus.android.ui.theme.LightCorusPalette
import org.junit.Assert.assertEquals
import org.junit.Test

class MessageBubbleColorsTest {
    @Test fun liveSharesUseOneTintWithOrWithoutCaption() {
        for (dark in listOf(false, true)) {
            val palette = if (dark) DarkCorusPalette else LightCorusPalette
            for (standalone in listOf(false, true)) {
                val colors = messageBubbleColors(true, true, standalone, palette, dark)
                assertEquals(CorusColors.Accent.copy(alpha = if (dark) 0.25f else 0.15f), colors.background)
                assertEquals(palette.text, colors.text)
                assertEquals(palette.cardBackground, messageBubbleColors(false, true, standalone, palette, dark).background)
            }
        }
    }

    @Test fun ordinaryMessagesKeepTheirColors() {
        val sent = messageBubbleColors(true, false, false, LightCorusPalette, false)
        assertEquals(CorusColors.Accent, sent.background)
        assertEquals(Color.White, sent.text)
        assertEquals(Color.Transparent, messageBubbleColors(true, false, true, DarkCorusPalette, true).background)
    }
}
