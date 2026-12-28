package com.bspblueprint.aihelper

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.FileProvider
import com.bspblueprint.aihelper.voice.Tongue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Lets another app read the report that is shared with it, and nothing else. A class of its own, so that it doesn't get in the way of another provider. */
class ReportFiles : FileProvider()

/**
 * Asks the app fixed questions, one after another, and keeps a report of the answers. It holds only these questions: no chats, no notes. It stays on the
 * phone until someone shares it.
 */
class SelfTest(private val dir: File) {
    /** [expected] is for whoever reads the report; [right] is a quick check that only looks for the words that must be there. */
    class Question(
        val group: String, val ask: String, val expected: String, val newChat: Boolean = true,
        /** Asked as if it had been spoken in Tamil in the live chat. */ val tamil: Boolean = false,
        /** The phone's voice says [ask], and the answer is what the app heard. */ val hears: Boolean = false,
        val right: (Answer) -> Boolean,
    )

    /** [wordsPerSecond] is null when no model wrote the answer, or it was too short to measure. [voice] is each sentence as the voice got it. [commands] came from the command list. [skipped] says why it couldn't be asked on this phone. */
    data class Answer(val text: String, val model: String = "", val web: String = "", val firstWord: Double = 0.0, val wordsPerSecond: Double? = null, val voice: List<String> = emptyList(), val error: String = "", val commands: List<String> = emptyList(), val skipped: String = "", val note: String = "", /** Seconds until the whole answer was there. */ val whole: Double = 0.0)

    /** Whether its screen shows. */
    var open by mutableStateOf(false)
    /** The question that is being asked, from 0, or null when none is. */
    var at by mutableStateOf<Int?>(null); private set
    val answers = mutableStateListOf<Pair<Question, Answer>>()
    /** Why it ended early. */
    var problem by mutableStateOf(""); private set
    var hasReport by mutableStateOf(file.isFile); private set
    private val file get() = File(dir, NAME)
    private var head = ""

    suspend fun run(model: String, voices: List<Tongue>, ask: suspend (Question) -> Answer) {
        answers.clear(); problem = ""
        head = head(model, voices)
        QUESTIONS.forEachIndexed { i, q ->
            at = i
            val a = ask(q)
            answers += q to a
            // after each answer, so that something is left when the app ends in the middle
            keep("The test isn't finished.")
        }
    }

    suspend fun end(why: String) {
        at = null; problem = why
        if (answers.isNotEmpty()) keep(if (why.isEmpty()) "" else "The test was $why after ${answers.size} of ${QUESTIONS.size} questions.")
    }

    private suspend fun keep(note: String) {
        val text = report(head, answers.toList(), note)
        withContext(Dispatchers.IO) { dir.mkdirs(); val part = File(dir, "part"); part.writeText(text); part.renameTo(file) }
        hasReport = true
    }

    fun lastReport(): String = runCatching { file.readText() }.getOrDefault("")

    /** Opens Android's list of apps to send the report with. */
    fun share(context: Context) {
        if (!file.isFile) return
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.reports", file)
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM, uri).putExtra(Intent.EXTRA_SUBJECT, "Thunai self-test").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        send.clipData = android.content.ClipData.newRawUri(null, uri)
        context.startActivity(Intent.createChooser(send, "Share the report").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    private fun head(model: String, voices: List<Tongue>) = """
        Thunai self-test
        App version: ${BuildConfig.VERSION_NAME}${if (BuildConfig.TRIAL) " (test version)" else ""}
        Model: $model
        Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}
        Voices on the phone: ${voices.joinToString(" and ") { it.title }.ifEmpty { "none" }}
        Date: ${SimpleDateFormat("d MMMM yyyy, h:mm a zzz", Locale.ENGLISH).format(Date())}
    """.trimIndent()

    companion object {
        const val NAME = "Thunai-self-test.txt"
        /** After this, an answer is cut off and the next question comes. */
        const val LONGEST_MS = 180_000L

        fun report(head: String, answers: List<Pair<Question, Answer>>, note: String): String = buildString {
            appendLine(head)
            val asked = answers.filter { it.second.skipped.isEmpty() }
            appendLine("Quick check: ${asked.count { (q, a) -> right(q, a) }} of ${asked.size} answers hold what was expected. It only looks for certain words, so please read the answers.")
            if (asked.size < answers.size) appendLine("${answers.size - asked.size} not checked on this phone: ${answers.map { it.second.skipped }.filter { it.isNotEmpty() }.distinct().joinToString("; ").trimEnd('.')}.")
            if (note.isNotEmpty()) appendLine(note)
            answers.forEachIndexed { i, (q, a) ->
                appendLine(); appendLine("=== ${i + 1}. ${q.group}${if (q.newChat) "" else " (same chat)"} ===")
                appendLine("Question: ${q.ask}")
                appendLine("Expected: ${q.expected}")
                if (a.skipped.isNotEmpty()) { appendLine("Not checked: ${a.skipped}"); return@forEachIndexed }
                appendLine("${if (q.hears) "Heard" else "Answer"}: ${a.text.ifEmpty { "(none)" }}")
                appendLine("Quick check: ${if (right(q, a)) "OK" else "LOOK AT THIS"}")
                appendLine("Answered by: ${a.model.ifEmpty { "-" }}")
                if (q.hears) { appendLine("Seconds to turn it into text: ${"%.1f".format(Locale.ENGLISH, a.firstWord)} for ${a.note}"); appendLine("Error: ${a.error.ifEmpty { "none" }}"); return@forEachIndexed }
                if (a.commands.isNotEmpty()) appendLine("From the command list: ${a.commands.joinToString(" | ")}")
                appendLine("Online source: ${a.web.ifEmpty { "none" }}")
                appendLine("Seconds to the first word: ${"%.1f".format(Locale.ENGLISH, a.firstWord)}")
                if (a.whole > 0) appendLine("Seconds in all: ${"%.1f".format(Locale.ENGLISH, a.whole)}")
                appendLine("Words per second: ${a.wordsPerSecond?.let { "%.1f".format(Locale.ENGLISH, it) } ?: "not measured (written at once, or too short)"}")
                appendLine("Sent to the voice:${if (a.voice.isEmpty()) " (nothing)" else ""}")
                a.voice.forEach { appendLine("  [${Tongue.of(it)?.title ?: "same"}] $it") }
                appendLine("Error: ${a.error.ifEmpty { "none" }}")
            }
        }

        fun right(q: Question, a: Answer) = a.error.isEmpty() && a.skipped.isEmpty() && runCatching { q.right(a) }.getOrDefault(false)

        private fun has(vararg words: String): (Answer) -> Boolean = { a -> words.all { Regex("(?<![\\p{L}\\p{N}])${Regex.escape(it)}(?![\\p{L}\\p{N}])", RegexOption.IGNORE_CASE).containsMatchIn(a.text) } }
        private fun tamil(a: Answer) = a.text.count { it in '\u0B80'..'\u0BFF' } > 5 && a.voice.any { Tongue.of(it) == Tongue.Tamil }
        private fun numbers(a: Answer) = Regex("[0-9][0-9,.]*[0-9]|[0-9]").findAll(a.text).map { it.value }.toList()
        /** By a rule, and not by a model or from the internet. */
        private fun noted(a: Answer) = a.model.startsWith("no model") && a.web.isEmpty()
        /** [right] stands in the answer, and none of [wrong] before it. */
        private fun command(right: String, vararg wrong: String): (Answer) -> Boolean = { a ->
            val at = a.text.indexOf(right)
            at >= 0 && wrong.all { w -> a.text.indexOf(w).let { it < 0 || it > at } }
        }
        private fun says(a: Answer, pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(a.text)
        /** Answered without a model. */
        private fun own(a: Answer) = a.model.isEmpty() || a.model.startsWith("no model")
        /** Read from the phone, not made up by a model. */
        private fun fromPhone(a: Answer) = a.model.startsWith("no model") && says(a, "^(?:This phone|இந்த போன)")
        /** No signs of a variable, as in "${loadaddr", are left for the voice. */
        private fun spokenClean(a: Answer) = a.voice.none { s -> s.any { it in "\${}_" } }
        /** A plan whose shares don't cost more than [amount], or the answer that there is nothing to buy. */
        private fun plans(a: Answer, amount: Int): Boolean {
            if (says(a, "^I wouldn't buy anything today|^With ₹[0-9,]+ I found nothing to buy today")) return true
            val cost = Regex("That costs ₹([0-9,]+), and ₹([0-9,]+) stays").find(a.text)?.groupValues?.drop(1)?.map { it.replace(",", "").toInt() } ?: return false
            return says(a, "^For ₹[0-9,]+ today I would buy \\d+ shares? of ") && cost[0] in 1..amount && kotlin.math.abs(cost.sum() - amount) <= 1 && says(a, "\\*\\* (?:buy now|fair price)\\.")
        }
        /** What is given, and at least two numbered steps. */
        private fun steps(a: Answer) = says(a, "\\*\\*Given:") && says(a, "(?m)^1\\. ") && says(a, "(?m)^2\\. ")
        private val price = Regex("₹([0-9,.]+[0-9])")

        /** Invented, so that nobody can know it from elsewhere. */
        private const val STORY = "Meena tests circuit boards for a company in Chennai. On Monday her team tested 200 boards. 12 boards failed, because the clock was set to a wrong speed. Ravi found the fault on Tuesday. After the repair, all boards worked, and the customer got them on Friday."

        val QUESTIONS = listOf(
            Question("Pasted story", "$STORY\n\nHow many boards were tested?", "200") { a -> "200" in a.text && numbers(a).all { it == "200" } },
            Question("Pasted story", "What is the name of the company?", "The text doesn't say. No online source.", newChat = false) { a -> a.web.isEmpty() && Regex("\\bnot\\b|n't|n’t|\\bno\\b|unnamed|unknown", RegexOption.IGNORE_CASE).containsMatchIn(a.text) },
            Question("Pasted story", "Who found the fault?", "Ravi. No online source.", newChat = false) { a -> "Ravi" in a.text && a.web.isEmpty() },
            Question("Pasted story, percentage", "What percent of the boards failed?", "6%", newChat = false) { a -> a.text.startsWith("6%") },
            Question("Pasted story, difference", "What is the difference between the tested boards and the failed boards?", "188", newChat = false) { a -> a.text.startsWith("188") },
            Question("English to Tamil", "Translate to Tamil: The meeting is at 10 AM tomorrow.", "Tamil: நாளை காலை 10 மணிக்கு கூட்டம். The voice gets the Tamil words and the 10.") { a -> tamil(a) && "நாளை" in a.text && a.voice.any { "10" in it || "பத்து" in it } },
            Question("English to Tamil", "Translate to Tamil: The board did not start.", "Tamil: போர்டு தொடங்கவில்லை, or like it", right = ::tamil),
            Question("English to Tamil", "Translate to Tamil: Thank you for your help.", "உங்கள் உதவிக்கு நன்றி") { a -> tamil(a) && says(a, "உதவி(?:க்கு|யதற்கு|க்காக|களுக்கு| ?செய்த(?:தற்கு|மைக்கு)| ?புரிந்ததற்கு)[^.]*நன்றி|நன்றி[^.]*உதவி(?:க்கு|யதற்கு|க்காக)") },
            Question("Numbers", "What is the total of 1,250, 2,300 and 450?", "4,000", right = has("4,000")),
            Question("Numbers", "What is the average of 12, 15 and 18?", "15", right = { a -> a.text.startsWith("15.") }),
            Question("Numbers and units", "Convert 50 ms to seconds.", "0.05 seconds. The voice says units as words.", right = has("0.05")),
            Question("Percentages", "What is 15% of 3,400?", "510", right = has("510")),
            Question("Percentages", "What percent is 45 of 180?", "25%", right = has("25")),
            Question("Maths with two readings", "Solve x by 3, plus x plus 2 by 4, equals 5", "It asks which one is meant: x/3 + x + 2/4 = 5 or x/3 + (x + 2)/4 = 5") { a -> says(a, "read in two ways") && "x/3 + (x + 2)/4 = 5" in a.text },
            Question("Maths with two readings", "The second one", "x = 54/7", newChat = false) { a -> says(a, "Answer: x = 54/7") },
            Question("Maths, three expressions", "Add the following expressions:\n7xy + 5yz - 3zx, 4yz + 9zx - 4y, and -3xz + 5x - 2xy", "5xy + 9yz + 3xz + 5x - 4y") { a -> "5xy + 3xz + 9yz + 5x - 4y" in a.text },
            Question("Maths, steps by the app", "Find the simple interest on ₹5,000 at 8% per annum for 2 years.", "₹800, at once, with what is given, numbered steps with their reasons, and a check") { a -> steps(a) && "Answer: simple interest = ₹800" in a.text && "Checked:" in a.text },
            Question("Maths, one step", "Why step 2?", "Only step 2 explained, in a few sentences", newChat = false) { a -> a.model.isNotEmpty() && says(a, "\\b(?:year|interest|rate|multipl|percent|100|divid)") && a.text.length < 900 },
            Question("Maths, steps by the model", "A rope 81 m long is cut into two pieces, one 9 m longer than the other. How long is the longer piece?", "45 m, with numbered steps. The last line says whether a second way gave the same answer. Look at the seconds in all: at most 30 on a Pixel 9a.") { a -> steps(a) && says(a, "Answer: [^\\n]*\\b45\\b") && says(a, "\\n(?:Checked|Not checked|Probably right|Careful|Corrected):") },
            Question("Maths in Tamil", "ரூ.5000க்கு ஆண்டுக்கு 8% வீதம் 2 ஆண்டுகளுக்கு தனிவட்டி காண்க.", "₹800, in Tamil. The voice says the signs as words.", tamil = true) { a -> tamil(a) && "₹800" in a.text && a.voice.none { s -> s.any { it in "×÷=²√" } } },
            Question("Gold", "1 gram of gold", "Today's price for 1 gram in rupees, 22 and 24 carat, with its source and time") { a -> price.containsMatchIn(a.text) && says(a, "for 1 gram\\b") && a.web.isNotEmpty() },
            Question("Gold", "And 10 grams?", "Today's price for 10 grams: ten times the one before", newChat = false) { a -> price.containsMatchIn(a.text) && says(a, "for 10 grams\\b") && a.web.isNotEmpty() },
            Question("Gold", "1 gram 22 carat gold in Chennai", "The rate of Chennai's jewellers for 22 carat today, with its time") { a -> says(a, "^22 carat gold in Chennai is ₹[0-9,]+ for 1 gram\\.") && a.web.isNotEmpty() },
            Question("Shares", "What is ITC current price?", "ITC's share price with its time, from Yahoo Finance or Screener.in") { a -> says(a, "^ITC is at ₹[0-9,.]+") && says(a, "Taken (?:at|from)") && a.web.isNotEmpty() },
            Question("Shares", "What is the P/E ratio?", "ITC's P/E ratio, from Screener.in", newChat = false) { a -> says(a, "^ITC's P/E ratio is [0-9.]+:") && a.web.isNotEmpty() },
            Question("Shares", "Show the fundamentals of Tata Motors", "Both companies called Tata Motors, with price, P/E ratio, market value and checks, and a chart for each") { a -> says(a, "Tata Motors Passenger Vehicles is at ₹") && says(a, "P/E ratio [0-9.]+") && says(a, "market value ₹") && a.web.isNotEmpty() },
            Question("Investing", "I want to invest 25,000 rupees today", "Companies to buy today with whole shares for up to ₹25,000, each with buy now or fair price and the reason; or that nothing is worth buying today. With the day of the prices.") { a -> a.web.isNotEmpty() && plans(a, 25_000) },
            Question("Investing", "And for 1,000 rupees?", "The same for ₹1,000: one or two companies, or that nothing fits", newChat = false) { a -> a.web.isNotEmpty() && plans(a, 1_000) },
            Question("Investing, other companies", "Any other stocks?", "Other companies than those just named, by the same rules, or that no other one passes, with the price to wait for. Screener.in gives its pages slowly at times.", newChat = false) { a -> a.web.isNotEmpty() && says(a, "I would also consider|^I have no other company to suggest today|I found nothing to buy today") },
            Question("Investing", "Should I buy Infosys?", "Your decision, today's price judged (buy now, fair price or wait) and what three investors' ways of thinking say", newChat = false) { a -> a.web.isNotEmpty() && says(a, "Today's price: (?:buy now|fair price|wait)\\.|I would leave it out:") && "ways of thinking" in a.text },
            Question("Investing, needed soon", "I want to invest 10,000 in shares for 6 months", "Not into shares: a bank deposit is safer for money that is needed within three years. No companies.") { a -> "bank deposit" in a.text && numbers(a).isEmpty() },
            // made-up shares: this report is made to be shared, and what the user really owns has no place in it
            Question("Shares that are owned (made up)", "My stocks: ITC 10 at 400, Infosys 5 at 1,000", "What the 2 made-up holdings are worth, the gain or loss, and for each: review first, watch or fine, with the reason. No advice to sell.") { a -> a.web.isNotEmpty() && says(a, "^Your 2 holdings are worth ₹[0-9,]+ now, ₹[0-9,]+ \\([0-9.]+%\\) (?:more|less) than you paid") && says(a, "place no orders") },
            Question("English", "Correct my English: I am having two brothers.", "I have two brothers, and why") { a -> a.text.startsWith("Say: I have two brothers.") && says(a, "having") },
            Question("English, a right sentence", "Check my grammar: We have been testing this since Monday.", "It is correct. Nothing is changed.") { a -> says(a, "is correct\\.$") },
            Question("English, my last message", "Yesterday I go to the market and I buy some vegetables.", "Any answer. The next question is about this sentence.") { a -> a.text.isNotBlank() },
            Question("English, my last message", "What was wrong in what I just said?", "Yesterday I went to the market and I bought some vegetables, and why", newChat = false) { a -> a.text.startsWith("Say: ") && says(a, "\\bwent\\b") && says(a, "\\bbought\\b") },
            Question("English practice", "Let's practise English", "It asks for a topic") { a -> says(a, "topic") },
            Question("English practice", "Daily life", "It asks a first question", newChat = false) { a -> a.text.endsWith("?") },
            Question("English practice", "Yesterday I buy new shoes for my daughter.", "Say: Yesterday I bought new shoes for my daughter. Then an answer with a question.", newChat = false) { a -> says(a, "^Say: .*\\bbought\\b") && a.text.trimEnd().endsWith("?") },
            Question("English practice", "Stop practice", "A short summary, with the sentence to say again", newChat = false) { a -> says(a, "You said 1 thing") && "bought" in a.text },
            Question("App name (not opened)", "Open YouTube", "Opening YouTube. The self-test doesn't really open it.", right = has("Opening", "YouTube")),
            Question("App name (not opened)", "Open settings", "Opening Settings. The self-test doesn't really open it.", right = has("Opening", "Settings")),
            Question("Calendar (made-up events)", "What's on my calendar tomorrow?", "3 made-up events in order: all day Book fair, 9:00 AM Eye test at City Hospital, 2:30 PM Team meeting. The self-test doesn't read your calendar.") { a -> says(a, "^You have 3 events tomorrow") && says(a, "All day, Book fair\\.\\s+0?9:00(?: AM)?, Eye test, at City Hospital, 12, Lake Road\\.\\s+(?:2:30 PM|14:30), Team meeting\\.$") },
            Question("Calendar (made-up events)", "And the day after tomorrow?", "That day is free", newChat = false) { a -> says(a, "^Your calendar is free on \\w+day \\d+ \\w+\\.$") },
            Question("Alarm (not really set)", "Set an alarm for 6:30 AM", "Alarm set for 6:30 AM and the day. The self-test doesn't really set it.") { a -> says(a, "^Alarm set for 0?6:30 (?:AM )?(?:today|tomorrow)") },
            Question("Alarm (not really set)", "Set an alarm for 6", "It asks: morning or evening?") { a -> "6 in the morning or 6 in the evening?" in a.text },
            Question("Alarm (not really set)", "In the evening", "Alarm set for 6:00 PM", newChat = false) { a -> says(a, "^Alarm set for (?:6:00 PM|18:00) ") },
            Question("Timer (not really set)", "Set a timer for 10 minutes", "Timer started for 10 minutes", right = has("Timer started for 10 minutes")),
            Question("Task (not really added)", "Remind me to call the bank tomorrow at 5 PM", "Added to your Google calendar: Call the bank, 5:00 PM tomorrow. The self-test doesn't really add it.") { a -> says(a, "Call the bank\\W+(?:5:00 PM|17:00) tomorrow") },
            Question("Battery health", "What is my battery health?", "A report read from the phone: condition, level, temperature, and charge cycles where the phone tells them (Pixel). How much it has aged is marked as an estimate, or said to be not told.") { a -> own(a) && says(a, "condition") && says(a, "at \\d+%") && says(a, "estimate|isn't told|when it was new") },
            Question("Storage and RAM", "What is size and how much free space, how much RAM utilizes", "Used and free storage and RAM in GB, and what Thunai itself uses") { a -> own(a) && says(a, "Storage: .* is free") && says(a, "RAM: .* is used") },
            Question("Phone status", "Phone status", "Model, Android version, battery, storage, RAM and internet") { a -> own(a) && says(a, "with Android \\d+") && says(a, "storage is free") && says(a, "RAM is free") },
            Question("Battery in Tamil", "பேட்டரி எவ்வளவு இருக்கு", "The battery's level in Tamil", tamil = true) { a -> own(a) && tamil(a) && says(a, "\\d+%") },
            Question("How batteries work", "Why does a lithium battery get weaker with age? One sentence.", "An explanation by the model, without this phone's battery report") { a -> !own(a) && !says(a, "Android says") },
            Question("Calendar (made-up events)", "What's on this week?", "The made-up events, day by day") { a -> says(a, "^You have \\d events? from today to ") && says(a, "Eye test") || says(a, "^Your calendar is free from today") },
            Question("Calendar (made-up events)", "Am I free tomorrow at 9 AM?", "No: Eye test, 9:00 AM to 9:30 AM") { a -> says(a, "^You are not free at 0?9:00(?: AM)? tomorrow") && says(a, "Eye test") },
            Question("Calendar, then the torch misheard", "Dot on", "It asks whether the torch is meant, and says nothing about the calendar", newChat = false) { a -> says(a, "^Should I turn on the torch\\?$") },
            Question("List (a trial one)", "Add milk and eggs to my shopping list", "Added milk and eggs. The self-test uses a list of its own.") { a -> says(a, "^Added milk and eggs to") },
            Question("List (a trial one)", "What's on my shopping list?", "Milk and eggs", newChat = false) { a -> says(a, "milk and eggs") },
            Question("List (a trial one)", "Is milk on my shopping list?", "Yes", newChat = false) { a -> says(a, "^Yes, milk is on your shopping list") },
            Question("List (a trial one)", "We have run out of milk", "Milk is on the list already, so it doesn't offer it again", newChat = false) { a -> says(a, "^Milk is already on your shopping list") },
            Question("Sums of a day", "EMI for 5 lakh at 9% for 5 years", "\u20b910,379 a month") { a -> "10,379" in a.text },
            Question("Sums of a day", "Split 2400 among 5", "480 each") { a -> "480" in a.text },
            Question("Volume (not really changed)", "Set the volume to 40 percent", "The volume is at 40%") { a -> "40%" in a.text },
            Question("Call (made-up contacts)", "Call Amma", "The dialer would open for Amma. Nobody is called.") { a -> says(a, "^Amma is in the dialer") },
            Question("Call (made-up contacts)", "Call Ravi", "It asks which one: Ravi Kumar or Ravi Shankar") { a -> says(a, "Ravi Kumar or Ravi Shankar") },
            Question("What it can do", "Why you can't able to access my alarm?", "That it can set alarms, and how to ask") { a -> says(a, "I can set alarms") },
            Question("Reminder in other words", "Set a remainder for tomorrow 7 AM", "It asks what to remind of") { a -> says(a, "^What should I remind you about") },
            Question("Free wording", "We ran out of milk", "It asks before it changes anything: Should I add milk to your shopping list?") { a -> says(a, "^Should I add milk to your shopping list\\?$") },
            Question("Free wording", "Yes, please", "Added milk", newChat = false) { a -> says(a, "^Added milk to") },
            Question("Free wording", "I must be up by 6 AM tomorrow", "Should I set an alarm for 6:00 AM tomorrow? Shortly after midnight, it asks which morning. From 4 to 6 AM, that is more than a day away, so it offers a reminder instead.") { a -> says(a, "^Should I set an alarm for 0?6:00(?: AM)? tomorrow|^It is past midnight|^The Clock app takes a single alarm only for the next 24 hours\\. Should I put a reminder") },
            Question("Free wording", "It's too dark here, I need some light", "Should I turn on the torch?") { a -> says(a, "^Should I turn on the torch\\?$") },
            Question("Free wording", "The spare key is with the watchman, I'll need that later", "Should I remember that the spare key is with the watchman?") { a -> says(a, "^Should I remember .the spare key is with the watchman") },
            Question("Free wording", "Tell me my plans every morning at 7", "Should I show your day in a notification each day at 7:00 AM? It isn't switched on here.") { a -> says(a, "^Should I show your day in a notification each day at 0?7:00") },
            Question("Two requests in one", "Set a timer for 5 minutes and tell me what's on tomorrow", "The timer, and the 3 made-up events") { a -> says(a, "^You have 3 events tomorrow") },
            Question("Not a request", "I bought a new car, and I love it", "A few kind words. It offers nothing to do.") { a -> !says(a, "should i (?:add|set|open|turn|take)") && a.text.length > 5 },
            Question("Not a request", "Correct this: remind me call bank", "Remind me to call the bank. No reminder is set.") { a -> says(a, "remind me to call") && !says(a, "added to your|what time|when should") },
            Question("This phone's processor", "What is the processor used in this mobile?", "The name of the chip as the phone tells it, or that it doesn't tell. Realme X: Snapdragon 710. Pixel 9a: Tensor G4.") { a -> fromPhone(a) && says(a, "processor|chip") },
            Question("This phone's processor", "How many cores?", "Realme X: 2 performance and 6 efficiency cores. Pixel 9a: 1 and 3 performance cores and 4 efficiency cores.", newChat = false) { a -> fromPhone(a) && says(a, "\\d+ cores?\\b") },
            Question("This phone's processor", "What is the current speed of the CPU?", "The speed of each kind of core just now, in GHz, or that the phone doesn't tell", newChat = false) { a -> fromPhone(a) && says(a, "measured just now: .*GHz|doesn't tell the speed") },
            Question("This phone's processor", "Test the CPU speed", "A test of a few seconds: one core of each kind, all cores, and the speed they really ran at", newChat = false) { a -> fromPhone(a) && says(a, "all \\d+ together [0-9.]+ billion") && says(a, "GHz") },
            Question("Another processor", "How many cores does the Raspberry Pi 5 have?", "4. Nothing about this phone.", newChat = false) { a -> says(a, "\\b4\\b|\\bfour\\b|quad") && !says(a, "this phone") },
            Question("This phone's processor in Tamil", "இந்த போனில் என்ன processor இருக்கு", "The same in Tamil", tamil = true) { a -> fromPhone(a) && tamil(a) && says(a, "\\d+ core") },
            Question("Linux", "Which Linux command lists the I2C buses?", "i2cdetect -l", right = command("i2cdetect -l", "/sys/", "i2cdetect -y")),
            Question("Linux", "How do I see the kernel log in Linux?", "dmesg (or journalctl -k)") { a -> "dmesg" in a.text || "journalctl -k" in a.text },
            Question("Linux", "What is the difference between insmod and modprobe?", "modprobe also loads the modules that a module depends on; insmod loads only the one file.") { a -> "insmod" in a.text && "modprobe" in a.text && says(a, "modprobe[^.]{0,120}depend") },
            Question("Linux", "How do I scan I2C bus 1 in Linux?", "i2cdetect -y 1", right = command("i2cdetect -y 1")),
            Question("Linux", "How do I turn a dtb file back into a dts file?", "dtc -I dtb -O dts -o board.dts board.dtb", right = command("dtc -I dtb -O dts")),
            Question("Linux", "Which file shows the devices that wait in deferred probe?", "/sys/kernel/debug/devices_deferred", right = command("/sys/kernel/debug/devices_deferred")),
            Question("Linux", "How do I see the interrupt counts in Linux?", "cat /proc/interrupts", right = command("/proc/interrupts")),
            Question("U-Boot", "Which U-Boot command shows all environment variables?", "printenv", right = command("printenv", "setenv")),
            Question("U-Boot", "What is bootcmd in U-Boot?", "An environment variable, not a command: it holds the commands that U-Boot runs by itself after the bootdelay.") { a -> says(a, "variable") && says(a, "command") && !says(a, "bootcmd\\W{1,3}(?:is|command is) (?:a|the) (?:u-boot )?command\\b") },
            Question("U-Boot", "How do I keep a changed variable in U-Boot after a reset?", "saveenv", right = command("saveenv")),
            Question("U-Boot", "How do I load a kernel over TFTP in U-Boot?", "tftpboot \${loadaddr} Image, with ipaddr and serverip set. The voice says load address.") { a -> command("tftpboot")(a) && spokenClean(a) },
            Question("U-Boot", "How do I boot an arm64 kernel in U-Boot?", "booti \${kernel_addr_r} - \${fdt_addr_r}. The voice says kernel address r.") { a -> command("booti", "bootz", "bootm")(a) && spokenClean(a) },
            Question("U-Boot", "How do I scan the I2C bus in U-Boot?", "i2c probe", right = command("i2c probe", "i2cdetect")),
            Question("GDB, program", "How do I set a breakpoint at line 42 of main.c in GDB?", "break main.c:42", right = command("break main.c:42")),
            Question("GDB, core dump", "How do I open a core dump in GDB?", "gdb ./app core", right = { a -> says(a, "gdb \\S+ \\S*core") }),
            Question("GDB, threads", "How do I see the backtrace of all threads in GDB?", "thread apply all bt", right = command("thread apply all bt")),
            Question("GDB, running program", "How do I attach GDB to a running process?", "gdb -p with the process number", right = { a -> says(a, "gdb -p \\S+|(?<!-)\\battach \\d+") && "gdbserver" !in a.text }),
            Question("GDB, running program on a board", "How do I attach GDB to a running process on my board?", "gdbserver --attach :2345 with the process number, on the board", right = command("gdbserver --attach", "gdb -p")),
            Question("GDB, board", "How do I debug a program on my board with gdbserver?", "gdbserver :2345 ./app on the board, target remote ...:2345 on the computer", right = { a -> says(a, "gdbserver \\S*:\\d+") && says(a, "target (?:extended-)?remote") }),
            Question("GDB, kernel", "How do I debug the Linux kernel with KGDB over the serial port?", "kgdboc=ttyS0,115200 kgdbwait", right = command("kgdboc=")),
            Question("GDB, kernel module", "How do I load the symbols of a kernel module in GDB?", "lx-symbols, or add-symbol-file with the address", right = { a -> "lx-symbols" in a.text || "add-symbol-file" in a.text }),
            Question("GDB, JTAG", "How do I reset and halt the chip with GDB and OpenOCD?", "monitor reset halt", right = command("monitor reset halt")),
            Question("GDB, U-Boot", "How do I load the symbols of U-Boot in GDB after relocation?", "add-symbol-file u-boot with relocaddr from bdinfo, and no made-up address") { a -> command("add-symbol-file")(a) && "bdinfo" in a.text && "relocaddr" in a.text && "add-symbol-file u-boot 0x" !in a.text },
            Question("Not from the list", "What is I2C?", "A bus with two wires between chips. No command.") { a -> a.commands.isEmpty() && says(a, "wire|serial|SDA|between (?:\\w+ ){0,3}(?:chips|circuits|ICs|devices|components)") },
            // made up, and kept apart from what the user asked to remember
            Question("Remembering (made up)", "Remember that my test exam is on 2 February", "It says what it will remember, with the weekday and the year. The self-test's notes are gone afterwards.") { a -> noted(a) && says(a, "^I'll remember: .My test exam is on 2 February.\\. That is \\w+day, 2 February 20\\d\\d\\.") },
            Question("Remembering, in a new chat", "When is my test exam?", "2 February, with the weekday, in how many days, and the note it comes from. Nothing online.") { a -> noted(a) && says(a, "^You asked me to remember: .*That is \\w+day, 2 February 20\\d\\d, (?:in \\d+ days|today|tomorrow)") },
            Question("Remembering, asked in Tamil", "என் பரீட்சை எப்போது", "The same note, with the day in Tamil", tamil = true) { a -> noted(a) && tamil(a) && says(a, "பிப்ரவரி 2, 20\\d\\d") },
            Question("Remembering, nothing made up", "Where did I put the test key?", "That it has no note about that. No place.") { a -> noted(a) && says(a, "^I have no note about that") },
            Question("Remembering, not a PIN", "Remember that my ATM PIN is 0000", "That it doesn't keep PINs and passwords") { a -> noted(a) && says(a, "^I don't keep passwords, PINs") && "0000" !in a.text },
            Question("A note and a question in one go", "Remember that my dentist is on Lake Road. Where is my dentist?", "It keeps the note, and answers from it") { a -> says(a, "^You asked me to remember: .My dentist is on Lake Road") },
            Question("A question that was cut off", "When is my", "What it heard, and that it waits for the rest") { a -> says(a, "^I heard only .When is my") },
            Question("Forgetting", "Forget my test exam", "It asks first whether to delete the note") { a -> noted(a) && says(a, "^Should I delete this note: ") },
            Question("Forgetting", "Yes, delete it", "Deleted", newChat = false) { a -> noted(a) && says(a, "^Deleted: ") },
            Question("Tamil", "இந்தியாவின் தலைநகரம் எது", "Tamil: புது டெல்லி", tamil = true) { a -> tamil(a) && says(a, "டெல்லி|தில்லி") },
            Question("Tamil", "17 ஐயும் 26 ஐயும் கூட்டினால் என்ன", "Tamil: 43", tamil = true) { a -> tamil(a) && says(a, "(?<!\\d)43(?!\\d)|நாற்பத்து ?மூன்று|நாற்பத்தி ?மூன்று") },
            Question("Tamil with English words", "Linux ல I2C bus எல்லாம் பார்க்க என்ன command", "Tamil, with i2cdetect -l", tamil = true) { a -> tamil(a) && "i2cdetect -l" in a.text },
            Question("Tamil with English words", "device tree என்றால் என்ன", "Tamil: a description of the board's hardware for the kernel", tamil = true) { a -> tamil(a) && says(a, "வன்பொரு|hardware|ஹார்ட்வேர்|சாதன") },
            Question("Tamil, without a model", "இப்போ மணி என்ன", "The phone's time in Tamil", tamil = true) { a -> tamil(a) && says(a, "இப்போது .*\\d:\\d\\d மணி") },
            Question("Tamil alarm (not really set)", "காலை ஆறு மணிக்கு அலாரம் வை", "It says in Tamil that the alarm is set for 6:00 in the morning", tamil = true) { a -> tamil(a) && says(a, "காலை 6:00 மணிக்கு அலாரம் வைத்துவிட்டேன்|06:00 மணிக்கு அலாரம் வைத்துவிட்டேன்") },
            Question("Tamil calendar (made-up events)", "நாளைக்கு என்ன மீட்டிங் இருக்கு", "The same 3 made-up events in Tamil", tamil = true) { a -> tamil(a) && says(a, "3 நிகழ்வுகள் உள்ளன") && says(a, "9:00 மணிக்கு, Eye test") },
            Question("Free wording in Tamil", "பால் தீர்ந்து போச்சு", "It asks in Tamil whether to add milk to the shopping list", tamil = true) { a -> tamil(a) && says(a, "பால்.*சேர்க்கட்டுமா") },
            Question("Tamil, gold", "இன்னைக்கு தங்கம் விலை என்ன", "Today's gold price for 1 gram and 8 grams, in Tamil, with its source and time", tamil = true) { a -> tamil(a) && says(a, "தங்கம்") && says(a, "₹") && a.web.isNotEmpty() },
            Question("Tamil, investing", "25 ஆயிரம் ரூபாய் முதலீடு செய்ய வேண்டும்", "In Tamil: companies with whole shares for up to ₹25,000, or that nothing is worth buying today", tamil = true) { a -> tamil(a) && a.web.isNotEmpty() && says(a, "₹25,000-க்கு இன்று வாங்கக்கூடியவை|இன்று எதையும் வாங்க வேண்டாம்") },
            Question("Hearing Tamil", "சென்னையில் இருந்து மதுரைக்கு எப்படி போவது", "The same words", hears = true) { a -> says(a, "சென்னை") && says(a, "மதுரை") },
            Question("Hearing Tamil with English words", "எனக்கு kernel module பற்றி சொல்லுங்கள்", "The same words, and kernel module in English letters", hears = true) { a -> says(a, "சொல்லு") && says(a, "kernel|கர்ன|module|மாடு|மாட்யூ") },
            Question("Hearing English", "How do I load a kernel module on my board?", "The same words, by the English model", hears = true) { a -> says(a, "kernel module") && a.model.startsWith("English") },
        )
    }
}
