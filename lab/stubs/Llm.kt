package com.bspblueprint.aihelper.llm
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URI
data class ChatResult(val code: Int, val promptTokens: Int, val reused: Int, val newTokens: Int, val readMs: Long, val writeMs: Long) {
    val done get() = code == DONE || code == STOPPED
    val tokensPerSecond get() = if (writeMs > 0) newTokens * 1000.0 / writeMs else 0.0
    companion object { const val DONE = 0; const val STOPPED = 1; const val NO_MODEL = -1; const val TOO_LONG = -2; const val FAILED = -3 }
}
/** Stands in for the native part: the same prompt and the same settings, answered by llama.cpp's own server. Without one, every answer is a mark. */
object Llm {
    val urls = mapOf(0 to System.getenv("LFM_URL"), 1 to System.getenv("GEMMA_URL"))
    val calls = java.util.Collections.synchronizedList(mutableListOf<String>())
    @Volatile var stopNow = false
    fun init(d: String, build: String? = null) {}
    fun tids(slot: Int) = IntArray(0)
    fun clocks(cores: List<Int>, ms: Int = 400) = cores.map { 1700 }
    fun sums(cores: List<Int>, warm: Int = 400, ms: Int = 700) = cores.map { 1e9 }
    fun memory(cores: List<Int>, ms: Int = 600) = 8.0
    fun load(slot: Int, path: String, contextTokens: Int, threads: Threads, noThink: Boolean, gpuLayers: Int = 0, lean: Boolean = false) = 0
    fun load(slot: Int, path: String, contextTokens: Int, threads: Int, noThink: Boolean) = 0
    fun gpu(path: String): String? = null
    fun likely(slot: Int, chat: List<Pair<String, String>>, given: IntArray = IntArray(0), n: Int = 24) = IntArray(0)
    fun use(slot: Int, t: Threads) {}
    fun speed(slot: Int, read: Int, write: Int): Speed? = null
    fun warm(slot: Int, start: List<Pair<String, String>>, kept: String = "") = 0
    fun warm(slot: Int, system: String, kept: String = "") = 0
    fun aside(slot: Int) = 0
    fun unload(slot: Int) {}
    fun stop() { stopNow = true }
    fun progress() = 1f
    fun systemInfo() = ""
    private fun gemma(m: List<Pair<String, String>>) = m.joinToString("") { (r, t) -> "<|turn>" + (if (r == "assistant") "model" else r) + "\n" + (if (r == "assistant") t else t.trim(' ', '\t', '\r', '\n')) + "<turn|>\n" } + "<|turn>model\n"
    private fun chatml(m: List<Pair<String, String>>) = m.joinToString("") { (r, t) -> "<|im_start|>$r\n$t<|im_end|>\n" } + "<|im_start|>assistant\n"
    fun chat(slot: Int, messages: List<Pair<String, String>>, maxNew: Int, temp: Float, onText: (String) -> Boolean): ChatResult {
        stopNow = false
        if (maxNew == 0) return ChatResult(0, 0, 0, 0, 0, 0)
        val system = messages.first().second
        calls += when { system == com.bspblueprint.aihelper.agent.Agent.START.first().second -> "agent"; system == com.bspblueprint.aihelper.Prompt.SYSTEM -> "chat"; else -> "other" }
        val base = urls[slot]
        if (base == null) { onText("«model»"); return ChatResult(0, 1, 0, 1, 1, 1) }
        val b = JSONObject().put("prompt", if (slot == 0) chatml(messages) else gemma(messages)).put("n_predict", maxNew).put("temperature", if (temp <= 0) 0.0 else temp.toDouble()).put("top_k", 40).put("top_p", 0.9).put("min_p", 0.0).put("seed", 42)
            .put("repeat_penalty", 1.05).put("repeat_last_n", 64).put("cache_prompt", true).put("stream", true).put("samplers", JSONArray(listOf("penalties", "top_k", "top_p", "temperature")))
        val c = URI("$base/completion").toURL().openConnection(java.net.Proxy.NO_PROXY) as HttpURLConnection
        c.requestMethod = "POST"; c.doOutput = true; c.setRequestProperty("Content-Type", "application/json"); c.readTimeout = 300_000
        c.outputStream.use { it.write(b.toString().toByteArray()) }
        if (c.responseCode != 200) return ChatResult(if ("exceed" in (c.errorStream?.bufferedReader()?.readText() ?: "")) ChatResult.TOO_LONG else ChatResult.FAILED, 0, 0, 0, 0, 0)
        val t0 = System.nanoTime(); var n = 0; var code = 0
        c.inputStream.bufferedReader().use { r ->
            while (true) {
                val l = r.readLine() ?: break
                if (!l.startsWith("data: ")) continue
                val o = JSONObject(l.drop(6)); val s = o.optString("content")
                if (s.isNotEmpty()) { n++; if (!onText(s)) { code = 1; break } }
                if (o.optBoolean("stop")) break
                if (stopNow) { code = 1; break }
            }
        }
        c.disconnect()
        return ChatResult(code, 1, 0, n, 1, (System.nanoTime() - t0) / 1_000_000)
    }
}
