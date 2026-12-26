package com.bspblueprint.aihelper.update

import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.security.MessageDigest

/** A version that can be downloaded. [number] is its build number, the last part of its name. */
data class Release(val number: Int, val name: String, val url: String, val size: Long, val sha256: String?)

/**
 * The version that was downloaded and isn't installed yet, in [dir]: the file, and beside it which version it is, its size and its checksum. It stays
 * there until it is installed or a newer one takes its place, so that nothing is downloaded twice. Kept free of Android so it can be tested on a computer.
 */
class KeptUpdate(private val dir: File) {
    val file = File(dir, "update.apk")
    private val part = File(dir, "update.part")
    private val note = File(dir, "update.json")

    /** Which version is kept, as far as can be told without reading the whole file. */
    fun release(): Release? = runCatching {
        val o = JSONObject(note.readText())
        Release(o.getInt("number"), o.getString("name"), o.getString("url"), o.getLong("size"), o.getString("sha256")).takeIf { file.length() == it.size && it.size > 0 }
    }.getOrNull()

    /** True when the kept file is [r] and still what was downloaded, byte for byte. */
    fun whole(r: Release): Boolean = release()?.let { it.number == r.number && sha256(file) == it.sha256 && (r.sha256 == null || r.sha256 == it.sha256) } == true

    /** [write] fills the file. It takes the place of an older one only once it is complete. */
    fun keep(r: Release, write: (File) -> Unit) {
        dir.mkdirs()
        try {
            part.delete(); write(part)
            val about = JSONObject().put("number", r.number).put("name", r.name).put("url", r.url).put("size", part.length()).put("sha256", sha256(part)).toString()
            note.delete(); file.delete()
            if (!part.renameTo(file)) throw IOException("the file couldn't be kept")
            note.writeText(about)
        } finally { part.delete() }
    }

    fun delete() { note.delete(); file.delete(); part.delete() }

    companion object {
        fun sha256(f: File): String = MessageDigest.getInstance("SHA-256").let { hash ->
            f.inputStream().use { s -> val b = ByteArray(1 shl 16); while (true) { val n = s.read(b); if (n < 0) break; hash.update(b, 0, n) } }
            hash.digest().joinToString("") { "%02x".format(it) }
        }
    }
}
