package com.bspblueprint.aihelper.ui

import kotlin.math.max

// How a character of the live chat looks at each moment. Nothing here draws or needs a phone: see [Puppet] for the drawings.

/** What the character is doing. */
enum class Mood { Idle, Attentive, Thinking, Speaking }

/** What it shows about what is being said. */
enum class Feeling { None, Happy, Laughing, Sorry, Surprised, Curious, Hello }

/** A small sign next to the head. */
enum class Mark { None, Question, Sparkle, Sleep, Sweat }

/** One still picture of a character. Two equal ones look the same, so nothing is drawn again. */
data class Face(
    val tilt: Float = 0f, val ears: Float = 0f, val lookX: Float = 0f, val lookY: Float = 0f,
    val eyes: Float = 1f, val open: Float = 1f, val mouth: Float = 0f, val smile: Float = 1f,
    /** Where the right hand, paw or wing is. A trunk goes up as it does. */
    val handX: Float = 152f, val handY: Float = 196f,
    /** Which of the three thinking dots is lit, or -1 for no dots. */
    val dots: Int = -1,
    /** How many arcs of sound reach the ear, or -1 for none shown. */
    val sound: Int = -1,
    /** The eyebrows: up from 0 to 1, down to -1. */
    val brow: Float = 0f,
    /** The inner ends of the eyebrows: up when sorry (1), down when thinking hard (-1). */
    val worry: Float = 0f,
    /** From 0.5 on, the eyes are closed in a smile. */
    val happy: Float = 0f,
    /** How far the right eye is open: 0 is a wink. */
    val wink: Float = 1f,
    val blush: Float = 0f,
    /** A mouth open in surprise. */
    val gape: Float = 0f,
    /** The mouth while speaking: wide (0) or round (1). */
    val round: Float = 0f,
    /** Ears and tail: to one side (-1) or the other (1). */
    val wag: Float = 0f,
    val mark: Mark = Mark.None,
) {
    fun towards(to: Face, part: Float): Face {
        fun mix(a: Float, b: Float) = a + (b - a) * part
        return to.copy(
            tilt = mix(tilt, to.tilt), ears = mix(ears, to.ears), lookX = mix(lookX, to.lookX), lookY = mix(lookY, to.lookY),
            eyes = mix(eyes, to.eyes), open = mix(open, to.open), mouth = mix(mouth, to.mouth), smile = mix(smile, to.smile),
            handX = mix(handX, to.handX), handY = mix(handY, to.handY), brow = mix(brow, to.brow), worry = mix(worry, to.worry),
            happy = mix(happy, to.happy), wink = mix(wink, to.wink), blush = mix(blush, to.blush), gape = mix(gape, to.gape),
            round = mix(round, to.round), wag = mix(wag, to.wag),
        )
    }
}

/**
 * How a character moves. It changes its face a few times a second and stands still in between, so the phone draws nothing then:
 * the processor belongs to the model, which is often writing at the same time.
 */
internal object Moves {
    /** How long it takes from one face to the next kind of face, and how often it is drawn on the way. */
    const val CHANGE = 200L
    const val CHANGE_STEP = 40L
    /** How long the wave lasts when the live chat opens, and a feeling after the answer has ended. */
    const val HELLO = 1800L
    const val AFTER = 2500L
    /** How long it is quiet before the character dozes off. */
    const val DOZE = 30_000L

    private val syllables = floatArrayOf(0.35f, 0.9f, 0.5f, 0.15f, 0.7f, 1f, 0.4f, 0f, 0.6f, 0.25f, 0.85f, 0.45f, 0f)
    private val rounds = floatArrayOf(0f, 0f, 1f, 0f, 0.6f, 0f, 1f, 0f, 0f, 0.8f, 0f, 0.4f, 0f)

    /** How often the face can change in a mood, in milliseconds. */
    fun step(mood: Mood) = when (mood) { Mood.Idle -> 60L; Mood.Attentive -> 100L; Mood.Thinking -> 100L; Mood.Speaking -> 180L }

    /**
     * The face after [ms] in [mood]. [level] is how loud the voice is, 0 to 1. With [lively] off the face shows only the mood:
     * no [feeling], and none of the small things it does by itself.
     */
    fun face(mood: Mood, ms: Long, level: Float = 0f, feeling: Feeling = Feeling.None, lively: Boolean = true): Face {
        val plain = plain(mood, ms, level)
        if (!lively) return plain
        val moving = when (mood) {
            Mood.Idle -> idle(plain, ms)
            Mood.Attentive -> plain.copy(brow = 0.6f)
            Mood.Thinking -> plain.copy(brow = 0.2f, worry = -0.7f)
            Mood.Speaking -> speaking(plain, ms)
        }
        val shows = when (mood) {
            Mood.Attentive -> feeling == Feeling.Hello
            Mood.Thinking -> feeling == Feeling.Happy || feeling == Feeling.Laughing
            Mood.Speaking -> true
            // it stays for a moment after the last word
            Mood.Idle -> feeling == Feeling.Hello || ms < AFTER
        }
        // it doesn't shake with laughter while it is still thinking of what to say
        val now = if (mood == Mood.Thinking && feeling == Feeling.Laughing) Feeling.Happy else feeling
        return if (shows) feel(moving, now, ms) else moving
    }

    /** Only the mood. */
    private fun plain(mood: Mood, ms: Long, level: Float): Face {
        val open = blink(ms, if (mood == Mood.Idle) 3800 else 4600)
        return when (mood) {
            // now and then it looks around
            Mood.Idle -> Face(open = open, lookX = look(ms))
            Mood.Attentive -> Face(tilt = -5f, ears = 1f, eyes = 1.15f, open = open, smile = 0.7f, handX = 177f, handY = 124f, sound = (level * 3).toInt().coerceIn(0, 3))
            Mood.Thinking -> Face(tilt = 4f, lookX = if (ms / 2400 % 2 == 0L) 0.8f else -0.6f, lookY = -0.8f, eyes = 0.95f, open = open, smile = 0.15f, handX = 122f, handY = 149f, dots = (ms / 600 % 3).toInt())
            Mood.Speaking -> Face(open = open, mouth = syllables[(ms / step(mood) % syllables.size).toInt()])
        }
    }

    private fun look(ms: Long) = when (ms % 11400) { in 5400..6300 -> 0.6f; in 9300..10000 -> -0.5f; else -> 0f }

    /** With nothing to do it looks around, winks, wiggles its ears, and after a while dozes off. */
    private fun idle(plain: Face, ms: Long): Face {
        if (ms >= DOZE) return Face(tilt = 6f, open = 0.22f, smile = 0.5f, brow = -0.3f, mark = Mark.Sleep)
        val f = plain.copy(open = blink(ms, 5000))
        return when (ms % 20_000) {
            in 7200..7699 -> f.copy(open = 1f, wink = 0f, blush = 0.7f)
            in 13_200..13_799 -> f.copy(wag = 1f)
            in 13_800..14_399 -> f.copy(wag = -1f)
            else -> f
        }
    }

    /** It raises its eyebrows where the voice is strong, and moves a hand now and then. */
    private fun speaking(plain: Face, ms: Long): Face {
        val i = (ms / step(Mood.Speaking) % syllables.size).toInt()
        val gesture = ms / 1440 % 3 == 1L
        return plain.copy(
            round = rounds[i], brow = if (syllables[i] >= 0.85f) 0.5f else 0f,
            handX = if (gesture) 170f else plain.handX, handY = if (gesture) 170f else plain.handY,
        )
    }

    private fun feel(f: Face, feeling: Feeling, ms: Long): Face = when (feeling) {
        Feeling.None -> f
        Feeling.Happy -> f.copy(happy = 1f, blush = 1f, smile = 1f, brow = 0.5f, worry = 0f, mark = Mark.Sparkle)
        Feeling.Laughing -> f.copy(happy = 1f, blush = 1f, smile = 1f, brow = 0.7f, worry = 0f, tilt = if (ms / 360 % 2 == 0L) 4f else -4f)
        Feeling.Sorry -> f.copy(worry = 1f, brow = 0.2f, smile = -0.4f, lookY = 0.5f, ears = 0f, mark = Mark.Sweat)
        Feeling.Surprised -> f.copy(eyes = 1.25f, brow = 1f, gape = 1f, mark = Mark.Sparkle)
        Feeling.Curious -> f.copy(tilt = -7f, brow = 0.8f, smile = 0.3f, mark = Mark.Question)
        Feeling.Hello -> f.copy(happy = 1f, blush = 0.8f, smile = 1f, brow = 0.5f, handX = if (ms / 300 % 2 == 0L) 174f else 188f, handY = 122f, sound = -1, mark = Mark.None)
    }

    private fun blink(ms: Long, every: Long) = when (ms % every - (every - 400)) { in 0..59 -> 0.35f; in 60..179 -> 0f; in 180..239 -> 0.35f; else -> 1f }
}

// English is matched by whole words, so that "thanksgiving" isn't thanks. Tamil words take endings, so only their beginnings are looked for.
private fun words(vararg any: String) = Regex("(?<![a-z])(?:${any.joinToString("|")})(?![a-z])")

private val SORRY = words("sorry", "i (?:can't|cannot|can’t|couldn't|couldn’t|could not)", "i (?:don't|don’t|do not) (?:know|understand|have)", "i(?:'m| am|’m) not sure", "not understood")
private val SORRY_TAMIL = listOf("மன்னிக்க", "புரியவில்லை", "தெரியவில்லை", "முடியவில்லை")
private val JOKE_ASKED = words("jokes?", "make me laugh")
private val LAUGH = words("(?:ha){2,}", "ha ha", "hehe")
private val JOKE_TAMIL = listOf("ஜோக்", "நகைச்சுவை", "ஹாஹா")
private val THANKED = words("thank you", "thanks", "good morning", "good night", "well done")
private val GLAD = words("congratulations", "happy birthday", "all the best", "good luck", "well done", "great job", "good morning", "good night", "you(?:'re|’re| are) welcome")
private val GLAD_TAMIL = listOf("வாழ்த்து", "வணக்கம்", "நன்றி")
private val WOW = words("wow", "amazing", "unbelievable")

/** What to show for an answer ([reply], as far as it has come) to what was [heard]. Most answers have no feeling. */
internal fun feelingOf(reply: String, heard: String): Feeling {
    val said = reply.trimStart().take(400).lowercase()
    val asked = heard.take(400).lowercase()
    if (said.isEmpty() && asked.isEmpty()) return Feeling.None
    // only how an answer begins: further down, "cannot" is more often about the thing asked than a no
    val start = said.take(120)
    return when {
        SORRY.containsMatchIn(start) || SORRY_TAMIL.any { it in start } -> Feeling.Sorry
        JOKE_ASKED.containsMatchIn(asked) || LAUGH.containsMatchIn(said) || JOKE_TAMIL.any { it in asked || it in said } -> Feeling.Laughing
        THANKED.containsMatchIn(asked) || GLAD.containsMatchIn(start) || GLAD_TAMIL.any { it in start || it in asked } -> Feeling.Happy
        WOW.containsMatchIn(start) || "வாவ்" in start -> Feeling.Surprised
        reply.trimEnd().let { it.endsWith('?') || it.endsWith('？') } -> Feeling.Curious
        else -> Feeling.None
    }
}

/** Tells a voice from the noise of the room, by how much louder it is. */
internal class Loudness {
    private var room = 0.01f
    private var until = 0L

    /** Whether someone seems to be speaking at [now], or was a moment ago. */
    fun speaks(level: Float, now: Long): Boolean {
        room += (level - room) * if (level < room) 0.5f else 0.02f
        if (level > max(0.012f, room * 2.5f)) until = now + 700
        return now < until
    }
}
