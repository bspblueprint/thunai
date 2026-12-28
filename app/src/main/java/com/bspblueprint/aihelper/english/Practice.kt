package com.bspblueprint.aihelper.english

import com.bspblueprint.aihelper.Msg

/**
 * English practice, and "what was wrong in what I just said?". What someone asks for is found by rules, the texts around the talk are fixed, and the
 * summary is counted from the chat: the model only corrects sentences and keeps the talk going.
 *
 * Whether a practice talk is on isn't kept anywhere by itself: the messages say so, see [Msg.practice]. So it goes on after the app was closed.
 */
object Practice {
    /** The topics that are offered. [about] completes "We talk about ...", and one of [openers] begins the talk without the model. */
    enum class Topic(val title: String, val about: String, val openers: List<String>) {
        Meeting("A team meeting", "a team meeting at work", listOf("Good morning! What did you work on yesterday?", "Let's start the meeting. What are you working on today?", "Hello! Is there anything that is blocking your work?")),
        Interview("A job interview", "a job interview; you ask the questions of the interviewer", listOf("Welcome, and thank you for coming. Please tell me a little about yourself.", "Good to meet you. What do you do in your current job?", "Thank you for your time today. Why do you want to change your job?")),
        Daily("Daily life", "daily life", listOf("Hi! How was your day today?", "Hello! What did you do last weekend?", "Hi! What do you like to do in your free time?")),
    }

    /** In [Msg.practice]: Thunai has asked for the topic. */
    const val WHICH = "?"
    /** In [Msg.practice]: the talk has ended. Anything else there is what the talk is about. */
    const val ENDED = "."

    const val NAME = "English practice"

    /** What the open chat's practice talk is about, or null when none is on. [WHICH] while the topic is still open. */
    fun of(chat: List<Msg>): String? = chat.lastOrNull { it.practice != null }?.practice?.takeIf { it != ENDED }
    /** For the screen. */
    fun title(about: String) = Topic.entries.firstOrNull { it.about == about }?.title ?: about.replaceFirstChar(Char::uppercase)

    // ---- what is wanted ----

    sealed interface Wish {
        /** Begin a talk, about [about] if that was said too. */
        data class Start(val about: String?) : Wish
        data class About(val about: String) : Wish
        data object Stop : Wish
        /** Say what is wrong in [said], a sentence that was named, or the last message. Null when there is none. [stored] is its corrected form, if it is known. */
        data class Check(val said: String?, val stored: String?, val tamil: Boolean, val named: Boolean) : Wish
        /** The next message of the talk. */
        data class Talk(val about: String) : Wish
    }

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private val word = Regex("[\\p{L}\\p{M}\\p{N}'’-]+")
    private fun words(s: String) = word.findAll(s).map { it.value.lowercase().replace('’', '\'') }.toList()
    private fun isTamil(s: String) = s.any { it in '\u0B80'..'\u0BFF' }

    /** What [q] asks for, after the messages of [chat]. Null when it has nothing to do with English practice. */
    fun wish(q: String, chat: List<Msg>): Wish? {
        val on = of(chat)
        if (on != null && wantsStop(q)) return Wish.Stop
        named(q)?.let { return Wish.Check(it, null, isTamil(q.replace(it, "")), true) }
        if (asksAboutLast(q, on != null)) {
            val last = chat.lastOrNull { it.role == "user" && !asksAboutLast(it.text, on != null) && it.text != NAME }
            return Wish.Check(last?.let { named(it.text) ?: it.text }, last?.right, isTamil(q) || romanised.containsMatchIn(q), false)
        }
        if (on == null) return if (wantsPractice(q)) Wish.Start(topicIn(q)) else null
        if (wantsPractice(q)) return Wish.Start(topicIn(q))
        if (on != WHICH) return Wish.Talk(on)
        return topic(q)?.let { Wish.About(it) } ?: Wish.Talk(Topic.Daily.about)
    }

    /** The only words that a question about one's own last sentence may have. "What is wrong with my code" has another. */
    private val aboutLast = ("what what's whats which where was were is are are's did do does i you me my mine the a an any there that this it in with of on about for to from at just now so and or if can could will would please pls kindly tell say said saying " +
        "spoke speak spoken asked ask wrote typed told made make find found show explain check correct corrected correction right wrong mistake mistakes error errors problem issue grammar grammatical grammatically grammer english sentence sentences message messages statement " +
        "input question words line text one last previous prior earlier before recent hey hi ok okay thunai have has had been properly correctly good proper fix how should be we").split(' ').toSet()
    private val faulty = r("\\b(?:mistakes?|wrong|errors?|correct(?:ed|ion|ly)?|right|grammar|grammer|grammatical(?:ly)?|fix|properly|problem|issue)\\b")
    private val mine = r("\\b(?:(?:last|previous|prior|earlier|recent) (?:sentences?|messages?|input|statement|question|words|line|text|one|english)|(?:what|that|as|sentence|message|question) i(?:'ve| have)?(?: just| now)? (?:said|asked|wrote|typed|told|spoke)|i (?:just |now )?(?:said|wrote|typed|asked)|did i (?:say|ask|write|make|speak)|(?:have i|i) (?:made?|make)|my (?:english|grammar|grammer|sentence|message|statement|question|mistakes?|input|words))\\b")
    private val justFix = r("^(?:ok(?:ay)?[, ]+)?(?:please |can you |could you |will you )*(?:correct|check|fix) (?:me|that|it|this|my english|my grammar)(?: please)?$")
    private val justWhat = r("^(?:so )?(?:what|where)(?:'s| is| was) (?:the|my) (?:grammatical |grammar )?(?:mistakes?|error|problem)(?: (?:here|in (?:that|it|this)))?$|^what(?:'s| is| was) wrong(?: (?:in|with) (?:that|it))?$|^why(?: is (?:that|it) wrong)?$|^any mistakes?$|^was (?:that|it) (?:right|correct)$|^is (?:that|it) (?:right|correct)$")

    private val romanised = r("\\b(?:naan|nan|en|enna|enaku|thappu|thavaru|pizhai|sonna\\w*|pesina\\w*|irukka|iruka|sariya|sollu)\\b")
    private val romanisedAsk = r("\\b(?:naan|nan) (?:\\w+ ){0,2}(?:sonn|pesin|ezhudh|ezhuth|ketta|kett)\\w*\\b.*\\b(?:thappu|thavaru|pizhai|mistake|correct|sariya|error)\\w*|\\b(?:en|ennoda) (?:\\w+ )?(?:english|sentence|grammar)\\w*\\b.*\\b(?:thappu|thavaru|pizhai|mistake|correct|sariya|error)\\w*")
    private val tamilFault = r("தப்பு|தப்ப|தவறு|தவறா|பிழை|மிஸ்டேக்|சரியா|சரியாக|திருத்த|திருத்து|கரெக்ட்|இலக்கண|கிராமர்|\\b(?:mistakes?|correct|wrong|error|grammar)\\b")
    private val tamilMine = r("நான்\\s+(?:\\S+\\s+){0,2}(?:சொன்ன|பேசின|பேசிய|எழுதின|எழுதிய|கேட்ட|டைப்)|முந்தைய|முந்தின|கடைசி|முன்னாடி|(?:என்|என்னோட|என்னுடைய)\\s+(?:\\S+\\s+)?(?:வாக்கிய|ஆங்கில|இங்கிலீஷ்|இங்கிலிஷ்|சென்டென்ஸ்|english|sentence|grammar)")

    /** "What was wrong in what I just said?", "Any grammar mistake in my last message?", "நான் இப்ப சொன்னதுல என்ன தப்பு?" [practising]: also just "What was wrong?" */
    fun asksAboutLast(q: String, practising: Boolean = false): Boolean {
        val s = q.trim().trimEnd('.', '?', '!', ' ')
        if (isTamil(s)) return s.length < 120 && tamilFault.containsMatchIn(s) && tamilMine.containsMatchIn(s)
        if (s.length > 160 || ':' in s) return false
        if (romanisedAsk.containsMatchIn(s)) return true
        if (justFix.matches(s) || practising && justWhat.matches(s)) return true
        val w = words(s)
        return w.size in 3..26 && w.all { it in aboutLast } && faulty.containsMatchIn(s) && mine.containsMatchIn(s)
    }

    /** The only words of a request that names its sentence. Other wishes, as to make it shorter or professional, are for the model. */
    private val request = "please pls kindly just can could will you hi hello hey thunai correct correction fix check proofread is are this it the that a an my me for in of any there sentence line text message statement grammar grammer grammatical grammatically spelling english mistake mistakes error errors right wrong ok okay correctly properly following below and tell what find".split(' ').toSet()
    private val fixes = r("\\b(?:correct(?:ion|ly)?|fix|check|proofread|grammar|grammer|grammatical(?:ly)?|mistakes?|errors?|right|wrong)\\b")
    private val onWords = r("\\b(?:sentence|line|statement|grammar|grammer|grammatical(?:ly)?|english|spelling|mistakes?|correct this|correct my|correct the|fix this|fix my|check this|check my|correct)\\b")
    private val after = r("^(.{8,600}?[.!?\"”])\\s+(?:(?:is|are) (?:this|that|it|my) (?:sentence |english )?(?:grammatically )?(?:right|correct)(?: english| grammar)?|(?:please |can you |could you )*(?:correct|check|fix) (?:this|it|my)(?: sentence| english| grammar)?(?: please)?|any (?:grammar |grammatical )?mistakes?(?: in (?:this|that|it))?)[?.! ]*$")
    private val code = Regex("[{}<>;=|\\\\\\[\\]`$]|\\b0x|\\w\\(|/\\w+/")

    /** The sentence in "Correct my English: I am having two brothers" or "I am having two brothers. Is this sentence correct?" */
    fun named(q: String): String? {
        val s = q.trim()
        if (s.length > 700 || '\n' in s.trim() && s.count { it == '\n' } > 6) return null
        after.find(s)?.let { m ->
            val ask = s.drop(m.groupValues[1].length)
            // "The earth is flat. Is this correct?" asks about the fact
            if (r("\\b(?:sentence|english|grammar|grammatical\\w*|mistakes?|correct (?:this|it|my)|check (?:this|it|my)|fix (?:this|it|my))\\b").containsMatchIn(ask)) return sentence(m.groupValues[1])
        }
        val mark = Regex("[:,\\n\"“]| [-–] ").find(s)?.range?.first?.takeIf { it in 5..70 } ?: return null
        val ask = s.take(mark); val rest = s.drop(mark)
        val w = words(ask)
        if (w.isEmpty() || !w.all { it in request } || !fixes.containsMatchIn(ask) || !onWords.containsMatchIn(ask)) return null
        // "Is this right: a mutex can sleep" may ask about the fact; "correct, but why" goes on talking
        if (rest.startsWith(",") && !r("\\b(?:sentence|grammar|grammer|english|this)\\b").containsMatchIn(ask)) return null
        return sentence(rest)
    }
    private fun sentence(s: String) = s.trim().trim(':', ',', '-', '–', '"', '“', '”', '\'', ' ', '\n').takeIf { words(it).size >= 2 && !code.containsMatchIn(it) && !isTamil(it) }

    private val practise = r("\\bpracti[sc](?:e|ing)\\b")
    private val english = r("\\b(?:english|spoken|speaking)\\b")
    private val learn = r("\\b(?:learn|improve|teach|train|tutor|conversation|converse|coach)\\b")
    private val asks = r("^(?:how|why|what|which|who|when|where|is|are|does|do|did)\\b")
    private val tamilPractice = r("(?:ஆங்கில|இங்கிலீஷ்|இங்கிலிஷ்|english)\\S*\\s+(?:\\S+\\s+){0,2}(?:பழக|பயிற்சி|பயில|கற்று|கத்து|practice|ப்ராக்டிஸ்|பிராக்டிஸ்)")

    /** "Let's practise English", "I want to practise for an interview in English", "Help me improve my English". Not "How can I improve my English?" */
    fun wantsPractice(q: String): Boolean {
        val s = q.trim().trimEnd('.', '!', '?', ' ')
        if (s.length > 140 || ':' in s) return false
        if (isTamil(s)) return tamilPractice.containsMatchIn(s)
        if (s.equals(NAME, true)) return true
        val w = words(s)
        if (w.size > 18 || asks.containsMatchIn(s) || r("\\b(?:not|don't|stop|yesterday|was|did|every ?day|alarm|remind|timer|task|script|code|write|translate)\\b").containsMatchIn(s)) return false
        val calls = r("^(?:ok(?:ay)?|so|hey|hi|hello|thunai|please|now|yes|[, ])*(?:let'?s|let us|can we|can you|could you|could we|shall we|i want|i'd like|i would like|i need|help me|start|begin|practi[sc]e?|teach|train|coach|english|spoken|have|do|we can|we should|be my)\\b").containsMatchIn(s)
        if (!calls) return false
        return practise.containsMatchIn(s) && (english.containsMatchIn(s) || r("\\b(?:interview|meeting|conversation|talking)\\b").containsMatchIn(s)) ||
            learn.containsMatchIn(s) && r("\\b(?:spoken )?english\\b").containsMatchIn(s)
    }

    private fun known(s: String): Topic? = when {
        r("\\b(?:meetings?|stand-?up|status|manager|team|office|work)\\b|மீட்டிங்|கூட்ட").containsMatchIn(s) -> Topic.Meeting
        r("\\b(?:interviews?|job)\\b|நேர்காணல்|இன்டர்வியூ").containsMatchIn(s) -> Topic.Interview
        r("\\b(?:daily|every ?day|day|life|family|home|general|normal|casual)\\b|தினசரி|அன்றாட").containsMatchIn(s) -> Topic.Daily
        else -> null
    }
    private fun topicIn(q: String): String? {
        val s = q.trim().trimEnd('.', '!', '?', ' ')
        known(s)?.let { return it.about }
        return r("\\b(?:about|on the topic(?: of)?|topic is)\\s+(.{3,50})$").find(s)?.groupValues?.get(1)?.trim()
    }
    /** The answer to "Which topic?" Null when it is no topic, but someone who has begun to talk. */
    fun topic(q: String): String? {
        val s = q.trim().trimEnd('.', '!', '?', ' ')
        val w = words(s)
        if (w.isEmpty()) return null
        val n = r("^(?:the |number |option |topic )*(1|2|3|one|two|three|first|second|third)(?: one| topic)?(?: please)?$").find(s)?.groupValues?.get(1)?.lowercase()
        if (n != null) return Topic.entries[when (n) { "1", "one", "first" -> 0; "2", "two", "second" -> 1; else -> 2 }].about
        if (w.size <= 6 && r("\\b(?:any(?:thing|one)?|you (?:choose|pick|decide)|your choice|don't know|whatever|up to you)\\b").containsMatchIn(s)) return Topic.Daily.about
        r("^(?:ok(?:ay)?[, ]+)?(?:let'?s |let us |i want to |we can |can we |shall we |i'd like to )?(?:talk|speak|practi[sc]e|discuss)?(?: with me)? ?(?:about|on|for) (.{3,60})$").find(s)?.let { m -> return known(m.groupValues[1])?.about ?: m.groupValues[1].trim() }
        if (w.size <= 5 || w.size <= 8 && r("^(?:let'?s|i want|i'd like|topic)\\b").containsMatchIn(s)) return known(s)?.about ?: s.takeIf { w.size <= 5 && w.none { it in setOf("i", "i'm", "we", "he", "she", "they", "is", "am", "was") } }?.replaceFirstChar(Char::lowercase)
        return null
    }

    private val stop = r("^(?:ok(?:ay)?|so|thunai|please|now|let'?s|let us|can we|we can|can you|i want to|i would like to|shall we|[, ])*(?:stop|end|finish|quit|close|exit|enough)(?: (?:the|this|our|my|it|english|practi[sc]e|practi[sc]ing|session|talk|talking|conversation|here|now|for|today|please|with))*$|^(?:that's|that is|it's) (?:enough|all)(?: for (?:today|now))?$|^(?:good ?)?bye(?: thunai)?$")
    fun wantsStop(q: String): Boolean {
        val s = q.trim().trimEnd('.', '!', '?', ' ')
        return stop.matches(s) || isTamil(s) && s.length < 40 && r("நிறுத்து|நிறுத்த|போதும்|முடி(?:ச்சு|க்க|ச்ச)").containsMatchIn(s)
    }

    // ---- what Thunai says without the model ----

    fun whichTopic(aloud: Boolean) = if (aloud) "Let's practise English. What shall we talk about: a team meeting, a job interview, or daily life? You can also name your own topic."
        else "Let's practise English. Pick a topic, or type your own:\n\n1. ${Topic.Meeting.title}\n2. ${Topic.Interview.title}\n3. ${Topic.Daily.title}\n\nTo talk aloud, tap my face next to the microphone. Say \u201cstop practice\u201d to end."

    /** The first words of the talk. [n] picks one of several. */
    fun opener(about: String, n: Int): String = Topic.entries.firstOrNull { it.about == about }?.let { it.openers[Math.floorMod(n, it.openers.size)] } ?: "Good topic! What would you like to tell me about $about?"

    // ---- the model's part ----

    /**
     * What the model is told before a sentence that it is to correct. Of eight wordings, measured on 60 sentences with a mistake and 50 right ones, this one was the
     * best with both engines. To correct and to answer in one go was much worse: the model then forgot one of the two in every fourth answer.
     */
    const val CHECK = "The user is learning English. Correct only real grammar mistakes in the sentence, and change as little as possible. Casual English and Indian English are fine. " +
        "Typical mistakes are \"I am having two cars\" instead of \"I have two cars\", a missing \"a\" or \"the\", and a verb in the wrong time. If there is no mistake, write only OK. Otherwise write only the corrected sentence."

    /** What the model is told for a talk. */
    fun system(about: String) = "You are Thunai, a friendly partner for practising spoken English. We talk about $about. Answer me in one or two short, simple sentences, and end with one question. Do not correct my English."

    /** Goes with a message in Tamil. */
    const val IN_TAMIL = "\n\n(I said that in Tamil. Tell me how to say it in English, and ask me to say it.)"

    /** The talk as the model reads it: only what belongs to it, from its beginning on. */
    fun history(chat: List<Msg>): List<Msg> {
        val start = chat.indexOfLast { it.role == "assistant" && it.practice != null && it.practice != WHICH && it.practice != ENDED }
        if (start < 0) return emptyList()
        val out = mutableListOf(Msg("user", "Let's practise English."), Msg("assistant", chat[start].text))
        for (i in start + 1 until chat.size - 1) if (chat[i].role == "user" && chat[i].right != null && named(chat[i].text) == null && chat[i + 1].role == "assistant") { out += chat[i]; out += chat[i + 1] }
        return out
    }

    /** What the model wrote on its first line, as a sentence: [said] itself for "OK". */
    fun corrected(line: String, said: String): String {
        val s = line.trim().removePrefix("Corrected:").removePrefix("Correction:").trim().trim('"', '“', '”', '*', ' ')
        return if (s.isEmpty() || r("^(?:ok(?:ay)?|correct|no mistakes?)[.! ]*$").matches(s)) said else s
    }

    // ---- what comes out ----

    private fun q(s: String) = "\u201c$s\u201d"
    private fun short(s: String) = if (s.length > 90) null else s

    /** One change in words that can be read aloud. */
    private fun line(f: Fix, tamil: Boolean): String = if (tamil) (when {
        f.from.isEmpty() -> if (f.next.isEmpty()) "${q(f.to)} வேண்டும்." else "${q(f.next)} முன்னால் ${q(f.to)} வேண்டும்."
        f.to.isEmpty() -> "${q(f.from)} வேண்டாம்."
        else -> "${q(f.from)} அல்ல, ${q(f.to)}."
    } + " " + f.tamil).trim() else (when {
        f.from.isEmpty() -> if (f.next.isEmpty()) "Add ${q(f.to)} at the end." else "Add ${q(f.to)} before ${q(f.next)}."
        f.to.isEmpty() -> "Leave out ${q(f.from)}."
        else -> "${q(f.from)} should be ${q(f.to)}."
    } + " " + f.why).trim()

    /** The answer to "what was wrong?": the right sentence, then each change with its reason. */
    fun explain(said: String, right: String, tamil: Boolean): String {
        val fixes = Check.fixes(said, right)
        if (fixes.isEmpty()) return if (tamil) (short(said)?.let { "${q(it)} சரியாக இருக்கிறது." } ?: "உங்கள் கடைசி செய்தி சரியாக இருக்கிறது.") else short(said)?.let { "${q(it)} is correct." } ?: "I found no mistake in your last message."
        val unsure = Check.misheard(said, right)
        val head = if (unsure) (if (tamil) "நான் கேட்டது: ${q(said)} அது சரியாகக் கேட்கவில்லை என்று நினைக்கிறேன். நீங்கள் சொன்னது இதுவா: $right" else "I have it as ${q(said)}, which may not be what you said. Did you mean: $right") else if (tamil) "சரியான வாக்கியம்: $right" else "Say: $right"
        if (unsure) return head
        return head + "\n\n" + fixes.take(MOST).joinToString("\n") { "- " + line(it, tamil) }
    }
    const val NOTHING = "You haven't said anything yet that I could check. Say or type a sentence, and ask me again."
    const val NOTHING_TAMIL = "நான் பார்க்க நீங்கள் இன்னும் எதுவும் சொல்லவில்லை. ஒரு வாக்கியம் சொல்லிவிட்டு மீண்டும் கேளுங்கள்."
    const val WAS_TAMIL = "Your last message was in Tamil. Say it in English, and I'll check it."
    const val TOO_LONG = "That message is too long for me to check at once. Send me the part that you want checked."

    /** The short line before the answer in a practice talk, or null when [said] was right. */
    fun fixLine(said: String, right: String): String? = if (Check.fixes(said, right).isEmpty()) null else "Say: **$right**"

    fun didYouMean(right: String) = "I'm not sure I heard you right. Did you mean: $right"
    private val yes = r("^(?:yes|yeah|yep|ya|correct|right|exactly|that's right|yes i did|yes that's it|ஆமா|ஆமாம்)[,. !]*(?:please|correct|right|exactly|i did|that's (?:right|correct|it))?[.! ]*$")
    fun isYes(q: String) = yes.matches(q.trim())

    /** What the talk is to end with: how much was right, which mistakes came up most, and sentences to say again. Only counted, so nothing in it is made up. */
    fun summary(chat: List<Msg>, aloud: Boolean = false): String {
        val start = chat.indexOfLast { it.role == "assistant" && it.practice != null && it.practice != WHICH && it.practice != ENDED }
        val said = if (start < 0) emptyList() else chat.drop(start + 1).filter { it.role == "user" && it.right != null && named(it.text) == null && !isTamil(it.text) }
        if (said.isEmpty()) return "OK, we can practise another time."
        val wrong = said.map { it to Check.fixes(it.text, it.right!!) }.filter { it.second.isNotEmpty() }
        val times = { n: Int -> if (n == 1) "1 time" else "$n times" }
        if (wrong.isEmpty()) return "Good practice! I found no mistakes in ${if (said.size == 1) "what you said" else "the ${said.size} things you said"}."
        val kinds = wrong.flatMap { it.second.map(Fix::kind) }.filter { it != Kind.Word }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(3)
        // first the sentences with the mistakes that came up most
        val again = wrong.sortedByDescending { (_, f) -> f.sumOf { x -> kinds.firstOrNull { it.key == x.kind }?.value ?: 0 } }.map { it.first.right!! }.distinct().take(4)
        // a voice reads neither lines nor numbers of a list: each part is a sentence
        if (aloud) return "Good practice! You said ${said.size} ${if (said.size == 1) "thing" else "things"}, and ${if (said.size == wrong.size) "I corrected ${if (said.size == 1) "it" else "all of them"}" else "${said.size - wrong.size} ${if (said.size - wrong.size == 1) "was" else "were"} right"}. " +
            (if (kinds.isEmpty()) "" else "What came up most was ${kinds.joinToString(", and ") { it.key.aloud }}. ") + "Now say ${if (again.size == 1) "this" else "these"} again.\n" + again.mapIndexed { i, s -> (if (again.size == 1) "" else listOf("First: ", "Second: ", "Third: ", "Fourth: ")[i]) + s.trim().let { if (it.last() in ".!?") it else "$it." } }.joinToString("\n")
        return buildString {
            append("Good practice! You said ${said.size} ${if (said.size == 1) "thing" else "things"}, and ${said.size - wrong.size} ${if (said.size - wrong.size == 1) "was" else "were"} right.")
            if (kinds.isNotEmpty()) append("\n\nThis came up most:\n" + kinds.joinToString("\n") { "- ${it.key.title}: ${times(it.value)}" })
            append("\n\nSay ${if (again.size == 1) "this" else "these"} again:\n" + again.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n"))
        }
    }

    /** The most changes that are explained at once. */
    private const val MOST = 3
    /** The longest text that is checked at once, in characters. */
    const val LONGEST = 700
}
