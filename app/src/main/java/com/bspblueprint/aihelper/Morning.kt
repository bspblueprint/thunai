package com.bspblueprint.aihelper

import android.app.Activity
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.Log
import com.bspblueprint.aihelper.phone.DayBrief
import com.bspblueprint.aihelper.phone.DayCalendar
import com.bspblueprint.aihelper.phone.MorningTime
import com.bspblueprint.aihelper.phone.Phone
import java.time.ZonedDateTime
import kotlin.concurrent.thread

/**
 * The brief that comes each morning as a notification, when it is switched on in Settings. The calendar is read at that moment. Nothing runs in between:
 * Android wakes the app for it, without the models. It is read aloud only after a tap, see [BriefActivity].
 */
object Morning {
    private const val ID = 4
    private const val CHANNEL = "morning"
    private const val WINDOW_MS = 10 * 60_000L

    /** Keeps what was picked in Settings. Today's brief comes only if its time is still ahead. */
    fun choose(context: Context, on: Boolean = Store(context).brief, at: Int = Store(context).briefAt) {
        Store(context).apply { brief = on; briefAt = at; briefCame = System.currentTimeMillis() }
        plan(context)
    }

    /** Shows the brief if it is due, and plans the next one. Called at its time, now and then a little before it, and when that may have been lost: after a restart, an update of the app, a changed clock, and when the app is opened. */
    @Synchronized fun look(context: Context) {
        val store = Store(context)
        plan(context)
        if (!store.brief) return
        val now = ZonedDateTime.now()
        if (!MorningTime.owed(now, store.briefAt, store.briefCame)) return
        store.briefCame = MorningTime.last(now, store.briefAt).toInstant().toEpochMilli()
        show(context)
    }

    private fun plan(context: Context) {
        val store = Store(context); val alarms = context.getSystemService(AlarmManager::class.java)
        fun wake(n: Int) = PendingIntent.getBroadcast(context, n, Intent(context, MorningReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (!store.brief) { alarms.cancel(wake(1)); alarms.cancel(wake(2)); return }
        val at = MorningTime.next(ZonedDateTime.now(), store.briefAt).toInstant().toEpochMilli()
        // until Android 11, to the minute, also while the phone sleeps
        if (Build.VERSION.SDK_INT < 31) return alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, wake(1))
        // Since Android 12 that needs a permission meant for alarm clocks. Without it, one that also comes while the phone sleeps is aimed at the time, see MorningTime.wake.
        // The other is only in case that one is lost: within 10 minutes after the time, or when a sleeping phone is picked up.
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, MorningTime.wake(System.currentTimeMillis(), at), wake(2))
        alarms.setWindow(AlarmManager.RTC_WAKEUP, at, WINDOW_MS, wake(1))
    }

    /** Reads today's calendar and shows it as a notification. */
    fun show(context: Context) {
        val now = Phone(context).now(); val today = DayBrief.today(now); val tamil = Store(context).briefInTamil
        val text = DayBrief.say(DayCalendar(context).read(today, now.zone.toZoneId()), today, now, tamil)
        val notes = context.getSystemService(NotificationManager::class.java)
        notes.createNotificationChannel(NotificationChannel(CHANNEL, "Morning brief", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Your day, from the phone's calendar" })
        val open = PendingIntent.getActivity(context, 3, Intent(context, BriefActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        fun note(title: String) = Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_day).setContentTitle(title).setSubText(if (tamil) "தட்டினால் படிப்பேன்" else "Tap to hear it")
        val title = if (tamil) "இன்றைய நாள்" else "Your morning brief"
        // what a locked phone shows that hides private notifications: not a word from the calendar
        val hidden = note(if (tamil) "இன்றைய சுருக்கம் தயார்" else "Your morning brief is ready").build()
        notes.notify(ID, note(title).setContentText(text.lineSequence().first()).setStyle(Notification.BigTextStyle().bigText(text))
            .setVisibility(Notification.VISIBILITY_PRIVATE).setPublicVersion(hidden).setCategory(Notification.CATEGORY_REMINDER)
            // not on a watch or another device, and gone when the day is over
            .setLocalOnly(true).setTimeoutAfter(java.time.Duration.between(ZonedDateTime.now(), today.plusDays(1).atStartOfDay(now.zone.toZoneId())).toMillis())
            .setContentIntent(open).setAutoCancel(true).build())
    }

    /** Whether Android shows it: notifications can be off for the app, or only for this one. */
    fun canShow(context: Context): Boolean = context.getSystemService(NotificationManager::class.java).let { n -> n.areNotificationsEnabled() && n.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE }
}

/** Wakes up for the brief, and after what may have lost its time. */
class MorningReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext; val done = goAsync()
        // the phone stays awake until this is finished
        thread { try { Morning.look(app) } catch (e: Exception) { Log.w("AiHelper", "morning brief: ${e.javaClass.simpleName}") } finally { done.finish() } }
    }
}

/** Behind the notification: opens Thunai and has it read the day aloud. No other app can start it. */
class BriefActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        (application as AiApp).hub.morning()
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}
