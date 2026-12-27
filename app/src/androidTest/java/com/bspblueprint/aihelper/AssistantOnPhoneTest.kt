package com.bspblueprint.aihelper

import android.Manifest
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.KeyguardManager
import android.graphics.Bitmap
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.util.Log
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.voice.Microphone
import com.bspblueprint.aihelper.voice.PhoneVoice
import com.bspblueprint.aihelper.voice.Recording
import com.bspblueprint.aihelper.voice.Sound
import com.bspblueprint.aihelper.voice.VoiceFiles
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import java.io.File
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Thunai as the phone's assistant, in the app as it is used. The workflow runs [a_recordings] first and then, in a new process, all of it: only at the
 * very beginning are the models still being loaded. The real power button is held from outside, by tools/test-assistant.sh.
 */
@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class AssistantOnPhoneTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as AiApp
    private val hub get() = app.hub
    private val auto = inst.uiAutomation
    private val guard = app.getSystemService(KeyguardManager::class.java)

    private fun log(s: String) { Log.i("AiHelperTest", "assistant: $s") }
    private fun until(what: String, seconds: Int = 20, done: () -> Boolean) {
        val end = SystemClock.elapsedRealtime() + seconds * 1000L
        while (!done()) { if (SystemClock.elapsedRealtime() > end) { picture("assistant-stuck"); throw AssertionError("$what took too long. In front: ${front()}, on ${hub.callOn}, locked ${hub.locked}, ${hub.callPhase}, heard '${hub.callHeard}', ${hub.model}") }; Thread.sleep(50) }
    }
    private fun shell(c: String) = ParcelFileDescriptor.AutoCloseInputStream(auto.executeShellCommand(c)).bufferedReader().readText()
    private fun main(what: () -> Unit) = inst.runOnMainSync(what)
    private fun front() = shell("dumpsys activity activities").lines().firstOrNull { "ResumedActivity" in it }.orEmpty().trim()
    /** What is on the screen, in all its windows. Setting the service again forgets what was there before. */
    private fun texts(): List<String> { auto.serviceInfo = auto.serviceInfo; val l = mutableListOf<String>(); fun AccessibilityNodeInfo.all() { text?.let { l += it.toString() }; for (i in 0 until childCount) getChild(i)?.all() }; auto.windows.forEach { it.root?.all() }; return l }
    private fun picture(name: String) = runCatching { File(app.filesDir, "pictures").apply { mkdirs() }.let { d -> File(d, "$name.png").outputStream().use { auto.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 100, it) } } }
    /** As Android opens it. */
    private fun call() { shell("am start -a android.intent.action.ASSIST -n ${app.packageName}/${AssistActivity::class.java.name}") }
    private fun lock() { shell("input keyevent KEYCODE_SLEEP"); until("locking") { guard.isDeviceLocked }; Thread.sleep(1000) }
    /** Unlocks the phone, also with the code of these tests. */
    private fun open() {
        shell("input keyevent KEYCODE_WAKEUP"); Thread.sleep(500); shell("wm dismiss-keyguard"); Thread.sleep(1500)
        if (guard.isDeviceLocked) { shell("input text 1234"); shell("input keyevent ENTER") }
        until("unlocking") { !guard.isKeyguardLocked }
    }

    /** Arrives as fast as from a microphone, with a faint hiss after its end. */
    private class Tape(private val speech: FloatArray) : Sound {
        private var at = 0; private var t0 = 0L; private val hiss = java.util.Random(1)
        override fun start() { t0 = SystemClock.elapsedRealtime() }
        override fun read(into: ShortArray): Int {
            (t0 + (at + into.size) / 16 - SystemClock.elapsedRealtime()).let { if (it > 0) Thread.sleep(it) }
            for (i in into.indices) into[i] = (((if (at + i < speech.size) speech[at + i] else 0f) + 0.002f * hiss.nextGaussian().toFloat()) * 32767).toInt().coerceIn(-32768, 32767).toShort()
            at += into.size; return into.size
        }
        override fun stop() {}
    }
    private val said = ConcurrentLinkedQueue<FloatArray>()
    private fun file(name: String) = File(app.filesDir, "said-$name.wav")
    private fun say(name: String) { said += Recording.read(file(name)) }

    @Before fun ready() {
        auto.serviceInfo = auto.serviceInfo.apply { flags = flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS }
        assumeTrue("the app began with its models", hub.model != ModelState.Missing)
        auto.grantRuntimePermission(app.packageName, Manifest.permission.RECORD_AUDIO)
        shell("cmd role add-role-holder --user 0 android.app.role.ASSISTANT ${app.packageName}")
        assertTrue("Android takes Thunai as the assistant", Assistant.isChosen(app))
        Store(app).apply { useWeb = false; threads = 4; assistantOffered = false }
        main { hub.sound = { Tape(said.poll() ?: FloatArray(100)) } }
    }

    @After fun asBefore() {
        main { hub.endCall(); hub.sound = ::Microphone }
        open(); shell("locksettings clear --old 1234"); shell("input keyevent HOME")
    }

    @Test fun a_recordings() {
        val ears = File(Fetcher(app).dir, VoiceFiles.parakeet.key)
        if (!VoiceFiles.parakeet.ready(ears)) File(app.filesDir, "models/parakeet").copyRecursively(ears, overwrite = true)
        lateinit var voice: PhoneVoice; main { voice = PhoneVoice(app) }
        runBlocking { assertTrue(voice.look()); mapOf("france" to "What is the capital of France?", "settings" to "Open settings.").forEach { (name, words) -> if (!file(name).exists()) assertNull(voice.toFile(words, file(name))) } }
    }

    /** The question is said while everything is still being loaded. */
    @Test fun b_hearsBeforeTheModelsAreThere() {
        assumeTrue(file("france").exists())
        say("france")
        // a fast test phone has them already: then as after "Free the memory", which loads them again when the app opens
        if (hub.model == ModelState.Ready) { until("nothing else to do", 60) { !hub.busy }; main { hub.rest() } }
        val before = hub.model; val voice = hub.voice; val t = SystemClock.elapsedRealtime()
        call()
        until("the live chat") { hub.callOn }; val on = SystemClock.elapsedRealtime() - t
        log("called with the models $before and speech $voice, on after $on ms, then ${hub.model} and ${hub.voice}")
        until("its picture") { "Go ahead, I'm listening" in texts() || hub.callPhase != Hub.CallPhase.Listening }; Thread.sleep(300); picture("assistant-getting-ready")
        until("the answer", 300) { hub.messages.lastOrNull()?.let { it.role == "assistant" && "Paris" in it.text } == true }
        log("'${hub.callHeard}' -> ${hub.messages.last().text}, ${SystemClock.elapsedRealtime() - t} ms after the call")
        // under the words it says who heard them. Google's is off in these tests
        assertEquals("Heard by Thunai's own. This phone has no Google speech that Thunai can use.", hub.heardBy)
        assertEquals("it was asked before they were there", ModelState.Loading, before)
        assertTrue(front(), "MainActivity" in front()); assertFalse(hub.locked)
        // again, with everything there
        main { hub.endCall() }; until("the end") { !hub.callOn }
        Thread.sleep(1000); assertFalse("no offer when it is the assistant", texts().any { "Holding the power button" in it })
        shell("input keyevent HOME"); until("leaving") { !hub.onScreen }
        val again = SystemClock.elapsedRealtime(); call(); until("the live chat again") { hub.callOn && hub.onScreen }; log("on after ${SystemClock.elapsedRealtime() - again} ms with everything there")
    }

    @Test fun c_overTheLockScreen() {
        assumeTrue(file("france").exists())
        until("the models", 180) { hub.model == ModelState.Ready }
        shell("am start -W -n ${app.packageName}/${MainActivity::class.java.name}"); until("the app") { hub.onScreen }
        until("nothing else to do", 60) { !hub.busy }
        main { hub.newChat() }
        main { hub.send("My secret word is mango. Reply with OK.") }; until("the secret", 120) { hub.messages.size == 2 && !hub.busy }
        val chat = hub.chatId
        shell("locksettings set-pin 1234"); lock()
        call()
        until("the live chat over the lock screen") { hub.callOn && hub.locked }
        until("its screen") { "AssistActivity" in front() }; until("its words") { texts().any { "The phone is locked" in it } }; Thread.sleep(2000); picture("assistant-locked")
        assertTrue(guard.isDeviceLocked); assertTrue("nothing from before", hub.messages.isEmpty() && hub.chatId != chat); assertNull("no notice", TalkService.now)
        texts().let { t -> log("on the lock screen: $t"); assertTrue(t.any { "The phone is locked" in it }); assertFalse(t.any { "mango" in it }) }
        say("france")
        until("the answer", 240) { hub.messages.lastOrNull()?.let { it.role == "assistant" && "Paris" in it.text } == true && hub.callPhase == Hub.CallPhase.Listening }
        // an app waits until the phone is unlocked, and opens then
        say("settings")
        until("asking to unlock", 60) { hub.forUnlocked != null }; log("'${hub.callHeard}' -> ${hub.messages.last().text}")
        assertTrue(guard.isDeviceLocked); assertFalse("com.android.settings" in front())
        Thread.sleep(2500); picture("assistant-asks-for-the-code")
        shell("input text 1234"); shell("input keyevent ENTER")
        until("opening Settings", 60) { "com.android.settings" in front() }
        assertFalse(guard.isDeviceLocked); assertFalse(hub.locked); assertTrue("the chat goes on", hub.callOn)
        main { hub.endCall() }; until("the end") { !hub.callOn }
        // ended there, it leaves nothing open, and the chat from before comes back
        main { hub.openChat(chat) }; until("the chat") { hub.messages.size == 2 }
        lock(); call(); until("over the lock screen again") { hub.callOn && hub.locked }; until("its screen") { "AssistActivity" in front() }
        main { hub.endCall() }
        until("its end") { !hub.locked && "AssistActivity" !in front() && hub.messages.size == 2 }; assertEquals(chat, hub.chatId)
        assertTrue(guard.isDeviceLocked)
        // locked in the middle of it
        shell("input keyevent KEYCODE_WAKEUP"); call(); until("once more") { hub.callOn && hub.locked && "AssistActivity" in front() }; Thread.sleep(1500)
        shell("input keyevent KEYCODE_SLEEP"); until("nothing listens with the screen off") { !hub.callOn && !hub.locked }
    }

    /** Another app that opens the screen gets the app, and nobody listens. */
    @Test fun d_onlyWhenItIsTheAssistant() {
        shell("cmd role remove-role-holder --user 0 android.app.role.ASSISTANT ${app.packageName}"); until("another assistant") { !Assistant.isChosen(app) }
        call(); until("the app") { "MainActivity" in front() }; Thread.sleep(1500); assertFalse(hub.callOn)
        // after a live chat the offer comes, leads to the page, and never comes again
        until("the models", 180) { hub.model == ModelState.Ready && hub.voice == VoiceState.Ready && !hub.busy }
        fun chat() { main { hub.startCall() }; until("a live chat") { hub.callOn }; Thread.sleep(800); main { hub.endCall() }; until("its end") { !hub.callOn } }
        chat(); until("the offer") { "Show me how" in texts() }; Thread.sleep(600); picture("assistant-offer")
        fun AccessibilityNodeInfo.with(t: String): AccessibilityNodeInfo? = if (text?.toString() == t) this else (0 until childCount).firstNotNullOfOrNull { getChild(it)?.with(t) }
        assertTrue(generateSequence(auto.windows.firstNotNullOf { it.root?.with("Show me how") }) { it.parent }.first { it.isClickable }.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        until("the page") { "Thunai isn't this phone's assistant" in texts() }; Thread.sleep(600); picture("assistant-settings")
        chat(); Thread.sleep(1000); assertFalse("Show me how" in texts())
        // Android's own page for it
        main { Assistant.openChoice(app) }; until("Android's page") { "MainActivity" !in front() }; Thread.sleep(1500); log("Android's page: ${front()}, ${texts()}"); picture("assistant-android-page")
    }
}
