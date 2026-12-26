package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.phone.MorningTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class MorningTimeTest {
    private fun at(s: String, zone: String = "Asia/Kolkata"): ZonedDateTime = LocalDateTime.parse(s).atZone(ZoneId.of(zone))
    private fun ms(z: ZonedDateTime) = z.toInstant().toEpochMilli()
    private val half8 = 7 * 60 + 30

    @Test fun theNextOne() {
        assertEquals(at("2026-12-27T07:30:00"), MorningTime.next(at("2026-12-26T23:50:00"), half8))
        assertEquals(at("2026-12-27T07:30:00"), MorningTime.next(at("2026-12-27T07:29:59"), half8))
        assertEquals("not twice", at("2026-12-28T07:30:00"), MorningTime.next(at("2026-12-27T07:30:00"), half8))
        // the clock on the wall counts, also when it was moved in the night
        assertEquals(at("2027-03-28T07:30:00", "Europe/Berlin"), MorningTime.next(at("2027-03-27T08:00:00", "Europe/Berlin"), half8))
    }

    @Test fun eachMorningOnce() {
        val yesterday = ms(at("2026-12-26T07:30:00")); val today = ms(at("2026-12-27T07:30:00"))
        assertFalse(MorningTime.owed(at("2026-12-27T07:29:00"), half8, yesterday))
        assertTrue(MorningTime.owed(at("2026-12-27T07:30:00"), half8, yesterday)); assertFalse(MorningTime.owed(at("2026-12-27T07:41:00"), half8, today))
        // the phone was off, or held it back
        assertTrue(MorningTime.owed(at("2026-12-27T09:00:00"), half8, yesterday)); assertFalse("no morning any more", MorningTime.owed(at("2026-12-27T14:00:00"), half8, yesterday))
        // switched on at 8:00, or moved to 7:50 after that day's brief
        assertFalse(MorningTime.owed(at("2026-12-27T08:05:00"), half8, ms(at("2026-12-27T08:00:00")))); assertTrue(MorningTime.owed(at("2026-12-27T07:50:00"), 7 * 60 + 50, today))
    }
}
