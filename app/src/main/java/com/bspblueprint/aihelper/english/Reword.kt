package com.bspblueprint.aihelper.english

/**
 * Whether a request is to correct or reword one short sentence. Then only the new sentence is wanted, see Prompt.REWORD: asked without that, the model
 * often gives a list to choose from. And nothing is looked up for it: the sentence is a text, not a question.
 */
object Reword {
    private fun r(p: String) = Regex(p, RegexOption.IGNORE_CASE)

    /** The only words that a request to correct or reword may consist of. "Fix the boot problem" and "which tense is it" have others. */
    private val asking = (
        "please pls kindly just once can could will you hi hello correct correction fix check proofread reword rephrase rewrite paraphrase shorten make say " +
            "is are this it that the a an my me for in of to or and any one with if there same following below given short small shorter simpler simple clearer better nicer another other " +
            "right wrong ok okay correctly properly sentence line grammar grammer grammatically spelling spellings punctuation tense english mistake mistakes error errors way word words"
        ).split(' ').toSet()
    private val fixes = r("\\b(?:correct|correction|fix|check|proofread|reword|rephrase|rewrite|paraphrase|shorten|shorter|simpler|clearer|better|nicer|say|spelling|grammar|grammer|tense|right|wrong|ok|okay|mistakes?)\\b")
    /** What is to be corrected must be named, when nothing sets the sentence apart. "Fix the ..." and "correct me if ..." don't. */
    private val names = r("\\b(?:this|sentence|grammar|grammer|english|spelling|(?:way|words?) to say)\\b")
    private val thisOne = r("\\b(?:this|(?:way|words?) to say)\\b")
    private val aboutWords = r("\\b(?:sentence|grammar|grammer|grammatically|english|spelling|punctuation|tense)\\b")
    private val isIt = r("^(?:please )?(?:is|are)\\b|\\b(?:right|wrong|ok|okay)\\b")
    private val someone = r("\\b(?:i|we|you|he|she|they|my|our|your|his|her|their|me|us|him|them|myself)\\b")
    private val code = Regex("[{}<>;=|\\\\\\[\\]`$]|\\b0x|\\w\\(|/\\w+/")
    private val word = Regex("[A-Za-z0-9'’-]+")

    /**
     * True when [question] begins with nothing but words that ask to correct or reword, and then comes one ordinary sentence, or two. In doubt it isn't
     * such a request, and gets an ordinary answer.
     */
    fun asked(question: String): Boolean {
        val q = question.trim()
        if (q.length > 220 || '\n' in q) return false
        val words = word.findAll(q).toList()
        val run = words.takeWhile { it.value.lowercase() in asking }
        if (run.isEmpty()) return false
        // the request ends at the first mark after its words, or where other words begin
        val mark = Regex("[:,?\"“]| [-–] ").find(q)?.range?.first?.takeIf { it > 2 && it <= run.last().range.last + 3 }
        // other words before a colon ask for something else: "say this professionally: ..."
        if (mark == null && q.indexOf(':') in 0..60) return false
        val end = mark ?: (run.last().range.last + 1)
        val request = q.take(end); val sentence = q.drop(end).trim(':', ',', '?', '"', '“', '”', ' ', '-', '–')
        if (!fixes.containsMatchIn(request) || mark == null && !thisOne.containsMatchIn(request) || mark != null && q[mark] == ',' && !names.containsMatchIn(request)) return false
        if (code.containsMatchIn(sentence)) return false
        // "is this right: a mutex can sleep" may ask about the fact, not the words
        if (isIt.containsMatchIn(request) && !aboutWords.containsMatchIn(request) && !someone.containsMatchIn(sentence)) return false
        if (word.findAll(sentence).count() < 3) return false
        // more than two sentences are a text
        return sentence.split(Regex("[.!?]+\\s+")).count { it.isNotBlank() } <= 2
    }
}
