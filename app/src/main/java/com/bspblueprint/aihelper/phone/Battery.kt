package com.bspblueprint.aihelper.phone

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * The battery as the phone tells it at one moment. Everything it doesn't tell, or tells with a number that can't be, is null.
 * [health] is how much the battery can hold now, in percent of when it was new, as Android says it. [holds] is this app's own estimate of the same.
 */
data class Battery(
    val level: Int?, val state: State, val plug: Plug? = null, val condition: Condition? = null, val celsius: Double? = null, val volts: Double? = null,
    val type: String? = null, val cycles: Int? = null, val health: Int? = null, val holds: Estimate? = null,
) {
    /** [Paused]: at the charger, but the phone doesn't take any charge now. */
    enum class State { Charging, Full, Paused, Unplugged }
    enum class Plug { Charger, Usb, Wireless, Dock }
    enum class Condition { Good, Hot, Cold, Dead, OverVoltage, Failure }
    /** About [percent] of the [newMah] that the phone names for a new battery. */
    data class Estimate(val percent: Int, val mah: Int, val newMah: Int)

    val plugged get() = state != State.Unplugged

    companion object {
        /** Below this, Thunai asks for the charger. */
        const val LOW = 10

        /** The numbers as Android gives them, or null for a missing one. [counter] is the charge that is in the battery now, in µAh, and [designMah] what a new one holds. */
        fun of(
            level: Int?, scale: Int?, status: Int?, plugged: Int?, health: Int? = null, tenths: Int? = null, voltage: Int? = null, type: String? = null, cycles: Int? = null,
            stateOfHealth: Int? = null, counter: Long? = null, designMah: Double? = null,
        ): Battery {
            val percent = if (level == null || scale == null || scale <= 0 || level < 0) null else (level * 100.0 / scale).roundToInt().takeIf { it in 0..100 }
            val plug = when (plugged) { null, 0 -> null; BatteryManager.BATTERY_PLUGGED_USB -> Plug.Usb; BatteryManager.BATTERY_PLUGGED_WIRELESS -> Plug.Wireless; 8 -> Plug.Dock; else -> Plug.Charger }
            val state = when {
                status == BatteryManager.BATTERY_STATUS_CHARGING -> State.Charging
                plug == null -> State.Unplugged
                status == BatteryManager.BATTERY_STATUS_FULL -> State.Full
                else -> State.Paused
            }
            val exact = stateOfHealth?.takeIf { it in 1..100 }
            return Battery(
                percent, state, plug,
                when (health) {
                    BatteryManager.BATTERY_HEALTH_GOOD -> Condition.Good; BatteryManager.BATTERY_HEALTH_OVERHEAT -> Condition.Hot; BatteryManager.BATTERY_HEALTH_COLD -> Condition.Cold
                    BatteryManager.BATTERY_HEALTH_DEAD -> Condition.Dead; BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> Condition.OverVoltage; BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> Condition.Failure
                    else -> null
                },
                // exactly 0 is what a phone says that doesn't measure it
                tenths?.takeIf { it != 0 && it in -300..900 }?.let { it / 10.0 },
                // meant in thousandths of a volt, but some phones give millionths. Two cells in a row have twice the voltage of one
                voltage?.let { if (it >= 1_000_000) it / 1e6 else it / 1e3 }?.takeIf { it in 2.5..10.0 },
                type?.trim()?.takeIf { it.isNotEmpty() && !it.equals("unknown", true) }, cycles?.takeIf { it in 1..9999 },
                exact, if (exact != null) null else estimate(percent, counter, designMah),
            )
        }

        /**
         * What a full battery holds now, worked out from the charge that is in it at a known level. Only where that can be right: with half a battery or more, since at a low level one percent
         * more or less changes too much, and with numbers that fit together. Some phones don't count at all and give the level times the size of a new battery: that always looks like new, so it isn't used.
         */
        fun estimate(level: Int?, counter: Long?, designMah: Double?): Estimate? {
            if (level == null || level < 50 || counter == null || counter <= 0 || designMah == null || designMah !in 1500.0..15000.0) return null
            val now = counter / 1000.0; val full = now * 100 / level
            if (abs(now - designMah * level / 100) < designMah * 0.002) return null
            val share = full / designMah
            if (share !in 0.5..1.1) return null
            // no more exact than it is
            return Estimate(((share * 20).roundToInt() * 5).coerceAtMost(100), (full / 50).roundToInt() * 50, designMah.roundToInt())
        }

        private fun extra(told: Intent?, name: String) = told?.getIntExtra(name, Int.MIN_VALUE)?.takeIf { it != Int.MIN_VALUE }

        /** Only the level and the charging, from Android's news about the battery. */
        fun levelOf(told: Intent?) = of(extra(told, BatteryManager.EXTRA_LEVEL), extra(told, BatteryManager.EXTRA_SCALE), extra(told, BatteryManager.EXTRA_STATUS), extra(told, BatteryManager.EXTRA_PLUGGED))

        /** Asks the phone. None of this needs a permission. */
        fun read(context: Context, told: Intent? = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))): Battery {
            val manager = context.getSystemService(BatteryManager::class.java)
            fun extra(name: String) = extra(told, name)
            val b = of(
                extra(BatteryManager.EXTRA_LEVEL), extra(BatteryManager.EXTRA_SCALE), extra(BatteryManager.EXTRA_STATUS), extra(BatteryManager.EXTRA_PLUGGED), extra(BatteryManager.EXTRA_HEALTH),
                extra(BatteryManager.EXTRA_TEMPERATURE), extra(BatteryManager.EXTRA_VOLTAGE), told?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY),
                if (Build.VERSION.SDK_INT >= 34) extra(BatteryManager.EXTRA_CYCLE_COUNT) else null,
                // Android has had this number since version 14, and so far keeps it for its own apps: it then answers with an error, or with nothing
                if (Build.VERSION.SDK_INT >= 34) runCatching { manager.getIntProperty(STATE_OF_HEALTH) }.getOrNull() else null,
                runCatching { manager.getLongProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) }.getOrNull(), designMah(context),
            )
            return if (b.level != null) b else b.copy(level = manager?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 })
        }

        private const val STATE_OF_HEALTH = 10

        /** What a new battery of this phone holds, from the maker's table for Android's battery use page. It isn't a part of Android that is promised to apps, so it can be missing. */
        private fun designMah(context: Context): Double? = runCatching {
            val table = Class.forName("com.android.internal.os.PowerProfile")
            table.getMethod("getBatteryCapacity").invoke(table.getConstructor(Context::class.java).newInstance(context)) as Double
        }.getOrNull()
    }
}

/** When to ask for the charger: once each time the battery falls below [Battery.LOW], and not again before it was charged. */
object LowBattery {
    enum class Do { Warn, Clear, Nothing }
    /** [lowest] is the lowest level since the warning, or null when there was none. It is kept on the phone, because Android can end the app in between. */
    data class Step(val what: Do, val lowest: Int?)

    fun step(level: Int?, plugged: Boolean, on: Boolean, lowest: Int?): Step = when {
        !on || plugged -> Step(Do.Clear, null)
        level == null -> Step(Do.Nothing, lowest)
        // it can only have gone up by charging, also while the app wasn't there to see it. One percent more is the phone's own correction
        lowest != null && level <= lowest + 1 -> Step(Do.Nothing, minOf(level, lowest))
        level < Battery.LOW -> Step(Do.Warn, level)
        else -> Step(Do.Clear, null)
    }

    /** From 10 PM to 7 AM the notification makes no sound. */
    fun silent(hour: Int) = hour >= 22 || hour < 7
}
