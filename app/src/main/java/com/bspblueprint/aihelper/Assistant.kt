package com.bspblueprint.aihelper

import android.Manifest
import android.app.Application
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bspblueprint.aihelper.phone.ClockTalk
import com.bspblueprint.aihelper.phone.PhoneFacts
import com.bspblueprint.aihelper.phone.TamilTalk
import com.bspblueprint.aihelper.voice.EarlySound
import com.bspblueprint.aihelper.web.WebQuestion

/** Why someone who called Thunai can't be heard or answered now. */
enum class Hurdle {
    Microphone, Speech, Models;

    companion object {
        /** Null when the live chat can begin. Models and speech to text that are still being loaded are no hurdle: it hears meanwhile. */
        fun of(mic: Boolean, voice: VoiceState, model: ModelState): Hurdle? = when {
            !mic -> Microphone
            voice != VoiceState.Ready && voice != VoiceState.Loading -> Speech
            model != ModelState.Ready && model != ModelState.Loading -> Models
            else -> null
        }
    }
}

/**
 * Thunai as the phone's default assistant: holding the power button, or swiping up from a lower corner, opens the live chat.
 *
 * Android takes a plain screen for that, [AssistActivity], as well as a service. The service would be kept running all day, and it would also have
 * to be the phone's speech to text for every other app. With the screen, nothing of Thunai runs until the button is held.
 */
class Assistant(private val app: Application, private val hub: Hub) {
    /** True from the button until the live chat begins. */
    var called = false
    /** What stood in the way when it was called last, for the screen. */
    var hurdle by mutableStateOf<Hurdle?>(null)
    /** Whether Android opens Thunai. */
    var chosen by mutableStateOf(isChosen(app)); private set
    /** The one offer to make it so. */
    var offered by mutableStateOf(false); private set

    fun look() { chosen = isChosen(app) }

    /** After a live chat, once ever, whatever the answer is. */
    fun offerOnce() {
        look()
        if (offered || chosen || hub.store.assistantOffered || !isPossible(app)) return
        hub.store.assistantOffered = true; offered = true
    }
    fun offerAnswered() { offered = false }

    fun mayHear() = app.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    fun now(): Hurdle? = Hurdle.of(mayHear(), hub.voice, hub.model)

    /** Begins the live chat, or says why not. Android gives the microphone only to an app on the screen, so call it from there. */
    fun talk(overLock: Boolean = false) {
        called = false
        if (hub.testing || hub.trying) { Toast.makeText(app, "Thunai is testing itself. Stop that to talk.", Toast.LENGTH_LONG).show(); return }
        hurdle = now()
        if (hurdle != null) { if (hub.callOn) hub.endCall(); return }
        // hears from here on, while the rest is still being loaded
        hub.talk(overLock, runCatching { EarlySound(hub.sound()) }.onFailure { Log.w("AiHelper", "microphone", it) }.getOrNull())
    }

    companion object {
        private fun roles(context: Context) = if (Build.VERSION.SDK_INT >= 29) context.getSystemService(RoleManager::class.java) else null

        fun isPossible(context: Context): Boolean = Build.VERSION.SDK_INT < 29 || roles(context)?.isRoleAvailable(RoleManager.ROLE_ASSISTANT) == true

        fun isChosen(context: Context): Boolean = runCatching {
            if (Build.VERSION.SDK_INT >= 29) roles(context)?.isRoleHeld(RoleManager.ROLE_ASSISTANT) == true
            else ComponentName.unflattenFromString(Settings.Secure.getString(context.contentResolver, "assistant").orEmpty())?.packageName == context.packageName
        }.getOrDefault(false)

        /** Android's own page for it. An app can't ask for this role with a question of its own. */
        fun openChoice(context: Context) {
            for (page in listOf(Settings.ACTION_VOICE_INPUT_SETTINGS, Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, Settings.ACTION_SETTINGS))
                if (runCatching { context.startActivity(Intent(page).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.isSuccess) return
        }
    }
}

/** What Thunai doesn't do while the phone is locked, because whoever holds it may not be its owner. The model itself then sees no earlier chat and no notes. */
object Locked {
    private const val MINE = "notes?|documents?|datasheets?|pdfs?|files?|photos?|pictures?|gallery|contacts?|calendar|schedule|agenda|tasks?|to-?dos?|reminders?|meetings?|appointments?|events?|" +
        "portfolio|shares?|stocks?|holdings?|investments?|funds?|bank|balance|salary|loan|chats?|conversations?|history|messages?|sms|e-?mails?|mails?|calls?|passwords?|address|location|birthday|name"
    private val mine = Regex("\\b(?:my|mine|our)\\b.{0,40}\\b(?:$MINE)\\b", RegexOption.IGNORE_CASE)
    private val before = Regex("\\b(?:did i|have i|i (?:asked|said|told|wrote)|do i (?:have|own)|we (?:talked|spoke)|last time|earlier|previous(?:ly)?)\\b", RegexOption.IGNORE_CASE)
    private val tamilMine = Regex("(?:என்|என்னோட|என்னுடைய|எனது)\\s")

    /** Whether [q] is about the owner, or wants something done on the phone. Numbers from the internet wait as well: some of them are about what the owner has. */
    fun needsUnlocking(q: String): Boolean =
        ClockTalk.mayBe(q) || TamilTalk.app(q) != null || TamilTalk.wantsLive(q) || WebQuestion.of(q, emptyList())?.live == true ||
            PhoneFacts.About.Alarm in PhoneFacts.about(q) || mine.containsMatchIn(q) || before.containsMatchIn(q) || tamilMine.containsMatchIn(q)
}
