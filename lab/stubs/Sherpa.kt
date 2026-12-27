package com.k2fsa.sherpa.onnx
import android.content.res.AssetManager
data class FeatureConfig(val sampleRate: Int = 0, val featureDim: Int = 0)
data class OfflineWhisperModelConfig(val encoder: String = "", val decoder: String = "", val language: String = "")
data class OfflineTransducerModelConfig(val encoder: String = "", val decoder: String = "", val joiner: String = "")
data class OfflineModelConfig(val whisper: OfflineWhisperModelConfig = OfflineWhisperModelConfig(), val transducer: OfflineTransducerModelConfig = OfflineTransducerModelConfig(), val tokens: String = "", val modelType: String = "", val numThreads: Int = 1, val provider: String = "cpu")
data class OfflineRecognizerConfig(val featConfig: FeatureConfig = FeatureConfig(), val modelConfig: OfflineModelConfig = OfflineModelConfig(), val blankPenalty: Float = 0f)
class OfflineStream { fun acceptWaveform(s: FloatArray, r: Int) {}; fun release() {} }
class R1(val text: String)
class OfflineRecognizer(assets: AssetManager? = null, config: OfflineRecognizerConfig) { fun createStream() = OfflineStream(); fun decode(s: OfflineStream) {}; fun getResult(s: OfflineStream) = R1(""); fun release() {} }
data class SileroVadModelConfig(val model: String = "", val threshold: Float = 0f, val minSilenceDuration: Float = 0f, val minSpeechDuration: Float = 0f, val windowSize: Int = 512, val maxSpeechDuration: Float = 0f)
data class VadModelConfig(val s: SileroVadModelConfig)
class Vad(a: AssetManager?, c: VadModelConfig) { fun reset() {}; fun acceptWaveform(f: FloatArray) {}; fun isSpeechDetected() = false; fun empty() = true; fun pop() {}; fun release() {} }
