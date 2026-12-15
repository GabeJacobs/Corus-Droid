package fm.corus.android.ui.screens.live

import fm.corus.android.R
import java.time.*
import org.junit.Assert.*
import org.junit.Test

class ShowClockTest {
    private val now = ZonedDateTime.of(2026,12,15,15,44,0,0,ZoneId.of("America/St_Vincent"))

    @Test fun atlanticTimeAndDeviceZones() {
        assertEquals(now.withHour(17).withMinute(0), defaultShowDate(now))
        assertEquals(R.string.show_future_time, showTimeError(now.withHour(3).withMinute(0),now,null))
        val start = now.withHour(16).withMinute(0)
        assertNull(showTimeError(start,now,null))
        assertEquals(Instant.parse("2026-12-15T20:00:00Z"), start.toInstant())
        assertEquals(15, start.withZoneSameInstant(ZoneId.of("America/New_York")).hour)
        assertEquals(LocalTime.of(1,45), start.withZoneSameInstant(ZoneId.of("Asia/Kathmandu")).toLocalTime())
        assertEquals(R.string.show_future_time, showTimeError(start,start,null))
        assertNull(showTimeError(now.plusMonths(2),now,null))
        assertEquals(R.string.show_within_two_months, showTimeError(now.plusMonths(2).plusMinutes(1),now,null))
        val edit = mapOf("startsAt" to start.toInstant().toEpochMilli(), "canStart" to true)
        assertNull(showTimeError(start,start.plusMinutes(30),edit))
        assertNotNull(showTimeError(start,start.plusMinutes(31),edit))
        assertNotNull(showTimeError(start.minusMinutes(1),start,edit))
    }

    @Test fun everyZoneRoundsForwardAcrossOffsetTransitionsAndMidnight() {
        for (name in ZoneId.getAvailableZoneIds()) {
            val zone = ZoneId.of(name)
            fun checkTime(time: ZonedDateTime) {
                val start = defaultShowDate(time)
                assertTrue(name, start.minute % 30 == 0 && start.second == 0 && start.nano == 0)
                val lead = Duration.between(time, start)
                assertTrue(name, lead >= Duration.ofHours(1) && lead < Duration.ofMinutes(90))
                assertNull(name, showTimeError(start,time,null))
                assertNotNull(name, showTimeError(start,start,null))
            }
            checkTime(now.withZoneSameInstant(zone))
            checkTime(now.toLocalDate().atTime(23,44,59).atZone(zone))
            checkTime(now.toLocalDate().atTime(12,30).atZone(zone))
            var next = zone.rules.nextTransition(Instant.parse("2026-01-01T00:00:00Z"))
            while (next != null && next.instant < Instant.parse("2027-01-01T00:00:00Z")) {
                for (minutes in listOf(61L,60L,59L,0L)) checkTime(next.instant.atZone(zone).minusMinutes(minutes))
                next = zone.rules.nextTransition(next.instant)
            }
        }
    }
}
