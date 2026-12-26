package com.bspblueprint.aihelper.daily

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import com.bspblueprint.aihelper.daily.PhoneTalk.Page
import com.bspblueprint.aihelper.daily.PhoneTalk.Result
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

/** The torch and the volume, which an app may change without a permission, and Android's settings pages for what it may not. */
class PhoneControl(private val context: Context) {
    private val cameras get() = context.getSystemService(CameraManager::class.java)
    private val sound get() = context.getSystemService(AudioManager::class.java)

    /** Done only when Android says that the light has changed. */
    suspend fun torch(on: Boolean): Result {
        val c = cameras ?: return Result.NoTorch
        val changed = CompletableDeferred<Result>()
        val watch = object : CameraManager.TorchCallback() {
            override fun onTorchModeChanged(id: String, enabled: Boolean) { if (enabled == on) changed.complete(Result.Done) }
            override fun onTorchModeUnavailable(id: String) { changed.complete(Result.Busy) }
        }
        try {
            // the back camera's, where there are several
            val id = c.cameraIdList.filter { c.getCameraCharacteristics(it).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true }
                .minByOrNull { if (c.getCameraCharacteristics(it).get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK) 0 else 1 } ?: return Result.NoTorch
            c.setTorchMode(id, on)
            c.registerTorchCallback(watch, Handler(Looper.getMainLooper()))
            return withTimeoutOrNull(1500) { changed.await() } ?: Result.Refused
        } catch (e: CameraAccessException) {
            Log.w("AiHelper", "torch: ${e.reason}"); return if (e.reason == CameraAccessException.CAMERA_IN_USE || e.reason == CameraAccessException.MAX_CAMERAS_IN_USE) Result.Busy else Result.Refused
        } catch (e: Exception) { Log.w("AiHelper", "torch", e); return Result.Refused } finally { runCatching { c.unregisterTorchCallback(watch) } }
    }

    private fun percent(a: AudioManager): Int { val most = a.getStreamMaxVolume(STREAM); return if (a.isStreamMute(STREAM)) 0 else (a.getStreamVolume(STREAM) * 100.0 / most).roundToInt() }

    /** Where the volume is now, or null when Android refused. */
    fun volume(up: Boolean?, percent: Int?): Int? = change { a ->
        val most = a.getStreamMaxVolume(STREAM)
        // one of 25 steps is hardly heard
        val step = maxOf(1, (most * 0.15).roundToInt())
        val to = if (percent != null) (most * percent / 100.0).roundToInt().let { if (percent > 0) maxOf(1, it) else 0 } else a.getStreamVolume(STREAM) + if (up == true) step else -step
        if (a.isStreamMute(STREAM) && to > 0) a.adjustStreamVolume(STREAM, AudioManager.ADJUST_UNMUTE, 0)
        a.setStreamVolume(STREAM, to.coerceIn(0, most), AudioManager.FLAG_SHOW_UI)
    }
    fun mute(on: Boolean): Int? = change { a ->
        a.adjustStreamVolume(STREAM, if (on) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE, AudioManager.FLAG_SHOW_UI)
        if (!on && a.getStreamVolume(STREAM) == 0) a.setStreamVolume(STREAM, (a.getStreamMaxVolume(STREAM) * 0.3).roundToInt(), AudioManager.FLAG_SHOW_UI)
    }
    private fun change(how: (AudioManager) -> Unit): Int? = try { sound?.let { how(it); percent(it) } } catch (e: Exception) { Log.w("AiHelper", "volume", e); null }

    /** Opens a page of Android's settings. [onScreen]: from behind another app, Android lets only an app do that which may show over others. */
    fun open(page: Page, onScreen: Boolean): Result {
        if (!onScreen && !Settings.canDrawOverlays(context)) return Result.Behind
        val action = when (page) {
            Page.Wifi -> Settings.ACTION_WIFI_SETTINGS; Page.Bluetooth -> Settings.ACTION_BLUETOOTH_SETTINGS; Page.Data -> Settings.ACTION_DATA_USAGE_SETTINGS; Page.Aeroplane -> Settings.ACTION_AIRPLANE_MODE_SETTINGS
            Page.Hotspot -> Settings.ACTION_WIRELESS_SETTINGS; Page.Brightness -> Settings.ACTION_DISPLAY_SETTINGS; Page.Location -> Settings.ACTION_LOCATION_SOURCE_SETTINGS; Page.Quiet, Page.Ringtone -> Settings.ACTION_SOUND_SETTINGS; Page.Battery -> Settings.ACTION_BATTERY_SAVER_SETTINGS
        }
        // some phones lack a page: the settings themselves then
        for (a in listOf(action, Settings.ACTION_SETTINGS)) try { context.startActivity(Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return Result.Done } catch (e: Exception) { Log.w("AiHelper", "no page $a: ${e.javaClass.simpleName}") }
        return Result.Refused
    }

    private companion object { const val STREAM = AudioManager.STREAM_MUSIC }
}
