package com.bspblueprint.aihelper

import com.bspblueprint.aihelper.update.KeptUpdate
import com.bspblueprint.aihelper.update.Release
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class KeptUpdateTest {
    @get:Rule val tmp = TemporaryFolder()
    private fun release(n: Int, sha: String? = null) = Release(n, "1.0.$n", "https://example.org/$n.apk", 0, sha)
    private val bytes = ByteArray(200_000) { (it * 7).toByte() }

    @Test fun staysAfterARestart() {
        KeptUpdate(tmp.root).keep(release(140)) { it.writeBytes(bytes) }
        val again = KeptUpdate(tmp.root)
        assertEquals(140, again.release()!!.number); assertEquals(bytes.size.toLong(), again.release()!!.size)
        assertTrue(again.whole(again.release()!!)); assertTrue("also as GitHub's page names it, without a checksum", again.whole(release(140)))
        assertFalse("another version", again.whole(release(141))); assertFalse("GitHub has another file under this number", again.whole(release(140, "00")))
    }

    @Test fun aBrokenOrMissingFileIsNoticed() {
        val k = KeptUpdate(tmp.root); val r = release(140)
        k.keep(r) { it.writeBytes(bytes) }
        k.file.writeBytes(bytes.copyOf().also { it[1000] = 1 }); assertEquals("the same size", 140, k.release()!!.number); assertFalse(k.whole(r))
        k.file.writeBytes(bytes.copyOf(100)); assertNull(k.release()); assertFalse(k.whole(r))
        k.file.delete(); assertNull(k.release()); assertFalse(k.whole(r))
        File(tmp.root, "update.json").writeText("{"); assertNull(k.release())
    }

    @Test fun anOlderOneGoesOnlyWhenTheNewOneIsComplete() {
        val k = KeptUpdate(tmp.root)
        k.keep(release(140)) { it.writeBytes(bytes) }
        runCatching { k.keep(release(141)) { it.writeBytes(bytes.copyOf(50)); throw IOException("no internet") } }.let { assertTrue(it.isFailure) }
        assertTrue(k.whole(release(140))); assertEquals(setOf("update.apk", "update.json"), tmp.root.list()!!.toSet())
        k.keep(release(141)) { it.writeBytes(bytes.copyOf(5000)) }
        assertEquals(141, k.release()!!.number); assertTrue(k.whole(release(141)))
        k.delete(); assertEquals(0, tmp.root.list()!!.size); assertNull(k.release())
    }
}
