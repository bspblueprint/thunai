package com.bspblueprint.aihelper.phone

import android.Manifest
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract.Attendees
import android.provider.CalendarContract.Calendars
import android.provider.CalendarContract.Events
import android.provider.CalendarContract.Instances
import android.util.Log
import java.time.LocalDate
import java.time.ZoneId

/** Reads one day of the phone's calendars, for [DayBrief]. Nothing of it is written down, logged or sent. */
class DayCalendar(private val context: Context) {
    fun allowed() = context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    fun read(day: LocalDate, zone: ZoneId) = read(day, day, zone)

    /** The same for the days from [day] to [last]. */
    fun read(day: LocalDate, last: LocalDate, zone: ZoneId): DayRead {
        if (!allowed()) return DayRead.NotAllowed
        return try {
            // Android works out the days of what repeats. A whole day is counted in UTC, so a day more on each side is asked for; DayBrief picks the right ones
            val from = day.minusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(); val to = last.plusDays(2).atStartOfDay(zone).toInstant().toEpochMilli()
            val uri = Instances.CONTENT_URI.buildUpon().also { ContentUris.appendId(it, from); ContentUris.appendId(it, to) }.build()
            val all = mutableListOf<DayEvent>()
            // a calendar that is switched off in the calendar app isn't wanted here either
            query(uri, arrayOf(Instances.TITLE, Instances.BEGIN, Instances.END, Instances.ALL_DAY, Instances.EVENT_LOCATION, Instances.SELF_ATTENDEE_STATUS, Instances.STATUS), "${Instances.VISIBLE} = 1") { c ->
                all += DayEvent(
                    c.getString(0).orEmpty(), c.getLong(1), c.getLong(2), c.getInt(3) == 1, c.getString(4).orEmpty(),
                    declined = c.getInt(5) == Attendees.ATTENDEE_STATUS_DECLINED, cancelled = !c.isNull(6) && c.getInt(6) == Events.STATUS_CANCELED,
                )
            }
            var google = false
            query(Calendars.CONTENT_URI, arrayOf(Calendars._ID), "${Calendars.ACCOUNT_TYPE} = 'com.google'") { google = true }
            DayRead.Events(all, google, ContentResolver.getMasterSyncAutomatically())
        } catch (e: Exception) { Log.w("AiHelper", "the calendar couldn't be read: ${e.javaClass.simpleName}"); DayRead.Failed }
    }

    private fun query(uri: android.net.Uri, columns: Array<String>, where: String, each: (android.database.Cursor) -> Unit) =
        (context.contentResolver.query(uri, columns, where, null, null) ?: throw IllegalStateException("no calendar")).use { while (it.moveToNext()) each(it) }
}
