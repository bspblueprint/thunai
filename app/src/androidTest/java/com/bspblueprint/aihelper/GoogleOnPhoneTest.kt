package com.bspblueprint.aihelper

import android.Manifest
import android.app.Application
import android.content.ComponentName
import android.os.Build
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.voice.Came
import com.bspblueprint.aihelper.voice.Ears
import com.bspblueprint.aihelper.voice.GoogleSpeech
import com.bspblueprint.aihelper.voice.GoogleWay
import com.bspblueprint.aihelper.voice.Hearing
import com.bspblueprint.aihelper.voice.PhoneVoice
import com.bspblueprint.aihelper.voice.Recording
import com.bspblueprint.aihelper.voice.Sound
import com.bspblueprint.aihelper.voice.SpeechDetector
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Google's speech to text through Android's own SpeechRecognizer, with [StandInSpeech] in Google's place: what goes to it, what comes back, and Thunai's own engine when it fails. */
@RunWith(AndroidJUnit4::class)
class GoogleOnPhoneTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as Application
    private fun log(s: String) { Log.i("AiHelperTest", "google: $s") }
    private fun shell(c: String) = ParcelFileDescriptor.AutoCloseInputStream(inst.uiAutomation.executeShellCommand(c)).bufferedReader().readText()
    private fun script(s: String) { shell("setprop debug.thunai.speech $s"); assertEquals(s, shell("getprop debug.thunai.speech").trim()) }

    private lateinit var google: GoogleSpeech
    private fun begin(way: GoogleWay) { google = GoogleSpeech(app).apply { standIn = ComponentName(inst.context.packageName, StandInSpeech::class.java.name); standInWay = way } }
    @Before fun allowed() { for (p in listOf(app.packageName, inst.context.packageName)) inst.uiAutomation.grantRuntimePermission(p, Manifest.permission.RECORD_AUDIO) }
    @After fun asBefore() { shell("setprop debug.thunai.speech none") }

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

    private val tape: FloatArray by lazy {
        lateinit var voice: PhoneVoice; inst.runOnMainSync { voice = PhoneVoice(app) }
        val f = File(app.cacheDir, "google.wav"); f.delete()
        runBlocking { assertTrue(voice.look()); assertNull(voice.toFile("What is the difference between a device tree and a board file?", f)) }
        FloatArray(8000) + Recording.read(f)
    }

    private inner class Own : Ears {
        var asked = 0; var longest = 0
        override val detector = SpeechDetector(app.assets)
        override val live = true
        override suspend fun hear(sound: FloatArray, pause: Boolean, left: Boolean): String? { if (left) return null; asked++; longest = maxOf(longest, sound.size); return "own words" }
    }
    private fun hear(own: Own, hints: List<String> = emptyList(), speech: FloatArray = tape): Pair<Hearing, String> = runBlocking {
        val shown = mutableListOf<String>()
        val h = Hearing(own, Tape(speech), google = { piece -> google.follow("en-IN", hints, piece) })
        val text = h.run(onText = { shown += it })
        log("'$text' ${h.waitedMs} ms after the end, by Google ${h.byGoogle}, failed ${h.googleFailed}, shown $shown, own engine asked ${own.asked} times"); own.detector.release()
        h to text
    }

    /** All that was said goes to the engine on the phone, and its words are shown and taken. */
    @Test fun theEngineOnThePhoneGetsTheSound() {
        assumeTrue(Build.VERSION.SDK_INT >= 33); begin(GoogleWay.OnPhone)
        script("ready,s8000,begin,p=what_is,all,r=\$n:\$l:\$t:\$h")
        val own = Own(); val (h, text) = hear(own, listOf("Claude Duet", "WhatsApp"))
        assertTrue(text, h.byGoogle); assertEquals("Thunai's own had nothing to do", 0, own.asked)
        val (tenths, loud, language, hints) = text.split(":")
        // from a little before the first word to the pause that ends the question
        assertTrue(text, tenths.toInt() * 1600 in tape.size - 8000..tape.size + 24000)
        assertEquals("loud", loud); assertEquals("en-IN", language); assertEquals("2", hints)
        assertTrue("${h.waitedMs} ms", h.waitedMs < 2000)
    }

    /** Whatever goes wrong, Thunai's own engine hears the whole question from the same sound. */
    @Test fun nothingIsLostWhenItFails() {
        assumeTrue(Build.VERSION.SDK_INT >= 33); begin(GoogleWay.OnPhone)
        for ((what, error) in listOf("e13" to 13, "ready,begin,s16000,p=what_is_the,e5" to 5, "ready,all,w9000" to 0, "ready,begin,all,e7" to 7)) {
            script(what)
            val own = Own(); val t = SystemClock.elapsedRealtime(); val (h, text) = hear(own)
            assertEquals(what, "own words", text); assertFalse(h.byGoogle); assertEquals(what, error, h.googleFailed)
            assertTrue("$what: the whole question, ${own.longest} of ${tape.size}", own.longest > tape.size - 24000)
            assertTrue("$what: ${SystemClock.elapsedRealtime() - t} ms", h.waitedMs < 3500)
        }
    }

    /** It thought that the question was over, but it went on. */
    @Test fun aQuestionInTwoPartsIsHeardWhole() {
        assumeTrue(Build.VERSION.SDK_INT >= 33); begin(GoogleWay.OnPhone)
        script("ready,begin,s16000,end,r=part_one;ready,begin,all,r=part_two")
        val own = Own(); val (h, text) = hear(own)
        assertTrue(h.byGoogle); assertEquals("part_one part_two", text); assertEquals(0, own.asked)
    }

    /** Where Google's app listens by itself. */
    @Test fun googlesAppListensByItself() {
        begin(GoogleWay.Online)
        fun ask(stopAfter: Long? = null) = runBlocking {
            val shown = mutableListOf<String>(); var ended = false
            val m = google.byApp("ta-IN")
            val came = async { m.hear({}, { ended = true }, { shown += it }) }
            if (stopAfter != null) { delay(stopAfter); m.stop() }
            came.await().also { log("$it, shown $shown, ended $ended, ${m.tookMs} ms"); } to shown
        }
        script("ready,w200,begin,p=open_cloud,w200,end,w300,r=open_cloud_duet:\$t|open_claude_duet")
        assertEquals(Came.Words(listOf("open_cloud_duet:ta-IN", "open_claude_duet")) to listOf("open_cloud"), ask())
        script("ready,w300,e6"); assertEquals(Came.Nothing, ask().first)
        script("ready,begin,p=what_is_the,w200,e2"); assertEquals(Came.Broke("what_is_the", over = false, spoke = true, error = SpeechRecognizer.ERROR_NETWORK), ask().first)
        // the internet is slow: what it had until then counts, because nothing more is said
        script("ready,begin,p=open_settings,end,w9000"); assertEquals(Came.Words(listOf("open_settings")), ask().first)
        script("w9000"); assertEquals(Came.Broke("", over = false, spoke = false, error = 0), ask().first)
        script("e8;ready,begin,r=the_second_time"); assertEquals(Came.Words(listOf("the_second_time")), ask().first)
        script("ready,begin,p=stop,w9000"); assertEquals(Came.Words(listOf("stopped")), ask(stopAfter = 800).first)
    }

    /** What this phone has, for the log. */
    @Test fun whatIsHere() { val g = GoogleSpeech(app); inst.runOnMainSync { g.look() }; Thread.sleep(3000); log("${Build.MODEL}, Android ${Build.VERSION.RELEASE}: ${g.way}, ${g.packs}") }
}
