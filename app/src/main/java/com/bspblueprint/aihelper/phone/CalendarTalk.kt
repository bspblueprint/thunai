package com.bspblueprint.aihelper.phone

import com.bspblueprint.aihelper.phone.Times.Day
import java.time.LocalDate

/**
 * Understands "what's my day?", "what's on my calendar tomorrow?" and "இன்னைக்கு என்ன மீட்டிங் இருக்கு", and which day is meant. It counts only when every word
 * is known here, so that "today's events in Chennai" or "how does the calendar app work" go on to the model. A plain rule, free of Android.
 */
object CalendarTalk {
    sealed interface Ask {
        val tamil: Boolean
        data class OnDay(val day: LocalDate, override val tamil: Boolean) : Ask
        /** It is about the user's calendar, but not about one day. A model would make the events up. */
        data class NotOneDay(override val tamil: Boolean) : Ask
    }

    /** What the model gets in place of an answer from the calendar. The names of events can be written by anyone who sends an invitation. */
    const val UNSEEN = "(I read out a day of your phone's calendar here. What was in it isn't shown to me. For anything about it, ask me: What's on my calendar today?)"

    private fun words(s: String) = s.split(' ').toSet()
    private val nouns = words("calendar calendars calender schedule schedules agenda event events meeting meetings appointment appointments")
    /** They can mean something else, so the day must be said. */
    private val loose = words("plan plans task tasks reminder reminders programme programmes program programs")
    private val filler = words(
        "what which is are there do does i have got any anything something for of on in at to about the a an all my me we our how look looks looking like tell show give read out aloud check see say list please can could you will would hey hi ok okay thunai so now and also " +
            "full whole google phone scheduled planned lined up coming today day brief briefing daily morning am busy free not am left still else going be with know let us just quickly short time if need want how many good",
    )
    private val longer = words("week weeks weekend month months year yesterday next upcoming last first previous past future later earlier")

    private val tamilNouns = listOf("காலண்ட", "காலெண்ட", "கேலண்ட", "காலன்ட", "நாட்காட்ட", "நாள்காட்ட", "அட்டவணை", "நிகழ்ச்சி", "நிகழ்வு", "மீட்டிங்", "சந்திப்பு", "கூட்டம்", "கூட்டங்கள்", "அப்பாயின்ட்மென்ட்", "அப்பாயிண்ட்மெண்ட்", "அப்பாயின்மென்ட்", "ஷெட்யூல்", "ஸ்கெட்யூல்", "ஷெடியூல்", "ஈவென்ட்", "ஈவெண்ட்")
    private val tamilLoose = listOf("வேலை", "பிளான்", "ப்ளான்", "திட்டம்", "புரோகிராம்", "ப்ரோக்ராம்", "ரிமைண்டர்", "ரிமைன்டர்", "டாஸ்க்", "நினைவூட்டல்")
    private val tamilFree = words("ஃப்ரீ ஃப்ரீயா ப்ரீ ப்ரீயா பிரீ பிரீயா பிஸி பிஸியா free busy")
    private val tamilFiller = words(
        "என் என்னோட என்னுடைய எனது எனக்கு எங்க எங்கள் நான் நானு என்ன என்னென்ன எப்படி எவ்வளவு எத்தனை எத்தன ஏதாவது ஏதாச்சும் ஏதும் எதாவது எதுவும் என்னவெல்லாம் இருக்கு இருக்கா இருக்கிறது இருக்கிறதா இருக்குது இருக்குதா இருக்கும் இருக்கேன் இருக்கேனா இருக்கிறேன் இருக்கிறேனா இருக்குமா இருக்குன்னு இருக்கின்றன உள்ளது உள்ளதா உள்ளன உள்ளனவா " +
            "சொல்லு சொல்லுங்க சொல்லுங்கள் சொல் சொல்லவும் படி படிங்க படியுங்கள் காட்டு காட்டுங்கள் காட்டுங்க பாரு பாருங்க பாருங்கள் பார்த்து கொஞ்சம் ஒரு நாள் நாளு நாளுக்கு நாளில் க்கு ல லே இல் ஆ உள்ள எல்லாம் எல்லா மொத்தம் தயவுசெய்து ப்ளீஸ் ஓகே சரி துணை உம் மட்டும் காலை மாலை முழு " +
            "en ennoda enaku enakku enna ennenna iruku irukku iruka irukka irukuthu irukkuthu irukkum la le sollu sollunga solu solunga naal epdi eppadi konjam",
    )
    private val tamilLonger = words("வாரம் வாரத்தில் வாரத்துல வாரத்துக்கு மாதம் மாதத்தில் மாசம் வருடம் நேற்று நேத்து அடுத்த கடந்த இந்த வரும்")

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val any = r("\\b(?:calend[ae]rs?|schedules?|agenda|scheduled|events?|meetings?|appointments?|plans?|tasks?|reminders?|program(?:me)?s?|brief(?:ing)?|my day|busy|free|have)\\b|\\bon\\b.*\\?|\\bon (?:for |my )?(?:today|tonight|tomorrow|this|the|(?:sun|mon|tues|wednes|thurs|fri|satur)day)\\b|\\b(?:day|tomorrow) (?:look|like)|enna|" + (tamilNouns + tamilLoose + tamilFree.filter { it[0] > 'z' } + "நாள்" + "என்ன" + "ஏதாவது" + "ஏதும்").joinToString("|"))
    /** Cheap, for every question. [after] an answer from the calendar, "and tomorrow?" is enough. */
    fun mayBe(q: String, after: Boolean = false) = q.length <= 110 && '\n' !in q && (after && q.length <= 40 || any.containsMatchIn(q))

    /** About the user's own calendar for sure, though in words that aren't all known. */
    private val mine = r("^(?:(?:please|can you|could you|will you|hey|ok|okay|so|and|thunai)[ ,]+)*(?:what|when|which|where|who|is|are|do|does|show|tell|read|list|how many|how long|give|any)\\b.*\\b(?:my (?:next |first |last |other |upcoming )*(?:calendar|schedule|agenda|meetings?|appointments?|events?)|(?:do|did) i have .*\\b(?:meetings?|appointments?|events?))\\b")
    private val notMine = r("\\b(?:how (?:to|do|can|should|does)|should|best|better|improve|manage|organi[sz]e|prepare|write|draft|mail|email|e-mail|code|app|apps|sync|share|export|import|widget|linux|kernel|handler|loop|driver|irq|interrupts?|input|poll|epoll|android|api|sql|python|java|kotlin|javascript|script|class|function|struct|register|mean|means|meaning|add|create|set|put|make|why|explain|cancel|delete|remove|move|change|rename|trace|perf|ftrace|event-driven|minutes of|joke|topic|topics|about)\\b")

    /** [after]: the last thing in the chat is an answer from the calendar. Null when it is something else. */
    fun asks(question: String, now: PhoneNow, after: Boolean = false): Ask? {
        if (!mayBe(question, after)) return null
        val tamil = question.any { it in '\u0B80'..'\u0BFF' }
        val q = question.trim().lowercase().replace('\u2019', '\'').replace(Regex("^((?:hey |hi |ok |okay |please |thunai |and |also )*)(?:can you |could you )?(?:tell|show) (?:me|us) (?=(?:what|how|if|whether|do|am)\\b)"), "$1").replace(Regex("^((?:[a-z]+ )?)(?:if|whether) i am "), "$1am i ").replace(Regex("^((?:[a-z]+ )?)(?:if|whether) i have "), "$1do i have ")
            .replace(Regex("\\b(what|how|when|where|there|it)'?s\\b"), "$1 is").replace(Regex("\\b(today|tomorrow|day)'s\\b"), "$1").replace(Regex("\\btodays\\b"), "today").replace(Regex("\\btomorrows\\b"), "tomorrow").replace(Regex("\\bi'm\\b"), "i am").replace(Regex("\\bi've\\b"), "i have").replace(Regex("\\bto-?dos?\\b"), "tasks")
            .replace(Regex("இன்றைய|இன்னைய|இன்னிக்கான|இன்றைக்கான"), "இன்று").replace(Regex("நாளைய|நாளைக்கான"), "நாளை")
            .replace(Regex("[^\\p{L}\\p{M}\\p{N}:]+"), " ").trim()
        val heard = Times.find(q, now.clock24)
        val left = heard.rest.split(' ').filter { it.isNotEmpty() }
        val said = Regex("[\\p{L}\\p{M}\\p{N}]+").findAll(q).map { it.value }.toList()
        fun noun(w: String) = w in nouns || tamilNouns.any { w.startsWith(it) }
        fun loose(w: String) = w in loose || tamilLoose.any { w.startsWith(it) }
        fun long(w: String) = w in longer || w in tamilLonger
        val known = left.all { w -> w in filler || w in tamilFiller || w in tamilFree || noun(w) || loose(w) || long(w) }
        val day = heard.day
        if (after && day != null && left.all { it in AND }) return on(day, now)?.let { Ask.OnDay(it, tamil) } ?: Ask.NotOneDay(tamil)
        if (!known) return if (mine.containsMatchIn(q) && !notMine.containsMatchIn(q)) Ask.NotOneDay(tamil) else null
        val i = said.any { it in OWN }
        val what = said.any { it in WHAT }
        val about = said.any(::noun) && (day != null || i || said.any(::long)) ||
            said.any(::loose) && day != null || "scheduled" in said && what && day != null ||
            r("\\bmy day\\b").containsMatchIn(q) || r("\\b(?:how|what) (?:is|does|will)\\b.*\\b(?:look(?:ing)?|like|planned|scheduled|lined up)\\b").containsMatchIn(q) && day != null ||
            r("\\b(?:morning|daily|day|my) brief(?:ing)?\\b").containsMatchIn(q) || r("\\bbrief(?:ing)?\\b").containsMatchIn(q) && (day != null || i) ||
            r("\\b(?:do i have|have i got|i have)\\b").containsMatchIn(q) && what && day != null || r("^(?:what|is there anything|anything) (?:is )?on (?:for |my )?(?:today|tomorrow|this|the|on|next|(?:sun|mon|tues|wednes|thurs|fri|satur)day)\\b").containsMatchIn(q) && day != null ||
            (i || said.any { it in AM_I }) && said.any { it in tamilFree } && day != null ||
            r("(?:என்|என்னோட|என்னுடைய|எனது|இன்று) நாள் .*எப்படி|எப்படி .*(?:என்|என்னோட|இன்று) நாள்").containsMatchIn(q) || said.any { it == "எனக்கு" || it == "enaku" || it == "enakku" } && what && day != null
        if (!about) return null
        // "this week", "next month": and "the next event" isn't a day either
        if (said.any { w -> long(w) } && day !is Day.Weekday) return Ask.NotOneDay(tamil)
        return on(day ?: Day.In(0), now)?.let { Ask.OnDay(it, tamil) } ?: Ask.NotOneDay(tamil)
    }
    /** "Am I", which Tamil says with the ending alone. */
    private val AM_I = words("நான் இருக்கேனா இருக்கிறேனா இருப்பேனா")
    private val OWN = words("my me i we our என் என்னோட என்னுடைய எனது எனக்கு எங்க எங்கள் நான் en ennoda enaku enakku")
    private val WHAT = words("what anything something என்ன என்னென்ன என்னவெல்லாம் ஏதாவது ஏதும் enna ennenna")
    private val AND = words("and what about how is on for the then also show me tell உம் என்ன எப்படி சொல்லு சொல்லுங்க சொல்லுங்கள் அப்போ")

    /** The next such day, today included. */
    internal fun on(day: Day, now: PhoneNow): LocalDate? {
        val today = DayBrief.today(now)
        return when (day) {
            is Day.In -> today.plusDays(day.days.toLong())
            is Day.Weekday -> (0L..6).map(today::plusDays).first { it.dayOfWeek.value % 7 + 1 == day.day }
            is Day.Date -> (0L..366).map(today::plusDays).firstOrNull { it.dayOfMonth == day.day && (day.month == null || it.monthValue == day.month + 1) }
            is Day.Every -> null
        }
    }

    fun oneDay(tamil: Boolean) = if (tamil) "உங்கள் காலண்டரில் ஒரு நாள், ஒரு வாரம், அல்லது அடுத்த நிகழ்வு மட்டுமே என்னால் படிக்க முடியும், இன்றிலிருந்து. உதாரணமாக: “நாளைக்கு என் காலண்டரில் என்ன இருக்கு?”"
        else "I can read out a day or a week of your calendar, from today on, what is next, and whether you are free. Ask, for example: \u201cWhat's on my calendar on Friday?\u201d or \u201cAm I free at 5?\u201d"
}
