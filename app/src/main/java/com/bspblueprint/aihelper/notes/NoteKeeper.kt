package com.bspblueprint.aihelper.notes

import com.bspblueprint.aihelper.phone.PhoneNow
import java.time.Instant
import java.time.LocalDate

/**
 * Keeps what the user asks to be remembered, and answers from it. The answers are the user's own words and the days worked out from them; no model has a say, so
 * nothing in them is guessed. Free of Android. Must not run twice at once.
 */
class NoteKeeper(val notes: Remembered) {
    /** [instead] stands in the chat in place of a question that holds a secret. [remind] is for the calendar, which then answers. */
    data class Said(val text: String, val instead: String? = null, val remind: String? = null)

    private sealed interface Open {
        class Remind(val wish: String) : Open
        class Older(val ids: List<Long>) : Open
        class Delete(val ids: List<Long>) : Open
        class All(val ids: List<Long>) : Open
        data object What : Open
    }
    /** What was asked last, with the words by which one knows that nothing else was said since. */
    private var open: Pair<Open, String>? = null
    private var lastSaved: Pair<Long, String>? = null

    private fun today(now: PhoneNow): LocalDate = day(now.time, now)
    private fun day(at: Long, now: PhoneNow): LocalDate = Instant.ofEpochMilli(at).atZone(now.zone.toZoneId()).toLocalDate()
    private fun isTamil(q: String) = q.any { it in '\u0B80'..'\u0BFF' }
    private fun quote(s: String) = "\u201c$s\u201d"
    private fun ask(o: Open, text: String) = Said(text).also { open = o to text }

    /** Does what [q] asks for, if it is about keeping, showing or forgetting. [last] is what stands at the end of the chat. Null when it isn't. */
    fun act(q: String, now: PhoneNow, last: String?, /** "My notes" can also be the files that were added. */ files: Boolean = false): Said? {
        val before = open?.takeIf { it.second == last }?.first; val saved = lastSaved?.takeIf { it.second == last }?.first
        open = null; lastSaved = null
        val ta = isTamil(q)
        // "ok" is an answer in the language of the question
        if (before != null) answered(q, before, now, ta || isTamil(last.orEmpty()))?.let { return it }
        return when (val w = NoteTalk.wish(q) ?: return null) {
            is NoteTalk.Wish.Save -> save(w, now, ta)
            NoteTalk.Wish.SaveWhat -> ask(Open.What, if (ta) "எதை நினைவில் வைக்க வேண்டும்? ஒரே வாக்கியத்தில் சொல்லுங்கள்." else "What should I remember? Say it in one sentence.")
            NoteTalk.Wish.Secret -> secret(ta)
            NoteTalk.Wish.Whether -> Said(if (ta) "முடியும். \u201cஎன் பரீட்சை பிப்ரவரி 2 என்று நினைவில் வை\u201d என்று சொல்லுங்கள், வாரங்கள் கழித்தும் கேட்கலாம். அது இந்த போனிலேயே இருக்கும்." else "Yes. Say \u201cRemember that my exam is on 2 February\u201d, and ask me weeks later: \u201cWhen is my exam?\u201d It stays on this phone. The list is under Notes in the side menu.")
            is NoteTalk.Wish.Show -> if (files && notes.all.isEmpty() && !Regex("remember|ஞாபக|நினைவ", RegexOption.IGNORE_CASE).containsMatchIn(q)) null else show(w.day, now, ta)
            NoteTalk.Wish.ForgetAll -> notes.all.let { l ->
                if (l.isEmpty()) Said(nothingKept(ta)) else ask(Open.All(l.map { it.id }), if (ta) "${l.size} குறிப்புகளையும் நீக்கட்டுமா? திரும்பப் பெற முடியாது. ஆம் அல்லது வேண்டாம் என்று சொல்லுங்கள்." else if (l.size == 1) sure(l[0], false) else "Should I delete all ${l.size} notes? They can't be brought back. Say yes or no.")
            }
            is NoteTalk.Wish.Forget -> forget(w.about, saved, ta)
        }
    }

    private fun secret(ta: Boolean) = Said(
        if (ta) "கடவுச்சொல், PIN, கார்டு எண், ரகசியக் குறியீடு ஆகியவற்றை நான் சேமிப்பதில்லை, ஏனென்றால் என் குறிப்புகள் பூட்டப்பட்டவை அல்ல. அதற்கு ஒரு password manager ஐப் பயன்படுத்துங்கள்." else "I don't keep passwords, PINs, card numbers or secret codes, because my notes have no lock of their own. A password manager is the safe place for that.",
        instead = if (ta) "(நீக்கப்பட்டது: இதில் ஒரு கடவுச்சொல் அல்லது ரகசிய எண் இருந்தது)" else "(Left out here: it looked like a password, a PIN, a card number or a code)",
    )

    /** Keeps [text], after a yes to that. */
    fun keep(text: String, now: PhoneNow, ta: Boolean): Said { open = null; lastSaved = null; return if (NoteTalk.isSecret(text)) secret(ta) else save(NoteTalk.Wish.Save(text), now, ta) }

    private fun save(w: NoteTalk.Wish.Save, now: PhoneNow, ta: Boolean): Said {
        if (w.text.length > NoteTalk.LONGEST) return Said(if (ta) "இது ஒரு குறிப்புக்கு மிக நீளம். ${NoteTalk.LONGEST} எழுத்துகளுக்குள் சொல்லுங்கள்." else "That is too long for a note, so I haven't kept it. Say it in up to ${NoteTalk.LONGEST} characters, or add it as a file under Notes.")
        val today = today(now)
        val same = notes.all.firstOrNull { it.text.equals(w.text, true) && it.days.map(NoteDay::date) == NoteDates.find(w.text, today).map(NoteDay::date) }
        if (same != null) return Said(if (ta) "இது ஏற்கெனவே என் நினைவில் உள்ளது: ${quote(same.text)}." else "I have that already: ${quote(same.text)}.")
        val older = notes.all.filter { corrects(w.text, it.text) }
        val k = notes.add(w.text, now.time, today)
        val head = (if (ta) "நினைவில் வைத்துக்கொண்டேன்: ${quote(k.text)}." else "I'll remember: ${quote(k.text)}.") + days(k, today, ta, away = false)
        if (older.isNotEmpty()) {
            val l = older.joinToString(if (ta) ", " else " and ") { "${quote(it.text)}, " + on(it, now, ta) }
            return ask(Open.Older(older.map { it.id }), if (ta) "$head இதே விஷயத்தில் பழைய குறிப்பும் உள்ளது: $l. பழையதை நீக்கட்டுமா?" else "$head You also have ${if (older.size == 1) "an older note" else "older notes"} about it: $l. Should I delete the older ${if (older.size == 1) "one" else "ones"}?")
        }
        // a note is silent
        if (w.toDo && k.days.any { it.kind == NoteDay.Kind.Day && !it.date.isBefore(today) }) return ask(Open.Remind(if (ta) "${w.text} நினைவூட்டு" else "remind me to " + w.text.replace(needs, "").replaceFirstChar { it.lowercase() }), "$head " + if (ta) "குறிப்பு சத்தம் எழுப்பாது. காலண்டரில் நினைவூட்டலும் சேர்க்கட்டுமா?" else "A note doesn't alert you. Should I also put a reminder in your calendar?")
        return Said(head).also { lastSaved = k.id to head }
    }

    private val number = Regex("\\b(?:number|no)\\b|நம்பர்|எண்", RegexOption.IGNORE_CASE)
    private val needs = Regex("^(?:that )?i (?:need|have|want|must|should|ought|got) ?(?:to )?", RegexOption.IGNORE_CASE)

    /** Whether [new] says something else about the same thing as [old]: "My exam moved to Feb 9" and "My exam is on Feb 2". */
    private fun corrects(new: String, old: String): Boolean {
        val a = NoteWords.subject(new); val b = NoteWords.subject(old)
        return a.isNotEmpty() && number.containsMatchIn(new) == number.containsMatchIn(old) && a.size == b.size && a.all { x -> b.any { NoteWords.same(x, it) } } && b.all { x -> a.any { NoteWords.same(x, it) } }
    }

    private val yes = Regex("^(?:yes|yeah|yep|yup|ya|ok|okay|sure|please do|do it|go ahead|delete(?: (?:it|them|that|all))?|ஆமா|ஆமாம்|ஆம்|சரி|ஓகே|aama|ama|seri|sari|நீக்கு|டெலீட்)(?:[ ,.]+(?:yes|please|do|it|that|them|all|delete|go|ahead|sure|thanks|you|can|remove|add|சரி|நீக்கு|நீக்கலாம்|நீக்குங்கள்|அழி|டெலீட்|பண்ணு|பண்ணுங்க|செய்|சேர்|சேருங்கள்|வை))*$", RegexOption.IGNORE_CASE)
    private val no = Regex("^(?:no|nope|nah|cancel|stop|leave it|never ?mind|keep(?: (?:it|them|both|all))?|not now|don['’]?t|no need|வேண்டாம்|இல்லை|இல்ல|விடு|venam|vendam|illa)(?:[ ,.]+(?:no|thanks|thank|you|keep|it|them|both|all|delete|leave|please|need|don['’]?t|வேண்டாம்|விடு))*$", RegexOption.IGNORE_CASE)
    private val order = listOf("first|1st|one|1|முதல்$TAIL|ஒன்று", "second|2nd|two|2|இரண்டாவது|ரெண்டாவது|இரண்டு", "third|3rd|three|3|மூன்றாவது|மூணாவது|மூன்று", "fourth|4th|four|4|நான்காவது|நாலாவது|நான்கு", "fifth|5th|five|5|ஐந்தாவது|அஞ்சாவது|ஐந்து").map { Regex("^(?:(?:the|number|no|note|delete|remove) )*(?:$it)(?: (?:one|note|please|ஐ|நோட்|குறிப்பு$TAIL))*$", RegexOption.IGNORE_CASE) }
    private val every = Regex("^(?:(?:delete|remove) )?(?:all|both|every one|everything)(?: (?:of (?:them|these)|please|three|four))*$|^(?:எல்லாம்|எல்லாத்தையும்|இரண்டையும்|அனைத்தையும்)(?: \\S+)?$", RegexOption.IGNORE_CASE)

    private fun answered(question: String, o: Open, now: PhoneNow, ta: Boolean): Said? {
        val q = question.trim().trimEnd('.', '!', '?', ' ')
        if (no.matches(q)) return Said(when (o) {
            is Open.Older -> if (ta) "சரி, இரண்டையும் வைத்திருக்கிறேன்." else "Okay, I'll keep them all."
            is Open.Remind -> if (ta) "சரி, குறிப்பு மட்டும் உள்ளது." else "Okay, only the note then."
            Open.What -> if (ta) "சரி." else "Okay, nothing is saved."
            else -> if (ta) "சரி, எதையும் நீக்கவில்லை." else "Okay, I haven't deleted anything."
        })
        fun delete(ids: List<Long>): Said {
            val gone = notes.all.filter { it.id in ids }
            notes.delete(ids)
            return Said(if (ta) (if (gone.size == 1) "நீக்கிவிட்டேன்: ${quote(gone[0].text)}." else "${gone.size} குறிப்புகளை நீக்கிவிட்டேன்.") else if (gone.size == 1) "Deleted: ${quote(gone[0].text)}." else "Deleted ${gone.size} notes.")
        }
        return when (o) {
            is Open.Remind -> if (yes.matches(q)) Said("", remind = o.wish) else null
            is Open.Older -> if (yes.matches(q)) delete(o.ids) else null
            is Open.All -> if (yes.matches(q) || every.matches(q)) delete(o.ids) else null
            is Open.Delete -> if (o.ids.size == 1) (if (yes.matches(q)) delete(o.ids) else null) else if (every.matches(q)) delete(o.ids) else order.indexOfFirst { it.matches(q) }.let { i -> o.ids.getOrNull(i)?.let { delete(listOf(it)) } }
            Open.What -> when (val w = NoteTalk.wish(q)) {
                null -> if (question.trim().endsWith("?") || q.length < 3 || NoteTalk.ask(q) != null) null else if (NoteTalk.isSecret(q)) secret(ta) else save(NoteTalk.Wish.Save(q.replaceFirstChar { it.uppercase() }), now, isTamil(q))
                is NoteTalk.Wish.Save -> save(w, now, isTamil(q))
                else -> null
            }
        }
    }

    private fun nothingKept(ta: Boolean) = if (ta) "நீங்கள் இதுவரை எதையும் நினைவில் வைக்கச் சொல்லவில்லை." else "You haven't asked me to remember anything yet. Say \u201cremember that\u2026\u201d and I'll keep it."
    private fun sure(k: Kept, ta: Boolean) = if (ta) "இந்தக் குறிப்பை நீக்கட்டுமா: ${quote(k.text)}? ஆம் அல்லது வேண்டாம் என்று சொல்லுங்கள்." else "Should I delete this note: ${quote(k.text)}? Say yes or no."

    private fun forget(about: String, saved: Long?, ta: Boolean): Said? {
        if (about.isEmpty()) return notes.all.firstOrNull { it.id == saved }?.let { ask(Open.Delete(listOf(it.id)), sure(it, ta)) }
        val terms = NoteWords.terms(about)
        val l = (if (terms.isEmpty()) emptyList() else notes.all.filter { k -> cover(terms, k) == 1.0 }.ifEmpty { notes.all.filter { cover(terms, it) >= 0.6 } }).take(5)
        return when {
            l.isEmpty() -> Said(if (ta) "${quote(about)} பற்றி என்னிடம் குறிப்பு எதுவும் இல்லை, அதனால் நீக்க எதுவும் இல்லை." else "I have no note about ${quote(about)}, so there is nothing to delete.")
            l.size == 1 -> ask(Open.Delete(listOf(l[0].id)), sure(l[0], ta))
            else -> ask(Open.Delete(l.map { it.id }), (if (ta) "எதை நீக்கட்டும்? எண்ணைச் சொல்லுங்கள், அல்லது எல்லாம், அல்லது வேண்டாம்." else "Which one should I delete? Say its number, or all, or no.") + l.mapIndexed { i, k -> "\n${i + 1}. ${quote(k.text)}" }.joinToString(""))
        }
    }

    private fun show(day: String, now: PhoneNow, ta: Boolean): Said {
        val today = today(now)
        if (notes.all.isEmpty()) return Said(nothingKept(ta))
        val asked = if (day.isEmpty()) null else NoteDates.find(day, today).firstOrNull()?.next(today)
        val l = if (asked == null) notes.all else notes.all.filter { k -> k.days.any { it.kind == NoteDay.Kind.Day && it.next(today) == asked } }
        if (l.isEmpty()) return Said(if (ta) "அந்த நாளுக்கு என்னிடம் குறிப்பு எதுவும் இல்லை." else "I have no note for ${NoteDates.long(NoteDay(day, asked!!), today, false)}.")
        val head = if (ta) (if (l.size == 1) "ஒரு குறிப்பு உள்ளது:" else "${l.size} குறிப்புகள் உள்ளன" + (if (l.size > SHOWN) ", புதிய $SHOWN இவை:" else ", புதியது முதலில்:"))
            else if (l.size == 1) "You asked me to remember one thing${if (asked != null) " for that day" else ""}:" else "You asked me to remember ${l.size} things${if (asked != null) " for that day" else ""}. " + if (l.size > SHOWN) "The newest $SHOWN:" else "The newest first:"
        return Said(head + l.take(SHOWN).mapIndexed { i, k -> "\n${i + 1}. " + line(k, today, now, ta) }.joinToString("") + if (l.size > SHOWN) (if (ta) "\nமற்றவை பக்க மெனுவில் Notes இல் உள்ளன." else "\nThe others are under Notes in the side menu.") else "")
    }

    // ---- questions ----

    private fun cover(terms: List<String>, k: Kept): Double { val has = NoteWords.every(k.text); return terms.count { t -> has.any { NoteWords.same(t, it) } } / terms.size.toDouble() }

    private val place = Regex("\\b(?:in|on|at|with|near|under|behind|inside|above|below|beside|next to|level|floor)\\b", RegexOption.IGNORE_CASE)
    /** "Every Saturday" is no single day, and still says when. */
    private val again = Regex("\\b(?:every|daily|weekly|monthly|(?:sun|mon|tues|wednes|thurs|fri|satur)days)\\b|ஒவ்வொரு|தோறும்|தினமும்", RegexOption.IGNORE_CASE)
    private val whose = listOf("birthday", "name", "blood", "address", "size", "age", "anniversary", "phone")
    private val possessor = Regex("([\\p{L}\\p{M}]+)['’]s\\b")

    /** The answer to [q] out of the notes, or null when none of them has it. */
    fun find(q: String, now: PhoneNow): Said? {
        if (notes.all.isEmpty()) return null
        val a = NoteTalk.ask(q) ?: return null
        val today = today(now); val ta = isTamil(q)
        var l = notes.all.filter { cover(a.terms, it) == 1.0 }
        // someone else's words, or an ordinary question that has one word in common with a note
        if (a.theOne && !a.own) l = l.filter { k -> if (a.whereIs) isTamil(k.text) || place.containsMatchIn(NoteDates.without(k.text)) else k.days.isNotEmpty() || again.containsMatchIn(k.text) }
        if (!a.own && a.terms.size < 2 && !a.theOne) return null
        // "my birthday" isn't Ravi's
        if (a.own && !a.sure) l = l.filter { k -> a.terms.none { t -> whose.any { NoteWords.same(t, it) } } || possessor.findAll(k.text).all { m -> a.terms.any { NoteWords.same(m.groupValues[1].lowercase(), it) } } }
        if (l.isEmpty() && a.own && a.terms.size > 2) l = notes.all.filter { cover(a.terms, it) >= 0.66 }
        // "my exam number" isn't answered by the exam's day
        if (a.number && l.isNotEmpty()) l = l.filter { k -> Regex("\\d").containsMatchIn(NoteDates.without(k.text)) }.ifEmpty { return if (a.own) nearest(l, today, now, ta) else null }
        if (a.whenIs) l = l.filter { it.days.isNotEmpty() }.ifEmpty { l }
        if (l.isEmpty()) {
            // "my physics exam", and a note about an exam: not the same perhaps, so it is said
            if (!a.own || !a.sure && !NoteTalk.onlyFromUser(q)) return null
            val thing = listOf(NoteTalk.ownThings(q).firstOrNull()?.last() ?: a.terms.last())
            return nearest(notes.all.filter { cover(a.terms, it) >= 0.5 && cover(thing, it) == 1.0 && (!a.whenIs || it.days.isNotEmpty()) }.ifEmpty { return null }, today, now, ta)
        }
        if (l.size == 1) {
            val k = l[0]
            return Said((if (ta) "நீங்கள் நினைவில் வைக்கச் சொன்னது: " else "You asked me to remember: ") + quote(k.text) + "." + days(k, today, ta, away = true) + " " + (if (ta) "இது ${on(k, now, true)}." else on(k, now, false).replaceFirstChar { it.uppercase() } + "."))
        }
        return Said((if (ta) "இதைப் பற்றி ${l.size} குறிப்புகள் உள்ளன, புதியது முதலில்:" else "You have ${l.size} notes about this, the newest first:") + l.take(SHOWN).mapIndexed { i, k -> "\n${i + 1}. " + line(k, today, now, ta) }.joinToString(""))
    }

    private fun nearest(l: List<Kept>, today: LocalDate, now: PhoneNow, ta: Boolean) = Said((if (ta) "சரியாக அதைப் பற்றிய குறிப்பு என்னிடம் இல்லை. நெருக்கமானது:" else "I have no note that says exactly that. The closest:") + l.take(3).joinToString("") { "\n- " + line(it, today, now, ta) })

    /** What is said when [q] can only be answered from a note, and there is none. [talked]: what was said in this chat before, where the answer may stand. */
    fun nothing(q: String, talked: List<String>): Said? {
        val a = NoteTalk.ask(q) ?: return null
        if ((!a.sure || NoteTalk.mayBeOrdinary(q)) && !NoteTalk.onlyFromUser(q)) return null
        val here = talked.flatMap { NoteWords.terms(it.take(4000)) }
        if (a.terms.any { t -> here.any { NoteWords.same(t, it) } }) return null
        return Said(if (isTamil(q)) "அதைப் பற்றி என்னிடம் குறிப்பு எதுவும் இல்லை, அதனால் ஊகித்துச் சொல்ல மாட்டேன்." else "I have no note about that, so I won't guess. Say \u201cremember that\u2026\u201d and I'll keep it for the next time.")
    }

    /** For a question that the model answers: the notes about what the user calls their own in it, like "my exam". First what the model reads, then what the chat shows. Null when there are none. */
    fun forModel(q: String, now: PhoneNow): Pair<String, List<String>>? {
        if (notes.all.isEmpty() || q.length > 400) return null
        val things = NoteTalk.ownThings(q).ifEmpty { return null }
        val today = today(now)
        val l = notes.all.filter { k -> things.any { cover(it, k) == 1.0 } }.take(3).ifEmpty { return null }
        return "\n\n(From my own notes. Use them only if they help: ${l.joinToString("; ") { k -> quote(k.text) + k.days.joinToString("") { " (${it.said} is ${NoteDates.long(it, today, false)}, ${NoteDates.away(it, today, false)})".replace(", )", ")") } + ", " + on(k, now, false) }}.)" to l.map { quote(it.text) + ", " + on(it, now, false) }
    }

    // ---- in words ----

    /** "saved on 26 December 2026" */
    private fun on(k: Kept, now: PhoneNow, ta: Boolean): String {
        val d = day(k.saved, now); val today = d == today(now)
        return if (ta) (if (today) "இன்று சேமித்தது" else "${NoteDates.short(d, true)} அன்று சேமித்தது") else if (today) "saved today" else "saved on ${NoteDates.short(d, false)}"
    }

    /** " That is Tuesday, 2 February 2027, in 38 days." With several days, each with its own words. */
    private fun days(k: Kept, today: LocalDate, ta: Boolean, away: Boolean): String {
        if (k.days.isEmpty()) return ""
        fun full(n: NoteDay) = NoteDates.long(n, today, ta) + NoteDates.away(n, today, ta).let { if (away && it.isNotEmpty()) ", $it" else "" }
        fun isOr(n: NoteDay) = if (NoteDates.isOver(n, today)) "was" else "is"
        if (k.days.size == 1) return k.days[0].let { n -> if (ta) " அது ${full(n)}." else " That ${isOr(n)} ${full(n)}." }
        return k.days.joinToString("") { n -> if (ta) " ${quote(n.said)}: ${full(n)}." else " ${n.said.replaceFirstChar { it.uppercase() }} ${isOr(n)} ${full(n)}." }
    }

    /** One note in a list: its words, its days and when it was saved. */
    private fun line(k: Kept, today: LocalDate, now: PhoneNow, ta: Boolean) = quote(k.text) + k.days.joinToString("") { n -> "; " + NoteDates.long(n, today, ta) + NoteDates.away(n, today, ta).let { if (it.isEmpty()) "" else ", $it" } } + " (${on(k, now, ta)})"

    companion object {
        const val SHOWN = 5
        private const val TAIL = "[\\p{L}\\p{M}]*"
        /** The days of a note in words for its line on the screen, or "". */
        fun daysOf(k: Kept, today: LocalDate) = k.days.joinToString("; ") { n -> NoteDates.long(n, today, false) + NoteDates.away(n, today, false).let { if (it.isEmpty()) "" else ", $it" } }
    }
}
