package com.bspblueprint.aihelper.voice

import java.io.BufferedReader

/**
 * Tells Tamil from English speech by what two models wrote of the same sound. The Tamil model writes everything in Tamil letters, English too: "what is the"
 * comes out as "வாட் இஸ் த". And the English model writes Tamil as sounds that look like English. Which of the two it was shows in the runs of three
 * letters each of them wrote, and in a few words that only Tamil has. The weights are in assets/tongue.tsv. See "Tamil" in the README for how often it is right.
 */
class TongueRule(table: BufferedReader) {
    private val tamil = HashMap<String, Float>()
    private val english = HashMap<String, Float>()

    init {
        table.useLines { lines ->
            for (line in lines) {
                if (line.startsWith("#")) continue
                val f = line.split('\t')
                if (f.size == 3) (if (f[0] == "t") tamil else english)[f[1]] = f[2].toFloat()
            }
        }
    }

    /** [asTamil] is what the Tamil model wrote, [asEnglish] what the English one wrote of the same sound. */
    fun isTamil(asTamil: String, asEnglish: String): Boolean {
        val words = spaces.split(asTamil.filter { it in '\u0B80'..'\u0BFF' || it.isWhitespace() }).filter { it.isNotEmpty() }
        if (words.isEmpty()) return false
        if (words.any { it in ONLY_TAMIL }) return true
        val latin = spaces.split(asEnglish.lowercase().replace(notLatin, " ")).filter { it.isNotEmpty() }
        var sum = 0f; var count = 0
        for ((text, weights) in listOf(words.joinToString(" ", " ", " ") to tamil, latin.joinToString(" ", " ", " ") to english)) {
            for (i in 0..text.length - 3) { sum += weights[text.substring(i, i + 3)] ?: 0f; count++ }
        }
        return count > 0 && sum > 0
    }

    private companion object {
        val spaces = Regex("\\s+")
        val notLatin = Regex("[^a-z' ]")
        /** Words that didn't stand once in what the Tamil model wrote of 4,000 pieces of English. */
        val ONLY_TAMIL = ("அல்லது ஆமா ஆமாம் இன்னைக்கு இன்று இருக்கிறது இருக்கு இல்லை உங்கள் உள்ள எங்கே எத்தனை எனக்கு என்றால் எப்படி எப்போது எவ்வளவு ஏன் சொல்லு சொல்லுங்கள் " +
            "நன்றி நாளைக்கு நீங்கள் பண்ண பண்ணனும் பண்ணு பண்ணுங்க பண்றது பற்றி மற்றும் யார் வணக்கம் வேணும் வேண்டாம் வேண்டும்").split(' ').toSet()
    }
}
