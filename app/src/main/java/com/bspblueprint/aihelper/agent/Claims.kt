package com.bspblueprint.aihelper.agent

import com.bspblueprint.aihelper.daily.Skills
import com.bspblueprint.aihelper.daily.Skills.Skill

/**
 * Reads the first words of the model's answer before anyone sees them. A small model says "I do not have access to your shopping list" although the app has one, and "I have added milk to it"
 * although nothing was done. Only the app's own rules do such things, so both are wrong whenever the model says them, and the app's own words about it stand there instead.
 */
object Claims {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    /** Where the first sentence with something in it ends: "Okay!" isn't one. -1 while it is still being written. */
    private fun end(text: String): Int {
        for (m in Regex("[.!?](?=\\s|$)|\\n").findAll(text)) if (m.range.first >= 28) return m.range.last + 1
        return if (text.length > 220) text.length else -1
    }
    private val begins = r("^\\W*(?:i|i['’]\\w+|ok|okay|sure|sorry|got|done|alright|all right|yes|no|unfortunately|as|my|your|noted|of course|certainly|great)\\b|^\\W*(?:சரி|மன்னிக்கவும்|என்னால்|நான்|உங்கள்)")

    /** Whether [text], the beginning of an answer to [question], should wait until its first sentence is whole. */
    fun wait(text: String, question: String) = end(text) < 0 && (text.isBlank() || text.length < 8 || begins.containsMatchIn(text) || wishes.containsMatchIn(question.trim()) || Skills.about(question) || Agent.mayBe(question))

    private val things = listOf(
        Skill.Lists to "(?:(?:your|the|my|a) (?:[a-z]+ )?lists?\\b|shopping list|grocery list|ஷாப்பிங் லிஸ்ட|லிஸ்ட்)", Skill.Alarm to "(?:alarms?\\b|அலார)", Skill.Timer to "(?:timers?\\b|டைமர)", Skill.Reminder to "(?:reminders?\\b|remind you|நினைவூட்ட)",
        Skill.Calendar to "(?:(?:your|the) (?:phone(?:'s)? )?calendar\\b|your (?:[a-z']+ )?(?:calendar|schedule|agenda|appointments?|meetings?)\\b|காலண்டர|காலெண்டர)", Skill.Torch to "(?:torch|flash ?light|டார்ச்)", Skill.Volume to "(?:(?:the|your) (?:[a-z]+ )?volume\\b)", Skill.Calls to "(?:your (?:phone )?contacts?\\b|phone calls?\\b)",
        Skill.Notes to "(?:in (?:my |mind|memory)|(?:my|your) (?:memory|notes?)\\b|noted?\\b|remember|saved|நினைவில்|ஞாபக|குறித்து)",
    ).map { (s, w) -> s to r(w) }
    private const val DO = "access|ability|able|capab\\w*|see|read|check|view|set|add|create|keep|control|turn|switch|open|save|store|remember|make|call|manage|interact|modify|update"
    private val denies = r("\\b(?:I|Thunai)\\b(?:['’]m| am)?.{0,25}\\b(?:do not|don['’]?t|does not|cannot|can['’]?t|can not|not able|unable|have no|haven['’]?t|not have|lack)\\b.{0,40}?\\b(?:$DO)\\b|\\b(?:beyond|outside) my (?:abilities|capabilities)|முடியாது|முடியவில்லை|அணுகல் இல்லை|அனுமதி இல்லை")
    private const val DID = "add(?:ed|ing)?|set(?:ting)?|sav(?:e|ed|ing)|creat(?:e|ed|ing)|turn(?:ed|ing)?|switch(?:ed|ing)?|put|not(?:e|ed|ing)|schedul(?:e|ed|ing)|kept|keep|keeping|stor(?:e|ed|ing)|remov(?:e|ed|ing)|made|make|remember(?:ed|ing)?|remind|updat(?:e|ed|ing)|record(?:ed)?|start(?:ed|ing)?|mark(?:ed)?|clear(?:ed)?"
    private val claims = r("\\bI(?:['’]ve| have|['’]ll| will|['’]m| am)?(?: (?:just|now|also|already|successfully|have|go ahead and|going to|be))* (?:$DID)\\b|\\b(?:has|have) (?:now |just |already )?been (?:$DID)\\b|\\b(?:is|are) (?:now |all )?(?:set|added|saved|scheduled|turned|switched|created|on now|off now|noted)\\b|^\\W*(?:$DID|removed|deleted|cancelled|canceled|sent|booked)\\b|\\b(?:has|have) (?:now |just |already )?been (?:removed|deleted|cancelled|canceled|sent|booked|moved|changed)\\b|^\\W*(?:(?:your|the|a|an) )?(?:[a-z]+ ){0,2}(?:timer|alarm|reminder|task|event)s? (?:set|started|added|created|scheduled)\\b|(?:விட்டேன்|ள்ளேன்|கொண்டேன்|க்கப்பட்டது|கிறேன்)")
    private val about = r("^(?:(?:hey|ok|so|and)[ ,]+)*(?:how|why|what|who|when|where|which|do you (?:remember|know)|did you|is|are)\\b")
    /** Said after a wish for something to be done, and no text to work on. */
    private val wishes = r("^(?:(?:please|can you|could you|ok|and|now|also)[ ,]+)*(?:add|remove|delete|set|turn|switch|start|stop|put|take|cancel|move|change|save|call|send|open|close|book|order|play|mark|clear|\\d+ (?:min|sec|hour)|(?:one|two|three|five|ten|fifteen|twenty|thirty) (?:min|sec|hour))[^:\\n]{0,80}$")
    private val done = r("\\b(?:has|have) (?:now |just |already )?been\\b|\\b(?:is|are) (?:now )?(?:set|added|saved|scheduled|turned|switched|created|removed|on|off)\\b|^\\W*(?:[\\p{L}]+ ){1,3}(?:set|added|removed|started|created|scheduled|saved|deleted|cancelled|sent|booked)\\b|^\\W*(?:done|added|removed|set|sent|booked|deleted|cancelled)\\b|\\bI(?:['’]ve| have) ")
    /** "I can add it if you want" is an offer, and no claim. */
    private val offers = r("\\b(?:can|could|would you like|do you want|if you|should I|to add|you can|let me know)\\b")

    /**
     * What stands in place of [text], or null when nothing is wrong with it. [question] is what was asked: in a talk about code, "the timer is set" is about a chip.
     * [ended]: nothing more comes.
     */
    fun instead(text: String, question: String, ended: Boolean = false): String? {
        val t = text.trimStart(); val e = end(t).let { if (it < 0 && ended) t.length else it }
        if (e <= 0 || Skills.isWork(question)) return null
        val s = t.substring(0, e)
        if (Skills.isWork(s)) return null
        val denied = denies.containsMatchIn(s)
        val claimed = !denied && claims.containsMatchIn(s) && !offers.containsMatchIn(s)
        if (!denied && !claimed) return null
        // "Do you remember the first moon landing?" and "How can I remember things better?" ask for nothing to be kept
        val thing = things.firstOrNull { (k, w) -> w.containsMatchIn(s) && (k != Skill.Notes || Skills.asksToKeep(question) && !about.containsMatchIn(question.trim())) }?.first
            ?: return if (claimed && wishes.containsMatchIn(question.trim()) && done.containsMatchIn(s)) (if (question.any { it in '\u0B80'..'\u0BFF' }) "நான் எதையும் மாற்றவில்லை, ஏனெனில் என்ன செய்ய வேண்டும் என்று எனக்குப் புரியவில்லை. முழு வாக்கியமாகச் சொல்லுங்கள்." else "I haven't done anything, because I didn't get what I should do. Say it in one full sentence, for example \u201cAdd milk to my shopping list\u201d.") else null
        // "You set your alarm for 6 yesterday, as you told me" isn't about the phone when nothing in the question is
        val tamil = question.any { it in '\u0B80'..'\u0BFF' }
        return (if (!claimed) "" else if (tamil) "நான் எதையும் மாற்றவில்லை. " else "I haven't done anything yet. ") + if (tamil) thing.tamil else thing.says
    }
}
