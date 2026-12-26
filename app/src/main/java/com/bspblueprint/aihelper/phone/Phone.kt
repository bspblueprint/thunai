package com.bspblueprint.aihelper.phone

import android.app.ActivityManager
import android.app.AlarmManager
import android.app.usage.StorageStatsManager
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Debug
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.text.format.DateFormat
import java.util.Locale
import java.util.TimeZone

/** Reads the phone's own facts. None of them needs a permission that Android asks about, and none leaves the phone. */
class Phone(private val context: Context) {
    fun now(): PhoneNow {
        val battery = context.getSystemService(BatteryManager::class.java)
        val disk = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        // these are the numbers of the phone's own Settings: the size the phone was sold with, and what is free or would be made free
        val files = context.getSystemService(StorageStatsManager::class.java)
        fun ofFiles(what: (StorageStatsManager) -> Long) = runCatching { what(files) }.getOrNull()?.takeIf { it > 0 }
        val memory = memory()
        return PhoneNow(
            time = System.currentTimeMillis(), zone = TimeZone.getDefault(), clock24 = DateFormat.is24HourFormat(context),
            battery = battery?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.takeIf { it in 0..100 }, charging = battery?.isCharging == true,
            freeStorage = ofFiles { it.getFreeBytes(StorageManager.UUID_DEFAULT) } ?: disk?.availableBytes, storage = ofFiles { it.getTotalBytes(StorageManager.UUID_DEFAULT) } ?: disk?.totalBytes, freeMemory = memory.availMem, memory = memory.totalMem,
            network = network(),
            model = if (Build.MODEL.startsWith(Build.MANUFACTURER, true)) Build.MODEL else "${Build.MANUFACTURER} ${Build.MODEL}",
            android = Build.VERSION.RELEASE, language = Locale.getDefault().getDisplayName(Locale.ENGLISH),
            alarm = runCatching { context.getSystemService(AlarmManager::class.java)?.nextAlarmClock?.triggerTime }.getOrNull(),
        )
    }

    /** The chip and its cores. They don't change, so they are read once. */
    val processor by lazy {
        val told = if (Build.VERSION.SDK_INT >= 31) Processor.Companion.Told(Build.SOC_MANUFACTURER, Build.SOC_MODEL) else Processor.Companion.Told()
        // the chip's number stands here on phones with an older Android: "sdm710" on a Realme X
        Processor.read(told.copy(codes = listOf(Build.BOARD, Build.HARDWARE) + listOf("ro.board.platform", "ro.hardware.chipname", "ro.mediatek.platform").map(::property)))
    }
    /** What this phone is called, as it can stand in a question. */
    val names = listOf(Build.BRAND, Build.MANUFACTURER, Build.MODEL) + if (Build.MODEL in listOf("RMX1901", "RMX1903")) listOf("Realme X") else emptyList()

    /** One of Android's properties. Empty for one that isn't there, or that apps may not see. */
    private fun property(name: String) = runCatching { ProcessBuilder("getprop", name).start().inputStream.bufferedReader().use { it.readText().trim() } }.getOrDefault("")

    /** The clock of each core now, in kHz. It jumps up and down all the time, so this is the middle one of a few looks within a third of a second. */
    fun clocks(): List<Long?> {
        val looks = (0 until 5).map { i -> if (i > 0) Thread.sleep(70); Processor.clocks(processor.count) }
        return (0 until processor.count).map { c -> looks.mapNotNull { it[c] }.sorted().let { it.getOrNull(it.size / 2) } }
    }

    /** True in Android's battery saver, which slows the processor. */
    fun savesPower(): Boolean = context.getSystemService(android.os.PowerManager::class.java).isPowerSaveMode

    /** All that [StatusTalk] puts into words. */
    fun status(): StatusNow = StatusNow(now(), Battery.read(context), Debug.getPss() * 1024, processor.chip.name ?: processor.chip.code)

    /** True during a phone call, and while another app plays a video, music or a game that the microphone hears too. With headphones it doesn't. */
    fun othersAreHeard(): Boolean {
        val audio = context.getSystemService(AudioManager::class.java)
        if (audio.mode != AudioManager.MODE_NORMAL) return true
        return audio.activePlaybackConfigurations.any { it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA || it.audioAttributes.usage == AudioAttributes.USAGE_GAME } &&
            audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).none { it.type in HEADPHONES }
    }

    private companion object {
        // Bluetooth doesn't tell headphones from a loudspeaker; most are headphones
        val HEADPHONES = setOf(AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET)
    }

    fun memory() = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java)?.getMemoryInfo(it) }

    /** The network that reaches the internet, or null when none does. */
    fun network(): String? = runCatching {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return null
        val can = cm.getNetworkCapabilities(cm.activeNetwork) ?: return null
        when {
            !can.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) || !can.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) -> null
            can.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            can.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "mobile data"
            else -> "another network"
        }
    }.getOrNull()
}
