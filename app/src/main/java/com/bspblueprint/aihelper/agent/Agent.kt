package com.bspblueprint.aihelper.agent

import com.bspblueprint.aihelper.daily.CallTalk
import com.bspblueprint.aihelper.daily.DayTalk
import com.bspblueprint.aihelper.daily.Digits
import com.bspblueprint.aihelper.daily.ListTalk
import com.bspblueprint.aihelper.daily.PhoneTalk
import com.bspblueprint.aihelper.notes.NoteTalk
import com.bspblueprint.aihelper.phone.CalendarTalk
import com.bspblueprint.aihelper.phone.ClockTalk
import com.bspblueprint.aihelper.phone.DayBrief
import com.bspblueprint.aihelper.phone.PhoneFacts
import com.bspblueprint.aihelper.phone.PhoneNow
import com.bspblueprint.aihelper.phone.Times
import com.bspblueprint.aihelper.phone.Times.B
import com.bspblueprint.aihelper.phone.Times.E
import java.time.LocalDate

/**
 * Free wording: "we ran out of milk", "it's too dark here", "I must be up by 6". The rules come first. Only when none fits, and the sentence sounds like something the app can do
 * ([mayBe]), the model picks one of the app's own actions and writes it as a short line. The code checks that line: every time, name and thing must be in the sentence itself.
 * Then it asks before it changes anything, and does the step. The model never does or claims one. A plain part, free of Android.
 */
object Agent {
    sealed interface Job {
        /** Set, or a question that is still open. */
        data class Clock(val step: ClockTalk.Step) : Job
        data class OnDay(val ask: CalendarTalk.Ask.OnDay) : Job
        data class More(val ask: DayTalk.Ask) : Job
        data class Listed(val d: ListTalk.Do) : Job
        data class Call(val who: CallTalk.Wish) : Job
        data class Open(val app: String) : Job
        data class Phone(val d: PhoneTalk.Do) : Job
        /** Something to keep, in the user's own words. */
        data class Note(val text: String, val tamil: Boolean) : Job
        /** The morning brief: [at] is in minutes after midnight, null for the time that is set. */
        data class Brief(val on: Boolean, val at: Int?, val tamil: Boolean) : Job
        /** It only looks, so it needs no yes. */
        val reads: Boolean get() = this is OnDay || this is More || this is Listed && d is ListTalk.Do.Read
    }

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val W = "[\\p{L}\\p{M}]*"

    // ---------- is it worth asking the model? ----------
    private val about = r(
        "$B(?:(?:ran|run|running|runs) (?:out|low)|(?:is|are|'s|am|'m) (?:almost |nearly |all )?(?:out of|over|finished|gone|empty)|finished|no more|out of|buy|bought|shop(?:ping)?|grocer(?:y|ies)|supermarket|the list|(?:we|i) need (?!to |you |your |help|it |a (?:job|break|friend|plan))|need (?:some|more|a few|to (?:buy|get|be|wake|call|talk|speak|go|pay|leave))|get up|got (?:the|it|them)|" +
            "wake|be up|up (?:by|at)|out of bed|oversle(?:ep|pt)|alarm|ring|buzz|beep|ping|nudge|count ?down|remind$W|reminders?|remainders?|remember|forget|miss|in mind|minutes?|" +
            "packed|planned|on my plate|supposed to|appointments?|meetings?|busy|free|fit in|tied up|booked|be somewhere|schedule|calendar|plans? (?:for|on)|" +
            "(?:every|each) (?:morning|day)|daily|morning (?:brief(?:ing)?|summary|updates?|notifications?)|keep hold|hold on to (?:this|that)|for later|(?:need|ask|find|know|want|look for) .{0,20}(?:later|again|some day|one day)|lose track|" +
            "talk to|speak (?:to|with)|chat with|on the (?:phone|line)|put me through|connect me|call|dial|take me to|bring up|launch|open|go to|watch(?:ing)?|see my|" +
            "dark|light|torch|hear|loud(?:er)?|quiet(?:er)?|volume|sound|noisy)$E|\\d ?(?:[ap]\\.?m\\b|o'?clock)" +
            "|தீர்ந்|முடிஞ்சு|காலி|வாங்க|மறக்க|மறந்|எந்திரி|எழுந்|எழுப்|அலார|டைமர்|நிமிஷ|நிமிட|ஞாபக|நினைவு|நினைவூட்|பிஸி|ஃப்ரீ|பிளான்|மீட்டிங்|சந்திப்பு|பேசணும்|பேச வேண்டும்|கூப்பிடு|போன் |இருட்டா|இருட்டு|லைட்|டார்ச்|கேக்க|கேட்க|சத்தம்|லிஸ்ட்|மணிக்கு|கட்டணும்|திற|தினமும்|அப்புறம்|காலை (?:அறிவிப்|சுருக்க)",
    )
    /** Someone speaks of themselves, or tells the phone to do something. */
    private val own = r("$B(?:i|i'm|i'll|i've|me|my|we|we're|our|us|you|your|it's|its|here|now|that's|need|today|tonight|tomorrow|please|let|make|put|get|keep|note|add|ring|wake|open|take|bring|start|stop|count|ping|nudge|anything|something|(?:sun|mon|tues|wednes|thurs|fri|satur)day|[a-z]+ (?:is|are) (?:almost |nearly |all )?(?:over|finished|gone|out|empty))$E|[\\u0B80-\\u0BFF]")
    private val other = r(
        "^(?:(?:hey|hi|ok|okay|so|and|please|thunai|can you|could you)[ ,]+)*(?:why|how(?! (?:busy|full|packed|free))|who|explain|describe|define|write|draft|compose|correct|rewrite|rephrase|translate|summari[sz]e|tell me (?:a|an|about|why|how|more)|give me (?:a|an|some|ideas|tips|the (?:code|command))|suggest|recommend|compare|teach|what (?:is|are) (?:a|an|the (?:difference|meaning|best|use|purpose|capital))|what (?:does|do you (?:think|mean|say)|did you|if)|which (?:is|command|one))$E" +
            "|$B(?:linux|kernel|driver|u-?boot|gdb|yocto|register|interrupts?|i2c|spi|uart|gpio|code|script|python|kotlin|java|compiler?|board|device tree|overlay|command|firmware|gpu|cpu|instruction|stock|shares?|nifty|sensex|sentence|grammar|meaning|message|mail|e-?mail|letter|essay|story|poem|joke)$E|:\\s|எப்படி|ஏன்$E|என்றால் என்ன|ன்னா என்ன|கதை|மொழிபெயர்|திருத்து",
    )
    /** What it doesn't do is left to the model's own words. */
    private val remind = r("$B(?:remind$W|reminders?|nudge|ping|remember|don't let me|forget)$E|ஞாபக|நினைவு|மறக்க")
    private val never = r("$B(?:send|pay|transfer|delete|cancel|order|book|reserve|remove all|uninstall|post|tweet|reply)$E|அனுப்பு|டெலிட்|அழி|கேன்சல்")
    private val past = r("$B(?:yesterday|last (?:week|night|month|year)|had a|was|were|did|went|talked|ago)$E|நேற்று|நேத்து")

    /** "Curd is not there, add that also": no word gives it away, but it isn't a question about the world either. */
    private val asks = r("^(?:(?:hey|hi|ok|okay|so|and|please|thunai)[ ,]+)*(?:what|when|where|which|is|are|was|were|do|does|did|has|have|should|would|will|can|could)$E|\\?$|(?:என்ன|எது|யார்|எங்கே|எங்க|எவ்வளவு|எப்போ|எப்போது|எத்தனை)\\s*[?.!]*$")
    /** Talk that needs no hands. */
    private val talk = r("^(?:(?:hey|hi|hello|thanks|thank you|good (?:morning|afternoon|evening|night)|ok|okay|yes|no|sure|bye|nice|great|super|wow)$E[ ,.!]*)+$|^(?:i am|i'm|i feel|i think|i like|i love|i hate|my name|you are (?:a|an|very|so)|remember that|tell me|show me|search|convert|calculate|(?:the|a|an|my) [a-z]+ (?:is|was) (?:a|an|the))$E|[\\d₹]\\s*(?:ms|kg|km|gram|rupees|ரூபாய்)|$B(?:price|rate|p/?e|fundamentals|gold|bank|invest$W|fund|nav)$E")

    /** "Give me a short summary of my day at 8 AM daily" */
    private val eachDay = r("^(?=.*$B(?:every|each|daily)$E).*$B(?:my (?:day|plans?|meetings?|calendar|schedule|agenda))$E")

    /** A plain rule for every question, so that an ordinary one costs nothing. */
    fun mayBe(question: String): Boolean {
        val q = question.trim().replace('\u2019', '\'')
        if (q.length !in 6..140 || '\n' in q || q.split(' ').size > 25) return false
        if (other.containsMatchIn(q) && !eachDay.containsMatchIn(q) || never.containsMatchIn(q) && !remind.containsMatchIn(q) || past.containsMatchIn(q) && !r("supposed to|already|have to|keep hold|later|again").containsMatchIn(q)) return false
        return about.containsMatchIn(q) && own.containsMatchIn(q) || !asks.containsMatchIn(q) && !talk.containsMatchIn(q) && q.split(' ').size in 4..14
    }

    // ---------- what the model reads and writes ----------
    const val MAX_TOKENS = 48
    /** Two lines are enough. */
    fun enough(out: CharSequence) = out.trimStart().count { it == '\n' } >= 2

    /** Measured, see the README. The names in the examples are nobody's. */
    fun turns(question: String): List<Pair<String, String>> = START + ("user" to question.trim())
    private const val RULES = "You turn one sentence that someone says to their phone into the phone's own commands. Reply with commands only, one a line, two at most:\n" +
        "alarm: <time and day>\n" +
        "timer: <minutes>\n" +
        "remind: <what> ; <time and day>\n" +
        "calendar: <day, or next, or free at time and day>\n" +
        "add: <things to buy or note>\n" +
        "off: <things that are bought or no longer needed>\n" +
        "list\n" +
        "call: <name>\n" +
        "open: <app>\n" +
        "torch: on or off\n" +
        "volume: up or down\n" +
        "note: <a fact to keep for later, as it was said>\n" +
        "brief: <on and a time each morning, or off>\n" +
        "none\n" +
        "Use only what the sentence says, never add a time, a day or a name. Reply none for questions about the world, advice, chat, feelings, texts to write, correct or translate, and for anything that isn't in the list, like sending, paying or deleting. Write times and days in English. Keep things and names as they were said."
    private val EXAMPLES = listOf(
        "We ran out of soap" to "add: soap",
        "I have to be up by 5:15 AM on Monday" to "alarm: 5:15 AM Monday",
        "What is soap made of?" to "none",
        "Tell me when 8 minutes are over" to "timer: 8 minutes",
        "Am I tied up on Thursday?" to "calendar: Thursday",
        "Correct this: we ran out of soap" to "none",
        "I want to talk to Kavin and it's too dark here" to "call: Kavin\ntorch: on",
        "நாளைக்கு 9 மணிக்கு வாடகை கட்டணும், மறக்காம சொல்லு" to "remind: வாடகை கட்டணும் ; 9 tomorrow",
        "I had a bad day" to "none",
        "Is there anything for me this week?" to "calendar: week",
        "Got the soap already" to "off: soap",
        "I need to learn to swim" to "none",
        "சோப்பு முடிஞ்சு போச்சு" to "add: சோப்பு",
        "கவின்கிட்ட பேசணும்" to "call: கவின்",
        "At 6 PM I have to water the plants" to "remind: water the plants ; 6 PM",
        "What should I buy for a picnic?" to "none",
        "What is still on my list?" to "list",
        "I bought a new bike" to "none",
        "When is my next one?" to "calendar: next",
        "Do I have time at 2 PM tomorrow?" to "calendar: 2 PM tomorrow",
        "I'd like to hear songs on Spotify" to "open: Spotify",
        "கொஞ்சம் சத்தமா பேசு" to "volume: up",
        "Your voice is too much for me" to "volume: down",
        "எனக்கு தூக்கம் வருது" to "none",
        "The plumber takes 400 a visit, that's good to have for later" to "note: the plumber takes 400 a visit",
        "Every morning at 6:30 I'd like to hear what my day looks like" to "brief: on ; 6:30 AM",
        "My cousin's shop opens at 10" to "none",
        "I don't want that message each morning any more" to "brief: off",
        "ஸ்கூட்டர் கோவில் பின்னாடி நிக்குது, அப்புறம் கேப்பேன்" to "note: ஸ்கூட்டர் கோவில் பின்னாடி நிக்குது",
        "Good morning, how are you?" to "none",
        "The sugar is almost over" to "add: sugar",
        "I have to take my vitamins at 7 PM today" to "remind: take my vitamins ; 7 PM today",
        "What do I have to buy?" to "list",
        "Can I squeeze in a visit at 1 PM?" to "calendar: 1 PM",
        "Correct this: remind me water plants" to "none",
    )
    /** The examples do most of the work: with the rules alone Gemma began to reason aloud. */
    val START: List<Pair<String, String>> = listOf("system" to RULES) + EXAMPLES.flatMap { (said, line) -> listOf("user" to said, "assistant" to line) }

    private val line = Regex("^\\W*(alarm|timer|remind|calendar|add|off|list|call|open|torch|volume|note|brief|none)\\b *:? *(.*)$", RegexOption.IGNORE_CASE)

    /** The jobs in [out] that hold against the sentence [question]. Empty when there is none, or when one of them doesn't hold: half of what was meant would be worse than a question. */
    fun read(out: String, question: String, now: PhoneNow): List<Job> {
        val lines = out.lines().map { it.trim() }.filter { it.isNotEmpty() }.take(2).map { line.find(it) ?: return emptyList() }.map { it.groupValues[1].lowercase() to it.groupValues[2].trim().trimEnd('.') }.distinct()
            .let { l -> if (l.size == 2 && l[0].first == l[1].first && l[0].first in setOf("add", "off")) listOf(l[0].first to "${l[0].second}, ${l[1].second}") else l }
        if (lines.any { it.first == "none" }) return emptyList()
        val q = question.trim().replace('\u2019', '\''); val tamil = q.any { it in '\u0B80'..'\u0BFF' }
        // "milk also finished": what is over is needed, not done with
        return lines.map { (w, of) -> (if (w == "off" && gone.containsMatchIn(q) && !had.containsMatchIn(q)) "add" else w) to of }.map { (what, of) -> job(what, of, q, lines.size == 1, tamil, now) ?: return emptyList() }
    }

    private val gone = r("$B(?:over|finished|empty|out of|no more|ran out)$E|தீர்ந்|முடிஞ்|காலி")
    private val had = r("$B(?:bought|got (?:the|it|them|some)|picked|purchased|no longer|don't need|not needed)$E|வாங்கிட்ட|வாங்கியாச்சு")

    /** "Turn on dark mode" isn't about the torch, "List the planets" asks for no list of one's own, and "Add me to the group" is for another app. */
    private val light = r("$B(?:torch|flash ?light|flash|light|lamp|dark(?! (?:mode|theme))|(?:can't|cannot|can not) see|bright)|டார்ச்|லைட்|இருட்டு|வெளிச்ச")
    private val ownList = r("$B(?:lists?|shopping|shop|groceries|grocery|buy|bought|need|store|market|supermarket)$E|லிஸ்ட்|வாங்க|கடை|பட்டியல்")
    private val lists = r("^(?:(?:please|can you|could you)[ ,]+)*list$E|$B(?:list of|lines|files?|logs?|folders?|director(?:y|ies))$E")
    private val elsewhere = r("$B(?:add|put|include) (?:me|him|her|them|us|this number)$E|$B(?:to|in|into) (?:the|my|a|our) (?:[\\p{L}]+ )?(?:group|team|class|contacts?|playlist|story|status|chat|channel|bill|sentence|code|file)$E")

    private fun job(what: String, of: String, q: String, alone: Boolean, tamil: Boolean, now: PhoneNow): Job? = when (what) {
        // two wishes in one line: one of them would be lost
        "alarm" -> if (';' in of) null else Job.Clock(ClockTalk.make(ClockTalk.Kind.Alarm, time(of, q, alone, now), "", tamil, now))
        "timer" -> Times.find(q, timer = true).let { h -> if (h.seconds != null && !h.several) h else Times.find(of, timer = true).takeIf { it.seconds != null && numbersOf(of).all { n -> n in numbersOf(q) } } }?.let { Job.Clock(ClockTalk.make(ClockTalk.Kind.Timer, it, "", tamil, now)) }
        "remind" -> { val (thing, at) = of.split(';', limit = 2).let { it[0].trim() to it.getOrElse(1) { "" }.trim() }; Job.Clock(ClockTalk.make(ClockTalk.Kind.Task, time(at, q, alone, now), title(thing, q), tamil, now)) }
        "calendar" -> calendar(of, q, alone, tamil, now)
        "add" -> things(of, q).takeIf { it.isNotEmpty() && !elsewhere.containsMatchIn(q) }?.let { Job.Listed(ListTalk.Do.Add(null, it, tamil)) }
        "off" -> things(of, q).takeIf { it.isNotEmpty() }?.let { Job.Listed(ListTalk.Do.Remove(null, it, tamil)) }
        "list" -> if (!ownList.containsMatchIn(q) || lists.containsMatchIn(q)) null else Job.Listed(ListTalk.Do.Read(null, tamil))
        "call" -> of.trim('"', ' ').takeIf { it.isNotEmpty() && it.split(' ').size <= 3 && said(it, q) }?.let { Job.Call(CallTalk.Wish(it, null, "", tamil)) }
        "open" -> of.trim('"', ' ').takeIf { it.isNotEmpty() && it.split(' ').size <= 3 && said(it, q) }?.let { Job.Open(it) }
        "torch" -> if (!light.containsMatchIn(q)) null else Job.Phone(PhoneTalk.Do.Torch(!of.startsWith("off", true), tamil))
        "volume" -> when (of.lowercase().substringBefore(' ')) { "up" -> Job.Phone(PhoneTalk.Do.Volume(true, null, tamil)); "down" -> Job.Phone(PhoneTalk.Do.Volume(false, null, tamil)); else -> null }
        "note" -> note(of, q)?.let { Job.Note(it, tamil) }
        "brief" -> if (!routine.containsMatchIn(q)) null else if (of.startsWith("off", true)) Job.Brief(false, null, tamil) else on(of.substringAfter(';', ""), q, tamil, now)
        else -> null
    }

    /** "Our cat is called Mimi" is only told; "I'll need that later" asks for more. */
    private val keep = r("$B(?:later|again|afterwards|some ?day|one day|some ?where|(?:need|have|keep|store|save|lose|hold on to|hold of|find|remember|note|forget|track of) (?:it|this|that|them)|keep|track of|lose it|good to (?:know|have)|in mind|handy|for (?:me|the record))$E|அப்புறம்|பிறகு|தேவை|மறந்|மறக்க|ஞாபக|நினைவ")
    /** "I run every morning" isn't about the brief, and "a joke every morning" isn't either. */
    private val briefAsked = r("$B(?:morning|daily) (?:brief(?:ing)?|summary)$E")
    private val routine = r("^(?=.*(?:$B(?:mornings?|daily|every ?day|each day|brief(?:ing)?)$E|காலை|தினம|தினசரி)).*(?:$B(?:(?:my|the|our) (?:day|plans?|schedule|agenda|calendar|meetings?|appointments?|diary)|what(?:'s| is| do i have) on|(?:morning|daily) (?:[a-z]+ )?(?:brief(?:ing)?|summary|updates?|messages?|notifications?|notice|reminder|thing)|brief(?:ing)?|(?:message|notification|update|summary)s? (?:each|every|in the) (?:morning|day))$E|அறிவிப்|சுருக்க|என் நாள|என் காலண்டர|என்ன (?:வேலை|பிளான்|மீட்டிங்|இருக்கு))")
    private fun on(of: String, q: String, tamil: Boolean, now: PhoneNow) = Job.Brief(true, time(of, q, true, now).clock?.let { (it.hour % 12 + if (it.half == Times.Half.PM || it.half == null && it.hour > 12) 12 else 0) * 60 + it.minute }, tamil)
    private val always = r("$B(?:(?:every|each) (?:morning|day)|every ?day|daily)$E|தினம|தினசரி")
    private val stops = r("$B(?:stop|no|not|don'?t|off|never|cancel|without)$E|வேண்டாம்|வேணாம்|நிறுத்")
    /** "Tell me my plans every morning at 7" needs no model: the calendar's rules know what it is about, but they only read one day or a week. */
    fun eachMorning(question: String, now: PhoneNow): Job.Brief? = question.trim().replace('\u2019', '\'').let { q -> if (!always.containsMatchIn(q) || !routine.containsMatchIn(q) || stops.containsMatchIn(q) || other.containsMatchIn(q) && !eachDay.containsMatchIn(q) && !briefAsked.containsMatchIn(q) || r("$B(?:news|weather|market)$E").containsMatchIn(q) && !eachDay.containsMatchIn(q)) null else on("", q, q.any { it in '\u0B80'..'\u0BFF' }, now) }
    /** What is kept has to be the user's own words: the piece that the model picked if it stands in the sentence like that, and else all of it. A left out "not" would turn it around. */
    private fun note(of: String, q: String): String? {
        if (words(of).size < 2 || !said(of, q) || !keep.containsMatchIn(q) || NoteTalk.isSecret(q)) return null
        val at = q.lowercase().indexOf(of.lowercase().trim('"', ' ', '.', ','))
        return (if (at >= 0) q.substring(at, at + of.trim('"', ' ', '.', ',').length) else q).trim(' ', ',', '.', '!').replaceFirstChar(Char::uppercase)
    }

    private fun numbersOf(s: String) = Regex("\\d+").findAll(Digits.of(s)).map { it.value.trimStart('0') }.toSet()
    private val halfSaid = r("\\d ?[ap]\\.? ?m\\b|$B(?:morning|afternoon|evening|night|tonight|noon|midnight)$E|காலை|காலைல|மதிய|மாலை|சாயங்கால|சாயந்திர|இரவு|ராத்திரி|நைட்")

    /** The time in the sentence itself. Only when it holds two, the one that the model gave to this job, and only with the numbers and days that were said. */
    private fun time(of: String, q: String, alone: Boolean, now: PhoneNow): Times.Heard {
        val here = Times.find(q, now.clock24)
        val h = if (alone && !here.several && !here.unclear) here else Times.find(of, now.clock24).let { m ->
            if (m.several || m.unclear || !numbersOf(of).all { it in numbersOf(q) }) Times.Heard(null, here.day.takeIf { alone }, null, "")
            else m.copy(clock = m.clock?.let { c -> if (c.half != null && !halfSaid.containsMatchIn(q)) Times.Clock(if (c.hour % 12 == 0) 12 else c.hour % 12, c.minute, null) else c }, day = m.day?.takeIf { d -> d == here.day || sayDay(d, q) })
        }
        return Times.Heard(h.clock, h.day, h.seconds, "")
    }
    private fun sayDay(d: Times.Day, q: String) = q.split(r("[,.;]| and | then ")).any { Times.find(it).day == d }

    private val small = r("^(?:the|and|for|to|my|a|an|of|at|on|in|some|with|be|have|has|is|are|do|go|get|take|i|me|you|it|that|this|need|must)$")
    private fun words(s: String) = s.lowercase().split(Regex("[^\\p{L}\\p{M}\\p{N}]+")).filter { it.isNotEmpty() }
    /** Whether each word of [s] is in the sentence, in some form of it: "bill" in "bills", "அம்மா" in "அம்மாகிட்ட". */
    internal fun said(s: String, q: String): Boolean {
        val there = words(q); val all = words(s).filter { !small.matches(it) }
        return all.isNotEmpty() && all.all { w -> there.any { t -> t == w || w.length >= 3 && t.startsWith(w.take(maxOf(3, w.length - 2))) || t.length >= 3 && w.startsWith(t.take(maxOf(3, t.length - 2))) } }
    }
    private fun title(thing: String, q: String): String {
        val t = thing.trim('"', ' ', '.').replace(r("^(?:to|about|that|of) "), "")
        val left = Times.find(t, title = true).rest.replace(r("$E (?:at|on|by|for)$"), "").trim()
        return if (left.length > 80 || !said(left, q)) "" else left.replaceFirstChar(Char::uppercase)
    }
    private fun things(of: String, q: String) = ListTalk.items(of).map { it.trim('"', ' ', '.') }.filter { it.length <= 40 && said(it, q) }.distinctBy { it.lowercase() }

    private fun calendar(of: String, q: String, alone: Boolean, tamil: Boolean, now: PhoneNow): Job? {
        fun more(s: String): Job? = DayTalk.asks(s, now)?.let { a -> Job.More(when (a) { is DayTalk.Ask.Next -> a.copy(tamil = tamil); is DayTalk.Ask.Days -> a.copy(tamil = tamil); is DayTalk.Ask.Free -> a.copy(tamil = tamil) }) }
        fun day(s: String): Job? = (CalendarTalk.asks(s, now) as? CalendarTalk.Ask.OnDay)?.let { Job.OnDay(it.copy(tamil = tamil)) }
        val o = of.lowercase()
        if (r("\\bweekend\\b").containsMatchIn("$o $q")) return more("What's on this weekend?")
        if (r("\\bnext week\\b|அடுத்த வார").containsMatchIn("$o $q")) return more("What's on next week?")
        if (r("\\bweek\\b|வார(?:ம்|த்)").containsMatchIn("$o $q")) return more("What's on this week?")
        val h = Times.find(q, now.clock24).let { if (alone && !it.several && !it.unclear) it else time(of, q, alone, now) }
        if (h.clock == null && h.part == null && h.day == null) return if (o.startsWith("next")) more("What's next?") else day("What's on my calendar today?")
        // the rules put the sentence's own time and day into a question that they know
        if (h.clock != null) return DayTalk.at(h, now, tamil)?.let { Job.More(it) }
        val d = on(h.day ?: Times.Day.In(0), now) ?: return null
        return Job.OnDay(CalendarTalk.Ask.OnDay(d, tamil))
    }
    private fun on(d: Times.Day, now: PhoneNow): LocalDate? = CalendarTalk.on(d, now)

    // ---------- what is said ----------
    /** The question before something is changed. Every one of [jobs] is complete, and none only reads. */
    fun offer(jobs: List<Job>, now: PhoneNow): String {
        val ta = jobs.any { tamil(it) }
        if (ta) return jobs.joinToString(" ") { j -> when (j) {
            is Job.Clock -> ClockTalk.offer((j.step as ClockTalk.Step.Do).act, now, true) + if (j.step.act is ClockTalk.Act.Task) " சேர்க்கட்டுமா?" else " வைக்கட்டுமா?"
            is Job.Listed -> (j.d as? ListTalk.Do.Add)?.let { "${ListTalk.joined(it.items, true)}: ஷாப்பிங் லிஸ்டில் சேர்க்கட்டுமா?" } ?: "${ListTalk.joined((j.d as ListTalk.Do.Remove).items, true)}: லிஸ்டில் இருந்து எடுக்கட்டுமா?"
            is Job.Call -> "${j.who.name}: டயலரைத் திறக்கட்டுமா?"
            is Job.Open -> "${j.app} ஐத் திறக்கட்டுமா?"
            is Job.Phone -> when (val d = j.d) { is PhoneTalk.Do.Torch -> if (d.on) "டார்ச்சை எரியவிடட்டுமா?" else "டார்ச்சை அணைக்கட்டுமா?"; is PhoneTalk.Do.Volume -> if (d.up == true) "ஒலியைக் கூட்டட்டுமா?" else "ஒலியைக் குறைக்கட்டுமா?"; else -> "" }
            is Job.Note -> "\u201c${j.text}\u201d: இதை நினைவில் வைக்கட்டுமா?"
            is Job.Brief -> if (!j.on) "காலைச் சுருக்கத்தை நிறுத்தட்டுமா?" else "தினமும் ${j.at?.let { clock(it, now, true) } ?: "காலையில்"} உங்கள் நாளைக் காட்டட்டுமா?"
            else -> ""
        } }
        return "Should I " + ListTalk.joined(jobs.map { j -> when (j) {
            is Job.Clock -> (if ((j.step as ClockTalk.Step.Do).act is ClockTalk.Act.Task) "add " else "set ") + ClockTalk.offer(j.step.act, now, false)
            is Job.Listed -> (j.d as? ListTalk.Do.Add)?.let { "add ${ListTalk.joined(it.items.map(ListTalk::low))} to your shopping list" } ?: "take ${ListTalk.joined((j.d as ListTalk.Do.Remove).items.map(ListTalk::low))} off your list"
            is Job.Call -> "open the dialer for ${j.who.name}"
            is Job.Open -> "open ${j.app}"
            is Job.Phone -> when (val d = j.d) { is PhoneTalk.Do.Torch -> "turn ${if (d.on) "on" else "off"} the torch"; is PhoneTalk.Do.Volume -> "turn the volume ${if (d.up == true) "up" else "down"}"; else -> "" }
            is Job.Note -> "remember \u201c${j.text}\u201d"
            is Job.Brief -> if (!j.on) "switch the morning brief off" else "show your day in a notification each day" + (j.at?.let { " " + clock(it, now, false) } ?: "")
            else -> ""
        } }) + "?"
    }
    private fun clock(minutes: Int, now: PhoneNow, ta: Boolean) = DayBrief.today(now).atTime(minutes / 60, minutes % 60).atZone(now.zone.toZoneId()).toInstant().toEpochMilli().let { if (ta) "${ClockTalk.tamilTime(now, it)} மணிக்கு" else "at ${PhoneFacts.time(now, it)}" }
    /** What became of the morning brief, and what Android still keeps from it. */
    fun brief(on: Boolean, at: Int, shows: Boolean, sees: Boolean, now: PhoneNow, ta: Boolean): String = when {
        !on -> if (ta) "காலைச் சுருக்கம் நிறுத்தப்பட்டது." else "The morning brief is off."
        ta -> "தினமும் ${clock(at, now, true)} உங்கள் நாளை ஒரு அறிவிப்பாகக் காட்டுவேன்." + if (shows && sees) "" else " முதலில் Settings › Morning brief இல் ${if (!shows) "அறிவிப்புகளை" else "காலண்டரை"} அனுமதியுங்கள்."
        else -> "I'll show your day in a notification each day ${clock(at, now, false)}." + if (shows && sees) "" else " Before that, allow ${if (!shows && !sees) "notifications and the calendar" else if (!shows) "notifications" else "the calendar"} under Settings, Morning brief."
    }
    /** What still has to be asked for [step]: with the thing it is about, because that was worked out as well. */
    fun ask(step: ClockTalk.Step.Ask): String = step.next.wish.label.let { if (it.isEmpty()) "" else if (step.next.wish.tamil) "\u201c$it\u201d: " else "Reminder: \u201c$it\u201d. " } + step.text

    private val yes = r("^(?:yes|yeah|yep|yup|ya|ok|okay|sure|do it|go ahead|please do|please|right|correct|ஆமா|ஆமாம்|ஆம்|சரி|ஓகே|பண்ணு|செய்|aama|ama|seri|sari)$E(?:[ ,.!]+(?:yes|please|do it|do that|go ahead|sure|thank you|thanks|sir|da|பண்ணு|பண்ணுங்க|செய்|வை|சேர்|செய்யுங்கள்))*[ .!]*$")
    private val no = r("^(?:no|nope|nah|don'?t|do not|cancel|stop|leave it|never ?mind|not now|வேண்டாம்|வேணாம்|இல்லை|இல்ல|விடு|venam|vendam|illa)$E(?:[ ,.!]+(?:no|thanks|thank you|please|leave it|not now|don'?t|வேண்டாம்|விடு))*[ .!]*$")
    /** What [text] says to "Should I ...?" Null when it is something else. */
    fun agreed(text: String): Boolean? = text.trim().replace('\u2019', '\'').let { if (yes.matches(it)) true else if (no.matches(it)) false else null }
    fun left(tamil: Boolean) = if (tamil) "சரி, எதுவும் செய்யவில்லை." else "Okay, I left it."

    private fun tamil(j: Job): Boolean = when (j) {
        is Job.Clock -> (j.step as? ClockTalk.Step.Do)?.tamil ?: false
        is Job.OnDay -> j.ask.tamil; is Job.More -> j.ask.tamil; is Job.Listed -> j.d.tamil; is Job.Call -> j.who.tamil; is Job.Open -> j.app.any { it in '\u0B80'..'\u0BFF' }; is Job.Phone -> j.d.tamil; is Job.Note -> j.tamil; is Job.Brief -> j.tamil
    }
}
