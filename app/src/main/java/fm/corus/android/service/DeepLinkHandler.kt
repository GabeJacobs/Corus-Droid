package fm.corus.android.service

import fm.corus.android.BuildConfig
import android.content.Intent
import android.net.Uri
import fm.corus.android.data.model.firstAnnouncedConcertId
import kotlinx.serialization.json.Json

sealed class DeepLinkDestination {
    data object FollowingFeed : DeepLinkDestination()
    data class Profile(val userId: String) : DeepLinkDestination()
    data class ProfileByUsername(val username: String) : DeepLinkDestination()
    data class Post(val postId: String) : DeepLinkDestination()
    data class PostComment(val postId: String, val commentId: String) : DeepLinkDestination()
    data class Thread(val threadId: String, val otherUserId: String = "") : DeepLinkDestination()
    data class Hashtag(val tag: String) : DeepLinkDestination()
    data class LiveRoom(
        val roomId: String,
        val fromInvite: Boolean = false,
        val sharedLink: Boolean = false,
        val inviteRecipientId: String? = null,
        val inviteExpiresAt: Long? = null,
        val hostName: String? = null,
    ) : DeepLinkDestination()
    data class Show(val token: String, val pushType:String?=null, val notificationId:String?=null) : DeepLinkDestination()
    data class LiveSetlist(val roomId: String) : DeepLinkDestination()
    data object Club : DeepLinkDestination()
    data class Map(val cityId: String?, val userIds: List<String>) : DeepLinkDestination()
    data class Concert(val eventId: String) : DeepLinkDestination()

    /**
     * A catalog page named by a public URL. [key] is exactly what the path
     * carried — an id or a clean-URL slug — because only the server can tell a
     * slug what it names, and reading it here would be a second slug map.
     */
    data class Entity(val segment: EntitySegment, val key: String) : DeepLinkDestination()

    fun analyticsType(): String = when (this) {
        is Show -> "corus_scheduled_show"
        is LiveSetlist -> "live_setlist"
        is FollowingFeed -> "following_feed"
        is Profile -> "profile"
        is ProfileByUsername -> "profile"
        is Post -> "post"
        is PostComment -> "post_comment"
        is Thread -> "thread"
        is Hashtag -> "hashtag"
        is Club -> "club"
        is LiveRoom -> if (fromInvite) "corus_live_dj_invite" else "corus_live"
        is Entity -> segment.segment
        is Map -> "map_follow_join"
        is Concert -> "concert"
    }
}

object DeepLinkHandler {
    fun parse(intent: Intent?): DeepLinkDestination? {
        val uri = intent?.data ?: return null
        return parse(uri)
    }

    fun parse(uri: Uri): DeepLinkDestination? {
        return when (uri.scheme) {
            BuildConfig.CORUS_URL_SCHEME -> parseCorusScheme(uri)
            "https" -> when (uri.host) {
                // corus.fm hosts the public pages, and every one of them has a
                // screen in the app.
                "corus.fm" -> parsePublicUrl(uri)
                // app.corus.fm IS the web app. The Club paywall is the one path
                // worth taking over, because the app is where the purchase can
                // actually happen; everything else there must stay in the browser
                // rather than be answered by a second copy of the same screen.
                "app.corus.fm" -> if (uri.pathSegments == listOf("settings", "club")) {
                    DeepLinkDestination.Club
                } else {
                    null
                }
                else -> null
            }
            else -> null
        }
    }

    private fun parseCorusScheme(uri: Uri): DeepLinkDestination? {
        return when (uri.host) {
            "profile" -> uri.pathSegments.firstOrNull()?.let { DeepLinkDestination.Profile(it) }
            "post" -> uri.pathSegments.firstOrNull()?.let { DeepLinkDestination.Post(it) }
            "thread" -> uri.pathSegments.firstOrNull()?.let { DeepLinkDestination.Thread(it) }
            "hashtag" -> uri.pathSegments.firstOrNull()?.let { DeepLinkDestination.Hashtag(it) }
            "club" -> DeepLinkDestination.Club
            "shows" -> showDestination(uri.pathSegments.singleOrNull()) ?: DeepLinkDestination.Show("")
            "live" -> liveDestination(uri.pathSegments.singleOrNull(), sharedLink = true)
            "concert" -> uri.pathSegments.lastOrNull()?.takeIf { it.isNotBlank() }?.let(DeepLinkDestination::Concert)
            else -> entityDestination(uri.host, uri.pathSegments.firstOrNull())
        }
    }

    private fun entityDestination(segment: String?, key: String?): DeepLinkDestination? {
        val entitySegment = segment?.let { EntitySegment.from(it) } ?: return null
        if (key.isNullOrEmpty()) return null
        return DeepLinkDestination.Entity(entitySegment, key)
    }

    private fun parsePublicUrl(uri: Uri): DeepLinkDestination? {
        val segments = uri.pathSegments
        if (segments.isEmpty()) return null
        return when (segments[0]) {
            "post" -> segments.getOrNull(1)?.let { DeepLinkDestination.Post(it) }
            "shows" -> showDestination(segments.getOrNull(1)?.takeIf { segments.size == 2 }) ?: DeepLinkDestination.Show("")
            "live" -> {
                val room = liveDestination(segments.getOrNull(1)?.takeIf { segments.size == 2 }, sharedLink = true)
                if (room != null && uri.getQueryParameter("setlist") == "1" && uri.getQueryParameter("source") == "share") {
                    DeepLinkDestination.LiveSetlist(room.roomId)
                } else room
            }
            "u" -> segments.getOrNull(1)?.let { DeepLinkDestination.ProfileByUsername(it) }
            "concert" -> segments.lastOrNull()?.takeIf { it.isNotBlank() }?.let(DeepLinkDestination::Concert)
            else -> entityDestination(segments[0], segments.getOrNull(1))
        }
    }

    private fun showDestination(token: String?) = token?.takeIf {
        it.matches(Regex("[a-zA-Z0-9]{8}|[a-zA-Z0-9_-]{16,80}"))
    }?.let { DeepLinkDestination.Show(it) }

    private fun liveDestination(roomId: String?, fromInvite: Boolean = false, sharedLink: Boolean = false) =
        roomId?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{16,80}")) }
            ?.let { DeepLinkDestination.LiveRoom(it, fromInvite, sharedLink) }

    // Platform-independent parser: Android's org.json is a stub in JVM tests.
    // Also reject malformed arrays rather than navigating with invented ids.
    private fun notificationIds(encoded: String?): List<String> = runCatching {
        Json.decodeFromString<List<String>>(encoded ?: "[]").filter { it.isNotBlank() }.distinct()
    }.getOrDefault(emptyList())

    /**
     * Parse push notification data payload into a navigation destination.
     * Matches the notification types used by iOS DeepLinkManager.
     */
    fun parseNotificationData(data: Map<String, String>): DeepLinkDestination? {
        val type = data["type"] ?: return fallbackParse(data)
        return when (type) {
            "corus_scheduled_show" -> showDestination(data["showId"])?.takeIf {it.token.length>=16}?.let { show ->
                val kind=data["pushType"] ?: if(data["roomId"]!=null)"live" else "legacy"
                val allowed=setOf("announcement","dj_invite","dj_accepted","dj_declined","rsvp","reminder",
                    "host_30","host_5","host_due","rescheduled","cancelled","missed","live")
                show.copy(pushType=kind.takeIf { it in allowed } ?: "legacy",
                    notificationId=data["notificationId"]?.takeIf { id ->
                        runCatching {java.util.UUID.fromString(id).toString().equals(id,true)}.getOrDefault(false)
                    })
            }
            "corus_live" -> liveDestination(data["roomId"])?.copy(
                hostName = data["hostName"]?.trim()?.takeIf { it.isNotEmpty() },
            )
            "corus_live_dj_invite" -> {
                val recipientId = data["recipientId"]?.takeIf { it.isNotBlank() } ?: return null
                val expiresAt = data["expiresAt"]?.toLongOrNull()?.takeIf { it > 0 } ?: return null
                liveDestination(data["roomId"], fromInvite = true)?.copy(
                    inviteRecipientId = recipientId,
                    inviteExpiresAt = expiresAt,
                )
            }
            "updates_and_reminders" -> parseCampaignDestination(data)
            "new_release" -> entityDestination(data["destinationType"], data["destinationId"])
            "concert_announcement" -> firstAnnouncedConcertId(
                data["eventId"], notificationIds(data["eventIds"]), data["destinationId"],
            )?.let(DeepLinkDestination::Concert)
            "concert_going" -> data["eventId"]?.takeIf { it.isNotBlank() }?.let(DeepLinkDestination::Concert)
            "map_follow_join" -> {
                val cityId = data["cityId"]?.takeIf { it.isNotEmpty() }
                val ids = notificationIds(data["userIds"]).ifEmpty {
                    listOfNotNull(data["userId"]?.takeIf { it.isNotEmpty() })
                }
                ids.singleOrNull()?.takeIf { it.isNotBlank() }?.let(DeepLinkDestination::Profile)
                    ?: DeepLinkDestination.Map(cityId, ids)
            }
            "follow", "contact_joined" -> {
                val userId = data["fromUserId"].orEmpty().ifEmpty { data["userId"].orEmpty() }
                if (userId.isNotEmpty()) DeepLinkDestination.Profile(userId) else null
            }
            "message" -> data["threadId"]?.let {
                DeepLinkDestination.Thread(it, data["fromUserId"] ?: data["userId"] ?: "")
            }
            "comment", "reply", "mention", "comment_like" -> {
                val postId = data["postId"] ?: return fallbackParse(data)
                val commentId = data["commentId"]
                if (commentId != null) DeepLinkDestination.PostComment(postId, commentId)
                else DeepLinkDestination.Post(postId)
            }
            "like", "save", "new_post", "trending", "play_milestone", "gift", "gift_thanks", "following_activity" -> data["postId"]?.takeIf { it.isNotEmpty() }?.let { DeepLinkDestination.Post(it) }
            "taste_match" -> {
                val subtype = data["subtype"]
                val postId = data["postId"]
                val userId = data["fromUserId"] ?: data["userId"]
                if ((subtype == "activity_song" || subtype == "activity_film") && !postId.isNullOrEmpty()) {
                    DeepLinkDestination.Post(postId)
                } else if (!userId.isNullOrEmpty()) {
                    DeepLinkDestination.Profile(userId)
                } else {
                    null
                }
            }
            else -> fallbackParse(data)
        }
    }

    /**
     * Direct campaigns use a typed allowlist instead of an arbitrary URL.
     * Returning null is the safe app-home fallback: the notification tap still
     * launches Corus, but malformed or future targets cannot misroute users.
     */
    private fun parseCampaignDestination(data: Map<String, String>): DeepLinkDestination? {
        val destinationType = data["destinationType"]?.trim()?.lowercase().orEmpty()
        val key = data["destinationKey"]?.trim().orEmpty()
        return when (destinationType) {
            "home" -> null
            "following_feed" -> DeepLinkDestination.FollowingFeed
            "hashtag" -> key.trimStart('#').lowercase()
                .takeIf { it.isNotEmpty() && it.none(Char::isWhitespace) }
                ?.let(DeepLinkDestination::Hashtag)
            "entity" -> {
                val segment = data["entityType"]?.lowercase()?.let(EntitySegment::from)
                if (segment != null && key.isNotEmpty()) DeepLinkDestination.Entity(segment, key) else null
            }
            "post" -> key.takeIf(String::isNotEmpty)?.let(DeepLinkDestination::Post)
            "profile" -> key.takeIf(String::isNotEmpty)?.let(DeepLinkDestination::Profile)
            "profile_username" -> key.lowercase().takeIf(String::isNotEmpty)
                ?.let(DeepLinkDestination::ProfileByUsername)
            "map" -> DeepLinkDestination.Map(key.takeIf(String::isNotEmpty), emptyList())
            "club" -> DeepLinkDestination.Club
            else -> null
        }
    }

    private fun fallbackParse(data: Map<String, String>): DeepLinkDestination? {
        data["threadId"]?.takeIf { it.isNotEmpty() }?.let {
            return DeepLinkDestination.Thread(
                it,
                data["fromUserId"]?.takeIf { v -> v.isNotEmpty() }
                    ?: data["userId"]?.takeIf { v -> v.isNotEmpty() }
                    ?: "",
            )
        }
        data["postId"]?.takeIf { it.isNotEmpty() }?.let { return DeepLinkDestination.Post(it) }
        data["fromUserId"]?.takeIf { it.isNotEmpty() }?.let { return DeepLinkDestination.Profile(it) }
        data["userId"]?.takeIf { it.isNotEmpty() }?.let { return DeepLinkDestination.Profile(it) }
        return null
    }
}
