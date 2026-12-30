package com.bspblueprint.aihelper.voice

import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineNemoEncDecCtcModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import java.io.File

/** What is spoken in the live chat: picked with the button there, or heard. */
enum class Speaks(val id: String, val label: String) {
    Auto("auto", "Auto"), Tamil("ta", "தமிழ்"), English("en", "English");

    val next get() = entries[(ordinal + 1) % entries.size]

    companion object { fun of(id: String?) = entries.firstOrNull { it.id == id } ?: Auto }
}

/**
 * IndicConformer Tamil by AI4Bharat (MIT), 8-bit, in the form for sherpa-onnx. It writes everything in Tamil letters, the English words in between too.
 * Why this one: see "Speech to text" in the README.
 */
object TamilFiles {
    /** The folder of its files. "tamil" held the model that was used until the end of December 2026, see [OLD]. */
    const val KEY = "tamil-ctc"
    /** The folder of SraVaani 1.5, which needed far more memory. */
    const val OLD = "tamil"
    private const val FROM = "https://huggingface.co/vimora/voice-models/resolve/90aa3160c2509c0c550d1105f95ddbf95a2a8ceb/sherpa-onnx-indicconformer-ta-ctc-int8/"
    /** Name to size, the biggest first. */
    val files = mapOf("model.int8.onnx" to 137_677_605L, "tokens.txt" to 3_042L)
    val bytes = files.values.sum()
    fun url(name: String) = FROM + name
    fun missing(dir: File): List<String> = files.filter { (name, size) -> File(dir, name).length() != size }.keys.toList()
    fun ready(dir: File) = missing(dir).isEmpty()
}

/** Tells Tamil from English by the letters of a text. */
object WhichTongue {
    /** True when enough of the letters are Tamil ones: a Tamil sentence can hold many English words, an English one has no Tamil letters. */
    fun isTamil(text: String): Boolean {
        val tamil = text.count { it in '\u0B80'..'\u0BFF' }; val latin = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        return tamil > 0 && tamil * 5 >= tamil + latin
    }
    fun hasWords(text: String) = text.any(Char::isLetter)
}

/** Turns speech into text. [pause] is true when the speaker has paused or is done. */
interface Ears {
    val detector: SpeechDetector
    /** Whether it is quick enough to show words during the speech. */
    val live: Boolean
    /** With [left], English is left to Google's engine, which hears the same words: null says that it was English. */
    suspend fun hear(sound: FloatArray, pause: Boolean, left: Boolean = false): String?
}

/**
 * Hears English and Tamil. Which one it was is told by what both models write of the same sound, see [TongueRule]. English is then left to the English model,
 * which is far better at it, and Tamil to the Tamil one, which only writes Tamil letters. A decision made on the first seconds is looked at again with all
 * of the sentence, when more of it has come.
 */
class TwoTongues(
    private val speaks: () -> Speaks,
    private val rule: TongueRule,
    private val english: (FloatArray) -> String,
    /** Null when it isn't loaded. With true it is waited for. */
    private val tamil: suspend (Boolean) -> ((FloatArray) -> String)?,
) {
    private var isTamil: Boolean? = null
    private var checked = 0

    /** See [Ears.hear]. */
    suspend fun hear(sound: FloatArray, pause: Boolean, left: Boolean = false): String? {
        // a new sentence
        if (sound.size < checked) { isTamil = null; checked = 0 }
        val how = speaks()
        if (how == Speaks.English) return if (left) null else english(sound)
        val look = how == Speaks.Tamil || when (isTamil) {
            true -> true
            null -> pause || sound.size >= checked + FIRST
            false -> pause && (checked * 4 < sound.size * 3 || checked < SURE && sound.size >= checked + MORE) || checked < SURE && sound.size >= checked + AGAIN
        }
        val t = if (look) tamil(pause) else null
        // what the English model wrote of all of it, so that it isn't asked twice
        var whole: String? = null
        if (t != null) {
            if (how == Speaks.Tamil) return HeardText.fix(t(sound))
            // while the words still come, the last seconds are enough to see whether a long English sentence has turned Tamil
            val part = if (isTamil == false && !pause && sound.size > TAIL) sound.copyOfRange(sound.size - TAIL, sound.size) else sound
            var text = t(part)
            checked = sound.size
            if (WhichTongue.hasWords(text)) {
                val other = english(part)
                if (part === sound) whole = other
                isTamil = rule.isTamil(text, other)
            }
            if (isTamil == true) { if (part.size < sound.size) text = t(sound); return HeardText.fix(text) }
        }
        // rather nothing for a moment than English words made of Tamil sounds
        if (isTamil == null && !pause && tamil(false) != null) return ""
        return if (left) null else whole ?: english(sound)
    }

    companion object {
        private const val RATE = 16000
        /** The language is told from this much speech. When that sounded English, it is looked at again each [AGAIN], until [SURE]. */
        const val FIRST = RATE * 6 / 5
        private const val AGAIN = RATE * 9 / 10
        /** So much more of a short sentence is worth another look when it is over. */
        private const val MORE = RATE * 3 / 10
        private const val SURE = RATE * 27 / 10
        private const val TAIL = RATE * 4
    }
}

/** The Tamil model. It is only there during a live chat. */
class TamilListener(dir: File, threads: Int) {
    private val recognizer = OfflineRecognizer(
        config = OfflineRecognizerConfig(
            featConfig = FeatureConfig(sampleRate = 16000, featureDim = 80),
            modelConfig = OfflineModelConfig(
                nemo = OfflineNemoEncDecCtcModelConfig(model = model(dir).path),
                tokens = File(dir, "tokens.txt").path, numThreads = threads,
                provider = "cpu:${settings(dir).path}",
            ),
        ),
    )

    fun transcribe(samples: FloatArray): String {
        val stream = recognizer.createStream()
        try {
            stream.acceptWaveform(samples, 16000)
            recognizer.decode(stream)
            return recognizer.getResult(stream).text.trim()
        } finally { stream.release() }
    }

    fun release() = recognizer.release()

    // the first sentence then doesn't wait until the weights have been read from the file
    init { transcribe(FloatArray(16000)) }

    companion object {
        /** What Android must have free. It takes about 80 MB of its own for a usual sentence and 240 MB for one of 25 seconds, and reads 115 MB from its file. */
        const val NEEDS = 200_000_000L

        /** The model in the form that leaves its weights where they are. It is made once, in less than a second. */
        private fun model(dir: File): File {
            val whole = File(dir, "model.int8.onnx"); val slim = File(dir, SLIM)
            if (!slim.isFile) try { SlimModel.write(whole, slim) } catch (e: Exception) { Log.w("AiHelper", "slim Tamil model", e); return whole }
            return slim
        }

        /**
         * What sherpa-onnx passes on to ONNX Runtime. Without an arena the memory for a long sentence is given back after it. Without "prepacking" the
         * weights are used as they stand in the file: Android counts those pages as free, because it can take them back and read them again.
         */
        private fun settings(dir: File) = File(dir, "settings.txt").apply { writeText("EnableCpuMemArena=0\nEnableMemPattern=0\nSessionConfig.session.disable_prepacking=1\n") }

        /** Belongs to this very file of the model, see [TamilFiles]: with another one it needs another name. */
        private const val SLIM = "model.slim-indic.onnx"
    }
}
