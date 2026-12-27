package com.bspblueprint.aihelper
import android.app.Activity
object BuildConfig { const val VERSION_CODE = 1; const val VERSION_NAME = "1.0.1"; const val TRIAL = false; const val REPO = "bspblueprint/thunai"; const val DEBUG = true }
class MainActivity : Activity()
class AssistActivity : Activity()
object R { object drawable { const val ic_chip = 1; const val ic_battery = 1; const val ic_mic = 1; const val ic_day = 1; const val ic_note = 1; const val ic_shares = 1; const val ic_globe = 1; const val ic_assistant = 1 } }
class AiApp : android.app.Application() {
 val hub by lazy { Hub(this) }
    val tape by lazy(LazyThreadSafetyMode.NONE) { TapeLink(this) }
}
