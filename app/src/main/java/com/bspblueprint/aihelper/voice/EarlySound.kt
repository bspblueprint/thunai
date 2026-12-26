package com.bspblueprint.aihelper.voice

import kotlin.concurrent.thread

/**
 * Records from the moment it is made, and keeps the sound until someone reads it: the first words after the assistant button are said before speech
 * to text has been loaded. What was kept is read faster than it was said, and what is said meanwhile comes after it.
 */
class EarlySound(private val from: Sound, private val keepAtMost: Int = 60 * 16000) : Sound {
    private val kept = ArrayDeque<ShortArray>()
    private var samples = 0
    /** How much of the first piece has been read. */
    private var used = 0
    @Volatile private var going = true

    init {
        from.start()
        thread(name = "early sound") {
            val buf = ShortArray(SpeechDetector.WINDOW)
            try {
                while (going) {
                    val n = from.read(buf)
                    if (n <= 0) { Thread.sleep(5); continue }
                    synchronized(kept) {
                        kept.addLast(buf.copyOf(n)); samples += n
                        // nobody reads it: rather the newest words than all of the silence
                        while (samples > keepAtMost) { samples -= kept.removeFirst().size - used; used = 0 }
                    }
                }
            } finally { runCatching { from.stop() } }
        }
    }

    /** It has been recording all the time. */
    override fun start() {}

    override fun read(into: ShortArray): Int = synchronized(kept) {
        val first = kept.firstOrNull() ?: return 0
        val n = minOf(into.size, first.size - used)
        first.copyInto(into, 0, used, used + n)
        used += n; samples -= n
        if (used == first.size) { kept.removeFirst(); used = 0 }
        n
    }

    override fun stop() { going = false }
}
