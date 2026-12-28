package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.phone.ClockTalk.POLITE
import com.bspblueprint.aihelper.phone.Times.B
import com.bspblueprint.aihelper.phone.Times.E

/** One number of a contact, as the phone has it. [kind] is "mobile", "home" or "work", or empty. [main] is the number that is used first. */
data class PhoneNumber(val name: String, val number: String, val kind: String = "", val main: Boolean = false)

/**
 * Understands "call Amma" and "ரவிக்கு போன் பண்ணு", and finds who is meant. Thunai only opens the phone's dialer with the number: it never calls by itself.
 * A plain rule, free of Android. The contacts are read in [Contacts], and stay on the phone.
 */
object CallTalk {
    /** [number] when digits were said, or else [name]. [kind]: "call Ravi's office". */
    data class Wish(val name: String, val number: String?, val kind: String, val tamil: Boolean)
    /** Asked which one. */
    data class Pending(val wish: Wish, val among: List<PhoneNumber>)

    sealed interface Found {
        data class One(val who: PhoneNumber) : Found
        /** Several people, or several numbers of one, or a name that only sounds like it. */
        data class Ask(val among: List<PhoneNumber>, val sure: Boolean = true) : Found
        /** More than one can choose from by voice. */
        data class Many(val count: Int) : Found
        data object None : Found
    }

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val W = "[\\p{L}\\p{M}]*"
    private const val KIND = "(?:mobile|cell|home|house|landline|work|office|மொபைல்|வீட்டு|ஆபீஸ்|ஆபிஸ்)"
    private val call = r("^$POLITE(?:(?:make|place|give) (?:a |an )?(?:phone |voice )?call to|give (?:a )?(?:phone )?call to|call(?: up)?(?: to)?|phone(?: up)?|ring(?: up)?|dial(?: up)?|telephone|i (?:want|need) to (?:call|talk to|speak to)) (.+)$")
    private val give = r("^${POLITE}give (.+?) a (?:call|ring)$")
    private val tamilCall = r("^(?:எனக்கு |தயவுசெய்து )?(.+?) ?$B(?:(?:கால்|கால|call|போன்|ஃபோன்|போன|phone|டயல்|dial) ?(?:பண்$W|செய்$W|போடு$W|போட்$W|அடி$W|pannu$W|podu)|கூப்பிட$W|கூப்பிடு$W|அழை$W|அழைக்க$W|call pannu$W|phone pannu$W)$")
    private val tail = r("(?:[ ,]+(?:please|now|right now|quickly|immediately|for me|again|once|on (?:the |my )?phone|da|pa|from my phone))+$")
    private val kindAfter = r("(?:'s|s')? (?:on (?:his |her |their |the )?)?($KIND)(?: (?:number|phone|line))?$")
    private val digits = r("^(?:the )?(?:number )?(\\+?[0-9][0-9 -]{1,18}[0-9])$")

    /** Then it is no person: a function, a cab, or how someone is called. */
    private val notWho = r("^(?:(?:me|it|this|that|these|those|him|her|them|us|you|everyone|back|off|out|for|in|on|at|a|an|of|number|numbers|buffer|bell|topology|function|method)(?: .*)?|the (?!(?:doctor|dentist|bank|office|plumber|electrician|driver|school|hospital|police|ambulance|fire)$E).*|.*$B(?:function|method|procedure|api|stack|routine|syscall|system call|probe|init|callback|handler|script|command|module|library|subroutine|macro|a day|meeting|quits|names?|stupid|crazy)$E.*|.*[()_{}<>/=;].*|(?:my|your) (?:name|bluff).*)$")
    private val more = r("$B(?:and (?:tell|ask|say|let|then)|because|about|when|while|if|later|tomorrow|tonight|today|after|before|at \\d|in \\d|from (?:c|python|java|the|a|user|kernel)|with (?:arguments?|parameters?)|every)$E")
    /** Android has a list of them, but only with another permission. 112 works in India and in most of the world. */
    private val emergency = r("^(?:the )?(?:police|ambulance|fire (?:service|station|brigade|department)|emergency(?: (?:number|services?|line))?|an ambulance|போலீஸ்|ஆம்புலன்ஸ்|காவல்துறை)$E")
    const val EMERGENCY = "112"

    private fun isTamil(s: String) = s.any { it in '\u0B80'..'\u0BFF' }

    fun wish(question: String): Wish? {
        val q = question.trim().trimEnd('.', '!', '?', ' ').replace('\u2019', '\'').replace(Regex("\\s+"), " ")
        if (q.length > 80 || '\n' in question.trim()) return null
        val ta = isTamil(q)
        var who = (call.find(q) ?: give.find(q))?.groupValues?.get(1) ?: tamilCall.find(q)?.groupValues?.get(1)?.let(::undative) ?: return null
        who = who.replace(tail, "").trim(' ', ',', '"', '\u201c', '\u201d')
        digits.find(dialled(who))?.let { m -> val n = m.groupValues[1].filter { it.isDigit() || it == '+' }; return if (n.count(Char::isDigit) in 3..15) Wish("", n, "", ta) else null }
        if (emergency.containsMatchIn(who)) return Wish(who, EMERGENCY, "", ta)
        var kind = ""
        kindAfter.find(who)?.let { m -> if (m.range.first > 0) { kind = kindOf(m.groupValues[1]); who = who.substring(0, m.range.first) } }
        who = who.replace(r("^(?:my|our|dear|என்|என்னோட) "), "").replace(r("(?:'s)?(?: (?:number|phone))?$"), "").trim()
        if (who.isEmpty() || who.split(' ').size > 4 || notWho.matches(who) || more.containsMatchIn(who) || who.none(Char::isLetter)) return null
        return Wish(who, null, kind, ta)
    }
    private val figures = "zero one two three four five six seven eight nine".split(' ').withIndex().associate { it.value to it.index.toString() } + mapOf("oh" to "0", "o" to "0")
    /** A phone number as it was said. Every digit counts, also a 0 at the beginning, which a number to calculate with loses. */
    private fun dialled(who: String): String {
        if (r("[\\d+ -]*\\d[\\d -]*").matches(who.replace(r("^(?:the )?(?:number )?"), ""))) return who
        val out = StringBuilder(); var times = 1
        for (w in who.replace(r("^(?:the )?(?:number )?"), "").lowercase().split(' ', '-').filter { it.isNotEmpty() }) {
            if (w == "double" || w == "triple") { times = if (w == "double") 2 else 3; continue }
            out.append((figures[w] ?: w.takeIf { it.all(Char::isDigit) } ?: return Digits.of(who).takeIf { it.any(Char::isDigit) }.orEmpty()).repeat(times)); times = 1
        }
        return out.toString()
    }
    private fun kindOf(s: String) = when (s.lowercase()) { "mobile", "cell", "மொபைல்" -> "mobile"; "home", "house", "landline", "வீட்டு" -> "home"; else -> "work" }

    /** "அம்மாவுக்கு" is to "அம்மா", "ரவிக்கு" to "ரவி", "ராமனுக்கு" to "ராமன்". */
    internal fun undative(s: String): String {
        val t = s.trim().replace(r(" ?(?:க்கு|ku|kku|kitta|கிட்ட|ஐ)$"), "").trim()
        val w = if (t != s.trim() && isTamil(t)) "$t க்கு".replace(" ", "\u0000").let { t + "க்கு" } else s.trim()
        if (!isTamil(w)) return t
        return when {
            w.endsWith("வுக்கு") -> w.removeSuffix("வுக்கு"); w.endsWith("விற்கு") -> w.removeSuffix("விற்கு"); w.endsWith("த்துக்கு") -> w.removeSuffix("த்துக்கு") + "ம்"
            w.endsWith("ுக்கு") -> w.removeSuffix("ுக்கு") + "்"; w.endsWith("க்கு") -> w.removeSuffix("க்கு")
            w.endsWith("வை") -> w.removeSuffix("வை"); w.endsWith("யை") -> w.removeSuffix("யை"); w.endsWith("வ") && w.length > 3 -> w.dropLast(1)
            else -> w
        }
    }

    // ---------- who is meant ----------
    /** The same person under another word. Only looked at when nobody is called what was said. */
    private val family = listOf(
        "amma|mom|mum|mother|mummy|mama|ma|அம்மா", "appa|dad|father|daddy|papa|அப்பா", "wife|மனைவி|பொண்டாட்டி|wifey", "husband|hubby|கணவர்", "akka|sister|sis|அக்கா", "thangachi|sister|sis|தங்கச்சி|தங்கை", "anna|brother|bro|அண்ணா|அண்ணன்", "thambi|brother|bro|தம்பி",
        "thatha|grandfather|grandpa|தாத்தா", "paati|patti|grandmother|grandma|பாட்டி", "mama|uncle|மாமா", "chithappa|uncle|சித்தப்பா", "athai|aunty|aunt|அத்தை", "chithi|aunty|aunt|சித்தி",
    ).map { it.split('|') }

    private fun plain(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{M}\\p{N}+]+"), " ").trim()

    fun find(w: Wish, all: List<PhoneNumber>): Found {
        val want = plain(w.name); if (want.isEmpty()) return Found.None
        // one number can be there twice, from two accounts
        val each = all.filter { it.number.any(Char::isDigit) }.distinctBy { plain(it.name) to it.number.filter(Char::isDigit).takeLast(10) }
        fun by(match: (String) -> Boolean) = each.filter { match(plain(it.name)) }
        val words = want.split(' ')
        by { it == want }.ifEmpty { null }?.let { return pick(it, w.kind) }
        val sound = Names.sound(want)
        if (sound.length >= 2) by { Names.sound(it) == sound }.ifEmpty { null }?.let { return pick(it, w.kind) }
        by { n -> n.split(' ').let { x -> words.all { it in x } } }.ifEmpty { null }?.let { return pick(it, w.kind) }
        val sounds = sound.split(' ')
        by { n -> Names.sound(n).split(' ').let { x -> sounds.all { it.length >= 2 && it in x } } }.ifEmpty { null }?.let { return pick(it, w.kind) }
        for (f in family) if (want in f) by { it in f || it.split(' ').any { x -> x in f } }.ifEmpty { null }?.let { l -> return pick(l, w.kind) }
        // misheard: "Kartik" for "Karthick", "Sureh" for "Suresh"
        if (sound.length >= 4) {
            val near = each.map { it to minOf(Names.off(sound, Names.sound(plain(it.name))), Names.sound(plain(it.name)).split(' ').filter { x -> x.length >= 3 }.minOfOrNull { x -> Names.off(sound, x) } ?: 9) }.filter { it.second <= if (sound.length >= 7) 2 else 1 }
            val best = near.minOfOrNull { it.second }
            if (best != null) return pick(near.filter { it.second == best }.map { it.first }, w.kind).let { if (it is Found.One) Found.Ask(listOf(it.who), sure = false) else it }
        }
        return Found.None
    }

    private fun pick(l: List<PhoneNumber>, kind: String): Found {
        val people = l.groupBy { plain(it.name) }
        if (people.size > MOST) return Found.Many(people.size)
        if (people.size > 1) return Found.Ask(people.values.map { p -> best(p, kind) ?: p.first() })
        return best(l, kind)?.let { Found.One(it) } ?: Found.Ask(l.take(MOST))
    }
    /** The one number to use, or null when it has to be asked. */
    private fun best(l: List<PhoneNumber>, kind: String): PhoneNumber? = l.singleOrNull() ?: l.filter { it.kind == kind && kind.isNotEmpty() }.singleOrNull() ?: l.filter { it.main }.singleOrNull()
    private const val MOST = 4

    private val yes = r("^(?:yes|yeah|yep|ya|yup|ok|okay|sure|correct|right|ஆமா|ஆமாம்|ஆம்|சரி|ஓகே|aama|ama|seri)$E.{0,20}$")
    private val no = r("^(?:no|nope|nah|cancel|stop|leave it|never ?mind|none|nobody|வேண்டாம்|இல்லை|இல்ல|விடு|venam|illa)$E.{0,20}$")
    private val places = listOf("first|1st|one|1|முதல்|முதலாவது|ஒன்று", "second|2nd|two|2|இரண்டாவது|ரெண்டாவது", "third|3rd|three|3|மூன்றாவது", "fourth|4th|four|4|நான்காவது")

    sealed interface Answer { data class Who(val who: PhoneNumber) : Answer; data object No : Answer }

    /** What [text] means after "which one?". Null when it is about something else. */
    fun answer(text: String, p: Pending): Answer? {
        val t = text.trim().trimEnd('.', '!', '?').trim()
        if (no.matches(t)) return Answer.No
        if (p.among.size == 1) return if (yes.matches(t)) Answer.Who(p.among[0]) else null
        if (t.split(' ').size > 5) return null
        places.forEachIndexed { i, x -> if (r("^(?:the )?(?:$x)(?: one| number)?$").matches(t)) return p.among.getOrNull(i)?.let { Answer.Who(it) } }
        val onePerson = p.among.map { plain(it.name) }.distinct().size == 1
        if (onePerson) {
            r("^(?:the |his |her |on )*($KIND)(?: (?:number|one|phone))?$").find(t)?.let { m -> val k = kindOf(m.groupValues[1]); return p.among.filter { it.kind == k }.singleOrNull()?.let { Answer.Who(it) } }
            val d = Digits.of(t).filter(Char::isDigit)
            if (d.length >= 2) p.among.filter { it.number.filter(Char::isDigit).endsWith(d) }.singleOrNull()?.let { return Answer.Who(it) }
            return null
        }
        return (find(Wish(wish(t)?.name ?: t.replace(r("^(?:the )"), ""), null, p.wish.kind, false), p.among) as? Found.One)?.let { Answer.Who(it.who) }
    }

    // ---------- what is said ----------
    fun ask(f: Found.Ask, tamil: Boolean): String {
        val l = f.among
        if (l.size == 1) return if (tamil) "${l[0].name} ஐச் சொல்கிறீர்களா?" else "Do you mean ${l[0].name}?"
        if (l.map { plain(it.name) }.distinct().size == 1) {
            val which = l.map { n -> val end = n.number.filter(Char::isDigit).takeLast(3).toList().joinToString(" "); if (tamil) "$end என முடியும் எண்" else (if (n.kind.isEmpty()) "the one" else n.kind) + " ending in $end" }
            return if (tamil) "${l[0].name} க்கு ${l.size} எண்கள் உள்ளன: ${which.joinToString(", ")}. எது?" else "${l[0].name} has ${l.size} numbers: ${which.dropLast(1).joinToString(", ")} or ${which.last()}. Which one?"
        }
        val names = l.map { it.name }
        return if (tamil) "யாரை: ${names.joinToString(", ")}?" else "Which one: ${names.dropLast(1).joinToString(", ")} or ${names.last()}?"
    }
    fun many(name: String, n: Int, tamil: Boolean) = if (tamil) "\u201c$name\u201d என்று $n பேர் இருக்கிறார்கள். முழுப் பெயரைச் சொல்லுங்கள்." else "There are $n contacts called \u201c$name\u201d. Say the full name."
    fun none(name: String, tamil: Boolean) = if (tamil) "உங்கள் contacts இல் \u201c$name\u201d கிடைக்கவில்லை." else "I can't find \u201c$name\u201d in your contacts."
    fun opened(name: String, number: String, tamil: Boolean): String {
        val who = name.ifEmpty { number.toList().joinToString("").let { if (it.length == 10) it.take(5) + " " + it.drop(5) else it } }
        return if (tamil) "$who: டயலரில் திறந்துவிட்டேன். அழைக்க, கால் பட்டனை அழுத்துங்கள்." else "$who is in the dialer. Press the call button to ring."
    }
    fun notAllowed(tamil: Boolean) = if (tamil) "Contacts அனுமதி இல்லாமல் பெயரை வைத்து எண்ணைக் கண்டுபிடிக்க முடியாது. மீண்டும் கேட்டு அனுமதி கொடுங்கள், அல்லது எண்ணைச் சொல்லுங்கள்." else "I can find a number by its name only if you allow your contacts. Ask me again to allow them, or say the number itself."
    fun why(tamil: Boolean) = if (tamil) "பெயரை வைத்து எண்ணைத் தேட contacts அனுமதி தேவை. அவை போனை விட்டு வெளியே போகாது." else "To find a number by its name, I need your contacts. They stay on this phone."
    fun behind(tamil: Boolean) = if (tamil) "துணை திரையில் இருக்கும்போது மட்டுமே என்னால் டயலரைத் திறக்க முடியும்." else "I can open the dialer only while Thunai is on the screen."
    fun refused(tamil: Boolean) = if (tamil) "Android டயலரைத் திறக்கவில்லை." else "Android didn't let me open the dialer."
}
