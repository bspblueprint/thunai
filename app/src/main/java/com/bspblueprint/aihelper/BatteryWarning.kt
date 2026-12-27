package com.bspblueprint.aihelper

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bspblueprint.aihelper.phone.Battery
import com.bspblueprint.aihelper.phone.LowBattery
import java.util.Calendar

/**
 * Asks for the charger when the battery falls below 10%: on the screen while Thunai is open, and with a notification while its models wait in the background, see [ReadyService].
 * Android tells every running app when the battery changes, so nothing of its own runs for this. While Thunai is closed, nothing comes.
 */
class BatteryWarning(private val app: Context, private val store: Store, private val onScreen: () -> Boolean) {
    /** The level while the warning shows on the screen. */
    var level by mutableStateOf<Int?>(null); private set

    /** Only the newest one listens: two would each take the other's warning for given. */
    fun start() {
        listener?.let { runCatching { app.unregisterReceiver(it) } }
        val l = object : BroadcastReceiver() { override fun onReceive(c: Context, i: Intent) = look(i) }
        runCatching { app.registerReceiver(l, IntentFilter(Intent.ACTION_BATTERY_CHANGED)); listener = l }.onFailure { Log.w("AiHelper", "battery", it) }
    }

    private fun look(told: Intent?) {
        val b = Battery.levelOf(told); val before = store.batteryLowest
        val step = LowBattery.step(b.level, b.plugged, store.warnBattery, before)
        if (step.lowest != before) store.batteryLowest = step.lowest
        when (step.what) {
            LowBattery.Do.Warn -> { level = b.level; if (!onScreen()) show(app, b.level ?: return) }
            LowBattery.Do.Clear -> if (level != null || before != null) ok()
            LowBattery.Do.Nothing -> if (level != null) level = b.level
        }
    }

    fun ok() { level = null; hide(app) }

    /** Switched on or off. When it is switched on with a low battery, it warns at once. */
    fun choose(on: Boolean) { store.warnBattery = on; if (!on) ok(); look(app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))) }

    companion object {
        private const val ID = 5
        private const val CHANNEL = "battery"
        private var listener: BroadcastReceiver? = null

        internal fun hide(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(ID)

        internal fun show(context: Context, level: Int, silent: Boolean = LowBattery.silent(Calendar.getInstance().get(Calendar.HOUR_OF_DAY))) {
            val notes = context.getSystemService(NotificationManager::class.java)
            notes.createNotificationChannel(NotificationChannel(CHANNEL, "Low battery", NotificationManager.IMPORTANCE_DEFAULT).apply { description = "Asks you to charge the phone when its battery is below ${Battery.LOW}%" })
            val open = PendingIntent.getActivity(context, 5, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
            val never = PendingIntent.getBroadcast(context, 5, Intent(context, BatteryWarningOff::class.java), PendingIntent.FLAG_IMMUTABLE)
            notes.notify(ID, Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_battery).setContentTitle("Battery is at $level%").setContentText("Please charge your phone.")
                .setCategory(Notification.CATEGORY_SYSTEM).setLocalOnly(true).setContentIntent(open).setAutoCancel(true)
                // it goes when the phone charges, but the app may have been closed by then
                .setTimeoutAfter(3 * 3_600_000L)
                // no sound: only the summary of this group would make one, and there is none
                .apply { if (silent) setGroup(CHANNEL).setGroupAlertBehavior(Notification.GROUP_ALERT_SUMMARY) }
                .addAction(Notification.Action.Builder(null, "Don't remind me", never).build()).build())
        }
    }
}

/** "Don't remind me" on the notification. No other app can send this. */
class BatteryWarningOff : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) { Store(context).warnBattery = false; BatteryWarning.hide(context) }
}
