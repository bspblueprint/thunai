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

    /** Whether a brief should come now, when the last one was for [came]. */
    fun owed(now: ZonedDateTime, minutes: Int, came: Long): Boolean = last(now, minutes).let { it.toInstant().toEpochMilli() > came && now < it.plusHours(LATE_HOURS) }
}
