package com.bspblueprint.aihelper

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.llm.ChatResult
import com.bspblueprint.aihelper.llm.Llm
import com.bspblueprint.aihelper.llm.Models
import com.bspblueprint.aihelper.llm.Team
import com.bspblueprint.aihelper.llm.Threads
import com.bspblueprint.aihelper.notes.Notes
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The same questions to the real Gemma, with the whole parts of a file and with the sentences that [com.bspblueprint.aihelper.notes.Excerpt] picks. The chip is made up, so nothing can be known by heart. */
@RunWith(AndroidJUnit4::class)
class ExcerptOnPhoneTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application
    private val file = File(app.cacheDir, "qx731.txt")
    private val notes = Notes(app)

    @After fun clean() { notes.docs().filter { it.name == file.name }.forEach { notes.delete(it.id) }; notes.close(); file.delete(); Llm.unload(Models.GEMMA.slot) }

    @Test fun answersAsWellFromLess() {
        file.writeText(TEXT)
        val doc = notes.add(Uri.fromFile(file)) {}
        assertTrue("$doc", doc.chunks >= 4)
        Llm.init(app.applicationInfo.nativeLibraryDir)
        val slot = Models.GEMMA.slot
        assertEquals(0, Llm.load(slot, File(app.filesDir, "models/${Models.GEMMA.file}").path, 4096, Threads(Team(4), Team(4)), noThink = false, lean = true))
        fun ask(words: String): Pair<String, ChatResult> { val sb = StringBuilder(); val r = Llm.chat(slot, listOf("system" to Prompt.SYSTEM, "user" to words), 80, 0f) { sb.append(it); true }; return sb.toString().replace("\n", " / ") to r }
        var whole = 0; var less = 0; var wholeTokens = 0; var lessTokens = 0; var wholeMs = 0L; var lessMs = 0L; val wrong = mutableListOf<String>()
        for ((q, right) in QUESTIONS) {
            val hits = notes.search(q); assertTrue(q, hits.isNotEmpty())
            val full = "Notes from my files. Answer from them first and name the file:\n" + hits.mapIndexed { i, h -> "[${i + 1}] ${h.doc}, part ${h.part}:\n${h.text.take(900)}" }.joinToString("\n\n") + "\n\nMy question: $q"
            val cut = Prompt.withNotes(q, hits)
            val (a, ra) = ask(full); val (b, rb) = ask(cut)
            if (right.containsMatchIn(a)) whole++; if (right.containsMatchIn(b)) less++ else wrong += "$q: $b"
            wholeTokens += ra.promptTokens; lessTokens += rb.promptTokens; wholeMs += ra.readMs; lessMs += rb.readMs
            Log.i("AiHelperTest", "excerpt: $q | whole ${ra.promptTokens} tokens, read in ${ra.readMs} ms: $a | less ${rb.promptTokens} tokens, ${rb.readMs} ms: $b")
        }
        Log.i("AiHelperTest", "excerpt: right with whole parts $whole, with less $less of ${QUESTIONS.size}; prompt tokens $wholeTokens -> $lessTokens; reading $wholeMs -> $lessMs ms")
        assertTrue("$wrong", less >= whole); assertTrue("$wrong", less >= QUESTIONS.size - 1); assertTrue("$wholeTokens $lessTokens", lessTokens < wholeTokens * 0.85)
    }

    private companion object {
        val QUESTIONS = listOf(
            "How fast can the I2C bus of the QX731 run?" to Regex("400 ?k", RegexOption.IGNORE_CASE),
            "What is the I2C address of the QX731?" to Regex("0x4B", RegexOption.IGNORE_CASE),
            "Does the alert pin need a resistor?" to Regex("pull-?up|\\byes\\b", RegexOption.IGNORE_CASE),
            "Can I use the QX731 above 5 volts?" to Regex("\\b(?:no|not|cannot|can't|never)\\b", RegexOption.IGNORE_CASE),
            "How long does one conversion take?" to Regex("\\b35\\b"),
            "Which kernel driver is used for the QX731?" to Regex("quux", RegexOption.IGNORE_CASE),
            "Who made the first samples?" to Regex("Velmora", RegexOption.IGNORE_CASE),
            "What is the supply current in shutdown, and in which package does it come?" to Regex("0\\.3.*(?:six|6)|(?:six|6).*0\\.3", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)),
        )
        val TEXT = """
The QX731 is a temperature sensor for boards and cabinets. It comes in a flat package with six pins. The housing is made of black plastic and can be cleaned with alcohol. The first samples were made by a small company called Velmora. They were shown at a fair, where many visitors asked for a version with a longer cable. That version was never made. The part is sold on reels, and a paper label on each reel names the week of production. The colour of the label has no meaning. Reels are kept in dry bags. An opened bag should be closed again with tape. Boxes may be stacked, but heavy goods should stand on the floor.

The sensor talks to the processor over I2C. Its address is 0x4B after power-up, and it stays the same when the part is reset. The bus runs at up to 400 kHz. Older members of the family were slower, which mattered to few people. Long wires between the boards make the edges of the signals weak. In that case a slower clock often helps. The designers of the family wanted one connector for all members. They reached that goal in the second year. Customers were pleased with it, and the connector was used in other products as well.

The supply should be clean and come from a regulator near the part. Do not use the QX731 above 3.6 volts, because the input stage is damaged. A small capacitor belongs next to the supply pin. In shutdown the supply current is 0.3 microamperes. The part wakes up when the processor writes to it. During the first tests, a lamp near the board warmed the sensor, and the readings were too high for a whole day. Since then the laboratory has a sign on the door. Visitors like to take pictures of it. The sign is changed every spring.

One conversion takes 35 milliseconds. Meanwhile the old result can still be read. The alert pin is an open drain output and needs a pull-up resistor. It goes low when the limit is passed. It is released when the processor has read the result. Many boards leave the pin open, and poll the part instead. That is simple, and good enough for slow changes. Rooms and cabinets change slowly. Engines and heaters change faster, and there the pin saves a lot of work for the processor.

In Linux the part is served by the kernel driver called quuxtemp. It shows the temperature through the hardware monitoring files. The driver was written by a student in one summer. It has been cleaned up twice since then. The second time took longer than the first, because the mailing list had many wishes. Most of them were about names. The author answered each of them politely. Boards that boot from a card work the same way as those that boot from flash.
""".trim()
    }
}
