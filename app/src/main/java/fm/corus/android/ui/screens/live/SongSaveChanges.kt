package fm.corus.android.ui.screens.live

import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow

private val recordingIsrcPattern = Regex("[A-Z]{2}[A-Z0-9]{3}[0-9]{7}")

internal fun songBookmarkIsrcs(value: String?): List<String> {
    val raw = value?.takeIf { it.length <= 40 } ?: return emptyList()
    val normalized = raw.trim().uppercase(Locale.ROOT).replace("-", "")
    if (!recordingIsrcPattern.matches(normalized)) return emptyList()
    val formatted = "${normalized.take(2)}-${normalized.substring(2, 5)}-${normalized.substring(5, 7)}-${normalized.substring(7)}"
    return listOf(normalized, normalized.lowercase(Locale.ROOT), formatted, formatted.lowercase(Locale.ROOT), raw).distinct()
}

@Singleton
internal class SongSaveChanges @Inject constructor() {
    data class Change(val uid: String, val removedIds: Set<String>)

    private val changes = MutableSharedFlow<Change>(extraBufferCapacity = 8)
    val events = changes.asSharedFlow()

    suspend fun publish(uid: String, removedIds: Set<String> = emptySet()) {
        changes.emit(Change(uid, removedIds))
    }
}
