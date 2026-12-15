package fm.corus.android.data.model

import java.util.Date

internal fun firstAnnouncedConcertId(eventId: String?, eventIds: List<String>, destinationId: String?): String? =
    listOf(eventId, eventIds.firstOrNull(), destinationId).firstOrNull { !it.isNullOrBlank() }

data class TasteMatchDiscoveryItem(
    val kind: String,
    val name: String,
)

data class CymbalNotification(
    val id: String,
    val type: NotificationType,
    val fromUser: CymbalUser,
    val postId: String? = null,
    val eventId: String? = null,
    val concertTitle: String? = null,
    val creatorName: String? = null,
    val creatorImageURL: String? = null,
    val creatorKind: String? = null,
    val destinationType: String? = null,
    val destinationId: String? = null,
    val releaseTitle: String? = null,
    val cityName: String? = null,
    val eventIds: List<String> = emptyList(),
    val scheduledActivity: Map<String, Any?>? = null,
    val postAlbumArtURL: String? = null,
    val commentText: String? = null,
    val commentId: String? = null,
    val bodyText: String? = null,
    val subtype: String? = null,
    val timestamp: Date = Date(),
    val isRead: Boolean = false,
    /** Unique-listener count for PLAY_MILESTONE rows (null otherwise). */
    val playCount: Int? = null,
    /** Overlap counts on taste_match rows — used to localize milestone copy. */
    val sharedSongs: Int? = null,
    val sharedFilms: Int? = null,
    val sharedArtists: Int? = null,
    val discoveryItems: List<TasteMatchDiscoveryItem>? = null,
    val giftType: String? = null,
    val giftNote: String? = null,
    val postTitle: String? = null,
    val giftId: String? = null,
    val giftThankedAt: Date? = null,
) {
    val announcedConcertId: String?
        get() = firstAnnouncedConcertId(eventId, eventIds, destinationId)

    val canThankGift: Boolean
        get() = type == NotificationType.GIFT && !giftId.isNullOrBlank() &&
            !postId.isNullOrBlank() && giftThankedAt == null

    val supportsCommentActions: Boolean
        get() = commentId != null && postId != null && type.supportsCommentActions

    val message: String
        get() = when (type) {
            // UI surfaces rebuild Gift copy from localized resources. This is
            // only an English context-free fallback for legacy callers.
            NotificationType.GIFT -> "sent you ${GiftDefinition.from(giftType).sentPhrase}"
            NotificationType.GIFT_THANKS -> "thanked you for your gift."
            NotificationType.LIKE -> "liked your corus."
            NotificationType.COMMENT -> if (commentText != null) "commented: $commentText" else "commented on your corus."
            NotificationType.COMMENT_LIKE -> "liked your comment."
            NotificationType.MENTION -> if (commentText != null) "mentioned you: $commentText" else "mentioned you in a comment."
            NotificationType.TAG -> "tagged you in a corus."
            NotificationType.SAVE -> "saved your corus."
            NotificationType.FOLLOW -> "started following you."
            NotificationType.NEW_POST -> "posted a new corus."
            NotificationType.REPOST -> "reposted your corus."
            NotificationType.REPLY -> if (commentText != null) "replied to your comment: $commentText" else "replied to your comment."
            NotificationType.CONTACT_JOINED -> if (subtype == "referral") "joined Corus with your invite!" else "joined Corus!"
            NotificationType.TASTE_MATCH -> bodyText ?: "is a new taste match."
            // Anonymous — paired with a "Someone" display name in the row.
            NotificationType.FAVORITE -> "added you to their favorites."
            // Anonymous aggregate — the row prepends "{playCount} people".
            NotificationType.PLAY_MILESTONE -> "played your corus."
            NotificationType.TRENDING -> "Your corus is trending."
            NotificationType.NEW_RELEASE, NotificationType.CONCERT_ANNOUNCEMENT -> bodyText.orEmpty()
            NotificationType.SCHEDULED -> scheduledActivity?.get("title") as? String ?: ""
            NotificationType.CONCERT_GOING -> bodyText ?: "is also going to ${concertTitle ?: "this concert"}."
        }

    companion object {
        @Suppress("UNCHECKED_CAST")
        fun fromMap(id: String, data: Map<String, Any?>): CymbalNotification {
            val fromUserData = data["fromUser"] as? Map<String, Any?> ?: emptyMap()
            val fromUserId = fromUserData["id"] as? String ?: data["fromUserId"] as? String ?: ""
            val fromUser = CymbalUser.fromMap(fromUserId, fromUserData)

            // Direct Firestore listener path returns createdAt as a Timestamp object;
            // the cloud function path serializes it to millis (Number). Handle both.
            val createdAt = data["createdAt"] ?: data["timestamp"]
            val timestamp = when (createdAt) {
                is com.google.firebase.Timestamp -> Date(createdAt.toDate().time)
                is Number -> Date(createdAt.toLong())
                else -> Date()
            }

            return CymbalNotification(
                id = id,
                type = NotificationType.from(data["type"] as? String),
                fromUser = fromUser,
                postId = data["postId"] as? String,
                eventId = data["eventId"] as? String,
                concertTitle = data["concertTitle"] as? String,
                creatorName = data["creatorName"] as? String,
                creatorImageURL = data["creatorImageURL"] as? String,
                creatorKind = data["creatorKind"] as? String,
                destinationType = data["destinationType"] as? String,
                destinationId = data["destinationId"] as? String,
                releaseTitle = data["releaseTitle"] as? String,
                cityName = data["cityName"] as? String,
                eventIds = (data["eventIds"] as? List<*>)?.filterIsInstance<String>() ?: emptyList(),
                scheduledActivity = data["scheduledActivity"] as? Map<String, Any?>,
                postAlbumArtURL = data["postAlbumArtURL"] as? String,
                commentText = data["commentText"] as? String,
                commentId = data["commentId"] as? String,
                bodyText = data["bodyText"] as? String,
                subtype = data["subtype"] as? String,
                timestamp = timestamp,
                isRead = data["isRead"] as? Boolean ?: false,
                playCount = (data["playCount"] as? Number)?.toInt(),
                sharedSongs = (data["sharedSongs"] as? Number)?.toInt(),
                sharedFilms = (data["sharedFilms"] as? Number)?.toInt(),
                sharedArtists = (data["sharedArtists"] as? Number)?.toInt(),
                discoveryItems = parseDiscoveryItems(data["discoveryItems"]),
                giftType = data["giftType"] as? String,
                giftNote = data["giftNote"] as? String,
                postTitle = data["postTitle"] as? String,
                giftId = resolveGiftId(id, data),
                giftThankedAt = when (val value = data["thankedAt"]) {
                    is com.google.firebase.Timestamp -> value.toDate()
                    is Number -> Date(value.toLong())
                    else -> null
                },
            )
        }

        private fun resolveGiftId(id: String, data: Map<String, Any?>): String? {
            (data["giftId"] as? String)?.takeIf { it.isNotBlank() }?.let { return it }
            if (data["type"] != "gift") return null
            val postId = (data["postId"] as? String)?.takeIf { it.isNotBlank() } ?: return null
            val suffix = "_$postId"
            if (!id.startsWith("gift_") || !id.endsWith(suffix)) return null
            return id.removePrefix("gift_").removeSuffix(suffix).takeIf { it.isNotBlank() }
        }

        private fun parseDiscoveryItems(raw: Any?): List<TasteMatchDiscoveryItem>? {
            val arr = raw as? List<*> ?: return null
            val items = arr.mapNotNull { entry ->
                val map = entry as? Map<*, *> ?: return@mapNotNull null
                val name = map["name"] as? String ?: return@mapNotNull null
                if (name.isEmpty()) return@mapNotNull null
                TasteMatchDiscoveryItem(kind = map["kind"] as? String ?: "artist", name = name)
            }
            return items.ifEmpty { null }
        }
    }
}
