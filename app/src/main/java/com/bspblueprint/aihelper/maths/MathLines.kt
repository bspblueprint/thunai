package com.bspblueprint.aihelper.maths

/**
 * What the model writes about a problem, line by line. Each line is looked over before it shows: its signs are made plain, and its sums are worked out again.
 * At the first wrong sum it stops, with the right result in the line, so that the model can go on from there.
 */
class MathLines(private val tamil: Boolean, private val onLine: (String) -> Unit) {
    private val pending = StringBuilder()
    /** The lines that are right, as the model reads them again when it goes on. */
    private val kept = mutableListOf<String>()
    private val shown = mutableListOf<String>()
    /** The sum that was wrong in the last line. The model shouldn't write on after it. */
    var slip: MathCheck.Slip? = null; private set
    /** How many wrong results were put right. */
    var fixed = 0; private set
    /** True when a line stays that couldn't be put right. */
    var doubtful = false; private set
    val written get() = kept.joinToString("\n")
    val text get() = shown.joinToString("\n").trim()

    /** False when the model should stop. */
    fun add(piece: String): Boolean {
        if (slip != null) return false
        pending.append(piece)
        while (true) { val at = pending.indexOf("\n"); if (at < 0) return true; val line = pending.substring(0, at); pending.delete(0, at + 1); if (!take(line)) return false }
    }
    /** The last line has no end of its own. */
    fun end() { if (slip == null && pending.isNotBlank()) take(pending.toString()); pending.clear() }
    /** The model goes on after the line that was put right. */
    fun goOn() { slip = null; pending.clear() }

    private fun take(raw: String): Boolean {
        val line = MathText.plain(raw).replace(Regex("(?<=[0-9A-Za-z)²³]) ?\\* ?(?=[-0-9A-Za-z(√])(?!\\*)"), " × ").trimEnd()
        if (line.isBlank() || line.trim() in setOf("```", "---")) return true
        // nothing comes after the answer
        if (shown.any(::isAnswer)) return true
        val s = MathCheck.slip(line)
        val good = if (s == null) line else MathCheck.put(line, s)
        if (s != null && s.at.isEmpty()) doubtful = true
        if (s != null && !s.at.isEmpty()) fixed++
        kept += good
        for (l in lay(good)) { shown += l; onLine(l) }
        // when it is the answer's own line, there is nothing left to go on with
        if (s != null && !s.at.isEmpty() && !isAnswer(good)) { slip = s; return false }
        return true
    }
    private fun isAnswer(l: String) = MathCheck.answer(l) != null

    /** The shape of the explanations that the code writes: bold names, and each calculation on a line of its own. */
    private fun lay(line: String): List<String> {
        val l = line.trim().replace("**", "")
        Regex("^(Given|Find|To find|கொடுத்தது|கொடுக்கப்பட்ட\\S*|கண்டுபிடிக்க\\S*(?: வேண்டியது)?)\\s*:\\s*(.*)$", RegexOption.IGNORE_CASE).find(l)?.let { m -> return listOf("**${m.groupValues[1]}:** ${m.groupValues[2]}") }
        MathCheck.answer(l)?.let { return listOf("", "**${if (tamil) "விடை" else "Answer"}: $it**") }
        val step = Regex("^(?:Step |படி )?(\\d+)[.):]\\s*(.*)$", RegexOption.IGNORE_CASE).find(l) ?: return listOf(l)
        val body = step.groupValues[2]; val first = if (step.groupValues[1] == "1") listOf("") else emptyList()
        val cut = Regex(":\\s+(?=[^:]*[0-9a-z√(][^:]*$)", RegexOption.IGNORE_CASE).find(body)?.range
        val sum = cut?.let { body.substring(it.last + 1) }
        // only a calculation goes to its own line, not the rest of a sentence
        return first + if (sum != null && (sum.any { it in "=≈" } || Regex("[\\p{L}\\p{M}]{3,}").findAll(sum).count() == 0)) listOf("${step.groupValues[1]}. ${body.substring(0, cut.first)}:", sum) else listOf("${step.groupValues[1]}. $body")
    }
}

/** What the model is told about a maths problem. It gets a chat of its own for that, without the rest of the open one. */
object MathPrompt {
    const val SYSTEM = "You teach maths to school students in India, in short numbered steps. Write each step in one line: what to do and why, then a colon, then the calculation with its result. " +
        "Use at most 5 steps. Write plain text like 3/4, x² and √49, never LaTeX. End with a line that starts with \"Answer:\". Answer in the language of the question."
    private val EXAMPLES = listOf(
        "A shop sells 6 pens for ₹90. Ravi buys 10 pens and pays with a ₹200 note. How much does he get back?" to
            "Given: 6 pens cost ₹90, Ravi buys 10 pens and gives ₹200.\nFind: the money he gets back.\n1. All pens cost the same, so divide to get the price of 1 pen: 90 ÷ 6 = 15\n2. He buys 10 pens, so multiply the price of one by 10: 15 × 10 = 150\n3. The change is what he gave minus the cost: 200 - 150 = 50\nAnswer: ₹50",
        "Two numbers add up to 50. One of them is 8 more than the other. Find the numbers." to
            "Given: the sum is 50, one number is 8 more than the other.\nFind: the two numbers.\n1. Call the smaller number x, then the other is x + 8, and their sum is 50: x + (x + 8) = 50\n2. Add the like terms: 2x + 8 = 50\n3. Take 8 away from both sides, so that only 2x is left: 2x = 42\n4. Divide both sides by 2 to get x: x = 21\n5. The other number is 8 more: 21 + 8 = 29\nAnswer: 21 and 29")
    private val EXAMPLES_TAMIL = listOf(
        "ஒரு வகுப்பில் 40 மாணவர்கள். அவர்களில் 30% பேர் பேருந்தில் வருகிறார்கள். மற்றவர்கள் எத்தனை பேர்?" to
            "கொடுத்தது: 40 மாணவர்கள், 30% பேர் பேருந்தில் வருகிறார்கள்.\nகண்டுபிடிக்க: மற்ற மாணவர்களின் எண்ணிக்கை.\n1. 30% என்பது 100-ல் 30, எனவே 40-ஐ 30/100 ஆல் பெருக்க வேண்டும்: 40 × 30/100 = 12\n2. மற்றவர்களை அறிய மொத்தத்தில் இருந்து கழிக்க வேண்டும்: 40 - 12 = 28\nவிடை: 28 மாணவர்கள்",
        "இரண்டு எண்களின் கூடுதல் 50. ஒன்று மற்றதை விட 8 அதிகம். அந்த எண்களைக் காண்க." to
            "கொடுத்தது: கூடுதல் 50, ஒரு எண் மற்றதை விட 8 அதிகம்.\nகண்டுபிடிக்க: இரண்டு எண்கள்.\n1. சிறிய எண் x என்றால் மற்ற எண் x + 8, அவற்றின் கூடுதல் 50: x + (x + 8) = 50\n2. ஒத்த உறுப்புகளைக் கூட்டுக: 2x + 8 = 50\n3. 2x மட்டும் இருக்க இருபுறமும் 8-ஐக் கழிக்க: 2x = 42\n4. x-ஐப் பெற இருபுறமும் 2 ஆல் வகுக்க: x = 21\n5. மற்ற எண் 8 அதிகம்: 21 + 8 = 29\nவிடை: 21, 29")
    private const val SHORT = "\n\n(We are talking aloud: at most 3 short steps.)"

    private fun talk(system: String, examples: List<Pair<String, String>>) = listOf("system" to system) + examples.flatMap { (q, a) -> listOf("user" to q, "assistant" to a) }
    /** What the model can read before a question comes. */
    fun start(tamil: Boolean) = talk(SYSTEM, if (tamil) EXAMPLES_TAMIL else EXAMPLES)

    /** [before]: the problem and its explanation that the new one speaks of. */
    fun chat(q: String, short: Boolean, before: Pair<String, String>?): List<Pair<String, String>> =
        start(Tutor.isTamil(q)) + (before?.let { listOf("user" to it.first, "assistant" to it.second.replace("**", "").take(1500)) } ?: emptyList()) + ("user" to q + if (short) SHORT else "")

    /** After a wrong sum: the lines so far with the right result, and the request to go on. */
    fun goOn(chat: List<Pair<String, String>>, lines: MathLines, slip: MathCheck.Slip): List<Pair<String, String>> =
        chat + ("assistant" to lines.written) + ("user" to if (Tutor.isTamil(chat.last().second)) "கடைசிக் கணக்கின் சரியான விடை ${slip.right}. அதிலிருந்து தொடரவும். மீதமுள்ள படிகளையும் \"விடை:\" வரியையும் மட்டும் எழுதவும்." else "The right result of the last calculation is ${slip.right}. Go on from there. Write only the remaining steps and the line with \"Answer:\".")

    // ---------- the second way ----------

    const val SIGNS = "Turn the maths problem into signs, so that a computer can solve it. Do not solve it. If something is unknown, write \"x = what x stands for\" and an equation with x in the next line. Use no other letter than x. " +
        "The last line is \"answer:\" and what is asked, as a calculation. Use only numbers, x, + - * / ^ ( ) sqrt and =."
    private val SIGNS_EXAMPLES = listOf(
        "A shop sells 6 pens for ₹90. Ravi buys 10 pens and pays with a ₹200 note. How much does he get back?" to "answer: 200 - 90 / 6 * 10",
        "Two numbers add up to 50. One of them is 8 more than the other. Find the numbers." to "x = the smaller number\nx + (x + 8) = 50\nanswer: x, x + 8",
        "ஒரு வகுப்பில் 40 மாணவர்கள். அவர்களில் 30% பேர் பேருந்தில் வருகிறார்கள். மற்றவர்கள் எத்தனை பேர்?" to "answer: 40 - 40 * 30 / 100",
        "The square of a number is 12 more than the number. Find the positive number." to "x = the number\nx^2 = x + 12\nanswer: x")
    val signsStart = talk(SIGNS, SIGNS_EXAMPLES)
    fun inSigns(q: String) = signsStart + ("user" to q)

    // ---------- what is said about the check ----------

    fun checked(tamil: Boolean) = if (tamil) "சரிபார்த்தது: செயலி இந்தக் கணக்கை வேறு வழியிலும் செய்தது. அதே விடை வந்தது." else "Checked: the app worked the problem out in a second way and got the same answer."
    fun likely(tamil: Boolean, other: String) = if (tamil) "இரண்டு முறை செய்தபோதும் இதே விடை வந்தது, ஆனால் வேறு வழியில் $other வந்தது. உங்கள் புத்தகத்துடன் ஒப்பிடுங்கள்." else "Probably right: I got this answer twice, but another way gave $other. Compare it with your book."
    fun twice(tamil: Boolean) = if (tamil) "சரிபார்த்தது: இரண்டாவது முறை செய்தபோதும் அதே விடை வந்தது." else "Checked: a second try gave the same answer."
    fun checking(tamil: Boolean) = if (tamil) "சரிபார்க்கிறேன்…" else "Checking the answer…"
    fun onceMore(tamil: Boolean) = if (tamil) "வேறு வழியில் வேறு விடை வந்தது. மீண்டும் ஒருமுறை செய்கிறேன்…" else "A second way gave another answer. Working it out once more…"
    /** The explanation before it was wrong, and may have been read aloud already. */
    fun corrected(tamil: Boolean, answer: String) = if (tamil) "திருத்தம்: முதலில் வந்த விடை தவறு. சரியான விடை $answer. வேறு வழியிலும் அதே விடை வந்தது." else "Corrected: my first answer was wrong. It is $answer, and a second way gave the same."
    fun unchecked(tamil: Boolean) = if (tamil) "இந்த விடையை என்னால் வேறு வழியில் சரிபார்க்க முடியவில்லை. உங்கள் புத்தகத்துடன் ஒப்பிடுங்கள்." else "Not checked: I couldn't check this answer in a second way, so compare it with your book."
    fun unsure(tamil: Boolean, other: String) = if (tamil) "கவனம்: வேறு வழியில் செய்தபோது வேறு விடை வந்தது ($other). எனவே இந்த விடை தவறாக இருக்கலாம்." else "Careful: a second way gave another answer, $other. So this answer may be wrong."

    /** The line under an explanation: whether the answer was found a second way, and if not, that it wasn't. */
    fun note(tamil: Boolean, answer: String?, second: MathCheck.Setup?, lines: MathLines): String = when (if (answer == null || second == null || lines.doubtful) null else MathCheck.agree(answer, second)) {
        null -> unchecked(tamil)
        true -> if (second!!.onlySaid) twice(tamil) else checked(tamil)
        false -> unsure(tamil, second!!.shown)
    }

    /** What goes with "why step 2?", so that the model explains that step and nothing else. */
    fun aboutStep(q: String, n: Int, step: String) = if (Tutor.isTamil(q)) "\n\n(உங்கள் விளக்கத்தில் படி $n: \"${step.replace("\n", " ")}\". இந்த ஒரு படியை மட்டும், ஏன் அப்படிச் செய்கிறோம் என்று எளிய தமிழில் 2 முதல் 4 சிறு வாக்கியங்களில் விளக்கவும்.)"
        else "\n\n(Step $n of your explanation was: \"${step.replace("\n", " ")}\" Explain only this step: why we do it and what happens to the numbers, in 2 to 4 short sentences that a school student understands. Plain text, no LaTeX.)"
    /** Goes with a photo of a problem. */
    const val PHOTO = "\n\n(If the photo shows a maths problem, first write the problem as you read it after \"Given:\". Then solve it in at most 5 numbered steps. Each step in one line: what to do and why, a colon, the calculation with its result. End with a line that starts with \"Answer:\". Plain text, no LaTeX.)"
}
