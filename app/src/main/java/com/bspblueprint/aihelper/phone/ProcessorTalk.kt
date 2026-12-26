package com.bspblueprint.aihelper.phone

import java.util.Locale

/** What the short test of the processor gave: [one] and [all] are sums a second, [clocks] the real clock of each core in MHz while all of them worked, 0 for one that Android didn't lend. */
data class CpuTest(/** One core of each kind, in the order of [Processor.kinds]. */ val one: List<Double>, val all: Double, val clocks: List<Int>, val saver: Boolean = false, /** How many cores Android lent: behind another app it can be fewer. */ val lent: Int = clocks.size)

/**
 * Questions about the processor of this phone: its name, its cores, their speed now, and a short test. No model is asked, because it makes such facts up.
 * A question is taken only when every word of it is known here. So one about another phone, a board or processors in general never gets this phone's facts.
 */
object ProcessorTalk {
    enum class Ask { Chip, Cores, Fast, Slow, Clock, Test }

    private fun words(s: String) = s.split(Regex("\\s+")).toSet()
    private val processor = words("processor processors cpu cpus chip chipset soc proccessor procesor prosessor prossesor processer")
    private val bareChip = words("chip chips")
    /** Speech to text writes these for "processor". They count only next to a word for this phone. */
    private val nearProcessor = words("process professor")
    private val core = words("core cores")
    /** And these for "CPU" and "speed". "Test the CPE speed." They count only together. */
    private val nearCpu = words("cpe cbu cb cp"); private val nearSpeed = words("seed")
    /** And these for "cores": of 18 computer voices of asking "How many cores?" it heard 9 as "calls", 3 as "cause" and 2 as "cars". They count only where the talk is about the processor. */
    private val nearCore = words("course courses coarse corps corp calls call codes scores chorus cars cause causes cost costs")
    private val nearCoreFits = Regex("\\b(?:how many|which|used|performance|efficient|efficiency)\\b")
    /** "This mobile" was heard as "this movie". */
    private val nearPhone = words("movie")
    private val speed = words("speed speeds frequency frequencies clock clocks ghz mhz gigahertz megahertz")
    private val test = words("test tests testing benchmark measure")
    private val present = words("now current currently moment live")
    private val hard = words("performance performant big prime fast faster fastest power powerful gold")
    private val easy = words("efficient efficiency efficiently little small slow slower slowest silver")
    private val phone = words("phone mobile device handset smartphone cellphone cell")
    private val filler = words(
        "what whats what's which how many much is are was the of in on at to for with inside a an and or also so then ok okay hey hi please thunai this that my mine our its it it's i we you can could does do did has have having using use used uses run runs running " +
            "there here tell me show give say know want need see find check get let about detail details information info specification specifications specs spec name names type types kind kinds model number total all other different any each every one ones both " +
            "right just be exactly them they these those list company brand maker made highest maximum max top peak up installed present available s da pa same into from thing things but asked read again once more",
    )
    private val vocabulary = processor + core + speed + test + present + hard + easy + phone + filler

    // Tamil puts its endings on the word, so these are beginnings
    private val processorTa = "ப்ராசஸ ப்ராசச ப்ராஸஸ பிராசஸ பிராசச பிராஸஸ புராசஸ புராசச ப்ரோசஸ ப்ரோசச புரோசஸ புரோசச புரோஸஸ சிப்செட் சிப் சிபியு சிபியூ".split(' ')
    /** Also the Tamil word for an app. */
    private const val PROCESSOR_OR_APP = "செயலி"
    private val coreTa = listOf("கோர்", "கோரு", "கோரி")
    private val speedTa = listOf("வேக", "ஸ்பீட", "அதிர்வெண்")
    private val testTa = listOf("சோதி", "சோதனை", "பரிசோதி", "டெஸ்ட")
    private val presentTa = listOf("இப்போ", "இப்ப", "தற்போ", "கரெண்ட்", "கரண்ட்")
    private val hardTa = listOf("பெர்ஃபா", "பெர்பா", "பர்ஃபா", "பர்பா", "வேகமான", "பெரிய")
    private val easyTa = listOf("எஃபிஷி", "எபிஷி", "எஃபிசி", "சிறிய", "சிக்கன", "மெதுவான")
    private val phoneTa = listOf("போன", "ஃபோன", "மொபைல", "கைபேசி", "அலைபேசி", "கைப்பேசி")
    private val fillerTa = ("இந்த இது இதில் இதுல இதோட இதன் என் என்னோட என்னுடைய என்ன எந்த எது எத்தனை எவ்வளவு எவ்ளோ இருக்கு இருக்கிறது இருக்கின்றன இருக்குது இருக்கும் உள்ள உள்ளது உள்ளன பயன்படுத்து பயன்படுத்தி யூஸ் ஆகுது ஆகியிருக்கு ஆயிருக்கு ஓடுது ஓடுகிறது வகை வகையான மாதிரி " +
        "பெயர் பேரு பேர் விவரம் விவரங்கள் விபரம் டீடெயில்ஸ் பற்றி பத்தி சொல்லு சொல்லுங்கள் சொல்லுங்க சொல் காட்டு காட்டுங்கள் எனக்கு கொஞ்சம் ல ஓட இல் பண்ணு பண்ணுங்க பண்ணுங்கள் செய் செய்யுங்கள் செய்யவும் பார் பாரு பாருங்க பார்த்து மற்றும் அதிகபட்ச அதிகபட்சம் மொத்தம் ஆ யா தான் பயன்படுத்தப்படுகிறது பயன்படுத்தப்பட்டுள்ளது உடைய").split(' ').toSet()
    private val latinTamil = words("intha indha inda enna ethana ethanai evlo evvalavu evvalvu la le oda iruku irukku irukuthu irukkuthu sollu sollunga en ennoda ennudaiya ipo ippo ippa pannu pannunga paaru entha endha")

    private fun tokens(q: String) = Regex("[\\p{L}\\p{M}\\p{N}']+").findAll(q.lowercase().replace('’', '\'')).map { it.value.trim('\'').removeSuffix("'s") }.filter { it.isNotEmpty() }.toList()
    private fun isTamil(w: String) = w.any { it in '\u0B80'..'\u0BFF' }
    private fun List<String>.starts(w: String) = any { w.startsWith(it) }

    /** "What is a processor?" asks what the word means. */
    private val meaning = Regex("^(?:(?:please|tell me|can you tell me|hey|ok|okay|and|so)\\s+)*(?:what(?:'s| is| are)?|whats)\\s+(?:an?\\s+)?(?:(?:mobile|phone|efficiency|efficient|performance|big|little)\\s+)?(?:processors?|cpus?|chips?|chipsets?|socs?|cores?|clock speed|cpu speed)$")
    /** "Which mobile has …", "any phone with …", "a phone's processor": not this phone. */
    private val otherPhone = Regex("\\b(?:which|what|any|other|different|an?|every|each|all) (?:phone|mobile|device|handset|smartphone|cellphone)\\b(?! (?:processor|cpu|chip|chipset|soc|core|cores|model)\\b)")
    /** How something works or is done, and not what this phone has. */
    private val howTo = Regex("\\bhow (?:do|does|did|to|is the \\w+ made|are the \\w+ made)\\b|\\bwhat (?:do|does|did)\\b(?! (?:this|my|the) (?:phone|mobile|device))")

    /** What [q] asks about this phone's processor, or nothing when it asks for something else. [earlier] is what was asked before in the same chat, [names] are the phone's own ("realme", "RMX1901", "Pixel 9a"). */
    fun asks(q: String, earlier: List<String> = emptyList(), names: List<String> = emptyList()): Set<Ask> = asks(q, earlier, names, 0)

    private fun asks(q: String, earlier: List<String>, names: List<String>, depth: Int): Set<Ask> {
        if (q.length > 170 || '\n' in q.trim()) return emptySet()
        val all = tokens(q)
        if (all.isEmpty() || all.size > 32) return emptySet()
        val mine = names.flatMap(::tokens).toSet()
        val plain = all.joinToString(" ")
        fun has(set: Set<String>, ta: List<String> = emptyList()) = all.any { it in set || ta.starts(it) }

        val named = all.any { it in mine }
        val onPhone = named || has(phone, phoneTa) || (has(processor) && Regex("\\bthis movie\\b").containsMatchIn(plain))
        val app = all.any { it.startsWith(PROCESSOR_OR_APP) && !it.startsWith("செயலிக") }
        val before = if (depth < 4) context(earlier, names, depth) else Before.Nothing
        val follows = before == Before.Mine
        var chip = has(processor, processorTa) || ((onPhone || follows) && has(nearProcessor))
        val nearly = has(nearCpu) && has(speed) || has(nearSpeed) && (has(processor) || has(nearCpu))
        chip = chip || nearly
        val kinds = has(hard, hardTa) && has(easy, easyTa)
        val cores = has(core, coreTa) || ((follows || chip || kinds) && has(nearCore) && nearCoreFits.containsMatchIn(plain))
        chip = chip || app && (cores || follows || has(speed, speedTa) || onPhone)
        fun known(w: String) = w in vocabulary || w in mine || w in latinTamil || ((onPhone || follows) && w in nearProcessor) || (onPhone && w in nearPhone) || (nearly && (w in nearCpu || w in nearSpeed)) || (cores && w in nearCore) || (isTamil(w) &&
            (w in fillerTa || processorTa.starts(w) || coreTa.starts(w) || speedTa.starts(w) || testTa.starts(w) || presentTa.starts(w) || hardTa.starts(w) || easyTa.starts(w) || phoneTa.starts(w) || (chip && w.startsWith(PROCESSOR_OR_APP))))
        if (!all.all(::known)) return emptySet()
        if (howTo.containsMatchIn(plain) || (otherPhone.containsMatchIn(plain) && !named && "this" !in all && "my" !in all)) return emptySet()

        val wantsTest = has(test, testTa); val wantsSpeed = nearly || has(speed, speedTa) && !hardTa.starts(all.firstOrNull { speedTa.starts(it) } ?: "") || Regex("\\bhow fast\\b").containsMatchIn(plain)
        // without a word for the processor it can only go on from the question before
        if (!chip && !cores && !(follows && (wantsTest || wantsSpeed || has(hard, hardTa) && has(easy, easyTa)))) return emptySet()
        if (!onPhone && !follows) {
            // the talk was about another one, or it is about processors in general
            if (before == Before.Other || meaning.matches(plain)) return emptySet()
            if (!chip && all.any { it == "fastest" }) return emptySet()
            // "what is this chip?" can be about one in the hand
            if (!cores && !has(speed, speedTa) && all.any { it in bareChip } && !has(processor - bareChip, processorTa)) return emptySet()
        }
        if (onPhone && meaning.matches(plain) && !Regex("\\b(?:this|my)\\b").containsMatchIn(plain) || (chip && !cores && "fastest" in all)) return emptySet()

        val fast = has(hard, hardTa); val slow = has(easy, easyTa)
        return buildSet {
            if (wantsTest) { add(Ask.Test); return@buildSet }
            // "which cores, and what is their speed?" wants both
            if (cores && (!wantsSpeed || fast || slow || Regex("\\b(?:how many|which|used|names?|types?)\\b").containsMatchIn(plain))) add(if (fast && !slow) Ask.Fast else if (slow && !fast) Ask.Slow else Ask.Cores)
            if (wantsSpeed) add(Ask.Clock)
            if (chip && !wantsSpeed && !cores || chip && cores && Regex("\\b(?:which|what|type|name|model) (?:is the |type of |kind of |of )*(?:processor|cpu|chip|chipset|soc)\\b").containsMatchIn(plain)) add(Ask.Chip)
            if (isEmpty()) add(if (cores || follows) Ask.Cores else Ask.Chip)
        }
    }

    /** Stands before a question that came with a photo: "what processor is this?" after it is about what the photo shows. */
    const val OF_A_PHOTO = "(chip on a photo) "

    private enum class Before { Mine, Other, Nothing }
    private val topic = Regex("\\b(?:processors?|cpus?|chips?|chipsets?|socs?|cores?|snapdragon|dimensity|helio|exynos|tensor|cortex|ryzen|intel|laptop|computer|board|i\\.?mx\\w*|raspberry)\\b|ப்ராச|பிராச|ப்ரோச|கோர்", RegexOption.IGNORE_CASE)
    /** What the last few questions that have to do with a processor were about. */
    private fun context(earlier: List<String>, names: List<String>, depth: Int): Before {
        for (i in earlier.indices.reversed().take(3)) {
            val e = earlier[i]
            if (asks(e, earlier.subList(0, i), names, depth + 1).isNotEmpty()) return Before.Mine
            if (topic.containsMatchIn(e)) return if (ownPhone.containsMatchIn(e)) Before.Mine else Before.Other
        }
        return Before.Nothing
    }

    /** Whether the model should get the processor's facts with [q], which asks more than the app can answer: "is my phone's processor good for games?" */
    fun concerns(q: String) = topic.containsMatchIn(q) && ownPhone.containsMatchIn(q)
    private val ownPhone = Regex("\\b(?:my|this) (?:\\w+ ){0,2}(?:phone|mobile|device|handset|smartphone)\\b|(?:இந்த|என்) (?:போன|ஃபோன|மொபைல)", RegexOption.IGNORE_CASE)

    // ---------- the answers ----------

    private fun ghz(khz: Long) = khz.toBigDecimal().movePointLeft(6).setScale(2, java.math.RoundingMode.HALF_EVEN).toPlainString().trimEnd('0').trimEnd('.') + " GHz"
    private fun s(n: Int) = if (n == 1) "core" else "cores"
    private fun and(l: List<String>) = if (l.size < 2) l.joinToString("") else l.dropLast(1).joinToString(", ") + " and " + l.last()

    private fun chipName(p: Processor) = p.chip.name?.let { n -> n + (p.chip.code?.let { " ($it)" } ?: "") }
    private fun kindName(p: Processor, k: CoreKind) = if (p.known) (if (k.small == true) "efficiency" else "performance") else if (k in p.slow) "slower" else "faster"
    /** "2 performance cores", and with more than one kind of these "1 performance core (Cortex-X4)". */
    private fun kind(p: Processor, k: CoreKind, name: Boolean = false) =
        (if (p.kinds.size < 2) "${k.count} ${s(k.count)}" else "${k.count} ${kindName(p, k)} ${s(k.count)}") + if (name && k.design != null) " (${k.design})" else ""
    private fun upTo(k: CoreKind) = k.top?.let { " up to ${ghz(it)}" } ?: ""

    private fun cores(p: Processor, name: Boolean): String = when {
        p.kinds.size > 1 -> "${p.count} cores: ${and(p.kinds.map { kind(p, it, name) + upTo(it) })}"
        else -> "${p.count} ${s(p.count)}" + p.kinds.first().let { k -> (if (name && k.design != null) " (${k.design})" else "") + (if (p.count > 1 && k.top != null) ", all of the same kind," else "") + upTo(k) }
    }

    /** The facts in one line. They also go to the model with a question that it has to answer itself. */
    fun fact(p: Processor): String = "This phone's processor is ${chipName(p) ?: p.chip.code?.let { "a chip with the number $it" } ?: "a chip whose name the phone doesn't tell"}. It has ${cores(p, name = true)}."

    fun answer(asks: Set<Ask>, p: Processor, clocks: List<Long?>, tamil: Boolean): String =
        if (tamil) answerInTamil(asks, p, clocks) else asks.sorted().map { say(it, p, clocks) }.joinToString(" ")

    private fun say(a: Ask, p: Processor, clocks: List<Long?>): String = when (a) {
        Ask.Chip -> when {
            p.chip.name != null -> "This phone's processor is a ${chipName(p)}. It has ${cores(p, name = false)}."
            p.chip.code != null -> "This phone tells only the number of its chip, ${p.chip.code}. I don't know the name it is sold under, so I won't guess. It has ${cores(p, name = false)}."
            else -> "This phone doesn't tell the name of its processor, so I won't guess. It has ${cores(p, name = false)}."
        }
        Ask.Cores -> "This phone's processor has ${cores(p, name = true)}." + if (p.known) " The performance cores do the heavy work, and the efficiency cores do the light work to save battery." else if (p.kinds.size > 1) "" else if (p.kinds.first().top == null) " It doesn't tell their speeds." else ""
        Ask.Fast -> if (p.kinds.size < 2) oneKind(p) else "This phone has ${total(p, p.fast)}. ${if (p.known) "They do the heavy work, like apps, games and my answers." else ""}".trim()
        Ask.Slow -> if (p.kinds.size < 2) oneKind(p) else "This phone has ${total(p, p.slow)}. ${if (p.known) "They do the light work, like music and messages, to save battery." else ""}".trim()
        Ask.Clock -> {
            val now = now(p, clocks)
            if (now.isEmpty()) "This phone doesn't tell the speed of its processor at the moment" + (p.kinds.first().top?.let { ", only its top speed, ${ghz(it)}" } ?: "") + ". Say \u201ctest the CPU speed\u201d, and I measure it myself."
            else "This phone's CPU speed, measured just now: ${and(now.map { (k, c) -> "${if (p.kinds.size > 1) "the ${kind(p, k)}" else "its ${kind(p, k)}"} at ${ghz(c)}${k.top?.let { " of ${ghz(it)}" } ?: ""}" })}. It changes many times a second, and goes up when the phone works hard."
        }
        Ask.Test -> ""
    }

    private fun oneKind(p: Processor) = "This phone's processor has ${cores(p, name = true)}. " + if (p.kinds.first().top == null && p.kinds.first().design == null) "It doesn't tell which are for performance and which for efficiency." else "There are no separate performance and efficiency cores."
    /** "4 performance cores: 1 up to 3.1 GHz (Cortex-X4) and 3 up to 2.6 GHz (Cortex-A720)" */
    private fun total(p: Processor, l: List<CoreKind>): String {
        val n = l.sumOf { it.count }
        return "$n ${kindName(p, l.first())} ${s(n)}" + if (l.size == 1) l[0].let { upTo(it) + (it.design?.let { d -> " ($d)" } ?: "") } else ": " + and(l.map { "${it.count}${upTo(it)}" + (it.design?.let { d -> " ($d)" } ?: "") })
    }

    /** The clock of each kind now: the fastest core counts, because one that sleeps shows its lowest speed. */
    private fun now(p: Processor, clocks: List<Long?>) = p.kinds.mapNotNull { k -> k.cores.mapNotNull { clocks.getOrNull(it) }.maxOrNull()?.let { k to it } }

    // ---------- the test ----------

    private fun sums(perSecond: Double, tamil: Boolean = false) = String.format(Locale.ENGLISH, if (perSecond < 9.95e9) "%.1f" else "%.0f", perSecond / 1e9) + if (tamil) " பில்லியன்" else " billion"
    /** The clock of each kind while all cores worked, in kHz. */
    private fun atWork(p: Processor, t: CpuTest) = p.kinds.mapNotNull { k -> k.cores.mapNotNull { c -> t.clocks.getOrNull(c)?.takeIf { it > 0 } }.takeIf { it.isNotEmpty() }?.let { k to (it.average() * 1000).toLong() } }

    fun result(p: Processor, t: CpuTest, tamil: Boolean): String {
        if (t.all <= 0) return if (tamil) "இந்த போனின் CPU சோதனை இப்போது நடக்கவில்லை. மீண்டும் கேளுங்கள்." else "This phone's CPU test didn't work just now. Please ask again."
        val ones = p.kinds.zip(t.one).filter { it.second > 0 }
        val work = atWork(p, t)
        // a few percent under the top are the measurement
        val held = work.filter { (k, c) -> k.top != null && c < k.top * 0.93 }
        val tops = work.isNotEmpty() && work.all { it.first.top != null }
        if (tamil) return "இந்த போனின் CPU சோதனை முடிந்தது. " +
            (ones.map { (k, n) -> "ஒரு ${if (p.kinds.size > 1) "${kindTa(p, k)} " else ""}core நொடிக்கு ${sums(n, true)} கணக்குகள்" } + "${if (t.lent < p.count) "Android தந்த" else "எல்லா"} ${t.lent} core-களும் சேர்ந்து ${sums(t.all, true)}").joinToString(", ") + ". " +
            (if (work.isEmpty()) "" else "முழு வேலையில் வேகம்: ${work.joinToString(", ") { (k, c) -> kindsTa(p, k) + " " + ghz(c) }}. ") +
            (if (!tops) "" else if (held.isEmpty()) "இது அதன் முழு வேகம்." else "இது முழு வேகத்தை விடக் குறைவு; சூடு அல்லது பேட்டரி காரணமாக Android குறைத்திருக்கலாம்.") + (if (t.saver) " Battery saver இயக்கத்தில் உள்ளது, அது வேகத்தைக் குறைக்கும்." else "")
        return "This phone's CPU test is done. " +
            and(ones.map { (k, n) -> "one ${if (p.kinds.size > 1) "${kindName(p, k)} " else ""}core${if (p.fast.size > 1 && k in p.fast && p.kinds.size > 1) k.top?.let { " of ${ghz(it)}" } ?: "" else ""} did ${sums(n)} sums a second" } + "${if (t.lent < p.count) "the ${t.lent} cores that Android lends me now" else "all ${p.count}"} together ${sums(t.all)}").replaceFirstChar { it.uppercase() } + ". " +
            (if (work.isEmpty()) "" else "With all cores at work, ${and(work.map { (k, c) -> "${if (p.kinds.size > 1) "the ${kind(p, k)}" else "they"} ran at ${ghz(c)}" + if (k in held.map { it.first }) " of ${ghz(k.top!!)}" else "" })}. ") +
            (if (!tops) "" else if (held.isEmpty()) "That is their full speed. " else "That is less than their top speed: Android may hold them back because of heat or to save battery. ") +
            (if (t.saver) "Battery saver is on, which slows the processor. " else "") + "This is my own small test, so don't compare it with scores of other apps."
    }

    // ---------- in Tamil ----------

    private fun kindTa(p: Processor, k: CoreKind) = if (p.known) (if (k.small == true) "efficiency" else "performance") else if (k in p.slow) "மெதுவான" else "வேகமான"
    private fun kindsTa(p: Processor, k: CoreKind) = if (p.kinds.size < 2) "${k.count} core" else "${k.count} ${kindTa(p, k)} core"
    private fun coresTa(p: Processor, of: List<CoreKind> = p.kinds) = of.joinToString(", ") { k -> kindsTa(p, k) + (k.top?.let { " ${ghz(it)} வரை" } ?: "") }

    private fun answerInTamil(asks: Set<Ask>, p: Processor, clocks: List<Long?>) = asks.sorted().joinToString(" ") { a ->
        when (a) {
            Ask.Chip -> (if (p.chip.name != null) "இந்த போனில் உள்ள processor: ${chipName(p)}." else "இந்த போன் அதன் processor பெயரைச் சொல்லவில்லை${p.chip.code?.let { ", $it என்ற எண்ணை மட்டும் சொல்கிறது" } ?: ""}. அதனால் ஊகிக்க மாட்டேன்.") + " இதில் ${p.count} core உள்ளன" + (if (p.kinds.size > 1) ": ${coresTa(p)}." else ".")
            Ask.Cores -> "இந்த போனின் processor-ல் ${p.count} core உள்ளன" + (if (p.kinds.size > 1) ": ${coresTa(p)}." else p.kinds.first().top?.let { ", ${ghz(it)} வரை." } ?: ".") + if (p.known) " Performance core கடினமான வேலைக்கு, efficiency core பேட்டரியை மிச்சப்படுத்த." else ""
            Ask.Fast, Ask.Slow -> if (p.kinds.size < 2) "இந்த போனின் processor-ல் ${p.count} core உள்ளன. Performance, efficiency என்று தனித்தனியாக இந்த போன் சொல்லவில்லை." else "இந்த போனில் ${coresTa(p, if (a == Ask.Fast) p.fast else p.slow)}."
            Ask.Clock -> now(p, clocks).let { now ->
                if (now.isEmpty()) "இந்த போன் அதன் இப்போதைய CPU வேகத்தைச் சொல்லவில்லை. \u201cCPU speed test பண்ணு\u201d என்று சொல்லுங்கள், நானே அளந்து சொல்கிறேன்."
                else "இந்த போனின் CPU வேகம், இப்போது அளந்தது: ${now.joinToString(", ") { (k, c) -> kindsTa(p, k) + " ${ghz(c)}" + (k.top?.let { ", அதிகபட்சம் ${ghz(it)}" } ?: "") }}. இது நொடிக்குப் பல முறை மாறும், போன் வேலை செய்யும்போது கூடும்."
            }
            Ask.Test -> ""
        }
    }
}
