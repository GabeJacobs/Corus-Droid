package fm.corus.android.ui.screens.notifications

import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Test

class ScheduledActivityTest {
    @Test fun groupedRsvpKeepsNamesAndTitlesLiteral() {
        val result = buildAnnotatedString {
            appendScheduledActivity("{actor} and 2 others RSVP’d to {title}.", "Ada", "{actor} Live")
        }
        assertEquals("Ada and 2 others RSVP’d to {actor} Live.", result.text)
        assertEquals(listOf(FontWeight.Bold, FontWeight.SemiBold), result.spanStyles.map { it.item.fontWeight })
    }

    @Test fun translatedOrderKeepsDistinctStylesForIdenticalText() {
        val result = buildAnnotatedString { appendScheduledActivity("{title} by {actor}", "A", "A") }
        assertEquals("A by A", result.text)
        assertEquals(listOf(FontWeight.SemiBold, FontWeight.Bold), result.spanStyles.map { it.item.fontWeight })
    }

    @Test fun missedShowOnlyHasTitle() {
        val result = buildAnnotatedString { appendScheduledActivity("You missed {title}.", "Ada", "Jazz") }
        assertEquals("You missed Jazz.", result.text)
    }
}
