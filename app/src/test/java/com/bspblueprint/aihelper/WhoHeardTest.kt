package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.voice.GoogleWay
import com.bspblueprint.aihelper.voice.WhoHeard
import org.junit.Assert.assertEquals
import org.junit.Test

class WhoHeardTest {
    private fun say(way: GoogleWay, byGoogle: Boolean = false, picked: Boolean = true, tamil: Boolean = false, refused: Boolean = false, failed: String? = null, online: Boolean = true, quiet: Boolean = false) =
        WhoHeard.say(way, picked, byGoogle, tamil, refused, failed, online, quiet)

    @Test fun google() {
        assertEquals("Heard by Google, on this phone", say(GoogleWay.OnPhone, byGoogle = true))
        assertEquals("Heard by Google, online", say(GoogleWay.Online, byGoogle = true))
    }

    @Test fun ownWithTheReason() {
        assertEquals("Heard by Thunai's own. Google: the language isn't on this phone.", say(GoogleWay.OnPhone, failed = "the language isn't on this phone"))
        // Tamil is for Thunai's own to hear: there is nothing to explain
        assertEquals("Heard by Thunai's own.", say(GoogleWay.OnPhone, tamil = true))
        assertEquals("Heard by Thunai's own.", say(GoogleWay.Online, tamil = true, online = false))
        assertEquals("Heard by Thunai's own. There is no internet.", say(GoogleWay.Online, online = false))
        assertEquals("Heard by Thunai's own. Google stopped listening during the silence.", say(GoogleWay.Online, quiet = true))
        assertEquals("Heard by Thunai's own. Google's on this phone can use the internet, so it isn't used.", say(GoogleWay.None, refused = true))
        assertEquals("Heard by Thunai's own. This phone has no Google speech that Thunai can use.", say(GoogleWay.None))
        assertEquals("Heard by Thunai's own.", say(GoogleWay.OnPhone, picked = false, failed = "it was busy"))
    }
}
