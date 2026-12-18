package fm.corus.android.ui.screens.messaging

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.google.firebase.functions.FirebaseFunctions
import fm.corus.android.ui.screens.live.LivePrimary
import fm.corus.android.ui.screens.live.LiveSheet
import fm.corus.android.ui.screens.live.LiveText
import fm.corus.android.ui.theme.CorusColors
import fm.corus.android.ui.theme.CorusFont
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await

@Composable
internal fun GroupInviteLinkSheet(threadId: String, close: () -> Unit) {
    val context = LocalContext.current
    var response by remember(threadId) { mutableStateOf<Map<*, *>?>(null) }
    var action by remember(threadId) { mutableStateOf("status") }
    var copied by remember(threadId) { mutableStateOf(false) }
    LaunchedEffect(threadId, action) {
        if (action.isEmpty()) return@LaunchedEffect
        response = try {
            FirebaseFunctions.getInstance().getHttpsCallable("manageGroupInvite")
                .call(mapOf("action" to action, "threadId" to threadId)).await().getData() as? Map<*, *>
        } catch (e: CancellationException) { throw e } catch (_: Exception) { null }
        action = ""
    }
    LiveSheet(title = "Share invite link", close = close, showCloseButton = true, horizontalContentPadding = 16.dp) {
        val token = response?.get("token") as? String
        val active = response?.get("active") as? Boolean
        val create = response?.get("canCreate") == true
        if (action.isNotEmpty()) {
            CircularProgressIndicator(Modifier.align(Alignment.CenterHorizontally).padding(20.dp))
        } else {
            val message = when {
                active == null -> "Couldn’t load the invite link."
                create || active -> "Anyone with this link can join the group and see past messages."
                else -> "The invite link is disabled."
            }
            LiveText(message, CorusFont.body.copy(textAlign = TextAlign.Center), CorusColors.Secondary,
                Modifier.fillMaxWidth().padding(vertical = 12.dp))
            when {
                active == null -> LivePrimary("Try again") { action = "status" }
                create -> LivePrimary("Create link") { action = "create" }
                active && token != null -> {
                    val path = if (token.length == 12) "g" else "group"
                    val url = "https://invite.corus.fm/$path/$token"
                    LivePrimary("Share link") {
                        val share = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, url)
                        context.startActivity(Intent.createChooser(share, null))
                    }
                    TextButton(modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp), onClick = {
                        context.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Corus", url))
                        copied = true
                    }) { LiveText(if (copied) "Link copied" else "Copy link", CorusFont.button, CorusColors.Accent) }
                }
                else -> Unit
            }
        }
    }
}
