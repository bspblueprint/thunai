package com.bspblueprint.aihelper.daily

/** Compares names that were heard with names that are written, also across Tamil and English letters: "அம்மா" and "Amma". A plain rule, free of Android. */
internal object Names {
    private val consonants = mapOf(
        'க' to "k", 'ங' to "ng", 'ச' to "s", 'ஞ' to "n", 'ட' to "t", 'ண' to "n", 'த' to "t", 'ந' to "n", 'ப' to "p", 'ம' to "m", 'ய' to "y", 'ர' to "r", 'ல' to "l", 'வ' to "v", 'ழ' to "l", 'ள' to "l", 'ற' to "r", 'ன' to "n",
        'ஜ' to "s", 'ஷ' to "s", 'ஸ' to "s", 'ஹ' to "h",
    )
    private val alone = mapOf('அ' to "a", 'ஆ' to "a", 'இ' to "i", 'ஈ' to "i", 'உ' to "u", 'ஊ' to "u", 'எ' to "e", 'ஏ' to "e", 'ஐ' to "ai", 'ஒ' to "o", 'ஓ' to "o", 'ஔ' to "au", 'ஃ' to "")
    private val signs = mapOf('ா' to "a", 'ி' to "i", 'ீ' to "i", 'ு' to "u", 'ூ' to "u", 'ெ' to "e", 'ே' to "e", 'ை' to "ai", 'ொ' to "o", 'ோ' to "o", 'ௌ' to "au")
    private const val PULLI = '\u0BCD'

    private fun latin(s: String): String = buildString {
        // two-part vowel signs as one
        val t = s.replace("\u0BC6\u0BBE", "\u0BCA").replace("\u0BC7\u0BBE", "\u0BCB").replace("ஃப", "ப")
        var i = 0
        while (i < t.length) {
            val c = t[i]; val k = consonants[c]
            if (k != null) { append(k); val n = t.getOrNull(i + 1); if (n == PULLI) i++ else if (n != null && n in signs) { append(signs.getValue(n)); i++ } else append('a') }
            else append(alone[c] ?: c)
            i++
        }
    }

    /** How a name sounds, roughly: letters that Tamil doesn't tell apart are the same, and long and double ones are single. */
    fun sound(name: String): String = java.text.Normalizer.normalize(latin(name.lowercase()), java.text.Normalizer.Form.NFD).filter { it.isLetterOrDigit() || it == ' ' }
        .replace("tch", "s").replace("sh", "s").replace("ch", "s").replace("zh", "l").replace("th", "t").replace("dh", "t").replace("bh", "p").replace("ph", "p").replace("gh", "k").replace("kh", "k").replace("ck", "k")
        .replace(Regex("(?<=[pktsmn])i(?=r[aeiou])"), "").replace("ee", "i").replace("oo", "u").replace("ou", "u").replace("ow", "au").replace(Regex("ey\\b|y\\b"), "i").replace("x", "ks")
        .map { when (it) { 'b', 'f' -> 'p'; 'd' -> 't'; 'g', 'q', 'c' -> 'k'; 'j', 'z' -> 's'; 'w' -> 'v'; else -> it } }.joinToString("").replace(Regex("(.)\\1+"), "$1").replace(Regex("\\s+"), " ").trim()

    /** How many letters differ. */
    fun off(a: String, b: String): Int {
        var p = IntArray(b.length + 1) { it }
        for (i in a.indices) {
            val q = IntArray(b.length + 1); q[0] = i + 1
            for (j in b.indices) q[j + 1] = minOf(p[j + 1] + 1, q[j] + 1, p[j] + if (a[i] == b[j]) 0 else 1)
            p = q
        }
        return p[b.length]
    }
}
