package com.bspblueprint.aihelper.phone

/** Short set phrases in Tamil, as people say them. The model translates them word by word: "Thank you for your help" came out as "as a help, thanks". */
object TamilPhrases {
    private val phrases = mapOf(
        "thank you" to "நன்றி", "thanks" to "நன்றி", "thank you very much" to "மிக்க நன்றி", "thank you so much" to "மிக்க நன்றி",
        "thank you for your help" to "உங்கள் உதவிக்கு நன்றி", "thanks for your help" to "உங்கள் உதவிக்கு நன்றி",
        "thank you for your support" to "உங்கள் ஆதரவுக்கு நன்றி", "thank you for your time" to "உங்கள் நேரத்திற்கு நன்றி",
        "good morning" to "காலை வணக்கம்", "good evening" to "மாலை வணக்கம்", "good night" to "இனிய இரவு வணக்கம்",
        "how are you" to "எப்படி இருக்கிறீர்கள்?", "see you tomorrow" to "நாளை சந்திப்போம்", "happy birthday" to "பிறந்தநாள் வாழ்த்துக்கள்",
    )
    private const val HEY = "^(?:(?:please|can you|could you|hey|ok|okay|thunai)[ ,]+)*"
    private val asks = listOf(
        Regex("${HEY}translate (?:this |the following )?(?:in)?to tamil ?[:,-] ?(.+)$", RegexOption.IGNORE_CASE),
        Regex("${HEY}translate ?:? (.+?) (?:in)?to tamil$", RegexOption.IGNORE_CASE),
        Regex("$HEY(?:how (?:do|to|can) (?:(?:i|you|we) )?say|say) (.+?) in tamil$", RegexOption.IGNORE_CASE),
    )

    /** The Tamil for [q], when it asks for one of the set phrases and nothing else. */
    fun answer(q: String): String? {
        val t = q.trim().trimEnd('?', '.', '!', ' ').replace(Regex("\\s+"), " ")
        if (t.length > 90) return null
        val said = asks.firstNotNullOfOrNull { it.find(t)?.groupValues?.get(1) } ?: return null
        val tamil = phrases[said.lowercase().trim(' ', '"', '\'', '\u201c', '\u201d', '.', '!', '?', ',')] ?: return null
        return if (tamil.endsWith("?")) tamil else "$tamil."
    }
}
