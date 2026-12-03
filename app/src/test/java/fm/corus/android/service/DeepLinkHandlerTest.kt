package fm.corus.android.service

import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class DeepLinkHandlerTest {
    @Test
    fun brandedSetlistLinkUsesTheGatedSetlistDestination() {
        val roomId = "setlistRoom123456789"
        val uri = fakeUri("https", "corus.fm", listOf("live", roomId))
        assertEquals(DeepLinkDestination.LiveRoom(roomId, sharedLink = true), DeepLinkHandler.parse(uri))
        whenever(uri.getQueryParameter("setlist")).thenReturn("1")
        whenever(uri.getQueryParameter("source")).thenReturn("share")
        assertEquals(DeepLinkDestination.LiveSetlist(roomId), DeepLinkHandler.parse(uri))
    }

    @Test
    fun followerNotificationPreservesTheHostForTheRoomPrompt() {
        val roomId = "RoomIdForRoomPrompt"
        val payload = mapOf("type" to "corus_live", "roomId" to roomId)
        assertEquals(
            DeepLinkDestination.LiveRoom(roomId, hostName = "isa"),
            DeepLinkHandler.parseNotificationData(payload + ("hostName" to "isa")),
        )
        assertEquals(DeepLinkDestination.LiveRoom(roomId), DeepLinkHandler.parseNotificationData(payload))
    }

    @Test
    fun djInviteNotificationPreservesRecipientAndVersion() {
        val roomId = "RoomIdForLiveInvite"
        val expiresAt = 1_794_850_000_000L
        val destination = DeepLinkHandler.parseNotificationData(mapOf(
            "type" to "corus_live_dj_invite",
            "roomId" to roomId,
            "recipientId" to "invited-user",
            "expiresAt" to expiresAt.toString(),
        ))
        assertEquals(
            DeepLinkDestination.LiveRoom(
                roomId, fromInvite = true, inviteRecipientId = "invited-user", inviteExpiresAt = expiresAt,
            ),
            destination,
        )
    }

    @Test
    fun djInviteNotificationRequiresRecipientAndVersion() {
        val payload = mapOf("type" to "corus_live_dj_invite", "roomId" to "RoomIdForLiveInvite")
        assertNull(DeepLinkHandler.parseNotificationData(payload))
        assertNull(DeepLinkHandler.parseNotificationData(payload + mapOf(
            "recipientId" to "invited-user", "expiresAt" to "invalid",
        )))
    }

    @Test
    fun `following activity opens the exact post without using the author profile`() {
        assertEquals(DeepLinkDestination.Post("post-42"), DeepLinkHandler.parseNotificationData(mapOf(
            "type" to "following_activity", "postId" to "post-42", "fromUserId" to "author-1",
        )))
        assertNull(DeepLinkHandler.parseNotificationData(mapOf("type" to "following_activity", "postId" to "")))
    }

    @Test
    fun `campaign notification opens following feed`() {
        val destination = DeepLinkHandler.parseNotificationData(
            mapOf(
                "type" to "updates_and_reminders",
                "campaignId" to "following_digest",
                "destinationType" to "following_feed",
            ),
        )
        assertEquals(DeepLinkDestination.FollowingFeed, destination)
    }

    // Android's Uri is a non-functional stub in local unit tests, so build a
    // mock exposing just the fields DeepLinkHandler.parse reads. Keeps this file
    // pure-JVM / CLI-runnable (no Robolectric) like the notification-data tests.
    private fun fakeUri(scheme: String, host: String, segments: List<String>): Uri = mock {
        on { this.scheme } doReturn scheme
        on { this.host } doReturn host
        on { this.pathSegments } doReturn segments
    }

    @Test
    fun `app_corus_fm settings club web url parses to Club`() {
        val uri = fakeUri("https", "app.corus.fm", listOf("settings", "club"))
        assertEquals(DeepLinkDestination.Club, DeepLinkHandler.parse(uri))
    }

    @Test
    fun `unrelated app_corus_fm path is not hijacked`() {
        val uri = fakeUri("https", "app.corus.fm", listOf("discover"))
        assertNull(DeepLinkHandler.parse(uri))
    }

    @Test
    fun `other settings path on app_corus_fm is not Club`() {
        val uri = fakeUri("https", "app.corus.fm", listOf("settings", "notifications"))
        assertNull(DeepLinkHandler.parse(uri))
    }

    @Test
    fun `corus scheme club parses to Club`() {
        val uri = fakeUri("corus", "club", emptyList())
        assertEquals(DeepLinkDestination.Club, DeepLinkHandler.parse(uri))
    }

    @Test
    fun `message notification reads otherUserId from fromUserId`() {
        val data = mapOf(
            "type" to "message",
            "threadId" to "dm_abc",
            "fromUserId" to "user_123",
        )
        val dest = DeepLinkHandler.parseNotificationData(data)
        assertEquals(DeepLinkDestination.Thread("dm_abc", "user_123"), dest)
    }

    @Test
    fun `message notification falls back to userId if fromUserId missing`() {
        val data = mapOf(
            "type" to "message",
            "threadId" to "dm_abc",
            "userId" to "user_456",
        )
        val dest = DeepLinkHandler.parseNotificationData(data)
        assertEquals(DeepLinkDestination.Thread("dm_abc", "user_456"), dest)
    }

    @Test
    fun `message notification with only threadId still resolves`() {
        val data = mapOf("type" to "message", "threadId" to "dm_abc")
        val dest = DeepLinkHandler.parseNotificationData(data)
        assertEquals(DeepLinkDestination.Thread("dm_abc", ""), dest)
    }

    @Test
    fun `message notification without threadId is null`() {
        val data = mapOf("type" to "message", "fromUserId" to "user_123")
        assertNull(DeepLinkHandler.parseNotificationData(data))
    }

    @Test
    fun `fallback parse uses fromUserId for thread otherUserId`() {
        val data = mapOf("threadId" to "dm_abc", "fromUserId" to "user_123")
        val dest = DeepLinkHandler.parseNotificationData(data)
        assertEquals(DeepLinkDestination.Thread("dm_abc", "user_123"), dest)
    }

    @Test
    fun `contact_joined notification routes to profile`() {
        val data = mapOf(
            "type" to "contact_joined",
            "fromUserId" to "user_123",
            "userId" to "user_123",
            "postId" to "",
            "commentId" to "",
        )
        val dest = DeepLinkHandler.parseNotificationData(data)
        assertEquals(DeepLinkDestination.Profile("user_123"), dest)
    }

    @Test
    fun `trending notification opens the post`() {
        val dest = DeepLinkHandler.parseNotificationData(
            mapOf("type" to "trending", "postId" to "post_123"),
        )
        assertEquals(DeepLinkDestination.Post("post_123"), dest)
    }

    @Test
    fun `single person map follow join notification opens the profile`() {
        val base = mapOf("type" to "map_follow_join", "cityId" to "brooklyn-us")
        for (payload in listOf(mapOf("userIds" to "[\"user_123\"]"), mapOf("userId" to "user_123"))) {
            assertEquals(
                DeepLinkDestination.Profile("user_123"),
                DeepLinkHandler.parseNotificationData(base + payload),
            )
        }
    }

    @Test
    fun `map follow join notification preserves city and profile targets`() {
        val dest = DeepLinkHandler.parseNotificationData(
            mapOf(
                "type" to "map_follow_join",
                "cityId" to "brooklyn-us",
                "userIds" to "[\"user_123\",\"user_456\"]",
            ),
        )
        assertEquals(
            DeepLinkDestination.Map("brooklyn-us", listOf("user_123", "user_456")),
            dest,
        )
    }

    @Test
    fun `campaign notification opens hashtag`() {
        val dest = DeepLinkHandler.parseNotificationData(
            mapOf(
                "type" to "updates_and_reminders",
                "campaignId" to "jazz-tuesday-2026-09-29",
                "destinationType" to "hashtag",
                "destinationKey" to "jazztuesday",
            ),
        )
        assertEquals(DeepLinkDestination.Hashtag("jazztuesday"), dest)
    }

    @Test
    fun `campaign notification opens artist from public slug`() {
        val dest = DeepLinkHandler.parseNotificationData(
            mapOf(
                "type" to "updates_and_reminders",
                "destinationType" to "entity",
                "entityType" to "artist",
                "destinationKey" to "radiohead",
            ),
        )
        assertEquals(DeepLinkDestination.Entity(EntitySegment.ARTIST, "radiohead"), dest)
    }

    @Test
    fun `malformed campaign destination safely falls back to app home`() {
        val dest = DeepLinkHandler.parseNotificationData(
            mapOf(
                "type" to "updates_and_reminders",
                "destinationType" to "entity",
                "entityType" to "website",
                "destinationKey" to "https://example.com",
            ),
        )
        assertNull(dest)
    }

    @Test
    fun `fallback ignores empty postId and uses fromUserId`() {
        val data = mapOf(
            "postId" to "",
            "commentId" to "",
            "fromUserId" to "user_999",
            "userId" to "user_999",
        )
        val dest = DeepLinkHandler.parseNotificationData(data)
        assertEquals(DeepLinkDestination.Profile("user_999"), dest)
    }
}
