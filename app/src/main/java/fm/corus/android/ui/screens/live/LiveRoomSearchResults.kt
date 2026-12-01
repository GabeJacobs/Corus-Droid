package fm.corus.android.ui.screens.live

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont

/** Query results use the compact iOS search layout, independently of browse cards. */
@Composable
internal fun LiveRoomSearchResults(
    past: LiveBrowsePageState,
    active: LiveDiscoverySnapshotState,
    listState: LazyGridState,
    onOpenActive: (LiveRoom) -> Unit,
    onOpenPast: (LiveRoom) -> Unit,
    onRetryActive: () -> Unit,
    onRetryPast: () -> Unit,
    onLoadMore: suspend () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(1), state = listState, modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        val current = active.snapshot?.rooms.orEmpty()
        if (current.isNotEmpty()) {
            item { SearchHeading(stringResource(CorusStrings.live_browse_now)) }
            items(current, key = { "active-${it.room.id}" }) { entry ->
                LiveRoomSearchRow(entry.room, entry.previews, active = true) { onOpenActive(entry.room) }
            }
        }
        if (past.rooms.isNotEmpty()) {
            item { SearchHeading(stringResource(CorusStrings.live_browse_past)) }
            items(past.rooms, key = { "past-${it.room.id}" }) { entry ->
                LiveRoomSearchRow(entry.room, entry.previews, active = false) { onOpenPast(entry.room) }
            }
        }
        if (current.isEmpty() && past.rooms.isEmpty() &&
            ((!past.loaded && !past.failed) || (active.snapshot == null && !active.failed))) {
            items(2) { SearchRowSkeleton() }
        }
        if (active.failed) item {
            TextButton(onClick = onRetryActive) { Text(stringResource(CorusStrings.live_browse_error)) }
        }
        if (past.failed) item {
            TextButton(onClick = onRetryPast) { Text(stringResource(CorusStrings.live_browse_error)) }
        }
        if (past.cursor != null && !past.failed) item(key = "search-more") {
            SearchRowSkeleton()
            LaunchedEffect(past.cursor) { onLoadMore() }
        }
        if (past.loaded && active.snapshot != null && !past.failed && !active.failed &&
            past.rooms.isEmpty() && current.isEmpty()) item {
            Text(stringResource(CorusStrings.live_browse_no_matches), color = CorusColors.Secondary,
                style = CorusFont.body, modifier = Modifier.padding(vertical = 16.dp))
        }
    }
}

@Composable
private fun SearchHeading(title: String) {
    Text(title, style = CorusFont.captionMedium, color = CorusColors.Secondary,
        modifier = Modifier.semantics { heading() })
}

@Composable
internal fun LiveRoomSearchRow(room: LiveRoom, previews: List<LiveTrack>, active: Boolean, open: () -> Unit) {
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    val locale = LocalConfiguration.current.locales[0]
    val creator = room.creator ?: room.host
    val credit = "@${creator.username.trimStart('@')}"
    val detail = if (active) stringResource(CorusStrings.live_browse_now)
        else room.endedAt.takeIf { it > 0 }?.let {
            val pattern = android.text.format.DateFormat.getBestDateTimePattern(locale, "yMMMd")
            java.text.SimpleDateFormat(pattern, locale).format(java.util.Date(it))
        }
    Row(Modifier.fillMaxWidth().clickable {
        // Live destinations overlay Search, so its text field stays composed.
        focusManager.clearFocus(force = true)
        keyboardController?.hide()
        open()
    }.heightIn(min = 56.dp).padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).clip(RoundedCornerShape(8.dp))
            .background(CorusColors.Accent.copy(alpha = .12f)), contentAlignment = Alignment.Center) {
            val artwork = room.roomImageURL ?: previews.firstOrNull()?.song?.liveDisplayArtwork
            if (artwork != null) AsyncImage(artwork, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Default.MusicNote, null, tint = CorusColors.Accent)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(room.title, style = CorusFont.bodyMedium, color = CorusColors.Text,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(credit, style = CorusFont.caption, color = CorusColors.Secondary,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                if (detail != null) {
                    Text("·", style = CorusFont.caption, color = CorusColors.Secondary)
                    Text(detail, style = CorusFont.caption,
                        color = if (active) CorusColors.Accent else CorusColors.Secondary, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun SearchRowSkeleton() {
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(vertical = 6.dp).clearAndSetSemantics {},
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(44.dp).background(CorusColors.Skeleton, RoundedCornerShape(8.dp)))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(130.dp, 14.dp).background(CorusColors.Skeleton, RoundedCornerShape(3.dp)))
            Box(Modifier.size(90.dp, 12.dp).background(CorusColors.Skeleton, RoundedCornerShape(3.dp)))
        }
    }
}
