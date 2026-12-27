package com.bspblueprint.aihelper.llm
import java.io.File
data class Turn(val role: String, val text: String, val photo: String? = null)
object Lite {
    var counts = false
    fun speed(): Speed? = null
    var tids = IntArray(0)
    val loaded = false
    fun load(path: String, cache: File, way: Way, contextTokens: Int, photosOnGpu: Boolean = false): String? = "none here"
    fun reason(t: Throwable) = t.message ?: ""
    fun unload() {}; fun stop() {}
    fun ready(history: List<Turn>, maxNew: Int, temp: Float) {}
    fun chat(turns: List<Turn>, maxNew: Int, temp: Float, onText: (String) -> Boolean): ChatResult = ChatResult(ChatResult.FAILED, 0, 0, 0, 0, 0)
    fun words(s: CharSequence) = Regex("\\S+").findAll(s).count()
}
