import com.bspblueprint.aihelper.maths.*
import java.io.File
import java.net.URI
import java.net.http.*
import java.util.concurrent.*

val http: HttpClient = HttpClient.newHttpClient()
fun esc(s: String) = buildString { append('"'); s.forEach { c -> when { c == '"' -> append("\\\""); c == '\\' -> append("\\\\"); c == '\n' -> append("\\n"); c < ' ' -> append(" "); else -> append(c) } }; append('"') }
fun unesc(s: String) = Regex("\\\\(?:u([0-9a-fA-F]{4})|(.))").replace(s) { m -> if (m.groupValues[1].isNotEmpty()) m.groupValues[1].toInt(16).toChar().toString() else when (m.groupValues[2]) { "n" -> "\n"; "t" -> "\t"; "r" -> ""; else -> m.groupValues[2] } }
fun raw(c: List<Pair<String, String>>) = c.joinToString("") { (r, t) -> "<|turn>${if (r == "assistant") "model" else r}\n${t.trim()}<turn|>\n" } + "<|turn>model\n"
class Got(val text: String, val read: Int, val wrote: Int)
fun ask(chat: List<Pair<String, String>>, n: Int, temp: Double = 0.0, seed: Int = 1): Got {
    val body = "{\"prompt\":${esc(raw(chat))},\"n_predict\":$n,\"temperature\":$temp,\"top_k\":40,\"top_p\":0.9,\"min_p\":0,\"seed\":$seed,\"repeat_penalty\":1.05,\"repeat_last_n\":64,\"cache_prompt\":true}"
    val r = http.send(HttpRequest.newBuilder(URI("http://localhost:8080/completion")).POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString()).body()
    fun i(k: String) = Regex("\"$k\":\\s*(\\d+)").find(r)?.groupValues?.get(1)?.toInt() ?: 0
    return Got(unesc(Regex("\"content\":\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(r)!!.groupValues[1]), i("prompt_n"), i("predicted_n"))
}
/** The way of the app, see Hub.explain. */
fun main(a: Array<String>) {
    val rows = a[0].split(' ').flatMap { File(it).readLines() }.filter { it.isNotBlank() }.map { it.split("\t") }.filterIndexed { i, _ -> i % a[2].toInt() == a[1].toInt() }
    val all = a.getOrNull(3) in setOf("all", "short"); val short = a.getOrNull(3) == "short"
    val pool = Executors.newFixedThreadPool(4)
    rows.map { (id, _, q) -> pool.submit(Callable {
        val code = if (all) null else Tutor.solve(q)
        if (code != null) return@Callable listOf(id, "code", "0", "0", "0", code.answer, "", code.text())
        val ta = Tutor.isTamil(q); val lines = MathLines(ta) {}; val chat = MathPrompt.chat(q, short, null); var turn = chat; var wrote = 0; var goes = 0
        while (true) { val g = ask(turn, 400); wrote += g.wrote; lines.add(g.text); lines.end(); val s = lines.slip ?: break; if (++goes > 3) break; turn = MathPrompt.goOn(chat, lines, s); lines.goOn() }
        val g2 = ask(MathPrompt.inSigns(q), 120); wrote += g2.wrote
        val second = MathCheck.setup(g2.text); val answer = MathCheck.answer(lines.text)
        var how = if (answer == null) "none" else if (second == null) "unchecked" else when (MathCheck.agree(answer, second)) { null -> "unchecked"; true -> "agree"; false -> "differ" }
        var text = lines.text; var shown = answer
        if (how == "differ") { val m = MathLines(ta) {}; val g = ask(chat, 400, 0.7, 2); wrote += g.wrote; m.add(g.text); m.end(); val now = MathCheck.answer(m.text)
            if (m.slip == null && now != null && MathCheck.agree(now, second!!) == true) { how = "corrected"; text = m.text + "\nBEFORE: $answer"; shown = now } else if (now != null && MathCheck.sameAnswer(answer!!, now)) how = "likely" }
        listOf(id, how, "$wrote", "${lines.fixed}", "$goes", shown.orEmpty(), g2.text + " => " + second?.shown, text)
    }) }.forEach { println("@@[" + it.get().joinToString(",") { x -> esc(x) } + "]") }
    pool.shutdown()
}
