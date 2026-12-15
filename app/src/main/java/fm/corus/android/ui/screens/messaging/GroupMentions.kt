package fm.corus.android.ui.screens.messaging

import fm.corus.android.data.model.CymbalUser
import java.text.Normalizer

private val marks = Regex("\\p{M}+")
private val whitespace = Regex("\\s+")
private fun normalizeMention(text: String) =
    Normalizer.normalize(text, Normalizer.Form.NFD).replace(marks, "").lowercase()

internal fun groupMentions(
    query: String,
    members: List<CymbalUser>,
    recentAuthors: List<String>,
    currentId: String?,
    blocked: Set<String>,
    global: List<CymbalUser>,
): List<CymbalUser> {
    val seen = blocked.toMutableSet()
    currentId?.let { seen.add(it) }
    val recency = mutableMapOf<String, Int>()
    recentAuthors.forEachIndexed { index, id -> recency.putIfAbsent(id, index) }
    val prefix = normalizeMention(query)
    val matches = members.mapNotNull { user ->
        if (user.username.isEmpty() || user.id in seen) return@mapNotNull null
        val handle = normalizeMention(user.username)
        val name = normalizeMention(user.displayName)
        val rank = when {
            prefix.isEmpty() || handle == prefix -> 0
            handle.startsWith(prefix) -> 1
            name.split(whitespace).any { it.startsWith(prefix) } -> 2
            prefix in handle || prefix in name -> 3
            else -> return@mapNotNull null
        }
        seen.add(user.id)
        user to rank
    }
    val local = matches.sortedWith(compareBy({ it.second }, { recency[it.first.id] ?: Int.MAX_VALUE }))
        .map { it.first }
    return if (prefix.isEmpty()) local else local + global.filter { seen.add(it.id) }
}
