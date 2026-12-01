package fm.corus.android.ui.screens.live

import androidx.compose.runtime.*
import androidx.lifecycle.compose.currentStateAsState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

internal data class LiveAllSearchState(
    val past: LiveBrowsePageState,
    val active: LiveDiscoverySnapshotState,
    val openActive: (LiveRoom) -> Unit,
    val openPast: (LiveRoom) -> Unit,
    val retry: () -> Unit,
) {
    val hasResults: Boolean get() = past.rooms.isNotEmpty() || active.snapshot?.rooms?.isNotEmpty() == true
    val settled: Boolean get() = (past.loaded || past.failed) && (active.snapshot != null || active.failed)
    val failed: Boolean get() = past.failed || active.failed
}

/** Shares account/query caches with the full Live filter. */
@androidx.compose.runtime.Composable
internal fun rememberLiveAllSearch(query: String, enabled: Boolean, refreshID: Int): LiveAllSearchState? {
    val live = LocalLiveNavigation.current ?: return null
    val vm = live.viewModel
    val ui by vm.state.collectAsState()
    val lifecycle by androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val resumed = lifecycle.isAtLeast(androidx.lifecycle.Lifecycle.State.RESUMED)
    val normalized = query.trim()
    val past = remember(vm, ui.uid, normalized) { vm.browseModel(ui.uid, "past", normalized) }
    val active = remember(vm, ui.uid, normalized) { vm.discoverySnapshotModel(ui.uid, normalized) }
    val coroutine = rememberCoroutineScope()
    val available = live.state.access != null
    LaunchedEffect(past, enabled, available, refreshID) {
        if (enabled && available && normalized.isNotEmpty() && (!past.loaded || refreshID > 0)) {
            delay(350)
            past.load(vm, "past", normalized, reset = refreshID > 0)
        }
    }
    val revision = ui.discovery.joinToString("|") { "${it.id}:${it.revision}:${it.status}:${it.currentDJ?.uid}" }
    LaunchedEffect(active, enabled, available, resumed, refreshID, revision) {
        if (enabled && available && resumed && normalized.isNotEmpty()) {
            delay(350)
            while (true) { active.load(vm, normalized); delay(20_000) }
        }
    }
    if (!available) return null
    return LiveAllSearchState(past, active,
        openActive = { room ->
            vm.event("browse_room_opened", source = "live_search", roomId = room.id)
            vm.join(room.id)
        },
        openPast = vm::openPastRoom,
        retry = {
            coroutine.launch { past.load(vm, "past", normalized) }
            coroutine.launch { active.load(vm, normalized) }
        })
}
