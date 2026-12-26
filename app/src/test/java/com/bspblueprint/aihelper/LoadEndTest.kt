package com.bspblueprint.aihelper

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Which ends of the app count against a model that was being loaded. The numbers are Android's own, from ApplicationExitInfo. */
class LoadEndTest {
    @Test fun onlyMemoryAndCrashesCount() {
        assertEquals("low memory", LoadEnd.Memory, LoadEnd.of(3, 0))
        assertEquals("killed without another word", LoadEnd.Memory, LoadEnd.of(2, 9))
        assertEquals("a broken app", LoadEnd.Crash, LoadEnd.of(2, 11))
        assertEquals("a crash in Kotlin", LoadEnd.Crash, LoadEnd.of(4, 0))
        assertEquals("a crash in llama.cpp", LoadEnd.Crash, LoadEnd.of(5, 6))
        assertEquals("swiped away", LoadEnd.Fine, LoadEnd.of(10, 0))
        assertEquals("the user was stopped", LoadEnd.Fine, LoadEnd.of(11, 0))
        assertEquals("a permission was taken away", LoadEnd.Fine, LoadEnd.of(8, 0))
        assertEquals("anything else, such as an update", LoadEnd.Fine, LoadEnd.of(13, 0))
    }

    @Test fun theMessageSaysOnlyWhatIsKnown() {
        assertTrue("because the phone's memory was too full" in LoadEnd.tell(LoadEnd.Memory, "Gemma 4 E2B"))
        assertTrue("probably" in LoadEnd.tell(LoadEnd.Unknown, "Gemma 4 E2B"))
        assertFalse("memory" in LoadEnd.tell(LoadEnd.Crash, "Gemma 4 E2B"))
    }
}
