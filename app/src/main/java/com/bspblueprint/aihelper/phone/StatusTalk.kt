package com.bspblueprint.aihelper.phone

import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

/** The parts of an answer about the phone, shown under it: names with their values, and a bar for what is full or used. [batteryPage] adds a button to the phone's own page about the battery. */
data class StatusCard(val parts: List<Part>, val batteryPage: String? = null) {
    /** [bar] goes from 0 to 1. [low] marks a bar that needs something done. */
    data class Part(val title: String, val rows: List<Pair<String, String>>, val bar: Float? = null, val low: Boolean = false, val note: String = "")

    fun toJson(): JSONObject = JSONObject().put("page", batteryPage).put("parts", JSONArray().apply {
        parts.forEach { p -> put(JSONObject().put("title", p.title).put("bar", p.bar?.toDouble()).put("low", p.low).put("note", p.note).put("rows", JSONArray().apply { p.rows.forEach { (a, b) -> put(JSONArray().put(a).put(b)) } })) }
    })

    companion object {
        fun fromJson(o: JSONObject) = StatusCard(o.getJSONArray("parts").let { a -> (0 until a.length()).map { i ->
            val p = a.getJSONObject(i); val r = p.getJSONArray("rows")
            Part(p.getString("title"), (0 until r.length()).map { r.getJSONArray(it).let { x -> x.getString(0) to x.getString(1) } }, if (p.has("bar") && !p.isNull("bar")) p.getDouble("bar").toFloat() else null, p.optBoolean("low"), p.optString("note"))
        } }, if (o.has("page") && !o.isNull("page")) o.getString("page") else null)
    }
}

/** What an answer can be made of. [ownMemory] is the memory that Thunai itself has now, in bytes, and [processor] the name of the chip. */
data class StatusNow(val phone: PhoneNow, val battery: Battery, val ownMemory: Long? = null, val processor: String? = null)

/**
 * Questions about the battery, the storage and the memory of this phone, and about all of it together. They are answered with what the phone says at that moment, and no model is asked.
 * Like [ProcessorTalk], it takes a question only when every word of it is known here. So "how does a battery age?" or "how much RAM does a Raspberry Pi have?" goes to the model.
 */
object StatusTalk {
    enum class Ask { Level, Health, Heat, Storage, Ram, All }

    private fun words(s: String) = s.split(Regex("\\s+")).toSet()
    private val battery = words("battery batteries batery battry batteri bateri")
    private val charge = words("charge charging charged charger plugged")
    private val health = words("health healthy helth condition cycle cycles life voltage volt volts capacity wear aged old")
    private val heat = words("temperature temprature temperatures temp hot heat heated heating warm")
    private val storage = words("storage storages disk rom")
    private val space = words("space spaces")
    private val ram = words("ram rams")
    private val memory = words("memory memories memmory")
    private val phone = words("phone phones mobile mobiles device handset smartphone cellphone cell")
    private val info = words("status state info information informations infos detail details report reports summary overview specification specifications spec specs")
    private val processor = words("processor cpu chip chipset")
    /** Thunai itself. */
    private val self = words("thunai tunai app apps you your yourself")
    private val filler = words(
        "what whats what's which how many much is are was am the of in on at to for with inside a an and or also so then ok okay hey hi please this that my mine our its it it's i we can could does do did has have having use used uses using usage useage utilize utilizes " +
            "utilized utilizing utilise utilises utilised utilization utilisation consume consumes consumed consuming consumption occupy occupied occupies fill filled taken takes take free freed empty left remaining remain remains available availability full total overall size sizes percent percentage percentages " +
            "level levels number count type kind there here tell me show display give say read know want need see find check get let about right now current currently moment today just exactly them they these internal amount any low high good bad ok fine still yet all everything complete quick system " +
            "gb gigabytes gigabyte mb be by from its if whether other sir da pa plus both one more much's running",
    )
    private val vocabulary = battery + charge + health + heat + storage + space + ram + memory + phone + info + processor + self + filler

    // Tamil puts its endings on the word, so these are beginnings
    private val batteryTa = "பேட்டரி பாட்டரி பேட்டறி பேற்றரி பேட்ரி".split(' ')
    private val chargeTa = listOf("சார்ஜ", "சார்ஜி")
    private val healthTa = "ஹெல்த் ஹெல்த்து ஆரோக்கிய கண்டிஷன் கண்டிசன் ஆயுள்".split(' ')
    private val heatTa = "சூடு சூடா வெப்ப டெம்பரேச்சர் டெம்ப்ரேச்சர்".split(' ')
    private val storageTa = "ஸ்டோரேஜ ஸ்டோரேஜ் சேமிப்ப சேமிப்பு ஸ்டோரெஜ்".split(' ')
    private val spaceTa = "இடம் இடத்த ஸ்பேஸ்".split(' ')
    private val ramTa = "ரேம் ராம் ரேமி ரேமை".split(' ')
    private val memoryTa = "மெமரி மெமொரி நினைவக".split(' ')
    private val phoneTa = "போன ஃபோன மொபைல கைபேசி அலைபேசி கைப்பேசி".split(' ')
    private val infoTa = "நிலை ஸ்டேட்டஸ் ஸ்டேடஸ் விவர விபர தகவல் ரிப்போர்ட் ரிப்போட் அறிக்கை டீடெயில் டீட்டெயில்".split(' ')
    private val fillerTa = ("இந்த இது இதில் இதுல இதோட இதன் என் என்னோட என்னுடைய எனது என்ன எந்த எது எத்தனை எவ்வளவு எவ்ளோ எவ்வளோ எப்படி இருக்கு இருக்கிறது இருக்குது இருக்கா இருக்கும் இருக்க உள்ள உள்ளது மீதி மீதம் பாக்கி காலி காலியா காலியாக ஃப்ரீ ஃப்ரீயா பிரீ ப்ரீ ப்ரீயா யூஸ் ஆகுது ஆகி ஆகியிருக்கு ஆயிருக்கு ஆகுதா ஏறுது ஏறுதா " +
        "பயன்படுத்து பயன்படுத்துகிறது பயன்படுத்தி பயன்பாடு மொத்தம் மொத்த அளவு சைஸ் சதவீதம் பர்சன்ட் பர்சன்டேஜ் சொல்லு சொல்லுங்கள் சொல்லுங்க சொல் காட்டு காட்டுங்கள் காட்டுங்க பார் பாரு பாருங்க பார்த்து செக் பண்ணு பண்ணி பண்ணுங்க பண்ணுங்கள் எனக்கு கொஞ்சம் இப்போ இப்போது இப்ப தற்போது இன்னும் ல ஓட இல் ஆ தான் மற்றும் பற்றி பத்தி துணை முழு எல்லா நல்லா நல்ல").split(' ').toSet()
    private val latinTamil = words("intha indha inda enna ethana ethanai evlo evvalavu evvalvu la le oda iruku irukku irukka iruka irukuthu irukkuthu sollu sollunga en ennoda ennudaiya ipo ippo ippa pannu pannunga paaru eppadi epdi kaattu kaami meethi micham")

    private fun tokens(q: String) = Regex("[\\p{L}\\p{M}\\p{N}']+").findAll(q.lowercase().replace('’', '\'')).map { it.value.trim('\'').removeSuffix("'s") }.filter { it.isNotEmpty() }.toList()
    private fun List<String>.starts(w: String) = any { w.startsWith(it) }

    private const val OPENS = "(?:(?:please|tell me|can you tell me|hey|ok|okay|and|so)\\s+)*"
    /** "What is RAM?" asks what the word means. "What is battery health?" doesn't: it is how many people ask for theirs. */
    private val meaning = Regex("^$OPENS(?:what(?:'s| is| are)?|whats)\\s+(?:an?\\s+)?(?:battery|batteries|ram|rom|storage|memory|space|disk|disk space|storage space|charging|charger|charge|temperature|heat|voltage|volts?|internal (?:storage|memory)|(?:a )?(?:battery |charge |charging )+cycles?|phone|mobile|system|information|status)$")
    /** "How do I check …" is only about this phone when it says so: with Linux in mind it is another question. */
    private val howTo = Regex("\\bhow (?:do|does|did|to|can|could)\\b")
    private val howToCheck = Regex("\\bhow (?:do (?:i|we)|to|can (?:i|we)) (?:check|see|know|find|read|get)\\b.*\\b(?:my|this|phone|mobile)\\b")
    private val otherPhone = Regex("\\b(?:which|any|other|different|an?|all) (?:phones?|mobiles?|device|handset|smartphone|cellphone)\\b")
    /** "What is the use of RAM?", "What is a good battery temperature?", "What do you have in memory?" */
    private val general = Regex("\\b(?:uses? of|an? (?:good|bad|full|low|high)|in (?:the |your )?memory)\\b|\\b(?:types?|kinds?) of\\b(?!.*\\b(?:my|this|phone|mobile|i have)\\b)(?!.* (?:is|do i))")
    /** On a computer or a board these are asked about too, so they need a sign that the phone is meant. */
    private val thisOne = Regex("\\b(?:how much|my|this|is|enough)\\b")
    private val asksCharge = Regex("\\b(?:how much|how many|what|whats|is|percent|percentage|level|left|remaining|status|low|full|check|show|tell)\\b")

    /** What [q] asks about this phone, or nothing when it asks for something else. [names] are the phone's own ("realme", "Pixel 9a"). */
    fun asks(q: String, names: List<String> = emptyList()): Set<Ask> {
        if (q.length > 150 || '\n' in q.trim()) return emptySet()
        val all = tokens(q)
        if (all.isEmpty() || all.size > 28) return emptySet()
        val mine = names.flatMap(::tokens).toSet()
        val plain = all.joinToString(" ")
        val tamil = listOf(batteryTa, chargeTa, healthTa, heatTa, storageTa, spaceTa, ramTa, memoryTa, phoneTa, infoTa)
        fun known(w: String) = w in vocabulary || w in mine || w in latinTamil || w in fillerTa || tamil.any { it.starts(w) }
        if (!all.all(::known)) return emptySet()
        if (meaning.matches(plain) || howTo.containsMatchIn(plain) && !howToCheck.containsMatchIn(plain) && !Regex("\\bhow (?:do|does) (?:my|the) (?:phone|mobile|battery) .*\\b(?:have|use|used)\\b").containsMatchIn(plain)) return emptySet()
        if (general.containsMatchIn(plain)) return emptySet()
        if (otherPhone.containsMatchIn(plain) && all.none { it == "this" || it == "my" || it in mine }) return emptySet()

        fun has(set: Set<String>, ta: List<String> = emptyList()) = all.any { it in set || ta.starts(it) }
        val phones = has(phone - "device", phoneTa) || all.any { it in mine } || "device" in all && ("my" in all || "this" in all)
        val here = phones || thisOne.containsMatchIn(plain) || all.any { w -> w.any { it in '\u0B80'..'\u0BFF' } || w in latinTamil }
        val hasBattery = has(battery, batteryTa); val hasHealth = has(health, healthTa); val hasInfo = has(info, infoTa); val hasHeat = has(heat, heatTa)
        val asksThunai = has(self, listOf("துணை"))
        val found = mutableSetOf<Ask>()

        if (hasBattery) when {
            hasHeat && !hasHealth && !hasInfo -> found += Ask.Heat
            hasHealth || hasInfo || has(words("type kind report check")) && !has(charge + words("level percent percentage left remaining")) -> found += Ask.Health
            else -> found += Ask.Level
        } else if (has(charge, chargeTa)) {
            // "charge my phone" is no question
            if (all.any { chargeTa.starts(it) } || Regex("\\bcharg(?:ing|ed)\\b.*").containsMatchIn(plain) && plain != "charging" || asksCharge.containsMatchIn(plain)) found += if (Regex("\\bcycles?\\b").containsMatchIn(plain)) Ask.Health else Ask.Level
        } else if (hasHeat && phones) found += Ask.Heat

        val hasRam = has(ram, ramTa); val hasStorage = has(storage - "disk", storageTa) || "disk" in all && here || has(space, spaceTa) && ("disk" !in all || here)
        if (hasStorage) found += Ask.Storage
        if (hasRam) found += Ask.Ram
        if (has(memory, memoryTa) && !hasRam && !hasStorage && (here || "internal" in all) && !(asksThunai && !Regex("\\bhow much\\b").containsMatchIn(plain))) {
            if ("internal" in all) found += Ask.Storage
            // people say it for both
            else if (phones) found += listOf(Ask.Storage, Ask.Ram)
            else found += Ask.Ram
        }
        // how big the app and its models are is something else
        if (asksThunai && found.any { it != Ask.Ram } && !phones && !hasBattery) return emptySet()
        if (found.isEmpty()) {
            if (!phones) return emptySet()
            if (hasInfo || hasHealth && !has(words("old life voltage volt volts capacity cycle cycles wear aged"))) return setOf(Ask.All)
            if ("full" in all) return setOf(Ask.Storage)
            return emptySet()
        }
        return if (has(processor) || found.containsAll(listOf(Ask.Storage, Ask.Ram)) && (Ask.Level in found || Ask.Health in found)) setOf(Ask.All) else found
    }

    // ---------- the answers ----------

    /** "20.5 GB", and "128 GB" for a round number. */
    fun gb(bytes: Long) = String.format(Locale.ENGLISH, "%.1f", bytes / 1e9).removeSuffix(".0") + " GB"
    /** Total less free, as they are written: "5.2 GB, 3.4 GB free" has 1.8 GB used. */
    private fun used(total: Long, free: Long) = gb((Math.round(total / 1e8) - Math.round(free / 1e8)).coerceAtLeast(0) * 100_000_000)
    private fun celsius(c: Double) = String.format(Locale.ENGLISH, "%.1f", c).removeSuffix(".0") + " °C"
    private fun volts(v: Double) = String.format(Locale.ENGLISH, "%.2f V", v)
    private fun mah(n: Int) = String.format(Locale.ENGLISH, "%,d mAh", n)

    fun text(asks: Set<Ask>, now: StatusNow, tamil: Boolean): String = asks.sorted().joinToString(" ") { if (tamil) sayTa(it, now) else say(it, now) }

    private fun low(b: Battery) = b.level != null && b.level < Battery.LOW && !b.plugged

    /** "charging from the charger" */
    private fun charging(b: Battery): String {
        val by = when (b.plug) { Battery.Plug.Usb -> " by USB"; Battery.Plug.Wireless -> " wirelessly"; Battery.Plug.Dock -> " on a dock"; Battery.Plug.Charger -> " from the charger"; null -> "" }
        return when (b.state) { Battery.State.Charging -> "charging$by"; Battery.State.Full -> "full"; Battery.State.Paused -> "plugged in, but not charging now"; Battery.State.Unplugged -> "not charging" }
    }

    fun level(b: Battery): String = when {
        b.level == null -> "The phone doesn't tell its battery level."
        b.state == Battery.State.Charging -> "The battery is at ${b.level}% and ${charging(b)}."
        b.state == Battery.State.Full -> "The battery is full, at ${b.level}%. You can unplug the phone."
        b.state == Battery.State.Paused -> "The battery is at ${b.level}%. It is plugged in, but it isn't charging now."
        else -> "The battery is at ${b.level}%, not charging." + if (low(b)) " That is low, so please charge it now." else ""
    }

    private fun condition(c: Battery.Condition) = when (c) {
        Battery.Condition.Good -> "good"; Battery.Condition.Hot -> "too hot"; Battery.Condition.Cold -> "too cold"; Battery.Condition.Dead -> "worn out"; Battery.Condition.OverVoltage -> "voltage too high"; Battery.Condition.Failure -> "faulty"
    }

    private fun say(a: Ask, now: StatusNow): String {
        val b = now.battery; val p = now.phone
        return when (a) {
            Ask.Level -> level(b)
            Ask.Heat -> b.celsius?.let { "The battery is at ${celsius(it)}." + (if (it >= 45) " That is hot: stop heavy apps, and unplug the charger until it cools down." else if (it >= 40) " That is warm." else " That is normal.") + " The phone tells apps only this temperature." } ?: "This phone doesn't tell its temperature."
            Ask.Health -> listOfNotNull(
                b.condition?.let { "Android says that the battery's condition is ${condition(it)}." } ?: "This phone doesn't tell the condition of its battery.",
                b.health?.let { "It can hold $it% of what it held when it was new." }
                    ?: b.holds?.let { "By my estimate it can hold about ${it.percent}% of what it held when it was new. That is worked out, not measured." },
                b.cycles?.let { "It has been charged for about $it full ${if (it == 1) "cycle" else "cycles"}." },
                b.level?.let { "It is at $it%, ${charging(b)}" + (b.celsius?.let { c -> ", at ${celsius(c)}" } ?: "") + "." },
                if (low(b)) "Please charge it now." else null,
                if (b.health == null && b.holds == null) "How much it has aged isn't told to apps. The phone's own battery page may show it." else null,
            ).joinToString(" ")
            Ask.Storage -> if (p.storage == null || p.freeStorage == null) "This phone doesn't tell its storage." else "Storage: ${used(p.storage, p.freeStorage)} of ${gb(p.storage)} is used, and ${gb(p.freeStorage)} is free."
            Ask.Ram -> if (p.memory == null || p.freeMemory == null) "This phone doesn't tell its memory." else "RAM: ${used(p.memory, p.freeMemory)} of ${gb(p.memory)} is used, and ${gb(p.freeMemory)} is free." +
                (now.ownMemory?.let { " I use ${gb(it)} myself now." } ?: "") + " Android keeps RAM busy on purpose, so that apps open faster."
            Ask.All -> listOfNotNull(
                "This phone is a ${p.model} with Android ${p.android}.", level(b),
                if (p.storage == null || p.freeStorage == null) null else "${gb(p.freeStorage)} of ${gb(p.storage)} storage is free.",
                if (p.memory == null || p.freeMemory == null) null else "${gb(p.freeMemory)} of ${gb(p.memory)} RAM is free.",
                if (p.network == null) "It has no internet now." else "It is online over ${p.network}.",
            ).joinToString(" ")
        }
    }

    /** What stands under the answer. Null when the answer already says it all. */
    fun card(asks: Set<Ask>, now: StatusNow, tamil: Boolean): StatusCard? {
        val all = Ask.All in asks
        val parts = listOfNotNull(if (all) phonePart(now, tamil) else null, if (all || Ask.Health in asks) batteryPart(now.battery, tamil) else null, if (all || Ask.Storage in asks) storagePart(now.phone, tamil) else null, if (all || Ask.Ram in asks) ramPart(now, tamil) else null)
        return if (parts.isEmpty()) null else StatusCard(parts, if (all || Ask.Health in asks) (if (tamil) "போனின் பேட்டரி பக்கத்தைத் திற" else "Open the phone's battery page") else null)
    }

    private fun phonePart(now: StatusNow, ta: Boolean) = StatusCard.Part(if (ta) "போன்" else "Phone", listOfNotNull(
        (if (ta) "மாடல்" else "Model") to now.phone.model, "Android" to now.phone.android, now.processor?.let { "Processor" to it },
        (if (ta) "இணையம்" else "Internet") to (now.phone.network ?: if (ta) "இல்லை" else "None now"),
    ))

    private fun batteryPart(b: Battery, ta: Boolean): StatusCard.Part {
        val state = when (b.state) {
            Battery.State.Charging -> (if (ta) "ஆம், " else "Yes, ") + when (b.plug) { Battery.Plug.Usb -> "USB"; Battery.Plug.Wireless -> if (ta) "வயர்லெஸ்" else "wireless"; Battery.Plug.Dock -> "dock"; Battery.Plug.Charger -> if (ta) "சார்ஜர்" else "charger"; null -> if (ta) "ஏறுகிறது" else "plugged in" }
            Battery.State.Full -> if (ta) "முழுவதும் ஏறிவிட்டது" else "Full"
            Battery.State.Paused -> if (ta) "இணைக்கப்பட்டுள்ளது, ஏறவில்லை" else "Plugged in, but paused"
            Battery.State.Unplugged -> if (ta) "இல்லை" else "No"
        }
        val held = if (ta) "ஆரோக்கியம்" else "Health"
        val rows = listOfNotNull(
            b.level?.let { (if (ta) "அளவு" else "Level") to "$it%" }, (if (ta) "சார்ஜ் ஆகிறதா" else "Charging") to state,
            b.condition?.let { (if (ta) "நிலை" else "Condition") to if (ta) conditionTa(it) else condition(it).replaceFirstChar(Char::uppercase) },
            b.health?.let { held to "$it%" } ?: b.holds?.let { held to if (ta) "சுமார் ${it.percent}% (மதிப்பீடு)" else "About ${it.percent}% (estimate)" },
            b.cycles?.let { (if (ta) "சார்ஜ் சுழற்சிகள்" else "Charge cycles") to "$it" }, b.celsius?.let { (if (ta) "வெப்பநிலை" else "Temperature") to celsius(it) },
            b.volts?.let { (if (ta) "மின்னழுத்தம்" else "Voltage") to volts(it) }, b.type?.let { (if (ta) "வகை" else "Type") to it },
        )
        val note = listOfNotNull(
            if (b.condition != Battery.Condition.Good) null else if (ta) "\u201cநல்ல நிலை\u201d என்றால் Android பழுது எதையும் காணவில்லை. பேட்டரி எவ்வளவு பழசாகிவிட்டது என்பதை அது சொல்லாது." else "\u201cGood\u201d means that Android sees no fault. It doesn't say how much the battery has aged.",
            b.holds?.let { if (ta) "மதிப்பீடு: இப்போது தாங்குவது சுமார் ${mah(it.mah)}, புதியதில் ${mah(it.newMah)}. இது அளந்த எண் அல்ல, தோராயமானது." else "The estimate: it holds about ${mah(it.mah)} now, and held ${mah(it.newMah)} when new. It isn't a measurement, so take it as a rough number." },
            if (b.health != null || b.holds != null) null else if (ta) "பேட்டரி எவ்வளவு பழசாகிவிட்டது என்பதை இந்த போன் ஆப்களுக்குச் சொல்வதில்லை." else "This phone doesn't tell apps how much the battery has aged.",
        ).joinToString(" ")
        return StatusCard.Part(if (ta) "பேட்டரி" else "Battery", rows, b.level?.let { it / 100f }, low(b), note)
    }

    private fun rows(total: Long, free: Long, ta: Boolean) = listOf((if (ta) "மொத்தம்" else "Total") to gb(total), (if (ta) "பயன்பாட்டில்" else "Used") to "${used(total, free)} (${Math.round((total - free) * 100.0 / total.coerceAtLeast(1))}%)", (if (ta) "காலி" else "Free") to gb(free))
    private fun storagePart(p: PhoneNow, ta: Boolean): StatusCard.Part? {
        val total = p.storage ?: return null; val free = p.freeStorage ?: return null
        val full = free < total / 20
        return StatusCard.Part(if (ta) "ஸ்டோரேஜ்" else "Storage", rows(total, free, ta), 1f - free.toFloat() / total.coerceAtLeast(1), full, if (!full) "" else if (ta) "கிட்டத்தட்ட நிரம்பிவிட்டது." else "It is almost full.")
    }
    private fun ramPart(now: StatusNow, ta: Boolean): StatusCard.Part? {
        val total = now.phone.memory ?: return null; val free = now.phone.freeMemory ?: return null
        return StatusCard.Part("RAM", rows(total, free, ta) + listOfNotNull(now.ownMemory?.let { (if (ta) "துணை பயன்படுத்துவது" else "Thunai itself") to gb(it) }), 1f - free.toFloat() / total.coerceAtLeast(1), false,
            if (ta) "ஆப்கள் வேகமாகத் திறக்க, Android வேண்டுமென்றே RAM-ஐ நிரப்பி வைக்கும்." else "Android keeps RAM busy on purpose, so that apps open faster. A high number is normal.")
    }

    // ---------- in Tamil ----------

    private fun conditionTa(c: Battery.Condition) = when (c) {
        Battery.Condition.Good -> "நல்ல நிலை"; Battery.Condition.Hot -> "அதிக சூடு"; Battery.Condition.Cold -> "அதிக குளிர்"; Battery.Condition.Dead -> "தேய்ந்துவிட்டது"; Battery.Condition.OverVoltage -> "மின்னழுத்தம் அதிகம்"; Battery.Condition.Failure -> "பழுது"
    }
    private fun levelTa(b: Battery): String = when {
        b.level == null -> "பேட்டரி அளவை இந்த போன் சொல்லவில்லை."
        b.state == Battery.State.Charging -> "பேட்டரி ${b.level}% இருக்கிறது, சார்ஜ் ஆகிறது."
        b.state == Battery.State.Full -> "பேட்டரி முழுவதும் சார்ஜ் ஆகிவிட்டது, ${b.level}%."
        b.state == Battery.State.Paused -> "பேட்டரி ${b.level}% இருக்கிறது. சார்ஜர் இணைக்கப்பட்டுள்ளது, ஆனால் இப்போது சார்ஜ் ஏறவில்லை."
        else -> "பேட்டரி ${b.level}% இருக்கிறது, சார்ஜ் ஆகவில்லை." + if (low(b)) " இது மிகக் குறைவு, இப்போதே சார்ஜ் செய்யுங்கள்." else ""
    }
    private fun sayTa(a: Ask, now: StatusNow): String {
        val b = now.battery; val p = now.phone
        return when (a) {
            Ask.Level -> levelTa(b)
            Ask.Heat -> b.celsius?.let { "பேட்டரி வெப்பநிலை ${celsius(it)}." + if (it >= 45) " இது அதிக சூடு. கனமான ஆப்களை மூடி, ஆறும் வரை சார்ஜரைக் கழற்றுங்கள்." else if (it >= 40) " கொஞ்சம் சூடாக இருக்கிறது." else " இது இயல்பானது." } ?: "இந்த போன் அதன் வெப்பநிலையைச் சொல்லவில்லை."
            Ask.Health -> listOfNotNull(
                b.condition?.let { "Android சொல்லும் பேட்டரி நிலை: ${conditionTa(it)}." } ?: "பேட்டரியின் நிலையை இந்த போன் சொல்லவில்லை.",
                b.health?.let { "புதிதாக இருந்தபோது உள்ளதில் $it% சார்ஜை இது தாங்கும்." } ?: b.holds?.let { "என் மதிப்பீட்டில், புதிதாக இருந்தபோது உள்ளதில் சுமார் ${it.percent}% சார்ஜை இது தாங்கும். இது கணக்கிட்டது, அளந்தது அல்ல." },
                b.cycles?.let { "இதுவரை சுமார் $it முழு சார்ஜ் சுழற்சிகள்." }, levelTa(b), b.celsius?.let { "வெப்பநிலை ${celsius(it)}." },
                if (b.health == null && b.holds == null) "எவ்வளவு பழசாகிவிட்டது என்பதை போன் ஆப்களுக்குச் சொல்வதில்லை. போனின் பேட்டரி பக்கத்தில் இருக்கலாம்." else null,
            ).joinToString(" ")
            Ask.Storage -> if (p.storage == null || p.freeStorage == null) "இந்த போன் அதன் ஸ்டோரேஜ் அளவைச் சொல்லவில்லை." else "ஸ்டோரேஜ்: மொத்தம் ${gb(p.storage)}, பயன்பாட்டில் ${used(p.storage, p.freeStorage)}, காலி ${gb(p.freeStorage)}."
            Ask.Ram -> if (p.memory == null || p.freeMemory == null) "இந்த போன் அதன் RAM அளவைச் சொல்லவில்லை." else "RAM: மொத்தம் ${gb(p.memory)}, பயன்பாட்டில் ${used(p.memory, p.freeMemory)}, காலி ${gb(p.freeMemory)}." +
                (now.ownMemory?.let { " நான் இப்போது ${gb(it)} பயன்படுத்துகிறேன்." } ?: "") + " ஆப்கள் வேகமாகத் திறக்க, Android வேண்டுமென்றே RAM-ஐ நிரப்பி வைக்கும்."
            Ask.All -> listOfNotNull(
                "இந்த போன் ${p.model}, Android ${p.android}.", levelTa(b),
                if (p.storage == null || p.freeStorage == null) null else "ஸ்டோரேஜ் ${gb(p.storage)}-இல் ${gb(p.freeStorage)} காலி.", if (p.memory == null || p.freeMemory == null) null else "RAM ${gb(p.memory)}-இல் ${gb(p.freeMemory)} காலி.",
                if (p.network == null) "இப்போது இணையம் இல்லை." else "இணையம் இருக்கிறது.",
            ).joinToString(" ")
        }
    }
}
