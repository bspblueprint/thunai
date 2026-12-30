package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.daily.PhoneNumber
import com.bspblueprint.aihelper.phone.AppName
import com.bspblueprint.aihelper.voice.GoogleSpeech
import com.bspblueprint.aihelper.voice.GoogleWay
import com.bspblueprint.aihelper.voice.Likely
import com.bspblueprint.aihelper.voice.Packs
import com.bspblueprint.aihelper.voice.Speaks
import com.bspblueprint.aihelper.voice.TwoTongues
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GoogleSpeechTest {
    @Test fun aPhoneWithAnEngineOfItsOwnNeverSendsTheVoice() {
        assertEquals(GoogleWay.OnPhone, GoogleWay.of(37, onPhone = true, byGoogle = true, hasApp = true))
        // a Pixel whose engine is missing or switched off
        assertEquals(GoogleWay.None, GoogleWay.of(37, onPhone = false, byGoogle = true, hasApp = true))
        // Android 12 can't be given sound
        assertEquals(GoogleWay.None, GoogleWay.of(31, onPhone = true, byGoogle = false, hasApp = true))
        // Android 11 with Google's app, and without
        assertEquals(GoogleWay.Online, GoogleWay.of(30, onPhone = false, byGoogle = false, hasApp = true))
        assertEquals(GoogleWay.None, GoogleWay.of(30, onPhone = false, byGoogle = false, hasApp = false))
    }

    @Test fun indianEnglishComesFirst() {
        val p = Packs(listOf("de-DE", "en-US", "en-IN"), listOf("fr-FR"))
        assertEquals("en-IN", p.of("en")); assertNull(p.better("en")); assertNull(p.of("ta"))
        val us = Packs(listOf("en_US"), listOf("en-IN", "en-GB"))
        assertEquals("en-US", us.of("en")); assertEquals("en-IN", us.better("en"))
        assertNull("American English is there, British isn't better", Packs(listOf("en-US"), listOf("en-GB")).better("en"))
        assertEquals("en-US", Packs(emptyList(), listOf("en-AU", "en-US")).better("en")); assertNull(Packs().better("en")); assertNull(Packs().of("en"))
    }

    private val apps = listOf("Claude", "Claude Duet", "Clock", "WhatsApp", "Camera").map { AppName(it, it) }
    private val people = listOf(PhoneNumber("Amma", "1111111111"), PhoneNumber("Ravi Kumar", "2222222222"), PhoneNumber("Ravi Shankar", "3333333333"))
    private fun pick(vararg all: String) = Likely.pick(all.toList(), { apps }, { people })

    @Test fun theNameThatIsThereIsMeant() {
        assertEquals("open Claude Duet", pick("open crowd do it", "open crowd", "open Claude Duet"))
        assertEquals("the first one is right already", "open Claude", pick("open Claude", "open Claude Duet"))
        assertEquals("call Amma", pick("call Amar", "call Amma", "call Emma"))
        assertEquals("one of two people is better than nobody", "call Ravi", pick("call Ravenna", "call Ravi"))
        assertEquals("there is no John", "torch on", pick("call John", "torch on", "touch on"))
        assertEquals("what is open source", pick("what is open source", "open Claude"))
        assertEquals("call 112", pick("call 112", "call Amma"))
        assertEquals("open the door", pick("open the door", "open the floor"))
        assertEquals("no contacts may be read", "call Amar", Likely.pick(listOf("call Amar", "call Amma"), { apps }, { emptyList() }))
    }

    /** Tamil stays with Thunai's own model, and English is left to Google's. */
    @Test fun onlyEnglishIsLeft() = runBlocking {
        fun ears(speaks: Speaks, heard: String) = TwoTongues({ speaks }, TongueRuleTest.rule, { "own English" }) { { heard } }
        val s = FloatArray(16000 * 2)
        assertNull(ears(Speaks.Auto, "ஹவ் டூ ஐ லோட் இட்").hear(s, true, left = true)); assertNull(ears(Speaks.English, "").hear(s, true, left = true))
        assertEquals("நன்றி", ears(Speaks.Auto, "நன்றி").hear(s, true, left = true)); assertEquals("நன்றி", ears(Speaks.Tamil, "நன்றி").hear(s, true, left = true))
        assertEquals("own English", ears(Speaks.Auto, "ஹவ் டூ ஐ லோட் இட்").hear(s, true))
    }

    @Test fun theLoudnessFitsThePictures() { assertTrue(GoogleSpeech.level(-2f) < 0.01f); assertTrue(GoogleSpeech.level(10f) in 0.09f..0.12f) }
}
