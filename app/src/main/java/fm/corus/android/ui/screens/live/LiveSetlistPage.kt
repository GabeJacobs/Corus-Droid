package fm.corus.android.ui.screens.live

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.navigation.NavHostController
import kotlinx.coroutines.CancellationException
import fm.corus.android.R
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import fm.corus.android.localization.CorusStrings
import fm.corus.android.ui.components.CorusHeaderIconButton
import fm.corus.android.ui.components.blockTouchPassthrough
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont

/** Full-page setlist presentation; song/profile navigation retains the page's list state. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiveSetlistPage(
    close: () -> Unit,
    headerActions: @Composable () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    Scaffold(
        modifier = Modifier.fillMaxSize().background(CorusColors.Background).blockTouchPassthrough(),
        containerColor = CorusColors.Background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(CorusStrings.corus_live_live_setlist), style = CorusFont.screenTitle) },
                navigationIcon = {
                    CorusHeaderIconButton(
                        onClick = close,
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(CorusStrings.common_back),
                    )
                },
                actions = { headerActions() },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = CorusColors.Background),
            )
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding)
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

internal class LiveSetlistPageState : androidx.lifecycle.ViewModel() {
    var tracks by mutableStateOf<List<LiveTrack>?>(null)
    var historyComplete by mutableStateOf<Boolean?>(null)
}

/** A regular tab destination; the NavHost owns pushes, Back, and saved list state. */
@Composable
internal fun LiveSavedSetlistScreen(
    roomId: String,
    vm: LiveViewModel,
    navController: NavHostController,
    close: () -> Unit,
    openedFromShare: Boolean = false,
) {
    val clubAccess by vm.fullClubAccess.collectAsState()
    val canLoad = !openedFromShare || clubAccess
    var room by remember(vm, roomId) { mutableStateOf(vm.cachedSetlistRoom(roomId)) }
    var loading by remember(roomId) { mutableStateOf(room == null) }
    var retry by remember(roomId) { mutableIntStateOf(0) }
    LaunchedEffect(vm, roomId, retry, canLoad) {
        if (canLoad && room == null) {
            loading = true
            try {
                room = vm.loadSetlistRoom(roomId)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                // Keep the back button and a retry available for restored routes.
            } finally {
                loading = false
            }
        }
    }
    val selectedRoom = room
    val configRevision by vm.pastRoomsConfigRevision.collectAsState()
    val canView = remember(selectedRoom, clubAccess, configRevision, openedFromShare) {
        if (openedFromShare) clubAccess else selectedRoom?.let(vm::canViewPastRoom) == true
    }
    val needsPaywall = !canView && (openedFromShare || selectedRoom != null)
    LaunchedEffect(needsPaywall) {
        if (needsPaywall) vm.requestSetlistPaywall()
    }
    if (selectedRoom != null && canView) LiveSavedSetlistPage(selectedRoom, vm, navController, close)
    else LiveSetlistPage(close = close, headerActions = {}) {
        if (needsPaywall) {
            TextButton(onClick = { vm.requestSetlistPaywall() }) { Text(stringResource(CorusStrings.settings_row_join_club)) }
        } else if (loading) CircularProgressIndicator()
        else {
            Text(stringResource(R.string.live_couldnt_load_this_set), color = CorusColors.Secondary)
            TextButton(onClick = { retry++ }) { Text(stringResource(CorusStrings.common_retry)) }
        }
    }
}
