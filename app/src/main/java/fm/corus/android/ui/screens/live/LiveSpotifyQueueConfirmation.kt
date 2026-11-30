package fm.corus.android.ui.screens.live

import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import androidx.compose.runtime.*
import androidx.compose.ui.res.stringResource
import fm.corus.android.localization.CorusStrings
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.currentCoroutineContext

internal data class LiveSpotifyQueueConfirmation(
    val busy: Boolean,
    val add: (List<LiveTrack>) -> Unit,
)

@Composable
internal fun rememberLiveSpotifyQueueConfirmation(
    vm: LiveViewModel,
    onRemove: ((List<LiveTrack>) -> Unit)? = null,
    isQueued: (LiveTrack) -> Boolean = { true },
    checkAvailability: Boolean = true,
    onConfirmed: (List<LiveTrack>) -> Unit,
): LiveSpotifyQueueConfirmation {
    val scope = rememberCoroutineScope()
    val latestConfirmed by rememberUpdatedState(onConfirmed)
    val latestRemove by rememberUpdatedState(onRemove)
    val latestQueued by rememberUpdatedState(isQueued)
    var checking by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<List<LiveTrack>>(emptyList()) }
    var checkJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val optimistic = onRemove != null || !checkAvailability
    val warning = pending.firstOrNull { !optimistic || latestQueued(it) }
    if (warning != null) {
        fun dismiss() { pending = pending.filterNot { it.id == warning.id } }
        LiveSpotifyWarningSheet(
            track = warning,
            close = ::dismiss,
            keepTitle = stringResource(if (optimistic) CorusStrings.live_keep_in_queue else CorusStrings.live_add_anyway),
            removeTitle = stringResource(if (optimistic) CorusStrings.live_remove_from_queue else CorusStrings.common_cancel),
            removalIsDestructive = optimistic,
            onKeep = {
                dismiss()
                if (!optimistic) latestConfirmed(listOf(warning))
            },
            onRemove = {
                dismiss()
                if (optimistic) latestRemove?.invoke(listOf(warning))
            },
        )
    }
    return LiveSpotifyQueueConfirmation(!optimistic && (checking || warning != null)) { tracks ->
        if (tracks.isEmpty() || (!optimistic && (checking || warning != null))) return@LiveSpotifyQueueConfirmation
        if (optimistic) latestConfirmed(tracks)
        else checking = true
        if (!checkAvailability) return@LiveSpotifyQueueConfirmation
        val previous = checkJob
        checkJob = scope.launch {
            try {
                previous?.join()
                val missing = mutableListOf<LiveTrack>()
                for (batch in tracks.chunked(4)) {
                    missing += coroutineScope {
                        batch.map { track -> async { track.takeIf { vm.queueTrackUnavailableOnSpotify(track) } } }
                            .awaitAll().filterNotNull()
                    }
                }
                currentCoroutineContext().ensureActive()
                val remaining = missing.filter { !optimistic || latestQueued(it) }
                if (remaining.isNotEmpty()) pending = (pending + remaining).distinctBy { it.id }
                else if (!optimistic) latestConfirmed(tracks)
            } finally {
                if (!optimistic) checking = false
            }
        }
    }
}

/** Matches the compact End Live sheet, including Corus type and stacked actions. */
@Composable
internal fun LiveSpotifyWarningSheet(
    track: LiveTrack,
    close: () -> Unit,
    keepTitle: String = stringResource(CorusStrings.live_keep_in_queue),
    removeTitle: String = stringResource(CorusStrings.live_remove_from_queue),
    removalIsDestructive: Boolean = true,
    removalEnabled: Boolean = true,
    emphasizeRemoval: Boolean = removalIsDestructive,
    message: String = stringResource(CorusStrings.live_spotify_users_will_not_hear_song),
    onKeep: () -> Unit = close,
    onRemove: () -> Unit,
) {
    LiveSheet(stringResource(CorusStrings.live_not_available_on_spotify), close) {
        Row(Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            // Match the picker URL so Coil can reuse the artwork already loaded there.
            LiveArtwork(track.song.albumArtURL ?: track.song.albumArtLargeURL, 64.dp, neutralPlaceholder = true)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                LiveText(track.song.name,
                    CorusFont.body.copy(fontWeight = FontWeight.Bold),
                    modifier = Modifier.fillMaxWidth())
                if (track.song.artistName.isNotBlank()) {
                    LiveText(track.song.artistName, CorusFont.artistName,
                        CorusColors.Text.copy(alpha = .72f), Modifier.fillMaxWidth())
                }
            }
        }
        LiveText(message,
            CorusFont.body, CorusColors.Text.copy(alpha = .72f), Modifier.fillMaxWidth().padding(bottom = 8.dp))
        if (emphasizeRemoval) {
            LivePrimary(removeTitle, enabled = removalEnabled, destructive = removalIsDestructive, onClick = onRemove)
        } else {
            TextButton(onClick = onRemove, enabled = removalEnabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                LiveText(removeTitle, CorusFont.bodyMedium)
            }
        }
        TextButton(onClick = onKeep, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
            LiveText(keepTitle, CorusFont.bodyMedium.copy(textAlign = TextAlign.Center))
        }
    }
}
