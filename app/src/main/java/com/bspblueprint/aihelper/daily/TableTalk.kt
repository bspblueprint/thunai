package com.bspblueprint.aihelper.daily

import com.bspblueprint.aihelper.maths.Sums
import com.bspblueprint.aihelper.web.TableCard
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.roundToLong

/**
 * Calculations that are shown as a table: a loan month by month until it is closed, what savings and interest grow to year by year,
 * a times table, and a list of amounts with its total. Every number is worked out here, never by a model.
 * A plain rule, free of Android, in English and Tamil.
 */
object TableTalk {
    /** What is known of a loan that is to be shown. [rate] is per year, [months] more than one when several terms are to be compared. */
    data class Loan(val amount: Double? = null, val rate: Double? = null, val emi: Double? = null, val months: List<Int> = emptyList(), val yearly: Boolean = false, val tamil: Boolean = false)

    sealed interface Step {
        data class Show(val text: String, val table: TableCard, val loan: Loan? = null) : Step
        data class Say(val text: String) : Step
        data class Ask(val text: String, val loan: Loan) : Step
    }

    /** One month of a loan, in whole rupees. */
    data class Month(val interest: Long, val principal: Long, val balance: Long) { val paid get() = interest + principal }

    private const val MAX_MONTHS = 600
    private const val MAX_LENGTH = 600

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val W = "[\\p{L}\\p{M}]*"
    private fun tamil(s: String) = s.any { it in '\u0B80'..'\u0BFF' }

    // ---------- is a table asked for ----------

    private val asksTable = r(
        "\\b(?:in(?:to)? (?:a |the )?(?:table|tabular)|as (?:a |an )?table|table (?:form|format|view|wise)|tabular|tabulate|" +
            "(?:make|give|show|create|draw|prepare|put|need|want|print|display|generate)(?: [\\p{L}']+){0,4}? table|" +
            "(?:emi|loan|interest|payment|repayment|amorti[sz]ation|schedule|sip|rd|fd|deposit|expense|comparison|multiplication|times) table|multiplication table)\\b|" +
            "(?:\\b(?:years?|months?|wise|lakhs?|emi|rate)|[0-9]%?)[ ,;]+table[ .?!]*$|அட்டவணை|டேபிள்",
    )
    /** A table that isn't one of figures on the screen. */
    private val otherTable = r("\\b(?:partition|page|routing|route|hash|vector|symbol|coffee|jump|look ?-?up|descriptor|interrupt|gpio|sql|database|periodic|dining|study|wooden|kernel)[ -]?tables?\\b|\\btime ?-?table\\b")
    /** These are about writing a program or about how a thing works. */
    private val aboutOther = r("\\b(?:code|coding|python|java|kotlin|javascript|c\\+\\+|script|program|function|excel|spread ?sheet|google sheets?|sql|html|css|explain|meaning|define|how (?:do|to|can) )\\b|\\bwhat (?:is|does) (?:a |an )?(?:table|amorti[sz]ation|emi)\\b")

    /** A question for what a table is, or for a program that makes one. */
    private val noTable = r("\\bwhat (?:is|are|does) (?:a|an)\\b.*\\btable\\b|\\bmeaning of\\b|\\b(?:code|python|java|kotlin|javascript|script|program|function|excel|spread ?sheet|google sheets?|sql|html|css)\\b")

    /** Whether [q] wants its answer as a table. */
    fun wanted(q: String) = asksTable.containsMatchIn(q) && !otherTable.containsMatchIn(q) && !noTable.containsMatchIn(q)

    // ---------- reading the numbers ----------

    /** Numbers as plain digits: "7,45,000", "7.45 lakh", "7.45L" and "35k". A comma between two parts stays a parting. */
    private fun plain(question: String): String {
        var q = question.trim().lowercase().replace('\u2019', '\'').replace(Regex(",(?=\\s|$)"), " ;").replace("₹", " rs ").replace("/-", " ")
        // "5 lakh 9%" and "6 lakh 5 years" are two numbers, not one
        q = q.replace(Regex("\\b(lakhs?|lacs?|crores?|thousand|k|லட்சம்) (?=[0-9]+(?:\\.[0-9]+)? ?(?:$PERCENT|$YEARS|$MONTHS|interest|rate|emi|per month|a month))"), "$1 ; ")
        q = Digits.of(q)
        q = q.replace(Regex("(?<![0-9.\\p{L}])([0-9]+(?:\\.[0-9]+)?) ?(?:lks?|l)(?![\\p{L}0-9])")) { whole(it.groupValues[1].toDouble() * 100_000) }
        q = q.replace(Regex("(?<![0-9.\\p{L}])([0-9]+(?:\\.[0-9]+)?) ?crs?(?![\\p{L}0-9])")) { whole(it.groupValues[1].toDouble() * 10_000_000) }
        return q.replace(Regex("\\brs\\.(?= ?[0-9])"), "rs ").replace(Regex("\\s+"), " ").trim()
    }
    private fun whole(v: Double) = v.roundToLong().toString()

    private const val NUM = "([0-9]+(?:\\.[0-9]+)?)"
    private const val PERCENT = "(?:%|per ?cent(?:age)?|pct|சதவீத$W|சதவிகித$W|பர்சன்ட்|பர்சென்ட்)"
    private const val YEARS = "(?:years?|yrs?|வருஷ$W|வருட$W|வருச$W|ஆண்டு$W|varush$W)"
    private const val MONTHS = "(?:months?|mths?|mos?(?![\\p{L}])|மாத$W|maasam$W)"
    private val percent = r("(?<![0-9.])$NUM ?$PERCENT( ?(?:per month|a month|p\\.?m\\.?(?![\\p{L}])))?")
    private val namedRate = r("(?:\\b(?:interest|rate|roi)|வட்டி)(?: ?(?:rate|விகிதம்))?(?: ?(?:of|is|at|@|:|=|-))* $NUM(?![0-9.]| ?(?:$YEARS|$MONTHS|lakh|k\\b))")
    private val rateAfter = r("(?<![0-9.])$NUM (?:interest|வட்டி)")
    private val atRate = r("(?:\\bat|@) ?$NUM(?![0-9.]| ?(?:$YEARS|$MONTHS|lakh|thousand|k\\b|[ap]\\.?m\\b|o'clock))")

    /** The yearly rate, and [s] without it. */
    private fun rateOf(s: String): Pair<Double?, String> {
        percent.find(s)?.let { m ->
            var v = m.groupValues[1].toDouble()
            if (m.groupValues[2].isNotEmpty() && v <= 5) v *= 12
            return v to s.removeRange(m.range)
        }
        for ((p, max) in listOf(namedRate to 60.0, rateAfter to 40.0, atRate to 30.0)) p.find(s)?.let { m ->
            val v = m.groupValues[1].toDouble()
            if (v <= max) return v to s.removeRange(m.groups[1]!!.range)
        }
        return null to s
    }

    private val range = r("(?<![0-9.])([0-9]+) ?(?:to|-|–) ?([0-9]+) ?$YEARS")
    private val several = r("(?<![0-9.])((?:[0-9]+ ?(?:;|,|and|or|&|vs) ?)+[0-9]+) ?$YEARS")
    private val term = r("(?<![0-9.])$NUM ?(?:($YEARS)|($MONTHS))(?: ?(?:and |; )?([0-9]+) ?$MONTHS)?")

    /** The months that are spoken of, and [s] without them. */
    private fun termsOf(s: String): Pair<List<Int>, String> {
        range.find(s)?.let { m ->
            val a = m.groupValues[1].toInt(); val b = m.groupValues[2].toInt()
            if (a in 1 until b && b <= 40 && b - a <= 30) return (a..b).map { it * 12 } to s.removeRange(m.range)
        }
        several.find(s)?.let { m ->
            val years = Regex("[0-9]+").findAll(m.groupValues[1]).map { it.value.toInt() }.toList()
            if (years.all { it in 1..50 }) return years.map { it * 12 } to s.removeRange(m.range)
        }
        var months = 0.0
        val found = term.findAll(s).toList()
        for (m in found) months += m.groupValues[1].toDouble() * (if (m.groupValues[2].isNotEmpty()) 12 else 1) + (m.groupValues[4].toDoubleOrNull() ?: 0.0)
        return (if (found.isEmpty()) emptyList() else listOf(months.roundToLong().toInt())) to term.replace(s, " ")
    }

    private val number = r("(?<![0-9.\\p{L}])$NUM(?![0-9\\p{L}]|\\.[0-9])")
    private val calendarYear = r("\\b(?:(?:jan|feb|mar|apr|may|june?|july?|aug|sep|sept|oct|nov|dec)[a-z]*|in|from|since|year|fy) (?:19|20)[0-9]{2}\\b")
    private const val FILL = "(?: ?(?:of|is|at|:|=|-|amount|value|rs|rupees|inr|about|around|now|currently|ஆக|தொகை|ரூபாய்$W|ரூ\\.?))* ?"
    private val emiBefore = r("(?:\\bemi|\\be\\.m\\.i\\.?|\\binstal?l?ments?|\\bper month|\\ba month|\\bevery month|\\beach month|\\bmonthly|\\bpaying|\\bi pay|இ\\.?எம்\\.?ஐ|ஈ\\.?எம்\\.?ஐ|தவணை$W|மாதம்|மாதத்துக்கு)$FILL$")
    private val emiAfter = r("^ ?(?:rs |rupees |ரூபாய்$W )?(?:(?:as )?emi\\b|per month|a month|every month|each month|monthly\\b(?! ?emi)|/ ?month|p\\.?m\\.?(?![\\p{L}])|இ\\.?எம்\\.?ஐ|மாதம்)")
    private val amountBefore = r("(?:\\bloan|\\bbalance|\\boutstanding|\\bprincipal|\\bborrowed|\\bdue|கடன்$W|பாக்கி$W|அசல்$W)$FILL$")
    private val amountAfter = r("^ ?(?:rs |rupees |ரூபாய்$W )?(?:(?:home |car |house |personal |education |gold )?loan|balance|outstanding|principal|கடன்$W|பாக்கி$W)")
    private val notTheLoan = r("(?:\\bfees?|\\bcharges?|\\bsalary|\\bincome|\\bdown ?payment|\\binsurance|\\bsavings?|\\bearn)$FILL$")

    private class Money(val value: Double, val emi: Boolean, val amount: Boolean)

    private fun moneyIn(s: String): List<Money> = number.findAll(s).mapNotNull { m ->
        val v = m.groupValues[1].toDouble()
        val before = s.substring(maxOf(0, m.range.first - 30), m.range.first); val after = s.substring(m.range.last + 1, minOf(s.length, m.range.last + 24))
        if (v < 100 || notTheLoan.containsMatchIn(before)) return@mapNotNull null
        val isAmount = amountAfter.containsMatchIn(after)
        val isEmi = !isAmount && (emiBefore.containsMatchIn(before) || emiAfter.containsMatchIn(after) && !amountBefore.containsMatchIn(before))
        Money(v, isEmi, isAmount || !isEmi && amountBefore.containsMatchIn(before))
    }.toList()

    // ---------- a loan ----------

    private val loanWord = r("\\b(?:loans?|emis?|e\\.m\\.i|outstanding|borrow(?:ed)?|mortgage|amorti[sz]ation)\\b|கடன்|லோன்|இ\\.?எம்\\.?ஐ|ஈ\\.?எம்\\.?ஐ|தவணை")
    private val scheduleWords = r(
        "amorti[sz]ation|(?:repayment|loan|payment|emi) schedule|month[ -]?(?:by|wise)[ -]?month|month[ -]?wise|monthly (?:break[ -]?up|break ?down|schedule|statement|details|split)|" +
            "(?:break[ -]?up|break ?down|split[ -]?up)|pr[a-z]{0,3}c[a-z]{0,3}p[a-z]{1,3} (?:and|&|;|vs\\.?|\\+) ?interest|interest (?:and|&|;|vs\\.?|\\+) ?pr[a-z]{0,3}c[a-z]{0,3}p[a-z]{1,3}|" +
            "\\bschedule\\b|year[ -]?wise|year by year|yearly (?:break[ -]?up|break ?down|schedule)|(?:till|until|upto|up to) (?:the )?(?:loan )?(?:is )?(?:closure|closed?|closes|closing|cleared|paid(?: off)?|ends?)\\b|" +
            "அட்டவணை|மாத ?வாரி|மாதம் (?:வாரியாக|மாதம்)|அசல்.{0,12}வட்டி|வட்டி.{0,12}அசல்",
    )
    private val closeWords = r(
        "\\bhow long\\b|\\bhow many (?:more )?(?:months?|years?|emis?|instal?l?ments?)\\b|\\bwhen (?:will|would|can|does|do|is)\\b.{0,40}\\b(?:close[ds]?|closure|finish(?:ed)?|clear(?:ed)?|paid|over|end)\\b|" +
            "\\b(?:months|years|time)\\b.{0,25}\\bto (?:close|clear|finish|repay|pay off)\\b|\\b(?:remaining|balance) (?:tenure|months|term)\\b|\\bloan closure\\b|எத்தனை (?:மாத|வருட|வருஷ|தவணை)|எவ்வளவு (?:காலம்|மாத)|எப்போ(?:து)? (?:முடியும்|அடையும்)",
    )
    private val advice = r("\\b(?:should i|is it better|better to|worth|which is|advi[cs]e|suggest|vs|versus|reduce|lower|invest)\\b")
    private val extra = r("\\b(?:extra|pre[ -]?pa(?:y|id|yment)|part[ -]?pay(?:ment)?|lump ?sum|fore[ -]?clos\\w*|step[ -]?up|increas\\w+ (?:the |my )?emi|emi increas\\w+|top[ -]?up|moratorium)\\b")
    private val yearWise = r("year[ -]?wise|year by year|yearly|annual(?:ly)? (?:table|schedule|break)|every year|each year|வருட ?வாரி|ஒவ்வொரு (?:வருட|வருஷ|ஆண்டு)")
    private val askNow = r("^(?:(?:please|pls|can you|could you|now)[ ,;]+)*(?:make|show|give|create|prepare|draw|generate|i want|i need)\\b.{0,30}\\b(?:(?:emi|loan|repayment|amorti[sz]ation).{0,15}(?:table|schedule)|(?:table|schedule) (?:of|for) (?:my |a |the )?(?:emi|loan))")

    private fun loan(q: String, ta: Boolean): Step? {
        if (!loanWord.containsMatchIn(q)) return null
        val table = wanted(q); val schedule = table || scheduleWords.containsMatchIn(q); val close = closeWords.containsMatchIn(q)
        val (rate, noRate) = rateOf(q.replace(calendarYear, " "))
        val (months, rest) = termsOf(noRate)
        val money = moneyIn(rest)
        if (money.isEmpty() && rate == null && months.isEmpty()) return if (askNow.containsMatchIn(q)) ask(Loan(yearly = yearWise.containsMatchIn(q), tamil = ta)) else null
        if (!schedule && advice.containsMatchIn(q)) return null

        if (extra.containsMatchIn(q) && (schedule || close || money.size > 1)) return Step.Say(
            if (ta) "கூடுதல் தொகை அல்லது பகுதி அடைப்பை அட்டவணையில் சேர்க்க இன்னும் தெரியாது. அவை இல்லாமல் கேளுங்கள், அல்லது நீங்கள் கட்டப்போகும் பெரிய EMI-ஐச் சொல்லுங்கள்."
            else "I can't put extra or part payments into the table yet. Ask without them, or tell me the higher EMI that you would pay.",
        )
        var amount: Double? = null; var emi: Double? = null
        val saidEmi = money.filter { it.emi }; val saidAmount = money.filter { it.amount }
        when {
            money.size == 1 -> if (saidEmi.size == 1) emi = money[0].value else amount = money[0].value
            money.size == 2 && (months.isEmpty() || saidEmi.size == 1) -> { amount = money.maxOf { it.value }; emi = money.minOf { it.value } }
            money.size >= 2 -> {
                emi = saidEmi.singleOrNull()?.value
                amount = saidAmount.singleOrNull()?.value ?: money.filter { !it.emi }.singleOrNull()?.value
                if (amount == null || emi == null && months.isEmpty()) return if (schedule || close) Step.Say(
                    if (ta) "எந்த எண் எது என்று தெரியவில்லை. கடன் பாக்கி, வருட வட்டி, EMI மட்டும் சொல்லுங்கள்." else "I'm not sure which number is which. Tell me just the loan balance, the yearly interest rate and the EMI.",
                ) else null
            }
        }
        val l = Loan(amount, rate, emi, months, yearWise.containsMatchIn(q), ta)
        // "EMI for 5 lakh at 9% for 5 years" has its own short answer, and so has a question for the EMI that lacks a number
        if (!schedule && !close && !(amount != null && emi != null && rate != null && months.isEmpty())) return null
        return work(l)
    }

    private fun ask(l: Loan): Step = Step.Ask(
        when {
            l.amount == null -> if (l.tamil) "கடன் பாக்கி எவ்வளவு?" else "How much is the loan balance?"
            l.rate == null -> if (l.tamil) "வருட வட்டி எத்தனை சதவீதம்?" else "At what interest rate a year?"
            else -> if (l.tamil) "மாத EMI எவ்வளவு? அல்லது எத்தனை வருடம் என்று சொல்லுங்கள்." else "What is the monthly EMI? Or tell me for how many years the loan runs."
        }, l,
    )

    /** What may stand around a number that answers the question for it. Anything else is another wish: "set an alarm for 7". */
    private val answerWords = r(
        "$NUM|$PERCENT|$YEARS|$MONTHS|\\b(?:it's|its|it|is|the|my|a|an|at|of|for|and|rs|rupees?|inr|emi|monthly|per|annum|yearly|interest|rate|loan|balance|amount|outstanding|around|about|only|please|lakhs?|thousand|k|table|show|in)\\b|" +
            "ரூபாய்$W|வட்டி|கடன்|பாக்கி|இ\\.?எம்\\.?ஐ|மாதம்|ஆகும்|[ .,;:!?=@-]",
    )

    /** The next number of a loan that was asked for. */
    private fun answered(q: String, l: Loan): Step? {
        if (q.length > 80 || q.none { it.isDigit() } || answerWords.replace(q, "").isNotEmpty()) return null
        var (rate, noRate) = rateOf(q)
        val (months, rest) = termsOf(noRate)
        val numbers = number.findAll(rest).map { it.groupValues[1].toDouble() }.toList()
        if (numbers.size > 2) return null
        var amount = l.amount; var emi = l.emi
        var free = numbers
        // "9" after "at what interest rate?"
        if (rate == null && l.amount != null && l.rate == null && free.size == 1 && free[0] <= 60) { rate = free[0]; free = emptyList() }
        for (v in free) if (v >= 100) { if (amount == null && !emiBefore.containsMatchIn(rest.substringBefore(whole(v)))) amount = v else if (emi == null) emi = v }
        var terms = months.ifEmpty { l.months }
        if (terms.isEmpty() && l.amount != null && l.rate != null && free.size == 1 && free[0] < 100) terms = listOf((free[0] * 12).roundToLong().toInt())
        val next = l.copy(amount = amount, rate = l.rate ?: rate, emi = emi, months = terms, yearly = l.yearly || yearWise.containsMatchIn(q))
        return if (next == l) null else work(next)
    }

    private fun rupees(v: Double) = "₹" + Sums.show(v.roundToLong().toDouble(), indian = true)
    private fun rupees(v: Long) = rupees(v.toDouble())
    private fun cell(v: Long) = Sums.show(v.toDouble(), indian = true)
    private fun cell(v: Double) = cell(v.roundToLong())

    /** The EMI of a loan of [amount] over [months], not rounded. */
    fun emi(amount: Double, rate: Double, months: Int): Double {
        val m = rate / 1200
        return if (m == 0.0) amount / months else amount * m * (1 + m).pow(months) / ((1 + m).pow(months) - 1)
    }

    /**
     * Each month until nothing is left, the interest of a month counted in whole rupees as a twelfth of the yearly rate on what is still owed. With [term], the last month of it pays
     * all that is left. Null when [pay] never closes the loan, or takes more than fifty years.
     */
    fun schedule(amount: Long, rate: Double, pay: Long, term: Int? = null): List<Month>? {
        val out = mutableListOf<Month>(); var left = amount
        while (left > 0) {
            val interest = (left * rate / 1200).roundToLong()
            var principal = pay - interest
            if (principal >= left || term != null && out.size == term - 1) principal = left
            if (principal <= 0 || out.size >= MAX_MONTHS) return null
            left -= principal
            out += Month(interest, principal, left)
        }
        return out
    }

    /** The table for [l], or the question for what is missing. */
    fun work(l: Loan): Step {
        val ta = l.tamil
        val amount = l.amount ?: return ask(l)
        val rate = l.rate ?: return ask(l)
        if (l.emi == null && l.months.isEmpty()) return ask(l)
        if (rate !in 0.0..60.0 || amount < 1 || amount > 1e11 || l.months.any { it !in 1..MAX_MONTHS } || l.emi != null && (l.emi < 1 || l.emi > 1e11))
            return Step.Say(if (ta) "அந்த எண்கள் சரியாகத் தெரியவில்லை. கடன் பாக்கி, வருட வட்டி, EMI மீண்டும் சொல்லுங்கள்." else "Those numbers don't look right to me. Tell me the loan balance, the interest a year and the EMI again.")
        if (l.emi == null && l.months.size > 1) return compare(amount, rate, l.months, l)
        val lent = amount.roundToLong()
        val term = l.months.singleOrNull()
        val pay = l.emi?.roundToLong() ?: ceil(emi(amount, rate, term!!) - 1e-6).toLong()
        val months = schedule(lent, rate, pay, if (l.emi == null) term else null)
        if (months == null) {
            val first = (lent * rate / 1200).roundToLong()
            return Step.Say(
                if (pay <= first) (if (ta) "மாதம் ${rupees(pay)} முதல் மாத வட்டி ${rupees(first)}-க்கே போதாது, அதனால் கடன் முடியவே முடியாது. EMI ${rupees(first)}-ஐ விட அதிகமாக இருக்க வேண்டும்." else "${rupees(pay)} a month doesn't even cover the first month's interest of ${rupees(first)}, so this loan would never close. The EMI has to be more than ${rupees(first)}.")
                else if (ta) "மாதம் ${rupees(pay)} கட்டினால் 50 வருடத்துக்கு மேல் ஆகும். EMI-ஐ அதிகப்படுத்துங்கள்." else "At ${rupees(pay)} a month it would take more than 50 years to close. It needs a higher EMI.",
            )
        }
        val n = months.size
        val interest = months.sumOf { it.interest }; val last = months.last().paid
        val time = time(n, ta)
        val payments = when {
            n == 1 -> if (ta) "ஒரே தவணை ${rupees(last)}" else "one payment of ${rupees(last)}"
            last == pay -> if (ta) "${rupees(pay)} வீதம் $n தவணைகள்" else "$n payments of ${rupees(pay)}"
            else -> if (ta) "${rupees(pay)} வீதம் ${n - 1} தவணைகள், கடைசியாக ${rupees(last)}" else "${n - 1} ${if (n == 2) "payment" else "payments"} of ${rupees(pay)} and a last one of ${rupees(last)}"
        }
        // with the EMI and a term both given, they may not agree
        val other = if (l.emi != null && term != null && term != n) (if (ta) " நீங்கள் சொன்னது ${time(term, true)}; இந்த EMI-ல் ${time} ஆகும்." else " You said ${time(term, false)}, but at this EMI it takes $time.") else ""
        val text = if (ta) "$n மாதத்தில் ${if (n >= 12) "($time) " else ""}கடன் முடியும்: $payments. மொத்தம் ${rupees(lent + interest)} கட்டுவீர்கள், அதில் வட்டி ${rupees(interest)}.$other வங்கியின் கணக்கு சற்று மாறலாம்."
        else "The loan closes in $n ${if (n == 1) "month" else "months"}${if (n >= 12) " ($time)" else ""}: $payments. You pay ${rupees(lent + interest)} in all, and ${rupees(interest)} of it is interest.$other Your bank's figures can differ a little, and they change if the rate does."
        val yearly = l.yearly && n > 12
        val groups = if (yearly) months.chunked(12) else months.map { listOf(it) }
        val rows = groups.mapIndexed { i, g -> listOf("${i + 1}", cell(g.sumOf { it.interest }), cell(g.sumOf { it.principal }), cell(g.last().balance)) } +
            listOf(listOf(if (ta) "மொத்தம்" else "Total", cell(interest), cell(lent), ""))
        val columns = listOf(if (yearly) (if (ta) "வருடம்" else "Year") else (if (ta) "மாதம்" else "Month"), if (ta) "வட்டி" else "Interest", if (ta) "அசல்" else "Principal", if (ta) "பாக்கி" else "Balance")
        val note = if (yearly) (if (ta) "ரூபாயில். வருடம் 1 என்பது அடுத்த 12 தவணைகள்." else "In rupees. Year 1 is the next 12 EMIs.")
        else if (ta) "ரூபாயில். மாதம் 1 என்பது அடுத்த EMI." else "In rupees. Month 1 is the next EMI."
        return Step.Show(text, TableCard(columns, rows, note, listOf(1f, 1.1f, 1.2f, 1.3f), figures = true, total = true), l.copy(amount = amount, rate = rate))
    }

    /** The EMI for each of several terms, side by side. */
    private fun compare(amount: Double, rate: Double, terms: List<Int>, l: Loan): Step {
        val ta = l.tamil
        val years = terms.all { it % 12 == 0 }
        val rows = terms.distinct().sorted().map { n -> val pay = emi(amount, rate, n); listOf("${if (years) n / 12 else n}", cell(pay), cell(pay * n - amount), cell(pay * n)) }
        val columns = listOf(if (years) (if (ta) "வருடம்" else "Years") else (if (ta) "மாதம்" else "Months"), "EMI", if (ta) "வட்டி" else "Interest", if (ta) "மொத்தம்" else "Total paid")
        val text = if (ta) "${rupees(amount)}, வருட வட்டி ${Sums.show(rate)}%: காலத்துக்கு ஏற்ப EMI." else "The EMI for ${rupees(amount)} at ${Sums.show(rate)}% a year, for each length of loan. A longer loan costs more interest."
        return Step.Show(text, TableCard(columns, rows, if (ta) "ரூபாயில்." else "In rupees.", listOf(1f, 1.1f, 1.2f, 1.3f), figures = true), l)
    }

    private fun time(n: Int, ta: Boolean): String {
        val y = n / 12; val m = n % 12
        val parts = if (ta) listOf(y to "வருடம்", m to "மாதம்") else listOf(y to if (y == 1) "year" else "years", m to if (m == 1) "month" else "months")
        return parts.filter { it.first > 0 }.joinToString(if (ta) " " else " and ") { "${it.first} ${it.second}" }
    }

    // ---------- money put aside, and interest ----------

    private val sip = r("\\b(?:sips?|systematic investment)\\b|\\b(?:invest|save|put|deposit|saving|investing)\\b.{0,40}\\b(?:every month|per month|monthly|each month|a month)\\b")
    private val rd = r("\\b(?:r\\.?d|recurring deposit)\\b")
    private val fd = r("\\b(?:f\\.?d|fixed deposit|term deposit)\\b")
    private val compound = r("\\bcompound(?:ed)? interest\\b|\\bcompounded\\b|கூட்டு ?வட்டி")
    private val simple = r("\\bsimple interest\\b|தனி ?வட்டி")
    private val monthWise = r("month[ -]?wise|month by month|every month.{0,20}table|monthly (?:table|schedule|break)|மாத ?வாரி")
    private val tableOrWise = r("month[ -]?wise|month by month|year[ -]?wise|year by year|yearly (?:break|schedule)|வருட ?வாரி|மாத ?வாரி")

    private fun growth(q: String, ta: Boolean): Step? {
        val monthly = sip.containsMatchIn(q); val recurring = rd.containsMatchIn(q); val fixed = fd.containsMatchIn(q); val c = compound.containsMatchIn(q); val s = simple.containsMatchIn(q)
        if (!monthly && !recurring && !fixed && !c && !s || !wanted(q) && !tableOrWise.containsMatchIn(q) || loanWord.containsMatchIn(q)) return null
        val (rate, noRate) = rateOf(q)
        val (months, rest) = termsOf(noRate)
        val money = number.findAll(rest).map { it.groupValues[1].toDouble() }.filter { it >= 100 }.toList().singleOrNull()
        val n = months.singleOrNull()
        if (money == null || rate == null || n == null) return Step.Say(if (ta) "அட்டவணைக்குத் தொகை, வருட சதவீதம், எத்தனை வருடம் மூன்றையும் ஒரே வரியில் சொல்லுங்கள்." else "For the table, tell me the amount, the yearly percent and the number of years, all in one line.")
        if (rate !in 0.1..60.0 || n !in 1..MAX_MONTHS || money > 1e11) return Step.Say(if (ta) "அந்த எண்கள் சரியாகத் தெரியவில்லை." else "Those numbers don't look right to me.")
        val byMonth = n <= 12 || monthWise.containsMatchIn(q)
        val marks = if (byMonth) (1..n).toList() else (12..n step 12).toList().let { if (n % 12 == 0) it else it + n }
        fun at(m: Int): Pair<Double, Double> = when {
            (c || s) && !recurring && !monthly -> {
                val times = when { Regex("quarter|காலாண்டு").containsMatchIn(q) -> 4; Regex("half[ -]?year|semi[ -]?annual|அரையாண்டு").containsMatchIn(q) -> 2; Regex("compounded monthly").containsMatchIn(q) -> 12; else -> if (fixed) 4 else 1 }
                money to if (s) money * (1 + rate / 100 * m / 12) else money * (1 + rate / 100 / times).pow(floor(m * times / 12.0 + 1e-9)) * (1 + rate / 100 * (m % (12 / times)) / 12)
            }
            fixed && !recurring && !monthly -> money to money * (1 + rate / 400).pow(m / 3.0)
            recurring -> money * m to (1..m).sumOf { money * (1 + rate / 400).pow(it / 3.0) }
            else -> { val i = rate / 1200; money * m to money * ((1 + i).pow(m) - 1) / i * (1 + i) }
        }
        val rows = marks.map { m -> val (put, all) = at(m); listOf(if (byMonth) "$m" else if (m % 12 == 0) "${m / 12}" else Sums.show(m / 12.0), cell(put), cell(all - put), cell(all)) }
        val (put, all) = at(n)
        val deposit = (c || s || fixed) && !recurring && !monthly
        val columns = listOf(if (byMonth) (if (ta) "மாதம்" else "Month") else (if (ta) "வருடம்" else "Year"), if (deposit) (if (ta) "அசல்" else "Principal") else (if (ta) "போட்டது" else "Put in"), if (deposit) (if (ta) "வட்டி" else "Interest") else (if (ta) "வளர்ச்சி" else "Growth"), if (ta) "மதிப்பு" else "Value")
        val note = when {
            monthly && !recurring -> if (ta) "ஒவ்வொரு வருடமும் ${Sums.show(rate)}% கிடைத்தால் மட்டுமே; சந்தை அதற்கு உறுதி தராது." else "Only if it really earns ${Sums.show(rate)}% every year: a market doesn't promise that."
            recurring || fixed -> if (ta) "வட்டி மூன்று மாதத்துக்கு ஒருமுறை சேர்க்கப்படுகிறது. வரி கழிக்கப்படவில்லை." else "Interest added every three months, as Indian banks do. Tax isn't taken off."
            s -> if (ta) "தனி வட்டி." else "Simple interest."
            else -> if (ta) "கூட்டு வட்டி." else "Compound interest, added once a year unless you said otherwise."
        }
        val text = if (ta) "${time(n, true)} முடிவில் ${rupees(all)}: அதில் நீங்கள் போட்டது ${rupees(put)}, வளர்ச்சி ${rupees(all - put)}."
        else "${rupees(all)} after ${time(n, false)}: ${rupees(put)} is your money and ${rupees(all - put)} is ${if (deposit) "interest" else "growth"}."
        return Step.Show(text, TableCard(columns, rows, note, listOf(1f, 1.2f, 1.2f, 1.3f), figures = true))
    }

    // ---------- a times table ----------

    private const val ASK = "(?:(?:please|pls|can you|could you|now|and|ok|okay|hey|thunai|make|give|show|tell|write|print|create|display|say|read|i want|i need|me|a|an|the)[ ,;]+)*"
    private val times = listOf(
        r("^$ASK(?:(?:multiplication|times) )?table (?:of|for) ([0-9]{1,6})(?: (?:up ?to|till|until) ([0-9]{1,3}))?(?: please)?[ .?!]*$"),
        r("^$ASK([0-9]{1,6})(?:st|nd|rd|th|'s)? (?:(?:multiplication|times) table|table)(?: (?:up ?to|till|until) ([0-9]{1,3}))?(?: please)?[ .?!]*$"),
        r("^$ASK([0-9]{1,6}) ?(?:-?ஆம்|-?ஆவது|-?ம்)? வாய்ப்பா(?:டு|ட்)$W(?: ([0-9]{1,3}) வரை)?(?: $W){0,3}[ .?!]*$"),
    )

    private fun timesTable(q: String, ta: Boolean): Step? {
        val m = times.firstNotNullOfOrNull { it.find(q) } ?: return null
        val n = m.groupValues[1].toLong(); val upTo = m.groupValues[2].toIntOrNull() ?: 10
        if (upTo !in 1..100) return null
        val rows = (1..upTo).map { listOf("$n × $it", cell(n * it)) }
        return Step.Show(
            if (ta) "$n-ஆம் வாய்ப்பாடு, $upTo வரை." else "The $n times table, up to $upTo.",
            TableCard(listOf(if (ta) "பெருக்கல்" else "Times", if (ta) "விடை" else "Answer"), rows, "", listOf(1f, 1f), figures = true),
        )
    }

    // ---------- a list of amounts and its total ----------

    private val asksTotal = r("\\b(?:total|sum|expenses?|spends?|spending|spent|bills?|budget|add(?: up)?)\\b|மொத்த|செலவு")
    private val request = r("^.*?\\b(?:table|tabular(?: form| format)?|total|expenses?|spending|spends?|bills|budget)\\b(?: (?:form|format|of|for|with|these|my|the|and|total|in|a|below))*[ ;:-]*|^.*?(?:அட்டவணை|டேபிள்)$W[ ;:-]*")
    private val tail = r("[ ;,.]*\\b(?:(?:show|put|give|make|add)(?: me| it| them| this| these)? )?(?:and )?(?:(?:in|as) (?:a )?(?:table|tabular)(?: form| format)?|(?:make|with)(?: a| the)? (?:table|total)(?: in (?:a )?table)?|total(?: it)?)(?: (?:please|with (?:the )?total))*[ .?!]*$|[ ;]*(?:அட்டவணை|டேபிள்)$W(?: $W){0,3}$")
    private val item = r("^([\\p{L}][\\p{L}\\p{M} '&/]{0,30}?) ?(?:[:=-] ?|is )?(?:rs |rupees )?$NUM(?: ?(?:rs|rupees|ரூபாய்$W))?$")

    private fun list(q: String, ta: Boolean): Step? {
        if (!wanted(q) || !asksTotal.containsMatchIn(q) || loanWord.containsMatchIn(q) || '%' in q) return null
        var body = q.replace(tail, "")
        val colon = body.indexOf(':')
        body = if (colon >= 0 && body.substring(0, colon).none { it.isDigit() }) body.substring(colon + 1) else body.replaceFirst(request, "")
        val parts = body.split(Regex(" ?;|, ?|\\n| \\band\\b | & | \\+ ")).map { it.trim().trimEnd('.', ' ') }.filter { it.isNotEmpty() }
        if (parts.size < 2 || parts.size > 60) return null
        val items = parts.map { item.find(it) ?: return null }.map { it.groupValues[1].trim() to it.groupValues[2].toDouble() }
        if (items.any { it.second > 1e11 }) return null
        val total = items.sumOf { it.second }
        val rows = items.map { (name, v) -> listOf(name.replaceFirstChar(Char::uppercaseChar), Sums.show(v, indian = true)) } + listOf(listOf(if (ta) "மொத்தம்" else "Total", Sums.show(total, indian = true)))
        return Step.Show(
            if (ta) "${items.size} பதிவுகள், மொத்தம் ${Sums.show(total, indian = true)}." else "${items.size} items, ${Sums.show(total, indian = true)} in all.",
            TableCard(listOf(if (ta) "விவரம்" else "Item", if (ta) "தொகை" else "Amount"), rows, "", listOf(1.6f, 1f), figures = true, total = true),
        )
    }

    // ---------- the way in ----------

    /** The table that answers [question], a question for what is missing, or null when it isn't one of these. [before] is a loan that was asked about last. */
    fun step(question: String, before: Loan? = null): Step? {
        if (question.length > MAX_LENGTH || "```" in question) return null
        val q = plain(question)
        val ta = tamil(q)
        if (aboutOther.containsMatchIn(q) || otherTable.containsMatchIn(q)) return null
        if (before != null) answered(q, before)?.let { return it }
        if (q.none { it.isDigit() }) return if (askNow.containsMatchIn(q)) loan(q, ta) else null
        return loan(q, ta) ?: growth(q, ta) ?: timesTable(q, ta) ?: list(q, ta)
    }

    private val again = r(
        "^(?:(?:ok|okay|please|pls|can you|could you|now|and|also|then|same|thanks)[ ,;]+)*" +
            "(?:(?:show|give|make|put|draw|create|display|need|want|i want|i need)(?: me)?(?: (?:it|this|that|these|them|the (?:above|result|results|calculation|calculations|answer)))?(?: )?)?" +
            "(?:(?:in|as|into)(?: a| the)? (?:table|tabular)(?: form| format)?|(?:a|the)? ?table(?: form| format| view)?|tabular(?: form| format)?|month[ -]?wise|month by month|year[ -]?wise|year by year|(?:the )?(?:(?:repayment|loan|payment|emi) )?(?:schedule|amorti[sz]ation(?: table| schedule)?|break[ -]?up|break ?down)|" +
            "(?:the )?(?:principal (?:and|&) interest|interest (?:and|&) principal)(?: (?:in |for )?(?:every|each) month| month[ -]?wise)?(?: (?:till|until) (?:the )?(?:loan )?(?:closure|closes|is closed|end))?|(?:for )?(?:every|each) month)" +
            "(?: (?:please|pls|too|also|now|table|of (?:it|this|that)|for (?:it|this|that)))*[ .?!]*$|^(?:இதை |அதை |அதையே )?(?:ஒரு )?(?:அட்டவணை|டேபிள்)$W(?: $W){0,3}[ .?!]*$",
    )

    /** "Show it in a table", "year wise": asks again for what was said last. */
    fun asksAgain(q: String) = q.length <= 80 && again.containsMatchIn(q.trim())

    /** The table for what was worked out last: the loan [loan] behind the last answer, or else the question [previous] that it answered. */
    fun again(q: String, loan: Loan?, previous: String?): Step? {
        if (!asksAgain(q)) return null
        val said = q.lowercase()
        if (loan != null) return work(loan.copy(yearly = yearWise.containsMatchIn(said) || loan.yearly && !Regex("month|மாத").containsMatchIn(said), tamil = loan.tamil || tamil(q)))
        val before = previous ?: return null
        val wish = if (yearWise.containsMatchIn(said)) "year wise table" else if (monthWise.containsMatchIn(said)) "month wise table" else "in a table"
        return step("$before ; $wish") as? Step.Show
    }
}
