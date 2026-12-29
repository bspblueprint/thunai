package com.bspblueprint.aihelper

import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import com.bspblueprint.aihelper.ui.AppTheme
import com.bspblueprint.aihelper.ui.LockedScreen

/**
 * What Android opens when the assistant is called. With the phone unlocked it only hands over to the live chat in [MainActivity]. Over the lock screen it
 * stays, and shows a live chat of its own that has nothing in it from before: MainActivity, with the chats and notes, never shows there.
 *
 * Android can add what was on the screen to the call. Thunai doesn't look at it.
 */
class AssistActivity : ComponentActivity() {
    private val hub get() = (application as AiApp).hub
    private val guard get() = getSystemService(KeyguardManager::class.java)
    /** It is over the lock screen. */
    private var stays = false
    private var started = false
    /** Android is asking for the code. */
    private var asking = false
    /** What to do as soon as it is on the screen. Before that, Android neither gives the microphone nor unlocks. */
    private var next: (() -> Unit)? = null

    private val unlocked = object : BroadcastReceiver() { override fun onReceive(context: Context, intent: Intent) { if (stays) toApp() } }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // the volume button sets the volume of Thunai's voice, also while it is quiet
        volumeControlStream = AudioManager.STREAM_MUSIC
        ContextCompat.registerReceiver(this, unlocked, IntentFilter(Intent.ACTION_USER_PRESENT), ContextCompat.RECEIVER_NOT_EXPORTED)
        called()
    }

    // Android calls onResume after this, too
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); called() }

    private fun called() {
        when {
            // any app can open this screen; only the phone's own way to the assistant begins to listen
            !Assistant.isChosen(this) -> { startActivity(TalkService.back(this)); finish() }
            !guard.isKeyguardLocked -> toApp()
            // a lock screen without a code, or a phone that knows it is with its owner
            !guard.isDeviceLocked -> next = ::unlock
            else -> {
                if (!stays) {
                    stays = true; hub.lockedOver = ::finish
                    enableEdgeToEdge()
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    setContent { AppTheme(hub.theme) { LockedScreen(hub, onUnlock = ::unlock, onClose = ::finish) } }
                }
                next = { hub.assistant.talk(overLock = true) }
            }
        }
    }

    /** Asks for the code or the finger. The live chat then goes on in the app. */
    private fun unlock() {
        if (asking) return
        asking = true
        guard.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
            override fun onDismissSucceeded() = toApp()
            override fun onDismissCancelled() = no()
            override fun onDismissError() = no()
            private fun no() { asking = false; hub.notUnlocked(); if (!stays || !started) finish() }
        })
    }

    private fun toApp() {
        if (isFinishing) return
        // a live chat that began over the lock screen goes on. Otherwise MainActivity begins one
        if (hub.callOn && hub.locked) hub.unlocked() else hub.assistant.called = true
        stays = false; hub.lockedOver = null
        startActivity(TalkService.back(this))
        finish()
        @Suppress("DEPRECATION") overridePendingTransition(0, 0)
    }

    override fun onStart() { super.onStart(); started = true; OnScreen.begin(this, hub) }

    override fun onResume() { super.onResume(); next?.let { next = null; it() } }

    override fun onStop() {
        started = false; OnScreen.end(this, hub); super.onStop()
        // the phone was locked again, or something else came: over the lock screen nothing listens unseen. Android also stops a screen for a moment while the phone wakes up
        if (stays) window.decorView.postDelayed({ if (!started && !asking) finish() }, 800)
    }

    override fun onDestroy() { unregisterReceiver(unlocked); if (stays) { hub.lockedOver = null; hub.leftLocked(); hub.assistant.hurdle = null }; super.onDestroy() }
}

/** Thunai is on the screen as long as one of its two screens is: when one hands over to the other, the new one begins before the old one ends. */
object OnScreen {
    private val shown = mutableSetOf<Activity>()
    fun begin(a: Activity, hub: Hub) { if (shown.add(a) && shown.size == 1) hub.shown(true) }
    fun end(a: Activity, hub: Hub) { if (shown.remove(a) && shown.isEmpty()) hub.shown(false) }
}
