package com.bspblueprint.aihelper.voice

import android.Manifest
import android.annotation.TargetApi
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.media.AudioFormat
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.speech.ModelDownloadListener
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognitionSupport
import android.speech.RecognitionSupportCallback
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.bspblueprint.aihelper.BuildConfig
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.IOException
import java.util.Locale
import kotlin.concurrent.thread
import kotlin.math.pow

/** Where Google's speech to text works for Thunai. */
enum class GoogleWay {
    /** An engine on the phone itself. It gets the sound that Thunai records, and the voice doesn't leave the phone. */
    OnPhone,
    /** Google's app, which records by itself and sends the voice to Google. */
    Online,
    None;

    companion object {
        /**
         * [onPhone]: Android has an engine that works on the phone. From Android 13 on (33) it takes sound from an app, so that Thunai's own engine can still
         * hear the same words when Google's fails. A phone that has such an engine, and any phone by Google, never sends the voice out.
         */
        fun of(sdk: Int, onPhone: Boolean, byGoogle: Boolean, hasApp: Boolean): GoogleWay = when {
            onPhone && sdk >= 33 -> OnPhone
            onPhone || byGoogle || !hasApp -> None
            else -> Online
        }
    }
}

/** The languages that the engine on the phone knows, by their tags. */
data class Packs(val here: List<String> = emptyList(), val toGet: List<String> = emptyList()) {
    /** The one to listen in, "en-IN" before other kinds of English. Null when there is none on the phone. */
    fun of(language: String): String? = best(here, language)
    /** What could be downloaded, if that is better than what is there. */
    fun better(language: String): String? = best(toGet, language)?.takeIf { it == wanted(language) || of(language) == null }?.takeIf { it != of(language) }

    companion object {
        private fun wanted(language: String) = "$language-IN"
        private fun best(all: List<String>, language: String): String? {
            val fit = all.map { it.replace('_', '-') }.filter { it.substringBefore('-').equals(language, ignoreCase = true) }
            return fit.firstOrNull { it.equals(wanted(language), true) } ?: fit.firstOrNull { it.equals("$language-US", true) } ?: fit.firstOrNull { it.equals("$language-GB", true) } ?: fit.firstOrNull()
        }
    }
}

/** What Google's app came back with, where it records by itself. */
sealed interface Came {
    /** What was said, the likeliest first. */
    data class Words(val all: List<String>) : Came
    data object Nothing : Came
    /** It failed. [soFar] are the words that had come, [over] whether the speaker had finished, [spoke] whether anything was said. */
    data class Broke(val soFar: String, val over: Boolean, val spoke: Boolean, val error: Int) : Came
}

/** Something that listens and can be told that the question is over. */
interface Listens { fun stop() }

/**
 * Google's speech to text, for the words that Thunai's own engine gets wrong. On a phone with an engine of its own (a Pixel) it works on the phone; on others it
 * is Google's app, over the internet. Thunai's own engine hears whenever this one can't. See "Google's speech to text" in docs/google-speech.md.
 */
class GoogleSpeech(private val app: Context) {
    private val main = Handler(Looper.getMainLooper())
    /** Tests put another service here, which answers as Google's would. */
    internal var standIn: ComponentName? = null
    internal var standInWay: GoogleWay? = null

    private val service: ComponentName? by lazy {
        val all = runCatching { app.packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0) }.getOrDefault(emptyList()).map { ComponentName(it.serviceInfo.packageName, it.serviceInfo.name) }
        BY_GOOGLE.firstNotNullOfOrNull { p -> all.firstOrNull { it.packageName == p } }
    }
    val way: GoogleWay get() = standInWay ?: found
    private val found by lazy {
        // the test phones' other tests are about Thunai's own speech to text
        if (BuildConfig.DEBUG && runCatching { ProcessBuilder("getprop", "debug.thunai.google").start().inputStream.bufferedReader().readText().trim() }.getOrNull() == "off") return@lazy GoogleWay.None
        val onPhone = Build.VERSION.SDK_INT >= 31 && runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(app) }.getOrDefault(false) && staysHere()
        GoogleWay.of(Build.VERSION.SDK_INT, onPhone, Build.MANUFACTURER.equals("Google", ignoreCase = true) && Build.MODEL.startsWith("Pixel"), service != null).also { Log.i("AiHelper", "Google's speech to text: $it, ${service?.packageName}") }
    }

    /** Android has an engine "on the phone", but it could use the internet. */
    var refused = false; private set

    /**
     * Whether Android's engine on the phone has no way to the internet of its own: its app must not hold the permission for it. Some of Google's engines are called
     * "on the phone" and still send the voice out when a language is missing (seen with com.google.android.tts on Android 15), so Android's word isn't enough.
     */
    private fun staysHere(): Boolean = runCatching {
        val id = Resources.getSystem().getIdentifier("config_defaultOnDeviceSpeechRecognitionService", "string", "android")
        val p = ComponentName.unflattenFromString(Resources.getSystem().getString(id))!!.packageName
        // an app that can't be seen gives an error here, and so isn't trusted
        val asks = app.packageManager.getPackageInfo(p, PackageManager.GET_PERMISSIONS).requestedPermissions.orEmpty()
        val out = Manifest.permission.INTERNET in asks || app.packageManager.checkPermission(Manifest.permission.INTERNET, p) == PackageManager.PERMISSION_GRANTED
        Log.i("AiHelper", "Speech to text on the phone: $p, ${if (out) "could use the internet, so it isn't used" else "has no internet"}"); refused = out; !out
    }.getOrElse { Log.w("AiHelper", "speech to text on the phone", it); false }

    /** The languages on the phone. Null until Android has told. */
    var packs by mutableStateOf<Packs?>(null); private set
    /** How far the download of a language is, 0 to 100, or null when none is under way. */
    var getting by mutableStateOf<Int?>(null); private set
    /** Why it failed, when it failed last. */
    var failure: String? = null; private set
    /** How the last words were heard, for Settings. */
    var last by mutableStateOf<String?>(null); private set

    /** Whether it has heard something since the app began. */
    var hears by mutableStateOf(false); private set
    private var failures = 0
    /** Until then Thunai's own engine hears, because this one has just failed. */
    private var restsUntil = 0L
    val rests get() = SystemClock.elapsedRealtime() < restsUntil

    fun worked(ms: Long?) {
        failures = 0; restsUntil = 0; hears = true; failure = null
        last = "Google heard you" + (ms?.let { ", %.1f seconds after you stopped".format(it / 1000.0) } ?: "") }
    /** [error] is one of SpeechRecognizer's, or 0 when nothing came. A network that is gone is tried again after a minute; anything else after two more tries. */
    fun failed(error: Int) {
        failures++; failure = why(error)
        last = "Thunai's own engine heard you. Google: ${why(error)}"
        Log.w("AiHelper", "Google's speech to text: ${why(error)} ($error)")
        if (error in NETWORK && way == GoogleWay.Online) restsUntil = SystemClock.elapsedRealtime() + 60_000 else if (failures >= 3 || error in STAYS) restsUntil = SystemClock.elapsedRealtime() + 10 * 60_000
        if (error in NO_LANGUAGE) look()
    }
    fun tryAgain() { failures = 0; restsUntil = 0; failure = null }

    private fun recognizer(): SpeechRecognizer =
        if (standIn == null && way == GoogleWay.OnPhone && Build.VERSION.SDK_INT >= 31) SpeechRecognizer.createOnDeviceSpeechRecognizer(app)
        else SpeechRecognizer.createSpeechRecognizer(app, standIn ?: service!!)

    /** What to listen in on the phone, or null when Google has nothing for [language] there. English is tried in any case: not each engine tells what it has. */
    fun tag(language: String): String? = packs?.of(language) ?: if (language == "en") "en-IN" else null

    private fun ask(language: String) = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
        .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
        .putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, app.packageName)
        .apply { if (way == GoogleWay.OnPhone) putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true) }

    /** Looks which languages are on the phone. */
    fun look() {
        if (way != GoogleWay.OnPhone || Build.VERSION.SDK_INT < 33) return
        main.post {
            val r = runCatching { recognizer() }.getOrNull() ?: return@post
            val over = Runnable { r.destroy() }
            fun done(p: Packs) { if (main.hasCallbacks(over)) { main.removeCallbacks(over); over.run(); packs = p; Log.i("AiHelper", "Google's languages on the phone: ${p.here}, to download: ${p.toGet.filter { it.startsWith("en") || it.startsWith("ta") }}") } }
            main.postDelayed(over, 10_000)
            runCatching {
                r.checkRecognitionSupport(ask("en-IN"), app.mainExecutor, object : RecognitionSupportCallback {
                    override fun onSupportResult(s: RecognitionSupport) = done(Packs(s.installedOnDeviceLanguages, s.supportedOnDeviceLanguages + s.pendingOnDeviceLanguages))
                    // some tell only at the second time. One that doesn't tell at all is tried, and Thunai's own engine hears if that fails
                    override fun onError(error: Int) { main.postDelayed({ done(Packs(listOf("en-IN"))) }, 4000) }
                })
            }.onFailure { done(Packs(listOf("en-IN"))) }
        }
    }

    /** Asks Android to download a language for the engine on the phone. Android may ask the user first. */
    @TargetApi(33)
    fun download(language: String) {
        val tag = packs?.better(language) ?: return
        val r = recognizer(); getting = 0
        var open = true
        fun over() { if (!open) return; open = false; getting = null; main.post { r.destroy() }; look() }
        // not each version of the engine tells how the download goes
        fun watch(before: Int?) { main.postDelayed({ if (open) { if (getting == before) { last = "Android hasn't said that it downloads Google's language. If it doesn't come, search for \u201cspeech recognition\u201d in the phone's settings"; tryAgain(); over() } else watch(getting) } }, 90_000) }
        watch(0)
        try {
            if (Build.VERSION.SDK_INT >= 34) r.triggerModelDownload(ask(tag), app.mainExecutor, object : ModelDownloadListener {
                override fun onProgress(completedPercent: Int) { getting = completedPercent }
                override fun onSuccess() { tryAgain(); over() }
                // it comes later, for example over Wi-Fi
                override fun onScheduled() { last = "Android downloads Google's language later"; over() }
                override fun onError(error: Int) { last = "The download failed: ${why(error)}"; over() }
            }) else r.triggerModelDownload(ask(tag))
        } catch (e: Exception) { Log.w("AiHelper", "language download", e); last = "Android didn't begin the download"; over() }
    }

    /**
     * Follows one spoken question with the engine on the phone. [piece] gives the recorded sound from a place on. [hints] are words that are likely, such as the
     * names of the apps: they go to the engine on the phone only.
     */
    fun follow(language: String, hints: List<String>, piece: (from: Int, max: Int) -> ShortArray) = Following(language, hints, piece)

    inner class Following internal constructor(private val language: String, private val hints: List<String>, private val piece: (Int, Int) -> ShortArray) {
        /** The words so far. */
        val text: String get() = (done + " " + partial).trim()
        /** False once it has failed: Thunai's own engine then hears it all. */
        @Volatile var going = true; private set
        private var error = 0
        @Volatile private var done = ""
        @Volatile private var partial = ""
        /** What else the last part could have been. */
        @Volatile private var others = emptyList<String>()
        @Volatile private var ended = false
        /** How much sound it has got, and how much of it belongs to parts that are finished. */
        @Volatile private var fed = 0
        @Volatile private var heardTo = 0
        private var session: Session? = null
        private var began = false

        /** Called again and again: begins with the first speech, at [from], and once more when someone goes on after Google thought that the question was over. */
        fun look(from: Int, lastSpeech: Int) {
            if (!going || ended || session != null) return
            if (!began) { began = true; begin(from) } else if (lastSpeech > heardTo + SHORT) begin(heardTo)
        }

        private fun begin(from: Int) { fed = from; session = Session(from).also { s -> main.post { s.start() } } }

        /** The question is over at [lastSpeech]. Gives what was said, the likeliest first, or null when Google's engine didn't get it. */
        suspend fun finish(lastSpeech: Int): List<String>? {
            ended = true
            val s = session
            if (s != null) {
                if (withTimeoutOrNull(WAIT_MS) { s.over.await() } == null) fail(0)
            } else if (going && (!began || lastSpeech > heardTo + SHORT)) fail(0)
            if (!going || done.isEmpty()) { if (going) fail(SpeechRecognizer.ERROR_NO_MATCH); return null }
            return if (others.isEmpty()) listOf(done) else others
        }
        val why get() = error

        fun cancel() { ended = true; session?.let { s -> main.post { s.close() } }; session = null }

        private fun fail(code: Int) { if (!going) return; error = code; going = false; session?.let { s -> main.post { s.close() } }; session = null }

        private inner class Session(private val from: Int) : RecognitionListener {
            val over = CompletableDeferred<Unit>()
            private var r: SpeechRecognizer? = null
            private var closed = false
            @Volatile private var pumping = true
            private var endAt = -1

            fun start() {
                if (closed) return
                try {
                    val pipe = ParcelFileDescriptor.createPipe()
                    val ask = ask(language).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE, pipe[0]).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT, 1)
                        .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING, AudioFormat.ENCODING_PCM_16BIT).putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE, RATE)
                        .putExtra(RecognizerIntent.EXTRA_SEGMENTED_SESSION, RecognizerIntent.EXTRA_AUDIO_SOURCE)
                    if (hints.isNotEmpty()) ask.putStringArrayListExtra(RecognizerIntent.EXTRA_BIASING_STRINGS, ArrayList(hints))
                    r = recognizer().also { it.setRecognitionListener(this); it.startListening(ask) }
                    thread(name = "to Google's engine") { ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { pump(it) }; runCatching { pipe[0].close() } }
                } catch (e: Exception) { Log.w("AiHelper", "Google's engine", e); end(SpeechRecognizer.ERROR_CLIENT) }
            }

            /** The recorded sound, as it comes. What was said before it began goes in quicker, but not all at once: the engine's buffer is small. */
            private fun pump(out: ParcelFileDescriptor.AutoCloseOutputStream) {
                var at = from
                try {
                    while (pumping) {
                        val last = ended
                        val s = piece(at, STEP)
                        if (s.isEmpty()) { if (last) break; Thread.sleep(10); continue }
                        val b = ByteArray(s.size * 2)
                        for (i in s.indices) { b[2 * i] = s[i].toByte(); b[2 * i + 1] = (s[i].toInt() shr 8).toByte() }
                        out.write(b); at += s.size; fed = at
                        Thread.sleep(s.size * 1000L / RATE / QUICKER)
                    }
                    // some silence, so that the last word isn't cut
                    if (pumping) out.write(ByteArray(RATE / 2))
                } catch (e: IOException) { /* the engine has what it wants */ }
            }

            private fun letGo() { pumping = false; r?.let { x -> r = null; runCatching { x.cancel() }; runCatching { x.destroy() } } }
            fun close() { closed = true; letGo() }

            /** This part is finished, well or not. */
            private fun end(code: Int?) {
                if (over.isCompleted) return
                heardTo = if (endAt >= 0) endAt else fed
                close()
                if (session === this) session = null
                // silence after what it has already heard is no failure
                if (code != null && !(code in SILENCE && done.isNotEmpty())) { error = code; going = false }
                over.complete(Unit)
            }

            private fun take(b: Bundle?) {
                // some engines give no result at the end, only the words before it
                val all = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().map { it.trim() }.filter { it.isNotEmpty() }.ifEmpty { listOf(partial).filter { it.isNotEmpty() } }
                partial = ""
                if (all.isEmpty()) return
                others = if (done.isEmpty()) all else all.map { "$done $it" }
                done = others.first()
            }

            override fun onPartialResults(b: Bundle?) { b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }?.let { partial = it } }
            override fun onResults(b: Bundle?) { take(b); end(null) }
            override fun onSegmentResults(b: Bundle) { take(b); heardTo = fed }
            override fun onEndOfSegmentedSession() = end(null)
            override fun onError(error: Int) = end(error)
            override fun onEndOfSpeech() { endAt = fed }
            override fun onBeginningOfSpeech() { endAt = -1 }
            override fun onReadyForSpeech(b: Bundle?) {}
            override fun onRmsChanged(v: Float) {}
            override fun onBufferReceived(b: ByteArray?) {}
            override fun onEvent(type: Int, b: Bundle?) {}
        }
    }

    /** Lets Google's app listen by itself, over the internet. The microphone must be free, and allowed. */
    fun byApp(language: String) = ByApp(language)

    inner class ByApp internal constructor(private val language: String) : Listens {
        private val came = CompletableDeferred<Came>()
        private var r: SpeechRecognizer? = null
        private var partial = ""
        private var ready = false
        private var spoke = false
        private var over = false
        /** When the speaker was done. */
        private var overAt = 0L
        /** How long the words took after that. */
        var tookMs: Long? = null; private set
        private var tries = 0
        /** Whether it was told to stop. */
        var stopped = false; private set

        private val late = Runnable { broke(if (ready) SpeechRecognizer.ERROR_NETWORK_TIMEOUT else 0) }
        private fun broke(error: Int) { if (partial.isNotEmpty() && over) came.complete(Came.Words(listOf(partial))) else came.complete(Came.Broke(partial, over, spoke, error)) }

        suspend fun hear(onLevel: (Float) -> Unit, onEnd: () -> Unit, onText: (String) -> Unit): Came = withContext(Dispatchers.Main.immediate) {
            try { start(onLevel, onEnd, onText); came.await() } finally {
                withContext(NonCancellable) { main.removeCallbacks(late); r?.let { x -> r = null; runCatching { x.cancel() }; runCatching { x.destroy() } } }
            }
        }

        private fun start(onLevel: (Float) -> Unit, onEnd: () -> Unit, onText: (String) -> Unit) {
            main.removeCallbacks(late); main.postDelayed(late, READY_MS)
            try {
                r = recognizer().also {
                    it.setRecognitionListener(object : RecognitionListener {
                        private fun words(b: Bundle?) = b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty().map { w -> w.trim() }.filter { w -> w.isNotEmpty() }
                        override fun onReadyForSpeech(b: Bundle?) { ready = true; main.removeCallbacks(late); main.postDelayed(late, LONGEST_MS) }
                        override fun onBeginningOfSpeech() { spoke = true }
                        override fun onRmsChanged(v: Float) = onLevel(level(v))
                        override fun onPartialResults(b: Bundle?) { words(b).firstOrNull()?.let { w -> spoke = true; partial = w; onText(w) } }
                        override fun onEndOfSpeech() { finished(onEnd) }
                        override fun onResults(b: Bundle?) {
                            if (overAt > 0) tookMs = SystemClock.elapsedRealtime() - overAt
                            val all = words(b).ifEmpty { listOf(partial).filter { p -> p.isNotEmpty() } }
                            came.complete(if (all.isEmpty()) Came.Nothing else Came.Words(all))
                        }
                        override fun onError(error: Int) {
                            if (came.isCompleted) return
                            // it hasn't let go of the last question yet, or Android has closed the way to it with that question
                            if ((error in BUSY || error == DISCONNECTED) && !ready && tries++ < 2) {
                                r?.destroy()
                                main.postDelayed({ if (r != null && !came.isCompleted) start(onLevel, onEnd, onText) }, 300); return
                            }
                            if (error in SILENCE) came.complete(if (partial.isEmpty()) Came.Nothing else Came.Words(listOf(partial))) else broke(error)
                        }
                        override fun onBufferReceived(b: ByteArray?) {}
                        override fun onEvent(type: Int, b: Bundle?) {}
                    })
                    it.startListening(ask(language))
                }
            } catch (e: Exception) { Log.w("AiHelper", "Google's app", e); came.complete(Came.Broke("", over = false, spoke = false, error = SpeechRecognizer.ERROR_CLIENT)) }
        }

        private fun finished(onEnd: () -> Unit) {
            if (over) return
            over = true; overAt = SystemClock.elapsedRealtime(); onEnd()
            main.removeCallbacks(late); main.postDelayed(late, WAIT_MS * 2)
        }

        /** Ends the recording; what was said still comes. */
        override fun stop() { stopped = true; main.post { if (!came.isCompleted) { over = true; runCatching { r?.stopListening() }; main.removeCallbacks(late); main.postDelayed({ if (!spoke) came.complete(Came.Nothing) else broke(0) }, if (spoke) WAIT_MS else 300) } } }
    }

    companion object {
        private const val RATE = 16000
        /** A tenth of a second at a time, and at most this many times as quick as it was said. */
        private const val STEP = RATE / 10
        private const val QUICKER = 4
        /** Less speech than this after the end is the tail of the last word. */
        private const val SHORT = RATE * 3 / 10
        /** Waiting longer for the words is worse than what Thunai's own engine makes of them. */
        private const val WAIT_MS = 2500L
        private const val READY_MS = 3000L
        /** Google's app ends a question by itself long before. */
        private const val LONGEST_MS = 60_000L
        /** Google's app, and Google's speech services. */
        private val BY_GOOGLE = listOf("com.google.android.googlequicksearchbox", "com.google.android.tts")

        /** SpeechRecognizer.ERROR_SERVER_DISCONNECTED, from Android 12 on. */
        private const val DISCONNECTED = 11
        private val NETWORK = setOf(SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT, SpeechRecognizer.ERROR_SERVER, DISCONNECTED)
        private val SILENCE = setOf(SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
        private val BUSY = setOf(SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT)
        private val NO_LANGUAGE = setOf(12, 13)
        /** Trying again at once doesn't help. */
        private val STAYS = NO_LANGUAGE + SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS

        fun why(error: Int): String = when (error) {
            0 -> "it didn't answer in time"
            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "the internet broke off"
            SpeechRecognizer.ERROR_SERVER, DISCONNECTED -> "its server didn't answer"
            SpeechRecognizer.ERROR_AUDIO -> "it got no sound"
            SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "it made out no words"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY, 10 -> "it was busy"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "the Google app isn't allowed to use the microphone"
            12, 13 -> "the language isn't on this phone"
            else -> "it failed (error $error)"
        }

        /** Android tells how loud it is in a kind of dB, from about -2 to 10. The app's pictures want what a recording has, up to about 0.1. */
        fun level(db: Float) = (0.01f * 10f.pow(db / 10f)).coerceIn(0f, 0.12f)
    }
}
