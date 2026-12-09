package fm.corus.android.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageLinkPreviewTest {
    @Test
    fun `parse requires a url`() {
        assertNull(MessageLinkPreview.parse(mapOf("title" to "Nope")))
        val card = MessageLinkPreview.parse(
            mapOf(
                "url" to "https://variety.com/story",
                "title" to "South Park",
                "domain" to "www.variety.com",
                "isVideo" to true,
                "kind" to "link",
            )
        )
        assertEquals("South Park", card?.title)
        assertEquals("variety.com", card?.displayDomain)
        assertTrue(card?.isVideo == true)
    }

    @Test
    fun `url-only detection hides the raw string`() {
        val url = "https://www.instagram.com/reel/abc"
        assertTrue(MessageLinkPreview.isUrlOnly(url, url))
        assertTrue(MessageLinkPreview.isUrlOnly("  $url  ", url))
        assertFalse(MessageLinkPreview.isUrlOnly("watch $url", url))
    }

    @Test
    fun `url-only sending hides the raw string before unfurl`() {
        val url = "https://www.nytimes.com/story"
        val sending = fm.corus.android.data.model.CymbalMessage(
            id = "m1",
            threadId = "t1",
            fromUserId = "u1",
            text = url,
            type = fm.corus.android.data.model.MessageType.TEXT,
            createdAt = java.util.Date(),
            sendStatus = fm.corus.android.data.model.MessageSendStatus.SENDING,
        )
        assertTrue(sending.showsHeroLinkPreview)
        assertNull(sending.displayText)
        val sent = sending.copy(sendStatus = fm.corus.android.data.model.MessageSendStatus.SENT)
        assertFalse(sent.showsHeroLinkPreview)
        assertTrue(sent.copy(linkPreviewPending = true).showsHeroLinkPreview)
    }

    @Test
    fun `decodes the setlist collage and attribution without dropping legacy links`() {
        val roomId = "setlistRoom123456789"
        val branded = liveSetlistShareUrl(roomId)
        val legacy = branded.replace("corus.fm", "app.corus.fm")
        val covers = (1..5).map { "https://example.org/cover-$it.jpg" }
        val preview = MessageLinkPreview.parse(mapOf(
            "url" to branded, "setlistCreator" to "creator", "setlistEndedAt" to 1796310000000L,
            "setlistArtworkURLs" to covers,
        ))
        assertEquals(roomId, liveSetlistRoomId(branded))
        assertEquals(roomId, liveSetlistRoomId(legacy))
        assertEquals(covers.take(4), preview?.setlistArtworkURLs)
        assertEquals("creator", preview?.setlistCreator)
        assertEquals(1796310000000L, preview?.setlistEndedAt)
    }

    @Test
    fun `inbox recognizes new and legacy setlists with or without a caption`() {
        val url = liveSetlistShareUrl("setlistRoom123456789")
        val legacy = url.replace("corus.fm", "app.corus.fm")
        val text = CymbalThread(id = "thread", lastMessageText = url)
        assertTrue(text.lastMessageIsSetlistShare)
        assertTrue(text.copy(lastMessageText = "Listen to this set\n$legacy").lastMessageIsSetlistShare)
        assertFalse(text.copy(lastMessageText = "Listen to this set").lastMessageIsSetlistShare)
        assertFalse(text.copy(lastMessageText = url.substringBefore("?")).lastMessageIsSetlistShare)
        assertFalse(text.copy(lastMessageType = MessageType.IMAGE).lastMessageIsSetlistShare)
    }

    @Test
    fun `room cards replace only the trailing invite link`() {
        val url = "https://corus.fm/live/A7sQ2nL9"
        val note = "Come listen\nhttps://example.org/song"
        val text = "$note\n$url"
        val message = CymbalMessage(
            id = "message",
            threadId = "thread",
            fromUserId = "sender",
            text = text,
            type = MessageType.TEXT,
            linkPreview = MessageLinkPreview(url = url, kind = "liveRoom"),
        )

        assertTrue(message.showsHeroLinkPreview)
        assertEquals(note, message.displayText)
        assertEquals(url, message.linkPreview?.openUrl)

        val noPreview = message.copy(linkPreview = null)
        assertTrue(noPreview.showsHeroLinkPreview)
        assertEquals(note, noPreview.displayText)

        val edited = message.copy(text = "https://corus.fm/live/Another1")
        assertTrue(edited.showsHeroLinkPreview)
        assertNull(edited.displayText)

        val linkOnly = message.copy(text = url)
        assertTrue(linkOnly.showsHeroLinkPreview)
        assertNull(linkOnly.displayText)
    }

    @Test
    fun `setlist cards retain the caption and identify the native destination`() {
        val roomId = "setlistRoom123456789"
        val url = liveSetlistShareUrl(roomId)
        val text = "Try this set\n$url"
        val message = CymbalMessage(
            id = "message",
            threadId = "thread",
            fromUserId = "sender",
            text = text,
            type = MessageType.TEXT,
            linkPreview = MessageLinkPreview(url = url, kind = "liveSetlist"),
        )
        assertTrue(message.showsHeroLinkPreview)
        assertEquals("Try this set", message.displayText)
        assertEquals(roomId, message.sharedSetlistRoomId)
        assertEquals(text, message.copy(linkPreview = null).displayText)
    }
}
