package com.bspblueprint.aihelper

import android.app.Application
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.web.WebQuestion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Everyday questions for every feature, as people type and say them, with the look-alikes that must not set one off. They are in assets/questions.tsv, one a line, and go through the
 * same steps as a question in the app. No model is loaded: what the app answers by itself is checked here, and that it leaves the rest to the model. Nothing is looked up on the internet.
 */
@RunWith(AndroidJUnit4::class)
class EveryQuestionOnPhoneTest {
    private val test = InstrumentationRegistry.getInstrumentation()

    /** [who]: "app" answers by itself, "opens" opens an app, "web" looks it up, "model" is left to the model. [must] and [never] are patterns for the answer. */
    private class Asked(line: String) {
        private val f = line.split('\t')
        val feature = f[0]; val goesOn = f[1].startsWith(">"); val sameNotes = f[1].startsWith("^")
        val q = f[1].trimStart('>', '^').replace("\\n", "\n"); val who = f[2]; val must = f.getOrElse(3) { "" }; val never = f.getOrElse(4) { "" }
    }

    private val opened = Regex("Opening |திறக்கிறேன்|can't find an app|Which one:|Do you mean")

    @Test fun theAppAnswersWhatItKnows() {
        val app = test.targetContext.applicationContext as Application
        // a lookup would leave the app: only that it is one counts here
        Store(app).apply { speak = false; currentChat = null; useWeb = false }
        lateinit var h: Hub
        try {
            test.runOnMainSync { h = Hub(app) }
            val all = test.context.assets.open("questions.tsv").bufferedReader().useLines { l -> l.filter { it.isNotBlank() && it[0] != '#' }.map(::Asked).toList() }
            assertTrue("${all.size}", all.size > 400)
            val wrong = mutableListOf<String>()
            for (a in all) {
                val got = runBlocking { h.ownAnswer(a.q, newChat = !a.goesOn, forget = !a.goesOn && !a.sameNotes) }
                val why = when (a.who) {
                    "web" -> if (got == null && WebQuestion.of(a.q, emptyList()) == null) "wasn't looked up" else null
                    // which apps there are differs from phone to phone, and nothing is opened here
                    "opens" -> if (got == null || opened.containsMatchIn(got)) null else "neither opens an app nor says why"
                    "model" -> if (got != null) "the app answered" else null
                    // run after midnight, "tomorrow" is asked about first
                    else -> if (got == null) "went to the model" else if ("It is past midnight. Do you mean" in got) null else if (a.must.isNotEmpty() && !Regex(a.must, RegexOption.IGNORE_CASE).containsMatchIn(got)) "lacks ${a.must}" else if (a.never.isNotEmpty() && Regex(a.never, RegexOption.IGNORE_CASE).containsMatchIn(got)) "has ${a.never}" else null
                }
                if (why != null) wrong += "${a.feature}: \u201c${a.q}\u201d $why: ${got?.replace("\n", " / ")?.take(200)}"
            }
            Log.i("AiHelperTest", "questions: ${all.size - wrong.size} of ${all.size}")
            assertTrue("${wrong.size} of ${all.size} wrong:\n" + wrong.joinToString("\n"), wrong.isEmpty())
        } finally { Store(app).useWeb = true }
    }
}
