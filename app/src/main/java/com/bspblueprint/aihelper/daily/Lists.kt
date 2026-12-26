package com.bspblueprint.aihelper.daily

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** The user's lists, in one file of the app's own folder. Without a [file], for the self-test, nothing is kept. Used on the main thread only. */
class Lists(private val file: File?) {
    var all by mutableStateOf(load()); private set
    fun names() = all.map { it.name }
    fun find(name: String) = all.find { it.name == name }

    /** The new ones, and those that were there. A thing that was ticked off counts as new. */
    fun add(name: String, items: List<String>): Pair<List<String>, List<String>> {
        val l = find(name) ?: DailyList(name, emptyList())
        val had = items.filter { i -> l.items.any { !it.done && ListTalk.same(it.text, i) } }
        val new = (items - had.toSet()).distinctBy { it.lowercase() }
        put(DailyList(name, l.items.filterNot { i -> new.any { ListTalk.same(it, i.text) } } + new.map { DailyList.Item(it) }))
        return new to had
    }
    fun remove(name: String, items: List<DailyList.Item>) { find(name)?.let { put(it.copy(items = it.items - items.toSet())) } }
    fun tick(name: String, at: Int, done: Boolean) { find(name)?.let { l -> put(l.copy(items = l.items.mapIndexed { i, x -> if (i == at) x.copy(done = done) else x })) } }
    fun clear(name: String, onlyDone: Boolean = false) { find(name)?.let { put(it.copy(items = if (onlyDone) it.open else emptyList())) } }
    fun delete(name: String) { all = all.filter { it.name != name }; save() }
    private fun put(l: DailyList) { all = if (find(l.name) == null) all + l else all.map { if (it.name == l.name) l else it }; save() }

    // a few hundred short words: quick enough where it is
    private fun save() {
        val f = file ?: return
        val json = JSONArray(all.map { l -> JSONObject().put("name", l.name).put("items", JSONArray(l.items.map { JSONObject().put("text", it.text).put("done", it.done) })) })
        runCatching { val new = File(f.path + ".new"); new.writeText(json.toString()); new.renameTo(f) }
    }
    private fun load(): List<DailyList> = runCatching {
        val json = JSONArray(file!!.readText())
        (0 until json.length()).map { json.getJSONObject(it) }.map { l -> val items = l.getJSONArray("items"); DailyList(l.getString("name"), (0 until items.length()).map { items.getJSONObject(it) }.map { DailyList.Item(it.getString("text"), it.optBoolean("done")) }) }
    }.getOrDefault(emptyList())
}
