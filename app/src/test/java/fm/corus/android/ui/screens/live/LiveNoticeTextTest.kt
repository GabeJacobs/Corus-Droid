package fm.corus.android.ui.screens.live

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

class LiveNoticeTextTest {
    @Test fun everyGroupedUsernameHasTheSameBoldWeight() {
        val cases = listOf(
            "@cassie and @universalmystery liked this song" to listOf("@cassie", "@universalmystery"),
            "@cassie, @user.name, and @third_user liked this song" to listOf("@cassie", "@user.name", "@third_user"),
            "@cassie and 2 others liked this song" to listOf("@cassie"),
            "@cassie curtiu esta música" to listOf("@cassie"),
            "Song liked" to emptyList(),
        )
        for ((notice, names) in cases) {
            val text = liveNoticeText(notice, "@cassie", true)
            assertEquals(notice, text.text)
            assertEquals(names, text.spanStyles.map { notice.substring(it.start, it.end) })
            text.spanStyles.forEach { assertEquals(FontWeight.ExtraBold, it.item.fontWeight) }
        }
    }
    @Test fun otherStatusNoticesStillStyleOnlyTheirAuthor() {
        val text = liveNoticeText("@cassie joined @somewhere", "@cassie", false)
        assertEquals(listOf("@cassie"), text.spanStyles.map { text.text.substring(it.start, it.end) })
    }
}
