package com.bspblueprint.aihelper

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** When coming back to Thunai begins a new chat. */
class AwayTest {
    private fun away(left: Int = 2, working: Boolean = false) = Away(60_000).apply { left(1_000, left, working) }

    @Test fun afterAWhile() {
        assertTrue(away().back(61_000, 2, false))
        assertFalse("a short look at another app", away().back(40_000, 2, false))
        assertFalse("nothing was said yet", away(left = 0).back(100_000, 0, false))
        assertFalse("it was never left", Away().back(100_000, 2, false))
    }

    @Test fun whatKeepsTheChat() {
        assertFalse("an answer arrived meanwhile", away().back(100_000, 4, false))
        assertFalse("an answer was being written", away(working = true).back(100_000, 2, false))
        assertFalse("one is being written now", away().back(100_000, 2, true))
        val picked = Away(60_000); picked.errand(); picked.left(1_000, 2, false)
        assertFalse("back from picking a photo", picked.back(100_000, 2, false))
        picked.left(200_000, 2, false); assertTrue("the next time counts again", picked.back(300_000, 2, false))
    }
}
