package com.bspblueprint.aihelper

import android.app.Application
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioManager
import android.os.SystemClock
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.voice.PhoneVoice
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicBoolean

/** Thunai's voice follows the phone's volume button: it plays on the media volume, and at zero it says nothing. */
@RunWith(AndroidJUnit4::class)
class VolumeOnPhoneTest {
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as Application
    private val audio = app.getSystemService(AudioManager::class.java)
    private val before = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    private val sentence = "This is a long sentence about the device tree, so that the voice keeps speaking for a few seconds while the test looks at it."

    private fun log(s: String) { Log.i("AiHelperTest", s) }
    private fun waitFor(seconds: Int, ready: () -> Boolean): Boolean { val end = SystemClock.elapsedRealtime() + seconds * 1000L; while (!ready()) { if (SystemClock.elapsedRealtime() > end) return false; Thread.sleep(20) }; return true }
    private fun volume(to: Int) { audio.setStreamVolume(AudioManager.STREAM_MUSIC, to, 0); assertEquals("the test sets the media volume", to, audio.getStreamVolume(AudioManager.STREAM_MUSIC)) }
    /** Sound that plays as speech on the media volume: Thunai's voice. */
    private fun voicePlays() = audio.activePlaybackConfigurations.any { it.audioAttributes.usage == AudioAttributes.USAGE_MEDIA && it.audioAttributes.contentType == AudioAttributes.CONTENT_TYPE_SPEECH }

    private fun phone(): PhoneVoice {
        lateinit var p: PhoneVoice; inst.runOnMainSync { p = PhoneVoice(app) }
        assumeTrue("the test phone has an English voice", runBlocking { p.look() })
        return p
    }

    @After fun back() { audio.setStreamVolume(AudioManager.STREAM_MUSIC, before, 0) }

    @Test fun theVoicePlaysOnTheMediaVolume() {
        val p = phone()
        volume(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 2)
        assertFalse(p.silent())
        val started = AtomicBoolean()
        runBlocking(Dispatchers.Default) {
            val talk = async { p.sayStream(PhoneVoice.sentences(sentence), onFirst = { started.set(true) }) }
            assertTrue("the voice starts", waitFor(30) { started.get() })
            // the volume button changes the media volume while music plays: then it changes the voice's too
            val media = waitFor(5) { audio.isMusicActive }; val seen = waitFor(5) { voicePlays() }
            log("volume: the voice plays on the media volume: $media, as speech with the media's use: $seen. Sounds: ${audio.activePlaybackConfigurations.map { "${it.audioAttributes.usage}/${it.audioAttributes.contentType}" }}")
            p.stop(); talk.await()
            assertTrue("the media volume is the voice's", media)
            assertTrue("the voice plays as speech on the media volume", seen)
        }
    }

    @Test fun atZeroItSaysNothing() {
        val p = phone()
        // the sound of an earlier test may still be closing
        assertTrue("no sound before the test", waitFor(10) { !voicePlays() && !audio.isMusicActive })
        volume(0)
        assertTrue(p.silent())
        val started = AtomicBoolean(); var heard = false
        val took = runBlocking(Dispatchers.Default) {
            val from = SystemClock.elapsedRealtime()
            val talk = async { p.sayStream(PhoneVoice.sentences("$sentence Another sentence. And a third one."), onFirst = { started.set(true) }) }
            while (!talk.isCompleted) { if (voicePlays() || audio.isMusicActive) heard = true; Thread.sleep(20) }
            withTimeout(1000) { talk.await() }
            SystemClock.elapsedRealtime() - from
        }
        log("volume: at zero the answer took $took ms and nothing was said: ${!started.get() && !heard}")
        assertFalse("nothing is said at zero", started.get())
        assertFalse("no sound plays at zero", heard)
        assertTrue("it doesn't wait for a voice that says nothing: $took ms", took < 3000)
        // turned up again, it speaks
        volume(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 2)
        runBlocking(Dispatchers.Default) {
            val talk = async { p.sayStream(PhoneVoice.sentences("It speaks again."), onFirst = { started.set(true) }) }
            assertTrue("turned up again, it speaks", waitFor(30) { started.get() })
            talk.await()
        }
    }

    @Test fun theButtonSetsTheMediaVolumeOnThunaisScreen() {
        val a = inst.startActivitySync(Intent(app, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try { assertEquals("the volume button sets the media volume, also while Thunai is quiet", AudioManager.STREAM_MUSIC, a.volumeControlStream) } finally { inst.runOnMainSync { a.finish() } }
    }
}
