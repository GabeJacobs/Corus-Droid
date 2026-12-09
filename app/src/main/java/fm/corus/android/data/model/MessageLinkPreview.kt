package fm.corus.android.data.model

internal fun liveSetlistShareUrl(roomId: String) =
    "https://corus.fm/live/$roomId?setlist=1&source=share"

private val liveSetlistUrl = Regex(
    """https://(?:app[.])?corus[.]fm/live/([a-zA-Z0-9_-]{16,80})[?]setlist=1&source=share""",
)

internal fun liveSetlistRoomId(url: String) = liveSetlistUrl.matchEntire(url)?.groupValues?.get(1)

private val liveRoomInviteUrl = Regex(
    """https://(?:app[.])?corus[.]fm/live/([A-Za-z0-9]{8}|[A-Za-z0-9_-]{16,80})""",
)

internal fun liveRoomInviteToken(url: String) = liveRoomInviteUrl.matchEntire(url)?.groupValues?.get(1)


data class MessageLinkPreview(
    val url: String,
    val canonicalUrl: String? = null,
    val title: String? = null,
    val description: String? = null,
    val imageURL: String? = null,
    val siteName: String? = null,
    val domain: String? = null,
    val kind: String = "link",
    val isVideo: Boolean = false,
    val fileName: String? = null,
    val mimeType: String? = null,
    val setlistArtworkURLs: List<String> = emptyList(),
    val setlistCreator: String? = null,
    val setlistEndedAt: Long? = null,
) {
    val openUrl: String get() = canonicalUrl?.takeIf { it.isNotBlank() } ?: url

    val displayDomain: String
        get() {
            val host = domain?.takeIf { it.isNotBlank() }
                ?: hostOf(openUrl)
                ?: hostOf(url)
                ?: ""
            return host.removePrefix("www.")
        }

    val isMediaKind: Boolean get() = kind == "image" || kind == "gif" || kind == "video"
    val showsPlayBadge: Boolean get() = isVideo || kind == "video"

    companion object {
        private val URL_REGEX = Regex("""https?://[^\s<>"']+""", RegexOption.IGNORE_CASE)

        fun parse(raw: Any?): MessageLinkPreview? {
            val data = raw as? Map<*, *> ?: return null
            val url = (data["url"] as? String)?.trim().orEmpty()
            if (url.isEmpty()) return null
            fun str(key: String): String? =
                (data[key] as? String)?.trim()?.takeIf { it.isNotEmpty() }
            return MessageLinkPreview(
                url = url,
                canonicalUrl = str("canonicalUrl"),
                title = str("title"),
                description = str("description"),
                imageURL = str("imageURL"),
                siteName = str("siteName"),
                domain = str("domain"),
                kind = str("kind") ?: "link",
                isVideo = data["isVideo"] as? Boolean ?: false,
                fileName = str("fileName"),
                mimeType = str("mimeType"),
                setlistArtworkURLs = (data["setlistArtworkURLs"] as? List<*>).orEmpty()
                    .filterIsInstance<String>().filter { it.startsWith("https://") }.take(4),
                setlistCreator = str("setlistCreator"),
                setlistEndedAt = (data["setlistEndedAt"] as? Number)?.toLong()
                    ?.takeIf { it in 1..8_640_000_000_000_000L },
            )
        }

        fun isUrlOnly(text: String?, previewURL: String): Boolean {
            val trimmed = text?.trim().orEmpty()
            if (trimmed.isEmpty() || previewURL.isBlank()) return false
            val matches = URL_REGEX.findAll(trimmed).map { it.value.replace(Regex("""[),.;!?]+$"""), "") }.toList()
            if (matches.size != 1) return false
            val remainder = trimmed.replace(matches[0], "")
                .replace("<", "")
                .replace(">", "")
                .trim()
            return remainder.isEmpty()
        }

        fun firstHttpUrl(text: String?): String? {
            val trimmed = text?.trim().orEmpty()
            if (trimmed.isEmpty()) return null
            val match = URL_REGEX.find(trimmed) ?: return null
            return match.value.replace(Regex("""[),.;!?]+$"""), "")
        }

        private fun hostOf(value: String): String? = try {
            java.net.URI(value).host
        } catch (_: Exception) {
            null
        }
    }
}
