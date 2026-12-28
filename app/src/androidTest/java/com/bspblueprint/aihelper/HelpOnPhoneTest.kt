package com.bspblueprint.aihelper

import android.app.Application
import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.ui.AppScreen
import com.bspblueprint.aihelper.web.Lookup
import com.bspblueprint.aihelper.web.Screen
import com.bspblueprint.aihelper.web.WebQuestion
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** The Help page: a tap on an example puts it into the box and sends nothing, and each example is understood as it is meant. No model is needed. */
@RunWith(AndroidJUnit4::class)
class HelpOnPhoneTest {
    @get:Rule val screen = createComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val app = inst.targetContext.applicationContext as Application

    @Test fun aTapFillsTheBoxAndSendsNothing() {
        val h = (app as AiApp).hub
        val theme = h.theme
        val dir = File(app.filesDir, "pictures").apply { mkdirs() }
        fun picture(name: String) {
            screen.waitForIdle()
            File(dir, "$name.png").outputStream().use { screen.onNodeWithTag("phone").captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
        inst.runOnMainSync { h.newChat(); h.chooseTheme("light") }
        try {
            screen.setContent { CompositionLocalProvider(LocalDensity provides Density(2f, 1f)) { Box(Modifier.requiredSize(DpSize(360.dp, 720.dp)).testTag("phone")) { AppScreen(h, {}, {}, {}) } } }
            picture("help-chat-before")
            screen.onNodeWithContentDescription("Help").performClick()
            screen.onNodeWithText("Your day").assertIsDisplayed()
            picture("help-light")
            inst.runOnMainSync { h.chooseTheme("dark") }
            picture("help-dark")
            inst.runOnMainSync { h.chooseTheme("light") }
            screen.onNodeWithText("Compare ITC and HUL").performScrollTo().performClick()
            screen.onNodeWithTag("question").assertTextEquals("Compare ITC and HUL").assertIsFocused()
            picture("help-filled")
            // the cursor is at the end, so more can be typed at once
            screen.onNodeWithTag("question").performTextInput(" and TCS")
            screen.onNodeWithTag("question").assertTextEquals("Compare ITC and HUL and TCS")
            screen.onNodeWithContentDescription("Send").assertExists()
            assertTrue("nothing is sent by a tap", h.messages.isEmpty())
            // another example takes its place
            screen.onNodeWithContentDescription("Help").performClick()
            screen.onNodeWithText("Torch on").performScrollTo().performClick()
            screen.onNodeWithTag("question").assertTextEquals("Torch on")
            // what is typed stays when the page is left and opened again
            screen.onNodeWithContentDescription("Help").performClick()
            screen.onNodeWithContentDescription("Back").performClick()
            screen.onNodeWithTag("question").assertTextEquals("Torch on")
            assertTrue(h.messages.isEmpty())
        } finally { inst.runOnMainSync { h.chooseTheme(theme) } }
    }

    @Test fun everyExampleIsUnderstood() {
        // what the app answers by itself, and what its answer holds
        val own = mapOf(
            "What's on my calendar tomorrow?" to "", "Set an alarm for 6 AM" to "6:00", "Remind me to call the bank tomorrow at 5 PM" to "bank", "Add milk to my shopping list" to "milk",
            "Remember that the spare key is with Ravi" to "I'll remember", "Let's practise English" to "topic", "இன்னைக்கு என்ன மீட்டிங் இருக்கு" to "", "Solve x/3 + (x + 2)/4 = 5" to "54/7|7\\.71",
            "EMI for 5 lakh at 9% for 5 years" to "10,379", "Loan balance 6 lakh at 9% with EMI 25,000, month by month till closure" to "month", "Torch on" to "torch",
            "Call Amma" to "dialer", "What is the processor in this mobile?" to "",
        )
        // what is looked up, and as what
        val web = mapOf<String, (Lookup) -> Boolean>(
            "ITC share price and fundamentals" to { it is Lookup.Share && !it.compare }, "Compare ITC and HUL" to { it is Lookup.Share && it.compare },
            "IT stocks with P/E below 25 sorted by dividend yield" to { it is Screen }, "Review my portfolio" to { it is Lookup.Mine },
            "I want to invest 25,000 today" to { it is Lookup.Plan }, "1 gram 22 carat gold in Chennai" to { it !is Lookup.Share },
        )
        // which apps there are differs from phone to phone, and nothing is opened here
        val opens = "Open YouTube"
        // what is left to the model
        val model = setOf(
            "Correct my English: I am having two brothers.", "Make this professional: send me the file fast.", "Translate to Tamil: The meeting is at 10 AM tomorrow.",
            "Which Linux command lists the I2C buses?", "Write a shell loop that renames all .txt files.",
        )
        val all = HelpExamples.groups.flatMap { g -> g.examples.map { it.text } }
        assertTrue("an example that this test doesn't know, or the other way round", all.toSet() == own.keys + web.keys + model + opens && all.size == own.size + web.size + model.size + 1)
        val useWeb = Store(app).useWeb; val speak = Store(app).speak
        Store(app).apply { this.speak = false; this.useWeb = false }
        try {
            lateinit var h: Hub
            inst.runOnMainSync { h = Hub(app) }
            val wrong = mutableListOf<String>()
            for (q in all) {
                web[q]?.let { fits -> if (WebQuestion.of(q, emptyList())?.let(fits) != true) wrong += "$q: looked up as ${WebQuestion.of(q, emptyList())}" }
                if (q in web || q == opens) continue
                val got = runBlocking { h.ownAnswer(q, newChat = true) }
                if (q in model) { if (got != null) wrong += "$q: the app answered: $got" }
                // after midnight, "tomorrow" is asked about first
                else if (got == null) wrong += "$q: went to the model"
                else if ("It is past midnight" !in got && !Regex(own.getValue(q), RegexOption.IGNORE_CASE).containsMatchIn(got)) wrong += "$q: $got"
            }
            assertTrue(wrong.joinToString("\n"), wrong.isEmpty())
        } finally { Store(app).apply { this.useWeb = useWeb; this.speak = speak } }
    }
}
