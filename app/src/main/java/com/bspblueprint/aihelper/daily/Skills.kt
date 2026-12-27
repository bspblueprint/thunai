package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.phone.CalendarTalk
import com.bspblueprint.aihelper.phone.Times.B
import com.bspblueprint.aihelper.phone.Times.E

/**
 * What Thunai itself can do on the phone, and how to ask for it. Without it, the model says that it has no access to alarms or the calendar, although the app has just set one.
 * "Why can't you access my alarm?" is answered here; for other questions about these things a line goes to the model, and only then, because a slow phone reads every word.
 */
object Skills {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    /** [short] is for the model, and [says] and [tamil] for the user. */
    enum class Skill(words: String, val short: String, val says: String, val tamil: String) {
        Alarm("alarms?|wake me(?: up)?|அலார[\\p{L}\\p{M}]*", "set alarms (\"Set an alarm for 6 AM\")",
            "I can set alarms in the phone's Clock app, turn the next one off and tell you when it rings. Say, for example, \u201cSet an alarm for 6 AM\u201d or \u201cTurn off the 6 AM alarm\u201d. Only you can change or delete one, in the Clock app.",
            "போனின் Clock app இல் அலாரம் வைக்கவும், அடுத்த அலாரத்தை ஆஃப் செய்யவும், அது எப்போது என்று சொல்லவும் என்னால் முடியும். \u201cகாலை 6 மணிக்கு அலாரம் வை\u201d அல்லது \u201cகாலை 6 மணி அலாரத்தை ஆஃப் பண்ணு\u201d என்று சொல்லுங்கள். அலாரத்தை மாற்றுவதும் நீக்குவதும் Clock app இல் உங்களால் மட்டுமே முடியும்."),
        Timer("timers?|டைமர்[\\p{L}\\p{M}]*", "start timers (\"Set a timer for 10 minutes\")", "I can start a timer in the phone's Clock app. Say, for example, \u201cSet a timer for 10 minutes\u201d.", "போனின் Clock app இல் டைமர் வைக்க என்னால் முடியும். \u201c10 நிமிடத்துக்கு டைமர் வை\u201d என்று சொல்லுங்கள்."),
        Reminder("remind(?:ers?| me)|tasks?|ரிமைண்டர்[\\p{L}\\p{M}]*|நினைவூட்ட[\\p{L}\\p{M}]*|ஞாபகப்படுத்த[\\p{L}\\p{M}]*", "add reminders to the phone's calendar (\"Remind me to call the bank tomorrow at 5 PM\")",
            "I can put a reminder in your phone's calendar. Say, for example, \u201cRemind me to call the bank tomorrow at 5 PM\u201d.", "உங்கள் போனின் காலண்டரில் நினைவூட்டலைச் சேர்க்க என்னால் முடியும். \u201cநாளை மாலை 5 மணிக்கு பேங்குக்கு போன் பண்ண ஞாபகப்படுத்து\u201d என்று சொல்லுங்கள்."),
        Calendar("calend[ae]rs?|schedules?|agenda|meetings?|appointments?|காலண்டர[\\p{L}\\p{M}]*|காலெண்டர[\\p{L}\\p{M}]*|மீட்டிங்[\\p{L}\\p{M}]*", "read the phone's calendar aloud (\"What's on tomorrow?\", \"Am I free at 5?\")",
            "I can read your phone's calendar and add reminders to it. Ask, for example, \u201cWhat's on tomorrow?\u201d or \u201cAm I free at 5?\u201d. What is in it stays on this phone.", "உங்கள் போனின் காலண்டரைப் படிக்கவும், அதில் நினைவூட்டல் சேர்க்கவும் என்னால் முடியும். \u201cநாளைக்கு என்ன மீட்டிங் இருக்கு?\u201d என்று கேளுங்கள். அதில் உள்ளவை இந்த போனிலேயே இருக்கும்."),
        Lists("(?:shopping |grocery |my )lists?|shopping|ஷாப்பிங்[\\p{L}\\p{M}]*|லிஸ்ட்[\\p{L}\\p{M}]*", "keep lists (\"Add milk to my shopping list\")", "I can keep your lists. Say, for example, \u201cAdd milk to my shopping list\u201d, or open Lists in the side menu.", "உங்கள் லிஸ்ட்களை என்னால் வைத்திருக்க முடியும். \u201cஷாப்பிங் லிஸ்ட்ல பால் சேர்\u201d என்று சொல்லுங்கள்."),
        Notes("remember|memori[sz]e|in (?:your |my )?(?:memory|mind)|note (?:down|this|that|it)|(?:my|your) notes?|ஞாபக[\\p{L}\\p{M}]*|நினைவில்|நினைவுல|குறிப்ப[\\p{L}\\p{M}]*", "keep what the user asks it to remember (\"Remember that my exam is on 2 February\") and tell it later",
            "I can remember things for you, also for another chat. Say, for example, \u201cRemember that my exam is on 2 February\u201d, and ask me later: \u201cWhen is my exam?\u201d", "நீங்கள் சொல்வதை என்னால் நினைவில் வைக்க முடியும், வேறு chat இலும் கேட்கலாம். \u201cஎன் பரீட்சை பிப்ரவரி 2 என்று நினைவில் வை\u201d என்று சொல்லுங்கள்."),
        Torch("torch|flash ?light|டார்ச்[\\p{L}\\p{M}]*", "switch the torch (\"Torch on\")", "I can switch the torch. Say \u201cTorch on\u201d or \u201cTorch off\u201d.", "டார்ச்சை எரியவிடவும் அணைக்கவும் என்னால் முடியும். \u201cடார்ச் ஆன் பண்ணு\u201d என்று சொல்லுங்கள்."),
        Volume("volume|வால்யூம்[\\p{L}\\p{M}]*", "change the volume (\"Volume up\")", "I can change the volume. Say \u201cVolume up\u201d, \u201cVolume 50 percent\u201d or \u201cMute\u201d.", "ஒலியைக் கூட்டவும் குறைக்கவும் என்னால் முடியும். \u201cவால்யூம் கூட்டு\u201d என்று சொல்லுங்கள்."),
        Calls("(?:phone )?calls?|contacts?|dial(?:l?er)?|phone numbers?|கால்|காண்டாக்ட்[\\p{L}\\p{M}]*", "open the dialer with a contact's number (\"Call Amma\"); the user presses the call button",
            "I can find a contact and open the dialer with the number. Say, for example, \u201cCall Amma\u201d. You press the call button yourself; I never call by myself.", "ஒருவரின் எண்ணைக் கண்டுபிடித்து டயலரைத் திறக்க என்னால் முடியும். \u201cஅம்மாவுக்கு போன் பண்ணு\u201d என்று சொல்லுங்கள். கால் பட்டனை நீங்கள்தான் அழுத்த வேண்டும்."),
        Messages("sms|messages?|whats ?app|e-?mails?|mails?|மெசேஜ்[\\p{L}\\p{M}]*|வாட்ஸ்அப்[\\p{L}\\p{M}]*", "open an app (\"Open WhatsApp\"), but not read or send messages",
            "I can't read or send messages and mails. I can write one for you to copy, and open the app: say \u201cOpen WhatsApp\u201d.", "மெசேஜையும் மெயிலையும் என்னால் படிக்கவோ அனுப்பவோ முடியாது. உங்களுக்காக எழுதித் தரவும், app ஐத் திறக்கவும் முடியும்."),
        Switches("wi-?fi|bluetooth|mobile data|hot ?spot|brightness|aeroplane mode|airplane mode|வைஃபை|ப்ளூடூத்", "open the settings page for Wi-Fi, Bluetooth and brightness (\"Turn on Wi-Fi\"); only the user can switch them",
            "Android lets only you switch Wi-Fi, Bluetooth, mobile data and the brightness. I can open the right page: say \u201cTurn on Bluetooth\u201d.", "Wi-Fi, Bluetooth, மொபைல் டேட்டா, வெளிச்சம் ஆகியவற்றை Android இல் உங்களால் மட்டுமே மாற்ற முடியும். அதற்கான பக்கத்தை என்னால் திறக்க முடியும்."),
        Apps("(?:other |my |the |phone )?apps?", "open apps (\"Open YouTube\")", "I can open the apps on your phone. Say, for example, \u201cOpen YouTube\u201d. I can't see or press anything inside them.", "உங்கள் போனில் உள்ள app களைத் திறக்க என்னால் முடியும். \u201cYouTube திற\u201d என்று சொல்லுங்கள். அவற்றுக்குள் இருப்பதை என்னால் பார்க்க முடியாது."),
    ;
        internal val asked = r("$B(?:$words)$E")
    }

    private const val HEY = "^(?:(?:hey|hi|ok|okay|so|and|but|then|thunai|tell me)[ ,]+)*"
    /** "Can you access", and the ways in which people who learnt English later put it: "why you can't able to access". */
    private val able = r(
        "$HEY(?:why |how come )?(?:(?:can|could|do|did|does|are|is|will|would)(?:'?t| ?n[o']?t)? you|you (?:can|could|are|do|did|will)(?:'?t| ?n[o']?t)?|you're not|(?:can|do|is) (?:thunai|the app|this app)|thunai (?:can|is|does)(?:'?t| ?n[o']?t)?|unable)\\b" +
            ".{0,30}\\b(?:access|see|read|use|control|manage|handle|support|set|open|change|reach|check|connect|able|allowed|switch|turn|send|call|start|keep|touch|understand)\\b.{0,60}$",
    )
    private val tamilAble = r("(?:முடியாதா|முடியுமா|முடியாது|முடியலையா|முடியவில்லை|தெரியுமா|முடியலை|முடியல)[ ?.!]*$")
    private val overall = r("$HEY(?:what (?:all |else |things |other things )?(?:can|could) you (?:do|help)(?: me)?(?: with)?(?: for me| on (?:my|this|the) phone| here| now)?|what are you able to do|what are your (?:features|skills|abilities|capabilities)|how can you help(?: me)?|what do you do|what can i (?:ask|say)(?: to)?(?: you)?)[ ?.!]*$|^(?:உன்னால்|உன்னால|உங்களால்|உங்களால|நீ|நீங்க|நீங்கள்) (?:என்ன|என்னென்ன|என்னவெல்லாம்) (?:எல்லாம் )?(?:செய்ய|பண்ண|செய்வ|பண்ணுவ)[\\p{L}\\p{M}]*(?: முடியும்)?[ ?.!]*$")
    private val work = r("$B(?:linux|kernel|driver|board|code|coding|python|java|kotlin|c\\+\\+|script|function|command|terminal|server|u-?boot|gdb|register|interrupt|android studio|api|write|translate|correct|explain|mean|meaning|difference|email me|letter|essay|story)$E")
    private val person = r("$B(?:you|your|thunai|tunai|this app|the app|i|me|my)$E|உன்|உங்க|நீ|எனக்கு|என் ")

    /** The whole answer, without the model, to a question about what the app can do. */
    fun answer(question: String): String? {
        val q = question.trim().replace('\u2019', '\'').replace(Regex("\\s+"), " ")
        if (q.length > 100 || '\n' in question.trim() || work.containsMatchIn(q)) return null
        val tamil = q.any { it in '\u0B80'..'\u0BFF' }
        if (overall.containsMatchIn(q)) return if (tamil)
            "அலாரம், டைமர், நினைவூட்டல் வைப்பேன். உங்கள் நாளையும் வாரத்தையும் காலண்டரில் இருந்து சொல்வேன். லிஸ்ட் வைத்திருப்பேன், கணக்குப் போடுவேன், டார்ச்சையும் ஒலியையும் மாற்றுவேன், டயலரையும் app களையும் திறப்பேன். கேள்விகளுக்குப் பதில் சொல்வேன், ஆங்கிலத்தைத் திருத்துவேன், மொழிபெயர்ப்பேன்."
            else "I can set alarms, timers and reminders, and tell you what's on your calendar today or this week. I keep lists, remember what you tell me, do sums, switch the torch and the volume, and open the dialer and your apps. I also answer questions, correct your English and translate to Tamil."
        if (!(if (tamil) tamilAble.containsMatchIn(q) else able.containsMatchIn(q))) return null
        val s = of(q).ifEmpty { return null }
        // "can you read this mail: ..." is about a text
        if (':' in q || !tamil && q.length - (s.flatMap { it.asked.findAll(q).toList() }.maxOf { it.range.last } + 1) > 22) return null
        return s.take(2).joinToString("\n") { if (tamil) it.tamil else it.says }
    }
    private fun of(q: String) = Skill.entries.filter { it.asked.containsMatchIn(q) }.let { l -> if (l.size > 1) l - Skill.Apps else l }

    /** Whether [question] is about one of these things at all, and not about a program or a text. */
    fun about(question: String) = question.length <= 200 && !work.containsMatchIn(question) && of(question).isNotEmpty()
    fun isWork(text: String) = work.containsMatchIn(text)
    fun asksToKeep(question: String) = Skill.Notes.asked.containsMatchIn(question)

    /** After the calendar, a list or a contact was read out, a question that points back to it: the model gets to see none of that, and would deny it or make something up. [sent] is what stands for it, see [Daily.PRIVATE]. */
    fun unseen(question: String, sent: String?): String? {
        val q = question.trim().trimEnd('?', '.', '!', ' ')
        if (sent == null || !Daily.isPrivate(sent) || q.split(' ').size > 9 || thanks.containsMatchIn(q)) return null
        val tamil = q.any { it in '\u0B80'..'\u0BFF' }
        if (!(if (tamil) tamilBack else back).containsMatchIn(q)) return null
        return when {
            CalendarTalk.UNSEEN in sent -> if (tamil) "காலண்டரைப் பற்றி அதற்கு என்னால் பதில் சொல்ல முடியவில்லை. ஒரு நாளையோ நேரத்தையோ கேளுங்கள்: \u201cநாளைக்கு என்ன மீட்டிங் இருக்கு?\u201d" else "I can't answer that one about your calendar. Ask me for a day, a week or a time: \u201cWhat's on tomorrow?\u201d or \u201cAm I free at 5?\u201d"
            Daily.LISTS in sent -> if (tamil) "லிஸ்ட்டைப் பற்றி அதற்கு என்னால் பதில் சொல்ல முடியவில்லை. அதைப் படிக்கவும், அதில் சேர்க்கவும், எடுக்கவும் முடியும்: \u201cஷாப்பிங் லிஸ்ட்ல என்ன இருக்கு?\u201d" else "I can't answer that one about your list. I can read it, add to it, take things off and look for one: \u201cWhat's on my shopping list?\u201d or \u201cIs milk on my list?\u201d"
            else -> if (tamil) Skill.Calls.tamil else Skill.Calls.says
        }
    }
    private val back = r("$B(?:it|that|those|them|these|this|they|ones?|(?:any|anything|something) (?:more|else))$E|^(?:and|also|why|which|who|when|where|how many|what about|how about|only)$E(?: \\S+){0,3}$")
    private val tamilBack = r("$B(?:அது|அதை|அத|அதில்|அதுல|இது|இதை|இதில்|இதுல|அவை|ஏன்|வேற|வேறு|இன்னும்)$E")
    private val thanks = r("$B(?:thanks?|thank you|okay|ok|good|great|nice|bye|நன்றி|சரி)$E")

    /** What the model gets with a question that is about these things. Empty for all others. */
    fun note(question: String): String {
        if (question.length > 200 || !person.containsMatchIn(question) || work.containsMatchIn(question)) return ""
        val s = of(question).ifEmpty { return "" }
        return "\n\n(The app you are part of can do this on the phone when asked in these words: ${s.take(2).joinToString("; ") { it.short }}. Never say that it can't. Nothing was done for this message, so don't say that it was.)"
    }
}
