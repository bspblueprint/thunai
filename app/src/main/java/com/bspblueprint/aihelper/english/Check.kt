package com.bspblueprint.aihelper.english

/** What a mistake is about. [title] and [tamil] name it in the summary of a practice talk. */
enum class Kind(val title: String, val tamil: String, /** For the voice, when the title has signs in it. */ private val said: String? = null) {
    Ing("am, is or are with -ing", "am, is, are உடன் -ing", "verbs that end in ing"),
    Tense("the time of the verb", "வினைச்சொல்லின் காலம்"),
    Plain("the plain verb after did, can or to", "did, can, to பிறகு வரும் வினைச்சொல்"),
    Agree("the verb for he, she, it or many", "he, she, it அல்லது பன்மைக்கு ஏற்ற வினைச்சொல்"),
    Helper("a missing do, is or have", "விடுபட்ட do, is, have"),
    Article("a, an and the", "a, an, the"),
    Preposition("small words such as in, on, at and for", "in, on, at, for போன்ற சிறு சொற்கள்"),
    Order("the order of the words", "சொற்களின் வரிசை"),
    Plural("one or many", "ஒருமை, பன்மை"),
    VerbForm("the form of a second verb", "இரண்டாவது வினைச்சொல்லின் வடிவம்"),
    Comparing("comparing with more and -er", "more, -er வைத்து ஒப்பிடுவது", "comparing two things"),
    Twice("saying a thing twice", "ஒன்றை இருமுறை சொல்வது"),
    Word("another word", "வேறு சொல்");
    val aloud get() = said ?: title
}

/** One difference between what was said and the right sentence. [from] or [to] can be empty. [next] is the word before which something is missing. [why] and [tamil] are the reason, when there is a rule that certainly fits, and else empty. */
data class Fix(val from: String, val to: String, val kind: Kind, val why: String = "", val tamil: String = "", val next: String = "")

/**
 * Compares a sentence with the corrected one that the model wrote. The model only writes that sentence. Whether there was a mistake at all, what
 * changed, and why, is found here: a small model gives a wrong reason easily, and also "corrects" capitals, casual words and Indian English.
 */
object Check {
    private val brand = Regex("\\b(?:the|The) (?=(?:YouTube|WhatsApp|Google|Facebook|Instagram|Gmail|Twitter|Netflix|Amazon|Flipkart|Android|Linux|Bluetooth|Wi-?Fi Direct|Google Maps|Google Pay)\\b(?! ?(?:app|application|website|site|page|channel|video|videos|link|logo|team|account|kernel|command|driver|device|headset|speaker|store|office|company|search|group|message|messages|chat|user|users|version|phone|system|community|icon|button|notification|order|server|foundation|pixel|play|home|cloud|drive|doc|docs|sheet|calendar)s?\\b))")
    /** "Open the YouTube": the name of an app or a system has no "the", which a small model lets pass. */
    fun withoutThe(s: String) = brand.replace(s, "").let { t -> if (t != s && s.firstOrNull()?.isUpperCase() == true) t.replaceFirstChar(Char::uppercase) else t }

    // ---- are they the same? ----

    private val fillers = setOf("um", "uh", "uhm", "hmm", "ah", "er", "oh")
    /** Spoken and short forms, which are no mistakes. */
    private val same = mapOf(
        "can't" to "can not", "cannot" to "can not", "won't" to "will not", "shan't" to "shall not", "ain't" to "is not", "let's" to "let us", "i'm" to "i am", "gonna" to "going to", "wanna" to "want to", "gotta" to "got to",
        "yeah" to "yes", "yep" to "yes", "ya" to "yes", "okay" to "ok", "e-mail" to "mail", "email" to "mail", "emails" to "mails", "thanks" to "thank you", "pls" to "please", "u" to "you", "ur" to "your", "n" to "and", "dont" to "do not", "didnt" to "did not", "doesnt" to "does not",
        "cant" to "can not", "wont" to "will not", "isnt" to "is not", "im" to "i am", "ive" to "i have",
    )
    private val numbers = "zero one two three four five six seven eight nine ten eleven twelve".split(' ').withIndex().associate { (i, w) -> w to "$i" }
    private val isAfter = setOf("he", "she", "it", "that", "what", "where", "who", "there", "here", "how", "when", "why")

    private const val WORD = "[\\p{L}\\p{N}][\\p{L}\\p{M}\\p{N}'’_./:%-]*"
    /** One word as it was written, and what it counts as: "didn't" is "did", "not". */
    private class Token(val shown: String, val keys: List<String>)

    private fun tokens(s: String): List<Token> {
        val raw = Regex(WORD).findAll(s).map { it.value.trimEnd('.', ':', '\'', '’', '-', '/') }.filter { it.isNotEmpty() }.toList()
        return raw.map { w ->
            val k = w.lowercase().replace('’', '\'')
            val whole = same[k] ?: numbers[k]
            val keys = when {
                k in fillers -> ""
                whole != null -> whole
                k.endsWith("n't") -> k.dropLast(3) + " not"
                k.endsWith("'re") -> k.dropLast(3) + " are"
                k.endsWith("'ve") -> k.dropLast(3) + " have"
                k.endsWith("'ll") -> k.dropLast(3) + " will"
                k.endsWith("'d") -> k.dropLast(2) + " would"
                k.endsWith("'s") && k.dropLast(2) in isAfter -> k.dropLast(2) + " is"
                else -> k
            }.split(' ').filter { it.isNotEmpty() }
            Token(w, keys)
        }
    }
    private fun keys(s: String) = tokens(s).flatMap { it.keys }
    // "he's" and "he'd" can stand for two words each
    private fun List<String>.loose() = map { if (it == "has" || it == "is") "is" else if (it == "had" || it == "would") "would" else it }

    /** The same words, whatever the capitals, the marks and the short forms. Speech to text puts those in, not the person. */
    fun same(a: String, b: String): Boolean {
        val x = keys(a); val y = keys(b)
        if (x == y) return true
        fun short(s: String) = Regex("['’](?:s|d)\\b").containsMatchIn(s)
        return (short(a) || short(b)) && x.size == y.size && x.loose() == y.loose()
    }

    // ---- what the model takes for a mistake, and isn't one ----

    /** Good Indian English. A correction that touches only these words is none. */
    private val indian = listOf(
        "do the needful", "kindly", "prepone", "preponed", "cousin brother", "cousin sister", "co-brother", "co-sister", "revert", "revert back", "out of station", "passed out", "pass out", "good name", "native place", "native",
        "missed call", "marriage hall", "function", "tiffin", "itself", "only", "also", "do one thing", "got over", "gets over", "on leave", "batchmate", "batchmates", "today morning", "yesterday night", "today evening", "doubt", "doubts", "same", "schooling", "reached", "reach", "shall", "off", "timepass", "auto", "mobile", "current", "take rest", "full", "sir", "madam",
    ).map { it.split(' ') }
    /** What a sentence begins with when "I" or "it" is left out, as people do among friends. */
    private val casualStart = setOf("had", "could", "might", "must", "should", "would", "was", "went", "got", "just", "will", "can", "going", "sounds", "looks", "hope", "sorry", "thank", "see", "need", "not", "too", "maybe", "running", "been", "woke", "met")

    /** One talks with someone, or to them. */
    private val withOrTo = setOf("with", "to"); private val talking = listOf("talk", "speak", "chat")
    /** Two ways to say the same, both right. */
    private val either = listOf("all / all the / the whole / the entire", "till / until", "get / become", "maybe / perhaps", "also / too", "start / begin", "begin / start", "each other / one another", "like / such as", "a lot / very much").map { l -> l.split(" / ").map { it.split(' ') } }

    /** Takes back what only makes casual or Indian English formal. */
    private fun isStyle(from: List<String>, to: List<String>, before: List<String>, at: Int): Boolean {
        // names such as "i2cdetect", "kernel_init" and "v6.12" have no grammar
        if (from.isNotEmpty() && from.all { w -> w.any { it.isDigit() || it in "_/." } }) return true
        if (from.isEmpty()) return at == 0 && before.firstOrNull() in casualStart && to.first() in setOf("i", "it", "that", "we") && to.drop(1).all { it in Reasons.be } && to.size <= 2
        if (either.any { from in it && to in it } || from.size == 1 && to.size == 1 && from != to && from[0] in withOrTo && to[0] in withOrTo && at > 0 && before.subList(maxOf(0, at - 2), at).any { w -> talking.any { Reasons.sameVerb(w, it) } }) return true
        val around = before.subList(maxOf(0, at - 3), minOf(before.size, at + from.size + 3))
        return indian.any { p -> around.windowed(p.size).any { it == p } && from.any { it in p } && from.all { f -> f in p || f == "the" || f == "a" } }
    }

    // ---- the differences ----

    private class Edit(val at: Int, val until: Int, val to: Int, val toUntil: Int)

    private fun edits(a: List<String>, b: List<String>): List<Edit> {
        val n = Array(a.size + 1) { IntArray(b.size + 1) }
        for (i in a.indices.reversed()) for (j in b.indices.reversed()) n[i][j] = if (a[i] == b[j]) n[i + 1][j + 1] + 1 else maxOf(n[i + 1][j], n[i][j + 1])
        val out = mutableListOf<Edit>(); var i = 0; var j = 0; var si = 0; var sj = 0
        fun flush() { if (i > si || j > sj) out += Edit(si, i, sj, j) }
        while (i < a.size && j < b.size) {
            if (a[i] == b[j]) { flush(); i++; j++; si = i; sj = j } else if (n[i + 1][j] >= n[i][j + 1]) i++ else j++
        }
        i = a.size; j = b.size; flush()
        return out
    }

    private val timeFirst = "at in on by today yesterday tomorrow every last next after before this now sometimes usually daily tonight during".split(' ').toSet()
    private val once = "yesterday ago last earlier before when while once then after already since previously ended finally".split(' ').toSet()
    private val askedPast = Regex("\\b(?:did|was|were|yesterday|last (?:night|week|weekend|month|year|sunday))\\b", RegexOption.IGNORE_CASE)

    /**
     * [right] without the changes that the model only guessed. "I just talk with my friends" is right, and nothing in it says that it is over: the model sees the sentence by itself, and still
     * makes "talked" of it now and then. After a question about the past, [asked], or with a word like "yesterday", it stays. So do "to" in place of "with" and the like, which were no mistake.
     */
    fun settle(said: String, right: String, asked: String? = null): String {
        if (same(said, right)) return right
        val a = tokens(said); val b = tokens(right); val ka = a.flatMap { it.keys }; val kb = b.flatMap { it.keys }
        val over = ka.any { it in once || Reasons.isPast(it) } || asked != null && askedPast.containsMatchIn(asked)
        // "At night I watch a movie" is as right as "I watch a movie at night"
        if (ka.size == kb.size && ka.firstOrNull() in timeFirst && (1..minOf(4, ka.size - 2)).any { ka.drop(it) + ka.take(it) == kb }) return said
        val back = edits(ka, kb).filter { e ->
            val from = ka.subList(e.at, e.until); val to = kb.subList(e.to, e.toUntil)
            from.isNotEmpty() && to.isNotEmpty() && isStyle(from, to, ka, e.at) ||
                !over && from.size == 1 && to.size == 1 && (Reasons.sameVerb(from[0], to[0]) && Reasons.isPast(to[0]) || to[0] == from[0] + "ed" || to[0] == from[0] + "d" || from[0].endsWith("y") && to[0] == from[0].dropLast(1) + "ied") && !Reasons.isPast(from[0]) && !from[0].endsWith("ing") && from[0] !in Reasons.be && ka.subList(maxOf(0, e.at - 3), e.at).none { it in Reasons.helpers || it == "to" }
        }
        if (back.isEmpty()) return right
        // the words are put back as they were written, and the marks around them stay
        val ia = a.flatMapIndexed { i, t -> t.keys.map { i } }; val ib = b.flatMapIndexed { i, t -> t.keys.map { i } }
        val spots = Regex(WORD).findAll(right).toList().filter { m -> m.value.trimEnd('.', ':', '\'', '’', '-', '/').isNotEmpty() }
        if (spots.size != b.size) return right
        var out = right
        for (e in back.sortedByDescending { it.to }) {
            val first = spots[ib[e.to]]; val last = spots[ib[e.toUntil - 1]]; val end = last.range.first + b[ib[e.toUntil - 1]].shown.length
            out = out.replaceRange(first.range.first, end, (ia[e.at]..ia[e.until - 1]).joinToString(" ") { a[it].shown })
        }
        return out
    }

    /** What had to change, or an empty list when [said] was right. [right] is what the model wrote: the sentence again, corrected or not. */
    fun fixes(said: String, right: String): List<Fix> {
        if (same(said, right)) return emptyList()
        val a = tokens(said); val b = tokens(right)
        val ka = a.flatMap { it.keys }; val kb = b.flatMap { it.keys }
        val edits = edits(ka, kb).filterNot { isStyle(ka.subList(it.at, it.until), kb.subList(it.to, it.toUntil), ka, it.at) }
        if (edits.isEmpty()) return emptyList()
        // which written word a counted one belongs to
        val ia = a.flatMapIndexed { i, t -> t.keys.map { i } }; val ib = b.flatMapIndexed { i, t -> t.keys.map { i } }
        fun show(t: List<Token>, ids: List<Int>) = ids.distinct().joinToString(" ") { t[it].shown }
        if (ka.sorted() == kb.sorted()) {
            val first = edits.minOf { it.at }; val last = edits.maxOf { it.until }; val f2 = edits.minOf { it.to }; val l2 = edits.maxOf { it.toUntil }
            return listOf(order(show(a, ia.subList(first, last)), show(b, ib.subList(f2, l2)), ka, kb))
        }
        fun one(e: Edit): Fix {
            val from = ka.subList(e.at, e.until); val to = kb.subList(e.to, e.toUntil)
            return Reasons.of(from, to, ka, e.at, kb, e.to, show(a, ia.subList(e.at, e.until)), show(b, ib.subList(e.to, e.toUntil))).let { if (from.isEmpty()) it.copy(next = ib.getOrNull(e.toUntil)?.let { i -> b[i].shown }.orEmpty()) else it }
        }
        fun whole(at: Int, until: Int, to: Int, toUntil: Int, k: Kind, why: String, ta: String) = Fix(show(a, ia.subList(at, until)), show(b, ib.subList(to, toUntil)), k, why, ta)
        // "..., isn't it?"
        if (ka.takeLast(3) == listOf("is", "not", "it") && ka.size > 5 && kb.size > 5 && kb[kb.size - 2] == "not" && edits.first().at >= ka.size - 3)
            return listOf(whole(ka.size - 3, ka.size, kb.size - 3, kb.size, Kind.Agree, "The short question at the end repeats the helping verb and the person.", "கடைசியில் வரும் சிறு கேள்வி, அதே துணை வினைச்சொல்லையும் நபரையும் திரும்பச் சொல்லும்."))
        // "I am not understanding", "are you knowing": the two parts of one mistake stand apart
        edits.zipWithNext().firstOrNull { (x, y) -> y.at - x.until <= 2 && ka.subList(x.at, x.until).any { it in Reasons.be } && kb.subList(x.to, x.toUntil).any { it in Reasons.doing } && ka.subList(y.at, y.until).singleOrNull()?.endsWith("ing") == true }?.let { (x, y) ->
            val verb = kb.subList(y.to, y.toUntil).joinToString(" ")
            return edits.takeWhile { it != x }.map(::one) + whole(x.at, y.until, x.to, y.toUntil, Kind.Ing, "With \u201c$verb\u201d we don't use am, is or are and -ing here.", "இங்கே $verb உடன் am, is, are மற்றும் -ing வராது.") + edits.dropWhile { it != y }.drop(1).map(::one)
        }
        // "explain you the problem"
        edits.zipWithNext().firstOrNull { (x, y) -> x.to == x.toUntil && x.until - x.at == 1 && kb.subList(y.to, y.toUntil) == listOf("to", ka[x.at]) }?.let { (x, y) ->
            if (edits.size == 2) return listOf(whole(maxOf(0, x.at - 1), y.at, maxOf(0, x.to - 1), y.toUntil, Kind.Order, "After \u201c${ka.getOrElse(x.at - 1) { "" }}\u201d, first what, then \u201cto\u201d and the person.", "${ka.getOrElse(x.at - 1) { "" }} பிறகு முதலில் எது, பிறகு to மற்றும் நபர்."))
        }
        return edits.map(::one)
    }
    private fun order(from: String, to: String, a: List<String>, b: List<String>): Fix {
        val f = from.lowercase(); val t = to.lowercase()
        fun early(s: String) = Regex("\\b(?:${Reasons.HELPERS})\\b(?: not| the| my| your| his| her)* (?:i|you|he|she|it|we|they|\\w+)\\b").find(s)?.range?.first ?: Int.MAX_VALUE
        val inside = b.drop(1).any { it in Reasons.asks } && a.first() !in Reasons.asks
        return when {
            inside && a.sorted() == b.sorted() && Regex("\\b(?:${Reasons.HELPERS})$").containsMatchIn(t) || inside && early(f) < early(t) ->
                Fix(from, to, Kind.Order, "Inside a longer sentence, a question keeps the usual order: first who or what, then the verb.", "பெரிய வாக்கியத்துக்குள் வரும் கேள்வியில், முதலில் யார் அல்லது எது, பிறகு வினைச்சொல் வரும்.")
            b.first() in Reasons.asks || b.first() in Reasons.helpers ->
                Fix(from, to, Kind.Order, "In a question, the helping verb comes before the person.", "கேள்வியில், துணை வினைச்சொல் நபருக்கு முன்னால் வரும்.")
            else -> Fix(from, to, Kind.Order, "The words are right, only their order changes.", "சொற்கள் சரி, வரிசை மட்டும் மாறுகிறது.")
        }
    }

    /**
     * Whether [right] is so far from [said] that it is another sentence: then the words were most likely heard wrong, and it would be no help to
     * correct them. Only for words that came from the microphone.
     */
    fun misheard(said: String, right: String): Boolean {
        val a = keys(said); val b = keys(right)
        if (a.size < 3) return false
        val lost = a.count { it !in b && b.none { w -> Reasons.sameVerb(w, it) } && it !in Reasons.small }
        val new = b.count { it !in a && a.none { w -> Reasons.sameVerb(w, it) } && it !in Reasons.small }
        if (lost >= 2 && new >= 2 || maxOf(lost, new) * 2 > a.size) return true
        // "five ears old": another word that looks nearly the same
        return fixes(said, right).any { f -> f.kind == Kind.Word && ' ' !in f.from && ' ' !in f.to && minOf(f.from.length, f.to.length) > 2 && f.from.lowercase() !in Reasons.small && f.why.isEmpty() && distance(f.from.lowercase(), f.to.lowercase()) <= 2 }
    }

    /** How many letters have to change to make [a] into [b]. */
    private fun distance(a: String, b: String): Int {
        var row = IntArray(b.length + 1) { it }
        for (i in a.indices) { val next = IntArray(b.length + 1); next[0] = i + 1; for (j in b.indices) next[j + 1] = minOf(row[j + 1] + 1, next[j] + 1, row[j] + if (a[i] == b[j]) 0 else 1); row = next }
        return row[b.length]
    }
}
