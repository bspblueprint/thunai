package com.bspblueprint.aihelper

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log

/** Why the app ended while a model was being loaded. */
enum class LoadEnd {
    /** Android needed the memory. */
    Memory,
    /** The app broke by itself. */
    Crash,
    /** Android doesn't say: before version 11 it never does. */
    Unknown,
    /** Closed by its owner, updated, or anything else that says nothing about the model. */
    Fine;

    companion object {
        /** From the reason and the signal that Android 11 and later keep for each end of an app. */
        fun of(reason: Int, signal: Int): LoadEnd = when (reason) {
            ApplicationExitInfo.REASON_LOW_MEMORY -> Memory
            // Many phones don't have the reason above. There, and when the kernel itself runs out of memory, the app is killed without another word.
            // Swiping it away or stopping it in the settings has reasons of its own.
            ApplicationExitInfo.REASON_SIGNALED -> if (signal == SIGKILL) Memory else Crash
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE, ApplicationExitInfo.REASON_ANR -> Crash
            else -> Fine
        }

        /** What ended the app after [began] (the clock's milliseconds), when it was loading a model then. */
        fun since(context: Context, began: Long): LoadEnd {
            if (Build.VERSION.SDK_INT < 30) return Unknown
            return try {
                val ends = context.getSystemService(ActivityManager::class.java).getHistoricalProcessExitReasons(null, 0, 16)
                // the newest comes first; the one that cut the load short is the first after it began
                val end = ends.lastOrNull { it.timestamp >= began && it.processName == Application.getProcessName() } ?: return Fine
                of(end.reason, end.status).also { Log.i("AiHelper", "the app ended while it was loading a model: $it (reason ${end.reason}, ${end.status}, ${end.description})") }
            } catch (e: Exception) { Log.w("AiHelper", "exit reasons", e); Unknown }
        }

        private const val SIGKILL = 9

        /** What to tell after two such ends in a row, the last of them [end], with the model [name]. */
        fun tell(end: LoadEnd, name: String): String = when (end) {
            Crash -> "Thunai stopped by itself twice while $name was being loaded. Tap Try again. If it happens again, restart the phone."
            Memory -> "Android closed Thunai twice while $name was being loaded, because the phone's memory was too full. Close other apps, then tap Try again."
            else -> "Thunai was closed twice while $name was being loaded, probably because the phone's memory was too full. Close other apps, then tap Try again."
        }
    }
}
