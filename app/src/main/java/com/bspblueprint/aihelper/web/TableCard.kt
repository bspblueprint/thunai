package com.bspblueprint.aihelper.web

import org.json.JSONArray
import org.json.JSONObject

/** A table under an answer. Every cell is ready to be shown. */
class TableCard(
    val columns: List<String>, val rows: List<List<String>>, val from: String, /** How wide each column is, in parts. */ val widths: List<Float> = columns.mapIndexed { i, _ -> if (i == 0) 2f else 1f },
    /** All columns but the first are numbers, and are set to the right. */ val figures: Boolean = false, /** The last row is a total. */ val total: Boolean = false,
    /** Words in every column: nothing is set to the right. */ val words: Boolean = false,
) {
    fun toJson(): JSONObject = JSONObject().put("columns", JSONArray(columns)).put("rows", JSONArray().apply { rows.forEach { put(JSONArray(it)) } }).put("from", from).put("widths", JSONArray(widths.map { it.toDouble() }))
        .apply { if (figures) put("figures", true); if (total) put("total", true) }

    /** As text, to be copied or shared. */
    fun asText() = (listOf(columns) + rows).joinToString("\n") { it.joinToString(" | ").trimEnd() } + if (from.isEmpty()) "" else "\n$from"

    companion object {
        private fun JSONArray.strings() = (0 until length()).map { getString(it) }
        fun fromJson(o: JSONObject): TableCard {
            val columns = o.getJSONArray("columns").strings()
            val rows = o.getJSONArray("rows").let { a -> (0 until a.length()).map { a.getJSONArray(it).strings() } }
            val widths = o.getJSONArray("widths").let { a -> (0 until a.length()).map { a.getDouble(it).toFloat() } }
            return TableCard(columns, rows, o.optString("from"), widths, o.optBoolean("figures"), o.optBoolean("total"))
        }
    }
}
