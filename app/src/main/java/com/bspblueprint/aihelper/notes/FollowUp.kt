package com.bspblueprint.aihelper.notes

/**
 * "And what about its speed?" says nothing about which chip is meant, so a search for these words alone finds the wrong part of a file, or none.
 * Here the words that are missing are taken from the question before. The model doesn't need that, it reads the whole chat; asking it to reword each question would
 * make it read the chat again, which takes seconds. A plain rule, free of Android.
 */
object FollowUp {
    /** A question that was asked before in this chat. [fromFile]: its answer came from a file that the user added. */
    class Asked(val question: String, val answer: String, val fromFile: Boolean)

    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)
    private const val POLITE = "^(?:(?:ok|okay|so|hey|please|thunai|thanks|thank you)[ ,.!]+)*"
    private val pointing = r("\\b(?:it|its|it's|they|their|them|that|those|these|this|same|the other)\\b")
    private val goesOn = r("$POLITE(?:and|also|or|but|then|what about|how about|what else)\\b")
    /** "What time is it?", "is it possible to…": this "it" is nothing. */
    private val nothing = r("\\b(?:time|day|date) is it\\b|\\bis it (?:possible|true|raining|hot|cold|ok|okay|safe|better|time)\\b|\\b(?:this|that) (?:morning|evening|week|month|year)\\b")
    /** The name of a part or a file, such as "TMP102" or "imx8mp": it begins with a letter and has a digit. "i2c" is too short to be one. */
    private val name = Regex("(?<![\\w-])(?=\\w*\\d)\\p{L}[\\w-]{3,}")
    private const val LONGEST = 200
    private const val MOST = 8
    private const val BACK = 3

    /** Whether [q] leaves out what it is about. */
    fun leansBack(q: String): Boolean {
        if (q.length > LONGEST || '\n' in q.trim()) return false
        val named = name.find(q)?.range?.first
        val points = pointing.find(q.replace(nothing) { " ".repeat(it.value.length) })?.range?.first
        // "Does the TMP102 keep its address?" says itself what "its" means
        if (points != null && (named == null || points < named)) return true
        return goesOn.containsMatchIn(q)
    }

    /** The words to search for besides those of [q]. [before]: the questions of this chat, the newest last. None unless the last answer came from a file. */
    fun carried(q: String, before: List<Asked>): List<String> {
        if (before.lastOrNull()?.fromFile != true || !leansBack(q)) return emptyList()
        val words = linkedSetOf<String>()
        for (a in before.takeLast(BACK).reversed()) {
            if (!a.fromFile) break
            words += Chunks.terms(a.question)
            // "Which sensor is on the board?" was answered with its name
            if (name.find(a.question) == null) words += name.findAll(a.answer.take(300)).map { it.value }.distinct().take(2).flatMap { Chunks.terms(it) }
            if (!leansBack(a.question)) break
        }
        val names = before.takeLast(BACK).flatMap { name.findAll(it.question + " " + it.answer).toList() }.flatMap { Chunks.terms(it.value) }.toSet()
        // "What about the BMP280?" asks the same of another part
        if (name.find(q) != null && pointing.find(q) == null) words -= names
        // the name says what is meant. "Address" from the question before would only lead back to the part that was found then
        else if (words.any { it in names }) words.retainAll(names)
        return (words - Chunks.terms(q).toSet()).take(MOST)
    }

    /**
     * Of the found [rows], those from files that name what is meant. A part of a data sheet often doesn't repeat the name of the chip, so the whole file counts. Without this,
     * a motor's file that says "speed" five times came before the speed of the sensor that was asked about. All rows when no name was carried, or no file has it.
     */
    fun <T> sameFiles(rows: List<T>, own: List<String>, carried: List<String>, file: (T) -> String, text: (T) -> String): List<T> {
        if (carried.none(name::matches)) return rows
        val names = (own + carried).filter(name::matches).toSet()
        val files = rows.filter { row -> Regex("[a-z0-9]+").findAll(text(row).lowercase()).any { it.value in names } }.map(file).toSet()
        return if (files.isEmpty()) rows else rows.filter { file(it) in files }
    }
}
