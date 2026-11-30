package fm.corus.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import fm.corus.android.ui.screens.live.*
import fm.corus.android.ui.theme.*

/** Local-only production card preview: no auth, joins, commands or analytics. */
class LiveBrowsePreviewActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val rooms = (1..10).map { index -> LiveRoom("preview-$index", mapOf(
            "title" to if (index == 1) "footwork jungle (actual dj mix)" else "Room $index",
            "hostId" to "host", "hostUsername" to "host", "creator" to mapOf("uid" to "host", "displayName" to "host"),
            "currentDJ" to mapOf("uid" to "current", "displayName" to "current_dj"),
            "djs" to if (index == 2) listOf(mapOf("uid" to "current", "displayName" to "current_dj"), mapOf("uid" to "guest", "displayName" to "guest")) else emptyList<Any>(),
            "current" to mapOf("id" to "track", "title" to "Preview track", "durationMs" to 180000),
        )) }
        setContent {
            CorusTheme(darkTheme = intent.getBooleanExtra("dark", false)) {
                LazyColumn(Modifier.fillMaxSize().background(CorusColors.Background),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 48.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    item { Text(getString(fm.corus.android.localization.CorusStrings.live_browse_now), style = CorusFont.sectionHeader, color = CorusColors.Secondary) }
                    items(rooms) { room -> LiveBrowseActiveCard(room, 6) {} }
                }
            }
        }
    }
}
