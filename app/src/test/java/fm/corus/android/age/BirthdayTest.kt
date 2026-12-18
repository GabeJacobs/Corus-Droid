package fm.corus.android.age

import androidx.compose.ui.text.AnnotatedString
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class BirthdayTest {
    private val today = LocalDate.of(2026,12,16)
    @Test fun exactCutoff() {
        assertEquals(BirthdayResult.Eligible, checkBirthday(2013,12,16,today))
        assertEquals(BirthdayResult.Underage, checkBirthday(2013,12,17,today))
        assertEquals(BirthdayResult.Eligible, checkBirthday(2000,2,29,today))
    }
    @Test fun invalidDates() {
        assertEquals(BirthdayResult.Invalid, checkBirthday(2013,2,29,today))
        assertEquals(BirthdayResult.Invalid, checkBirthday(2026,12,17,today))
        assertEquals(BirthdayResult.Invalid, checkBirthday(0,1,1,today))
    }
    @Test fun localizedOrderUsesTheSameCutoff() {
        for ((order, hint, date) in listOf(
            Triple("Mdy", "MM/DD/YYYY", "12162013"),
            Triple("dMy", "DD/MM/YYYY", "16122013"),
            Triple("yMd", "YYYY/MM/DD", "20131216"),
        )) {
            val format = BirthdayFormat(order.toList())
            assertEquals(hint, format.hint)
            assertEquals(BirthdayResult.Eligible, format.check(date, today))
            assertEquals(BirthdayResult.Invalid, format.check(date.dropLast(1), today))
        }
    }

    @Test fun cursorFollowsEachSlashWhenTypingAndBackspacing() {
        for (order in listOf("Mdy", "dMy", "yMd")) {
            val format = BirthdayFormat(order.toList())
            val digits = "02641998"
            for (length in (0..8) + (7 downTo 0)) {
                val result = format.filter(AnnotatedString(digits.take(length)))
                val shown = result.text.text
                val offsets = result.offsetMapping
                assertEquals(shown.length, offsets.originalToTransformed(length))
                for (i in 0..length) {
                    val cursor = offsets.originalToTransformed(i)
                    assertEquals(i, offsets.transformedToOriginal(cursor))
                    if (cursor > 0 && shown[cursor - 1] == '/') {
                        assertEquals(i, offsets.transformedToOriginal(cursor - 1))
                    }
                }
            }
        }
        val us = BirthdayFormat("Mdy".toList())
        assertEquals("02/", us.filter(AnnotatedString("02")).text.text)
        assertEquals("02/64/", us.filter(AnnotatedString("0264")).text.text)
    }
}
