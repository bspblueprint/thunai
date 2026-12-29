package com.bspblueprint.aihelper.daily

import android.content.Context
import android.provider.Settings
import com.bspblueprint.aihelper.maths.Tutor
import com.bspblueprint.aihelper.phone.CalendarTalk
import com.bspblueprint.aihelper.phone.PhoneNow
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The small things of a day that need no model: sums, lists, the torch and the volume, and the dialer. It understands with plain rules, does the one step on the phone, and says what was done.
 * What came from the lists or the contacts goes to no model, no website and no log.
 */
class Daily(private val app: Context) {
    val lists = Lists(File(app.filesDir, "lists.json"))
    private var trial = Lists(null)
    private val contacts = Contacts(app)
    private val phone = PhoneControl(app)
    /** The contacts, if they may be read. They only help to tell which name was heard. */
    fun contactsIfAllowed() = if (contacts.allowed()) contacts.all() else emptyList()

    /** How it is just now. [testing]: only say what it would be, with made-up lists and contacts. [last]: what was said last in the chat, and [sent] what the model sees of it. */
    class Here(val testing: Boolean, val onScreen: Boolean, val last: String?, val sent: String?, val earlier: List<String>, val now: suspend () -> PhoneNow, val mayReadContacts: suspend (why: String) -> Boolean)
    /** [sent] is what the model gets in place of [text]. [leaves]: another app is in front now, where a live chat would listen to a call. */
    class Said(val text: String, val sent: String? = null, val leaves: Boolean = false)

    // what still needs an answer. It counts only right after its question
    private var asked: String? = null
    private var loan: DailySums.Loan? = null
    private var call: CallTalk.Pending? = null
    private var which: Pair<String, List<DailyList.Item>>? = null
    private var clearing: String? = null
    private var lastList: String? = null
    private var worked: Pair<String, DailySums.Loan>? = null

    /** The loan that [answer] was worked out for, when it is the last thing that was said. */
    fun loanBehind(answer: String?) = worked?.takeIf { it.first == answer }?.second

    /** Does what [q] asks for, or gives null when it is something else. */
    suspend fun answer(q: String, here: Here): Said? {
        val open = asked != null && asked == here.last
        val loan = loan.takeIf { open }; val call = call.takeIf { open }; val which = which.takeIf { open }; val clearing = clearing.takeIf { open }
        asked = null; this.loan = null; this.call = null; this.which = null; this.clearing = null
        if (here.testing && here.last == null) trial = Lists(null)
        val lists = lists(here)
        val tamil = q.any { it in '\u0B80'..'\u0BFF' }
        if (call != null) when (val a = CallTalk.answer(q, call)) { CallTalk.Answer.No -> return Said(okay(tamil), CONTACTS); is CallTalk.Answer.Who -> return dial(a.who.name, a.who.number, tamil || call.wish.tamil, here); null -> Unit }
        if (which != null) which.second.filter { ListTalk.matches(q.trim().trimEnd('.', '!', '?'), DailyList("", listOf(it))).isNotEmpty() }.singleOrNull()?.let { lists.remove(which.first, listOf(it)); return list(ListTalk.removed(which.first, listOf(it.text), emptyList(), tamil)) }
        if (clearing != null) { if (YES.matches(q.trim())) { lists.clear(clearing); return list(ListTalk.cleared(clearing, tamil)) }; if (NO.matches(q.trim())) return list(okay(tamil)) }
        if (loan != null || SUM.containsMatchIn(q) && !Tutor.wantsSteps(q)) when (val s = DailySums.step(q, here.now(), loan)) { is DailySums.Step.Say -> { s.loan?.let { worked = s.text to it }; return Said(s.text) }; is DailySums.Step.Ask -> { this.loan = s.loan; asked = s.text; return Said(s.text) }; null -> Unit }
        ListTalk.wish(q, lists.names(), recent = here.sent == LISTS, technical = here.earlier.takeLast(3).any { CODE.containsMatchIn(it) })?.let { return list(it, lists, here) }
        CallTalk.wish(q)?.let { return call(it, here) }
        return PhoneTalk.wish(q)?.let { control(it, here) }
    }

    private fun lists(here: Here) = if (here.testing) trial else lists
    // the same steps for what the model picked out of free wording, see Agent
    fun run(d: ListTalk.Do, here: Here) = list(d, lists(here), here)
    suspend fun run(w: CallTalk.Wish, here: Here) = call(w, here)
    suspend fun run(d: PhoneTalk.Do, here: Here) = control(d, here)

    /** Before "Should I add milk?": what of [d] isn't on the list yet, and what to say about the rest, or null. */
    fun unlisted(d: ListTalk.Do.Add, here: Here): Pair<ListTalk.Do.Add?, Said?> {
        val lists = lists(here); val name = d.list?.let { ListTalk.find(it, lists.names()) ?: it } ?: usual(lists, here)
        val l = lists.find(name) ?: return d to null
        val (had, new) = d.items.partition { i -> ListTalk.matches(i, l).any { !it.done } }
        if (had.isEmpty()) return d to null
        lastList = l.name
        return new.takeIf { it.isNotEmpty() }?.let { d.copy(items = it) } to list(ListTalk.added(l.name, emptyList(), had, false, d.tamil))
    }
    /** "My list" is the one the talk was about, or else the only one. */
    private fun usual(lists: Lists, here: Here) = lastList?.takeIf { here.sent == LISTS && it in lists.names() } ?: lists.names().singleOrNull() ?: ListTalk.SHOPPING

    private fun okay(tamil: Boolean) = if (tamil) "சரி, எதையும் மாற்றவில்லை." else "Okay, I left it as it is."
    private fun list(text: String) = Said(text, LISTS)

    private fun list(d: ListTalk.Do, lists: Lists, here: Here): Said {
        val ta = d.tamil
        val named = when (d) { is ListTalk.Do.Add -> d.list; is ListTalk.Do.Remove -> d.list; is ListTalk.Do.Read -> d.list; is ListTalk.Do.Clear -> d.list; is ListTalk.Do.Has -> d.list; is ListTalk.Do.New -> d.list }
        val known = named?.let { ListTalk.find(it, lists.names()) }
        val name = known ?: named ?: usual(lists, here)
        if (named != null && known == null && d !is ListTalk.Do.Add && d !is ListTalk.Do.New) return list(if (lists.names().isEmpty()) ListTalk.read(emptyList(), ta) else ListTalk.noList(named, ta))
        if (name.isNotEmpty()) lastList = name
        return list(when (d) {
            is ListTalk.Do.Add -> { val isNew = lists.find(name) == null; val (new, had) = lists.add(name, d.items); ListTalk.added(name, new, had, isNew, ta) }
            is ListTalk.Do.New -> { val there = lists.find(name) != null; if (!there && name.isNotEmpty()) lists.add(name, emptyList()); ListTalk.made(name, there) }
            is ListTalk.Do.Read -> if (named == null && lists.names().size > 1) ListTalk.read(lists.all.filter { it.open.isNotEmpty() }.ifEmpty { lists.all.take(1) }, ta) else ListTalk.read(listOfNotNull(lists.find(name)), ta)
            is ListTalk.Do.Has -> {
                // without a name, the list that has it
                val l = lists.find(name).takeIf { l -> named != null || l != null && d.items.any { ListTalk.matches(it, l).isNotEmpty() } } ?: lists.all.firstOrNull { x -> d.items.any { ListTalk.matches(it, x).isNotEmpty() } } ?: lists.find(name)
                if (l == null) ListTalk.read(emptyList(), ta) else {
                    lastList = l.name
                    val there = d.items.associateWith { ListTalk.matches(it, l) }
                    ListTalk.has(l.name, there.filter { (_, f) -> f.any { !it.done } }.keys.toList(), there.filter { (_, f) -> f.isNotEmpty() && f.all { it.done } }.keys.toList(), there.filter { it.value.isEmpty() }.keys.toList(), ta)
                }
            }
            is ListTalk.Do.Clear -> { val l = lists.find(name)
                if (l == null || l.items.isEmpty()) ListTalk.read(listOfNotNull(l), ta) else if (d.sure) { lists.clear(name); ListTalk.cleared(name, ta) } else ListTalk.askClear(l, ta).also { clearing = name; asked = it } }
            is ListTalk.Do.Remove -> {
                // without a name, the list that has it
                val l = lists.find(name).takeIf { l -> named != null || l != null && d.items.any { ListTalk.matches(it, l).isNotEmpty() } } ?: lists.all.firstOrNull { x -> d.items.any { ListTalk.matches(it, x).isNotEmpty() } } ?: lists.find(name)
                if (l == null) ListTalk.read(lists.all, ta) else {
                    lastList = l.name
                    val found = d.items.associateWith { ListTalk.matches(it, l) }
                    val several = found.entries.firstOrNull { it.value.size > 1 }
                    if (several != null && d.items.size == 1) ListTalk.which(several.key, several.value.map { it.text }, ta).also { which = l.name to several.value; asked = it }
                    else {
                        val gone = found.values.filter { it.size == 1 }.map { it[0] }; lists.remove(l.name, gone)
                        ListTalk.removed(l.name, gone.map { it.text }, found.filter { it.value.size != 1 }.keys.toList(), ta)
                    }
                }
            }
        })
    }

    private suspend fun call(w: CallTalk.Wish, here: Here): Said {
        fun said(t: String) = Said(t, CONTACTS)
        w.number?.let { return dial(w.name, it, w.tamil, here) }
        if (!here.testing && !contacts.allowed()) { if (!here.onScreen) return said(CallTalk.behind(w.tamil)); if (!here.mayReadContacts(CallTalk.why(w.tamil))) return said(CallTalk.notAllowed(w.tamil)) }
        val all = if (here.testing) Contacts.MADE_UP else withContext(Dispatchers.IO) { contacts.all() }
        return when (val f = withContext(Dispatchers.Default) { CallTalk.find(w, all) }) {
            is CallTalk.Found.One -> dial(f.who.name, f.who.number, w.tamil, here)
            is CallTalk.Found.Ask -> CallTalk.ask(f, w.tamil).let { call = CallTalk.Pending(w, f.among); asked = it; said(it) }
            is CallTalk.Found.Many -> said(CallTalk.many(w.name, f.count, w.tamil))
            CallTalk.Found.None -> said(CallTalk.none(w.name, w.tamil))
        }
    }

    private fun dial(name: String, number: String, tamil: Boolean, here: Here): Said {
        if (!here.testing) {
            if (!here.onScreen && !Settings.canDrawOverlays(app)) return Said(CallTalk.behind(tamil), CONTACTS)
            if (!contacts.dial(number)) return Said(CallTalk.refused(tamil), CONTACTS)
        }
        return Said(CallTalk.opened(name, number, tamil), CONTACTS, leaves = !here.testing)
    }

    private suspend fun control(d: PhoneTalk.Do, here: Here): Said = Said(when (d) {
        is PhoneTalk.Do.Torch -> PhoneTalk.torch(d.on, if (here.testing) PhoneTalk.Result.Done else phone.torch(d.on), d.tamil)
        is PhoneTalk.Do.Volume -> PhoneTalk.volume(if (here.testing) d.percent ?: 50 else phone.volume(d.up, d.percent), d.tamil)
        is PhoneTalk.Do.Mute -> PhoneTalk.muted(d.on, if (here.testing) 50 else phone.mute(d.on), d.tamil)
        is PhoneTalk.Do.Open -> PhoneTalk.open(d.page, if (here.testing) PhoneTalk.Result.Done else phone.open(d.page, here.onScreen), d.tamil)
    })

    companion object {
        /** What the model gets in place of what was said about lists and contacts. */
        const val LISTS = "(I kept or read one of your lists here. What is on it isn't shown to me. For it, ask me: What's on my shopping list?)"
        const val CONTACTS = "(I looked for a contact and opened the phone's dialer here. Contacts aren't shown to me.)"
        /** These answers came from what is the user's own: they aren't said with a voice from the internet, and don't go with a question to a website. */
        val PRIVATE = setOf(CalendarTalk.UNSEEN, LISTS, CONTACTS)
        fun isPrivate(sent: String?) = sent != null && PRIVATE.any { it in sent }
        private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
        private val YES = r("^(?:yes|yeah|yep|ok|okay|sure|do it|please do|yes please|clear it|ஆமா|ஆமாம்|ஆம்|சரி|ஓகே)[ .!,]*(?:please|clear it|do it)?[ .!]*$")
        private val NO = r("^(?:no|nope|don't|do not|cancel|stop|leave it|never ?mind|வேண்டாம்|இல்லை|இல்ல|விடு)[ .!,]*(?:thanks|thank you|leave it|don't)?[ .!]*$")
        /** Cheap, for every question: a sum has a number, or asks how many. */
        private val SUM = r("\\d|\\b(?:emi|how many|split|convert|half|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|\\w+teen|twenty|thirty|forty|fifty|sixty|seventy|eighty|ninety|hundred|thousand|lakhs?|crores?|christmas|days?|when is|${DailySums.feastNames})\\b|[\u0B80-\u0BFF]")
        private val CODE = r("\\b(?:linux|kernel|code|python|java|kotlin|c\\+\\+|function|driver|array|struct|class|pointer|loop|script|variable|algorithm|program)\\b")
    }
}
