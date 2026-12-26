package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.phone.ClockTalk.POLITE
import com.bspblueprint.aihelper.phone.Times.B
import com.bspblueprint.aihelper.phone.Times.E

/** One list, such as the shopping list. */
data class DailyList(val name: String, val items: List<Item>) {
    data class Item(val text: String, val done: Boolean = false)
    val open get() = items.filter { !it.done }
}

/**
 * Understands "add milk to my shopping list", "what's on my list?" and "take milk off", in English and Tamil, and says what was done.
 * A plain rule, free of Android. The lists themselves are in [Lists]. A to-do list is a matter of the calendar, see [com.bspblueprint.aihelper.phone.TaskTalk].
 */
object ListTalk {
    sealed interface Do {
        val tamil: Boolean
        /** [list] is null when no name was said. */
        data class Add(val list: String?, val items: List<String>, override val tamil: Boolean) : Do
        data class Remove(val list: String?, val items: List<String>, override val tamil: Boolean) : Do
        data class Read(val list: String?, override val tamil: Boolean) : Do
        /** All that is on it. Only after a yes. */
        data class Clear(val list: String?, override val tamil: Boolean, val sure: Boolean = false) : Do
    }

    const val SHOPPING = "Shopping"
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val W = "[\\p{L}\\p{M}]*"
    private const val LIST = "(?:lists?|லிஸ்ட$W|பட்டியல$W)"
    private const val SHOP = "(?:shopping|shoping|grocery|groceries|market|super ?market|store|ஷாப்பிங்|ஷாப்பிங|சாப்பிங்|மளிகை|மளிகைக்கடை|கடை|மார்க்கெட்|கிராசரி|க்ரோசரி)"
    private val shop = r("^$SHOP(?: $SHOP)?$")
    private val any = r("$B$LIST$E")
    /** Then it is about a program, or a text. */
    private val work = r("$B(?:python|java|kotlin|c\\+\\+|code|linked|array|elements?|nodes?|struct|kernel|linux|driver|function|variable|append|sort(?:ed)?|html|markdown|excel|sheet|sql|yocto|recipe|config|commands?|mail(?:ing)?|play|play-?list|white|black|wait(?:ing)?|contacts?|friends?|price|check|stock|watch|apps?|process(?:es)?|modules?|devices?|to-?do|to do|tasks?|reminders?|டூடூ)$E")
    private val notThis = r("$B(?:how (?:do|to|can|does)|why|explain|correct|grammar|translate|translation|rephrase|sentence|don'?t|do not|never|write(?! (?:down )?.{1,60} (?:on|in|to) (?:my|the) )|எப்படி|ஏன்|வேண்டாம்|சேர்க்காதே)$E")

    // the name stands between "my" and "list"; what is only talk isn't one
    private const val OF = "(?:(?:to|in|into|in to|on|onto|on to|from|off|off of|out of|of) )"
    private const val THE = "(?:my|the|our|a|this|that) "
    private const val NAME = "((?:[\\p{L}\\p{M}\\p{N}'-]+ ){0,3}?)"
    private val add = r("^$POLITE(?:add|adds|adding|put|puts|include|write(?: down)?|note(?: down)?|insert|need|i need|we need|get|at) (.+?) ${OF}(?:$THE)?$NAME$LIST(?: (?:called|named) (.+?))?(?: please| now| too| also| as well)*$")
    /** "Add to my shopping list: milk, eggs" */
    private val addAfter = r("^$POLITE(?:add|put|write(?: down)?|note(?: down)?) ${OF}?(?:$THE)?$NAME$LIST ?[:,-]? (?!(?:of|in|on|for|with|to)$E)(.+)$")
    /** "Milk on the shopping list" isn't enough; "on the shopping list, add milk" is */
    private val addLast = r("^$POLITE(?:in|on|to) (?:$THE)?$NAME$LIST,? (?:add|put|write) (.+)$")
    private val removes = r("^$POLITE(?:remove|removes|delete|take(?: off| out)?|cross(?: off| out)?|strike(?: off| out)?|tick(?: off)?|check off|scratch|erase|drop|clear) (.+?) $OF(?:$THE)?$NAME$LIST(?: please| now)*$")
    /** Without the word "list", only right after the talk was about one. */
    private val shortAdd = r("^$POLITE(?:(?:and |also )*(?:add|put)|and(?: also)?|also) (.+?)(?: too| also| as well| please| to it| on it)*$")
    private val shortRemove = r("^$POLITE(?:remove|delete|take off|take out|cross off|cross out|tick off|take|cross|strike|tick|i (?:have )?(?:bought|got)|bought|got) (.+?)(?: off| out| from it| please| already)*$")
    private val read = listOf(
        r("^$POLITE(?:what(?:'?s| is| are| all is| do i have| did i put| was)?(?: there)?|read(?: me| out)?|show(?: me)?|tell me(?: what(?:'s| is))?|say|open|check|see|give me)(?: (?:on|in|is on|is in|the things on|the items on|everything on|all of))? (?:$THE)?$NAME$LIST(?: please| now| today| again| to me| aloud| say| have| contain)*$"),
        r("^(?:do i|did i|is there|have i) .{0,40}?(?:on|in) (?:$THE)$NAME$LIST$"),
        r("^(?:my|the) $NAME$LIST(?: please)?$"),
    )
    private val clears = r("^$POLITE(?:clear|empty|delete|wipe|erase|reset|remove)(?: (?:everything|all(?: (?:the )?(?:items|things))?)(?: (?:from|on|in|off))?)? (?:$THE)?(?:(?:whole|entire|complete) )?$NAME$LIST(?: please| completely| fully| now)*$")
    private val everything = r("^(?:everything|all|all (?:the )?(?:items|things)|all of it)$")

    // ---- Tamil ----
    private const val IN = "(?:ல|இல்|ல்|க்கு|க்குள்|-ல|la|ku|இல|ஐ|ல்ல)"
    private const val TNAME = "((?:[\\p{L}\\p{M}\\p{N}]+ ){0,3}?)"
    private const val PUT = "(?:சேர்$W(?: விடு$W)?|சேத்$W|ஆட் ?(?:பண்$W|செய்$W)|add ?(?:பண்$W|செய்$W|pannu$W)|போடு$W|போட்$W|எழுது$W|எழுதி$W|வை|வைங்க|sethuko|serthuko|sethudu|podu|serkavum)"
    private const val OUT = "(?:நீக்$W|எடுத்$W|எடு|எடுங்க|remove ?(?:பண்$W|செய்$W|pannu$W)|delete ?(?:பண்$W|செய்$W|pannu$W)|ரிமூவ் ?$W|டெலிட் ?$W|அழி$W|தூக்கி$W|eduthudu|edu)"
    private val tamilAdd = listOf(r("^(?:என் |என்னோட |என்னுடைய |my )?$TNAME$LIST ?$IN? (.+?) ?$PUT$"), r("^(.+?) (?:என் |என்னோட |என்னுடைய |my )?((?:$SHOP )?)$LIST ?$IN? ?$PUT$"))
    private val tamilRemove = listOf(r("^(?:என் |என்னோட |my )?$TNAME$LIST ?$IN? ?(?:இருந்து |லிருந்து |irundhu |irunthu )(.+?) ?$OUT$"), r("^(.+?) (?:என் |என்னோட |my )?((?:$SHOP )?)$LIST ?$IN? ?(?:இருந்து |லிருந்து |irundhu |irunthu )$OUT$"))
    private val tamilRead = r("^(?:என் |என்னோட |என்னுடைய |my )?$TNAME$LIST ?$IN? ?(?:என்ன|என்னென்ன|என்னலாம்|enna|படி$W|சொல்$W|காட்டு$W|காமி$W|வாசி$W|திற$W|read $W|show $W)(?: (?:என்ன|எல்லாம்|இருக்கு$W|உள்ளது|இருக்கிறது|irukku|iruku|சொல்$W))*$")
    private val tamilClear = r("^(?:என் |என்னோட |my )?$TNAME$LIST ?$IN? ?(?:இருக்குற |உள்ள )?(?:எல்லாத்தையும் |எல்லாவற்றையும் |முழுசா |ஐ )?(?:காலி (?:பண்|செய்)$W|clear (?:பண்|செய்)$W|கிளியர் $W|எல்லாத்தையும் $OUT|எல்லாவற்றையும் $OUT)$")

    private fun isTamil(s: String) = s.any { it in '\u0B80'..'\u0BFF' }

    fun mayBe(q: String) = q.length <= 200 && '\n' !in q && any.containsMatchIn(q)

    /**
     * What [question] asks for, or null when it isn't about a list. [names] are the lists that are there. [recent] is true right after the talk was about a list:
     * then "and eggs too" is enough. [technical]: the chat is about code, where "the list" is another one.
     */
    fun wish(question: String, names: List<String>, recent: Boolean = false, technical: Boolean = false): Do? {
        val q = question.trim().trimEnd('.', '!', '?', ' ').replace('\u2019', '\'').replace(Regex("\\s+"), " ").replace(Regex(" ?, ?(?=(?:please|thunai)$)", RegexOption.IGNORE_CASE), " ")
        if (q.length > 200 || '\n' in question.trim()) return null
        if (!any.containsMatchIn(q)) return if (recent) short(q) else null
        if (notThis.containsMatchIn(q)) return null
        val w = (if (isTamil(q) || r("$B(?:$PUT|$OUT|irukku|enna|pannu)$E").containsMatchIn(q)) tamil(q) else null) ?: english(q) ?: return null
        val named = nameOf(w)
        // a name that nobody would give a list, unless it is there already
        val known = named != null && find(named, names) != null
        if (!known && work.containsMatchIn(listOf(q.takeIf { named == null || !shop.matches(named) } ?: named.orEmpty()).joinToString(" "))) return null
        if (named == null && technical && !r("$B(?:my|என்|என்னோட)$E").containsMatchIn(q)) return null
        return w
    }
    private fun nameOf(d: Do) = when (d) { is Do.Add -> d.list; is Do.Remove -> d.list; is Do.Read -> d.list; is Do.Clear -> d.list }

    private val noName = r("^(?:new|whole|entire|same|other|full|current|today'?s|item|items|things?|everything|all|on|in|of|is|it|me|to|please|and|what|which|one|ஒரு|அந்த|இந்த|the|my|our)$")
    /** The words before "list", without those that name nothing. */
    private fun name(s: String): String? = s.trim().split(' ').filter { it.isNotEmpty() && !noName.matches(it) }.joinToString(" ").let { if (it.isEmpty()) null else if (shop.matches(it)) SHOPPING else it.replaceFirstChar(Char::uppercase).take(30) }

    private fun english(q: String): Do? {
        if (!r("$B(?:from|off|out of)$E").containsMatchIn(q) || r("$B(?:everything|all)$E").containsMatchIn(q)) clears.find(q)?.let { m -> return Do.Clear(name(m.groupValues[1]), false) }
        removes.find(q)?.let { m -> val what = m.groupValues[1].trim(); return if (everything.matches(what)) Do.Clear(name(m.groupValues[2]), false) else split(what, m.groupValues[2])?.let { (i, n) -> Do.Remove(n, i, false) } }
        addLast.find(q)?.let { m -> return Do.Add(name(m.groupValues[1]), items(m.groupValues[2]), false).takeIf { it.items.isNotEmpty() } }
        add.find(q)?.let { m -> val called = m.groupValues[3]; return split(m.groupValues[1], called.ifEmpty { m.groupValues[2] })?.let { (i, n) -> Do.Add(n, i, false) } }
        addAfter.find(q)?.let { m -> return Do.Add(name(m.groupValues[1]), items(m.groupValues[2]), false).takeIf { it.items.isNotEmpty() } }
        for (p in read) p.find(q)?.let { m -> return Do.Read(name(m.groupValues[1]), false) }
        return null
    }
    private fun split(what: String, list: String) = items(what).takeIf { it.isNotEmpty() }?.let { it to name(list) }

    private fun tamil(q: String): Do? {
        val ta = isTamil(q)
        tamilClear.find(q)?.let { return Do.Clear(name(it.groupValues[1]), ta) }
        tamilRemove[0].find(q)?.let { m -> return Do.Remove(name(m.groupValues[1]), items(m.groupValues[2], true), ta).takeIf { it.items.isNotEmpty() } }
        tamilRemove[1].find(q)?.let { m -> return Do.Remove(name(m.groupValues[2]), items(m.groupValues[1], true), ta).takeIf { it.items.isNotEmpty() } }
        tamilRead.find(q)?.let { return Do.Read(name(it.groupValues[1]), ta) }
        tamilAdd[0].find(q)?.let { m -> return Do.Add(name(m.groupValues[1]), items(m.groupValues[2], true), ta).takeIf { it.items.isNotEmpty() } }
        tamilAdd[1].find(q)?.let { m -> return Do.Add(name(m.groupValues[2]), items(m.groupValues[1], true), ta).takeIf { it.items.isNotEmpty() } }
        return null
    }

    private fun short(q: String): Do? {
        if (q.length > 80 || r("\\?|$B(?:what|why|how|when|where|who|which|is|are|do|does|can|open|call|set|remind|tell|show|send|play|search|it is|time|kernel|module|line|code|driver|file|package|branch|commit|with|\\d+ and \\d+)$E").containsMatchIn(q)) return null
        val ta = isTamil(q)
        if (ta) { r("^(.+?) ?$OUT$").find(q)?.let { m -> return Do.Remove(null, items(m.groupValues[1], true), true) }; r("^(.+?)(?:யும்|வும்|உம்)? ?$PUT$").find(q)?.let { m -> return Do.Add(null, items(m.groupValues[1], true), true) }; return null }
        shortRemove.find(q)?.let { m -> return items(m.groupValues[1]).takeIf { it.isNotEmpty() && it.all { i -> i.split(' ').size <= 5 } }?.let { Do.Remove(null, it, false) } }
        shortAdd.find(q)?.let { m -> return items(m.groupValues[1]).takeIf { it.isNotEmpty() && it.all { i -> i.split(' ').size <= 5 } }?.let { Do.Add(null, it, false) } }
        return null
    }

    private val lead = r("^(?:(?:some|a|an|the|also|and|please|my|to buy|buy|ஒரு|கொஞ்சம்|எனக்கு)$E ?)+")
    /** "2 kg rice, milk and eggs" are three things. */
    internal fun items(s: String, tamil: Boolean = false): List<String> = s.split(r(",(?!\\d)|;| and (?:also )?| & | plus |$B(?:மற்றும்|அப்புறம்)$E")).flatMap { if (tamil) it.split(Regex("(?<=யும்|வும்) ")) else listOf(it) }
        .map { it.trim(' ', '.', ':', '"', '\u201c', '\u201d', '\'').replace(lead, "").trim() }.map { if (tamil) bare(it) else it }.filter { it.isNotEmpty() && it.any(Char::isLetterOrDigit) }
        .map { it.take(60).replaceFirstChar(Char::uppercase) }.distinctBy { it.lowercase() }.take(20)

    /** Without the endings that a Tamil word gets as an object: "தக்காளியைச்" is "தக்காளி". */
    private fun bare(w: String): String = w.removeSuffix("ச்").removeSuffix("ப்").removeSuffix("க்").let { x ->
        when {
            x.endsWith("த்தையும்") -> x.dropLast(8) + "ம்"; x.endsWith("த்தை") && x.length > 5 -> x.dropLast(4) + "ம்"
            x.endsWith("யையும்") -> x.dropLast(6); x.endsWith("யும்") -> x.dropLast(4); x.endsWith("வும்") -> x.dropLast(4); x.endsWith("ும்") && x.length > 5 -> x.dropLast(3) + "்"
            x.endsWith("யை") && x.length > 3 -> x.dropLast(2)
            else -> x
        }
    }.trim()

    // ---------- finding ----------
    private fun plain(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{M}\\p{N}]+"), " ").trim()
    /** The list that is meant: also "shoping", and "trip" for "Goa trip". */
    fun find(name: String, names: List<String>): String? {
        val n = plain(name)
        return names.firstOrNull { plain(it) == n } ?: names.filter { x -> plain(x).split(' ').let { w -> n.split(' ').all { it in w } } }.singleOrNull() ?: names.filter { n.length > 3 && Names.off(n, plain(it)) <= 1 }.singleOrNull()
    }

    private fun stem(w: String) = if (w.any { it in '\u0B80'..'\u0BFF' }) w.trimEnd('\u0BC8', '\u0BCD', '\u0BC1') else if (w.endsWith("oes")) w.dropLast(2) else if (w.length > 3 && w.endsWith("s") && !w.endsWith("ss")) w.dropLast(1) else w
    private fun stems(s: String) = plain(s).split(' ').filter { it.isNotEmpty() }.map(::stem)
    fun same(a: String, b: String) = stems(a) == stems(b)
    /** The things on [l] that [asked] can mean: "milk" is "2 litres of milk" as well. */
    fun matches(asked: String, l: DailyList): List<DailyList.Item> {
        val open = l.items
        open.filter { same(it.text, asked) }.ifEmpty { null }?.let { return it }
        val w = stems(asked)
        return open.filter { i -> stems(i.text).containsAll(w) }
    }

    // ---------- what is said ----------
    fun joined(l: List<String>, tamil: Boolean = false) = if (l.size < 2) l.joinToString("") else l.dropLast(1).joinToString(", ") + (if (tamil) ", " else " and ") + l.last()
    /** Things are said in small letters, but a name keeps its capital inside. */
    internal fun low(s: String) = if (s.length > 1 && s.drop(1).any(Char::isUpperCase)) s else s.replaceFirstChar(Char::lowercase)
    fun title(name: String, tamil: Boolean) = if (tamil) (if (name == SHOPPING) "ஷாப்பிங் லிஸ்ட்" else "$name லிஸ்ட்") else "your ${low(name)} list"

    private fun inside(name: String) = title(name, true).dropLast(1) + "ில்"

    fun added(name: String, new: List<String>, had: List<String>, isNew: Boolean, tamil: Boolean): String = if (tamil) {
        listOfNotNull(if (new.isNotEmpty()) "${joined(new, true)}: ${inside(name)} சேர்த்துவிட்டேன்." else null, if (had.isNotEmpty()) "${joined(had, true)} ஏற்கனவே ${inside(name)} இருக்கிறது." else null).joinToString(" ")
    } else listOfNotNull(
        if (new.isNotEmpty()) "Added ${joined(new.map(::low))} to ${if (isNew) "a new list, ${low(name)}" else title(name, false)}." else null,
        if (had.isNotEmpty()) "${joined(had.map(::low)).replaceFirstChar(Char::uppercase)} ${if (had.size == 1) "is" else "are"} already on ${if (new.isEmpty()) title(name, false) else "it"}." else null,
    ).joinToString(" ")

    fun removed(name: String, gone: List<String>, missing: List<String>, tamil: Boolean): String = if (tamil) {
        listOfNotNull(if (gone.isNotEmpty()) "${joined(gone, true)}: ${inside(name)} இருந்து எடுத்துவிட்டேன்." else null, if (missing.isNotEmpty()) "${joined(missing, true)} ${inside(name)} இல்லை." else null).joinToString(" ")
    } else listOfNotNull(
        if (gone.isNotEmpty()) "Took ${joined(gone.map(::low))} off ${title(name, false)}." else null,
        if (missing.isNotEmpty()) "I don't see ${joined(missing.map(::low))} on ${if (gone.isEmpty()) title(name, false) else "it"}." else null,
    ).joinToString(" ")

    fun which(asked: String, found: List<String>, tamil: Boolean) = if (tamil) "எதை எடுக்க வேண்டும்: ${joined(found, true)}?" else "Which one should I take off: ${found.dropLast(1).joinToString(", ") { low(it) }} or ${low(found.last())}?"

    fun read(lists: List<DailyList>, tamil: Boolean): String {
        if (lists.isEmpty()) return if (tamil) "உங்களிடம் இன்னும் லிஸ்ட் எதுவும் இல்லை. \u201cஷாப்பிங் லிஸ்ட்ல பால் சேர்\u201d என்று சொல்லுங்கள்." else "You have no list yet. Say \u201cadd milk to my shopping list\u201d to begin one."
        return lists.joinToString("\n") { l ->
            val open = l.open.map { it.text }
            if (open.isEmpty()) (if (tamil) "${title(l.name, true)} காலியாக இருக்கிறது." else "${title(l.name, false).replaceFirstChar(Char::uppercase)} is empty.")
            else if (tamil) "${title(l.name, true)}: ${joined(open, true)}." else "On ${title(l.name, false)}: ${joined(open.map(::low))}."
        }
    }
    fun noList(name: String, tamil: Boolean) = if (tamil) "$name என்ற லிஸ்ட் இல்லை." else "You have no ${low(name)} list."
    fun askClear(l: DailyList, tamil: Boolean) = if (tamil) "${inside(l.name)} உள்ள ${l.items.size} பொருட்களையும் நீக்கட்டுமா?" else "Should I take all ${l.items.size} things off ${title(l.name, false)}?"
    fun cleared(name: String, tamil: Boolean) = if (tamil) "${title(name, true)} இப்போது காலி." else "${title(name, false).replaceFirstChar(Char::uppercase)} is empty now."
}
