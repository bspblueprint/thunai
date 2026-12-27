package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.phone.ClockTalk.POLITE

/** Questions about Thunai itself and wishes that it can't fulfil, which a small model answers with something that isn't so. A plain rule, free of Android. */
object Honest {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val NET = "(?:internet|network|wi-?fi|mobile data|data connection|signal)"
    private val online = listOf(
        r("^$POLITE(?:do|does|can|could|will|would|are|is) (?:you|thunai|this app|the app|this|it|i)\\b(?!.*\\b(?:turn|switch|open|check|speed|test|connect(?:ed)?|now)\\b).{0,25}\\b(?:need|needs|require|requires|using|uses?|depends?|work|works|working|run|runs|answer|function|live|help)\\b.{0,30}\\b(?:$NET|online|offline)\\b.{0,25}$"),
        r("^$POLITE(?:are you|is thunai|is this app|is it) (?:fully |completely |an? |really )*(?:offline|online)(?: (?:app|ai|assistant|or online|or offline|only))*$"),
        r("^$POLITE(?:what (?:can|will) (?:you|thunai) (?:do|answer)|what works) (?:when i am |when |while |if )?(?:offline|without (?:the |an )?$NET)$"),
    )
    private val onlineTamil = r("^(?:(?:நீ|துணை|இந்த app|இது|உனக்கு|உனக்கு)\\s*)*(?:இன்டர்நெட்|இணையம்|நெட்|இணைய)[\\p{L}\\p{M}]*(?: இல்லாமல்| இல்லாம| இல்லனா| இல்லேனா)? ?(?:உனக்கு )?(?:வேண்டுமா|வேணுமா|தேவையா|வேலை செய்யுமா|வேலை செய்வாயா|வேலை செய்வியா|வேலை பண்ணுமா|தேவை இல்லையா)[ ?.!]*$")

    private const val APPS = "(?:sms|texts?|messages?|msgs?|whats ?app(?: messages?| chats?)?|e-?mails?|mails?|gmail|inbox|notifications?|telegram)"
    private val reads = r("^$POLITE(?:read(?: out)?|check|show(?: me)?|open and read|tell me|summari[sz]e|go through|are there|do i have|have i got|any|is there|what are|what're) (?:any |my |the |all |me |to me |new |unread |latest |last |recent |today's |out )*$APPS(?: (?:for me|please|now|today|aloud|out|to me|i got|from .{2,25}|in my inbox))*$")

    /** The whole answer, or null when it is something else. */
    fun answer(question: String): String? {
        val q = question.trim().trimEnd('?', '.', '!', ' ').replace('\u2019', '\'').replace(Regex("\\s+"), " ")
        if (q.length > 100 || '\n' in question.trim() || Skills.isWork(q)) return null
        if (onlineTamil.containsMatchIn(q)) return "பெரும்பாலும் இணையம் தேவையில்லை. என் பதில்கள், கணக்கு, நினைவூட்டல், லிஸ்ட், குறிப்புகள் எல்லாம் இந்த போனிலேயே நடக்கின்றன. விலை, வானிலை, செய்திகள், இணையத்தில் தேடுவது, பதிவிறக்கம் ஆகியவற்றுக்கு மட்டுமே இணையம் தேவை."
        if (online.any { it.containsMatchIn(q) }) return "Most things work without the internet: I answer, do sums, set alarms and reminders and keep your lists and notes on this phone. " +
            "I need the internet only for live prices, weather, news and looking things up, for downloads, and for Google's hearing where the phone has no offline pack for it."
        if (reads.containsMatchIn(q)) return Skills.Skill.Messages.says
        return null
    }
}
