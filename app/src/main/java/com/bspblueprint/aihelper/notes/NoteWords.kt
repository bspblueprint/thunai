package com.bspblueprint.aihelper.notes

/**
 * Compares the words of a question with the words of a note, across small differences ("parked", "parking") and between English and Tamil: everyday words by a
 * list, and names and borrowed words by their sound ("Kavitha" and "கவிதா", "insurance" and "இன்சூரன்ஸ்"). A plain rule, free of Android.
 */
object NoteWords {
    private fun set(s: String) = s.split(' ').toSet()

    private val small = set(
        "the a an is are was were be been am to of and or in on at for with by from as if so but it its this that these those there here i me my mine we us our ours you your yours he she they his her their " +
            "what when where which who whom whose why how do does did done has have had will would can could should shall may might must please tell say said know remember remembered note notes noted ask asked told save saved " +
            "s m re ve ll d t not no yes any some about also just now then than too very much many more most less long old far time date day days week weeks month months year years hour hours minute minutes " +
            "today tomorrow yesterday tonight next last coming upcoming every each morning afternoon evening night noon am pm oclock clock until till left remaining thing things something anything ever still already again exactly current currently details detail info information hey ok okay thunai thanks thank " +
            "என் என்னோட என்னுடைய எனக்கு என்னை என்ன நான் நாங்கள் நாங்க எங்கள் எங்களோட எங்க எங்கே எங்கு நம்ம நம்முடைய நீ நீங்கள் உனக்கு உங்களுக்கு அது இது அந்த இந்த ஒரு எப்போ எப்போது எப்ப எப்பொழுது எப்படி யார் யாரு எத்தனை எவ்வளவு எந்த எது ஏது என்னென்ன எல்லாம் எல்லா பற்றி பத்தி " +
            "என்று என்னைக்கு என்னிக்கு என்றைக்கு இருக்கு இருக்கிறது இருக்குது இருக்கா உள்ளது இருந்தது வருது வரும் வருகிறது வரப்போகுது நடக்கும் நடக்குது ஆகும் சொல்லு சொல்லுங்க சொல்லுங்கள் சொன்னேன் சொன்ன தேதி நாள் நேரம் மணி மணிக்கு கிழமை ஞாபகம் ஞாபகத்தில் நினைவு நினைவில் குறிப்பு இன்று இன்னைக்கு இன்னிக்கு நாளை நாளைக்கு நேற்று நேத்து அன்று அன்னைக்கு காலை மாலை மதியம் இரவு வேண்டும் வேணும் தான் கூட மற்றும் ல இல் க்கு கிட்ட கிட்டே யார்கிட்ட யாரிடம் இடம் அப்புறம்",
    )
    /** What is asked about something, rather than the thing itself. These count only when nothing else is left. */
    private val weak = set("need pay paid paying go going get got getting come comes coming start starts end ends due keep kept keeping put park parked parking leave leaves meet buy bought take took give gave gone happen happens scheduled planned booked set number no many cost costs spend spent work works expire expires be use used போக போகணும் பண்ண செய்ய கட்ட கட்டணும் வாங்க வைத்தேன் வச்சேன் வெச்சேன் நிறுத்தினேன் நம்பர் எண்")
    /** Words for a change, in a note that takes the place of an older one. */
    private val change = set("moved changed shifted postponed preponed rescheduled new updated actually instead only already final confirmed again rather மாறிடுச்சு மாறிவிட்டது மாற்றப்பட்டது மாத்திட்டாங்க புதிய தள்ளிப்போச்சு")

    /** English words, then the beginnings of the Tamil ones. */
    private val same = """
        exam examination examinations|தேர்வ பரீட்ச பரிட்ச எக்ஸாம
        birthday bday|பிறந்தநாள பிறந்த பர்த்டே
        anniversary|ஆண்டுவிழா
        wedding marriage|கல்யாண திருமண
        doctor dr|டாக்டர மருத்துவர வைத்தியர
        hospital clinic|மருத்துவமன ஆஸ்பத்திர ஆஸ்பிட்டல
        medicine tablet medication pill|மருந்த மாத்திர
        meeting|கூட்ட மீட்டிங
        school|பள்ளி ஸ்கூல
        college|கல்லூரி காலேஜ
        class|வகுப்ப கிளாஸ
        teacher|ஆசிரிய டீச்சர
        office|அலுவலக ஆபீஸ ஆஃபீஸ ஆபிஸ
        house home|வீட்ட வீடு
        car parked|கார்
        bike motorbike|பைக
        vehicle|வண்டி வாகன
        key keys|சாவி
        money cash|பணம பணத்த காசு
        loan|கடன
        rent|வாடக
        bill|பில்
        fee fees|கட்டண ஃபீஸ பீஸ
        bank|வங்கி பேங்க
        account|கணக்க அக்கவுண்ட
        wife|மனைவி பொண்டாட்டி ஒய்ஃப
        husband|கணவ புருஷ
        mother mom mum amma mummy|அம்மா தாய
        father dad appa daddy|அப்பா தந்த
        brother|அண்ணன தம்பி
        sister|அக்கா தங்கை தங்கச்சி
        daughter|மகள பொண்ணு
        son|மகன பையன
        baby child kid children kids|குழந்த பாப்பா
        friend|நண்ப ஃப்ரெண்ட பிரண்ட
        phone mobile cellphone|போன ஃபோன கைபேசி மொபைல
        name|பெயர பேரு பேர்
        address|முகவரி அட்ரஸ
        train|ரயில ரெயில ட்ரெயின
        bus|பஸ் பஸ்ஸ பேருந்த
        flight plane|விமான ஃப்ளைட
        ticket tickets|டிக்கெட டிக்கட
        temple|கோவில கோயில
        shop store|கடை
        blood|இரத்த ரத்த
        group|குரூப பிரிவ வகை
        milk|பால்
        water|தண்ணீர தண்ணி
        gift present|பரிசு
        size|அளவு சைஸ
        holiday vacation|விடுமுற
        food|உணவ சாப்பாட சாப்பாடு
        price|விலை
        gas cylinder|கேஸ சிலிண்டர
        electricity|மின்சார கரண்ட
        insurance|காப்பீட
        vaccine vaccination|தடுப்பூசி
        town village|ஊர
        floor|மாடி தளம
        place|இடம இடத்த
        interview|நேர்காணல இன்டர்வியூ
        book|புத்தக
        colour color|நிற கலர
        favourite favorite|பிடித்த பிடிச்ச ஃபேவரிட
        trip journey travel|பயண
    """.trimIndent().lines().mapIndexed { i, l -> i to l.trim().split('|').let { (en, ta) -> en.split(' ') to ta.split(' ') } }
    private val english: Map<String, Int> = same.flatMap { (i, w) -> w.first.map { it to i } }.toMap()
    private val tamil: List<Pair<String, Int>> = same.flatMap { (i, w) -> w.second.map { it to i } }.sortedByDescending { it.first.length }

    private val token = Regex("[\\p{L}\\p{M}\\p{N}]+")
    private fun isTamil(w: String) = w.any { it in '\u0B80'..'\u0BFF' }

    private fun words(text: String) = token.findAll(text.lowercase().replace(Regex("['’]s\\b"), "").replace("o'clock", " ")).map { it.value }.toList()

    /** All words of a note that a question may be about. */
    fun every(text: String): List<String> = words(text).filter { it !in small }.flatMap { w -> listOf(w, w.filterNot(Char::isDigit)) }.filter { it.isNotEmpty() }.distinct()

    /** What [text] is about: its words without the small ones, and without the days it names. */
    fun terms(text: String): List<String> {
        val all = words(NoteDates.without(text)).filter { it !in small && (it.length > 1 || it[0].isDigit()) }.distinct()
        return all.filter { it !in weak }.ifEmpty { all }
    }

    /** The subject of a note, to find an older one that it corrects: "exam" in "My exam moved to Feb 9". Numbers and words for a change don't belong to it. */
    fun subject(text: String) = terms(text).filter { w -> w !in change && w !in weak && w.none(Char::isDigit) }

    private fun concept(w: String): Int? = if (isTamil(w)) tamil.firstOrNull { w.startsWith(it.first) }?.second else english[w] ?: english[stem(w)]

    private fun stem(w: String): String = when {
        w.length > 5 && w.endsWith("ing") -> w.dropLast(3)
        w.length > 4 && w.endsWith("ies") -> w.dropLast(3) + "y"
        w.length > 4 && w.endsWith("ed") -> w.dropLast(2)
        w.length > 4 && w.endsWith("es") && w[w.length - 3] in "sxz" -> w.dropLast(2)
        w.length > 3 && w.endsWith("s") && !w.endsWith("ss") -> w.dropLast(1)
        else -> w
    }

    fun same(a: String, b: String): Boolean {
        if (a == b) return true
        if (a.any(Char::isDigit) || b.any(Char::isDigit)) return false
        val ca = concept(a); if (ca != null && ca == concept(b)) return true
        val ta = isTamil(a); val tb = isTamil(b)
        if (ta != tb) return if (ta) sounds(b, a) else sounds(a, b)
        val x = stem(a); val y = stem(b)
        if (!ta && x.trimEnd('e') == y.trimEnd('e')) return true
        if (ca != null && concept(b) != null) return false
        val common = x.commonPrefixWith(y).length; val short = minOf(x.length, y.length)
        // Tamil puts its endings on the word: சாவி, சாவியை
        return if (ta) short >= 4 && common >= short - 1 else common >= 5 && common >= short * 0.8 && maxOf(x.length, y.length) - short <= 6
    }

    // ---- by their sound ----
    /** The consonants of a word by the Tamil letter that writes them, with [vowels] between them as one of a, i, u. Tamil has one letter for p and b, for t and d, and for k and g. */
    private class Sound(val bones: String, val vowels: String)

    private fun english(w: String): Sound {
        var s = w.replace("tion", "shn").replace("ch", "s").replace("sh", "s").replace("ph", "p").replace("th", "t").replace("zh", "l").replace("ck", "k").replace("x", "ks").replace(Regex("[ae][iy](?![aeiou])"), "i").replace("ou", "u").replace("au", "u").replace("qu", "kw").replace(Regex("c(?=[eiy])"), "s").replace(Regex("(?<=[bcdgkjpt])h"), "")
        s = s.replace(Regex("(.)\\1"), "$1")
        val bones = StringBuilder(); val v = StringBuilder()
        for ((i, c) in s.withIndex()) when (c) {
            'k', 'g', 'c', 'q', 'h' -> bones.append('K'); 's', 'j', 'z' -> bones.append('S'); 't', 'd' -> bones.append('T'); 'p', 'b', 'f' -> bones.append('P')
            'm' -> bones.append('M'); 'n' -> bones.append('N'); 'r' -> bones.append('R'); 'l' -> bones.append('L'); 'v', 'w' -> bones.append('V')
            'a' -> v.append('a'); 'e', 'i' -> v.append('i'); 'o', 'u' -> v.append('u')
            'y' -> if (i == 0 || s.getOrNull(i + 1)?.let { it in "aeiou" } == true) bones.append('Y') else v.append('i')
        }
        return Sound(bones.toString(), v.toString())
    }

    private fun tamil(w: String): Sound {
        val bones = StringBuilder(); val v = StringBuilder()
        for ((i, c) in w.withIndex()) {
            val b = when (c) {
                'க', 'ஹ' -> 'K'; 'ச', 'ஜ', 'ஸ', 'ஷ', 'ஶ' -> 'S'; 'ட', 'த' -> 'T'; 'ப' -> 'P'; 'ம' -> 'M'; 'ந', 'ன', 'ண', 'ங', 'ஞ' -> 'N'
                'ர', 'ற' -> 'R'; 'ல', 'ள', 'ழ' -> 'L'; 'வ' -> 'V'; 'ய' -> 'Y'; else -> null
            }
            when {
                b != null -> { if (bones.isEmpty() || bones.last() != b || w[i - 1] != '\u0BCD') bones.append(b); if (w.getOrNull(i + 1)?.let { it !in '\u0BBE'..'\u0BCD' } != false) v.append('a') }
                c in "அஆ\u0BBE" -> v.append('a')
                c in "இஈஎஏஐ\u0BBF\u0BC0\u0BC6\u0BC7\u0BC8" -> v.append('i')
                c in "உஊஒஓஔ\u0BC1\u0BC2\u0BCA\u0BCB\u0BCC" -> v.append('u')
            }
        }
        return Sound(bones.toString(), v.toString())
    }

    /** Whether the Tamil word [ta] is the English word or the name [en], with a Tamil ending perhaps. Two consonants alone say little, so the vowels must fit then. */
    private fun sounds(en: String, ta: String): Boolean {
        val e = english(en); val t = tamil(ta)
        if (e.bones.length < 2 || !t.bones.startsWith(e.bones) || t.bones.length - e.bones.length > (if (e.bones.length > 2) 3 else 0)) return false
        val starts = en[0] in "aeiou"; if (starts != ta[0] in 'அ'..'ஔ') return false
        return e.bones.length > 2 || t.vowels.startsWith(e.vowels) && t.vowels.length <= e.vowels.length + 1
    }
}
