package fm.corus.android.ui.screens.live

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException

internal data class LiveDiscoverySnapshotEntry(
    val room: LiveRoom, val previews: List<LiveTrack>, val listenerCount: Int, val peopleCount: Int,
    val rosterPreviewAvailable: Boolean = false, val listeningFriend: LivePerson? = null,
)
internal data class LiveDiscoverySnapshot(val rooms: List<LiveDiscoverySnapshotEntry>, val generatedAt: Long) {
    companion object {
        fun parse(fields: LiveFields): LiveDiscoverySnapshot {
            require(fields.number("protocol") == 1L)
            require(fields["rooms"] is List<*> && fields["rankedRoomIds"] is List<*> && fields["generatedAt"] is Number)
            val entries = fields.rows("rooms").map { row ->
                val id = row.text("id").also { require(it.isNotBlank()) }
                val room = row["room"].liveFields() ?: error("Missing room")
                val people = (row["peopleCount"] as? Number)?.toInt() ?: error("Missing population")
                val listeners = (row["listenerCount"] as? Number)?.toInt() ?: error("Missing listeners")
                require(people >= 1 && listeners >= 0)
                LiveDiscoverySnapshotEntry(
                    LiveRoom(id, room), row.rows("previewTracks").mapNotNull(LiveTrack::parse), listeners, people,
                    row.flag("rosterPreviewAvailable"), row["listeningFriend"].liveFields()?.let(LivePerson::parse),
                )
            }
            require(entries.map { it.room.id } == fields["rankedRoomIds"])
            require(entries.map { it.room.id }.distinct().size == entries.size)
            return LiveDiscoverySnapshot(entries, fields.number("generatedAt"))
        }
    }
}

internal class LiveDiscoverySnapshotState {
    var snapshot by mutableStateOf<LiveDiscoverySnapshot?>(null)
    var loading by mutableStateOf(false)
        private set
    var failed by mutableStateOf(false)
        private set
    private var pending = false
    private var pendingSnapshot: LiveDiscoverySnapshot? = null
    // Keep the last complete list during re-entry and refresh; the VM isolates accounts.

    suspend fun load(vm: LiveViewModel, query: String, canPresent: () -> Boolean = { true }) {
        if (loading) { pending = true; return }
        failed = false
        loading = true
        try {
            do {
                pending = false
                try {
                    val complete = LiveDiscoverySnapshot.parse(vm.loadDiscoverySnapshot(query))
                    if (query.isEmpty() && snapshot != null) {
                        pendingSnapshot = complete
                        if (canPresent()) presentPending()
                    } else {
                        snapshot = complete
                    }
                    failed = false
                    vm.event("discovery_snapshot_loaded", "success", "live_browse")
                } catch (cancelled: CancellationException) { throw cancelled }
                catch (_: Exception) { failed = true; vm.event("discovery_snapshot_loaded", "failed", "live_browse") }
            } while (pending)
        } finally {
            loading = false
        }
    }

    fun presentPending() {
        val complete = pendingSnapshot ?: return
        val previous = snapshot ?: return
        val previousPositions = previous.rooms.mapIndexed { index, entry -> entry.room.id to index }.toMap()
        val rooms = complete.rooms.sortedWith(compareByDescending<LiveDiscoverySnapshotEntry> { it.room.featured && !it.room.isPrivate }
            .thenByDescending { it.peopleCount }
            .thenBy { previousPositions[it.room.id] ?: Int.MAX_VALUE })
        pendingSnapshot = null
        snapshot = complete.copy(rooms = rooms)
    }
}

internal fun liveDiscoveryVisible(room: LiveRoom, now: Long): Boolean =
    room.status in listOf("playing", "waiting") && room.leaseUntil > now
