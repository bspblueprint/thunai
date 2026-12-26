package com.bspblueprint.aihelper.notes

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.time.LocalDate

/** Something the user asked Thunai to remember: their own words, when they said them, and the days they meant. */
data class Kept(val id: Long, val text: String, val saved: Long, val days: List<NoteDay> = emptyList())

/**
 * What the user asked to be remembered, in one small file in the app's private folder. It stays when the app is updated, and goes when it is uninstalled: Android's
 * backup is off for this app. Nothing of it is written to the log. Without a [file] it is only in memory, for the self-test.
 */
class Remembered(private val file: File?) {
    /** Newest first. */
    var all by mutableStateOf(load()); private set

    private fun load(): List<Kept> {
        if (file == null || !file.isFile) return emptyList()
        return try {
            val a = JSONObject(file.readText()).getJSONArray("notes")
            (0 until a.length()).map { read(a.getJSONObject(it)) }
        } catch (e: Exception) {
            // kept aside, so that the next note doesn't replace it
            file.renameTo(File(file.path + ".unreadable")); emptyList()
        }
    }

    private fun read(o: JSONObject) = Kept(o.getLong("id"), o.getString("text"), o.getLong("saved"), o.optJSONArray("days")?.let { d ->
        (0 until d.length()).map { d.getJSONObject(it) }.map { NoteDay(it.getString("said"), LocalDate.parse(it.getString("date")), NoteDay.Kind.valueOf(it.optString("kind", "Day")), it.optBoolean("yearly")) }
    }.orEmpty())

    private fun write(k: Kept) = JSONObject().put("id", k.id).put("text", k.text).put("saved", k.saved).put("days", JSONArray().apply {
        k.days.forEach { put(JSONObject().put("said", it.said).put("date", it.date.toString()).put("kind", it.kind.name).put("yearly", it.yearly)) }
    })

    /** On the storage first, then in memory: what the app says it remembers, it remembers. */
    @Synchronized private fun keep(next: List<Kept>) {
        if (file != null) {
            val part = File(file.path + ".part")
            FileOutputStream(part).use { it.write(JSONObject().put("version", 1).put("notes", JSONArray().apply { next.forEach { k -> put(write(k)) } }).toString().toByteArray()); it.fd.sync() }
            if (!part.renameTo(file)) throw IOException("The notes couldn't be saved.")
        }
        all = next
    }

    @Synchronized fun add(text: String, now: Long, today: LocalDate): Kept {
        val k = Kept((all.maxOfOrNull { it.id } ?: 0L) + 1, text, now, NoteDates.find(text, today))
        keep(listOf(k) + all)
        return k
    }

    /** New words for a note. A day that the old words named already stays: "tomorrow" doesn't move because something else was corrected. */
    @Synchronized fun change(id: Long, text: String, today: LocalDate) {
        keep(all.map { k -> if (k.id != id || k.text == text) k else k.copy(text = text, days = NoteDates.find(text, today).map { d -> k.days.firstOrNull { it.said.equals(d.said, true) } ?: d }) })
    }

    @Synchronized fun delete(ids: Collection<Long>) { if (all.any { it.id in ids }) keep(all.filter { it.id !in ids }) }
    fun clear() = delete(all.map { it.id })
}
