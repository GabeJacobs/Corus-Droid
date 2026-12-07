package fm.corus.android.ui.screens.live

import androidx.compose.runtime.Composable
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont

@Composable
internal fun LiveTrackArtist(artist: String, modifier: Modifier = Modifier) {
    Text(
        text = artist,
        style = CorusFont.artistName,
        color = CorusColors.Secondary,
        modifier = modifier,
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Ellipsis,
    )
}
