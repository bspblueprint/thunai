package com.bspblueprint.aihelper.phone

import java.io.File

/** Cores of one kind. Speeds in kHz, null where the phone doesn't tell. [design] is the name of the core, [small] whether that is one made to save power; null when it isn't known. */
data class CoreKind(val cores: List<Int>, val top: Long?, val design: String? = null, val small: Boolean? = null) {
    val count get() = cores.size
}

/** The chip as it is sold ([name]) and its maker's own number for it ([code]). Either can be missing. */
data class Chip(val name: String?, val code: String?)

/** The phone's processor, as the phone itself tells it. [kinds] begins with the fastest cores. */
data class Processor(val chip: Chip, val count: Int, val kinds: List<CoreKind>) {
    /** Whether the kinds are known as cores for hard work and cores that save power. Otherwise only their speeds tell them apart. */
    val known get() = kinds.any { it.small == true } && kinds.any { it.small == false }
    val fast get() = if (known) kinds.filter { it.small == false } else kinds.dropLast(1).ifEmpty { kinds }
    val slow get() = if (known) kinds.filter { it.small == true } else kinds.drop(1).takeLast(1)

    companion object {
        /** What Android's [Build][android.os.Build] and its properties say. [maker] and [model] are there from Android 12 on, [codes] can hold the chip's number on every Android. */
        data class Told(val maker: String = "", val model: String = "", val codes: List<String> = emptyList())

        /** Any app may read these files: Android's rules let every app see /sys/devices/system/cpu and /proc/cpuinfo. [root] is another folder only in tests. */
        fun read(told: Told, root: File = File("/")): Processor {
            val dir = File(root, "sys/devices/system/cpu")
            val cpuinfo = runCatching { File(root, "proc/cpuinfo").readText() }.getOrDefault("")
            val designs = designs(cpuinfo)
            val count = maxOf(range(text(File(dir, "possible"))), Runtime.getRuntime().availableProcessors().takeIf { root.path == "/" } ?: 0, designs.size, 1)
            val kinds = (0 until count).groupBy { number(File(dir, "cpu$it/cpufreq/cpuinfo_max_freq")) to designs[it] }
                .map { (kind, cores) -> CoreKind(cores, kind.first, kind.second?.let(::designName), kind.second?.let(::isSmall)) }
                .sortedWith(compareByDescending<CoreKind> { it.top ?: 0 }.thenBy { it.small == true })
            // the line "Hardware" is older phones' own, "Qualcomm Technologies, Inc SDM710"
            val hardware = Regex("(?m)^Hardware\\s*:\\s*(.+)$").find(cpuinfo)?.groupValues?.get(1)
            return Processor(chip(told.copy(codes = told.codes + listOfNotNull(hardware))), count, kinds)
        }

        /** The clock of each core at this moment in kHz, null for one that Android doesn't tell. */
        fun clocks(count: Int, root: File = File("/")): List<Long?> = (0 until count).map { number(File(root, "sys/devices/system/cpu/cpu$it/cpufreq/scaling_cur_freq")) }

        private fun text(f: File) = runCatching { f.readText().trim() }.getOrNull()
        /** A speed in kHz. Virtual phones say 2 there, which is none. */
        private fun number(f: File) = text(f)?.toLongOrNull()?.takeIf { it in 100_000..20_000_000 }
        /** "0-7" is 8. */
        private fun range(s: String?) = s?.let { Regex("^0-(\\d+)$").find(it) }?.groupValues?.get(1)?.toInt()?.plus(1) ?: 0

        /** The maker and the number of each core's design, by core. */
        private fun designs(cpuinfo: String): Map<Int, Pair<Int, Int>> {
            val all = mutableMapOf<Int, Pair<Int, Int>>()
            var core: Int? = null; var maker: Int? = null
            cpuinfo.lineSequence().forEach { line ->
                val value = line.substringAfter(':', "").trim()
                when (line.substringBefore(':').trim()) {
                    "processor" -> { core = value.toIntOrNull(); maker = null }
                    "CPU implementer" -> maker = hex(value)
                    "CPU part" -> { val c = core; val m = maker; val p = hex(value); if (c != null && m != null && p != null) all[c] = m to p }
                }
            }
            return all
        }
        private fun hex(s: String) = s.removePrefix("0x").toIntOrNull(16)

        private const val ARM = 0x41; private const val QUALCOMM = 0x51
        private fun designName(d: Pair<Int, Int>) = when (d.first) { ARM -> ARM_CORES[d.second]; QUALCOMM -> QUALCOMM_CORES[d.second]; else -> null }
        private fun isSmall(d: Pair<Int, Int>): Boolean? = designName(d)?.let { it in SMALL }

        // From the Linux kernel's arch/arm64/include/asm/cputype.h
        private val ARM_CORES = mapOf(
            0xD03 to "Cortex-A53", 0xD04 to "Cortex-A35", 0xD05 to "Cortex-A55", 0xD07 to "Cortex-A57", 0xD08 to "Cortex-A72", 0xD09 to "Cortex-A73", 0xD0A to "Cortex-A75", 0xD0B to "Cortex-A76", 0xD0D to "Cortex-A77",
            0xD41 to "Cortex-A78", 0xD44 to "Cortex-X1", 0xD46 to "Cortex-A510", 0xD47 to "Cortex-A710", 0xD48 to "Cortex-X2", 0xD4B to "Cortex-A78C", 0xD4C to "Cortex-X1C", 0xD4D to "Cortex-A715", 0xD4E to "Cortex-X3",
            0xD80 to "Cortex-A520", 0xD81 to "Cortex-A720", 0xD82 to "Cortex-X4", 0xD85 to "Cortex-X925", 0xD87 to "Cortex-A725", 0xD8A to "C1-Nano", 0xD8B to "C1-Pro", 0xD8C to "C1-Ultra", 0xD8F to "Cortex-A320", 0xD90 to "C1-Premium",
        )
        private val QUALCOMM_CORES = mapOf(0x800 to "Kryo 200 Gold", 0x801 to "Kryo 200 Silver", 0x802 to "Kryo 300 Gold", 0x803 to "Kryo 300 Silver", 0x804 to "Kryo 400 Gold", 0x805 to "Kryo 400 Silver")
        private val SMALL = setOf("Cortex-A35", "Cortex-A53", "Cortex-A55", "Cortex-A510", "Cortex-A520", "Cortex-A320", "C1-Nano", "Kryo 200 Silver", "Kryo 300 Silver", "Kryo 400 Silver")

        // ---- the chip's name ----

        /** The number of a chip in a text, like "SDM710" or "MT6785". */
        private val number = Regex("(?<![A-Za-z0-9])(?:SDM\\d{3}|SM\\d{4}|MSM\\d{4}|MT\\d{4}|S5E\\d{4}|Exynos ?\\d{3,4}|Kirin ?\\d{3,4})", RegexOption.IGNORE_CASE)

        /** The names under which Qualcomm sells the chips with these numbers (Wikipedia's list, read in December 2026). Where one number stands for several, all are named. Anything else keeps its number. */
        private val SNAPDRAGON = mapOf(
            "SDM450" to "450", "SDM630" to "630", "SDM632" to "632", "SDM636" to "636", "SDM660" to "660", "SDM670" to "670", "SDM710" to "710", "SDM712" to "712", "SDM845" to "845",
            "SM6115" to "662", "SM6125" to "665", "SM6350" to "690", "SM7125" to "720G", "SM7150" to "730, 730G or 732G", "SM7225" to "750G", "SM7250" to "765, 765G or 768G", "SM7325" to "778G, 778G+ or 782G",
            "SM8150" to "855 or 855+", "SM8250" to "865, 865+ or 870", "SM8350" to "888 or 888+", "SM8450" to "8 Gen 1", "SM8475" to "8+ Gen 1", "SM8550" to "8 Gen 2", "SM8650" to "8 Gen 3", "SM8750" to "8 Elite",
        )

        fun chip(told: Told): Chip {
            fun clean(s: String) = s.trim().takeUnless { it.isEmpty() || it.equals("unknown", true) }
            val model = clean(told.model)
            val code = (listOfNotNull(model) + told.codes).firstNotNullOfOrNull { number.find(it)?.value?.uppercase() }
            code?.let { SNAPDRAGON[it] }?.let { return Chip("Qualcomm Snapdragon $it", code) }
            // "Tensor G4" is a name already; "MT6785" is not
            if (model != null && code == null && (' ' in model || model.none { it.isDigit() })) return Chip(listOfNotNull(clean(told.maker)?.takeUnless { model.startsWith(it, true) }, model).joinToString(" "), null)
            return Chip(null, code ?: model)
        }
    }
}
