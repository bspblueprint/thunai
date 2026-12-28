package com.bspblueprint.aihelper.commands

/** The processor of each Raspberry Pi. A small model gets the number of cores wrong: it said that the Raspberry Pi 5 has six. A plain rule, free of Android. */
object Boards {
    private class Board(val name: String, val cores: Int, val core: String, val clock: String, val chip: String)

    private val boards = mapOf(
        "5" to Board("Raspberry Pi 5", 4, "Cortex-A76", "2.4 GHz", "BCM2712"),
        "4" to Board("Raspberry Pi 4", 4, "Cortex-A72", "1.5 GHz, or 1.8 GHz on newer boards and software", "BCM2711"),
        "3b+" to Board("Raspberry Pi 3 Model B+", 4, "Cortex-A53", "1.4 GHz", "BCM2837B0"),
        "3" to Board("Raspberry Pi 3 Model B", 4, "Cortex-A53", "1.2 GHz", "BCM2837"),
        "zero2" to Board("Raspberry Pi Zero 2 W", 4, "Cortex-A53", "1 GHz", "BCM2710A1"),
        "zero" to Board("Raspberry Pi Zero", 1, "ARM1176", "1 GHz", "BCM2835"),
    )

    private const val PI = "(?:the |a )?(?:raspberry ?pi|rpi) ?(5|4(?: ?(?:model )?b)?|3(?: ?(?:model )?b)?\\+?|zero 2(?: ?w)?|zero(?: ?w)?)"
    private const val HEY = "^(?:(?:hey|ok|okay|and|so|please|thunai|tell me|can you tell me|do you know)[ ,]+)*"
    private val asks = listOf(
        Regex("${HEY}how many (?:cpu |processor )?cores (?:does |has |are (?:there )?(?:in|on) |in |on )$PI(?: board)?(?: have| has)?$", RegexOption.IGNORE_CASE),
        Regex("$HEY(?:which|what) (?:processor|cpu|soc|chip) (?:does |is (?:in|on|used (?:in|on|by)) |in |on )$PI(?: board)?(?: have| use)?$", RegexOption.IGNORE_CASE),
    )

    /** The whole answer to "How many cores does the Raspberry Pi 5 have?", or null. */
    fun answer(question: String): String? {
        val q = question.trim().trimEnd('?', '.', '!', ' ').replace(Regex("\\s+"), " ")
        if (q.length > 90) return null
        val said = asks.firstNotNullOfOrNull { it.find(q)?.groupValues?.get(1) }?.lowercase()?.replace("model ", "")?.replace(" ", "") ?: return null
        val b = boards[when {
            said.startsWith("zero2") -> "zero2"
            said.startsWith("zero") -> "zero"
            said.startsWith("3") -> if (said.endsWith("+")) "3b+" else "3"
            else -> said.take(1)
        }] ?: return null
        return "The ${b.name} has ${if (b.cores == 1) "1 core" else "${b.cores} cores"}: Arm ${b.core} at ${b.clock}, in the Broadcom ${b.chip} chip."
    }
}
