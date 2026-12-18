package fm.corus.android.service

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.functions.FirebaseFunctions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.tasks.await

object GroupInvite {
    private val pending = MutableStateFlow<String?>(null)
    private fun prefs(context: Context) = context.getSharedPreferences("group_invite", Context.MODE_PRIVATE)

    fun restore(context: Context) {
        val saved = prefs(context)
        pending.value = saved.getString("pending", null)
    }

    fun capture(context: Context, uri: Uri): Boolean {
        if (!uri.isHierarchical) return false
        return when {
            uri.scheme == "https" && uri.host == "invite.corus.fm" && uri.pathSegments.size == 2 &&
                uri.pathSegments.first() == "g" -> save(context, uri.lastPathSegment, 12)
            uri.scheme == "https" && uri.host == "invite.corus.fm" && uri.pathSegments.size == 2 &&
                uri.pathSegments.first() == "group" -> save(context, uri.lastPathSegment, 32)
            uri.scheme == "corus" && uri.host == "group" && uri.pathSegments.size == 1 ->
                save(context, uri.lastPathSegment, 40)
            uri.scheme == "https" && uri.host == "corus.onelink.me" && uri.pathSegments == listOf("fgUi") &&
                uri.getQueryParameter("deep_link_value") == "group_invite" ->
                save(context, uri.getQueryParameter("deep_link_sub1"), 40)
            else -> false
        }
    }

    fun attributed(context: Context, token: String?, deferred: Boolean) {
        if (pending.value == null && token != prefs(context).getString("used", null) &&
            save(context, token, 40) && deferred) {
            FirebaseFunctions.getInstance().getHttpsCallable("joinInvitedGroup")
                .call(mapOf("token" to token, "recovered" to true))
        }
    }

    private fun save(context: Context, token: String?, length: Int): Boolean {
        val pattern = if (length == 12) Regex("[a-zA-Z0-9]{12}") else Regex("[a-f0-9]{$length}")
        if (token == null || !token.matches(pattern)) return false
        prefs(context).edit().putString("pending", token)
            .apply()
        pending.value = token
        return true
    }

    fun clear(context: Context) {
        val token = pending.value ?: return
        prefs(context).edit().putString("used", token).remove("pending").apply()
        pending.value = null
    }

    @Composable
    fun Handler(open: (String) -> Unit) {
        val context = LocalContext.current
        val token by pending.collectAsState()
        val value = token ?: return
        var confirmed by remember(value) { mutableStateOf(false) }
        var avatarURLs by remember(value) { mutableStateOf(emptyList<String>()) }
        var name by remember(value) { mutableStateOf<String?>(null) }
        LaunchedEffect(value, confirmed) {
            val uid = FirebaseAuth.getInstance().uid ?: return@LaunchedEffect
            val result = try {
                FirebaseFunctions.getInstance().getHttpsCallable("joinInvitedGroup")
                    .call(mapOf("token" to value, "confirm" to confirmed)).await().getData() as? Map<*, *>
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) { null }
            if (pending.value != value || uid != FirebaseAuth.getInstance().uid) return@LaunchedEffect
            val thread = result?.get("threadId") as? String
            avatarURLs = (result?.get("avatarURLs") as? List<*>)?.filterIsInstance<String>().orEmpty()
            name = result?.get("name") as? String
            if (thread != null) {
                clear(context)
                open(thread)
            } else if (name == null) {
                clear(context)
                Toast.makeText(context, result?.get("error") as? String
                    ?: "Couldn’t join the group. Open the invitation again to retry.", Toast.LENGTH_LONG).show()
            }
        }
        if (name != null && !confirmed) {
            fm.corus.android.ui.screens.live.GroupInviteJoinSheet(
                name.orEmpty(), avatarURLs, close = { clear(context) }, join = { confirmed = true }
            )
        }
    }
}
