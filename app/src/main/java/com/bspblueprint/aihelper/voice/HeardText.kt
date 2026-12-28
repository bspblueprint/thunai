package com.bspblueprint.aihelper.voice

/** Puts right what speech to text usually mishears in technical talk: it writes "U Art" for UART and "colonel panic" for kernel panic. */
object HeardText {
    private fun r(pattern: String, to: String) = Regex(pattern, RegexOption.IGNORE_CASE) to to

    private val fixes = listOf(
        r("\\b(?:i|eye) ?(?:two|to|too|2) ?sierra\\b", "I2C error"),
        r("\\b(?:i|eye) (?:two|to|too|2|squared) (?:c|see)\\b|\\bi2 (?:c|see)\\b", "I2C"),
        r("\\bu[ -]?boot\\b", "U-Boot"),
        r("\\b(the|my|flash|build|in|from) you boot\\b", "$1 U-Boot"),
        r("\\b(?:u|you) art\\b", "UART"),
        r("\\b(?:d|dee)[ -]?(?:message|mesg)\\b", "dmesg"),
        r("\\b(?:colonel|kennel)(?= (?:panic|log|module|driver|source|version|build|command|message|config|image|crash|space|tree|thread))", "kernel"),
        r("\\b(linux|the latest) colonel\\b", "$1 kernel"),
        r("\\b(?:the|device) vice (?:tree|three)\\b", "the device tree"),
        r("\\b(?:devised?|device|advice) (?:tree|three|free)\\b", "device tree"),
        r("\\b(?:yok|yac|yoc|yak)to\\b", "Yocto"),
        r("\\bbuild root\\b", "Buildroot"),
        r("\\bbit bake\\b", "BitBake"),
        r("\\bdef config\\b", "defconfig"),
        r("\\bmenu config\\b", "menuconfig"),
        r("\\be mmc\\b", "eMMC"),
        r("\\broot f ?s\\b", "rootfs"),
        r("\\byou ?tube\\b", "YouTube"),
        r("\\bwhat(?:'?s|s) ?app\\b", "WhatsApp"),
        r("\\b(open|start|launch) what(?:'?s| is) up\\b", "$1 WhatsApp"),
    )
    /** A sentence about embedded work has no boats in it: "load a kernel module on my boat" is a board. */
    private val technical = Regex("\\b(?:kernel|modules?|drivers?|device tree|dts|flash(?:ing)?|boot(?:ing|loader)?|u-boot|uart|i2c|spi|gpios?|linux|jtag|rootfs|firmware|serial console|schematic)\\b", RegexOption.IGNORE_CASE)
    private val boat = Regex("\\b(the|my|a|this|that|your|our|new|target|which|each) boat(s?)\\b", RegexOption.IGNORE_CASE)
    /** Letters said one by one: "G P I O". */
    private val spelled = Regex("\\b[A-Z](?:[ .-][A-Z]\\b\\.?){2,}")
    private val sounds = Regex("\\[[^]]*]|\\([^)]*\\)")

    fun fix(heard: String): String {
        var t = heard.replace(sounds, "").replace(Regex("\\s+"), " ").trim()
        t = spelled.replace(t) { m -> m.value.filter { it.isLetter() } + if (m.value.endsWith(".") && m.range.last == t.lastIndex) "." else "" }
        for ((from, to) in fixes) t = from.replace(t, to)
        if (technical.containsMatchIn(t)) t = boat.replace(t, "$1 board$2")
        return t
    }
}
