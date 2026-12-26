package com.bspblueprint.aihelper.phone

import java.time.ZonedDateTime

/** When the morning brief is due. Free of Android. */
object MorningTime {
    /** It still comes that much later, after the phone was off or held it back. Later than that it isn't the morning's any more. */
    private const val LATE_HOURS = 4L

    private fun on(day: ZonedDateTime, minutes: Int) = day.toLocalDate().atTime(minutes / 60, minutes % 60).atZone(day.zone)

    /** The next time after [now], at [minutes] after midnight on the phone's clock. */
    fun next(now: ZonedDateTime, minutes: Int): ZonedDateTime = on(now, minutes).let { if (it > now) it else on(now.plusDays(1), minutes) }

    /** The last time up to [now]. */
    fun last(now: ZonedDateTime, minutes: Int): ZonedDateTime = on(now, minutes).let { if (it <= now) it else on(now.minusDays(1), minutes) }

    /**
     * When Android should be asked to wake the app, so that it comes at [at], both in milliseconds. Without the permission for alarm clocks, Android 12 and later
     * may bring an alarm late by three quarters of the time until then, up to an hour, and on Android 17 it came at the very end of that. So it is asked for
     * earlier. If it comes earlier, too, the rest is planned again, each time more exactly.
     */
    fun wake(now: Long, at: Long): Long {
        val left = at - now
        return if (left <= NEAR_MS) at else maxOf(at - HOUR_MS, now + left * 4 / 7)
    }
    private const val NEAR_MS = 2 * 60_000L
    private const val HOUR_MS = 60 * 60_000L

    /** Whether a brief should come now, when the last one was for [came]. */
    fun owed(now: ZonedDateTime, minutes: Int, came: Long): Boolean = last(now, minutes).let { it.toInstant().toEpochMilli() > came && now < it.plusHours(LATE_HOURS) }
}
