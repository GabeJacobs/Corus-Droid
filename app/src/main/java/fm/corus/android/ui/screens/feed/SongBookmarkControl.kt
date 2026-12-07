package fm.corus.android.ui.screens.feed

import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import fm.corus.android.domain.SongSaveOrigin
import fm.corus.android.data.model.CymbalTrack
import fm.corus.android.domain.SongSetlistContext
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.components.ToastManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch

@Composable
internal fun SongBookmarkControl(
    track: CymbalTrack,
    setlist: SongSetlistContext?,
    tint: Color,
    interactive: Boolean = true,
    iconSize: Dp = 24.dp,
    viewModel: SongDetailViewModel = hiltViewModel(),
    saveOrigin: SongSaveOrigin? = null,
    discoveryPostId: String? = null,
    initiallySaved: Boolean = false,
) {
    val saveUser = viewModel.songSaveUserId
    var confirmedSave by remember(saveUser, track.id, track.source, track.isrc, setlist) { mutableStateOf<Boolean?>(null) }
    var requestedSave by remember(saveUser, track.id, track.source, track.isrc, setlist) { mutableStateOf<Boolean?>(null) }
    val savedFromPost = remember(saveUser, track.id, track.source, discoveryPostId) {
        if (saveUser == null) false else discoveryPostId?.let(viewModel::isSourcePostSaved) == true
    }
    val saved = requestedSave ?: confirmedSave ?: true.takeIf { initiallySaved || savedFromPost }
    val saveError = stringResource(CorusStrings.song_save_error)
    LaunchedEffect(saveUser, track.id, track.source, track.isrc, setlist) {
        if (saveUser == null) return@LaunchedEffect
        viewModel.observeSongSave(saveUser, track).catch { error ->
            if (error is CancellationException) throw error
            // A passive refresh never interrupts the current screen.
        }.collect { if (requestedSave == null) confirmedSave = it }
    }
    if (saveUser != null) {
        IconButton(
            enabled = interactive && confirmedSave != null && (saved == true || setlist != null || track.name.isNotBlank()),
            onClick = {
                val syncing = requestedSave != null
                requestedSave = !(requestedSave ?: confirmedSave ?: false)
                if (!syncing) viewModel.syncSongBookmark {
                    val initiallySaved = confirmedSave == true
                    var wroteSave = false
                    try {
                        while (true) {
                            val target = requestedSave ?: break
                            if (target == confirmedSave) break
                            viewModel.updateSongSave(saveUser, track, setlist, target, saveOrigin, discoveryPostId)
                            confirmedSave = target
                            wroteSave = wroteSave || target
                        }
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        ToastManager.show(saveError)
                    } finally {
                        requestedSave = null
                    }
                    if (!initiallySaved && wroteSave && confirmedSave == true) {
                        viewModel.addSavedSongToLibrary(track, saveUser)
                    }
                }
            },
        ) {
            Icon(
                imageVector = if (saved == true) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = when (saved) {
                    true -> stringResource(CorusStrings.corus_live_save_unsave)
                    false -> stringResource(CorusStrings.song_save_action)
                    null -> null
                },
                tint = if (saved == null) tint.copy(alpha = tint.alpha * 0.45f) else tint,
                modifier = Modifier.size(iconSize).testTag("song_bookmark_icon"),
            )
        }
    }
}
