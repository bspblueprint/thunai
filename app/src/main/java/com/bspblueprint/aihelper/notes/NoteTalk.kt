package com.bspblueprint.aihelper.notes

import com.bspblueprint.aihelper.phone.ClockTalk.POLITE
import com.bspblueprint.aihelper.phone.Times.B
import com.bspblueprint.aihelper.phone.Times.E

/** Understands "remember that my exam is on Feb 2", "what did I ask you to remember?" and "forget my exam", in English and Tamil. A plain rule, free of Android. What is done about it is in [NoteKeeper]. */
object NoteTalk {
    sealed interface Wish {
        /** [toDo]: something to be done, which one may rather want to be reminded of. */
        data class Save(val text: String, val toDo: Boolean = false) : Wish
        /** "Remember this", and nothing else. */
        data object SaveWhat : Wish
        /** What must not be kept. */
        data object Secret : Wish
        /** The words of the note, or "" for the one just saved. */
        data class Forget(val about: String) : Wish
        data object ForgetAll : Wish
        /** "Can you remember things?" */
        data object Whether : Wish
        /** All that is kept, or what is kept for a day that [day] names. */
        data class Show(val day: String = "") : Wish
    }

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val T = "[\\p{L}\\p{M}]*"
    const val LONGEST = 500

    // ---- what isn't kept ----
    private val secretWord = r(
        "\\b(?:pass ?words?|pass ?codes?|pass ?phrase|passwd|pwd|m-?pin|upi pin|cvv2?|cvc|otps?|one[- ]time (?:code|pin)|(?:recovery|seed|secret|backup) (?:phrase|codes?|keys?|words)|(?:api|private|secret|access) (?:keys?|tokens?)|" +
            "(?:security|login|log-?in|sign-?in|verification|unlock|access|entry|door|gate|lock|locker|safe|alarm|sim|phone|bank|atm|card) (?:pin|(?:pass)?codes?))\\b|" +
            "கடவுச்சொல்|பாஸ்வேர்ட்|பாஸ்வேர்டு|பாஸ்வேட்|ஓடிபி|பாஸ்கோட்|ரகசிய எண்|ரகசிய குறியீடு",
    )
    /** A PIN is a secret, and a pin of a chip or a PIN code of a town isn't. */
    private val pin = r("\\b(?:my|the|card|bank|atm|debit|credit|sim|phone|new|wife'?s|husband'?s) (?:card'?s? )?pin(?: number| no)?\\b(?! ?code)(?: (?:is|was|for .{2,30} is))?[ :=-]*\\d{4,8}\\b(?!\\s*(?:of|on|to)\\b)|${B}பின் (?:நம்பர்|எண்)")
    private val aboutIt = r("\\b(?:expires?|expiry|expired|change|changed|changing|renew|renewed|reset|forgot|update|updated)\\b|காலாவதி|மாத்த|மாற்ற")
    private val value = r("(?:\\bis\\b|\\bare\\b|[=:]|\\b\\w*\\d\\w*[^\\s\\w]?\\w*$)")
    private val digits = Regex("(?<!\\d)\\d(?:[ -]?\\d){12,18}(?!\\d)")
    private fun isCard(s: String): Boolean { var sum = 0; s.filter(Char::isDigit).reversed().forEachIndexed { i, c -> val d = (c - '0') * (if (i % 2 == 1) 2 else 1); sum += if (d > 9) d - 9 else d }; return sum % 10 == 0 }

    /** Whether [text] holds a password, a PIN, a card number or a code that opens something. "My password expires on 5 January" doesn't. */
    fun isSecret(text: String): Boolean =
        digits.findAll(text).any { isCard(it.value) } || r("\\b(?:card|கார்டு) (?:number|no|நம்பர்)\\b").containsMatchIn(text) && digits.containsMatchIn(text) ||
            pin.containsMatchIn(text) || secretWord.containsMatchIn(text) && !(aboutIt.containsMatchIn(text) && !value.containsMatchIn(NoteDates.without(text)))

    // ---- to remember ----
    private val save = r(
        "^$POLITE(?:remember(?: this| it)?|memori[sz]e(?: this| it)?|(?:keep|bear|store|save|put|have) (?:this |it |that )?in (?:your |my |the )?(?:mind|memory)|(?:add|save|store) (?:this |it |that )?to (?:your |my |the )?memory|(?:do not|don['’]?t|never) forget|(?:do not|don['’]?t) let me forget|note(?: this| it| that)? down|note(?=:| that | this)(?: this)?|take (?:a )?note(?: down)?(?= that | of |:|$)|" +
            "make (?:a )?note(?= that | of |:|$)|(?:save|add|write|keep|take|make)(?: down)? (?:this as )?(?:a |this )?(?:new |quick |small )?note(?=:| that | saying | to |$)|new note(?=:)|(?:write|jot)(?: this| it)? down(?=:| that |$)|save (?:this|that|it)(?=:|$))(?: for me)?$E(.*)$",
    )
    private val saveTo = r("^$POLITE(?:save|add|put|write|keep|store)(?: down)? (.+?),? (?:(?:to|in|into|on|under) my notes?|as a note)(?: please)?$")
    /** "My name is Meena, remember that." */
    private val saveAfter = r("^(.{6,}?)(?:[,.;]| and| so)+ $POLITE(?:remember|note|keep|save|don['’]?t forget)(?: (?:it|this|that))(?: down| in (?:your |my |the )?(?:mind|memory)| (?:in|to) my notes)?(?: for me)?(?: please)?$")
    private val lead = r("^[ ,:;.–-]*(?:(?:that|this|saying)$E[ ,:-]*)?")
    /** Then it is a question, a task for the model, or about how Thunai should behave. */
    private val notToKeep = r("^(?:me|when|how|what|why|who|where|which|whether|if|your?|the (?:difference|rule|formula|syntax|steps?)|to (?:answer|reply|respond|speak|always|never|be|use|write|remind|explain|tell|give|show|include|mention|add)|always|never|set|remind|wake)$E")
    private val request = r("(?<=[.!,;\\n])\\s*(?:(?:and|then|now|so|please)[ ,]+)*(?:what|when|where|who|why|how|which|can you|could you|explain|tell me|write|give me|show me|translate|correct|summari[sz]e|help me)$E")
    private val nothingYet = r("^(?:$|(?:conversation|chat|message|thing|one|note|number|date|name|please|for me|later|for later|always|forever|it|this|that)(?: please| for me)?$)")
    private val asksWhether = r("^(?:.*[ ,])?(?:can|could|will|would) you remember$E")
    private val says = r("$B(?:is|are|was|were|will|has|have|had|at|on|in|costs?|due)$E|[=:]|\\d")

    private const val KEEP = "(?:(?:நினைவ|ஞாபக|மனச|மனத|ஞாபகம)$T,? ?(?:வை|வச்சு|வச்சி|வெச்சு|வெச்சி|வைச்சு|வைத்து|கொள்)$T(?: ?(?:கொள்|கோ|க்கோ|இரு)$T)?|குறி(?:த்து|ச்சு|ச்சி)$T(?: ?(?:வை|கொள்|கோ|க்கோ|போடு)$T)?|(?:நோட்|note|remember|ரிமம்பர்|ரிமெம்பர்) ?(?:பண்ண|பண்ணி|செய்)$T(?: ?(?:கொள்|கோ|க்கோ|வை)$T)?|மற(?:க்காத|ந்துடாத|ந்துவிடாத|ந்திடாத|ந்திராத|க்காம)$T(?: இரு$T)?)"
    private val keepLast = r("^(.*?)$B$KEEP(?: (?:please|சரியா|ஓகே|ok|okay|தயவுசெய்து))?$E$")
    private val keepFirst = r("^(?:(?:இதை|இத|துணை|please)[ ,]+)*$KEEP[ :,.-]+(.{4,})$")
    private val quoted = r("(?: ?,? ?$B(?:என்று|என்பதை|என்பத|என|எனவும்|னு|ன்னு|இதை|அப்படின்னு|ங்கிறத|ங்கறத|எனக்கு|என்னை))+\\s*$")
    private val tamilAsks = r("$B(?:சொன்னேன்|சொன்னன்|சொல்லியிருந்தேன்|சொல்லிருந்தேன்|இருக்கா|இருக்கிறதா|இருக்குதா)$E|$B(?:என்ன|என்னென்ன)$E(?=.*(?:வைக்க|வச்சிருக்க|வைத்திருக்க))")
    private val tamilToDo = r("(?:க்க|(?<!றா|னா|டா|தா|வா)ங்க|(?<= )வாங்க|ண்ண|ட்ட|ய்ய|ல்ல|ற்ற|ணும்|னும்|ோக|டிக்க|வேண்டும்|வேணும்)\\s*$")

    private fun hasTamil(q: String) = q.any { it in '\u0B80'..'\u0BFF' }
    private fun tidy(s: String) = s.trim(' ', ',', ':', ';', '.', '!', '"', '\u201c', '\u201d', '\'', '-', '–').replace(Regex("\\s+"), " ").replaceFirstChar { it.uppercase() }

    private fun kept(text: String, toDo: Boolean): Wish = when {
        isSecret(text) -> Wish.Secret
        nothingYet.matches(text.trim()) -> Wish.SaveWhat
        else -> Wish.Save(text, toDo)
    }

    private fun saving(q: String): Wish? {
        val m = save.find(q)
        if (m != null) {
            val whole = m.groupValues[1]
            val colon = r("^[ ,]*(?:this |that )?:|^ *(?:where|what|when|who|which) [^:?]{2,50}: \\S").containsMatchIn(whole)
            val rest = whole.replace(lead, "")
            // "Can you remember my exam date?" asks for it
            if (asksWhether.containsMatchIn(q.substring(0, m.groups[1]!!.range.first).trimEnd()) && !r("^[ ,]*(?:that|this)$E").containsMatchIn(whole) && !says.containsMatchIn(rest)) return null
            if (!colon && (notToKeep.containsMatchIn(rest) || q.endsWith("?") && !asksWhether.containsMatchIn(q.substring(0, m.groups[1]!!.range.first).trimEnd())) || request.containsMatchIn(rest)) return null
            val toDo = r("^(?:to|(?:that )?i (?:need|have|want|must|should|ought|got) ?(?:to)?)$E ").containsMatchIn(rest)
            val s = tidy(rest.replace(r("^(?:to|of|about|saying) "), "").trimEnd('?'))
            return if (s.length < 2) Wish.SaveWhat else kept(s, toDo)
        }
        saveAfter.find(q)?.let { val s = it.groupValues[1]; if (!question.containsMatchIn(s) && !explains.containsMatchIn(s) && !request.containsMatchIn(s)) return kept(tidy(s), false) }
        saveTo.find(q)?.let { val s = it.groupValues[1]; if (!request.containsMatchIn(s) && !r("^(?:this|it|that|a|the)? ?(?:file|pdf|document|photo|picture)$E").containsMatchIn(s)) return if (r("^(?:this|it|that)$").matches(s)) Wish.SaveWhat else kept(tidy(s.replace(r("^(?:this|that)$E[ ,:]*"), "")), false) }
        if (!hasTamil(q) || tamilAsks.containsMatchIn(q)) return null
        val said = keepFirst.find(q)?.groupValues?.get(1) ?: keepLast.find(q)?.groupValues?.get(1)?.trim() ?: return null
        val s = tidy(said.replace(r("^(?:(?:துணை|ப்ளீஸ்|please|தயவுசெய்து|எனக்காக)[ ,]+)+"), "").replace(quoted, "").replace(r("(?<=ும்|ம்|ு|ி)(?:ன்னு|னு)$"), ""))
        return if (s.length < 3) Wish.SaveWhat else kept(s, tamilToDo.containsMatchIn(s))
    }

    private const val THEN = "(?:(?:and|then|now|so|please|also|next|after that|later(?: on)?|in (?:a|the|another) (?:(?:new|next|different|separate) )?(?:chat|conversation)|tell me|answer(?: me| this)?)$E[ ,:]*)*"
    private val second = r("(?:[.!?,;]\\s*|\\s+(?=(?:and |then |now )))$THEN((?:when|where|what|who|whose|why|how|which|is|are|do|does|did|am|can you|could you|will|explain|write|give me|show me|translate|correct|summari[sz]e|help me|suggest|calculate|solve|open|call|set (?:an?|the)|remind me|wake me|turn (?:on|off)|switch (?:on|off)|play)$E.{3,})$")
    private val secondTamil = r("^(.{8,}?$B$KEEP)(?:[ ,.;]+)(.{6,})$")
    /** What is worth keeping by itself: something of the user's own, with a fact in it. "Note that I am a beginner. Explain pointers" only goes with its question. */
    private val fact = r("\\b(?:is|are|was|will|has|have|at|on|in|costs?|due|expires?|called|likes?|lives?|needs?|parked|kept|put)\\b|[=:]|\\d")

    /**
     * "Remember that my exam is on 12 March, then in a new chat, when is my exam?" is two wishes in one go: the sentence to remember, and what comes after it. Null for one.
     * The first part is a whole request to remember by itself, so that nothing is taken for one that isn't.
     */
    fun both(question: String): Pair<String, String>? {
        val q = question.trim().replace(Regex("\\s+"), " ")
        if ('\n' in question.trim() || q.length !in 20..LONGEST) return null
        if (hasTamil(q)) return secondTamil.find(q)?.let { m -> val (a, b) = m.destructured; if (wish(a) is Wish.Save && (tamilQuestion.containsMatchIn(b) || b.trim().endsWith("?"))) a to b.trim() else null }
        for (m in second.findAll(q)) {
            val a = q.substring(0, m.range.first).trim(' ', ',', ';', '.', '!'); val b = m.groupValues[1].trim()
            val w = wish(a)
            if (w != Wish.Secret && (w !is Wish.Save || !(mine.containsMatchIn(w.text) || someones.containsMatchIn(w.text) || NoteDates.without(w.text) != w.text) || !fact.containsMatchIn(w.text))) continue
            return a to b.replaceFirstChar(Char::uppercase)
        }
        return null
    }

    // ---- to forget ----
    private val forget = r("^$POLITE(?:forget|(delete|remove|erase|clear|discard))$E (.+)$")
    private val noteAbout = r("^(?:(?:the|my|that|this|your|all|a) )*notes?(?: (?:about|on|for|that says|saying|that|which says|of|with))$E ?")
    private val everything = r("^(?:everything|all(?: of)?(?: (?:my|the|your|those|these))?(?: saved)?(?: notes?| of (?:it|them))?|(?:my|the|your) notes)(?: (?:i|you|that you|that i) .{0,40})?(?: please)?$")
    private val theLast = r("^(?:it|that|this|about (?:it|that)|(?:that|this|the last|the latest|my last|the) (?:note|one|thing))(?: please| now)?$")
    private val tamilForget = r("^(.*?)(?: ?$B(?:பற்றி|பத்தி|பற்றிய|பத்தின|என்பதை|என்று|னு|ன்னு|ஐ|அந்த|இந்த|உள்ள))* ?$B(?:(?:நோட்|குறிப்ப|note|நினைவ)$T ?(?:எல்லாம்|எல்லாத்தையும்|அனைத்தையும்)? ?(?:அழி|நீக்|டெலீட்|டெலிட்|delete|remove|எடுத்|மறந்து)$T(?: ?(?:பண்|செய்|விடு|டு)$T)?|மறந்து ?(?:விடு|டு|ரு)$T|மறந்(?:திடு|திரு|துடு)$T)$E$")

    private fun forgetting(q: String): Wish? {
        forget.find(q)?.let { m ->
            var s = m.groupValues[2].trim()
            // files, chats, alarms and lines of code are deleted in other ways
            val named = noteAbout.find(s) != null || r("$B(?:notes?|what (?:i|you) (?:said|told|remember|saved))$E").containsMatchIn(s)
            if (m.groupValues[1].isNotEmpty() && !named) return null
            if (s.length > 90 || request.containsMatchIn(s) || q.endsWith("?")) return null
            if (everything.matches(s)) return if (s.equals("all", true) && m.groupValues[1].isEmpty()) null else Wish.ForgetAll
            if (theLast.matches(s)) return Wish.Forget("")
            s = s.replace(noteAbout, "").replace(r("^(?:about|that|what (?:i|you) (?:said|told you|saved|remember) (?:about|on))$E ?"), "").replace(r(" ?$B(?:notes?|please)$E"), "").trim()
            if (r("^(?:how|to|what|me|your|the (?:previous|last|above|earlier))$E").containsMatchIn(s)) return null
            return if (s.isEmpty()) null else Wish.Forget(s)
        }
        if (!hasTamil(q) || r("மறந்து ?$T ?ாத|மறந்து(?:வி)?டாத").containsMatchIn(q)) return null
        val m = tamilForget.find(q) ?: return null
        val s = m.groupValues[1].trim()
        if (r("^(?:எல்லாம்|எல்லாத்தையும்|எல்லாவற்றையும்|அனைத்தையும்|எல்லா|அனைத்து|என் எல்லா)$").matches(s)) return Wish.ForgetAll
        return Wish.Forget(if (r("^(?:அதை|அத|இதை|இத|கடைசி|அந்த|இந்த|)$").matches(s)) "" else s)
    }

    // ---- to show ----
    private val shows = r(
        "^$POLITE(?:tell me )?(?:what (?:all )?(?:did i|have i|i)(?: ever)? (?:ask|asked|tell|told|want|wanted)(?: you)?(?: to)? (?:remember|note(?: down)?|save|keep in mind)|what (?:all )?(?:do|can|did|have) you (?:remember(?:ed)?|note[d]?(?: down)?|saved?)|" +
            "(?:show|list|read|give|tell)(?: me)?(?: out)?(?: all)?(?: of)? (?:(?:my|the|your|all|saved) )+notes|what are my notes|what(?:['’]?s| is) in (?:my|your) notes|do you remember (?:anything|something|everything|all)|(?:show|list|tell)(?: me)? (?:what|everything|all)(?: that)? you (?:remember|have saved)|(?:my|all|all my) notes)" +
            "(?: (?:about me|for me|so far|till now|until now|please|now|today|from me|yet))*(?: (?:for|on|about) (.+))?$",
    )
    private val tamilShows = r("^(?:நான் |நீ |நீங்க |நீங்கள் |இதுவரை |உன்கிட்ட |உங்ககிட்ட |என் |என்னோட |என்னுடைய |உனக்கு |உங்களுக்கு )*(?:எல்லா |எல்லாம் |என்னென்ன |என்ன |என்னல்லாம் |என்னவெல்லாம் )*(?:ஞாபக|நினைவ|நோட்ஸ்|நோட்|குறிப்ப|notes|remember)$T ?(?:எல்லாம் |என்ன |என்னென்ன )*(?:(?:வைக்க|வச்சுக்க|வைத்துக்கொள்ள|பண்ண|வெச்சுக்க)$T ?)?(?:சொன்னேன்|சொன்னன்|இருக்கு|இருக்கிறது|இருக்கா|வச்சிருக்க|வச்சிருக்கே|வைத்திருக்கிறாய்|காட்டு|காட்டுங்கள்|சொல்லு|சொல்|படி|வாசி)$")

    private val whether = r("^$POLITE(?:(?:can|could|will|do|are) you (?:able to |really )?(?:remember|keep|save|take|have)(?: an?| any| my)? (?:things|something|anything|notes?|memory|information)|do you have (?:a )?memory)(?: for me| about me| for (?:later|weeks|a few weeks|a long time|long))*$|^(?:உன்னால்|உனக்கு) .{0,20}(?:நினைவில்|ஞாபகம்) (?:வைக்க|வச்சுக்க|வைத்துக்கொள்ள) (?:முடியுமா|தெரியுமா)$")

    private fun showing(q: String): Wish? {
        shows.find(q)?.let { m ->
            val about = m.groupValues[1]
            if (about.isEmpty()) return Wish.Show()
            // "for tomorrow" is a day, anything else is asked about
            return if (NoteWords.terms(about).isEmpty() && about.any(Char::isLetterOrDigit)) Wish.Show(about) else null
        }
        return if (hasTamil(q) && tamilShows.matches(q)) Wish.Show() else null
    }

    fun wish(question: String): Wish? {
        val q = question.trim().replace(Regex("[ \\t]+"), " ")
        if (q.length > 3 * LONGEST || q.lines().size > 6) return null
        val plain = q.trimEnd('?', '.', '!', ' ')
        if (whether.matches(plain)) return Wish.Whether
        return showing(plain) ?: forgetting(plain.let { if (q.endsWith("?")) "$it?" else it }) ?: saving(if (q.endsWith("?")) "$plain?" else plain)
    }

    // ---- to ask about ----
    /** [sure]: it asks for what was said to Thunai, so "I have no such note" is an answer. [own]: it is about the user's own things. [whenIs]: it asks for a day. */
    data class Ask(val terms: List<String>, val sure: Boolean, val own: Boolean, val whenIs: Boolean, val whereIs: Boolean, /** "When is the exam?": which one is meant only a note can tell. */ val theOne: Boolean = false, /** It asks for a number. */ val number: Boolean = false)

    private val asksSure = r("\\b(?:do|did|can|could|will) you (?:still )?remember\\b|\\bdid i (?:ever )?(?:tell|ask|say|note|mention|save)\\b|\\bi (?:told|asked) you\\b|\\b(?:in|from|according to|check|search) my (?:saved )?notes\\b|\\byou (?:remember|noted|saved)\\b|(?:சொன்னேன்|சொன்னன்|சொல்லிருந்தேன்|சொல்லியிருந்தேன்)$E|(?:ஞாபகம்|நினைவு|நினைவில்) ?இருக்கா|ஞாபகமிருக்கா|நினைவிருக்கா|நோட்ஸ்ல|குறிப்பில்")
    private val question = r("^$POLITE(?:tell me |do you (?:know|remember) |can you remember |and )*(?:when|where|what|who|whom|whose|which|how (?:many|much|long|old|far|big|tall)|(?<=tell me )(?:my|the)|my(?= .{3,40}\\?$)|is|are|was|were|do|does|did|have|has|had|am|at what|in which|on which|for which|to whom|from where)(?:['’]?s|['’]re)?$E")
    private val tamilQuestion = r("$B(?:எப்போ|எப்போது|எப்ப|எப்பொழுது|எங்கே|எங்க|எங்கு|என்ன|யார்|யாரு|எத்தனை|எவ்வளவு|எந்த|எது|என்னைக்கு|என்னிக்கு|என்றைக்கு|when|where|what)$T$E")
    /** Then it wants an explanation or a text, or it is about an app or the phone. */
    private val explains = r("\\bhow (?:to|do|does|can|should|would|is|are)\\b|\\bwhy\\b|\\bexplain|\\bdifference\\b|\\bmean(?:s|ing)?\\b|\\bcommand\\b|\\b(?:best|better|(?<!when |where |time )should i|good|suggest|recommend|example|ideas?|tips?)\\b|^(?:write|draft|translate|correct|rephrase|make|open|set|create)\\b|எப்படி|ஏன்")
    private val defines = r("^(?:what|who)(?: is| are|['’]s)(?: an?)? (?!the )\\S+(?: \\S+)?$|^what (?:is|are) an? ")
    /** "Do you remember the formula for a circle?" is an ordinary question. */
    private val ordinary = r("\\b(?:do|can|could|will) you (?:still )?remember (?:the|an?|how|what|when|where|who|which|why)\\b")
    fun mayBeOrdinary(q: String) = ordinary.containsMatchIn(q) && !mine.containsMatchIn(q) && !someones.containsMatchIn(q)
    /** "Kumar's number" is something of the user's own too. */
    private val someones = r("[\\p{L}\\p{M}]+['’]s (?:\\w+ )?(?:number|birth ?day|bday|address|name|size|wedding|anniversary)\\b")
    private val mine = r("\\b(?:my|mine|our|ours|i|we)\\b|$B(?:என்|என்னோட|என்னுடைய|எனக்கு|நான்|எங்கள்|எங்களோட|எங்க வீட்டு|நம்ம)$E")

    fun ask(question: String): Ask? {
        val q = question.trim().replace(Regex("\\s+"), " ").trimEnd('?', '.', '!', ' ')
        if (q.length !in 4..120 || '\n' in question.trim()) return null
        val sure = asksSure.containsMatchIn(q); val tamil = hasTamil(q)
        if (!sure && !this.question.containsMatchIn(question.trim()) && !(tamil && tamilQuestion.containsMatchIn(q)) || !sure && explains.containsMatchIn(q)) return null
        val own = sure || mine.containsMatchIn(q) || someones.containsMatchIn(q)
        if (!own && defines.containsMatchIn(q)) return null
        val terms = NoteWords.terms(q.replace(asksSure, " "))
        if (terms.isEmpty()) return null
        return Ask(terms, sure, own, r("\\bwhen\\b|\\bwhat (?:date|day|time)\\b|\\bdate\\b|\\bhow (?:many|long)\\b.*\\b(?:days?|weeks?|left|until|till|to go)\\b|எப்ப|எப்போ|தேதி|என்னைக்கு|என்னிக்கு").containsMatchIn(q), r("\\bwhere\\b|எங்க|எங்கே|எங்கு").containsMatchIn(q), (theOne.matches(q.replace(r("^$POLITE"), "")) || tamil && tamilTheOne.matches(q)) && terms.none { it in anybodys }, r("\\bnumber\\b|நம்பர்|எண்$E").containsMatchIn(q))
    }

    private val theOne = r("^(?:when|where)(?:['’]s| is| are| was| were) the \\S+(?: \\S+)?$|^when (?:does|do|will|is) the \\S+(?: \\S+){0,2} (?:come|coming|arrive|arriving|start|starting|begin|end|open|close|happen)s?$")
    private val tamilTheOne = r("^\\S+(?: \\S+)? (?:எப்போ|எப்போது|எப்ப|எங்கே|எங்க|எங்கு)(?: \\S+)?$")
    private val personal = r("^(?:tell me |and |do you know )*(?:(?:when|where)(?:['’]s| is| are| was| were) (?:my|our) .{2,60}|(?:when|where) did i .{2,60}|(?:what|who|which)(?:['’]s| is| are| was) (?:my|our) (?:.{1,40} )?(?:number|name|address|size|plate|group|id|seat|floor|room|date|place|birthday|anniversary|wife|husband|father|mother|doctor|teacher))$")
    private val tamilPersonal = r("^(?:என்|என்னோட|என்னுடைய|எங்கள்|எங்களோட) .{2,40} (?:எப்போ|எப்போது|எப்ப|எப்பொழுது|எங்கே|எங்க|என்னைக்கு|என்னிக்கு)(?: (?:இருக்கு|வருது|வரும்|நடக்கும்|உள்ளது))?$")
    private val elsewhere = r("\\b(?:error|bug|mistake|problem|issue|code|driver|kernel|board|log|build|script|location|phone|mobile|battery|ip|wi-?fi|screen|parcel|order|money|answer|option|alarm)\\b")
    /** A question that only the user can have told the answer to: "When is my exam?" The model would only guess. */
    fun onlyFromUser(question: String): Boolean = question.trim().trimEnd('?', '.', '!', ' ').let { q -> (personal.matches(q) || tamilPersonal.matches(q)) && !elsewhere.containsMatchIn(q) }

    private val ownThing = r("\\b(?:my|our) ((?:(?!(?:and|on|in|at|for|with|to|from|is|are|was|when|that|because|if|so|but|or|by|of|as|will|has|have|then|before|after|this|next)\\b)[\\p{L}\\p{N}'’-]+ ?){1,3})|$B(?:என்|என்னோட|என்னுடைய) ([\\p{L}\\p{M}]+)")
    /** What the user calls their own in [q]: "my exam" in "How should I prepare for my exam?" */
    fun ownThings(q: String): List<List<String>> = ownThing.findAll(q).map { NoteWords.terms(it.groupValues[1] + " " + it.groupValues[2]) }.filter { it.isNotEmpty() && !(it.size == 1 && it[0] in anybodys) }.toList()
    /** "My board" says nothing about which note is wanted. */
    private val anybodys = "board boards phone mobile code system computer laptop pc kernel driver file files app project team program script device machine work life day time name question answer problem english sentence text mail email message".split(' ').toSet()
}
