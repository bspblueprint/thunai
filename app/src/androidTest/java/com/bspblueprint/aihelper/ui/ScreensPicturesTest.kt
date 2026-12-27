package com.bspblueprint.aihelper.ui

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.bspblueprint.aihelper.AiApp
import com.bspblueprint.aihelper.Hub
import com.bspblueprint.aihelper.ModelState
import com.bspblueprint.aihelper.Msg
import com.bspblueprint.aihelper.TapeState
import com.bspblueprint.aihelper.web.PlanCard
import com.bspblueprint.aihelper.web.Prices
import com.bspblueprint.aihelper.web.ReviewCard
import com.bspblueprint.aihelper.web.StockCard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Draws the chat and the live chat as large as a Realme X and a Pixel 9a, in the light and in the dark, and keeps pictures of them. */
@RunWith(AndroidJUnit4::class)
class ScreensPicturesTest {
    @get:Rule val screen = createComposeRule()
    private val inst = InstrumentationRegistry.getInstrumentation()
    private val hub get() = (inst.targetContext.applicationContext as AiApp).hub

    /** A phone's screen in dp, and how dense it is drawn so that it fits on the test phone's. */
    private class Phone(val name: String, val size: DpSize, val density: Float)
    private val phones = listOf(Phone("realme", DpSize(360.dp, 780.dp), 2.5f), Phone("pixel", DpSize(412.dp, 924.dp), 2.15f))
    private var phone by mutableStateOf(phones[0])
    private var text by mutableStateOf(1f)

    private fun picture(name: String) {
        screen.waitForIdle()
        val dir = File(inst.targetContext.filesDir, "pictures").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { screen.onNodeWithTag("phone").captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Made up prices, ITC's numbers of December 2026. */
    private val itc: StockCard = run {
        fun prices(n: Int, step: Int) = Prices(IntArray(n) { 20811 - (n - 1 - it) * step }, DoubleArray(n) { 296.5 + 90 * kotlin.math.sin((n - 1 - it) / 45.0) + 6 * kotlin.math.sin(it / 3.0) - 6 * kotlin.math.sin((n - 1) / 3.0) })
        StockCard(
            "ITC", "ITC", "₹296.50", "▼ 2.44%", false, "3:30 PM, 24 December",
            listOf("P/E ratio" to "19.7", "Usual P/E, 5 years" to "about 24.4", "Market value" to "₹3.72 lakh crore", "P/B ratio" to "5.20", "Return on equity" to "29.3%", "Return on capital" to "38.9%", "Dividend yield" to "4.89%", "Debt to equity" to "0.02", "52-week high" to "₹405", "52-week low" to "₹253"),
            listOf(true to "Return on equity is 29.3% (good from 15%)", true to "Sales grew 10% a year over 5 years (good from 10%)", false to "The promoters have pledged 12% of their shares"),
            listOf("Sales, 5 years" to "10% a year", "Profit, 5 years" to "10% a year", "Share price, 1 year" to "-27%"), listOf("Mar 2025" to "75,323 | 35,052", "Mar 2026" to "78,868 | 21,018"), listOf("FIIs" to "33.2%", "DIIs" to "49.8%", "Public" to "16.9%"),
            prices(250, 1), prices(260, 7), "Price: Yahoo Finance. Numbers: Screener.in",
        )
    }

    /** The whole card, opened, and the live chat with it: the robot and the End button must stay. */
    @Test fun stockCard() {
        var look by mutableStateOf("light"); var call by mutableStateOf(false)
        screen.setContent {
            CompositionLocalProvider(LocalDensity provides Density(phone.density, text)) {
                AppTheme(look) { key(phone, look, call) { Box(Modifier.requiredSize(phone.size).testTag("phone")) {
                    if (call) CallView(Hub.CallPhase.Speaking, "What is ITC current price?", "ITC is at ₹296.50, down 2.44% from the last close. Taken at 3:30 PM, 24 December.", { 0f }, {}, {}, Moves.face(Mood.Speaking, 180)) { StockCards(listOf(itc)) }
                    else Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Box(Modifier.padding(12.dp)) { StockView(itc, open = true) } }
                } } }
            }
        }
        for ((p, t) in listOf(phones[0] to 1f, phones[1] to 1f, phones[0] to 1.5f)) for (l in listOf("light", "dark")) {
            phone = p; text = t; look = l
            val name = "$l-${p.name}" + if (t > 1f) "-large-text" else ""
            call = false; picture("$name-stock-card")
            call = true; picture("$name-stock-call")
            screen.onNodeWithContentDescription("End live chat", useUnmergedTree = true).assertIsDisplayed()
            screen.onNodeWithContentDescription("Thunai").getUnclippedBoundsInRoot().let { assertTrue("the robot can still be tapped: $name $it", it.width >= 48.dp && it.height >= 48.dp) }
        }
    }

    /** The plan for an investment, and the Tickertape account in the settings, in each of their states. The numbers are made up. */
    @Test fun investmentPlan() {
        fun row(name: String, call: String) = PlanCard.Row(name, "10 shares at ₹296.50", "₹2,965", call, "P/E is 19.7, below the 24.4 that was usual over 5 years", listOf("9 of 10 checks of the business look good", "Return on equity 29.3%"), listOf("Profit in the last quarter (Sep 2026) was 8% lower than a year before"),
            listOf(Triple("Low price first (Anand Srinivasan)", "+", "P/E 19.7 is below 22"), Triple("Quality first (Warren Buffett)", "~", "A good business, but dearer than usual"), Triple("Growth at a fair price (Raamdeo Agrawal)", "-", "Profit grew only 8% a year")))
        val plan = PlanCard("₹25,000 in shares", "Prices of 3:30 PM, 24 December", listOf(row("Mahindra & Mahindra", "Buy now"), row("Tata Motors Passenger Vehicles", "Fair price")), listOf("Shares cost" to "₹24,621", "Stays for charges and later" to "₹379"), listOf("Bharat Electronics" to "P/E is 45.0, and about 30.0 was usual over 5 years. Look again below about ₹273."), listOf("ITC" to "Its profit in the last quarter was 18.7% lower than a year before."), listOf("Looked at 25 companies, all big and well known."), "Numbers: Screener.in. Prices: Yahoo Finance")
        var look by mutableStateOf("light"); var shows by mutableStateOf(0); val states = listOf(TapeState.Off, TapeState.Signing, TapeState.Interrupted, TapeState.On, TapeState.Problem("Tickertape wasn't connected: it wasn't allowed."))
        screen.setContent {
            CompositionLocalProvider(LocalDensity provides Density(phone.density, text)) {
                AppTheme(look) { key(phone, look, shows) { Box(Modifier.requiredSize(phone.size).testTag("phone")) {
                    if (shows == 0) CallView(Hub.CallPhase.Speaking, "I want to invest 25k", "For ₹25,000 today I would buy 10 shares of Mahindra & Mahindra.", { 0f }, {}, {}, Moves.face(Mood.Speaking, 180)) { StockCards(emptyList(), plan) }
                    else Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState())) { if (shows <= 2) PlanView(plan, open = shows == 2) else states.forEach { TapeSection(it, false, {}, {}, {}, {}) } } }
                } } }
            }
        }
        for ((p, t) in listOf(phones[0] to 1f, phones[1] to 1f, phones[0] to 1.5f)) for (l in listOf("light", "dark")) {
            phone = p; text = t; look = l
            val name = "$l-${p.name}" + if (t > 1f) "-large-text" else ""
            shows = 0; picture("$name-plan-call"); screen.onNodeWithContentDescription("End live chat", useUnmergedTree = true).assertIsDisplayed()
            shows = 1; picture("$name-plan-card"); assertTrue(screen.onAllNodesWithText("Quality first", substring = true).fetchSemanticsNodes().isEmpty()); screen.onAllNodesWithText("Why this company")[0].performScrollTo().performClick(); screen.waitForIdle(); assertEquals(1, screen.onAllNodesWithText("Quality first", substring = true).fetchSemanticsNodes().size)
            shows = 2; picture("$name-plan-open"); shows = 3; picture("$name-tickertape")
        }
    }

    /** What someone owns, gone through. The shares and all numbers are made up. */
    @Test fun portfolioReview() {
        fun row(name: String, verdict: String, up: Boolean, vararg why: String) = ReviewCard.Row(name, "1,250 shares at ₹1,234.50 · 23% of your money", "₹15,43,125", "${if (up) "+" else "-"}₹1,02,345 (6.6%)", up, verdict, why.toList(), listOf("Last quarter, Sep 2026" to "Profit 14% lower, sales 6% higher than in the same quarter a year before", "Price" to "P/E 20.0; about 24.0 was usual over 5 years", "Warning lists" to "On none of those that Tickertape checks. They don't show losses, debts or bad news"))
        val review = ReviewCard("Your 4 holdings", "Prices of 3:30 PM, 24 December", listOf("You paid" to "₹49,000", "Worth now" to "₹47,100", "Loss" to "₹1,900 (3.88%)"), false, listOf(row("Some Carmaker Passenger Vehicles", "Review first", false, "It makes a loss", "News of 17 Dec: \u201cSome Carmaker's CEO resigns\u201d"), row("A Bank", "Watch", true, "23% of your money is in this one company"), row("Soap Works", "Fine", true, "8 of its 8 checks look good"), row("Gold fund", "Fund", true, "A fund has no business of its own to check")),
            listOf("By industry" to listOf("Finance" to 40, "Vehicles" to 25, "Everyday goods" to 20, "Gold" to 15), "By size of the company" to listOf("Large companies" to 85, "Funds" to 15)), listOf("What to watch" to listOf("Much of your money is in the finance industry (40%)")), listOf("Taxes and your other money aren't looked at."), "From Tickertape, Yahoo Finance, Google News")
        var look by mutableStateOf("light"); var shows by mutableStateOf(0)
        screen.setContent {
            CompositionLocalProvider(LocalDensity provides Density(phone.density, text)) {
                AppTheme(look) { key(phone, look, shows) { Box(Modifier.requiredSize(phone.size).testTag("phone")) {
                    if (shows == 0) CallView(Hub.CallPhase.Speaking, "Review my portfolio", "Your 4 holdings are worth ₹47,100 now.", { 0f }, {}, {}, Moves.face(Mood.Speaking, 180)) { StockCards(emptyList(), null, review) }
                    else Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { Column(Modifier.padding(12.dp).verticalScroll(rememberScrollState())) { if (shows <= 2) ReviewView(review, open = shows == 2) else { TapeSection(TapeState.On, true, {}, {}, {}, {}); OwnSharesSection("", false) {}; OwnSharesSection("ITC 10 at 400\nthe blue one", true) {} } } }
                } } }
            }
        }
        for ((p, t) in listOf(phones[0] to 1f, phones[1] to 1f, phones[0] to 1.5f)) for (l in listOf("light", "dark")) {
            phone = p; text = t; look = l
            val name = "$l-${p.name}" + if (t > 1f) "-large-text" else ""
            shows = 0; picture("$name-review-call"); screen.onNodeWithContentDescription("End live chat", useUnmergedTree = true).assertIsDisplayed()
            shows = 1; picture("$name-review-card"); assertTrue(screen.onAllNodesWithText("than in the same quarter", substring = true).fetchSemanticsNodes().isEmpty()); screen.onNodeWithText("1 more reason, and what I looked at").performScrollTo().performClick(); screen.waitForIdle(); assertEquals(1, screen.onAllNodesWithText("than in the same quarter", substring = true).fetchSemanticsNodes().size)
            shows = 2; picture("$name-review-open"); shows = 3; picture("$name-shares-you-own"); assertEquals(1, screen.onAllNodesWithText("Not understood: the blue one", substring = true).fetchSemanticsNodes().size)
        }
    }

    @Test fun liveChat() {
        var look by mutableStateOf("light"); var phase by mutableStateOf(Hub.CallPhase.Listening); var heard by mutableStateOf(""); var reply by mutableStateOf(""); var still by mutableStateOf(Face())
        screen.setContent {
            CompositionLocalProvider(LocalDensity provides Density(phone.density, text)) {
                AppTheme(look) { Box(Modifier.requiredSize(phone.size).testTag("phone")) { CallView(phase, heard, reply, { 0f }, {}, {}, still) } }
            }
        }
        val q = "How do I list the I2C buses on my board?"; val a = "Run i2cdetect with the option minus l. It lists every I2C bus that Linux knows, with its number and its name."
        for ((p, t) in listOf(phones[0] to 1f, phones[1] to 1f, phones[0] to 1.5f)) for (l in listOf("light", "dark")) {
            phone = p; text = t; look = l
            val name = "$l-${p.name}" + if (t > 1f) "-large-text" else ""
            phase = Hub.CallPhase.Listening; heard = ""; reply = ""; still = Moves.face(Mood.Idle, 0); picture("$name-call-1-idle")
            still = Moves.face(Mood.Attentive, 0, 0.7f); heard = q; picture("$name-call-2-attentive")
            phase = Hub.CallPhase.Thinking; still = Moves.face(Mood.Thinking, 600); picture("$name-call-3-thinking")
            phase = Hub.CallPhase.Speaking; reply = a; still = Moves.face(Mood.Speaking, 180); picture("$name-call-4-speaking")
            screen.onNodeWithContentDescription("End live chat", useUnmergedTree = true).assertIsDisplayed()
            val robot = screen.onNodeWithContentDescription("Thunai").getUnclippedBoundsInRoot()
            assertTrue("the robot keeps its size: $name $robot", robot.width >= 130.dp && robot.height >= 140.dp)
        }
    }

    @Test fun chat() {
        val before = hub.messages.toList(); val theme = hub.theme
        screen.waitUntil(180_000) { hub.model != ModelState.Loading }
        fun messages(m: List<Msg>) = inst.runOnMainSync { hub.messages.clear(); hub.messages.addAll(m) }
        val talk = listOf(
            Msg("user", "Which command lists the I2C buses?"),
            Msg("assistant", "Use **i2cdetect** from i2c-tools:\n```bash\ni2cdetect -l\n```\nThen scan one bus, for example bus 1, with `i2cdetect -y 1`."),
            Msg("user", "Make this professional: send me the file fast."),
            Msg("assistant", "Could you please share the file at your earliest convenience?"),
        )
        val stock = listOf(Msg("user", "ITC share price and fundamentals"), Msg("assistant", "ITC is at ₹296.50, down 2.44% from the last close. Taken at 3:30 PM, 24 December. P/E ratio 19.7, market value ₹3.72 lakh crore, return on equity 29.3%.", web = "Yahoo Finance, Screener.in. Sent: “ITC”", cards = listOf(itc)))
        var look by mutableStateOf("light")
        try {
            screen.setContent {
                CompositionLocalProvider(LocalDensity provides Density(phone.density, text)) {
                    key(phone, look) { Box(Modifier.requiredSize(phone.size).testTag("phone")) { AppScreen(hub, {}, {}, {}) } }
                }
            }
            for (p in phones) for (l in listOf("light", "dark")) {
                val name = "$l-${p.name}"
                inst.runOnMainSync { hub.chooseTheme(l) }
                phone = p; look = l
                messages(emptyList()); picture("$name-chat-1-welcome")
                listOf("Menu", "New chat", "Speak", "Live voice chat").forEach { d ->
                    val b = screen.onNodeWithContentDescription(d).getUnclippedBoundsInRoot()
                    assertTrue("$d can be tapped: $b", b.width >= 40.dp && b.height >= 40.dp && b.right <= p.size.width)
                }
                messages(talk); picture("$name-chat-2-answer")
                messages(stock); picture("$name-chat-6-stock"); screen.onNodeWithText("5Y").performScrollTo().performClick(); picture("$name-chat-7-stock-5-years")
                messages(talk)
                screen.onNodeWithContentDescription("Menu").performClick(); picture("$name-chat-3-menu")
                screen.onNodeWithText("Notes").performClick(); picture("$name-chat-4-notes")
                screen.onNodeWithContentDescription("Back").performClick(); screen.waitForIdle()
                screen.onNodeWithContentDescription("Menu").performClick(); screen.waitForIdle()
                screen.onNodeWithText("All chats").performClick(); picture("$name-chat-5-chats")
                screen.onNodeWithContentDescription("Back").performClick()
            }
        } finally { messages(before); inst.runOnMainSync { hub.chooseTheme(theme) } }
    }
}
