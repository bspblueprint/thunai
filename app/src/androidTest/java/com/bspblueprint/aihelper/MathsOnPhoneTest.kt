package com.bspblueprint.aihelper

import android.app.Application
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.llm.Llm
import com.bspblueprint.aihelper.llm.Models
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Maths problems with the real model, as on a Realme X. */
@RunWith(AndroidJUnit4::class)
class MathsOnPhoneTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as Application

    @After fun asBefore() { Models.all.forEach { Llm.unload(it.slot) }; Store(app).useWeb = true }

    @Test fun itExplainsMaths() {
        TheModel.inPlace(app)
        Store(app).apply { speak = false; currentChat = null; useWeb = true; bigModel = null }
        lateinit var h: Hub
        InstrumentationRegistry.getInstrumentation().runOnMainSync { h = Hub(app) }
        val end = System.currentTimeMillis() + 200_000; while (!h.canSelfTest) { assertTrue("loading", System.currentTimeMillis() < end); Thread.sleep(50) }
        Explained.check(h) { Log.i("AiHelperTest", it) }
    }
}

/** The same for both engines. */
object Explained {
    fun check(h: Hub, log: (String) -> Unit) = runBlocking {
        suspend fun ask(what: String, newChat: Boolean = true, tamil: Boolean = false) = h.testOneNow(SelfTest.Question("maths", what, "", newChat = newChat, tamil = tamil) { true })
            .also { log("maths: '$what' (%.1f s, first %.1f s, ${it.model}) -> ${it.text.replace("\n", " / ")}".format(it.whole, it.firstWord)) }
        // the code's own steps, at once, and a question about one of them for the model
        val code = ask("Find the simple interest on ₹5,000 at 8% per annum for 2 years.")
        assertTrue(code.text, "**Answer: simple interest = ₹800**" in code.text); assertTrue("${code.whole}", code.whole < 2); assertTrue("${code.voice}", code.voice.none { s -> s.any { it in "×÷=" } })
        val why = ask("Why step 2?", newChat = false)
        assertTrue(why.text, why.model != "no model" && why.text.length in 30..1200 && "Given:" !in why.text)

        // steps by the model
        val story = "Ten years ago a mother was 5 times as old as her daughter. Now the mother is 35. How old is the daughter now?"
        val model = ask(story)
        assertTrue(model.text, model.model != "no model" && "Given:" in model.text && Regex("(?m)^2\\. ").containsMatchIn(model.text) && Regex("\\*\\*Answer: .*\\*\\*\n(?:Checked|Not checked|Probably right|Careful|Corrected):").containsMatchIn(model.text))
        assertTrue("never looked up", model.web.isEmpty()); assertFalse(model.text, "$$" in model.text || "\\frac" in model.text); assertTrue("${model.voice}", model.voice.none { s -> s.any { it in "×÷=" } })

        // a wrong sum isn't shown, and the model goes on from the right one
        h.wrongFirst = "Given: 15 rows of 12 trees, 9 trees die.\nFind: the trees that are left.\n1. Multiply the rows by the trees in a row to get all trees: 15 × 12 = 170\n"
        val put = ask("A farmer plants 15 rows of 12 mango trees each. 9 trees die. How many trees are left?")
        assertTrue(put.text, "15 × 12 = 180" in put.text); assertFalse(put.text, "170" in put.text); assertTrue(put.text, Regex("Answer: \\D*171").containsMatchIn(put.text)); assertTrue("${put.voice}", put.voice.none { "170" in it })

        val tamil = ask("ஒரு வகுப்பில் உள்ள 45 மாணவர்கள் ஒவ்வொருவரும் ரூ.8 கொடுத்தால் மொத்தம் எவ்வளவு ரூபாய் சேரும்?", tamil = true)
        assertTrue(tamil.text, "360" in tamil.text && "விடை:" in tamil.text)
        // the next question is an ordinary one again
        val paris = ask("What is the capital of France? One word.", newChat = false)
        assertTrue(paris.text, "Paris" in paris.text); assertEquals(1, paris.text.trim().lines().size)
    }
}
