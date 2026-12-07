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
) {
    val saveUser = viewModel.songSaveUserId
    var confirmedSave by remember(saveUser, track.id, track.source, track.isrc, setlist) { mutableStateOf<Boolean?>(null) }
    var requestedSave by remember(saveUser, track.id, track.source, track.isrc, setlist) { mutableStateOf<Boolean?>(null) }
    val saved = requestedSave ?: confirmedSave ?: false
    val saveError = stringResource(CorusStrings.song_save_error)
    LaunchedEffect(saveUser, track.id, track.source, track.isrc, setlist) {
        if (saveUser == null) return@LaunchedEffect
        viewModel.observeSongSave(saveUser, track).catch {
            ToastManager.show(saveError)
        }.collect { if (requestedSave == null) confirmedSave = it }
    }
    if (saveUser != null) {
        IconButton(
            enabled = interactive && confirmedSave != null && (saved || setlist != null || track.name.isNotBlank()),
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
                imageVector = if (saved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                contentDescription = stringResource(if (saved) CorusStrings.corus_live_save_unsave else CorusStrings.song_save_action),
                tint = tint,
                modifier = Modifier.size(iconSize),
            )
        }
    }
}
