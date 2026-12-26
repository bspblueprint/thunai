package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.voice.Sex
import com.bspblueprint.aihelper.voice.TamilVoice
import com.bspblueprint.aihelper.voice.TamilVoices
import com.bspblueprint.aihelper.voice.Tone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class TamilVoicesTest {
    private fun v(name: String, online: Boolean = false, here: Boolean = true, quality: Int = 400) = TamilVoice(name, TamilVoices.sexByName(name), quality, online, here)
    private val google = listOf("ta-in-x-tag-local", "ta-in-x-tad-local", "ta-in-x-tac-local", "ta-in-x-taf-local").map { v(it) } + listOf(v("ta-in-x-tac-network", online = true), v("ta-in-x-tad-network", online = true))

    @Test fun knowsWomenAndMenByName() {
        assertEquals(Sex.Female, TamilVoices.sexByName("ta-in-x-tac-local")); assertEquals(Sex.Female, TamilVoices.sexByName("ta-IN-x-taf-network"))
        assertEquals(Sex.Male, TamilVoices.sexByName("ta-in-x-tad-local")); assertEquals(Sex.Male, TamilVoices.sexByName("ta-in-x-tag-local"))
        assertEquals(Sex.Female, TamilVoices.sexByName("Tamil female 1")); assertEquals(Sex.Male, TamilVoices.sexByName("tamil_male_1"))
        assertNull(TamilVoices.sexByName("ta-IN-language")); assertNull(TamilVoices.sexByName("ta-in-x-zzz-local"))
    }

    @Test fun startsWithAWomansVoice() {
        assertEquals("ta-in-x-tac-local", TamilVoices.inUse(google, null)?.name)
        assertEquals("ta-in-x-tac-local", TamilVoices.inUse(google.reversed(), null)?.name)
        // a man's when there is no other, and never one that isn't on the phone or needs the internet
        assertEquals("ta-in-x-tag-local", TamilVoices.inUse(listOf(v("ta-in-x-tac-local", here = false), v("ta-in-x-tac-network", online = true), v("ta-in-x-tag-local")), null)?.name)
        assertNull(TamilVoices.inUse(listOf(v("ta-in-x-tac-network", online = true)), null))
    }

    @Test fun keepsWhatWasChosen() {
        assertEquals("ta-in-x-tag-local", TamilVoices.inUse(google, "ta-in-x-tag-local")?.name)
        // someone who had picked an online voice gets the same speaker from the phone
        assertEquals("ta-in-x-tad-local", TamilVoices.inUse(google, "ta-in-x-tad-network")?.name); assertNull(TamilVoices.online(google, "ta-in-x-tad-network"))
        assertEquals("ta-in-x-tac-local", TamilVoices.inUse(google, "ta-in-x-tac-network")?.name)
        // a speaker who is only there over the internet stays picked, with one on the phone behind it
        val some = google.filter { it.name != "ta-in-x-tad-local" }
        assertEquals("ta-in-x-tad-network", TamilVoices.inUse(some, "ta-in-x-tad-network")?.name); assertEquals("ta-in-x-tac-local", TamilVoices.offline(some, "ta-in-x-tad-network")?.name)
        // a voice that was taken off the phone isn't replaced by its online copy, which would send out what it reads
        assertEquals("ta-in-x-tac-local", TamilVoices.inUse(google.map { if (it.name == "ta-in-x-tad-local") it.copy(here = false) else it }, "ta-in-x-tad-local")?.name)
        // one that was removed from the phone
        assertEquals("ta-in-x-tac-local", TamilVoices.inUse(google, "ta-in-x-gone-local")?.name)
    }

    @Test fun listsEachSpeakerOnce() {
        assertEquals(listOf("tac-local", "taf-local", "tad-local", "tag-local"), TamilVoices.sorted(TamilVoices.onePerSpeaker(google)).map { it.name.substringAfter("-x-") })
        // online only when the phone doesn't have that speaker
        val woman = listOf(v("ta-in-x-tac-local"), v("ta-in-x-tac-network", online = true), v("ta-in-x-tad-local", here = false), v("ta-in-x-tad-network", online = true), v("ta-in-x-taf-local", here = false))
        assertEquals(listOf("tac-local", "tad-network", "taf-local"), TamilVoices.sorted(TamilVoices.onePerSpeaker(woman)).map { it.name.substringAfter("-x-") }.sortedBy { it != "tac-local" && it != "tad-network" })
        val t = TamilVoices.titles(TamilVoices.onePerSpeaker(google)); assertEquals("no title twice", t.size, t.values.toSet().size)
        // another engine's voices are different speakers, whatever their names begin with
        val other = listOf(v("ta-IN-voice-a"), v("ta-IN-voice-b")); assertEquals(other, TamilVoices.onePerSpeaker(other)); assertEquals(setOf("Voice 1", "Voice 2"), TamilVoices.titles(other).values.toSet())
    }

    @Test fun namesThem() {
        val t = TamilVoices.titles(google)
        assertEquals("Female voice 1", t["ta-in-x-tac-local"]); assertEquals("Female voice 1", t["ta-in-x-tac-network"]); assertEquals("Female voice 2", t["ta-in-x-taf-local"])
        assertEquals("Male voice 1", t["ta-in-x-tad-local"]); assertEquals("Male voice 2", t["ta-in-x-tag-local"])
        assertEquals(mapOf("ta-in-x-taf-local" to "Female voice", "ta-in-x-tag-local" to "Male voice"), TamilVoices.titles(listOf(v("ta-in-x-taf-local"), v("ta-in-x-tag-local"))))
        // the numbers stay when one is downloaded, although it moves up in the list
        assertEquals(t, TamilVoices.titles(google.map { if ("tad" in it.name || "tac" in it.name) it.copy(here = false) else it }))
        assertEquals(mapOf("ta-IN-language" to "Voice"), TamilVoices.titles(listOf(v("ta-IN-language"))))
        assertEquals(listOf("tac-local", "taf-local", "tad-local", "tag-local", "tac-network", "tad-network"), TamilVoices.sorted(google).map { it.name.substringAfter("-x-") })
        assertEquals(listOf("ta-in-x-taf-local"), TamilVoices.worthListing(listOf("ta-IN-language", "ta-in-x-taf-local"))); assertEquals(listOf("ta-IN-language"), TamilVoices.worthListing(listOf("ta-IN-language")))
    }

    @Test fun hearsHowHighAVoiceIs() {
        // a buzz with overtones that get weaker, as a voice has, with a quiet start and end
        fun buzz(hz: Double) = FloatArray(16000) { i -> if (i !in 2000..14000) 0f else (1..12).sumOf { k -> sin(2 * PI * hz * k * i / 16000) / k }.toFloat() * 0.2f }
        for (hz in listOf(95.0, 120.0, 153.0, 175.0, 208.0, 240.0)) assertEquals(hz, Tone.of(buzz(hz))!!.toDouble(), hz * 0.03)
        assertEquals(Sex.Female, TamilVoices.sexByTone(Tone.of(buzz(208.0)))); assertEquals(Sex.Male, TamilVoices.sexByTone(Tone.of(buzz(120.0))))
        assertNull(Tone.of(FloatArray(16000))); assertNull(Tone.of(FloatArray(0))); assertNull(TamilVoices.sexByTone(null))
    }
}
