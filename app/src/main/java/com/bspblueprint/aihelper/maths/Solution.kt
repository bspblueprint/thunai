package com.bspblueprint.aihelper.maths

/** The two languages an explanation is written in. */
class Say(val tamil: Boolean) {
    operator fun invoke(english: String, tamilText: String) = if (tamil) tamilText else english
}

/** One step: what to do and [why], and the calculation, which stands on a line of its own. */
data class Step(val why: String, val sum: String)

/**
 * A problem explained: what is given, what is asked, the steps with their reasons, the answer. [check] says how the answer was tried in the problem itself.
 */
class Solution(val say: Say, val given: String, val find: String, val steps: List<Step>, val answer: String, val check: String) {
    fun text(): String = buildString {
        append("**").append(say("Given:", "கொடுத்தது:")).append("** ").append(given).append('\n')
        append("**").append(say("Find:", "கண்டுபிடிக்க:")).append("** ").append(find).append("\n\n")
        steps.forEachIndexed { i, s -> append(i + 1).append(". ").append(s.why); if (s.sum.isNotEmpty()) append(if (s.why.endsWith(".")) "\n" else ":\n").append(s.sum); append('\n') }
        append("\n**").append(say("Answer:", "விடை:")).append(' ').append(answer).append("**")
        if (check.isNotEmpty()) append('\n').append(say("Checked: ", "சரிபார்த்தது: ")).append(check)
    }
    /** For the live chat, where it is only heard: the answer first, then the steps in short. */
    fun aloud(): String = buildString {
        append(given.trimEnd('.')).append(". ").append(say("The answer is ", "விடை ")).append(answer.trimEnd('.')).append(".\n")
        steps.take(4).forEachIndexed { i, s -> append(say("Step ${i + 1}. ", "படி ${i + 1}. ")).append(s.why.trimEnd('.', ':')).append(if (s.sum.isEmpty()) "." else ": ${s.sum}.").append('\n') }
    }.trim()
}
