package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.maths.Sums
import com.bspblueprint.aihelper.phone.PhoneNow
import com.bspblueprint.aihelper.phone.Times.B
import com.bspblueprint.aihelper.phone.Times.E
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * The sums of a day: a loan's monthly payment, a bill split among friends, a price with a discount or tax, units, and days between dates. Worked out here, never by a model.
 * A plain rule, free of Android, in English and Tamil. Percentages, totals and averages are in [Sums].
 */
object DailySums {
    /** What is known of a loan. [rate] is per year. */
    data class Loan(val amount: Double? = null, val rate: Double? = null, val months: Int? = null)
    sealed interface Step {
        /** [loan] is the loan that [text] is the answer for, so that it can be shown month by month. */
        data class Say(val text: String, val loan: Loan? = null) : Step
        data class Ask(val text: String, val loan: Loan, val tamil: Boolean) : Step
    }

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val W = "[\\p{L}\\p{M}]*"
    private const val N = "(-?[0-9]+(?:\\.[0-9]+)?)"
    private const val MONEY = "(?:rs\\.? ?|₹ ?|inr ?|rupees )?$N(?: ?(?:rs|rupees?|inr|ரூபாய்$W|ரூபா$W|ருபாய்$W|/-))?"
    private const val PERCENT = "(?:%|per ?cent(?:age)?|சதவீத$W|சதவிகித$W|பர்சன்ட்|பர்சென்ட்)"
    private const val START = "^(?:(?:hey|hi|ok|okay|please|kindly|thunai|can you|could you|tell me|calculate|compute|find(?: out)?|work out|what is|what's|whats|what are|what will be|how much is|how much|give me|and|the|value of|if i|i want to|help me|show me|convert|change|so)[ ,]+)*"
    private const val END = "(?: (?:please|now|rupees|rs|each|equally|da|pa|will it be|is it|எவ்வளவு|என்ன|எவ்ளோ|ஆகும்|வரும்|சொல்லு|சொல்லுங்க|ங்க))*$"

    private fun tamil(s: String) = s.any { it in '\u0B80'..'\u0BFF' }
    private fun num(s: String) = s.toDouble()
    private fun rupees(v: Double) = "₹" + Sums.show(v.roundToLong().toDouble(), indian = true)
    private fun paise(v: Double) = "₹" + Sums.show(v, indian = true).let { if (Regex("\\.\\d$").containsMatchIn(it)) it + "0" else it }

    /** The answer to [question], or null when it isn't one of these. [before] is a loan that was asked about last. */
    fun step(question: String, now: PhoneNow, before: Loan? = null): Step? {
        if (question.length > 160 || '\n' in question.trim()) return null
        val ta = tamil(question)
        val q = Digits.of(question.trim().trimEnd('.', '?', '!', '=', ' ').replace('\u2019', '\'')).lowercase().replace(Regex("\\s+"), " ")
        if (q.none { it.isDigit() } && !r("$B(?:how many|emi|christmas|new year|republic day|independence day|${feastNames}|sunday|monday|tuesday|wednesday|thursday|friday|saturday)").containsMatchIn(q)) return null
        loan(q, ta, before)?.let { return it }
        return (saving(q, ta) ?: split(q, ta) ?: price(q, ta) ?: units(q, ta) ?: dates(q, now, ta) ?: withLakhs(question, q))?.let { Step.Say(it) }
    }

    /** "5% of 2 lakh": [Sums] does it once the number is one. */
    private fun withLakhs(question: String, q: String): String? = if (r("$B(?:lakhs?|lacs?|crores?|thousand|hundred|million)$E|\\dk$E").containsMatchIn(question)) Sums.direct("$q rupees") ?: Sums.direct(q) else null

    // ---------- money that is put aside ----------
    private val sip = r("$B(?:sips?|systematic investment)$E|$B(?:invest|save|put|deposit|saving|investing)$E.{0,40}$B(?:every month|per month|monthly|each month|a month)$E")
    private val rd = r("$B(?:r\\.? ?d|recurring deposit)$E")
    private val fd = r("$B(?:f\\.? ?d|fixed deposit|term deposit|lump ?sum)$E")
    /**
     * What a SIP, a recurring deposit or a fixed deposit grows to. A model gets these far wrong. A SIP is counted as the mutual fund houses' own calculators do, with a twelfth of the yearly
     * return each month; deposits as Indian banks do, with interest that is added every three months.
     */
    private fun saving(q: String, ta: Boolean): String? {
        val monthly = sip.containsMatchIn(q); val recurring = rd.containsMatchIn(q); val fixed = fd.containsMatchIn(q)
        if (!monthly && !recurring && !fixed || r("$B(?:which|best|better|how do|how to|should|vs|versus|difference|stop|cancel|share|stock)$E").containsMatchIn(q)) return null
        var s = q
        val percent = rate.find(s)?.also { s = s.removeRange(it.range) }?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toDouble()
        val terms = term.findAll(s).toList(); s = term.replace(s, " ")
        val months = terms.sumOf { it.groupValues[1].toDouble() * if (it.groupValues[2].isNotEmpty()) 12 else 1 }.roundToLong().toInt()
        val money = number.findAll(s).map { it.value.toDouble() }.filter { it >= 100 }.toList().singleOrNull() ?: return null
        if (months !in 1..720) return null
        if (percent == null) { if (!monthly && !recurring) return null; val put = money * months
            return if (ta) "${months(months, true)} மாதம் ${rupees(money)}: மொத்தம் ${rupees(put)} சேர்ப்பீர்கள். வட்டி அல்லது வருமான சதவீதத்தைச் சொன்னால், அது எவ்வளவு ஆகும் என்று கணக்கிடுகிறேன்." else "${rupees(money)} a month for ${months(months, false)} is ${rupees(put)} that you put in. Tell me the yearly return in percent, and I will work out what it can grow to." }
        if (percent !in 0.1..60.0) return null
        val put: Double; val all: Double; val how: String
        if (fixed && !recurring && !monthly) { put = money; all = money * (1 + percent / 400).pow(months / 3.0); how = if (ta) "வட்டி மூன்று மாதத்துக்கு ஒருமுறை சேர்க்கப்படுகிறது என்று கணக்கிட்டேன். வங்கியின் கணக்கு சற்று மாறலாம்; வரி கழிக்கப்படவில்லை." else "That is with interest added every three months, as Indian banks do; the bank's own figure can differ a little, and tax isn't taken off." }
        else if (recurring) { put = money * months; all = (1..months).sumOf { money * (1 + percent / 400).pow(it / 3.0) }; how = if (ta) "வட்டி மூன்று மாதத்துக்கு ஒருமுறை சேர்க்கப்படுகிறது என்று கணக்கிட்டேன். வரி கழிக்கப்படவில்லை." else "That is with interest added every three months, as Indian banks do; the bank's own figure can differ a little, and tax isn't taken off." }
        else { put = money * months; val i = percent / 1200; all = money * ((1 + i).pow(months) - 1) / i * (1 + i); how = if (ta) "ஒவ்வொரு வருடமும் ${Sums.show(percent)}% கிடைத்தால் மட்டுமே; சந்தை அதற்கு உறுதி தராது." else "Only if it really earns ${Sums.show(percent)}% every year: a market doesn't promise that." }
        return if (ta) "சுமார் ${rupees(all)}. நீங்கள் போடுவது ${rupees(put)}, வளர்ச்சி ${rupees(all - put)}. $how" else "About ${rupees(all)} after ${months(months, false)}. You put in ${rupees(put)}, and ${rupees(all - put)} is growth. $how"
    }

    // ---------- a loan ----------
    private val emi = r("$B(?:e\\.? ?m\\.? ?i\\.?|இ\\.?எம்\\.?ஐ|ஈ\\.?எம்\\.?ஐ|monthly (?:loan )?(?:payment|instal?lment))$E")
    /** Then it is the interference that a board makes. */
    private val radio = r("$B(?:board|pcb|noise|shield$W|filter|k?hz|mhz|ghz|emc|radiat$W|conducted|interference|ferrite|signal|trace|layout|test|cable|usb|clock)$E")
    private val rate = r("$N ?$PERCENT|$B(?:rate|interest|வட்டி)(?: rate)?(?: of| is| at|:)? $N(?! ?(?:years?|yrs?|months?|lakh))|$N (?:interest|வட்டி)$E")
    private val term = r("$N ?(?:(years?|yrs?|வருஷ$W|வருட$W|வருச$W|ஆண்டு$W|varush$W)|(months?|மாத$W|maasam$W))$E")
    private val number = r("(?<![0-9.\\p{L}])[0-9]+(?:\\.[0-9]+)?(?![0-9.\\p{L}])")

    private fun loan(q: String, ta: Boolean, before: Loan?): Step? {
        if (before == null && (!emi.containsMatchIn(q) || radio.containsMatchIn(q))) return null
        if (before != null && q.length > 60) return null
        var s = q
        val percent = rate.find(s)?.also { s = s.removeRange(it.range) }?.groupValues?.drop(1)?.firstOrNull { it.isNotEmpty() }?.toDouble()
        val terms = term.findAll(s).toList()
        val months = if (terms.isEmpty()) null else terms.sumOf { it.groupValues[1].toDouble() * if (it.groupValues[2].isNotEmpty()) 12 else 1 }.roundToLong().toInt()
        s = term.replace(s, " ")
        val money = number.findAll(s).map { it.value.toDouble() }.filter { it >= 1000 }.maxOrNull()
        val alone = number.findAll(s).map { it.value.toDouble() }.singleOrNull()
        val l = if (before == null) Loan(money, percent, months) else {
            // "8.5" after "at what interest rate?"
            val left = before.copy(amount = before.amount ?: money, rate = before.rate ?: percent, months = before.months ?: months)
            if (left != before) left else if (alone == null || q.split(' ').size > 5) return null
            else if (before.amount == null) return null
            else if (before.rate == null) before.copy(rate = alone) else before.copy(months = (alone * 12).roundToLong().toInt())
        }
        // "what is EMI?" is for the model
        if (before == null && l == Loan()) return if (r("$B(?:calculate|work out|find|my|கணக்கு$W)$E").containsMatchIn(q) && !r("$B(?:how|formula|meaning|mean|explain|reduce)$E").containsMatchIn(q)) ask(l, ta) else null
        if (l.amount == null || l.rate == null || l.months == null) return ask(l, ta)
        if (l.rate !in 0.0..60.0 || l.months !in 1..600 || l.amount <= 0) return Step.Say(if (ta) "அந்த எண்கள் சரியாகத் தெரியவில்லை. கடன் தொகை, வருட வட்டி, எத்தனை வருடம் என்று மீண்டும் சொல்லுங்கள்." else "Those numbers don't look right to me. Tell me the loan amount, the interest a year, and for how many years.")
        val m = l.rate / 1200; val n = l.months
        val pay = if (m == 0.0) l.amount / n else l.amount * m * (1 + m).pow(n) / ((1 + m).pow(n) - 1)
        val all = pay * n; val time = months(n, ta); val percentText = Sums.show(l.rate) + "%"
        return Step.Say(
            if (ta) "மாதம் ${rupees(pay)}, $time. மொத்தம் ${rupees(all)} கட்டுவீர்கள், அதில் வட்டி ${rupees(all - l.amount)}. (${rupees(l.amount)}, வருட வட்டி $percentText.)"
            else "${rupees(pay)} a month for $time. That is for ${rupees(l.amount)} at $percentText a year: you pay ${rupees(all)} in all, and ${rupees(all - l.amount)} of it is interest. The bank's own figure can differ a little.",
            l,
        )
    }
    private fun ask(l: Loan, ta: Boolean) = Step.Ask(
        when { l.amount == null -> if (ta) "கடன் தொகை எவ்வளவு?" else "How much is the loan?"; l.rate == null -> if (ta) "வருட வட்டி எத்தனை சதவீதம்?" else "At what interest rate a year?"; else -> if (ta) "எத்தனை வருடத்துக்கு?" else "For how many years?" }, l, ta,
    )
    private fun months(n: Int, ta: Boolean): String {
        val y = n / 12; val m = n % 12
        val parts = if (ta) listOf(y to "வருடம்", m to "மாதம்") else listOf(y to if (y == 1) "year" else "years", m to if (m == 1) "month" else "months")
        return parts.filter { it.first > 0 }.joinToString(if (ta) " " else " and ") { "${it.first} ${it.second}" }
    }

    // ---------- a bill ----------
    private const val PEOPLE = "(?:people|persons?|friends|members|heads|guys|ways|parts|of us|kids|பேருக்கு|பேர்$W|பேரு$W|நபர்$W|peruku|perukku|per)"
    private val splits = listOf(
        r("$START(?:split|divide|share)(?: (?:the|a|my|our|this))?(?: (?:bill|cost|amount|total|rent|money))?(?: of| for)? $MONEY(?: bill)? (?:between|among|amongst|by|for|to|with|across|into|in) $N(?: $PEOPLE)?(?: (?:with|and|plus|including)(?: a)? $N ?$PERCENT (?:tip|service charge|tax|gst))?$END"),
        r("$START$MONEY (?:split|divided|shared)(?: equally)? (?:between|among|amongst|by|for|across|into|in) $N(?: $PEOPLE)?$END"),
        r("^$MONEY ?(?:ஐ|யை)? ?$N ?$PEOPLE ?(?:ஆ|ஆக|க்கு)? ?(?:பிரி$W|சமமா$W பிரி$W|பங்கு$W|split $W|share $W|divide $W|ஸ்பிளிட் $W)(?: $W){0,4}$"),
    )
    /** "We are 4 friends, bill is 1880, how much each": the same said as a story. */
    private val story = listOf(
        r("^(?:hey |ok |so )?(?:we (?:are|were) |there (?:are|were) |for |among )?$N $PEOPLE[,.;]?(?: (?:and|had|have|ate|got|went to|lunch|dinner|a))* ?(?:the |our |total |hotel |restaurant |food |dinner |lunch |breakfast |party |trip |a |today's )*(?:bill|total|cost|amount|rent|it)(?: (?:amount|is|was|came to|comes to|of|for|total|:))* $MONEY[,.;]?(?: (?:so|then|and))*(?: (?:how much|what)(?: (?:does|do|should|is|for|will))*(?: (?:each|every|per)(?: (?:one|person|head|of us|friend|share))*| share)(?: (?:pay|give|owe|to pay|share|has to pay|have to pay))*)$") to true,
        r("^(?:the |our |my |total |hotel |restaurant |food |dinner |lunch |breakfast |party |trip |a |today's )*(?:bill|total|cost|amount|rent)(?: (?:amount|is|was|came to|comes to|of|for|:))* $MONEY[,.;]?(?: (?:and|for|we are|we were|there are))* $N $PEOPLE[,.;]?(?: (?:so|then|and))*(?: (?:how much|what)(?: (?:does|do|should|is|for|will))*(?: (?:each|every|per)(?: (?:one|person|head|of us|friend|share))*| share)(?: (?:pay|give|owe|to pay|share|has to pay|have to pay))*)$") to false,
    )
    private fun split(said: String, ta: Boolean): String? {
        val q = story.firstNotNullOfOrNull { (p, peopleFirst) -> p.find(said)?.let { m -> val (a, b) = m.destructured; if (peopleFirst) "split the bill of rs $b between $a people" else "split the bill of rs $a between $b people" } } ?: said
        val m = splits.firstNotNullOfOrNull { it.find(q) } ?: return null
        val sum = num(m.groupValues[1]); val n = num(m.groupValues[2]); val tip = m.groupValues.getOrNull(3)?.toDoubleOrNull() ?: 0.0
        if (n < 1 || n != Math.floor(n)) return null
        val all = sum * (1 + tip / 100)
        val money = r("₹|$B(?:rs|rupees?|inr|bill|rent|tip|cost|ரூபாய்|ரூபா|$PEOPLE)").containsMatchIn(q)
        fun show(v: Double) = if (money) paise(v) else Sums.show(v)
        val each = show(all / n); val exact = abs(Math.round(all / n * 100) / 100.0 * n - all) < 1e-6
        val with = if (tip > 0) (if (ta) " ${Sums.show(tip)}% சேர்த்து மொத்தம் ${show(all)}." else " With ${Sums.show(tip)}% on top the bill is ${show(all)}.") else ""
        return if (ta) "ஒருவருக்கு ${if (exact) "" else "சுமார் "}$each.$with" else "${if (exact) "" else "About "}$each each.$with"
    }

    // ---------- a price ----------
    private val off = listOf(
        r("$START$N ?$PERCENT (?:off|discount|less)(?: (?:on|of|from|for))? $MONEY$END") to false, r("$START$MONEY (?:with|after|at|minus|less|-)(?: a)? $N ?$PERCENT(?: (?:off|discount|less))?$END") to true,
        r("$START$MONEY(?: ?(?:க்கு|ல|இல்|ல்))? $N ?$PERCENT (?:தள்ளுபடி|discount|டிஸ்கவுண்ட்|கழித்து|கழிச்சு)(?: $W){0,4}$") to true,
    )
    private const val TAX = "(?:gst|vat|tax|tip|service charge|ஜி\\.?எஸ்\\.?டி|வரி)"
    private val plus = listOf(
        r("$START(?:add )?$N ?$PERCENT(?: $TAX)? to $MONEY$END") to false, r("$START$N ?$PERCENT $TAX (?:on|of|for) $MONEY$END") to false, r("$START$TAX(?: (?:of|at|is))? $N ?$PERCENT (?:on|of|for) $MONEY$END") to false,
        r("$START$MONEY (?:plus|with|and|\\+)(?: a)? $N ?$PERCENT(?: $TAX)?$END") to true, r("$START$MONEY(?: ?(?:க்கு|ல|இல்|ல்))? $N ?$PERCENT $TAX(?: $W){0,4}$") to true,
    )
    private val part = r("$START$MONEY ?(?:ல்|ல|இல்|ஓட|உடைய|யில்|வில்|க்கு)? $N ?$PERCENT(?: $W){0,3}$")
    private fun price(q: String, ta: Boolean): String? {
        fun find(l: List<Pair<Regex, Boolean>>) = l.firstNotNullOfOrNull { (p, sumFirst) -> p.find(q)?.let { m -> if (sumFirst) num(m.groupValues[1]) to num(m.groupValues[2]) else num(m.groupValues[2]) to num(m.groupValues[1]) } }
        val money = r("₹|$B(?:rs|rupees?|inr|gst|discount|off|ரூபா|தள்ளுபடி)").containsMatchIn(q)
        fun show(v: Double) = if (money) paise(v) else Sums.show(v)
        find(off)?.let { (sum, p) -> val cut = sum * p / 100; return if (ta) "${show(sum - cut)}. ${Sums.show(p)}% என்பது ${show(cut)}." else "${show(sum - cut)}. ${Sums.show(p)}% of ${show(sum)} is ${show(cut)}." }
        find(plus)?.let { (sum, p) -> val more = sum * p / 100; return if (ta) "${show(sum + more)}. ${Sums.show(p)}% என்பது ${show(more)}." else "${show(sum + more)} in all. ${Sums.show(p)}% of ${show(sum)} is ${show(more)}." }
        if (ta) part.find(q)?.let { m -> val v = num(m.groupValues[1]) * num(m.groupValues[2]) / 100; return "${show(v)}. ${show(num(m.groupValues[1]))} இல் ${Sums.show(num(m.groupValues[2]))}%." }
        return null
    }

    // ---------- units ----------
    private class U(val kind: Char, val size: Double, val one: String, val many: String, val said: String)
    /** What people call them. A sovereign of gold is 8 grams, a ground 2,400 square feet, a cent the hundredth part of an acre. */
    private val units = listOf(
        U('l', 0.001, "millimetre", "millimetres", "mm|millimet[er]{2}s?|மில்லி ?மீட்டர்$W"), U('l', 0.01, "centimetre", "centimetres", "cms?|centimet[er]{2}s?|சென்டி ?மீட்டர்$W|செ\\.?மீ"), U('l', 1.0, "metre", "metres", "m|mtrs?|met[er]{2}s?|மீட்டர்$W"),
        U('l', 1000.0, "kilometre", "kilometres", "kms?|kilomet[er]{2}s?|கிலோ ?மீட்டர்$W|கி\\.?மீ"), U('l', 0.0254, "inch", "inches", "inch(?:es)?|\"|இன்ச்|அங்குல$W"), U('l', 0.3048, "foot", "feet", "ft|feet|foot|foots|feets|'|அடி"), U('l', 0.9144, "yard", "yards", "yards?|yds?|கஜ$W"), U('l', 1609.344, "mile", "miles", "miles?|மைல்$W"),
        U('w', 0.001, "milligram", "milligrams", "mg|milligrams?"), U('w', 1.0, "gram", "grams", "g|gms?|grams?|gramme?s?|கிராம்$W"), U('w', 1000.0, "kilogram", "kilograms", "kgs?|kilos?|kilograms?|கிலோ$W"), U('w', 100_000.0, "quintal", "quintals", "quintals?|குவிண்டால்"), U('w', 1_000_000.0, "tonne", "tonnes", "tonnes?|tons?|டன்"),
        U('w', 453.59237, "pound", "pounds", "lbs?|pounds?|பவுண்ட்$W"), U('w', 28.349523125, "ounce", "ounces", "oz|ounces?"), U('w', 8.0, "sovereign", "sovereigns", "sovereigns?|pavans?|savarans?|பவுன்$W|சவரன்$W"), U('w', 11.6638038, "tola", "tolas", "tolas?"),
        U('a', 1.0, "square metre", "square metres", "sq\\.? ?m|sqm|square met[er]{2}s?|சதுர மீட்டர்$W"), U('a', 0.09290304, "square foot", "square feet", "sq\\.? ?ft|sqft|square feets?|square foot|சதுர ?அடி$W"), U('a', 4046.8564224, "acre", "acres", "acres?|ஏக்கர்$W"), U('a', 10_000.0, "hectare", "hectares", "hectares?|ஹெக்டேர்"),
        U('a', 40.468564224, "cent", "cents", "cents?|சென்ட்|செண்ட்"), U('a', 222.967296, "ground", "grounds", "grounds?|கிரவுண்ட்"), U('a', 0.83612736, "square yard", "square yards", "sq\\.? ?yards?|square yards?"),
        U('v', 0.001, "millilitre", "millilitres", "ml|millilit[er]{2}s?|மில்லி"), U('v', 1.0, "litre", "litres", "l|ltrs?|lit[er]{2}s?|லிட்டர்$W"), U('v', 3.785411784, "US gallon", "US gallons", "(?:us )?gallons?"),
        U('s', 1.0, "km/h", "km/h", "km/h|kmph|kmh|kph|kilomet[er]{2}s per hour"), U('s', 1.609344, "mph", "mph", "mph|miles per hour"), U('s', 3.6, "m/s", "m/s", "m/s|met[er]{2}s per second"),
        U('t', 0.001, "millisecond", "milliseconds", "ms|milliseconds?"), U('t', 1.0, "second", "seconds", "s|secs?|seconds?|வினாடி$W"), U('t', 60.0, "minute", "minutes", "mins?|minutes?|நிமிட$W|நிமிஷ$W"), U('t', 3600.0, "hour", "hours", "hrs?|hours?|மணி ?நேர$W"), U('t', 86400.0, "day", "days", "days?|நாள்$W|நாட்கள்"), U('t', 604800.0, "week", "weeks", "weeks?|வார$W"),
        U('p', 1.0, "bar", "bar", "bars?"), U('p', 0.0689475729, "psi", "psi", "psi"), U('p', 0.01, "kPa", "kPa", "kpa"),
        U('c', 0.0, "°C", "°C", "°? ?c|degrees? c|celsius|degrees? celsius|centigrade|degrees? centigrade"), U('c', 1.0, "°F", "°F", "°? ?f|degrees? f|fahrenheit|degrees? fahrenheit"),
    )
    private val unit = units.flatMap { it.said.split('|') }.sortedByDescending { it.length }.joinToString("|", "(", ")")
    private fun unitOf(s: String) = units.firstOrNull { r("(?:${it.said})").matches(s) }
    // "5 feet 8 inches", with the second part only when it is there
    private const val STOP = "(?![\\p{L}\\p{M}0-9])"
    private val into = listOf(
        r("$START$N ?$unit$STOP(?:(?: and)? ?$N ?$unit$STOP)? ?(?:to|in|into|in to|as|equals?(?: to)?|is|=|are)(?: how (?:many|much))? $unit$STOP$END"),
        r("$START$N ?$unit$STOP(?:(?: and)? ?$N ?$unit$STOP)? (?:எத்தனை|எவ்வளவு|எவ்ளோ|ethana|evlo|how many) $unit$STOP(?: $W){0,3}$"),
    )
    private val howMany = r("${START}how many $unit$STOP (?:are |is |make |makes )?(?:there )?(?:in |for )?(?:a |an |one )?(?:$N )?$unit$STOP(?:(?: and)? ?$N ?$unit$STOP)?$END")

    private fun units(q: String, ta: Boolean): String? {
        howMany.find(q)?.let { m -> val g = m.groupValues; return convert(g[2].ifEmpty { "1" }, g[3], g[4], g[5], g[1], ta) }
        for (p in into) p.find(q)?.let { m -> val g = m.groupValues; return convert(g[1], g[2], g[3], g[4], g[5], ta) }
        return null
    }
    private fun convert(n: String, from: String, n2: String, from2: String, to: String, ta: Boolean): String? {
        val a = unitOf(from) ?: return null; val t = unitOf(to) ?: return null; val a2 = if (n2.isEmpty()) null else unitOf(from2) ?: return null
        if (a.kind != t.kind || a === t || a2 != null && a2.kind != a.kind) return null
        val given = num(n)
        val v = if (a.kind == 'c') (if (a.size == 0.0) given * 9 / 5 + 32 else (given - 32) * 5 / 9) else (given * a.size + (a2?.let { num(n2) * it.size } ?: 0.0)) / t.size
        fun name(u: U, x: Double) = if (x == 1.0) u.one else u.many
        // small results keep enough of their digits
        val shown = if (abs(v) >= 100 || v == 0.0) Sums.show(v) else java.math.BigDecimal(v).round(java.math.MathContext(5)).stripTrailingZeros().toPlainString()
        val exact = abs(shown.replace(",", "").toDouble() - v) <= 1e-9 * maxOf(1.0, abs(v))
        // 5 feet and 8.03 inches, when a height is asked for in feet
        val height = if (t.one == "foot" && v in 1.0..100.0 && !exact) Math.round(v * 12).let { i -> " (${i / 12} feet ${i % 12} inches)" } else ""
        fun space(u: U) = if (u.kind == 'c') "" else " "
        val left = "${Sums.show(given)}${space(a)}${name(a, given)}" + (a2?.let { " ${Sums.show(num(n2))} ${name(it, num(n2))}" } ?: "")
        val right = "$shown${space(t)}${name(t, v)}$height"
        val note = if (a.one == "sovereign" || t.one == "sovereign") (if (ta) " ஒரு சவரன் 8 கிராம்." else " One sovereign is 8 grams.") else if (a.one == "ground" || t.one == "ground") (if (ta) " ஒரு கிரவுண்ட் 2,400 சதுர அடி." else " One ground is 2,400 square feet.") else ""
        return if (ta) "$left = ${if (exact) "" else "சுமார் "}$right.$note" else "$left is ${if (exact) "" else "about "}$right.$note"
    }

    // ---------- dates ----------
    private val months = listOf("january|jan|ஜனவரி", "february|feb|பிப்ரவரி", "march|mar|மார்ச்", "april|apr|ஏப்ரல்", "may|மே", "june|jun|ஜூன்", "july|jul|ஜூலை", "august|aug|ஆகஸ்ட்", "september|sept|sep|செப்டம்பர்", "october|oct|அக்டோபர்", "november|nov|நவம்பர்", "december|dec|டிசம்பர்")
    private val month = months.joinToString("|", "(?:", ")")
    private val week = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
    private val feasts = mapOf("christmas" to (25 to 12), "xmas" to (25 to 12), "new year's eve" to (31 to 12), "new year" to (1 to 1), "new year's day" to (1 to 1), "new years" to (1 to 1), "republic day" to (26 to 1), "independence day" to (15 to 8), "gandhi jayanti" to (2 to 10), "gandhi jayanthi" to (2 to 10), "may day" to (1 to 5), "labour day" to (1 to 5))
    /** Days that move from year to year, by the Tamil Nadu government's list of holidays. For a year that isn't here, nothing is said. */
    private val moving = mapOf(
        "(?:thai )?pongal|பொங்கல்?" to listOf(LocalDate.of(2027, 1, 15)), "thai ?p(?:oo|u)sam|தைப்பூசம்" to listOf(LocalDate.of(2027, 1, 22)), "ramzan|ramadan eid|eid(?:[ -]ul[ -]fitr)?|ரம்ஜான்" to listOf(LocalDate.of(2027, 3, 10)), "good friday" to listOf(LocalDate.of(2027, 3, 26)), "easter(?: sunday)?" to listOf(LocalDate.of(2027, 3, 28)),
        "ugadi|telugu new year" to listOf(LocalDate.of(2027, 4, 7)), "tamil new year|puthandu|தமிழ் புத்தாண்டு" to listOf(LocalDate.of(2027, 4, 14)), "bakrid|bakri eid|eid[ -]ul[ -]adha|பக்ரீத்" to listOf(LocalDate.of(2027, 5, 17)), "krishna jayanth?i|janmashtami|gokulashtami|கிருஷ்ண ஜெயந்தி" to listOf(LocalDate.of(2027, 8, 25)),
        "vinayag?k?a?r? ?cha?th?urth?i|ganesh cha?th?urth?i|விநாயகர் சதுர்த்தி" to listOf(LocalDate.of(2027, 9, 4)), "ay(?:u|oo)[dt]ha p(?:oo|u)jai?|saraswathi p(?:oo|u)jai?|ஆயுத பூஜை|சரஸ்வதி பூஜை" to listOf(LocalDate.of(2027, 10, 8)), "vijaya ?dh?asami|dussehra|dasara|விஜயதசமி" to listOf(LocalDate.of(2027, 10, 9)), "diwali|deepavali|deepawali|தீபாவளி" to listOf(LocalDate.of(2027, 10, 28)),
    )
    internal val feastNames = moving.keys.joinToString("|") + "|gandhi jayanth?i|may day|labou?r day|பொங்கல"
    private const val TH = "(?:st|nd|rd|th|ஆம் தேதி|ம் தேதி|-ம் தேதி|ஆம்)?"
    private val date = "((?:the )?[0-9]{1,2}$TH(?: of)? $month$W(?:,? [0-9]{4})?|$month$W (?:the )?[0-9]{1,2}$TH(?:,? [0-9]{4})?|[0-9]{4}-[0-9]{1,2}-[0-9]{1,2}|[0-9]{1,2}[/.-][0-9]{1,2}[/.-](?:[0-9]{4}|[0-9]{2})|(?:the )?day after tomorrow|today|now|tomorrow|yesterday|(?:(?:this|next|coming|last) )?(?:${week.joinToString("|")})|(?:next )?(?:${feasts.keys.sortedByDescending { it.length }.joinToString("|")}|${moving.keys.joinToString("|")})(?: (?:festival|day))?(?: [0-9]{4})?|இன்று|இன்னைக்கு|நாளை)"
    private const val LEFT = "(?: (?:are|is|do we have|do i have|more|left|remaining|there|to go|will be))*"
    private val until = listOf(
        r("${START}(?:how many (days|weeks)$LEFT|how (?:long)$LEFT|(?:number of |no of )?(days|weeks)$LEFT) (?:until|till|untill|to|before|for|by) $date(?: (?:from (?:now|today)|left|remaining|more|starts?|comes?))*$END"),
        r("^(?:இன்னும் |அடுத்த )?$date ?(?:க்கு|ுக்கு|வரை|-க்கு|தேதிக்கு)? ?(?:இன்னும் )?(?:எத்தனை|எவ்வளவு) (நாள்$W|நாட்கள்|வார$W)(?: $W){0,3}$"),
    )
    private val since = r("${START}(?:how many (days|weeks|months|years)$LEFT(?: have| has)?(?: passed| gone| been)?|how long(?: has it been| is it)?|(days|weeks)(?: passed)?) (?:since|from|after) $date(?: (?:till|until|to|up to) (?:today|now|date))?$END")
    private val between = r("${START}(?:how many (days|weeks|months)$LEFT|(?:number of |no of )?(days|weeks|months)|(?:the )?(?:difference|gap|time)(?: in days)?)(?: (?:in|are there))? (?:between|from) $date (?:and|to|till|until|through) $date$END")
    private val moved = listOf(
        r("${START}(?:(?:what|which) (?:date|day)(?: of the week)?(?: is| will| was| would| it| be| come| comes| falls?)*|date|day)(?: of)? $N (days?|weeks?|months?|years?) (from|after|before|later|ago|back)(?: than)?(?: $date)?$END"),
        r("${START}$N (days?|weeks?|months?|years?) (from|after|before|ago|back) $date(?: (?:is|will be|falls? on|comes? on))?(?: (?:what|which) (?:date|day))?$END"),
        r("${START}(?:(?:what|which) (?:date|day)(?: is| will| was| it| be| comes?)*|date|day) (from|after|before) $N (days?|weeks?|months?|years?)(?: (?:from|of) $date)?$END"),
    )
    private val whichDay = r("${START}(?:(?:what|which) (?:day|week ?day|date)(?: of the week)?(?: is| was| will be| does| will| falls? on| on| it| the)*|day (?:of|on|for)|date (?:of|on|for)|when is) $date(?: (?:fall|come|be|falls?|on|this year|next year))*$END")

    private val whenTamil = r("^(?:அடுத்த |இந்த வருஷம் |இந்த வருடம் )?$date ?(?:பண்டிகை )?(?:எப்போ|எப்போது|எப்ப|என்னைக்கு|என்னிக்கு|என்றைக்கு|எந்த நாள்|எந்த தேதி)(?: (?:வருது|வரும்|வருகிறது))?$")

    private fun today(now: PhoneNow) = Instant.ofEpochMilli(now.time).atZone(now.zone.toZoneId()).toLocalDate()

    /** The day that [s] means. Without a year it is the next one, or the last one with [past]. */
    private fun day(s: String, today: LocalDate, past: Boolean = false): LocalDate? {
        val t = s.removePrefix("the ").trim()
        fun near(d: Int, m: Int): LocalDate? = runCatching { LocalDate.of(today.year, m, d) }.getOrNull()?.let { x -> if (past && x > today) x.minusYears(1) else if (!past && x < today) x.plusYears(1) else x } ?: (0..8).firstNotNullOfOrNull { y -> runCatching { LocalDate.of(today.year + if (past) -y else y, m, d) }.getOrNull()?.takeIf { if (past) it <= today else it >= today } }
        fun exact(d: Int, m: Int, y: Int) = runCatching { LocalDate.of(if (y < 100) 2000 + y else y, m, d) }.getOrNull()
        when (t) { "today", "now", "இன்று", "இன்னைக்கு" -> return today; "tomorrow", "நாளை" -> return today.plusDays(1); "yesterday" -> return today.minusDays(1); "day after tomorrow" -> return today.plusDays(2) }
        week.indexOfFirst { t.endsWith(it) }.takeIf { it >= 0 }?.let { i -> val w = DayOfWeek.of(i + 1); return if (past || t.startsWith("last")) (1L..7).map { today.minusDays(it) }.first { it.dayOfWeek == w } else (1L..7).map { today.plusDays(it) }.first { it.dayOfWeek == w } }
        moving.entries.firstOrNull { r("$B(?:${it.key})").containsMatchIn(t) }?.let { (_, l) -> val y = r("[0-9]{4}").find(t)?.value?.toInt(); return l.firstOrNull { if (y != null) it.year == y else if (past) it <= today else it >= today }?.takeIf { y != null || it < today.plusYears(1) } }
        feasts.entries.sortedByDescending { it.key.length }.firstOrNull { it.key in t }?.let { (_, dm) -> val y = r("[0-9]{4}").find(t)?.value?.toInt(); return if (y != null) exact(dm.first, dm.second, y) else near(dm.first, dm.second) }
        r("^([0-9]{4})-([0-9]{1,2})-([0-9]{1,2})$").find(t)?.destructured?.let { (y, m, d) -> return exact(d.toInt(), m.toInt(), y.toInt()) }
        // the day comes first, as in India
        r("^([0-9]{1,2})[/.-]([0-9]{1,2})[/.-]([0-9]{2,4})$").find(t)?.destructured?.let { (d, m, y) -> return exact(d.toInt(), m.toInt(), y.toInt()) }
        val m = months.indexOfFirst { r("$B(?:$it)").containsMatchIn(t) } + 1; if (m == 0) return null
        val y = r("$B[0-9]{4}$E").find(t)?.value?.toInt(); val d = r("(?<![0-9])[0-9]{1,2}(?![0-9])").find(t)?.value?.toInt() ?: return null
        return if (y != null) exact(d, m, y) else near(d, m)
    }

    private fun say(d: LocalDate) = "${d.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH)}, ${d.dayOfMonth} ${d.month.getDisplayName(TextStyle.FULL, Locale.ENGLISH)} ${d.year}"
    private fun sayTamil(d: LocalDate) = "${com.bspblueprint.aihelper.phone.TamilTalk.MONTHS[d.monthValue - 1]} ${d.dayOfMonth}, ${d.year}, ${listOf("திங்கட்கிழமை", "செவ்வாய்க்கிழமை", "புதன்கிழமை", "வியாழக்கிழமை", "வெள்ளிக்கிழமை", "சனிக்கிழமை", "ஞாயிற்றுக்கிழமை")[d.dayOfWeek.value - 1]}"
    private fun count(n: Long, what: String) = "${Sums.show(n.toDouble())} $what${if (n == 1L) "" else "s"}"
    private fun long(a: LocalDate, b: LocalDate, unit: String): String {
        val days = ChronoUnit.DAYS.between(a, b)
        fun rest(whole: Long, name: String, left: Long) = count(whole, name) + if (left > 0) " and ${count(left, "day")}" else ""
        return when {
            unit.startsWith("week") || unit.startsWith("வார") -> rest(days / 7, "week", days % 7)
            unit.startsWith("month") -> ChronoUnit.MONTHS.between(a, b).let { rest(it, "month", ChronoUnit.DAYS.between(a.plusMonths(it), b)) }
            unit.startsWith("year") -> ChronoUnit.YEARS.between(a, b).let { rest(it, "year", ChronoUnit.DAYS.between(a.plusYears(it), b)) }
            else -> count(days, "day")
        }
    }

    private fun dates(q: String, now: PhoneNow, ta: Boolean): String? {
        val today = today(now)
        between.find(q)?.let { m ->
            val g = m.groupValues; val a = day(g[3], today) ?: return null; var b = day(g[4], today) ?: return null
            // "from 5 January to 3 March": without a year the second one comes after the first
            if (b < a && !Regex("[0-9]{4}").containsMatchIn(g[4])) b = b.plusYears(1)
            val (x, y) = if (a <= b) a to b else b to a
            return "${long(x, y, g[1] + g[2])}, from ${say(x)} to ${say(y)}."
        }
        for ((i, p) in until.withIndex()) p.find(q)?.let { m ->
            val g = m.groupValues; val d = day(if (i == 0) g[3] else g[1], today) ?: return null; val unit = if (i == 0) g[1] + g[2] else g[2]
            if (d < today) return if (ta) "அந்த நாள் கடந்துவிட்டது: ${sayTamil(d)}." else "That day is over: ${say(d)} was ${long(d, today, "")} ago."
            if (d == today) return if (ta) "அது இன்றுதான்." else "That is today."
            val n = ChronoUnit.DAYS.between(today, d)
            return if (ta) "இன்னும் ${if (unit.startsWith("வார")) "${n / 7} வாரம் ${n % 7} நாள்" else "$n நாட்கள்"}. ${sayTamil(d)}." else "${long(today, d, unit)} from today, until ${say(d)}."
        }
        since.find(q)?.let { m -> val g = m.groupValues; val d = day(g[3], today, past = true) ?: return null; if (d > today) return null; return "${long(d, today, g[1] + g[2])}, since ${say(d)}." }
        for ((i, p) in moved.withIndex()) p.find(q)?.let { m ->
            val g = m.groupValues; val word = if (i == 2) g[1] else g[3]; val n = (if (i == 2) g[2] else g[1]).toDouble().toLong(); val unit = if (i == 2) g[3] else g[2]
            val from = if (g[4].isEmpty()) today else day(g[4], today) ?: return null
            val back = word in setOf("before", "ago", "back"); if (abs(n) > 100_000) return null
            val by = if (back) -n else n
            val d = when { unit.startsWith("week") -> from.plusWeeks(by); unit.startsWith("month") -> from.plusMonths(by); unit.startsWith("year") -> from.plusYears(by); else -> from.plusDays(by) }
            return "${say(d)}."
        }
        whenTamil.find(q)?.let { m -> return day(m.groupValues[1], today)?.let { sayTamil(it) + "." } }
        whichDay.find(q)?.let { m -> val t = m.groupValues[1]; if (t in setOf("today", "now", "tomorrow", "yesterday", "இன்று", "நாளை", "இன்னைக்கு")) return null
            val d = day(t, today, past = " was " in q) ?: return null; return "${say(d)}." + if (r("$B(?:ramzan|ramadan|eid|bakrid|bakri)").containsMatchIn(t)) " It can move by a day with the moon." else "" }
        return null
    }
}
