package com.bspblueprint.aihelper.english

/** The reasons for corrections: rules, so that a reason is never made up. Where none certainly fits, only the change is told. */
internal object Reasons {
    const val HELPERS = "am|is|are|was|were|do|does|did|have|has|had|can|could|will|would|should|shall|may|might|must"
    val helpers = HELPERS.split('|').toSet()
    val asks = setOf("what", "where", "when", "why", "who", "whom", "whose", "which", "how")
    val be = setOf("am", "is", "are", "was", "were", "be", "been")
    val doing = setOf("do", "does", "did")
    private val having = setOf("have", "has", "had")
    private val articles = setOf("a", "an", "the")
    private val prepositions = "about above across after against along among around at before behind below between by during for from in into of off on onto over since through till to toward towards under until up upon with within without".split(' ').toSet()
    /** Words that say little by themselves. */
    val small = helpers + articles + prepositions + setOf("not", "be", "been", "being", "i", "you", "he", "she", "it", "we", "they", "me", "my", "his", "her", "him", "us", "them", "that", "this", "there", "and", "but", "so", "more", "most", "much", "many", "lot", "some", "any")
    private val many = "two three four five six seven eight nine ten 2 3 4 5 6 7 8 9 10 many few several all these those both some more hundred".split(' ').toSet()
    private val single = setOf("he", "she", "it", "this", "that", "everyone", "everybody", "someone", "somebody", "nobody", "1", "who", "nothing", "everything")
    private val uncountable = "information advice equipment furniture luggage homework work software hardware feedback news traffic knowledge money music research evidence training staff help".split(' ').toSet()
    private val states = "have know want need like love hate understand agree own contain believe remember seem belong mean prefer cost deserve doubt".split(' ').toSet()
    private val feelings = "interest bor excit tir confus surpris disappoint".split(' ').toSet()
    private val past = "yesterday ago last".split(' ').toSet()
    private val days = "monday tuesday wednesday thursday friday saturday sunday".split(' ').toSet()

    private val irregular = listOf(
        "be am is are was were been being", "have has had having", "do does did done doing", "go goes went gone going", "come comes came coming", "see sees saw seen", "get gets got gotten getting", "give gives gave given", "take takes took taken taking",
        "make makes made making", "know knows knew known", "think thinks thought", "find finds found", "tell tells told", "say says said", "leave leaves left leaving", "feel feels felt", "bring brings brought", "buy buys bought", "teach teaches taught",
        "catch catches caught", "eat eats ate eaten", "drink drinks drank drunk", "drive drives drove driven driving", "write writes wrote written writing", "speak speaks spoke spoken", "break breaks broke broken", "choose chooses chose chosen", "begin begins began begun beginning",
        "run runs ran running", "sit sits sat sitting", "stand stands stood", "meet meets met", "send sends sent", "spend spends spent", "build builds built", "lose loses lost losing", "keep keeps kept", "sleep sleeps slept", "hold holds held", "hear hears heard",
        "read reads", "put puts putting", "set sets setting", "cut cuts cutting", "let lets letting", "pay pays paid", "sell sells sold", "understand understands understood", "wake wakes woke woken", "wear wears wore worn", "win wins won winning", "fall falls fell fallen",
        "forget forgets forgot forgotten", "grow grows grew grown", "sing sings sang sung", "swim swims swam swum", "teach teaches taught", "throw throws threw thrown", "fly flies flew flown", "show shows showed shown",
    ).map { it.split(' ') }
    private val base = irregular.flatMap { l -> l.map { it to l[0] } }.toMap()
    private val pastForms = "was were had did went came saw got gave took made knew thought found told said left felt brought bought taught caught ate drank drove wrote spoke broke chose began ran sat stood met sent spent built lost kept slept held heard paid sold understood woke wore won fell forgot grew sang swam threw flew".split(' ').toSet()
    private val verbs = ("work live want need like look use try ask call play move start stop help talk turn show follow change watch learn open close walk wait cook clean finish check fix test load boot fail pass drain reset plug crash return enjoy visit travel study rain happen " +
        "explain discuss reach plan join handle manage improve practise practice listen restart include require support match cost mean seem depend add save copy print post push pull merge arrive agree believe remember contain own belong love hate prefer speak").split(' ').toSet() + irregular.map { it[0] }

    /** The verb that [w] is a form of, or [w] itself. */
    private fun stem(w: String): String {
        base[w]?.let { return it }
        for (cut in listOf("ies" to "y", "ied" to "y", "ing" to "", "ed" to "", "es" to "", "s" to "")) if (w.endsWith(cut.first) && w.length > cut.first.length + if (cut.first == "ing") 1 else 2) {
            val s = w.dropLast(cut.first.length) + cut.second
            if (s.length > 3 && s.last() == s[s.length - 2] && s.last() !in "lszaeiou") return s.dropLast(1)
            return s.trimEnd('e')
        }
        return w.trimEnd('e')
    }
    fun sameVerb(a: String, b: String) = a == b || stem(a) == stem(b)
    private fun isPast(w: String) = w in pastForms || w.endsWith("ed") && w.length > 4
    private fun isVerb(w: String) = w in base || verbs.any { stem(it) == stem(w) }
    private fun plain(w: String) = w == stem(w) || w == base[w] || verbs.contains(w)

    private fun q(s: String) = "\u201c$s\u201d"

    /** [from] in the sentence [a] at [at] became [to] in [b] at [bt]. [shown] and [now] are the same words as they were written. */
    fun of(from: List<String>, to: List<String>, a: List<String>, at: Int, b: List<String>, bt: Int, shown: String, now: String): Fix {
        fun fix(k: Kind, why: String = "", ta: String = "") = Fix(shown, now, k, why, ta)
        val before = a.getOrNull(at - 1).orEmpty(); val bBefore = b.getOrNull(bt - 1).orEmpty(); val bAfter = b.getOrNull(bt + to.size).orEmpty()
        val f = from.joinToString(" "); val t = to.joinToString(" ")
        val gone = from.filter { it !in to }; val new = to.filter { it !in from }
        val two = if (bBefore == "to" && bt > 1) "${b[bt - 2]} $bBefore" else bBefore
        val question = b.first() in asks || b.first() in helpers

        // a, an, the
        if (gone.all { it in articles } && new.all { it in articles } && (gone + new).isNotEmpty()) return when {
            gone.isEmpty() && new[0] == "the" -> fix(Kind.Article, "It is a certain one, so it needs ${q("the")}.", "குறிப்பிட்ட ஒன்று என்பதால் the வேண்டும்.")
            gone.isEmpty() -> fix(Kind.Article, "One thing that can be counted needs ${q(new[0])} before it.", "எண்ணக்கூடிய ஒரு பொருளுக்கு முன்னால் ${new[0]} வேண்டும்.")
            new.isEmpty() -> fix(Kind.Article, "No ${q(gone[0])} is needed here.", "இங்கே ${gone[0]} தேவையில்லை.")
            new == listOf("an") -> fix(Kind.Article, "${q("an")} goes before a vowel sound: a, e, i, o, u.", "a, e, i, o, u ஒலிக்கு முன்னால் an வரும்.")
            gone == listOf("an") && new == listOf("a") -> fix(Kind.Article, "${q("a")} goes before a consonant sound, and ${q(bAfter)} begins with one.", "மெய்யெழுத்து ஒலிக்கு முன்னால் a வரும்.")
            else -> fix(Kind.Article)
        }

        // since and for
        if (new == listOf("for") && gone.any { it in setOf("since", "from") }) return fix(Kind.Preposition, "${q("for")} goes with how long, ${q("since")} with when it began.", "எவ்வளவு காலம் என்றால் for, எப்போது தொடங்கியது என்றால் since.")
        if (new == listOf("since") && gone.any { it in setOf("for", "from") }) return fix(Kind.Preposition, "${q("since")} goes with when it began, ${q("for")} with how long.", "எப்போது தொடங்கியது என்றால் since, எவ்வளவு காலம் என்றால் for.")
        // other small words
        if (gone.all { it in prepositions } && new.all { it in prepositions } && (gone + new).isNotEmpty()) {
            val p = new.firstOrNull()
            if (new.isEmpty() && gone[0] == "to" && a.subList(maxOf(0, at - 3), at).any { sameVerb(it, "make") || it == "let" }) return fix(Kind.VerbForm, "After ${q("make")} and ${q("let")} the next verb comes without ${q("to")}.", "make, let பிறகு வரும் வினைச்சொல்லுக்கு முன்னால் to வராது.")
            return when {
                p == null && bAfter in setOf("home", "there", "here", "abroad", "upstairs", "downstairs") -> fix(Kind.Preposition, "${q(bAfter)} goes without ${q(gone[0])}.", "$bAfter முன்னால் ${gone[0]} வராது.")
                p == null -> fix(Kind.Preposition, "No ${q(gone[0])} after ${q(before)}.".takeIf { before.isNotEmpty() }.orEmpty(), "$before என்ற சொல்லுக்குப் பிறகு ${gone[0]} வராது.".takeIf { before.isNotEmpty() }.orEmpty())
                p == "on" && bAfter in days -> fix(Kind.Preposition, "Days go with ${q("on")}: on ${bAfter.replaceFirstChar(Char::uppercase)}.", "கிழமைகளுக்கு on வரும்.")
                gone.isEmpty() && p == "to" && isVerb(bAfter) -> fix(Kind.VerbForm)
                gone.isEmpty() && bBefore.isNotEmpty() -> fix(Kind.Preposition, "We say ${q("$bBefore $p")}.", "$bBefore $p என்று சொல்ல வேண்டும்.")
                bBefore.isNotEmpty() -> fix(Kind.Preposition, "We say ${q("$bBefore $p")}, not ${q("$bBefore ${gone[0]}")}.", "$bBefore ${gone[0]} அல்ல, $bBefore $p என்று சொல்ல வேண்டும்.")
                else -> fix(Kind.Preposition)
            }
        }

        if (from.isNotEmpty() && to.lastOrNull() in uncountable && from.last() == to.last() + "s") return fix(Kind.Plural, "${q(to.last())} can't be counted, so it has no -s.", "${to.last()} எண்ண முடியாதது, அதனால் -s வராது.")
        if (gone == listOf("told") && new == listOf("said") && a.getOrNull(at + 1) in setOf("that", "he", "she", "it", "they", "i", "we")) return fix(Kind.Word, "${q("told")} needs a person after it, as in ${q("told me")}.", "told பிறகு யாரிடம் என்று வர வேண்டும்: told me.")
        if ((gone == listOf("said") || gone == listOf("say")) && sameVerb(new.firstOrNull().orEmpty(), "tell")) return fix(Kind.Word, "With a person after it, it is ${q(new[0])}, not ${q(gone[0])}.", "யாரிடம் என்று பின்னால் வந்தால் ${new[0]} வரும்.")

        if ("able" in gone && new.isEmpty()) return fix(Kind.Twice, "${q("can")} already means ${q("able to")}: one is enough.", "can என்பதே able to; ஒன்று போதும்.")
        if (gone.size == 1 && new.size == 1 && gone[0].endsWith("ing") && new[0].endsWith("ed") && gone[0].dropLast(3) == new[0].dropLast(2) && gone[0].dropLast(3) in feelings) return fix(Kind.Word, "${q(new[0])} is how a person feels, ${q(gone[0])} is what makes them feel so.", "${new[0]} என்பது நமக்கு வரும் உணர்வு, ${gone[0]} என்பது அதைத் தரும் பொருள்.")
        if (new.isEmpty() && gone.size == 1 && gone[0] in doing && bBefore in asks + "it" && b.first() !in asks) return fix(Kind.Order, "Inside a longer sentence, a question needs no ${q(gone[0])}.", "பெரிய வாக்கியத்துக்குள் வரும் கேள்விக்கு ${gone[0]} தேவையில்லை.")

        if (gone == listOf("that") && new.isEmpty() && bAfter in asks) return fix(Kind.Twice, "${q(bAfter)} already joins the two parts, so no ${q("that")}.", "$bAfter என்பதே இரண்டையும் இணைப்பதால் that தேவையில்லை.")

        // more better, most cheapest
        if (new.isEmpty() && gone.size == 1 && gone[0] in setOf("more", "most") && Regex("(?:er|est|better|best|worse|worst|less)$").containsMatchIn(bAfter)) return fix(Kind.Comparing, "${q(bAfter)} already says ${q(gone[0])}.", "$bAfter என்பதிலேயே ${gone[0]} அடங்கும்.")

        // am having, is knowing
        if (from.any { it in be } || before in be) from.lastOrNull { it.endsWith("ing") }?.let { v -> to.firstOrNull { sameVerb(it, v) && !it.endsWith("ing") }?.let { n ->
            if (stem(n) in states.map(::stem) && "been" !in to) return fix(Kind.Ing, "With ${q(base[n] ?: n.removeSuffix("s"))} we don't use am, is or are and -ing here.", "இங்கே ${base[n] ?: n.removeSuffix("s")} உடன் am, is, are மற்றும் -ing வராது.")
        } }
        // since 2015
        if ("been" in to && ("since" in b || "for" in b)) return fix(Kind.Tense, "It began in the past and still goes on, so we say ${q("have been")} or ${q("has been")}.", "முன்பு தொடங்கி இன்னும் நடப்பதால் have been அல்லது has been வரும்.")

        // the last verb of both sides
        val va = gone.lastOrNull(); val vb = new.lastOrNull()
        val pair = va != null && vb != null && sameVerb(va, vb)
        // what stands before the verb, over a few words, for "did you got"
        val near = b.subList(maxOf(0, bt - 4), bt).lastOrNull { it != "not" && it !in small || it in helpers || it == "to" }.let { w -> if (question && w !in helpers) b.subList(0, minOf(bt, 5)).lastOrNull { it in doing } ?: w else w }
        if (pair && from.size == 1 && to.size == 1) {
            val v = va!!; val n = vb!!
            if (v in be || n in be || v in having && n in having || v in doing && n in doing) {
                if (!isPast(v) && isPast(n)) return fix(Kind.Tense, if (b.any { it in past }) "It is over, so the verb is in the past: ${q(n)}." else "", if (b.any { it in past }) "முடிந்துவிட்டதால் கடந்த காலம்: $n." else "")
                val one = n in setOf("is", "was", "has", "does")
                return fix(Kind.Agree, if (one) "One person or thing goes with ${q(n)}." else if (n == "am") "${q("I")} goes with ${q("am")}." else "More than one, and ${q("you")}, go with ${q(n)}.", if (one) "ஒருமைக்கு $n வரும்." else if (n == "am") "I உடன் am வரும்." else "பன்மைக்கும் you-க்கும் $n வரும்.")
            }
            if (near in setOf("did", "do", "does") && n == (base[n] ?: n) && !n.endsWith("ing")) return fix(Kind.Plain, "After ${q(near!!)} the verb stays plain: ${q(n)}.", "$near பிறகு வினைச்சொல் மாறாது: $n.")
            if (near in setOf("can", "could", "will", "would", "should", "must", "may", "might", "shall") && !n.endsWith("ing") && plain(n)) return fix(Kind.Plain, "After ${q(near!!)} the verb stays plain: ${q(n)}.", "$near பிறகு வினைச்சொல் மாறாது: $n.")
            if (before == "to" && plain(n) && !n.endsWith("ing")) return fix(Kind.Plain, "After ${q("to")} the verb stays plain here: ${q(n)}.", "இங்கே to பிறகு வினைச்சொல் மாறாது: $n.")
            if (n == v + "s" || n == v + "es" || v.endsWith("y") && n == v.dropLast(1) + "ies") {
                val ahead = a.subList(maxOf(0, at - 3), at)
                if (ahead.any { it in many } || ahead.windowed(2).any { it == listOf("1", "of") }) return fix(Kind.Plural, "More than one, so ${q(n)}.", "ஒன்றுக்கு மேல் என்பதால் $n.")
                if (isVerb(v) && (before in single || a.getOrNull(at - 2) in single || before !in articles)) return fix(Kind.Agree, "For one person or thing the verb ends in -s: ${q(n)}.", "ஒருவருக்கு அல்லது ஒன்றுக்கு வினைச்சொல்லில் -s வரும்: $n.")
                return fix(Kind.Plural)
            }
            if (v == n + "s") return if (n in uncountable) fix(Kind.Plural, "${q(n)} can't be counted, so it has no -s.", "${n} எண்ண முடியாதது, அதனால் -s வராது.") else if (isVerb(v)) fix(Kind.Agree) else fix(Kind.Plural)
            if (near in having && isPast(v) && n != v && !n.endsWith("ing")) return fix(Kind.Tense, "After ${q(near!!)} it is ${q(n)}.", "$near பிறகு $n வரும்.")
            if (n.endsWith("ing") && !v.endsWith("ing") && bBefore in prepositions) return fix(Kind.VerbForm, "After ${q(two)} the verb takes -ing here: ${q(n)}.", "இங்கே $two பிறகு வினைச்சொல்லில் -ing வரும்: $n.")
            if (n.endsWith("ing") && !v.endsWith("ing") && bBefore.isNotEmpty() && bBefore !in be) return fix(Kind.VerbForm, "We say ${q("$two $n")}.", "$two $n என்று சொல்ல வேண்டும்.")
            if (isPast(n) && !isPast(v)) return if (b.any { it in past }) fix(Kind.Tense, "It is over, so the verb is in the past: ${q(n)}.", "முடிந்துவிட்டதால் கடந்த காலம்: $n.") else fix(Kind.Tense)
            if (isVerb(n)) return fix(Kind.Tense)
        }
        // have seen ... yesterday
        if (from.any { it in having } && to.none { it in having } && b.any { it in past } && to.any { isPast(it) } || gone.size == 1 && gone[0] in having && new.isEmpty() && b.any { it in past })
            return fix(Kind.Tense, "With a time that is over, such as ${q(b.first { it in past }.let { p -> if (p == "last") "last " + b.getOrNull(b.indexOf("last") + 1).orEmpty() else if (p == "ago") "ago" else p }.trim())}, we don't use ${q("have")} here.", "முடிந்த நேரத்துடன் இங்கே have வராது.")
        // if it will rain
        if ("will" in gone && a.any { it == "if" || it == "when" } && a.subList(0, at).lastOrNull { it in setOf("if", "when") } != null) return fix(Kind.Tense, "After ${q(a.subList(0, at).last { it in setOf("if", "when") })} we don't use ${q("will")} here.", "இங்கே ${a.subList(0, at).last { it in setOf("if", "when") }} பிறகு will வராது.")
        // looking forward to meet, enjoys to read, interested to learn
        if (from.isNotEmpty() && to.isNotEmpty() && pair && vb!!.endsWith("ing") && bBefore.isNotEmpty() && "been" !in to && to.none { it in be }) return fix(Kind.VerbForm, "We say ${q("$two $now")}.", "$two $now என்று சொல்ல வேண்டும்.")
        if (f == "to" && new.isEmpty() || pair && "to" in gone + new) return fix(Kind.VerbForm)
        if (gone.isEmpty() && new == listOf("had") && b.any { isPast(it) && it != "had" }) return fix(Kind.Tense, "It happened before something else in the past, so it needs ${q("had")}.", "கடந்த காலத்தில் வேறொன்றுக்கு முன்பே நடந்ததால் had வேண்டும்.")
        // a helper is missing
        if (gone.isEmpty() && new.isNotEmpty() && new.all { it in helpers || it == "been" }) return if (question && new[0] in doing) fix(Kind.Helper, "A question needs ${q(new[0])} here.", "கேள்விக்கு இங்கே ${new[0]} வேண்டும்.") else fix(Kind.Helper, "The sentence needs ${q(t)} here.", "இந்த வாக்கியத்துக்கு இங்கே $t வேண்டும்.")
        // my father he is
        if (new.isEmpty() && gone.size == 1 && gone[0] in setOf("he", "she", "it", "they", "we") && before !in helpers && at > 0) return fix(Kind.Twice, "It was already said who or what, so no ${q(gone[0])}.", "யார் அல்லது எது என்று முன்பே சொன்னதால் ${gone[0]} தேவையில்லை.")
        if (new.isEmpty() && gone == listOf("but")) return fix(Kind.Twice, "${q(a.firstOrNull { it == "although" || it == "though" } ?: "although")} and ${q("but")} don't go together: one is enough.", "although, but இரண்டும் சேர்ந்து வராது; ஒன்று போதும்.")
        return fix(if (pair) Kind.Tense else Kind.Word)
    }
}
